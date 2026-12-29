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
| Home / Contacts / Keypad tabs, recents | Built |

Before testing, check these in the first build:
- Linphone's own ringtone may play alongside `CallRinger`. If so, disable Linphone's ring in the SDK configuration.
- Registration expiry follows the router's 3600 s setting only if it is applied to the account parameters. Confirm in the SDK docs.
- Media encryption should be off (SRTP disabled). Confirm the SDK default.

Licensing: the Linphone SDK is GPL-licensed, with a commercial option from Belledonne. Publishing a public APK generally requires making the source available under GPL. This repository's source is public, so that is covered, but check the terms before distributing it elsewhere.

## SIP credentials

SIP username, password, and domain are entered manually on the setup screen. They are stored with AES-256 encryption through `EncryptedSharedPreferences`. The app does not log in to the router and does not store router credentials.

## Build and release

1. No wrapper is needed. The workflow installs Gradle 8.9 itself.
2. Create a signing key and add GitHub secrets: `KEYSTORE_BASE64`, `KEY_ALIAS`, `KEYSTORE_PASSWORD`, `KEY_PASSWORD`.
3. Commit everything.
4. Publish a release: `git tag v0.1.0 && git push origin v0.1.0`. The signed APK appears under Releases.

## Test checklist

- Fresh install: setup saves, app shows "Online" only after registration succeeds
- Incoming call while phone is locked: rings, full-screen call screen appears
- Volume key during ring: ringtone stops, Answer still works
- Outgoing call from keypad: two-way audio
- Wi‑Fi off then on: app re-registers within about 10 s, no repeated registration while Online
- AdGuard Private DNS (`dns.adguard-dns.com`): registration still works
- Android 14 full-screen intent permission granted and lock-screen ringing working

## Contacts and favorites

- Reads real contacts (name, number, photo) with `READ_CONTACTS`, and the system call log with `READ_CALL_LOG`.
- AirFiber calls never appear in the system call log (SIP doesn't use the cellular radio), so recents merge `CallHistory` (this app's own calls) with the system log.
- Favorites are chosen by hand from contacts and stored locally; tapping a favorite or a recent calls them directly.
- The list refreshes automatically when contacts or the call log change on the device.

## What "automatic" credentials would need

Your router's local self-service page (seen at `jiofiber.local.html` / `192.168.31.1`) can issue SIP credentials itself, with an OTP step for permanent registration. This app does not call that page automatically, because the exact request format isn't known here. To add it, capture the real HTTP requests your phone sends during that flow (e.g. with an HTTP debugging proxy) and provide them; the app can then be made to call your own router's local page directly, without touching any other app's login.

## Why the APK was so big, and what changed

Two things made it large:

1. **Native libraries for 4 CPU architectures.** The Linphone SDK bundles separate native code for `arm64-v8a`, `armeabi-v7a`, `x86`, and `x86_64`, but a real phone only ever uses one. `app/build.gradle.kts` now restricts the build to `arm64-v8a`, which covers virtually every Android phone sold in the last several years. This alone should cut the APK to roughly a quarter of its previous size.
2. **No shrinking on release builds.** `isMinifyEnabled` was `false`, so every unused icon and class shipped in the APK untouched. It's now `true`, with `isShrinkResources = true` and a `proguard-rules.pro` that keeps Linphone's classes intact (they're called from native code, so R8 can't see those references on its own).

If you ever need to install on an older or x86 device (an emulator, for instance), add its ABI back to the `abiFilters` list.

## If the app still closes right after opening

The most likely cause was the SIP calls in `LinphoneSipEngine.kt` — written from the Linphone documentation, not verified against the real library, and they run automatically a few seconds after launch (the Wi-Fi watchdog's first tick). If any method name in there doesn't match the actual SDK, it used to throw and close the whole app.

That failure is now caught: a crash inside the SIP engine sets status to "Not connected" instead of killing the process. If the app still closes, the crash is somewhere else, and the exact text under `adb logcat -d | grep -A 20 "FATAL EXCEPTION"` is what's needed to find it — `Log.e("CallService", ...)` will also have written the SIP-specific errors to logcat even without a crash.

## v0.2.0 hardening pass

Two startup-time crash risks, fixed without needing a log file:

- `SipCredentialStore` now falls back to plain app-private storage if `EncryptedSharedPreferences` fails to initialize (a known issue with the Android Keystore on some devices), instead of throwing on startup.
- `CallService.onCreate` no longer lets a failure in the notification channel, the foreground-service start, or the SIP listener setup bring down the whole service.

These are defensive fixes, not confirmed root causes — I have not seen an actual crash log from this app. If it still closes after this build, the real fix needs the output of:
```
adb logcat -d | grep -A 20 "FATAL EXCEPTION"
```
