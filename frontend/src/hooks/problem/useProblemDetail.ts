import { useCallback, useEffect, useRef, useState } from 'react';
import { useParams, useNavigate, useLocation } from 'react-router-dom';
import toast from 'react-hot-toast';
import { judgeApi, problemApi } from '@/lib';
import { copyTextToClipboard } from '@/utils/clipboard';
import { getUserInfo, isAuthenticated } from '@/utils/auth';
import { useJudgeWebSocket } from '@/hooks/judge/useJudgeWebSocket';
import { mapJudgeStatusToVariant } from '@/components/editor/workbench-result';
import type { WorkbenchResultData } from '@/components/editor/workbench-result';
import type { JudgeMessage } from '@/types';
import type { ProblemExampleItem } from '@/types/problem';
import { useMarkdownRenderer } from '@/hooks/problem/useMarkdownRenderer';
import { useSubmitLanguages, getLanguageTemplate } from '@/hooks/problem/useSubmitLanguages';
import { useProblemEditorSettings } from '@/hooks/problem/useProblemEditorSettings';
import { useProblemExampleInput } from '@/hooks/problem/useProblemExampleInput';
import { useProblemComments } from '@/hooks/problem/useProblemComments';
import { useMySubmissionsDrawer } from '@/hooks/problem/useMySubmissionsDrawer';

export type { ProblemExampleItem } from '@/types/problem';
export { MY_SUBMISSIONS_PAGE_SIZE } from '@/hooks/problem/useMySubmissionsDrawer';

export interface Problem {
  id: number;
  title: string;
  difficulty: string;
  timeLimit: number;
  memoryLimit: number;
  description: string;
  inputFormat: string;
  outputFormat: string;
  examples?: ProblemExampleItem[];
  hint: string;
  submitCount: number;
  passCount: number;
  judgeMode?: string;
}

export const useProblemDetail = () => {
  const { id } = useParams<{ id: string }>();
  const navigate = useNavigate();
  const location = useLocation();
  const [problem, setProblem] = useState<Problem | null>(null);
  const [loading, setLoading] = useState(true);
  const [tags, setTags] = useState<string[]>([]);
  const [code, setCode] = useState('');
  // 按题目缓存用户选择的语言，刷新后不再回退到字典第一项
  const languageStorageKey = id ? `oj:language:problem:${id}` : undefined;
  const { language, setLanguage, languageOptions: submitLanguageOptions } = useSubmitLanguages(languageStorageKey);
  const { renderMarkdown } = useMarkdownRenderer();
  const {
    ideSettings,
    setIdeSettings,
    isEditorFullscreen,
    setIsEditorFullscreen,
    toggleEditorFullscreen,
    editorOptions,
  } = useProblemEditorSettings();

  const getCodeCacheKey = useCallback((problemId: string, lang: string) => {
    return `problem_code_${problemId}_${lang}`;
  }, []);

  const saveCodeToCache = useCallback(
    (problemId: string, lang: string, codeContent: string) => {
      try {
        const key = getCodeCacheKey(problemId, lang);
        localStorage.setItem(key, codeContent);
      } catch (e) {
        console.warn('保存代码缓存失败:', e);
      }
    },
    [getCodeCacheKey],
  );

  const loadCodeFromCache = useCallback(
    (problemId: string, lang: string): string | null => {
      try {
        const key = getCodeCacheKey(problemId, lang);
        return localStorage.getItem(key);
      } catch (e) {
        console.warn('读取代码缓存失败:', e);
        return null;
      }
    },
    [getCodeCacheKey],
  );

  const [runResult, setRunResult] = useState<WorkbenchResultData | null>(null);
  const [codeLoading, setCodeLoading] = useState({ test: false, submit: false });
  const currentSnowflakeIdRef = useRef<string | null>(null);
  const pendingJudgeMessagesRef = useRef<Record<string, JudgeMessage[]>>({});
  const [showCelebration, setShowCelebration] = useState(false);
  const [activeBottomTab, setActiveBottomTab] = useState<'result' | 'input'>('result');
  const optimisticCountedSubmissionsRef = useRef<Set<string>>(new Set());
  const userInfo = getUserInfo();

  const {
    exampleInputs,
    activeExampleTab,
    setActiveExampleTab,
    modifiedExamples,
    currentExample,
    currentTestInput,
    matchedExample,
    isCustomTest,
    handleTestInputChange,
    loadExampleInput,
  } = useProblemExampleInput(problem?.examples, problem?.id);

  const {
    comments,
    commentLoading,
    commentContent,
    setCommentContent,
    replyTarget,
    setReplyTarget,
    commentSubmitting,
    commentsOpen,
    setCommentsOpen,
    highlightedCommentId,
    commentRefs,
    handleSubmitComment,
    handleDeleteComment,
  } = useProblemComments({ problemId: id, userId: userInfo?.id, autoLoad: isAuthenticated() });

  const {
    mySubmissionsOpen,
    setMySubmissionsOpen,
    mySubmissions,
    mySubmissionsLoading,
    mySubmissionsPage,
    setMySubmissionsPage,
    mySubmissionsTotal,
    mySubmissionsPageSize,
    currentSubmission,
    setCurrentSubmission,
    openMySubmissions,
    loadMySubmissions,
  } = useMySubmissionsDrawer({ problemId: problem?.id, userId: userInfo?.id, competitionId: 0 });

  useEffect(() => {
    const handleSyncCode = (event: CustomEvent<{ code: string; language: string }>) => {
      const { code: incoming, language: lang } = event.detail;
      const langMap: Record<string, string> = {
        cpp: 'cpp', 'c++': 'cpp', c: 'cpp',
        python: 'python', py: 'python', python3: 'python',
        java: 'java',
      };
      const mappedLang = langMap[lang.toLowerCase()] || language;
      if (mappedLang !== language) setLanguage(mappedLang);
      setCode(incoming);
      toast.success('代码已同步到编辑器');
    };
    window.addEventListener('sync-code-to-editor', handleSyncCode as EventListener);
    return () => window.removeEventListener('sync-code-to-editor', handleSyncCode as EventListener);
  }, [language, setLanguage]);

  const applyJudgeMessage = useCallback((msg: JudgeMessage) => {
    const status = msg.status || '未知状态';
    if (status === '评测中') {
      setRunResult({ variant: 'info', source: 'submit', headline: status, bodyText: '正在进行评测...' });
    } else {
      const hasTests = msg.testCount != null && msg.testCount > 0;
      const hasFailureDiff =
        status !== '答案正确' &&
        (msg.caseInput != null || msg.caseExpected != null || msg.actualOutput != null);
      setRunResult({
        variant: mapJudgeStatusToVariant(status),
        source: 'submit',
        headline: status,
        description: msg.description || status,
        metrics: {
          timeMs: msg.time ?? 0,
          memoryMb: msg.memory ?? 0,
          ...(hasTests ? { passCount: msg.passCount ?? 0, testCount: msg.testCount! } : {}),
        },
        errorInfo: msg.errorInfo || undefined,
        diff: hasFailureDiff
          ? {
              input: msg.caseInput ?? undefined,
              expected: msg.caseExpected ?? undefined,
              actual: msg.actualOutput ?? undefined,
            }
          : undefined,
      });
    }
    if (status === '答案正确') setShowCelebration(true);
    if (status !== '评测中') {
      const snowflakeId = String(msg.snowflakeId);
      if (!optimisticCountedSubmissionsRef.current.has(snowflakeId)) {
        optimisticCountedSubmissionsRef.current.add(snowflakeId);
        setProblem((current) =>
          current
            ? {
                ...current,
                submitCount: (current.submitCount ?? 0) + 1,
                passCount: status === '答案正确' ? (current.passCount ?? 0) + 1 : current.passCount ?? 0,
              }
            : current,
        );
      }
    }
  }, []);

  const handleWebSocketMessage = useCallback(
    (msg: JudgeMessage) => {
      if (!msg?.snowflakeId) return;
      const messageSnowflakeId = String(msg.snowflakeId);
      const currentId = currentSnowflakeIdRef.current;
      // 如果 snowflakeId 还没拿到（提交响应未到达）或不匹配，先入队缓存，
      // 等 handleSubmitCode 拿到 snowflakeId 后再统一回放，避免“评测中”消息因
      // 状态闭包过期被直接丢掉。
      if (!currentId || messageSnowflakeId !== currentId) {
        const queue = pendingJudgeMessagesRef.current[messageSnowflakeId] || [];
        queue.push(msg);
        pendingJudgeMessagesRef.current[messageSnowflakeId] = queue;
        return;
      }
      applyJudgeMessage(msg);
    },
    [applyJudgeMessage],
  );

  useJudgeWebSocket(handleWebSocketMessage);

  const loadProblem = async () => {
    setLoading(true);
    try {
      const data = await problemApi.get<Problem>(id);
      if (data.code === 200) setProblem(data.data);
      else toast.error(data.msg || '加载题目失败');
    } catch {
      toast.error('加载题目失败');
    } finally {
      setLoading(false);
    }
  };

  const loadTags = async (problemId: number) => {
    try {
      const data = await problemApi.tags<string[]>(problemId);
      if (data.code === 200) setTags(data.data || []);
    } catch (error) {
      console.warn('加载标签失败:', error);
    }
  };

  useEffect(() => {
    if (!isAuthenticated()) {
      toast.error('请先登录！');
      navigate('/');
      return;
    }
    // 题目主体与标签两路接口并行触发：tags 仅需 problemId（即 URL id），
    // 不必等 loadProblem 回来再串行发请求
    loadProblem();
    const problemId = Number(id);
    if (!Number.isNaN(problemId) && problemId > 0) {
      loadTags(problemId);
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [id, navigate]);

  useEffect(() => {
    if (!id || !language) return;
    const cachedCode = loadCodeFromCache(id, language);
    if (cachedCode) {
      setCode(cachedCode);
    } else {
      const template = submitLanguageOptions.find((item) => item.value === language)?.template || getLanguageTemplate(language);
      setCode(template);
    }
  }, [language, id, loadCodeFromCache, submitLanguageOptions]);

  useEffect(() => {
    if (!id || !code) return;
    const timer = setTimeout(() => saveCodeToCache(id, language, code), 500);
    return () => clearTimeout(timer);
  }, [code, id, language, saveCodeToCache]);

  const handleTestCode = async () => {
    setActiveBottomTab('result');
    if (!code.trim()) {
      toast('请先输入代码');
      return;
    }
    const hasExamples = Boolean(problem?.examples?.length);
    const customRun = !hasExamples || isCustomTest;
    if (hasExamples && !currentExample?.output) {
      toast('该题目没有提供样例，无法测试');
      return;
    }
    setCodeLoading((prev) => ({ ...prev, test: true }));
    setRunResult({
      variant: 'info',
      source: 'test',
      headline: '评测中',
      description: '评测中：正在执行自测运行，请稍候…',
    });
    try {
      const payload = {
        code,
        option: language,
        problemId: String(problem!.id),
        inputExample: currentTestInput,
        outputExample: customRun ? undefined : (matchedExample?.output ?? currentExample?.output ?? ''),
        customTest: customRun,
      };
      const data = await judgeApi.test<{
        status?: string;
        description?: string;
        errorInfo?: string;
        input?: string;
        expectedOutput?: string;
        actualOutput?: string;
        passCount?: number | null;
        testCount?: number | null;
      }>(payload);
      if (data.code === 200) {
        if (customRun) {
          setRunResult({
            variant: 'info',
            source: 'test',
            headline: hasExamples ? '自定义测试完成' : '自测运行完成',
            description: hasExamples
              ? '已使用自定义输入运行你的程序，下方为程序实际输出。'
              : '该题目未提供公开样例，已使用输入框内容运行程序，下方为程序实际输出。',
            diff: { input: currentTestInput, actual: data.data.actualOutput || '' },
          });
        } else {
          const hasTests = data.data.testCount != null && data.data.testCount > 0;
          const status = data.data.status || '测试完成';
          const isCompileError = status === '编译错误' || status === 'Compile Error';
          const isSpecialJudge = problem?.judgeMode === 'special';
          // 构造题（SPJ）自测时不直接判定对错，让用户自行比对
          const displayStatus = isSpecialJudge && !isCompileError ? '自测完成' : status;
          const displayVariant = isSpecialJudge && !isCompileError ? 'info' as const : mapJudgeStatusToVariant(status);
          const displayDesc = isSpecialJudge && !isCompileError
            ? '本题为构造题（Special Judge），样例输出仅供参考，请自行比对实际输出是否正确。'
            : (data.data.description || status);
          setRunResult({
            variant: displayVariant,
            source: 'test',
            headline: displayStatus,
            description: displayDesc,
            metrics: hasTests
              ? { passCount: data.data.passCount ?? 0, testCount: data.data.testCount! }
              : undefined,
            errorInfo: data.data.errorInfo || undefined,
            diff: isCompileError
              ? undefined
              : {
                  input: data.data.input ?? currentTestInput,
                  expected: data.data.expectedOutput ?? (matchedExample?.output ?? currentExample?.output ?? ''),
                  actual: data.data.actualOutput ?? '',
                },
          });
        }
      } else {
        setRunResult({ variant: 'error', source: 'test', headline: data.msg || '测试失败' });
      }
    } catch (error: unknown) {
      const message = (error as { response?: { data?: { msg?: string } } })?.response?.data?.msg;
      setRunResult({
        variant: 'error',
        source: 'test',
        headline: message || '测试失败，请稍后重试',
      });
    } finally {
      setCodeLoading((prev) => ({ ...prev, test: false }));
    }
  };

  const handleSubmitCode = async () => {
    setActiveBottomTab('result');
    if (!code.trim()) {
      toast('请先输入代码');
      return;
    }
    if (!problem) return;

    setCodeLoading((prev) => ({ ...prev, submit: true }));
    setRunResult({
      variant: 'info',
      source: 'submit',
      headline: '等待评测',
      description: '等待评测：正在保存提交并加入评测队列…',
    });
    try {
      const payload = {
        code,
        option: language,
        problemId: String(problem.id),
        competitionId: '0',
      };
      const data = await judgeApi.submit<{
        snowflakeId?: string;
        status?: string;
        description?: string;
        queueAhead?: number | null;
      }>(payload);
      if (data.code === 200) {
        let hasAppliedPendingMessage = false;
        if (data.data.snowflakeId) {
          const snowflakeId = String(data.data.snowflakeId);
          // 同步写入 ref，避免 setState 异步导致 WS 回调读到的还是 null
          currentSnowflakeIdRef.current = snowflakeId;
          const pendingMessages = pendingJudgeMessagesRef.current[snowflakeId];
          if (pendingMessages && pendingMessages.length > 0) {
            delete pendingJudgeMessagesRef.current[snowflakeId];
            pendingMessages.forEach((m) => applyJudgeMessage(m));
            hasAppliedPendingMessage = true;
          }
        }
        // 没有提前到达的消息时再回退到“等待评测”，否则会盖掉刚回放的“评测中/结果”状态
        if (!hasAppliedPendingMessage) {
          setRunResult({
            variant: 'info',
            source: 'submit',
            headline: data.data.status || '等待评测',
            description: data.data.description || '等待评测：已加入评测队列。',
          });
        }
      } else {
        setRunResult({ variant: 'error', source: 'submit', headline: data.msg || '提交失败' });
      }
    } catch (error: unknown) {
      const message = (error as { response?: { data?: { msg?: string } } })?.response?.data?.msg;
      setRunResult({
        variant: 'error',
        source: 'submit',
        headline: message || '提交失败，请稍后重试',
      });
    } finally {
      setCodeLoading((prev) => ({ ...prev, submit: false }));
    }
  };

  const copyToClipboard = async (text: string, label: string) => {
    const ok = await copyTextToClipboard(text);
    if (ok) toast.success(`已复制${label}`);
    else toast.error('复制失败，请手动选择文本复制');
  };

  return {
    // routing
    id,
    navigate,
    location,
    // problem
    problem,
    loading,
    tags,
    // editor
    languageOptions: submitLanguageOptions,
    language,
    setLanguage,
    code,
    setCode,
    codeLoading,
    runResult,
    ideSettings,
    setIdeSettings,
    isEditorFullscreen,
    setIsEditorFullscreen,
    toggleEditorFullscreen,
    editorOptions,
    // comments
    comments,
    commentLoading,
    commentContent,
    setCommentContent,
    replyTarget,
    setReplyTarget,
    commentSubmitting,
    highlightedCommentId,
    commentRefs,
    handleSubmitComment,
    handleDeleteComment,
    // testing
    exampleInputs,
    activeExampleTab,
    setActiveExampleTab,
    modifiedExamples,
    activeBottomTab,
    setActiveBottomTab,
    currentExample,
    currentTestInput,
    isCustomTest,
    handleTestInputChange,
    handleTestCode,
    handleSubmitCode,
    loadExampleInput,
    // submissions drawer
    commentsOpen,
    setCommentsOpen,
    mySubmissionsOpen,
    setMySubmissionsOpen,
    mySubmissions,
    mySubmissionsLoading,
    mySubmissionsPage,
    setMySubmissionsPage,
    mySubmissionsTotal,
    mySubmissionsPageSize,
    currentSubmission,
    setCurrentSubmission,
    openMySubmissions,
    loadMySubmissions,
    // misc
    showCelebration,
    setShowCelebration,
    userInfo,
    copyToClipboard,
    renderMarkdown,
  };
};
