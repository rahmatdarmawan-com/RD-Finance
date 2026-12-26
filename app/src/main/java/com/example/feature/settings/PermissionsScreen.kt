package com.example.feature.settings

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricManager
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.core.design.IconBadge
import com.example.core.design.RdStatusPill
import com.example.core.export.ShareExportHelper
import com.example.ui.theme.ForestInk
import com.example.ui.theme.RdLime
import com.example.ui.theme.RdMint
import com.example.ui.theme.RdPaper
import com.example.ui.theme.RdPositive
import com.example.ui.theme.RdPositiveContainer
import com.example.ui.theme.RdWarning
import com.example.ui.theme.RdWarningContainer

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PermissionsStatusScreen(
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current

    var cameraGranted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }
    var micGranted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        )
    }
    val bioAvailable = remember(context) {
        BiometricManager.from(context).canAuthenticate(
            BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.BIOMETRIC_WEAK
        ) == BiometricManager.BIOMETRIC_SUCCESS
    }

    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        cameraGranted = it
    }
    val micLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        micGranted = it
    }

    Scaffold(
        containerColor = RdPaper,
        topBar = {
            TopAppBar(
                title = { Text("Izin & Akses Perangkat") },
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
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = RdPositiveContainer,
                    border = BorderStroke(1.25.dp, ForestInk.copy(alpha = 0.25f))
                ) {
                    Text(
                        "RD Finance hanya meminta izin yang diperlukan: Kamera dan Mikrofon saat digunakan. File, Galeri, WhatsApp, Email, Google Drive, dan Kalender berjalan melalui fitur bawaan perangkat tanpa akses penyimpanan penuh.",
                        style = MaterialTheme.typography.bodySmall,
                        color = ForestInk,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }

            item {
                PermissionRowCard(
                    title = "Kamera (Scan Struk)",
                    description = "Digunakan untuk memotret struk atau bukti transfer.",
                    icon = Icons.Filled.CameraAlt,
                    badgeText = if (cameraGranted) "Aktif" else "Belum Aktif",
                    isActive = cameraGranted,
                    actionLabel = if (cameraGranted) null else "Aktifkan",
                    testTag = "perm_camera_btn",
                    onAction = { cameraLauncher.launch(Manifest.permission.CAMERA) }
                )
            }

            item {
                PermissionRowCard(
                    title = "Mikrofon (Catat Suara)",
                    description = "Digunakan saat merekam catatan suara transaksi.",
                    icon = Icons.Filled.Mic,
                    badgeText = if (micGranted) "Aktif" else "Belum Aktif",
                    isActive = micGranted,
                    actionLabel = if (micGranted) null else "Aktifkan",
                    testTag = "perm_mic_btn",
                    onAction = { micLauncher.launch(Manifest.permission.RECORD_AUDIO) }
                )
            }

            item {
                PermissionRowCard(
                    title = "Biometrik (Kunci Aplikasi)",
                    description = if (bioAvailable) "Sidik jari atau wajah siap digunakan untuk membuka aplikasi." else "Biometrik belum aktif di perangkat; gunakan PIN 6 angka.",
                    icon = Icons.Filled.Fingerprint,
                    badgeText = if (bioAvailable) "Tersedia" else "Pakai PIN",
                    isActive = bioAvailable,
                    actionLabel = null,
                    testTag = "perm_bio_row",
                    onAction = {}
                )
            }

            item {
                PermissionRowCard(
                    title = "Simpan File & Backup",
                    description = "Ekspor CSV, XLSX, dan backup .rdfbackup melalui pemilih file bawaan perangkat.",
                    icon = Icons.Filled.FolderOpen,
                    badgeText = "Siap",
                    isActive = true,
                    actionLabel = null,
                    testTag = "perm_saf_row",
                    onAction = {}
                )
            }

            item {
                PermissionRowCard(
                    title = "Galeri Foto",
                    description = "Pilih foto struk tanpa membuka seluruh akses galeri.",
                    icon = Icons.Filled.PhotoLibrary,
                    badgeText = "Siap",
                    isActive = true,
                    actionLabel = null,
                    testTag = "perm_gallery_row",
                    onAction = {}
                )
            }

            item {
                PermissionRowCard(
                    title = "WhatsApp, Email & Google Drive",
                    description = "Bagikan laporan CSV atau XLSX melalui menu berbagi sistem.",
                    icon = Icons.Filled.CloudUpload,
                    badgeText = "Siap",
                    isActive = true,
                    actionLabel = null,
                    testTag = "perm_share_row",
                    onAction = {}
                )
            }

            item {
                PermissionRowCard(
                    title = "Kalender (Pengingat)",
                    description = "Buat pengingat review keuangan atau zakat tanpa membaca jadwal pribadimu.",
                    icon = Icons.Filled.CalendarMonth,
                    badgeText = "Siap",
                    isActive = true,
                    actionLabel = "Coba",
                    testTag = "perm_calendar_btn",
                    onAction = {
                        ShareExportHelper.openCalendarReminder(
                            context = context,
                            title = "Review Keuangan RD Finance",
                            description = "Waktunya memeriksa arus kas, budget bulanan, dan menyimpan backup."
                        )
                    }
                )
            }

            item {
                Spacer(Modifier.size(4.dp))
                OutlinedButton(
                    onClick = { ShareExportHelper.openAppSettings(context) },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 50.dp)
                        .testTag("perm_open_settings_btn")
                ) {
                    Icon(Icons.Filled.Settings, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Buka Pengaturan Izin di HP", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun PermissionRowCard(
    title: String,
    description: String,
    icon: ImageVector,
    badgeText: String,
    isActive: Boolean,
    actionLabel: String?,
    testTag: String,
    onAction: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            IconBadge(
                icon = icon,
                containerColor = if (isActive) RdMint else RdWarningContainer,
                iconTint = ForestInk
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = ForestInk)
                Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.size(2.dp))
                RdStatusPill(
                    text = badgeText,
                    containerColor = if (isActive) RdLime else RdWarningContainer,
                    contentColor = if (isActive) ForestInk else RdWarning,
                    icon = if (isActive) Icons.Filled.CheckCircle else null
                )
            }
            if (actionLabel != null) {
                Button(
                    onClick = onAction,
                    colors = ButtonDefaults.buttonColors(containerColor = ForestInk, contentColor = RdPaper),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag(testTag)
                ) {
                    Text(actionLabel)
                }
            }
        }
    }
}
