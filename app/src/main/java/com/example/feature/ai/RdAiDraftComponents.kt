package com.example.feature.ai

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.ai.RdAiParsedDraft
import com.example.core.common.CurrencyFormatter
import com.example.core.design.RdStatusPill
import com.example.core.domain.CategoryType
import com.example.core.domain.TransactionType
import com.example.core.domain.WorkspaceSnapshot
import com.example.ui.theme.ForestInk
import com.example.ui.theme.RdLime
import com.example.ui.theme.RdMint
import com.example.ui.theme.RdNegative
import com.example.ui.theme.RdNegativeContainer
import com.example.ui.theme.RdPositive
import com.example.ui.theme.RdPositiveContainer
import com.example.ui.theme.RdWarning
import com.example.ui.theme.RdWarningContainer

/** Opt-in privacy consent card displayed before the first Gemini request is made. */
@Composable
fun RdAiConsentCard(
    shareSummaryDefault: Boolean,
    redactedPayloadPreview: String,
    onAccept: (shareSummary: Boolean) -> Unit
) {
    var shareSummary by remember(shareSummaryDefault) { mutableStateOf(shareSummaryDefault) }
    var showPayloadDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("ai_consent_card"),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(Icons.Filled.PrivacyTip, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Text(
                text = stringResource(R.string.ai_consent_title),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = ForestInk
            )
        }
        Text(
            text = stringResource(R.string.ai_consent_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Sertakan ringkasan angka bulan ini",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = ForestInk
                )
                Text(
                    text = "Tanpa nama/nomor rekening, catatan, atau identitas",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(
                checked = shareSummary,
                onCheckedChange = { shareSummary = it },
                modifier = Modifier.testTag("ai_consent_share_switch")
            )
        }
        OutlinedButton(
            onClick = { showPayloadDialog = true },
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("ai_preview_payload_button")
        ) {
            Icon(Icons.Filled.Visibility, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Lihat Contoh Data yang Dikirim")
        }
        Button(
            onClick = { onAccept(shareSummary) },
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .testTag("ai_consent_accept_button")
        ) {
            Icon(Icons.Filled.VerifiedUser, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Setujui & Lanjutkan")
        }
    }

    if (showPayloadDialog) {
        RdAiPayloadPreviewDialog(
            payloadJson = redactedPayloadPreview,
            onDismiss = { showPayloadDialog = false }
        )
    }
}

@Composable
fun RdAiPayloadPreviewDialog(
    payloadJson: String,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Contoh Ringkasan yang Dikirim") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Hanya ringkasan angka berikut yang disertakan bila opsi ini aktif. Nama rekening, nomor rekening, dan catatan pribadi tetap tersimpan di perangkat.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = RdMint.copy(alpha = 0.25f)
                ) {
                    Text(
                        text = payloadJson,
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                        color = ForestInk,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 260.dp)
                            .verticalScroll(rememberScrollState())
                            .horizontalScroll(rememberScrollState())
                            .padding(12.dp)
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_close)) }
        }
    )
}

/** Editable, reviewable draft card — users must explicitly tap "Simpan ke Buku Besar" to post. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RdAiDraftCard(
    draft: RdAiParsedDraft,
    snapshot: WorkspaceSnapshot?,
    isDemoMode: Boolean,
    onChange: (RdAiParsedDraft) -> Unit,
    onSave: (RdAiParsedDraft) -> Unit,
    onDismiss: () -> Unit
) {
    var amountDigits by remember(draft.id, draft.amountMinor) { mutableStateOf(draft.amountMinor.toString()) }
    val activeAccounts = remember(snapshot) { snapshot?.accounts?.filter { it.archivedAtUtc == null }.orEmpty() }
    val matchingCategories = remember(snapshot, draft.type) {
        val catType = when (draft.type) {
            TransactionType.INCOME -> CategoryType.INCOME.name
            TransactionType.EXPENSE, TransactionType.REFUND -> CategoryType.EXPENSE.name
            else -> null
        }
        if (catType == null) emptyList()
        else snapshot?.categories?.filter { it.type == catType && it.archivedAtUtc == null }.orEmpty()
    }

    val parsedAmount = CurrencyFormatter.parseIdrInput(amountDigits)
    val canSave = !draft.savedToLedger &&
        !isDemoMode &&
        parsedAmount != null &&
        draft.selectedAccountId.isNotBlank() &&
        (draft.type != TransactionType.TRANSFER || (draft.selectedToAccountId.isNotBlank() && draft.selectedToAccountId != draft.selectedAccountId)) &&
        (draft.type == TransactionType.TRANSFER || draft.selectedCategoryId.isNotBlank())

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("ai_draft_card"),
        shape = RoundedCornerShape(18.dp),
        color = if (draft.savedToLedger) RdPositiveContainer.copy(alpha = 0.45f) else MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(
            width = 1.dp,
            color = if (draft.savedToLedger) RdPositive.copy(alpha = 0.4f) else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                val (pillBg, pillFg) = when {
                    draft.savedToLedger -> RdPositiveContainer to RdPositive
                    draft.type == TransactionType.INCOME -> RdPositiveContainer to RdPositive
                    draft.type == TransactionType.EXPENSE -> RdNegativeContainer to RdNegative
                    else -> RdMint.copy(alpha = 0.65f) to ForestInk
                }
                RdStatusPill(
                    text = if (draft.savedToLedger) "Tersimpan" else "Draf • ${draft.type.labelId}",
                    containerColor = pillBg,
                    contentColor = pillFg,
                    icon = if (draft.savedToLedger) Icons.Filled.CheckCircle else null
                )
                if (!draft.savedToLedger) {
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = "Buang draf", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            if (draft.savedToLedger) {
                Text(
                    text = "${draft.note} — ${CurrencyFormatter.formatIdr(draft.amountMinor)}",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = ForestInk
                )
                return@Column
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(TransactionType.EXPENSE, TransactionType.INCOME, TransactionType.TRANSFER).forEach { t ->
                    FilterChip(
                        selected = draft.type == t,
                        onClick = {
                            val nextCatType = if (t == TransactionType.INCOME) CategoryType.INCOME.name else CategoryType.EXPENSE.name
                            val nextCatId = if (t == TransactionType.TRANSFER) "" else {
                                snapshot?.categories?.firstOrNull { it.type == nextCatType && it.archivedAtUtc == null }?.id.orEmpty()
                            }
                            onChange(draft.copy(type = t, selectedCategoryId = nextCatId))
                        },
                        label = { Text(if (t == TransactionType.TRANSFER) "Transfer" else t.labelId) }
                    )
                }
            }

            OutlinedTextField(
                value = amountDigits,
                onValueChange = { raw ->
                    val clean = CurrencyFormatter.sanitizeDigitsOnly(raw)
                    amountDigits = clean
                    CurrencyFormatter.parseIdrInput(clean)?.let { amt ->
                        onChange(draft.copy(amountMinor = amt))
                    }
                },
                label = { Text("Nominal (Rupiah bulat)") },
                prefix = { Text("Rp ") },
                supportingText = {
                    if (parsedAmount != null) Text(CurrencyFormatter.formatIdr(parsedAmount))
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = draft.note,
                onValueChange = { onChange(draft.copy(note = it.take(240))) },
                label = { Text("Catatan") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            if (activeAccounts.isEmpty()) {
                RdStatusPill(
                    text = "Tambahkan rekening IDR terlebih dahulu sebelum menyimpan",
                    containerColor = RdWarningContainer,
                    contentColor = RdWarning
                )
            } else {
                Text("Rekening Asal", style = MaterialTheme.typography.labelMedium, color = ForestInk)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    activeAccounts.forEach { acc ->
                        FilterChip(
                            selected = draft.selectedAccountId == acc.id,
                            onClick = { onChange(draft.copy(selectedAccountId = acc.id)) },
                            label = { Text(acc.name) }
                        )
                    }
                }
            }

            if (draft.type == TransactionType.TRANSFER && activeAccounts.size >= 2) {
                Text("Rekening Tujuan", style = MaterialTheme.typography.labelMedium, color = ForestInk)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    activeAccounts.filter { it.id != draft.selectedAccountId }.forEach { acc ->
                        FilterChip(
                            selected = draft.selectedToAccountId == acc.id,
                            onClick = { onChange(draft.copy(selectedToAccountId = acc.id)) },
                            label = { Text(acc.name) }
                        )
                    }
                }
            }

            if (draft.type != TransactionType.TRANSFER && matchingCategories.isNotEmpty()) {
                Text(
                    text = if (draft.categoryHint.isNotBlank()) "Kategori (saran: ${draft.categoryHint})" else "Kategori",
                    style = MaterialTheme.typography.labelMedium,
                    color = ForestInk
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    matchingCategories.forEach { cat ->
                        FilterChip(
                            selected = draft.selectedCategoryId == cat.id,
                            onClick = { onChange(draft.copy(selectedCategoryId = cat.id)) },
                            label = { Text(cat.name) }
                        )
                    }
                }
            }

            if (isDemoMode) {
                Text(
                    text = "Keluar dari Mode Demo untuk menyimpan draf ke catatan utama.",
                    style = MaterialTheme.typography.labelSmall,
                    color = RdWarning
                )
            }

            Button(
                onClick = {
                    if (parsedAmount != null) {
                        onSave(draft.copy(amountMinor = parsedAmount))
                    }
                },
                enabled = canSave,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("ai_draft_save_button")
            ) {
                Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Simpan ke Catatan")
            }
        }
    }
}
