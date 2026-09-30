import { useTranslation } from "react-i18next";
import { Link } from "react-router";
import { ApiError } from "@/api/client";
import { ErrorState } from "@/components/ErrorState";
import { Button } from "@/components/ui/button";

/** Error state for a car that failed to load; unknown cars and non-members look the same (404). */
export function ProjectLoadError({ error, retry }: { error: unknown; retry: () => unknown }) {
  const { t } = useTranslation();
  if (error instanceof ApiError && error.code === "PROJECT_NOT_FOUND") {
    return (
      <ErrorState
        title={t("projects.notFound.title")}
        description={t("projects.notFound.description")}
        action={
          <Button asChild variant="outline">
            <Link to="/">{t("common.backHome")}</Link>
          </Button>
        }
      />
    );
  }
  return (
    <ErrorState
      action={
        <Button variant="outline" onClick={() => void retry()}>
          {t("common.retry")}
        </Button>
      }
    />
  );
}
