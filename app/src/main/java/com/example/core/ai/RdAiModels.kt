package com.example.core.ai

import com.example.core.domain.BudgetStatus
import com.example.core.domain.LedgerCalculator
import com.example.core.domain.TransactionType
import com.example.core.domain.WorkspaceSnapshot
import com.example.core.domain.WorkspaceType
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.UUID

enum class RdAiMode(val label: String) {
    CHAT("Obrolan"),
    DRAFT("Catat Teks")
}

data class RdAiChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val isUser: Boolean,
    val text: String,
    val isStreaming: Boolean = false,
    val usedFallbackModel: Boolean = false,
    val includedSummary: Boolean = false,
    val timestampMillis: Long = System.currentTimeMillis()
)

data class RdAiParsedDraft(
    val id: String = UUID.randomUUID().toString(),
    val type: TransactionType,
    val amountMinor: Long,
    val note: String,
    val categoryHint: String,
    val selectedAccountId: String = "",
    val selectedToAccountId: String = "",
    val selectedCategoryId: String = "",
    val occurredAtUtc: Long = System.currentTimeMillis(),
    val savedToLedger: Boolean = false
)

data class RdAiParseResponse(
    val summary: String,
    val drafts: List<RdAiParsedDraft>,
    val warnings: List<String>,
    val merchant: String = ""
)

data class RdAiUiState(
    val mode: RdAiMode = RdAiMode.CHAT,
    val messages: List<RdAiChatMessage> = emptyList(),
    val drafts: List<RdAiParsedDraft> = emptyList(),
    val draftSummary: String? = null,
    val draftWarnings: List<String> = emptyList(),
    val isGenerating: Boolean = false,
    val activeStatusText: String = "Sedang menyiapkan...",
    val errorMessage: String? = null,
    val lastFailedPrompt: String? = null
)

/**
 * Privacy-preserving redactor that builds minimal aggregate workspace metrics ONLY.
 * Never includes account names, account numbers, transaction notes, identities, or raw DB records.
 */
object RdAiPayloadRedactor {

    fun buildRedactedSummaryJson(
        snapshot: WorkspaceSnapshot?,
        yearMonth: String
    ): String {
        if (snapshot == null) {
            return JSONObject()
                .put("periode", yearMonth)
                .put("status", "belum_ada_workspace")
                .toString(2)
        }

        val summary = LedgerCalculator.computeCashflowSummary(snapshot)
        val wsType = WorkspaceType.fromCode(snapshot.workspace.type)
        val expenseCats = JSONArray()
        summary.expenseBreakdown.take(6).forEach { b ->
            expenseCats.put(
                JSONObject()
                    .put("kategori", b.category.name)
                    .put("total_idr", b.totalMinor)
                    .put("persen", (b.percentage * 100f).toInt())
            )
        }
        val incomeCats = JSONArray()
        summary.incomeBreakdown.take(4).forEach { b ->
            incomeCats.put(
                JSONObject()
                    .put("kategori", b.category.name)
                    .put("total_idr", b.totalMinor)
                    .put("persen", (b.percentage * 100f).toInt())
            )
        }

        val overBudgetCount = summary.budgetComparisons.count { it.status == BudgetStatus.OVER }
        val warningBudgetCount = summary.budgetComparisons.count { it.status == BudgetStatus.WARNING }

        val hasFinancialData = snapshot.transactions.isNotEmpty() || summary.totalBalanceMinor != 0L
        return JSONObject()
            .put("skema", "rd_finance_ringkasan_agregat_v1")
            .put("jenis_workspace", wsType.labelId)
            .put("periode", yearMonth)
            .put("mata_uang", "IDR")
            .put("has_data", hasFinancialData)
            .put("jumlah_rekening_aktif", snapshot.accounts.count { it.archivedAtUtc == null })
            .put("total_saldo_idr", summary.totalBalanceMinor)
            .put("pemasukan_idr", summary.incomeMinor)
            .put("pengeluaran_idr", summary.expenseMinor)
            .put("biaya_transfer_idr", summary.feeExpenseMinor)
            .put("refund_idr", summary.refundMinor)
            .put("surplus_kas_idr", summary.surplusMinor)
            .put("volume_transfer_internal_idr", summary.transferVolumeMinor)
            .put("jurnal_seimbang", summary.isLedgerBalanced)
            .put("anggaran_melebihi_batas", overBudgetCount)
            .put("anggaran_mendekati_batas", warningBudgetCount)
            .put("top_pengeluaran", expenseCats)
            .put("top_pemasukan", incomeCats)
            .toString(2)
    }
}

/**
 * Strict raw-JSON parser for structured transaction draft and receipt extraction output.
 * Intentionally avoids markdown fence stripping or regex salvage so schema failures stay honest.
 */
object RdAiDraftParser {

    fun parseRawJson(
        rawJson: String,
        defaultTimestampUtc: Long = System.currentTimeMillis()
    ): Result<RdAiParseResponse> = runCatching {
        val root = JSONObject(rawJson.trim())
        val summary = root.optString("summary", "").trim()
        val merchant = root.optString("merchant", "").trim().take(80)
        val warningsArray = root.optJSONArray("warnings") ?: JSONArray()
        val warnings = buildList {
            for (i in 0 until warningsArray.length()) {
                val w = warningsArray.optString(i, "").trim()
                if (w.isNotEmpty()) add(w)
            }
        }

        val draftsArray = root.optJSONArray("drafts") ?: JSONArray()
        val drafts = mutableListOf<RdAiParsedDraft>()
        for (i in 0 until draftsArray.length()) {
            val obj = draftsArray.optJSONObject(i) ?: continue
            val rawType = obj.optString("type", "EXPENSE").trim().uppercase()
            val txType = when (rawType) {
                "INCOME" -> TransactionType.INCOME
                "TRANSFER" -> TransactionType.TRANSFER
                else -> TransactionType.EXPENSE
            }
            val amount = if (obj.has("amountMinor") && !obj.isNull("amountMinor")) {
                obj.getLong("amountMinor")
            } else {
                0L
            }
            if (amount <= 0L) continue
            val note = obj.optString("note", "").trim().take(240)
            val categoryHint = obj.optString("categoryHint", "").trim().take(60)
            drafts.add(
                RdAiParsedDraft(
                    type = txType,
                    amountMinor = amount,
                    note = note.ifEmpty { if (merchant.isNotBlank()) merchant else txType.labelId },
                    categoryHint = categoryHint,
                    occurredAtUtc = defaultTimestampUtc
                )
            )
        }

        RdAiParseResponse(
            summary = summary,
            drafts = drafts,
            warnings = warnings,
            merchant = merchant
        )
    }
}

/** Pure geometry helper to keep receipt images compact before upload. */
object ReceiptImageMath {
    fun computeScaledSize(width: Int, height: Int, maxDimension: Int = 1280): Pair<Int, Int> {
        if (width <= 0 || height <= 0) return 1 to 1
        val largest = maxOf(width, height)
        if (largest <= maxDimension) return width to height
        val ratio = maxDimension.toFloat() / largest.toFloat()
        return maxOf(1, (width * ratio).toInt()) to maxOf(1, (height * ratio).toInt())
    }
}

/** Honest, plain Indonesian error messages without leaking stack traces, status codes, or JSON errors. */
object RdAiErrorFormatter {
    fun toUserMessage(t: Throwable): String {
        val raw = t.message.orEmpty()
        val className = t.javaClass.name
        return when {
            className.contains("Recaptcha", ignoreCase = true) ||
                raw.contains("INVALID_SITEKEY", ignoreCase = true) ||
                raw.contains("INVALID_KEYTYPE", ignoreCase = true) ||
                raw.contains("INVALID_PACKAGE_NAME", ignoreCase = true) ||
                raw.contains("App Check", ignoreCase = true) ||
                raw.contains("403", ignoreCase = true) ||
                raw.contains("PERMISSION_DENIED", ignoreCase = true) ||
                raw.contains("UNAUTHENTICATED", ignoreCase = true) ||
                raw.contains("401", ignoreCase = true) ->
                "Verifikasi perangkat terkendala sementara. Buka Pengaturan > Diagnostik Koneksi AI untuk melihat detail penyebabnya."
            raw.contains("quota", ignoreCase = true) ||
                raw.contains("429", ignoreCase = true) ||
                raw.contains("RESOURCE_EXHAUSTED", ignoreCase = true) ||
                raw.contains("rate limit", ignoreCase = true) ->
                "Batas penggunaan AI sementara telah tercapai. Tunggu beberapa saat lalu coba lagi."
            raw.contains("timeout", ignoreCase = true) ||
                raw.contains("504", ignoreCase = true) ||
                raw.contains("DEADLINE_EXCEEDED", ignoreCase = true) ->
                "Koneksi terlalu lama merespons. Periksa jaringan lalu coba lagi."
            raw.contains("503", ignoreCase = true) ||
                raw.contains("unavailable", ignoreCase = true) ||
                raw.contains("overloaded", ignoreCase = true) ->
                "Layanan AI sedang tidak tersedia. Silakan coba kembali."
            raw.contains("JSON", ignoreCase = true) ||
                raw.contains("kosong", ignoreCase = true) ->
                "Foto atau pesan belum terbaca dengan jelas. Coba ulangi atau catat transaksi secara manual."
            t is IOException ||
                raw.contains("Unable to resolve host", ignoreCase = true) ||
                raw.contains("NetworkError", ignoreCase = true) ->
                "Fitur AI memerlukan koneksi internet. Catatan keuanganmu tetap dapat digunakan secara offline."
            else ->
                "Layanan AI belum dapat memproses permintaan ini. Silakan coba kembali."
        }
    }
}
