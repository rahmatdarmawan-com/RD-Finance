package com.example

import androidx.test.core.app.ApplicationProvider
import com.example.core.ai.RdAiErrorContext
import com.example.core.ai.RdAiErrorFormatter
import com.example.core.security.RdInternalAiLogger
import com.example.core.security.ensureFirebaseInitialized
import com.google.firebase.FirebaseApp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.IOException
import java.net.UnknownHostException
import java.util.concurrent.TimeoutException

@RunWith(RobolectricTestRunner::class)
class RdFirebaseInitAndSecurityTest {

    @Test
    fun internalLoggerRedactsSensitiveTokensAndKeys() {
        val raw = "key=AIzaSyDummyKeyValue1234567890abcdefg " +
            "Authorization: Bearer abcdef123456.xyz " +
            "jwt=eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJzdWIiOiIxMjM0NTY3ODkwIn0.dozjgNryP4J3jVmNHl0w5N_XgL0n3I9PlFUP0THsR8U"
        val clean = RdInternalAiLogger.sanitize(raw)
        assertFalse(clean.contains("AIzaSyDummyKeyValue"))
        assertFalse(clean.contains("eyJhbGci"))
        assertFalse(clean.contains("abcdef123456"))
        assertTrue(clean.contains("[REDACTED_KEY]"))
        assertTrue(clean.contains("[REDACTED_JWT]"))
        assertTrue(clean.contains("Bearer [REDACTED]"))
    }

    @Test
    fun internalLoggerExtractsExpectedErrorCategories() {
        assertEquals(
            "INVALID_SITEKEY",
            RdInternalAiLogger.extractErrorCategory(IllegalStateException("Recaptcha failed: INVALID_SITEKEY"))
        )
        assertEquals(
            "PERMISSION_DENIED",
            RdInternalAiLogger.extractErrorCategory(IllegalStateException("HTTP 403 PERMISSION_DENIED"))
        )
        assertEquals(
            "HTTP_403",
            RdInternalAiLogger.extractErrorCategory(IllegalStateException("Server status 403"))
        )
    }

    @Test
    fun userFacingErrorMessagesAreNaturalAndHideTechnicalDetails() {
        val authErr = RdAiErrorFormatter.toUserMessage(
            IllegalStateException("App Check failed HTTP 403 INVALID_SITEKEY FirebaseApp not initialized")
        )
        assertEquals("Layanan AI sedang terkendala. Silakan coba lagi.", authErr)
        assertFalse(authErr.contains("App Check"))
        assertFalse(authErr.contains("403"))
        assertFalse(authErr.contains("Firebase"))
        assertFalse(authErr.contains("Diagnostik"))
        assertFalse(authErr.contains("reCAPTCHA"))

        val offlineErr = RdAiErrorFormatter.toUserMessage(UnknownHostException("Unable to resolve host"))
        assertEquals(
            "Fitur AI memerlukan koneksi internet. Kamu tetap bisa mencatat keuangan secara offline.",
            offlineErr
        )
        assertEquals(
            "Fitur AI memerlukan koneksi internet. Kamu tetap bisa mencatat keuangan secara offline.",
            RdAiErrorFormatter.toUserMessage(IOException("NetworkError"))
        )

        val quotaErr = RdAiErrorFormatter.toUserMessage(IllegalStateException("HTTP 429 RESOURCE_EXHAUSTED quota"))
        assertEquals("Batas penggunaan AI sementara telah tercapai. Silakan coba lagi nanti.", quotaErr)

        val timeoutErr = RdAiErrorFormatter.toUserMessage(TimeoutException("DEADLINE_EXCEEDED"))
        assertEquals("Respons AI membutuhkan waktu lebih lama. Silakan coba lagi.", timeoutErr)

        val receiptErr = RdAiErrorFormatter.toUserMessage(
            IllegalStateException("Respons JSON kosong"),
            RdAiErrorContext.RECEIPT
        )
        assertEquals(
            "Foto belum terbaca dengan jelas. Coba ambil ulang atau catat transaksi secara manual.",
            receiptErr
        )

        val voiceErr = RdAiErrorFormatter.toUserMessage(
            IllegalStateException("Respons JSON kosong"),
            RdAiErrorContext.VOICE
        )
        assertEquals("Suara belum terbaca dengan jelas. Silakan coba lagi.", voiceErr)
    }

    @Test
    fun firebaseInitializesIdempotentlyWithExpectedProjectMetadata() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val first = ensureFirebaseInitialized(context)
        val second = ensureFirebaseInitialized(context)
        assertNotNull(first)
        assertNotNull(second)
        assertSame(first, second)
        assertEquals(FirebaseApp.DEFAULT_APP_NAME, first!!.name)
        assertEquals("gen-lang-client-0567044374", first.options.projectId)
        assertEquals("1:865284741982:android:366208f7fdb5073e3e4dcf", first.options.applicationId)
        assertEquals("865284741982", first.options.gcmSenderId)
    }
}
