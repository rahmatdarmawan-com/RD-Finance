package com.example.feature.settings

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.NetworkCheck
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.core.ai.AiDiagnosticReport
import com.example.core.ai.DiagnosticStepResult
import com.example.core.ai.DiagnosticStepStatus
import com.example.core.ai.RdAiDiagnosticsRunner
import com.example.core.design.RdStatusPill
import com.example.core.security.AppCheckDiagnosticsStore
import com.example.core.security.AppCheckInitStatus
import com.example.core.security.readInstalledApkFingerprints
import com.example.ui.theme.ForestInk
import com.example.ui.theme.RdGreen
import com.example.ui.theme.RdLime
import com.example.ui.theme.RdMutedInk
import com.example.ui.theme.RdNegative
import com.example.ui.theme.RdNegativeContainer
import com.example.ui.theme.RdOutlineVariant
import com.example.ui.theme.RdPaper
import com.example.ui.theme.RdPositive
import com.example.ui.theme.RdPositiveContainer
import com.example.ui.theme.RdSurfaceSubtle
import com.example.ui.theme.RdSurfaceWhite
import com.example.ui.theme.RdWarning
import com.example.ui.theme.RdWarningContainer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiDiagnosticsScreen(
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val initSnapshot by AppCheckDiagnosticsStore.state.collectAsStateWithLifecycle()
    val initialFingerprints = remember(context) { readInstalledApkFingerprints(context) }

    var isTesting by remember { mutableStateOf(false) }
    var report by remember {
        mutableStateOf(
            AiDiagnosticReport(
                initSnapshot = initSnapshot,
                fingerprints = initialFingerprints,
                sameDefaultAppForAiAndAppCheck = initSnapshot.sharedFirebaseInstance
            )
        )
    }

    val effectiveReport = remember(report, initSnapshot) {
        report.copy(initSnapshot = initSnapshot)
    }

    fun runDiagnostic(forceRefresh: Boolean) {
        if (isTesting) return
        isTesting = true
        report = report.copy(
            tokenResult = DiagnosticStepResult(status = DiagnosticStepStatus.RUNNING, detail = "Meminta token App Check…"),
            aiResult = DiagnosticStepResult(status = DiagnosticStepStatus.NOT_RUN, detail = "Menunggu hasil token App Check.")
        )
        scope.launch {
            try {
                report = RdAiDiagnosticsRunner.runFullCheck(
                    context = context,
                    forceRefreshToken = forceRefresh
                )
            } catch (c: CancellationException) {
                throw c
            } catch (t: Throwable) {
                report = report.copy(
                    tokenResult = DiagnosticStepResult(
                        status = DiagnosticStepStatus.FAILED,
                        detail = "Uji diagnostik terhenti.",
                        exceptionClass = t.javaClass.name,
                        errorCode = t.javaClass.simpleName,
                        sanitizedMessage = t.message?.take(240) ?: "(tanpa pesan)"
                    )
                )
            } finally {
                isTesting = false
            }
        }
    }

    fun copyReportToClipboard() {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.setPrimaryClip(ClipData.newPlainText("RD Finance AI Diagnostics", effectiveReport.toSanitizedPlainText()))
        scope.launch {
            snackbarHostState.showSnackbar("Laporan diagnostik tersanitasi disalin.")
        }
    }

    Scaffold(
        containerColor = RdPaper,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text("Diagnostik Koneksi AI") },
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
                DiagnosticSummaryCard(
                    report = effectiveReport,
                    isTesting = isTesting,
                    onTestConnection = { runDiagnostic(forceRefresh = false) },
                    onForceRefreshToken = { runDiagnostic(forceRefresh = true) },
                    onCopyReport = { copyReportToClipboard() }
                )
            }

            item {
                DiagnosticSectionCard(
                    title = "Konfigurasi Build & Firebase",
                    badgeText = effectiveReport.initSnapshot.buildType.uppercase(),
                    badgeBg = if (effectiveReport.initSnapshot.buildType == "release") RdPositiveContainer else RdWarningContainer,
                    badgeFg = if (effectiveReport.initSnapshot.buildType == "release") RdPositive else RdWarning
                ) {
                    val snap = effectiveReport.initSnapshot
                    DiagRow("Application ID", snap.applicationId)
                    DiagRow("Versi Aplikasi", "${snap.versionName} (${snap.buildType})")
                    DiagRow("Status Init App Check", snap.status.name)
                    DiagRow("Provider Aktif", snap.activeProvider)
                    DiagRow("recaptcha_site_key", snap.siteKeyStatus)
                    DiagRow("Firebase App", snap.firebaseAppName)
                    DiagRow("Project ID", snap.firebaseProjectId)
                    DiagRow("Firebase App ID", snap.firebaseApplicationId)
                    DiagRow("GCM Sender ID", snap.firebaseGcmSenderId)
                    DiagRow(
                        "Instance Bersama",
                        if (effectiveReport.sameDefaultAppForAiAndAppCheck) "Ya (App Check & AI sama)" else "Belum terverifikasi"
                    )
                    HorizontalDivider(color = RdOutlineVariant, modifier = Modifier.padding(vertical = 4.dp))
                    DiagRow("APK SHA-1", effectiveReport.fingerprints.sha1, monospace = true)
                    DiagRow("APK SHA-256", effectiveReport.fingerprints.sha256, monospace = true)
                    if (snap.status == AppCheckInitStatus.FAILED) {
                        HorizontalDivider(color = RdOutlineVariant, modifier = Modifier.padding(vertical = 4.dp))
                        DiagRow("Init Exception", snap.initExceptionClass ?: "-", monospace = true)
                        DiagRow("Init Error Code", snap.initErrorCode ?: "-", monospace = true)
                        DiagRow("Init Message", snap.initSanitizedMessage ?: "-")
                    }
                }
            }

            item {
                StepDiagnosticCard(
                    stepTitle = "1. Akuisisi Token App Check",
                    result = effectiveReport.tokenResult
                )
            }

            item {
                StepDiagnosticCard(
                    stepTitle = "2. Permintaan Firebase AI Logic (${effectiveReport.modelTested})",
                    result = effectiveReport.aiResult
                )
            }

            effectiveReport.initSnapshot.lastRuntimeFailure?.let { last ->
                item {
                    val fmt = remember { SimpleDateFormat("dd MMM HH:mm:ss", Locale.getDefault()) }
                    DiagnosticSectionCard(
                        title = "Error AI Terakhir di Aplikasi",
                        badgeText = last.stage,
                        badgeBg = RdNegativeContainer,
                        badgeFg = RdNegative
                    ) {
                        DiagRow("Waktu", fmt.format(Date(last.timestampMillis)))
                        DiagRow("Exception", last.exceptionClass, monospace = true)
                        DiagRow("Kode Error", last.errorCode, monospace = true)
                        DiagRow("Pesan Tersanitasi", last.sanitizedMessage)
                    }
                }
            }

            item {
                DiagnosticSectionCard(
                    title = "Analisis & Saran Tindakan",
                    badgeText = "OTOMATIS",
                    badgeBg = RdLime,
                    badgeFg = ForestInk
                ) {
                    Text(
                        text = effectiveReport.rootCauseHint,
                        style = MaterialTheme.typography.bodyMedium,
                        color = ForestInk
                    )
                }
            }

            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = RdSurfaceSubtle,
                    border = BorderStroke(1.dp, RdOutlineVariant)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Security,
                            contentDescription = null,
                            tint = RdGreen,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Laporan ini otomatis menyamarkan API key, token App Check, token reCAPTCHA, dan secret debug. Aman dibagikan untuk troubleshooting.",
                            style = MaterialTheme.typography.bodySmall,
                            color = RdMutedInk
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DiagnosticSummaryCard(
    report: AiDiagnosticReport,
    isTesting: Boolean,
    onTestConnection: () -> Unit,
    onForceRefreshToken: () -> Unit,
    onCopyReport: () -> Unit
) {
    val allOk = report.tokenResult.status == DiagnosticStepStatus.SUCCESS &&
        report.aiResult.status == DiagnosticStepStatus.SUCCESS
    val anyFailed = report.initSnapshot.status == AppCheckInitStatus.FAILED ||
        report.tokenResult.status == DiagnosticStepStatus.FAILED ||
        report.tokenResult.status == DiagnosticStepStatus.TIMEOUT ||
        report.aiResult.status == DiagnosticStepStatus.FAILED ||
        report.aiResult.status == DiagnosticStepStatus.TIMEOUT

    val statusColor = when {
        isTesting -> RdGreen
        allOk -> RdPositive
        anyFailed -> RdNegative
        else -> RdWarning
    }
    val statusBg = when {
        isTesting -> RdSurfaceSubtle
        allOk -> RdPositiveContainer
        anyFailed -> RdNegativeContainer
        else -> RdWarningContainer
    }
    val statusLabel = when {
        isTesting -> "MENGUJI…"
        allOk -> "TERHUBUNG"
        anyFailed -> "TERKENDALA"
        else -> "BELUM DIUJI"
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = RdSurfaceWhite,
        border = BorderStroke(1.dp, RdOutlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = when {
                            allOk -> Icons.Filled.CheckCircle
                            anyFailed -> Icons.Filled.ErrorOutline
                            else -> Icons.Filled.NetworkCheck
                        },
                        contentDescription = null,
                        tint = statusColor,
                        modifier = Modifier.size(26.dp)
                    )
                    Column {
                        Text(
                            text = "Status Koneksi AI",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = ForestInk
                        )
                        Text(
                            text = "App Check & Firebase AI Logic",
                            style = MaterialTheme.typography.bodySmall,
                            color = RdMutedInk
                        )
                    }
                }
                RdStatusPill(text = statusLabel, containerColor = statusBg, contentColor = statusColor)
            }

            Button(
                onClick = onTestConnection,
                enabled = !isTesting,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ai_diag_test_button"),
                colors = ButtonDefaults.buttonColors(containerColor = RdGreen, contentColor = Color.White),
                shape = RoundedCornerShape(14.dp)
            ) {
                if (isTesting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = Color.White
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Menguji Koneksi…")
                } else {
                    Icon(Icons.Filled.NetworkCheck, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Uji Koneksi AI")
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onForceRefreshToken,
                    enabled = !isTesting,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("ai_diag_force_refresh_button"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Token Baru")
                }
                OutlinedButton(
                    onClick = onCopyReport,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("ai_diag_copy_button"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Salin Laporan")
                }
            }
        }
    }
}

@Composable
private fun StepDiagnosticCard(
    stepTitle: String,
    result: DiagnosticStepResult
) {
    val (bg, fg) = when (result.status) {
        DiagnosticStepStatus.SUCCESS -> RdPositiveContainer to RdPositive
        DiagnosticStepStatus.FAILED, DiagnosticStepStatus.TIMEOUT -> RdNegativeContainer to RdNegative
        DiagnosticStepStatus.RUNNING -> RdLime to ForestInk
        DiagnosticStepStatus.SKIPPED, DiagnosticStepStatus.NOT_RUN -> RdSurfaceSubtle to RdMutedInk
    }
    DiagnosticSectionCard(
        title = stepTitle,
        badgeText = result.status.label.uppercase(),
        badgeBg = bg,
        badgeFg = fg
    ) {
        result.latencyMs?.let { DiagRow("Latensi", "$it ms") }
        DiagRow("Detail", result.detail)
        result.exceptionClass?.let { DiagRow("Exception Class", it, monospace = true) }
        result.errorCode?.let { DiagRow("Kode Error", it, monospace = true) }
        result.sanitizedMessage?.let { DiagRow("Pesan Tersanitasi", it) }
    }
}

@Composable
private fun DiagnosticSectionCard(
    title: String,
    badgeText: String,
    badgeBg: Color,
    badgeFg: Color,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = RdSurfaceWhite,
        border = BorderStroke(1.dp, RdOutlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = ForestInk,
                    modifier = Modifier.weight(1f).padding(end = 8.dp)
                )
                RdStatusPill(text = badgeText, containerColor = badgeBg, contentColor = badgeFg)
            }
            HorizontalDivider(color = RdOutlineVariant)
            content()
        }
    }
}

@Composable
private fun DiagRow(
    label: String,
    value: String,
    monospace: Boolean = false
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = RdMutedInk
        )
        SelectionContainer {
            Text(
                text = value,
                style = if (monospace) {
                    MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace)
                } else {
                    MaterialTheme.typography.bodySmall
                },
                color = ForestInk
            )
        }
    }
}
