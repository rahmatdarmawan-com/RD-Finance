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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.common.CurrencyFormatter
import com.example.core.design.RdHeroGeometricCard
import com.example.core.design.RdStatusPill
import com.example.core.design.RdStickerCard
import com.example.core.lab.VendorPaymentStatus
import com.example.core.lab.WeddingVendor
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
fun WeddingPlannerScreen(
    labVm: LabViewModel,
    contentPadding: PaddingValues
) {
    val store by labVm.data.collectAsStateWithLifecycle()
    val plan = store.weddingPlan

    var showConfigDialog by remember { mutableStateOf(false) }
    var showVendorDialog by remember { mutableStateOf(false) }
    var editingVendor by remember { mutableStateOf<WeddingVendor?>(null) }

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
                title = "Wedding Planner",
                subtitle = "Simulasi tamu, katering & termin vendor",
                onBack = { labVm.backToHub() },
                trailing = {
                    OutlinedButton(
                        onClick = { showConfigDialog = true },
                        border = BorderStroke(1.5.dp, ForestInk),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text("Atur", color = ForestInk)
                    }
                }
            )
        }

        item {
            RdHeroGeometricCard(containerColor = RdNegativeContainer) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(plan.coupleTitle, style = MaterialTheme.typography.titleLarge, color = ForestInk)
                    Text(
                        text = "${plan.guestCount} tamu • Katering ${CurrencyFormatter.formatIdr(plan.cateringPerPaxMinor)}/pax",
                        style = MaterialTheme.typography.bodySmall,
                        color = ForestInk.copy(alpha = 0.85f)
                    )
                    Spacer(Modifier.height(4.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column {
                            Text("Estimasi Katering", style = MaterialTheme.typography.labelSmall, color = ForestInk.copy(alpha = 0.75f))
                            Text(CurrencyFormatter.formatIdr(plan.estimatedCateringMinor), style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold).merge(TabularAmountStyle), color = ForestInk)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("Target Budget", style = MaterialTheme.typography.labelSmall, color = ForestInk.copy(alpha = 0.75f))
                            Text(CurrencyFormatter.formatIdr(plan.totalBudgetTargetMinor), style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold).merge(TabularAmountStyle), color = ForestInk)
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Total Kontrak: ${CurrencyFormatter.formatIdr(plan.totalVendorContractMinor)}", style = MaterialTheme.typography.labelSmall.merge(TabularAmountStyle), color = ForestInk)
                        Text("Sisa Bayar: ${CurrencyFormatter.formatIdr(plan.totalVendorRemainingMinor)}", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold).merge(TabularAmountStyle), color = RdNegative)
                    }
                    Text(
                        text = if (plan.budgetDeltaMinor >= 0L) "Ruang aman budget: ${CurrencyFormatter.formatIdr(plan.budgetDeltaMinor)}"
                        else "Melebihi target budget: ${CurrencyFormatter.formatIdr(-plan.budgetDeltaMinor)}",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (plan.budgetDeltaMinor >= 0L) RdPositive else RdNegative
                    )
                }
            }
        }

        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { labVm.applyWeddingTemplate() },
                    colors = ButtonDefaults.buttonColors(containerColor = RdLime, contentColor = ForestInk),
                    border = BorderStroke(1.25.dp, ForestInk),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f).testTag("wedding_apply_template_btn")
                ) {
                    Icon(Icons.Filled.AutoFixHigh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Text(" Template RAB")
                }
                Button(
                    onClick = { showVendorDialog = true },
                    colors = ButtonDefaults.buttonColors(containerColor = ForestInk, contentColor = RdLime),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f).testTag("wedding_add_vendor_btn")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Text(" Vendor")
                }
            }
        }

        if (plan.vendors.isEmpty()) {
            item {
                RdStickerCard(containerColor = RdPaper, shadowOffset = 2.dp) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Daftar vendor masih kosong.", style = MaterialTheme.typography.titleSmall, color = ForestInk)
                        Text(
                            "Ketuk \"Template RAB\" untuk membuat pos Katering, Venue, Dekorasi, Dokumentasi, MUA & KUA otomatis sesuai jumlah tamumu.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(plan.vendors, key = { it.id }) { v ->
                val (bg, fg) = when (v.status) {
                    VendorPaymentStatus.PAID -> RdPositiveContainer to RdPositive
                    VendorPaymentStatus.DP -> RdWarningContainer to RdWarning
                    VendorPaymentStatus.BOOKED -> RdMint.copy(alpha = 0.45f) to ForestInk
                }
                RdStickerCard(containerColor = RdPaper, shadowOffset = 2.dp) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = buildString {
                                        append(v.category.uppercase())
                                        if (v.dueLabel.isNotBlank()) append(" • ${v.dueLabel}")
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(v.vendorName, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = ForestInk)
                            }
                            RdStatusPill(v.status.labelId, bg, fg)
                            IconButton(onClick = { editingVendor = v }) {
                                Icon(Icons.Filled.Edit, contentDescription = "Ubah vendor", tint = ForestInk)
                            }
                            IconButton(onClick = { labVm.deleteWeddingVendor(v.id) }) {
                                Icon(Icons.Filled.Delete, contentDescription = "Hapus vendor", tint = RdNegative)
                            }
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Kontrak: ${CurrencyFormatter.formatIdr(v.contractMinor)}", style = MaterialTheme.typography.bodySmall.merge(TabularAmountStyle), color = ForestInk)
                            Text("Terbayar: ${CurrencyFormatter.formatIdr(v.paidMinor)}", style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold).merge(TabularAmountStyle), color = RdPositive)
                        }
                    }
                }
            }
        }
    }

    if (showConfigDialog) {
        var title by remember { mutableStateOf(plan.coupleTitle) }
        var guests by remember { mutableStateOf(plan.guestCount.toString()) }
        var perPax by remember { mutableStateOf(plan.cateringPerPaxMinor.toString()) }
        var target by remember { mutableStateOf(plan.totalBudgetTargetMinor.toString()) }

        AlertDialog(
            onDismissRequest = { showConfigDialog = false },
            title = { Text("Simulasi Tamu & Budget") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Judul Acara") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = guests, onValueChange = { guests = it.filter(Char::isDigit) }, label = { Text("Jumlah Tamu (pax)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = perPax, onValueChange = { perPax = it.filter(Char::isDigit) }, label = { Text("Katering per Pax (Rp)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = target, onValueChange = { target = it.filter(Char::isDigit) }, label = { Text("Target Budget Total (Rp)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(onClick = {
                    labVm.updateWeddingConfig(
                        coupleTitle = title,
                        guestCount = guests.toIntOrNull() ?: 200,
                        cateringPerPaxMinor = perPax.toLongOrNull() ?: 120_000L,
                        targetBudgetMinor = target.toLongOrNull() ?: 100_000_000L
                    )
                    showConfigDialog = false
                }) { Text("Simpan") }
            },
            dismissButton = { TextButton(onClick = { showConfigDialog = false }) { Text("Batal") } }
        )
    }

    if (showVendorDialog || editingVendor != null) {
        val prev = editingVendor
        var cat by remember(prev) { mutableStateOf(prev?.category ?: "Katering") }
        var name by remember(prev) { mutableStateOf(prev?.vendorName ?: "") }
        var contract by remember(prev) { mutableStateOf(prev?.contractMinor?.toString() ?: "") }
        var paid by remember(prev) { mutableStateOf(prev?.paidMinor?.toString() ?: "0") }
        var due by remember(prev) { mutableStateOf(prev?.dueLabel ?: "H-30") }
        var status by remember(prev) { mutableStateOf(prev?.status ?: VendorPaymentStatus.BOOKED) }
        var error by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { showVendorDialog = false; editingVendor = null },
            title = { Text(if (prev == null) "Tambah Vendor" else "Ubah Vendor") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = cat, onValueChange = { cat = it }, label = { Text("Kategori") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = name, onValueChange = { name = it; error = null }, label = { Text("Nama Vendor") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = contract, onValueChange = { contract = it.filter(Char::isDigit) }, label = { Text("Nilai Kontrak (Rp)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = paid, onValueChange = { paid = it.filter(Char::isDigit) }, label = { Text("Sudah Dibayar (Rp)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = due, onValueChange = { due = it }, label = { Text("Jatuh Tempo (mis: H-30)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        VendorPaymentStatus.entries.forEach { s ->
                            FilterChip(selected = status == s, onClick = { status = s }, label = { Text(s.labelId) })
                        }
                    }
                    if (error != null) Text(error.orEmpty(), color = RdNegative, style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (name.isBlank()) error = "Nama vendor wajib diisi."
                    else {
                        val cVal = contract.toLongOrNull() ?: 0L
                        val pVal = paid.toLongOrNull() ?: 0L
                        if (prev == null) {
                            labVm.addWeddingVendor(cat, name, cVal, pVal, status, due)
                        } else {
                            labVm.updateWeddingVendor(prev.copy(category = cat, vendorName = name, contractMinor = cVal, paidMinor = pVal, status = status, dueLabel = due))
                        }
                        showVendorDialog = false
                        editingVendor = null
                    }
                }) { Text("Simpan") }
            },
            dismissButton = {
                TextButton(onClick = { showVendorDialog = false; editingVendor = null }) { Text("Batal") }
            }
        )
    }
}
