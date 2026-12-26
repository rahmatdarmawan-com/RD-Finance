# RD Finance — Cloudflare Worker AI Gateway

This optional backend provides a standalone proxy between **RD Finance Android** and the **Google Gemini API** if you ever want to operate outside Firebase AI Logic.

## Prerequisites
- Node.js 20+
- Cloudflare account + Wrangler CLI (`npx wrangler login`)
- A Google Gemini API key (stored **only** as a Cloudflare Worker secret, never in the Android APK)

## 1. Install Dependencies
```bash
cd backend/cloudflare-worker
npm install
```

## 2. Optional: Create KV Namespace for Persistent Quotas
```bash
npx wrangler kv namespace create RD_AI_QUOTA
```
Uncomment `[[kv_namespaces]]` in `wrangler.toml` and insert the generated namespace ID.

## 3. Configure Secrets Securely
Never place API keys inside `wrangler.toml`, GitHub, or Android source files.
```bash
npx wrangler secret put GEMINI_API_KEY
npx wrangler secret put GATEWAY_SIGNING_SECRET
```
- `GEMINI_API_KEY`: Your Gemini API key from Google AI Studio / Google Cloud.
- `GATEWAY_SIGNING_SECRET`: A long random string used to verify timestamped HMAC-SHA256 request signatures (for strongest production abuse resistance, pair this with Play Integrity / device attestation tokens).

## 4. Verify Model Names & Deploy
Check `GEMINI_PRIMARY_MODEL` and `GEMINI_FALLBACK_MODEL` in `wrangler.toml`, then deploy:
```bash
npm run typecheck
npm run deploy
```

## 5. Health Check
```bash
curl https://<your-worker-subdomain>.workers.dev/health
```
Expected response: `{"ok":true,"service":"rd-finance-ai-gateway"}`

## Privacy Guarantees
- Operational logs emit only `{ requestId, mode, status, ms }`.
- User prompts, financial figures, receipt images, and audio bytes are never logged or stored.
- All responses return `Cache-Control: no-store`.
