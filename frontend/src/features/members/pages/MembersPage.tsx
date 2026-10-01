import { ArrowLeft } from "lucide-react";
import { useTranslation } from "react-i18next";
import { Link, useParams } from "react-router";
import { PageHeader } from "@/components/PageHeader";
import { PageSkeleton } from "@/components/PageSkeleton";
import { CarColorDot } from "@/features/projects/components/CarColorDot";
import { ProjectLoadError } from "@/features/projects/components/ProjectLoadError";
import { useProject } from "@/features/projects/hooks";
import { InvitationLinks } from "../components/InvitationLinks";
import { MemberList } from "../components/MemberList";

/** Members of a car; the owner also manages invitation links here. */
export default function MembersPage() {
  const { t } = useTranslation();
  const projectId = useParams().projectId!;
  const project = useProject(projectId);

  if (project.isPending) return <PageSkeleton />;
  if (project.isError) return <ProjectLoadError error={project.error} retry={project.refetch} />;

  const car = project.data;
  const name = `${car.brand} ${car.model}`;
  const isOwner = car.myRole === "OWNER";
  return (
    <div className="mx-auto max-w-2xl">
      <Link
        to={`/projects/${projectId}`}
        className="-ml-2 flex min-h-11 w-fit max-w-full min-w-0 items-center gap-2 rounded-xl px-2 text-sm font-medium text-text-secondary hover:text-text"
      >
        <ArrowLeft className="size-4 shrink-0" aria-hidden />
        <CarColorDot colorHex={car.colorHex} />
        <span className="truncate">{name}</span>
      </Link>
      <PageHeader title={t("pages.members.title")} />
      <div className="space-y-8">
        <MemberList projectId={projectId} isOwner={isOwner} carName={name} />
        {isOwner ? <InvitationLinks projectId={projectId} carName={name} /> : null}
      </div>
    </div>
  );
}
