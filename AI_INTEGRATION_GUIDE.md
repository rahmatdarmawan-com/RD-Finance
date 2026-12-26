# AI Integration Guide — RD Finance Android

## 1. Current Active Architecture (Firebase AI Logic)
RD Finance currently runs **Firebase AI Logic** (`Firebase.ai(backend = GenerativeBackend.googleAI())`) with:
- Primary model: `gemini-4-hydrogen` (`ThinkingLevel.LOW`)
- Automatic failover: `gemini-3.5-flash-lite` (`ThinkingLevel.MINIMAL`) on timeout, HTTP 429/503/504, or quota exhaustion
- Security: **Firebase App Check** (no Gemini API key embedded inside the APK)
  - Release builds use `RecaptchaAppCheckProviderFactory` with `recaptcha_site_key` bundled in `app/src/main/res/values/firebase_applet_config.xml`.
  - Debug builds use `DebugAppCheckProviderFactory` (requires a registered debug token).

### Does AI Work Independently Outside Google AI Studio?
- **Yes for properly signed Release APKs/AABs** distributed via website, Google Drive, GitHub Releases, Firebase App Distribution, Galaxy Store, AppGallery, or Google Play Store — as long as the device has internet access.
- **No for raw Debug APKs** unless the device's debug token is registered in Firebase App Check Console. Never distribute debug builds to end users.

### Trade-Off Comparison
| Aspect | Firebase AI Logic (Active) | Cloudflare Worker Gateway (Included Optional) |
| :--- | :--- | :--- |
| API key in APK | None | None |
| Independent release APK | Yes (reCAPTCHA App Check) | Yes (HTTPS + HMAC/attestation) |
| Custom per-install daily quota | Firebase project quotas | Full custom KV quota & RPM control |
| Model switching without APK update | Via Firebase Remote Config | Via `wrangler.toml` `[vars]` |
| Setup effort | Already configured | Requires Cloudflare account & Worker deploy |

## 2. Optional Cloudflare Worker Migration Path
The complete standalone gateway lives under `backend/cloudflare-worker/`. To switch later:
1. Deploy `backend/cloudflare-worker/` following its `README.md`.
2. Add an `RdAiService` implementation (e.g., `WorkerRdAiService`) calling the Worker HTTPS endpoint and mapping SSE chunks to `RdAiStreamEvent`.
3. Pass `WorkerRdAiService()` into `RdAiViewModel` without changing any UI, Markdown rendering, database, or draft-review logic.

## 3. Markdown & Streaming Renderer
`app/src/main/java/com/example/feature/ai/RdMarkdownRenderer.kt` implements:
- Pure Kotlin AST parser (`RdMarkdownParser`) with zero extra dependencies
- Block support: H1–H4 headings, dividers (`---`), numbered/bullet/nested lists, blockquotes, fenced code blocks, responsive financial tables (horizontal scroll for 3+ columns)
- Inline support: nested **bold** + *italic* (`**Prinsip *High Risk, High Return***`), strikethrough, inline code, safe `http`/`https` hyperlinks only (blocks `javascript:`/`data:`)
- Literal preservation: `Rp2.500.000`, `2,5%`, `5 * 4 = 20`, `saldo > 0`, `x < 10`, `snake_case`, and LaTeX simplification (`\frac{a}{b}`, `\times`, `\approx`)
- Streaming stabilization (`stabilizeStreamingMarkdown`) to hide unclosed delimiters mid-stream
- Plain-text conversion (`toPlainText`) for clean Copy / Share actions

## 4. Updated AI System Instructions
Located in `app/src/main/java/com/example/core/ai/FirebaseRdAiService.kt` (`CHAT_SYSTEM_PROMPT` & `DRAFT_SYSTEM_PROMPT`):
- Direct, natural Indonesian (no repetitive question echoing or filler openers)
- Respects Islamic financial principles (no promoting riba, interest-based deposits/bonds/loans, gambling, or excessive speculation; prefers sharia-compliant framing; distinguishes general education from fatwa)
- Workspace-aware (`Pribadi`, `Keluarga`, `Organisasi`, `Bisnis`, `Proyek`) and avoids announcing empty workspaces on general education questions
- Keeps RD Finance deterministic local calculators authoritative for balances, budgets, zakat, inheritance, and RAB
- Drafts always require explicit user review and confirmation before writing to SQLCipher Room
