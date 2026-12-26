# Security and Privacy Report — RD Finance Android

## Privacy Architecture
**Your money. Your data. Your control.**
- All financial records, workspaces, accounts, categories, budgets, and double-entry journals remain **100% local** in an encrypted SQLCipher Room database on the user's device.
- No centralized database stores user financial records.
- Non-AI features (ledger, budgets, reports, calculators, backup/restore, CSV/XLSX export) work fully offline.

## Cloud AI Safeguards
- **Explicit Consent**: Users must opt in on the consent screen before any chat, text draft, voice note, or receipt image is sent.
- **Minimal Redacted Payload**: When aggregate summary sharing is enabled, `RdAiPayloadRedactor` sends only monthly totals, top category names/percentages, workspace type, and balance status — never account names, account numbers, transaction notes, OTPs, credentials, or raw ledger entries.
- **Payload Transparency**: Users can inspect the exact redacted JSON payload before or during chat via the eye icon.
- **No Unattended DB Writes**: AI outputs are read-only explanations or reviewable drafts requiring explicit user confirmation before posting to the ledger.
- **No API Keys in Client**: Neither Kotlin source code nor `BuildConfig` contains a Gemini API key.
- **Error Sanitization**: `RdAiErrorFormatter` maps failures to plain Indonesian messages without leaking stack traces, internal JSON, or credentials.

## Markdown & Link Safety
- Accidental HTML markup tags (`<br>`, `<b>`, etc.) are stripped safely without rendering arbitrary HTML/WebView content.
- Hyperlinks strictly allow only `http://` and `https://` schemes (`javascript:`, `data:`, and `file:` URIs are blocked).
- Comparison operators (`saldo > 0`, `x < 10`) are preserved literally.

## Operational Controls
- Local App Lock (PIN / biometric authentication) preserved.
- `android:allowBackup="false"` remains enforced to prevent unencrypted cloud backups of sensitive financial state.
- Optional Cloudflare Worker gateway (`backend/cloudflare-worker/`) emits privacy-preserving logs (`requestId`, `mode`, `status`, `ms`) with zero prompt or financial payload logging, enforces request-size limits, MIME allowlists, rate limits, daily quotas, timeouts, and timestamped HMAC-SHA256 verification.

## Notes for Independent Release Distribution
- Ensure **release** builds (not debug builds) are distributed so `RecaptchaAppCheckProviderFactory` protects Firebase AI Logic traffic.
- All user-facing AI diagnostics screens, APK fingerprint displays, and technical configuration menus have been removed from production builds.
- Internal troubleshooting uses sanitized Logcat-only logging (`RdInternalAiLogger`, tag `RdAiInternal`) that redacts `AIza...` keys, JWTs, `Bearer` tokens, and opaque strings ≥ 60 characters; it never logs prompts, financial records, receipts, audio, or user identity data.
- `app/build.gradle.kts` enforces `MissingGoogleServicesStrategy.ERROR` and runs `verifyReleaseFirebaseConfig` during release builds to guarantee Firebase resources and manifest providers are present, `debuggable` is disabled, and forbidden diagnostic screens/strings are absent.
- **Residual hardening note**: `firebase-appcheck-debug` remains declared under `implementation` to preserve the project template layout, though usage is strictly gated behind `if (BuildConfig.DEBUG)` in `AppCheckConfig.kt`. Moving it to `debugImplementation` with separate `src/debug` and `src/release` provider initializers is a recommended follow-up hardening step.
- Never commit `my-upload-key.jks`, `.env`, `GEMINI_API_KEY`, or real user backup files to any repository.

