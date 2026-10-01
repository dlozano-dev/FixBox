import { describe, expect, it } from "vitest";
import {
  groupByDay,
  parseDayParam,
  parseViewParam,
  shiftDay,
  toDayKey,
  visibleRange,
} from "./dates";

const today = new Date(2026, 9, 1, 15, 30);

describe("calendar dates", () => {
  it("reads ?date= and falls back to today", () => {
    expect(toDayKey(parseDayParam("2026-12-24", today))).toBe("2026-12-24");
    expect(parseDayParam(null, today)).toEqual(new Date(2026, 9, 1));
    expect(parseDayParam("2026-13-40", today)).toEqual(new Date(2026, 9, 1));
    expect(parseDayParam("tomorrow", today)).toEqual(new Date(2026, 9, 1));
  });

  it("reads ?view= with month as default", () => {
    expect(parseViewParam("week")).toBe("week");
    expect(parseViewParam("year")).toBe("month");
    expect(parseViewParam(null)).toBe("month");
  });

  it("shows whole Monday-first weeks of a month", () => {
    const range = visibleRange("month", new Date(2026, 9, 15));
    expect(toDayKey(range.first)).toBe("2026-09-28");
    expect(toDayKey(range.last)).toBe("2026-11-01");
    expect(range.days).toHaveLength(35);
    expect(range.from).toEqual(new Date(2026, 8, 28));
    expect(range.to).toEqual(new Date(2026, 10, 2));
  });

  it("shows the Monday-first week of a day", () => {
    const range = visibleRange("week", new Date(2026, 9, 4));
    expect(range.days.map(toDayKey)).toEqual([
      "2026-09-28",
      "2026-09-29",
      "2026-09-30",
      "2026-10-01",
      "2026-10-02",
      "2026-10-03",
      "2026-10-04",
    ]);
    expect(range.to).toEqual(new Date(2026, 9, 5));
  });

  it("moves by month or week", () => {
    expect(toDayKey(shiftDay("month", new Date(2027, 0, 31), 1))).toBe("2027-02-28");
    expect(toDayKey(shiftDay("week", new Date(2026, 9, 1), -1))).toBe("2026-09-24");
  });

  it("groups events by the local day they start on", () => {
    const at = (day: number, hour: number) => new Date(2026, 9, day, hour).toISOString();
    const byDay = groupByDay([
      { id: "a", startAt: at(5, 9) },
      { id: "b", startAt: at(5, 16) },
      { id: "c", startAt: at(6, 0) },
    ]);
    expect(byDay.get("2026-10-05")?.map((event) => event.id)).toEqual(["a", "b"]);
    expect(byDay.get("2026-10-06")?.map((event) => event.id)).toEqual(["c"]);
  });
});
