import { CarFront, Plus } from "lucide-react";
import { useTranslation } from "react-i18next";
import { Link } from "react-router";
import { ErrorState } from "@/components/ErrorState";
import { PageHeader } from "@/components/PageHeader";
import { Button } from "@/components/ui/button";
import { UpcomingTasks } from "@/features/calendar/components/UpcomingTasks";
import { ProjectCard } from "../components/ProjectCard";
import { useProjects } from "../hooks";

// My cars, then the tasks scheduled in the next 14 days.
export default function DashboardPage() {
  const { t } = useTranslation();
  const projects = useProjects();

  return (
    <>
      <PageHeader title={t("pages.dashboard.title")}>
        {projects.data?.length ? (
          <Button asChild>
            <Link to="/projects/new">
              <Plus aria-hidden />
              {t("projects.add")}
            </Link>
          </Button>
        ) : null}
      </PageHeader>
      {projects.isPending ? (
        <CardsSkeleton />
      ) : projects.isError ? (
        <ErrorState
          action={
            <Button variant="outline" onClick={() => void projects.refetch()}>
              {t("common.retry")}
            </Button>
          }
        />
      ) : projects.data.length === 0 ? (
        <div className="flex flex-col items-center gap-3 rounded-2xl border border-dashed bg-surface px-6 py-12 text-center">
          <CarFront className="size-10 text-primary" strokeWidth={1.5} aria-hidden />
          <h2 className="text-lg font-semibold">{t("projects.empty.title")}</h2>
          <p className="max-w-sm text-text-secondary">{t("projects.empty.description")}</p>
          <Button asChild className="mt-2">
            <Link to="/projects/new">
              <Plus aria-hidden />
              {t("projects.add")}
            </Link>
          </Button>
        </div>
      ) : (
        <div className="space-y-8">
          <ul className="grid gap-4 sm:grid-cols-2 xl:grid-cols-3">
            {projects.data.map((project) => (
              <li key={project.id}>
                <ProjectCard project={project} />
              </li>
            ))}
          </ul>
          <UpcomingTasks />
        </div>
      )}
    </>
  );
}

function CardsSkeleton() {
  const { t } = useTranslation();
  return (
    <div role="status" aria-live="polite" className="grid gap-4 sm:grid-cols-2 xl:grid-cols-3">
      <span className="sr-only">{t("common.loading")}</span>
      {[0, 1].map((index) => (
        <div key={index} className="overflow-hidden rounded-2xl border bg-surface">
          <div className="aspect-video bg-border motion-safe:animate-pulse" />
          <div className="space-y-2 p-4">
            <div className="h-5 w-2/3 rounded bg-border motion-safe:animate-pulse" />
            <div className="h-4 w-1/3 rounded bg-border motion-safe:animate-pulse" />
          </div>
        </div>
      ))}
    </div>
  );
}
