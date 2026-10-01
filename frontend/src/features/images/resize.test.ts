import { describe, expect, it } from "vitest";
import { fitWithin, FULL, imagePlacement, THUMB, zoomToFit } from "./resize";

describe("fitWithin", () => {
  it("keeps a 16:9 crop of a 12 MP phone photo at UHD (D-56)", () => {
    expect(fitWithin(4032, 2268, FULL.maxSide)).toEqual({ width: 3840, height: 2160 });
  });

  it("scales the longest side down to the limit and keeps the ratio", () => {
    expect(fitWithin(8000, 4500, FULL.maxSide)).toEqual({ width: 3840, height: 2160 });
    expect(fitWithin(3000, 4000, THUMB.maxSide)).toEqual({ width: 768, height: 1024 });
  });

  it("never scales up", () => {
    expect(fitWithin(800, 600, FULL.maxSide)).toEqual({ width: 800, height: 600 });
  });

  it("keeps at least one pixel", () => {
    expect(fitWithin(10000, 1, THUMB.maxSide)).toEqual({ width: 1024, height: 1 });
  });
});

describe("zoomToFit", () => {
  it("lets a portrait phone photo fit a 16:9 frame", () => {
    // 3:4 photo: the 16:9 frame at zoom 1 only covers 0.42 of its height.
    expect(zoomToFit(3024, 4032, 16 / 9)).toBeCloseTo(0.421875);
  });

  it("lets a landscape photo fit a square frame", () => {
    expect(zoomToFit(4032, 3024, 1)).toBeCloseTo(0.75);
  });

  it("is 1 when the photo already has the frame's shape", () => {
    expect(zoomToFit(1920, 1080, 16 / 9)).toBeCloseTo(1);
  });
});

describe("imagePlacement", () => {
  it("maps a crop inside the image to an offset, scaled image", () => {
    const area = { x: 1000, y: 500, width: 2000, height: 1125 };
    expect(imagePlacement(area, 4000, 3000, { width: 1000, height: 562.5 })).toEqual({
      x: -500,
      y: -250,
      width: 2000,
      height: 1500,
    });
  });

  it("centers a zoomed-out portrait photo in a wider frame, leaving background at the sides", () => {
    // 3024×4032 photo fully inside a 16:9 area 7168 wide, centered horizontally.
    const area = { x: -2072, y: 0, width: 7168, height: 4032 };
    const placement = imagePlacement(area, 3024, 4032, { width: 2048, height: 1152 });
    expect(placement.y).toBe(-0);
    expect(placement.height).toBeCloseTo(1152);
    expect(placement.width).toBeCloseTo(864);
    // Equal background on both sides.
    expect(placement.x).toBeCloseTo((2048 - 864) / 2);
  });
});
