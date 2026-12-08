# MoPlayer Classic 3.0 — development plan and handoff

Owner app: `apps/moplayer-android` (slug `moplayer`, package `com.mo.moplayer`).
MoPlayer Pro (`apps/moplayer-pro-android`, slug `moplayer2`) is a separate product and is
out of scope here. Read `apps/moplayer-android/AGENTS.md` before editing; it holds the
binding engineering rules. This file is the product plan: where 3.0 stands, what is next,
and how to verify it.

Last updated: 2026-12-08. **Classic 3.0.0 / code 34 is the public sideload release**: GitHub
release `moplayer-android-3.0.0`, Supabase rows `moplayer-3.0.0` (migration
`supabase/migrations/20261206120000_moplayer_classic_300_release.sql`), website fallback in
`packages/shared/src/app-releases.ts`. It was not uploaded to Google Play. Old branches are
kept as `archive/*` tags; start new work from `main` and bump `versionCode` past 34.

**3.1.0 / code 38 is the latest development build on branch `fix/classic-3.0.1-live-perf`**
(PR #95, not yet released). It fixes the field reports "Live does not play, the app freezes, it is
slow", and adds new looks and the living screensaver:

- Live crash: upstream LibVLC 3.6+ is built with assertions, and
  `demux/adaptive/playlist/SegmentList.cpp` `assert(duration)` aborts the whole app when a
  refreshed live HLS playlist skips media-sequence numbers (a late refresh on a slow TV).
  `ui/player/engine/LiveStreamRouting.kt` sends Xtream live `.m3u8` to LibVLC as `.ts`
  when the provider allows TS, and HLS-only providers to Media3. Reproduce with
  `scripts/qa/mock_xtream_server.py --hls-jump-every 3`.
- Xtream short EPG titles and descriptions arrive base64-encoded; `XtreamEpgText` decodes
  them only when most of a response decodes to readable UTF-8.
- Live TV opens with focus on the playing channel; movie details no longer wait behind a
  spinner for the provider; LOW-tier TVs get a still sky under "Auto" effects
  (`SkyQualityPolicy`), no endless spotlight drift and a background LibVLC preload.
- Movies and Series browser: hero preview (backdrop, overlapping poster, rating, year and
  runtime chips, plot, credits), ambient backdrop, real per-category counts.
- Seven looks (Cinema, Living, Glass, Pure, Noir, Sunset, Neon). Each look defines palette,
  corner radius, edge strength, sky behaviour and a sky grade (`ClassicAppearance`); Home
  cards, spotlight, dock, panels and the weather sky read these properties, so a new look
  needs no special cases. Room is at version 9 (migrations 7→8→9 adopted from the agent WIP).
- Living screensaver (`ui/living/screensaver`): after `TvUiPreferences.screensaverMinutes` idle
  on Home (default 5, Settings > Interface) the scene shows Home's sky and weather, a large
  clock and new titles (backdrop fade or floating poster). OK opens details; other keys return
  with focus kept (Home is set to alpha 0, never INVISIBLE, so focus survives). Text drifts
  every minute for OLED. `LivingDreamService` offers the same scene as the system screensaver;
  start it on the TV emulator with `adb shell settings put secure screensaver_components
  com.mo.moplayer.debug/com.mo.moplayer.ui.living.screensaver.LivingDreamService` and
  `adb shell am start -a com.google.android.pano.action.SLEEP`, then delete the setting again.

## 1. Product direction

MoPlayer Classic 3.0 "Living Experience" is a TV-first IPTV/OTT player that should feel
like a complete entertainment system, not a list of settings:

- One living environment: Home, Login and setup share a real-weather sky (sun, moon by
  real phase, clouds, rain, snow, fog, lightning, glass drops, wiper).
- One design system: every surface follows the saved accent and appearance mode
  (Cinema, Living, Glass, Pure). No hard-coded colors in new work.
- Remote first: every action reachable with the D-pad, clear focus states, Back always
  closes the top-most layer first.
- Arabic and English as equals: RTL layout, `textAlignment="viewStart"` for provider
  titles, clock digits LTR.
- Real features only: no fake data, no buttons without behavior.
- Runs on 2 GB ARMv7 TVs (API 24+): low tiers get calm, cached visuals automatically.

### Design continuation, December 7, 2026

The local 3.1.0 worktree extends the seven appearances across Home, the libraries,
Live TV, the guide, Archive, Search, Favorites, Settings, Login and QR activation.
The existing surface helpers carry a shared palette, edge treatment and remote
focus states through those screens. Cinema and Noir also use featured artwork
behind Home. A fitted shelf shows the resume row above the navigation dock, and
the billboard follows the same selection as the spotlight. The movie detail
screen keeps playback actions close to short descriptions and bounds the
scrolling description on smaller screens. The full-screen live player shows
the program in progress, its elapsed time and the next title when guide data
is present.

The Views layouts use the measured viewport and keep the TV focus outline
visible while the viewer browses. These changes use the existing Android SDK
and focus system. [Android TV focus](https://developer.android.com/design/ui/tv/guides/styles/focus-system)
[Immersive lists](https://developer.android.com/design/ui/tv/guides/components/immersive-list)
[Responsive Android Views](https://developer.android.com/develop/ui/views/layout/responsive-adaptive-design-with-views)

The final local debug APK passed on Android 36 emulators for 1080p TV and a
landscape phone. Each emulator passed the Home, screen layout, media fixture
and screenshot suites, plus 20 regression tests. The phone touch pass opened
the M3U setup form and selected the Movies search filter. Both distribution
flavors passed 134 unit tests and Lint with zero errors.

The signed ARMv7 build 37 updated build 36 in place on the TCL Smart TV Pro
with Android 11. The APK digest matched the installed package and the
existing Home library showed all three shelves. D-pad navigation reached
Movies, Series, Favorites, Search, Settings and Live TV. The tour opened
movie and series details and the program guide. A local MP4 played, paused
and resumed with decoded frames visible. In the repeated dock sweep, the
median frame time was 17 ms compared with 19 ms on build 36. The 90th
percentile was 31 ms in both runs.

Build 38 incorporates one more detail-screen fix from the physical tour.
When the provider supplies a title and poster alone, the screen keeps Play
and Favorite visible and hides the empty synopsis and metadata separators.

#### Design stages

1. Qualify the current screens on the TV and phone emulators in Arabic and English.
   Walk the three Home lenses, browse and search, open details, start playback
   and use Back to return to the same selection. Exercise the shorter landscape
   phone viewport and each TV interface size.
2. Refine the library and discovery flows with real catalog relationships.
   Use the existing saved progress, favorites, season/episode and EPG data as
   the basis for recommendations and useful empty states.
3. Polish the active-source, playback and accessibility sections of Settings.
   Keep existing stored choices, and make the common actions reachable directly
   by touch and remote. Keep advanced controls reachable in their own section.
4. Repeat the signed upgrade, remote tour and playback checks on the TCL after
   later changes. Include sustained viewing, channel switching and background
   transitions before public distribution.

## 2. Architecture map (where things live)

| Area                    | Code                                                          | Notes                                                                                                              |
| ----------------------- | ------------------------------------------------------------- | ------------------------------------------------------------------------------------------------------------------ |
| Living Sky              | `ui/living/sky/*`                                             | Pure model (`SkyModel.kt`, unit tested), cached static layer + dynamic particles. `LivingSkyView` hosts it in XML. |
| Compose design system   | `ui/living/LivingDesign.kt`                                   | `LivingTheme`, `LivingPanel`, `LivingOption`, `LivingButton`, `LivingSwitch`.                                      |
| View design system      | `util/FocusStyleHelper.kt`, `ui/common/BaseThemedActivity.kt` | Tags `living_control`, `accent_button`, `appearance_panel`, `appearance_card` are repainted from the accent.       |
| First-run setup         | `ui/setup/*`                                                  | Nine-step Compose for TV wizard with theme packs; writes the same stores as Settings.                              |
| Appearance quick editor | `ui/appearance/*`                                             | Compose screen reachable from Settings > Interface.                                                                |
| Home                    | `ui/home/*`, `activity_home.xml`                              | Controllers own chrome, focus, spotlight, ambience. Sky decision in `HomeChromeController.applyLivingSky`.         |
| Login / activation      | `ui/login/*`, `ui/activation/*`                               | Living Sky backdrop, brand lockup (`drawable-nodpi/moplayer_brand_mark.webp` + white wordmark).                    |
| Player                  | `ui/player/*`, `ui/player/engine/*`                           | Media3 and LibVLC behind `PlayerEngine`; dock floats on a cinema fade; error card owns the screen.                 |
| Settings                | `ui/settings/*`, `activity_settings.xml`                      | Category rail previews its panel on focus; OK enters the panel.                                                    |
| Weather icons           | `scripts/design/classic_weather_icons.py`                     | Generates the eight gradient vector icons.                                                                         |

## 3. Screen status (TV audit on TCL Android 11 + Android TV emulator)

Legend: Done = redesigned and verified; Polish = works, visual/UX debt listed; Next = planned.

| Screen                   | Status | Remaining work                                                                                                                                                                                                                                                                                            |
| ------------------------ | ------ | --------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Home                     | Done   | Consider a gentle animated sky on LOW tier when the user enables motion. The football widget now loads on a cold start (it stayed on "Loading" until Home was resumed).                                                                                                                                   |
| Login                    | Done   | Large brand mark and wordmark, Living Sky. Optional: poster wall or city photo behind the sky when the provider is known.                                                                                                                                                                                 |
| Activation (QR)          | Done   | —                                                                                                                                                                                                                                                                                                         |
| Living setup             | Done   | Add "Profiles" when multi-profile lands.                                                                                                                                                                                                                                                                  |
| Player                   | Done   | Live chrome shows now/next and elapsed program time when guide data exists. The remaining player design work is a pause info card for the title, plot and end time.                                                                                                                                                                            |
| Live TV                  | Done   | Shares the library backdrop; the Arabic UI uses Latin digits everywhere (`DisplayScale.appLocale`, `ar-u-nu-latn`).                                                                                                                                                                                       |
| EPG / Archive            | Done   | Guide shares the library backdrop; Archive grammar fixed.                                                                                                                                                                                                                                                 |
| Movies / Series grids    | Done   | Titles without artwork get a branded gradient poster (`PosterPlaceholderDrawable`), not a clapperboard icon.                                                                                                                                                                                              |
| Movie / Series details   | Polish | Movie details keep the action group close to short plots and let long plots scroll. Series details still need a pass on the season and episode hierarchy.                                                                                                                                                                   |
| Search                   | Done   | Keyboard waits for OK on TV; recent searches as chips. Next: suggestions from popular/new content.                                                                                                                                                                                                        |
| Favorites                | Done   | Crash on open fixed; accent chips.                                                                                                                                                                                                                                                                        |
| Settings                 | Polish | Codex grouped Interface and Player into cards; rail previews panels on focus. Next: merge "current server" and "saved servers" (the active server is listed twice), larger type (≥15 sp body on TV), move rarely used options (buffer, hardware acceleration, external player) under an "Advanced" group. |
| Weather / match overlays | Polish | Weather details open on OK only; add a remote hint.                                                                                                                                                                                                                                                       |

## 4. Backlog by priority

P0 — correctness on real devices

1. Keep the full instrumentation suite green on the TV emulator (51 tests) after every change.
2. Re-measure Home navigation frames on the TCL TV after each visual change
   (`adb shell dumpsys gfxinfo com.mo.moplayer` around a D-pad sweep). Last: median 22 ms,
   p90 44 ms.
3. **CI: the Android TV API 36 jobs die in the Living Sky visual tests.** Since
   2026-12-06 the SwiftShader emulator in "Native App Quality" disappears about 10 s into
   `ClassicHomeVisualTest` (or `ClassicLoginVisualTest`); `main`'s unchanged code fails the
   same way, while the same jobs passed the night before. The uploaded
   `classic-logcat-36.txt` just stops: no app exception, ANR or low-memory kill. Pro passes
   on the same emulator and every real-GPU run passes (51/51), so the emulator's software
   renderer is crashing on a live sky scene that depends on the runner's real time and
   weather (night runs passed, morning runs fail). `-gpu swiftshader_indirect` did not
   help. Fix by making CI scenes deterministic, e.g. a test runner that pins weather and
   uses the STATIC sky when the GLES renderer is SwiftShader, then require these jobs again.

P1 — the user-visible plan

1. Settings simplification (see table). Use existing preference stores only.
2. Settings: move rarely used options under an "Advanced" group.
3. Player: pause info card.
4. Series details: refine the season and episode hierarchy.

P2 — platform

1. Continue the Compose for TV migration screen by screen (Settings and Search are the
   best next candidates). Keep XML playback and navigation until each replacement passes
   the D-pad tests in Arabic and English.
2. Arabic plural forms for counts (`plurals` resources).
3. Profiles and per-profile parental rules.

## 5. How to verify

Run from the repository root. The repository path contains Arabic characters, so always
compile Kotlin in-process:

```bash
node scripts/run-gradle.mjs classic testSideloadDebugUnitTest testPlayDebugUnitTest lintSideloadDebug lintPlayDebug -Pkotlin.compiler.execution.strategy=in-process
node scripts/run-gradle.mjs classic assembleSideloadDebug assembleSideloadDebugAndroidTest -Pkotlin.compiler.execution.strategy=in-process
```

Build release APKs in a separate Gradle invocation from debug tasks. The Gradle JVM is
pinned to `-Duser.language=en -Duser.country=US` in `apps/moplayer-android/gradle.properties`:
with the Arabic system locale Room generated `RoomOpenDelegate(٧, ...)` and release builds
failed. If a resource merge reports "no data file for changedFile", rerun only the failing
task with `--rerun` (for example `:app:mergePlayDebugResources --rerun`). Install with
`adb install -r` from `apps/moplayer-android/build-output/app/outputs/apk/...`
(`connectedAndroidTest` uninstalls the app and deletes screenshots). Debug package is
`com.mo.moplayer.debug`; its runner is
`com.mo.moplayer.debug.test/androidx.test.runner.AndroidJUnitRunner`.

Visual suites (pass `-e screenshots true`, pull `/sdcard/Android/data/com.mo.moplayer.debug/files/`):
`ClassicHomeVisualTest` (`-e weatherGallery true`), `ClassicLoginVisualTest`,
`ClassicLivingSetupTest` (`-e language en|ar`), `ClassicPlayerVisualTest` (push a
credential-free H.264 clip to `/data/local/tmp/classic-player-fixture.mp4`),
`ClassicSurfaceVisualTest` (every library and settings screen; `-e appearance NEON` captures
one look, `-e screens movies,live` limits the screens), `ClassicComposeAppearanceTest`
(Appearance preview of every look) and `ClassicHomeVisualTest -e themeGallery true` (Home
in every look).

Large-provider QA: `python3 scripts/qa/mock_xtream_server.py --port 18900` serves a
deterministic Xtream catalog (13,500 channels, 21,000 movies, 11,000 series, XMLTV, real
HLS/TS/MP4 media). `adb reverse tcp:18900 tcp:18900`, then sign in at
`http://127.0.0.1:18900` with `qa` / `qa`. Options: `--latency-ms`, `--bandwidth-kbps`,
`--formats m3u8` (HLS-only provider), `--hls-jump-every N` (late playlist refreshes).

Real TV: the TCL test set is reachable with `adb connect 192.168.3.80:5555`
(armeabi-v7a, 2 GB, Android 11). Before installing a release APK, compare
`apksigner verify --print-certs` of the installed and new APK; install only with
`adb install -r` so the user's sources and history survive. Never uninstall.
`ANDROID_SERIAL=192.168.3.80:5555 python3 scripts/qa/classic_tv_tour.py <out>` captures
every main screen with real data.

## 6. Working with several agents

Claude and Codex have both worked on this branch in the same checkout.

- One agent per area at a time. Before editing, run `git status` and read uncommitted
  diffs; never overwrite another agent's unsaved work. Save a backup ref first:
  `git update-ref refs/backup/<name> $(git stash create)`.
- Commit small, coherent steps with a message that explains why.
- Never run two Gradle builds against this checkout at once; concurrent builds corrupt
  packaging and KSP outputs.
- Do not publish (website release rows, Play Console, GitHub releases) without explicit
  approval. Bump `versionCode` for every build installed on a real TV.

## 7. Release runbook (used for 3.0.0)

Publish only when the owner asks. Each step is checked before the next one starts.

1. Branch `release/moplayer-classic-<version>` from `main`; bump `versionCode` and
   `versionName` in `apps/moplayer-android/app/build.gradle.kts`.
2. Build `assembleSideloadRelease -PincludeX86Abis=false` on its own. Check every APK with
   `aapt2 dump badging` (version, `minSdkVersion:'24'`, ARM ABIs only) and
   `apksigner verify --print-certs`: the certificate SHA-256 must be
   `97dad77680a62c4ead62634f59b4d4a44315dba6687bde9cb4576a6a527a593d`, the key of every
   public Classic release, or existing installs cannot update.
3. Upgrade test: on an emulator (both have arm64 translation), install the previous public
   APK from its GitHub release, import a playlist with live, `/movie/` and `/series/` entries
   (serve it with `python3 -m http.server` and `adb reverse`), then `adb install -r` the new
   universal APK. The app must open without a Room migration error and keep the library.
   Room is at version 9; add a `Migration` for every schema change.
4. Section 5 verification, the full instrumentation suite and the release tour on the TV
   emulator (`classic_tv_tour.py`), then `adb install -r` on the TCL TV and its tour.
5. `gh release create moplayer-android-<version>` with the three sideload APKs, the notes and
   a SHA256 block, `--latest=false` (the repository also hosts Pro releases). Download each
   asset again and compare SHA-256.
6. Add a migration like `20261206120000_moplayer_classic_300_release.sql` (release row,
   three asset rows, unpublish older Classic rows, `moplayer_public_config` in
   `app_settings` and `site_settings`, `app_products` SDK levels) and apply it to the hosted
   database. Update `currentAppReleases.moplayer` in `packages/shared/src/app-releases.ts`.
7. PR, full CI, squash merge. Then check production on `https://moalfarras.de` (the domain
   the app calls first; `moalfarras.space` is not this site):
   `/api/app/releases/latest?product=moplayer`, `/api/app/config?product=moplayer`,
   `/api/app/download/latest?product=moplayer` (redirects to the GitHub APK) and `/mp`.
8. Play: build `bundlePlayRelease` separately and follow `docs/google-play-readiness.md`; a
   local AAB is not a Play release.
