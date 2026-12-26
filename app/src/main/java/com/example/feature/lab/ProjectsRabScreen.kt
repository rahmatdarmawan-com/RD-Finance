package com.example.feature.lab

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import com.example.core.lab.ProjectRab
import com.example.core.lab.RabItem
import com.example.core.lab.RabItemStatus
import com.example.ui.theme.ForestInk
import com.example.ui.theme.RdLime
import com.example.ui.theme.RdMint
import com.example.ui.theme.RdNegative
import com.example.ui.theme.RdNegativeContainer
import com.example.ui.theme.RdPaper
import com.example.ui.theme.RdPositive
import com.example.ui.theme.RdPositiveContainer
import com.example.ui.theme.RdWarning
import com.example.ui.theme.RdWarningContainer
import com.example.ui.theme.TabularAmountStyle

@Composable
fun ProjectsRabScreen(
    labVm: LabViewModel,
    contentPadding: PaddingValues
) {
    val store by labVm.data.collectAsStateWithLifecycle()
    val projects = store.projects
    var selectedProjectId by remember(projects) { mutableStateOf(projects.firstOrNull()?.id) }
    val selectedProject: ProjectRab? = projects.firstOrNull { it.id == selectedProjectId } ?: projects.firstOrNull()

    var showNewProjectDialog by remember { mutableStateOf(false) }
    var showAddItemDialog by remember { mutableStateOf(false) }
    var editingItem by remember { mutableStateOf<RabItem?>(null) }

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
                title = "Projects & RAB",
                subtitle = "Estimasi, DP, realisasi & selisih biaya proyek",
                onBack = { labVm.backToHub() },
                trailing = {
                    Button(
                        onClick = { showNewProjectDialog = true },
                        colors = ButtonDefaults.buttonColors(containerColor = ForestInk, contentColor = RdLime),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.testTag("rab_new_project_button")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text(" Proyek")
                    }
                }
            )
        }

        if (projects.isEmpty()) {
            item {
                RdEmptyStateCard(
                    title = "Belum ada proyek RAB.",
                    body = "Buat proyek pertamamu untuk renovasi, acara, pengadaan barang, atau kerjaan klien.",
                    actionLabel = "Buat Proyek Pertama",
                    onAction = { showNewProjectDialog = true },
                    actionTestTag = "rab_empty_add_button"
                )
            }
        } else {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    projects.forEach { p ->
                        FilterChip(
                            selected = p.id == selectedProject?.id,
                            onClick = { selectedProjectId = p.id },
                            label = { Text(p.name) }
                        )
                    }
                }
            }

            selectedProject?.let { proj ->
                item {
                    RdHeroGeometricCard(containerColor = RdWarningContainer) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(proj.name, style = MaterialTheme.typography.titleLarge, color = ForestInk)
                                IconButton(onClick = { labVm.deleteProject(proj.id) }) {
                                    Icon(Icons.Filled.Delete, contentDescription = "Hapus proyek", tint = RdNegative)
                                }
                            }
                            Text(
                                text = "Sumber Dana: ${proj.fundingSource} • DP: ${CurrencyFormatter.formatIdr(proj.downPaymentMinor)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = ForestInk.copy(alpha = 0.8f)
                            )
                            Spacer(Modifier.height(4.dp))
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Column {
                                    Text("Estimasi RAB", style = MaterialTheme.typography.labelSmall, color = ForestInk.copy(alpha = 0.75f))
                                    Text(CurrencyFormatter.formatIdr(proj.totalEstimatedMinor), style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold).merge(TabularAmountStyle), color = ForestInk)
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text("Realisasi", style = MaterialTheme.typography.labelSmall, color = ForestInk.copy(alpha = 0.75f))
                                    Text(CurrencyFormatter.formatIdr(proj.totalActualMinor), style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold).merge(TabularAmountStyle), color = ForestInk)
                                }
                            }
                            LinearProgressIndicator(
                                progress = { proj.realizationRatio },
                                modifier = Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(99.dp)),
                                color = if (proj.varianceMinor < 0L) RdNegative else ForestInk,
                                trackColor = RdPaper
                            )
                            val varText = if (proj.varianceMinor >= 0L) {
                                "Sisa anggaran: ${CurrencyFormatter.formatIdr(proj.varianceMinor)}"
                            } else {
                                "Melebihi RAB: ${CurrencyFormatter.formatIdr(-proj.varianceMinor)}"
                            }
                            Text(varText, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = if (proj.varianceMinor < 0L) RdNegative else RdPositive)
                        }
                    }
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Pos Item RAB (${proj.items.size})", style = MaterialTheme.typography.titleMedium, color = ForestInk)
                        TextButton(onClick = { showAddItemDialog = true }, modifier = Modifier.testTag("rab_add_item_button")) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Text(" Tambah Item")
                        }
                    }
                }

                if (proj.items.isEmpty()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = RdPaper,
                            border = BorderStroke(1.25.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth().clickable { showAddItemDialog = true }
                        ) {
                            Text(
                                "Belum ada item RAB. Ketuk untuk menambahkan pos biaya pertama.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                } else {
                    items(proj.items, key = { it.id }) { item ->
                        val (pillBg, pillFg) = when (item.status) {
                            RabItemStatus.PAID -> RdPositiveContainer to RdPositive
                            RabItemStatus.DP -> RdWarningContainer to RdWarning
                            RabItemStatus.DRAFT -> RdMint.copy(alpha = 0.45f) to ForestInk
                        }
                        RdStickerCard(containerColor = RdPaper, shadowOffset = 2.dp) {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text(item.groupName.uppercase(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Text(item.itemName, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = ForestInk)
                                    }
                                    RdStatusPill(item.status.labelId, pillBg, pillFg)
                                    IconButton(onClick = { editingItem = item }) {
                                        Icon(Icons.Filled.Edit, contentDescription = "Ubah item", tint = ForestInk)
                                    }
                                    IconButton(onClick = { labVm.deleteRabItem(proj.id, item.id) }) {
                                        Icon(Icons.Filled.Delete, contentDescription = "Hapus item", tint = RdNegative)
                                    }
                                }
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Est: ${CurrencyFormatter.formatIdr(item.estimatedMinor)}", style = MaterialTheme.typography.bodySmall.merge(TabularAmountStyle), color = ForestInk)
                                    Text("Real: ${CurrencyFormatter.formatIdr(item.actualMinor)}", style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold).merge(TabularAmountStyle), color = if (item.varianceMinor < 0L) RdNegative else ForestInk)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showNewProjectDialog) {
        var name by remember { mutableStateOf("") }
        var source by remember { mutableStateOf("Kas Utama") }
        var dp by remember { mutableStateOf("") }
        var error by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { showNewProjectDialog = false },
            title = { Text("Proyek RAB Baru") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it; error = null }, label = { Text("Nama Proyek") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = source, onValueChange = { source = it }, label = { Text("Sumber Dana") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = dp, onValueChange = { dp = it.filter(Char::isDigit) }, label = { Text("Uang Muka / DP Awal (Rp)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.fillMaxWidth())
                    if (error != null) Text(error.orEmpty(), color = RdNegative, style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (name.isBlank()) error = "Nama proyek wajib diisi."
                    else {
                        labVm.addProject(name, source, dp.toLongOrNull() ?: 0L)
                        showNewProjectDialog = false
                    }
                }) { Text("Buat") }
            },
            dismissButton = { TextButton(onClick = { showNewProjectDialog = false }) { Text("Batal") } }
        )
    }

    val activeProj = selectedProject
    if ((showAddItemDialog || editingItem != null) && activeProj != null) {
        val prev = editingItem
        var group by remember(prev) { mutableStateOf(prev?.groupName ?: "Material / Jasa") }
        var itemName by remember(prev) { mutableStateOf(prev?.itemName ?: "") }
        var est by remember(prev) { mutableStateOf(prev?.estimatedMinor?.toString() ?: "") }
        var act by remember(prev) { mutableStateOf(prev?.actualMinor?.toString() ?: "0") }
        var status by remember(prev) { mutableStateOf(prev?.status ?: RabItemStatus.DRAFT) }
        var error by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { showAddItemDialog = false; editingItem = null },
            title = { Text(if (prev == null) "Tambah Item RAB" else "Ubah Item RAB") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = group, onValueChange = { group = it }, label = { Text("Kelompok / Divisi") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = itemName, onValueChange = { itemName = it; error = null }, label = { Text("Nama Item") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = est, onValueChange = { est = it.filter(Char::isDigit) }, label = { Text("Estimasi (Rp)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = act, onValueChange = { act = it.filter(Char::isDigit) }, label = { Text("Realisasi (Rp)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        RabItemStatus.entries.forEach { s ->
                            FilterChip(selected = status == s, onClick = { status = s }, label = { Text(s.labelId) })
                        }
                    }
                    if (error != null) Text(error.orEmpty(), color = RdNegative, style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (itemName.isBlank()) error = "Nama item wajib diisi."
                    else {
                        val estVal = est.toLongOrNull() ?: 0L
                        val actVal = act.toLongOrNull() ?: 0L
                        if (prev == null) {
                            labVm.addRabItem(activeProj.id, group, itemName, estVal, actVal, status)
                        } else {
                            labVm.updateRabItem(activeProj.id, prev.copy(groupName = group, itemName = itemName, estimatedMinor = estVal, actualMinor = actVal, status = status))
                        }
                        showAddItemDialog = false
                        editingItem = null
                    }
                }) { Text("Simpan") }
            },
            dismissButton = {
                TextButton(onClick = { showAddItemDialog = false; editingItem = null }) { Text("Batal") }
            }
        )
    }
}
