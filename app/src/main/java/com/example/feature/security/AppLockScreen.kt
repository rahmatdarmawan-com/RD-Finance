package com.example.feature.security

import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.example.R
import com.example.core.design.RdLogoMark
import com.example.ui.theme.ForestInk
import com.example.ui.theme.RdDeep
import com.example.ui.theme.RdLime
import com.example.ui.theme.RdPaper
import com.example.ui.theme.RdSage

@Composable
fun AppLockScreen(
    hasPinConfigured: Boolean,
    failedAttempts: Int,
    onBiometricSuccess: () -> Unit,
    onVerifyPin: (String) -> Boolean
) {
    val context = LocalContext.current
    var enteredPin by remember { mutableStateOf("") }
    var biometricError by remember { mutableStateOf<String?>(null) }

    val canUseBiometric = remember(context) {
        val manager = BiometricManager.from(context)
        manager.canAuthenticate(
            BiometricManager.Authenticators.BIOMETRIC_STRONG or
                BiometricManager.Authenticators.DEVICE_CREDENTIAL
        ) == BiometricManager.BIOMETRIC_SUCCESS
    }

    fun launchBiometric() {
        val activity = context as? FragmentActivity
        if (activity == null) {
            biometricError = "Biometrik membutuhkan layar perangkat nyata."
            return
        }
        val executor = ContextCompat.getMainExecutor(activity)
        val prompt = BiometricPrompt(
            activity,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    biometricError = null
                    onBiometricSuccess()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    biometricError = errString.toString()
                }
            }
        )
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle("Buka RD Finance")
            .setSubtitle("Verifikasi untuk mengakses data keuangan lokalmu")
            .setAllowedAuthenticators(
                BiometricManager.Authenticators.BIOMETRIC_STRONG or
                    BiometricManager.Authenticators.DEVICE_CREDENTIAL
            )
            .build()
        prompt.authenticate(info)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(RdDeep)
            .safeDrawingPadding()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxWidth()
        ) {
            RdLogoMark(size = 64.dp)
            Spacer(Modifier.height(16.dp))
            Text(
                text = stringResource(R.string.lock_title),
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                color = RdPaper
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.lock_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = RdSage,
                textAlign = TextAlign.Center
            )

            if (hasPinConfigured) {
                Spacer(Modifier.height(24.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    repeat(6) { idx ->
                        val filled = idx < enteredPin.length
                        Box(
                            modifier = Modifier
                                .size(16.dp)
                                .clip(CircleShape)
                                .background(if (filled) RdLime else RdSage.copy(alpha = 0.35f))
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = if (failedAttempts > 0) "Percobaan gagal: $failedAttempts/5" else stringResource(R.string.lock_pin_hint),
                    style = MaterialTheme.typography.labelMedium,
                    color = if (failedAttempts > 0) RdLime else RdSage
                )
                Spacer(Modifier.height(20.dp))

                val keys = listOf(
                    listOf("1", "2", "3"),
                    listOf("4", "5", "6"),
                    listOf("7", "8", "9"),
                    listOf("", "0", "DEL")
                )
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    for (row in keys) {
                        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                            for (key in row) {
                                when (key) {
                                    "" -> Spacer(Modifier.size(64.dp))
                                    "DEL" -> Surface(
                                        modifier = Modifier
                                            .size(64.dp)
                                            .testTag("pin_key_del")
                                            .clickable {
                                                if (enteredPin.isNotEmpty()) {
                                                    enteredPin = enteredPin.dropLast(1)
                                                }
                                            },
                                        shape = CircleShape,
                                        color = RdPaper.copy(alpha = 0.12f)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Filled.Backspace,
                                                contentDescription = "Hapus angka PIN",
                                                tint = RdPaper
                                            )
                                        }
                                    }
                                    else -> Surface(
                                        modifier = Modifier
                                            .size(64.dp)
                                            .testTag("pin_key_$key")
                                            .clickable {
                                                if (enteredPin.length < 6) {
                                                    enteredPin += key
                                                    if (enteredPin.length == 6) {
                                                        val ok = onVerifyPin(enteredPin)
                                                        if (!ok) enteredPin = ""
                                                    }
                                                }
                                            },
                                        shape = CircleShape,
                                        color = RdPaper.copy(alpha = 0.14f)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = key,
                                                style = MaterialTheme.typography.headlineSmall,
                                                color = RdPaper
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(24.dp))
            if (canUseBiometric || !hasPinConfigured) {
                Button(
                    onClick = { launchBiometric() },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = RdLime,
                        contentColor = ForestInk
                    ),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .height(52.dp)
                        .testTag("lock_biometric_button")
                ) {
                    Icon(Icons.Filled.Fingerprint, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.lock_biometric_btn))
                }
            }
            if (biometricError != null) {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = biometricError!!,
                    style = MaterialTheme.typography.bodySmall,
                    color = RdLime,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}
