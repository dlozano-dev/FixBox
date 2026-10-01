import { QueryClient, QueryObserver } from "@tanstack/react-query";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { ApiError } from "./client";
import { LIVE_INTERVAL_MS, liveQueryOptions } from "./liveQuery";

describe("liveQueryOptions", () => {
  let queryClient: QueryClient;

  beforeEach(() => {
    vi.useFakeTimers();
    queryClient = new QueryClient({ defaultOptions: { queries: { retry: false } } });
  });

  afterEach(() => {
    queryClient.clear();
    vi.useRealTimers();
  });

  function observe(queryFn: () => Promise<unknown>) {
    const observer = new QueryObserver(queryClient, {
      queryKey: ["live"],
      queryFn,
      ...liveQueryOptions,
    });
    return observer.subscribe(() => undefined);
  }

  it("polls every 15 s", async () => {
    const queryFn = vi.fn().mockResolvedValue("data");
    const unsubscribe = observe(queryFn);
    await vi.advanceTimersByTimeAsync(0);
    expect(queryFn).toHaveBeenCalledTimes(1);

    await vi.advanceTimersByTimeAsync(LIVE_INTERVAL_MS);
    expect(queryFn).toHaveBeenCalledTimes(2);
    await vi.advanceTimersByTimeAsync(LIVE_INTERVAL_MS);
    expect(queryFn).toHaveBeenCalledTimes(3);
    unsubscribe();
  });

  it("stops polling after a client error such as a deleted task", async () => {
    const queryFn = vi
      .fn()
      .mockResolvedValueOnce("data")
      .mockRejectedValue(new ApiError(404, "TASK_NOT_FOUND", "Task not found"));
    const unsubscribe = observe(queryFn);
    await vi.advanceTimersByTimeAsync(LIVE_INTERVAL_MS);
    expect(queryFn).toHaveBeenCalledTimes(2);

    await vi.advanceTimersByTimeAsync(LIVE_INTERVAL_MS * 3);
    expect(queryFn).toHaveBeenCalledTimes(2);
    unsubscribe();
  });

  it("keeps polling after a server error", async () => {
    const queryFn = vi
      .fn()
      .mockRejectedValueOnce(new ApiError(503, "INTERNAL_ERROR", "Down"))
      .mockResolvedValue("data");
    const unsubscribe = observe(queryFn);
    await vi.advanceTimersByTimeAsync(LIVE_INTERVAL_MS);
    expect(queryFn).toHaveBeenCalledTimes(2);
    unsubscribe();
  });
});
