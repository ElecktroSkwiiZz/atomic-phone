# ATOMIC Phone
Advanced Android dialer with local spam protection, multi-SIM and eSIM support, by JB Atomic Industries.

**0.7.0-alpha — experimental source, not a validated replacement for a stock dialer.** Do not use as the only phone app until real-device incoming, outgoing, emergency-routing, lock-screen, Bluetooth and multi-call tests pass. No community network backend or automatic updates yet. Call recording is experimental and requires privileged capture permission.

- Android 10+; Java 17 / native Android UI; optional privileged soundboard uses Shizuku API/provider.
- First-launch setup for the independent dialer and screening roles, runtime permissions and full-screen call access; users can decline and revisit setup. Compact dial pad, persistent bottom navigation, searchable contact and recent-call lists, refreshed call UI with timer.
- Dial pad and direct SIM/eSIM selector before dialing, system preferred line when configured, live account availability validation without silent fallback; recognized emergency calls delegated to Telecom, contacts and call history.
- Refreshed in-call screen: vector avatars and controls, current line label where available, active audio output, one-tap cycling through available earpiece, speaker, Bluetooth and wired headset routes, confirmed endpoint changes on Android 14+ and legacy routing on Android 10–13, pending-state and failure feedback, DTMF keypad that stays open during digit entry, and fixed answer/end controls. Audio uses Telecom route categories; individual Bluetooth devices are not selected here. The controls follow the local appearance settings.
- ATOMIC Shield: opt-in screening role, explicit block list and opt-in French automated-number-prefix filtering. Prefixes are not proof of fraud; default is allow. Private/unknown callers are allowed by default.
- ATOMIC Recorder: optional manual two-sided capture only when Android grants the privileged CAPTURE_AUDIO_OUTPUT permission and microphone permission. Explicit consent confirmation, red on-screen REC status, stop on screen exit or call change, private local M4A playback and deletion. Ordinary APK installations cannot receive the privileged permission. Actual device recording remains unvalidated. No automatic recording or root bypass.
- No INTERNET permission, ads, analytics, upload or cloud costs. Root is optional for the privileged soundboard; other standard features do not require root.
- New compact header and handset logo (assets/logo.svg). Appearance studio: five presets, custom colors, key height, rounded shapes, text sizing, haptics, keypad letters and start screen. Fixed-height horizontally scrolling T9 suggestions (up to 2,000 distinct contact phone entries), French number deduplication, dial-pad-only input without the system IME, local favorites, call history filters, calendar reminder handoff, trusted-list override and blocked-call counter. Community caller ID, reverse directory and visual voicemail require further work.

## Build
JDK 17, Android SDK 35, Gradle 8.9: `gradle :app:assembleDebug :app:lintDebug`. Run the pure Java Shield, T9 and audio cycle tests with `bash scripts/test-shield.sh`. The manual GitHub Actions workflow uses a standard Linux runner and produces a debug APK artifact for 3 days. No automated paid services or deployment.

## Restricted settings on Android 15+
When Android denies the default phone or screening role for a sideloaded test APK, the setup assistant stays on that step and offers App info, retry and skip. Android requires the user's own confirmation in App info when restricted settings are available. No system protections are disabled or bypassed.

## Test checklist
Keep the original dialer available and only change the default on a non-critical test device. Check dialer and screening roles independently; notifications and full-screen permission on Android 14+; incoming locked/unlocked, outgoing, reject/hang up, simultaneous calls, mute, speaker, DTMF multiple consecutive digits, Bluetooth, wired headsets, live route changes, direct route cycling, route confirmation timeout, direct SIM changes before calling, emergency routing (do not call emergency numbers merely to test), SIM/eSIM selection, unknown caller and blocked prefixes. Restore original default after testing. Test recorder consent/compatibility separately once implemented.

[JB Atomic Industries](https://jbatomic.com/)

## 0.5.0 alpha
- Compact settings and Shield sections, separate allow/block lists, theme swatches and advanced feature toggles.
- Local French public-number directory: exact matches in dialer, recents, calls and notifications. Labels are informational, not verified caller identities. No Internet or contacts upload. Sources: https://lannuaire.service-public.gouv.fr/centres-contact ; https://www.service-public.gouv.fr/particuliers/vosdroits/F33954 ; https://www.ameli.fr/ ; https://www.caf.fr/ ; https://www.francetravail.fr/ ; https://www.lassuranceretraite.fr/ ; https://immatriculation.ants.gouv.fr/aide-et-contact ; https://www.impots.gouv.fr/ . Checked November 30, 2026. Directory is curated, not exhaustive.
- Separate incoming, ongoing and missed-call notification channels, permission prompt and notification diagnostics. Android and user settings still govern delivery; Telecom retains ringtone responsibility. Test locked screen and background calls before relying on this build.
- Optional soundboard with four local generated tones, disabled by default; no injection into the cellular uplink, no routing changes. Playback during calls is device-dependent.

## 0.5.1 alpha
- Dedicated settings icons; keypad dots are reserved for the dial pad.
- Soundboard uses MediaPlayer with generated PCM WAV effects, explicit playback errors, media-volume feedback and a stop control. Import user-selected audio through Android's document picker into private storage (20 MiB per file, up to 40 files); preview and delete copies in Advanced features > Manage my sounds. No broad storage permissions or new dependencies. In-call playback is device-dependent; no uplink injection or forced call routing. Verify media playback, import, persistence, deletion, and call audio on a real device.

## 0.6.0 alpha (experimental privileged soundboard)
- In-call soundboard has no local/standard fallback. Android 13+ only, one active non-emergency cellular call, explicit Shizuku authorization in Advanced features. Shizuku started via ADB runs the restricted audio service as shell; root-started Shizuku or Magisk/Sui runs it as root. No standalone su commands or system modifications. Root and shell use the same platform API; vendor audio policies can reject either.
- The ordinary app decodes selected files to PCM; a narrowly scoped UserService accepts PCM only and creates a call-uplink AudioTrack with CALL_REDIRECT_PSTN and USAGE_CALL_ASSISTANT. It does not record, mute or change Telecom routing. Playback stops on sheet close, activity pause, call change, service disconnection or audio-mode change. A successful write is not proof of remote audibility. Local preview remains only in the file library outside calls.
- Manual real-device verification required: authorize Shizuku, place a consenting test call, play a short built-in effect, check remote audibility, microphone continuity, stop, disconnect, then try custom files. Android versions, firmware, root and shell attribution are unvalidated. No network permission added by application code. Shizuku API/provider 13.1.5 from Maven Central.

## 0.6.1 alpha
- Explicit SIM/eSIM picker with automatic Android account selection; never substitutes a stale explicitly selected SIM without user choice. In-call STATE_SELECT_PHONE_ACCOUNT displays accounts provided by Telecom and completes the pending call with phoneAccountSelected. No audio controls while waiting for account selection. Route changes limited to connected/connecting/dialing calls; confirmation deadline 6 seconds, legacy Telecom path when endpoint list has not arrived. Verify dual SIM, single SIM, disabled SIM, permission denial, cancel, and actual speaker/headset changes on device.

## 0.6.2 alpha
- SIM candidates are read from Telecom intent extras first, then ordinary extras; if both omit candidates, show current call-capable cellular SIM accounts. Automatic mode uses a currently valid default or sole account directly, otherwise lets Telecom request selection. Refresh and permission recovery available on pending calls.
- Experimental privileged audio normalizes PCM to 16 kHz mono and retries ERROR_DEAD_OBJECT once only before any accepted samples, with explicit incompatibility diagnostics if failure persists. No standard fallback. A successful write remains distinct from remote audibility. Includes pure Java conversion tests.

## 0.7.0 alpha
- Redesigned Recents: compact theme-aware rows, initials, color-coded call directions, fixed search and horizontal filters (including blocked/rejected), daily sections, durations, public-directory/favorite indicators and one-tap callback. Tap a row for individual call details, SMS, contacts and existing number actions. Group consecutive calls only when normalized number, direction, account and calendar day match; private calls are never grouped. Read-only history, latest 500 records, background query and recycled rows. No changes to privileged soundboard or call routing in this release. Real-device UI and callback checks remain required.
