package com.example.core.security

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Resources
import android.os.Build
import android.util.Log
import com.example.BuildConfig
import com.example.R
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.recaptcha.RecaptchaAppCheckProviderFactory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.security.MessageDigest

private const val TAG = "AppCheckInit"

// App Check contract keys required by the Firebase SDK and runtime harness.
private const val DEBUG_TOKEN_EXTRA = "FIREBASE_APPCHECK_DEBUG_TOKEN"
private const val DEBUG_STORE_PREFIX = "com.google.firebase.appcheck.debug.store."
private const val DEBUG_SECRET_KEY = "com.google.firebase.appcheck.debug.DEBUG_SECRET"

enum class AppCheckInitStatus {
    NOT_INITIALIZED,
    SUCCESS,
    FAILED
}

data class RecordedAiFailure(
    val stage: String,
    val exceptionClass: String,
    val errorCode: String,
    val sanitizedMessage: String,
    val timestampMillis: Long
)

data class AppCheckInitSnapshot(
    val status: AppCheckInitStatus = AppCheckInitStatus.NOT_INITIALIZED,
    val buildType: String = BuildConfig.BUILD_TYPE,
    val applicationId: String = BuildConfig.APPLICATION_ID,
    val versionName: String = BuildConfig.VERSION_NAME,
    val activeProvider: String = "Belum terpasang",
    val siteKeyStatus: String = "Belum diperiksa",
    val firebaseAppName: String = "-",
    val firebaseProjectId: String = "-",
    val firebaseApplicationId: String = "-",
    val firebaseGcmSenderId: String = "-",
    val sharedFirebaseInstance: Boolean = false,
    val initExceptionClass: String? = null,
    val initErrorCode: String? = null,
    val initSanitizedMessage: String? = null,
    val initializedAtMillis: Long = 0L,
    val lastRuntimeFailure: RecordedAiFailure? = null
)

/**
 * In-memory, sanitized diagnostic state for Firebase App Check and Firebase AI Logic.
 * Never stores API keys, App Check tokens, reCAPTCHA tokens, or debug secrets.
 */
object AppCheckDiagnosticsStore {
    private val _state = MutableStateFlow(AppCheckInitSnapshot())
    val state: StateFlow<AppCheckInitSnapshot> = _state.asStateFlow()

    fun recordInit(snapshot: AppCheckInitSnapshot) {
        _state.value = snapshot
    }

    fun recordRuntimeFailure(stage: String, throwable: Throwable) {
        val failure = RecordedAiFailure(
            stage = stage,
            exceptionClass = throwable.javaClass.name,
            errorCode = RdAiDiagnosticSanitizer.extractErrorCode(throwable),
            sanitizedMessage = RdAiDiagnosticSanitizer.sanitize(describeThrowable(throwable)),
            timestampMillis = System.currentTimeMillis()
        )
        _state.update { it.copy(lastRuntimeFailure = failure) }
    }

    fun clearRuntimeFailure() {
        _state.update { it.copy(lastRuntimeFailure = null) }
    }

    fun describeThrowable(t: Throwable): String {
        val primary = t.message?.trim().orEmpty()
        val cause = t.cause
        val causeMsg = cause?.message?.trim().orEmpty()
        return buildString {
            if (primary.isNotEmpty()) append(primary) else append(t.javaClass.simpleName)
            if (cause != null && causeMsg.isNotEmpty() && !primary.contains(causeMsg)) {
                append(" | cause: ${cause.javaClass.simpleName}: $causeMsg")
            }
        }
    }
}

/**
 * Redacts credentials, tokens, and API keys before surfacing diagnostics to UI or clipboard.
 */
object RdAiDiagnosticSanitizer {
    private val API_KEY_REGEX = Regex("AIza[0-9A-Za-z_\\-]{20,}")
    private val JWT_REGEX = Regex("eyJ[0-9A-Za-z_\\-]+\\.[0-9A-Za-z_\\-]+\\.[0-9A-Za-z_\\-]+")
    private val BEARER_REGEX = Regex("(?i)bearer\\s+[0-9A-Za-z_\\-\\.=]+")
    private val LONG_OPAQUE_TOKEN_REGEX = Regex("[0-9A-Za-z_\\-]{60,}")
    private val HTTP_CODE_REGEX = Regex("\\b(400|401|403|404|408|413|429|500|502|503|504)\\b")

    private val KNOWN_STATUS_CODES = listOf(
        "PERMISSION_DENIED",
        "UNAUTHENTICATED",
        "INVALID_ARGUMENT",
        "FAILED_PRECONDITION",
        "RESOURCE_EXHAUSTED",
        "DEADLINE_EXCEEDED",
        "UNAVAILABLE",
        "INVALID_SITEKEY",
        "INVALID_KEYTYPE",
        "INVALID_PACKAGE_NAME",
        "INVALID_ACTION",
        "INVALID_REQUEST",
        "NETWORK_ERROR",
        "INTERNAL_ERROR",
        "APP_CHECK_ERROR",
        "API_KEY_INVALID",
        "API_KEY_ANDROID_APP_BLOCKED",
        "API_KEY_SERVICE_BLOCKED"
    )

    fun maskSiteKey(siteKey: String): String {
        val trimmed = siteKey.trim()
        if (trimmed.isEmpty()) return "Kosong"
        if (trimmed.length <= 8) return "Terpasang (${trimmed.length} karakter)"
        return "${trimmed.take(4)}…${trimmed.takeLast(3)} (${trimmed.length} karakter)"
    }

    fun sanitize(raw: String?, maxLen: Int = 420): String {
        if (raw.isNullOrBlank()) return "(tidak ada detail pesan)"
        val redacted = raw
            .replace(API_KEY_REGEX, "[REDACTED_API_KEY]")
            .replace(JWT_REGEX, "[REDACTED_JWT]")
            .replace(BEARER_REGEX, "Bearer [REDACTED]")
            .replace(LONG_OPAQUE_TOKEN_REGEX, "[REDACTED_TOKEN]")
            .replace(Regex("\\s+"), " ")
            .trim()
        return if (redacted.length > maxLen) redacted.take(maxLen) + "…" else redacted
    }

    fun extractErrorCode(t: Throwable): String {
        // Attempt RecaptchaException.errorCode without hard-failing if class isn't present in unit tests.
        val recaptchaCode = runCatching {
            var cur: Throwable? = t
            while (cur != null) {
                if (cur.javaClass.name == "com.google.android.recaptcha.RecaptchaException") {
                    val method = cur.javaClass.methods.firstOrNull { it.name == "getErrorCode" && it.parameterCount == 0 }
                    val value = method?.invoke(cur)?.toString()
                    if (!value.isNullOrBlank()) return@runCatching value
                }
                cur = cur.cause
            }
            null
        }.getOrNull()
        if (!recaptchaCode.isNullOrBlank()) return recaptchaCode

        val combined = buildString {
            var cur: Throwable? = t
            var depth = 0
            while (cur != null && depth < 4) {
                append(cur.message.orEmpty()).append(' ')
                cur = cur.cause
                depth++
            }
        }
        val upper = combined.uppercase()
        KNOWN_STATUS_CODES.firstOrNull { upper.contains(it) }?.let { return it }
        HTTP_CODE_REGEX.find(combined)?.value?.let { return "HTTP $it" }
        return t.javaClass.simpleName
    }
}

data class SigningFingerprints(
    val sha1: String,
    val sha256: String
)

/** Reads the public signing certificate digests of the installed APK for Firebase Console verification. */
fun readInstalledApkFingerprints(context: Context): SigningFingerprints {
    return try {
        val pm = context.packageManager
        val sigBytes: ByteArray? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val info = pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNING_CERTIFICATES)
            val signingInfo = info.signingInfo
            val sig = if (signingInfo?.hasMultipleSigners() == true) {
                signingInfo.apkContentsSigners.firstOrNull()
            } else {
                signingInfo?.signingCertificateHistory?.firstOrNull()
            }
            sig?.toByteArray()
        } else {
            @Suppress("DEPRECATION")
            val info = pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNATURES)
            @Suppress("DEPRECATION")
            info.signatures?.firstOrNull()?.toByteArray()
        }
        if (sigBytes == null || sigBytes.isEmpty()) {
            SigningFingerprints("Tidak tersedia", "Tidak tersedia")
        } else {
            SigningFingerprints(
                sha1 = digestHex(sigBytes, "SHA-1"),
                sha256 = digestHex(sigBytes, "SHA-256")
            )
        }
    } catch (e: Exception) {
        val msg = "Gagal membaca (${e.javaClass.simpleName})"
        SigningFingerprints(msg, msg)
    }
}

private fun digestHex(bytes: ByteArray, algorithm: String): String {
    val digest = MessageDigest.getInstance(algorithm).digest(bytes)
    return digest.joinToString(":") { "%02X".format(it) }
}

/**
 * Configures Firebase App Check before any UI, ViewModel, or Firebase AI Logic call runs.
 * MUST be called from MainActivity.onCreate(savedInstanceState) with the launch intent.
 */
fun configureAppCheck(context: Context, intent: Intent?) {
    var appName = "-"
    var projectId = "-"
    var appId = "-"
    var gcmSenderId = "-"
    var providerName = "Belum terpasang"
    var siteKeyStatus = "Tidak digunakan (debug)"
    var sharedInstance = false

    try {
        val app = if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context) ?: FirebaseApp.getInstance()
        } else {
            FirebaseApp.getInstance()
        }
        appName = app.name
        projectId = app.options.projectId.orEmpty().ifBlank { "(kosong)" }
        appId = app.options.applicationId.ifBlank { "(kosong)" }
        gcmSenderId = app.options.gcmSenderId.orEmpty().ifBlank { "(kosong)" }

        if (BuildConfig.DEBUG) {
            val debugToken = intent?.getStringExtra(DEBUG_TOKEN_EXTRA)
            if (!debugToken.isNullOrEmpty()) {
                val persistenceKey = app.persistenceKey
                val prefs = context.getSharedPreferences(
                    "$DEBUG_STORE_PREFIX$persistenceKey",
                    Context.MODE_PRIVATE
                )
                // CRITICAL: synchronous commit() avoids race conditions with DebugAppCheckProviderFactory.
                prefs.edit()
                    .putString(DEBUG_SECRET_KEY, debugToken)
                    .commit()
                Log.d(TAG, "App Check debug secret configured successfully.")
            } else {
                Log.w(TAG, "No debug token found in Intent extra.")
            }

            FirebaseAppCheck.getInstance(app).installAppCheckProviderFactory(
                DebugAppCheckProviderFactory.getInstance()
            )
            providerName = "DebugAppCheckProviderFactory"
            Log.d(TAG, "DebugAppCheckProviderFactory installed.")
        } else {
            val siteKey = try {
                context.getString(R.string.recaptcha_site_key).trim()
            } catch (_: Resources.NotFoundException) {
                ""
            }
            if (siteKey.isNotBlank()) {
                siteKeyStatus = RdAiDiagnosticSanitizer.maskSiteKey(siteKey)
                FirebaseAppCheck.getInstance(app).installAppCheckProviderFactory(
                    RecaptchaAppCheckProviderFactory.getInstance(siteKey)
                )
                providerName = "RecaptchaAppCheckProviderFactory"
                Log.d(TAG, "RecaptchaAppCheckProviderFactory installed.")
            } else {
                siteKeyStatus = "Kosong / resource tidak ditemukan"
                Log.e(TAG, "recaptcha_site_key resource is missing or blank.")
                AppCheckDiagnosticsStore.recordInit(
                    AppCheckInitSnapshot(
                        status = AppCheckInitStatus.FAILED,
                        activeProvider = "Tidak terpasang",
                        siteKeyStatus = siteKeyStatus,
                        firebaseAppName = appName,
                        firebaseProjectId = projectId,
                        firebaseApplicationId = appId,
                        firebaseGcmSenderId = gcmSenderId,
                        sharedFirebaseInstance = false,
                        initExceptionClass = "Resources.NotFoundException",
                        initErrorCode = "MISSING_SITE_KEY",
                        initSanitizedMessage = "Resource string recaptcha_site_key kosong atau tidak ditemukan di build release.",
                        initializedAtMillis = System.currentTimeMillis()
                    )
                )
                return
            }
        }

        // Confirm FirebaseAppCheck and default FirebaseApp point to the same instance without eagerly initializing Firebase.ai on startup.
        sharedInstance = runCatching {
            val defaultApp = FirebaseApp.getInstance()
            defaultApp.name == app.name && defaultApp.options.applicationId == app.options.applicationId
        }.getOrDefault(false)

        AppCheckDiagnosticsStore.recordInit(
            AppCheckInitSnapshot(
                status = AppCheckInitStatus.SUCCESS,
                activeProvider = providerName,
                siteKeyStatus = siteKeyStatus,
                firebaseAppName = appName,
                firebaseProjectId = projectId,
                firebaseApplicationId = appId,
                firebaseGcmSenderId = gcmSenderId,
                sharedFirebaseInstance = sharedInstance,
                initializedAtMillis = System.currentTimeMillis()
            )
        )
    } catch (e: Exception) {
        Log.e(TAG, "Failed to initialize Firebase App Check", e)
        AppCheckDiagnosticsStore.recordInit(
            AppCheckInitSnapshot(
                status = AppCheckInitStatus.FAILED,
                activeProvider = providerName,
                siteKeyStatus = siteKeyStatus,
                firebaseAppName = appName,
                firebaseProjectId = projectId,
                firebaseApplicationId = appId,
                firebaseGcmSenderId = gcmSenderId,
                sharedFirebaseInstance = sharedInstance,
                initExceptionClass = e.javaClass.name,
                initErrorCode = RdAiDiagnosticSanitizer.extractErrorCode(e),
                initSanitizedMessage = RdAiDiagnosticSanitizer.sanitize(AppCheckDiagnosticsStore.describeThrowable(e)),
                initializedAtMillis = System.currentTimeMillis()
            )
        )
    }
}
