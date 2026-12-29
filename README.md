# AirFiber Phone

Android app for calling and receiving calls on a JioAirFiber landline number.

## Status

This is a **scaffold, not a working calling app yet.**

| Area | Status |
|---|---|
| Project and release workflow | Builds an installable Android 9+ preview |
| Manual SIP setup screen, encrypted storage | Written, not tested |
| Foreground service, 10 s Wi‑Fi watchdog, backoff | Written, not tested |
| Lock-screen incoming call + Answer/Decline | Written, not tested |
| Volume keys silence the ring (activity in foreground) | Written, not tested |
| SIP engine (register, call, audio) | **Not implemented.** `UnwiredSipEngine` never registers |
| Jio registration / OTP | Not implemented |
| AdGuard Private DNS, SIP DNS fallback | Not implemented |
| Home / Contacts / Keypad tabs | Included in the preview |

Until `SipEngine` is backed by a real SIP library, the app will show "Not connected" and cannot place or receive calls.

The Contacts tab is a placeholder. Call history is kept in memory and does not sync with the phone’s call log.

## SIP credentials

SIP account and connection details are entered manually on the setup screen. They are stored with AES-256 encryption through `EncryptedSharedPreferences`. The app does not log in to the router and does not store router credentials.

## Install the preview

Download `AirFiberPhone-preview.apk` under Releases. The preview supports Android 9
and newer and is signed with a debug key. SIP registration and calling are unavailable.

## Build and release

Use JDK 17, Gradle 8.9, and Android SDK Platform 35. Run `gradle assembleDebug`
to build a locally installable preview. The Release APK workflow builds, verifies,
and publishes the signed preview to GitHub Releases.

## Test checklist

- Fresh install: setup saves, app shows "Online" only after registration succeeds
- Incoming call while phone is locked: rings, full-screen call screen appears
- Volume key during ring: ringtone stops, Answer still works
- Outgoing call from keypad: two-way audio
- Wi‑Fi off then on: app re-registers within about 10 s, no repeated registration while Online
- AdGuard Private DNS (`dns.adguard-dns.com`): registration still works
- Android 14 full-screen intent permission granted and lock-screen ringing working
