# Changelog — RD Finance Android

## Unreleased — AI Integration, Markdown Rendering & UX Refinement
### Added
- Native Kotlin/Compose Markdown renderer (`RdMarkdownRenderer.kt`) supporting H1–H4 headings, dividers, nested bullet/numbered lists, blockquotes, fenced code blocks, responsive financial tables, nested bold/italic formatting, safe `http`/`https` links, LaTeX math simplification, and streaming delimiter stabilization.
- Unit test suite (`RdMarkdownParserTest.kt`) covering Markdown parsing, screenshot nested bold/italic edge case, currency/math/operator preservation, unsafe link blocking, streaming buffering, HTML stripping, and sanitized error formatting.
- Asisten message action bar: **Salin** (clean plain text with confirmation feedback), **Bagikan** (Android share sheet), and **Ulangi** (regenerate last response).
- Smart streaming auto-scroll that respects manual scrolling up, paired with a floating scroll-to-bottom control.
- Proper `imePadding()` keyboard inset handling on Asisten composer and automatic preservation of failed prompts in the input box.
- Optional standalone Cloudflare Worker AI Gateway (`backend/cloudflare-worker/`) with deployment instructions (`README.md`).
- Documentation: `AI_INTEGRATION_GUIDE.md`, `SECURITY_AND_PRIVACY_REPORT.md`, `VERIFICATION_REPORT.md`.

### Changed
- Revised `CHAT_SYSTEM_PROMPT` and `DRAFT_SYSTEM_PROMPT` in `FirebaseRdAiService.kt` for direct, natural Indonesian responses, Islamic financial principles (no promoting riba; sharia-compliant framing; clear education vs fatwa separation), workspace-aware context, and suppressing unnecessary empty-workspace notices on general questions.
- Updated `RdAiPayloadRedactor` to include `has_data` and passed active `workspaceTypeLabel` from `RdAiViewModel`.
- Hardened `RdAiErrorFormatter` so raw internal strings, stack traces, and JSON details are never surfaced to users.
- Stretched the editorial lime vertical margin rule to match the full height of multi-paragraph AI responses.

### Preserved
- All existing features, SQLCipher local database schema, workspaces, accounting logic, Zakat & Haul home card, Reports playground dashboard, camera receipt scanner, voice note recorder, CSV/XLSX exports, App Lock, and `applicationId = "com.aistudio.rdfinance.krmdvp"`.

## Unreleased — Critical Firebase Initialization Fix & Production Cleanup
### Fixed
- Resolved the root cause of `IllegalStateException: Default FirebaseApp is not initialized` on independently installed signed release APKs:
  - Switched `googleServices { missingGoogleServicesStrategy }` in `app/build.gradle.kts` from `WARN` to `ERROR` so release builds fail fast instead of silently compiling without Firebase configuration.
  - Added idempotent Application-level initialization (`initializeReleaseFirebaseAndAppCheck(this)`) inside `RdFinanceApplication.onCreate()` with strict order: `Application` → `FirebaseApp` init (default init with compiled `R.string.*` `FirebaseOptions` fallback) → `projectId` verification → `RecaptchaAppCheckProviderFactory` installation (release) → 20s App Check token preflight → `Firebase.ai(app = ...)`.
  - Kept offline SQLCipher Room features fully operational even if Firebase initialization fails.

### Added
- `RdInternalAiLogger` in `AppCheckConfig.kt` for sanitized developer-only Logcat diagnostics (tag `RdAiInternal`) that redacts keys, JWTs, Bearer tokens, and long opaque strings.
- `verifyReleaseFirebaseConfig` Gradle task validating `app/google-services.json`, generated/packaged release resources, merged release manifest (`RdFinanceApplication`, `FirebaseInitProvider`, non-debuggable), and absence of removed diagnostic files/strings.
- `RdFirebaseInitAndSecurityTest.kt` covering logger sanitization, error category extraction, natural Indonesian error formatting, and Robolectric idempotent Firebase initialization.

### Removed
- All user-facing AI diagnostics and technical configuration UI (`AiDiagnosticsScreen.kt`, `RdAiDiagnosticsRunner.kt`, `RdAiDiagnosticsTest.kt`, `AppDestination.AiDiagnostics`, and the `Diagnostik Koneksi AI` settings row).

### Changed
- `RdAiErrorFormatter` now returns natural Indonesian messages scoped to chat, text draft, receipt, and voice contexts without technical codes or diagnostic screen references.
- Hardened `proguard-rules.pro` with explicit `-keep` rules for Firebase AI, App Check, reCAPTCHA, Play Integrity, GMS Tasks, and `@JavascriptInterface`.
- Preserved `.github/workflows/build-release.yml`, `KEY_ALIAS` signing configuration (`System.getenv("KEY_ALIAS") ?: "upload"`), and inactive `backend/cloudflare-worker/` backup architecture.

