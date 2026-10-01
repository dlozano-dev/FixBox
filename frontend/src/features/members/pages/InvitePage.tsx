import { CircleX, Users } from "lucide-react";
import { useTranslation } from "react-i18next";
import { Link, useNavigate, useParams } from "react-router";
import { ApiError } from "@/api/client";
import { ErrorState } from "@/components/ErrorState";
import { FormAlert } from "@/components/FormAlert";
import { PageSkeleton } from "@/components/PageSkeleton";
import { Button } from "@/components/ui/button";
import { AuthCard } from "@/features/auth/components/AuthCard";
import { useMe } from "@/features/auth/hooks";
import { CarImagePlaceholder } from "@/features/projects/components/CarImagePlaceholder";
import { errorMessageKey } from "@/lib/apiErrors";
import { formatDate } from "@/lib/format";
import { useAcceptInvitation, useInvitationPreview, type InvitationPreview } from "../hooks";

const LINK_ERRORS = ["INVITATION_NOT_FOUND", "INVITATION_REVOKED", "INVITATION_EXPIRED"];

/**
 * `/invite/:token`: car preview → "Join this car?". Works logged out: login/register carry
 * `?next=` back here (docs/product.md §5).
 */
export default function InvitePage() {
  const { t } = useTranslation();
  const token = useParams().token!;
  const me = useMe();
  const preview = useInvitationPreview(token);

  if (preview.isPending || me.isPending) return <PageSkeleton />;
  if (preview.isError) {
    const error = preview.error;
    if (error instanceof ApiError && LINK_ERRORS.includes(error.code)) {
      return (
        <AuthCard title={t(`members.invitePage.${error.code}.title`)}>
          <div className="flex flex-col items-center gap-4 text-center">
            <CircleX className="size-10 text-danger" aria-hidden />
            <p className="text-text-secondary">
              {t(`members.invitePage.${error.code}.description`)}
            </p>
            <Button asChild variant="outline" className="w-full">
              <Link to="/">{t("common.backHome")}</Link>
            </Button>
          </div>
        </AuthCard>
      );
    }
    return (
      <ErrorState
        action={
          <Button variant="outline" onClick={() => void preview.refetch()}>
            {t("common.retry")}
          </Button>
        }
      />
    );
  }

  const invitation = preview.data;
  const { project } = invitation;
  return (
    <AuthCard title={t("members.invitePage.title")}>
      <div className="space-y-4">
        <div className="overflow-hidden rounded-xl border">
          {project.mainImageThumbUrl ? (
            <img
              src={project.mainImageThumbUrl}
              alt=""
              className="aspect-video w-full object-cover"
            />
          ) : (
            <CarImagePlaceholder />
          )}
        </div>
        <div>
          <p className="text-xl font-semibold">
            {project.brand} {project.model}
          </p>
          <p className="text-text-secondary">{project.year}</p>
        </div>
        <p className="flex items-center gap-2 text-sm text-text-secondary">
          <Users className="size-4 shrink-0" aria-hidden />
          {t("members.invitePage.invitedBy", { username: invitation.owner.username })}
        </p>
        {me.data ? (
          <AcceptInvitation token={token} invitation={invitation} />
        ) : (
          <LoggedOutActions token={token} />
        )}
        <p className="text-center text-xs text-text-secondary">
          {t("members.invitePage.expires", { date: formatDate(invitation.expiresAt) })}
        </p>
      </div>
    </AuthCard>
  );
}

function AcceptInvitation({ token, invitation }: { token: string; invitation: InvitationPreview }) {
  const { t } = useTranslation();
  const navigate = useNavigate();
  const accept = useAcceptInvitation(token);
  // Accepting is idempotent, so a member "opens" the car through the same call (the preview has no id).
  const onAccept = () =>
    accept.mutate(undefined, {
      onSuccess: ({ projectId }) => void navigate(`/projects/${projectId}`, { replace: true }),
    });

  return (
    <div className="space-y-3">
      {accept.isError ? <FormAlert>{t(errorMessageKey(accept.error))}</FormAlert> : null}
      {invitation.alreadyMember ? (
        <>
          <FormAlert variant="success">{t("members.invitePage.alreadyMember")}</FormAlert>
          <Button className="w-full" disabled={accept.isPending} onClick={onAccept}>
            {t("members.invitePage.openCar")}
          </Button>
        </>
      ) : (
        <>
          <p className="font-medium">{t("members.invitePage.question")}</p>
          <Button className="w-full" disabled={accept.isPending} onClick={onAccept}>
            {t("members.invitePage.join")}
          </Button>
          <Button asChild variant="outline" className="w-full">
            <Link to="/">{t("members.invitePage.notNow")}</Link>
          </Button>
        </>
      )}
    </div>
  );
}

function LoggedOutActions({ token }: { token: string }) {
  const { t } = useTranslation();
  const next = encodeURIComponent(`/invite/${token}`);
  return (
    <div className="space-y-3">
      <p className="text-sm text-text-secondary">{t("members.invitePage.loginToJoin")}</p>
      <Button asChild className="w-full">
        <Link to={`/login?next=${next}`}>{t("auth.login.submit")}</Link>
      </Button>
      <Button asChild variant="outline" className="w-full">
        <Link to={`/register?next=${next}`}>{t("auth.register.submit")}</Link>
      </Button>
    </div>
  );
}
