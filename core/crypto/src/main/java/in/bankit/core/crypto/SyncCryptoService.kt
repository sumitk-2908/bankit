package `in`.bankit.core.crypto

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.Mac
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

data class EncryptedSyncResult(
    val ciphertextBase64: String,
    val nonceHex: String,
    val authTagHex: String,
)

data class DeviceKeyPair(
    val deviceId: String,
    val deviceName: String,
    val publicKeyHex: String,
    val privateKeyHex: String,
    val fingerprint: String,
)

/**
 * Result type returned by [SyncCryptoService.generateDeviceKeyPair] for consumer convenience.
 * [publicKeyBase64] is the public key bytes encoded as Base64 (suitable for QR/transport).
 */
data class DeviceKeyPairResult(
    val deviceId: String,
    val deviceName: String,
    val publicKeyBase64: String,
    val privateKeyHex: String,
    val fingerprint: String,
)

class SyncCryptoService {
    private val secureRandom = SecureRandom()
    private val b64Encoder = Base64.getEncoder()
    private val b64Decoder = Base64.getDecoder()

    companion object {
        private const val SYNC_DOMAIN_INFO = "Bankit_E2EE_Sync_Key_v1"
        private const val PAIRING_DOMAIN_INFO = "Bankit_Device_Pairing_Key_v1"
        private const val GCM_TAG_BITS = 128
        private const val GCM_TAG_BYTES = 16
        private const val NONCE_BYTES = 12
        private const val KEY_BYTES = 32

        private fun bytesToHex(bytes: ByteArray): String {
            val hexDigits = "0123456789abcdef"
            val chars = CharArray(bytes.size * 2)
            for (i in bytes.indices) {
                val byteVal = bytes[i].toInt() and 0xFF
                chars[i * 2] = hexDigits[byteVal ushr 4]
                chars[i * 2 + 1] = hexDigits[byteVal and 0x0F]
            }
            return String(chars)
        }

        private fun hexToBytes(hex: String): ByteArray {
            require(hex.length % 2 == 0) { "Hex string must have even length" }
            val bytes = ByteArray(hex.length / 2)
            for (i in bytes.indices) {
                val high = Character.digit(hex[i * 2], 16)
                val low = Character.digit(hex[i * 2 + 1], 16)
                require(high >= 0 && low >= 0) { "Invalid hex character at index ${i * 2}" }
                bytes[i] = ((high shl 4) or low).toByte()
            }
            return bytes
        }
    }

    /**
     * Derives a dedicated 256-bit Sync AES key from vault master key with HKDF-like domain separation.
     */
    fun deriveSyncKey(
        masterKeyBytes: ByteArray,
        salt: ByteArray = ByteArray(16),
    ): ByteArray =
        hkdfExtractAndExpand(
            prk = masterKeyBytes,
            salt = salt,
            info = SYNC_DOMAIN_INFO.toByteArray(Charsets.UTF_8),
            length = KEY_BYTES,
        )

    /**
     * Derives a pairing authentication key for cross-device handshake.
     */
    fun derivePairingKey(
        pairingPassphrase: String,
        salt: ByteArray,
    ): ByteArray {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(salt, "HmacSHA256"))
        val prk = mac.doFinal(pairingPassphrase.toByteArray(Charsets.UTF_8))
        return hkdfExtractAndExpand(
            prk = prk,
            salt = salt,
            info = PAIRING_DOMAIN_INFO.toByteArray(Charsets.UTF_8),
            length = KEY_BYTES,
        )
    }

    /**
     * Encrypts a sync change payload using AES-256-GCM with a unique 96-bit nonce.
     */
    fun encryptSyncPayload(
        plainJson: String,
        syncKey: ByteArray,
    ): EncryptedSyncResult {
        require(syncKey.size == KEY_BYTES) { "Sync key must be 32 bytes (256 bits)" }
        val nonce = ByteArray(NONCE_BYTES).also(secureRandom::nextBytes)
        val secretKey = SecretKeySpec(syncKey, "AES")

        val cipher =
            Cipher.getInstance("AES/GCM/NoPadding").apply {
                init(Cipher.ENCRYPT_MODE, secretKey, GCMParameterSpec(GCM_TAG_BITS, nonce))
            }

        val plainBytes = plainJson.toByteArray(Charsets.UTF_8)
        val cipherAndTag = cipher.doFinal(plainBytes)

        val tagOffset = cipherAndTag.size - GCM_TAG_BYTES
        val ciphertext = cipherAndTag.copyOfRange(0, tagOffset)
        val authTag = cipherAndTag.copyOfRange(tagOffset, cipherAndTag.size)

        return EncryptedSyncResult(
            ciphertextBase64 = b64Encoder.encodeToString(ciphertext),
            nonceHex = bytesToHex(nonce),
            authTagHex = bytesToHex(authTag),
        )
    }

    /**
     * Decrypts an authenticated sync change payload using AES-256-GCM.
     */
    fun decryptSyncPayload(
        ciphertextBase64: String,
        nonceHex: String,
        authTagHex: String,
        syncKey: ByteArray,
    ): String {
        require(syncKey.size == KEY_BYTES) { "Sync key must be 32 bytes (256 bits)" }
        val ciphertext = b64Decoder.decode(ciphertextBase64)
        val nonce = hexToBytes(nonceHex)
        val authTag = hexToBytes(authTagHex)

        val combined = ciphertext + authTag
        val secretKey = SecretKeySpec(syncKey, "AES")

        val cipher =
            Cipher.getInstance("AES/GCM/NoPadding").apply {
                init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(GCM_TAG_BITS, nonce))
            }

        val plainBytes =
            try {
                cipher.doFinal(combined)
            } catch (e: Exception) {
                throw IllegalArgumentException("Sync payload integrity verification failed or invalid sync key", e)
            }

        return String(plainBytes, Charsets.UTF_8)
    }

    /**
     * Generates a new cryptographic identity for a syncing device.
     */
    fun generateDeviceIdentity(deviceName: String): DeviceKeyPair {
        val privateBytes = ByteArray(32).also(secureRandom::nextBytes)
        val digest = MessageDigest.getInstance("SHA-256")
        val publicBytes = digest.digest(privateBytes)

        val deviceId = "dev_${bytesToHex(publicBytes).substring(0, 16)}"
        val publicKeyHex = bytesToHex(publicBytes)
        val privateKeyHex = bytesToHex(privateBytes)
        val fingerprint = computeFingerprint(publicKeyHex)

        return DeviceKeyPair(
            deviceId = deviceId,
            deviceName = deviceName,
            publicKeyHex = publicKeyHex,
            privateKeyHex = privateKeyHex,
            fingerprint = fingerprint,
        )
    }

    /**
     * Computes a user-friendly security fingerprint for a device's public key (e.g. BK-4A2B-8C1D).
     */
    fun computeFingerprint(publicKeyHex: String): String {
        val bytes = hexToBytes(publicKeyHex)
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        val hex = bytesToHex(digest).uppercase()
        return "BK-${hex.substring(0, 4)}-${hex.substring(4, 8)}-${hex.substring(8, 12)}-${hex.substring(12, 16)}"
    }

    /**
     * Computes an HMAC authentication signature over a sync envelope header.
     */
    fun signEnvelope(
        envelopeData: String,
        syncKey: ByteArray,
    ): String {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(syncKey, "HmacSHA256"))
        val hmac = mac.doFinal(envelopeData.toByteArray(Charsets.UTF_8))
        return bytesToHex(hmac)
    }

    /**
     * Verifies HMAC signature for an envelope.
     */
    fun verifyEnvelopeSignature(
        envelopeData: String,
        signatureHex: String,
        syncKey: ByteArray,
    ): Boolean {
        val expected = signEnvelope(envelopeData, syncKey)
        return MessageDigest.isEqual(
            hexToBytes(expected),
            hexToBytes(signatureHex),
        )
    }

    /**
     * Generates a new cryptographic device key pair for E2EE sync pairing.
     * Returns a [DeviceKeyPairResult] whose [DeviceKeyPairResult.publicKeyBase64] is
     * the public key bytes Base64-encoded for QR code / NFC transport.
     */
    fun generateDeviceKeyPair(deviceName: String = "Unknown Device"): DeviceKeyPairResult {
        val identity = generateDeviceIdentity(deviceName)
        val publicKeyBytes = hexToBytes(identity.publicKeyHex)
        val publicKeyBase64 = b64Encoder.encodeToString(publicKeyBytes)
        return DeviceKeyPairResult(
            deviceId = identity.deviceId,
            deviceName = identity.deviceName,
            publicKeyBase64 = publicKeyBase64,
            privateKeyHex = identity.privateKeyHex,
            fingerprint = identity.fingerprint,
        )
    }

    /**
     * Computes a human-readable security fingerprint from a Base64-encoded public key.
     * The result has the form "BK-XXXX-XXXX-XXXX-XXXX" for easy visual comparison.
     */
    fun generateDeviceFingerprint(publicKeyBase64: String): String {
        val publicKeyBytes = b64Decoder.decode(publicKeyBase64)
        val publicKeyHex = bytesToHex(publicKeyBytes)
        return computeFingerprint(publicKeyHex)
    }

    private fun hkdfExtractAndExpand(
        prk: ByteArray,
        salt: ByteArray,
        info: ByteArray,
        length: Int,
    ): ByteArray {
        val mac = Mac.getInstance("HmacSHA256")
        val saltKey = if (salt.isNotEmpty()) salt else ByteArray(32)
        mac.init(SecretKeySpec(saltKey, "HmacSHA256"))
        val pseudorandomKey = mac.doFinal(prk)

        mac.init(SecretKeySpec(pseudorandomKey, "HmacSHA256"))
        mac.update(info)
        mac.update(1.toByte())
        val output = mac.doFinal()
        return output.copyOf(length)
    }
}
