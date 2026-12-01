import type { FC, RefObject } from 'react';
import { MessageSquare } from 'lucide-react';
import dayjs from 'dayjs';
import { Avatar, Button, Drawer, Input, Popconfirm, Spin, Tag } from '@/components';
import type { ProblemComment } from '@/types/problem';

const { TextArea } = Input;

interface ProblemCommentsDrawerProps {
  open: boolean;
  onClose: () => void;
  comments: ProblemComment[];
  loading: boolean;
  content: string;
  onContentChange: (value: string) => void;
  replyTarget: ProblemComment | null;
  onCancelReply: () => void;
  submitting: boolean;
  onSubmit: () => void;
  onReply: (comment: ProblemComment) => void;
  onDelete: (commentId: number) => void;
  currentUserId?: number | string | null;
  renderMarkdown: (content: string) => string;
  /** 深链定位评论时的高亮与滚动锚点，仅题库题目页使用。 */
  highlightedCommentId?: number | null;
  commentRefs?: RefObject<Record<number, HTMLDivElement | null>>;
}

/** 评论抽屉：发表评论、回复、删除与评论树展示，题库与比赛题目页共用。 */
const ProblemCommentsDrawer: FC<ProblemCommentsDrawerProps> = ({
  open,
  onClose,
  comments,
  loading,
  content,
  onContentChange,
  replyTarget,
  onCancelReply,
  submitting,
  onSubmit,
  onReply,
  onDelete,
  currentUserId,
  renderMarkdown,
  highlightedCommentId,
  commentRefs,
}) => {
  const renderComments = (items: ProblemComment[] = []): React.ReactNode =>
    items.map((item) => {
      const highlighted = highlightedCommentId === item.id;
      return (
        <div
          key={item.id}
          ref={(el) => {
            if (commentRefs) commentRefs.current[item.id] = el;
          }}
          className={`py-4 last:border-0 transition-all duration-300 ${highlighted ? 'rounded-lg' : ''}`}
          style={{
            borderBottom: '1px solid var(--gemini-border-light)',
            ...(highlighted ? {
              backgroundColor: 'rgba(26, 115, 232, 0.15)',
              border: '2px solid var(--gemini-accent)',
              boxShadow: '0 0 12px rgba(26, 115, 232, 0.3)',
            } : {}),
          }}
        >
          <div className="flex items-start justify-between">
            <div className="flex items-center gap-3">
              <Avatar
                src={item.userAvatar}
                style={{ background: item.userAvatar ? 'transparent' : 'linear-gradient(135deg, var(--gemini-accent) 0%, var(--gemini-accent-strong) 100%)' }}
              >
                {item.username?.charAt(0)?.toUpperCase() || 'U'}
              </Avatar>
              <div>
                <span className="font-medium" style={{ color: 'var(--gemini-text-primary)' }}>{item.username}</span>
                <span className="ml-3 text-xs" style={{ color: 'var(--gemini-text-disabled)' }}>
                  {dayjs(item.createTime).format('YYYY-MM-DD HH:mm')}
                </span>
              </div>
            </div>
            <div className="flex gap-2">
              <button
                onClick={() => onReply(item)}
                className="text-xs transition-colors"
                style={{ color: 'var(--gemini-text-secondary)' }}
              >
                回复
              </button>
              {currentUserId != null && String(currentUserId) === String(item.userId) && (
                <Popconfirm title="确定删除该评论？" onConfirm={() => onDelete(item.id)}>
                  <button className="text-xs" style={{ color: 'var(--gemini-error)' }}>删除</button>
                </Popconfirm>
              )}
            </div>
          </div>
          <div
            className="markdown-body mt-2 pl-11"
            style={{ color: 'var(--gemini-text-primary)' }}
            dangerouslySetInnerHTML={{ __html: renderMarkdown(item.content) }}
          />
          {item.children?.length ? (
            <div className="ml-11 mt-4 pl-4" style={{ borderLeft: '2px solid var(--gemini-accent)' }}>
              {renderComments(item.children)}
            </div>
          ) : null}
        </div>
      );
    });

  return (
    <Drawer
      title={(
        <div className="flex items-center gap-2">
          <MessageSquare className="w-4 h-4" style={{ color: 'var(--gemini-accent-strong)' }} />
          <span>评论讨论</span>
          <Tag color="blue">{comments.length}</Tag>
        </div>
      )}
      placement="right"
      width={Math.min(560, typeof window !== 'undefined' ? window.innerWidth : 560)}
      open={open}
      onClose={onClose}
      destroyOnClose={false}
    >
      <div className="flex flex-col h-full">
        <div className="mb-4">
          {replyTarget && (
            <div className="flex items-center gap-2 mb-2 text-sm" style={{ color: 'var(--gemini-text-secondary)' }}>
              回复 @{replyTarget.username}
              <button onClick={onCancelReply} style={{ color: 'var(--gemini-error)' }}>
                取消
              </button>
            </div>
          )}
          <TextArea
            rows={4}
            placeholder="分享你的想法、解题思路或遇到的问题..."
            value={content}
            onChange={(e) => onContentChange(e.target.value)}
            maxLength={500}
            className="rounded-2xl"
          />
          <div className="flex items-center justify-between mt-2">
            <span className="text-xs" style={{ color: 'var(--gemini-text-disabled)' }}>{content.length}/500</span>
            <Button
              type="primary"
              onClick={onSubmit}
              loading={submitting}
              style={{ backgroundColor: 'var(--gemini-accent)', color: 'var(--gemini-accent-text)', border: 'none' }}
            >
              发表评论
            </Button>
          </div>
        </div>
        <hr style={{ border: 'none', borderTop: '1px solid var(--gemini-border-light)', margin: '0.75rem 0' }} />
        <div className="flex-auto overflow-auto">
          {loading ? (
            <div className="flex justify-center py-8">
              <Spin spinning />
            </div>
          ) : comments.length ? (
            renderComments(comments)
          ) : (
            <p className="text-center py-8" style={{ color: 'var(--gemini-text-disabled)' }}>还没有评论，快来抢沙发吧！</p>
          )}
        </div>
      </div>
    </Drawer>
  );
};

export default ProblemCommentsDrawer;
