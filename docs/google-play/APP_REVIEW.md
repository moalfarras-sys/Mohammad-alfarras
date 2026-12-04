# Android app review and rollout handoff

The owner requested publication of Classic and Pro under
`mohammad.alfarras@gmail.com`, for Android phones and Android TV. Phase one is
orange Pro only. The Moalfarras Console account was inspected, a paid Pro draft
was created, EN/AR listing and app-content forms were saved, and the verified
2.7.6/76 AAB was accepted and the closed Alpha became available to selected
testers on 13 November 2026 at 01:56 Europe/Berlin. Eight replacement visual
changes were subsequently published: genuine bilingual phone/TV captures
with original nature scenes, two feature graphics around actual UI and a simpler
TV banner. See `VISUAL_REVISION_2026-11-13.md` and the current
`console-progress.json` artifact. This is a closed test, not a production launch.
The published English and Arabic phone images were fetched from the live store
and matched against all eight submitted captures. A download invitation was sent
once to the 53 authorized accounts on 13 November 2026 at 08:00 Europe/Berlin;
the Sent copy, body, sender and exact To/BCC recipient set were verified. No
recipient addresses are included in the public handoff. Production remains gated
by the genuine 12-tester/14-day requirement. Classic remains a separate release.

## Package and content identity

- Classic: `com.mo.moplayer`, product `moplayer`, blue View-based TV library.
- Pro: `com.moalfarras.moplayerpro`, product `moplayer2`, orange Compose library.
- Both are players for user-provided, authorized M3U/Xtream sources. No provider
  account or commercial channel/movie catalog is included in the release bundle.
- Keep truthful descriptions of IPTV functionality. Do not hide playback or
  activation behind review-only behavior or change the app for a reviewer.
- Describe the actual distinct experiences: Classic's compact library/guide and
  familiar View-based navigation; Pro's Compose shell, unified library search,
  personalized series resume and configurable media experience. Do not submit
  duplicate listings with only the color changed. Review both apps against
  [Google's repetitive-content policy](https://support.google.com/googleplay/android-developer/answer/9899034?hl=en).

## Reproducible app-access instructions

1. Install the Play build on a phone or TV. It must launch as a player with no
   sources prepopulated. No Moalfarras account is needed to enter a source directly.
2. Choose M3U/file import or Xtream and enter a **reviewer-owned or explicitly
   authorized** test source. QR transfer through the website is optional. A
   provider's credentials are not the app's login and must not be copied from the
   owner's TV or committed to this repository.
3. Open movies/series/live/guide according to that source's supplied content.
   Add a favorite, search, play, pause/resume, select a supported track and return.
4. The Play Settings update panel opens Google Play. It must never request unknown
   app installation or install an APK downloaded from the website.

The Pro review fixture prepared on 12 November 2026 is publicly available at:

https://github.com/moalfarras-sys/Mohammad-alfarras/releases/download/moplayer-pro-review-assets-20261112/studio-review.m3u

It references an eight-second original procedural video and quiet generated tone.
Two entries exercise Movies and a series episode using the same original sample.
The normal M3U import route handles it; there is no hidden review mode, account,
activation payment or bundled commercial content. It is an optional testing asset,
not a source/content subscription service. Its public files were fetched without
authentication and matched their published byte hashes. See the local
`artifacts/google-play/pro-2026-11-12/review-fixture/public-verification.json`.

For the actual submission, verify the fixture in the final store build and provide
these access instructions in Console. An emulator loopback URL is **not** reachable
by Google's reviewer. Never submit owner/provider credentials, review-only master
codes or fake users.

## Account-dependent steps to finish in Console

Inspect the actual account and existing apps first. Confirm package ownership,
max uploaded version codes, upload-certificate compatibility, Play App Signing,
app access, device/form-factor opt-ins, privacy-policy URL and Data safety. Use the
actual rating questionnaire and intended audience; no guessed age rating or
unverified “designed for children” declaration. Reconcile any paid activation or
purchase flow with Google's current payments rules before choosing pricing/forms.

Select testing/production access based on the real account's eligibility. If a
closed-test duration, tester count, device verification or legal agreement is
required, report the exact Console requirement and complete the genuine process;
do not fabricate testers or bypass a gate. New legal terms/signing-key transfers
must be surfaced to the owner when actually encountered, after the prepared
artifacts are reviewable.

Upload the **verified Play AAB**, never the website updater APK. Start with the
available testing track and inspect processing warnings, device compatibility and
pre-launch report before production. Availability on Google Play requires Google's
review; an uploaded draft is not a published app.

## Rollback

Keep existing public sideload releases and source/config rows unchanged until a
verified replacement exists. Do not lower version codes, clear app data or rotate
the signing key. For Play, stop/halt a staged rollout if needed and issue a fixed
higher-code bundle; an older-code downgrade is not a reliable rollback. Preserve
the prior source commit, signed artifacts, checksums and the Console release IDs.
