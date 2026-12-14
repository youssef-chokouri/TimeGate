package com.timegate.platform.device

import android.content.Context
import android.hardware.biometrics.BiometricManager.Authenticators
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal
import androidx.annotation.ChecksSdkIntAtLeast
import androidx.annotation.RequiresApi

/** Fingerprint, face or the phone's screen lock, as an alternative to the TimeGate PIN. */
object DeviceUnlock {
    @get:ChecksSdkIntAtLeast(api = Build.VERSION_CODES.R)
    val isSupported: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R

    @RequiresApi(Build.VERSION_CODES.R)
    fun ask(context: Context, title: String, onUnlocked: () -> Unit) {
        val prompt = BiometricPrompt.Builder(context)
            .setTitle(title)
            .setAllowedAuthenticators(Authenticators.BIOMETRIC_WEAK or Authenticators.DEVICE_CREDENTIAL)
            .build()
        val callback = object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) = onUnlocked()
        }
        prompt.authenticate(CancellationSignal(), context.mainExecutor, callback)
    }
}
