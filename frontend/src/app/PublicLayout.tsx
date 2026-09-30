import { Suspense } from "react";
import { useTranslation } from "react-i18next";
import { Outlet } from "react-router";
import { PageSkeleton } from "@/components/PageSkeleton";

/** Layout for auth and invitation screens: no app navigation. */
export function PublicLayout() {
  const { t } = useTranslation();
  return (
    <div className="mx-auto flex min-h-dvh w-full max-w-md flex-col px-4 py-8">
      <div className="mb-8 text-center text-2xl font-bold tracking-tight text-primary">
        {t("app.name")}
      </div>
      <main className="flex-1">
        <Suspense fallback={<PageSkeleton />}>
          <Outlet />
        </Suspense>
      </main>
    </div>
  );
}
