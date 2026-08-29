package `in`.bankit.core.crypto

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Base64

class SyncCryptoServiceTest {
    private val syncCryptoService = SyncCryptoService()

    @Test
    fun deriveSyncKey_producesDomainSeparatedKey() {
        val masterKey = ByteArray(32) { it.toByte() }
        val syncKey1 = syncCryptoService.deriveSyncKey(masterKey)
        val syncKey2 = syncCryptoService.deriveSyncKey(masterKey)

        assertEquals(32, syncKey1.size)
        // HKDF output must not be identical to raw master key
        assertFalse(masterKey.contentEquals(syncKey1))
        // Deterministic for same inputs
        assertTrue(syncKey1.contentEquals(syncKey2))

        val customSalt = "custom_salt_1234".toByteArray()
        val syncKeyWithSalt = syncCryptoService.deriveSyncKey(masterKey, customSalt)
        assertFalse(syncKey1.contentEquals(syncKeyWithSalt))
    }

    @Test
    fun derivePairingKey_producesDeterministicKey() {
        val salt = "pairing_salt_123".toByteArray()
        val key1 = syncCryptoService.derivePairingKey("pairing-code-9876", salt)
        val key2 = syncCryptoService.derivePairingKey("pairing-code-9876", salt)
        val key3 = syncCryptoService.derivePairingKey("different-code-1234", salt)

        assertEquals(32, key1.size)
        assertTrue(key1.contentEquals(key2))
        assertFalse(key1.contentEquals(key3))
    }

    @Test
    fun encryptAndDecryptSyncPayload_roundTripSucceeds() {
        val masterKey = ByteArray(32) { (it + 5).toByte() }
        val syncKey = syncCryptoService.deriveSyncKey(masterKey)

        val plaintextJson = """{"transactionId":"tx_123","amountMinor":50000,"merchant":"Swiggy"}"""
        val result = syncCryptoService.encryptSyncPayload(plaintextJson, syncKey)

        assertNotEquals(plaintextJson, result.ciphertextBase64)
        assertEquals(24, result.nonceHex.length) // 12 bytes = 24 hex chars
        assertEquals(32, result.authTagHex.length) // 16 bytes = 32 hex chars

        val decrypted =
            syncCryptoService.decryptSyncPayload(
                ciphertextBase64 = result.ciphertextBase64,
                nonceHex = result.nonceHex,
                authTagHex = result.authTagHex,
                syncKey = syncKey,
            )

        assertEquals(plaintextJson, decrypted)
    }

    @Test
    fun decryptSyncPayload_tamperedCiphertext_throwsException() {
        val masterKey = ByteArray(32) { it.toByte() }
        val syncKey = syncCryptoService.deriveSyncKey(masterKey)

        val plaintextJson = """{"secret":"financial_data"}"""
        val result = syncCryptoService.encryptSyncPayload(plaintextJson, syncKey)

        val rawCiphertext = Base64.getDecoder().decode(result.ciphertextBase64)
        rawCiphertext[0] = (rawCiphertext[0].toInt() xor 0xFF).toByte() // tamper single byte
        val tamperedCiphertext = Base64.getEncoder().encodeToString(rawCiphertext)

        assertThrows(IllegalArgumentException::class.java) {
            syncCryptoService.decryptSyncPayload(
                ciphertextBase64 = tamperedCiphertext,
                nonceHex = result.nonceHex,
                authTagHex = result.authTagHex,
                syncKey = syncKey,
            )
        }
    }

    @Test
    fun decryptSyncPayload_tamperedAuthTag_throwsException() {
        val masterKey = ByteArray(32) { it.toByte() }
        val syncKey = syncCryptoService.deriveSyncKey(masterKey)

        val plaintextJson = """{"secret":"financial_data"}"""
        val result = syncCryptoService.encryptSyncPayload(plaintextJson, syncKey)

        val tamperedAuthTag = result.authTagHex.replace(result.authTagHex[0], if (result.authTagHex[0] == 'a') 'b' else 'a')

        assertThrows(IllegalArgumentException::class.java) {
            syncCryptoService.decryptSyncPayload(
                ciphertextBase64 = result.ciphertextBase64,
                nonceHex = result.nonceHex,
                authTagHex = tamperedAuthTag,
                syncKey = syncKey,
            )
        }
    }

    @Test
    fun decryptSyncPayload_wrongKey_throwsException() {
        val key1 = syncCryptoService.deriveSyncKey(ByteArray(32) { 1 })
        val key2 = syncCryptoService.deriveSyncKey(ByteArray(32) { 2 })

        val result = syncCryptoService.encryptSyncPayload("""{"data":123}""", key1)

        assertThrows(IllegalArgumentException::class.java) {
            syncCryptoService.decryptSyncPayload(
                ciphertextBase64 = result.ciphertextBase64,
                nonceHex = result.nonceHex,
                authTagHex = result.authTagHex,
                syncKey = key2,
            )
        }
    }

    @Test
    fun generateDeviceIdentity_createsValidFingerprintAndUniqueKeys() {
        val dev1 = syncCryptoService.generateDeviceIdentity("Pixel 9 Pro")
        val dev2 = syncCryptoService.generateDeviceIdentity("Samsung Galaxy S24")

        assertTrue(dev1.deviceId.startsWith("dev_"))
        assertEquals("Pixel 9 Pro", dev1.deviceName)
        assertTrue(dev1.fingerprint.startsWith("BK-"))
        assertEquals(22, dev1.fingerprint.length) // BK-XXXX-XXXX-XXXX-XXXX = 3 + 16 + 3 = 22

        assertNotEquals(dev1.deviceId, dev2.deviceId)
        assertNotEquals(dev1.publicKeyHex, dev2.publicKeyHex)
        assertNotEquals(dev1.fingerprint, dev2.fingerprint)
    }

    @Test
    fun signEnvelope_andVerifyEnvelopeSignature_detectsTampering() {
        val syncKey = syncCryptoService.deriveSyncKey(ByteArray(32) { 42 })
        val envelopeData = "envelope_header:sender=dev_1;minSeq=1;maxSeq=10"

        val signature = syncCryptoService.signEnvelope(envelopeData, syncKey)
        assertTrue(syncCryptoService.verifyEnvelopeSignature(envelopeData, signature, syncKey))

        val tamperedData = "envelope_header:sender=dev_1;minSeq=1;maxSeq=11"
        assertFalse(syncCryptoService.verifyEnvelopeSignature(tamperedData, signature, syncKey))

        val otherKey = syncCryptoService.deriveSyncKey(ByteArray(32) { 99 })
        assertFalse(syncCryptoService.verifyEnvelopeSignature(envelopeData, signature, otherKey))
    }
}
