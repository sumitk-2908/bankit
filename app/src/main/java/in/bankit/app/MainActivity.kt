package `in`.bankit.app

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import `in`.bankit.core.designsystem.BankitTheme
import kotlinx.coroutines.launch

class MainActivity : FragmentActivity() {
    private val viewModel: MainViewModel by viewModels()
    private var lastBackgroundTimeEpochMillis = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        enableEdgeToEdge()

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.privacySettings.collect { settings ->
                    if (settings.isScreenProtectionEnabled) {
                        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                    } else {
                        window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                    }
                }
            }
        }

        setContent {
            BankitTheme {
                BankitApp(
                    viewModel = viewModel,
                    requestCreateVault = ::authenticateAndCreateVault,
                    requestUnlock = ::authenticateAndUnlock,
                )
            }
        }
    }

    override fun onStop() {
        super.onStop()
        lastBackgroundTimeEpochMillis = System.currentTimeMillis()
    }

    override fun onStart() {
        super.onStart()
        if (lastBackgroundTimeEpochMillis > 0L) {
            val timeout = viewModel.privacySettings.value.autoLockTimeout
            if (timeout.timeoutMillis >= 0L) {
                val elapsed = System.currentTimeMillis() - lastBackgroundTimeEpochMillis
                if (elapsed >= timeout.timeoutMillis) {
                    viewModel.lock()
                }
            }
            lastBackgroundTimeEpochMillis = 0L
        }
    }

    private fun authenticateAndCreateVault() {
        val authenticators =
            BiometricManager.Authenticators.BIOMETRIC_STRONG or
                BiometricManager.Authenticators.DEVICE_CREDENTIAL
        val promptInfo =
            BiometricPrompt.PromptInfo
                .Builder()
                .setTitle("Protect Bankit")
                .setSubtitle("Authorize creation of your encrypted local vault")
                .setAllowedAuthenticators(authenticators)
                .build()

        BiometricPrompt(
            this,
            ContextCompat.getMainExecutor(this),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    android.util.Log.i("Bankit", "authenticateAndCreateVault succeeded")
                    viewModel.createVault()
                }

                override fun onAuthenticationError(
                    errorCode: Int,
                    errString: CharSequence,
                ) {
                    android.util.Log.e("Bankit", "authenticateAndCreateVault error: $errorCode - $errString")
                }

                override fun onAuthenticationFailed() {
                    android.util.Log.e("Bankit", "authenticateAndCreateVault failed")
                }
            },
        ).authenticate(promptInfo)
    }

    private fun authenticateAndUnlock() {
        val authenticators =
            BiometricManager.Authenticators.BIOMETRIC_STRONG or
                BiometricManager.Authenticators.DEVICE_CREDENTIAL
        val promptInfo =
            BiometricPrompt.PromptInfo
                .Builder()
                .setTitle("Unlock Bankit")
                .setSubtitle("Use your device security to open the local vault")
                .setAllowedAuthenticators(authenticators)
                .build()

        BiometricPrompt(
            this,
            ContextCompat.getMainExecutor(this),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    android.util.Log.i("Bankit", "authenticateAndUnlock succeeded")
                    viewModel.unlock()
                }

                override fun onAuthenticationError(
                    errorCode: Int,
                    errString: CharSequence,
                ) {
                    android.util.Log.e("Bankit", "authenticateAndUnlock error: $errorCode - $errString")
                }

                override fun onAuthenticationFailed() {
                    android.util.Log.e("Bankit", "authenticateAndUnlock failed")
                }
            },
        ).authenticate(promptInfo)
    }
}
