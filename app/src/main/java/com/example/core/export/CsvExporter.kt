package com.example.core.export

import com.example.core.common.DateUtilsId
import com.example.core.domain.TransactionStatus
import com.example.core.domain.TransactionType
import com.example.core.domain.WorkspaceSnapshot
import java.io.OutputStream
import java.util.TimeZone

/**
 * Generates a UTF-8 BOM CSV file of the active workspace's transactions,
 * sanitized against spreadsheet formula injection (=, +, -, @, \t, \r).
 */
object CsvExporter {

    fun writeToOutputStream(
        snapshot: WorkspaceSnapshot,
        outputStream: OutputStream,
        timeZone: TimeZone = TimeZone.getDefault()
    ) {
        val bytes = generateBytes(snapshot, timeZone)
        outputStream.write(bytes)
        outputStream.flush()
    }

    fun generateBytes(
        snapshot: WorkspaceSnapshot,
        timeZone: TimeZone = TimeZone.getDefault()
    ): ByteArray {
        val bom = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte())
        val csvText = generateCsvText(snapshot, timeZone).toByteArray(Charsets.UTF_8)
        return bom + csvText
    }

    fun generateCsvText(
        snapshot: WorkspaceSnapshot,
        timeZone: TimeZone = TimeZone.getDefault()
    ): String {
        val accMap = snapshot.accounts.associateBy { it.id }
        val catMap = snapshot.categories.associateBy { it.id }
        val sortedTxs = snapshot.transactions.sortedByDescending { it.occurredAtUtc }

        val sb = StringBuilder()
        sb.appendLine(
            listOf(
                "Tanggal",
                "Jenis",
                "Status",
                "Rekening Asal",
                "Rekening Tujuan",
                "Kategori",
                "Nominal (IDR)",
                "Biaya Transfer (IDR)",
                "Catatan",
                "Revisi"
            ).joinToString(",") { escapeCsvCell(it) }
        )

        for (tx in sortedTxs) {
            val dateStr = DateUtilsId.formatIsoDate(tx.occurredAtUtc, timeZone)
            val typeLabel = TransactionType.fromCode(tx.type).labelId
            val statusLabel = TransactionStatus.fromCode(tx.status).labelId
            val fromAcc = accMap[tx.accountId]?.name ?: "-"
            val toAcc = tx.toAccountId?.let { accMap[it]?.name } ?: "-"
            val cat = tx.categoryId?.let { catMap[it]?.name } ?: "-"

            sb.appendLine(
                listOf(
                    escapeCsvCell(dateStr),
                    escapeCsvCell(typeLabel),
                    escapeCsvCell(statusLabel),
                    escapeCsvCell(fromAcc),
                    escapeCsvCell(toAcc),
                    escapeCsvCell(cat),
                    tx.amountMinor.toString(),
                    tx.feeMinor.toString(),
                    escapeCsvCell(tx.note),
                    tx.revisionNumber.toString()
                ).joinToString(",")
            )
        }
        return sb.toString()
    }

    private fun escapeCsvCell(raw: String): String {
        val safe = XlsxExporter.sanitizeSpreadsheetText(raw)
        val escaped = safe.replace("\"", "\"\"")
        return "\"$escaped\""
    }
}
