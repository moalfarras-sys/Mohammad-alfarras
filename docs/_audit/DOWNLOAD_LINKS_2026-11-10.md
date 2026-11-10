# Public download audit — 2026-11-10

Scope: live `https://moalfarras.space`, including links rendered by Apps, MoPlayer family/Classic/Pro/PC/iPhone, MoOS and TV installation pages.

## Results

- Classic APK: latest-download endpoint and `/mp` return the APK successfully (53,237,761 bytes; production config 2.5.1).
- Pro APK: latest-download endpoint and `/mp2` return the APK successfully (56,203,839 bytes; production config 2.7.5).
- Windows installer and portable endpoints both return binary data successfully. Installer size: 115,551,141 bytes.
- MoOS desktop, NVIDIA and cloud installer endpoints return shell scripts (HTTP 200).
- MoOS ISO, signature and SHA-256 endpoints, including the direct links rendered on the page, support successful HTTP 206 byte-range responses.
- MoOS installation guides for cloud, ARM and NVIDIA, and delivery proof return HTTP 200.
- iPhone remains coming soon, with no public App Store download to verify.
- No broken download was observed. In-page `#download` is a section anchor, not a file URL.

Checks followed redirects and inspected status, content type and available size. Full Classic and Pro APK downloads additionally matched the production config sizes and SHA-256 values: Classic `210aba349a743437c6610bb6712ba78b719bd0bfc43389c2cbf966c909f3ea1c`, Pro `21353385f397483c0b0afb0d1219ac4ddd7f00d20f16dfcc1d50e96e2af2ffff`. Other binary range requests read a small sample. Device installation was not tested.

## Al-Hasakah addition

Added a bilingual Apps-page card for **دليل الحسكة / Al-Hasakah Guide**, linked to the verified published Moalfarras listing:

https://play.google.com/store/apps/details?id=net.alhasakah.app

The supplied malformed `https://plAY:googLE:coM/...` was normalized to the official HTTPS Google Play URL. Name and short description were checked against the listing, updated November 9, 2026. No APK or new managed-product slug was introduced.

## Validation

- `verify:web`: typecheck, lint, production build, 118 tests passed.
- `verify:admin`: typecheck, lint, production build, 11 tests passed.
- Browser suite: 32 passed against the local production build.
- Visual review: Arabic at 390px and English at 1440px; correct Play link and no horizontal overflow.
- `npm run verify:production`: passed, including both Android unit-test/lint gates and dashboard build.
- Production deployment `dpl_3wCEbniRGxHgBa8hrzCzAWniqrYs` is ready on `https://moalfarras.space` (project `mohammad-alfarras`, root `apps/web`). Deployed from an isolated checkout at `b7a5f406`; existing unrelated Android/workspace changes were excluded.
- Post-deploy checks: `/en`, `/en/apps/moplayer2`, `/en/activate?product=moplayer2`, `/api/app/config?product=moplayer2`, and the admin domain return HTTP 200. Both `/ar/apps` and `/en/apps` contain the new card and exact Google Play URL.

References consulted: https://nextjs.org/docs/app/getting-started/linking-and-navigating and https://vercel.com/docs/deployments. Existing Next.js 16.4.5 and page patterns retained; no dependency or routing changes.

## Deeper follow-up audit

- Crawled 59 sitemap/Apps/TV pages, 219 distinct internal links and assets: no HTTP failures or missing same-page anchors.
- Examined 19 routes at both 390px and 1440px (38 browser cases): HTTP 200, one H1, no uncaught page errors, no broken loaded images or horizontal overflow. Scrolling revealed all animated sections on Apps, Pro, PC and MoOS; reviewed screenshots outside the repository.
- Existing 32 browser tests also passed against the live production site.
- Downloaded both complete Windows executables; verified `MZ` executable headers, exact sizes (installer 115,551,141; portable 115,333,222) and SHA-256 against the published release manifest.
- Verified Android release-specific, exact-asset-pinned and universal/ARM32/ARM64 download variants. All return 307 with `Cache-Control: no-store`; byte ranges at offsets 1024–2047 return 206 and correct total file sizes. Pro has separate 31,247,764-byte ARM32 and 34,966,194-byte ARM64 APKs; Classic uses the universal file for both ARM variants.
- Both AFTVnews numeric codes resolve in Chromium. Their destination is the product page (`2418397` → `/en/apps/moplayer`, `4608937` → `/en/apps/moplayer2`), not the raw APK. Updated the shared individual/family installation instructions in both languages to tell visitors to choose their edition's APK on that page, or use `/mp` or `/mp2` for a direct download. Automated Python access to AFTVnews was blocked/timed out; real-browser checks succeeded.
- All 22 outgoing public links answered successfully except LinkedIn, which returned its automated-access block (999). That response does not establish whether the public profile is available to a signed-in human.
- Completed Apps metadata and collection description to include Al-Hasakah Guide and MoOS, and made the lead accurately describe official downloads and store links.
- No full MoOS ISO download or physical Android/Windows/TV installation was performed in this website audit. No activation was created, provider data sent, contact message submitted or admin state changed.

The follow-up retains the existing Next.js 16.4.5 stack. Metadata guidance checked against https://nextjs.org/docs/app/getting-started/metadata-and-og-images; byte-range semantics checked against https://developer.mozilla.org/en-US/docs/Web/HTTP/Guides/Range_requests.

Follow-up validation: `npm run verify:production` passed after the final instruction changes (118 web and 11 admin tests, builds/typechecks/lints, dashboard and both Android gates). All 32 browser tests passed again on the final local production build. Final Arabic 390px and English 1440px instruction screenshots were reviewed; no horizontal overflow.
