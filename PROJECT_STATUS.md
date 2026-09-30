# Project Status

## 2026-07-10 Required Windows Runtime + AMD Driver Update

### Completed Today

- Verified that the HEVC, VP9, and Web Media codec packages are installed and healthy.
- Updated Microsoft Visual C++ 2015-2022 Redistributable (x64 and x86) to `14.51.36247.0` through verified Winget packages.
- Verified the official AMD Adrenalin `26.6.4` update for Radeon 780M from the already installed AMD Software update center.
- Downloaded the update from AMD and launched the elevated AMD installer. The installer is now running from `C:\AMD\AMD_Software_Installer_26.6.4\Bin64\AMDSoftwareInstaller.exe`.

### Blocker / Required Local Action

- The AMD installer is elevated above the Windows-control session, so its controls cannot be safely automated. In the visible AMD installer, select `Driver Only` or `Minimal`, leave `Factory Reset` unchecked, then select `Accept & Install`.

### Next Step

1. After the installer completes, verify that Radeon 780M is updated to the AMD-recommended `26.6.4` driver.
2. Check the actual display mode and set 60 Hz or above where the connected display and cable support it.
3. Relaunch MoPlayer PC 1.0.4 and repeat real live playback QA.

## 2026-07-09 MoPlayer PC 1.0.4 Live Playback Stabilization + Local Install

### Completed Today

- Audited the installed Windows client (`1.0.3`), renderer logs, real provider playback, memory use, stream cache, GPU driver state, and application crash events.
- Built and installed MoPlayer PC `1.0.4` locally. The NSIS installer exited `0`; Windows uninstall registration and the installed executable both report `1.0.4`.
- Changed Xtream live playback to try HLS first and retain raw MPEG-TS as an automatic fallback. This gives compatible sources adaptive bitrate, bounded buffering, and native HLS gap recovery while preserving TS-only compatibility.
- Tuned live HLS for unstable IPTV feeds: segment-boundary startup, a four-segment live margin, 45-second main-view buffer, conservative ABR, player-size quality capping, and faster targeted reconnect handling.
- Made every proxied media response `no-store` and reduced Chromium's generic disk cache from 600 MB to 96 MB. Poster/channel artwork remains in its separate cache.
- Safely cleared 606.9 MB of stale MoPlayer browser/GPU cache while preserving `moplayer-pro-data.json`, the library, image cache, and logs.
- Validated type checking, build, stream-proxy behaviour, screenshot QA, packaged smoke test, and real local live playback. The active sports channel opened successfully after the install.
- Kept public Windows release metadata on `1.0.3`: `1.0.4` is installed locally only and must not be advertised until its binary is published to the matching GitHub Release.

### Important Files Modified

- `apps/moplayer-pro-windows/package.json`
- `apps/moplayer-pro-windows/src/renderer/lib/playback.ts`
- `apps/moplayer-pro-windows/src/renderer/components/PlayerView.tsx`
- `apps/moplayer-pro-windows/src/main/streamProxy.ts`
- `apps/moplayer-pro-windows/src/main/main.ts`
- `apps/moplayer-pro-windows/scripts/qa-stream-proxy.mjs`
- `apps/moplayer-pro-windows/README.md`
- `PROJECT_STATUS.md`

### Problems Found And Resolved

- The old profile contained 604.3 MB of Chromium cache, despite live segments needing freshness rather than disk persistence. It was reduced to about 10 MB after cache cleanup and the new `no-store` proxy policy.
- The source profile contains raw MPEG-TS channels with provider-side audio timestamp discontinuities. The player now tries the corresponding HLS endpoint first and automatically returns to TS only when the provider does not provide a usable HLS response.
- The original live configuration had a short three-segment margin, a 30-second main buffer, and aggressive upshifts that increase visible rebuffering on variable IPTV bandwidth.

### Verification

- `npm run verify:windows` passed.
- `npm --prefix apps/moplayer-pro-windows run qa:stream-proxy` passed with no-store media assertion.
- `npm --prefix apps/moplayer-pro-windows run qa:screens` passed; live/player/RTL/multi-view screenshots were produced and inspected.
- `npm run dist:windows` passed and generated a local `MoPlayer-PC-Setup.exe`.
- `npm --prefix apps/moplayer-pro-windows run smoke` passed.
- Local installer exit code: `0`.
- Installed version: `1.0.4` / executable product version `1.0.4.0`.
- Real live TV opened on the newly installed client. No new MoPlayer crash event was recorded during the check.

### Still Needs Attention

- The PC uses AMD Radeon 780M driver `31.0.24019.1006` dated 2024-02-15 and Windows reports the display at 29 Hz. This is outside the application and makes any fast sport appear choppy even when stream playback is healthy. AMD's current Auto-Detect tool should be used in a maintenance window to select the latest compatible driver; then select a confirmed 60 Hz or higher display mode if the HDMI/DisplayPort cable and display support it.
- The packaged smoke run emitted a Chromium GPU-state warning but completed successfully. A recent AMD driver and a proper 60 Hz display link are the required system-level follow-up if that warning or visible stutter returns.
- `1.0.4` remains local only. Publishing it requires uploading the verified installer and portable binary to `moplayer-pc-v1.0.4` before changing the public website metadata/feed.

### Next Recommended Step

1. Keep the installed `1.0.4` build in use and watch a live match after the cache reset.
2. In a convenient maintenance window, update the AMD driver using the official AMD Auto-Detect tool and change the monitor connection/mode from 29 Hz to a supported 60 Hz or higher mode.
3. When release authority is granted, publish the two verified `1.0.4` binaries to GitHub Releases, then update the public Windows feed and validate the in-app updater.

## 2026-06-20 MoPlayer Pro 2.5.24 Old-TV Emulator QA + Production Publish

### Completed Today

- Deleted all existing local Android emulators and left one weak old-TV test AVD: `MoPlayer_Weak_API23_x86_TV_720p` (Android TV 6.0/API 23, x86, 1 CPU, 768 MB RAM, 720p).
- Verified the already published ARM production APK could not install on x86 emulators because release APKs intentionally ship ARM TV ABIs only. An ARM API 23 TV image was created but did not boot reliably on this Windows machine, so functional QA used an x86 debug build from the same source.
- Found and fixed a real cold-start M3U/VIEW intent bug: opening a playlist link into MoPlayer Pro showed the login screen and did not start import. MainActivity now queues incoming playlist intents until `MainViewModel` initialization completes, then imports.
- Fixed Android 6/API 23 Xtream JSON sync failure caused by stream decoding (`Bad position` from the old ICU decoder). Xtream player API responses now materialize before JSON parsing for old TV compatibility.
- Fixed old-TV HTTPS playback behavior: Media3 playback uses a legacy-TV certificate-tolerant playback client on API < 26, and automatic HTTPS HLS playback no longer gets forced into LibVLC where old certificate stores fail.
- Published MoPlayer Pro Android `2.5.24` / `versionCode 62` to Supabase release metadata and updated the static APK at `/downloads/moplayer2/app-release.apk`.
- Deployed public web and admin production apps.

### Important Files Modified

- `apps/moplayer-pro-android/app/src/main/java/com/moalfarras/moplayer/MainActivity.kt`
- `apps/moplayer-pro-android/app/src/main/java/com/moalfarras/moplayer/data/repository/IptvRepository.kt`
- `apps/moplayer-pro-android/app/src/main/java/com/moalfarras/moplayer/data/network/NetworkModule.kt`
- `apps/moplayer-pro-android/app/src/main/java/com/moalfarras/moplayer/ui/player/PlayerScreen.kt`
- `apps/moplayer-pro-android/app/build.gradle.kts`
- `apps/web/src/lib/app-ecosystem.ts`
- `apps/admin/src/lib/app-ecosystem.ts`
- `apps/web/public/downloads/moplayer2/app-release.apk`
- `PROJECT_STATUS.md`

### Problems Found

- Production APK install on weak x86 TV emulator failed with `INSTALL_FAILED_NO_MATCHING_ABIS`; this is expected for ARM-only production builds, but it means x86 functional QA must use debug APKs.
- API 23 ARM TV emulator did not boot reliably on this Windows environment.
- Cold-start playlist link import did not run even though Android delivered the full intent.
- API 23 failed during Xtream JSON sync when decoding directly from `ResponseBody.byteStream()`.
- Old Android playback could fall through to LibVLC for HTTPS HLS, where VLC failed certificate validation on stale TV CA stores.

### Problems Solved

- The temporary user-provided provider imported fully on the weak API 23 x86 TV emulator:
  - Live: `12622`
  - Movies: `20055`
  - Series: `10458`
  - Categories: `124/70/41`
- Movie, live, series, and episode screens loaded on the weak emulator.
- Movie playback, live playback, and series episode playback opened Media3/ExoPlayer without app crash or ANR.
- Series details loaded seasons and episodes with durations from the provider.
- Production `/api/app/config?product=moplayer2` now reports `2.5.24` / code `62`.
- Production `/api/app/releases/latest?product=moplayer2` now reports `moplayer2-2.5.24`.
- Production APK is `49276472` bytes with SHA-256 `3f63482fcb021c8fc6c9eb9ff79e02b43b75fe71932e8958eaf1f7a91bf8dd67`.

### Verification

- `./gradlew.bat :app:assembleDebug` passed for x86 emulator QA.
- `./gradlew.bat :app:assembleRelease --no-daemon --stacktrace` passed.
- `npm run verify:android` passed.
- `npm run verify:web` passed.
- `npm run verify:admin` passed.
- `npm run verify:production` passed.
- Public deploy `dpl_ADybnzxyFD3eqKLwtTGTMDgReUiM` is Ready and aliased to `https://moalfarras.space`.
- Admin deploy `dpl_EWDU39u88StbCBQAUcEA7er3638L` is Ready and aliased to `https://admin.moalfarras.space`.
- Production smoke checks passed for:
  - `https://moalfarras.space/en`
  - `https://moalfarras.space/en/apps/moplayer2`
  - `https://moalfarras.space/en/activate?product=moplayer2`
  - `https://moalfarras.space/api/app/config?product=moplayer2`
  - `https://moalfarras.space/api/app/releases/latest?product=moplayer2`
  - `https://moalfarras.space/api/app/download/latest?product=moplayer2`
  - `https://moalfarras.space/downloads/moplayer2/app-release.apk`
  - `https://admin.moalfarras.space` -> `/login`

### Still Needs Attention

- Final install/playback QA on a physical old ARM Android TV or Fire TV is still recommended because production ARM APKs cannot be installed on the x86 emulator, and the ARM API 23 emulator did not boot here.
- Provider movie descriptions/durations are not always present in bulk Xtream movie lists. MoPlayer fills VOD detail metadata on focus/play through `get_vod_info` to keep initial sync fast.

### Next Recommended Step

- Install production MoPlayer Pro `2.5.24` on one real ARM Android TV/Fire TV device and test QR activation, manual Xtream, full M3U-plus URL import, live playback, one movie, and one series episode.

## 2026-06-20 MoPlayer Pro Android Source Loading Release

### Completed Today

- Fixed MoPlayer Pro Android source import for Xtream, M3U-plus links, incoming playlist URLs, and website QR activation.
- Normalized full provider URLs such as `get.php`, `player_api.php`, and `xmltv.php` to the correct Xtream server base before validation, saving, refresh, account checks, and movie/series detail calls.
- Changed first-run source login so the app loads the local library before entering Home. Cached sources still open immediately and refresh quietly in the background.
- Added cleanup for failed first-run imports so an empty failed server is not left as the active app state.
- Added smart VOD detail refresh/cache through Xtream `get_vod_info` for movie posters, description, duration, rating, cast, director, genre, release date, and trailer metadata when providers omit those fields from the bulk movie list.
- Published MoPlayer Pro Android `2.5.23` / `versionCode 61` to Supabase release metadata and deployed the public website/admin fallback metadata.

### Important Files Modified

- `apps/moplayer-pro-android/app/src/main/java/com/moalfarras/moplayer/data/repository/IptvRepository.kt`
- `apps/moplayer-pro-android/app/src/main/java/com/moalfarras/moplayer/data/repository/XtreamSupport.kt`
- `apps/moplayer-pro-android/app/src/main/java/com/moalfarras/moplayer/ui/MainViewModel.kt`
- `apps/moplayer-pro-android/app/build.gradle.kts`
- `apps/moplayer-pro-android/app/src/test/java/com/moalfarras/moplayer/data/repository/XtreamSupportTest.kt`
- `apps/web/src/lib/app-ecosystem.ts`
- `apps/admin/src/lib/app-ecosystem.ts`
- `apps/web/public/downloads/moplayer2/app-release.apk`
- `docs/android-projects.md`
- `docs/CURRENT_PROJECT_STATE.md`
- `docs/PROJECT_HANDOFF.md`

### Problems Found

- Manual Xtream entry could fail or save a bad base URL when users pasted a full `get.php` or `player_api.php` URL instead of only the host.
- The first login path saved the server and entered Home while the real live/movie/series sync continued in the background, so a failed refresh could look like an empty app.
- The test provider's bulk movie list included posters and ratings but omitted movie descriptions and durations; those fields are available through `get_vod_info`, not the bulk list.

### Problems Solved

- A real Android TV API 36 emulator import using the temporary user-provided provider loaded `12622` live items, `20055` movies, `10458` series, and category counts `124/70/41`.
- The same provider returned movie detail metadata through `get_vod_info`; the app now fetches and caches it on focus/play instead of slowing the initial library sync.
- Production `/api/app/config?product=moplayer2` now reports `2.5.23` / code `61`.
- Production `/api/app/download/latest?product=moplayer2` now redirects to the new Supabase Storage APK for `moplayer2-2.5.23`.

### Verification

- `./gradlew.bat :app:testDebugUnitTest --tests com.moalfarras.moplayer.data.repository.XtreamSupportTest` passed.
- `./gradlew.bat :app:assembleDebug` passed.
- Android emulator QA passed on `MoPlayer_Classic_API36_TV_1080p`: install, launch, real source import, DB counts, and no fatal logcat crash on relaunch.
- `./gradlew.bat :app:assembleRelease` passed; universal APK is `49276473` bytes with SHA-256 `abd79199b9b074d5ce5130847dd16b9c8f2823d548cbd2f6314067a4a50b4ddd`.
- `npm run verify:production` passed.
- Public web deploy `dpl_8dQnxs87huHWVzjAt7P32Vo2veDK` is Ready and aliased to `https://moalfarras.space`.
- Admin deploy `dpl_2w6Hi6GufRNER6Hoja1rBMWzAcQR` is Ready and aliased to `https://admin.moalfarras.space`.
- Production smoke checks passed for `/en`, `/en/apps/moplayer2`, `/en/activate?product=moplayer2`, `/api/app/config?product=moplayer2`, `/api/app/releases/latest?product=moplayer2`, `/api/app/download/latest?product=moplayer2`, `/downloads/moplayer2/app-release.apk`, and `admin.moalfarras.space`.

### Still Needs Attention

- Physical Android TV / Fire TV hardware QA is still recommended because this machine only provided emulators.
- Provider movie metadata quality depends on the provider: if the bulk list omits fields, details are filled on focus/play through `get_vod_info`.

### Next Recommended Step

- Install MoPlayer Pro `2.5.23` on one real target device and test manual Xtream, full M3U-plus URL import, and QR activation against the same known-good provider.

## 2026-06-20 QR Activation Repair

### Completed Today

- Investigated MoPlayer Pro QR activation from the public web API through the Android Pro source-pull flow.
- Reproduced the live production failure shown by the phone screenshot: `/api/app/activation/source/test` returned `Could not test Xtream connection.` for `http://m3mlink.site:80`.
- Confirmed the QR product wiring is correct for Pro: Android Pro uses `productSlug=moplayer2`, QR points to `https://moalfarras.space/activate?product=moplayer2`, and the web APIs filter Pro rows by `product_slug=moplayer2`.
- Fixed web-side Xtream source normalization so pasted `player_api.php`, `get.php`, or `xmltv.php` URLs are reduced to the correct server base before testing.
- Added specific Xtream test failure codes/messages for DNS, timeout, network, HTTP, invalid-response, rejected-credentials, and expired-account cases.
- Changed source send behavior so QR handoff is not blocked when the website cannot reach a provider because of DNS/network/server reachability. The source is queued securely for the paired device, and MoPlayer validates it locally before saving.
- Kept hard blocking for clear provider-side failures such as rejected credentials, expired account, or 401/403 rejection.
- Added unit coverage for Xtream URL normalization, DNS failure messaging, allowed QR handoff for network failure, and blocked handoff for rejected credentials.
- Deployed the public web app to production.

### Important Files Modified

- `apps/web/src/lib/provider-source-security.ts`
- `apps/web/src/app/api/app/activation/source/route.ts`
- `apps/web/tests/unit/provider-source-security.test.ts`
- `PROJECT_STATUS.md`

### Problems Found

- The provider host visible in the screenshot, `m3mlink.site`, did not resolve from local DNS and production web tests returned the same DNS class of failure.
- The old API collapsed DNS/network/parser failures into the generic message `Could not test Xtream connection.`
- The old send endpoint required a successful website-side provider test before QR delivery, so a provider that Vercel could not reach prevented the device from receiving the source.
- `PROJECT_STATUS.md` was missing even though the project agent rules require it.

### Problems Solved

- Production QR create, confirm, source queue, source pull, and source ack were verified live for `moplayer2`.
- The production test route now returns a specific message for the screenshot case: `Server host could not be resolved. Check the domain name, for example m3mlink.site, then try again.`
- The production send route now returns success and the Android/Windows pull endpoint returns `source_available` for a network-unverified source, so QR handoff works and the app performs final local validation.
- Temporary QA rows in Supabase were cleaned after both live tests.

### Verification

- `npm --prefix apps/web exec vitest run tests/unit/provider-source-security.test.ts` passed.
- `npm run verify:web` passed.
- `npm run verify:admin` passed.
- `npm run verify:moplayer-dashboard` passed.
- `npm run verify:android:pro` passed.
- `npm run verify:android:classic` passed.
- `npm run verify:windows` passed.
- Production deploy `dpl_5CRs9SoWJJpyrAaTUhBT53tU7vAL` is Ready and aliased to `https://moalfarras.space` and `https://www.moalfarras.space`.
- Production smoke checks passed:
  - `https://moalfarras.space/en/activate?product=moplayer2` -> 200
  - `https://moalfarras.space/ar/activate?product=moplayer2` -> 200
  - `https://moalfarras.space/api/app/config?product=moplayer2` -> 200
  - `https://moalfarras.space/api/app/download/latest?product=moplayer2` -> 307 to the current Supabase APK (`2.5.23` after the source-loading release)
  - `https://admin.moalfarras.space` -> 307 `/login`

### Still Needs Attention

- If a real provider domain does not resolve or the credentials are wrong, the app will still reject it during local validation. The website can now deliver the source by QR, but it cannot make an invalid/expired provider account work.
- The local `npx vercel build --prod` path failed with `spawn cmd.exe ENOENT`; direct `npx vercel deploy --prod --yes` succeeded and built on Vercel. This appears to be a local Vercel CLI/Windows spawn issue, not an app build issue.

### Next Recommended Step

- Test one real MoPlayer Pro device with a known-good provider URL and credentials. If the device still rejects the source after QR delivery, capture the Android app error text because the remaining issue would be provider reachability or credential validation on-device, not the website handoff.
