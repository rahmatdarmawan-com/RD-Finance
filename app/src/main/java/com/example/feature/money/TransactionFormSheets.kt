package com.example.feature.money

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.common.CurrencyFormatter
import com.example.core.common.DateUtilsId
import com.example.core.database.TransactionEntity
import com.example.core.design.IconBadge
import com.example.core.design.RdStatusPill
import com.example.core.domain.CategoryType
import com.example.core.domain.TransactionType
import com.example.core.domain.WorkspaceSnapshot
import com.example.ui.theme.ForestInk
import com.example.ui.theme.RdMint
import com.example.ui.theme.RdNegative
import com.example.ui.theme.RdNegativeContainer
import com.example.ui.theme.RdPositive
import com.example.ui.theme.RdPositiveContainer
import com.example.ui.theme.RdWarning
import com.example.ui.theme.RdWarningContainer

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickAddActionSheet(
    onDismiss: () -> Unit,
    onSelectType: (TransactionType) -> Unit,
    onOpenAiDrafts: () -> Unit = {},
    onOpenReceiptScanner: () -> Unit = {},
    onOpenVoiceRecorder: () -> Unit = {}
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Catat Cepat",
                style = MaterialTheme.typography.headlineSmall,
                color = ForestInk
            )
            QuickAddItem(
                title = stringResource(R.string.tx_income),
                subtitle = "Gaji, hasil penjualan, atau penerimaan dana",
                icon = Icons.Filled.ArrowDownward,
                bg = RdPositiveContainer,
                fg = RdPositive,
                enabled = true,
                testTag = "quick_sheet_income",
                onClick = { onSelectType(TransactionType.INCOME) }
            )
            QuickAddItem(
                title = stringResource(R.string.tx_expense),
                subtitle = "Belanja, tagihan, atau kebutuhan harian",
                icon = Icons.Filled.ArrowUpward,
                bg = RdNegativeContainer,
                fg = RdNegative,
                enabled = true,
                testTag = "quick_sheet_expense",
                onClick = { onSelectType(TransactionType.EXPENSE) }
            )
            QuickAddItem(
                title = stringResource(R.string.tx_transfer),
                subtitle = "Pindahkan saldo antar rekening dalam ruang yang sama",
                icon = Icons.Filled.SwapHoriz,
                bg = RdMint.copy(alpha = 0.65f),
                fg = ForestInk,
                enabled = true,
                testTag = "quick_sheet_transfer",
                onClick = { onSelectType(TransactionType.TRANSFER) }
            )
            QuickAddItem(
                title = stringResource(R.string.tx_ocr_disabled),
                subtitle = "Foto struk atau pilih dari galeri untuk dijadikan draf",
                icon = Icons.Filled.CameraAlt,
                bg = com.example.ui.theme.RdLime.copy(alpha = 0.72f),
                fg = ForestInk,
                enabled = true,
                testTag = "quick_sheet_receipt_scanner",
                onClick = onOpenReceiptScanner
            )
            QuickAddItem(
                title = "Catat dengan Suara (VN)",
                subtitle = "Rekam suara singkat untuk disusun menjadi draf",
                icon = Icons.Filled.Mic,
                bg = com.example.ui.theme.RdLime.copy(alpha = 0.85f),
                fg = ForestInk,
                enabled = true,
                testTag = "quick_sheet_voice_note",
                onClick = onOpenVoiceRecorder
            )
            QuickAddItem(
                title = stringResource(R.string.tx_voice_disabled),
                subtitle = "Tulis kalimat singkat untuk dirapikan menjadi draf",
                icon = Icons.Filled.EditNote,
                bg = RdMint.copy(alpha = 0.55f),
                fg = ForestInk,
                enabled = true,
                testTag = "quick_sheet_ai_draft",
                onClick = onOpenAiDrafts
            )
        }
    }
}

@Composable
private fun QuickAddItem(
    title: String,
    subtitle: String,
    icon: ImageVector,
    bg: Color,
    fg: Color,
    enabled: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag)
            .let { if (enabled) it.clickable(onClick = onClick) else it },
        shape = RoundedCornerShape(16.dp),
        color = if (enabled) MaterialTheme.colorScheme.surfaceContainerLowest else MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            IconBadge(icon = icon, containerColor = bg, iconTint = fg)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = if (enabled) ForestInk else MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (!enabled) {
                Icon(Icons.Filled.Lock, contentDescription = "Belum tersedia", tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddEditTransactionSheet(
    snapshot: WorkspaceSnapshot,
    initialType: TransactionType,
    editingTx: TransactionEntity? = null,
    refundFromTx: TransactionEntity? = null,
    onDismiss: () -> Unit,
    onOpenAccounts: () -> Unit,
    onSave: (
        type: TransactionType,
        amountMinor: Long,
        feeMinor: Long,
        accountId: String,
        toAccountId: String?,
        categoryId: String?,
        occurredAtUtc: Long,
        note: String,
        referenceTxId: String?
    ) -> Unit
) {
    val activeAccounts = remember(snapshot) { snapshot.accounts.filter { it.archivedAtUtc == null } }
    var txType by remember {
        mutableStateOf(
            when {
                editingTx != null -> TransactionType.fromCode(editingTx.type)
                refundFromTx != null -> TransactionType.REFUND
                else -> initialType
            }
        )
    }

    var amountDigits by remember {
        mutableStateOf(
            when {
                editingTx != null -> editingTx.amountMinor.toString()
                refundFromTx != null -> refundFromTx.amountMinor.toString()
                else -> ""
            }
        )
    }
    var feeDigits by remember { mutableStateOf(editingTx?.feeMinor?.takeIf { it > 0L }?.toString().orEmpty()) }
    var selectedAccountId by remember {
        mutableStateOf(
            editingTx?.accountId ?: refundFromTx?.accountId ?: activeAccounts.firstOrNull()?.id.orEmpty()
        )
    }
    var selectedToAccountId by remember {
        mutableStateOf(
            editingTx?.toAccountId
                ?: activeAccounts.firstOrNull { it.id != selectedAccountId }?.id.orEmpty()
        )
    }
    val relevantCategories = remember(snapshot, txType) {
        val catType = when (txType) {
            TransactionType.INCOME -> CategoryType.INCOME.name
            TransactionType.EXPENSE, TransactionType.REFUND -> CategoryType.EXPENSE.name
            else -> null
        }
        if (catType == null) emptyList()
        else snapshot.categories.filter { it.type == catType && it.archivedAtUtc == null }
    }
    var selectedCategoryId by remember(txType) {
        mutableStateOf(
            editingTx?.categoryId?.takeIf { id -> relevantCategories.any { it.id == id } }
                ?: refundFromTx?.categoryId?.takeIf { id -> relevantCategories.any { it.id == id } }
                ?: relevantCategories.firstOrNull()?.id.orEmpty()
        )
    }
    var occurredAtUtc by remember { mutableLongStateOf(editingTx?.occurredAtUtc ?: System.currentTimeMillis()) }
    var note by remember { mutableStateOf(editingTx?.note ?: if (refundFromTx != null) "Refund: ${refundFromTx.note}" else "") }
    var showDatePicker by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = when {
                    editingTx != null -> "Ubah ${txType.labelId}"
                    refundFromTx != null -> "Catat Refund"
                    else -> "Tambah ${txType.labelId}"
                },
                style = MaterialTheme.typography.headlineSmall,
                color = ForestInk
            )

            if (activeAccounts.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = RdWarningContainer
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Tambahkan minimal 1 rekening IDR sebelum mencatat transaksi.",
                            style = MaterialTheme.typography.bodySmall,
                            color = RdWarning
                        )
                        Button(onClick = {
                            onDismiss()
                            onOpenAccounts()
                        }) {
                            Text("Buka Rekening")
                        }
                    }
                }
                return@Column
            }

            if (editingTx == null && refundFromTx == null) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(TransactionType.EXPENSE, TransactionType.INCOME, TransactionType.TRANSFER).forEach { t ->
                        FilterChip(
                            selected = txType == t,
                            onClick = {
                                txType = t
                                errorMessage = null
                            },
                            label = { Text(if (t == TransactionType.TRANSFER) "Transfer" else t.labelId) },
                            modifier = Modifier.testTag("form_type_${t.name.lowercase()}")
                        )
                    }
                }
            }

            OutlinedTextField(
                value = amountDigits,
                onValueChange = {
                    amountDigits = CurrencyFormatter.sanitizeDigitsOnly(it)
                    errorMessage = null
                },
                label = { Text("Nominal (Rupiah bulat)") },
                prefix = { Text("Rp ") },
                supportingText = {
                    val parsed = CurrencyFormatter.parseIdrInput(amountDigits)
                    if (parsed != null) Text(CurrencyFormatter.formatIdr(parsed))
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("form_amount_input")
            )

            Text("Rekening Asal", style = MaterialTheme.typography.labelLarge, color = ForestInk)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                activeAccounts.forEach { acc ->
                    FilterChip(
                        selected = selectedAccountId == acc.id,
                        onClick = {
                            selectedAccountId = acc.id
                            if (selectedToAccountId == acc.id) {
                                selectedToAccountId = activeAccounts.firstOrNull { it.id != acc.id }?.id.orEmpty()
                            }
                        },
                        label = { Text(acc.name) }
                    )
                }
            }

            if (txType == TransactionType.TRANSFER) {
                Text("Rekening Tujuan (workspace sama)", style = MaterialTheme.typography.labelLarge, color = ForestInk)
                if (activeAccounts.size < 2) {
                    RdStatusPill(
                        text = "Butuh minimal 2 rekening aktif untuk transfer",
                        containerColor = RdWarningContainer,
                        contentColor = RdWarning
                    )
                } else {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        activeAccounts.filter { it.id != selectedAccountId }.forEach { acc ->
                            FilterChip(
                                selected = selectedToAccountId == acc.id,
                                onClick = { selectedToAccountId = acc.id },
                                label = { Text(acc.name) }
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = feeDigits,
                    onValueChange = { feeDigits = CurrencyFormatter.sanitizeDigitsOnly(it) },
                    label = { Text("Biaya Transfer (opsional, dicatat terpisah)") },
                    prefix = { Text("Rp ") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (txType == TransactionType.INCOME || txType == TransactionType.EXPENSE || txType == TransactionType.REFUND) {
                Text("Kategori", style = MaterialTheme.typography.labelLarge, color = ForestInk)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    relevantCategories.forEach { cat ->
                        FilterChip(
                            selected = selectedCategoryId == cat.id,
                            onClick = { selectedCategoryId = cat.id },
                            label = { Text(cat.name) }
                        )
                    }
                }
            }

            OutlinedButton(
                onClick = { showDatePicker = true },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Filled.CalendarMonth, contentDescription = null)
                Spacer(Modifier.height(0.dp).padding(horizontal = 4.dp))
                Text("Tanggal: ${DateUtilsId.formatDateShort(occurredAtUtc)}")
            }

            OutlinedTextField(
                value = note,
                onValueChange = { note = it.take(240) },
                label = { Text("Catatan (opsional)") },
                maxLines = 2,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("form_note_input")
            )

            if (errorMessage != null) {
                Text(
                    text = errorMessage!!,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Button(
                onClick = {
                    val amount = CurrencyFormatter.parseIdrInput(amountDigits)
                    if (amount == null) {
                        errorMessage = "Masukkan nominal rupiah bulat lebih dari Rp0."
                        return@Button
                    }
                    val fee = if (txType == TransactionType.TRANSFER && feeDigits.isNotBlank()) {
                        CurrencyFormatter.parseIdrInput(feeDigits, requirePositive = false) ?: run {
                            errorMessage = "Biaya transfer tidak valid."
                            return@Button
                        }
                    } else 0L

                    if (selectedAccountId.isEmpty()) {
                        errorMessage = "Pilih rekening asal."
                        return@Button
                    }
                    if (txType == TransactionType.TRANSFER && (selectedToAccountId.isEmpty() || selectedToAccountId == selectedAccountId)) {
                        errorMessage = "Pilih rekening tujuan yang berbeda dalam workspace yang sama."
                        return@Button
                    }
                    if ((txType == TransactionType.INCOME || txType == TransactionType.EXPENSE || txType == TransactionType.REFUND) && selectedCategoryId.isEmpty()) {
                        errorMessage = "Pilih kategori terlebih dahulu."
                        return@Button
                    }
                    onSave(
                        txType,
                        amount,
                        fee,
                        selectedAccountId,
                        if (txType == TransactionType.TRANSFER) selectedToAccountId else null,
                        if (txType == TransactionType.TRANSFER || txType == TransactionType.OPENING_BALANCE) null else selectedCategoryId,
                        occurredAtUtc,
                        note,
                        refundFromTx?.id
                    )
                },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("form_save_tx_button")
            ) {
                Text(stringResource(R.string.action_save))
            }
        }
    }

    if (showDatePicker) {
        val state = rememberDatePickerState(initialSelectedDateMillis = occurredAtUtc)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { occurredAtUtc = it }
                    showDatePicker = false
                }) { Text("Pilih") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Batal") }
            }
        ) {
            DatePicker(state = state)
        }
    }
}
