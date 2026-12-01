import { Card, Tag, Modal, Button, Spin } from '@/components';
import { ArrowLeft, MessageSquare, History, Trophy, CheckCircle2 } from 'lucide-react';
import 'highlight.js/styles/github.css';
import 'katex/dist/katex.min.css';
import { Select } from '@/components';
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

// 仅在比赛题目页启动 Monaco 预加载，避免全站首屏下载编辑器
preloadMonacoEditor();
import { useCompetitionProblemDetail } from '@/hooks/competition/useCompetitionProblemDetail';

const CompetitionProblemDetail: React.FC = () => {
  const {
    competitionId,
    navigate,
    userInfo,
    problem,
    loading,
    languageOptions,
    language,
    setLanguage,
    code,
    setCode,
    runResult,
    codeLoading,
    comments,
    commentLoading,
    commentContent,
    setCommentContent,
    replyTarget,
    setReplyTarget,
    commentSubmitting,
    isCompetitionOpen,
    isCompetitionEnd,
    isUserCompetitionEnded,
    isOiCompetition,
    isIoiCompetition,
    submitDisabledReason,
    competitionStatusLoaded,
    finishCompetitionLoading,
    finishCompetitionModalOpen,
    setFinishCompetitionModalOpen,
    isEditorFullscreen,
    setIsEditorFullscreen,
    ideSettings,
    setIdeSettings,
    showCelebration,
    setShowCelebration,
    activeBottomTab,
    setActiveBottomTab,
    commentsOpen,
    setCommentsOpen,
    competitionProblems,
    competitionProblemsLoading,
    currentCompetitionProblem,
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
    activeExampleTab,
    modifiedExamples,
    isCustomTest,
    currentTestInput,
    editorOptions,
    toggleEditorFullscreen,
    renderMarkdown,
    handleTestInputChange,
    loadExampleInput,
    handleTestCode,
    handleSubmitCode,
    handleFinishCompetition,
    handleSubmitComment,
    handleDeleteComment,
    loadMySubmissions,
    openMySubmissions,
  } = useCompetitionProblemDetail();

  if (loading) {
    return (
      <div className="min-h-screen flex items-center justify-center bg-gradient-to-br from-slate-50 to-blue-50">
        <Spin spinning />
      </div>
    );
  }

  if (!problem) {
    return (
      <div className="min-h-screen flex items-center justify-center bg-gradient-to-br from-slate-50 to-blue-50">
        <Card className="!rounded-2xl !shadow-lg">题目不存在</Card>
      </div>
    );
  }

  // ---- 顶部操作栏 ----
  const topBar = (
    <>
      <Button
        variant="outlined"
        className="!text-[var(--gemini-text-primary)] hover:!text-[var(--gemini-accent-strong)]"
        icon={<ArrowLeft className="w-4 h-4" />}
        onClick={() => navigate(`/competition/${competitionId}`)}
      >
        返回题目列表
      </Button>
      <div className="flex items-center gap-3 min-w-0 flex-none" title={`#${problem.id} - ${problem.title}`}>
        <Select
          value={problem.id}
          loading={competitionProblemsLoading}
          placeholder="切换题目"
          className="w-56 max-w-[min(28vw,224px)]"
          maxVisibleOptions={10}
          onChange={(targetId) => {
            if (String(targetId) !== String(problem.id)) {
              navigate(`/competition/${competitionId}/problem/${targetId}`);
            }
          }}
          options={competitionProblems.map((item, index) => ({
            value: item.id,
            label: (
              <span className="flex min-w-0 items-center gap-2">
                <span className="min-w-0 flex-1 truncate">
                  {String.fromCharCode('A'.charCodeAt(0) + index)}. {item.title}
                </span>
                {item.isSolved ? (
                  <span
                    className="inline-flex h-5 w-5 shrink-0 items-center justify-center rounded-full"
                    style={{
                      backgroundColor: 'rgba(22, 163, 74, 0.12)',
                      color: 'var(--gemini-success, #16a34a)',
                    }}
                    title="已通过"
                  >
                    <CheckCircle2 className="h-3.5 w-3.5" strokeWidth={2.6} />
                  </span>
                ) : item.isSaved ? (
                  <span
                    className="inline-flex h-5 shrink-0 items-center rounded px-1 text-[11px]"
                    style={{
                      backgroundColor: 'rgba(26, 115, 232, 0.12)',
                      color: 'var(--gemini-info, #1a73e8)',
                    }}
                    title="已保存"
                  >
                    已保存
                  </span>
                ) : null}
              </span>
            ),
          }))}
        />
      </div>
      <ProblemStatPills
        timeLimit={problem.timeLimit}
        memoryLimit={problem.memoryLimit}
        submitCount={currentCompetitionProblem?.submitCount ?? problem.submitCount ?? 0}
        passCount={currentCompetitionProblem?.passCount ?? problem.passCount ?? 0}
      />
      <div className="flex-auto" />
      <div className="flex items-center gap-2 flex-none">
        {isCompetitionEnd && (
          <Tag color="red">比赛已结束</Tag>
        )}
        <Button
          variant="outlined"
          className="!text-[var(--gemini-text-primary)] hover:!text-[var(--gemini-accent-strong)]"
          icon={<Trophy className="w-4 h-4" />}
          onClick={() => navigate(`/competition/${competitionId}/ranklist`, {
            state: { returnTo: `/competition/${competitionId}/problem/${problem.id}` },
          })}
        >
          排行榜
        </Button>
        <Button
          variant="outlined"
          className="!text-[var(--gemini-text-primary)] hover:!text-[var(--gemini-accent-strong)]"
          icon={<History className="w-4 h-4" />}
          onClick={openMySubmissions}
        >
          本题我的提交记录
        </Button>
        {!isCompetitionOpen && (
          <Button
            variant="outlined"
            className="!text-[var(--gemini-text-primary)] hover:!text-[var(--gemini-accent-strong)]"
            icon={<MessageSquare className="w-4 h-4" />}
            onClick={() => setCommentsOpen(true)}
          >
            评论 {comments.length ? `(${comments.length})` : ''}
          </Button>
        )}
        {!competitionStatusLoaded ? (
          <Button disabled loading>
            状态加载中
          </Button>
        ) : isUserCompetitionEnded ? (
          <Button disabled danger>
            你已结束比赛
          </Button>
        ) : !isCompetitionEnd && (
          <Button
            danger
            loading={finishCompetitionLoading}
            className="!text-red-700 hover:!text-red-800"
            onClick={() => setFinishCompetitionModalOpen(true)}
          >
            结束比赛
          </Button>
        )}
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
      renderMarkdown={renderMarkdown}
      showEmptyHint={false}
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
      {isOiCompetition
        ? '点击右上角「保存」后，代码将在比赛结束后统一评测。'
        : '点击右上角「自测运行」或「保存并提交」后，结果将显示在此处。'}
    </div>
  );

  // ---- Tab 右侧次级操作（自测运行） ----
  const tabActions = (
    <Button
      loading={codeLoading.test}
      onClick={handleTestCode}
      disabled={isCompetitionEnd || isUserCompetitionEnded || codeLoading.submit}
      style={{ padding: '0 16px', height: 32, fontSize: 14 }}
      title={submitDisabledReason || undefined}
    >
      {isCompetitionEnd || isUserCompetitionEnded ? (submitDisabledReason || '比赛已结束') : codeLoading.test ? '运行中...' : '自测运行'}
    </Button>
  );

  // ---- 最右主操作（保存并提交） ----
  const primaryAction = (
    <Button
      type="primary"
      loading={codeLoading.submit}
      onClick={handleSubmitCode}
      disabled={isCompetitionEnd || isUserCompetitionEnded || codeLoading.test}
      style={{ padding: '0 18px', height: 34, fontSize: 14, fontWeight: 500 }}
      title={submitDisabledReason || undefined}
    >
      {isCompetitionEnd || isUserCompetitionEnded
        ? (submitDisabledReason || '比赛已结束')
        : codeLoading.submit
          ? (isOiCompetition ? '保存中...' : '提交中...')
          : (isOiCompetition ? '保存' : '保存并提交')}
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
        storageKey={`competition-problem-workbench:${competitionId}:${problem.id}`}
        topBar={topBar}
        leftPanel={leftPanel}
        editorHeader={editorHeader}
        editor={
          isEditorFullscreen ? (
            <div className="w-full h-full flex items-center justify-center text-sm" style={{ color: 'var(--gemini-text-disabled)' }}>
              代码已在全屏中编辑…
            </div>
          ) : (
            <CodeEditor
              value={code}
              onChange={setCode}
              language={language}
              height="100%"
              options={editorOptions}
              theme={ideSettings.theme}
            />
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
        showTestcaseColumn={isIoiCompetition}
      />

      <Modal
        title="确认结束本场比赛？"
        open={finishCompetitionModalOpen}
        onOk={handleFinishCompetition}
        onCancel={() => setFinishCompetitionModalOpen(false)}
        okText="确认结束"
        cancelText="取消"
        okButtonProps={{ danger: true, loading: finishCompetitionLoading }}
        confirmLoading={finishCompetitionLoading}
        centered
      >
        <div className="space-y-2">
          <p>确认后你将无法再次提交本场比赛的任何题目。</p>
        </div>
      </Modal>

      {/* 评论抽屉 — 仅比赛结束后可用 */}
      {!isCompetitionOpen && (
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
        />
      )}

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

export default CompetitionProblemDetail;
