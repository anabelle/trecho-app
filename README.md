# Trecho

**Walk first. Unlock your apps.**

Pick apps like Instagram, TikTok or YouTube. Trecho pauses them until you finish a short walk each day. Calls, texts and maps always stay open.

- No internet permission: nothing leaves your phone. No account, no ads, no tracking.
- Counts steps by itself with the phone's step counter.
- Rest days, and a 10-second breath to open an app early for 5 or 15 minutes.
- Android 10+ · 13 languages.

Website: <https://trecho.heyanabelle.com> · Privacy policy: <https://trecho.heyanabelle.com/privacy.html>

## Install

- **Obtainium:** add `https://github.com/anabelle/trecho-app` and it will follow new releases.
- **APK:** download it from [Releases](https://github.com/anabelle/trecho-app/releases) or from the website.

## Build

Requires JDK 17 or newer (21 recommended) and the Android SDK (platform 36).

```sh
./gradlew assembleUsageRelease   # app/build/outputs/apk/usage/release/
./gradlew testUsageDebugUnitTest
```

Two flavors share the same app id:

| Flavor | How it notices a paused app | Notes |
|---|---|---|
| `usage` (default) | Usage access + display over other apps | The one we ship. |
| `accessibility` | Accessibility service | Reacts instantly, but Android blocks it for apps installed outside an app store. |

Release signing is read from a properties file outside the repo (`TRECHO_KEYSTORE_PROPS`); without it you get an unsigned release build.

The iOS version lives in `ios/` (SwiftUI, generated with XcodeGen).

## License

Trecho is free software under the [GNU GPL v3](LICENSE). Bundled fonts (Newsreader, DM Sans, Bricolage Grotesque) are under the SIL Open Font License 1.1; see [`licenses/`](licenses/).
