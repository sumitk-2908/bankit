package `in`.bankit.core.crypto

import `in`.bankit.core.model.BackupEnvelope
import `in`.bankit.core.model.BackupKdfParams
import `in`.bankit.core.model.BackupPayload
import `in`.bankit.core.model.RecoveryDrillResult
import kotlinx.serialization.json.Json
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

class BackupCryptoService {
    private val json: Json =
        Json {
            encodeDefaults = true
            ignoreUnknownKeys = true
        }
    private val secureRandom = SecureRandom()
    private val b64Encoder = Base64.getEncoder()
    private val b64Decoder = Base64.getDecoder()

    fun encryptPayload(
        payloadJson: String,
        passphrase: CharSequence,
    ): String {
        require(passphrase.isNotEmpty()) { "Passphrase cannot be empty" }

        val salt = ByteArray(SALT_BYTES).also(secureRandom::nextBytes)
        val iv = ByteArray(IV_BYTES).also(secureRandom::nextBytes)

        val keyBytes = deriveKey(passphrase, salt, KDF_ITERATIONS)
        val secretKey = SecretKeySpec(keyBytes, "AES")

        val cipher =
            Cipher.getInstance("AES/GCM/NoPadding").apply {
                init(Cipher.ENCRYPT_MODE, secretKey, GCMParameterSpec(GCM_TAG_BITS, iv))
            }

        val plainBytes = payloadJson.toByteArray(Charsets.UTF_8)
        val cipherAndTag = cipher.doFinal(plainBytes)

        val tagOffset = cipherAndTag.size - GCM_TAG_BYTES
        val ciphertext = cipherAndTag.copyOfRange(0, tagOffset)
        val authTag = cipherAndTag.copyOfRange(tagOffset, cipherAndTag.size)

        val envelope =
            BackupEnvelope(
                version = ENVELOPE_VERSION,
                kdfParams =
                    BackupKdfParams(
                        saltBase64 = b64Encoder.encodeToString(salt),
                        iterations = KDF_ITERATIONS,
                    ),
                ivBase64 = b64Encoder.encodeToString(iv),
                ciphertextBase64 = b64Encoder.encodeToString(ciphertext),
                authTagBase64 = b64Encoder.encodeToString(authTag),
            )

        return json.encodeToString(BackupEnvelope.serializer(), envelope)
    }

    fun decryptPayload(
        envelopeJson: String,
        passphrase: CharSequence,
    ): String {
        require(passphrase.isNotEmpty()) { "Passphrase cannot be empty" }

        val envelope =
            try {
                json.decodeFromString(BackupEnvelope.serializer(), envelopeJson)
            } catch (e: Exception) {
                throw IllegalArgumentException("Malformed backup envelope", e)
            }

        require(envelope.version == ENVELOPE_VERSION) { "Unsupported backup version: ${envelope.version}" }

        val salt = b64Decoder.decode(envelope.kdfParams.saltBase64)
        val iv = b64Decoder.decode(envelope.ivBase64)
        val ciphertext = b64Decoder.decode(envelope.ciphertextBase64)
        val authTag = b64Decoder.decode(envelope.authTagBase64)

        val keyBytes = deriveKey(passphrase, salt, envelope.kdfParams.iterations)
        val secretKey = SecretKeySpec(keyBytes, "AES")

        val combinedCipherAndTag = ciphertext + authTag

        val cipher =
            Cipher.getInstance("AES/GCM/NoPadding").apply {
                init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(GCM_TAG_BITS, iv))
            }

        val plainBytes =
            try {
                cipher.doFinal(combinedCipherAndTag)
            } catch (e: Exception) {
                throw IllegalArgumentException("Invalid recovery passphrase or corrupted backup file", e)
            }

        return String(plainBytes, Charsets.UTF_8)
    }

    fun encrypt(
        payload: BackupPayload,
        passphrase: CharSequence,
    ): String {
        val payloadJson = json.encodeToString(BackupPayload.serializer(), payload)
        return encryptPayload(payloadJson, passphrase)
    }

    fun decrypt(
        envelopeJson: String,
        passphrase: CharSequence,
    ): BackupPayload {
        val payloadJson = decryptPayload(envelopeJson, passphrase)
        return json.decodeFromString(BackupPayload.serializer(), payloadJson)
    }

    fun verifyBackupEnvelope(
        envelopeJson: String,
        passphrase: CharSequence,
    ): Result<RecoveryDrillResult> =
        runCatching {
            val payload = decrypt(envelopeJson, passphrase)
            RecoveryDrillResult(
                isSuccessful = true,
                accountCount = payload.accounts.size,
                transactionCount = payload.transactions.size,
                budgetCount = payload.budgets.size,
                goalCount = payload.goals.size,
                schemaVersion = payload.schemaVersion,
                exportedAtEpochMillis = payload.exportedAtEpochMillis,
                message =
                    "Recovery drill verified successfully: ${payload.accounts.size} accounts, " +
                        "${payload.transactions.size} transactions found.",
            )
        }

    private fun deriveKey(
        passphrase: CharSequence,
        salt: ByteArray,
        iterations: Int,
    ): ByteArray {
        val spec = PBEKeySpec(passphrase.toString().toCharArray(), salt, iterations, KEY_BITS)
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        return factory.generateSecret(spec).encoded
    }

    companion object {
        const val ENVELOPE_VERSION = 1
        private const val SALT_BYTES = 32
        private const val IV_BYTES = 12
        private const val KEY_BITS = 256
        private const val GCM_TAG_BITS = 128
        private const val GCM_TAG_BYTES = GCM_TAG_BITS / 8
        private const val KDF_ITERATIONS = 100_000
    }
}
