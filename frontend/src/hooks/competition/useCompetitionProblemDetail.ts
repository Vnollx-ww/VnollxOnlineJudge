import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import { useParams, useNavigate } from 'react-router-dom';
import toast from 'react-hot-toast';
import { marked } from 'marked';
import DOMPurify from 'dompurify';
import katex from 'katex';
import { commentApi, competitionApi, fetchDictWithCache, judgeApi, readCachedDict, submissionApi } from '@/lib';
import { getUserInfo, isAuthenticated } from '@/utils/auth';
import { useJudgeWebSocket } from '@/hooks/judge/useJudgeWebSocket';
import { useCompetitionFirstBloodWebSocket } from '@/hooks/competition/useCompetitionFirstBloodWebSocket';
import { mapJudgeStatusToVariant } from '@/components/editor/workbench-result';
import type { WorkbenchResultData } from '@/components/editor/workbench-result';
import type { OnlineIdeSettings } from '@/components/editor/online-ide-toolbar';
import type { JudgeMessage } from '@/types';

export interface ProblemExampleItem {
  id?: number;
  input: string;
  output: string;
  sortOrder?: number;
}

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

export interface Comment {
  id: number;
  userId: number;
  username: string;
  content: string;
  createTime: string;
  parentId?: number;
  parentUsername?: string;
  subcommentList?: Comment[];
  children?: Comment[];
}

export interface Submission {
  id: number;
  problemId: number;
  problemName?: string;
  userName: string;
  language: string;
  status: string;
  createTime: string;
  time?: number | null;
  memory?: number | null;
  code?: string;
  passCount?: number | null;
  testCount?: number | null;
}

export interface LanguageOption {
  label: string;
  value: string;
  template: string;
}

interface DictData {
  dictLabel: string;
  dictValue: string;
}

const languageTemplates: Record<string, string> = {
  cpp: `#include <bits/stdc++.h>\nusing namespace std;\n\nint main() {\n\n    // 请在此处编写你的代码\n\n    return 0;\n}\n`,
  python: `# 请在此处编写你的代码\ndef main():\n    pass\n\nif __name__ == \"__main__\":\n    main()\n`,
  java: `import java.io.*;\nimport java.util.*;\n\npublic class Main {\n    public static void main(String[] args) throws Exception {\n        // 请在此处编写你的代码\n    }\n}\n`,
};

const getLanguageTemplate = (language: string) =>
  languageTemplates[language] ||
  languageTemplates[language.toLowerCase()] || '';

const buildSubmitLanguageOptions = (data?: DictData[]) => {
  const options = (data || [])
    .map((item) => {
      const value = item.dictValue || item.dictLabel;
      const template = getLanguageTemplate(value);
      return { label: item.dictLabel, value, template };
    })
    .filter((item) => item.label && item.value);
  return options;
};

export const MY_SUBMISSIONS_PAGE_SIZE = 10;
const COMPETITION_ENDED_MESSAGE = '比赛已结束，无法提交题目';
const USER_COMPETITION_ENDED_MESSAGE = '你已确认结束本场比赛，无法再次提交';

export const useCompetitionProblemDetail = () => {
  const { competitionId, id } = useParams<{ competitionId: string; id: string }>();
  const navigate = useNavigate();
  const [problem, setProblem] = useState<Problem | null>(null);
  const [loading, setLoading] = useState(true);
  const [, setTags] = useState<string[]>([]);
  void setTags;
  const [language, setLanguage] = useState('');
  const [code, setCode] = useState('');
  const [submitLanguageOptions, setSubmitLanguageOptions] = useState<LanguageOption[]>([]);
  const [runResult, setRunResult] = useState<WorkbenchResultData | null>(null);
  const [codeLoading, setCodeLoading] = useState({ test: false, submit: false });
  const [comments, setComments] = useState<Comment[]>([]);
  const [commentLoading, setCommentLoading] = useState(false);
  const [commentContent, setCommentContent] = useState('');
  const [replyTarget, setReplyTarget] = useState<Comment | null>(null);
  const [competition, setCompetition] = useState<Competition | null>(null);
  const [commentSubmitting, setCommentSubmitting] = useState(false);
  const [isCompetitionOpen, setIsCompetitionOpen] = useState(true);
  const [isCompetitionEnd, setIsCompetitionEnd] = useState(false);
  const [isUserCompetitionEnded, setIsUserCompetitionEnded] = useState(false);
  const [submitDisabledReason, setSubmitDisabledReason] = useState('');
  const [competitionStatusLoaded, setCompetitionStatusLoaded] = useState(false);
  const [finishCompetitionLoading, setFinishCompetitionLoading] = useState(false);
  const [finishCompetitionModalOpen, setFinishCompetitionModalOpen] = useState(false);
  const currentSnowflakeIdRef = useRef<string | null>(null);
  const [isEditorFullscreen, setIsEditorFullscreen] = useState(false);
  const [ideSettings, setIdeSettings] = useState<OnlineIdeSettings>({ fontSize: 14, wordWrap: true, theme: 'light' });
  const [showCelebration, setShowCelebration] = useState(false);
  const [activeBottomTab, setActiveBottomTab] = useState<'result' | 'input'>('result');
  const [commentsOpen, setCommentsOpen] = useState(false);
  const [competitionProblems, setCompetitionProblems] = useState<CompetitionProblem[]>([]);
  const [competitionProblemsLoading, setCompetitionProblemsLoading] = useState(false);
  const [mySubmissionsOpen, setMySubmissionsOpen] = useState(false);
  const [mySubmissions, setMySubmissions] = useState<Submission[]>([]);
  const [mySubmissionsLoading, setMySubmissionsLoading] = useState(false);
  const [mySubmissionsPage, setMySubmissionsPage] = useState(1);
  const [mySubmissionsTotal, setMySubmissionsTotal] = useState(0);
  const [currentSubmission, setCurrentSubmission] = useState<Submission | null>(null);
  const [activeExampleTab, setActiveExampleTab] = useState(0);
  const [modifiedExamples, setModifiedExamples] = useState<Record<number, boolean>>({});
  const [exampleInputs, setExampleInputs] = useState<Record<number, string>>({});
  const pendingJudgeMessagesRef = useRef<Record<string, JudgeMessage[]>>({});
  const optimisticCountedSubmissionsRef = useRef<Set<string>>(new Set());
  const loadedCodeStorageKeyRef = useRef<string | null>(null);
  useCompetitionFirstBloodWebSocket(competitionId, !!competitionId);

  const userInfo = getUserInfo();
  const mySubmissionsPageSize = MY_SUBMISSIONS_PAGE_SIZE;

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

  const editorOptions = useMemo(() => ({
    fontSize: ideSettings.fontSize,
    wordWrap: ideSettings.wordWrap ? 'on' : 'off',
  }), [ideSettings]);

  const currentCompetitionProblem = useMemo(() => {
    if (!problem?.id) return undefined;
    return competitionProblems.find((item) => String(item.id) === String(problem.id));
  }, [competitionProblems, problem?.id]);

  useEffect(() => {
    const handleFullscreenChange = () => {
      if (!document.fullscreenElement) setIsEditorFullscreen(false);
    };
    document.addEventListener('fullscreenchange', handleFullscreenChange);
    return () => document.removeEventListener('fullscreenchange', handleFullscreenChange);
  }, []);

  const toggleEditorFullscreen = useCallback(() => {
    if (!isEditorFullscreen) {
      document.documentElement.requestFullscreen();
      setIsEditorFullscreen(true);
    } else {
      document.exitFullscreen();
      setIsEditorFullscreen(false);
    }
  }, [isEditorFullscreen]);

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

  const renderLatex = useCallback((text: string) => {
    text = text.replace(/\$\$([\s\S]+?)\$\$/g, (match, formula) => {
      try { return katex.renderToString(formula.trim(), { displayMode: true, throwOnError: false }); } catch { return match; }
    });
    text = text.replace(/\$([^$\n]+?)\$/g, (match, formula) => {
      try { return katex.renderToString(formula.trim(), { displayMode: false, throwOnError: false }); } catch { return match; }
    });
    return text;
  }, []);

  const renderMarkdown = useCallback((content: string, fallback = '暂无内容') => {
    const raw = content && content.trim() ? content : fallback;
    const withLatex = renderLatex(raw);
    return DOMPurify.sanitize(marked.parse(withLatex) as string);
  }, [renderLatex]);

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
      setIsUserCompetitionEnded(Boolean(finishRes.data));
      if (endRes.code !== 200) {
        setSubmitDisabledReason(COMPETITION_ENDED_MESSAGE);
      } else if (Boolean(finishRes.data)) {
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

  const loadMySubmissions = async (page = 1) => {
    if (!competitionId || !problem?.id || !userInfo?.id) {
      setMySubmissions([]);
      setMySubmissionsTotal(0);
      return;
    }
    setMySubmissionsLoading(true);
    try {
      const params = {
        pageNum: String(page),
        pageSize: String(mySubmissionsPageSize),
        competitionId: String(competitionId),
        userId: String(userInfo.id),
        keyword: String(problem.id),
      };
      const data = await submissionApi.list<Submission[]>(params);
      if (data.code === 200) setMySubmissions(data.data || []);
      const countData = await submissionApi.count({ competitionId: params.competitionId, userId: params.userId, keyword: params.keyword });
      if (countData.code === 200) setMySubmissionsTotal(countData.data || 0);
    } catch {
      toast.error('加载本题提交记录失败');
    } finally {
      setMySubmissionsLoading(false);
    }
  };

  const openMySubmissions = () => {
    setMySubmissionsOpen(true);
    setMySubmissionsPage(1);
    loadMySubmissions(1);
  };

  const formatComments = (list: Comment[] = []): Comment[] =>
    list.map((item) => ({ ...item, children: formatComments(item.subcommentList || []) }));

  const normalizeComment = (comment: Comment): Comment => ({
    ...comment,
    children: formatComments(comment.subcommentList || comment.children || []),
  });

  const addCommentToTree = (list: Comment[], comment: Comment): Comment[] => {
    const nextComment = normalizeComment(comment);
    if (!nextComment.parentId) return [nextComment, ...list];
    return list.map((item) => {
      if (item.id === nextComment.parentId) {
        return { ...item, children: [nextComment, ...(item.children || [])] };
      }
      return { ...item, children: addCommentToTree(item.children || [], nextComment) };
    });
  };

  const removeCommentFromTree = (list: Comment[], commentId: number): Comment[] =>
    list
      .filter((item) => item.id !== commentId)
      .map((item) => ({ ...item, children: removeCommentFromTree(item.children || [], commentId) }));

  const loadComments = async (problemId: number) => {
    setCommentLoading(true);
    try {
      const data = await commentApi.list<Comment[]>(problemId);
      if (data.code === 200) setComments(formatComments(data.data || []));
    } catch {
      toast.error('加载评论失败');
    } finally {
      setCommentLoading(false);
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
    if (problem?.id && !isCompetitionOpen) loadComments(problem.id);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [problem?.id, isCompetitionOpen]);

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
  }, [isOiCompetition, competitionId, problem?.id]);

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
    let cancelled = false;
    const apply = (data: DictData[] | null | undefined) => {
      if (cancelled || !data || !data.length) return;
      const nextOptions = buildSubmitLanguageOptions(data);
      if (!nextOptions.length) return;
      setSubmitLanguageOptions(nextOptions);
      setLanguage((current) =>
        nextOptions.some((item) => item.value === current) ? current : nextOptions[0].value,
      );
    };
    apply(readCachedDict('SUBMIT_LANGUAGE') as DictData[] | null);
    fetchDictWithCache('SUBMIT_LANGUAGE')
      .then((data) => apply(data as DictData[] | null))
      .catch((error) => console.error('加载提交语言字典失败:', error));
    return () => {
      cancelled = true;
    };
  }, []);

  useEffect(() => {
    if (!codeStorageKey) return;
    if (loadedCodeStorageKeyRef.current !== codeStorageKey) return;
    if (typeof code !== 'string') return;
    const timer = window.setTimeout(() => {
      try { localStorage.setItem(codeStorageKey, code); } catch { return; }
    }, 500);
    return () => window.clearTimeout(timer);
  }, [code, codeStorageKey]);

  const currentExample = useMemo(() => {
    if (problem?.examples?.length && activeExampleTab < problem.examples.length) {
      return {
        input: problem.examples[activeExampleTab].input,
        output: problem.examples[activeExampleTab].output,
        index: activeExampleTab,
      };
    }
    return null;
  }, [problem?.examples, activeExampleTab]);

  const normalizeTestText = useCallback((text?: string | null) => (text ?? '').replace(/\r\n/g, '\n').trim(), []);
  const currentTestInput = exampleInputs[activeExampleTab] ?? '';
  const matchedExample = useMemo(() => {
    if (!problem?.examples?.length) return null;
    const normalizedInput = normalizeTestText(currentTestInput);
    return problem.examples.find((example) => normalizeTestText(example.input) === normalizedInput) ?? null;
  }, [currentTestInput, problem?.examples, normalizeTestText]);

  const isCustomTest = useMemo(() => {
    if (!problem?.examples?.length || !currentExample) return false;
    return normalizeTestText(currentTestInput) !== normalizeTestText(currentExample.input);
  }, [currentTestInput, currentExample, problem?.examples?.length, normalizeTestText]);

  useEffect(() => {
    if (problem?.examples?.length) {
      setExampleInputs(
        problem.examples.reduce<Record<number, string>>((acc, example, index) => {
          acc[index] = example.input || '';
          return acc;
        }, {})
      );
      setActiveExampleTab(0);
      setModifiedExamples({});
    } else {
      setExampleInputs({});
      setActiveExampleTab(0);
    }
  }, [problem?.id]);

  const handleTestInputChange = useCallback((value: string) => {
    setExampleInputs((prev) => ({ ...prev, [activeExampleTab]: value }));
    if (currentExample && normalizeTestText(value) !== normalizeTestText(currentExample.input)) {
      setModifiedExamples((prev) => ({ ...prev, [activeExampleTab]: true }));
    } else {
      setModifiedExamples((prev) => ({ ...prev, [activeExampleTab]: false }));
    }
  }, [currentExample, activeExampleTab, normalizeTestText]);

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
    } catch (error: any) {
      setRunResult({ variant: 'error', source: 'test', headline: error?.response?.data?.msg || '测试失败，请稍后重试' });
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
    } catch (error: any) {
      const message = error?.response?.data?.msg || '提交失败，请稍后重试';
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
    } catch (error: any) {
      toast.error(error?.response?.data?.msg || '结束比赛失败');
    } finally {
      setFinishCompetitionLoading(false);
    }
  };

  const handleSubmitComment = async () => {
    if (!commentContent.trim()) { toast('请输入评论内容', { icon: '⚠️' }); return; }
    if (!userInfo?.id) { toast.error('请先登录后再发表评论'); return; }
    setCommentSubmitting(true);
    try {
      const payload = {
        problemId: Number(problem?.id),
        parentId: replyTarget?.id || null,
        content: commentContent.trim(),
      };
      const data = await commentApi.publish<Comment>(payload);
      if (data.code === 200) {
        toast.success('发布成功');
        setCommentContent('');
        setReplyTarget(null);
        if (data.data) setComments((current) => addCommentToTree(current, data.data!));
      } else {
        toast.error(data.msg || '发布失败');
      }
    } catch (error: any) {
      toast.error(error?.response?.data?.msg || '发布失败，请稍后重试');
    } finally {
      setCommentSubmitting(false);
    }
  };

  const handleDeleteComment = async (commentId: number) => {
    try {
      const data = await commentApi.delete(commentId);
      if (data.code === 200) {
        toast.success('删除成功');
        setComments((current) => removeCommentFromTree(current, commentId));
      } else {
        toast.error(data.msg || '删除失败');
      }
    } catch (error: any) {
      toast.error(error?.response?.data?.msg || '删除失败，请稍后重试');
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
    handleTestCode,
    handleSubmitCode,
    handleFinishCompetition,
    handleSubmitComment,
    handleDeleteComment,
    loadMySubmissions,
    openMySubmissions,
  };
};
