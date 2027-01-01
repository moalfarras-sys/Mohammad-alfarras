import { readFile } from "node:fs/promises";
import path from "node:path";

import { getPdfRegistry } from "@/lib/cms-documents";
import { readSnapshot } from "@/lib/content/store";

export const runtime = "nodejs";
export const dynamic = "force-dynamic";

type PdfVariant = "branded" | "ats";
type CvLocale = "ar" | "en" | "de";

function normalizeLocale(value: string | null): CvLocale {
  if (value === "ar") return "ar";
  if (value === "de") return "de";
  return "en";
}

// Local Next builds can use the on-disk files. Workers serve them via ASSETS.
const CV_FILES: Record<CvLocale, string> = {
  ar: path.join(process.cwd(), "public", "cv", "Mohammad-Alfarras-CV-ar.pdf"),
  en: path.join(process.cwd(), "public", "cv", "Mohammad-Alfarras-CV-en.pdf"),
  de: path.join(process.cwd(), "public", "cv", "Mohammad-Alfarras-CV-de.pdf"),
};

function normalizeVariant(value: string | null): PdfVariant {
  return value === "ats" ? "ats" : "branded";
}

export async function GET(request: Request) {
  const { searchParams } = new URL(request.url);
  const locale = normalizeLocale(searchParams.get("locale"));
  const variant = normalizeVariant(searchParams.get("variant"));

  try {
    const snapshot = await readSnapshot();
    const registry = getPdfRegistry(snapshot);
    const activeMode = registry.active[variant];
    const upload = registry.uploads[variant];

    if (activeMode === "uploaded" && upload?.url) {
      return Response.redirect(upload.url, 302);
    }
  } catch {
    // Fall back to the bundled PDF if CMS content cannot be read.
  }

  // Serve the locale-specific, site-branded CV generated from /cv-print/[locale].
  // Falls back to the bundled Lebenslauf only if the generated file is missing.
  const candidates = [CV_FILES[locale], path.join(process.cwd(), "public", "Lebenslauf.pdf")];

  // Never send cookies or request parameters to the asset binding.
  if (typeof navigator !== "undefined" && navigator.userAgent === "Cloudflare-Workers") {
    const { getCloudflareContext } = await import("@opennextjs/cloudflare");
    const { env } = getCloudflareContext();
    const assets = (env as { ASSETS?: { fetch: (url: string) => Promise<Response> } }).ASSETS;
    for (const file of [`cv/Mohammad-Alfarras-CV-${locale}.pdf`, "Lebenslauf.pdf"]) {
      const asset = await assets?.fetch(`https://moalfarras.de/${file}`);
      if (asset?.ok && asset.headers.get("content-type")?.startsWith("application/pdf")) {
        return new Response(asset.body, { headers: pdfHeaders(locale, variant) });
      }
      await asset?.body?.cancel();
    }
    return new Response("CV not found", { status: 404 });
  }

  let pdf: Buffer | null = null;
  for (const candidate of candidates) {
    try {
      pdf = await readFile(candidate);
      break;
    } catch {
      // try the next candidate
    }
  }

  if (!pdf) {
    return new Response("CV not found", { status: 404 });
  }

  return new Response(new Uint8Array(pdf), { headers: pdfHeaders(locale, variant) });
}

function pdfHeaders(locale: CvLocale, variant: PdfVariant) {
  return {
    "Content-Type": "application/pdf",
    "Content-Disposition": `inline; filename="Mohammad-Alfarras-CV-${locale}-${variant}.pdf"`,
    "Cache-Control": "public, max-age=3600",
  };
}
