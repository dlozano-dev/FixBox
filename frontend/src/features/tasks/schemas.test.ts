import { describe, expect, it } from "vitest";
import type { TaskDetail } from "./hooks";
import { scheduleFormSchema, toScheduleForm, toScheduleRequest } from "./schemas";

const task = (overrides: Partial<TaskDetail>) =>
  ({
    scheduledStartAt: null,
    scheduledDurationMinutes: null,
    estimatedDurationMinutes: null,
    ...overrides,
  }) as TaskDetail;

describe("schedule form", () => {
  it("defaults to the next full hour and the estimate, capped to 15..1440", () => {
    const now = new Date(2026, 9, 1, 9, 41);
    expect(toScheduleForm(task({}), now)).toEqual({
      date: "2026-10-01",
      time: "10:00",
      durationMinutes: "60",
    });
    expect(toScheduleForm(task({ estimatedDurationMinutes: 5000 }), now).durationMinutes).toBe(
      "1440",
    );
    expect(toScheduleForm(task({ estimatedDurationMinutes: 5 }), now).durationMinutes).toBe("15");
    // Late in the evening the next hour is tomorrow.
    expect(toScheduleForm(task({}), new Date(2026, 9, 1, 23, 10))).toMatchObject({
      date: "2026-10-02",
      time: "00:00",
    });
  });

  it("starts from the current schedule in local time", () => {
    const startAt = new Date(2026, 9, 5, 16, 30).toISOString();
    expect(
      toScheduleForm(task({ scheduledStartAt: startAt, scheduledDurationMinutes: 90 })),
    ).toEqual({ date: "2026-10-05", time: "16:30", durationMinutes: "90" });
  });

  it("validates the duration and sends a UTC instant", () => {
    const values = { date: "2026-10-05", time: "16:30", durationMinutes: " 45 " };
    expect(scheduleFormSchema.safeParse(values).success).toBe(true);
    expect(scheduleFormSchema.safeParse({ ...values, durationMinutes: "14" }).success).toBe(false);
    expect(scheduleFormSchema.safeParse({ ...values, durationMinutes: "1441" }).success).toBe(
      false,
    );
    expect(scheduleFormSchema.safeParse({ ...values, date: "" }).success).toBe(false);
    expect(toScheduleRequest(values)).toEqual({
      startAt: new Date(2026, 9, 5, 16, 30).toISOString(),
      durationMinutes: 45,
    });
  });
});
