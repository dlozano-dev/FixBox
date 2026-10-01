/** Image sizes from docs/frontend.md §7: longest side and WebP quality of each uploaded file. */
// D-56: full up to UHD (3840 px), thumb sharp on 3× phone screens in cards and previews.
export const FULL = { maxSide: 3840, quality: 0.9 } as const;
export const THUMB = { maxSide: 1024, quality: 0.8 } as const;
/** Fills the parts of a zoomed-out crop that the photo does not cover (D-55). */
export const CROP_BACKGROUND = "#000000";

/**
 * A crop rectangle in pixels of the original image (react-easy-crop's `croppedAreaPixels`). Zoomed
 * out below 1 it can be larger than the image and start at negative coordinates.
 */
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

/** Thrown when the browser has no WebP encoder and the fallback encoder could not run. */
export class WebpUnsupportedError extends Error {
  constructor(options?: ErrorOptions) {
    super("This browser cannot encode WebP images", options);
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

/**
 * Smallest cropper zoom that still shows the whole image inside a frame of `aspect`, e.g. a portrait
 * phone photo in the 16:9 MAIN frame. Zoom 1 = the frame filled by the image.
 */
export function zoomToFit(imageWidth: number, imageHeight: number, aspect: number) {
  const ratio = imageWidth / imageHeight;
  return Math.min(ratio / aspect, aspect / ratio);
}

/**
 * Where the whole image lands on an output canvas of `output` size showing `area`. Parts outside
 * the canvas are clipped by the canvas; parts of the canvas the image doesn't cover stay background.
 */
export function imagePlacement(
  area: CropArea,
  imageWidth: number,
  imageHeight: number,
  output: { width: number; height: number },
) {
  const scaleX = output.width / area.width;
  const scaleY = output.height / area.height;
  return {
    x: -area.x * scaleX,
    y: -area.y * scaleY,
    width: imageWidth * scaleX,
    height: imageHeight * scaleY,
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

function canvasOf(size: { width: number; height: number }) {
  const canvas = document.createElement("canvas");
  canvas.width = size.width;
  canvas.height = size.height;
  const context = canvas.getContext("2d");
  if (!context) throw new Error("Canvas is not available");
  context.imageSmoothingQuality = "high";
  return { canvas, context };
}

let nativeWebp: boolean | undefined;

/** Safari (every iPhone browser) has no canvas WebP encoder: it silently returns PNG instead. */
function hasNativeWebp() {
  nativeWebp ??= document
    .createElement("canvas")
    .toDataURL("image/webp")
    .startsWith("data:image/webp");
  return nativeWebp;
}

async function encodeWebp(
  canvas: HTMLCanvasElement,
  context: CanvasRenderingContext2D,
  quality: number,
): Promise<Blob> {
  if (hasNativeWebp()) {
    const blob = await new Promise<Blob | null>((resolve) =>
      canvas.toBlob(resolve, "image/webp", quality),
    );
    if (blob?.type === "image/webp") return blob;
  }
  try {
    // Lazy: only browsers without native WebP download the WASM encoder (D-55).
    const { encodeWebpWasm } = await import("./webpWasm");
    const pixels = context.getImageData(0, 0, canvas.width, canvas.height);
    return await encodeWebpWasm(pixels, quality);
  } catch (error) {
    throw new WebpUnsupportedError({ cause: error });
  }
}

/** Crops the image at `src` and encodes the full and thumb WebP files (D-19). */
export async function cropToWebp(src: string, area: CropArea): Promise<CroppedImage> {
  const image = await loadImage(src);
  const fullSize = fitWithin(Math.round(area.width), Math.round(area.height), FULL.maxSide);
  const full = canvasOf(fullSize);
  full.context.fillStyle = CROP_BACKGROUND;
  full.context.fillRect(0, 0, fullSize.width, fullSize.height);
  const place = imagePlacement(area, image.naturalWidth, image.naturalHeight, fullSize);
  full.context.drawImage(image, place.x, place.y, place.width, place.height);

  // The thumb comes from the (much smaller) full canvas: less work and memory on phones.
  const thumbSize = fitWithin(fullSize.width, fullSize.height, THUMB.maxSide);
  const thumb = canvasOf(thumbSize);
  thumb.context.drawImage(full.canvas, 0, 0, thumbSize.width, thumbSize.height);

  const fullBlob = await encodeWebp(full.canvas, full.context, FULL.quality);
  const thumbBlob = await encodeWebp(thumb.canvas, thumb.context, THUMB.quality);
  return { full: fullBlob, thumb: thumbBlob, ...fullSize };
}
