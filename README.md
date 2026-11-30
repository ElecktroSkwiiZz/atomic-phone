# ATOMIC Phone
Advanced Android dialer with local spam protection, multi-SIM and eSIM support, by JB Atomic Industries.

**0.4.1-alpha — experimental source, not a validated replacement for a stock dialer.** Do not use as the only phone app until real-device incoming, outgoing, emergency-routing, lock-screen, Bluetooth and multi-call tests pass. No community network backend or automatic updates yet. Call recording is experimental and requires privileged capture permission.

- Android 10+; Java 17 / native Android UI (no third-party runtime dependencies).
- First-launch setup for the independent dialer and screening roles, runtime permissions and full-screen call access; users can decline and revisit setup. Compact dial pad, persistent bottom navigation, searchable contact and recent-call lists, refreshed call UI with timer.
- Dial pad and direct SIM/eSIM selector before dialing, system preferred line when configured, live account availability validation without silent fallback; recognized emergency calls delegated to Telecom, contacts and call history.
- Refreshed in-call screen: vector avatars and controls, current line label where available, active audio output, one-tap cycling through available earpiece, speaker, Bluetooth and wired headset routes, confirmed endpoint changes on Android 14+ and legacy routing on Android 10–13, pending-state and failure feedback, DTMF keypad that stays open during digit entry, and fixed answer/end controls. Audio uses Telecom route categories; individual Bluetooth devices are not selected here. The controls follow the local appearance settings.
- ATOMIC Shield: opt-in screening role, explicit block list and opt-in French automated-number-prefix filtering. Prefixes are not proof of fraud; default is allow. Private/unknown callers are allowed by default.
- ATOMIC Recorder: optional manual two-sided capture only when Android grants the privileged CAPTURE_AUDIO_OUTPUT permission and microphone permission. Explicit consent confirmation, red on-screen REC status, stop on screen exit or call change, private local M4A playback and deletion. Ordinary APK installations cannot receive the privileged permission. Actual device recording remains unvalidated. No automatic recording or root bypass.
- No INTERNET permission, ads, analytics, upload or cloud costs. No root needed for current features.
- New compact header and handset logo (assets/logo.svg). Appearance studio: five presets, custom colors, key height, rounded shapes, text sizing, haptics, keypad letters and start screen. Fixed-height horizontally scrolling T9 suggestions (up to 2,000 distinct contact phone entries), French number deduplication, dial-pad-only input without the system IME, local favorites, call history filters, calendar reminder handoff, trusted-list override and blocked-call counter. Community caller ID, reverse directory and visual voicemail require further work.

## Build
JDK 17, Android SDK 35, Gradle 8.9: `gradle :app:assembleDebug :app:lintDebug`. Run the pure Java Shield, T9 and audio cycle tests with `bash scripts/test-shield.sh`. The manual GitHub Actions workflow uses a standard Linux runner and produces a debug APK artifact for 3 days. No automated paid services or deployment.

## Restricted settings on Android 15+
When Android denies the default phone or screening role for a sideloaded test APK, the setup assistant stays on that step and offers App info, retry and skip. Android requires the user's own confirmation in App info when restricted settings are available. No system protections are disabled or bypassed.

## Test checklist
Keep the original dialer available and only change the default on a non-critical test device. Check dialer and screening roles independently; notifications and full-screen permission on Android 14+; incoming locked/unlocked, outgoing, reject/hang up, simultaneous calls, mute, speaker, DTMF multiple consecutive digits, Bluetooth, wired headsets, live route changes, direct route cycling, route confirmation timeout, direct SIM changes before calling, emergency routing (do not call emergency numbers merely to test), SIM/eSIM selection, unknown caller and blocked prefixes. Restore original default after testing. Test recorder consent/compatibility separately once implemented.

[JB Atomic Industries](https://jbatomic.com/)
