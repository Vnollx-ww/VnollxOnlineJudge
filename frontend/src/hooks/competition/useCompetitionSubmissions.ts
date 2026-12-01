import { useEffect, useState, type ReactNode } from 'react';
import { useParams, useNavigate } from 'react-router-dom';
import toast from 'react-hot-toast';
import { competitionApi, dictApi, submissionApi } from '@/lib';
import { isAuthenticated } from '@/utils/auth';
import { renderLanguageFilterLabel, renderStatusFilterLabel } from '@/constants/filter-options';
import { useCompetitionFirstBloodWebSocket } from '@/hooks/competition/useCompetitionFirstBloodWebSocket';

export interface Competition {
  id: number;
  title: string;
  beginTime: string;
  endTime: string;
  needPassword: boolean;
  rule?: string;
}

export interface Submission {
  id: number;
  problemId: number;
  problemName?: string;
  userName: string;
  language: string;
  status: string;
  createTime: string;
  time?: number;
  memory?: number;
  passCount?: number | null;
  testCount?: number | null;
  /** 超管/有 submission:view_all 权限时由后端返回；普通选手为 null。 */
  code?: string;
}

interface DictData {
  dictLabel: string;
  dictValue: string;
}

export const COMPETITION_SUBMISSIONS_PAGE_SIZE = 10;

export const useCompetitionSubmissions = () => {
  const { id } = useParams<{ id: string }>();
  const navigate = useNavigate();
  const [competition, setCompetition] = useState<Competition | null>(null);
  const [submissions, setSubmissions] = useState<Submission[]>([]);
  const [loading, setLoading] = useState(true);
  const [passwordModalVisible, setPasswordModalVisible] = useState(false);
  const [password, setPassword] = useState('');
  const [passwordVerified, setPasswordVerified] = useState(false);
  const [currentPage, setCurrentPage] = useState(1);
  const [total, setTotal] = useState(0);
  const [status, setStatus] = useState<string | null>(null);
  const [language, setLanguage] = useState<string | null>(null);
  const [statusOptions, setStatusOptions] = useState<{ value: string; label: ReactNode }[]>([]);
  const [languageOptions, setLanguageOptions] = useState<{ value: string; label: ReactNode }[]>([]);
  const [codeDrawerVisible, setCodeDrawerVisible] = useState(false);
  const [currentSubmission, setCurrentSubmission] = useState<Submission | null>(null);
  useCompetitionFirstBloodWebSocket(id, passwordVerified);

  const pageSize = COMPETITION_SUBMISSIONS_PAGE_SIZE;

  const loadDictOptions = async () => {
    try {
      const [statusRes, languageRes] = await Promise.all([
        dictApi.listData<DictData[]>('JUDGE_RESULT_STATUS'),
        dictApi.listData<DictData[]>('SUBMIT_LANGUAGE'),
      ]);
      if (statusRes.code === 200) {
        setStatusOptions(
          ((statusRes.data || []) as DictData[]).map((item) => ({
            value: item.dictValue,
            label: renderStatusFilterLabel(item.dictLabel),
          })),
        );
      }
      if (languageRes.code === 200) {
        setLanguageOptions(
          ((languageRes.data || []) as DictData[]).map((item) => ({
            value: item.dictLabel,
            label: renderLanguageFilterLabel(item.dictLabel),
          })),
        );
      }
    } catch (error) {
      console.error('加载提交筛选字典失败:', error);
    }
  };

  const loadCompetition = async () => {
    try {
      const data = await competitionApi.get<Competition>(id);
      if (data.code === 200 && data.data) {
        setCompetition(data.data);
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
      toast.error(error.response?.data?.msg || error.message || '密码验证失败');
    }
  };

  const loadSubmissions = async (page: number) => {
    setLoading(true);
    try {
      const params: Record<string, string> = {
        pageNum: String(page),
        pageSize: String(pageSize),
        competitionId: id!,
      };
      if (status) params.status = status;
      if (language) params.language = language;
      const data = await submissionApi.list<Submission[]>(params);
      if (data.code === 200) setSubmissions(data.data || []);

      const countParams: Record<string, string> = { competitionId: id! };
      if (status) countParams.status = status;
      if (language) countParams.language = language;
      const countData = await submissionApi.count(countParams);
      if (countData.code === 200) setTotal(countData.data || 0);
    } catch (error: any) {
      if (error.response?.status === 401) {
        toast.error('请先登录！');
        navigate('/login');
      } else {
        toast.error('加载提交记录失败');
      }
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    loadDictOptions();
    loadCompetition();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [id, navigate]);

  useEffect(() => {
    if (competition) void checkPassword();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [competition]);

  useEffect(() => {
    if (passwordVerified && competition) loadSubmissions(1);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [passwordVerified, competition]);

  useEffect(() => {
    if (passwordVerified) loadSubmissions(currentPage);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [currentPage, status, language]);

  const resetFilters = () => {
    setStatus(null);
    setLanguage(null);
  };

  const openSubmissionDetail = (record: Submission) => {
    setCurrentSubmission(record);
    setCodeDrawerVisible(true);
  };

  const closeSubmissionDetail = () => {
    setCodeDrawerVisible(false);
    setCurrentSubmission(null);
  };

  return {
    id,
    navigate,
    competition,
    submissions,
    loading,
    passwordModalVisible,
    password,
    setPassword,
    passwordVerified,
    currentPage,
    setCurrentPage,
    total,
    pageSize,
    status,
    setStatus,
    language,
    setLanguage,
    statusOptions,
    languageOptions,
    handleVerifyPassword,
    resetFilters,
    codeDrawerVisible,
    currentSubmission,
    openSubmissionDetail,
    closeSubmissionDetail,
  };
};
