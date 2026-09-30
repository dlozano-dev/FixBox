import { StrictMode } from "react";
import { createRoot } from "react-dom/client";
import { RouterProvider } from "react-router";
import "@/i18n";
import { Providers } from "@/app/providers";
import { router } from "@/app/router";
import { applyTheme, readThemePreference, resolveTheme, systemPrefersDark } from "@/lib/theme";
import "@/styles/globals.css";

// Apply the theme before the first render to avoid a light flash in dark mode.
applyTheme(resolveTheme(readThemePreference(), systemPrefersDark()));

createRoot(document.getElementById("root")!).render(
  <StrictMode>
    <Providers>
      <RouterProvider router={router} />
    </Providers>
  </StrictMode>,
);
