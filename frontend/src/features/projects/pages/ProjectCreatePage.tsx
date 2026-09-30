import { useTranslation } from "react-i18next";
import { useNavigate } from "react-router";
import { PageHeader } from "@/components/PageHeader";
import { ProjectForm } from "../components/ProjectForm";
import { useCreateProject } from "../hooks";
import { emptyProjectForm } from "../schemas";

export default function ProjectCreatePage() {
  const { t } = useTranslation();
  const navigate = useNavigate();
  const create = useCreateProject();

  return (
    <div className="mx-auto max-w-2xl">
      <PageHeader title={t("pages.projectCreate.title")} />
      <ProjectForm
        defaultValues={emptyProjectForm}
        submitLabel={t("projects.form.create")}
        isPending={create.isPending}
        error={create.error}
        onSubmit={(input, { onError }) =>
          create.mutate(input, {
            onSuccess: (project) => void navigate(`/projects/${project.id}`, { replace: true }),
            onError,
          })
        }
      />
    </div>
  );
}
