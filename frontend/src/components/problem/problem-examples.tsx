import type { FC } from 'react';
import { Copy } from 'lucide-react';
import toast from 'react-hot-toast';
import { copyTextToClipboard } from '@/utils/clipboard';

export interface ProblemExample {
  id?: number;
  input?: string;
  output?: string;
}

interface ProblemExamplesProps {
  examples?: ProblemExample[];
}

const ACCENT = {
  input: 'var(--gemini-info, #1a73e8)',
  output: 'var(--gemini-success, #34a853)',
};

/** 单个示例输入/输出卡片：顶部栏（标签 + 复制）+ 等宽内容区。 */
const SampleBlock: FC<{
  label: string;
  value?: string;
  emptyText: string;
  copyLabel: string;
  accentColor: string;
}> = ({ label, value, emptyText, copyLabel, accentColor }) => {
  const hasValue = Boolean(value);

  const handleCopy = async () => {
    if (!value) return;
    const ok = await copyTextToClipboard(value);
    if (ok) toast.success(`已复制${copyLabel}`);
    else toast.error('复制失败，请手动选择文本复制');
  };

  return (
    <div
      className="overflow-hidden rounded-2xl border bg-white/90 shadow-sm transition-shadow duration-200 hover:shadow-md"
      style={{ borderColor: 'var(--gemini-border-light)' }}
    >
      <div
        className="flex items-center justify-between border-b px-3.5 py-2"
        style={{
          borderColor: 'var(--gemini-border-light)',
          backgroundColor: 'var(--gemini-bg-alt)',
        }}
      >
        <span
          className="inline-flex items-center gap-2 text-xs font-medium"
          style={{ color: 'var(--gemini-text-secondary)' }}
        >
          <span className="h-1.5 w-1.5 rounded-full" style={{ backgroundColor: accentColor }} />
          {label}
        </span>
        <button
          type="button"
          onClick={handleCopy}
          disabled={!hasValue}
          title="复制"
          className="inline-flex items-center gap-1 rounded-lg px-2 py-1 text-xs transition-colors hover:bg-[var(--gemini-accent)] hover:text-[var(--gemini-accent-strong)] disabled:cursor-not-allowed disabled:opacity-40"
          style={{ color: 'var(--gemini-text-tertiary)' }}
        >
          <Copy className="h-3.5 w-3.5" />
          复制
        </button>
      </div>
      <pre
        className="m-0 max-h-64 overflow-auto whitespace-pre-wrap break-words px-4 py-3 font-mono text-sm leading-6"
        style={{ color: hasValue ? 'var(--gemini-text-primary)' : 'var(--gemini-text-disabled)' }}
      >
        {value || emptyText}
      </pre>
    </div>
  );
};

/** 题目示例区块：统一题目详情页与比赛题目详情页的输入/输出展示。 */
const ProblemExamples: FC<ProblemExamplesProps> = ({ examples }) => {
  if (!examples?.length) return null;

  return (
    <>
      {examples.map((ex, idx) => (
        <section key={ex.id ?? idx} className="space-y-3">
          <h2 className="text-base font-bold" style={{ color: 'var(--gemini-text-primary)' }}>
            示例 {idx + 1}
          </h2>
          <SampleBlock
            label="输入"
            value={ex.input}
            emptyText="暂无输入样例"
            copyLabel="输入样例"
            accentColor={ACCENT.input}
          />
          <SampleBlock
            label="输出"
            value={ex.output}
            emptyText="暂无输出样例"
            copyLabel="输出样例"
            accentColor={ACCENT.output}
          />
        </section>
      ))}
    </>
  );
};

export default ProblemExamples;
