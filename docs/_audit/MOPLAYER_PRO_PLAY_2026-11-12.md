# MoPlayer Pro Google Play preparation — 12 November 2026

**Google Play state, 13 November 2026:** 17 changes submitted for review,
including paid Pro 2.7.6/76 closed Alpha, EN/AR listing, app-content declarations,
173 markets and Android TV quality-review opt-in. Console confirmed submission
and displays changes under review with initial automated checks running.
**Not yet approved, downloadable to closed testers or published publicly.**
Actual evidence: `artifacts/google-play/pro-2026-11-12/console-progress.json` and
`publishing-submitted-confirmed.txt`. Existing merchant profile was owner-managed.

## Final library and runtime checks

- LibVLC Maven 3.7.6's native GPL components were replaced in Play with a pinned
  source build: licence mode `a`, fifteen excluded module families, all four ABIs,
  source/header/config/module audit and full notices. LGPL mode alone was not
  sufficient. See `apps/moplayer-pro-android/third_party/libvlc/README.md`.
- The exact LibVLC AAR and complete corresponding-source archive were published
  at `moplayer-libvlc-lgpl-3.7.6` and fetched without authentication with matching
  hashes. The independent FFmpeg source/relink release remains available.
- Play disables legacy cropped YouTube previews at lookup and WebView creation;
  restored preferences cannot re-enable them. No ads declaration matches this
  final build. Sideload's legacy implementation remains a separate concern.
- Final required `npm run verify:android` passed. Pro: 415 unit tests per flavor,
  no failures/errors; Lint errors 0, warnings Play107/sideload105. Classic's
  checks also passed. Existing Lint warnings remain recorded in the reports.
- Integrated debug device suites: phone 30 tests plus the real EN/AR surface test;
  TV 33 tests including direct LibVLC/FFmpeg PCM decoding, HTTP/HLS, lifecycle,
  remote controls, distribution manifest and actual EN/AR library screens.
- Final release AAB native hashes match all twelve audited LibVLC library hashes.
  A runtime APK generated from that AAB and signed with the existing upload key
  passed three clean TV starts (2.82–2.90 seconds), ordinary public M3U import and
  original-video playback. This is not a Google-processed/protected-build test.
- Final AAB: **95,430,619 bytes**, SHA-256
  `35d521222262848648ac1934130aa55a58edef0983d76436d854c6448cf1871a`.
  Existing upload certificate remains unchanged. Older min23/old-native AABs are
  superseded and must not be submitted.
- IARC completed (ESRB Everyone, PEGI3, USK all ages); intended audience is adults,
  without enabling optional minor blocking. Data safety is saved with actual
  identifiers, Cast interactions/diagnostics and external-source behavior.
- Germany price is €4.99 including tax (conversion base €4.19); other markets use
  localized prices. Existing account trader status applies to this paid player.
- Closed-test lists reuse 53 existing authorized accounts; 173 permitted paid-app
  markets selected. One participation invitation was sent under earlier explicit
  authorization; **no further email before readiness**, per the owner's later
  instruction. No tester opt-in or completed 14-day duration is fabricated.

## Scope and safeguards

Orange Pro only, product slug `moplayer2`, package `com.moalfarras.moplayerpro`.
The existing design remains; orange identity/icon margins were polished, source
HTTPS downgrade/redirect handling and provider artwork boundaries were tightened.
No channels, accounts or content subscriptions are supplied. Optional network
weather/IP/sports services are disabled in Play by owner instruction. Existing
Classic/web/admin edits were preserved. No main push or production website deploy
was performed. Local source base: `233274e5b0dd35ba352a18cf8371dd9c3ea47db8`;
this dirty working tree is not represented as a published app-source commit.

## Legal assets and release evidence

LibVLC dossier: `apps/moplayer-pro-android/third_party/libvlc`.
FFmpeg dossier: `apps/moplayer-pro-android/third_party/ffmpeg`.
Both exact dependency distributions are GitHub prereleases, not app publications.
The original public reviewer M3U/video fixture is also a separate prerelease.
Full licences, source/build/relink inputs and applicable modification/debugging
rights are preserved. No whole-app legal certification or patent-rights guarantee
is asserted.

Only original abstract media was used in reviewer playback and real app captures.
Campaign assets use the established orange emblem; prompts/provenance are in
`generation-prompts.json`. Google-required asset labels remain accurate. No
fabricated screens, awards, ratings, provider brands or availability claims.
Google Play's TV store banner uses 1280×720; the app/launcher banner is separate.

The existing two bundled backgrounds are the original orange brand artwork and a
simple orange/black gradient. Optional city photos point to Unsplash; the current
commercial-use licence was consulted, without representing it as a guarantee of
all third-party rights. No film/sports posters are bundled. Cairo/Manrope OFL
notices remain included.

## Runtime limits and next gates

Google accepted the final bundle as 16KB-compatible. Native symbols for four ABIs
were attached after checking all allocated ELF sections against the shipped
libraries; ReTrace mapping was already included. The release review then showed
**Ready for release**, with no listed errors or warnings.

A Google-processed universal APK was downloaded and verified: correct package/code,
Google signing certificate, 16KB ZIP alignment and all 24 native libraries equal
the uploaded AAB. Its direct launch on the isolated emulator reached Google's
Play protection message because that environment lacks a functioning Play
installation/licensing context. This is not counted as a passing Play-installed
runtime test, and no protection bypass was attempted. See
`hosted-review-qa/google-processed-verification.json`.

The final local release APK passed real startup/import/playback checks. One older
debug candidate transiently stalled at startup; no proven root cause was found.
Temporary probes were removed, clean debug launches and all three final signed
release launches passed. Do not claim that a speculative startup fix was applied.
Physical ARM devices, authenticated Play installation and Google pre-launch results
remain independent gates. Open/closed testers normally purchase paid apps;
internal testing is free and does not satisfy the closed-test production gate.

The user authorizes invitations with actual links **only after readiness**.
One prior invitation was sent before that restriction under earlier instructions;
no follow-up availability email has been sent. Do not send a download claim before
Google approves and activates the track.

Current official sources (13 November 2026):

- [Testing and paid-app access](https://support.google.com/googleplay/android-developer/answer/9845334?hl=en)
- [12 testers / 14 days](https://support.google.com/googleplay/android-developer/answer/14151465?hl=en)
- [16KB](https://developer.android.com/guide/practices/page-sizes)
- [Native debug symbols](https://support.google.com/googleplay/android-developer/answer/9848633?hl=en)
- [Cast data handling](https://developers.google.com/cast/docs/android_sender/data_disclosure)
- [User-imported content and IARC](https://support.google.com/googleplay/android-developer/answer/11070055?hl=en)
- [Store assets](https://support.google.com/googleplay/android-developer/answer/9866151?hl=en)
- [Trader declaration](https://support.google.com/googleplay/android-developer/answer/17594752?hl=en)
