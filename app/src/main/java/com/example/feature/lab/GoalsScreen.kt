package com.example.feature.lab

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.common.CurrencyFormatter
import com.example.core.design.RdEmptyStateCard
import com.example.core.design.RdHeroGeometricCard
import com.example.core.design.RdStatusPill
import com.example.core.design.RdStickerCard
import com.example.core.lab.GoalCategory
import com.example.core.lab.GoalItem
import com.example.ui.theme.ForestInk
import com.example.ui.theme.RdLime
import com.example.ui.theme.RdMint
import com.example.ui.theme.RdNegative
import com.example.ui.theme.RdPaper
import com.example.ui.theme.RdPositive
import com.example.ui.theme.RdPositiveContainer
import com.example.ui.theme.TabularAmountStyle

@Composable
fun GoalsScreen(
    labVm: LabViewModel,
    contentPadding: PaddingValues
) {
    val store by labVm.data.collectAsStateWithLifecycle()
    val goals = store.goals
    var showCreateDialog by remember { mutableStateOf(false) }
    var adjustTarget by remember { mutableStateOf<Pair<GoalItem, Boolean>?>(null) }

    val totalSaved = goals.sumOf { it.savedMinor }
    val totalTarget = goals.sumOf { it.targetMinor }
    val overallPct = if (totalTarget > 0L) ((totalSaved.toDouble() / totalTarget.toDouble()) * 100.0).toInt().coerceIn(0, 100) else 0

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = contentPadding.calculateTopPadding() + 8.dp,
            bottom = contentPadding.calculateBottomPadding() + 32.dp
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            LabSubHeader(
                title = "RD Goals",
                subtitle = "Alokasi target tabungan non-pengeluaran",
                onBack = { labVm.backToHub() },
                trailing = {
                    Button(
                        onClick = { showCreateDialog = true },
                        colors = ButtonDefaults.buttonColors(containerColor = ForestInk, contentColor = RdLime),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.testTag("goals_add_button")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text(" Baru")
                    }
                }
            )
        }

        item {
            RdHeroGeometricCard(containerColor = RdLime) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Total Terkumpul ($overallPct%)",
                        style = MaterialTheme.typography.labelLarge,
                        color = ForestInk
                    )
                    Text(
                        text = CurrencyFormatter.formatIdr(totalSaved),
                        style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold).merge(TabularAmountStyle),
                        color = ForestInk
                    )
                    Text(
                        text = "dari target ${CurrencyFormatter.formatIdr(totalTarget)} • ${goals.count { it.isCompleted }}/${goals.size} tercapai",
                        style = MaterialTheme.typography.bodySmall,
                        color = ForestInk.copy(alpha = 0.8f)
                    )
                    Spacer(Modifier.height(4.dp))
                    LinearProgressIndicator(
                        progress = { if (totalTarget > 0L) (totalSaved.toDouble() / totalTarget.toDouble()).toFloat().coerceIn(0f, 1f) else 0f },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                            .clip(RoundedCornerShape(99.dp)),
                        color = ForestInk,
                        trackColor = RdPaper
                    )
                }
            }
        }

        if (goals.isEmpty()) {
            item {
                RdEmptyStateCard(
                    title = "Belum ada target tabungan.",
                    body = "Buat target pertamamu untuk Dana Darurat, Pendidikan, DP Rumah, atau Ibadah.",
                    actionLabel = "Buat Target Pertama",
                    onAction = { showCreateDialog = true },
                    actionTestTag = "goals_empty_add_button"
                )
            }
        } else {
            items(goals, key = { it.id }) { goal ->
                RdStickerCard(containerColor = RdPaper, shadowOffset = 3.dp) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Filled.Flag, contentDescription = null, tint = ForestInk, modifier = Modifier.size(20.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = goal.title,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = ForestInk
                                )
                                Text(
                                    text = buildString {
                                        append(goal.category.labelId)
                                        if (goal.targetDateLabel.isNotBlank()) append(" • Target ${goal.targetDateLabel}")
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (goal.isCompleted) {
                                RdStatusPill("Tercapai", RdPositiveContainer, RdPositive, Icons.Filled.CheckCircle)
                            }
                            IconButton(onClick = { labVm.deleteGoal(goal.id) }) {
                                Icon(Icons.Filled.Delete, contentDescription = "Hapus target", tint = RdNegative)
                            }
                        }

                        LinearProgressIndicator(
                            progress = { goal.progressRatio },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(10.dp)
                                .clip(RoundedCornerShape(99.dp)),
                            color = if (goal.isCompleted) RdPositive else ForestInk,
                            trackColor = RdMint.copy(alpha = 0.45f)
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "${CurrencyFormatter.formatIdr(goal.savedMinor)} / ${CurrencyFormatter.formatIdr(goal.targetMinor)}",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold).merge(TabularAmountStyle),
                                color = ForestInk
                            )
                            Text(
                                text = "${(goal.progressRatio * 100f).toInt()}%",
                                style = MaterialTheme.typography.labelLarge,
                                color = RdPositive
                            )
                        }
                        if (!goal.isCompleted) {
                            Text(
                                text = "Kurang ${CurrencyFormatter.formatIdr(goal.remainingMinor)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (goal.note.isNotBlank()) {
                            Text(goal.note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { adjustTarget = goal to true },
                                colors = ButtonDefaults.buttonColors(containerColor = RdLime, contentColor = ForestInk),
                                border = BorderStroke(1.25.dp, ForestInk),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Text(" Isi Saldo")
                            }
                            OutlinedButton(
                                onClick = { adjustTarget = goal to false },
                                border = BorderStroke(1.25.dp, ForestInk),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Filled.Remove, contentDescription = null, modifier = Modifier.size(16.dp), tint = ForestInk)
                                Text(" Tarik", color = ForestInk)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        var title by remember { mutableStateOf("") }
        var targetText by remember { mutableStateOf("") }
        var targetDate by remember { mutableStateOf("") }
        var note by remember { mutableStateOf("") }
        var category by remember { mutableStateOf(GoalCategory.EMERGENCY) }
        var error by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text("Buat Target Baru") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it; error = null },
                        label = { Text("Nama Target") },
                        placeholder = { Text("Misal: Dana Darurat 6 Bulan") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(GoalCategory.entries) { cat ->
                            FilterChip(
                                selected = category == cat,
                                onClick = { category = cat },
                                label = { Text(cat.labelId) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = targetText,
                        onValueChange = { targetText = it.filter(Char::isDigit); error = null },
                        label = { Text("Nominal Target (Rp)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = targetDate,
                        onValueChange = { targetDate = it },
                        label = { Text("Target Waktu (opsional)") },
                        placeholder = { Text("Misal: Des 2027") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it },
                        label = { Text("Catatan (opsional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (error != null) {
                        Text(error.orEmpty(), color = RdNegative, style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val amount = targetText.toLongOrNull() ?: 0L
                    when {
                        title.isBlank() -> error = "Nama target wajib diisi."
                        amount <= 0L -> error = "Nominal target harus lebih dari 0."
                        else -> {
                            labVm.addGoal(title, category, amount, targetDate, note)
                            showCreateDialog = false
                        }
                    }
                }) {
                    Text("Simpan")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) { Text("Batal") }
            }
        )
    }

    adjustTarget?.let { (goal, isDeposit) ->
        var amountText by remember { mutableStateOf("") }
        var error by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { adjustTarget = null },
            title = { Text(if (isDeposit) "Isi Saldo: ${goal.title}" else "Tarik Saldo: ${goal.title}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Saldo saat ini: ${CurrencyFormatter.formatIdr(goal.savedMinor)}",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(100_000L to "+100rb", 500_000L to "+500rb", 1_000_000L to "+1jt").forEach { (preset, lbl) ->
                            FilterChip(
                                selected = false,
                                onClick = { amountText = preset.toString() },
                                label = { Text(lbl.replace("+", if (isDeposit) "+" else "-")) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { amountText = it.filter(Char::isDigit); error = null },
                        label = { Text("Nominal (Rp)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (error != null) {
                        Text(error.orEmpty(), color = RdNegative, style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val amt = amountText.toLongOrNull() ?: 0L
                    if (amt <= 0L) {
                        error = "Masukkan nominal yang valid."
                    } else {
                        labVm.adjustGoalBalance(goal.id, if (isDeposit) amt else -amt)
                        adjustTarget = null
                    }
                }) {
                    Text("Terapkan")
                }
            },
            dismissButton = {
                TextButton(onClick = { adjustTarget = null }) { Text("Batal") }
            }
        )
    }
}
