import { Languages, LogOut, Monitor, Moon, Sun, type LucideIcon } from "lucide-react";
import { useTranslation } from "react-i18next";
import { useTheme } from "@/app/themeContext";
import { PageHeader } from "@/components/PageHeader";
import { Button } from "@/components/ui/button";
import { FormAlert } from "@/components/FormAlert";
import { useLogout, useMe, useUpdateSettings, type CurrentUser } from "@/features/auth/hooks";
import { changeLanguage, LANGUAGES, type Language } from "@/i18n";
import { THEME_PREFERENCES, type ThemePreference } from "@/lib/theme";
import { cn } from "@/lib/utils";
import { ChangePasswordForm } from "../components/ChangePasswordForm";

const THEME_ICONS: Record<ThemePreference, LucideIcon> = {
  system: Monitor,
  light: Sun,
  dark: Moon,
};

// Avatar upload comes in FIX-062; until then the initials are shown.
export default function ProfilePage() {
  const { t, i18n } = useTranslation();
  const { preference, setPreference } = useTheme();
  const { data: user } = useMe();
  const updateSettings = useUpdateSettings();
  const logout = useLogout();

  // Switch the UI at once; go back if the server does not save it.
  const onLanguageChange = (language: Language) => {
    const previous = i18n.resolvedLanguage as Language;
    void changeLanguage(language);
    updateSettings.mutate(
      { language: language.toUpperCase() as CurrentUser["language"] },
      { onError: () => void changeLanguage(previous) },
    );
  };

  return (
    <>
      <PageHeader title={t("pages.profile.title")} />
      <div className="space-y-6">
        {user ? <UserCard user={user} /> : null}
        <Segmented
          label={t("profile.theme.label")}
          options={THEME_PREFERENCES.map((value) => ({
            value,
            label: t(`profile.theme.${value}`),
            icon: THEME_ICONS[value],
          }))}
          value={preference}
          onChange={setPreference}
        />
        <Segmented
          label={t("profile.language.label")}
          options={LANGUAGES.map((value) => ({
            value,
            label: t(`profile.language.${value}`),
            icon: Languages,
          }))}
          value={i18n.resolvedLanguage as Language}
          onChange={onLanguageChange}
        />
        {updateSettings.isError ? <FormAlert>{t("profile.language.saveError")}</FormAlert> : null}
        <ChangePasswordForm />
        <Button
          variant="outline"
          className="w-full"
          disabled={logout.isPending}
          onClick={() => logout.mutate()}
        >
          <LogOut aria-hidden />
          {t("profile.logout")}
        </Button>
      </div>
    </>
  );
}

function UserCard({ user }: { user: CurrentUser }) {
  return (
    <div className="flex items-center gap-4 rounded-2xl border bg-surface p-4">
      <div
        className="flex size-14 shrink-0 items-center justify-center rounded-full bg-primary/10 text-lg font-semibold text-primary uppercase"
        aria-hidden
      >
        {user.username.slice(0, 2)}
      </div>
      <div className="min-w-0">
        <p className="truncate font-semibold">{user.username}</p>
        <p className="truncate text-sm text-text-secondary">{user.email}</p>
      </div>
    </div>
  );
}

function Segmented<T extends string>({
  label,
  options,
  value,
  onChange,
}: {
  label: string;
  options: { value: T; label: string; icon: LucideIcon }[];
  value: T;
  onChange: (value: T) => void;
}) {
  return (
    <fieldset className="rounded-2xl border bg-surface p-4">
      <legend className="px-1 text-sm font-medium text-text-secondary">{label}</legend>
      <div className="mt-2 flex flex-wrap gap-2">
        {options.map((option) => (
          <button
            key={option.value}
            type="button"
            aria-pressed={option.value === value}
            onClick={() => onChange(option.value)}
            className={cn(
              "flex min-h-11 flex-1 cursor-pointer items-center justify-center gap-2 rounded-xl border px-3 text-sm font-medium transition-colors",
              option.value === value
                ? "border-primary bg-primary/10 text-primary"
                : "text-text-secondary hover:bg-primary/5 hover:text-text",
            )}
          >
            <option.icon className="size-4" aria-hidden />
            {option.label}
          </button>
        ))}
      </div>
    </fieldset>
  );
}
