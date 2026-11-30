import type { ReactNode } from 'react';
import { Inbox } from 'lucide-react';

export type EmptyStateProps = {
  /** 图标（lucide 等），颜色由组件统一控制；不传时使用默认收件箱图标。 */
  icon?: ReactNode;
  /** 主文案。 */
  title?: ReactNode;
  /** 补充说明。 */
  description?: ReactNode;
  /** 容器附加 class。 */
  className?: string;
};

/**
 * 页面 / 列表通用空状态。
 *
 * 默认 `flex-1` 占满父容器剩余空间并垂直水平居中；父容器不是 flex 列时退化为普通块。
 */
export default function EmptyState({
  icon = <Inbox className="h-12 w-12" />,
  title = '暂无数据',
  description,
  className = '',
}: EmptyStateProps) {
  return (
    <div className={`flex w-full flex-1 flex-col items-center justify-center px-6 py-16 text-center ${className}`}>
      <div className="mb-4" style={{ color: 'var(--gemini-text-disabled)' }}>
        {icon}
      </div>
      <p className="m-0 text-sm" style={{ color: 'var(--gemini-text-secondary)' }}>
        {title}
      </p>
      {description ? (
        <p className="m-0 mt-1 text-xs" style={{ color: 'var(--gemini-text-disabled)' }}>
          {description}
        </p>
      ) : null}
    </div>
  );
}
