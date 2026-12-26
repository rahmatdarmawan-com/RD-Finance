package com.example.feature.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FolderCopy
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NetworkCheck
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.core.common.DateUtilsId
import com.example.core.database.BackupManifestEntity
import com.example.core.database.UserPreferences
import com.example.core.design.IconBadge
import com.example.core.design.RdStatusPill
import com.example.core.export.BackupPreview
import com.example.core.security.BackupCrypto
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

import com.example.core.common.CurrencyFormatter
import com.example.feature.home.ZakatSettingsDialog

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    preferences: UserPreferences,
    isDemoMode: Boolean,
    onBack: () -> Unit,
    onOpenWorkspaces: () -> Unit,
    onOpenAccounts: () -> Unit,
    onOpenCategories: () -> Unit,
    onOpenBudgets: () -> Unit,
    onOpenBackupAndExport: () -> Unit,
    onOpenSecurity: () -> Unit,
    onOpenPermissions: () -> Unit = {},
    onOpenAiDiagnostics: () -> Unit = {},
    onOpenAbout: () -> Unit,
    onToggleDemoMode: () -> Unit,
    onToggleHideBalanceDefault: (Boolean) -> Unit,
    onToggleReduceMotion: (Boolean) -> Unit,
    onSaveZakatSettings: (goldPricePerGramIdr: Long, haulStartDateMillis: Long?) -> Unit = { _, _ -> },
    onWipeAllData: () -> Unit
) {
    BackHandler(onBack = onBack)
    var showWipeDialog by remember { mutableStateOf(false) }
    var showZakatDialog by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = RdPaper,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.action_settings)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_back))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = RdPaper)
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = innerPadding.calculateTopPadding() + 8.dp,
                bottom = innerPadding.calculateBottomPadding() + 32.dp
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item { SectionLabel("Keuangan & Ruang") }
            item { SettingsRow("Ruang Keuangan", "Pribadi, Keluarga, Organisasi, Bisnis, Proyek", Icons.Filled.FolderCopy, "settings_workspaces_row", onOpenWorkspaces) }
            item { SettingsRow("Rekening IDR", "Tunai, Bank, E-Wallet, Investasi", Icons.Filled.AccountBalanceWallet, "settings_accounts_row", onOpenAccounts) }
            item { SettingsRow("Kategori", "Atur kategori pemasukan dan pengeluaran", Icons.Filled.Category, "settings_categories_row", onOpenCategories) }
            item { SettingsRow("Budget Bulanan", "Batas pengeluaran per kategori", Icons.Filled.PieChart, "settings_budgets_row", onOpenBudgets) }
            item {
                SettingsRow(
                    title = "Acuan Zakat & Harga Emas",
                    subtitle = "Rp${CurrencyFormatter.formatIdr(preferences.goldPricePerGramIdr).removePrefix("Rp")}/gram • Nisab 85 gram",
                    icon = Icons.Filled.VerifiedUser,
                    testTag = "settings_zakat_row",
                    onClick = { showZakatDialog = true }
                )
            }

            item { Spacer(Modifier.height(6.dp)); SectionLabel("Data, Backup & Ekspor") }
            item { SettingsRow("Backup & Ekspor", "XLSX, CSV, backup .rdfbackup, dan pemulihan", Icons.Filled.Backup, "settings_backup_row", onOpenBackupAndExport) }
            item {
                SettingsRow(
                    title = if (isDemoMode) "Keluar dari Mode Demo" else "Buka Mode Demo",
                    subtitle = "Pratinjau data contoh tanpa mengubah catatan utama",
                    icon = Icons.Filled.Science,
                    testTag = "settings_demo_row",
                    onClick = onToggleDemoMode
                )
            }

            item { Spacer(Modifier.height(6.dp)); SectionLabel("Keamanan & Tampilan") }
            item { SettingsRow("Kunci Aplikasi & PIN", if (preferences.appLockEnabled) "Aktif" else "Nonaktif", Icons.Filled.Security, "settings_security_row", onOpenSecurity) }
            item {
                SettingsRow(
                    title = "Izin & Akses Perangkat",
                    subtitle = "Kamera, mikrofon, biometrik, file, berbagi, dan kalender",
                    icon = Icons.Filled.AdminPanelSettings,
                    testTag = "settings_permissions_row",
                    onClick = onOpenPermissions
                )
            }
            item {
                SettingsRow(
                    title = "Diagnostik Koneksi AI",
                    subtitle = "Uji token App Check, reCAPTCHA, dan koneksi Firebase AI",
                    icon = Icons.Filled.NetworkCheck,
                    testTag = "settings_ai_diagnostics_row",
                    onClick = onOpenAiDiagnostics
                )
            }
            item {
                SettingsToggleRow(
                    title = "Sembunyikan Saldo Saat Dibuka",
                    subtitle = "Menyamarkan angka saldo di Beranda dan Laporan",
                    checked = preferences.hideBalanceDefault,
                    onCheckedChange = onToggleHideBalanceDefault
                )
            }
            item {
                SettingsToggleRow(
                    title = "Kurangi Animasi",
                    subtitle = "Menyederhanakan transisi layar",
                    checked = preferences.reduceMotion,
                    onCheckedChange = onToggleReduceMotion
                )
            }

            item { Spacer(Modifier.height(6.dp)); SectionLabel("Informasi") }
            item { SettingsRow("Tentang Kami", "Rahmat Darmawan, M.Ak., CMM. • v${BuildConfig.VERSION_NAME}", Icons.Filled.Info, "settings_about_row", onOpenAbout) }

            item { Spacer(Modifier.height(6.dp)); SectionLabel("Zona Bahaya") }
            item {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_wipe_data_row")
                        .clickable { showWipeDialog = true },
                    shape = RoundedCornerShape(16.dp),
                    color = RdNegativeContainer
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        IconBadge(Icons.Filled.DeleteForever, Color.White.copy(alpha = 0.7f), RdNegative)
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Hapus Semua Data Lokal", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = RdNegative)
                            Text("Tidak dapat dibatalkan tanpa backup .rdfbackup", style = MaterialTheme.typography.bodySmall, color = RdNegative)
                        }
                    }
                }
            }
        }
    }

    if (showWipeDialog) {
        var confirmText by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showWipeDialog = false },
            title = { Text("Hapus Semua Data Lokal?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Seluruh ruang, rekening, transaksi, dan budget di perangkat ini akan dihapus permanen. Ketik HAPUS untuk konfirmasi.")
                    OutlinedTextField(
                        value = confirmText,
                        onValueChange = { confirmText = it },
                        placeholder = { Text("HAPUS") },
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = confirmText == "HAPUS",
                    colors = ButtonDefaults.buttonColors(containerColor = RdNegative),
                    onClick = {
                        showWipeDialog = false
                        onWipeAllData()
                    }
                ) { Text("Hapus Permanen") }
            },
            dismissButton = { TextButton(onClick = { showWipeDialog = false }) { Text("Batal") } }
        )
    }

    if (showZakatDialog) {
        ZakatSettingsDialog(
            initialGoldPricePerGramIdr = preferences.goldPricePerGramIdr,
            initialHaulStartDateMillis = preferences.haulStartDateMillis,
            onDismiss = { showZakatDialog = false },
            onSave = { price, haul ->
                showZakatDialog = false
                onSaveZakatSettings(price, haul)
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SecuritySettingsScreen(
    preferences: UserPreferences,
    onBack: () -> Unit,
    onSetLockEnabled: (Boolean, String?) -> Unit,
    onUpdatePin: (String) -> Unit,
    onUpdateTimeout: (Int) -> Unit,
    onLockNow: () -> Unit
) {
    BackHandler(onBack = onBack)
    var showSetPinDialog by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = RdPaper,
        topBar = {
            TopAppBar(
                title = { Text("Keamanan & Kunci Aplikasi") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_back))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = RdPaper)
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = innerPadding.calculateTopPadding() + 8.dp,
                bottom = innerPadding.calculateBottomPadding() + 28.dp
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = RdPositiveContainer
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.VerifiedUser, contentDescription = null, tint = RdPositive)
                        Text(
                            text = "Catatan disimpan secara lokal dan terenkripsi di perangkat tanpa backup otomatis ke cloud.",
                            style = MaterialTheme.typography.bodySmall,
                            color = ForestInk
                        )
                    }
                }
            }
            item {
                SettingsToggleRow(
                    title = "Aktifkan Kunci Aplikasi",
                    subtitle = "Mendukung biometrik dan PIN 6 angka",
                    checked = preferences.appLockEnabled,
                    onCheckedChange = { enabled ->
                        if (enabled && !preferences.hasPinConfigured) {
                            showSetPinDialog = true
                        } else {
                            onSetLockEnabled(enabled, null)
                        }
                    }
                )
            }
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLowest
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Batas Waktu Penguncian Otomatis", style = MaterialTheme.typography.titleSmall, color = ForestInk)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(0 to "Langsung", 60 to "1 mnt", 300 to "5 mnt").forEach { (sec, label) ->
                                FilterChip(
                                    selected = preferences.lockTimeoutSeconds == sec,
                                    onClick = { onUpdateTimeout(sec) },
                                    label = { Text(label) }
                                )
                            }
                        }
                    }
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { showSetPinDialog = true },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(if (preferences.hasPinConfigured) "Ubah PIN" else "Atur PIN 6 Digit")
                    }
                    if (preferences.appLockEnabled) {
                        Button(
                            onClick = onLockNow,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Kunci Sekarang")
                        }
                    }
                }
            }
        }
    }

    if (showSetPinDialog) {
        var pin by remember { mutableStateOf("") }
        var confirm by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showSetPinDialog = false },
            title = { Text("Atur PIN 6 Digit") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = pin,
                        onValueChange = { pin = it.filter(Char::isDigit).take(6) },
                        label = { Text("PIN Baru (6 angka)") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = confirm,
                        onValueChange = { confirm = it.filter(Char::isDigit).take(6) },
                        label = { Text("Konfirmasi PIN") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = pin.length == 6 && pin == confirm,
                    onClick = {
                        showSetPinDialog = false
                        onUpdatePin(pin)
                    }
                ) { Text("Simpan PIN") }
            },
            dismissButton = { TextButton(onClick = { showSetPinDialog = false }) { Text("Batal") } }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BackupAndExportScreen(
    manifests: List<BackupManifestEntity>,
    pendingPreview: BackupPreview?,
    isBusy: Boolean,
    onBack: () -> Unit,
    onTriggerXlsxExport: () -> Unit,
    onTriggerCsvExport: () -> Unit = {},
    onShareCsv: () -> Unit = {},
    onShareXlsx: () -> Unit = {},
    onOpenCalendarReminder: () -> Unit = {},
    onTriggerBackupCreate: (passphrase: String) -> Unit,
    onTriggerRestorePick: (passphrase: String) -> Unit,
    onConfirmRestore: () -> Unit,
    onDismissPreview: () -> Unit
) {
    BackHandler(onBack = onBack)
    var showBackupDialog by remember { mutableStateOf(false) }
    var showRestorePassDialog by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = RdPaper,
        topBar = {
            TopAppBar(
                title = { Text("Backup & Ekspor") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_back))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = RdPaper)
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = innerPadding.calculateTopPadding() + 8.dp,
                bottom = innerPadding.calculateBottomPadding() + 32.dp
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLowest
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Ekspor Laporan (XLSX & CSV)", style = MaterialTheme.typography.titleMedium, color = ForestInk)
                        Text(
                            text = "Simpan ke perangkat atau bagikan ke WhatsApp, Email, dan Google Drive. Catatan: file XLSX/CSV tidak terenkripsi dan bukan pengganti backup penuh.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            Button(
                                onClick = onTriggerXlsxExport,
                                enabled = !isBusy,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("backup_export_xlsx_button")
                            ) {
                                Icon(Icons.Filled.FileDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Simpan XLSX", maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = onTriggerCsvExport,
                                enabled = !isBusy,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("backup_export_csv_button")
                            ) {
                                Icon(Icons.Filled.TableChart, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Simpan CSV", maxLines = 1)
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                onClick = onShareCsv,
                                enabled = !isBusy,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("backup_share_csv_button")
                            ) {
                                Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Bagikan CSV", maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = onShareXlsx,
                                enabled = !isBusy,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("backup_share_xlsx_button")
                            ) {
                                Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Bagikan XLSX", maxLines = 1)
                            }
                        }
                    }
                }
            }

            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLowest
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("Backup Terenkripsi (.rdfbackup)", style = MaterialTheme.typography.titleMedium, color = ForestInk, modifier = Modifier.weight(1f))
                            RdStatusPill("Terkunci", RdLime, ForestInk)
                        }
                        Text(
                            text = "Dilindungi frasa sandi pilihanmu untuk dipulihkan di perangkat baru. Simpan frasa sandi dengan aman; jika hilang, file tidak dapat dibuka.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            Button(
                                onClick = { showBackupDialog = true },
                                enabled = !isBusy,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("backup_create_button")
                            ) {
                                Icon(Icons.Filled.Backup, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Buat Backup")
                            }
                            OutlinedButton(
                                onClick = { showRestorePassDialog = true },
                                enabled = !isBusy,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("backup_restore_button")
                            ) {
                                Icon(Icons.Filled.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Pulihkan")
                            }
                        }
                    }
                }
            }

            item {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("backup_calendar_reminder_card")
                        .clickable { onOpenCalendarReminder() },
                    shape = RoundedCornerShape(18.dp),
                    color = RdMint.copy(alpha = 0.55f)
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconBadge(Icons.Filled.CalendarMonth, Color.White.copy(alpha = 0.8f), ForestInk)
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Pengingat Backup di Kalender", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = ForestInk)
                            Text("Jadwalkan pengingat review & backup rutin di aplikasi Kalender perangkat.", style = MaterialTheme.typography.bodySmall, color = ForestInk)
                        }
                    }
                }
            }

            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = RdWarningContainer.copy(alpha = 0.65f)
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconBadge(Icons.Filled.CloudOff, Color.White.copy(alpha = 0.7f), RdWarning)
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Google Drive, WhatsApp & Email", style = MaterialTheme.typography.titleSmall, color = ForestInk)
                            Text("Gunakan tombol Bagikan CSV/XLSX untuk kirim laporan ke Google Drive, WhatsApp, atau Email. Sinkronisasi otomatis cloud belum diaktifkan demi privasi penuh.", style = MaterialTheme.typography.bodySmall, color = ForestInk)
                        }
                    }
                }
            }

            if (manifests.isNotEmpty()) {
                item { SectionLabel("Riwayat Backup & Pemulihan") }
                items(manifests, key = { it.id }) { m ->
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLowest
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("${m.status} • ${DateUtilsId.formatDateTime(m.createdAtUtc)}", style = MaterialTheme.typography.titleSmall, color = ForestInk)
                            Text("${m.workspaceCount} ruang • ${m.transactionCount} transaksi", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("Kode cek: ${m.checksumSha256.take(12)}…", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }

    if (showBackupDialog) {
        PassphraseDialog(
            title = "Buat Frasa Sandi Backup",
            description = "Minimal ${BackupCrypto.MIN_PASSPHRASE_LENGTH} karakter. Simpan baik-baik — RD Finance tidak menyimpan frasa sandi ini.",
            confirmLabel = "Lanjut Simpan",
            requireConfirm = true,
            onDismiss = { showBackupDialog = false },
            onConfirm = { pass ->
                showBackupDialog = false
                onTriggerBackupCreate(pass)
            }
        )
    }

    if (showRestorePassDialog) {
        PassphraseDialog(
            title = "Buka Backup .rdfbackup",
            description = "Masukkan frasa sandi backup untuk memverifikasi isi file sebelum mengganti data.",
            confirmLabel = "Pilih File Backup",
            requireConfirm = false,
            onDismiss = { showRestorePassDialog = false },
            onConfirm = { pass ->
                showRestorePassDialog = false
                onTriggerRestorePick(pass)
            }
        )
    }

    pendingPreview?.let { preview ->
        AlertDialog(
            onDismissRequest = onDismissPreview,
            title = { Text("Pratinjau Pemulihan Terverifikasi") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    RdStatusPill("Saldo Seimbang & Valid", RdPositiveContainer, RdPositive)
                    Text("Dibuat: ${DateUtilsId.formatDateTime(preview.createdAtUtc)}", style = MaterialTheme.typography.bodySmall)
                    Text("Ruang: ${preview.workspaceCount}", style = MaterialTheme.typography.bodySmall)
                    Text("Rekening: ${preview.accountCount}", style = MaterialTheme.typography.bodySmall)
                    Text("Transaksi: ${preview.transactionCount}", style = MaterialTheme.typography.bodySmall)
                    Text("Versi Aplikasi: ${preview.appVersion}", style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Konfirmasi akan membuat salinan pengaman terlebih dahulu sebelum mengganti data saat ini dengan isi backup.",
                        style = MaterialTheme.typography.labelSmall,
                        color = RdNegative
                    )
                }
            },
            confirmButton = {
                Button(onClick = onConfirmRestore, colors = ButtonDefaults.buttonColors(containerColor = RdNegative)) {
                    Text("Ganti Semua Data")
                }
            },
            dismissButton = { TextButton(onClick = onDismissPreview) { Text("Batal") } }
        )
    }
}

@Composable
private fun PassphraseDialog(
    title: String,
    description: String,
    confirmLabel: String,
    requireConfirm: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var pass by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    val valid = pass.length >= BackupCrypto.MIN_PASSPHRASE_LENGTH && (!requireConfirm || pass == confirm)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(description, style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(
                    value = pass,
                    onValueChange = { pass = it },
                    label = { Text("Frasa Sandi") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true
                )
                if (requireConfirm) {
                    OutlinedTextField(
                        value = confirm,
                        onValueChange = { confirm = it },
                        label = { Text("Ulangi Frasa Sandi") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true
                    )
                }
            }
        },
        confirmButton = {
            Button(enabled = valid, onClick = { onConfirm(pass) }) { Text(confirmLabel) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutScreen(onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    var showLicenses by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = RdPaper,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.about_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_back))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = RdPaper)
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = innerPadding.calculateTopPadding() + 8.dp,
                bottom = innerPadding.calculateBottomPadding() + 32.dp
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLowest
                ) {
                    Column(
                        modifier = Modifier.padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.developer_portrait),
                            contentDescription = stringResource(R.string.about_portrait_cd),
                            contentScale = ContentScale.Crop,
                            alignment = Alignment.TopCenter,
                            modifier = Modifier
                                .size(136.dp)
                                .clip(CircleShape)
                                .background(RdMint)
                        )
                        Spacer(Modifier.height(14.dp))
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.headlineMedium,
                            color = ForestInk
                        )
                        Text(
                            text = stringResource(R.string.app_tagline),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.height(12.dp))
                        RdStatusPill(
                            text = stringResource(R.string.about_developer_label),
                            containerColor = RdLime,
                            contentColor = ForestInk
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = stringResource(R.string.about_developer_name),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = ForestInk,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = stringResource(R.string.about_ecosystem),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLowest
                ) {
                    Text(
                        text = stringResource(R.string.about_narrative),
                        style = MaterialTheme.typography.bodyLarge,
                        color = ForestInk,
                        modifier = Modifier.padding(18.dp)
                    )
                }
            }

            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLowest
                ) {
                    Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        AboutMetaRow("Versi Aplikasi", BuildConfig.VERSION_NAME)
                        AboutMetaRow("Website Resmi", stringResource(R.string.about_website))
                        AboutMetaRow("Privasi Data", "Lokal dan terenkripsi di perangkat")
                        AboutMetaRow("Mode Penggunaan", "Offline + asisten & pindai struk opsional")
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = stringResource(R.string.about_privacy_note),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            item {
                OutlinedButton(
                    onClick = { showLicenses = true },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Lisensi Pihak Ketiga")
                }
            }
        }
    }

    if (showLicenses) {
        AlertDialog(
            onDismissRequest = { showLicenses = false },
            title = { Text("Lisensi Pihak Ketiga") },
            text = {
                Text(
                    "• Kotlin & Jetpack Compose / AndroidX / Room / DataStore / Biometric — Apache License 2.0\n" +
                        "• SQLCipher for Android (net.zetetic:sqlcipher-android) — BSD License\n" +
                        "• Font Inter — SIL Open Font License 1.1\n\n" +
                        "Ekspor XLSX dan backup .rdfbackup dibuat dengan pustaka standar Java/Android tanpa dependensi cloud."
                )
            },
            confirmButton = { TextButton(onClick = { showLicenses = false }) { Text("Tutup") } }
        )
    }
}

@Composable
private fun AboutMetaRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(12.dp))
        Text(value, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold), color = ForestInk, textAlign = TextAlign.End)
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 4.dp, bottom = 2.dp, start = 4.dp)
    )
}

@Composable
private fun SettingsRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            IconBadge(icon = icon, containerColor = RdMint.copy(alpha = 0.55f), iconTint = ForestInk)
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = ForestInk)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = ForestInk)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(checked = checked, onCheckedChange = onCheckedChange)
        }
    }
}
