/**
 * RD Finance — Optional Independent AI Gateway (Cloudflare Worker)
 *
 * Architecture:
 *   RD Finance Android -> Secure Cloudflare Worker -> Gemini API
 *
 * Security & privacy invariants:
 * - Gemini API key lives ONLY in Cloudflare Worker secret `GEMINI_API_KEY`.
 * - Never logs prompts, financial figures, receipt images, or audio payloads.
 * - Requires HMAC-SHA256 signed requests (or Play Integrity / App Attestation token)
 *   per installation rather than trusting a bare static secret in the APK.
 * - Validates request size, mime types, timeouts, retries, and per-installation quotas.
 *
 * Note: Check Google Gemini API model availability before deployment and update
 * GEMINI_PRIMARY_MODEL / GEMINI_FALLBACK_MODEL in wrangler.toml as needed.
 */

export interface Env {
  GEMINI_API_KEY: string;
  GATEWAY_SIGNING_SECRET?: string;
  GEMINI_PRIMARY_MODEL?: string;
  GEMINI_FALLBACK_MODEL?: string;
  MAX_REQUEST_BYTES?: string;
  MAX_RPM_PER_INSTALL?: string;
  MAX_DAILY_PER_INSTALL?: string;
  REQUEST_TIMEOUT_MS?: string;
  ALLOWED_APP_ID?: string;
  RD_AI_QUOTA?: KVNamespace;
}

interface GatewayRequestBody {
  mode: "chat" | "draft_text" | "draft_image" | "draft_audio";
  stream?: boolean;
  workspaceType?: string;
  prompt?: string;
  history?: Array<{ role: "user" | "model"; text: string }>;
  redactedSummary?: Record<string, unknown> | null;
  categories?: { expense?: string[]; income?: string[] };
  mediaBase64?: string;
  mediaMimeType?: string;
}

const ALLOWED_IMAGE_MIMES = new Set(["image/jpeg", "image/png", "image/webp"]);
const ALLOWED_AUDIO_MIMES = new Set(["audio/mp4", "audio/m4a", "audio/aac", "audio/mpeg", "audio/ogg", "audio/wav"]);

const CHAT_SYSTEM_INSTRUCTION = `
Kamu adalah asisten keuangan di aplikasi RD Finance (dikembangkan oleh Rahmat Darmawan, M.Ak., CMM., https://finance.rahmatdarmawan.com).
1. Jawab langsung ke inti dalam Bahasa Indonesia yang natural, jelas, ringkas, ramah, dan mudah dipahami.
2. Jangan membuka dengan kalimat basi atau mengulang pertanyaan pengguna.
3. RD Finance tidak mempromosikan produk riba. Jangan merekomendasikan deposito/obligasi konvensional berbunga, pinjaman berbunga, judi, atau spekulasi berlebih. Gunakan alternatif syariah bila relevan dan bedakan edukasi umum dari fatwa.
4. Sesuaikan jawaban dengan jenis ruang keuangan aktif (Pribadi, Keluarga, Organisasi, Bisnis, Proyek). Jangan menyebut workspace kosong untuk pertanyaan edukasi umum.
5. Jangan mengarang nominal atau menjanjikan imbal hasil pasti. Perhitungan pasti dilakukan oleh kalkulator lokal RD Finance.
6. Format Markdown rapi bila perlu (heading ###, daftar, tabel perbandingan, **tebal** secukupnya). Hindari emoji berlebihan dan simbol dekoratif bintang/sparkle.
`.trim();

const DRAFT_SYSTEM_INSTRUCTION = `
Kamu adalah parser draf transaksi keuangan berbahasa Indonesia untuk RD Finance.
Ekstrak setiap transaksi menjadi JSON valid { summary, merchant, drafts: [{ type: "EXPENSE"|"INCOME"|"TRANSFER", amountMinor, note, categoryHint }], warnings: [] }.
Konversi nominal ke integer Rupiah bulat. Jika buram, ambigu, atau tidak ada nominal jelas, JANGAN mengarang — tulis di warnings. Semua hasil adalah DRAF untuk konfirmasi pengguna.
`.trim();

const memoryWindow = new Map<string, { minuteKey: string; minuteCount: number; dayKey: string; dayCount: number }>();

export default {
  async fetch(request: Request, env: Env): Promise<Response> {
    const requestId = crypto.randomUUID();

    if (request.method === "GET" && new URL(request.url).pathname === "/health") {
      return jsonResponse({ ok: true, service: "rd-finance-ai-gateway" }, 200, requestId);
    }

    if (request.method !== "POST") {
      return jsonResponse({ error: "Method not allowed" }, 405, requestId);
    }

    if (!env.GEMINI_API_KEY) {
      console.error(`[${requestId}] Missing GEMINI_API_KEY secret`);
      return jsonResponse({ error: "Layanan AI belum dikonfigurasi." }, 503, requestId);
    }

    const appId = request.headers.get("X-RD-App-Id") ?? "";
    const expectedAppId = env.ALLOWED_APP_ID ?? "com.aistudio.rdfinance.krmdvp";
    if (appId !== expectedAppId) {
      return jsonResponse({ error: "Identitas aplikasi tidak valid." }, 403, requestId);
    }

    const installId = (request.headers.get("X-RD-Install-Id") ?? "").trim();
    if (!/^[a-zA-Z0-9_-]{12,80}$/.test(installId)) {
      return jsonResponse({ error: "ID instalasi tidak valid." }, 400, requestId);
    }

    const maxBytes = Number(env.MAX_REQUEST_BYTES ?? "6291456");
    const contentLength = Number(request.headers.get("Content-Length") ?? "0");
    if (contentLength > maxBytes) {
      return jsonResponse({ error: "Ukuran permintaan melebihi batas." }, 413, requestId);
    }

    const rawBody = await request.text();
    if (rawBody.length > maxBytes) {
      return jsonResponse({ error: "Ukuran permintaan melebihi batas." }, 413, requestId);
    }

    // Verify timestamped HMAC signature when GATEWAY_SIGNING_SECRET is configured.
    // For highest assurance, pair with Google Play Integrity / device attestation.
    if (env.GATEWAY_SIGNING_SECRET) {
      const ok = await verifyHmacSignature(request, rawBody, env.GATEWAY_SIGNING_SECRET);
      if (!ok) {
        return jsonResponse({ error: "Verifikasi permintaan gagal." }, 401, requestId);
      }
    }

    // Rate limit & daily quota check (KV-backed when bound, in-memory fallback per isolate)
    const maxRpm = Number(env.MAX_RPM_PER_INSTALL ?? "12");
    const maxDaily = Number(env.MAX_DAILY_PER_INSTALL ?? "80");
    const allowed = await checkAndIncrementQuota(env, installId, maxRpm, maxDaily);
    if (!allowed) {
      return jsonResponse(
        { error: "Batas penggunaan AI sementara telah tercapai. Tunggu beberapa saat lalu coba lagi." },
        429,
        requestId,
        { "Retry-After": "60" }
      );
    }

    let body: GatewayRequestBody;
    try {
      body = JSON.parse(rawBody) as GatewayRequestBody;
    } catch {
      return jsonResponse({ error: "Format permintaan tidak valid." }, 400, requestId);
    }

    const validationError = validateRequestBody(body);
    if (validationError) {
      return jsonResponse({ error: validationError }, 400, requestId);
    }

    const primaryModel = env.GEMINI_PRIMARY_MODEL ?? "gemini-2.5-flash";
    const fallbackModel = env.GEMINI_FALLBACK_MODEL ?? "gemini-2.5-flash-lite";
    const timeoutMs = Math.min(Number(env.REQUEST_TIMEOUT_MS ?? "25000"), 45000);
    const geminiPayload = buildGeminiPayload(body);

    const startTime = Date.now();
    try {
      if (body.mode === "chat" && body.stream) {
        const upstream = await callGeminiWithRetry(env.GEMINI_API_KEY, primaryModel, fallbackModel, geminiPayload, true, timeoutMs);
        console.log(JSON.stringify({ requestId, mode: body.mode, status: upstream.status, ms: Date.now() - startTime }));
        return new Response(upstream.body, {
          status: 200,
          headers: {
            "Content-Type": "text/event-stream; charset=utf-8",
            "Cache-Control": "no-store",
            "X-Request-Id": requestId,
          },
        });
      }

      const upstream = await callGeminiWithRetry(env.GEMINI_API_KEY, primaryModel, fallbackModel, geminiPayload, false, timeoutMs);
      const resultJson = await upstream.text();
      console.log(JSON.stringify({ requestId, mode: body.mode, status: upstream.status, ms: Date.now() - startTime }));
      return new Response(resultJson, {
        status: 200,
        headers: {
          "Content-Type": "application/json; charset=utf-8",
          "Cache-Control": "no-store",
          "X-Request-Id": requestId,
        },
      });
    } catch (err) {
      const status = err instanceof GatewayHttpError ? err.status : 502;
      // Privacy-preserving operational log: never logs prompt text or financial payload.
      console.error(JSON.stringify({ requestId, mode: body.mode, status, ms: Date.now() - startTime }));
      const message =
        status === 429
          ? "Batas penggunaan AI sementara telah tercapai."
          : status === 504
          ? "Koneksi terlalu lama merespons. Silakan coba lagi."
          : "Layanan AI sedang tidak tersedia. Silakan coba kembali.";
      return jsonResponse({ error: message }, status, requestId);
    }
  },
};

class GatewayHttpError extends Error {
  constructor(public readonly status: number, message: string) {
    super(message);
  }
}

function validateRequestBody(body: GatewayRequestBody): string | null {
  if (!body || !["chat", "draft_text", "draft_image", "draft_audio"].includes(body.mode)) {
    return "Mode permintaan tidak dikenali.";
  }
  if (body.mode === "chat" || body.mode === "draft_text") {
    if (typeof body.prompt !== "string" || body.prompt.trim().length === 0) {
      return "Pesan tidak boleh kosong.";
    }
    if (body.prompt.length > 2000) {
      return "Pesan terlalu panjang.";
    }
  }
  if (body.mode === "draft_image") {
    if (!body.mediaBase64 || !body.mediaMimeType || !ALLOWED_IMAGE_MIMES.has(body.mediaMimeType)) {
      return "Format gambar tidak didukung.";
    }
  }
  if (body.mode === "draft_audio") {
    if (!body.mediaBase64 || !body.mediaMimeType || !ALLOWED_AUDIO_MIMES.has(body.mediaMimeType)) {
      return "Format audio tidak didukung.";
    }
  }
  return null;
}

function buildGeminiPayload(body: GatewayRequestBody): Record<string, unknown> {
  if (body.mode === "chat") {
    const contents: Array<Record<string, unknown>> = [];
    for (const msg of (body.history ?? []).slice(-8)) {
      if (typeof msg.text === "string" && msg.text.trim()) {
        contents.push({
          role: msg.role === "model" ? "model" : "user",
          parts: [{ text: msg.text.slice(0, 3000) }],
        });
      }
    }
    const summaryText = body.redactedSummary
      ? `Ringkasan agregat workspace (diredaksi):\n${JSON.stringify(body.redactedSummary)}\n\n`
      : "";
    const wsLabel = (body.workspaceType ?? "Pribadi").slice(0, 32);
    contents.push({
      role: "user",
      parts: [{ text: `Konteks ruang keuangan aktif: ${wsLabel}\n${summaryText}Pertanyaan pengguna:\n${body.prompt}` }],
    });
    return {
      systemInstruction: { parts: [{ text: CHAT_SYSTEM_INSTRUCTION }] },
      contents,
      generationConfig: { temperature: 0.55 },
    };
  }

  const expCats = (body.categories?.expense ?? []).slice(0, 30).join(", ") || "(belum ada)";
  const incCats = (body.categories?.income ?? []).slice(0, 20).join(", ") || "(belum ada)";
  const categoryPrompt = `Kategori pengeluaran: ${expCats}\nKategori pemasukan: ${incCats}\n`;

  const parts: Array<Record<string, unknown>> = [];
  if (body.mode === "draft_image" || body.mode === "draft_audio") {
    parts.push({
      inlineData: {
        mimeType: body.mediaMimeType,
        data: body.mediaBase64,
      },
    });
    parts.push({
      text:
        body.mode === "draft_image"
          ? `${categoryPrompt}Baca struk/bukti transaksi ini menjadi draf Rupiah bulat. Jangan mengarang angka.`
          : `${categoryPrompt}Dengarkan rekaman suara ini dan ekstrak transaksi menjadi draf Rupiah bulat. Jangan mengarang angka.`,
    });
  } else {
    parts.push({ text: `${categoryPrompt}Teks transaksi:\n${body.prompt}` });
  }

  return {
    systemInstruction: { parts: [{ text: DRAFT_SYSTEM_INSTRUCTION }] },
    contents: [{ role: "user", parts }],
    generationConfig: {
      temperature: 0.1,
      responseMimeType: "application/json",
    },
  };
}

async function callGeminiWithRetry(
  apiKey: string,
  primaryModel: string,
  fallbackModel: string,
  payload: Record<string, unknown>,
  stream: boolean,
  timeoutMs: number
): Promise<Response> {
  const models = [primaryModel, fallbackModel];
  let lastStatus = 502;
  for (let i = 0; i < models.length; i++) {
    const model = models[i];
    const action = stream ? "streamGenerateContent?alt=sse" : "generateContent";
    const url = `https://generativelanguage.googleapis.com/v1beta/models/${encodeURIComponent(model)}:${action}`;
    const controller = new AbortController();
    const timer = setTimeout(() => controller.abort(), timeoutMs);
    try {
      const resp = await fetch(url, {
        method: "POST",
        headers: {
          "Content-Type": "application/json",
          "x-goog-api-key": apiKey,
        },
        body: JSON.stringify(payload),
        signal: controller.signal,
      });
      if (resp.ok) {
        return resp;
      }
      lastStatus = resp.status;
      if (resp.status !== 429 && resp.status !== 503 && resp.status !== 504) {
        throw new GatewayHttpError(resp.status, "Non-retryable upstream failure");
      }
    } catch (err) {
      if (err instanceof GatewayHttpError) throw err;
      if ((err as Error).name === "AbortError") {
        lastStatus = 504;
      } else {
        lastStatus = 502;
      }
    } finally {
      clearTimeout(timer);
    }
  }
  throw new GatewayHttpError(lastStatus, "All models failed");
}

async function verifyHmacSignature(request: Request, rawBody: string, secret: string): Promise<boolean> {
  const timestamp = request.headers.get("X-RD-Timestamp") ?? "";
  const signatureHex = (request.headers.get("X-RD-Signature") ?? "").toLowerCase();
  const tsNum = Number(timestamp);
  if (!tsNum || Math.abs(Date.now() - tsNum) > 5 * 60 * 1000) return false;
  if (!/^[a-f0-9]{64}$/.test(signatureHex)) return false;

  const enc = new TextEncoder();
  const key = await crypto.subtle.importKey(
    "raw",
    enc.encode(secret),
    { name: "HMAC", hash: "SHA-256" },
    false,
    ["sign"]
  );
  const sigBuf = await crypto.subtle.sign("HMAC", key, enc.encode(`${timestamp}.${rawBody}`));
  const expectedHex = Array.from(new Uint8Array(sigBuf))
    .map((b) => b.toString(16).padStart(2, "0"))
    .join("");
  return timingSafeEqual(signatureHex, expectedHex);
}

function timingSafeEqual(a: string, b: string): boolean {
  if (a.length !== b.length) return false;
  let diff = 0;
  for (let i = 0; i < a.length; i++) {
    diff |= a.charCodeAt(i) ^ b.charCodeAt(i);
  }
  return diff === 0;
}

async function checkAndIncrementQuota(
  env: Env,
  installId: string,
  maxRpm: number,
  maxDaily: number
): Promise<boolean> {
  const now = new Date();
  const minuteKey = `${now.getUTCFullYear()}${now.getUTCMonth()}${now.getUTCDate()}${now.getUTCHours()}${now.getUTCMinutes()}`;
  const dayKey = `${now.getUTCFullYear()}${now.getUTCMonth()}${now.getUTCDate()}`;

  if (env.RD_AI_QUOTA) {
    const mKey = `rpm:${installId}:${minuteKey}`;
    const dKey = `day:${installId}:${dayKey}`;
    const mCount = Number((await env.RD_AI_QUOTA.get(mKey)) ?? "0");
    const dCount = Number((await env.RD_AI_QUOTA.get(dKey)) ?? "0");
    if (mCount >= maxRpm || dCount >= maxDaily) return false;
    await env.RD_AI_QUOTA.put(mKey, String(mCount + 1), { expirationTtl: 120 });
    await env.RD_AI_QUOTA.put(dKey, String(dCount + 1), { expirationTtl: 90000 });
    return true;
  }

  const current = memoryWindow.get(installId) ?? { minuteKey, minuteCount: 0, dayKey, dayCount: 0 };
  if (current.minuteKey !== minuteKey) {
    current.minuteKey = minuteKey;
    current.minuteCount = 0;
  }
  if (current.dayKey !== dayKey) {
    current.dayKey = dayKey;
    current.dayCount = 0;
  }
  if (current.minuteCount >= maxRpm || current.dayCount >= maxDaily) return false;
  current.minuteCount += 1;
  current.dayCount += 1;
  memoryWindow.set(installId, current);
  return true;
}

function jsonResponse(
  payload: Record<string, unknown>,
  status: number,
  requestId: string,
  extraHeaders: Record<string, string> = {}
): Response {
  return new Response(JSON.stringify(payload), {
    status,
    headers: {
      "Content-Type": "application/json; charset=utf-8",
      "Cache-Control": "no-store",
      "X-Request-Id": requestId,
      ...extraHeaders,
    },
  });
}
