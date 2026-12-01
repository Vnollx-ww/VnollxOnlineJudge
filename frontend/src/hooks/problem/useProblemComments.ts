import { useCallback, useEffect, useRef, useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import toast from 'react-hot-toast';
import { commentApi } from '@/lib';
import type { ProblemComment } from '@/types/problem';

interface UseProblemCommentsOptions {
  problemId?: number | string | null;
  userId?: number | string | null;
  /** 是否自动加载评论：题库页始终加载，比赛页仅在结束后加载。 */
  autoLoad?: boolean;
}

const formatComments = (list: ProblemComment[] = []): ProblemComment[] =>
  list.map((item) => ({ ...item, children: formatComments(item.subcommentList || []) }));

const normalizeComment = (comment: ProblemComment): ProblemComment => ({
  ...comment,
  children: formatComments(comment.subcommentList || comment.children || []),
});

const addCommentToTree = (list: ProblemComment[], comment: ProblemComment): ProblemComment[] => {
  const nextComment = normalizeComment(comment);
  if (!nextComment.parentId) return [nextComment, ...list];
  return list.map((item) => {
    if (item.id === nextComment.parentId) {
      return { ...item, children: [nextComment, ...(item.children || [])] };
    }
    return { ...item, children: addCommentToTree(item.children || [], nextComment) };
  });
};

const removeCommentFromTree = (list: ProblemComment[], commentId: number): ProblemComment[] =>
  list
    .filter((item) => item.id !== commentId)
    .map((item) => ({ ...item, children: removeCommentFromTree(item.children || [], commentId) }));

const getErrorMessage = (error: unknown, fallback: string) => {
  const message = (error as { response?: { data?: { msg?: string } } })?.response?.data?.msg;
  return message || fallback;
};

/** 题目评论：加载、发表、删除与深链高亮，题库与比赛题目页共用。 */
export const useProblemComments = ({
  problemId,
  userId,
  autoLoad = true,
}: UseProblemCommentsOptions) => {
  const [searchParams] = useSearchParams();
  const [comments, setComments] = useState<ProblemComment[]>([]);
  const [commentLoading, setCommentLoading] = useState(false);
  const [commentContent, setCommentContent] = useState('');
  const [replyTarget, setReplyTarget] = useState<ProblemComment | null>(null);
  const [commentSubmitting, setCommentSubmitting] = useState(false);
  const [commentsOpen, setCommentsOpen] = useState(false);
  const [highlightedCommentId, setHighlightedCommentId] = useState<number | null>(null);
  const commentRefs = useRef<Record<number, HTMLDivElement | null>>({});

  const loadComments = useCallback(async (targetProblemId: number) => {
    setCommentLoading(true);
    try {
      const data = await commentApi.list<ProblemComment[]>(targetProblemId);
      if (data.code === 200) setComments(formatComments(data.data || []));
    } catch {
      toast.error('加载评论失败');
    } finally {
      setCommentLoading(false);
    }
  }, []);

  useEffect(() => {
    if (!autoLoad) return;
    const targetProblemId = Number(problemId);
    if (!Number.isNaN(targetProblemId) && targetProblemId > 0) loadComments(targetProblemId);
  }, [autoLoad, problemId, loadComments]);

  useEffect(() => {
    const commentId = searchParams.get('commentId');
    if (commentId && comments.length > 0 && !commentLoading) {
      const targetId = Number(commentId);
      setHighlightedCommentId(targetId);
      setTimeout(() => {
        const targetElement = commentRefs.current[targetId];
        if (targetElement) targetElement.scrollIntoView({ behavior: 'smooth', block: 'center' });
      }, 300);
      const timer = setTimeout(() => setHighlightedCommentId(null), 5000);
      return () => clearTimeout(timer);
    }
  }, [searchParams, comments, commentLoading]);

  const handleSubmitComment = async () => {
    if (!commentContent.trim()) { toast('请输入评论内容'); return; }
    if (!userId || !problemId) { toast.error('请先登录后再发表评论'); return; }
    setCommentSubmitting(true);
    try {
      const data = await commentApi.publish<ProblemComment>({
        problemId: Number(problemId),
        parentId: replyTarget?.id || null,
        content: commentContent.trim(),
      });
      if (data.code === 200) {
        toast.success('发布成功');
        setCommentContent('');
        setReplyTarget(null);
        if (data.data) setComments((current) => addCommentToTree(current, data.data));
      } else {
        toast.error(data.msg || '发布失败');
      }
    } catch (error: unknown) {
      toast.error(getErrorMessage(error, '发布失败，请稍后重试'));
    } finally {
      setCommentSubmitting(false);
    }
  };

  const handleDeleteComment = async (commentId: number) => {
    try {
      const data = await commentApi.delete(commentId);
      if (data.code === 200) {
        toast.success('删除成功');
        setComments((current) => removeCommentFromTree(current, commentId));
      } else {
        toast.error(data.msg || '删除失败');
      }
    } catch (error: unknown) {
      toast.error(getErrorMessage(error, '删除失败，请稍后重试'));
    }
  };

  return {
    comments,
    commentLoading,
    commentContent,
    setCommentContent,
    replyTarget,
    setReplyTarget,
    commentSubmitting,
    commentsOpen,
    setCommentsOpen,
    highlightedCommentId,
    commentRefs,
    loadComments,
    handleSubmitComment,
    handleDeleteComment,
  };
};
