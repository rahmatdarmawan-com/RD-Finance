package com.example.feature.home

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.common.CurrencyFormatter
import com.example.core.common.DateUtilsId
import com.example.core.database.UserPreferences
import com.example.core.design.RdMotion
import com.example.core.design.RdStatusPill
import com.example.core.design.RdStickerCard
import com.example.ui.theme.ForestInk
import com.example.ui.theme.LocalReduceMotion
import com.example.ui.theme.RdLime
import com.example.ui.theme.RdMint
import com.example.ui.theme.RdPaper
import com.example.ui.theme.RdPositive
import com.example.ui.theme.RdPositiveContainer
import com.example.ui.theme.RdWarning
import com.example.ui.theme.RdWarningContainer
import com.example.ui.theme.TabularAmountStyle
import java.util.concurrent.TimeUnit
import kotlin.math.roundToLong

@Composable
fun ZakatHomeCard(
    totalBalanceMinor: Long,
    goldPricePerGramIdr: Long,
    haulStartDateMillis: Long?,
    balanceHidden: Boolean,
    onEditSettings: () -> Unit,
    onOpenShariaCalculator: () -> Unit
) {
    val safeGoldPrice = if (goldPricePerGramIdr > 0L) goldPricePerGramIdr else UserPreferences.DEFAULT_GOLD_PRICE_PER_GRAM_IDR
    val nisabMinor = safeGoldPrice * UserPreferences.NISAB_GOLD_GRAMS
    val safeBalance = totalBalanceMinor.coerceAtLeast(0L)
    val reachedNisab = safeBalance >= nisabMinor && nisabMinor > 0L
    val zakatDueMinor = (safeBalance * 0.025).roundToLong()
    val remainingToNisab = (nisabMinor - safeBalance).coerceAtLeast(0L)
    val progressRatio = if (nisabMinor > 0L) (safeBalance.toFloat() / nisabMinor.toFloat()).coerceIn(0f, 1f) else 0f

    val elapsedHaulDays = remember(haulStartDateMillis) {
        haulStartDateMillis?.let { start ->
            val diff = System.currentTimeMillis() - start
            if (diff > 0L) TimeUnit.MILLISECONDS.toDays(diff) else 0L
        }
    }
    val haulFulfilled = reachedNisab && elapsedHaulDays != null && elapsedHaulDays >= UserPreferences.HAUL_DAYS_HIJRI
    val remainingHaulDays = elapsedHaulDays?.let { (UserPreferences.HAUL_DAYS_HIJRI - it).coerceAtLeast(0L) }

    val reduceMotion = LocalReduceMotion.current
    val animatedProgress by animateFloatAsState(
        targetValue = progressRatio,
        animationSpec = if (reduceMotion) snap() else RdMotion.quickTween(600),
        label = "zakat_nisab_progress"
    )

    val (pillLabel, pillBg, pillFg, pillIcon) = when {
        haulFulfilled -> Quadruple("Wajib Zakat", RdPositiveContainer, RdPositive, Icons.Filled.CheckCircle)
        reachedNisab -> Quadruple("Mencapai Nisab", RdWarningContainer, RdWarning, Icons.Filled.Schedule)
        else -> Quadruple("Belum Wajib Zakat", RdMint.copy(alpha = 0.55f), ForestInk, Icons.Filled.Info)
    }

    RdStickerCard(
        containerColor = RdPaper,
        shadowOffset = 3.dp,
        cornerRadius = 20.dp,
        modifier = Modifier.testTag("home_zakat_summary_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(11.dp),
                        color = if (haulFulfilled) RdPositiveContainer else RdLime.copy(alpha = 0.7f),
                        border = BorderStroke(1.5.dp, ForestInk)
                    ) {
                        Box(
                            modifier = Modifier.size(36.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.VerifiedUser,
                                contentDescription = null,
                                tint = if (haulFulfilled) RdPositive else ForestInk,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                    Column {
                        Text(
                            text = "Zakat Mal Pribadi",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = ForestInk
                        )
                        Text(
                            text = "Emas ${CurrencyFormatter.formatIdr(safeGoldPrice)}/g",
                            style = MaterialTheme.typography.labelSmall.merge(TabularAmountStyle),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                RdStatusPill(
                    text = pillLabel,
                    containerColor = pillBg,
                    contentColor = pillFg,
                    icon = pillIcon
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = if (reachedNisab) {
                            if (haulFulfilled) "Zakat Wajib Dibayar (2,5%)" else "Estimasi Zakat (2,5%)"
                        } else {
                            "Saldo Pribadi"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = CurrencyFormatter.formatIdr(
                            amountMinor = if (reachedNisab) zakatDueMinor else safeBalance,
                            hidden = balanceHidden
                        ),
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold).merge(TabularAmountStyle),
                        color = if (haulFulfilled) RdPositive else ForestInk
                    )
                }
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "Nisab (85 gram)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = CurrencyFormatter.formatIdr(nisabMinor, hidden = false),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold).merge(TabularAmountStyle),
                        color = ForestInk
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .clip(RoundedCornerShape(99.dp))
                    .background(RdPaper)
                    .border(1.5.dp, ForestInk, RoundedCornerShape(99.dp))
            ) {
                if (animatedProgress > 0f) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(animatedProgress)
                            .height(10.dp)
                            .clip(RoundedCornerShape(99.dp))
                            .background(
                                when {
                                    haulFulfilled -> RdPositive
                                    reachedNisab -> RdWarning
                                    else -> RdMint
                                }
                            )
                    )
                }
            }

            val explanation = when {
                !reachedNisab && balanceHidden ->
                    "Saldomu belum sampai nisab 85 gram emas. Zakat mal baru wajib kalau sudah capai nisab & bertahan 1 haul (354 hari / 1 tahun Hijriah)."
                !reachedNisab ->
                    "Belum wajib zakat karena saldo masih kurang ${CurrencyFormatter.formatIdr(remainingToNisab)} dari nisab. Zakat mal wajib kalau harta mencapai nisab & bertahan 1 haul (354 hari / 1 tahun Hijriah)."
                haulFulfilled && haulStartDateMillis != null ->
                    "Saldo sudah capai nisab & melewati 1 haul (${elapsedHaulDays} hari sejak ${DateUtilsId.formatDateShort(haulStartDateMillis)}). Zakat 2,5% siap ditunaikan lewat lembaga tepercaya."
                reachedNisab && haulStartDateMillis != null && remainingHaulDays != null ->
                    "Saldo sudah capai nisab. Haul jalan ${elapsedHaulDays} hari sejak ${DateUtilsId.formatDateShort(haulStartDateMillis)} (sisa $remainingHaulDays hari lagi ke 354 hari)."
                else ->
                    "Saldo sudah capai nisab. Zakat 2,5% wajib ditunaikan kalau saldo bertahan 1 haul (354 hari / 1 tahun Hijriah). Atur tanggal mulai haul biar hitungannya otomatis."
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = when {
                    haulFulfilled -> RdPositiveContainer
                    reachedNisab -> RdWarningContainer
                    else -> RdMint.copy(alpha = 0.35f)
                },
                border = BorderStroke(1.25.dp, ForestInk.copy(alpha = 0.28f))
            ) {
                Text(
                    text = explanation,
                    style = MaterialTheme.typography.bodySmall,
                    color = ForestInk,
                    modifier = Modifier.padding(10.dp)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onEditSettings,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.5.dp, ForestInk),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("home_zakat_edit_button")
                ) {
                    Icon(Icons.Filled.Tune, contentDescription = null, tint = ForestInk, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Nisab & Haul", color = ForestInk, maxLines = 1)
                }
                TextButton(
                    onClick = onOpenShariaCalculator,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("home_zakat_open_sharia_button")
                ) {
                    Text("Kalkulator RD Sharia", color = ForestInk, fontWeight = FontWeight.SemiBold, maxLines = 1)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ZakatSettingsDialog(
    initialGoldPricePerGramIdr: Long,
    initialHaulStartDateMillis: Long?,
    onDismiss: () -> Unit,
    onSave: (goldPricePerGramIdr: Long, haulStartDateMillis: Long?) -> Unit
) {
    var goldPriceDigits by remember(initialGoldPricePerGramIdr) {
        mutableStateOf(
            (if (initialGoldPricePerGramIdr > 0L) initialGoldPricePerGramIdr else UserPreferences.DEFAULT_GOLD_PRICE_PER_GRAM_IDR).toString()
        )
    }
    var haulStart by remember(initialHaulStartDateMillis) { mutableStateOf(initialHaulStartDateMillis) }
    var showDatePicker by remember { mutableStateOf(false) }

    val parsedPrice = CurrencyFormatter.parseIdrInput(goldPriceDigits) ?: 0L
    val nisabPreview = parsedPrice * UserPreferences.NISAB_GOLD_GRAMS

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = RdPaper,
        title = { Text("Pengaturan Nisab & Haul", color = ForestInk) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Acuan default Rp2.500.000/gram (Desember 2026). Nisab dihitung sebesar 85 gram emas.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = goldPriceDigits,
                    onValueChange = { goldPriceDigits = CurrencyFormatter.sanitizeDigitsOnly(it).take(10) },
                    label = { Text("Harga emas per gram (Rp)") },
                    prefix = { Text("Rp ") },
                    supportingText = {
                        if (parsedPrice > 0L) {
                            Text(
                                text = "Nisab 85 gram = ${CurrencyFormatter.formatIdr(nisabPreview)}",
                                style = MaterialTheme.typography.labelSmall.merge(TabularAmountStyle)
                            )
                        }
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = RdMint.copy(alpha = 0.35f)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Tanggal Mulai Haul (Opsional)",
                            style = MaterialTheme.typography.labelLarge,
                            color = ForestInk
                        )
                        Text(
                            text = haulStart?.let {
                                "Dimulai pada ${DateUtilsId.formatDateShort(it)} (1 haul = 354 hari)."
                            } ?: "Belum diatur. Pilih tanggal saat saldo mulai mencapai nisab.",
                            style = MaterialTheme.typography.bodySmall,
                            color = ForestInk
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { showDatePicker = true },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Filled.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (haulStart == null) "Pilih Tanggal" else "Ubah")
                            }
                            if (haulStart != null) {
                                TextButton(
                                    onClick = { haulStart = null },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Text("Hapus")
                                }
                            } else {
                                TextButton(
                                    onClick = { haulStart = System.currentTimeMillis() },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Text("Hari Ini")
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = parsedPrice > 0L,
                onClick = { onSave(parsedPrice, haulStart) }
            ) {
                Text("Simpan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal")
            }
        }
    )

    if (showDatePicker) {
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = haulStart ?: System.currentTimeMillis()
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { haulStart = it }
                        showDatePicker = false
                    }
                ) { Text("Pilih") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Batal") }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }
}

private data class Quadruple<A, B, C, D>(
    val first: A,
    val second: B,
    val third: C,
    val fourth: D
)
