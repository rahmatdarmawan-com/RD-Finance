package com.example.feature.money

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.common.CurrencyFormatter
import com.example.core.common.DateUtilsId
import com.example.core.database.TransactionEntity
import com.example.core.design.RdEmptyStateCard
import com.example.core.design.RdMonthSelector
import com.example.core.design.RdStatusPill
import com.example.core.domain.LedgerCalculator
import com.example.core.domain.TransactionStatus
import com.example.core.domain.TransactionType
import com.example.core.domain.WorkspaceSnapshot
import com.example.feature.home.TransactionRowCard
import com.example.ui.theme.ForestInk
import com.example.ui.theme.RdLime
import com.example.ui.theme.RdNegative
import com.example.ui.theme.RdPositive
import com.example.ui.theme.RdPositiveContainer
import com.example.ui.theme.TabularAmountStyle

enum class TxFilter(val label: String) {
    ALL("Semua"),
    INCOME("Masuk"),
    EXPENSE("Keluar"),
    TRANSFER("Transfer"),
    OPENING("Saldo Awal"),
    REFUND("Refund"),
    VOIDED("Dibatalkan")
}

@Composable
fun TransactionsScreen(
    snapshot: WorkspaceSnapshot?,
    yearMonth: String,
    balanceHidden: Boolean,
    contentPadding: PaddingValues,
    onShiftMonth: (Int) -> Unit,
    onOpenQuickAdd: () -> Unit,
    onSelectTransaction: (TransactionEntity) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var activeFilter by remember { mutableStateOf(TxFilter.ALL) }

    val accMap = remember(snapshot) { snapshot?.accounts?.associateBy { it.id }.orEmpty() }
    val catMap = remember(snapshot) { snapshot?.categories?.associateBy { it.id }.orEmpty() }

    val filtered = remember(snapshot, yearMonth, searchQuery, activeFilter) {
        if (snapshot == null) emptyList()
        else {
            val (startUtc, endUtc) = DateUtilsId.monthBoundsUtc(yearMonth)
            val q = searchQuery.trim().lowercase()
            snapshot.transactions
                .filter { tx -> tx.occurredAtUtc in startUtc until endUtc }
                .filter { tx ->
                    when (activeFilter) {
                        TxFilter.ALL -> true
                        TxFilter.INCOME -> tx.type == TransactionType.INCOME.name && tx.status == TransactionStatus.ACTIVE.name
                        TxFilter.EXPENSE -> tx.type == TransactionType.EXPENSE.name && tx.status == TransactionStatus.ACTIVE.name
                        TxFilter.TRANSFER -> tx.type == TransactionType.TRANSFER.name && tx.status == TransactionStatus.ACTIVE.name
                        TxFilter.OPENING -> tx.type == TransactionType.OPENING_BALANCE.name && tx.status == TransactionStatus.ACTIVE.name
                        TxFilter.REFUND -> tx.type == TransactionType.REFUND.name && tx.status == TransactionStatus.ACTIVE.name
                        TxFilter.VOIDED -> tx.status == TransactionStatus.VOIDED.name
                    }
                }
                .filter { tx ->
                    if (q.isEmpty()) true
                    else {
                        val accName = accMap[tx.accountId]?.name?.lowercase().orEmpty()
                        val toName = tx.toAccountId?.let { accMap[it]?.name?.lowercase() }.orEmpty()
                        val catName = tx.categoryId?.let { catMap[it]?.name?.lowercase() }.orEmpty()
                        tx.note.lowercase().contains(q) || accName.contains(q) || toName.contains(q) || catName.contains(q)
                    }
                }
                .sortedByDescending { it.occurredAtUtc }
        }
    }

    val grouped = remember(filtered) {
        filtered.groupBy { DateUtilsId.formatDayKey(it.occurredAtUtc) }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = contentPadding.calculateTopPadding() + 8.dp,
            bottom = contentPadding.calculateBottomPadding() + 92.dp
        ),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            RdMonthSelector(
                yearMonth = yearMonth,
                onPrevious = { onShiftMonth(-1) },
                onNext = { onShiftMonth(1) }
            )
        }
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Filled.Close, contentDescription = "Bersihkan pencarian")
                        }
                    }
                },
                placeholder = { Text("Cari catatan, kategori, atau dompet…") },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("tx_search_input")
            )
        }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(TxFilter.entries) { filter ->
                    FilterChip(
                        selected = activeFilter == filter,
                        onClick = { activeFilter = filter },
                        label = { Text(filter.label) },
                        modifier = Modifier.testTag("tx_filter_${filter.name.lowercase()}")
                    )
                }
            }
        }

        if (grouped.isEmpty()) {
            item {
                Spacer(Modifier.height(8.dp))
                RdEmptyStateCard(
                    title = if (searchQuery.isNotBlank() || activeFilter != TxFilter.ALL) {
                        "Nggak ketemu"
                    } else stringResource(R.string.empty_tx_title),
                    body = if (searchQuery.isNotBlank() || activeFilter != TxFilter.ALL) {
                        "Coba ubah filter atau kata kunci pencarian."
                    } else stringResource(R.string.empty_tx_body),
                    actionLabel = "Catat Transaksi",
                    onAction = onOpenQuickAdd,
                    actionTestTag = "tx_empty_add_button"
                )
            }
        } else {
            grouped.forEach { (_, itemsInDay) ->
                val headerDate = DateUtilsId.formatDateHeader(itemsInDay.first().occurredAtUtc)
                item(key = "hdr_$headerDate") {
                    Text(
                        text = headerDate,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 6.dp, bottom = 2.dp)
                    )
                }
                items(itemsInDay, key = { it.id }) { tx ->
                    TransactionRowCard(
                        tx = tx,
                        accountName = accMap[tx.accountId]?.name ?: "-",
                        toAccountName = tx.toAccountId?.let { accMap[it]?.name },
                        categoryName = tx.categoryId?.let { catMap[it]?.name },
                        categoryIconKey = tx.categoryId?.let { catMap[it]?.iconKey },
                        balanceHidden = balanceHidden,
                        onClick = { onSelectTransaction(tx) }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionDetailSheet(
    tx: TransactionEntity,
    snapshot: WorkspaceSnapshot,
    balanceHidden: Boolean,
    isDemoMode: Boolean,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onRefund: () -> Unit,
    onVoid: () -> Unit
) {
    var confirmVoid by remember { mutableStateOf(false) }
    val accMap = remember(snapshot) { snapshot.accounts.associateBy { it.id } }
    val catMap = remember(snapshot) { snapshot.categories.associateBy { it.id } }
    val journals = remember(tx, snapshot) { LedgerCalculator.buildJournalAuditViews(tx, snapshot) }
    val type = TransactionType.fromCode(tx.type)
    val isVoided = tx.status == TransactionStatus.VOIDED.name

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(type.labelId, style = MaterialTheme.typography.headlineSmall, color = ForestInk)
                RdStatusPill(
                    text = if (isVoided) "Dibatalkan" else "Aktif • Rev #${tx.revisionNumber}",
                    containerColor = if (isVoided) MaterialTheme.colorScheme.surfaceVariant else RdPositiveContainer,
                    contentColor = if (isVoided) MaterialTheme.colorScheme.onSurfaceVariant else RdPositive
                )
            }
            Text(
                text = CurrencyFormatter.formatIdr(tx.amountMinor, hidden = balanceHidden),
                style = MaterialTheme.typography.displaySmall.merge(TabularAmountStyle),
                color = ForestInk
            )
            if (tx.feeMinor > 0L) {
                Text(
                    text = "Biaya transfer terpisah: ${CurrencyFormatter.formatIdr(tx.feeMinor, hidden = balanceHidden)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            HorizontalDivider()
            DetailLine("Tanggal", DateUtilsId.formatDateTime(tx.occurredAtUtc))
            DetailLine("Rekening Asal", accMap[tx.accountId]?.name ?: "-")
            if (tx.toAccountId != null) {
                DetailLine("Rekening Tujuan", accMap[tx.toAccountId]?.name ?: "-")
            }
            if (tx.categoryId != null) {
                DetailLine("Kategori", catMap[tx.categoryId]?.name ?: "-")
            }
            if (tx.note.isNotBlank()) {
                DetailLine("Catatan", tx.note)
            }

            // Balanced Journal Audit Preview
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainer
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Rincian Balance (${journals.size} pos)",
                        style = MaterialTheme.typography.labelLarge,
                        color = ForestInk
                    )
                    journals.forEach { jv ->
                        Text(
                            text = "${jv.journal.description} [${jv.journal.status}]",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        jv.lines.forEach { line ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "${line.ledgerAccountCode} ${line.ledgerAccountName}",
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = if (line.debitMinor > 0L) {
                                        "Dr ${CurrencyFormatter.formatIdr(line.debitMinor, balanceHidden)}"
                                    } else {
                                        "Cr ${CurrencyFormatter.formatIdr(line.creditMinor, balanceHidden)}"
                                    },
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium).merge(TabularAmountStyle),
                                    color = if (line.debitMinor > 0L) RdPositive else ForestInk
                                )
                            }
                        }
                    }
                }
            }

            if (!isVoided && !isDemoMode) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onEdit,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("detail_edit_tx_button")
                    ) {
                        Text("Ubah")
                    }
                    if (type == TransactionType.EXPENSE) {
                        OutlinedButton(
                            onClick = onRefund,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("detail_refund_tx_button")
                        ) {
                            Text("Refund")
                        }
                    }
                }
                Button(
                    onClick = { confirmVoid = true },
                    colors = ButtonDefaults.buttonColors(containerColor = RdNegative),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("detail_void_tx_button")
                ) {
                    Text(stringResource(R.string.action_void))
                }
            } else if (isDemoMode) {
                RdStatusPill(
                    text = "Mode Coba-Coba: belum bisa diedit atau batalin ya",
                    containerColor = RdLime.copy(alpha = 0.7f),
                    contentColor = ForestInk
                )
            }
        }
    }

    if (confirmVoid) {
        AlertDialog(
            onDismissRequest = { confirmVoid = false },
            title = { Text("Batalkan Transaksi?") },
            text = {
                Text("Transaksi ini akan dibatalkan sehingga saldo dan laporan kembali menyesuaikan tanpa menghapus riwayat.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        confirmVoid = false
                        onVoid()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = RdNegative)
                ) {
                    Text("Ya, Batalkan")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmVoid = false }) { Text("Kembali") }
            }
        )
    }
}

@Composable
private fun DetailLine(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium), color = ForestInk)
    }
}
