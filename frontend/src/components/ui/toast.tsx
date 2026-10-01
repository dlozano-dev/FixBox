import { createContext, useCallback, useContext, useState, type ReactNode } from "react";
import { XIcon } from "lucide-react";
import { Toast as ToastPrimitive } from "radix-ui";
import { useTranslation } from "react-i18next";

// Minimal toast on radix-ui Toast: short error messages, e.g. a rolled-back optimistic update.
// Sits above the bottom nav on phones, bottom-right from `md`.

interface ToastMessage {
  id: number;
  text: string;
}

const ToastContext = createContext<(text: string) => void>(() => undefined);

let nextId = 0;

export function ToastProvider({ children }: { children: ReactNode }) {
  const { t } = useTranslation();
  const [toasts, setToasts] = useState<ToastMessage[]>([]);
  const show = useCallback(
    (text: string) => setToasts((current) => [...current, { id: nextId++, text }]),
    [],
  );
  const dismiss = (id: number) =>
    setToasts((current) => current.filter((toast) => toast.id !== id));

  return (
    <ToastContext.Provider value={show}>
      <ToastPrimitive.Provider duration={5000} label={t("common.notifications")}>
        {children}
        {toasts.map((toast) => (
          <ToastPrimitive.Root
            key={toast.id}
            type="foreground"
            onOpenChange={(open) => (open ? undefined : dismiss(toast.id))}
            className="flex items-center gap-2 rounded-xl border border-danger/40 bg-surface py-2 pr-2 pl-4 text-sm text-text shadow-lg data-[state=closed]:animate-out data-[state=closed]:fade-out-0 data-[state=open]:animate-in data-[state=open]:slide-in-from-bottom motion-reduce:animate-none"
          >
            <ToastPrimitive.Description className="flex-1">{toast.text}</ToastPrimitive.Description>
            <ToastPrimitive.Close className="flex size-11 shrink-0 cursor-pointer items-center justify-center rounded-xl text-text-secondary hover:bg-primary/10 hover:text-text">
              <XIcon className="size-4" aria-hidden />
              <span className="sr-only">{t("common.close")}</span>
            </ToastPrimitive.Close>
          </ToastPrimitive.Root>
        ))}
        <ToastPrimitive.Viewport className="fixed inset-x-4 bottom-20 z-50 flex flex-col gap-2 outline-none md:inset-x-auto md:right-4 md:bottom-4 md:w-96" />
      </ToastPrimitive.Provider>
    </ToastContext.Provider>
  );
}

/** Returns `toast(text)`, which shows `text` (already translated) for a few seconds. */
export function useToast() {
  return useContext(ToastContext);
}
