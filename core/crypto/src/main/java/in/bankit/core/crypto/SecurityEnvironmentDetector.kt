package `in`.bankit.core.crypto

import android.os.Build
import `in`.bankit.core.model.EnvironmentSecurityStatus
import java.io.File
import java.security.KeyStore

class SecurityEnvironmentDetector(
    private val fileExists: (String) -> Boolean = { path -> File(path).exists() },
    private val buildTagsProvider: () -> String? = { Build.TAGS },
    private val keyStoreProviders: () -> List<String> = {
        KeyStore.getDefaultType().let { default -> listOf(default, "AndroidKeyStore") }
    },
) {
    fun detectEnvironmentSecurity(): EnvironmentSecurityStatus {
        val rootBinaries = checkRootBinaries()
        val isTestKeys = checkTestKeys()
        val isHardwareKeystore = checkHardwareKeystore()

        val advisories = mutableListOf<String>()

        if (rootBinaries.isNotEmpty()) {
            advisories.add("Superuser / root binary detected: ${rootBinaries.joinToString()}")
        }
        if (isTestKeys) {
            advisories.add("Custom ROM / test-keys signature detected in Android build")
        }
        if (!isHardwareKeystore) {
            advisories.add("Hardware-backed Keystore provider not detected on this environment")
        }

        return EnvironmentSecurityStatus(
            isRootDetected = rootBinaries.isNotEmpty(),
            isTestKeysBuild = isTestKeys,
            isDangerousPropertiesDetected = false,
            isHardwareKeystoreSupported = isHardwareKeystore,
            advisories = advisories,
        )
    }

    private fun checkRootBinaries(): List<String> {
        val candidates =
            listOf(
                "/system/bin/su",
                "/system/xbin/su",
                "/sbin/su",
                "/vendor/bin/su",
                "/system/sd/xbin/su",
                "/system/bin/failsafe/su",
                "/data/local/xbin/su",
                "/data/local/bin/su",
                "/data/local/su",
                "/system/app/Superuser.apk",
                "/system/app/SuperSU.apk",
            )
        return candidates.filter { path ->
            runCatching { fileExists(path) }.getOrDefault(false)
        }
    }

    private fun checkTestKeys(): Boolean {
        val tags = runCatching { buildTagsProvider() }.getOrNull()
        return tags != null && tags.contains("test-keys")
    }

    private fun checkHardwareKeystore(): Boolean =
        runCatching {
            keyStoreProviders().any { it.equals("AndroidKeyStore", ignoreCase = true) }
        }.getOrDefault(true)

    companion object {
        val DEFAULT = SecurityEnvironmentDetector()
    }
}
