import { useTranslation } from "react-i18next";
import { Link } from "react-router";
import type { ProjectSummary } from "../hooks";
import { CarColorDot } from "./CarColorDot";
import { CarImagePlaceholder } from "./CarImagePlaceholder";

// TODO(FIX-060): show `mainImage.thumbUrl` (loading="lazy") when there is one.
export function ProjectCard({ project }: { project: ProjectSummary }) {
  const { t } = useTranslation();
  const subtitle = [project.year, project.version].filter(Boolean).join(" · ");
  return (
    <Link
      to={`/projects/${project.id}`}
      className="group block overflow-hidden rounded-2xl border bg-surface transition-colors outline-none hover:border-primary/40 focus-visible:ring-[3px] focus-visible:ring-primary/40"
    >
      <CarImagePlaceholder />
      <div className="flex items-start justify-between gap-3 p-4">
        <div className="min-w-0">
          <h2 className="flex items-center gap-2 font-semibold">
            <CarColorDot colorHex={project.colorHex} />
            <span className="truncate">
              {project.brand} {project.model}
            </span>
          </h2>
          <p className="mt-0.5 truncate text-sm text-text-secondary">{subtitle}</p>
        </div>
        {project.myRole === "MEMBER" ? (
          <span className="shrink-0 rounded-full bg-primary/10 px-2.5 py-1 text-xs font-medium text-primary">
            {t("projects.role.MEMBER")}
          </span>
        ) : null}
      </div>
    </Link>
  );
}
