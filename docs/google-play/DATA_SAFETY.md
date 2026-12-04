# Android data inventory for Play Console

Reviewed 2026-11-13. Pro's form was saved in the actual Console, ready for review;
this is **not an assurance of Play approval**. Reconcile future versions against
the exact uploaded build, declarations and live service retention.
Do not answer “no data collected” merely because the app supplies no IPTV content.

| Data / feature | Actual processing | Form decision to reconcile |
| --- | --- | --- |
| Device / other IDs | Optional QR activation sends a public device/session identifier, device description, app version and session/pull token to Moalfarras activation services. Pro generates a fresh public ID per QR session in `MainViewModel.refreshDeviceActivation`; this is not a stable hardware/installation identifier. Classic has a separate ID implementation. | Pro declares optional collection for app functionality / security when QR activation is used. A session/pseudonymous identifier still belongs in the inventory. Do not describe it as a hardware MAC. |
| Provider sources | Direct entry/import and playback communicate with the user's chosen provider. Source credentials, catalog, guide, favorites and progress are kept locally. | Local-only data is not automatically developer collection. Identify requests sent to providers and user-directed external players/Cast; apply Google's user-initiated-transfer exceptions only where their conditions are met. |
| QR handoff | User-entered source credentials pass through Moalfarras temporarily, encrypted at rest, then are removed after first authorized retrieval or expiry. Non-sensitive receipts/device records have separate retention. | Include off-device processing in the form. “One-time”, server-side encryption or a short TTL alone does **not** establish Google's memory-only ephemeral-processing or end-to-end-encryption exemption. Do not publish provider URLs/passwords as examples. |
| Approximate location / network widgets | **Pro Play candidate:** network weather, IP geolocation and football services are disabled by a compile-time distribution flag, before any first-party or third-party widget request. Preferences/remote config cannot turn them back on. Offline visual effects and the clock remain. **Classic and Pro sideload:** automatic/city weather paths remain and can use IP-API, managed weather and Open-Meteo. No GPS permissions in either Play manifest. | Do not attribute sideload weather collection to the final Pro Play bundle. Reconcile the exact build and SDK data separately. Classic/sideload location and retention still require their own accurate disclosures and commercial service rights. |
| Artwork requests | Pro loads provider artwork directly; first-party image proxy fallback only accepts validated public HTTPS `image.tmdb.org` artwork without credentials, query or fragment. Provider image URLs are no longer forwarded to that proxy. | Public artwork proxy requests still expose the requested artwork and network metadata to the hosting service. Include applicable operational logs; do not claim that the app makes no first-party requests. |
| App activity / diagnostics | Both builds include Google Cast sender components (Classic 21.5.0 plus Media3 Cast; Pro 22.1.0). Cast may send anonymous discovery/session/app/device diagnostics to Google. Neither app has an advertising SDK or a dedicated crash-reporting SDK in the inspected direct dependencies. | Reconcile Cast app-interaction and diagnostic categories and purposes against the actual resolved SDK. “No crash SDK” does not mean “no SDK telemetry”. Google's current Cast disclosure says its collection cannot be opted out of/deleted through the app. |
| YouTube previews | Pro Play disables trailer resolution and WebView creation with a compile-time flag, including when an old trailer preference is restored. Sideload retains its separate legacy implementation. | No YouTube preview traffic is attributed to this Play build. The disabled optional surface is not advertised in the listing. |
| Viewing history / favorites | Room/device storage; no first-party cloud history sync identified. Provider requests reveal requested content to that provider. Android backup disabled. | Do not claim Moalfarras collects the local history. Do not claim providers cannot see playback requests. |
| Contact / support | Website support accepts user-supplied name, email, message and optional contact fields; configured infrastructure/email services process submissions. | Include applicable personal info/messages if the in-app-controlled support flow collects them. Distinguish an external browser support page from an in-app controlled WebView. |
| Hosting / API requests | Configuration/activation/support endpoints and infrastructure receive network requests and may retain operational/security logs. | Confirm actual retention and purposes with the service configuration; no invented “deleted instantly” assurance. |

Encryption-in-transit must not be marked universal while user-specified HTTP
sources remain supported (and other editions retain HTTP IP-API requests). Do not replace this with a
blanket “Yes” based only on HTTPS Moalfarras APIs. Provider details must never enter
persistent Supabase source storage, support screenshots or release logs.

Deletion: local source removal / Android app storage controls erase local data;
Moalfarras activation/support deletion requests go to the published privacy contact
`mohammad.alfarras@gmail.com`. Do not fabricate an account-deletion URL or claim a
first-party account registration flow exists. Verify any account requirements
against the real Console app-access questions before submitting.

Primary references, refreshed 2026-11-13:

- [Google Data safety definitions](https://support.google.com/googleplay/android-developer/answer/10787469?hl=en)
- [User data and privacy-policy requirements](https://support.google.com/googleplay/android-developer/answer/10144311?hl=en)
- [Google Cast sender SDK disclosure](https://developers.google.com/cast/docs/android_sender/data_disclosure)

## Saved Pro form

For AAB 2.7.6/76, SHA-256
`35d521222262848648ac1934130aa55a58edef0983d76436d854c6448cf1871a`:

- Collection: yes. No universal encryption assertion while user-entered HTTP
  sources are supported. Moalfarras endpoints and Cast telemetry use HTTPS.
- No account creation in the player; users can supply accounts created with
  their own external source service. The player does not create/sell them.
- User IDs: optional collection to authenticate a user-provided source, for app
  functionality/account management. This covers provider-directed login traffic;
  it does not assert that Moalfarras stores provider accounts permanently.
- Device/session IDs: optional QR collection for functionality/security.
- App interactions: required collection for functionality and Cast analytics.
- Diagnostics: required collection for Cast analytics.
- None is claimed memory-only ephemeral. No first-party history/favorites upload
  is active: legacy cloud progress helper definitions have no callers.
- Sharing declaration excludes user-initiated source/external-player transfers,
  processors acting on the developer's instructions, and Cast's fully anonymous
  telemetry under Google's stated exceptions. No sale/advertising use is claimed.
- The public privacy page identifies MoPlayer Pro and explains local deletion,
  QR payload removal and email requests for developer-held data. Cast/source
  providers control their own records. No fabricated automatic 90-day deletion.

The expanded Console preview is recorded at
`artifacts/google-play/pro-2026-11-12/data-safety-preview.txt`.
