import { useEffect, useState } from 'react';
import { useParams, useNavigate } from 'react-router-dom';
import toast from 'react-hot-toast';
import { userApi } from '@/lib';
import { getUserInfo, isAuthenticated } from '@/utils/auth';
import type { ApiResponse } from '@/types';

export interface ProfileUser {
  id: number;
  name: string;
  signature?: string;
  avatar?: string;
  submitCount: number;
  passCount: number;
}

export interface SolvedProblem {
  problemId: number;
  problemName?: string;
}

export interface DailySubmission {
  date: string;
  count: number;
}

export interface LearningData {
  userId: number;
  userName: string;
  totalSolved: number;
  totalSubmit: number;
  passRate: number;
  dailySubmissions: DailySubmission[];
  solvedProblems: { problemId: number; title: string; difficulty?: string; tags?: string[] }[];
}

export const useUserProfile = () => {
  const { userId } = useParams<{ userId: string }>();
  const navigate = useNavigate();
  const [user, setUser] = useState<ProfileUser | null>(null);
  const [solvedProblems, setSolvedProblems] = useState<SolvedProblem[]>([]);
  const [loading, setLoading] = useState(true);
  const [learningData, setLearningData] = useState<LearningData | null>(null);
  const [learningLoading, setLearningLoading] = useState(false);
  const [learningDays, setLearningDays] = useState(30);
  const currentUserId = getUserInfo()?.id;
  const isOwnProfile = currentUserId === userId;

  const loadUserData = async () => {
    setLoading(true);
    try {
      const profileData = (await userApi.getById<ProfileUser>(userId)) as ApiResponse<ProfileUser>;
      if (profileData.code === 200) setUser(profileData.data);
      const solvedData = await userApi.getSolvedProblems<SolvedProblem[]>(userId!);
      if (solvedData.code === 200) setSolvedProblems(solvedData.data || []);
    } catch (error) {
      toast.error('加载用户信息失败', { duration: 3000 });
      console.error(error);
    } finally {
      setLoading(false);
    }
  };

  const loadLearningData = async () => {
    setLearningLoading(true);
    try {
      const res = (await userApi.getLearningStats<LearningData>(learningDays)) as ApiResponse<LearningData>;
      if (res.code === 200 && res.data) setLearningData(res.data);
    } catch {
      setLearningData(null);
    } finally {
      setLearningLoading(false);
    }
  };

  useEffect(() => {
    if (!isAuthenticated()) {
      toast.error('请先登录！', { duration: 3000 });
      navigate('/login');
      return;
    }
    loadUserData();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [userId]);

  useEffect(() => {
    if (user && isOwnProfile) loadLearningData();
    else setLearningData(null);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [user, learningDays, isOwnProfile]);

  return {
    user,
    solvedProblems,
    loading,
    learningData,
    learningLoading,
    learningDays,
    setLearningDays,
    isOwnProfile,
  };
};
