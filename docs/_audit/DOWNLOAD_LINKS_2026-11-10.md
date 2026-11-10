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

Checks followed redirects and inspected status, content type and available size; binary range requests read a small sample. This is delivery verification, not full-file checksum or device installation qualification.

## Al-Hasakah addition

Added a bilingual Apps-page card for **دليل الحسكة / Al-Hasakah Guide**, linked to the verified published Moalfarras listing:

https://play.google.com/store/apps/details?id=net.alhasakah.app

The supplied malformed `https://plAY:googLE:coM/...` was normalized to the official HTTPS Google Play URL. Name and short description were checked against the listing, updated November 9, 2026. No APK or new managed-product slug was introduced.

## Validation

- `verify:web`: typecheck, lint, production build, 118 tests passed.
- `verify:admin`: typecheck, lint, production build, 11 tests passed.
- Browser suite: 32 passed against the local production build.
- Visual review: Arabic at 390px and English at 1440px; correct Play link and no horizontal overflow.
- Production-wide verification and deployment outcome are reported in the task handoff.

References consulted: https://nextjs.org/docs/app/getting-started/linking-and-navigating and https://vercel.com/docs/deployments. Existing Next.js 16.4.5 and page patterns retained; no dependency or routing changes.
