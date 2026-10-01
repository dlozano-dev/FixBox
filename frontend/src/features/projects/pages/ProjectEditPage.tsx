import { useTranslation } from "react-i18next";
import { useNavigate, useParams } from "react-router";
import { PageHeader } from "@/components/PageHeader";
import { ErrorState } from "@/components/ErrorState";
import { PageSkeleton } from "@/components/PageSkeleton";
import { ProjectImagesSection } from "@/features/images/components/ProjectImagesSection";
import { DeleteProjectDialog } from "../components/DeleteProjectDialog";
import { ProjectForm } from "../components/ProjectForm";
import { ProjectLoadError } from "../components/ProjectLoadError";
import { useProject, useUpdateProject } from "../hooks";
import { toProjectForm } from "../schemas";

export default function ProjectEditPage() {
  const { t } = useTranslation();
  const navigate = useNavigate();
  const projectId = useParams().projectId!;
  const project = useProject(projectId);
  const update = useUpdateProject(projectId);

  if (project.isPending) return <PageSkeleton />;
  if (project.isError) return <ProjectLoadError error={project.error} retry={project.refetch} />;

  const car = project.data;
  const name = `${car.brand} ${car.model}`;
  if (car.myRole !== "OWNER") {
    return <ErrorState description={t("errors.codes.PROJECT_OWNER_REQUIRED")} />;
  }

  return (
    <div className="mx-auto max-w-2xl">
      <PageHeader title={t("pages.projectEdit.title")} />
      <div className="space-y-6">
        <ProjectForm
          defaultValues={toProjectForm(car)}
          submitLabel={t("projects.form.save")}
          isPending={update.isPending}
          error={update.error}
          onSubmit={(input, { onError }) =>
            update.mutate(input, {
              onSuccess: () => void navigate(`/projects/${projectId}`),
              onError,
            })
          }
        />
        <ProjectImagesSection projectId={projectId} images={car.images} />
        <section className="space-y-3 rounded-2xl border border-danger/40 bg-surface p-4">
          <h2 className="font-medium">{t("projects.delete.sectionTitle")}</h2>
          <p className="text-sm text-text-secondary">{t("projects.delete.sectionDescription")}</p>
          <DeleteProjectDialog
            projectId={projectId}
            name={name}
            onDeleted={() => void navigate("/", { replace: true })}
          />
        </section>
      </div>
    </div>
  );
}
