import { Card, Spin, Progress, Statistic, Button, DataTable, DataColumn, Grid } from '@/components';
import {
  PieChart,
  Pie,
  Cell,
  BarChart,
  Bar,
  LineChart,
  Line,
  XAxis,
  YAxis,
  CartesianGrid,
  Tooltip,
  Legend,
  ResponsiveContainer,
} from 'recharts';
import { AlertCircle, BarChart3, RefreshCw, BookOpen, Users, Code2, Trophy, TrendingUp } from 'lucide-react';
import Select from '@/components/ui/select';
import {
  useAdminStatistics,
  CHART_ANIMATION,
  type DailySubmission,
  type ErrorPatternStat,
  type LanguageStat,
  type SolvedProblemItem,
} from '@/hooks/admin/useAdminStatistics';

const AdminStatistics: React.FC = () => {
  const {
    errorPatterns,
    platformStats,
    loadingError,
    loadingPlatform,
    platformDays,
    setPlatformDays,
    learningData,
    loadingLearning,
    learningDays,
    setLearningDays,
    learningUserId,
    setLearningUserId,
    userOptions,
    loadingUserOptions,
    activeTab,
    setActiveTab,
    loadErrorPatterns,
    loadPlatformStats,
    loadLearningAnalytics,
    totalError,
    errorChartData,
    languageChartData,
    dailyChartData,
  } = useAdminStatistics();

  return (
    <div className="flex h-full min-h-0 flex-col overflow-hidden text-gray-900">
      <div className="flex min-h-0 flex-1 flex-col overflow-hidden rounded-2xl border border-gray-100 bg-white shadow-sm">
        <div className="flex items-center justify-between gap-2 border-b border-gray-50 bg-gray-50/50 p-4">
          <div className="flex gap-2 rounded-full bg-slate-100 p-1">
            {[
              { key: 'error' as const, label: <span className="flex items-center gap-2"><AlertCircle className="w-4 h-4" />常见错误模式统计</span> },
              { key: 'platform' as const, label: <span className="flex items-center gap-2"><BarChart3 className="w-4 h-4" />平台数据分析</span> },
              { key: 'learning' as const, label: <span className="flex items-center gap-2"><TrendingUp className="w-4 h-4" />用户学习分析</span> },
            ].map((tab) => (
              <button
                key={tab.key}
                type="button"
                onClick={() => setActiveTab(tab.key)}
                className={`rounded-full px-5 py-2 text-sm font-semibold transition-all duration-200 ${
                  activeTab === tab.key
                    ? 'bg-white text-blue-700 shadow-sm shadow-slate-200'
                    : 'text-slate-500 hover:bg-white/60 hover:text-slate-800'
                }`}
              >
                {tab.label}
              </button>
            ))}
          </div>
          <div className="flex items-center gap-2">
            <Button
              icon={<RefreshCw className="w-4 h-4" />}
              onClick={() => {
                if (activeTab === 'error') loadErrorPatterns();
                else if (activeTab === 'platform') loadPlatformStats();
                else loadLearningAnalytics();
              }}
            >
              刷新
            </Button>
          </div>
        </div>

        <div className="min-h-0 flex-1 overflow-y-auto p-6">
          {activeTab === 'error' && (
            <>
                <div className="flex justify-end mb-4">
                  <RefreshCw
                    className="w-5 h-5 cursor-pointer hover:opacity-70"
                    onClick={loadErrorPatterns}
                  />
                </div>
                <Spin spinning={loadingError}>
                  {errorPatterns.length > 0 && (
                    <div className="mb-6" style={{ height: 320 }}>
                      <ResponsiveContainer width="100%" height="100%">
                        <PieChart>
                          <Pie
                            data={errorChartData}
                            cx="50%"
                            cy="50%"
                            innerRadius={60}
                            outerRadius={120}
                            paddingAngle={3}
                            cornerRadius={6}
                            dataKey="value"
                            nameKey="name"
                            label={({ name, percent }) => `${name} ${(percent * 100).toFixed(1)}%`}
                            isAnimationActive
                            animationBegin={CHART_ANIMATION.begin}
                            animationDuration={CHART_ANIMATION.duration}
                            animationEasing={CHART_ANIMATION.easing}
                          >
                            {errorChartData.map((entry, index) => (
                              <Cell key={`cell-${index}`} fill={entry.fill} />
                            ))}
                          </Pie>
                          <Tooltip formatter={(value: number) => [`${value} 次`, '提交数']} />
                          <Legend />
                        </PieChart>
                      </ResponsiveContainer>
                    </div>
                  )}
                  <DataTable<ErrorPatternStat> rowKey="status" rows={errorPatterns} pagination={false} size="middle">
                    <DataColumn<ErrorPatternStat> header="判题状态" cell={(pattern) => pattern.status || '(空)'} />
                    <DataColumn<ErrorPatternStat> header="提交数" width={120} cell={(pattern) => pattern.count || 0} />
                    <DataColumn<ErrorPatternStat>
                      header="占比"
                      width={200}
                      cell={(pattern) => {
                        const percent = totalError > 0 ? ((pattern.count || 0) / totalError) * 100 : 0;
                        return <Progress percent={Math.round(percent * 10) / 10} size="small" />;
                      }}
                    />
                  </DataTable>
                  {!loadingError && errorPatterns.length === 0 && (
                    <div className="text-center py-8" style={{ color: 'var(--gemini-text-secondary)' }}>
                      暂无提交记录
                    </div>
                  )}
                </Spin>
            </>
          )}
          {activeTab === 'platform' && (
              <div className="space-y-6">
                <div>
                  <div className="flex flex-wrap items-center justify-between gap-4 mb-4">
                    <span style={{ color: 'var(--gemini-text-secondary)' }}>统计维度</span>
                    <Select
                      value={platformDays}
                      onChange={setPlatformDays}
                      options={[
                        { value: 7, label: '最近 7 天' },
                        { value: 14, label: '最近 14 天' },
                        { value: 30, label: '最近 30 天' },
                        { value: 60, label: '最近 60 天' },
                      ]}
                      style={{ width: 140 }}
                    />
                    <RefreshCw
                      className="w-5 h-5 cursor-pointer hover:opacity-70"
                      onClick={loadPlatformStats}
                    />
                  </div>
                  <Spin spinning={loadingPlatform}>
                    {platformStats && (
                      <>
                        <div className="mb-6 grid gap-4 sm:grid-cols-2 md:grid-cols-4">
                          <Card size="small" className="text-center">
                            <Statistic
                              title="题目总数"
                              value={platformStats.problemCount}
                              prefix={<BookOpen className="w-5 h-5" style={{ color: 'var(--gemini-accent)' }} />}
                            />
                          </Card>
                          <Card size="small" className="text-center">
                            <Statistic
                              title="用户总数"
                              value={platformStats.userCount}
                              prefix={<Users className="w-5 h-5" style={{ color: '#34a853' }} />}
                            />
                          </Card>
                          <Card size="small" className="text-center">
                            <Statistic
                              title="提交总数"
                              value={platformStats.submissionCount}
                              prefix={<Code2 className="w-5 h-5" style={{ color: '#f9ab00' }} />}
                            />
                          </Card>
                          <Card size="small" className="text-center">
                            <Statistic
                              title="比赛场次"
                              value={platformStats.competitionCount}
                              prefix={<Trophy className="w-5 h-5" style={{ color: '#9334e6' }} />}
                            />
                          </Card>
                        </div>

                        <Grid largeColumns={2}>
                          <Grid.Item>
                            <Card size="small" title="每日提交趋势（折线图）" className="mb-4">
                              {dailyChartData.length > 0 ? (
                                <div style={{ height: 280 }}>
                                  <ResponsiveContainer width="100%" height="100%">
                                    <LineChart data={dailyChartData} margin={{ top: 8, right: 8, left: 0, bottom: 0 }}>
                                      <CartesianGrid strokeDasharray="3 3" stroke="var(--gemini-border)" />
                                      <XAxis dataKey="date" tick={{ fontSize: 12 }} />
                                      <YAxis tick={{ fontSize: 12 }} />
                                      <Tooltip
                                        formatter={(value: number) => [`${value} 次`, '提交数']}
                                        labelFormatter={(label) => `日期: ${label}`}
                                      />
                                      <Legend />
                                      <Line
                                        type="monotone"
                                        dataKey="count"
                                        name="提交数"
                                        stroke="#1a73e8"
                                        strokeWidth={2}
                                        dot={{ fill: '#1a73e8', r: 4 }}
                                        activeDot={{ r: 6, strokeWidth: 2, stroke: '#fff' }}
                                        isAnimationActive
                                        animationBegin={CHART_ANIMATION.begin}
                                        animationDuration={CHART_ANIMATION.duration}
                                        animationEasing={CHART_ANIMATION.easing}
                                      />
                                    </LineChart>
                                  </ResponsiveContainer>
                                </div>
                              ) : (
                                <div className="py-8 text-center" style={{ color: 'var(--gemini-text-secondary)' }}>
                                  该时段暂无提交数据
                                </div>
                              )}
                            </Card>
                          </Grid.Item>
                          <Grid.Item>
                            <Card size="small" title="语言分布（饼图）" className="mb-4">
                              {languageChartData.length > 0 ? (
                                <div style={{ height: 280 }}>
                                  <ResponsiveContainer width="100%" height="100%">
                                    <PieChart>
                                      <Pie
                                        data={languageChartData}
                                        cx="50%"
                                        cy="50%"
                                        innerRadius={50}
                                        outerRadius={100}
                                        paddingAngle={3}
                                        cornerRadius={6}
                                        dataKey="count"
                                        nameKey="name"
                                        label={({ name, percent }) => `${name} ${(percent * 100).toFixed(1)}%`}
                                        isAnimationActive
                                        animationBegin={CHART_ANIMATION.begin}
                                        animationDuration={CHART_ANIMATION.duration}
                                        animationEasing={CHART_ANIMATION.easing}
                                      >
                                        {languageChartData.map((entry, index) => (
                                          <Cell key={`cell-${index}`} fill={entry.fill} />
                                        ))}
                                      </Pie>
                                      <Tooltip formatter={(value: number) => [`${value} 次`, '提交数']} />
                                      <Legend />
                                    </PieChart>
                                  </ResponsiveContainer>
                                </div>
                              ) : (
                                <div className="py-8 text-center" style={{ color: 'var(--gemini-text-secondary)' }}>
                                  暂无语言分布数据
                                </div>
                              )}
                            </Card>
                          </Grid.Item>
                        </Grid>

                        <Grid largeColumns={2}>
                          <Grid.Item>
                            <Card size="small" title="每日提交量（柱状图）" className="mb-4">
                              {dailyChartData.length > 0 ? (
                                <div style={{ height: 280 }}>
                                  <ResponsiveContainer width="100%" height="100%">
                                    <BarChart data={dailyChartData} margin={{ top: 8, right: 8, left: 0, bottom: 0 }}>
                                      <CartesianGrid strokeDasharray="3 3" stroke="var(--gemini-border)" />
                                      <XAxis dataKey="date" tick={{ fontSize: 12 }} />
                                      <YAxis tick={{ fontSize: 12 }} />
                                      <Tooltip
                                        formatter={(value: number) => [`${value} 次`, '提交数']}
                                        labelFormatter={(label) => `日期: ${label}`}
                                      />
                                      <Bar
                                        dataKey="count"
                                        name="提交数"
                                        fill="#1a73e8"
                                        radius={[6, 6, 0, 0]}
                                        maxBarSize={48}
                                        isAnimationActive
                                        animationBegin={CHART_ANIMATION.begin}
                                        animationDuration={CHART_ANIMATION.duration}
                                        animationEasing={CHART_ANIMATION.easing}
                                      />
                                    </BarChart>
                                  </ResponsiveContainer>
                                </div>
                              ) : (
                                <div className="py-8 text-center" style={{ color: 'var(--gemini-text-secondary)' }}>
                                  该时段暂无提交数据
                                </div>
                              )}
                            </Card>
                          </Grid.Item>
                          <Grid.Item>
                            <Card size="small" title="语言分布（柱状图）">
                              {languageChartData.length > 0 ? (
                                <div style={{ height: 280 }}>
                                  <ResponsiveContainer width="100%" height="100%">
                                    <BarChart data={languageChartData} margin={{ top: 8, right: 8, left: 0, bottom: 0 }}>
                                      <CartesianGrid strokeDasharray="3 3" stroke="var(--gemini-border)" />
                                      <XAxis dataKey="name" tick={{ fontSize: 12 }} />
                                      <YAxis tick={{ fontSize: 12 }} />
                                      <Tooltip formatter={(value: number) => [`${value} 次`, '提交数']} />
                                      <Bar
                                        dataKey="count"
                                        name="提交数"
                                        radius={[6, 6, 0, 0]}
                                        maxBarSize={56}
                                        isAnimationActive
                                        animationBegin={CHART_ANIMATION.begin}
                                        animationDuration={CHART_ANIMATION.duration}
                                        animationEasing={CHART_ANIMATION.easing}
                                      >
                                        {languageChartData.map((entry, index) => (
                                          <Cell key={`cell-${index}`} fill={entry.fill} />
                                        ))}
                                      </Bar>
                                    </BarChart>
                                  </ResponsiveContainer>
                                </div>
                              ) : (
                                <div className="py-8 text-center" style={{ color: 'var(--gemini-text-secondary)' }}>
                                  暂无语言分布数据
                                </div>
                              )}
                            </Card>
                          </Grid.Item>
                        </Grid>

                        <div className="grid gap-4">
                          <div>
                            <Card size="small" title="数据明细">
                              <DataTable<DailySubmission> rowKey="date" rows={platformStats.dailySubmissions || []} pagination={{ pageSize: 10 }} size="small">
                                <DataColumn<DailySubmission> header="日期" width={140} cell={(day) => day.date} />
                                <DataColumn<DailySubmission> header="提交数" width={120} cell={(day) => day.count} />
                              </DataTable>
                            </Card>
                          </div>
                          <div>
                            <Card size="small" title="语言分布明细">
                              <DataTable<LanguageStat> rowKey="language" rows={platformStats.languageDistribution || []} pagination={false} size="small">
                                <DataColumn<LanguageStat> header="语言" width={120} cell={(language) => language.language} />
                                <DataColumn<LanguageStat> header="提交数" width={120} cell={(language) => language.count} />
                              </DataTable>
                            </Card>
                          </div>
                        </div>
                      </>
                    )}
                    {!loadingPlatform && !platformStats && (
                      <div className="text-center py-8" style={{ color: 'var(--gemini-text-secondary)' }}>
                        加载失败或暂无数据
                      </div>
                    )}
                  </Spin>
                </div>
              </div>
          )}
          {activeTab === 'learning' && (
            <>
                <div className="flex flex-wrap items-center gap-4 mb-4">
                  <span style={{ color: 'var(--gemini-text-secondary)' }}>选择用户</span>
                  <Select
                    value={learningUserId}
                    onChange={(v) => setLearningUserId(v ?? 0)}
                    loading={loadingUserOptions}
                    style={{ width: 220 }}
                    options={[
                      { value: 0, label: '当前用户' },
                      ...userOptions.map((u) => ({ value: u.id, label: `${u.name} (ID:${u.id})` })),
                    ]}
                  />
                  <Select
                    value={learningDays}
                    onChange={setLearningDays}
                    options={[
                      { value: 7, label: '最近 7 天' },
                      { value: 14, label: '最近 14 天' },
                      { value: 30, label: '最近 30 天' },
                      { value: 60, label: '最近 60 天' },
                    ]}
                    style={{ width: 120 }}
                  />
                  <Button type="primary" onClick={loadLearningAnalytics} loading={loadingLearning}>
                    查询
                  </Button>
                  <RefreshCw className="w-5 h-5 cursor-pointer hover:opacity-70" onClick={loadLearningAnalytics} />
                </div>
                <Spin spinning={loadingLearning}>
                  {learningData && (
                    <>
                      <Grid columns={2} mediumColumns={4} className="mb-4">
                        <Grid.Item>
                          <Card size="small" className="text-center">
                            <Statistic title="用户" value={learningData.userName} />
                          </Card>
                        </Grid.Item>
                        <Grid.Item>
                          <Card size="small" className="text-center">
                            <Statistic title="通过题数" value={learningData.totalSolved} />
                          </Card>
                        </Grid.Item>
                        <Grid.Item>
                          <Card size="small" className="text-center">
                            <Statistic title="总提交数" value={learningData.totalSubmit} />
                          </Card>
                        </Grid.Item>
                        <Grid.Item>
                          <Card size="small" className="text-center">
                            <Statistic title="通过率(%)" value={learningData.passRate} precision={1} suffix="%" />
                          </Card>
                        </Grid.Item>
                      </Grid>
                      {learningData.dailySubmissions && learningData.dailySubmissions.length > 0 && (
                        <Card size="small" title="近期提交趋势" className="mb-4">
                          <div style={{ height: 260 }}>
                            <ResponsiveContainer width="100%" height="100%">
                              <LineChart data={learningData.dailySubmissions} margin={{ top: 8, right: 8, left: 0, bottom: 0 }}>
                                <CartesianGrid strokeDasharray="3 3" stroke="var(--gemini-border)" />
                                <XAxis dataKey="date" tick={{ fontSize: 12 }} />
                                <YAxis tick={{ fontSize: 12 }} />
                                <Tooltip formatter={(v: number) => [`${v} 次`, '提交数']} labelFormatter={(l) => `日期: ${l}`} />
                                <Line type="monotone" dataKey="count" name="提交数" stroke="#34a853" strokeWidth={2} dot={{ r: 4 }} isAnimationActive animationDuration={CHART_ANIMATION.duration} animationEasing={CHART_ANIMATION.easing} />
                              </LineChart>
                            </ResponsiveContainer>
                          </div>
                        </Card>
                      )}
                      <Card size="small" title="已通过题目列表">
                        <DataTable<SolvedProblemItem> rowKey="problemId" size="small" pagination={{ pageSize: 10 }} rows={learningData.solvedProblems || []}>
                          <DataColumn<SolvedProblemItem> header="题号" width={90} cell={(problem) => problem.problemId} />
                          <DataColumn<SolvedProblemItem> header="标题" cell={(problem) => problem.title} />
                          <DataColumn<SolvedProblemItem> header="难度" width={90} cell={(problem) => problem.difficulty || '-'} />
                          <DataColumn<SolvedProblemItem> header="标签" width={180} cell={(problem) => problem.tags?.length ? problem.tags.join(', ') : '-'} />
                        </DataTable>
                      </Card>
                    </>
                  )}
                  {!loadingLearning && !learningData && (
                    <div className="text-center py-8" style={{ color: 'var(--gemini-text-secondary)' }}>选择条件后点击查询</div>
                  )}
                </Spin>
            </>
          )}
        </div>
      </div>
    </div>
  );
};

export default AdminStatistics;

