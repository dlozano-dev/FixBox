import i18n from "i18next";
import { initReactI18next } from "react-i18next";
import { readStorage, writeStorage } from "@/lib/storage";
import en from "./en.json";
import es from "./es.json";

export const LANGUAGES = ["en", "es"] as const;
export type Language = (typeof LANGUAGES)[number];

/** Used while logged out; once logged in the server-side `CurrentUser.language` wins (FIX-014/015). */
export const LANGUAGE_STORAGE_KEY = "fixbox.language";

export function detectLanguage(
  stored: string | null,
  browserLanguage: string | undefined,
): Language {
  const valid = LANGUAGES.find((l) => l === stored);
  if (valid) return valid;
  return browserLanguage?.toLowerCase().startsWith("es") ? "es" : "en";
}

export function changeLanguage(language: Language): Promise<unknown> {
  writeStorage(LANGUAGE_STORAGE_KEY, language);
  return i18n.changeLanguage(language);
}

i18n.on("languageChanged", (language) => {
  document.documentElement.lang = language;
});

void i18n.use(initReactI18next).init({
  resources: { en: { translation: en }, es: { translation: es } },
  lng: detectLanguage(readStorage(LANGUAGE_STORAGE_KEY), navigator.language),
  fallbackLng: "en",
  supportedLngs: LANGUAGES,
  interpolation: { escapeValue: false },
});

export default i18n;
