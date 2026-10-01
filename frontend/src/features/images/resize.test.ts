import { describe, expect, it } from "vitest";
import { clampArea, fitWithin, FULL, THUMB } from "./resize";

describe("fitWithin", () => {
  it("scales the longest side down to the limit and keeps the ratio", () => {
    expect(fitWithin(4000, 2250, FULL.maxSide)).toEqual({ width: 2048, height: 1152 });
    expect(fitWithin(3000, 4000, THUMB.maxSide)).toEqual({ width: 384, height: 512 });
  });

  it("never scales up", () => {
    expect(fitWithin(800, 600, FULL.maxSide)).toEqual({ width: 800, height: 600 });
  });

  it("keeps at least one pixel", () => {
    expect(fitWithin(10000, 1, THUMB.maxSide)).toEqual({ width: 512, height: 1 });
  });
});

describe("clampArea", () => {
  it("rounds to whole pixels", () => {
    expect(clampArea({ x: 10.4, y: 0.6, width: 99.5, height: 50.2 }, 1000, 1000)).toEqual({
      x: 10,
      y: 1,
      width: 100,
      height: 50,
    });
  });

  it("keeps the crop inside the image", () => {
    expect(clampArea({ x: -3, y: 900, width: 1200, height: 300 }, 1000, 1000)).toEqual({
      x: 0,
      y: 900,
      width: 1000,
      height: 100,
    });
  });
});
