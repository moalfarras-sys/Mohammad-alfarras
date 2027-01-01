import { getCloudflareContext } from "@opennextjs/cloudflare";

export function workerDatabase() {
  if (typeof navigator === "undefined" || navigator.userAgent !== "Cloudflare-Workers") return null;
  const { env } = getCloudflareContext();
  return (env as { CMS_DB?: { connectionString: string } }).CMS_DB?.connectionString ?? null;
}
