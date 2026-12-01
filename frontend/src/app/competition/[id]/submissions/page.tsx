import { Link } from 'react-router-dom';
import { Button, Space } from '@/components';
import { Lock, List as ListIcon, History } from 'lucide-react';
import Select from '@/components/ui/select';
import Input from '@/components/ui/input';
import { JudgeStatusBadge, LanguageBadge } from '@/components/common/status-badge';
import { Table, Empty, EmptyState, Spin, Modal } from '@/components';
import PagePagination from '@/components/common/page-pagination';
import SubmissionDetailDrawer from '@/components/submission/submission-detail-drawer';
import { usePermission } from '@/contexts/PermissionContext';
import { PermissionCode } from '@/constants/permissions';
import { useCompetitionSubmissions, type Submission } from '@/hooks/competition/useCompetitionSubmissions';
import { formatDateTime } from '@/utils/date';

const CompetitionSubmissions: React.FC = () => {
  const {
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
  } = useCompetitionSubmissions();

  const { hasPermission } = usePermission();
  // 与后端 canViewCode 的 submission:view_all 权限对齐；超管/管理员/教师均具备该权限。
  const canViewCode = hasPermission(PermissionCode.SUBMISSION_VIEW_ALL);

  const formatTime = (timeStr: string) => formatDateTime(timeStr);

  const columns = [
    {
      title: '提交ID',
      dataIndex: 'id',
      key: 'id',
      width: 100,
      render: (id: number, record: Submission) =>
        canViewCode ? (
          <button
            type="button"
            onClick={() => openSubmissionDetail(record)}
            className="font-mono transition-colors hover:underline"
            style={{ color: 'var(--gemini-accent-strong)' }}
            title="查看代码详情"
          >
            {id}
          </button>
        ) : (
          <span className="font-mono" style={{ color: 'var(--gemini-text-secondary)' }}>
            {id}
          </span>
        ),
    },
    {
      title: '题目',
      key: 'problem',
      render: (_: any, record: Submission) => (
        <Link
          to={`/competition/${id}/problem/${record.problemId}`}
          className="font-normal transition-colors hover:underline"
          style={{ color: 'var(--gemini-text-primary)' }}
          onMouseEnter={(event) => {
            event.currentTarget.style.color = 'var(--gemini-accent-strong)';
          }}
          onMouseLeave={(event) => {
            event.currentTarget.style.color = 'var(--gemini-text-primary)';
          }}
        >
          #{record.problemId} - {record.problemName || '未知题目'}
        </Link>
      ),
    },
    {
      title: '用户',
      dataIndex: 'userName',
      key: 'userName',
      width: 150,
    },
    {
      title: '语言',
      dataIndex: 'language',
      key: 'language',
      width: 120,
      render: (lang: string) => <LanguageBadge language={lang} />,
    },
    {
      title: '状态',
      dataIndex: 'status',
      key: 'status',
      width: 150,
      render: (status: string) => <JudgeStatusBadge status={status} />,
    },
    ...(competition?.rule === 'IOI' ? [{
      title: '测试点',
      key: 'tests',
      width: 90,
      render: (_: unknown, record: Submission) =>
        record.passCount != null && record.testCount != null
          ? `${record.passCount}/${record.testCount}`
          : '-',
    }] : []),
    {
      title: '时间',
      dataIndex: 'createTime',
      key: 'submitTime',
      width: 180,
      render: (time: string) => formatTime(time),
    },
    {
      title: '运行时间',
      dataIndex: 'time',
      key: 'runTime',
      width: 120,
      render: (ms: number) => ms != null ? `${ms} ms` : '-',
    },
    {
      title: '运行内存',
      dataIndex: 'memory',
      key: 'memory',
      width: 120,
      render: (mem: number) => mem != null ? `${mem} MB` : '-',
    },
  ];

  if (loading && !competition) {
    return (
      <div className="flex items-center justify-center py-24">
        <Spin spinning />
      </div>
    );
  }

  if (!competition) {
    return (
      <div className="flex items-center justify-center py-24">
        <Empty description="比赛不存在" />
      </div>
    );
  }

  return (
    <div
      className="flex w-full min-h-[calc(100vh-1.5rem)] flex-col"
      style={{ backgroundColor: 'transparent', minHeight: 'calc(100vh - 1.5rem)' }}
    >
      <div className="flex w-full flex-1 flex-col">
        {/* 比赛基本信息 - Gemini 风格 */}
        <div className="gemini-card mb-6">
          <div className="flex flex-col lg:flex-row lg:items-start lg:justify-between gap-4">
            <div>
              <h2 className="mb-4 text-2xl font-semibold" style={{ color: 'var(--gemini-text-primary)' }}>{competition.title}</h2>
              <div className="flex flex-wrap items-center gap-x-3 gap-y-1 text-sm">
                <span className="font-semibold" style={{ color: 'var(--gemini-text-primary)' }}>开始时间：</span>
                <span style={{ color: 'var(--gemini-text-secondary)' }}>{formatTime(competition.beginTime)}</span>
                <span className="ml-6 font-semibold" style={{ color: 'var(--gemini-text-primary)' }}>结束时间：</span>
                <span style={{ color: 'var(--gemini-text-secondary)' }}>{formatTime(competition.endTime)}</span>
              </div>
            </div>
            <Link to={`/competition/${id}`}>
              <Button icon={<ListIcon className="w-4 h-4" />}>
                返回比赛详情
              </Button>
            </Link>
          </div>
        </div>

        {/* 提交记录 - Gemini 风格 */}
        {passwordVerified ? (
          <div className="gemini-card flex flex-1 flex-col">
            <div className="flex items-center gap-2 mb-4">
              <History className="w-4 h-4" style={{ color: 'var(--gemini-accent-strong)' }} />
              <span className="font-semibold" style={{ color: 'var(--gemini-text-primary)' }}>比赛提交记录</span>
            </div>
            <div className="mb-4">
              <Space wrap>
                <Select
                  placeholder="状态"
                  value={status}
                  onChange={setStatus}
                  className="w-36"
                  allowClear
                  dropdownWidth={176}
                  options={statusOptions}
                />
                <Select
                  placeholder="语言"
                  value={language}
                  onChange={setLanguage}
                  className="w-36"
                  allowClear
                  dropdownWidth={160}
                  options={languageOptions}
                />
                <Button
                  onClick={resetFilters}
                >
                  重置
                </Button>
              </Space>
            </div>

            {submissions.length === 0 ? (
              <EmptyState icon={<History className="h-12 w-12" />} title="暂无提交记录" />
            ) : (
              <>
                <Table<Submission>
                  columns={columns}
                  dataSource={submissions}
                  loading={loading}
                  rowKey="id"
                />
                <div className="mt-4">
                  <PagePagination
                    current={currentPage}
                    total={total}
                    pageSize={pageSize}
                    onChange={(page) => setCurrentPage(page)}
                    align="end"
                  />
                </div>
              </>
            )}
          </div>
        ) : (
          <div className="gemini-card flex flex-1 items-center justify-center py-12">
            <span style={{ color: 'var(--gemini-text-tertiary)' }}>请输入密码以查看提交记录</span>
          </div>
        )}
      </div>

      {/* 密码验证Modal */}
      <Modal
        title={
          <Space>
            <Lock className="w-4 h-4" />
            <span>请输入比赛密码</span>
          </Space>
        }
        open={passwordModalVisible}
        onOk={handleVerifyPassword}
        onCancel={() => navigate('/competitions')}
        okText="验证"
        cancelText="取消"
        closable={false}
        maskClosable={false}
      >
        <Input.Password
          placeholder="请输入比赛访问密码"
          value={password}
          onChange={(e) => setPassword(e.target.value)}
          onPressEnter={handleVerifyPassword}
          autoFocus
          className="!rounded-full"
        />
      </Modal>

      <SubmissionDetailDrawer
        open={codeDrawerVisible}
        submission={currentSubmission}
        onClose={closeSubmissionDetail}
        problemHref={
          currentSubmission && id
            ? `/competition/${id}/problem/${currentSubmission.problemId}`
            : undefined
        }
      />
    </div>
  );
};

export default CompetitionSubmissions;
