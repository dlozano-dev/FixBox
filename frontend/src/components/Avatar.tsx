import { useState } from "react";
import type { components } from "@/api/schema";
import { cn } from "@/lib/utils";

type UserRef = components["schemas"]["UserRef"];

/** A user's avatar thumb, or the first two letters of the username (none, or it failed to load). */
export function Avatar({
  user,
  className,
}: {
  user: Pick<UserRef, "username" | "avatarThumbUrl">;
  className?: string;
}) {
  const [failedUrl, setFailedUrl] = useState<string | null>(null);
  const url = user.avatarThumbUrl && user.avatarThumbUrl !== failedUrl ? user.avatarThumbUrl : null;
  return (
    <span
      title={user.username}
      className={cn(
        "flex size-7 shrink-0 items-center justify-center overflow-hidden rounded-full bg-primary/10 text-xs font-semibold text-primary uppercase ring-2 ring-surface",
        className,
      )}
    >
      {url ? (
        <img
          src={url}
          alt=""
          loading="lazy"
          className="size-full object-cover"
          onError={() => setFailedUrl(url)}
        />
      ) : (
        user.username.slice(0, 2)
      )}
    </span>
  );
}
