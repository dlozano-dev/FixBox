import { lazy } from "react";
import { createBrowserRouter, type RouteObject } from "react-router";
import LoginPage from "@/features/auth/pages/LoginPage";
import { GuestRoute, ProtectedRoute } from "@/features/auth/ProtectedRoute";
import DashboardPage from "@/features/projects/pages/DashboardPage";
import { AppLayout } from "./AppLayout";
import { PublicLayout } from "./PublicLayout";
import { NotFoundPage, RouteError } from "./RouteError";

// Login and dashboard are eager; every other screen is lazy-loaded (docs/frontend.md §6).
const RegisterPage = lazy(() => import("@/features/auth/pages/RegisterPage"));
const VerifyEmailPage = lazy(() => import("@/features/auth/pages/VerifyEmailPage"));
const ForgotPasswordPage = lazy(() => import("@/features/auth/pages/ForgotPasswordPage"));
const ResetPasswordPage = lazy(() => import("@/features/auth/pages/ResetPasswordPage"));
const InvitePage = lazy(() => import("@/features/members/pages/InvitePage"));
const ProjectCreatePage = lazy(() => import("@/features/projects/pages/ProjectCreatePage"));
const ProjectOverviewPage = lazy(() => import("@/features/projects/pages/ProjectOverviewPage"));
const ProjectEditPage = lazy(() => import("@/features/projects/pages/ProjectEditPage"));
const MembersPage = lazy(() => import("@/features/members/pages/MembersPage"));
const ExpensesPage = lazy(() => import("@/features/expenses/pages/ExpensesPage"));
const ProjectCalendarPage = lazy(() => import("@/features/calendar/pages/ProjectCalendarPage"));
const TaskDetailPage = lazy(() => import("@/features/tasks/pages/TaskDetailPage"));
const CalendarPage = lazy(() => import("@/features/calendar/pages/CalendarPage"));
const ProfilePage = lazy(() => import("@/features/profile/pages/ProfilePage"));

// Routes from docs/product.md §5. App screens need a session; verify/reset/invite work either way.
export const routes: RouteObject[] = [
  {
    errorElement: <RouteError />,
    children: [
      {
        element: <PublicLayout />,
        children: [
          {
            element: <GuestRoute />,
            children: [
              { path: "login", element: <LoginPage /> },
              { path: "register", element: <RegisterPage /> },
              { path: "forgot-password", element: <ForgotPasswordPage /> },
            ],
          },
          { path: "verify-email", element: <VerifyEmailPage /> },
          { path: "reset-password", element: <ResetPasswordPage /> },
          { path: "invite/:token", element: <InvitePage /> },
        ],
      },
      {
        element: <ProtectedRoute />,
        children: [
          {
            element: <AppLayout />,
            children: [
              { index: true, element: <DashboardPage /> },
              { path: "projects/new", element: <ProjectCreatePage /> },
              { path: "projects/:projectId", element: <ProjectOverviewPage /> },
              { path: "projects/:projectId/edit", element: <ProjectEditPage /> },
              { path: "projects/:projectId/members", element: <MembersPage /> },
              { path: "projects/:projectId/expenses", element: <ExpensesPage /> },
              { path: "projects/:projectId/calendar", element: <ProjectCalendarPage /> },
              { path: "tasks/:taskId", element: <TaskDetailPage /> },
              { path: "calendar", element: <CalendarPage /> },
              { path: "me", element: <ProfilePage /> },
              { path: "*", element: <NotFoundPage /> },
            ],
          },
        ],
      },
    ],
  },
];

export const router = createBrowserRouter(routes);
