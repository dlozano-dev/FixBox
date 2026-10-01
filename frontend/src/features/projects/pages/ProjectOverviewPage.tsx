import {
  CalendarDays,
  ChevronRight,
  Cog,
  Pencil,
  Sofa,
  Users,
  Wrench,
  type LucideIcon,
} from "lucide-react";
import { useTranslation } from "react-i18next";
import { Link, useParams, useSearchParams } from "react-router";
import type { components } from "@/api/schema";
import { CarImage } from "@/components/CarImage";
import { PageSkeleton } from "@/components/PageSkeleton";
import { Button } from "@/components/ui/button";
import { TaskList } from "@/features/tasks/components/TaskList";
import type { TaskCategory } from "@/features/tasks/hooks";
import { formatMoney, formatNumber } from "@/lib/format";
import { cn } from "@/lib/utils";
import { CarColorDot } from "../components/CarColorDot";
import { ProjectLoadError } from "../components/ProjectLoadError";
import { useProject, type ProjectDetail } from "../hooks";

const CATEGORIES: { value: TaskCategory; icon: LucideIcon }[] = [
  { value: "EXTERIOR", icon: Wrench },
  { value: "INTERIOR", icon: Sofa },
  { value: "ENGINE", icon: Cog },
];

// Car overview: hero, vehicle info, costs, category tabs and the task list of the selected category.
export default function ProjectOverviewPage() {
  const { t } = useTranslation();
  const projectId = useParams().projectId!;
  const project = useProject(projectId);

  if (project.isPending) return <PageSkeleton />;
  if (project.isError) return <ProjectLoadError error={project.error} retry={project.refetch} />;

  const car = project.data;
  return (
    <div className="space-y-6">
      <header className="flex min-h-11 items-start justify-between gap-4">
        <div className="min-w-0">
          <h1 className="flex items-center gap-2 text-2xl font-semibold tracking-tight">
            <CarColorDot colorHex={car.colorHex} />
            <span className="truncate">
              {car.brand} {car.model}
            </span>
          </h1>
          <p className="mt-1 text-text-secondary">
            {[car.year, car.version].filter(Boolean).join(" · ")}
          </p>
        </div>
        <div className="flex shrink-0 gap-2">
          <Button asChild variant="outline" className="w-11 px-0 sm:w-auto sm:px-3">
            <Link to={`/projects/${projectId}/calendar`}>
              <CalendarDays aria-hidden />
              <span className="sr-only sm:not-sr-only">{t("projects.calendar")}</span>
            </Link>
          </Button>
          {car.myRole === "OWNER" ? (
            <Button asChild variant="outline">
              <Link to={`/projects/${projectId}/edit`}>
                <Pencil aria-hidden />
                {t("projects.edit")}
              </Link>
            </Button>
          ) : null}
        </div>
      </header>

      <CarImage src={car.images.MAIN?.url} loading="eager" className="rounded-2xl border" />

      <div className="grid gap-4 md:grid-cols-2">
        <VehicleInfo car={car} />
        <div className="space-y-4">
          <CostSummary costs={car.costSummary} />
          <Link
            to={`/projects/${projectId}/members`}
            className="flex min-h-11 items-center gap-2 rounded-2xl border bg-surface p-4 text-sm text-text-secondary transition-colors hover:bg-primary/5 hover:text-text"
          >
            <Users className="size-4" aria-hidden />
            <span className="flex-1">
              {t("projects.overview.members", { count: car.memberCount })}
            </span>
            <ChevronRight className="size-4" aria-hidden />
          </Link>
        </div>
      </div>

      {car.notes ? (
        <section className="rounded-2xl border bg-surface p-4">
          <h2 className="text-sm font-medium text-text-secondary">{t("projects.fields.notes")}</h2>
          <p className="mt-2 whitespace-pre-line">{car.notes}</p>
        </section>
      ) : null}

      <CategoryTabs projectId={projectId} images={car.images} />
    </div>
  );
}

function VehicleInfo({ car }: { car: ProjectDetail }) {
  const { t } = useTranslation();
  const rows: [string, string | null][] = [
    [t("projects.fields.fuelType"), t(`projects.fuelType.${car.fuelType}`)],
    [t("projects.fields.chassis"), car.chassis ?? null],
    [t("projects.fields.bodyType"), car.bodyType ?? null],
    [
      t("projects.fields.powerHp"),
      car.powerHp != null ? t("projects.units.hp", { value: formatNumber(car.powerHp) }) : null,
    ],
    [
      t("projects.fields.displacementCc"),
      car.displacementCc != null
        ? t("projects.units.cc", { value: formatNumber(car.displacementCc) })
        : null,
    ],
    [
      t("projects.fields.mileageKm"),
      car.mileageKm != null ? t("projects.units.km", { value: formatNumber(car.mileageKm) }) : null,
    ],
  ];
  return (
    <section className="rounded-2xl border bg-surface p-4">
      <h2 className="font-medium">{t("projects.overview.vehicle")}</h2>
      <dl className="mt-3 grid grid-cols-2 gap-x-4 gap-y-3 text-sm">
        {rows
          .filter((row): row is [string, string] => row[1] != null)
          .map(([label, value]) => (
            <div key={label} className="min-w-0">
              <dt className="text-text-secondary">{label}</dt>
              <dd className="truncate font-medium">{value}</dd>
            </div>
          ))}
      </dl>
    </section>
  );
}

function CostSummary({ costs }: { costs: components["schemas"]["CostSummary"] }) {
  const { t } = useTranslation();
  return (
    <section className="rounded-2xl border bg-surface p-4">
      <h2 className="font-medium">{t("projects.overview.costs")}</h2>
      <dl className="mt-3 space-y-2 text-sm">
        <div className="flex justify-between gap-4">
          <dt className="text-text-secondary">{t("projects.overview.initialCost")}</dt>
          <dd>{formatMoney(costs.initialCost)}</dd>
        </div>
        <div className="flex justify-between gap-4">
          <dt className="text-text-secondary">{t("projects.overview.expensesTotal")}</dt>
          <dd>{formatMoney(costs.expensesTotal)}</dd>
        </div>
        <div className="flex justify-between gap-4 border-t pt-2 font-semibold">
          <dt>{t("projects.overview.totalInvested")}</dt>
          <dd>{formatMoney(costs.totalInvested)}</dd>
        </div>
      </dl>
    </section>
  );
}

/** The selected category lives in `?category=` so it survives reloads and back navigation. */
function CategoryTabs({
  projectId,
  images,
}: {
  projectId: string;
  images: ProjectDetail["images"];
}) {
  const { t } = useTranslation();
  const [searchParams, setSearchParams] = useSearchParams();
  const selected =
    CATEGORIES.find((category) => category.value === searchParams.get("category"))?.value ??
    "EXTERIOR";

  const select = (value: TaskCategory) =>
    setSearchParams(
      (params) => {
        params.set("category", value);
        return params;
      },
      { replace: true },
    );

  // Tabs show the category images (4:3) once the car has any; missing ones keep the icon.
  const withImages = CATEGORIES.some(({ value }) => images[value]);
  return (
    <section>
      <div
        role="tablist"
        aria-label={t("projects.overview.categories")}
        className="grid grid-cols-3 gap-2"
      >
        {CATEGORIES.map(({ value, icon: Icon }) => (
          <button
            key={value}
            type="button"
            role="tab"
            id={`tab-${value}`}
            aria-selected={value === selected}
            aria-controls="category-panel"
            onClick={() => select(value)}
            className={cn(
              "flex min-h-11 cursor-pointer flex-col items-center justify-center gap-1 rounded-xl border text-sm font-medium transition-colors",
              withImages ? "p-1.5 pb-2" : "px-2 py-3",
              value === selected
                ? "border-primary bg-primary/10 text-primary"
                : "bg-surface text-text-secondary hover:bg-primary/5 hover:text-text",
            )}
          >
            {withImages ? (
              <CategoryImage src={images[value]?.thumbUrl} icon={Icon} />
            ) : (
              <Icon className="size-5" aria-hidden />
            )}
            {t(`tasks.category.${value}`)}
          </button>
        ))}
      </div>
      <div role="tabpanel" id="category-panel" aria-labelledby={`tab-${selected}`} className="mt-4">
        <TaskList key={selected} projectId={projectId} category={selected} />
      </div>
    </section>
  );
}

function CategoryImage({ src, icon: Icon }: { src?: string; icon: LucideIcon }) {
  return src ? (
    <img src={src} alt="" loading="lazy" className="aspect-4/3 w-full rounded-lg object-cover" />
  ) : (
    <span className="flex aspect-4/3 w-full items-center justify-center rounded-lg bg-primary/5">
      <Icon className="size-5" aria-hidden />
    </span>
  );
}
