import { Button, Spin } from '@/components';
import { DifficultyBadge } from '@/components/common/status-badge';
import {
  ArrowLeft,
  MessageSquare,
  BookOpen,
  History,
} from 'lucide-react';
import 'highlight.js/styles/github.css';
import 'katex/dist/katex.min.css';
import CodeEditor, { preloadMonacoEditor } from '@/components/editor/code-editor';
import OnlineIdeToolbar from '@/components/editor/online-ide-toolbar';
import ProblemWorkbench from '@/components/editor/problem-workbench';
import WorkbenchResult from '@/components/editor/workbench-result';
import SuccessCelebration from '@/components/common/success-celebration';
import MySubmissionsDrawer from '@/components/submission/my-submissions-drawer';
import ProblemDescriptionPanel from '@/components/problem/problem-description-panel';
import ProblemTestInput from '@/components/problem/problem-test-input';
import ProblemStatPills from '@/components/problem/problem-stat-pills';
import ProblemCommentsDrawer from '@/components/problem/problem-comments-drawer';
import FullscreenCodeEditor from '@/components/editor/fullscreen-code-editor';

// 仅在题目页启动 Monaco 预加载：与页面渲染并行下载，其他路由不再拉取 3.7MB 编辑器
preloadMonacoEditor();
import { useProblemDetail } from '@/hooks/problem/useProblemDetail';

const ProblemDetail: React.FC = () => {
  const {
    id,
    navigate,
    location,
    problem,
    loading,
    tags,
    languageOptions,
    language,
    setLanguage,
    code,
    setCode,
    codeLoading,
    runResult,
    ideSettings,
    setIdeSettings,
    isEditorFullscreen,
    setIsEditorFullscreen,
    toggleEditorFullscreen,
    editorOptions,
    comments,
    commentLoading,
    commentContent,
    setCommentContent,
    replyTarget,
    setReplyTarget,
    commentSubmitting,
    highlightedCommentId,
    commentRefs,
    handleSubmitComment,
    handleDeleteComment,
    activeExampleTab,
    modifiedExamples,
    activeBottomTab,
    setActiveBottomTab,
    currentTestInput,
    isCustomTest,
    handleTestInputChange,
    handleTestCode,
    handleSubmitCode,
    loadExampleInput,
    commentsOpen,
    setCommentsOpen,
    mySubmissionsOpen,
    setMySubmissionsOpen,
    mySubmissions,
    mySubmissionsLoading,
    mySubmissionsPage,
    setMySubmissionsPage,
    mySubmissionsTotal,
    mySubmissionsPageSize,
    currentSubmission,
    setCurrentSubmission,
    openMySubmissions,
    loadMySubmissions,
    showCelebration,
    setShowCelebration,
    userInfo,
    renderMarkdown,
  } = useProblemDetail();
  void id;
  void location;

  if (loading) {
    return (
      <div className="flex items-center justify-center min-h-[400px]">
        <Spin spinning />
      </div>
    );
  }

  if (!problem) {
    return (
      <div className="gemini-card text-center py-12">
        <p style={{ color: 'var(--gemini-text-secondary)' }}>题目不存在</p>
      </div>
    );
  }

  const locationState = location.state as { from?: string; practiceId?: string } | null;

  // ---- 顶部操作栏 ----
  const topBar = (
    <>
      <Button
        variant="outlined"
        className="!text-[var(--gemini-text-primary)] hover:!text-[var(--gemini-accent-strong)]"
        icon={<ArrowLeft className="w-4 h-4" />}
        onClick={() => {
          if (locationState?.from === 'practice' && locationState?.practiceId) {
            navigate(`/practice/${locationState.practiceId}`);
          } else {
            navigate('/problems');
          }
        }}
      >
        {locationState?.from === 'practice' ? '返回练习' : '返回'}
      </Button>
      <div className="flex items-center gap-3 min-w-0 flex-none">
        <span
          className="font-semibold whitespace-nowrap overflow-hidden text-ellipsis block"
          style={{ color: 'var(--gemini-text-primary)', fontSize: 15, maxWidth: 'min(18vw, 200px)' }}
          title={`#${problem.id} - ${problem.title}`}
        >
          #{problem.id} · {problem.title}
        </span>
        <DifficultyBadge difficulty={problem.difficulty} />
      </div>
      <ProblemStatPills
        timeLimit={problem.timeLimit}
        memoryLimit={problem.memoryLimit}
        submitCount={problem.submitCount}
        passCount={problem.passCount}
      />
      <div className="flex-auto" />
      <div className="flex items-center gap-2 flex-none">
        <Button
          variant="outlined"
          className="!text-[var(--gemini-text-primary)] hover:!text-[var(--gemini-accent-strong)]"
          icon={<History className="w-4 h-4" />}
          onClick={openMySubmissions}
        >
          本题我的提交记录
        </Button>
        <Button
          variant="outlined"
          className="!text-[var(--gemini-text-primary)] hover:!text-[var(--gemini-accent-strong)]"
          icon={<BookOpen className="w-4 h-4" />}
          onClick={() => navigate(`/problem/${problem.id}/solutions`, { state: { title: problem.title } })}
        >
          题解
        </Button>
        <Button
          variant="outlined"
          className="!text-[var(--gemini-text-primary)] hover:!text-[var(--gemini-accent-strong)]"
          icon={<MessageSquare className="w-4 h-4" />}
          onClick={() => setCommentsOpen(true)}
        >
          评论 {comments.length ? `(${comments.length})` : ''}
        </Button>
      </div>
    </>
  );

  // ---- 左侧题目描述面板 ----
  const leftPanel = (
    <ProblemDescriptionPanel
      description={problem.description}
      inputFormat={problem.inputFormat}
      outputFormat={problem.outputFormat}
      hint={problem.hint}
      examples={problem.examples}
      tags={tags}
      renderMarkdown={renderMarkdown}
    />
  );

  // ---- 编辑器顶部工具栏 ----
  const editorHeader = (
    <OnlineIdeToolbar
      language={language}
      languageOptions={languageOptions}
      code={code}
      settings={ideSettings}
      isFullscreen={isEditorFullscreen}
      onLanguageChange={setLanguage}
      onCodeChange={setCode}
      onSettingsChange={setIdeSettings}
      onToggleFullscreen={toggleEditorFullscreen}
    />
  );

  // ---- 程序输入区域 ----
  const inputArea = (
    <ProblemTestInput
      examples={problem.examples}
      activeExampleTab={activeExampleTab}
      modifiedExamples={modifiedExamples}
      value={currentTestInput}
      isCustomTest={isCustomTest}
      onChange={handleTestInputChange}
      onLoadExample={loadExampleInput}
    />
  );

  // ---- 运行结果区域 ----
  const resultsArea = runResult ? (
    <WorkbenchResult data={runResult} />
  ) : (
    <div className="text-sm" style={{ color: 'var(--gemini-text-disabled)' }}>
      点击右上角「自测运行」或「保存并提交」后，结果将显示在此处。
    </div>
  );

  // ---- Tab 右侧次级操作（自测运行） ----
  const tabActions = (
    <Button
      loading={codeLoading.test}
      onClick={handleTestCode}
      style={{ padding: '0 16px', height: 32, fontSize: 14 }}
    >
      自测运行
    </Button>
  );

  // ---- 最右主操作（保存并提交） ----
  const primaryAction = (
    <Button
      type="primary"
      loading={codeLoading.submit}
      onClick={handleSubmitCode}
      style={{
        padding: '0 18px',
        height: 34,
        fontSize: 14,
        fontWeight: 500,
        backgroundColor: 'var(--gemini-accent)',
        color: 'var(--gemini-accent-text)',
        border: 'none',
      }}
    >
      保存并提交
    </Button>
  );

  return (
    <div
      className="fixed z-[20]"
      style={{
        top: 0,
        left: 80,
        right: 0,
        bottom: 0,
        backgroundColor: 'var(--gemini-bg, #f7f8fa)',
      }}
    >
      <ProblemWorkbench
        storageKey={`problem-workbench:${problem.id}`}
        topBar={topBar}
        leftPanel={leftPanel}
        editorHeader={editorHeader}
        editor={
          isEditorFullscreen ? (
            <div className="w-full h-full flex items-center justify-center text-sm" style={{ color: 'var(--gemini-text-disabled)' }}>
              代码已在全屏中编辑…
            </div>
          ) : (
            <CodeEditor value={code} onChange={setCode} language={language} height="100%" options={editorOptions} theme={ideSettings.theme} />
          )
        }
        bottomTabs={[
          { key: 'result', label: '运行结果' },
          { key: 'input', label: '程序输入' },
        ]}
        activeBottomTab={activeBottomTab}
        onBottomTabChange={(k) => setActiveBottomTab(k as 'result' | 'input')}
        bottomContent={activeBottomTab === 'result' ? resultsArea : inputArea}
        tabActions={tabActions}
        primaryAction={primaryAction}
      />

      {/* 全屏编辑器（保留原全屏行为） */}
      <FullscreenCodeEditor
        open={isEditorFullscreen}
        onExit={() => setIsEditorFullscreen(false)}
        value={code}
        onChange={setCode}
        language={language}
        options={editorOptions}
        theme={ideSettings.theme}
      />

      <MySubmissionsDrawer
        open={mySubmissionsOpen}
        onClose={() => setMySubmissionsOpen(false)}
        submissions={mySubmissions}
        loading={mySubmissionsLoading}
        page={mySubmissionsPage}
        total={mySubmissionsTotal}
        pageSize={mySubmissionsPageSize}
        onPageChange={(page) => {
          setMySubmissionsPage(page);
          loadMySubmissions(page);
        }}
        currentSubmission={currentSubmission}
        onSubmissionChange={setCurrentSubmission}
      />

      {/* 评论抽屉 */}
      <ProblemCommentsDrawer
        open={commentsOpen}
        onClose={() => setCommentsOpen(false)}
        comments={comments}
        loading={commentLoading}
        content={commentContent}
        onContentChange={setCommentContent}
        replyTarget={replyTarget}
        onCancelReply={() => setReplyTarget(null)}
        submitting={commentSubmitting}
        onSubmit={handleSubmitComment}
        onReply={setReplyTarget}
        onDelete={handleDeleteComment}
        currentUserId={userInfo?.id}
        renderMarkdown={renderMarkdown}
        highlightedCommentId={highlightedCommentId}
        commentRefs={commentRefs}
      />

      {/* 答案正确庆祝动画 */}
      <SuccessCelebration
        visible={showCelebration}
        onClose={() => setShowCelebration(false)}
        title="🎉 恭喜通过！"
        subtitle="Accepted"
      />
    </div>
  );
};

export default ProblemDetail;
