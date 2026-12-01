import { PrismLight as SyntaxHighlighter } from 'react-syntax-highlighter';
import cpp from 'react-syntax-highlighter/dist/esm/languages/prism/cpp';
import java from 'react-syntax-highlighter/dist/esm/languages/prism/java';
import python from 'react-syntax-highlighter/dist/esm/languages/prism/python';
import { oneLight } from 'react-syntax-highlighter/dist/esm/styles/prism';
import { Copy, Check } from 'lucide-react';
import { useState } from 'react';
import toast from 'react-hot-toast';
import type { CSSProperties } from 'react';
import { copyTextToClipboard } from '@/utils/clipboard';
import { resolveHighlightLanguage } from '@/lib/highlight';

// 只注册比赛实际支持的语言，避免把 Prism 的全量语言包打进产物
SyntaxHighlighter.registerLanguage('cpp', cpp);
SyntaxHighlighter.registerLanguage('java', java);
SyntaxHighlighter.registerLanguage('python', python);

export type SubmissionCodeBlockProps = {
  language?: string;
  code?: string;
  /** 代码区最大高度（默认 60vh）。 */
  maxHeight?: string | number;
  /** 复制按钮放置位置。 */
  copyPlacement?: 'floating' | 'top-bar';
  /** 撑满父容器剩余高度（父级需为有确定高度的 flex 列）。开启后忽略 `maxHeight`。 */
  fillHeight?: boolean;
  /** 复制成功 / 失败的提示文字。 */
  copySuccessText?: string;
  copyFailText?: string;
  className?: string;
  style?: CSSProperties;
};

/**
 * 提交代码展示块。封装 SyntaxHighlighter + 复制按钮。
 *
 * - `floating` 模式：复制按钮悬浮在代码右上角（用于详情 Modal 内紧凑展示）。
 * - `top-bar`  模式：复制按钮在代码块上方一行（用于 Submissions 列表的大尺寸详情）。
 */
export default function SubmissionCodeBlock({
  language,
  code,
  maxHeight = '60vh',
  copyPlacement = 'floating',
  fillHeight = false,
  copySuccessText = '代码已复制到剪贴板',
  copyFailText = '复制失败',
  className = '',
  style,
}: SubmissionCodeBlockProps) {
  const [copied, setCopied] = useState(false);

  const handleCopy = async () => {
    const ok = await copyTextToClipboard(code || '');
    if (ok) {
      toast.success(copySuccessText);
      setCopied(true);
      setTimeout(() => setCopied(false), 2000);
    } else {
      toast.error(copyFailText);
    }
  };

  const borderColor = 'var(--gemini-border-light)';
  const fillClass = fillHeight ? 'flex min-h-0 flex-1 flex-col' : '';

  const highlighter = (
    <div
      className={`overflow-auto ${fillHeight ? 'min-h-0 flex-1' : ''}`}
      style={{ background: 'hsl(230, 1%, 98%)', ...(fillHeight ? {} : { maxHeight }) }}
    >
      <SyntaxHighlighter
        language={resolveHighlightLanguage(language)}
        style={oneLight}
        showLineNumbers
        customStyle={{ margin: 0, borderRadius: 0, fontSize: 14, minHeight: '100%' }}
      >
        {code || '（暂无代码）'}
      </SyntaxHighlighter>
    </div>
  );

  if (copyPlacement === 'top-bar') {
    return (
      <div className={`rounded-xl border overflow-hidden ${fillClass} ${className}`} style={{ borderColor, ...style }}>
        <div
          className="flex shrink-0 items-center justify-between border-b px-4 py-2"
          style={{ backgroundColor: '#f6f8fa', borderColor }}
        >
          <div className="flex min-w-0 items-center gap-2">
            <span className="h-2 w-2 shrink-0 rounded-full" style={{ backgroundColor: 'var(--gemini-accent-strong)' }} />
            <span className="truncate font-mono text-xs" style={{ color: 'var(--gemini-text-secondary)' }}>
              {language || '源代码'}
            </span>
          </div>
          <button
            type="button"
            onClick={handleCopy}
            className="inline-flex shrink-0 items-center gap-1.5 rounded-md px-2.5 py-1 text-xs font-medium transition-colors"
            style={{
              color: 'var(--gemini-text-secondary)',
              backgroundColor: 'var(--gemini-surface)',
              border: '1px solid var(--gemini-border-light)',
            }}
            onMouseEnter={(e) => { e.currentTarget.style.backgroundColor = 'var(--gemini-surface-hover)'; }}
            onMouseLeave={(e) => { e.currentTarget.style.backgroundColor = 'var(--gemini-surface)'; }}
          >
            {copied ? <Check className="w-3.5 h-3.5" /> : <Copy className="w-3.5 h-3.5" />}
            {copied ? '已复制' : '复制'}
          </button>
        </div>
        {highlighter}
      </div>
    );
  }

  return (
    <div
      className={`relative rounded-xl border overflow-hidden ${fillClass} ${className}`}
      style={{ borderColor, ...style }}
    >
      <button
        type="button"
        onClick={handleCopy}
        className="absolute right-3 top-3 z-10 inline-flex items-center gap-1 rounded-lg px-2.5 py-1.5 text-xs font-medium transition-all"
        style={{
          color: 'var(--gemini-text-secondary)',
          backgroundColor: 'rgba(255,255,255,0.9)',
          border: '1px solid var(--gemini-border-light)',
          backdropFilter: 'blur(4px)',
        }}
      >
        {copied ? <Check className="w-3.5 h-3.5" /> : <Copy className="w-3.5 h-3.5" />}
        {copied ? '已复制' : '复制'}
      </button>
      {highlighter}
    </div>
  );
}
