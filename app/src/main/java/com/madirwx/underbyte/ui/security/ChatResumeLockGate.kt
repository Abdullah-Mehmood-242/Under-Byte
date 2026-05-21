package com.madirwx.underbyte.ui.security

import android.app.KeyguardManager
import android.os.Build
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.madirwx.underbyte.ui.theme.UnderByteGreen

/**
 * Full-screen gate shown after returning from background while on chat.
 * Uses the system biometric / device credential flow (PIN, pattern, fingerprint, face).
 */
@Composable
fun ChatResumeLockGate(onUnlocked: () -> Unit) {
    val context = LocalContext.current
    val activity = context as FragmentActivity
    val executor = remember(context) { ContextCompat.getMainExecutor(context) }

    var retryNonce by remember { mutableIntStateOf(0) }
    var hint by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(retryNonce) {
        hint = null
        val km = context.getSystemService(KeyguardManager::class.java)
        val secure = km?.isKeyguardSecure == true

        val promptInfo = buildPromptInfo()
        val allowedForCheck = authenticatorsForCanCheck()

        val can = BiometricManager.from(context).canAuthenticate(allowedForCheck)
        val canProceed = when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.R ->
                can == BiometricManager.BIOMETRIC_SUCCESS ||
                    can == BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED && secure
            else ->
                can == BiometricManager.BIOMETRIC_SUCCESS || secure
        }

        if (!canProceed) {
            onUnlocked()
            return@LaunchedEffect
        }

        val prompt = BiometricPrompt(
            activity,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    onUnlocked()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    when (errorCode) {
                        BiometricPrompt.ERROR_USER_CANCELED,
                        BiometricPrompt.ERROR_CANCELED,
                        BiometricPrompt.ERROR_NEGATIVE_BUTTON -> {
                            hint = "Unlock to return to your chat."
                        }
                        BiometricPrompt.ERROR_LOCKOUT,
                        BiometricPrompt.ERROR_LOCKOUT_PERMANENT -> {
                            hint = errString.toString()
                        }
                        BiometricPrompt.ERROR_NO_BIOMETRICS -> {
                            hint = errString.toString()
                        }
                        else -> {
                            hint = errString.toString().ifBlank { "Could not verify. Try again." }
                        }
                    }
                }

                override fun onAuthenticationFailed() {
                    hint = "Not recognized. Try again."
                }
            }
        )

        prompt.authenticate(promptInfo)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.92f)),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(24.dp)
        ) {
            Text(
                text = "Chat locked",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
            Text(
                text = "Confirm your identity with your device PIN, pattern, fingerprint, or face unlock.",
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.85f),
                textAlign = TextAlign.Center
            )
            if (hint != null) {
                Text(
                    text = hint!!,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    textAlign = TextAlign.Center
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Button(
                onClick = { retryNonce++ },
                colors = ButtonDefaults.buttonColors(containerColor = UnderByteGreen)
            ) {
                Text("Try again", color = Color.White, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

private fun authenticatorsForCanCheck(): Int =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        BiometricManager.Authenticators.BIOMETRIC_STRONG or
            BiometricManager.Authenticators.BIOMETRIC_WEAK or
            BiometricManager.Authenticators.DEVICE_CREDENTIAL
    } else {
        @Suppress("DEPRECATION")
        BiometricManager.Authenticators.BIOMETRIC_STRONG or
            BiometricManager.Authenticators.BIOMETRIC_WEAK
    }

private fun buildPromptInfo(): BiometricPrompt.PromptInfo {
    val title = "Unlock chat"
    val subtitle = "Use your screen lock or biometrics to continue"
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setSubtitle(subtitle)
            .setAllowedAuthenticators(
                BiometricManager.Authenticators.BIOMETRIC_STRONG or
                    BiometricManager.Authenticators.BIOMETRIC_WEAK or
                    BiometricManager.Authenticators.DEVICE_CREDENTIAL
            )
            .build()
    } else {
        @Suppress("DEPRECATION")
        BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setSubtitle(subtitle)
            .setDeviceCredentialAllowed(true)
            .build()
    }
}
