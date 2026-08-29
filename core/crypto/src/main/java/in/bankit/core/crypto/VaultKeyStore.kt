package `in`.bankit.core.crypto

import android.content.Context
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec

class VaultKeyStore(
    context: Context,
    alias: String = DEFAULT_ALIAS,
) : VaultKeyMaterialStore {
    private val envelopeFile = context.noBackupFilesDir.resolve(ENVELOPE_FILE_NAME)
    private val keyProvider = KeystoreKeyProvider(alias)
    private val secureRandom = SecureRandom()

    override fun materialStatus(): VaultKeyMaterialStatus =
        when {
            envelopeFile.isFile && keyProvider.exists() -> VaultKeyMaterialStatus.READY
            !envelopeFile.exists() && !keyProvider.exists() -> VaultKeyMaterialStatus.EMPTY
            else -> VaultKeyMaterialStatus.INCOMPLETE
        }

    fun isInitialized(): Boolean = materialStatus() == VaultKeyMaterialStatus.READY

    @Throws(Exception::class)
    override fun createDatabaseKey(): ByteArray {
        check(materialStatus() == VaultKeyMaterialStatus.EMPTY) { "Vault key material already exists" }
        val databaseKey = ByteArray(DATABASE_KEY_BYTES).also(secureRandom::nextBytes)
        return try {
            val wrappingKey = keyProvider.create()
            val cipher =
                Cipher.getInstance(CIPHER_TRANSFORMATION).apply {
                    init(Cipher.ENCRYPT_MODE, wrappingKey)
                }
            val ciphertext = cipher.doFinal(databaseKey)
            writeEnvelope(cipher.iv, ciphertext)
            databaseKey
        } catch (error: Exception) {
            android.util.Log.e("Bankit", "VaultKeyStore.createDatabaseKey failed", error)
            databaseKey.fill(0)
            runCatching(::destroy).exceptionOrNull()?.let(error::addSuppressed)
            throw error
        }
    }

    @Throws(Exception::class)
    override fun unlockDatabaseKey(): ByteArray {
        check(isInitialized()) { "Vault key material is missing" }
        val envelope = envelopeFile.readBytes()
        return try {
            require(envelope.size > HEADER_BYTES + GCM_TAG_BYTES) { "Vault key envelope is malformed" }
            require(envelope[0] == ENVELOPE_VERSION) { "Unsupported vault key envelope version" }

            val ivLength = envelope[1].toInt() and 0xff
            require(ivLength in MIN_IV_BYTES..MAX_IV_BYTES) { "Vault key envelope IV is invalid" }
            val ciphertextOffset = HEADER_BYTES + ivLength
            require(envelope.size > ciphertextOffset + GCM_TAG_BYTES) { "Vault key envelope is truncated" }

            val iv = envelope.copyOfRange(HEADER_BYTES, ciphertextOffset)
            val ciphertext = envelope.copyOfRange(ciphertextOffset, envelope.size)
            try {
                val wrappingKey = checkNotNull(keyProvider.get()) { "Vault wrapping key is missing" }
                val cipher =
                    Cipher.getInstance(CIPHER_TRANSFORMATION).apply {
                        init(Cipher.DECRYPT_MODE, wrappingKey, GCMParameterSpec(GCM_TAG_BITS, iv))
                    }
                cipher.doFinal(ciphertext).also {
                    require(it.size == DATABASE_KEY_BYTES) { "Unexpected database key size" }
                }
            } finally {
                iv.fill(0)
                ciphertext.fill(0)
            }
        } catch (error: VaultKeyIntegrityException) {
            android.util.Log.e("Bankit", "VaultKeyStore.unlockDatabaseKey integrity error", error)
            throw error
        } catch (error: Exception) {
            android.util.Log.e("Bankit", "VaultKeyStore.unlockDatabaseKey generic error", error)
            throw VaultKeyIntegrityException(error)
        } finally {
            envelope.fill(0)
        }
    }

    override fun destroy() {
        val temporary = envelopeFile.resolveSibling("${envelopeFile.name}.tmp")
        if (envelopeFile.exists() && !envelopeFile.delete()) {
            error("Unable to delete vault key envelope")
        }
        if (temporary.exists() && !temporary.delete()) {
            error("Unable to delete temporary vault key envelope")
        }
        keyProvider.delete()
    }

    private fun writeEnvelope(
        iv: ByteArray,
        ciphertext: ByteArray,
    ) {
        require(iv.size <= MAX_IV_BYTES)
        val envelope = byteArrayOf(ENVELOPE_VERSION, iv.size.toByte()) + iv + ciphertext
        val temporary = envelopeFile.resolveSibling("${envelopeFile.name}.tmp")
        try {
            temporary.outputStream().use { stream ->
                stream.write(envelope)
                stream.fdSyncIfPossible()
            }
            check(temporary.renameTo(envelopeFile)) { "Unable to commit vault key envelope" }
        } finally {
            envelope.fill(0)
            ciphertext.fill(0)
            if (temporary.exists()) temporary.delete()
        }
    }

    private fun java.io.OutputStream.fdSyncIfPossible() {
        (this as? java.io.FileOutputStream)?.fd?.sync()
    }

    companion object {
        const val DEFAULT_ALIAS = "bankit.vault.wrap.v1"
        private const val ENVELOPE_FILE_NAME = "vault-key-v1.bin"
        private const val DATABASE_KEY_BYTES = 32
        private const val CIPHER_TRANSFORMATION = "AES/GCM/NoPadding"
        private const val GCM_TAG_BITS = 128
        private const val GCM_TAG_BYTES = GCM_TAG_BITS / 8
        private const val HEADER_BYTES = 2
        private const val MIN_IV_BYTES = 12
        private const val MAX_IV_BYTES = 32
        private const val ENVELOPE_VERSION: Byte = 1
    }
}

enum class VaultKeyMaterialStatus {
    EMPTY,
    READY,
    INCOMPLETE,
}

class VaultKeyIntegrityException(
    cause: Throwable,
) : Exception("Vault key envelope authentication failed", cause)
