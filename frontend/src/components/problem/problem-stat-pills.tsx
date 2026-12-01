import type { FC } from 'react';

interface ProblemStatPillsProps {
  timeLimit?: number;
  memoryLimit?: number;
  submitCount?: number;
  passCount?: number;
}

const pillStyle: React.CSSProperties = {
  backgroundColor: 'var(--gemini-bg)',
  border: '1px solid var(--gemini-border-light)',
  borderRadius: 9999,
  padding: '4px 12px',
  color: 'var(--gemini-text-secondary)',
};

/** 题目顶部的时间/内存/提交/通过统计徽标，题库与比赛题目页共用。 */
const ProblemStatPills: FC<ProblemStatPillsProps> = ({
  timeLimit,
  memoryLimit,
  submitCount,
  passCount,
}) => (
  <div className="hidden lg:flex items-center gap-2 text-xs flex-none">
    <span style={pillStyle}>时间 {timeLimit || 1000} ms</span>
    <span style={pillStyle}>内存 {memoryLimit || 256} MB</span>
    <span style={pillStyle}>提交 {submitCount ?? 0}</span>
    <span style={pillStyle}>通过 {passCount ?? 0}</span>
  </div>
);

export default ProblemStatPills;
