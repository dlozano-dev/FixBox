import encode, { init } from "@jsquash/webp/encode.js";
import simdWasmUrl from "@jsquash/webp/codec/enc/webp_enc_simd.wasm?url";
import wasmUrl from "@jsquash/webp/codec/enc/webp_enc.wasm?url";

// WASM WebP encoder for browsers whose canvas can't encode WebP (Safari / iOS, D-55). Only loaded
// through a dynamic import, so other browsers never download it. The .wasm files are served by Vite
// as assets; `locateFile` points the Emscripten module at them (SIMD build when supported).
let ready: Promise<unknown> | undefined;

export async function encodeWebpWasm(pixels: ImageData, quality: number): Promise<Blob> {
  ready ??= init({
    locateFile: (path: string) => (path.includes("simd") ? simdWasmUrl : wasmUrl),
  }).catch((error: unknown) => {
    ready = undefined;
    throw error;
  });
  await ready;
  const buffer = await encode(pixels, { quality: Math.round(quality * 100) });
  return new Blob([buffer], { type: "image/webp" });
}
