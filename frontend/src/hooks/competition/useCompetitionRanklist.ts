import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import { useParams, useNavigate, useLocation } from 'react-router-dom';
import toast from 'react-hot-toast';
import dayjs from 'dayjs';
import { competitionApi } from '@/lib';
import { isAuthenticated } from '@/utils/auth';
import { useCompetitionFirstBloodWebSocket } from '@/hooks/competition/useCompetitionFirstBloodWebSocket';

export interface Competition {
  id: number;
  title: string;
  beginTime: string;
  endTime: string;
  needPassword: boolean;
  rule?: 'ACM' | 'OI' | string;
}

export interface TeamMember {
  userId: number;
  userName: string;
  realName?: string;
}

export interface Problem {
  id: number;
  title: string;
  label?: string;
  passCount?: number;
  submitCount?: number;
}

export interface ProblemResult {
  problemId: number;
  solved: boolean;
  firstSolve: boolean;
  wrongCount: number;
  solveMinutes?: number;
  solveTime?: string;
  score?: number;
  maxScore?: number;
  submitted?: boolean;
}

export interface SubmissionRank {
  id: number;
  problemId: number;
  problemLabel?: string;
  status?: string;
  /** AC / WA / PENDING（等待评测）/ JUDGING（评测中）/ SAVED（OI 已保存） */
  result: 'AC' | 'WA' | 'PENDING' | 'JUDGING' | 'SAVED' | string;
  submitTime?: string;
  submitMinutes: number;
  displayTime: string;
  /** OI/IOI：本次提交按通过测试点比例折算的得分。 */
  score?: number;
  /** OI/IOI：本次提交通过/总测试点。 */
  passCount?: number | null;
  testCount?: number | null;
}

export interface RankUser {
  id: number;
  name: string;
  type?: string;
  members?: TeamMember[];
  passCount: number;
  penaltyTime: number;
  problems?: ProblemResult[];
  submissions?: SubmissionRank[];
}

export type ProblemHeader = Problem & { color: string; label: string; stat: string };

export const balloonColors = [
  '#965441', '#D79BBE', '#B7D8CF', '#6B941F', '#B4B7D9', '#8CD1D1',
  '#D95B9A', '#EED2C5', '#9A78DB', '#EAEBCC', '#9D7FE0', '#EEAB9C', '#2143B8',
];

const isProblemSame = (a: Problem, b: Problem) =>
  a.id === b.id &&
  a.title === b.title &&
  a.label === b.label &&
  (a.passCount || 0) === (b.passCount || 0) &&
  (a.submitCount || 0) === (b.submitCount || 0);

const isProblemResultSame = (a?: ProblemResult, b?: ProblemResult) => {
  if (a === b) return true;
  if (!a || !b) return false;
  return (
    a.problemId === b.problemId &&
    a.solved === b.solved &&
    a.firstSolve === b.firstSolve &&
    (a.wrongCount || 0) === (b.wrongCount || 0) &&
    (a.solveMinutes || 0) === (b.solveMinutes || 0) &&
    a.solveTime === b.solveTime &&
    (a.score || 0) === (b.score || 0) &&
    (a.maxScore || 0) === (b.maxScore || 0) &&
    Boolean(a.submitted) === Boolean(b.submitted)
  );
};

const isTeamMemberSame = (a?: TeamMember, b?: TeamMember) => {
  if (a === b) return true;
  if (!a || !b) return false;
  return a.userId === b.userId && a.userName === b.userName && a.realName === b.realName;
};

const isUserSame = (a: RankUser, b: RankUser) => {
  if (
    a.id !== b.id ||
    a.name !== b.name ||
    a.type !== b.type ||
    (a.passCount || 0) !== (b.passCount || 0) ||
    (a.penaltyTime || 0) !== (b.penaltyTime || 0)
  ) {
    return false;
  }
  const aProblems = a.problems || [];
  const bProblems = b.problems || [];
  if (aProblems.length !== bProblems.length) return false;
  for (let i = 0; i < aProblems.length; i += 1) {
    if (!isProblemResultSame(aProblems[i], bProblems[i])) return false;
  }
  const aMembers = a.members || [];
  const bMembers = b.members || [];
  if (aMembers.length !== bMembers.length) return false;
  for (let i = 0; i < aMembers.length; i += 1) {
    if (!isTeamMemberSame(aMembers[i], bMembers[i])) return false;
  }
  return true;
};

export const getUserKey = (user: RankUser) => String(user.id ?? user.name);

const hasCompetitionEnded = (competition: Competition) => {
  const endTime = dayjs(competition.endTime).valueOf();
  return Number.isFinite(endTime) && Date.now() >= endTime;
};

export const useCompetitionRanklist = () => {
  const { id } = useParams<{ id: string }>();
  const navigate = useNavigate();
  const location = useLocation();
  const [competition, setCompetition] = useState<Competition | null>(null);
  const [users, setUsers] = useState<RankUser[]>([]);
  const [problems, setProblems] = useState<Problem[]>([]);
  const [loading, setLoading] = useState(true);
  const [passwordModalVisible, setPasswordModalVisible] = useState(false);
  const [password, setPassword] = useState('');
  const [passwordVerified, setPasswordVerified] = useState(false);
  const [expandedUserKeys, setExpandedUserKeys] = useState<Set<string>>(() => new Set());
  const [ranklistSubmissions, setRanklistSubmissions] = useState<Record<string, SubmissionRank[]>>({});
  const [loadingSubmissionKeys, setLoadingSubmissionKeys] = useState<Set<string>>(() => new Set());
  useCompetitionFirstBloodWebSocket(id, passwordVerified);

  const returnTo =
    typeof (location.state as any)?.returnTo === 'string' &&
    (location.state as any).returnTo.startsWith(`/competition/${id}/problem/`)
      ? (location.state as any).returnTo
      : `/competition/${id}`;

  const loadCompetition = async () => {
    if (!id) {
      setLoading(false);
      return;
    }
    try {
      const data = await competitionApi.get<Competition>(id);
      if (data.code === 200 && data.data) {
        const c = data.data;
        setCompetition({
          id: Number(c.id),
          title: c.title,
          beginTime: c.beginTime,
          endTime: c.endTime,
          needPassword: Boolean(c.needPassword),
          rule: c.rule,
        });
      } else {
        toast.error(data.msg || '比赛不存在');
        navigate('/competitions');
      }
    } catch {
      toast.error('加载比赛信息失败');
    } finally {
      setLoading(false);
    }
  };

  const checkPassword = async () => {
    if (!competition) return;
    if (!competition.needPassword) {
      setPasswordVerified(true);
      return;
    }
    if (!isAuthenticated()) {
      setPasswordVerified(false);
      navigate('/login');
      return;
    }
    try {
      const data = await competitionApi.access(id);
      if (data.code === 200 && data.data) {
        setPasswordVerified(true);
      } else {
        setPasswordVerified(false);
        setPasswordModalVisible(true);
      }
    } catch {
      setPasswordVerified(false);
      setPasswordModalVisible(true);
    }
  };

  const handleVerifyPassword = async () => {
    try {
      const data = await competitionApi.confirm(id, password);
      if (data.code === 200) {
        toast.success('密码验证成功');
        setPasswordVerified(true);
        setPasswordModalVisible(false);
      } else {
        toast.error(data.msg || '密码错误');
      }
    } catch (error: any) {
      const errorMsg = error.response?.data?.msg || error.message || '密码验证失败';
      toast.error(errorMsg);
    }
  };

  const ranklistSubmissionsRef = useRef(ranklistSubmissions);
  ranklistSubmissionsRef.current = ranklistSubmissions;
  const loadingSubmissionKeysRef = useRef(loadingSubmissionKeys);
  loadingSubmissionKeysRef.current = loadingSubmissionKeys;
  /** 后端返回的榜单异步状态：OI 是否已结算、该比赛仍有多少提交在等待/评测中。 */
  const ranklistMetaRef = useRef({ loaded: false, settled: false, pendingCount: 0 });

  const loadRanklist = async (showLoading = true) => {
    if (showLoading) setLoading(true);
    try {
      const data = await competitionApi.ranklistDetail<{
        problems: Problem[];
        users: RankUser[];
        settled?: boolean;
        pendingCount?: number;
      }>(id);
      if (data.code === 200) {
        ranklistMetaRef.current = {
          loaded: true,
          settled: Boolean(data.data?.settled),
          pendingCount: Number(data.data?.pendingCount ?? 0),
        };
        const nextProblems: Problem[] = data.data?.problems || [];
        const nextUsers: RankUser[] = data.data?.users || [];
        setProblems((prev) => {
          if (prev.length === nextProblems.length) {
            const same = prev.every((p, i) => isProblemSame(p, nextProblems[i]));
            if (same) return prev;
          }
          return nextProblems;
        });
        setUsers((prev) => {
          if (prev.length !== nextUsers.length) return nextUsers;
          let changed = false;
          const merged = nextUsers.map((u, i) => {
            if (isUserSame(prev[i], u)) return prev[i];
            changed = true;
            return u;
          });
          return changed ? merged : prev;
        });
      }
    } catch {
      toast.error('加载排行榜失败');
    } finally {
      if (showLoading) setLoading(false);
    }
  };

  useEffect(() => {
    loadCompetition();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [id]);

  useEffect(() => {
    if (competition) void checkPassword();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [competition]);

  useEffect(() => {
    if (passwordVerified && competition) loadRanklist();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [passwordVerified, competition]);

  useEffect(() => {
    if (!passwordVerified || !competition) return;
    let cancelled = false;
    let timer: ReturnType<typeof setTimeout> | null = null;

    // 比赛结束后榜单仍会变化：ACM 尾单继续判题，OI 在结束后才开始统一结算。
    // 只有在“没有等待/评测中的提交，且（非 OI 或已结算）”时才停止轮询。
    const shouldKeepPolling = () => {
      const meta = ranklistMetaRef.current;
      if (!meta.loaded) return true;
      if (!hasCompetitionEnded(competition)) return true;
      if (meta.pendingCount > 0) return true;
      return competition.rule === 'OI' && !meta.settled;
    };

    const scheduleNext = () => {
      // 进行中 15s 一次；结束后放慢到 30s，等待尾单判题 / OI 结算完成
      const delay = hasCompetitionEnded(competition) ? 30000 : 15000;
      timer = window.setTimeout(() => {
        if (cancelled || !shouldKeepPolling()) return;
        // 页面在后台时不发请求，只保留定时器等切回前台
        if (document.visibilityState === 'hidden') {
          scheduleNext();
          return;
        }
        loadRanklist(false);
        scheduleNext();
      }, delay);
    };

    const handleVisibilityChange = () => {
      if (cancelled || document.visibilityState !== 'visible' || !shouldKeepPolling()) return;
      loadRanklist(false);
    };

    document.addEventListener('visibilitychange', handleVisibilityChange);
    scheduleNext();
    return () => {
      cancelled = true;
      if (timer) window.clearTimeout(timer);
      document.removeEventListener('visibilitychange', handleVisibilityChange);
    };
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [passwordVerified, competition, id]);

  const problemHeaders = useMemo<ProblemHeader[]>(
    () =>
      problems.map((problem, index) => ({
        ...problem,
        label: problem.label || String.fromCharCode(65 + index),
        color: balloonColors[index % balloonColors.length],
        stat: `${problem.passCount || 0}/${problem.submitCount || 0}`,
      })),
    [problems],
  );

  // OI 与 IOI 都按得分展示：不显示罚时列，题目格显示分数
  const isOiCompetition = competition?.rule === 'OI' || competition?.rule === 'IOI';
  const fixedColumnsWidth = isOiCompetition ? 435 : 515;
  const problemColumnWidth = 90;
  const problemColumnsWidth = problemHeaders.length * problemColumnWidth;
  const ranklistTableWidth = fixedColumnsWidth + problemColumnsWidth;

  const loadRanklistSubmissions = useCallback(
    async (user: RankUser) => {
      const userKey = getUserKey(user);
      if (ranklistSubmissionsRef.current[userKey] || loadingSubmissionKeysRef.current.has(userKey)) return;
      if (!user.id) {
        toast.error('该排行榜行缺少用户/队伍 ID，无法加载提交记录');
        return;
      }
      setLoadingSubmissionKeys((current) => new Set(current).add(userKey));
      try {
        const data = await competitionApi.ranklistSubmissions<SubmissionRank[]>(id, user.id);
        if (data.code === 200) {
          setRanklistSubmissions((current) => ({ ...current, [userKey]: data.data || [] }));
        }
      } catch (error: any) {
        toast.error(error.response?.data?.msg || '加载提交记录失败');
      } finally {
        setLoadingSubmissionKeys((current) => {
          const next = new Set(current);
          next.delete(userKey);
          return next;
        });
      }
    },
    [id],
  );

  const handleToggleRow = useCallback(
    (user: RankUser) => {
      const userKey = getUserKey(user);
      setExpandedUserKeys((current) => {
        const next = new Set(current);
        if (next.has(userKey)) {
          next.delete(userKey);
        } else {
          next.add(userKey);
          loadRanklistSubmissions(user);
        }
        return next;
      });
    },
    [loadRanklistSubmissions],
  );

  return {
    id,
    navigate,
    competition,
    users,
    problems,
    loading,
    passwordModalVisible,
    password,
    setPassword,
    passwordVerified,
    expandedUserKeys,
    ranklistSubmissions,
    loadingSubmissionKeys,
    handleVerifyPassword,
    problemHeaders,
    ranklistTableWidth,
    isOiCompetition,
    handleToggleRow,
    returnTo,
    cancelPasswordModal: () => navigate(-1),
  };
};
