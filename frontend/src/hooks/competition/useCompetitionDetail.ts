import { useEffect, useState } from 'react';
import type { MouseEvent } from 'react';
import { useParams, useNavigate } from 'react-router-dom';
import toast from 'react-hot-toast';
import dayjs from 'dayjs';
import { competitionApi } from '@/lib';
import { isAuthenticated } from '@/utils/auth';
import { formatDateTimeShort, getCompetitionStatus } from '@/utils/date';
import { useCompetitionFirstBloodWebSocket } from '@/hooks/competition/useCompetitionFirstBloodWebSocket';

export interface Competition {
  id: number;
  title: string;
  description?: string;
  beginTime: string;
  endTime: string;
  needPassword: boolean;
  rule?: 'ACM' | 'OI' | string;
}

export interface CompetitionProblem {
  id: number;
  title: string;
  submitCount: number;
  passCount: number;
  isSolved?: boolean | null;
  isSaved?: boolean | null;
}

export interface Countdown {
  days: number;
  hours: number;
  minutes: number;
  seconds: number;
}

const calculateTimeRemaining = (diff: number): Countdown => {
  const days = Math.floor(diff / (1000 * 60 * 60 * 24));
  const hours = Math.floor((diff % (1000 * 60 * 60 * 24)) / (1000 * 60 * 60));
  const minutes = Math.floor((diff % (1000 * 60 * 60)) / (1000 * 60));
  const seconds = Math.floor((diff % (1000 * 60)) / 1000);
  return { days, hours, minutes, seconds };
};

export const formatCompetitionDetailTime = (timeStr: string) => formatDateTimeShort(timeStr);

export const useCompetitionDetail = () => {
  const { id } = useParams<{ id: string }>();
  const navigate = useNavigate();
  const [competition, setCompetition] = useState<Competition | null>(null);
  const [problems, setProblems] = useState<CompetitionProblem[]>([]);
  const [loading, setLoading] = useState(true);
  const [problemsLoading, setProblemsLoading] = useState(false);
  const [passwordModalVisible, setPasswordModalVisible] = useState(false);
  const [password, setPassword] = useState('');
  const [passwordVerified, setPasswordVerified] = useState(false);
  const [countdown, setCountdown] = useState<Countdown | null>(null);
  const [status, setStatus] = useState('');
  const [isUserCompetitionEnded, setIsUserCompetitionEnded] = useState(false);
  const [finishStatusLoaded, setFinishStatusLoaded] = useState(false);
  const [finishCompetitionLoading, setFinishCompetitionLoading] = useState(false);
  const [finishCompetitionModalOpen, setFinishCompetitionModalOpen] = useState(false);
  useCompetitionFirstBloodWebSocket(id, passwordVerified);

  const loadCompetition = async () => {
    try {
      const data = await competitionApi.list<Competition[]>();
      if (data.code === 200) {
        const comp = data.data.find((c: Competition) => c.id.toString() === id);
        if (comp) setCompetition(comp);
        else {
          toast.error('比赛不存在');
          navigate('/competitions');
        }
      }
    } catch (error: any) {
      if (error.response?.status === 401) {
        toast.error('请先登录！');
        navigate('/login');
      } else {
        toast.error('加载比赛信息失败');
        console.error(error);
      }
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
      console.error(error);
    }
  };

  const loadProblems = async () => {
    setProblems([]);
    setProblemsLoading(true);
    try {
      const data = await competitionApi.listProblem<CompetitionProblem[]>(id);
      if (data.code === 200) setProblems(data.data || []);
    } catch (error: any) {
      if (error.response?.status === 401) {
        toast.error('请先登录！');
        navigate('/login');
      } else {
        toast.error(error?.response?.data?.msg || '加载题目列表失败');
        console.error(error);
      }
    } finally {
      setProblemsLoading(false);
    }
  };

  const loadFinishStatus = async () => {
    if (!id) return;
    setFinishStatusLoaded(false);
    try {
      const data = await competitionApi.finishStatus<boolean>(id);
      if (data.code === 200) setIsUserCompetitionEnded(Boolean(data.data));
    } catch {
      setIsUserCompetitionEnded(false);
    } finally {
      setFinishStatusLoaded(true);
    }
  };

  const handleFinishCompetition = async () => {
    if (!id) return;
    setFinishCompetitionLoading(true);
    try {
      const data = await competitionApi.finish(id);
      if (data.code === 200) {
        setIsUserCompetitionEnded(true);
        setFinishCompetitionModalOpen(false);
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

  const handleOpenProblem = (problemId: number, event?: MouseEvent<HTMLButtonElement>) => {
    const problemUrl = `/competition/${id}/problem/${problemId}`;
    if (event?.ctrlKey) {
      window.open(problemUrl, '_blank', 'noopener,noreferrer');
      return;
    }
    navigate(problemUrl);
  };

  const updateCountdown = () => {
    if (!competition) return;
    const now = dayjs();
    const beginTime = dayjs(competition.beginTime);
    const endTime = dayjs(competition.endTime);
    const nextStatus = getCompetitionStatus(competition.beginTime, competition.endTime, now);
    setStatus(nextStatus);
    if (nextStatus === 'upcoming') {
      setCountdown(calculateTimeRemaining(beginTime.valueOf() - now.valueOf()));
    } else if (nextStatus === 'running') {
      setCountdown(calculateTimeRemaining(endTime.valueOf() - now.valueOf()));
    } else {
      setCountdown(null);
    }
  };

  useEffect(() => {
    if (!isAuthenticated()) {
      toast.error('请先登录！');
      navigate('/login');
      return;
    }
    loadCompetition();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [id]);

  useEffect(() => {
    if (competition) {
      void checkPassword();
      updateCountdown();
      loadFinishStatus();
      const timer = setInterval(updateCountdown, 1000);
      return () => clearInterval(timer);
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [competition]);

  useEffect(() => {
    if (passwordVerified && competition) loadProblems();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [passwordVerified, competition]);

  return {
    id,
    navigate,
    competition,
    problems,
    loading,
    problemsLoading,
    passwordModalVisible,
    password,
    setPassword,
    passwordVerified,
    countdown,
    status,
    isUserCompetitionEnded,
    finishStatusLoaded,
    finishCompetitionLoading,
    finishCompetitionModalOpen,
    setFinishCompetitionModalOpen,
    handleVerifyPassword,
    handleFinishCompetition,
    handleOpenProblem,
  };
};
