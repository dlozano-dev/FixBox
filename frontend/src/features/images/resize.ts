/** Image sizes from docs/frontend.md §7: longest side and WebP quality of each uploaded file. */
export const FULL = { maxSide: 2048, quality: 0.85 } as const;
export const THUMB = { maxSide: 512, quality: 0.8 } as const;

/** A crop rectangle in pixels of the original image (react-easy-crop's `croppedAreaPixels`). */
export interface CropArea {
  x: number;
  y: number;
  width: number;
  height: number;
}

export interface CroppedImage {
  full: Blob;
  thumb: Blob;
  /** Size of the full image, sent in `ImageConfirm`. */
  width: number;
  height: number;
}

/** Thrown when the browser cannot encode WebP (the upload would be rejected as IMAGE_UPLOAD_INVALID). */
export class WebpUnsupportedError extends Error {
  constructor() {
    super("This browser cannot encode WebP images");
    this.name = "WebpUnsupportedError";
  }
}

/** Scales `width × height` down (never up) so the longest side is at most `maxSide`; at least 1 px. */
export function fitWithin(width: number, height: number, maxSide: number) {
  const scale = Math.min(1, maxSide / Math.max(width, height));
  return {
    width: Math.max(1, Math.round(width * scale)),
    height: Math.max(1, Math.round(height * scale)),
  };
}

/** Rounds the crop to whole pixels inside the image, so the canvas never samples outside it. */
export function clampArea(area: CropArea, imageWidth: number, imageHeight: number): CropArea {
  const x = Math.min(Math.max(0, Math.round(area.x)), imageWidth - 1);
  const y = Math.min(Math.max(0, Math.round(area.y)), imageHeight - 1);
  return {
    x,
    y,
    width: Math.max(1, Math.min(Math.round(area.width), imageWidth - x)),
    height: Math.max(1, Math.min(Math.round(area.height), imageHeight - y)),
  };
}

export function loadImage(src: string): Promise<HTMLImageElement> {
  return new Promise((resolve, reject) => {
    const image = new Image();
    image.onload = () => resolve(image);
    image.onerror = () => reject(new Error("Could not read the image"));
    image.src = src;
  });
}

function drawWebp(
  image: HTMLImageElement,
  area: CropArea,
  size: { width: number; height: number },
  quality: number,
): Promise<Blob> {
  const canvas = document.createElement("canvas");
  canvas.width = size.width;
  canvas.height = size.height;
  const context = canvas.getContext("2d");
  if (!context) return Promise.reject(new Error("Canvas is not available"));
  context.imageSmoothingQuality = "high";
  context.drawImage(image, area.x, area.y, area.width, area.height, 0, 0, size.width, size.height);
  return new Promise((resolve, reject) =>
    canvas.toBlob(
      // Browsers without a WebP encoder silently return PNG.
      (blob) => (blob?.type === "image/webp" ? resolve(blob) : reject(new WebpUnsupportedError())),
      "image/webp",
      quality,
    ),
  );
}

/** Crops the image at `src` and encodes the full and thumb WebP files (D-19). */
export async function cropToWebp(src: string, area: CropArea): Promise<CroppedImage> {
  const image = await loadImage(src);
  const crop = clampArea(area, image.naturalWidth, image.naturalHeight);
  const fullSize = fitWithin(crop.width, crop.height, FULL.maxSide);
  const thumbSize = fitWithin(crop.width, crop.height, THUMB.maxSide);
  const [full, thumb] = await Promise.all([
    drawWebp(image, crop, fullSize, FULL.quality),
    drawWebp(image, crop, thumbSize, THUMB.quality),
  ]);
  return { full, thumb, ...fullSize };
}
