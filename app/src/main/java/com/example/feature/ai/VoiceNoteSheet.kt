package com.example.feature.ai

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.core.ai.VoiceRecorderHelper
import com.example.core.export.ShareExportHelper
import com.example.ui.theme.ForestInk
import com.example.ui.theme.LocalReduceMotion
import com.example.ui.theme.RdLime
import com.example.ui.theme.RdMint
import com.example.ui.theme.RdNegative
import com.example.ui.theme.RdNegativeContainer
import com.example.ui.theme.RdPaper
import com.example.ui.theme.TabularAmountStyle
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VoiceNoteBottomSheet(
    consentAccepted: Boolean,
    onAcceptConsent: () -> Unit,
    onAudioReady: (audioBytes: ByteArray, mimeType: String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val reduceMotion = LocalReduceMotion.current
    val recorder = remember(context) { VoiceRecorderHelper(context) }

    var hasMicPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var permissionDenied by remember { mutableStateOf(false) }
    var isRecording by remember { mutableStateOf(false) }
    var elapsedSeconds by remember { mutableIntStateOf(0) }
    var localError by remember { mutableStateOf<String?>(null) }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasMicPermission = granted
        permissionDenied = !granted
        if (granted) {
            localError = null
        }
    }

    LaunchedEffect(isRecording) {
        if (isRecording) {
            elapsedSeconds = 0
            while (isRecording && elapsedSeconds < 60) {
                delay(1000L)
                elapsedSeconds += 1
            }
            if (isRecording && elapsedSeconds >= 60) {
                isRecording = false
                recorder.stopAndReadBytes()
                    .onSuccess { bytes -> onAudioReady(bytes, "audio/mp4") }
                    .onFailure { localError = it.message ?: "Rekaman suara belum dapat dibaca." }
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose { recorder.cancelAndCleanup() }
    }

    val pulseScale = if (isRecording && !reduceMotion) {
        val transition = rememberInfiniteTransition(label = "vn_pulse")
        transition.animateFloat(
            initialValue = 1f,
            targetValue = 1.15f,
            animationSpec = infiniteRepeatable(tween(650), RepeatMode.Reverse),
            label = "vn_scale"
        ).value
    } else {
        1f
    }

    ModalBottomSheet(
        onDismissRequest = {
            recorder.cancelAndCleanup()
            onDismiss()
        },
        containerColor = RdPaper
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Catat dengan Suara (VN)",
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                color = ForestInk
            )
            Text(
                text = "Ucapkan transaksi seperti biasa, contoh: “Beli kopi dua puluh lima ribu dan makan siang empat puluh ribu”.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            if (!consentAccepted) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = RdMint,
                    border = BorderStroke(1.5.dp, ForestInk),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            "Privasi Rekaman Suara",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = ForestInk
                        )
                        Text(
                            "Hanya rekaman singkat ini yang diproses menjadi draf transaksi. File sementara langsung dihapus dari perangkat.",
                            style = MaterialTheme.typography.bodySmall,
                            color = ForestInk
                        )
                        Button(
                            onClick = onAcceptConsent,
                            colors = ButtonDefaults.buttonColors(containerColor = ForestInk, contentColor = RdPaper),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("vn_accept_consent_button")
                        ) {
                            Text("Setuju & Lanjutkan")
                        }
                    }
                }
            } else if (!hasMicPermission) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = RdNegativeContainer,
                    border = BorderStroke(1.5.dp, ForestInk),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            if (permissionDenied) "Izin mikrofon belum aktif." else "Aktifkan izin mikrofon untuk merekam suara.",
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                            color = ForestInk,
                            textAlign = TextAlign.Center
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO) },
                                colors = ButtonDefaults.buttonColors(containerColor = ForestInk, contentColor = RdPaper),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("vn_request_mic_button")
                            ) {
                                Text("Izinkan Mikropon")
                            }
                            if (permissionDenied) {
                                OutlinedButton(
                                    onClick = { ShareExportHelper.openAppSettings(context) },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Icon(Icons.Filled.Settings, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Pengaturan")
                                }
                            }
                        }
                    }
                }
            } else {
                Spacer(Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .size(96.dp)
                        .scale(pulseScale)
                        .background(
                            color = if (isRecording) RdNegative else RdLime,
                            shape = CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isRecording) Icons.Filled.Stop else Icons.Filled.Mic,
                        contentDescription = if (isRecording) "Sedang merekam suara" else "Siap merekam suara",
                        tint = if (isRecording) RdPaper else ForestInk,
                        modifier = Modifier.size(44.dp)
                    )
                }

                val mm = elapsedSeconds / 60
                val ss = elapsedSeconds % 60
                Text(
                    text = if (isRecording) {
                        "Merekam • %02d:%02d / 01:00".format(mm, ss)
                    } else {
                        "Siap merekam (maks. 60 detik)"
                    },
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold).merge(TabularAmountStyle),
                    color = if (isRecording) RdNegative else ForestInk
                )

                localError?.let { err ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = RdNegativeContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            err,
                            style = MaterialTheme.typography.bodySmall,
                            color = ForestInk,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                if (!isRecording) {
                    Button(
                        onClick = {
                            localError = null
                            recorder.startRecording()
                                .onSuccess { isRecording = true }
                                .onFailure {
                                    localError = "Mikrofon tidak dapat dibuka: ${it.message ?: "sedang digunakan aplikasi lain"}"
                                }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = ForestInk, contentColor = RdPaper),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 50.dp)
                            .testTag("vn_start_record_button")
                    ) {
                        Icon(Icons.Filled.Mic, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Mulai Rekam VN", fontWeight = FontWeight.Bold)
                    }
                } else {
                    Button(
                        onClick = {
                            isRecording = false
                            recorder.stopAndReadBytes()
                                .onSuccess { bytes -> onAudioReady(bytes, "audio/mp4") }
                                .onFailure { localError = it.message ?: "Rekaman suara belum dapat dibaca." }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = RdLime, contentColor = ForestInk),
                        border = BorderStroke(1.75.dp, ForestInk),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 50.dp)
                            .testTag("vn_stop_and_process_button")
                    ) {
                        Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Hentikan & Susun Draf", fontWeight = FontWeight.Bold)
                    }
                }
            }

            TextButton(
                onClick = {
                    recorder.cancelAndCleanup()
                    onDismiss()
                },
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Batal", color = ForestInk)
            }
        }
    }
}
