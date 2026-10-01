import { LogIn, LogOut } from "lucide-react";
import { useTranslation } from "react-i18next";
import { Avatar } from "@/components/Avatar";
import { Button } from "@/components/ui/button";
import { useToast } from "@/components/ui/toast";
import { useMe } from "@/features/auth/hooks";
import { errorMessageKey } from "@/lib/apiErrors";
import { useSetParticipation, type TaskDetail } from "../hooks";

/** Who works on the task, plus Join/Leave from `allowedActions` (optimistic, toast on failure). */
export function TaskParticipants({ task }: { task: TaskDetail }) {
  const { t } = useTranslation();
  const toast = useToast();
  const me = useMe().data;
  const participation = useSetParticipation(task.id, {
    id: me?.id ?? "",
    username: me?.username ?? "",
    avatarThumbUrl: me?.avatar?.thumbUrl ?? null,
  });
  const canJoin = task.allowedActions.includes("JOIN");
  const canLeave = task.allowedActions.includes("LEAVE");

  const change = (join: boolean) =>
    participation.mutate(join, {
      onError: (error) =>
        toast(
          `${t(join ? "tasks.participants.joinError" : "tasks.participants.leaveError")} ${t(errorMessageKey(error))}`,
        ),
    });

  return (
    <section aria-labelledby="task-participants" className="rounded-2xl border bg-surface p-4">
      <div className="flex min-h-11 items-center justify-between gap-3">
        <h2 id="task-participants" className="font-medium">
          {t("tasks.participants.title")}
        </h2>
        {canJoin ? (
          <Button size="sm" className="h-11" onClick={() => change(true)}>
            <LogIn aria-hidden />
            {t("tasks.participants.join")}
          </Button>
        ) : canLeave ? (
          <Button size="sm" variant="outline" className="h-11" onClick={() => change(false)}>
            <LogOut aria-hidden />
            {t("tasks.participants.leave")}
          </Button>
        ) : null}
      </div>
      {task.participants.length > 0 ? (
        <ul className="mt-2 flex flex-wrap gap-x-4 gap-y-2">
          {task.participants.map((user) => (
            <li key={user.id} className="flex items-center gap-2 text-sm">
              <Avatar user={user} className="size-8" />
              <span>
                {user.id === me?.id
                  ? t("tasks.participants.you", { name: user.username })
                  : user.username}
              </span>
            </li>
          ))}
        </ul>
      ) : (
        <p className="mt-2 text-sm text-text-secondary">{t("tasks.participants.empty")}</p>
      )}
    </section>
  );
}
