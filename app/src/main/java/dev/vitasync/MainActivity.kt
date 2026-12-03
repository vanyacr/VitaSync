package dev.vitasync

import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dagger.hilt.android.AndroidEntryPoint
import dev.vitasync.ui.VitaRoot

@AndroidEntryPoint
class MainActivity : FragmentActivity() {
    private val model by viewModels<WellnessViewModel>()
    private var authorized by mutableStateOf(false)
    private var target by mutableStateOf<Pair<String, Int>?>(null)
    private var intentSequence = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        enableEdgeToEdge()
        if (savedInstanceState == null) acceptDestination(intent)
        setContent {
            val state by model.state.collectAsStateWithLifecycle()
            VitaRoot(model, state, target, authorized, ::authenticate, ::hasBiometrics, ::configureWindow)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        acceptDestination(intent)
    }

    override fun onStop() {
        super.onStop()
        authorized = false
    }

    private fun acceptDestination(intent: Intent) {
        val page = intent.getStringExtra("destination")
        if (page in setOf("Today", "Nutrition", "Activity", "Progress", "Hydration", "Wellness")) {
            target = checkNotNull(page) to ++intentSequence
        }
    }

    private fun configureWindow(enabled: Boolean, dark: Boolean) {
        if (enabled) window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        else window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = !dark
            isAppearanceLightNavigationBars = !dark
        }
    }

    private fun hasBiometrics() = BiometricManager.from(this)
        .canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG) == BiometricManager.BIOMETRIC_SUCCESS

    private fun authenticate(onSuccess: () -> Unit) {
        if (!hasBiometrics()) {
            model.notice.value = "Strong biometrics are unavailable. Check your Android biometric settings."
            return
        }
        BiometricPrompt(this, ContextCompat.getMainExecutor(this), object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                authorized = true
                onSuccess()
            }

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                if (errorCode != BiometricPrompt.ERROR_USER_CANCELED && errorCode != BiometricPrompt.ERROR_NEGATIVE_BUTTON &&
                    errorCode != BiometricPrompt.ERROR_CANCELED) {
                    model.notice.value = "Android could not complete authentication. Try again."
                }
            }
        }).authenticate(BiometricPrompt.PromptInfo.Builder()
            .setTitle("Unlock VitaSync")
            .setSubtitle("Use your enrolled biometric")
            .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG)
            .setNegativeButtonText("Cancel")
            .build())
    }
}
