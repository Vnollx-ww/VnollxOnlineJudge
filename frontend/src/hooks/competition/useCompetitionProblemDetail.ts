import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import { useParams, useNavigate } from 'react-router-dom';
import toast from 'react-hot-toast';
import { competitionApi, judgeApi, submissionApi } from '@/lib';
import { getUserInfo, isAuthenticated } from '@/utils/auth';
import { useJudgeWebSocket } from '@/hooks/judge/useJudgeWebSocket';
import { useCompetitionFirstBloodWebSocket } from '@/hooks/competition/useCompetitionFirstBloodWebSocket';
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

export interface Competition {
  id: number;
  title: string;
  beginTime: string;
  endTime: string;
  needPassword?: boolean;
  password?: string;
  rule?: 'ACM' | 'OI' | string;
}

export interface Problem {
  id: number;
  title: string;
  description: string;
  inputFormat?: string;
  outputFormat?: string;
  examples?: ProblemExampleItem[];
  hint?: string;
  difficulty?: string;
  timeLimit?: number;
  memoryLimit?: number;
  submitCount: number;
  passCount: number;
  judgeMode?: string;
}

export interface CompetitionProblem {
  id: number;
  title: string;
  submitCount?: number;
  passCount?: number;
  isSolved?: boolean | null;
  isSaved?: boolean | null;
}

const COMPETITION_ENDED_MESSAGE = '比赛已结束，无法提交题目';
const USER_COMPETITION_ENDED_MESSAGE = '你已确认结束本场比赛，无法再次提交';

export const useCompetitionProblemDetail = () => {
  const { competitionId, id } = useParams<{ competitionId: string; id: string }>();
  const navigate = useNavigate();
  const [problem, setProblem] = useState<Problem | null>(null);
  const [loading, setLoading] = useState(true);
  const [, setTags] = useState<string[]>([]);
  void setTags;
  const [code, setCode] = useState('');
  // 按比赛 + 题目缓存用户选择的语言，刷新后不再回退到字典第一项
  const languageStorageKey = competitionId && id
    ? `oj:language:competition:${competitionId}:problem:${id}`
    : undefined;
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
  const [runResult, setRunResult] = useState<WorkbenchResultData | null>(null);
  const [codeLoading, setCodeLoading] = useState({ test: false, submit: false });
  const [competition, setCompetition] = useState<Competition | null>(null);
  const [isCompetitionOpen, setIsCompetitionOpen] = useState(true);
  const [isCompetitionEnd, setIsCompetitionEnd] = useState(false);
  const [isUserCompetitionEnded, setIsUserCompetitionEnded] = useState(false);
  const [submitDisabledReason, setSubmitDisabledReason] = useState('');
  const [competitionStatusLoaded, setCompetitionStatusLoaded] = useState(false);
  const [finishCompetitionLoading, setFinishCompetitionLoading] = useState(false);
  const [finishCompetitionModalOpen, setFinishCompetitionModalOpen] = useState(false);
  const currentSnowflakeIdRef = useRef<string | null>(null);
  const [showCelebration, setShowCelebration] = useState(false);
  const [activeBottomTab, setActiveBottomTab] = useState<'result' | 'input'>('result');
  const [competitionProblems, setCompetitionProblems] = useState<CompetitionProblem[]>([]);
  const [competitionProblemsLoading, setCompetitionProblemsLoading] = useState(false);
  const pendingJudgeMessagesRef = useRef<Record<string, JudgeMessage[]>>({});
  const optimisticCountedSubmissionsRef = useRef<Set<string>>(new Set());
  const loadedCodeStorageKeyRef = useRef<string | null>(null);
  useCompetitionFirstBloodWebSocket(competitionId, !!competitionId);

  const userInfo = getUserInfo();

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
    handleSubmitComment,
    handleDeleteComment,
  } = useProblemComments({ problemId: problem?.id, userId: userInfo?.id, autoLoad: !isCompetitionOpen });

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
  } = useMySubmissionsDrawer({ problemId: problem?.id, userId: userInfo?.id, competitionId });

  const {
    exampleInputs,
    setExampleInputs,
    activeExampleTab,
    setActiveExampleTab,
    modifiedExamples,
    setModifiedExamples,
    currentExample,
    currentTestInput,
    matchedExample,
    isCustomTest,
    handleTestInputChange,
    loadExampleInput,
  } = useProblemExampleInput(problem?.examples, problem?.id);

  const isOiCompetition = competition?.rule === 'OI';
  /** IOI 赛中实时判题、按测试点计分；仅用于展示通过点数，不影响 OI 的保存逻辑。 */
  const isIoiCompetition = competition?.rule === 'IOI';
  const oiSavedCodeRef = useRef<string | null>(null);
  const oiSavedLanguageRef = useRef<string | null>(null);
  const oiSavedKeyRef = useRef<string | null>(null);

  const codeStorageKey = useMemo(() => {
    const problemId = problem?.id ?? id;
    if (!problemId || !competitionId) return undefined;
    return `oj:code:competition:${competitionId}:problem:${problemId}:${language}`;
  }, [problem?.id, id, competitionId, language]);

  const currentCompetitionProblem = useMemo(() => {
    if (!problem?.id) return undefined;
    return competitionProblems.find((item) => String(item.id) === String(problem.id));
  }, [competitionProblems, problem?.id]);

  const applyJudgeMessage = useCallback((msg: JudgeMessage) => {
    const status = msg.status || '未知状态';
    if (status === '评测中') {
      setRunResult({ variant: 'info', source: 'submit', headline: status, bodyText: '正在进行评测...' });
    } else {
      const hasTests = msg.testCount != null && msg.testCount > 0;
      const s = String(status);
      setRunResult({
        variant: mapJudgeStatusToVariant(s),
        source: 'submit',
        headline: s,
        description: msg.description || s,
        metrics: {
          timeMs: msg.time ?? 0,
          memoryMb: msg.memory ?? 0,
          ...(hasTests ? { passCount: msg.passCount ?? 0, testCount: msg.testCount! } : {}),
        },
        errorInfo: msg.errorInfo || undefined,
      });
    }

    if (status === '答案正确') {
      setShowCelebration(true);
      const solvedProblemId = problem?.id ?? id;
      if (solvedProblemId) {
        setCompetitionProblems((prev) =>
          prev.map((item) =>
            String(item.id) === String(solvedProblemId) ? { ...item, isSolved: true } : item
          )
        );
      }
    }

    if (status !== '评测中') {
      const snowflakeId = String(msg.snowflakeId);
      if (!optimisticCountedSubmissionsRef.current.has(snowflakeId)) {
        optimisticCountedSubmissionsRef.current.add(snowflakeId);
        const solvedProblemId = problem?.id ?? id;
        setProblem((current) => current ? {
          ...current,
          submitCount: (current.submitCount ?? 0) + 1,
          passCount: status === '答案正确' ? (current.passCount ?? 0) + 1 : (current.passCount ?? 0),
        } : current);
        if (solvedProblemId) {
          setCompetitionProblems((prev) =>
            prev.map((item) =>
              String(item.id) === String(solvedProblemId)
                ? {
                    ...item,
                    submitCount: (item.submitCount ?? 0) + 1,
                    passCount: status === '答案正确' ? (item.passCount ?? 0) + 1 : (item.passCount ?? 0),
                  }
                : item
            )
          );
        }
      }
    }
  }, [id, problem?.id]);

  const handleWebSocketMessage = useCallback((msg: JudgeMessage) => {
    if (!msg?.snowflakeId) return;
    const messageSnowflakeId = String(msg.snowflakeId);
    const currentId = currentSnowflakeIdRef.current;
    if (!currentId || messageSnowflakeId !== currentId) {
      const queue = pendingJudgeMessagesRef.current[messageSnowflakeId] || [];
      queue.push(msg);
      pendingJudgeMessagesRef.current[messageSnowflakeId] = queue;
      return;
    }
    applyJudgeMessage(msg);
  }, [applyJudgeMessage]);

  useJudgeWebSocket(handleWebSocketMessage);

  const loadProblem = async () => {
    if (!problem) setLoading(true);
    try {
      const data = await competitionApi.problemDetail<Problem>(competitionId, id);
      if (data.code === 200) setProblem(data.data);
      else toast.error(data.msg || '加载题目失败');
    } catch {
      toast.error('加载题目失败');
    } finally {
      setLoading(false);
    }
  };

  const loadCompetition = async () => {
    if (!competitionId) return;
    try {
      const data = await competitionApi.get<Competition>(competitionId);
      if (data.code === 200) setCompetition(data.data || null);
    } catch {
      setCompetition(null);
    }
  };

  const loadCompetitionStatus = async () => {
    if (!competitionId) {
      setCompetitionStatusLoaded(true);
      return;
    }
    setCompetitionStatusLoaded(false);
    try {
      // 三个状态接口互不依赖，并行发起以减少刷新时的累计往返
      const [openRes, endRes, finishRes] = await Promise.all([
        competitionApi.judgeIsOpen(competitionId),
        competitionApi.judgeIsEnd(competitionId),
        competitionApi.finishStatus<boolean>(competitionId),
      ]);
      setIsCompetitionOpen(openRes.code === 200);
      setIsCompetitionEnd(endRes.code !== 200);
      setIsUserCompetitionEnded(finishRes.data === true);
      if (endRes.code !== 200) {
        setSubmitDisabledReason(COMPETITION_ENDED_MESSAGE);
      } else if (finishRes.data === true) {
        setSubmitDisabledReason(USER_COMPETITION_ENDED_MESSAGE);
      } else {
        setSubmitDisabledReason('');
      }
    } catch (err) {
      console.warn('比赛状态判断失败', err);
    } finally {
      setCompetitionStatusLoaded(true);
    }
  };

  const loadCompetitionProblems = async () => {
    if (!competitionId) return;
    setCompetitionProblemsLoading(true);
    try {
      const data = await competitionApi.listProblem<CompetitionProblem[]>(competitionId);
      if (data.code === 200) setCompetitionProblems(data.data || []);
    } catch {
      toast.error('加载比赛题目列表失败');
    } finally {
      setCompetitionProblemsLoading(false);
    }
  };

  useEffect(() => {
    if (!isAuthenticated()) {
      toast.error('请先登录！');
      navigate('/');
      return;
    }
    if (!competitionId) return;
    void (async () => {
      try {
        const access = await competitionApi.access(competitionId);
        if (access.code !== 200 || !access.data) {
          toast.error('请输入比赛密码后查看题目');
          navigate(`/competition/${competitionId}`);
          return;
        }
      } catch {
        toast.error('请输入比赛密码后查看题目');
        navigate(`/competition/${competitionId}`);
        return;
      }
      loadProblem();
      loadCompetition();
      loadCompetitionStatus();
    })();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [id, competitionId, navigate]);

  useEffect(() => {
    loadCompetitionProblems();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [competitionId]);

  useEffect(() => {
    if (!isOiCompetition || !competitionId || !problem?.id) return;
    const savedKey = `${competitionId}:${problem.id}`;
    if (oiSavedKeyRef.current === savedKey) return;
    let cancelled = false;
    void (async () => {
      try {
        const data = await submissionApi.getOiCode<{ code?: string; language?: string; status?: string }>(
          competitionId,
          problem.id,
        );
        if (cancelled || data.code !== 200) return;
        const savedCode = data.data?.code || '';
        if (!savedCode.trim()) return;
        const languageMap: Record<string, string> = {
          'C++': 'cpp',
          Java: 'java',
          Python: 'python',
        };
        const displayLanguage = data.data?.language || '';
        const mappedLanguage = languageMap[displayLanguage] || displayLanguage;
        oiSavedKeyRef.current = savedKey;
        oiSavedCodeRef.current = savedCode;
        oiSavedLanguageRef.current = mappedLanguage || null;
        if (mappedLanguage) setLanguage(mappedLanguage);
        setCode(savedCode);
        if (data.data?.status === '已保存') {
          setRunResult({
            variant: 'info',
            source: 'submit',
            headline: '已保存',
            description: '代码已保存，比赛结束后统一评测',
          });
        }
      } catch {
        // 没有已保存代码时由本地模板兜底
      }
    })();
    return () => {
      cancelled = true;
    };
  }, [isOiCompetition, competitionId, problem?.id, setLanguage]);

  useEffect(() => {
    if (!language) return;
    if (codeStorageKey && loadedCodeStorageKeyRef.current === codeStorageKey) return;
    const template = submitLanguageOptions.find((item) => item.value === language)?.template || getLanguageTemplate(language);
    if (!codeStorageKey) {
      loadedCodeStorageKeyRef.current = null;
      setCode(template);
      return;
    }
    const savedKey = competitionId && problem?.id ? `${competitionId}:${problem.id}` : null;
    if (isOiCompetition
        && savedKey
        && oiSavedKeyRef.current === savedKey
        && oiSavedLanguageRef.current === language
        && oiSavedCodeRef.current) {
      setCode(oiSavedCodeRef.current);
      loadedCodeStorageKeyRef.current = codeStorageKey;
      return;
    }
    try {
      const cachedCode = localStorage.getItem(codeStorageKey);
      setCode(cachedCode && cachedCode.trim() ? cachedCode : template);
    } catch {
      setCode(template);
    }
    loadedCodeStorageKeyRef.current = codeStorageKey;
  }, [language, codeStorageKey, submitLanguageOptions, isOiCompetition, competitionId, problem?.id]);

  useEffect(() => {
    if (!codeStorageKey) return;
    if (loadedCodeStorageKeyRef.current !== codeStorageKey) return;
    if (typeof code !== 'string') return;
    const timer = window.setTimeout(() => {
      try { localStorage.setItem(codeStorageKey, code); } catch { return; }
    }, 500);
    return () => window.clearTimeout(timer);
  }, [code, codeStorageKey]);

  const handleTestCode = async () => {
    setActiveBottomTab('result');
    if (!code.trim()) { toast('请先输入代码', { icon: '⚠️' }); return; }
    const hasExamples = Boolean(problem?.examples?.length);
    const customRun = !hasExamples || isCustomTest;
    if (hasExamples && !currentExample?.output) { toast('该题目没有提供样例，无法测试', { icon: '⚠️' }); return; }
    setCodeLoading((prev) => ({ ...prev, test: true }));
    setRunResult({ variant: 'info', source: 'test', headline: '评测中', description: '评测中：正在执行自测运行，请稍候…' });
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
        actualOutput?: string;
        expectedOutput?: string;
        input?: string;
        description?: string;
        status?: string;
        errorInfo?: string;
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
            metrics: hasTests ? { passCount: data.data.passCount ?? 0, testCount: data.data.testCount! } : undefined,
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
      setRunResult({ variant: 'error', source: 'test', headline: message || '测试失败，请稍后重试' });
    } finally {
      setCodeLoading((prev) => ({ ...prev, test: false }));
    }
  };

  const handleSubmitCode = async () => {
    setActiveBottomTab('result');
    if (isUserCompetitionEnded) { toast.error(USER_COMPETITION_ENDED_MESSAGE); return; }
    if (!code.trim()) { toast('请先输入代码', { icon: '⚠️' }); return; }
    setCodeLoading((prev) => ({ ...prev, submit: true }));
    setRunResult({
      variant: 'info',
      source: 'submit',
      headline: isOiCompetition ? '保存中' : '等待评测',
      description: isOiCompetition
        ? '正在保存代码，比赛结束后将统一评测…'
        : '等待评测：正在保存提交并加入评测队列…',
    });
    try {
      const payload = {
        code,
        option: language,
        problemId: String(problem?.id),
        competitionId,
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
          currentSnowflakeIdRef.current = snowflakeId;
          const pendingMessages = pendingJudgeMessagesRef.current[snowflakeId];
          if (pendingMessages && pendingMessages.length > 0) {
            delete pendingJudgeMessagesRef.current[snowflakeId];
            pendingMessages.forEach((m) => applyJudgeMessage(m));
            hasAppliedPendingMessage = true;
          }
        }
        if (!hasAppliedPendingMessage) {
          setRunResult({
            variant: 'info',
            source: 'submit',
            headline: data.data.status || '等待评测',
            description: data.data.description || '等待评测：已加入评测队列。',
          });
        }
      } else {
        const message = data.msg || '提交失败';
        if (message === COMPETITION_ENDED_MESSAGE) {
          setIsCompetitionEnd(true);
          setIsCompetitionOpen(false);
          setSubmitDisabledReason(message);
          toast.error(message);
        } else if (message === USER_COMPETITION_ENDED_MESSAGE) {
          setIsUserCompetitionEnded(true);
          setSubmitDisabledReason(message);
          toast.error(message);
        }
        setRunResult({ variant: 'error', source: 'submit', headline: message });
      }
    } catch (error: unknown) {
      const message = (error as { response?: { data?: { msg?: string } } })?.response?.data?.msg || '提交失败，请稍后重试';
      if (message === COMPETITION_ENDED_MESSAGE) {
        setIsCompetitionEnd(true);
        setIsCompetitionOpen(false);
        setSubmitDisabledReason(message);
        toast.error(message);
      } else if (message === USER_COMPETITION_ENDED_MESSAGE) {
        setIsUserCompetitionEnded(true);
        setSubmitDisabledReason(message);
        toast.error(message);
      }
      setRunResult({ variant: 'error', source: 'submit', headline: message });
    } finally {
      setCodeLoading((prev) => ({ ...prev, submit: false }));
    }
  };

  const handleFinishCompetition = async () => {
    if (!competitionId) return;
    setFinishCompetitionLoading(true);
    try {
      const data = await competitionApi.finish(competitionId);
      if (data.code === 200) {
        setIsUserCompetitionEnded(true);
        setSubmitDisabledReason(USER_COMPETITION_ENDED_MESSAGE);
        setFinishCompetitionModalOpen(false);
        if (document.fullscreenElement) {
          await document.exitFullscreen().catch(() => undefined);
        }
        toast.success('已结束本场比赛，后续无法再次提交');
      } else {
        toast.error(data.msg || '结束比赛失败');
      }
    } catch (error: unknown) {
      const message = (error as { response?: { data?: { msg?: string } } })?.response?.data?.msg;
      toast.error(message || '结束比赛失败');
    } finally {
      setFinishCompetitionLoading(false);
    }
  };

  return {
    competitionId,
    id,
    navigate,
    userInfo,
    problem,
    loading,
    languageOptions: submitLanguageOptions,
    language,
    setLanguage,
    code,
    setCode,
    runResult,
    setRunResult,
    codeLoading,
    comments,
    commentLoading,
    commentContent,
    setCommentContent,
    replyTarget,
    setReplyTarget,
    competition,
    commentSubmitting,
    isCompetitionOpen,
    isCompetitionEnd,
    isUserCompetitionEnded,
    isOiCompetition,
    isIoiCompetition,
    submitDisabledReason,
    competitionStatusLoaded,
    finishCompetitionLoading,
    finishCompetitionModalOpen,
    setFinishCompetitionModalOpen,
    isEditorFullscreen,
    setIsEditorFullscreen,
    ideSettings,
    setIdeSettings,
    showCelebration,
    setShowCelebration,
    activeBottomTab,
    setActiveBottomTab,
    commentsOpen,
    setCommentsOpen,
    competitionProblems,
    competitionProblemsLoading,
    currentCompetitionProblem,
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
    activeExampleTab,
    setActiveExampleTab,
    modifiedExamples,
    setModifiedExamples,
    exampleInputs,
    setExampleInputs,
    currentExample,
    matchedExample,
    isCustomTest,
    currentTestInput,
    editorOptions,
    toggleEditorFullscreen,
    renderMarkdown,
    handleTestInputChange,
    loadExampleInput,
    handleTestCode,
    handleSubmitCode,
    handleFinishCompetition,
    handleSubmitComment,
    handleDeleteComment,
    loadMySubmissions,
    openMySubmissions,
  };
};
