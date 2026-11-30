import { Clock, HardDrive, Layers, Loader2 } from 'lucide-react';

export type WorkbenchResultVariant = 'success' | 'info' | 'warning' | 'error';

/** 把后端返回的评测状态映射到结果展示的颜色变体 */
export function mapJudgeStatusToVariant(status: string): WorkbenchResultVariant {
  if (status === '答案正确' || status === 'Accepted' || status === '测试完成') return 'success';
  if (status === '评测中' || status === '等待评测' || status === '自测完成'
    || status === 'Judging' || status === 'Pending') return 'info';
  return 'error';
}

export interface WorkbenchResultMetrics {
  timeMs?: number;
  memoryMb?: number;
  passCount?: number;
  testCount?: number;
}

export interface WorkbenchResultData {
  variant: WorkbenchResultVariant;
  source: 'submit' | 'test';
  /** 状态文本：答案正确 / 答案错误 / 评测中 / ... */
  headline: string;
  /** 简短说明，例如 "答案错误：实际输出与期望输出不一致" */
  description?: string;
  /** 自定义测试时直接展示程序输出 */
  bodyText?: string;
  metrics?: WorkbenchResultMetrics;
  errorInfo?: string;
  /** 自测时的输入 / 预期 / 实际，便于做 diff 展示 */
  diff?: {
    input?: string;
    expected?: string;
    actual?: string;
  };
}

const COLOR: Record<WorkbenchResultVariant, { fg: string; bgTop: string; bgBottom: string }> = {
  success: {
    fg: 'var(--gemini-success, #16a34a)',
    bgTop: 'rgba(22, 163, 74, 0.12)',
    bgBottom: 'rgba(22, 163, 74, 0.06)',
  },
  info: {
    fg: 'var(--gemini-info, #1a73e8)',
    bgTop: 'rgba(26, 115, 232, 0.12)',
    bgBottom: 'rgba(26, 115, 232, 0.06)',
  },
  warning: {
    fg: 'var(--gemini-warning, #d97706)',
    bgTop: 'rgba(217, 119, 6, 0.12)',
    bgBottom: 'rgba(217, 119, 6, 0.06)',
  },
  error: {
    fg: 'var(--gemini-error, #dc2626)',
    bgTop: 'rgba(220, 38, 38, 0.12)',
    bgBottom: 'rgba(220, 38, 38, 0.06)',
  },
};

interface Props {
  data: WorkbenchResultData;
}

const WorkbenchResult: React.FC<Props> = ({ data }) => {
  const { variant, headline, description, bodyText, metrics, errorInfo, diff } = data;
  const c = COLOR[variant];
  const isJudging = headline === '评测中' || headline === '等待评测';

  const hasDiffMain = !!(diff && (diff.input || diff.expected !== undefined || diff.actual !== undefined));
  const showDiffSection = hasDiffMain || !!bodyText;
  const hasMemo = !!description || !!errorInfo;

  return (
    <div className="flex flex-col gap-2 h-full min-h-0">
      {/* 状态总览：上方深底标题栏 + 下方浅底说明/错误日志 */}
      <div className="flex-none rounded-xl overflow-hidden" style={{ color: c.fg }}>
        <div
          className="flex flex-wrap items-center gap-x-6 gap-y-1 px-4 py-2"
          style={{ backgroundColor: c.bgTop }}
        >
          <span className="font-semibold flex items-center gap-2">
            {isJudging && <Loader2 className="w-4 h-4 animate-spin" />}
            {headline}
          </span>
          {metrics?.timeMs !== undefined && (
            <InlineMetric icon={<Clock className="w-3.5 h-3.5" />} label="运行时间" value={`${metrics.timeMs}ms`} />
          )}
          {metrics?.memoryMb !== undefined && (
            <InlineMetric icon={<HardDrive className="w-3.5 h-3.5" />} label="占用内存" value={`${metrics.memoryMb}MB`} />
          )}
          {metrics?.testCount != null && metrics.testCount > 0 && (
            <InlineMetric
              icon={<Layers className="w-3.5 h-3.5" />}
              label="通过测试点"
              value={`${metrics.passCount ?? 0} / ${metrics.testCount}`}
            />
          )}
        </div>
        {hasMemo && (
          <div className="px-4 py-2 text-sm" style={{ backgroundColor: c.bgBottom }}>
            {description && <div>{description}</div>}
            {errorInfo && (
              <pre
                className="m-0 mt-1 font-mono text-xs leading-relaxed whitespace-pre-wrap"
                style={{ color: c.fg }}
              >
                {errorInfo}
              </pre>
            )}
          </div>
        )}
      </div>

      {/* 程序输入 / 预期输出 / 实际输出 区（编译错误时不展示） */}
      {showDiffSection && (
        <div className="flex-auto min-h-0">
          <DiffSection
            input={diff?.input}
            expected={diff?.expected}
            actual={diff?.actual ?? bodyText}
          />
        </div>
      )}
    </div>
  );
};

const InlineMetric: React.FC<{ icon: React.ReactNode; label: string; value: string }> = ({ icon, label, value }) => (
  <span className="inline-flex items-center gap-1 text-xs" style={{ color: 'var(--gemini-text-secondary, #6b7280)' }}>
    <span className="opacity-70">{icon}</span>
    <span>{label}</span>
    <span className="ml-1 tabular-nums" style={{ color: 'var(--gemini-text-primary, #1f2937)' }}>
      {value}
    </span>
  </span>
);

interface DiffSectionProps {
  input?: string;
  expected?: string;
  actual?: string;
}

const LABEL_WIDTH = 68;

const DiffSection: React.FC<DiffSectionProps> = ({ input, expected, actual }) => (
  <div className="flex flex-col h-full min-h-0 gap-1">
    {input !== undefined && (
      <DiffRow label="程序输入" value={input} />
    )}
    {expected !== undefined && (
      <DiffRow label="预期输出" value={expected} />
    )}
    {actual !== undefined && (
      <DiffRow label="实际输出" value={actual} />
    )}
  </div>
);

const DiffRow: React.FC<{ label: string; value: string }> = ({ label, value }) => (
  <div className="flex items-start gap-3 flex-1 min-h-0">
    <span
      className="flex-none text-xs font-medium pt-2"
      style={{ width: LABEL_WIDTH, color: 'var(--gemini-text-secondary, #6b7280)' }}
    >
      {label}
    </span>
    <pre
      className="flex-auto m-0 min-h-0 h-full overflow-auto rounded-xl border px-3 py-2 font-mono text-xs leading-5 whitespace-pre-wrap break-words"
      style={{
        backgroundColor: 'var(--gemini-surface, #ffffff)',
        borderColor: 'var(--gemini-border-light, #e5e7eb)',
        color: value.trim()
          ? 'var(--gemini-text-primary, #1f2937)'
          : 'var(--gemini-text-disabled, #9aa0a6)',
      }}
    >
      {value.trim() ? value : '（空）'}
    </pre>
  </div>
);

export default WorkbenchResult;
