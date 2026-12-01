import { FileText } from 'lucide-react';
import Select from '@/components/ui/select';
import Input from '@/components/ui/input';
import PageSurface from '@/components/common/page-surface';
import PagePagination from '@/components/common/page-pagination';
import { JudgeStatusBadge, LanguageBadge } from '@/components/common/status-badge';
import SubmissionDetailDrawer from '@/components/submission/submission-detail-drawer';
import { formatDateTime } from '@/utils/date';
import { Button, Switch, Table, EmptyState } from '@/components';
import { useSubmissions, type Submission } from '@/hooks/submission/useSubmissions';

const Submissions: React.FC = () => {
  const {
    submissions,
    loading,
    currentPage,
    total,
    pageSize,
    problemId,
    setProblemId,
    status,
    setStatus,
    language,
    setLanguage,
    statusOptions,
    languageOptions,
    onlyMine,
    setOnlyMine,
    codeDrawerVisible,
    currentSubmission,
    handlePageChange,
    resetFilters,
    openSubmissionDetail,
    closeSubmissionDetail,
    navigate,
  } = useSubmissions();

  const columns = [
    {
      title: '提交ID',
      dataIndex: 'id',
      key: 'id',
      width: 100,
      render: (id: number, record: Submission) => (
          <button
              onClick={() => openSubmissionDetail(record)}
              className="font-mono transition-colors hover:underline"
              style={{ color: 'var(--gemini-accent-strong)' }}
          >
            {id}
          </button>
      ),
    },
    {
      title: '题目',
      key: 'problem',
      render: (_: unknown, record: Submission) => (
          <button
              onClick={() => navigate(`/problem/${record.problemId}`)}
              className="text-left transition-colors"
              style={{ color: 'var(--gemini-text-primary)' }}
              onMouseEnter={(e) => e.currentTarget.style.color = 'var(--gemini-accent-strong)'}
              onMouseLeave={(e) => e.currentTarget.style.color = 'var(--gemini-text-primary)'}
          >
            #{record.problemId} - {record.problemName || '未知题目'}
          </button>
      ),
    },
    {
      title: '用户',
      dataIndex: 'userName',
      key: 'userName',
      width: 150,
      render: (name: string) => <span style={{ color: 'var(--gemini-text-secondary)' }}>{name}</span>,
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
    {
      title: '测试点',
      key: 'testcase',
      width: 100,
      align: 'center' as const,
      render: (_: unknown, record: Submission) =>
        record.testCount != null && record.testCount > 0 ? (
          <span style={{ color: 'var(--gemini-text-secondary)' }}>
            {record.passCount ?? 0}/{record.testCount}
          </span>
        ) : (
          <span style={{ color: 'var(--gemini-text-disabled)' }}>—</span>
        ),
    },
    {
      title: '时间',
      dataIndex: 'createTime',
      key: 'submitTime',
      width: 180,
      render: (time: string) => {
        if (!time) return '-';
        return <span className="text-sm" style={{ color: 'var(--gemini-text-disabled)' }}>{formatDateTime(time)}</span>;
      },
    },
    {
      title: '运行时间',
      dataIndex: 'time',
      key: 'runTime',
      width: 120,
      align: 'center' as const,
      render: (ms: number | null) => (
          <span style={{ color: 'var(--gemini-text-secondary)' }}>{ms != null ? `${ms} ms` : '-'}</span>
      ),
    },
    {
      title: '运行内存',
      dataIndex: 'memory',
      key: 'memory',
      width: 120,
      align: 'center' as const,
      render: (mem: number | null) => (
          <span style={{ color: 'var(--gemini-text-secondary)' }}>{mem != null ? `${mem} MB` : '-'}</span>
      ),
    },
  ];

  return (
      <div className="space-y-6">
        <PageSurface title="提交记录">
          <div className="flex flex-row items-center justify-between gap-4 mb-6 overflow-visible pb-1">
            <div className="flex flex-none flex-row items-center gap-3">
              <Input
                  placeholder="题目标题或ID"
                  value={problemId}
                  onChange={(e) => setProblemId(e.target.value)}
                  className="w-40"
              />
              <Select
                  placeholder="状态"
                  value={status}
                  onChange={setStatus}
                  className="w-40"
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
            </div>
            <div className="flex shrink-0 items-center gap-3">
              <Button
                  onClick={resetFilters}
              >
                重置
              </Button>
              <span className="text-sm" style={{ color: 'var(--gemini-text-secondary)' }}>仅看自己</span>
              <Switch checked={onlyMine} onChange={setOnlyMine} />
            </div>
          </div>

          <Table<Submission>
              columns={columns}
              dataSource={submissions}
              loading={loading}
              rowKey="id"
              empty={<EmptyState icon={<FileText className="h-12 w-12" />} title="暂无提交记录" />}
          />

          <PagePagination
              current={currentPage}
              total={total}
              pageSize={pageSize}
              onChange={handlePageChange}
              className="mt-6"
          />
        </PageSurface>

        {/* 详情与代码抽屉 */}
        <SubmissionDetailDrawer
            open={codeDrawerVisible}
            submission={currentSubmission}
            onClose={closeSubmissionDetail}
            problemHref={currentSubmission ? `/problem/${currentSubmission.problemId}` : undefined}
        />
      </div>
  );
};

export default Submissions;
