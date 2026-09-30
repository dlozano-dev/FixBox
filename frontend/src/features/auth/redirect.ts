/** Only same-app paths are accepted as `?next=`, so the login page can't be used as an open redirect. */
export function safeNextPath(next: string | null): string {
  if (!next || !next.startsWith("/") || next.startsWith("//") || next.startsWith("/\\")) return "/";
  return next;
}

export function loginPath(currentPath: string): string {
  return currentPath === "/" ? "/login" : `/login?next=${encodeURIComponent(currentPath)}`;
}
