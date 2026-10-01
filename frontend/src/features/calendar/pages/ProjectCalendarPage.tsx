import { ArrowLeft } from "lucide-react";
import { useTranslation } from "react-i18next";
import { Link, useParams } from "react-router";
import { PageSkeleton } from "@/components/PageSkeleton";
import { CarColorDot } from "@/features/projects/components/CarColorDot";
import { ProjectLoadError } from "@/features/projects/components/ProjectLoadError";
import { useProject } from "@/features/projects/hooks";
import { CalendarScreen } from "../components/CalendarScreen";

/** Scheduled tasks of one car. */
export default function ProjectCalendarPage() {
  const { t } = useTranslation();
  const projectId = useParams().projectId!;
  const project = useProject(projectId);

  if (project.isPending) return <PageSkeleton />;
  if (project.isError) return <ProjectLoadError error={project.error} retry={project.refetch} />;

  const car = project.data;
  return (
    <div className="space-y-4">
      <Link
        to={`/projects/${projectId}`}
        className="-ml-2 flex min-h-11 w-fit max-w-full items-center gap-2 rounded-xl px-2 text-sm font-medium text-text-secondary hover:text-text"
      >
        <ArrowLeft className="size-4 shrink-0" aria-hidden />
        <CarColorDot colorHex={car.colorHex} />
        <span className="truncate">
          {car.brand} {car.model}
        </span>
      </Link>
      <h1 className="text-2xl font-semibold tracking-tight">{t("pages.projectCalendar.title")}</h1>
      <CalendarScreen projectId={projectId} />
    </div>
  );
}
