import type { ReactNode } from 'react';

export type LoadingStateProps = {
  /** 加载文案，默认“加载中...”。 */
  title?: ReactNode;
  /** 容器附加 class。 */
  className?: string;
};

/**
 * 页面 / 列表通用加载态。
 *
 * 默认 `flex-1` 占满父容器剩余空间并垂直水平居中；父容器不是 flex 列时退化为普通块。
 */
export default function LoadingState({ title = '加载中...', className = '' }: LoadingStateProps) {
  return (
    <div className={`flex w-full flex-1 flex-col items-center justify-center gap-3 px-6 py-16 text-center ${className}`}>
      <div
        className="h-8 w-8 animate-spin rounded-full border-[3px] border-slate-200 border-t-blue-500"
        role="status"
        aria-label="加载中"
      />
      <p className="m-0 text-sm" style={{ color: 'var(--gemini-text-secondary)' }}>
        {title}
      </p>
    </div>
  );
}
