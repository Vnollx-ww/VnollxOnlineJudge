import type { FC } from 'react';
import { Link } from 'react-router-dom';
import { AlertCircle, Clock, HardDrive, Layers } from 'lucide-react';
import { Drawer } from '@/components';
import SubmissionCodeBlock from '@/components/editor/submission-code-block';
import MetricCard from '@/components/common/metric-card';
import { JudgeStatusBadge, LanguageBadge } from '@/components/common/status-badge';
import { formatDateTime } from '@/utils/date';

/** 提交详情抽屉所需的最小字段，普通提交与比赛提交均可直接传入。 */
export interface SubmissionDetail {
  id: number;
  problemId: number;
  problemName?: string | null;
  userName?: string | null;
  language?: string;
  status: string;
  time?: number | null;
  memory?: number | null;
  createTime?: string;
  code?: string;
  errorInfo?: string;
  passCount?: number | null;
  testCount?: number | null;
  snowflakeId?: string;
}

interface SubmissionDetailDrawerProps {
  open: boolean;
  submission: SubmissionDetail | null;
  onClose: () => void;
  /** 题目链接；普通题库为 /problem/:id，比赛为 /competition/:id/problem/:problemId。 */
  problemHref?: string;
}

/** 提交详情抽屉：展示提交指标、错误信息与源代码，题库与比赛提交记录共用。 */
const SubmissionDetailDrawer: FC<SubmissionDetailDrawerProps> = ({
  open,
  submission,
  onClose,
  problemHref,
}) => {
  const problemTitle = submission?.problemName || `题目 #${submission?.problemId ?? ''}`;

  return (
    <Drawer
      title={`提交详情 #${submission?.id ?? ''}`}
      placement="right"
      width={Math.min(760, typeof window !== 'undefined' ? window.innerWidth : 760)}
      open={open}
      onClose={onClose}
    >
      <div className="flex min-h-full flex-col gap-5">
        {submission && (
          <>
            <div className="flex flex-col gap-4 sm:flex-row sm:items-center sm:justify-between">
              <div className="min-w-0 space-y-1">
                {problemHref ? (
                  <Link
                    to={problemHref}
                    className="block truncate text-left text-lg font-semibold transition-colors hover:underline"
                    style={{ color: 'var(--gemini-accent-strong)' }}
                  >
                    {problemTitle}
                  </Link>
                ) : (
                  <div
                    className="truncate text-lg font-semibold"
                    style={{ color: 'var(--gemini-accent-strong)' }}
                  >
                    {problemTitle}
                  </div>
                )}
                <div
                  className="flex flex-wrap items-center gap-x-3 gap-y-1 text-sm"
                  style={{ color: 'var(--gemini-text-secondary)' }}
                >
                  <span>{submission.userName || '未知用户'}</span>
                  <span>·</span>
                  <span>
                    {submission.createTime ? formatDateTime(submission.createTime) : '未知时间'}
                  </span>
                  {submission.snowflakeId && (
                    <>
                      <span>·</span>
                      <span className="font-mono text-xs">{submission.snowflakeId}</span>
                    </>
                  )}
                </div>
              </div>
              <div className="flex shrink-0 items-center gap-2">
                <JudgeStatusBadge status={submission.status} />
                <LanguageBadge language={submission.language} />
              </div>
            </div>

            <div className="gemini-divider" style={{ margin: 0 }} />

            <div className="grid grid-cols-1 gap-3 sm:grid-cols-3">
              <MetricCard
                icon={<Clock className="w-4 h-4" />}
                label="运行时间"
                value={submission.time != null ? `${submission.time} ms` : '暂无'}
              />
              <MetricCard
                icon={<HardDrive className="w-4 h-4" />}
                label="占用内存"
                value={submission.memory != null ? `${submission.memory} MB` : '暂无'}
              />
              <MetricCard
                icon={<Layers className="w-4 h-4" />}
                label="通过测试点"
                value={
                  submission.testCount != null && submission.testCount > 0
                    ? `${submission.passCount ?? 0} / ${submission.testCount}`
                    : '暂无'
                }
              />
            </div>
          </>
        )}

        {submission?.errorInfo && (
          <div
            className="flex flex-col gap-2 rounded-xl border p-4"
            style={{
              backgroundColor: 'var(--gemini-error-bg)',
              borderColor: 'var(--gemini-error)',
            }}
          >
            <div
              className="flex items-center gap-2 text-sm font-semibold"
              style={{ color: 'var(--gemini-error)' }}
            >
              <AlertCircle size={16} />
              <span>错误详情 ({submission.status})</span>
            </div>
            <pre
              className="m-0 whitespace-pre-wrap p-0 font-mono text-sm"
              style={{ color: 'var(--gemini-error)' }}
            >
              {submission.errorInfo}
            </pre>
          </div>
        )}

        <SubmissionCodeBlock
          fillHeight
          className="min-h-[18rem]"
          copyPlacement="top-bar"
          language={submission?.language}
          code={submission?.code}
        />
      </div>
    </Drawer>
  );
};

export default SubmissionDetailDrawer;
