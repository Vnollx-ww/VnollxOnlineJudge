import type { FC } from 'react';
import Input from '@/components/ui/input';
import type { ProblemExample } from '@/components/problem/problem-examples';

const { TextArea } = Input;

interface ProblemTestInputProps {
  examples?: ProblemExample[];
  activeExampleTab: number;
  modifiedExamples: Record<number, boolean>;
  value: string;
  isCustomTest: boolean;
  onChange: (value: string) => void;
  onLoadExample: (index: number) => void;
}

/** 程序输入区：自定义输入框与示例载入按钮，题库与比赛题目页共用。 */
const ProblemTestInput: FC<ProblemTestInputProps> = ({
  examples,
  activeExampleTab,
  modifiedExamples,
  value,
  isCustomTest,
  onChange,
  onLoadExample,
}) => (
  <div className="flex flex-col h-full min-h-0">
    <div className="flex-1 min-h-0 [&>div]:h-full">
      <TextArea
        value={value}
        onChange={(e) => onChange(e.target.value)}
        placeholder="请输入示例或载入测试用例"
        className="!h-full !min-h-0 !rounded-xl font-mono text-sm"
        style={{
          backgroundColor: '#fff',
          borderColor: 'var(--gemini-border-light)',
          resize: 'none',
        }}
      />
    </div>
    <div className="flex shrink-0 items-center gap-2 mt-1 flex-wrap">
      {examples?.length ? (
        examples.map((_, i) => (
          <button
            key={i}
            type="button"
            onClick={() => onLoadExample(i)}
            className="px-3 py-1 text-xs rounded-md transition-colors"
            style={{
              backgroundColor: activeExampleTab === i && !modifiedExamples[i]
                ? 'var(--gemini-accent)'
                : 'var(--gemini-bg)',
              color: activeExampleTab === i && !modifiedExamples[i]
                ? 'var(--gemini-accent-text)'
                : 'var(--gemini-text-secondary)',
              border: `1px solid ${activeExampleTab === i && !modifiedExamples[i]
                ? 'transparent'
                : 'var(--gemini-border-light)'}`,
            }}
          >
            载入示例 {i + 1}
          </button>
        ))
      ) : (
        <span className="text-xs" style={{ color: 'var(--gemini-text-disabled)' }}>该题目未提供示例</span>
      )}
      {isCustomTest && (
        <span className="text-xs ml-2" style={{ color: 'var(--gemini-warning)' }}>
          自定义输入
        </span>
      )}
    </div>
  </div>
);

export default ProblemTestInput;
