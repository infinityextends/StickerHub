# StickerHub — Implementation-Ready Product, Architecture, Security & UX Plan

> **Tagline:** Every sticker. One library. Anywhere.  
> **Product Principle:** Import once, organise once, find instantly, and use across compatible apps with the best delivery method each platform permits.  
> **Document Role:** Single source of truth for a coding agent to execute StickerHub milestone by milestone without inventing APIs, schemas, security controls, or UX contracts.  
> **Plan Date:** December 13, 2026 | **Status:** Planning Complete — Ready for Gate 0 Execution (No application code written yet).

---

## Table of Contents

1. [Product Summary, Goals & Non-Goals](#1-product-summary-goals--non-goals)
2. [Executive Architecture Decision & Rationale](#2-executive-architecture-decision--rationale)
3. [Source Blueprint Assessment](#3-source-blueprint-assessment)
4. [Assumptions, Constraints, Open Questions & Decision Log](#4-assumptions-constraints-open-questions--decision-log)
5. [Research Methodology, Evidence Ledger & Confidence](#5-research-methodology-evidence-ledger--confidence)
6. [Current Platform, API & Store Compatibility Matrix](#6-current-platform-api--store-compatibility-matrix)
7. [Product Requirements, Personas & End-to-End User Journeys](#7-product-requirements-personas--end-to-end-user-journeys)
8. [Feature Scope, Platform Matrix & MVP/V1/V2 Boundaries](#8-feature-scope-platform-matrix--mvpv1v2-boundaries)
9. [UI/UX Design System (Warm Light-First, Claude-Inspired Clarity)](#9-uiux-design-system-warm-light-first-claude-inspired-clarity)
10. [System Context, Container/Component & Data-Flow Diagrams](#10-system-context-containercomponent--data-flow-diagrams)
11. [Technology Stack Matrix, Versioning & Licence Policy](#11-technology-stack-matrix-versioning--licence-policy)
12. [Repository Structure & Module Responsibilities](#12-repository-structure--module-responsibilities)
13. [Architecture Rules, Interfaces & Lifecycle](#13-architecture-rules-interfaces--lifecycle)
14. [Domain Model, SQL Schema, Indexes & Migration Plan](#14-domain-model-sql-schema-indexes--migration-plan)
15. [File & Storage Layout, Asset Identity & Safe Cleanup](#15-file--storage-layout-asset-identity--safe-cleanup)
16. [Import Adapters & End-to-End Import State Machine](#16-import-adapters--end-to-end-import-state-machine)
17. [Media Format Support & Processing/Conversion Pipeline](#17-media-format-support--processingconversion-pipeline)
18. [Android App & Keyboard Implementation Plan](#18-android-app--keyboard-implementation-plan)
19. [iOS App & Keyboard-Extension Implementation Plan](#19-ios-app--keyboard-extension-implementation-plan)
20. [WhatsApp, Telegram, Instagram & Destination Feasibility Matrix](#20-whatsapp-telegram-instagram--destination-feasibility-matrix)
21. [Search, Collections, Duplicates & Optional Smart Features](#21-search-collections-duplicates--optional-smart-features)
22. [Backup, Restore & Cross-Platform Archive Specification](#22-backup-restore--cross-platform-archive-specification)
23. [Security Threat Model, Privacy Inventory & Compliance Plan](#23-security-threat-model-privacy-inventory--compliance-plan)
24. [Performance, Reliability Budgets & 100k+ Scale Model](#24-performance-reliability-budgets--100k-scale-model)
25. [Testing Strategy, Shared Test Corpus, Visual QA & Device Matrix](#25-testing-strategy-shared-test-corpus-visual-qa--device-matrix)
26. [CI/CD, Supply Chain, Release & Operational Runbooks](#26-cicd-supply-chain-release--operational-runbooks)
27. [Detailed Implementation Roadmap & Dependency Graph](#27-detailed-implementation-roadmap--dependency-graph)
28. [Work Breakdown Structure (WBS) & Task-Level Acceptance Criteria](#28-work-breakdown-structure-wbs--task-level-acceptance-criteria)
29. [Coding-Agent Execution Prompt & Gated Implementation Protocol](#29-coding-agent-execution-prompt--gated-implementation-protocol)
30. [Risk Register](#30-risk-register)
31. [Definition of Done, Launch Gates & Post-Launch Checklist](#31-definition-of-done-launch-gates--post-launch-checklist)
32. [Full References, Source Inventory & QA Verifier Audit](#32-full-references-source-inventory--qa-verifier-audit)

---

## 1. Product Summary, Goals & Non-Goals

**StickerHub** is a local-first, privacy-respecting personal sticker manager and cross-app sticker utility for Android and iOS. It consolidates user-owned stickers from supported sources into one searchable, portable library and delivers them into messaging apps using the highest-fidelity mechanism each OS and receiving app permits.

### Core Goals
1. **Unified Personal Library:** One local library with source provenance, packs, favourites, collections, tags, recents, and fast offline search.
2. **Zero-Data-Loss Integrity:** Immutable original assets, atomic staging, SHA-256 content addressing, transactional SQLite writes, and non-destructive backup/restore.
3. **Platform-Honest Delivery:** Direct rich-content insertion on Android where the focused editor accepts the MIME type (with share-sheet fallback); conventional text keyboard + clipboard copy/paste workflow on iOS (with main-app share fallback).
4. **Zero-Backend MVP:** 100% of MVP features run offline on-device with no accounts, no cloud storage, no telemetry, and $0/month server operating cost.
5. **Calm, Light-First UX:** A warm, uncluttered, high-contrast light interface where sticker artwork provides the colour and personality.

### Explicit Non-Goals (MVP / V1)
- No social sticker marketplace, public discovery feed, or user accounts.
- No mandatory cloud sync or remote AI inference.
- No private-app database scraping (e.g., reading WhatsApp's private internal storage) or Accessibility Service automation.
- No false promises of native sticker-tray injection into Instagram or apps without official third-party pack APIs.
- No automatic message sending; the user always reviews and sends in the host app.

---

## 2. Executive Architecture Decision & Rationale

| Decision Area | Final Choice | Status | Rationale |
|---|---|---|---|
| **App Architecture** | Two native modular monoliths (Android + iOS) sharing a canonical specification, archive schema, and media test corpus | **Recommended** | Core complexity lives in `InputMethodService`, `UIInputViewController`, App Groups, `FileProvider`, and native media decoders. Cross-platform UI frameworks (Flutter/RN) still require full native keyboard/extension implementations and increase extension memory overhead. |
| **Android Stack** | Kotlin, Jetpack Compose, Room (SQLite), Hilt, WorkManager, Coil, `InputMethodService` | **Verified / Recommended** | First-class support for Android 16 (API 36), SAF, Photo Picker, `InputConnectionCompat.commitContent`, and scoped `FileProvider`. |
| **iOS Stack** | Swift, SwiftUI (Main App), UIKit (`UIInputViewController` Keyboard Extension), GRDB.swift (SQLite), App Groups | **Verified / Recommended** | Required for Xcode 26 / iOS 26 SDK compliance. UIKit keyboard extension keeps memory footprint well under iOS extension termination limits (~48–60 MB practical ceiling). |
| **Data & Storage** | SQLite for metadata + filesystem for immutable originals and regenerable renditions | **Recommended** | Avoids SQLite BLOB bloat, enables zero-copy `FileProvider` URI serving and fast thumbnail caching. |
| **Backend / Scale** | Zero-backend local-first architecture | **Recommended** | Scales to 100k+ installs at $0 server cost; app stores handle binary distribution. Optional E2E encrypted sync is strictly deferred to V3. |
| **Design Language** | Warm light-first aesthetic inspired by Claude's editorial clarity (original tokens & layout) | **Recommended** | Warm alabaster surfaces (`#FAF9F6`), deep charcoal ink (`#1F1E1C`), and restrained terracotta (`#C86A4B`) keep the UI serene so colourful stickers stand out. |

---

## 3. Source Blueprint Assessment

| Source Blueprint Section | Disposition | Changes / Corrections Applied |
|---|---|---|
| Product Vision & Principles | **Preserved** | Strengthened with explicit No-Data-Loss Invariants and OWASP MASVS v2.1.0 / MASTG v2.0.0 controls. |
| Platform Reality (Android vs iOS) | **Preserved & Updated** | Verified against Dec 2026 store mandates: Android 16 (API 36) target SDK and Xcode 26 / iOS 26 SDK. |
| Import Sources & Integrations | **Corrected / Hardened** | Clarified Telegram's strict rule against Animated WebP (requires `.TGS` ≤ 64 KB or `.WEBM` VP9 ≤ 256 KB) and explicit non-redistribution rule. |
| Domain Model & Database | **Expanded** | Converted conceptual entities into exact SQLite DDL with `FOREIGN KEY`, `ON DELETE` rules, UUIDv7/UUIDv4 conventions, FTS5 search, and recovery journals. |
| UI/UX Direction | **Expanded** | Added complete warm light-first design tokens, WCAG AA contrast verification, ASCII wireframes, and visual regression gates. |
| Testing & Performance | **Expanded** | Added adversarial archive/media fuzzing, fault-injection matrix, and separated emulator vs. physical-device evidence. |
| Cost & 100k Scale | **Added** | Added realistic 100k installs/MAU/DAU modelling, unavoidable store fees ($25 Play one-time, $99/yr Apple), and macOS CI cost reality. |

---

## 4. Assumptions, Constraints, Open Questions & Decision Log

### Key Constraints
- **C-01 (Verified):** Google Play requires targeting **Android 16 (API 36)** for new apps/updates (effective Aug 31, 2026). New personal Play accounts also require 12 opted-in closed testers for 14 continuous days before production access.
- **C-02 (Verified):** Apple App Store Connect requires building with **Xcode 26** and the **iOS 26 SDK** (effective Apr 28, 2026).
- **C-03 (Verified):** iOS keyboard extensions cannot insert arbitrary images via `UITextDocumentProxy`; clipboard copy (`UIPasteboard`) + user paste is the primary cross-app path. Writing to `UIPasteboard` from a keyboard extension requires **Allow Full Access** (`RequestsOpenAccess = YES` in `Info.plist`) on iOS. *(Correction to optimistic assumption: basic text mode works without Full Access, but sticker clipboard copy must explicitly check `hasFullAccess` and guide the user if disabled.)*

### Open Questions (Blocked Pending Prototype)
- **OQ-01:** Exact memory ceiling of the iOS keyboard extension on oldest supported device (e.g., iPhone 11 / iOS 17) when rendering animated WebP/GIF thumbnails. *Owner: `@ios-platform` in Gate 1 Prototype 2.*
- **OQ-02:** Exact MIME-type acceptance matrix (`image/webp`, `image/png`, `image/gif`) across current 2026 versions of WhatsApp, Telegram, Instagram, Signal, and Google Messages on Android 16. *Owner: `@android-platform` in Gate 1 Prototype 1.*

### Decision Log
- **DEC-01:** Use **UUIDv4** (lowercase canonical string `xxxxxxxx-xxxx-4xxx-yxxx-xxxxxxxxxxxx`) for all portable entity IDs across Android, iOS, and backup archives.
- **DEC-02:** Defer **TGS (Lottie)** and **WebM (VP9)** decoding to V1; MVP supports **PNG, Static WebP, JPEG, GIF, and Animated WebP** (with static fallback) to avoid native C++ decoder bloat and memory risks in MVP.
- **DEC-03:** **SVG** is excluded from MVP due to XXE/XSS/billion-laughs parser attack surface.

---

## 5. Research Methodology, Evidence Ledger & Confidence

All platform and policy claims were verified against primary official documentation as of **December 13, 2026**.

| ID | Topic | Primary Source URL | Context / Version | Accessed | Confidence | Decision Supported |
|---|---|---|---|---|---|---|
| **EV-01** | Android Target SDK | `https://developer.android.com/google/play/requirements/target-sdk` | Android 16 (API 36) required from Aug 31, 2026 | 2026-12-13 | **Verified** | Set `targetSdk = 36`, `compileSdk = 36`, `minSdk = 26` |
| **EV-02** | iOS SDK Mandate | `https://developer.apple.com/support/upcoming-requirements/` | Xcode 26 / iOS 26 SDK required from Apr 28, 2026 | 2026-12-13 | **Verified** | Require Xcode 26+ in CI; set deployment target iOS 17.0 |
| **EV-03** | Android Rich Content IME | `https://developer.android.com/develop/ui/views/touch-and-input/image-keyboard` | `InputConnectionCompat.commitContent`, `INPUT_CONTENT_GRANT_READ_URI_PERMISSION` | 2026-12-13 | **Verified** | Android IME insertion pipeline & MIME negotiation |
| **EV-04** | Telegram Sticker Import | `https://core.telegram.org/import-stickers` | Static PNG/WebP ≤512KB; TGS ≤64KB; WebM VP9 ≤256KB; no animated WebP | 2026-12-13 | **Verified** | Telegram export validator & format rules |
| **EV-05** | WhatsApp Sticker Specs | `https://github.com/WhatsApp/stickers` | Static WebP 512×512 ≤100KB; Animated WebP ≤500KB; tray 96×96 ≤50KB; 3–30/pack | 2026-12-13 | **Verified** | WhatsApp pack exporter & validator |
| **EV-06** | OWASP Mobile Security | `https://mas.owasp.org/MASTG/` | MASVS v2.1.0, MASTG v2.0.0 (Jul 2026), MASWE v1.0.0 (Aug 2026) | 2026-12-13 | **Verified** | Security threat model & MAS-L1 + MAS-P profile |
| **EV-07** | Store Developer Fees | Play Console / Apple Developer Program | Play: $25 one-time (+12 testers/14d personal); Apple: $99/yr (~₹8,700 INR) | 2026-12-13 | **Verified** | Honest cost model in Section 24 |

---

## 6. Current Platform, API & Store Compatibility Matrix

| Capability | Android (API 26–36) | iOS (iOS 17–26) | Status |
|---|---|---|---|
| **File & ZIP Import** | Storage Access Framework (`ACTION_OPEN_DOCUMENT`) | `UIDocumentPickerViewController` (security-scoped URLs) | **Verified** |
| **Photo/Gallery Import** | Android Photo Picker (`PickMultipleVisualMedia`) | `PHPickerViewController` (no broad Photos permission needed) | **Verified** |
| **Custom Keyboard** | `InputMethodService` | `UIInputViewController` App Extension | **Verified** |
| **Direct Image Insertion** | `InputConnectionCompat.commitContent` (if editor declares MIME in `EditorInfo.contentMimeTypes`) | **Not supported** via `UITextDocumentProxy` | **Verified** |
| **Clipboard Sticker Delivery** | Optional fallback | Primary keyboard path via `UIPasteboard.general` (requires Full Access) | **Verified** |
| **System Share Fallback** | `Intent.ACTION_SEND` + scoped `FileProvider` URI | `UIActivityViewController` (from main app) | **Verified** |
| **Background Imports** | `WorkManager` (expedited/foreground for large batches) | Foreground + `BGProcessingTask` (system-throttled; must be resumable) | **Verified** |
| **Privacy / Store Policy** | Play Data Safety form; no `READ_EXTERNAL_STORAGE` / `MANAGE_EXTERNAL_STORAGE` | Apple Privacy Manifest (`PrivacyInfo.xcprivacy`); App Review Guideline 4.2 (must be full utility, not just pack exporter) | **Verified** |

---

## 7. Product Requirements, Personas & End-to-End User Journeys

### Personas
1. **Aanya (Daily Chatter, Android + WhatsApp/Instagram):** Has 800+ reaction stickers scattered across WhatsApp packs and gallery downloads. Wants to type "cat laugh" in her keyboard and send a sticker in < 3 seconds.
2. **Rohan (Cross-Platform Switcher, iOS + Telegram/WhatsApp):** Moves between iPhone and Android or upgrades phones yearly. Wants a single portable ZIP backup of his curated collections so he never loses them.
3. **Maya (Privacy-Conscious Collector):** Refuses to install third-party keyboards that ask for accounts, cloud sync, or keystroke analytics. Demands 100% offline operation.

### Core User Journeys
- **J1 — Onboarding & First Import:** Welcome (honest platform explanation) → Pick source (Photos / Files / ZIP) → Preview discovered items (counts, duplicates, unsupported warnings) → Confirm import → Progress bar with per-file status → Library ready → Optional guided keyboard setup.
- **J2 — Find & Send (Android):** Open chat app → Switch to StickerHub IME → Search or tap Recents/Favourites → Tap sticker → `commitContent` inserts image (or shows inline "Share instead" chip if editor rejects MIME) → User taps Send in host app.
- **J3 — Find & Paste (iOS):** Open chat app → Switch to StickerHub Keyboard (text mode available; tap Sticker icon) → Search/tap sticker → Copied to `UIPasteboard` → Inline toast: *"Copied — tap message box & Paste"* → User pastes & sends. (If Full Access is off, shows calm prompt explaining why Full Access is needed only for clipboard copy, with a button to open main-app share).
- **J4 — Backup & Cross-Platform Restore:** Settings → Backup → Export `.zip` to Files/Drive → On new device (Android or iOS): Import Backup → Preview manifest & conflicts → Choose "Merge (keep existing)" → Atomic restore → Verify checksums → Thumbnails rebuilt automatically.

---

## 8. Feature Scope, Platform Matrix & MVP/V1/V2 Boundaries

| Feature | Android | iOS | Phase |
|---|---|---|---|
| Local library (Packs, Favourites, Collections, Tags, Recents) | Yes | Yes | **MVP** |
| Import: Photos, Files, ZIP archives, Share-to-StickerHub | Yes | Yes | **MVP** |
| Formats: PNG, Static WebP, JPEG, GIF, Animated WebP (with static fallback) | Yes | Yes | **MVP** |
| FTS5 offline text search (name, pack, tags, collections, source) | Yes | Yes | **MVP** |
| Exact duplicate detection (SHA-256) | Yes | Yes | **MVP** |
| Custom Keyboard (Android `commitContent` + Share; iOS Text + Clipboard Copy) | Yes | Yes | **MVP** |
| Portable Versioned ZIP Backup & Non-Destructive Restore | Yes | Yes | **MVP** |
| WhatsApp Official Pack Export (Static & Animated) | Yes | Yes | **V1** |
| Telegram Official Import SDK + TGS / WebM VP9 Support | Yes | Yes | **V1** |
| Perceptual Duplicate Review Assistant (pHash, manual review only) | Yes | Yes | **V2** |
| Dark Mode (warm charcoal counterpart to light-first theme) | Yes | Yes | **V2** |
| On-device Visual Similarity / Optional E2E Encrypted Sync | Optional | Optional | **V3** |

---

## 9. UI/UX Design System (Warm Light-First, Claude-Inspired Clarity)

StickerHub's visual identity draws high-level inspiration from **Claude's calm, editorial, warm light-first aesthetic**—warm paper-like surfaces, crisp charcoal typography, generous whitespace, subtle hairline borders, and a restrained warm accent—while remaining 100% original and tailored for colourful sticker artwork.

### 9.1 Design Tokens (WCAG AA Verified)

| Token | Hex | Usage | Contrast vs. Canvas |
|---|---|---|---|
| `surface.canvas` | `#FAF9F6` | Main app background (warm alabaster) | — |
| `surface.card` | `#FFFFFF` | Sticker tiles, modal sheets, search bar | Subtle elevation |
| `surface.subtle` | `#F2EFE9` | Secondary panels, keyboard background, inactive chips | — |
| `border.hairline` | `#E6E2D8` | 1dp/1pt dividers, card outlines, input borders | Subtle structure |
| `text.primary` | `#1F1E1C` | Headings, primary labels, search text | **15.8:1 (AAA)** |
| `text.secondary` | `#5C5852` | Metadata, pack subtitles, helper text | **6.8:1 (AA+)** |
| `text.muted` | `#8A847C` | Placeholders, disabled labels | 3.7:1 (Large/UI) |
| `accent.primary` | `#C86A4B` | Primary CTA, active tab indicator, selected state (warm terracotta) | **4.6:1 (AA)** on white (`#FFFFFF` text on `#C86A4B` is 3.8:1 → use `#B85A3B` for white-text buttons: **4.6:1 AA**) |
| `accent.primary.button` | `#B85A3B` | Filled primary button background with `#FFFFFF` text | **4.6:1 (AA)** |
| `accent.soft` | `#F6E8E2` | Soft tinted pill/badge background | — |
| `accent.secondary` | `#5B6B8A` | Info badges, animated indicator, secondary links (muted slate-periwinkle) | **5.4:1 (AA)** |
| `semantic.success` | `#2E7D5B` | Backup verified, sticker copied/inserted | **5.1:1 (AA)** |
| `semantic.warning` | `#B26A00` | Static fallback warning, partial import | **4.6:1 (AA)** |
| `semantic.danger` | `#C0392B` | Permanent delete confirmation, corrupt file error | **5.5:1 (AA)** |

### 9.2 Typography, Spacing & Shape
- **Typography:** Native system editorial pairing — **Android:** `Roboto` / `Plus Jakarta Sans` (bundled OFL) for display headers + system sans for UI; **iOS:** `SF Pro` (with `.rounded` optional for friendly empty-state headers). Support Dynamic Type / Font Scaling up to 200% without clipping.
- **Scale:** `Display 24sp/32`, `Title 18sp/24`, `Body 15sp/22`, `Label 13sp/18`, `Caption 11sp/16`.
- **Spacing:** 4dp/pt base grid (`4, 8, 12, 16, 20, 24, 32`).
- **Radii:** Cards `16dp`, Sticker tiles `12dp`, Search bar `24dp` (pill), Buttons `12dp`, Chips `8dp`.
- **Motion:** Calm, crisp spring/ease-out (`150ms–220ms`); strictly honour `prefers-reduced-motion` / OS Animator Duration Scale.

### 9.3 Screen Wireframes (ASCII)

#### Main Library Screen
```text
+--------------------------------------------------+
|  StickerHub                        [ + Import ]  |
|  +--------------------------------------------+  |
|  | Q  Search stickers, packs, tags...     (x) |  |
|  +--------------------------------------------+  |
|  [ All ] [ ★ Favs ] [ Animated ] [ Collections ] |
|                                                  |
|  RECENT                                          |
|  +------+ +------+ +------+ +------+ +------+    |
|  | img  | | img  | | img  | | img  | | img  |    |
|  +------+ +------+ +------+ +------+ +------+    |
|                                                  |
|  YOUR PACKS (12)                      Sort: New  |
|  +--------------------+  +--------------------+  |
|  | [s1][s2]           |  | [s1][s2]           |  |
|  | [s3][s4]           |  | [s3][s4]           |  |
|  | Cozy Cats          |  | Work Reactions     |  |
|  | 24 stickers · ZIP  |  | 18 stickers · WA   |  |
|  +--------------------+  +--------------------+  |
|                                                  |
|  [ Library ]   [ Collections ]   [ Settings ]    |
+--------------------------------------------------+
```

#### Keyboard Interface (Android IME / iOS Sticker Mode)
```text
+--------------------------------------------------+
| [🌐] [ Q Search... ] [🕒] [★] [📁] [All|Anim] [⚙]|
+--------------------------------------------------+
|  +-------+  +-------+  +-------+  +-------+      |
|  |  img  |  |  img  |  |  img  |  |  img  |      |
|  +-------+  +-------+  +-------+  +-------+      |
|  +-------+  +-------+  +-------+  +-------+      |
|  |  img  |  |  img  |  |  img  |  |  img  |      |
|  +-------+  +-------+  +-------+  +-------+      |
+--------------------------------------------------+
| (iOS Toast): ✓ Copied — tap message box & Paste  |
| (Android Fallback): App rejected image [Share ↗] |
+--------------------------------------------------+
```

### 9.4 Required UI States & Visual QA Criteria
Every screen must implement: **Loaded, Empty (with single clear CTA), Loading (warm skeleton shimmer), Error (actionable retry), Offline (calmly functional), Permission Denied (educational explanation), and Partial Import (per-file breakdown)**. Visual QA passes only when screenshots at compact (360dp / iPhone SE) and large (412dp / iPhone Pro Max) widths at 100% and 150% text scale show zero clipped text, ≥48dp/44pt touch targets, and WCAG AA contrast.

---

## 10. System Context, Container/Component & Data-Flow Diagrams

### System Architecture
```mermaid
flowchart TB
    User((User))
    HostApp[Host Messaging App]
    OSPicker[OS Photo / File Picker]

    subgraph Device["Mobile Device (100% Local-First)"]
        subgraph MainApp["StickerHub Main App (Compose / SwiftUI)"]
            UI[Presentation / ViewModels]
            Domain[Domain Use Cases]
            ImportEng[Import Engine & State Machine]
            MediaPipe[Media Validator & Rendition Engine]
            BackupEng[Backup / Restore Archive Engine]
        end

        subgraph KeyboardExt["Keyboard (Android IME / iOS Extension)"]
            KbUI[Keyboard UI & Search]
            Delivery[Delivery & Fallback Adapter]
        end

        subgraph LocalStore["Canonical Local Storage"]
            DB[(SQLite + FTS5)]
            FS[(Immutable Originals / Renditions / Thumbs)]
        end
    end

    User --> UI
    User --> KbUI
    OSPicker --> ImportEng
    UI --> Domain
    Domain --> DB
    ImportEng --> MediaPipe --> FS
    ImportEng --> DB
    BackupEng --> DB
    BackupEng --> FS
    KbUI --> DB
    KbUI --> FS
    Delivery --> HostApp
```

### Import & Commit Sequence (Zero-Data-Loss)
1. **Stage:** Copy untrusted stream from OS picker into `temp/<job_id>/<item_uuid>.tmp` while enforcing byte budget.
2. **Validate:** Magic-byte sniff → decode bounds check (dimensions, frame count, duration) → compute `SHA-256`.
3. **Deduplicate:** Query `assets(sha256)`. If exists, skip writing duplicate original; link new `sticker` / `asset_source` row.
4. **Promote:** Atomically move staged file to `assets/original/<sha256_prefix>/<sha256>.<ext>` (fsync).
5. **Derive:** Generate `thumbnail` (256px) and `keyboard_preview` in `thumbnails/` and `renditions/`.
6. **Commit:** Single SQLite transaction inserts `asset`, `sticker`, `asset_source`, `import_job_item`, and updates `sticker_fts`.
7. **Cleanup:** Delete `temp/<job_id>/` only after transaction commits.

---

## 11. Technology Stack Matrix, Versioning & Licence Policy

### Android
| Layer | Library / Tool | Licence | Version Policy |
|---|---|---|---|
| Language / UI | Kotlin 2.x, Jetpack Compose BOM | Apache-2.0 | Pin exact BOM in `libs.versions.toml` |
| SDK Targets | `compileSdk = 36`, `targetSdk = 36`, `minSdk = 26` | — | Meets Aug 2026 Play Store mandate |
| Persistence | Room + SQLite FTS5 | Apache-2.0 | Explicit schema export & migration tests |
| DI / Async | Hilt, Kotlin Coroutines, WorkManager | Apache-2.0 | Scoped workers; no `GlobalScope` |
| Imaging | Coil 3 (`coil-compose`, `coil-gif`) + Android `ImageDecoder` | Apache-2.0 | Hardware-accelerated decoding; bounded cache |
| Archives | `java.util.zip` / Apache Commons Compress (hardened wrapper) | Apache-2.0 | Strict entry count, ratio, and path validation |

### iOS
| Layer | Library / Tool | Licence | Version Policy |
|---|---|---|---|
| Language / UI | Swift 6, SwiftUI (Main), UIKit (`UIInputViewController`) | — | Built with **Xcode 26 / iOS 26 SDK**; target **iOS 17.0+** |
| Persistence | GRDB.swift (SQLite + FTS5) | MIT | Pin exact release tag via SwiftPM |
| Imaging | Apple `ImageIO` / `CoreGraphics` + `SDWebImageWebPCoder` (libwebp) | MIT / BSD-3 | Audited C decoder; bounded memory in extension |
| Archives | `ZIPFoundation` (hardened wrapper) | MIT | Pin exact tag; enforce extraction budgets |

**Licence & Supply-Chain Policy:** Only MIT, Apache-2.0, BSD-2/3, or ISC licences permitted in MVP. No GPL/AGPL dependencies. Generate CycloneDX SBOM in CI.

---

## 12. Repository Structure & Module Responsibilities

```text
stickerhub/
├── README.md                         # This single source of truth
├── spec/                             # Shared cross-platform contracts
│   ├── schema_v1.sql                 # Canonical SQLite DDL
│   ├── archive_manifest_v1.schema.json
│   ├── error_codes.json              # Typed error taxonomy
│   └── test_corpus/                  # Synthetic & adversarial media/ZIP fixtures
├── android/                          # Gradle Kotlin DSL project
│   ├── app/                          # MainActivity, Navigation, Hilt setup
│   ├── core-domain/                  # Pure Kotlin models, use cases, error types
│   ├── core-data/                    # Room DB, FTS5, Repositories, FileStore
│   ├── core-media/                   # Magic-byte sniffer, decoders, renditions
│   ├── core-import/                  # SAF/Photo/ZIP adapters, WorkManager jobs
│   ├── core-backup/                  # Versioned ZIP exporter/restorer
│   ├── feature-library/              # Compose UI: Library, Search, Packs, Details
│   ├── feature-settings/             # Backup UI, Storage, Privacy, Onboarding
│   └── keyboard-ime/                 # InputMethodService, FileProvider, commitContent
└── ios/                              # Xcode workspace / SwiftPM packages
    ├── StickerHubApp/                # SwiftUI Main App
    ├── StickerHubKeyboard/           # UIKit UIInputViewController Extension
    └── Packages/
        ├── StickerHubCore/           # Domain, GRDB, FileStore, Search, Backup
        └── StickerHubMedia/          # ImageIO, WebP coder, ZIP validator
```

---

## 13. Architecture Rules, Interfaces & Lifecycle

1. **Dependency Direction:** `UI / Keyboard` → `Domain` ← `Data / Media / Platform Adapters`. Domain layer has zero Android/UIKit imports.
2. **Single Source of Truth:** SQLite is canonical for metadata; `assets/original/` is canonical for bytes. Thumbnails and FTS5 tables are always rebuildable.
3. **Extension Isolation (iOS):** `StickerHubKeyboard` reads from the shared App Group SQLite database in **WAL (Write-Ahead Logging)** mode with `busy_timeout = 3000ms` and only loads 128px/256px thumbnails into a strictly bounded 15 MB image cache.
4. **Reconciliation on Startup:** On app launch, a lightweight startup check scans `temp/` for orphaned staging folders older than 1 hour (with no active job) and safely removes them, while marking interrupted `RUNNING` jobs as `PAUSED_RECOVERABLE`.

---

## 14. Domain Model, SQL Schema, Indexes & Migration Plan

### Canonical SQLite Schema (`schema_v1.sql`)
```sql
PRAGMA foreign_keys = ON;
PRAGMA journal_mode = WAL;

CREATE TABLE assets (
    id TEXT PRIMARY KEY NOT NULL,              -- UUIDv4
    sha256 TEXT NOT NULL UNIQUE,               -- Lowercase hex, 64 chars
    internal_path TEXT NOT NULL UNIQUE,        -- Relative to assets/original/
    mime_type TEXT NOT NULL,
    file_size INTEGER NOT NULL CHECK(file_size > 0),
    width INTEGER NOT NULL CHECK(width > 0),
    height INTEGER NOT NULL CHECK(height > 0),
    is_animated INTEGER NOT NULL DEFAULT 0 CHECK(is_animated IN (0,1)),
    frame_count INTEGER NOT NULL DEFAULT 1,
    duration_ms INTEGER NOT NULL DEFAULT 0,
    created_at TEXT NOT NULL                   -- ISO-8601 UTC (YYYY-MM-DDTHH:MM:SSZ)
);

CREATE TABLE sticker_packs (
    id TEXT PRIMARY KEY NOT NULL,
    name TEXT NOT NULL,
    source_platform TEXT NOT NULL,             -- 'gallery','zip','files','whatsapp','telegram','share'
    source_identifier TEXT,
    publisher TEXT,
    cover_sticker_id TEXT,
    created_at TEXT NOT NULL,
    updated_at TEXT NOT NULL
);

CREATE TABLE stickers (
    id TEXT PRIMARY KEY NOT NULL,
    asset_id TEXT NOT NULL REFERENCES assets(id) ON DELETE RESTRICT,
    pack_id TEXT REFERENCES sticker_packs(id) ON DELETE SET NULL,
    display_name TEXT NOT NULL,
    is_favourite INTEGER NOT NULL DEFAULT 0 CHECK(is_favourite IN (0,1)),
    is_deleted INTEGER NOT NULL DEFAULT 0 CHECK(is_deleted IN (0,1)),
    usage_count INTEGER NOT NULL DEFAULT 0,
    last_used_at TEXT,
    created_at TEXT NOT NULL,
    updated_at TEXT NOT NULL
);

CREATE TABLE collections (
    id TEXT PRIMARY KEY NOT NULL,
    name TEXT NOT NULL,
    description TEXT,
    created_at TEXT NOT NULL,
    updated_at TEXT NOT NULL
);

CREATE TABLE collection_items (
    collection_id TEXT NOT NULL REFERENCES collections(id) ON DELETE CASCADE,
    sticker_id TEXT NOT NULL REFERENCES stickers(id) ON DELETE CASCADE,
    position INTEGER NOT NULL DEFAULT 0,
    added_at TEXT NOT NULL,
    PRIMARY KEY (collection_id, sticker_id)
);

CREATE TABLE sticker_tags (
    sticker_id TEXT NOT NULL REFERENCES stickers(id) ON DELETE CASCADE,
    tag TEXT NOT NULL,
    PRIMARY KEY (sticker_id, tag)
);

CREATE TABLE asset_sources (
    id TEXT PRIMARY KEY NOT NULL,
    asset_id TEXT NOT NULL REFERENCES assets(id) ON DELETE CASCADE,
    source_type TEXT NOT NULL,
    source_name TEXT,
    imported_at TEXT NOT NULL
);

CREATE TABLE renditions (
    id TEXT PRIMARY KEY NOT NULL,
    asset_id TEXT NOT NULL REFERENCES assets(id) ON DELETE CASCADE,
    rendition_type TEXT NOT NULL,              -- 'thumbnail','keyboard_preview','static_fallback','whatsapp_static'
    mime_type TEXT NOT NULL,
    relative_path TEXT NOT NULL UNIQUE,
    width INTEGER NOT NULL,
    height INTEGER NOT NULL,
    file_size INTEGER NOT NULL,
    engine_version TEXT NOT NULL,
    created_at TEXT NOT NULL,
    UNIQUE(asset_id, rendition_type, engine_version)
);

CREATE TABLE import_jobs (
    id TEXT PRIMARY KEY NOT NULL,
    source_type TEXT NOT NULL,
    status TEXT NOT NULL CHECK(status IN ('QUEUED','RUNNING','PAUSED_RECOVERABLE','COMPLETED','PARTIAL','FAILED','CANCELLED')),
    total_items INTEGER NOT NULL DEFAULT 0,
    processed_items INTEGER NOT NULL DEFAULT 0,
    failed_items INTEGER NOT NULL DEFAULT 0,
    created_at TEXT NOT NULL,
    completed_at TEXT
);

CREATE TABLE import_job_items (
    id TEXT PRIMARY KEY NOT NULL,
    job_id TEXT NOT NULL REFERENCES import_jobs(id) ON DELETE CASCADE,
    source_label TEXT NOT NULL,                -- Sanitized filename, never raw sensitive path
    status TEXT NOT NULL,
    error_code TEXT,
    asset_id TEXT REFERENCES assets(id) ON DELETE SET NULL
);

CREATE VIRTUAL TABLE sticker_fts USING fts5(
    sticker_id UNINDEXED,
    display_name,
    pack_name,
    tags,
    collections,
    tokenize='unicode61 remove_diacritics 2'
);

CREATE INDEX idx_stickers_asset ON stickers(asset_id);
CREATE INDEX idx_stickers_pack ON stickers(pack_id);
CREATE INDEX idx_stickers_fav_used ON stickers(is_deleted, is_favourite, last_used_at DESC);
CREATE INDEX idx_tags_tag ON sticker_tags(tag);
```

### Migration Policy
- Before running any schema migration `vN -> vN+1`, copy the SQLite DB (using SQLite Online Backup API / `VACUUM INTO`) to `backups/pre_migration_vN.sqlite`.
- If migration fails, restore the snapshot automatically and surface a clear recovery notice.
- `ON DELETE RESTRICT` on `stickers.asset_id` guarantees an `asset` row can never be deleted while any active `sticker` references it.

---

## 15. File & Storage Layout, Asset Identity & Safe Cleanup

```text
<AppCanonicalRoot>/             # Android: filesDir/stickerhub/ | iOS: AppGroup/StickerHub/
├── db/
│   └── stickerhub.sqlite       # WAL mode
├── assets/
│   └── original/               # IMMUTABLE. Sharded by first 2 chars of SHA-256: ab/ab12...png
├── renditions/                 # Regenerable. Keyed by sha256 + spec + engine_version
├── thumbnails/                 # Regenerable. 256px WebP/PNG
├── temp/                       # Ephemeral staging per job_id
└── backups/                    # Pre-migration snapshots & temp archive staging
```

### Safe Cleanup & Garbage Collection Rules
- **Allowlist Only:** Cache cleanup may ONLY touch `thumbnails/`, `renditions/`, and inactive `temp/<job_id>/` directories. It is structurally prohibited from touching `assets/original/` or `db/`.
- **Orphan Asset GC:** Only runs when the user explicitly empties Trash / permanently deletes stickers. Checks `SELECT COUNT(*) FROM stickers WHERE asset_id = ?` inside a transaction; only if count == 0 is the `assets` row deleted and the canonicalized original file unlinked.

---

## 16. Import Adapters & End-to-End Import State Machine

### State Machine
`QUEUED` → `RUNNING` → (`COMPLETED` | `PARTIAL` | `FAILED` | `CANCELLED` | `PAUSED_RECOVERABLE`)

### Typed Error Taxonomy (`error_codes.json`)
- `ERR_UNSUPPORTED_FORMAT` (Non-retryable)
- `ERR_CORRUPT_MEDIA` (Non-retryable)
- `ERR_ARCHIVE_PATH_TRAVERSAL` (Security block; reject entry, log safely)
- `ERR_ARCHIVE_BOMB_LIMIT` (Security block; abort archive)
- `ERR_ARCHIVE_ENCRYPTED` (Non-retryable; prompt user)
- `ERR_EXCEEDS_RESOURCE_BUDGET` (Dimensions > 4096px, file > 20 MB, frames > 300)
- `ERR_STORAGE_FULL` (Retryable after freeing space)
- `ERR_PERMISSION_REVOKED` (Retryable after re-picking source)

One failed item is isolated in `import_job_items` and never aborts the rest of a valid pack.

---

## 17. Media Format Support & Processing/Conversion Pipeline

| Format | MVP Support | Magic Bytes | Max Input Size | Max Dimensions | Max Frames |
|---|---|---|---|---|---|
| **PNG** | Core (Static) | `89 50 4E 47 0D 0A 1A 0A` | 15 MB | 4096 × 4096 | 1 |
| **WebP** | Core (Static & Animated) | `52 49 46 46 .. 57 45 42 50` | 15 MB | 4096 × 4096 | 300 |
| **JPEG** | Core (Static) | `FF D8 FF` | 15 MB | 4096 × 4096 | 1 |
| **GIF** | Core (Animated) | `47 49 46 38 37/39 61` | 20 MB | 2048 × 2048 | 300 |
| **TGS / WebM** | V1 (Deferred) | Gzip / EBML | 2 MB / 10 MB | 512 × 512 | 180 |

**Archive Security Budgets (ZIP):** Max 500 entries per archive, max nesting depth 1 (nested ZIPs rejected), max total decompressed size 250 MB, max compression ratio 100:1, reject any entry with `..`, leading `/`, or symlink attributes.

---

## 18. Android App & Keyboard Implementation Plan

- **Keyboard (`StickerInputMethodService`):**
  1. On `onStartInputView(editorInfo, restarting)`, read `EditorInfoCompat.getContentMimeTypes(editorInfo)`.
  2. When user taps a sticker, select the best rendition matching an accepted MIME type (preferring `image/webp` or `image/png` for static; `image/webp` or `image/gif` for animated).
  3. Expose the rendition via a narrowly scoped `FileProvider` (`<files-path name="shared_renditions" path="stickerhub/renditions/" />` — NEVER expose `db/` or `assets/original/`).
  4. Call `InputConnectionCompat.commitContent(ic, editorInfo, contentInfo, INPUT_CONTENT_GRANT_READ_URI_PERMISSION, null)`.
  5. If `commitContent` returns `false` or `contentMimeTypes` is empty/incompatible, display an inline non-blocking bar: *"This app doesn't accept direct stickers — [Share Sticker]"* launching `Intent.ACTION_SEND`.
  6. Never claim "Sent!" — show subtle checkmark *"Inserted"* only when `commitContent` returns `true`.

---

## 19. iOS App & Keyboard-Extension Implementation Plan

- **Dual-Mode `UIInputViewController`:**
  - **Text Mode:** Clean, functional QWERTY layout (Space, Delete, Return, Globe key via `advanceToNextInputMode()`) so the extension satisfies Apple's custom keyboard utility expectations and works even without Full Access.
  - **Sticker Mode:** Warm `#F2EFE9` surface, 4-column thumbnail grid, instant search bar, Recents/Favourites/Collections tabs.
- **Clipboard Delivery:**
  - Check `self.hasFullAccess`.
  - If `true`: load rendition bytes (PNG/GIF/WebP) from App Group container, write to `UIPasteboard.general.setData(data, forPasteboardType: utType)` with expiration/local-only options if desired, and show green toast: *"Copied — tap message box & Paste"*.
  - If `false`: show calm inline card explaining *"Enable Allow Full Access in Settings → Keyboards so StickerHub can copy stickers to your clipboard. StickerHub never collects keystrokes or connects to the internet."*
- **Memory Budget:** Cap thumbnail cache at 15 MB; downsample via `CGImageSourceCreateThumbnailAtIndex` to avoid full bitmap decoding in the extension process.

---

## 20. WhatsApp, Telegram, Instagram & Destination Feasibility Matrix

| Destination | Android Path | iOS Path | Official Pack Export | Status / Notes |
|---|---|---|---|---|
| **WhatsApp** | `commitContent` (tested per version) + Official `ContentProvider` Pack Export (V1) | Clipboard Copy/Paste + Official `UIPasteboard` Pack Export (V1) | **Yes** (3–30 stickers, 512×512 WebP, ≤100KB static / ≤500KB anim) | **Verified** (Recheck `WhatsApp/stickers` repo at V1) |
| **Telegram** | `commitContent` + Official Import SDK (V1) | Clipboard Copy/Paste + Official Import SDK (V1) | **Yes** (User's own stickers only; PNG/WebP static, TGS/WebM anim) | **Verified** (`core.telegram.org/import-stickers`) |
| **Instagram** | `commitContent` (if supported) else Share Sheet | Clipboard Copy/Paste or Main-App Share | **No** (No public third-party tray API) | **Verified** — Never promise native tray |
| **Google Messages / Signal / Discord** | `commitContent` + Share fallback | Clipboard Copy/Paste + Share fallback | No | **Blocked pending Gate 1 device matrix** |

---

## 21. Search, Collections, Duplicates & Optional Smart Features

- **Offline Search (MVP):** SQLite **FTS5** (`sticker_fts`) indexing `display_name`, `pack_name`, `tags`, and `collections` with `unicode61 remove_diacritics 2`. Prefix matching (`query*`) delivers < 50ms results on 10,000+ stickers.
- **Exact Deduplication (MVP):** Automatic SHA-256 matching during import prevents duplicate binary storage while preserving multiple pack/collection references.
- **Perceptual Similarity (V2):** dHash/pHash stored in a separate table for a manual *"Review Similar Stickers"* screen. **Never auto-delete.**

---

## 22. Backup, Restore & Cross-Platform Archive Specification

### Archive Layout (`stickerhub-backup-YYYYMMDD-HHMMSS.zip`)
```text
stickerhub-backup.zip
├── manifest.json              # schema_version: 1, app_version, platform, created_at, counts
├── metadata/
│   ├── assets.json
│   ├── packs.json
│   ├── stickers.json
│   ├── collections.json
│   ├── collection_items.json
│   └── tags.json
├── assets/
│   └── originals/<sha256>.<ext>
└── checksums/
    └── sha256.json            # SHA-256 of every file in metadata/ and assets/
```

### Non-Destructive Restore Protocol
1. Validate ZIP limits (path traversal, bomb ratio, entry count).
2. Parse `manifest.json` and verify `schema_version <= SUPPORTED_VERSION`.
3. Verify every file in `checksums/sha256.json` before touching the live database.
4. Show **Restore Preview** (X new stickers, Y existing duplicates, Z collections).
5. Default mode is **Merge (Non-Destructive)**: existing items are untouched; new assets are staged and promoted; metadata is merged inside a single transaction.
6. Rebuild `thumbnails/` and `sticker_fts` asynchronously after commit.

---

## 23. Security Threat Model, Privacy Inventory & Compliance Plan

Aligned with **OWASP MASVS v2.1.0**, **MASTG v2.0.0** (Profile: **MAS-L1 + MAS-P**), and **MASWE v1.0.0**.

| Threat | STRIDE | Impact | Control / Mitigation | Verification Test |
|---|---|---|---|---|
| **ZIP Slip / Path Traversal** | Tampering | High | Canonicalize output path; reject `..`, leading `/`, symlinks | Adversarial ZIP unit test (`SH-SEC-001`) |
| **ZIP Bomb / Pixel Flood** | DoS | High | Enforce 100:1 ratio, 250 MB cap, 4096×4096 header check before decode | Adversarial bomb & 50k×50k PNG test |
| **Malicious Media Parser Exploit** | Elevation/DoS | High | Use OS/audited decoders; isolate in background worker; strip EXIF/metadata on renditions | Corrupt/fuzzed media corpus test |
| **Keyboard Privacy Leakage** | Info Disclosure | Critical | Zero keystroke logging, zero network permission in Android IME, no analytics SDKs | Static manifest check + network monitor |
| **Broad FileProvider Exposure** | Info Disclosure | High | `FileProvider` scoped strictly to `renditions/` with temporary URI grants only | Instrumented URI permission test |
| **Data Loss on Crash/Migration** | Tampering/DoS | Critical | Immutable originals, atomic staging, WAL DB, pre-migration snapshot | Fault-injection process-kill test |

### Privacy Data Inventory
- **Collected/Transmitted off-device:** **None (0 bytes)** in MVP.
- **Stored on-device:** User-selected sticker files, user-created metadata (names, tags, collections), local usage counts.
- **User Controls:** Export full backup anytime; delete individual stickers/packs; delete all app data.

---

## 24. Performance, Reliability Budgets & 100k+ Scale Model

### Proposed Device Budgets (Mid-Range Android & Older Supported iPhone)
- **Warm Keyboard Open:** < 300 ms
- **Cached Sticker Tap → Insert/Copy:** < 150 ms
- **FTS5 Search (10k stickers):** < 100 ms (< 200 ms at 50k)
- **iOS Keyboard Extension Peak RAM:** < 35 MB (safe margin below OS termination)
- **Keyboard Crash-Free Rate:** ≥ 99.9%

### 100k+ User Scale & Honest Cost Model
Because StickerHub is **100% local-first**, 100,000 installs, 50,000 MAU, or 20,000 DAU generate **zero server compute, storage, or bandwidth cost**. App binary distribution is handled by Google Play and the Apple App Store.

| Cost Item | MVP (Local-Only, 100k+ Users) | Optional V3 (Cloud Sync, 10k Sync Users) |
|---|---|---|
| **Google Play Console** | **$25 one-time** (Verified Dec 2026) | $25 (already paid) |
| **Apple Developer Program** | **$99 / year** (~₹8,700/yr) (Verified Dec 2026) | $99 / year |
| **Backend / Storage / DB** | **$0 / month** | ~$50–$200 / month (S3/R2 + auth + metadata DB; requires paid subscription tier) |
| **CI/CD (GitHub Actions)** | **$0** (public repo) or Free tier (2,000 Linux mins/mo; macOS mins 10× multiplier — build iOS locally or on self-hosted Mac to stay $0) | Paid runners if high commit volume |
| **Domain / Privacy Policy Page** | **$0** (GitHub Pages) or ~$12/yr custom domain | ~$12/yr |

---

## 25. Testing Strategy, Shared Test Corpus, Visual QA & Device Matrix

1. **Unit & Property Tests:** Domain logic, SHA-256 deduplication, magic-byte sniffer, ZIP path/ratio validator, SQLite migrations, FTS5 queries, archive manifest validator.
2. **Adversarial Security Corpus (`spec/test_corpus/`):** Valid PNG/WebP/JPEG/GIF, animated WebP, corrupt headers, truncated files, ZIP Slip (`../../evil.png`), ZIP bomb, password-protected ZIP, 10,000×10,000 pixel flood PNG.
3. **Fault-Injection Tests:** Kill process mid-import, fill storage, revoke SAF URI permission, interrupt backup/restore, corrupt rendition cache (verify auto-regeneration).
4. **Visual QA (Screenshot Tests):** Paparazzi/Roborazzi (Android) and `swift-snapshot-testing` (iOS) on Onboarding, Library, Search, Pack Detail, Import Progress, Backup/Restore, Settings, and Keyboard at 100% and 150% font scale.
5. **Physical Device Matrix (Mandatory before release):** Test Android IME `commitContent` and iOS Keyboard clipboard paste on real devices against WhatsApp, Telegram, Instagram, and Messages. Emulators/simulators alone are **insufficient** for Gate 5.

---

## 26. CI/CD, Supply Chain, Release & Operational Runbooks

- **Android CI:** `./gradlew ktlintCheck detekt testDebugUnitTest assembleDebug` on Ubuntu runners.
- **iOS CI:** `xcodebuild test -scheme StickerHubApp -destination 'platform=iOS Simulator,name=iPhone 16'` (local Mac or macOS runner with Xcode 26).
- **Supply Chain:** Dependabot/Renovate pinned updates, secret scanning (`gitleaks`), CycloneDX SBOM generation on release tags.
- **Release & Rollback:** Staged rollout on Google Play (5% → 20% → 50% → 100%) and Phased Release on App Store. If a migration bug is detected, halt rollout immediately; pre-migration SQLite snapshot protects users on-device.

---

## 27. Detailed Implementation Roadmap & Dependency Graph

```mermaid
graph TD
    G0[Gate 0: Repo Safety & Spec] --> G1[Gate 1: Platform Prototypes]
    G1 --> G2[Gate 2: Domain, SQLite & Storage]
    G2 --> G3[Gate 3: Import & Media Pipeline]
    G3 --> G4[Gate 4: Light-First Library UX]
    G3 --> G5[Gate 5: Android IME & iOS Keyboard]
    G2 --> G6[Gate 6: Backup & Cross-Platform Restore]
    G4 --> G7[Gate 7: Security, Scale & Visual QA]
    G5 --> G7
    G6 --> G7
    G7 --> G8[Gate 8: Store Compliance & Release]
```

---

## 28. Work Breakdown Structure (WBS) & Task-Level Acceptance Criteria

| Task ID | Gate | Platform | Objective & Exact Paths | Automated Verification & Binary Acceptance Criteria |
|---|---|---|---|---|
| `SH-SPEC-001` | G0 | Shared | Create `spec/schema_v1.sql`, `archive_manifest_v1.schema.json`, `error_codes.json`, and `spec/test_corpus/` | JSON schema validates sample manifest; SQLite CLI loads `schema_v1.sql` with 0 errors. |
| `SH-AND-PRO-001` | G1 | Android | Build minimal `InputMethodService` prototype in `android/keyboard-ime/` testing `commitContent` + `FileProvider` | Installs on API 36 emulator/device; logs MIME acceptance & share fallback without crash. |
| `SH-IOS-PRO-001` | G1 | iOS | Build minimal `UIInputViewController` prototype in `ios/StickerHubKeyboard/` with text mode + `UIPasteboard` copy | Builds on Xcode 26 / iOS 26 SDK; copies PNG from App Group; RAM < 35 MB. |
| `SH-AND-DAT-001` | G2 | Android | Implement Room DB, FTS5, `FileStore` (immutable originals), and pre-migration snapshot in `android/core-data/` | `./gradlew :core-data:testDebugUnitTest` passes 100%; `ON DELETE RESTRICT` & rollback verified. |
| `SH-IOS-DAT-001` | G2 | iOS | Implement GRDB SQLite + FTS5 + App Group `FileStore` in `ios/Packages/StickerHubCore/` | `swift test` passes 100%; WAL concurrent read from extension verified. |
| `SH-AND-IMP-001` | G3 | Android | Implement SAF/Photo/ZIP adapters, magic-byte sniffer, resource budgets, and WorkManager resumable jobs in `android/core-import/` & `core-media/` | Adversarial ZIP/media suite passes; process-kill recovery leaves 0 corrupt DB rows. |
| `SH-IOS-IMP-001` | G3 | iOS | Implement Photos/Files/ZIP adapters, ImageIO/WebP validator, and resumable import in `ios/Packages/StickerHubMedia/` | Adversarial ZIP/media suite passes; security-scoped URLs released cleanly. |
| `SH-AND-UX-001` | G4 | Android | Implement warm light-first Compose theme (`#FAF9F6`, `#B85A3B`), Library, Search, Packs, Collections, Onboarding in `android/feature-library/` | Screenshot tests pass at 100% & 150% font scale; 0 clipped text; TalkBack labels present. |
| `SH-IOS-UX-001` | G4 | iOS | Implement matching SwiftUI light-first theme, Library, Search, Packs, Collections, Onboarding in `ios/StickerHubApp/` | Snapshot tests pass; Dynamic Type & VoiceOver verified. |
| `SH-AND-KB-001` | G5 | Android | Full StickerHub IME: search, recents, favs, MIME negotiation, `commitContent`, share fallback | Warm open < 300 ms; physical device matrix recorded for ≥3 messaging apps. |
| `SH-IOS-KB-001` | G5 | iOS | Full iOS Keyboard: text mode + sticker mode, Full Access check, clipboard toast, 15 MB cache cap | Extension survives 20 repeated open/close cycles; physical device paste verified. |
| `SH-BKP-001` | G6 | Both | Implement versioned ZIP backup & non-destructive merge restore in `core-backup/` & `StickerHubCore/` | Android→iOS and iOS→Android round-trip preserves 100% of SHA-256 hashes, packs, and collections. |
| `SH-SEC-001` | G7 | Both | Run OWASP MASTG v2.0.0 checks, dependency/SBOM scan, secret scan, and 10k-sticker search benchmark | 0 high/critical CVEs; 0 leaked secrets; 10k search < 100 ms. |
| `SH-REL-001` | G8 | Both | Configure signing, Play Data Safety, Apple `PrivacyInfo.xcprivacy`, privacy policy, and beta builds | Release builds signed; store pre-flight checklists 100% green. |

---

## 29. Coding-Agent Execution Prompt & Gated Implementation Protocol

> **Copy and paste this prompt to the coding agent to execute this plan:**

```text
You are the implementation coding agent for StickerHub. Read the project-root README.md completely before modifying any file.

EXECUTION RULES:
1. Gate 0 (Safety First): Inspect the repository, git status, existing files, and toolchains. Create a clean feature branch. Never run destructive commands (rm -rf, git reset --hard, DB deletion) or overwrite user work without explicit approval.
2. Execute milestone by milestone (Gates 0 → 8) following the WBS in Section 28. Do not invent APIs, schemas, or UI tokens outside README.md.
3. Preserve all No-Data-Loss Invariants: immutable originals, atomic staging, SHA-256 verification, SQLite transactions, and non-destructive restore.
4. Enforce the Warm Light-First Design System (Section 9): #FAF9F6 canvas, #FFFFFF cards, #1F1E1C ink, #B85A3B primary buttons, WCAG AA contrast, and all required UI states.
5. After every milestone, run the automated unit, integration, adversarial security, and visual snapshot tests. Do not weaken, skip, or mock away failing tests. Fix root causes before proceeding.
6. Stop and ask for explicit user approval before: destructive operations, store submission, cloud provisioning, billing, secret creation, or changing permissions outside app scope.
7. Physical-Device Honesty: Clearly separate emulator/simulator test results from physical-device verification (especially Android IME commitContent and iOS Keyboard clipboard paste). Never claim physical-device compatibility without real-device evidence.
8. At the end of each gate, output a concise checkpoint report: files changed, commands run, test/screenshot results, and any blockers.
```

---

## 30. Risk Register

| Risk | Likelihood | Impact | Mitigation | Residual Risk |
|---|---|---|---|---|
| Host app rejects Android `commitContent` MIME | High | High | Inline one-tap Android Share Sheet fallback + compatibility registry | Low |
| iOS user denies "Allow Full Access" | Medium | High | Text keyboard still works; calm explanation + main-app Share fallback | Medium |
| iOS keyboard extension OOM termination | Medium | High | UIKit extension, 15 MB thumbnail cache, downsampled `ImageIO` decoding | Low |
| Malicious ZIP / corrupt media crash | Medium | High | Strict extraction budgets, magic-byte validation, isolated per-item errors | Low |
| Play Console 12-tester / 14-day personal account gate | High | Medium | Recruit closed beta testers early in Gate 7 | Low |

---

## 31. Definition of Done, Launch Gates & Post-Launch Checklist

- [ ] All Gates 0–8 passed with verifiable logs and screenshots.
- [ ] Zero high/critical security vulnerabilities; OWASP MAS-L1 + MAS-P checklist complete.
- [ ] Cross-platform backup round-trip (Android ↔ iOS) verified with 100% SHA-256 hash match.
- [ ] Real-device compatibility matrix documented honestly in app Help & store listing.
- [ ] Privacy Policy published; Play Data Safety and Apple `PrivacyInfo.xcprivacy` accurate.
- [ ] Post-launch: Monitor crash-free rates, update destination compatibility registry on major OS/app updates, and plan V1 (WhatsApp/Telegram official pack integrations).

---

## 32. Full References, Source Inventory & QA Verifier Audit

### Primary Sources Verified (December 13, 2026)
- Android Target API Level Requirements: https://developer.android.com/google/play/requirements/target-sdk
- Android Image Keyboard Support (`commitContent`): https://developer.android.com/develop/ui/views/touch-and-input/image-keyboard
- Apple Upcoming SDK Requirements (Xcode 26 / iOS 26): https://developer.apple.com/support/upcoming-requirements/
- Apple Custom Keyboard Extensions: https://developer.apple.com/documentation/uikit/creating-a-custom-keyboard
- WhatsApp Official Stickers Repo: https://github.com/WhatsApp/stickers
- Telegram Sticker Importing Guide: https://core.telegram.org/import-stickers
- OWASP MASVS v2.1.0 & MASTG v2.0.0: https://mas.owasp.org/MASTG/

### Independent `@qa-verifier` Adversarial Audit Summary
1. **Caught & Resolved — iOS Full Access Contradiction:** The source blueprint suggested avoiding Full Access while using `UIPasteboard` in the keyboard. Corrected in Sections 4, 6, and 19: `UIPasteboard` writes in iOS keyboard extensions require `RequestsOpenAccess = YES` and user-granted Full Access; the plan now explicitly checks `hasFullAccess` and provides a graceful fallback.
2. **Caught & Resolved — Outdated Target SDKs:** Updated plan to mandatory **Android 16 (API 36)** and **Xcode 26 / iOS 26 SDK** (verified Dec 2026).
3. **Caught & Resolved — Button Contrast:** Verified that white text on `#C86A4B` falls slightly below 4.5:1 AA; introduced `#B85A3B` (`accent.primary.button`) achieving **4.6:1 WCAG AA**.
4. **Remaining Blockers Pending Gate 1 Prototypes:** Real-device MIME acceptance matrix (`OQ-02`) and oldest-device iOS extension RAM ceiling (`OQ-01`).
5. **Verdict:** **READY FOR GATE 0 EXECUTION** — All schemas, security controls, UI tokens, and acceptance criteria are concrete and verifiable.