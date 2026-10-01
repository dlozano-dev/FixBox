import { LogOut, UserMinus } from "lucide-react";
import { useTranslation } from "react-i18next";
import { useNavigate } from "react-router";
import { Avatar } from "@/components/Avatar";
import { ErrorState } from "@/components/ErrorState";
import { Button } from "@/components/ui/button";
import { useMe } from "@/features/auth/hooks";
import { formatDate } from "@/lib/format";
import { useLeaveProject, useMembers, useRemoveMember, type ProjectMember } from "../hooks";
import { ConfirmDialog } from "./ConfirmDialog";

/** Members of the car; the owner can remove members, a member can leave. */
export function MemberList({
  projectId,
  isOwner,
  carName,
}: {
  projectId: string;
  isOwner: boolean;
  carName: string;
}) {
  const { t } = useTranslation();
  const members = useMembers(projectId);
  const myId = useMe().data?.id;

  return (
    <section className="space-y-3">
      <h2 className="font-medium">{t("members.list.title")}</h2>
      {members.isPending ? (
        <div className="h-32 animate-pulse rounded-2xl bg-surface motion-reduce:animate-none" />
      ) : members.isError ? (
        <ErrorState
          action={
            <Button variant="outline" onClick={() => void members.refetch()}>
              {t("common.retry")}
            </Button>
          }
        />
      ) : (
        <ul className="divide-y rounded-2xl border bg-surface">
          {members.data.map((member) => (
            <li key={member.user.id} className="flex min-h-16 items-center gap-3 px-4 py-3">
              <Avatar user={member.user} className="size-10 text-sm ring-0" />
              <div className="min-w-0 flex-1">
                <p className="truncate font-medium">
                  {member.user.username}
                  {member.user.id === myId ? (
                    <span className="font-normal text-text-secondary">
                      {" "}
                      {t("members.list.you")}
                    </span>
                  ) : null}
                </p>
                <p className="text-sm text-text-secondary">
                  {t(`projects.role.${member.role}`)} ·{" "}
                  {t("members.list.joined", { date: formatDate(member.joinedAt) })}
                </p>
              </div>
              {isOwner && member.role === "MEMBER" ? (
                <RemoveMemberButton projectId={projectId} member={member} />
              ) : null}
            </li>
          ))}
        </ul>
      )}
      {!isOwner ? <LeaveCarButton projectId={projectId} carName={carName} /> : null}
    </section>
  );
}

function RemoveMemberButton({ projectId, member }: { projectId: string; member: ProjectMember }) {
  const { t } = useTranslation();
  const remove = useRemoveMember(projectId);
  const username = member.user.username;
  return (
    <ConfirmDialog
      trigger={
        <Button variant="ghost" size="icon" className="text-danger">
          <UserMinus aria-hidden />
          <span className="sr-only">{t("members.remove.button", { username })}</span>
        </Button>
      }
      title={t("members.remove.title", { username })}
      description={t("members.remove.description", { username })}
      confirmLabel={t("members.remove.confirm")}
      isPending={remove.isPending}
      error={remove.error}
      onOpen={remove.reset}
      onConfirm={() => remove.mutate(member.user.id)}
    />
  );
}

function LeaveCarButton({ projectId, carName }: { projectId: string; carName: string }) {
  const { t } = useTranslation();
  const navigate = useNavigate();
  const leave = useLeaveProject(projectId);
  return (
    <ConfirmDialog
      trigger={
        <Button variant="outline" className="w-full text-danger">
          <LogOut aria-hidden />
          {t("members.leave.button")}
        </Button>
      }
      title={t("members.leave.title", { name: carName })}
      description={t("members.leave.description")}
      confirmLabel={t("members.leave.confirm")}
      isPending={leave.isPending}
      error={leave.error}
      onOpen={leave.reset}
      onConfirm={() =>
        leave.mutate(undefined, { onSuccess: () => void navigate("/", { replace: true }) })
      }
    />
  );
}
