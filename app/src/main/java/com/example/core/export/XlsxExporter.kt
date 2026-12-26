package com.example.core.export

import com.example.BuildConfig
import com.example.core.common.DateUtilsId
import com.example.core.domain.AccountKind
import com.example.core.domain.LedgerCalculator
import com.example.core.domain.TransactionStatus
import com.example.core.domain.TransactionType
import com.example.core.domain.WorkspaceSnapshot
import com.example.core.domain.WorkspaceType
import java.io.ByteArrayOutputStream
import java.io.OutputStream
import java.util.Locale
import java.util.TimeZone
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Generates a genuine OOXML (.xlsx) workbook with 4 sheets:
 * 1. Ringkasan  — workspace metadata, IDR period totals, ledger balance check, Excel formulas
 * 2. Transaksi  — full typed transaction history (Excel serial dates, integer numbers, safe text)
 * 3. Rekening   — active/archived IDR accounts with ledger-derived balances + SUM formula
 * 4. Anggaran   — budget limit vs actual vs variance + formulas
 *
 * Security: Sanitizes free-text cells against spreadsheet formula injection (=, +, -, @, \t, \r).
 */
object XlsxExporter {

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
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            writeZipEntry(zip, "[Content_Types].xml", contentTypesXml())
            writeZipEntry(zip, "_rels/.rels", rootRelsXml())
            writeZipEntry(zip, "xl/workbook.xml", workbookXml())
            writeZipEntry(zip, "xl/_rels/workbook.xml.rels", workbookRelsXml())
            writeZipEntry(zip, "xl/styles.xml", stylesXml())
            writeZipEntry(zip, "xl/worksheets/sheet1.xml", buildSummarySheet(snapshot, timeZone))
            writeZipEntry(zip, "xl/worksheets/sheet2.xml", buildTransactionsSheet(snapshot, timeZone))
            writeZipEntry(zip, "xl/worksheets/sheet3.xml", buildAccountsSheet(snapshot))
            writeZipEntry(zip, "xl/worksheets/sheet4.xml", buildBudgetSheet(snapshot, timeZone))
        }
        return out.toByteArray()
    }

    /** Neutralizes spreadsheet formula injection in user-supplied strings. */
    fun sanitizeSpreadsheetText(raw: String): String {
        val trimmed = raw.replace("\u0000", "")
        if (trimmed.isEmpty()) return ""
        val first = trimmed[0]
        return if (first == '=' || first == '+' || first == '-' || first == '@' || first == '\t' || first == '\r') {
            "'$trimmed"
        } else {
            trimmed
        }
    }

    private fun xmlEscape(text: String): String = buildString(text.length) {
        for (ch in text) {
            when (ch) {
                '&' -> append("&amp;")
                '<' -> append("&lt;")
                '>' -> append("&gt;")
                '"' -> append("&quot;")
                '\'' -> append("&apos;")
                else -> if (ch.code >= 0x20 || ch == '\n' || ch == '\r' || ch == '\t') append(ch)
            }
        }
    }

    private fun inlineStrCell(ref: String, text: String, styleId: Int = 0): String {
        val safe = xmlEscape(sanitizeSpreadsheetText(text))
        return """<c r="$ref" s="$styleId" t="inlineStr"><is><t xml:space="preserve">$safe</t></is></c>"""
    }

    private fun numberCell(ref: String, value: Long, styleId: Int = 2): String =
        """<c r="$ref" s="$styleId"><v>$value</v></c>"""

    private fun dateCell(ref: String, epochMillis: Long, timeZone: TimeZone, styleId: Int = 3): String {
        val serial = String.format(Locale.US, "%.0f", DateUtilsId.toExcelSerialDate(epochMillis, timeZone))
        return """<c r="$ref" s="$styleId"><v>$serial</v></c>"""
    }

    private fun formulaNumberCell(ref: String, formula: String, cachedValue: Long, styleId: Int = 2): String {
        val safeFormula = xmlEscape(formula)
        return """<c r="$ref" s="$styleId"><f>$safeFormula</f><v>$cachedValue</v></c>"""
    }

    private fun buildSummarySheet(snapshot: WorkspaceSnapshot, timeZone: TimeZone): String {
        val summary = LedgerCalculator.computeCashflowSummary(snapshot, timeZone)
        val wsType = WorkspaceType.fromCode(snapshot.workspace.type)
        val nowIso = DateUtilsId.formatDateTime(System.currentTimeMillis(), timeZone)

        val rows = mutableListOf<String>()
        rows += row(1, inlineStrCell("A1", "RD Finance — Laporan Ringkasan Keuangan", 1), inlineStrCell("B1", "", 1))
        rows += row(2, inlineStrCell("A2", "Workspace", 4), inlineStrCell("B2", "${snapshot.workspace.name} (${wsType.labelId})", 0))
        rows += row(3, inlineStrCell("A3", "Periode", 4), inlineStrCell("B3", DateUtilsId.formatMonthLabel(snapshot.yearMonth), 0))
        rows += row(4, inlineStrCell("A4", "Mata Uang", 4), inlineStrCell("B4", "IDR (Rupiah bulat)", 0))
        rows += row(5, inlineStrCell("A5", "Mode Pembukuan", 4), inlineStrCell("B5", "Mode Kas (bukan laporan akrual lengkap)", 0))
        rows += row(6, inlineStrCell("A6", "Versi Aplikasi", 4), inlineStrCell("B6", BuildConfig.VERSION_NAME, 0))
        rows += row(7, inlineStrCell("A7", "Diekspor Pada", 4), inlineStrCell("B7", nowIso, 0))
        rows += row(8, inlineStrCell("A8", "Peringatan Keamanan", 4), inlineStrCell("B8", "File XLSX ini TIDAK terenkripsi. Bukan pengganti backup .rdfbackup.", 0))
        rows += row(10, inlineStrCell("A10", "Indikator", 1), inlineStrCell("B10", "Nilai (IDR)", 1))
        rows += row(11, inlineStrCell("A11", "Total Saldo Rekening", 4), numberCell("B11", summary.totalBalanceMinor, 2))
        rows += row(12, inlineStrCell("A12", "Total Pemasukan Periode", 4), numberCell("B12", summary.incomeMinor, 2))
        rows += row(13, inlineStrCell("A13", "Total Pengeluaran Periode", 4), numberCell("B13", summary.expenseMinor, 2))
        rows += row(14, inlineStrCell("A14", "Biaya Transfer Periode", 4), numberCell("B14", summary.feeExpenseMinor, 2))
        rows += row(15, inlineStrCell("A15", "Total Refund Periode", 4), numberCell("B15", summary.refundMinor, 2))
        rows += row(
            16,
            inlineStrCell("A16", "Surplus / (Defisit) Bersih", 5),
            formulaNumberCell("B16", "B12-B13-B14+B15", summary.surplusMinor, 6)
        )
        rows += row(17, inlineStrCell("A17", "Volume Transfer Internal (dikecualikan)", 4), numberCell("B17", summary.transferVolumeMinor, 2))
        rows += row(19, inlineStrCell("A19", "Pemeriksaan Jurnal Seimbang", 1), inlineStrCell("B19", "Status", 1))
        rows += row(20, inlineStrCell("A20", "Total Debit Seluruh Jurnal", 4), numberCell("B20", summary.totalDebitMinor, 2))
        rows += row(21, inlineStrCell("A21", "Total Kredit Seluruh Jurnal", 4), numberCell("B21", summary.totalCreditMinor, 2))
        rows += row(
            22,
            inlineStrCell("A22", "Status Keseimbangan", 5),
            inlineStrCell("B22", if (summary.isLedgerBalanced) "SEIMBANG (Debit = Kredit)" else "TIDAK SEIMBANG — PERIKSA", 5)
        )

        return wrapWorksheet(cols = listOf(38, 42), rows = rows)
    }

    private fun buildTransactionsSheet(snapshot: WorkspaceSnapshot, timeZone: TimeZone): String {
        val accMap = snapshot.accounts.associateBy { it.id }
        val catMap = snapshot.categories.associateBy { it.id }
        val sortedTxs = snapshot.transactions.sortedByDescending { it.occurredAtUtc }

        val rows = mutableListOf<String>()
        rows += row(
            1,
            inlineStrCell("A1", "Tanggal", 1),
            inlineStrCell("B1", "Jenis", 1),
            inlineStrCell("C1", "Status", 1),
            inlineStrCell("D1", "Rekening Asal", 1),
            inlineStrCell("E1", "Rekening Tujuan", 1),
            inlineStrCell("F1", "Kategori", 1),
            inlineStrCell("G1", "Nominal (IDR)", 1),
            inlineStrCell("H1", "Biaya Transfer (IDR)", 1),
            inlineStrCell("I1", "Catatan", 1),
            inlineStrCell("J1", "Revisi", 1)
        )

        var rowIdx = 2
        for (tx in sortedTxs) {
            val typeLabel = TransactionType.fromCode(tx.type).labelId
            val statusLabel = TransactionStatus.fromCode(tx.status).labelId
            val fromAcc = accMap[tx.accountId]?.name ?: "-"
            val toAcc = tx.toAccountId?.let { accMap[it]?.name } ?: "-"
            val cat = tx.categoryId?.let { catMap[it]?.name } ?: "-"
            rows += row(
                rowIdx,
                dateCell("A$rowIdx", tx.occurredAtUtc, timeZone, 3),
                inlineStrCell("B$rowIdx", typeLabel, 0),
                inlineStrCell("C$rowIdx", statusLabel, 0),
                inlineStrCell("D$rowIdx", fromAcc, 0),
                inlineStrCell("E$rowIdx", toAcc, 0),
                inlineStrCell("F$rowIdx", cat, 0),
                numberCell("G$rowIdx", tx.amountMinor, 2),
                numberCell("H$rowIdx", tx.feeMinor, 2),
                inlineStrCell("I$rowIdx", tx.note, 0),
                numberCell("J$rowIdx", tx.revisionNumber.toLong(), 0)
            )
            rowIdx++
        }

        val lastDataRow = (rowIdx - 1).coerceAtLeast(2)
        val totalActiveAmount = sortedTxs.filter { it.status == TransactionStatus.ACTIVE.name }.sumOf { it.amountMinor }
        val totalActiveFee = sortedTxs.filter { it.status == TransactionStatus.ACTIVE.name }.sumOf { it.feeMinor }
        if (sortedTxs.isNotEmpty()) {
            rows += row(
                rowIdx,
                inlineStrCell("A$rowIdx", "TOTAL (Status Aktif)", 5),
                inlineStrCell("B$rowIdx", "", 5),
                inlineStrCell("C$rowIdx", "", 5),
                inlineStrCell("D$rowIdx", "", 5),
                inlineStrCell("E$rowIdx", "", 5),
                inlineStrCell("F$rowIdx", "", 5),
                formulaNumberCell("G$rowIdx", "SUMIF(C2:C$lastDataRow,\"Aktif\",G2:G$lastDataRow)", totalActiveAmount, 6),
                formulaNumberCell("H$rowIdx", "SUMIF(C2:C$lastDataRow,\"Aktif\",H2:H$lastDataRow)", totalActiveFee, 6),
                inlineStrCell("I$rowIdx", "", 5),
                inlineStrCell("J$rowIdx", "", 5)
            )
        }

        return wrapWorksheet(cols = listOf(14, 18, 12, 22, 22, 20, 18, 18, 34, 8), rows = rows)
    }

    private fun buildAccountsSheet(snapshot: WorkspaceSnapshot): String {
        val balances = LedgerCalculator.computeAccountBalances(snapshot)
        val rows = mutableListOf<String>()
        rows += row(
            1,
            inlineStrCell("A1", "Nama Rekening", 1),
            inlineStrCell("B1", "Jenis", 1),
            inlineStrCell("C1", "Mata Uang", 1),
            inlineStrCell("D1", "Status", 1),
            inlineStrCell("E1", "Jumlah Transaksi", 1),
            inlineStrCell("F1", "Saldo Buku Besar (IDR)", 1)
        )
        var rowIdx = 2
        for (item in balances) {
            rows += row(
                rowIdx,
                inlineStrCell("A$rowIdx", item.account.name, 0),
                inlineStrCell("B$rowIdx", AccountKind.fromCode(item.account.kind).labelId, 0),
                inlineStrCell("C$rowIdx", item.account.currency, 0),
                inlineStrCell("D$rowIdx", if (item.account.archivedAtUtc == null) "Aktif" else "Diarsipkan", 0),
                numberCell("E$rowIdx", item.transactionCount.toLong(), 0),
                numberCell("F$rowIdx", item.balanceMinor, 2)
            )
            rowIdx++
        }
        val totalBalance = balances.sumOf { it.balanceMinor }
        if (balances.isNotEmpty()) {
            val last = rowIdx - 1
            rows += row(
                rowIdx,
                inlineStrCell("A$rowIdx", "TOTAL SALDO", 5),
                inlineStrCell("B$rowIdx", "", 5),
                inlineStrCell("C$rowIdx", "IDR", 5),
                inlineStrCell("D$rowIdx", "", 5),
                inlineStrCell("E$rowIdx", "", 5),
                formulaNumberCell("F$rowIdx", "SUM(F2:F$last)", totalBalance, 6)
            )
        }
        return wrapWorksheet(cols = listOf(26, 18, 12, 14, 18, 22), rows = rows)
    }

    private fun buildBudgetSheet(snapshot: WorkspaceSnapshot, timeZone: TimeZone): String {
        val summary = LedgerCalculator.computeCashflowSummary(snapshot, timeZone)
        val rows = mutableListOf<String>()
        rows += row(
            1,
            inlineStrCell("A1", "Kategori", 1),
            inlineStrCell("B1", "Periode", 1),
            inlineStrCell("C1", "Anggaran (IDR)", 1),
            inlineStrCell("D1", "Realisasi (IDR)", 1),
            inlineStrCell("E1", "Sisa / (Lebih) (IDR)", 1),
            inlineStrCell("F1", "Status", 1)
        )
        var rowIdx = 2
        for (cmp in summary.budgetComparisons) {
            rows += row(
                rowIdx,
                inlineStrCell("A$rowIdx", cmp.category.name, 0),
                inlineStrCell("B$rowIdx", snapshot.yearMonth, 0),
                numberCell("C$rowIdx", cmp.limitMinor, 2),
                numberCell("D$rowIdx", cmp.actualMinor, 2),
                formulaNumberCell("E$rowIdx", "C$rowIdx-D$rowIdx", cmp.remainingMinor, 2),
                inlineStrCell("F$rowIdx", cmp.status.labelId, 0)
            )
            rowIdx++
        }
        if (summary.budgetComparisons.isNotEmpty()) {
            val last = rowIdx - 1
            val totLim = summary.budgetComparisons.sumOf { it.limitMinor }
            val totAct = summary.budgetComparisons.sumOf { it.actualMinor }
            rows += row(
                rowIdx,
                inlineStrCell("A$rowIdx", "TOTAL", 5),
                inlineStrCell("B$rowIdx", snapshot.yearMonth, 5),
                formulaNumberCell("C$rowIdx", "SUM(C2:C$last)", totLim, 6),
                formulaNumberCell("D$rowIdx", "SUM(D2:D$last)", totAct, 6),
                formulaNumberCell("E$rowIdx", "C$rowIdx-D$rowIdx", totLim - totAct, 6),
                inlineStrCell("F$rowIdx", "", 5)
            )
        }
        return wrapWorksheet(cols = listOf(26, 14, 18, 18, 20, 18), rows = rows)
    }

    private fun row(rowNum: Int, vararg cells: String): String =
        """<row r="$rowNum">${cells.joinToString("")}</row>"""

    private fun wrapWorksheet(cols: List<Int>, rows: List<String>): String {
        val colsXml = cols.mapIndexed { idx, width ->
            """<col min="${idx + 1}" max="${idx + 1}" width="$width" customWidth="1"/>"""
        }.joinToString("")
        return """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
  <cols>$colsXml</cols>
  <sheetData>${rows.joinToString("")}</sheetData>
</worksheet>"""
    }

    private fun writeZipEntry(zip: ZipOutputStream, name: String, content: String) {
        zip.putNextEntry(ZipEntry(name))
        zip.write(content.toByteArray(Charsets.UTF_8))
        zip.closeEntry()
    }

    private fun contentTypesXml(): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
  <Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>
  <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
  <Override PartName="/xl/worksheets/sheet2.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
  <Override PartName="/xl/worksheets/sheet3.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
  <Override PartName="/xl/worksheets/sheet4.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
</Types>"""

    private fun rootRelsXml(): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>"""

    private fun workbookXml(): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
  <sheets>
    <sheet name="Ringkasan" sheetId="1" r:id="rId1"/>
    <sheet name="Transaksi" sheetId="2" r:id="rId2"/>
    <sheet name="Rekening" sheetId="3" r:id="rId3"/>
    <sheet name="Anggaran" sheetId="4" r:id="rId4"/>
  </sheets>
</workbook>"""

    private fun workbookRelsXml(): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
  <Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet2.xml"/>
  <Relationship Id="rId3" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet3.xml"/>
  <Relationship Id="rId4" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet4.xml"/>
  <Relationship Id="rId5" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>
</Relationships>"""

    /**
     * Cell styles:
     * 0 = Default text
     * 1 = Header (Forest Ink #172E25 fill, Paper #F7F9F1 bold text)
     * 2 = Integer Rupiah (#,##0)
     * 3 = ISO Date (yyyy-mm-dd)
     * 4 = Subtle label (bold Forest Ink)
     * 5 = Total label (Lime #D9F0B2 fill, bold Forest Ink)
     * 6 = Total IDR (Lime #D9F0B2 fill, bold #,##0)
     */
    private fun stylesXml(): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
  <numFmts count="2">
    <numFmt numFmtId="164" formatCode="#,##0"/>
    <numFmt numFmtId="165" formatCode="yyyy-mm-dd"/>
  </numFmts>
  <fonts count="3">
    <font><sz val="11"/><color rgb="FF172E25"/><name val="Calibri"/></font>
    <font><b/><sz val="11"/><color rgb="FFF7F9F1"/><name val="Calibri"/></font>
    <font><b/><sz val="11"/><color rgb="FF172E25"/><name val="Calibri"/></font>
  </fonts>
  <fills count="4">
    <fill><patternFill patternType="none"/></fill>
    <fill><patternFill patternType="gray125"/></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FF172E25"/></patternFill></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FFD9F0B2"/></patternFill></fill>
  </fills>
  <borders count="1">
    <border><left/><right/><top/><bottom/><diagonal/></border>
  </borders>
  <cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs>
  <cellXfs count="7">
    <xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/>
    <xf numFmtId="0" fontId="1" fillId="2" borderId="0" xfId="0" applyFont="1" applyFill="1"/>
    <xf numFmtId="164" fontId="0" fillId="0" borderId="0" xfId="0" applyNumberFormat="1"/>
    <xf numFmtId="165" fontId="0" fillId="0" borderId="0" xfId="0" applyNumberFormat="1"/>
    <xf numFmtId="0" fontId="2" fillId="0" borderId="0" xfId="0" applyFont="1"/>
    <xf numFmtId="0" fontId="2" fillId="3" borderId="0" xfId="0" applyFont="1" applyFill="1"/>
    <xf numFmtId="164" fontId="2" fillId="3" borderId="0" xfId="0" applyFont="1" applyFill="1" applyNumberFormat="1"/>
  </cellXfs>
</styleSheet>"""
}
