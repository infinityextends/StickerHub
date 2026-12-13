# StickerHub Implementation Log

**Active Skills Pipeline:** `openspec` -> `ub-mode` -> `rtk-tdd` -> `openqodex` / `security-audit`
**Branch:** `feat/stickerhub-mvp` (checkpointed from `master` commit `d3b96d3`)

---

## Gate 0 — Repository Safety, Reconnaissance & Canonical Spec (`SH-SPEC-001`) [DONE]
- `python spec/generate_corpus.py` -> 12 synthetic/adversarial fixtures in `spec/test_corpus/`.
- `python spec/verify_spec.py` -> `[PASS]` (SQLite `schema_v1.sql` + `ON DELETE RESTRICT` + FTS5, JSON manifest schema, 8 error codes, 12 corpus fixtures).
- `python spec/audit_android_invariants.py` -> `[PASS]` (Zero `<uses-permission>` in `AndroidManifest.xml`, `allowBackup="false"`, `FileProvider` scoped strictly to `stickerhub/renditions/`, zero Android imports in `:core-domain`, all 8 error codes, all 14 Section 9.1 design tokens, `compileSdk = 36` / `targetSdk = 36` / `minSdk = 26`).

---

## Gates 1–7 — Android Toolchain Unblocked, Built & Verified [DONE]

### Toolchain Bootstrapped Locally
- Gradle 8.11.1 (`%LOCALAPPDATA%\gradle\gradle-8.11.1`) + Gradle Wrapper (`android/gradlew.bat`)
- Android SDK (`%LOCALAPPDATA%\Android\Sdk`): `cmdline-tools;latest`, `platform-tools`, `platforms;android-36`, `build-tools;36.0.0`, `build-tools;35.0.0` (JDK 17.0.13)

### Build & Test Verification (`.\gradlew.bat :core-domain:test testDebugUnitTest assembleDebug`)
- **Result:** `BUILD SUCCESSFUL in 1m 52s` (357 actionable tasks, exit code 0)
- **Debug APK Built:** `android/app/build/outputs/apk/debug/app-debug.apk` (18,364,407 bytes)
- **Test Suites Executed & Passing:**
  - `:core-domain:test` (`DomainModelsTest`)
  - `:core-data:testDebugUnitTest` (`FileStoreTest`, `StickerDatabaseTest` with `@SQLiteMode(NATIVE)`, `FtsSearchBenchmarkTest` — 10,000-sticker FTS5 search < 100ms)
  - `:core-media:testDebugUnitTest` (`MediaValidatorTest` against `spec/test_corpus/`)
  - `:core-import:testDebugUnitTest` (`ZipSecurityValidatorTest` against `zip_slip.zip`, `zip_bomb.zip`, `encrypted.zip`, `valid_pack.zip`; `ImportPipelineIntegrationTest` verifying `PARTIAL` isolation, SHA-256 deduplication, `temp/` cleanup, FTS5)
  - `:core-backup:testDebugUnitTest` (`BackupRoundTripTest` verifying export + SHA-256 checksums + cross-device merge restore with `@SQLiteMode(NATIVE)`)
  - `:keyboard-ime:testDebugUnitTest` (`MimeNegotiatorTest`)

---

## Remaining Blocked / Unverified (Requires User Hardware)
1. **Physical Android Device / Emulator IME Matrix (`SH-AND-KB-001`):** No physical Android device attached (`adb devices` empty) and no emulator system image installed. Real-app `commitContent` & Share fallback in WhatsApp, Telegram, Instagram, and Google Messages are **BLOCKED / UNVERIFIED**.
2. **Visual QA Screenshots (`SH-AND-UX-001`):** Compose UI screenshot runner (Paparazzi/Roborazzi) or device/emulator screenshot capture not yet executed.
3. **iOS (`SH-IOS-*`):** **BLOCKED** — Requires macOS with Xcode 26 / iOS 26 SDK.
