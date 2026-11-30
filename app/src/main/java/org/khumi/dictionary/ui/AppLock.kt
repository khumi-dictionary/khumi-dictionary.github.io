package org.khumi.dictionary.ui

import android.content.Context
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity

/** Optional lock: the app opens only after a fingerprint, face or the phone's PIN. */
object AppLock {
    private const val PREFS = "app_lock"
    private const val KEY = "enabled"
    /** Fingerprint or face, with the phone's PIN, pattern or password as a fallback. */
    private const val AUTH = BIOMETRIC_WEAK or DEVICE_CREDENTIAL

    /** True while the fingerprint or PIN window is open (the PIN screen briefly hides the app). */
    @Volatile var busy = false

    fun isEnabled(context: Context): Boolean = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY, false)

    fun setEnabled(context: Context, on: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY, on).apply()
    }

    /** Null when the lock can be used; otherwise a short reason to show. */
    fun problem(context: Context): String? = when (BiometricManager.from(context).canAuthenticate(AUTH)) {
        BiometricManager.BIOMETRIC_SUCCESS -> null
        BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> "First add a fingerprint or a screen lock in the phone's Settings → Security."
        BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE, BiometricManager.BIOMETRIC_ERROR_HW_UNAVAILABLE -> "This phone has no fingerprint reader or screen lock available."
        else -> "The fingerprint lock is not available on this phone."
    }

    fun prompt(activity: FragmentActivity, title: String, onSuccess: () -> Unit) {
        val prompt = BiometricPrompt(activity, ContextCompat.getMainExecutor(activity), object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) { busy = false; onSuccess() }
            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) { busy = false }
        })
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setSubtitle("Use your fingerprint, face or phone PIN")
            .setAllowedAuthenticators(AUTH)
            .build()
        busy = true
        prompt.authenticate(info)
    }
}

/** Shown instead of the dictionary while it is locked. */
@Composable
fun LockScreen(onUnlock: () -> Unit) {
    LaunchedEffect(Unit) { onUnlock() }
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            Modifier.fillMaxSize().padding(32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("🔒", fontSize = 56.sp)
            Text("Khumi Dictionary", fontFamily = Times, fontWeight = FontWeight.Bold, fontSize = 28.sp)
            Text("ခူမီး အဘိဓာန်", fontSize = 20.sp)
            Text("Locked. Use your fingerprint to open.", textAlign = TextAlign.Center)
            Button(onClick = onUnlock) { Text("Unlock with fingerprint") }
        }
    }
}
