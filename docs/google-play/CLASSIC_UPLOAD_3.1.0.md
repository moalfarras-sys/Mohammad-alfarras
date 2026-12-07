# MoPlayer Classic 3.1.0 — Google Play upload hand-off

Status on 2026-12-07: the bundle is built and preflighted locally. **Nothing has been
uploaded.** No Play Console app record for `com.mo.moplayer` has been observed. This
session had no browser access to the Console (neither Claude in Chrome nor desktop
control was connected).

## The bundle

- Local file (git-ignored): `artifacts/google-play/classic-3.1.0/moplayer-classic-3.1.0-36.aab`
- SHA-256 `eef6ad8d4c078c08032b59e18f807e02147c2e1b6132b4e2491f8035a0a1ddbf`, 98.9 MB
- Package `com.mo.moplayer`, version 3.1.0 (code 36), target SDK 36, min SDK 24.
- Upload certificate SHA-256 `97dad77680a62c4ead62634f59b4d4a44315dba6687bde9cb4576a6a527a593d`
  (the same key as every public Classic sideload release).
- `scripts/android-play-preflight.py` passed: binary checks, 16 KB native alignment,
  permissions, foreground service type. Report: `preflight.json` next to the bundle.
- LibVLC is the audited LGPL 3.7.6 build shared with Pro's Play flavor; ARM `libvlc.so`
  hashes match `apps/moplayer-pro-android/app/libs/libvlc-moplayer-lgpl-3.7.6.aar`.
  Its corresponding source is the public release `moplayer-libvlc-lgpl-3.7.6`.

Rebuild from the commit recorded in PR #95 with
`node scripts/run-gradle.mjs classic bundlePlayRelease --max-workers=2`, then run the
preflight with `JAVA_TOOL_OPTIONS="-Duser.language=en -Duser.country=US"`. With the
Arabic system locale, bundletool otherwise rejects `classes2.dex` because it formats the
expected name with Arabic digits.

## Console steps (owner, or an agent with Console access)

1. In the Moalfarras developer account, create an app: name **MoPlayer**, default
   language English (United States), app, free. Check the price before you save,
   because Pro is a separate paid app. Accept only the declarations the owner agrees to.
2. Play App Signing: let Google manage the app signing key. The upload key is the
   release key above. Do not export or transfer private keys.
3. Store listing: copy `docs/google-play/listings/classic/en-US` and `ar` (title, short
   and full description). Category Video Players & Editors. Contact email from
   `listing.json`. Privacy `https://moalfarras.de/en/privacy`.
4. Graphics: 512 px icon, 1024×500 feature graphic and 320×180 TV banner from
   `node scripts/prepare-google-play-assets.mjs <dir>`. Use phone and TV screenshots
   of the real app with synthetic data only (`ClassicHomeVisualTest -e themeGallery true`,
   `ClassicSurfaceVisualTest -e screenshots true`). No real provider content.
5. App content: Data safety per `docs/google-play/DATA_SAFETY.md` (weather uses an IP
   location lookup and Open-Meteo), no ads, the content rating and target audience
   questionnaires (answer them as the owner did for Pro, adjusted for Classic's features),
   and app access instructions from `APP_REVIEW.md`.
6. Android TV: opt in under Advanced settings > Form factors. The bundle declares
   Leanback, optional touchscreen and a TV banner.
7. Testing: a new personal developer account needs a **closed test with at least 12
   opted-in testers for 14 continuous days** before it can apply for production. Create
   a closed track, upload the bundle, use release notes from `release_notes.txt`, and
   add tester lists. The Pro lists can be reused only with the testers' consent.
8. After Google's review, record the result (track, version, date, URL) in
   `docs/google-play-readiness.md`. A local bundle or an accepted draft is not a
   published Play Store app.
