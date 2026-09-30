import { useTranslation } from "react-i18next";
import { Link } from "react-router";
import { ErrorState } from "@/components/ErrorState";
import { Button } from "@/components/ui/button";

export function RouteError() {
  const { t } = useTranslation();
  return (
    <div className="mx-auto max-w-md px-4 py-12">
      <ErrorState
        action={<Button onClick={() => window.location.reload()}>{t("common.retry")}</Button>}
      />
      <div className="mt-4 text-center">
        <Button asChild variant="link">
          <Link to="/">{t("common.backHome")}</Link>
        </Button>
      </div>
    </div>
  );
}

export function NotFoundPage() {
  const { t } = useTranslation();
  return (
    <ErrorState
      title={t("errors.notFound.title")}
      description={t("errors.notFound.description")}
      action={
        <Button asChild>
          <Link to="/">{t("common.backHome")}</Link>
        </Button>
      }
    />
  );
}
