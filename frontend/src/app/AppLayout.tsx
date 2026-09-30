import { CalendarDays, Home, UserRound, type LucideIcon } from "lucide-react";
import { Suspense } from "react";
import { useTranslation } from "react-i18next";
import { Link, Outlet, ScrollRestoration, useLocation } from "react-router";
import { PageSkeleton } from "@/components/PageSkeleton";
import { cn } from "@/lib/utils";

interface NavItem {
  to: string;
  labelKey: string;
  icon: LucideIcon;
  /** Extra path prefixes that belong to this section. */
  matches?: string[];
}

const NAV_ITEMS: NavItem[] = [
  { to: "/", labelKey: "nav.home", icon: Home, matches: ["/projects", "/tasks"] },
  { to: "/calendar", labelKey: "nav.calendar", icon: CalendarDays },
  { to: "/me", labelKey: "nav.me", icon: UserRound },
];

function isActive(item: NavItem, pathname: string): boolean {
  if (item.to === "/" ? pathname === "/" : pathname.startsWith(item.to)) return true;
  return item.matches?.some((prefix) => pathname.startsWith(prefix)) ?? false;
}

/** Bottom navigation on mobile (< md), left sidebar on desktop (md+). */
export function AppLayout() {
  const { t } = useTranslation();
  const { pathname } = useLocation();

  return (
    <div className="min-h-dvh md:flex">
      <aside className="hidden md:sticky md:top-0 md:flex md:h-dvh md:w-60 md:shrink-0 md:flex-col md:border-r md:bg-surface md:p-4">
        <div className="mb-6 px-3 py-2 text-xl font-bold tracking-tight text-primary">
          {t("app.name")}
        </div>
        <nav aria-label={t("nav.label")} className="flex flex-col gap-1">
          {NAV_ITEMS.map((item) => {
            const active = isActive(item, pathname);
            return (
              <Link
                key={item.to}
                to={item.to}
                aria-current={active ? "page" : undefined}
                className={cn(
                  "flex min-h-11 items-center gap-3 rounded-xl px-3 font-medium transition-colors",
                  active
                    ? "bg-primary/10 text-primary"
                    : "text-text-secondary hover:bg-primary/5 hover:text-text",
                )}
              >
                <item.icon className="size-5" aria-hidden />
                {t(item.labelKey)}
              </Link>
            );
          })}
        </nav>
      </aside>

      <main className="mx-auto w-full max-w-4xl flex-1 px-4 pt-6 pb-[calc(5rem+env(safe-area-inset-bottom))] md:px-8 md:pb-8">
        <Suspense fallback={<PageSkeleton />}>
          <Outlet />
        </Suspense>
        {/* New screens start at the top; back/forward restores the old position. */}
        <ScrollRestoration />
      </main>

      <nav
        aria-label={t("nav.label")}
        className="fixed inset-x-0 bottom-0 z-40 border-t bg-surface/95 pb-[env(safe-area-inset-bottom)] backdrop-blur md:hidden"
      >
        <ul className="grid grid-cols-3">
          {NAV_ITEMS.map((item) => {
            const active = isActive(item, pathname);
            return (
              <li key={item.to}>
                <Link
                  to={item.to}
                  aria-current={active ? "page" : undefined}
                  className={cn(
                    "flex min-h-16 flex-col items-center justify-center gap-1 text-xs font-medium transition-colors",
                    active ? "text-primary" : "text-text-secondary",
                  )}
                >
                  <item.icon className="size-6" aria-hidden />
                  {t(item.labelKey)}
                </Link>
              </li>
            );
          })}
        </ul>
      </nav>
    </div>
  );
}
