# MSUI Mobile

A minimalist, text-first, privacy-first Android launcher engineered with **Kotlin + Jetpack Compose** and a **pure-Rust core (`cdylib` via JNI)**, targeting the **Samsung Galaxy S23 Plus (SM-S916B/DS, Android 16 / One UI 8)** and ARM64 devices running Android 10 (API 29)+.

## Status & Verification

| Component | Status | Verified |
|---|---|---|
| Rust workspace (`msui-mobile-core`) | Implemented | Compiled & `cargo test` passed (10/10 tests) |
| Rust JNI bridge (`msui-mobile-jni`) | Implemented | Compiled (`cdylib` + `rlib`) offline with `cargo build` / `cargo check` |
| Android Gradle/Kotlin/Compose app | Implemented | **Not yet Gradle-compiled** (JDK, Android SDK, NDK, and `cargo-ndk` are not installed on this host) |
| On-device S23+ testing & benchmarking | Pending | Requires built APK + adb install |

## Project Structure

```text
msui-mobile/
├── Cargo.toml                     # Rust workspace (resolver 3, edition 2024)
├── config/default-config.json     # Documented default JSON config
├── docs/
│   ├── ARCHITECTURE.md            # Strict Kotlin/Rust boundary & JNI contract
│   ├── CONFIGURATION.md           # JSON config schema & validation rules
│   └── BENCHMARKING.md            # adb measurement methodology vs One UI Home
├── scripts/build-android.sh       # End-to-end Rust arm64-v8a + Gradle build
├── crates/
│   ├── msui-mobile-core/          # Pure Rust portable business logic + unit tests
│   └── msui-mobile-jni/           # Thin cdylib JNI bridge (zero Android framework calls)
└── android/                       # Gradle Kotlin DSL Android application
    └── app/src/main/kotlin/dev/msui/mobile/
        ├── MainActivity.kt        # SingleTask HOME activity (time-tick only while started)
        ├── core/                  # NativeCore JNI facade & kotlinx.serialization DTOs
        ├── data/                  # PackageManager, DataStore, on-demand UsageStatsManager
        ├── system/                # GestureEngine, SystemActions, optional force-lock DeviceAdmin
        ├── wellbeing/             # Focus evaluation & duration formatting
        ├── widgets/               # Optional Phase 6 extension interfaces
        └── ui/                    # Pure AMOLED Compose screens & components
```

## Prerequisites (To Build the APK)

1. **JDK 17** (`java` / `javac` on `PATH`)
2. **Android SDK** (`platform-tools`, `build-tools`, `platforms;android-36`) and **NDK** (r27+)
3. **Rust ARM64 target & `cargo-ndk`**:
   ```bash
   rustup target add aarch64-linux-android
   cargo install cargo-ndk
   ```
4. Set `ANDROID_HOME` / `ANDROID_NDK_HOME` (or `android/local.properties`).
5. Generate Gradle wrapper inside `android/` if not present (`gradle wrapper --gradle-version 8.11.1`).

## Build & Test

### Option A — Zero-RAM Cloud Build (Recommended for 7–8 GB RAM laptops)
Do **not** run an Android emulator. Push this repo to GitHub and trigger the included [build.yml](.github/workflows/build.yml) workflow. It installs JDK 17, Android SDK/NDK, and `cargo-ndk` on GitHub's cloud runner, runs `cargo test`, builds `libmsui_mobile_jni.so` (`arm64-v8a`) + `app-debug.apk`, and uploads the APK as a downloadable artifact.

Then install directly onto your physical Samsung Galaxy S23 Plus:
```bash
adb install -r app-debug.apk
```

### Option B — Local Rust Tests (lightweight, no JDK/SDK needed)
```bash
cargo test -p msui-mobile-core
```

### Option C — Local Low-RAM APK Build (no emulator, CLI only)
[android/gradle.properties](android/gradle.properties) is pre-tuned for ~7 GB RAM (`-Xmx768m`, Kotlin daemon `-Xmx512m`, `--no-daemon`, no parallel workers). Keep browsers closed during the first Gradle compile:
```bash
chmod +x scripts/build-android.sh
./scripts/build-android.sh debug
```

### Install on Samsung Galaxy S23 Plus
```bash
adb install -r android/app/build/outputs/apk/debug/app-debug.apk
```
Then open **Settings → Apps → Choose default apps → Home app → MSUI**.

## Rollback to Samsung One UI Home

1. Open **Settings → Apps → Choose default apps → Home app** and select **One UI Home**.
2. If you enabled optional double-tap screen-lock admin, first disable **MSUI** under **Settings → Security and privacy → More security settings → Device admin apps**.
3. Uninstall MSUI:
   ```bash
   adb uninstall dev.msui.mobile.debug   # or dev.msui.mobile for release
   ```

## Privacy & Battery Principles

- Zero analytics, ads, trackers, or network permissions (`INTERNET` is not declared).
- Zero permanent background services or polling loops.
- Clock updates via `ACTION_TIME_TICK` registered strictly between `onStart()` and `onStop()`.
- App catalog refreshes via event-driven package broadcasts (`PACKAGE_ADDED/REMOVED/CHANGED/REPLACED`).
- `UsageStatsManager` is queried strictly on-demand when opening Digital Wellbeing with user-granted permission.
- No `AccessibilityService` is used for screen lock or gestures.
- Hiding an app hides it inside **MSUI only**; it remains installed and visible in Android and other launchers.
