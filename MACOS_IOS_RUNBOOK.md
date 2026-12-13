# StickerHub — macOS & iOS Build, Signing & Packaging Runbook

> **Repo:** `https://github.com/infinityextends/StickerHub` (branch `feat/stickerhub-mvp`)  
> **Prerequisites:** A Mac running macOS 15+, **Xcode 26** (or Xcode 16.4+ for Simulator), Homebrew, and an **Apple Developer Account** (free Apple ID works for personal iPhone sideloading; $99/yr Apple Developer Program required for TestFlight & App Store).

---

## Step 1 — Clone the Repository & Install XcodeGen
```bash
git clone https://github.com/infinityextends/StickerHub.git
cd StickerHub
git checkout feat/stickerhub-mvp
brew install xcodegen
```

---

## Step 2 — Run SwiftPM Unit Tests Locally
Verify both core iOS Swift packages (`StickerHubCore` and `StickerHubMedia`):
```bash
cd ios/Packages/StickerHubCore && swift test
cd ../StickerHubMedia && swift test
cd ../../..
```

---

## Step 3 — Generate the Xcode Project & Open in Xcode
```bash
cd ios
xcodegen generate
open StickerHub.xcodeproj
```

---

## Step 4 — Configure Signing & Shared App Group (Required for Real iPhone & Keyboard)
In Xcode, select the **StickerHub** project in the left navigator:

1. **Signing & Capabilities (`StickerHubApp` target):**
   - Select your **Team** (Apple ID / Apple Developer account).
   - Change **Bundle Identifier** if needed to a unique reverse-DNS ID (e.g., `com.<yourname>.stickerhub.app`).
   - Click **+ Capability** → add **App Groups** → check/add `group.com.stickerhub.app` (if you changed the bundle ID, also update `FileStore.appGroupId` in `ios/Packages/StickerHubCore/Sources/StickerHubCore/FileStore.swift` to match).

2. **Signing & Capabilities (`StickerHubKeyboard` target):**
   - Select the **same Team**.
   - Ensure **Bundle Identifier** is prefixed by the parent app's ID: `com.<yourname>.stickerhub.app.keyboard`.
   - Click **+ Capability** → add **App Groups** → select the **exact same App Group** (`group.com.stickerhub.app`).

3. **Verify `Info.plist` & Privacy Manifest:**
   - `ios/StickerHubKeyboard/Info.plist` already has `RequestsOpenAccess = YES` (required so `UIPasteboard.general` works when Full Access is granted).
   - `ios/StickerHubApp/PrivacyInfo.xcprivacy` declares zero tracking and zero collected data.

---

## Step 5 — Run on iOS Simulator or Physical iPhone
1. **iOS Simulator (Quick Verification):**
   - Select scheme **StickerHubApp** → destination **iPhone 16 (iOS 26/18)** → press **Cmd + R** (or CLI):
     ```bash
     xcodebuild build -project StickerHub.xcodeproj -scheme StickerHubApp -destination 'platform=iOS Simulator,name=iPhone 16'
     ```
2. **Physical iPhone (via USB):**
   - Connect iPhone → Trust computer → enable **Developer Mode** on iPhone (**Settings → Privacy & Security → Developer Mode**).
   - Select your iPhone as the run destination → **Cmd + R**.
   - On iPhone: **Settings → General → Keyboard → Keyboards → Add New Keyboard → StickerHub** → tap **StickerHub** → toggle **Allow Full Access** ON (only needed for clipboard copy; zero network/keystroke logging).
   - Open WhatsApp / Telegram / Instagram / iMessage → switch to **StickerHub** keyboard via the Globe key → tap a sticker → tap the message box → **Paste**.

---

## Step 6 — Package an `.ipa` / Upload to TestFlight & App Store
1. Select destination **Any iOS Device (arm64)**.
2. In Xcode menu: **Product → Archive**.
3. When the **Organizer** window opens, click **Distribute App**:
   - **TestFlight & App Store:** Uploads directly to App Store Connect (invite testers or submit for App Review).
   - **Ad Hoc / Development `.ipa`:** Exports a signed `.ipa` file you can install via Apple Configurator / Finder onto registered test iPhones.

---

## Step 7 — Cross-Platform Backup Verification (Android ↔ iOS)
1. On Android StickerHub: **Settings → Export ZIP** (`stickerhub-backup.zip`).
2. AirDrop / send `stickerhub-backup.zip` to your iPhone Files app.
3. Import into iOS StickerHub and verify 100% SHA-256 checksum match, packs, and collections.
