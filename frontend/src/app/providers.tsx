import { type QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { useState, type ReactNode } from "react";
import { I18nextProvider } from "react-i18next";
import { ToastProvider } from "@/components/ui/toast";
import i18n from "@/i18n";
import { createQueryClient } from "./queryClient";
import { ThemeProvider } from "./ThemeProvider";

export function Providers({
  children,
  queryClient: providedClient,
}: {
  children: ReactNode;
  /** Tests pass their own client. */
  queryClient?: QueryClient;
}) {
  const [queryClient] = useState(() => providedClient ?? createQueryClient());
  return (
    <QueryClientProvider client={queryClient}>
      <I18nextProvider i18n={i18n}>
        <ThemeProvider>
          <ToastProvider>{children}</ToastProvider>
        </ThemeProvider>
      </I18nextProvider>
    </QueryClientProvider>
  );
}
