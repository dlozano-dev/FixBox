import { Check, Copy, Link2, Plus, Share2, Trash2 } from "lucide-react";
import { useState } from "react";
import { useTranslation } from "react-i18next";
import { ErrorState } from "@/components/ErrorState";
import { FormAlert } from "@/components/FormAlert";
import { Button } from "@/components/ui/button";
import { errorMessageKey } from "@/lib/apiErrors";
import { formatDate } from "@/lib/format";
import {
  useCreateInvitation,
  useInvitations,
  useRevokeInvitation,
  type CreatedInvitation,
  type InvitationSummary,
} from "../hooks";
import { ConfirmDialog } from "./ConfirmDialog";

/** Owner only: create a reusable link (shown once), share or copy it, revoke active links. */
export function InvitationLinks({ projectId, carName }: { projectId: string; carName: string }) {
  const { t } = useTranslation();
  const invitations = useInvitations(projectId);
  const create = useCreateInvitation(projectId);

  return (
    <section className="space-y-3">
      <div>
        <h2 className="font-medium">{t("members.invite.title")}</h2>
        <p className="mt-1 text-sm text-text-secondary">{t("members.invite.description")}</p>
      </div>
      {create.data ? (
        <CreatedLink invitation={create.data} carName={carName} />
      ) : (
        <Button className="w-full" disabled={create.isPending} onClick={() => create.mutate()}>
          <Plus aria-hidden />
          {t("members.invite.create")}
        </Button>
      )}
      {create.isError ? <FormAlert>{t(errorMessageKey(create.error))}</FormAlert> : null}

      <h3 className="pt-2 text-sm font-medium text-text-secondary">
        {t("members.invite.activeTitle")}
      </h3>
      {invitations.isPending ? (
        <div className="h-16 animate-pulse rounded-2xl bg-surface motion-reduce:animate-none" />
      ) : invitations.isError ? (
        <ErrorState
          action={
            <Button variant="outline" onClick={() => void invitations.refetch()}>
              {t("common.retry")}
            </Button>
          }
        />
      ) : invitations.data.length === 0 ? (
        <p className="rounded-2xl border border-dashed p-4 text-center text-sm text-text-secondary">
          {t("members.invite.none")}
        </p>
      ) : (
        <ul className="divide-y rounded-2xl border bg-surface">
          {invitations.data.map((invitation) => (
            <InvitationRow key={invitation.id} projectId={projectId} invitation={invitation} />
          ))}
        </ul>
      )}
    </section>
  );
}

function InvitationRow({
  projectId,
  invitation,
}: {
  projectId: string;
  invitation: InvitationSummary;
}) {
  const { t } = useTranslation();
  const revoke = useRevokeInvitation(projectId);
  const created = formatDate(invitation.createdAt);
  return (
    <li className="flex min-h-16 items-center gap-3 px-4 py-3">
      <Link2 className="size-5 shrink-0 text-text-secondary" aria-hidden />
      <div className="min-w-0 flex-1 text-sm">
        <p className="font-medium">{t("members.invite.created", { date: created })}</p>
        <p className="text-text-secondary">
          {t("members.invite.expires", { date: formatDate(invitation.expiresAt) })}
        </p>
      </div>
      <ConfirmDialog
        trigger={
          <Button variant="ghost" size="icon" className="text-danger">
            <Trash2 aria-hidden />
            <span className="sr-only">{t("members.revoke.button", { date: created })}</span>
          </Button>
        }
        title={t("members.revoke.title")}
        description={t("members.revoke.description")}
        confirmLabel={t("members.revoke.confirm")}
        isPending={revoke.isPending}
        error={revoke.error}
        onOpen={revoke.reset}
        onConfirm={() => revoke.mutate(invitation.id)}
      />
    </li>
  );
}

/** The new link: Web Share where the browser has it, copy to the clipboard always. */
function CreatedLink({ invitation, carName }: { invitation: CreatedInvitation; carName: string }) {
  const { t } = useTranslation();
  const [copy, setCopy] = useState<"idle" | "copied" | "failed">("idle");
  const canShare = typeof navigator.share === "function";

  const copyLink = async () => {
    try {
      await navigator.clipboard.writeText(invitation.url);
      setCopy("copied");
    } catch {
      setCopy("failed");
    }
  };

  const share = async () => {
    try {
      await navigator.share({
        title: t("members.invite.shareTitle", { name: carName }),
        text: t("members.invite.shareText", { name: carName }),
        url: invitation.url,
      });
    } catch (error) {
      // Closing the share sheet is not an error; anything else falls back to copying.
      if (!(error instanceof DOMException && error.name === "AbortError")) await copyLink();
    }
  };

  return (
    <div className="space-y-3 rounded-2xl border border-primary/40 bg-surface p-4">
      <p className="text-sm font-medium">{t("members.invite.ready")}</p>
      <input
        readOnly
        value={invitation.url}
        aria-label={t("members.invite.linkLabel")}
        onFocus={(event) => event.currentTarget.select()}
        className="h-11 w-full min-w-0 rounded-xl border bg-background px-3 text-sm text-text-secondary"
      />
      <div className="flex flex-col gap-2 sm:flex-row">
        {canShare ? (
          <Button className="sm:flex-1" onClick={() => void share()}>
            <Share2 aria-hidden />
            {t("members.invite.share")}
          </Button>
        ) : null}
        <Button
          variant={canShare ? "outline" : "default"}
          className="sm:flex-1"
          onClick={() => void copyLink()}
        >
          {copy === "copied" ? <Check aria-hidden /> : <Copy aria-hidden />}
          {t(copy === "copied" ? "members.invite.copied" : "members.invite.copy")}
        </Button>
      </div>
      {copy === "failed" ? (
        <FormAlert>{t("members.invite.copyFailed")}</FormAlert>
      ) : (
        <p className="text-sm text-text-secondary">
          {t("members.invite.onlyNow", { date: formatDate(invitation.expiresAt) })}
        </p>
      )}
    </div>
  );
}
