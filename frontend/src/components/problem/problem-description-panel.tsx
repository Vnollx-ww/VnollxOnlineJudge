import type { FC } from 'react';
import { Tag } from '@/components';
import ProblemExamples, { type ProblemExample } from '@/components/problem/problem-examples';

interface ProblemDescriptionPanelProps {
  description?: string;
  inputFormat?: string;
  outputFormat?: string;
  hint?: string;
  examples?: ProblemExample[];
  tags?: string[];
  renderMarkdown: (content: string, fallback?: string) => string;
  /** 无提示时是否仍渲染提示区块：题库题目页保留占位，比赛题目页隐藏。 */
  showEmptyHint?: boolean;
}

/** 题目描述面板：标签、题面、输入/输出格式、示例与提示，题库与比赛题目页共用。 */
const ProblemDescriptionPanel: FC<ProblemDescriptionPanelProps> = ({
  description,
  inputFormat,
  outputFormat,
  hint,
  examples,
  tags,
  renderMarkdown,
  showEmptyHint = true,
}) => {
  const renderSection = (title: string, content?: string, fallback?: string) => (
    <section>
      <h2 className="text-base font-bold mb-2" style={{ color: 'var(--gemini-text-primary)' }}>{title}</h2>
      <div
        className="markdown-body"
        style={{ color: 'var(--gemini-text-primary)' }}
        dangerouslySetInnerHTML={{ __html: renderMarkdown(content || '', fallback) }}
      />
    </section>
  );

  return (
    <div className="space-y-5">
      {tags?.length ? (
        <div className="flex flex-wrap items-center gap-2">
          <span className="text-xs" style={{ color: 'var(--gemini-text-secondary)' }}>标签：</span>
          {tags.map((tag) => (
            <Tag key={tag}>{tag}</Tag>
          ))}
        </div>
      ) : null}
      {renderSection('题目描述', description)}
      {renderSection('输入格式', inputFormat, '暂无输入格式说明')}
      {renderSection('输出格式', outputFormat, '暂无输出格式说明')}
      <ProblemExamples examples={examples} />
      {(hint || showEmptyHint) ? renderSection('提示', hint, '暂无提示') : null}
    </div>
  );
};

export default ProblemDescriptionPanel;
