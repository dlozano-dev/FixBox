import type { components } from "@/api/schema";
import { cn } from "@/lib/utils";

type UserRef = components["schemas"]["UserRef"];

// TODO(FIX-062): show `avatarThumbUrl` (loading="lazy") when there is one.
/** A user's avatar; the first two letters of the username until avatars exist. */
export function Avatar({ user, className }: { user: UserRef; className?: string }) {
  return (
    <span
      title={user.username}
      className={cn(
        "flex size-7 shrink-0 items-center justify-center rounded-full bg-primary/10 text-xs font-semibold text-primary uppercase ring-2 ring-surface",
        className,
      )}
    >
      {user.username.slice(0, 2)}
    </span>
  );
}
