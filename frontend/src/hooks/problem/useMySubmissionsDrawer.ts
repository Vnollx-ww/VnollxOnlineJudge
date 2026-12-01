import { useState } from 'react';
import toast from 'react-hot-toast';
import { submissionApi } from '@/lib';
import type { ProblemSubmission } from '@/types/problem';

export const MY_SUBMISSIONS_PAGE_SIZE = 10;

interface UseMySubmissionsDrawerOptions {
  problemId?: number | string | null;
  userId?: number | string | null;
  /** 普通题库传 0，比赛传比赛 ID；为空时不加载。 */
  competitionId?: string | number | null;
}

/** 本题我的提交记录：列表分页与抽屉开关，题库与比赛题目页共用。 */
export const useMySubmissionsDrawer = ({
  problemId,
  userId,
  competitionId,
}: UseMySubmissionsDrawerOptions) => {
  const [mySubmissionsOpen, setMySubmissionsOpen] = useState(false);
  const [mySubmissions, setMySubmissions] = useState<ProblemSubmission[]>([]);
  const [mySubmissionsLoading, setMySubmissionsLoading] = useState(false);
  const [mySubmissionsPage, setMySubmissionsPage] = useState(1);
  const [mySubmissionsTotal, setMySubmissionsTotal] = useState(0);
  const [currentSubmission, setCurrentSubmission] = useState<ProblemSubmission | null>(null);

  const loadMySubmissions = async (page = 1) => {
    if (!problemId || !userId || competitionId == null || competitionId === '') {
      setMySubmissions([]);
      setMySubmissionsTotal(0);
      return;
    }
    setMySubmissionsLoading(true);
    try {
      const params = {
        pageNum: String(page),
        pageSize: String(MY_SUBMISSIONS_PAGE_SIZE),
        competitionId: String(competitionId),
        userId: String(userId),
        keyword: String(problemId),
      };
      const data = await submissionApi.list<ProblemSubmission[]>(params);
      if (data.code === 200) setMySubmissions(data.data || []);
      const countData = await submissionApi.count({
        competitionId: params.competitionId,
        userId: params.userId,
        keyword: params.keyword,
      });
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

  return {
    mySubmissionsOpen,
    setMySubmissionsOpen,
    mySubmissions,
    mySubmissionsLoading,
    mySubmissionsPage,
    setMySubmissionsPage,
    mySubmissionsTotal,
    mySubmissionsPageSize: MY_SUBMISSIONS_PAGE_SIZE,
    currentSubmission,
    setCurrentSubmission,
    openMySubmissions,
    loadMySubmissions,
  };
};
