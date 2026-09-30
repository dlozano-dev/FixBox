import type { ReactNode } from "react";

/** Frame of every auth screen: title, optional intro, content, and links underneath. */
export function AuthCard({
  title,
  description,
  footer,
  children,
}: {
  title: string;
  description?: ReactNode;
  footer?: ReactNode;
  children: ReactNode;
}) {
  return (
    <div className="space-y-6">
      <div className="space-y-6 rounded-2xl border bg-surface p-5 shadow-sm sm:p-6">
        <header className="space-y-1.5">
          <h1 className="text-2xl font-semibold tracking-tight">{title}</h1>
          {description ? <p className="text-text-secondary">{description}</p> : null}
        </header>
        {children}
      </div>
      {footer ? (
        <div className="space-y-2 text-center text-sm text-text-secondary">{footer}</div>
      ) : null}
    </div>
  );
}
