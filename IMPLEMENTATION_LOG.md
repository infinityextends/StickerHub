# StickerHub Implementation Log

**Active Skills Pipeline:** `openspec` -> `ub-mode` -> `rtk-tdd` -> `openqodex` / `security-audit`
**Branch:** `feat/stickerhub-mvp` (checkpointed from `master` commit `d3b96d3`)

---

## Gate 0 — Repository Safety, Reconnaissance & Canonical Spec (`SH-SPEC-001`) [DONE]
- `python spec/generate_corpus.py` -> 12 synthetic/adversarial fixtures in `spec/test_corpus/`.
- `python spec/verify_spec.py` -> `[PASS]` (SQLite `schema_v1.sql` + `ON DELETE RESTRICT` + FTS5, JSON manifest schema, 8 error codes, 12 corpus fixtures).
- `python spec/audit_android_invariants.py` -> `[PASS]` (Zero `<uses-permission>` in `AndroidManifest.xml`, `allowBackup="false"`, `FileProvider` scoped strictly to `stickerhub/renditions/`, zero Android imports in `:core-domain`, all 8 error codes, all 14 Section 9.1 design tokens, `compileSdk = 36` / `targetSdk = 36` / `minSdk = 26`).

---

## Gates 1–7 — Android Implementation, Real-Device Verification & Full-Scale Audit [DONE]

### Toolchain Bootstrapped Locally
- Gradle 8.11.1 (`%LOCALAPPDATA%\gradle\gradle-8.11.1`) + Gradle Wrapper (`android/gradlew.bat`)
- Android SDK (`%LOCALAPPDATA%\Android\Sdk`): `cmdline-tools;latest`, `platform-tools`, `platforms;android-36`, `build-tools;36.0.0`, `build-tools;35.0.0` (JDK 17.0.13)

### Build & Test Verification (`.\gradlew.bat :core-domain:test testDebugUnitTest assembleDebug`)
- **Result:** `BUILD SUCCESSFUL` (exit code 0)
- **Debug APK Built & Installed on Physical Device (`motorola_edge_60_fusion`, Android 17 / API 37):** `android/app/build/outputs/apk/debug/app-debug.apk`
- **Test Suites Executed & Passing:**
  - `:core-domain:test` (`DomainModelsTest`)
  - `:core-data:testDebugUnitTest` (`FileStoreTest`, `StickerDatabaseTest` with `@SQLiteMode(NATIVE)`, `FtsSearchBenchmarkTest` — 10,000-sticker FTS5 search `< 100ms`, `StickerRepositoryLifecycleTest` — full CRUD, FTS5 sync, collections add/remove, orphan GC, path-traversal guard)
  - `:core-media:testDebugUnitTest` (`MediaValidatorTest` against `spec/test_corpus/`)
  - `:core-import:testDebugUnitTest` (`ZipSecurityValidatorTest` against `zip_slip.zip`, `zip_bomb.zip`, `encrypted.zip`, `valid_pack.zip`; `ImportPipelineIntegrationTest` verifying `PARTIAL` isolation, SHA-256 deduplication, `temp/` cleanup, FTS5)
  - `:core-backup:testDebugUnitTest` (`BackupRoundTripTest` verifying export + SHA-256 checksums + cross-device merge restore + tampered-ZIP rejection before DB touch)
  - `:keyboard-ime:testDebugUnitTest` (`MimeNegotiatorTest`)

### Physical Device & Feature Enhancements Verified
- **Visual QA Fixes Verified (`01_library_empty.png`, `03_settings.png`, `06_library_loaded.png`, `07_keyboard_ime.png`):**
  - Fixed `#FFFFFF` button text contrast on `#B85A3B`, `SystemBarStyle.light` status bar icons, `#F6E8E2` nav indicator pill, adaptive launcher icon (`ic_launcher`).
  - Fixed `WorkManagerInitializer` (`HiltWorkerFactory`) and `StickerInputMethodService` `SavedStateRegistryOwner` so IME Compose renders cleanly.
  - Added 1-tap Import Source Sheet (Photo Editor, Photos, Files/ZIP, WhatsApp Personal Today Only, WhatsApp All, Telegram/Share).
  - Added Sticker Studio (`StickerEditorSheet`: drag/pan, rotate `0°–360°`, scale, fill colors, cutout styles, white border, movable/inclinable text, `Pen` / `Highlighter` / `Neon` markers, EXIF orientation normalization, baseline centering, edit existing stickers).
  - Added Interactive Collections (`CollectionsScreen` detail grid + remove, toggleable `✓`/`+` collection chips in `LibraryScreen`).
  - Added `All / Recent / Favs / Anim` quick filters to `StickerInputMethodService` and `Delete All App Data` confirmation in `SettingsScreen`.

---

## Remaining Blocked / Unverified
- **iOS (`SH-IOS-*`):** **BLOCKED** — Requires macOS with Xcode 26 / iOS 26 SDK.
