/** A PUT to storage failed (network, CORS, expired URL…). */
export class StorageUploadError extends Error {
  constructor(status: number) {
    super(`Upload to storage failed (HTTP ${status})`);
    this.name = "StorageUploadError";
  }
}

/**
 * PUTs a WebP file to a presigned URL. XHR instead of fetch because fetch has no upload progress.
 * The URL signs `Content-Type: image/webp`, so the header must match (D-52).
 */
export function putFile(url: string, file: Blob, onProgress: (loaded: number) => void) {
  return new Promise<void>((resolve, reject) => {
    const xhr = new XMLHttpRequest();
    xhr.open("PUT", url);
    xhr.setRequestHeader("Content-Type", "image/webp");
    xhr.upload.onprogress = (event) => onProgress(event.loaded);
    xhr.onload = () => {
      if (xhr.status >= 200 && xhr.status < 300) {
        onProgress(file.size);
        resolve();
      } else {
        reject(new StorageUploadError(xhr.status));
      }
    };
    xhr.onerror = () => reject(new StorageUploadError(0));
    xhr.send(file);
  });
}
