import type { FC } from 'react';
import { Button, Drawer, MetricCard, Table } from '@/components';
import { JudgeStatusBadge, LanguageBadge } from '@/components/common/status-badge';
import PagePagination from '@/components/common/page-pagination';
import SubmissionCodeBlock from '@/components/editor/submission-code-block';
import { ArrowLeft, Clock, HardDrive, Layers } from 'lucide-react';
import dayjs from 'dayjs';
import type { ProblemSubmission as MySubmission } from '@/types/problem';

interface MySubmissionsDrawerProps {
  open: boolean;
  onClose: () => void;
  submissions: MySubmission[];
  loading: boolean;
  page: number;
  total: number;
  pageSize: number;
  onPageChange: (page: number) => void;
  currentSubmission: MySubmission | null;
  onSubmissionChange: (submission: MySubmission | null) => void;
  /** IOI 赛制才展示测试点列：后端对其余比赛会抹掉 passCount/testCount。 */
  showTestcaseColumn?: boolean;
}

/** 题目页「本题我的提交记录」抽屉：列表与提交详情在同一抽屉内切换，题库与比赛题目页共用。 */
const MySubmissionsDrawer: FC<MySubmissionsDrawerProps> = ({
  open,
  onClose,
  submissions,
  loading,
  page,
  total,
  pageSize,
  onPageChange,
  currentSubmission,
  onSubmissionChange,
  showTestcaseColumn = true,
}) => {
  const columns = [
    {
      title: '提交ID',
      dataIndex: 'id',
      key: 'id',
      width: 100,
      render: (submissionId: number, record: MySubmission) => (
        <Button type="link" size="small" onClick={() => onSubmissionChange(record)}>
          {submissionId}
        </Button>
      ),
    },
    {
      title: '语言',
      dataIndex: 'language',
      key: 'language',
      width: 110,
      render: (lang: string) => <LanguageBadge language={lang} />,
    },
    {
      title: '状态',
      dataIndex: 'status',
      key: 'status',
      width: 130,
      render: (status: string) => <JudgeStatusBadge status={status} />,
    },
    ...(showTestcaseColumn ? [{
      title: '测试点',
      key: 'testcase',
      width: 100,
      align: 'center' as const,
      render: (_: unknown, record: MySubmission) =>
        record.testCount != null && record.testCount > 0 ? (
          <span style={{ color: 'var(--gemini-text-secondary)' }}>
            {record.passCount ?? 0}/{record.testCount}
          </span>
        ) : (
          <span style={{ color: 'var(--gemini-text-disabled)' }}>—</span>
        ),
    }] : []),
    {
      title: '提交时间',
      dataIndex: 'createTime',
      key: 'createTime',
      width: 180,
      render: (time: string) => time ? dayjs(time).format('YYYY-MM-DD HH:mm:ss') : '-',
    },
    {
      title: '耗时',
      dataIndex: 'time',
      key: 'time',
      width: 90,
      render: (time?: number | null) => time != null ? `${time} ms` : '-',
    },
    {
      title: '内存',
      dataIndex: 'memory',
      key: 'memory',
      width: 90,
      render: (memory?: number | null) => memory != null ? `${memory} MB` : '-',
    },
  ];

  const handleClose = () => {
    onSubmissionChange(null);
    onClose();
  };

  return (
    <Drawer
      title="本题我的提交记录"
      placement="right"
      width={Math.min(760, typeof window !== 'undefined' ? window.innerWidth : 760)}
      open={open}
      onClose={handleClose}
      destroyOnClose={false}
    >
      {currentSubmission ? (
        <div className="flex flex-col gap-4">
          <div className="flex flex-wrap items-center gap-2">
            <Button icon={<ArrowLeft className="w-4 h-4" />} onClick={() => onSubmissionChange(null)}>
              返回提交列表
            </Button>
            {currentSubmission.language ? <LanguageBadge language={currentSubmission.language} /> : null}
            {currentSubmission.status ? <JudgeStatusBadge status={currentSubmission.status} /> : null}
            <span className="text-sm" style={{ color: 'var(--gemini-text-secondary)' }}>
              {currentSubmission.createTime ? dayjs(currentSubmission.createTime).format('YYYY-MM-DD HH:mm:ss') : '-'}
            </span>
          </div>

          <div className="grid grid-cols-3 gap-3">
            <MetricCard
              icon={<Clock className="w-4 h-4" />}
              label="运行时间"
              value={currentSubmission.time != null ? `${currentSubmission.time} ms` : '暂无'}
            />
            <MetricCard
              icon={<HardDrive className="w-4 h-4" />}
              label="占用内存"
              value={currentSubmission.memory != null ? `${currentSubmission.memory} MB` : '暂无'}
            />
            <MetricCard
              icon={<Layers className="w-4 h-4" />}
              label="通过测试点"
              value={
                currentSubmission.testCount != null && currentSubmission.testCount > 0
                  ? `${currentSubmission.passCount ?? 0} / ${currentSubmission.testCount}`
                  : '暂无'
              }
            />
          </div>

          <SubmissionCodeBlock
            copyPlacement="top-bar"
            language={currentSubmission.language}
            code={currentSubmission.code}
            copySuccessText="代码已复制"
            copyFailText="复制失败，请手动复制"
            maxHeight="50vh"
          />
        </div>
      ) : (
        <>
          <Table<MySubmission>
            columns={columns}
            dataSource={submissions}
            loading={loading}
            rowKey="id"
          />
          <PagePagination
            current={page}
            total={total}
            pageSize={pageSize}
            showQuickJumper={false}
            onChange={onPageChange}
            className="mt-4"
          />
        </>
      )}
    </Drawer>
  );
};

export default MySubmissionsDrawer;
