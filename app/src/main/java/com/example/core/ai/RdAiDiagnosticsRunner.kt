package com.example.core.ai

import android.content.Context
import android.util.Log
import com.example.core.security.AppCheckDiagnosticsStore
import com.example.core.security.AppCheckInitSnapshot
import com.example.core.security.AppCheckInitStatus
import com.example.core.security.RdAiDiagnosticSanitizer
import com.example.core.security.SigningFingerprints
import com.example.core.security.readInstalledApkFingerprints
import com.google.android.gms.tasks.Task
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import com.google.firebase.appcheck.FirebaseAppCheck
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeout
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

private const val TAG = "RdAiDiagnostics"
private const val DIAGNOSTIC_MODEL = "gemini-3.5-flash-lite"
private const val TOKEN_PREFLIGHT_TIMEOUT_MS = 20_000L
private const val AI_PING_TIMEOUT_MS = 25_000L

enum class DiagnosticStepStatus(val label: String) {
    NOT_RUN("Belum diuji"),
    RUNNING("Menguji…"),
    SUCCESS("Berhasil"),
    FAILED("Gagal"),
    TIMEOUT("Timeout"),
    SKIPPED("Dilewati")
}

data class DiagnosticStepResult(
    val status: DiagnosticStepStatus = DiagnosticStepStatus.NOT_RUN,
    val latencyMs: Long? = null,
    val detail: String = "-",
    val exceptionClass: String? = null,
    val errorCode: String? = null,
    val sanitizedMessage: String? = null
)

data class AiDiagnosticReport(
    val checkedAtMillis: Long = System.currentTimeMillis(),
    val initSnapshot: AppCheckInitSnapshot = AppCheckInitSnapshot(),
    val fingerprints: SigningFingerprints = SigningFingerprints("-", "-"),
    val sameDefaultAppForAiAndAppCheck: Boolean = false,
    val tokenResult: DiagnosticStepResult = DiagnosticStepResult(),
    val aiResult: DiagnosticStepResult = DiagnosticStepResult(),
    val rootCauseHint: String = "Tekan \"Uji Koneksi AI\" untuk memeriksa akuisisi token App Check dan koneksi Firebase AI Logic.",
    val modelTested: String = DIAGNOSTIC_MODEL
) {
    fun toSanitizedPlainText(): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd HH:mm:ss z", Locale.getDefault())
        return buildString {
            appendLine("=== RD Finance — Diagnostik Koneksi AI ===")
            appendLine("Waktu Uji: ${fmt.format(Date(checkedAtMillis))}")
            appendLine("Aplikasi: ${initSnapshot.applicationId} v${initSnapshot.versionName} (${initSnapshot.buildType})")
            appendLine("Init App Check: ${initSnapshot.status.name}")
            appendLine("Provider Aktif: ${initSnapshot.activeProvider}")
            appendLine("recaptcha_site_key: ${initSnapshot.siteKeyStatus}")
            appendLine("Firebase App: ${initSnapshot.firebaseAppName} | Project: ${initSnapshot.firebaseProjectId}")
            appendLine("Firebase App ID: ${initSnapshot.firebaseApplicationId}")
            appendLine("GCM Sender ID: ${initSnapshot.firebaseGcmSenderId}")
            appendLine("Instance Bersama (App Check & AI): ${if (sameDefaultAppForAiAndAppCheck) "Ya" else "Tidak / Gagal verifikasi"}")
            appendLine("APK SHA-1: ${fingerprints.sha1}")
            appendLine("APK SHA-256: ${fingerprints.sha256}")
            if (initSnapshot.status == AppCheckInitStatus.FAILED) {
                appendLine("Init Exception: ${initSnapshot.initExceptionClass ?: "-"}")
                appendLine("Init Error Code: ${initSnapshot.initErrorCode ?: "-"}")
                appendLine("Init Message: ${initSnapshot.initSanitizedMessage ?: "-"}")
            }
            appendLine()
            appendLine("[1] Akuisisi Token App Check")
            appendLine("Status: ${tokenResult.status.label}${tokenResult.latencyMs?.let { " (${it} ms)" } ?: ""}")
            appendLine("Detail: ${tokenResult.detail}")
            if (tokenResult.exceptionClass != null) appendLine("Exception: ${tokenResult.exceptionClass}")
            if (tokenResult.errorCode != null) appendLine("Kode Error: ${tokenResult.errorCode}")
            if (tokenResult.sanitizedMessage != null) appendLine("Pesan: ${tokenResult.sanitizedMessage}")
            appendLine()
            appendLine("[2] Permintaan Firebase AI Logic ($modelTested)")
            appendLine("Status: ${aiResult.status.label}${aiResult.latencyMs?.let { " (${it} ms)" } ?: ""}")
            appendLine("Detail: ${aiResult.detail}")
            if (aiResult.exceptionClass != null) appendLine("Exception: ${aiResult.exceptionClass}")
            if (aiResult.errorCode != null) appendLine("Kode Error: ${aiResult.errorCode}")
            if (aiResult.sanitizedMessage != null) appendLine("Pesan: ${aiResult.sanitizedMessage}")
            initSnapshot.lastRuntimeFailure?.let { last ->
                appendLine()
                appendLine("[Terakhir Gagal di Fitur AI]")
                appendLine("Tahap: ${last.stage} (${fmt.format(Date(last.timestampMillis))})")
                appendLine("Exception: ${last.exceptionClass}")
                appendLine("Kode Error: ${last.errorCode}")
                appendLine("Pesan: ${last.sanitizedMessage}")
            }
            appendLine()
            appendLine("Analisis: $rootCauseHint")
        }.trim()
    }
}

/** Suspends on a Google Play Services Task without requiring extra coroutine artifacts. */
internal suspend fun <T> Task<T>.awaitGmsTask(): T = suspendCancellableCoroutine { cont ->
    addOnCompleteListener { task ->
        if (task.isCanceled) {
            cont.cancel()
        } else {
            val ex = task.exception
            if (ex != null) {
                cont.resumeWithException(ex)
            } else {
                cont.resume(task.result)
            }
        }
    }
}

/**
 * Preflights App Check token acquisition with a 20s timeout (longer than Firebase AI Logic's
 * internal 10s AppCheckHeaderProvider timeout) so cold-start reCAPTCHA has time to complete
 * and real attestation exceptions are surfaced instead of swallowed into a generic HTTP 403.
 */
internal suspend fun ensureAppCheckTokenPreflight(forceRefresh: Boolean = false) {
    try {
        val defaultApp = FirebaseApp.getInstance()
        val task = FirebaseAppCheck.getInstance(defaultApp).getAppCheckToken(forceRefresh)
        withTimeout(TOKEN_PREFLIGHT_TIMEOUT_MS) {
            task.awaitGmsTask()
        }
    } catch (t: TimeoutCancellationException) {
        AppCheckDiagnosticsStore.recordRuntimeFailure("APP_CHECK_TOKEN_PREFLIGHT", t)
        Log.e(TAG, "App Check token acquisition timed out after ${TOKEN_PREFLIGHT_TIMEOUT_MS}ms", t)
        throw t
    } catch (c: CancellationException) {
        throw c
    } catch (t: Throwable) {
        AppCheckDiagnosticsStore.recordRuntimeFailure("APP_CHECK_TOKEN_PREFLIGHT", t)
        Log.e(TAG, "App Check token acquisition failed: ${t.javaClass.name}", t)
        throw t
    }
}

object RdAiDiagnosticsRunner {

    suspend fun runFullCheck(
        context: Context,
        forceRefreshToken: Boolean = false
    ): AiDiagnosticReport {
        val initSnap = AppCheckDiagnosticsStore.state.value
        val fingerprints = readInstalledApkFingerprints(context)

        val sharedAppOk = runCatching {
            val defaultApp = FirebaseApp.getInstance()
            val aiInstance = Firebase.ai(app = defaultApp, backend = GenerativeBackend.googleAI())
            val appCheck = FirebaseAppCheck.getInstance(defaultApp)
            defaultApp.name == initSnap.firebaseAppName && aiInstance.toString().isNotEmpty() && appCheck.toString().isNotEmpty()
        }.getOrDefault(false)

        if (initSnap.status != AppCheckInitStatus.SUCCESS) {
            val hint = buildRootCauseHint(
                initSnapshot = initSnap,
                tokenResult = DiagnosticStepResult(DiagnosticStepStatus.SKIPPED),
                aiResult = DiagnosticStepResult(DiagnosticStepStatus.SKIPPED)
            )
            return AiDiagnosticReport(
                initSnapshot = initSnap,
                fingerprints = fingerprints,
                sameDefaultAppForAiAndAppCheck = sharedAppOk,
                tokenResult = DiagnosticStepResult(
                    status = DiagnosticStepStatus.SKIPPED,
                    detail = "Dilewati karena inisialisasi App Check belum berhasil."
                ),
                aiResult = DiagnosticStepResult(
                    status = DiagnosticStepStatus.SKIPPED,
                    detail = "Dilewati karena inisialisasi App Check belum berhasil."
                ),
                rootCauseHint = hint
            )
        }

        // Step 1: Acquire App Check token directly to capture exact reCAPTCHA / App Check exceptions.
        val tokenStart = System.currentTimeMillis()
        val tokenResult = try {
            val defaultApp = FirebaseApp.getInstance()
            val tokenResponse = withTimeout(TOKEN_PREFLIGHT_TIMEOUT_MS) {
                FirebaseAppCheck.getInstance(defaultApp)
                    .getAppCheckToken(forceRefreshToken)
                    .awaitGmsTask()
            }
            val elapsed = System.currentTimeMillis() - tokenStart
            val expFmt = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
                .format(Date(tokenResponse.expireTimeMillis))
            val tokenPresent = tokenResponse.token.isNotBlank()
            if (tokenPresent) {
                DiagnosticStepResult(
                    status = DiagnosticStepStatus.SUCCESS,
                    latencyMs = elapsed,
                    detail = "Token valid diperoleh (kedaluwarsa $expFmt; isi token disembunyikan)."
                )
            } else {
                DiagnosticStepResult(
                    status = DiagnosticStepStatus.FAILED,
                    latencyMs = elapsed,
                    detail = "SDK mengembalikan token kosong.",
                    exceptionClass = "IllegalStateException",
                    errorCode = "EMPTY_APP_CHECK_TOKEN",
                    sanitizedMessage = "Firebase App Check tidak mengembalikan token yang valid."
                )
            }
        } catch (t: TimeoutCancellationException) {
            val elapsed = System.currentTimeMillis() - tokenStart
            AppCheckDiagnosticsStore.recordRuntimeFailure("DIAGNOSTIC_APP_CHECK_TOKEN", t)
            DiagnosticStepResult(
                status = DiagnosticStepStatus.TIMEOUT,
                latencyMs = elapsed,
                detail = "Akuisisi token melewati batas ${TOKEN_PREFLIGHT_TIMEOUT_MS / 1000} detik.",
                exceptionClass = t.javaClass.name,
                errorCode = "TIMEOUT",
                sanitizedMessage = "Koneksi atau inisialisasi reCAPTCHA Mobile SDK terlalu lama (>20 detik)."
            )
        } catch (c: CancellationException) {
            throw c
        } catch (t: Throwable) {
            val elapsed = System.currentTimeMillis() - tokenStart
            AppCheckDiagnosticsStore.recordRuntimeFailure("DIAGNOSTIC_APP_CHECK_TOKEN", t)
            DiagnosticStepResult(
                status = DiagnosticStepStatus.FAILED,
                latencyMs = elapsed,
                detail = "Gagal memperoleh token App Check.",
                exceptionClass = t.javaClass.name,
                errorCode = RdAiDiagnosticSanitizer.extractErrorCode(t),
                sanitizedMessage = RdAiDiagnosticSanitizer.sanitize(AppCheckDiagnosticsStore.describeThrowable(t))
            )
        }

        // Step 2: Only hit Firebase AI Logic when App Check token succeeded so real backend errors stay isolated.
        val aiResult = if (tokenResult.status != DiagnosticStepStatus.SUCCESS) {
            DiagnosticStepResult(
                status = DiagnosticStepStatus.SKIPPED,
                detail = "Dilewati karena token App Check gagal diperoleh."
            )
        } else {
            val aiStart = System.currentTimeMillis()
            try {
                val model = Firebase.ai(
                    app = FirebaseApp.getInstance(),
                    backend = GenerativeBackend.googleAI()
                ).generativeModel(
                    modelName = DIAGNOSTIC_MODEL,
                    generationConfig = generationConfig {
                        temperature = 0.0f
                        maxOutputTokens = 64
                        thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.MINIMAL }
                    }
                )
                val responseText = withTimeout(AI_PING_TIMEOUT_MS) {
                    model.generateContent("Balas singkat dengan satu kata: OK").text.orEmpty().trim()
                }
                val elapsed = System.currentTimeMillis() - aiStart
                if (responseText.isNotBlank()) {
                    AppCheckDiagnosticsStore.clearRuntimeFailure()
                    DiagnosticStepResult(
                        status = DiagnosticStepStatus.SUCCESS,
                        latencyMs = elapsed,
                        detail = "Respons diterima dari $DIAGNOSTIC_MODEL (${responseText.take(24)})."
                    )
                } else {
                    DiagnosticStepResult(
                        status = DiagnosticStepStatus.FAILED,
                        latencyMs = elapsed,
                        detail = "Respons kosong dari $DIAGNOSTIC_MODEL.",
                        exceptionClass = "IllegalStateException",
                        errorCode = "EMPTY_AI_RESPONSE",
                        sanitizedMessage = "Firebase AI Logic merespons tanpa teks."
                    )
                }
            } catch (t: TimeoutCancellationException) {
                val elapsed = System.currentTimeMillis() - aiStart
                AppCheckDiagnosticsStore.recordRuntimeFailure("DIAGNOSTIC_AI_LOGIC", t)
                DiagnosticStepResult(
                    status = DiagnosticStepStatus.TIMEOUT,
                    latencyMs = elapsed,
                    detail = "Permintaan AI melewati batas ${AI_PING_TIMEOUT_MS / 1000} detik.",
                    exceptionClass = t.javaClass.name,
                    errorCode = "TIMEOUT",
                    sanitizedMessage = "Firebase AI Logic tidak merespons tepat waktu."
                )
            } catch (c: CancellationException) {
                throw c
            } catch (t: Throwable) {
                val elapsed = System.currentTimeMillis() - aiStart
                AppCheckDiagnosticsStore.recordRuntimeFailure("DIAGNOSTIC_AI_LOGIC", t)
                DiagnosticStepResult(
                    status = DiagnosticStepStatus.FAILED,
                    latencyMs = elapsed,
                    detail = "Permintaan Firebase AI Logic ditolak atau gagal.",
                    exceptionClass = t.javaClass.name,
                    errorCode = RdAiDiagnosticSanitizer.extractErrorCode(t),
                    sanitizedMessage = RdAiDiagnosticSanitizer.sanitize(AppCheckDiagnosticsStore.describeThrowable(t))
                )
            }
        }

        val hint = buildRootCauseHint(initSnap, tokenResult, aiResult)
        return AiDiagnosticReport(
            checkedAtMillis = System.currentTimeMillis(),
            initSnapshot = AppCheckDiagnosticsStore.state.value,
            fingerprints = fingerprints,
            sameDefaultAppForAiAndAppCheck = sharedAppOk,
            tokenResult = tokenResult,
            aiResult = aiResult,
            rootCauseHint = hint
        )
    }

    internal fun buildRootCauseHint(
        initSnapshot: AppCheckInitSnapshot,
        tokenResult: DiagnosticStepResult,
        aiResult: DiagnosticStepResult
    ): String {
        if (initSnapshot.status == AppCheckInitStatus.FAILED) {
            return "Inisialisasi App Check gagal (${initSnapshot.initErrorCode ?: "unknown"}). Periksa resource recaptcha_site_key dan pastikan google-services.json sesuai."
        }
        if (tokenResult.status == DiagnosticStepStatus.SUCCESS && aiResult.status == DiagnosticStepStatus.SUCCESS) {
            return "Token App Check dan Firebase AI Logic keduanya berhasil pada perangkat ini."
        }
        val combined = listOfNotNull(
            tokenResult.errorCode,
            tokenResult.sanitizedMessage,
            aiResult.errorCode,
            aiResult.sanitizedMessage
        ).joinToString(" ").uppercase()

        return when {
            combined.contains("INVALID_SITEKEY") ->
                "Site key reCAPTCHA Enterprise tidak valid atau tidak ditemukan di project GCP yang sama dengan Firebase."
            combined.contains("INVALID_KEYTYPE") ->
                "Tipe kunci reCAPTCHA salah. Pastikan kunci dibuat untuk platform Android (berbasis skor), bukan Web/v2/Challenge."
            combined.contains("INVALID_PACKAGE_NAME") ->
                "Nama paket com.aistudio.rdfinance.krmdvp tidak cocok dengan daftar paket yang diizinkan pada kunci reCAPTCHA Enterprise."
            combined.contains("API_KEY_ANDROID_APP_BLOCKED") ->
                "Kunci API Android memblokir package/SHA-1 APK ini. Bandingkan APK SHA-1/SHA-256 di layar ini dengan Google Cloud Console."
            combined.contains("API_KEY_SERVICE_BLOCKED") || combined.contains("HAS NOT BEEN USED") || combined.contains("API_KEY_INVALID") ->
                "Kunci API Firebase belum mengizinkan Firebase App Check API, reCAPTCHA Enterprise API, atau Firebase AI Logic API."
            combined.contains("TOO MANY ATTEMPTS") || combined.contains("BACKOFF") || combined.contains("QUOTA") || combined.contains("429") ->
                "Permintaan sedang dibatasi (backoff/kuota). Tunggu beberapa saat lalu uji kembali tanpa menutup paksa berulang kali."
            combined.contains("NETWORK_ERROR") || combined.contains("UNABLE TO RESOLVE HOST") ->
                "Jaringan perangkat tidak dapat menjangkau server reCAPTCHA/Firebase. Periksa koneksi internet, DNS, VPN, atau ad-blocker."
            tokenResult.status == DiagnosticStepStatus.TIMEOUT ->
                "Inisialisasi reCAPTCHA Mobile SDK melewati 20 detik. Periksa koneksi internet dan pastikan Google WebView di perangkat diperbarui."
            tokenResult.status == DiagnosticStepStatus.FAILED && (combined.contains("403") || combined.contains("PERMISSION_DENIED") || combined.contains("ATTESTATION")) ->
                "Token reCAPTCHA ditolak saat ditukar di Firebase App Check (HTTP 403). Periksa kecocokan project GCP kunci reCAPTCHA, SHA-256 APK terpasang, dan konfigurasi App Check untuk non-Play Store."
            tokenResult.status == DiagnosticStepStatus.SUCCESS && (combined.contains("403") || combined.contains("PERMISSION_DENIED") || combined.contains("UNAUTHENTICATED")) ->
                "Token App Check berhasil diperoleh, tetapi Firebase AI Logic menolak permintaan. Periksa status API Firebase AI Logic dan izin kunci API."
            tokenResult.status == DiagnosticStepStatus.FAILED ->
                "Gagal memperoleh token App Check (${tokenResult.errorCode ?: "error"}). Salin laporan di atas untuk pemeriksaan lanjutan."
            aiResult.status == DiagnosticStepStatus.FAILED ->
                "Token App Check berhasil, namun permintaan AI gagal (${aiResult.errorCode ?: "error"}). Salin laporan untuk pemeriksaan lanjutan."
            else ->
                "Tekan \"Uji Koneksi AI\" untuk menjalankan pemeriksaan langsung pada perangkat ini."
        }
    }
}
