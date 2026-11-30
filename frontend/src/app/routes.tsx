import { lazy, Suspense, type ReactNode } from 'react';
import { Route, Routes } from 'react-router-dom';
import LoadingState from '@/components/common/loading-state';
import RootLayout from './layout';

// 路由级按需加载：每个页面独立 chunk，首屏只加载当前路由需要的代码
const HomePage = lazy(() => import('./page'));
const LoginPage = lazy(() => import('./login/page'));
const RegisterPage = lazy(() => import('./register/page'));
const ForgotPasswordPage = lazy(() => import('./forgot-password/page'));
const AdminPage = lazy(() => import('./admin/page'));
const ProblemsPage = lazy(() => import('./problems/page'));
const ProblemDetailPage = lazy(() => import('./problem/[id]/page'));
const SubmissionsPage = lazy(() => import('./submissions/page'));
const RanklistPage = lazy(() => import('./ranklist/page'));
const CompetitionsPage = lazy(() => import('./competitions/page'));
const CompetitionDetailPage = lazy(() => import('./competition/[id]/page'));
const CompetitionRanklistPage = lazy(() => import('./competition/[id]/ranklist/page'));
const CompetitionSubmissionsPage = lazy(() => import('./competition/[id]/submissions/page'));
const CompetitionProblemDetailPage = lazy(() => import('./competition/[competitionId]/problem/[id]/page'));
const PracticesPage = lazy(() => import('./practices/page'));
const PracticeDetailPage = lazy(() => import('./practice/[id]/page'));
const SolutionListPage = lazy(() => import('./problem/[problemId]/solutions/page'));
const SolutionDetailPage = lazy(() => import('./problem/[problemId]/solutions/[solveId]/page'));
const SolutionPublishPage = lazy(() => import('./problem/[problemId]/solutions/publish/page'));
const SolutionsPage = lazy(() => import('./solutions/page'));
const SettingsPage = lazy(() => import('./settings/page'));
const UserProfilePage = lazy(() => import('./user/[userId]/page'));
const NotificationsPage = lazy(() => import('./notifications/page'));
const NotificationDetailPage = lazy(() => import('./notification/[id]/page'));
const AboutPage = lazy(() => import('./about/page'));

function RouteFallback() {
  return (
    <div className="flex min-h-[60vh] w-full items-center justify-center">
      <LoadingState title="页面加载中..." />
    </div>
  );
}

function PageBoundary({ children }: { children: ReactNode }) {
  return <Suspense fallback={<RouteFallback />}>{children}</Suspense>;
}

export default function AppRoutes() {
  return (
    <Suspense fallback={<RouteFallback />}>
      <Routes>
        <Route path="/login" element={<LoginPage />} />
        <Route path="/register" element={<RegisterPage />} />
        <Route path="/forgot-password" element={<ForgotPasswordPage />} />
        <Route path="/admin/*" element={<AdminPage />} />
        <Route path="/competition/:id/ranklist" element={<CompetitionRanklistPage />} />
        <Route
          path="/*"
          element={
            <RootLayout>
              {/* 布局保持常驻，只对内容区做 Suspense，切页时侧边栏不闪 */}
              <PageBoundary>
                <Routes>
                  <Route path="/" element={<HomePage />} />
                  <Route path="/problems" element={<ProblemsPage />} />
                  <Route path="/problem/:id" element={<ProblemDetailPage />} />
                  <Route path="/submissions" element={<SubmissionsPage />} />
                  <Route path="/ranklist" element={<RanklistPage />} />
                  <Route path="/competitions" element={<CompetitionsPage />} />
                  <Route path="/competition/:id" element={<CompetitionDetailPage />} />
                  <Route path="/competition/:id/submissions" element={<CompetitionSubmissionsPage />} />
                  <Route path="/competition/:competitionId/problem/:id" element={<CompetitionProblemDetailPage />} />
                  <Route path="/practices" element={<PracticesPage />} />
                  <Route path="/practice/:id" element={<PracticeDetailPage />} />
                  <Route path="/problem/:problemId/solutions" element={<SolutionListPage />} />
                  <Route path="/problem/:problemId/solutions/:solveId" element={<SolutionDetailPage />} />
                  <Route path="/problem/:problemId/solutions/publish" element={<SolutionPublishPage />} />
                  <Route path="/solutions" element={<SolutionsPage />} />
                  <Route path="/settings" element={<SettingsPage />} />
                  <Route path="/user/:userId" element={<UserProfilePage />} />
                  <Route path="/notifications" element={<NotificationsPage />} />
                  <Route path="/notification/:id" element={<NotificationDetailPage />} />
                  <Route path="/about" element={<AboutPage />} />
                </Routes>
              </PageBoundary>
            </RootLayout>
          }
        />
      </Routes>
    </Suspense>
  );
}
