package com.example

import com.example.core.ai.DiagnosticStepResult
import com.example.core.ai.DiagnosticStepStatus
import com.example.core.ai.RdAiDiagnosticsRunner
import com.example.core.ai.RdAiErrorFormatter
import com.example.core.security.AppCheckInitSnapshot
import com.example.core.security.AppCheckInitStatus
import com.example.core.security.RdAiDiagnosticSanitizer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RdAiDiagnosticsTest {

    @Test
    fun sanitizerRedactsApiKeysJwtAndBearerTokens() {
        val raw = "Failed key=AIzaSyDummyKeyValue1234567890abcdefg " +
            "Authorization: Bearer abcdef123456.xyz " +
            "token=eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJzdWIiOiIxMjM0NTY3ODkwIn0.dozjgNryP4J3jVmNHl0w5N_XgL0n3I9PlFUP0THsR8U"
        val clean = RdAiDiagnosticSanitizer.sanitize(raw)
        assertFalse(clean.contains("AIzaSyDummyKeyValue"))
        assertFalse(clean.contains("eyJhbGci"))
        assertFalse(clean.contains("abcdef123456"))
        assertTrue(clean.contains("[REDACTED_API_KEY]"))
        assertTrue(clean.contains("[REDACTED_JWT]"))
        assertTrue(clean.contains("Bearer [REDACTED]"))
    }

    @Test
    fun sanitizerMasksSiteKeyCleanly() {
        val masked = RdAiDiagnosticSanitizer.maskSiteKey("6LdEKIEuAAAAACZ_Zo7wsmeFb4bHKILOAzeUyk9h")
        assertEquals("6LdE…k9h (40 karakter)", masked)
        assertEquals("Kosong", RdAiDiagnosticSanitizer.maskSiteKey("   "))
    }

    @Test
    fun extractErrorCodeDetectsHttpAndRecaptchaStatuses() {
        assertEquals(
            "INVALID_SITEKEY",
            RdAiDiagnosticSanitizer.extractErrorCode(IllegalStateException("Recaptcha failed: INVALID_SITEKEY"))
        )
        assertEquals(
            "INVALID_PACKAGE_NAME",
            RdAiDiagnosticSanitizer.extractErrorCode(IllegalStateException("INVALID_PACKAGE_NAME mismatch"))
        )
        assertEquals(
            "PERMISSION_DENIED",
            RdAiDiagnosticSanitizer.extractErrorCode(IllegalStateException("HTTP 403 PERMISSION_DENIED"))
        )
        assertEquals(
            "HTTP 403",
            RdAiDiagnosticSanitizer.extractErrorCode(IllegalStateException("Server returned status 403"))
        )
        assertEquals(
            "API_KEY_ANDROID_APP_BLOCKED",
            RdAiDiagnosticSanitizer.extractErrorCode(IllegalStateException("Error: API_KEY_ANDROID_APP_BLOCKED"))
        )
    }

    @Test
    fun rootCauseHintDistinguishesSiteKeyVsAiLogicFailures() {
        val okInit = AppCheckInitSnapshot(status = AppCheckInitStatus.SUCCESS)
        val siteKeyHint = RdAiDiagnosticsRunner.buildRootCauseHint(
            initSnapshot = okInit,
            tokenResult = DiagnosticStepResult(
                status = DiagnosticStepStatus.FAILED,
                errorCode = "INVALID_SITEKEY",
                sanitizedMessage = "Invalid site key"
            ),
            aiResult = DiagnosticStepResult(DiagnosticStepStatus.SKIPPED)
        )
        assertTrue(siteKeyHint.contains("Site key", ignoreCase = true))

        val aiDeniedHint = RdAiDiagnosticsRunner.buildRootCauseHint(
            initSnapshot = okInit,
            tokenResult = DiagnosticStepResult(status = DiagnosticStepStatus.SUCCESS),
            aiResult = DiagnosticStepResult(
                status = DiagnosticStepStatus.FAILED,
                errorCode = "PERMISSION_DENIED",
                sanitizedMessage = "Firebase AI Logic API rejected request"
            )
        )
        assertTrue(aiDeniedHint.contains("Token App Check berhasil", ignoreCase = true))

        val timeoutHint = RdAiDiagnosticsRunner.buildRootCauseHint(
            initSnapshot = okInit,
            tokenResult = DiagnosticStepResult(status = DiagnosticStepStatus.TIMEOUT),
            aiResult = DiagnosticStepResult(DiagnosticStepStatus.SKIPPED)
        )
        assertTrue(timeoutHint.contains("20 detik", ignoreCase = true))
    }

    @Test
    fun errorFormatterPointsDeviceVerificationErrorsToDiagnosticsMenu() {
        val msg = RdAiErrorFormatter.toUserMessage(IllegalStateException("App Check failed with HTTP 403"))
        assertTrue(msg.contains("Diagnostik Koneksi AI"))
        assertFalse(msg.contains("403"))
    }
}
