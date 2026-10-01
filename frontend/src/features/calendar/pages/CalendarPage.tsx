import { useTranslation } from "react-i18next";
import { PageHeader } from "@/components/PageHeader";
import { CalendarScreen } from "../components/CalendarScreen";

/** Scheduled tasks of every car I'm in. */
export default function CalendarPage() {
  const { t } = useTranslation();
  return (
    <>
      <PageHeader title={t("pages.calendar.title")} />
      <CalendarScreen />
    </>
  );
}
