# MoPlayer Classic playback audit — 2026-11-07

Scope: the blue Classic app, `apps/moplayer-android`, package `com.mo.moplayer`,
product slug `moplayer`. Pro identity, sources and signing configuration are retained.
Baseline main was `0d5dd368`; work branch `codex/classic-deep-audit-20261106`.
The original workstation stash was preserved. No tracked assets were deleted.
Fetched origin before editing/release preparation. The separate 2.5.1 branch has
three distinct commit identities because main merged it as `fbe7af96` (#43), but
its Classic source tree is byte-identical to main. No old branch was merged again
or deleted. The original worktree/stash were retained.

## Priorities and repairs

| Priority | Proven finding | Repair / evidence |
| --- | --- | --- |
| P0 | Exo remains allocated after VLC fallback; comparison/release code creates unused engines | Release every initialized delegate once; never initialize a delegate to compare/release it |
| P0 | Changing engine can leave the old engine playing | Stop and detach the outgoing owner before selecting the new engine |
| P0 | Fallback seeks to the initial position rather than current VOD progress | Read position before stopping; live fallback starts at live edge |
| P0 | Late callbacks can restart a stopped or superseded load | Bind callbacks to source/load generation; detach on stop/release; fence queued VLC events |
| P0 | Repeated VLC view attachment throws `Can't set view when already attached` | Make attachment idempotent and detach the old surface before changing views |
| P0 | Native VLC plays but never signals READY to the owner | Emit READY/buffering-complete on Playing; actual PCM test failed before repair |
| P0 | A second singleTask player intent leaves the previous content open | Update intent and recreate the owned session through its normal cleanup path; actual framework test failed before repair |
| P1 | VOD pauses even while visible and does not resume after returning | Pause in onStop, remember playback intention; preserve explicit pause |
| P1 | PiP exit leaves child control bars hidden; Exo cannot auto-enter PiP | Restore both bars and query active playback across both engines |
| P1 | Subtitle Off does not disable text; flat track menu index selects the wrong group | Disable text type explicitly; map menu index to group and in-group track |
| P1 | System Play and Pause both toggle playback | Add distinct private commands and explicit play intention; qualification in progress |
| P1 | Lint succeeds with errors; Android-device CI covers Pro only | Fail on Lint errors, include Classic Lint in verification, add Classic API 29/36 device jobs |
| P1 | TV initialization re-enables backgrounds after the viewer disabled motion | Honor viewer/system/reduced-motion settings and low-device policy on every initialization |
| P1 | Player repeats Live and can publish previous-channel guide metadata after a zap | One Live badge, real program titles only, generation-scoped guide results |
| P1 | Horizontal focus links stay LTR in Arabic | Map physical left/right to the actual RTL arrangement, including dock wrap |
| P1 | TV dock labels fall to 8sp; Arabic uses system fallback; focus corners use raw pixels | Larger shared type, licensed Cairo locale aliases, density-aware focus geometry |

The six manager regression checks all failed before the behavioral repair and
passed afterwards. Existing positive event-delivery coverage remains; new checks
also cover live-edge fallback and notifying the surface before native preparation.
Native callbacks use snapshots so switching/unregistering during error delivery
cannot invalidate the callback iterator. VLC native release joins run off the UI
thread after listeners/views are detached on it.

## Framework and visual qualification

An initial API 36 TV emulator run of three actual player checks failed on VOD
resume, visible-paused playback and subtitle Off. They passed after repair.
The singleTask framework check independently failed with the previous title still
visible; the implementation now recreates the session with the new intent.
The real VLC PCM test reached Playing but failed its READY-event assertion; the
native state relay was corrected rather than suppressing that assertion.

The expanded local group subsequently passed 22 connected tests on API 36 TV,
including real Media3/VLC PCM playback, native fallback errors, repeated view
attachment, track groups, PiP control restoration, framework lifecycle, private
media commands, merged TV manifest and the existing adapter stress cases.
Classic had 77 passing unit checks at that checkpoint; Pro's 405 checks passed.

The old adapter test fixture inflated AppCompat views with a raw application
context and used layout parameters as MeasureSpecs. It now uses the real product
theme and explicit screen MeasureSpecs. Its concurrent case also joined jobs on
the same main thread it blocked: that test deadlocked. The test thread now waits
while both producers dispatch actual adapter updates to the main thread, with a
bounded timeout and an item-count assertion. Stress iterations were retained.
The old instrumentation package assertion now uses the real flavor/debug id.

Physical Android 11 ARMv7 TV qualification was subsequently authorized. The first
connection attempt failed offline and no tests ran. After reconnect/wake, 21/22
checks passed. Native pause can complete asynchronously; tests now wait for the
same paused state and retain the explicit-pause assertion. A later repeat exposed
system transport control handling, which is now being qualified with distinct
Play/Pause commands. No failed run is counted as a passing qualification.

The physical TV identified a second detail: Android's controller sends its own
Pause while the Activity is leaving, before onStop. That automatic transition must
not overwrite the viewer's resume intention. The bridge now distinguishes that
system command from explicit remote/notification pause, checks lifecycle state,
and fences commands from previous lifecycle owners. The focused three-test TV
rerun passed for Media3 resume, default VLC resume, and idempotent Play/Pause.
An explicit pause while stopped also has a separate regression assertion.

## Classic visual polish

The existing XML/View architecture, blue identity, alternate themes and bottom
dock were retained. Dock labels now use 11sp across resource buckets, with a
continuous navy surface and a distinct selected state. Posters use quieter 16dp
corners, larger two-line titles, more title spacing, and focus rings measured in
the current display density. Focus lift/scale was reduced to avoid collisions
with neighboring cards. Settings rows retain room for two-line Arabic labels.
Home gains safe top spacing and TV horizontal margins.

Arabic uses Cairo static 500/600/700 assets already licensed in the sibling app;
the OFL and attribution are bundled in Classic. Locale font aliases preserve the
English DM Sans/Outfit family. No new runtime dependency was added. Background
motion respects both user and system restrictions and stays off on weak devices.

`ClassicHomeVisualTest` imports a generated local M3U catalog and original QA
posters, visits all three interface sizes in Arabic and English, checks visible
action bounds, and reaches Settings using physical D-pad presses across the dock.
The fixture restores the previous active source and display preferences and
removes its source/art by default. An explicit debug-only keepFixtures argument
supports temporary screenshot comparisons; these fixtures never enter Git or
the production database. The expanded API 36 TV group passed all 26 tests at the
visual-polish checkpoint; final locale-alias packaging and physical repeat remain
part of the release qualification below.

Physical UI profiling then exposed a sustained weather-render loop: the debug
fixture recorded 4,997 janky frames out of 5,006, median 65 ms. The initial TV UI
run could not reach idle and was stopped; it is not a passing run. Weather now
removes its frame callback on pause and refuses to restart while OFF, reduced,
hidden, detached or on a low-tier device. 32-bit TVs with at most 2.25 GiB use the
lightweight path even when the OS does not declare isLowRamDevice. That threshold
is a conservative product policy based on the measured Android 11 ARMv7 TV;
capable 64-bit devices retain their existing tiers. A real attached-view regression
asserts that OFF/reduced/hidden/detached weather cannot restart its loop.
The subsequent 27-test group passed on both the physical TV and API 36 emulator.
Unit tier/policy coverage was expanded; final resource-family qualification follows.

Poster rows now reserve 112dp below content for the 66dp dock, 24dp bottom margin
and focus clearance. This corrects the previous 64–92dp resource buckets, which
could place the last row's title beneath the enlarged dock.

A generated H.264/AAC 1280x720 moving test-pattern clip visibly rendered on the
emulator with the default VLC path. The first manual attempt used an ADB-created
external directory with the wrong ownership and failed permission checks. Moving
the fixture into the debug app's private cache fixed the test setup; no new app
storage permission was added. Capture while playing: local
`/tmp/classic-emulator-video-frame.png`. Local captures/dumps are excluded from Git.

## Lint correctness

The June report already present in build-output contained Windows paths and was
not treated as current evidence. A new run found 27 errors and 1,229 warnings
while abortOnError=false still returned success. The repaired current report has
zero errors; the large existing warning backlog remains separately recorded.

API 27/29 theme attributes now live in qualified resources, with day/night base
styles preserving existing colors. AppCompat tint and RTL title alignment were
corrected. The in-app receiver uses ContextCompat's non-exported registration.
The manager opts into its existing Media3 API explicitly.

Two narrow false-positive exceptions remain documented rather than hiding real
errors: flavor/debug manifests inherit TV declarations from main (verified by a
real PackageManager test), and tvprovider 1.1.0's inherited setters used by the
public WatchNextProgram.Builder example carry restrictive annotations. Only that
publishing method is suppressed; the documented builder API remains unchanged.

## Research and assumptions

Existing dependencies were retained: Media3 1.10.1, LibVLC 3.5.1. The installed
LibVLC artifact was inspected for IVLCVout.areViewsAttached and its native pause
binding imports libvlc_media_player_set_pause. Native pause is asynchronous.

- Lifecycle of visible video: https://developer.android.com/develop/adaptive-apps/guides/support-multi-window-mode
- Track disabling/overrides: https://developer.android.com/media/media3/exoplayer/track-selection
- Separate media transport callbacks: https://developer.android.com/media/legacy/audio/mediasession
- Public TV builder example: https://developer.android.com/training/tv/discovery/watch-next-add-programs
- Private receivers: https://developer.android.com/reference/android/content/Context#RECEIVER_NOT_EXPORTED
- TV typography: https://developer.android.com/design/ui/tv/guides/styles/typography
- TV card hierarchy: https://developer.android.com/design/ui/tv/guides/components/cards
- TV safe areas: https://developer.android.com/design/ui/tv/guides/styles/layouts

## Internal 2.5.2 source gates (superseded by 2.5.3 below)

`npm run verify:android` passed for Classic and Pro. Classic has 80 passing unit
tests and zero Lint errors (1,227 existing warnings remain); Pro's 405 unit tests
and Lint are unchanged and pass. After the complete 27-test run on each device,
the final font, clock and focus resources were requalified with Home/overlay
instrumentation on each device (2/2 each). Clock digits now use Locale.ROOT to
avoid clipped Arabic fallback glyphs in fixed digital cells. The original Latin
wordmark stays consistent, and dock selection preserves the localized font.
TV and Liquid motion tokens share one scale/elevation source.

The original 2.5.1 APK and pre-release Classic release/config rows were backed up
privately under the local state directory. Existing GitHub release assets remain
available. Candidate publication and the remaining final checks are recorded next.

## Remaining boundaries

- This is not certification of every provider, stream codec, HDR/4K mode, low-RAM
  device or long-running session. Local PCM and a generated H.264/AAC clip are
  credentials-free regression media, not a real provider qualification matrix.
- Existing Lint warnings still need scoped cleanup; they are not hidden as a
  baseline and are not represented as fixed.
- Source import, QR handoff, large-library search and long-term series-detail
  freshness were inspected but not fully exercised with a real provider here.
- Internal 2.5.2/code 27 was installed in place on the physical TV but was not
  published. It is superseded by the 2.5.3 candidate described below.

Final qualification/release evidence is appended below after completion.

The complete suite subsequently passed **28/28 on each device**, including the
single-badge/no-guide case. CHANNEL and LIVE receive the correct label; the
redundant subtitle and empty guide metadata stay hidden. Guide results are
captured for one content id and committed only if the request still owns it.
Cold visual tests now wait for the deliberately deferred clock to populate before
asserting digit shape; they retain the ASCII/visibility/focus assertions.

Final UI rendering passed six language/size combinations at each of 1280x720,
1920x1080 and virtual 3840x2160, plus the same six combinations on the physical
1080p TV. The emulator's original resolution was restored. Software graphics
startup was unstable on this host; the existing host-GPU/Vulkan-disabled profile
booted and ran the actual tests. No crashed emulator run is represented as passing.

On a warm physical Home with the generated catalog and no player running, a
10.08-second idle sample rendered 10 frames and consumed 32 CPU ticks (about
3.17% of one core at the device's 100 Hz accounting rate). This documents removal
of the continuous overlay loop; it is not a universal frame-rate guarantee.
The signed player also rendered the generated H.264/AAC video and continuous HLS
on the physical TV. Duplicate Pause froze identical frames; duplicate Play advanced
the test pattern. Empty QA content ids prevent test Watch Next/history entries.

## 2.5.3 compact Home and owner-reported flicker follow-up

After activating a real source, the owner reported flashing/jitter and hangs in
**Classic**, and explicitly requested only latest movies, latest series and
continue watching on one compact screen. The physical TV was briefly reachable:
the signed app opened its real catalog without replacing or reading its source
credentials. A ten-second idle sample contained ten frames; the connection failed
before a navigation sample could finish. This is not a reproduction or resolution
of the owner's navigation-jitter report.

The new candidate is **2.5.3 / code 28**, retaining the existing signing identity,
package and Room schema 6. No user source, watch history or stored theme is deleted.

| Priority | Implemented change | Qualification |
| --- | --- | --- |
| P0 | Hide Home's focus-driven full-screen poster fades and weather/lightning layer; do not initialize hidden weather/football widgets | Actual D-pad test keeps both preview containers GONE while moving through all three shelves |
| P1 | Only latest movies, latest series and VOD resume, at most 12 cards per shelf | All three populated shelves fully visible above the dock across 18 emulator language/size/resolution cases |
| P1 | Home-specific 72dp horizontal cards with full 2:3 thumbnails and two-line titles | Unique recycled-pool view type; portrait movie/series grids retain their existing layout |
| P1 | Stop row fades/full adapter refreshes and same-cover reloads on progress changes | Actual holder test retains the image on progress-only binding; real Room-to-UI change reaches 50% without stealing dock focus |
| P1 | VOD resume begins after five seconds instead of waiting for 5% of a long movie; exclude live/completed items and collapse episodes by series | Three real SQLite/Room tests, including no revival of an older episode when the latest one is completed |
| P1 | Skip redundant catalog-count/dashboard rebuilds on same-source metadata updates; fence late source snapshots | Source observers remain active for movie/series/history changes; structural row equality avoids repeat publication |
| P1 | Clock updates on minute boundaries without a blinking colon | Visible ASCII HH:mm checked in every layout case |
| P1 | Protect Home rail edges and vertical transitions | D-pad reaches each shelf and dock without an edge jumping to another section |
| P1 | Settings physical arrows respect RTL and horizontal color neighbors; hidden options are excluded from links/restoration | New actual settings regression failed before repair (left returned to the rail), then passed in both languages; a second failed run exposed RTL's wrong first color and was repaired |
| P1 | Raise the shared portrait-card focus outline above the elevated card; keep full-width category focus inside its rail and leave 8dp vertical space for the first grid row's focus scale | Actual category regression failed before repair with only 371/381 pixels visible, then passed in both languages at all three interface sizes; Movies and Series share this category holder/layout. The expanded library check also measures the scaled poster outline at the grid edge |

Home retains the blue identity, saved backgrounds, Arabic/English font families,
bottom dock and real remote-config maintenance messages. Home's old background-preview choice remains hidden because it no longer controls
this screen. The follow-up below restores Library layout because Movies and Series
consume that preference; saved values and underlying resources are retained. Favorites and Live TV
remain accessible from the dock, without adding those shelves back to Home.

### Current qualification and release gate

- `connectedSideloadDebugAndroidTest`: **33/33 passed**, zero skipped, on the
  actual API 36 Android TV emulator. This includes Media3/VLC, lifecycle/transport,
  Home/Room updates, overlays, adapter stress, library bounds and settings navigation.
- Home visual matrix: **18/18** cases passed (720p, 1080p and virtual 4K × Arabic/
  English × compact/standard/large). At each resolution, the settings remote test
  also passed in both languages. Screenshots use generated local artwork and a
  synthetic catalog, not the owner's catalog. The emulator resolution was reset.
- The required root Android gate passed with **80 Classic + 405 Pro unit tests**
  and zero Classic Lint errors. The final root gate passed after the category/grid
  corrections; **1,223 warnings remain**. They are not suppressed or claimed fixed.
- The physical TV is currently unreachable. Wake-on-LAN to its verified identity,
  targeted IPv4/IPv6 Cast and ADB/remote checks, and a fresh mDNS query did not
  restore control. A cached discovery entry is not evidence that it is awake.
  Its original screen timeout/screensaver settings were restored before the
  disconnect. The real source and in-place installed 2.5.2 were preserved.
- **Do not promote this candidate to stable or update production release rows
  until the exact signed 2.5.3 asset is installed in place and the owner's real
  source/navigation issue is checked on the physical TV.** Earlier 2.5.2 hardware
  results do not qualify 2.5.3. Public Classic remains 2.5.1/code 26; Pro 2.7.5/code
  75 is unaffected. No deployment, successful in-app OTA, 24-hour soak or hardware
  HDR/4K compatibility is claimed for this candidate.

Additional primary references checked for this pass:

- Physical keyboard/focus targets and editable-text arrows:
  https://developer.android.com/develop/ui/views/touch-and-input/keyboard-input/navigation
- TV directional navigation:
  https://developer.android.com/training/tv/get-started/navigation
- Existing Cast control capability was checked against its primary project;
  no Cast command is claimed to have reached an unreachable TV:
  https://github.com/home-assistant-libs/pychromecast

### Earlier compact-Home artifacts (superseded, unpublished)

The earlier compact-Home `assembleSideloadRelease -PincludeX86Abis=false --max-workers=2` passed.
`apksigner` verifies the existing certificate SHA-256
`97dad77680a62c4ead62634f59b4d4a44315dba6687bde9cb4576a6a527a593d`.
Every asset reports package `com.mo.moplayer`, version 2.5.3/code 28. Native library
ABIs are checked against the exact filename below; universal contains ARM only.
The final expanded library test passed separately after the 33-test complete run,
covering the small added first-row focus clearance in both languages/all sizes.

| Candidate file | Bytes | SHA-256 |
| --- | ---: | --- |
| app-sideload-universal-release.apk | 53527134 | 68fba03fb6beb0933bf99371d34fbfcdb95dbe8581a87a7c8cfda17f2b01ebaf |
| app-sideload-arm64-v8a-release.apk | 34373717 | cc6f087e3eecd5be991db6ca698eae2e782ab180d74cef4809315e5845925f85 |
| app-sideload-armeabi-v7a-release.apk | 34052107 | 742e504c9108ca94603410950b4bf2d6464d672a59cf4fa6c34df05fd9b92b13 |

These hashes qualify commit `6f97ee62` only and are obsolete for the premium UI
follow-up below. Rebuild, re-stage and re-hash before release. No stable release or production
metadata was changed. The exact signed ARM artifacts still require the physical
TV gate above; emulator debug-suite results are not signed-APK hardware evidence.


## Premium layout and image stability follow-up

This extends the same 2.5.3/code 28 candidate; no dependency, package, provider
storage or database schema change. The blue identity, alternate accents and
bottom dock remain. The existing XML/View architecture is retained.

### Proven failures and implementation

- Native `Resources.getFont()` failed on the bundled font-family XML, while
  AppCompat could load it. Families now include both platform and compat font
  attributes. Semantic Arabic/English families reach day/night, dialog, Neon and
  fullscreen themes, including unstyled native text. Three actual typography
  checks cover loading, theme resolution and primary-button contrast across all
  six unique theme palettes and rest/focus/pressed states. A dark foreground that
  measured only 4.287 contrast was replaced by state-specific black/white text.
- Movie detail failed with a long title/description: only 73/104 pixels of Play
  were visible on TV. Description/cast/director now scroll above pinned actions;
  the existing ConstraintLayout Flow wraps Play/Resume/Favorite/Trailer and
  resolves RTL. All four actions are seeded and measured by the surface test.
- Movie, series and favorite holders cleared the same poster on every metadata
  bind and rejected a valid image when the item moved to a new adapter position.
  The real-holder regression failed before repair and passed afterward. One view
  owner now keeps same-id/same-URL covers, reloads only for a different source or
  measured size, sizes static decoded covers to the actual card, caps low-tier
  allocations, and clears the request and pending remote action on recycle.
- Library Rows previously reused a portrait card in a one-column grid. It now
  uses a compact horizontal holder with a 72dp thumbnail, two-line title and no
  whole-row scale. Movie and Series row holders have distinct pool types.
  Library layout is available again in Settings; it does not change Home.
- Series TV seasons showed a hardcoded ten episodes for unselected seasons.
  Counts now use cached episode data; the fixture verifies a four-episode season.
- Quieter navy panels, unified card bodies, smaller single focus halos and lower
  button gloss reduce visual noise. Arabic search chips keep their text padding.
  Deferred Home focus cannot take focus back after the viewer has navigated.
  Settings links follow logical XML order, including RTL color-strip edges.
- A phone full-suite run exposed a released native VLC probe, then the host
  emulator crashed with gfxstream null-context errors (exit 139). This run was
  not counted as passing. A separate real system-controller regression proved
  that an old controller could pause a newer playback owner. The service now
  renews/fences MediaSession callbacks by owner, gives notification intents their
  original owner, and refuses delayed older state publications. The first repair
  also blocked the current controller because of an implicit receiver reference;
  the assertion caught it and the service reference was explicitly qualified.
  The corrected independent controller/old-notification/stale-state regression
  passed on TV API 36 in 2.358 seconds; the current controller remained usable.

### UI evidence at this checkpoint

The actual API 36 TV emulator passed eight visual/remote/font/cover tests in
68.64 seconds: Home six language/size combinations; category and first-card
focus bounds; Settings arrows; all six settings panels, Movies, Series,
Favorites, Search, EPG, movie/series details and both horizontal library layouts
at LARGE in Arabic/English (30 surface cases); three typography checks; and the
same-cover regression. Screenshots are outside Git and contain generated local
art/catalog only. These are UI results, not a signed ARM hardware qualification.
Phone API 36 previously passed six selected tests before Rows was added, including
26 surface cases, all Home sizes/languages, settings and typography. Its later
full run was incomplete and has the VLC failure described above; it is not a pass.

Primary references checked for this phase:

- TV card variants and poster proportions:
  https://developer.android.com/design/ui/tv/guides/components/cards
- Legible brand typography on TV:
  https://developer.android.com/design/ui/tv/guides/styles/typography
- Platform and compat font resources:
  https://developer.android.com/develop/ui/views/text-and-emoji/fonts-in-xml
- Existing Flow behavior (no new layout dependency):
  https://developer.android.com/reference/androidx/constraintlayout/helper/widget/Flow
- Glide view target ownership, clearing and measured sizing:
  https://bumptech.github.io/glide/doc/targets.html
- MediaSession lifecycle:
  https://developer.android.com/reference/android/support/v4/media/session/MediaSessionCompat

### CI input setup

The earlier Classic API 29 CI run failed two UI tests with INJECT_EVENTS while
Android's first immersive-mode confirmation owned the input window. That window
was independently observed on the local phone emulator. CI now acknowledges this
OS tutorial through the secure QA setting before tests, matching the AOSP CTS
DisableImmersiveModeConfirmationRule. It adds no application permission and
retains the remote reachability assertions. This is emulator setup only.

https://android.googlesource.com/platform/cts.git/+/0c55e5e18e604b0b890dc73e2d63a0cd6f2b1159%5E%21/


### Final source verification for the premium pass

- Required `npm run verify:android` passed on the corrected service source:
  **80/80 Classic + 405/405 Pro unit checks**, no failures/skips, and Lint.
  Classic has **0 errors and 1,270 warnings**. The warning count increased from
  the earlier 1,223 checkpoint; this pass does not claim to clear that backlog.
- The entire actual TV API 36 instrumentation suite passed **39/39**, zero
  skipped, in **83.151 seconds**, including both native engines, framework
  lifecycle/transport, 30 surface cases, fonts, cover stability and the new real
  stale-controller/notification/state regression. The intermediate incomplete
  phone/TV runs and failed first ownership repair above remain documented.
- The physical source/TV gate remains pending. Emulator UI/playback success is
  not proof of the owner's exact provider, physical HDR/4K decoding, an in-place
  signed ARM installation, long-duration playback or a completed production OTA.


The corrected source subsequently passed **39/39 on the actual Phone API 36
emulator** in **90.752 seconds**, zero skipped. This complete run includes the
legacy VLC lifecycle case that failed before the ownership repair, all 30 surface
cases, horizontal Rows, fonts and current/stale controls. The host printed graphics
buffer warnings but completed this run; no emulator crash is represented as a pass.
The new Home matrix also passed all **18/18 cases** (720p/1080p/virtual 4K × two
languages × three interface sizes), with Settings remote checks in both languages
at every resolution. The TV emulator's original 1920x1080 size was restored.

### Rebuilt signed premium assets

`assembleSideloadRelease -PincludeX86Abis=false --max-workers=2` passed in 2m32s
from clean source commit `1538215b84cb4964c1b773309acc1a39dac76c61`.
All three assets retain package `com.mo.moplayer`, 2.5.3/code 28, the existing
certificate above, and the expected ARM native libraries. These replace the old
compact-Home hashes above; no signing key is published.

| Candidate file | Bytes | SHA-256 |
| --- | ---: | --- |
| app-sideload-universal-release.apk | 53533987 | d972ab2c4c610ff515b177f64ad9d25ff67cb4c0c05012cc42f544a3d307b072 |
| app-sideload-arm64-v8a-release.apk | 34380566 | 88840820755a91febc77343664e548367943283b65d1b3cb61ad8a611abf52d9 |
| app-sideload-armeabi-v7a-release.apk | 34058960 | 69609d228e0ea4a2a38b61904f12a93eca16284f7bbe45a49a683e13f2217b22 |

The three APKs plus SHA256SUMS.txt and source-verification.json have been uploaded
to a **draft prerelease**, `moplayer-android-2.5.3-rc.1`, targeting that exact source
commit. Publication/read-back is recorded separately after completion. This is
not promotion to stable: production OTA metadata, source data and stable Classic
2.5.1 remain unchanged. The physical real-source gate still applies to stable.


### Android 10 CI follow-up (before publication)

Native App Quality run 42414368815 qualified TV API 36 and all other jobs except
Classic phone API 29. That phone failed two assertions: Home's last Arabic/LARGE
shelf was 201/239px visible, and the new global session enumeration required a
permission not held by that image's shell. The immersive-mode input failures are
resolved; neither new failure is being hidden or counted as passing.

Home now budgets each populated shelf from the actual viewport and measured
localized heading. Cards shrink only as needed, retain a 2:3 thumbnail, legible
text, and their existing focus/cover binding. Ordinary larger viewports retain
72dp cards. The same real UI regression also shrinks the viewport during each
language/size case and checks complete shelf and title visibility plus D-pad
reachability. Headings use the semantic localized font.

The system-controller test now obtains its own MediaStyle notification token via
NotificationManager, rather than enumerating every application's session. It
retains old/current controller, old Stop intent and stale-state assertions and
requires no shell identity or added application permission.

The updated complete Phone API 36 suite passed 39/39 in 119.457 seconds, including
the dynamic viewport/title checks and own-notification-token control. Further
Android 10/TV, source, asset and CI results are recorded below when complete.
The draft prerelease assets targeting 1538215b are **superseded** and must be
replaced before publication; the draft has not been exposed as a stable OTA.
