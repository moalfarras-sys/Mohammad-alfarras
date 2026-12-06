# MoPlayer Pro launch plan — 12 November 2026

Scope: orange **MoPlayer Pro**, `com.moalfarras.moplayerpro`, product slug
`moplayer2`. Classic, Windows and iOS are separate releases. Preserve the existing
Compose screens and orange identity. This is a preparation plan, not a publication
receipt or a guarantee of approval.

## Positioning and price

Recommend **€4.99 paid download, one payment**, after legal/service and Console
gates close. This fits the existing app without adding a paywall, ad SDK or billing
feature. It buys the player only; no IPTV account, source or media subscription is
provided. Local market prices, taxes, refunds and applicable Play fees determine
actual proceeds; €4.99 is not net developer revenue.

Inspect Console history before applying this recommendation. An app offered free
cannot later become a paid download under the same package. A future free download
with a one-time unlock would require a properly implemented Play Billing flow and
a separate product decision. Do not publish this package free merely as a temporary
placeholder. [Official pricing rules](https://support.google.com/googleplay/android-developer/answer/6334373?hl=en).

## Bilingual campaign

English: **Your library. Your screen. Your way.**

Arabic: **مكتبتك. شاشتك. بطريقتك.**

Always pair the headline with the clear product boundary:

- EN: A player for your own sources. No channels or subscriptions included.
- AR: مشغّل لمصادرك الخاصة. لا يتضمن قنوات أو اشتراكات.

Lead with remote navigation, library search, favorites, series resume and the real
Arabic/English interface. Describe M3U/Xtream functionality truthfully. Avoid
unverified universal codec/4K/buffering claims, film and sports brand artwork,
Netflix/Apple TV branding, fake awards, rankings or reviews. Original AI brand art
is campaign art, never evidence of screens the app does not have.
[Google intellectual-property policy](https://support.google.com/googleplay/android-developer/answer/9888072?hl=en),
[metadata rules](https://support.google.com/googleplay/android-developer/answer/9898842?hl=en).

## Materials and provenance

Local deliverables are under `artifacts/google-play/pro-2026-11-12/`:

- `marketing/campaign-en.png` and `campaign-ar.png`: original brand campaigns,
  generated with the built-in image tool using the existing orange emblem as the
  reference. They contain no fabricated application UI or content-provider marks.
- `brand/icon-polish-candidate.png`: cleaned version of the existing M/play emblem;
  launcher density assets and adaptive safe margins are integrated into Pro.
  `brand/icon-mask-preview.png` shows shape checks. App screens retain their design.
- `generation-prompts.json`: exact prompts and reference provenance.
- `screenshots/tv` and `screenshots/phone`: real emulator captures of the app using
  original local abstract artwork and a synthetic catalogue. These fixtures are
  not bundled channels, a usable provider account or a public reviewer source.
- `store-graphics/pro`: native export of icon, TV banner and feature graphic.

Inspect each selected image and final build together. Preserve at least one
untouched high-resolution TV capture in the store listing; additional campaign
frames do not replace it. Phone and TV captures must belong to their actual form
factor. No owner/provider credentials or copyrighted posters may appear.
[Preview asset requirements](https://support.google.com/googleplay/android-developer/answer/9866151?hl=en),
[TV quality requirements](https://developer.android.com/docs/quality-guidelines/tv-app-quality),
[adaptive-icon margins](https://developer.android.com/develop/ui/compose/system/icon_design_adaptive).

## First launch campaign

1. Finish genuine testing and review access before announcing availability. Provide
   a stable owned/licensed sample source if review needs playback; emulator loopback
   and the local screenshot fixture cannot serve a remote reviewer.
2. Record a short walkthrough of source import, remote navigation, search, favorites
   and Arabic layout, using only owned/licensed sample media. State that sources
   and content are not included. Publish separate Arabic and English versions.
3. Use the product page and existing owned channels for the first release. Link to
   the verified Play listing only after approval. Do not solicit fabricated reviews
   or buy incentivized installs.
4. Measure store visits → purchases, refunds, source-import failures and genuine
   tester feedback before buying ads. Compare conversion by language using actual
   Console metrics. Revenue and download targets remain hypotheses.

Suggested post EN:

> Meet MoPlayer Pro. Search your own media library, save favorites and navigate
> comfortably with your TV remote. English and Arabic interfaces. Player only:
> bring a source you are authorized to use; no channels or subscriptions included.

Suggested post AR:

> تعرّف على MoPlayer Pro: ابحث في مكتبتك، احفظ مفضّلاتك وتنقّل براحة بالريموت،
> بواجهة عربية وإنجليزية. التطبيق مشغّل فقط؛ أضف مصدراً تملك حق استخدامه.
> لا يتضمن قنوات أو اشتراكات.

These are prepared campaign drafts. No social posts or paid campaigns were
published. Play pricing was saved: Germany €4.99 including tax, with localized
prices elsewhere. No more tester email before readiness, per the owner.

## Current Console and release gates — 13 November 2026

The owner signed in to the visible publishing browser and approved the create-app
and IARC declarations. Pro is a paid app draft in the Moalfarras account, with
EN/AR listing, privacy, no-ads, reviewer access, audience/rating, government,
finance/health, Data safety and existing trader status saved. The new LibVLC
source build and FFmpeg source/relink dependencies are publicly distributed with
verified exact hashes. No production website deploy or app-source push occurred.

The final 2.7.6/76 AAB passed signing/identity/API24+/target36/four-ABI/16KB checks
and was accepted by Console. Phone and TV runtime suites passed, including direct
native PCM and HTTP/HLS. A signed APK generated from this final AAB passed clean
TV starts, normal public review-source import and original-video playback.

Current submission state is authoritative in
`artifacts/google-play/pro-2026-11-12/console-progress.json`. The TV listing/opt-in, native symbols and
all app-content forms are saved. Inspect Google's review/pre-launch results and
a real Play-installed test before treating the track as ready. Do not announce public availability before it is
real. Account-specific production access requires **12 genuine opted-in testers
for 14 continuous days**, followed by a production-access application. Existing
email lists alone do not satisfy this requirement. No workflow can guarantee
approval or freedom from future enforcement.

[Official testing rules](https://support.google.com/googleplay/android-developer/answer/14151465?hl=en).
Primary sources and actual Console state were refreshed on 13 November 2026.

Closed-test access for this paid download follows Google's paid-test rules: open
and closed testers normally purchase the app; internal tests are free. Do not
promise free closed-test access or change the app to free as a workaround.
App-specific promotional codes can be considered after availability is confirmed;
any free testing access must be for genuine private testing, never rewarded
public ratings/reviews. No account-wide licence-test access was added.
[Official track/payment rules](https://support.google.com/googleplay/android-developer/answer/9845334?hl=en).
