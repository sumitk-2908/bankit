package `in`.bankit.core.crypto

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SecurityEnvironmentDetectorTest {
    @Test
    fun detectEnvironmentSecurity_standardCleanEnvironment_reportsSecure() {
        val detector =
            SecurityEnvironmentDetector(
                fileExists = { false },
                buildTagsProvider = { "release-keys" },
                keyStoreProviders = { listOf("AndroidKeyStore") },
            )

        val status = detector.detectEnvironmentSecurity()
        assertFalse(status.isRootDetected)
        assertFalse(status.isTestKeysBuild)
        assertFalse(status.isEnvironmentCompromised)
        assertTrue(status.isHardwareKeystoreSupported)
        assertTrue(status.advisories.isEmpty())
    }

    @Test
    fun detectEnvironmentSecurity_withSuBinary_reportsRootDetected() {
        val detector =
            SecurityEnvironmentDetector(
                fileExists = { path -> path == "/system/xbin/su" },
                buildTagsProvider = { "release-keys" },
                keyStoreProviders = { listOf("AndroidKeyStore") },
            )

        val status = detector.detectEnvironmentSecurity()
        assertTrue(status.isRootDetected)
        assertTrue(status.isEnvironmentCompromised)
        assertTrue(status.advisories.any { it.contains("Superuser") })
    }

    @Test
    fun detectEnvironmentSecurity_withTestKeys_reportsTestKeysBuild() {
        val detector =
            SecurityEnvironmentDetector(
                fileExists = { false },
                buildTagsProvider = { "test-keys,dev-build" },
                keyStoreProviders = { listOf("AndroidKeyStore") },
            )

        val status = detector.detectEnvironmentSecurity()
        assertTrue(status.isTestKeysBuild)
        assertTrue(status.isEnvironmentCompromised)
        assertTrue(status.advisories.any { it.contains("test-keys") })
    }
}
