# Agent Guide: MoPlayer Classic Android

Start with `../../docs/MOPLAYER_CLASSIC_3_PLAN.md`: the 3.0 product plan, screen status,
prioritized backlog, real-TV verification steps and the rules for working alongside other
agents in this checkout.

This folder is the classic Android TV app. It is not an independent product. It is connected to the public website, admin control center, Supabase-backed release/config data, and the separate MoPlayer Pro app.

## Ecosystem Context

- Product slug: `moplayer`.
- Android package: `com.mo.moplayer`.
- Public website/API: `../web`, deployed at `https://moalfarras.de`.
- Admin control center: `../admin`, deployed at `https://admin.moalfarras.de`.
- MoPlayer Pro sibling app: `../moplayer-pro-android`, slug `moplayer2`, package `com.moalfarras.moplayerpro`.
- Shared product slug metadata: `../../packages/shared`.
- Database migrations: `../../supabase/migrations`.

## What This App Owns

- Classic Android TV experience using XML/View-based Android UI.
- Live TV and player stability for the classic app.
- Sideload/play build flavors and classic release packaging.
- Integration with `WEB_API_BASE_URL`, defaulting to `https://moalfarras.de`.

## Critical Product Rules

- Do not rename this app to MoPlayer Pro.
- Do not change the package name or slug unless the public site, admin, database rows, and download metadata are updated together.
- Do not mix Pro activation/source handling into Classic unless shared APIs explicitly support both product slugs.
- QR source delivery is a fresh-session handoff only. The app may fetch a website-delivered source shortly after QR activation, save it locally, acknowledge it, and then stop polling until a new QR code is created.
- Classic may support legacy activation rows; Pro must remain explicitly `moplayer2`.

## Where To Edit

- Player stability: `app/src/main/java/com/mo/moplayer/ui/player`.
- Live TV behavior: `app/src/main/java/com/mo/moplayer/ui/livetv`.
- Retry/backoff helpers: `app/src/main/java/com/mo/moplayer/util`.
- Modern player engines: `app/src/main/java/com/mo/moplayer/ui/player/engine`.
- Background playback / MediaSession: `app/src/main/java/com/mo/moplayer/service/PlaybackService.kt`.
- Android TV home integration (Watch Next / Recommendations): `app/src/main/java/com/mo/moplayer/util/TvRecommendationHelper.kt`.
- Build/release config: `app/build.gradle.kts`.
- Release output guidance: root `../../docs/PRODUCTION_GUIDE.md`.

## Modern Skills Required

For Android, Gradle, LibVLC, permissions, lifecycle, TV navigation, and playback behavior, verify current Android/VLC/Media docs before changing architecture. Use IPTV/OTT Android TV practices: stable focus, clear loading/error/retry states, lifecycle-safe playback, and no stale retry callbacks after channel switching.

## Verification

Run from repo root:

```powershell
npm run verify:android:classic
```

Build when release packaging changed:

```powershell
apps/moplayer-android/gradlew.bat assembleSideloadDebug
```

If player behavior changed, test startup, live stream error, `EndReached`, fast channel zapping, back/home/PIP/background lifecycle, and remote focus restoration.

## Do Not Do

- Do not commit `build-output`, `.gradle`, `.kotlin`, generated APKs, keystores, or `local.properties`.
- Do not remove lifecycle guards or retry-token checks without replacing them with safer behavior.
- Do not add provider keys directly to the app when the public web API can proxy server-side data.

## Playback regression gates

Classic verification includes Lint and fails on errors. Run
`ANDROID_SERIAL=<device> node scripts/run-gradle.mjs classic connectedSideloadDebugAndroidTest`
for actual player/framework checks; the fixtures are local and contain no source
credentials. Own and release every initialized engine, fence load callbacks, and
announce a surface change before fallback preparation. Native VLC must signal
READY when Playing and never attach an already attached video layout twice.
Separate system Play/Pause from toggle actions. Pause visible video in onStop,
preserve explicit pause, and test both default VLC and the Media3 path.

Keep `-Duser.language=en -Duser.country=US` in `gradle.properties`; generated Room and
Hilt sources otherwise use the machine locale (Arabic digits break compilation).

`build-output` may contain stale reports copied from another workstation; verify
report timestamps and the new command result. Never claim zero issues merely
because abortOnError=false returned success. Primary evidence and narrow Lint
exceptions: `../../docs/_audit/CLASSIC_PLAYER_AUDIT_2026-11-07.md`.

Keep TV and Liquid motion constants aligned. Semantic font families have Arabic
alternatives; do not overwrite localized faces with Typeface.DEFAULT. Fixed digital
clock cells use Locale.ROOT digits. OFF/reduced/hidden/detached weather must not
restart a frame callback, and constrained TVs keep the lightweight path. Live
metadata is a real program title, not a duplicate Live badge; fence delayed guide
results by content/load owner. Visual tests wait for deferred Home chrome before
checking bounds and D-pad reachability.

The Overview lens shows latest movies, latest series and VOD resume. For You and Live & Saved use their own repository-backed rows. Keep spotlight artwork outside the scrolling shelves and route selection through the existing content handler.
All three populated shelves must fit together above the dock at each interface
size, in Arabic and English. Home uses its own compact holder/view type; never
share that holder with portrait library grids. Progress-only changes must update
the real Room-to-UI path without reloading covers, fading rows or stealing focus.
Keep the full-screen preview hidden while browsing shelves. The clock horizon owns weather and stays behind the navigation controls. Settings
horizontal controls must keep their neighbors in RTL and return to the category
rail only at the physical edge; hidden options cannot be focus targets.


Native font-family XML must include platform and compat attributes; verify both
Resources.getFont and ResourcesCompat, including Arabic/night/fullscreen themes.
Movie details must keep all visible actions fully on screen with long content;
scroll text above pinned actions. Library Rows uses a horizontal holder, not a
one-column portrait grid. Keep its pool types separate from Home/grid holders.
Poster metadata/position changes must not clear or reload an unchanged cover.
System MediaSession callbacks and notification PendingIntents retain the owner
that created them; old state publications cannot adopt a newer generation.
On owned fresh QA phone emulators, acknowledge immersive-mode confirmation before
injecting keys. Never add INJECT_EVENTS to the app or remove focus assertions.

## Play / sideload boundaries

Run unit tests and Lint for both flavors with the root verification command.
Use explicit `bundlePlayRelease` for Google Play, in a separate invocation from
split APK tasks. Play must never run an external APK installer, request unknown
sources, or register its installer components. Store update UI opens Google Play;
keep remote configuration/activation operational. Never change product identity,
rotate the existing signing key, assume Console version codes, or claim a local
bundle is a published app. See `../../docs/google-play-readiness.md`.

Target36 Back events go through BaseThemedActivity.handleBackNavigation and the
OnBackPressedDispatcher. Overlays close before controls/navigation/exit. Do not
reintroduce raw KEYCODE_BACK Activity handlers or suppress GestureBackNavigation.
Keep actual row heights adaptive to measured Home viewport and localized titles;
late Settings content must keep the focused action inside its scroll viewport.

## Living home presentation

The home clock and weather widgets share the top of `activity_home.xml`; the
Living Sky (`livingSky`) paints the whole Home behind them. Keep content
navigation independent of weather data availability. Measure rails against the RecyclerView viewport after system
insets and locale scaling. When a short library leaves room, display portrait
art and a caption. Retain the compact presentation for dense shelves. The
focused poster must stay reachable after resizing, including in RTL.

Run `ClassicHomeVisualTest` on a landscape phone and TV for changes to layout
or focus. Its optional `recordRain=true` instrumentation argument displays a
repeatable ten-second rain scene on the real home view using test-only weather
input. Use real device weather separately to verify the service. When checking
a signed installation, confirm the resumed package and inspect the captured
video stream before treating a successful launch or screenrecord exit as proof.

## Appearance across screens

`ThemeManager.currentAccentColor` carries the user's saved accent across activities.
Controls that use the shared rectangular surface can opt into live color updates
with `android:tag="living_control"`. Keep focus, pressed and selected states
distinct and use neutral text and surface colors on top of photos.

Observe `BackgroundManager.wallpaperSelection` for custom and city artwork.
The revision is part of the selection so replacing a photo at the same path
reloads it in an already-open screen. Keep the last valid photo when decoding
a replacement fails. Run `ClassicAppearanceTest` on a clean emulator profile
before shipping theme, wallpaper or weather setting changes.

## Living Sky (3.0)

`ui/living/sky` is the single weather and time-of-day renderer for Home and
the setup preview:

- `SkyModel.kt` is pure Kotlin: sun height from provider sunrise/sunset,
  moon phase and moon arc (a waning crescent is not up in the evening),
  palette and weather recipe. `LivingSkyModelTest` covers it; keep new
  visual rules testable there.
- `SkySprites` bakes luminance sprites once; `SkyRenderer` keeps particles in
  fixed pools. Do not allocate shaders, paths or objects per frame.
- `LivingSky` reads its frame tick only in the draw phase. `SkyQuality.STATIC`
  never schedules frames; `LivingSkyView.setHostRunning(false)` on pause.
- `HomeChromeController.applyLivingSky` owns the decision: Pure hides the
  sky, motion only runs in Living and Glass, reduced motion is STATIC, a city
  or custom photo keeps only the weather layer. Without a reading the sky
  shows the real time of day and never invents precipitation.
- The horizon is the bottom of `topBar`. A brightness-aware scrim keeps the
  clock and widget text legible on snow, fog and noon skies.
- Lightning stays at least 6 s apart with gentle amplitude and honours the
  saved "disable lightning" choice.
- The legacy `FullScreenWeatherOverlay` remains for Login only. Do not
  re-enable it on Home.

Run `ClassicHomeVisualTest` with `weatherGallery=true screenshots=true` and
inspect every scene (day, dawn, golden, dusk, night, rain, storm, snow, fog,
and the night variants) after changing the sky.

## Player chrome and entry screen

The player dock floats on `bg_player_bottom_gradient` without a boxed panel;
keep `clipChildren=false` on the dock rows so the focused Play ring is never
cut. The error card owns the screen: `showControls` keeps the bottom dock and
scrim hidden while `errorOverlay` is visible. Dialog actions use
`FocusStyleHelper.createPrimaryPill` for the primary action and
`createLivingControl` for the rest. Media3 track names come from
`ExoPlayerEngine.trackLabel` ("English · 5.1"); never show raw codes such as
`und`. Movies and episodes show "Ends at" adjusted for playback speed.

Login paints `loginSky` (Living Sky, horizon at 62%) and keeps the legacy
`weatherOverlay` hidden. A city photo backdrop keeps only the weather layer.
Login choice rows wrap their content with a minimum height so Arabic subtitles
are never clipped; chevrons auto-mirror in RTL.

`ClassicPlayerVisualTest` needs a local clip at
`/data/local/tmp/classic-player-fixture.mp4` (any credential-free H.264 file)
and captures movie, audio sheet, live and error states.
`ClassicLoginVisualTest` captures the entry screen in English and Arabic.

## Buttons and the theme tint

The app theme is MaterialComponents, so every XML `<Button>` becomes a
MaterialButton that paints `backgroundTint` (#0087A8) over its background.
Any Button with a custom `android:background` must also declare
`app:backgroundTint="@null"`. Tag it `living_control` (secondary) or
`accent_button` (primary) so `BaseThemedActivity` repaints it from the saved
accent and appearance, unless Kotlin styles that view itself. Filter chips
stay pills through `FocusStyleHelper.createChipBackground`.

## Compose migration

Compose screens use `ui/living/LivingDesign.kt` (`LivingTheme`, `LivingPanel`,
`LivingOption`, `LivingButton`, `LivingSwitch`). Focus scales and lights a
choice; selection keeps an accent wash, so the two never look alike.

Theme packs (`ThemePack` in `ui/setup/SetupDraft.kt`) are shortcuts that set
mode, accent and backdrop together; they must only combine existing settings.

First source setup opens `ui/setup/LivingSetupActivity`, a nine-step wizard
(language, look, sky, clock, library, player, motion, parental, ready) with
a live Living Sky and Home preview. Every step writes the stores Settings
uses. Language applies immediately through recreate, so the draft lives in
`LivingSetupViewModel`. Sky previews are never saved. Settings > Interface >
"Personalize MoPlayer" reopens it with `firstSetup = false`.
`ClassicLivingSetupTest` walks it with the D-pad (`language=en|ar`).

The appearance screen remains the quick editor from the Interface panel.
Focus previews a mode. Selecting stages it, and Apply saves it. Back and Skip
discard staged changes. Persist mode IDs by name and keep Living as the
default for existing installs.

Use `ClassicAppearance` and `ThemeManager.appearance` for both Compose and Views.
A rendering mode must leave saved provider, parental and player preferences
intact. XML playback and navigation remain active while their Compose
replacements are evaluated. Qualify new destinations on a TV emulator using
the D-pad in both Arabic and English before moving their entry points.
