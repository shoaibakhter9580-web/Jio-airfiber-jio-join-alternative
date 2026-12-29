# AirFiber Phone

Android app for calling and receiving calls on a JioAirFiber landline number.

## Status

This is a **scaffold, not a working calling app yet.**

| Area | Status |
|---|---|
| Project, manifest, release workflow | Written, not compiled here |
| Manual SIP setup screen, encrypted storage | Written, not tested |
| Foreground service, 10 s Wi‑Fi watchdog, backoff | Written, not tested |
| Lock-screen incoming call + Answer/Decline | Written, not tested |
| Volume keys silence the ring (activity in foreground) | Written, not tested |
| SIP engine (register, call, audio) | `LinphoneSipEngine` written on Linphone SDK 5.5.49. Not compiled or tested |
| Jio registration / OTP | Not implemented, see below |
| AdGuard Private DNS, SIP DNS fallback | Not implemented |
| Home / Contacts / Keypad tabs, recents | Not implemented |

Before testing, check these in the first build:
- Linphone's own ringtone may play alongside `CallRinger`. If so, disable Linphone's ring in the SDK configuration.
- Registration expiry follows the router's 3600 s setting only if it is applied to the account parameters. Confirm in the SDK docs.
- Media encryption should be off (SRTP disabled). Confirm the SDK default.

Licensing: the Linphone SDK is GPL-licensed, with a commercial option from Belledonne. Publishing a public APK generally requires making the source available under GPL. This repository's source is public, so that is covered, but check the terms before distributing it elsewhere.

## SIP credentials

SIP username, password, and domain are entered manually on the setup screen. They are stored with AES-256 encryption through `EncryptedSharedPreferences`. The app does not log in to the router and does not store router credentials.

## Build and release

1. Generate the Gradle wrapper once on your computer (needs Gradle 8.7 or newer):
   `gradle wrapper --gradle-version 8.9`
2. Create a signing key and add GitHub secrets: `KEYSTORE_BASE64`, `KEY_ALIAS`, `KEYSTORE_PASSWORD`, `KEY_PASSWORD`.
3. Commit everything, including `gradlew`, `gradlew.bat`, and `gradle/wrapper/`.
4. Publish a release: `git tag v0.1.0 && git push origin v0.1.0`. The signed APK appears under Releases.

## Test checklist

- Fresh install: setup saves, app shows "Online" only after registration succeeds
- Incoming call while phone is locked: rings, full-screen call screen appears
- Volume key during ring: ringtone stops, Answer still works
- Outgoing call from keypad: two-way audio
- Wi‑Fi off then on: app re-registers within about 10 s, no repeated registration while Online
- AdGuard Private DNS (`dns.adguard-dns.com`): registration still works
- Android 14 full-screen intent permission granted and lock-screen ringing working
