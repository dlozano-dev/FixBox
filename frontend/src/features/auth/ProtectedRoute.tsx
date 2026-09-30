import { useTranslation } from "react-i18next";
import { Navigate, Outlet, useLocation, useSearchParams } from "react-router";
import { ErrorState } from "@/components/ErrorState";
import { PageSkeleton } from "@/components/PageSkeleton";
import { Button } from "@/components/ui/button";
import { useMe } from "./hooks";
import { loginPath, safeNextPath } from "./redirect";

/** Screens that need a session; without one, go to `/login?next=<current path>`. */
export function ProtectedRoute() {
  const me = useMe();
  const location = useLocation();

  if (me.isPending) return <SessionLoading />;
  if (me.isError) return <SessionError onRetry={() => void me.refetch()} />;
  if (!me.data) {
    return <Navigate to={loginPath(location.pathname + location.search)} replace />;
  }
  return <Outlet />;
}

/** Login, register and forgot-password: a logged-in user goes straight to `?next=` or home. */
export function GuestRoute() {
  const me = useMe();
  const [searchParams] = useSearchParams();

  if (me.isPending) return <PageSkeleton />;
  if (me.data) return <Navigate to={safeNextPath(searchParams.get("next"))} replace />;
  return <Outlet />;
}

function SessionLoading() {
  return (
    <div className="mx-auto max-w-4xl px-4 pt-6">
      <PageSkeleton />
    </div>
  );
}

function SessionError({ onRetry }: { onRetry: () => void }) {
  const { t } = useTranslation();
  return (
    <div className="mx-auto max-w-md px-4 py-12">
      <ErrorState action={<Button onClick={onRetry}>{t("common.retry")}</Button>} />
    </div>
  );
}
