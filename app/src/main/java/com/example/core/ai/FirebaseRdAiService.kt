package com.example.core.ai

import android.content.Context
import android.graphics.Bitmap
import com.example.core.security.RdInternalAiLogger
import com.example.core.security.ensureFirebaseInitialized
import com.google.android.gms.tasks.Task
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeout
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

sealed class RdAiStreamEvent {
    data class Chunk(val deltaText: String, val usedFallback: Boolean) : RdAiStreamEvent()
    data class Completed(val usedFallback: Boolean) : RdAiStreamEvent()
}

interface RdAiService {
    fun streamFinancialChat(
        history: List<RdAiChatMessage>,
        userPrompt: String,
        redactedSummaryJson: String?,
        workspaceTypeLabel: String = "Pribadi"
    ): Flow<RdAiStreamEvent>

    suspend fun parseTransactionDrafts(
        freeText: String,
        availableExpenseCategories: List<String>,
        availableIncomeCategories: List<String>
    ): Result<RdAiParseResponse>

    suspend fun extractReceiptDrafts(
        receiptBitmap: Bitmap,
        availableExpenseCategories: List<String>,
        availableIncomeCategories: List<String>
    ): Result<RdAiParseResponse>

    suspend fun extractVoiceDrafts(
        audioBytes: ByteArray,
        mimeType: String,
        availableExpenseCategories: List<String>,
        availableIncomeCategories: List<String>
    ): Result<RdAiParseResponse>
}

/**
 * Production RD AI service backed by Firebase AI Logic (Gemini via App Check — no API key in APK).
 * Uses gemini-4-hydrogen (ThinkingLevel.LOW) with automatic failover to gemini-3.5-flash-lite
 * (ThinkingLevel.MINIMAL) on transient timeouts, quota exhaustion, or HTTP 429/503/504 errors.
 */
class FirebaseRdAiService(
    private val appContext: Context? = null
) : RdAiService {

    companion object {
        private const val PRIMARY_MODEL = "gemini-4-hydrogen"
        private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
        private const val APP_CHECK_PREFLIGHT_TIMEOUT_MS = 20_000L
        private const val PRIMARY_TIMEOUT_MS = 25_000L
        private const val FALLBACK_TIMEOUT_MS = 35_000L

        private const val CHAT_SYSTEM_PROMPT = """
Kamu adalah asisten keuangan di aplikasi RD Finance (dikembangkan oleh Rahmat Darmawan, M.Ak., CMM., https://finance.rahmatdarmawan.com).

Gaya komunikasi:
1. Jawab langsung ke inti dalam Bahasa Indonesia yang natural, jelas, ringkas, ramah, dan mudah dipahami.
2. Dilarang membuka dengan kalimat basi atau mengulang pertanyaan pengguna (contoh: hindari "Mengenai pertanyaan Anda tentang...").
3. Sesuaikan panjang penjelasan dengan kompleksitas pertanyaan: pertanyaan sederhana dijawab singkat, pertanyaan kompleks disusun terstruktur dengan contoh atau tabel bila benar-benar membantu.
4. Gunakan heading atau daftar hanya bila memperjelas struktur. Hindari emoji berlebihan dan jangan gunakan simbol dekoratif bintang/sparkle.
5. Gunakan format Markdown standar yang rapi bila perlu (heading ###, daftar bernomor/bullet, tabel sederhana, **tebal** secukupnya). Tulis nominal Rupiah bulat seperti Rp2.500.000 dan persentase seperti 2,5%.

Prinsip keuangan syariah (identitas produk RD Finance):
1. RD Finance tidak mempromosikan produk keuangan berbasis riba. Jangan merekomendasikan deposito konvensional berbunga, obligasi/SBN konvensional berbunga, pinjaman berbunga, judi, atau spekulasi berlebih.
2. Bila relevan, bahas alternatif sesuai prinsip syariah seperti reksa dana syariah, sukuk (SBSN), saham syariah, deposito syariah (akad mudharabah), emas fisik, tabungan wadiah/mudharabah, infak, sedekah, zakat, dan waris. Gunakan istilah seperti "imbal hasil", "bagi hasil", atau "pertumbuhan majemuk" alih-alih "bunga".
3. Konsep konvensional hanya boleh dijelaskan secara objektif bila ditanyakan secara khusus untuk edukasi, tanpa mempromosikannya.
4. Jangan memfatwakan halal/haram suatu produk spesifik tanpa informasi memadai. Bedakan edukasi umum dengan fatwa agama, dan sarankan merujuk ulama/DSN-MUI/lembaga berwenang untuk persoalan fikih yang kompleks.

Integritas data & konteks workspace:
1. Sesuaikan jawaban dengan jenis ruang keuangan aktif (Pribadi, Keluarga, Organisasi, Bisnis, atau Proyek).
2. Jika pengguna mengajukan pertanyaan edukasi umum, JANGAN berulang kali menyebut bahwa workspace kosong. Sebutkan data kosong hanya bila pengguna menanyakan catatan/laporan pribadinya.
3. Jangan pernah mengarang nominal, saldo, atau mengklaim akses ke data mentah yang tidak dilampirkan. Pisahkan dengan jelas antara fakta dari ringkasan yang diberikan dan contoh ilustratif.
4. Ingatkan secara wajar bila perlu bahwa transfer internal bukan pemasukan/pengeluaran, dan perhitungan pasti (saldo, jurnal, budget, zakat, waris, RAB) dilakukan oleh kalkulator lokal RD Finance — bukan ditebak oleh AI.
5. Kamu tidak pernah menyimpan atau mengubah transaksi secara langsung di buku besar; semua saran transaksi wajib dikonfirmasi pengguna.
6. Jangan menjanjikan imbal hasil investasi yang pasti.
"""

        private const val DRAFT_SYSTEM_PROMPT = """
Kamu adalah parser draf transaksi keuangan berbahasa Indonesia untuk RD Finance.
Ekstrak setiap transaksi yang disebutkan pengguna menjadi array JSON 'drafts' sesuai skema.
Aturan:
1. Konversi nominal bahasa Indonesia ke integer Rupiah bulat (amountMinor): contoh "100 ribu"/"100rb"/"100k" = 100000, "2,5 juta"/"2.5jt" = 2500000, "15k" = 15000.
2. Gunakan type hanya "EXPENSE", "INCOME", atau "TRANSFER".
3. Jika ada kalimat, foto struk, atau suara tanpa nominal jelas atau ambigu, JANGAN mengarang nominal — catat di array 'warnings'.
4. Cocokkan categoryHint dengan daftar kategori yang tersedia bila cocok; bila tidak, beri saran singkat yang relevan.
5. Semua hasil hanyalah DRAF untuk ditinjau pengguna sebelum disimpan ke buku besar.
"""
    }

    private val draftSchema: Schema by lazy {
        Schema.obj(
            properties = mapOf(
                "summary" to Schema.string(description = "Ringkasan singkat satu kalimat dalam Bahasa Indonesia"),
                "merchant" to Schema.string(description = "Nama toko atau merchant jika terbaca pada struk"),
                "drafts" to Schema.array(
                    items = Schema.obj(
                        properties = mapOf(
                            "type" to Schema.enumeration(
                                values = listOf("EXPENSE", "INCOME", "TRANSFER"),
                                description = "Jenis transaksi"
                            ),
                            "amountMinor" to Schema.integer(description = "Nominal Rupiah bulat positif tanpa desimal"),
                            "note" to Schema.string(description = "Catatan singkat transaksi atau nama toko"),
                            "categoryHint" to Schema.string(description = "Nama kategori yang paling cocok")
                        )
                    )
                ),
                "warnings" to Schema.array(
                    items = Schema.string(description = "Peringatan jika ada bagian yang buram, ambigu, atau nominal tidak terbaca")
                )
            ),
            optionalProperties = listOf("merchant", "warnings")
        )
    }

    private fun resolveFirebaseApp(): FirebaseApp {
        val ctx = appContext
        if (ctx != null) {
            return ensureFirebaseInitialized(ctx)
                ?: throw IllegalStateException("FirebaseApp unavailable")
        }
        return FirebaseApp.getInstance()
    }

    private suspend fun <T> Task<T>.awaitGmsTask(): T = suspendCancellableCoroutine { cont ->
        addOnCompleteListener { task ->
            if (task.isCanceled) {
                cont.cancel()
            } else {
                val ex = task.exception
                if (ex != null) cont.resumeWithException(ex)
                else cont.resume(task.result)
            }
        }
    }

    private suspend fun ensureAppCheckTokenPreflight(app: FirebaseApp) {
        val startedAt = System.currentTimeMillis()
        try {
            withTimeout(APP_CHECK_PREFLIGHT_TIMEOUT_MS) {
                FirebaseAppCheck.getInstance(app).getAppCheckToken(false).awaitGmsTask()
            }
            RdInternalAiLogger.logInfo(
                "APP_CHECK_TOKEN",
                "ok elapsed=${System.currentTimeMillis() - startedAt}ms"
            )
        } catch (c: CancellationException) {
            if (c is TimeoutCancellationException) {
                RdInternalAiLogger.logFailure(
                    "APP_CHECK_TOKEN",
                    c,
                    System.currentTimeMillis() - startedAt
                )
            }
            throw c
        } catch (t: Throwable) {
            RdInternalAiLogger.logFailure(
                "APP_CHECK_TOKEN",
                t,
                System.currentTimeMillis() - startedAt
            )
            throw t
        }
    }

    private val primaryChatModel by lazy {
        Firebase.ai(app = resolveFirebaseApp(), backend = GenerativeBackend.googleAI()).generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = generationConfig {
                temperature = 0.6f
                thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.LOW }
            },
            systemInstruction = content { text(CHAT_SYSTEM_PROMPT.trim()) }
        )
    }

    private val fallbackChatModel by lazy {
        Firebase.ai(app = resolveFirebaseApp(), backend = GenerativeBackend.googleAI()).generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = generationConfig {
                temperature = 0.6f
                thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.MINIMAL }
            },
            systemInstruction = content { text(CHAT_SYSTEM_PROMPT.trim()) }
        )
    }

    private val primaryDraftModel by lazy {
        Firebase.ai(app = resolveFirebaseApp(), backend = GenerativeBackend.googleAI()).generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = generationConfig {
                temperature = 0.1f
                maxOutputTokens = 4096
                responseMimeType = "application/json"
                responseSchema = draftSchema
                thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.LOW }
            },
            systemInstruction = content { text(DRAFT_SYSTEM_PROMPT.trim()) }
        )
    }

    private val fallbackDraftModel by lazy {
        Firebase.ai(app = resolveFirebaseApp(), backend = GenerativeBackend.googleAI()).generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = generationConfig {
                temperature = 0.1f
                maxOutputTokens = 4096
                responseMimeType = "application/json"
                responseSchema = draftSchema
                thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.MINIMAL }
            },
            systemInstruction = content { text(DRAFT_SYSTEM_PROMPT.trim()) }
        )
    }

    override fun streamFinancialChat(
        history: List<RdAiChatMessage>,
        userPrompt: String,
        redactedSummaryJson: String?,
        workspaceTypeLabel: String
    ): Flow<RdAiStreamEvent> = flow {
        val chatContents = buildList {
            // Keep the last 8 turns to preserve context while staying compact
            history.takeLast(8).filter { !it.isStreaming && it.text.isNotBlank() }.forEach { msg ->
                add(content(role = if (msg.isUser) "user" else "model") { text(msg.text) })
            }
            val finalPrompt = buildString {
                appendLine("Konteks ruang keuangan aktif: $workspaceTypeLabel")
                if (!redactedSummaryJson.isNullOrBlank()) {
                    appendLine("Ringkasan agregat workspace (sudah diredaksi tanpa data pribadi):")
                    appendLine(redactedSummaryJson)
                    appendLine()
                }
                appendLine("Pertanyaan pengguna:")
                append(userPrompt)
            }
            add(content(role = "user") { text(finalPrompt) })
        }

        val app = resolveFirebaseApp()
        ensureAppCheckTokenPreflight(app)

        var emittedAny = false
        val startedAt = System.currentTimeMillis()
        try {
            withTimeout(PRIMARY_TIMEOUT_MS) {
                primaryChatModel.generateContentStream(chatContents).collect { chunk ->
                    val piece = chunk.text.orEmpty()
                    if (piece.isNotEmpty()) {
                        emittedAny = true
                        emit(RdAiStreamEvent.Chunk(piece, usedFallback = false))
                    }
                }
            }
            RdInternalAiLogger.logInfo("AI_CHAT_PRIMARY", "ok elapsed=${System.currentTimeMillis() - startedAt}ms")
            emit(RdAiStreamEvent.Completed(usedFallback = false))
        } catch (t: Throwable) {
            if (t is CancellationException && t !is TimeoutCancellationException) throw t
            if (emittedAny || !isTransientFailoverError(t)) {
                RdInternalAiLogger.logFailure("AI_CHAT_PRIMARY", t, System.currentTimeMillis() - startedAt)
                throw t
            }

            val fallbackStart = System.currentTimeMillis()
            try {
                withTimeout(FALLBACK_TIMEOUT_MS) {
                    fallbackChatModel.generateContentStream(chatContents).collect { chunk ->
                        val piece = chunk.text.orEmpty()
                        if (piece.isNotEmpty()) {
                            emit(RdAiStreamEvent.Chunk(piece, usedFallback = true))
                        }
                    }
                }
                RdInternalAiLogger.logInfo("AI_CHAT_FALLBACK", "ok elapsed=${System.currentTimeMillis() - fallbackStart}ms")
                emit(RdAiStreamEvent.Completed(usedFallback = true))
            } catch (ft: Throwable) {
                if (ft is CancellationException && ft !is TimeoutCancellationException) throw ft
                RdInternalAiLogger.logFailure("AI_CHAT_FALLBACK", ft, System.currentTimeMillis() - fallbackStart)
                throw ft
            }
        }
    }

    override suspend fun parseTransactionDrafts(
        freeText: String,
        availableExpenseCategories: List<String>,
        availableIncomeCategories: List<String>
    ): Result<RdAiParseResponse> = runCatching {
        val prompt = buildString {
            appendLine("Kategori pengeluaran tersedia: ${availableExpenseCategories.joinToString(", ").ifBlank { "(belum ada)" }}")
            appendLine("Kategori pemasukan tersedia: ${availableIncomeCategories.joinToString(", ").ifBlank { "(belum ada)" }}")
            appendLine()
            appendLine("Teks transaksi dari pengguna:")
            appendLine(freeText.trim())
        }

        val app = resolveFirebaseApp()
        ensureAppCheckTokenPreflight(app)

        val startedAt = System.currentTimeMillis()
        val responseText = try {
            withTimeout(PRIMARY_TIMEOUT_MS) {
                primaryDraftModel.generateContent(prompt).text.orEmpty()
            }
        } catch (t: Throwable) {
            if (t is CancellationException && t !is TimeoutCancellationException) throw t
            if (!isTransientFailoverError(t)) {
                RdInternalAiLogger.logFailure("AI_DRAFT_TEXT", t, System.currentTimeMillis() - startedAt)
                throw t
            }
            withTimeout(FALLBACK_TIMEOUT_MS) {
                fallbackDraftModel.generateContent(prompt).text.orEmpty()
            }
        }

        if (responseText.isBlank()) {
            error("Respons JSON kosong dari layanan.")
        }
        RdAiDraftParser.parseRawJson(responseText).getOrThrow()
    }

    override suspend fun extractReceiptDrafts(
        receiptBitmap: Bitmap,
        availableExpenseCategories: List<String>,
        availableIncomeCategories: List<String>
    ): Result<RdAiParseResponse> = runCatching {
        val (targetW, targetH) = ReceiptImageMath.computeScaledSize(receiptBitmap.width, receiptBitmap.height, 1280)
        val scaledBitmap = if (targetW != receiptBitmap.width || targetH != receiptBitmap.height) {
            Bitmap.createScaledBitmap(receiptBitmap, targetW, targetH, true)
        } else {
            receiptBitmap
        }

        val prompt = buildString {
            appendLine("Baca foto struk/nota belanja atau bukti transfer ini dan ekstrak menjadi draf transaksi Rupiah bulat.")
            appendLine("Gunakan total akhir yang dibayar (setelah diskon/pajak) sebagai satu transaksi utama jika struk berasal dari satu toko.")
            appendLine("Jika gambar bukan struk atau nominal tidak jelas, jangan mengarang angka—tulis peringatan di array 'warnings'.")
            appendLine("Kategori pengeluaran tersedia: ${availableExpenseCategories.joinToString(", ").ifBlank { "(belum ada)" }}")
            appendLine("Kategori pemasukan tersedia: ${availableIncomeCategories.joinToString(", ").ifBlank { "(belum ada)" }}")
        }

        val inputContent = content {
            image(scaledBitmap)
            text(prompt)
        }

        val app = resolveFirebaseApp()
        ensureAppCheckTokenPreflight(app)

        val startedAt = System.currentTimeMillis()
        val responseText = try {
            withTimeout(PRIMARY_TIMEOUT_MS) {
                primaryDraftModel.generateContent(inputContent).text.orEmpty()
            }
        } catch (t: Throwable) {
            if (t is CancellationException && t !is TimeoutCancellationException) throw t
            if (!isTransientFailoverError(t)) {
                RdInternalAiLogger.logFailure("AI_RECEIPT_SCAN", t, System.currentTimeMillis() - startedAt)
                throw t
            }
            withTimeout(FALLBACK_TIMEOUT_MS) {
                fallbackDraftModel.generateContent(inputContent).text.orEmpty()
            }
        }

        if (responseText.isBlank()) {
            error("Tidak ada hasil pembacaan dari foto struk.")
        }
        RdAiDraftParser.parseRawJson(responseText).getOrThrow()
    }

    override suspend fun extractVoiceDrafts(
        audioBytes: ByteArray,
        mimeType: String,
        availableExpenseCategories: List<String>,
        availableIncomeCategories: List<String>
    ): Result<RdAiParseResponse> = runCatching {
        if (audioBytes.isEmpty()) {
            error("Rekaman suara kosong. Coba rekam ulang.")
        }
        if (audioBytes.size > 18 * 1024 * 1024) {
            error("Ukuran rekaman terlalu besar. Rekam singkat maksimal 60 detik.")
        }

        val prompt = buildString {
            appendLine("Dengarkan rekaman suara (voice note) berbahasa Indonesia ini dan ekstrak setiap transaksi keuangan menjadi array JSON 'drafts'.")
            appendLine("Tulis ringkasan singkat dari ucapan pengguna di kolom 'summary'.")
            appendLine("Jika rekaman kurang jelas, hening, atau tidak ada nominal, jangan mengarang angka — tulis peringatan di array 'warnings'.")
            appendLine("Kategori pengeluaran tersedia: ${availableExpenseCategories.joinToString(", ").ifBlank { "(belum ada)" }}")
            appendLine("Kategori pemasukan tersedia: ${availableIncomeCategories.joinToString(", ").ifBlank { "(belum ada)" }}")
        }

        val inputContent = content {
            inlineData(audioBytes, mimeType)
            text(prompt)
        }

        val app = resolveFirebaseApp()
        ensureAppCheckTokenPreflight(app)

        val startedAt = System.currentTimeMillis()
        val responseText = try {
            withTimeout(PRIMARY_TIMEOUT_MS) {
                primaryDraftModel.generateContent(inputContent).text.orEmpty()
            }
        } catch (t: Throwable) {
            if (t is CancellationException && t !is TimeoutCancellationException) throw t
            if (!isTransientFailoverError(t)) {
                RdInternalAiLogger.logFailure("AI_VOICE_DRAFT", t, System.currentTimeMillis() - startedAt)
                throw t
            }
            withTimeout(FALLBACK_TIMEOUT_MS) {
                fallbackDraftModel.generateContent(inputContent).text.orEmpty()
            }
        }

        if (responseText.isBlank()) {
            error("Tidak ada hasil pembacaan dari rekaman suara.")
        }
        RdAiDraftParser.parseRawJson(responseText).getOrThrow()
    }

    private fun isTransientFailoverError(t: Throwable): Boolean {
        if (t is TimeoutCancellationException || t is RequestTimeoutException || t is QuotaExceededException) {
            return true
        }
        if (t is ServerException) {
            val msg = t.message.orEmpty()
            return msg.contains("429") || msg.contains("503") || msg.contains("504") ||
                msg.contains("UNAVAILABLE", ignoreCase = true) ||
                msg.contains("DEADLINE_EXCEEDED", ignoreCase = true) ||
                msg.contains("RESOURCE_EXHAUSTED", ignoreCase = true)
        }
        val msg = t.message.orEmpty()
        return msg.contains("429") || msg.contains("503") || msg.contains("504") ||
            msg.contains("DEADLINE_EXCEEDED", ignoreCase = true) ||
            msg.contains("RESOURCE_EXHAUSTED", ignoreCase = true)
    }
}
