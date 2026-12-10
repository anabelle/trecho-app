# Trecho for iOS — Research, Architecture & Zero-Mac TestFlight Plan

> **Goal:** Ship a real, shareable Trecho iOS app to 3 friends via TestFlight as fast as possible — built and signed from Linux + GitHub Actions (`macos-latest`), with zero Mac required, while keeping Trecho's soul (daily 2.5D illustrated trail, calm pause with agency, 100% offline, zero accounts).

---

## 1. Verified Research: How iOS App Pausing Actually Works (2025–2026)

### The two iOS mechanisms compared

| Dimension | **A. Shortcuts Automation + `AppIntents`** *(one sec, ScreenZen)* | **B. Apple Screen Time API (`FamilyControls` + `ManagedSettings`)** *(Opal, StepLock, Steppin, Jomo)* |
|---|---|---|
| **Apple entitlement wait** | **None (0 days).** Ships to TestFlight immediately. | **2–12 weeks** manual review for `com.apple.developer.family-controls` (Distribution). Separate approval required for **every** target & extension bundle ID (`Main`, `ShieldConfiguration`, `ShieldAction`, `DeviceActivityMonitor`). |
| **Pause screen visuals** | **Full SwiftUI app UI:** Trecho's 2.5D illustrated trail, daily scene, breathing circle, huge "Go back" button, haptics. | **Severely restricted:** `ShieldConfigurationDataSource` only returns a static data payload (1 icon, title, subtitle, 2 buttons). **No custom SwiftUI views, no animations, no breathing timer.** |
| **User setup** | 1-time 30-second Shortcuts Personal Automation ("When [Instagram, TikTok…] is opened → Run *Check Trecho Pause*", *Run Immediately*). | Native `FamilyActivityPicker` inside the app (zero Shortcuts setup). |
| **Background step unlock** | **Checked live on every app open** inside the `AppIntent` (`CMPedometer` queries Apple's M-series motion coprocessor directly — always up to date, zero background daemon needed!). | Hard: `ManagedSettingsStore` shields stay up until background code removes them. Requires `HealthKit` `HKObserverQuery` / `BGAppRefreshTask` + App Group sync + `DeviceActivityMonitor` (strict tiny Jetsam memory budgets). |
| **Known iOS bugs & traps** | **Infinite loop trap** if the app blindly opens itself or redirects back without a grace token. **Solved cleanly** with `AppIntents` `.foreground(.dynamic)` + a background check before foregrounding. | **Token regeneration bug (`FB14082790`)**: iOS silently invalidates opaque `ApplicationToken`s, causing shields to stop working silently. **ShieldAction drop bug**: button taps sometimes drop silently. |
| **Distribution to 3 friends** | **Today** (TestFlight Internal Testing = 0-minute Apple review; External Testing = 6–24h). | Blocked for **2–12 weeks** waiting on Apple's entitlement team. |

### Verdict: Two-Phase Strategy
1. **Phase 1 (Now — ships to 3 friends immediately):** **Shortcuts Automation + `AppIntents` + `CMPedometer`**.
   - Delivers **100% of Trecho's visual & behavioral design** (including the PNAS 2023 *one sec* findings: big primary "Go back" exit button + 10s breathing pause before entering).
   - Zero restricted entitlements, zero 2–12 week wait, zero Jetsam extension crashes, zero background battery drain.
   - Works on any iPhone (iOS 17+) without Apple Watch, with 100% offline `CMPedometer` (7-day hardware motion coprocessor history).
2. **Phase 2 (Optional upgrade — apply on Day 1, ship when Apple approves):**
   - Submit the `FamilyControls (Distribution)` request to Apple on Day 1 for all bundle IDs (`org.trecho.app`, `org.trecho.app.shield-config`, `org.trecho.app.shield-action`, `org.trecho.app.device-activity`).
   - Once approved (2–12 weeks later), add Screen Time API as an optional "Automatic Shield" mode alongside Shortcuts mode, backed by `HealthKit` `HKObserverQuery` for Apple Watch + background unlocking.

---

## 2. Deep Technical Decisions & Pitfall Prevention

### 2.1 Breaking the Shortcuts Infinite Loop (`AppIntents`)
When a user creates a Personal Automation:
- **Trigger:** When `[Instagram, TikTok, X, YouTube, Reddit…]` is opened → **Run Immediately** (Notify When Run = OFF).
- **Action:** `Check Trecho Pause` (provided by Trecho via `AppIntents`).

How `CheckTrechoPauseIntent` avoids any flash or infinite loop:
1. Uses `static var supportedModes: IntentModes = .foreground(.dynamic)` (iOS 18+, with `openAppWhenRun = false` fallback on iOS 17).
2. Runs **silently in the background** first:
   - Reads today's steps directly from `CMPedometer.queryPedometerData(from: logicalDayStart, to: now)`.
   - Checks `TrechoStore` state in `UserDefaults`:
     - Is `isRestDayToday == true`? → **Return immediately in background** (user stays in Instagram, zero flash).
     - Is `stepsToday >= dailyGoal`? → **Return immediately in background**.
     - Is there an active **emergency/grace pass** (`expiresAt > now`) for this app (or global)? → **Return immediately in background** (this is what prevents the infinite loop when Trecho hands the user back to Instagram!).
3. Only if the user **still needs to walk** and has **no active pass**:
   - Persists `pendingPauseAppId` + timestamp.
   - Transitions Trecho to the foreground (`continueInForeground()` / opens Pause Screen).
4. On Trecho's Pause Screen:
   - **Primary action (large, easy — PNAS 2023 #1 lever):** *"Go back"* → increments local `returnedCount` in today's diary and dismisses to Trecho Home (or user swipes Home).
   - **Secondary action (smaller, deliberate):** *"I need a moment"* → 10-second breathing circle (configurable 5s / 10s) → pick 5 / 10 / 15 min + optional note → writes `ActiveEmergency(expiresAt: now + duration)` → opens the target app via its URL scheme (`instagram://`, `snssdk1233://`, `twitter://`, `youtube://`, `reddit://`, `fb://`, `barcelona://`, etc.) or shows a calm confirmation if the app has no public URL scheme. Because the pass is active, the Shortcuts trigger fires silently in the background and lets the app open cleanly with **zero loop**.

### 2.2 Step Counting: `CMPedometer` First, Optional `HealthKit` Later
- **Primary (`CMPedometer`):** Built into every iPhone's motion coprocessor (stores 7 days of step data automatically, even when Trecho is closed/killed). Requires only `NSMotionUsageDescription` in `Info.plist` — **zero special capabilities or entitlements**.
- **Logical day reset hour (0..6, default 4:00 AM):** `CMPedometer.queryPedometerData(from: logicalDayStart, to: Date())` gives exact steps since 4:00 AM local time — even cleaner than Android's reboot-delta math!
- **Live updates while Trecho is open:** `CMPedometer.startUpdates(from: logicalDayStart)` streams live step increments so the walker moves along the trail in real time.
- **Future enhancement:** Optional `HealthKit` read (`HKQuantityType(.stepCount)`) for Apple Watch wearers who leave their iPhone on a desk.

### 2.3 Shared Soul with Android Trecho
The iOS app reuses Trecho's exact design system and deterministic engines:
- **Exact domain parity:** `DailySceneEngine` (SplitMix64 hash of local date → identical daily biome/palette/outfit/details on Android and iOS!), `CelestialCalculator` (offline synodic moon phase + wall-clock time-of-day), `LogicalDayClock`, `StreakEvaluator` (7-day gentle nudge).
- **Exact visual assets:** All 15 `z_*.webp` illustrations (4 biomes × portrait/wide + 5 walker outfits + foreground frames) and 4 `.ttf` fonts (`Bricolage Grotesque`, `Newsreader`, `Newsreader Italic`, `DM Sans`) bundled directly in `ios/Trecho/Resources/`.
- **Exact color palette:** Raw cotton paper (`#F6F2EA`), sumi ink (`#1D201D`), pine ink (`#2B4C3F`), warm ochre (`#C67A3E`), plus full dark mode (`#131513` night wash).
- **100% offline & zero tracking:** Zero network calls, zero analytics SDKs, zero accounts, zero cloud sync.
- **Bilingual EN / ES** out of the box (`en.lproj` + `es.lproj`), ready to expand to all 13 Trecho languages.

---

## 3. Zero-Mac Build & TestFlight Distribution Plan (Linux + GitHub Actions)

### Why TestFlight Internal Testing is perfect for 3 friends
- **Internal Testing** supports up to **100 testers**, requires **0 minutes of Apple App Review** (live ~10–15 min after upload finishes processing), and works via a simple TestFlight invite email.
- You just add your 3 friends in **App Store Connect → Users and Access** (e.g. *Marketing* or *Developer* role, no access to certs/finance) and add them to an Internal Testing group.
- *(Alternatively, **External Testing** gives a public invite link without adding them to your team, after a 1-time 6–24h Beta App Review.)*

### One-Time Setup Checklist (~15 minutes, 0 Mac needed)
1. **Apple Developer Program (\$99/year):** Enroll at [developer.apple.com](https://developer.apple.com/programs/). Note your 10-character **Team ID**.
2. **Create App ID & App Record:**
   - Developer Portal → Identifiers → `+` → App ID → Bundle ID: `org.trecho.app` (or your chosen bundle ID).
   - App Store Connect → Apps → `+` → New App → iOS, name `Trecho`, Bundle ID `org.trecho.app`, SKU `trecho-ios`.
3. **Create Distribution Certificate `.p12` on Linux** (using `ios/scripts/setup-signing-linux.sh`):
   - Generates `dist.key` + `dist.certSigningRequest` with OpenSSL.
   - Upload CSR at Developer Portal → Certificates → `+` → **Apple Distribution** → download `distribution.cer`.
   - Script converts `.cer` + `.key` into `distribution.p12` using **`openssl pkcs12 -export -legacy`** (critical: OpenSSL 3's default AES-256 fails macOS `security import` with `MAC verification failed` without `-legacy`!).
   - Outputs `IOS_CERTIFICATE_BASE64`.
4. **Create App Store Connect API Key:**
   - App Store Connect → Users and Access → Integrations → App Store Connect API → `+` (Role: **App Manager** or **Admin**).
   - Download `AuthKey_XXXXXXXXXX.p8` (one-time download!), copy **Key ID** and **Issuer ID**.
5. **Add 6 GitHub Repository Secrets** (`Settings → Secrets and variables → Actions`):
   - `APPLE_TEAM_ID`
   - `IOS_CERTIFICATE_BASE64`
   - `IOS_CERTIFICATE_PASSWORD`
   - `APPSTORE_API_KEY_ID`
   - `APPSTORE_ISSUER_ID`
   - `APPSTORE_API_PRIVATE_KEY` (full `.p8` file contents)
6. **Run the GitHub Actions workflow:**
   - Push to GitHub → `ios-ci.yml` automatically builds & runs Swift unit tests on `macos-latest`.
   - Trigger `Build & Upload to TestFlight` (`ios-testflight.yml`) → `xcodebuild archive -allowProvisioningUpdates` automatically fetches/creates the provisioning profile via your API key, signs the `.ipa`, and uploads it straight to TestFlight!

---

## 4. Architecture Map (`ios/`)

```text
ios/
├── project.yml                         # XcodeGen project definition (no fragile .pbxproj)
├── ExportOptions.plist                 # App Store / TestFlight export template
├── scripts/
│   └── setup-signing-linux.sh          # Zero-Mac OpenSSL CSR + -legacy .p12 helper
├── Trecho/
│   ├── Info.plist                      # Custom fonts, NSMotionUsageDescription, URL scheme
│   ├── TrechoApp.swift                 # App entry point, scene phase sync, deep links
│   ├── Domain/
│   │   ├── Models.swift                # TrechoState, DailyRecord, EmergencyUnlock, AppCatalog
│   │   ├── LogicalDayClock.swift       # Reset-hour aware logical date (0..6 AM)
│   │   ├── CelestialCalculator.swift   # Offline synodic moon phase & time-of-day
│   │   ├── DailySceneEngine.swift      # SplitMix64 deterministic daily landscape composer
│   │   └── StreakEvaluator.swift       # 7-day gentle walk-goal nudge
│   ├── Services/
│   │   ├── TrechoStore.swift           # Local JSON store + shared state for AppIntents
│   │   ├── StepCounterService.swift    # CMPedometer historical query + live updates
│   │   └── PauseAppIntent.swift        # AppIntents: CheckTrechoPauseIntent + QuickStatusIntent
│   ├── UI/
│   │   ├── Theme/TrechoTheme.swift     # Paper/Sumi/Pine/Ochre colors & custom typography
│   │   ├── Components/
│   │   │   ├── TrailSceneView.swift    # 2.5D illustrated trail, daily palette, moon/particles
│   │   │   └── CommonComponents.swift  # Hard-shadow chips, status pills, walk goal picker
│   │   └── Screens/
│   │       ├── OnboardingView.swift    # 4-step calm onboarding + Shortcuts setup
│   │       ├── HomeView.swift          # Main trail, progress, week strip, rest day, streak
│   │       ├── PauseOverlayView.swift  # PNAS-tuned pause screen + 10s breath + handoff
│   │       ├── AppsSetupView.swift     # Curated app list + guided Shortcuts Automation setup
│   │       ├── DiaryView.swift         # 30-day walk diary with daily scene cards
│   │       └── SettingsView.swift      # Goal, reset hour, breath time, debug tools, privacy
│   └── Resources/
│       ├── Assets.xcassets/            # AppIcon + accent color
│       ├── Art/                        # 15 z_*.webp illustrations from Android
│       ├── Fonts/                      # Bricolage Grotesque, Newsreader, DM Sans (.ttf)
│       ├── en.lproj/Localizable.strings
│       └── es.lproj/Localizable.strings
└── TrechoTests/
    └── DomainLogicTests.swift          # XCTest suite run on macos-latest CI
```
