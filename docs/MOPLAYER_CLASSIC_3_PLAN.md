# MoPlayer Classic 3.0 — development plan and handoff

Owner app: `apps/moplayer-android` (slug `moplayer`, package `com.mo.moplayer`).
MoPlayer Pro (`apps/moplayer-pro-android`, slug `moplayer2`) is a separate product and is
out of scope here. Read `apps/moplayer-android/AGENTS.md` before editing; it holds the
binding engineering rules. This file is the product plan: where 3.0 stands, what is next,
and how to verify it.

Last updated: 2026-12-06. **Classic 3.0.0 / code 34 is the public sideload release**: GitHub
release `moplayer-android-3.0.0`, Supabase rows `moplayer-3.0.0` (migration
`supabase/migrations/20261206120000_moplayer_classic_300_release.sql`), website fallback in
`packages/shared/src/app-releases.ts`. It was not uploaded to Google Play. Old branches are
kept as `archive/*` tags; start new work from `main` and bump `versionCode` past 34.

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
| Player                   | Done   | Live chrome should show now/next EPG with a progress bar when guide data exists; add a pause info card (title, plot, ends at).                                                                                                                                                                            |
| Live TV                  | Done   | Shares the library backdrop; the Arabic UI uses Latin digits everywhere (`DisplayScale.appLocale`, `ar-u-nu-latn`).                                                                                                                                                                                       |
| EPG / Archive            | Done   | Guide shares the library backdrop; Archive grammar fixed.                                                                                                                                                                                                                                                 |
| Movies / Series grids    | Done   | Titles without artwork get a branded gradient poster (`PosterPlaceholderDrawable`), not a clapperboard icon.                                                                                                                                                                                              |
| Movie / Series details   | Polish | Long plots fill the panel; cap plot lines and add "More".                                                                                                                                                                                                                                                 |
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

P1 — the user-visible plan

1. Settings simplification (see table). Use existing preference stores only.
2. Settings: move rarely used options under an "Advanced" group.
3. Player: live now/next and pause info card.
4. Details: plot length control and branded poster placeholders.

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
failed. If a resource merge reports "no data file for changedFile", rebuild with
`--rerun-tasks`. Install with
`adb install -r` from `apps/moplayer-android/build-output/app/outputs/apk/...`
(`connectedAndroidTest` uninstalls the app and deletes screenshots). Debug package is
`com.mo.moplayer.debug`; its runner is
`com.mo.moplayer.debug.test/androidx.test.runner.AndroidJUnitRunner`.

Visual suites (pass `-e screenshots true`, pull `/sdcard/Android/data/com.mo.moplayer.debug/files/`):
`ClassicHomeVisualTest` (`-e weatherGallery true`), `ClassicLoginVisualTest`,
`ClassicLivingSetupTest` (`-e language en|ar`), `ClassicPlayerVisualTest` (push a
credential-free H.264 clip to `/data/local/tmp/classic-player-fixture.mp4`),
`ClassicSurfaceVisualTest` (every library and settings screen).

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

## 7. Release checklist (when approved)

1. Bump version in `apps/moplayer-android/app/build.gradle.kts`.
2. Full verification (section 5) plus the TV tour.
3. Build signed sideload APKs (`assembleSideloadRelease`) and, separately, the Play bundle.
4. Update shared release metadata in `packages/shared` and follow `docs/PRODUCTION_GUIDE.md`.
