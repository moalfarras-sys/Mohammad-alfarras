import type { ManagedAppSlug } from "./app-products";

/**
 * The verified current Android release of each managed app.
 *
 * This is the single offline fallback used by the public site (config API,
 * product pages, download routes) and the admin control center whenever the
 * database has no release rows. Keep it in sync with the GitHub Release that
 * actually hosts the APK: version, size and SHA-256 must match the file, and
 * `publishedAt` is the GitHub Release publish time (never "now").
 */
export type CurrentAppRelease = {
  productSlug: ManagedAppSlug;
  releaseId: string;
  releaseSlug: string;
  versionName: string;
  versionCode: number;
  /** ISO-8601 publish time of the GitHub Release. */
  publishedAt: string;
  minSdk: number;
  targetSdk: number;
  releaseNotes: string;
  /** One-paragraph notes shown in the in-app update prompt. */
  updateNotes: string;
  compatibilityNotes: string;
  asset: {
    id: string;
    label: string;
    abi: "universal";
    url: string;
    fileSizeBytes: number;
    checksumSha256: string;
  };
};

export const currentAppReleases: Record<ManagedAppSlug, CurrentAppRelease> = {
  moplayer: {
    productSlug: "moplayer",
    releaseId: "release-moplayer-3-0-0",
    releaseSlug: "moplayer-3.0.0",
    versionName: "3.0.0",
    versionCode: 34,
    publishedAt: "2026-12-06T13:09:54.000Z",
    minSdk: 24,
    targetSdk: 36,
    releaseNotes:
      "MoPlayer Classic 3.0 \"Living Experience\": a living Home sky that follows the real time and your city's weather (sun by the day's sunrise and sunset, moon by its real phase, clouds, rain on the glass with a wiper, snow, fog and lightning), a guided setup after sign-in for language, look, backdrop, clock, layout, player and parental lock with a live preview, one design across every screen that follows your accent and Cinema, Living, Glass or Pure mode, a cleaner player with an Ends at time and track names such as English · 5.1, a larger sign-in brand, settings that preview each section, recent searches, branded posters for titles without artwork, Latin digits in Arabic, remote focus and Favorites fixes, and calm visuals chosen automatically on low-power TVs.",
    updateNotes:
      "MoPlayer Classic 3.0: a living Home sky with real weather, guided setup, one design on every screen, a cleaner player and many TV fixes.",
    compatibilityNotes: "Recommended universal TV APK for Android 7.0+ with arm64-v8a and armeabi-v7a native code included.",
    asset: {
      id: "asset-moplayer-3-0-0-universal",
      label: "Recommended TV APK",
      abi: "universal",
      url: "https://github.com/moalfarras-sys/Mohammad-alfarras/releases/download/moplayer-android-3.0.0/app-sideload-universal-release.apk",
      fileSizeBytes: 60763812,
      checksumSha256: "d3a453f5a3a09af6091599c6cfd690116dbe5232bb484260c071680b2ce8ce87",
    },
  },
  moplayer2: {
    productSlug: "moplayer2",
    releaseId: "release-moplayer2-v2-7-5",
    releaseSlug: "moplayer2-2.7.5",
    versionName: "2.7.5",
    versionCode: 75,
    publishedAt: "2026-11-06T19:52:31Z",
    minSdk: 23,
    targetSdk: 36,
    releaseNotes:
      "MoPlayer Pro 2.7.5: cleaner Home without recent/new live shelves, larger posters and gentle motion, smarter Arabic/English channel search, latest-episode resume, reliable series access, recurring library freshness checks and update notices outside playback.",
    updateNotes:
      "MoPlayer Pro 2.7.5: cleaner Home without recent/new live shelves, larger posters and gentle motion, smarter Arabic/English channel search, latest-episode resume, reliable series access, recurring library freshness checks and update notices outside playback.",
    compatibilityNotes: "Recommended universal MoPlayer Pro APK for Android 6.0+ and Android TV devices with ARM 32-bit or 64-bit processors.",
    asset: {
      id: "asset-moplayer2-v2-7-5-universal",
      label: "MoPlayer Pro Universal Android TV APK",
      abi: "universal",
      url: "https://github.com/moalfarras-sys/Mohammad-alfarras/releases/download/moplayer-pro-v2.7.5/app-universal-release.apk",
      fileSizeBytes: 56203839,
      checksumSha256: "21353385f397483c0b0afb0d1219ac4ddd7f00d20f16dfcc1d50e96e2af2ffff",
    },
  },
};

/**
 * How a TV owner installs each Android app without a browser: the numeric
 * code typed into the AFTVnews "Downloader" app and the short, remote-typeable
 * link that always redirects to the latest APK of that product.
 *
 * Downloader codes (go.aftvnews.com) are numeric, permanent and cannot be
 * edited after creation. When the owner registers new codes that point at the
 * short links, change ONLY `downloaderCode` here; every product page, the /tv
 * page and the install sections read it from this record.
 *
 * Current codes (2026-10): 2418397 opens /en/apps/moplayer, 4608937 opens
 * /en/apps/moplayer2.
 */
export type AppTvInstall = {
  productSlug: ManagedAppSlug;
  /** Numeric Downloader (AFTVnews) code. */
  downloaderCode: string;
  /** Short path served by the public site, e.g. "/mp". Always lowercase. */
  shortPath: string;
  /** Short link without scheme, for typing with a remote: "moalfarras.de/mp". */
  shortUrl: string;
};

export const tvInstallHost = "moalfarras.de";

/** The TV-first download page (no locale prefix). */
export const tvInstallPagePath = "/tv";

export const appTvInstall: Record<ManagedAppSlug, AppTvInstall> = {
  moplayer: {
    productSlug: "moplayer",
    downloaderCode: "2418397",
    shortPath: "/mp",
    shortUrl: `${tvInstallHost}/mp`,
  },
  moplayer2: {
    productSlug: "moplayer2",
    downloaderCode: "4608937",
    shortPath: "/mp2",
    shortUrl: `${tvInstallHost}/mp2`,
  },
};

const androidVersionByApi: Record<number, string> = {
  21: "5.0",
  22: "5.1",
  23: "6.0",
  24: "7.0",
  25: "7.1",
  26: "8.0",
  27: "8.1",
  28: "9",
  29: "10",
  30: "11",
  31: "12",
  32: "12L",
  33: "13",
  34: "14",
  35: "15",
  36: "16",
};

/** Marketing Android version for an API level, e.g. 24 -> "7.0". */
export function androidVersionForApi(apiLevel: number): string | null {
  return androidVersionByApi[apiLevel] ?? null;
}

/** Human-readable minimum requirement, e.g. "Android 7.0+ (API 24)". */
export function androidRequirementLabel(minSdk: number): string {
  const version = androidVersionForApi(minSdk);
  return version ? `Android ${version}+ (API ${minSdk})` : `Android API ${minSdk}+`;
}
