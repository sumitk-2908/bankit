package `in`.bankit.core.database

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import `in`.bankit.core.crypto.VaultKeyIntegrityException
import `in`.bankit.core.crypto.VaultKeyMaterialStatus
import `in`.bankit.core.crypto.VaultKeyMaterialStore
import `in`.bankit.domain.vault.RecoveryReason
import `in`.bankit.domain.vault.VaultAccessException
import `in`.bankit.domain.vault.VaultInspection
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class AndroidVaultGatewayTest {
    private lateinit var context: Context
    private lateinit var keyStore: FakeVaultKeyMaterialStore
    private lateinit var gateway: AndroidVaultGateway
    private lateinit var databaseFile: File

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.deleteDatabase(EncryptedDatabaseFactory.DATABASE_NAME)
        databaseFile = context.getDatabasePath(EncryptedDatabaseFactory.DATABASE_NAME)
        keyStore = FakeVaultKeyMaterialStore()
        gateway = AndroidVaultGateway(context, keyStore) { CREATED_AT_MILLIS }
    }

    @After
    fun tearDown() {
        runBlocking { gateway.lock() }
        keyStore.destroy()
        context.deleteDatabase(EncryptedDatabaseFactory.DATABASE_NAME)
    }

    @Test
    fun `first launch reports an empty vault`() =
        runBlocking {
            assertEquals(VaultInspection.Empty, gateway.inspect())
        }

    @Test
    fun `create lock and unlock preserves encrypted vault`() =
        runBlocking {
            assertTrue(gateway.create().isSuccess)
            assertEquals(VaultInspection.Ready, gateway.inspect())
            assertTrue(databaseFile.isFile)
            assertArrayEquals(DATABASE_KEY, keyStore.persistedKey)

            gateway.lock()

            assertEquals(VaultInspection.Ready, gateway.inspect())
            assertTrue(gateway.unlock().isSuccess)
        }

    @Test
    fun `missing key material requires recovery without deleting database`() =
        runBlocking {
            assertTrue(gateway.create().isSuccess)
            gateway.lock()
            keyStore.removeMaterial()

            assertEquals(
                VaultInspection.RecoveryRequired(RecoveryReason.KEY_MATERIAL_MISSING),
                gateway.inspect(),
            )
            assertTrue(databaseFile.isFile)
            assertEquals(
                RecoveryReason.KEY_MATERIAL_MISSING,
                (gateway.unlock().exceptionOrNull() as VaultAccessException).reason,
            )
            assertTrue(databaseFile.isFile)
        }

    @Test
    fun `key integrity failure is classified as invalidated key material`() =
        runBlocking {
            assertTrue(gateway.create().isSuccess)
            gateway.lock()
            keyStore.unlockFailure = VaultKeyIntegrityException(IllegalStateException("Envelope modified"))

            val error = gateway.unlock().exceptionOrNull() as VaultAccessException

            assertEquals(RecoveryReason.KEY_INVALIDATED, error.reason)
            assertTrue(databaseFile.isFile)
        }

    @Test
    fun `failed creation removes database artifacts and key material`() =
        runBlocking {
            keyStore.createdKey = ByteArray(INVALID_KEY_BYTES)

            assertTrue(gateway.create().isFailure)

            assertEquals(VaultKeyMaterialStatus.EMPTY, keyStore.materialStatus())
            assertTrue(keyStore.destroyCalled)
            assertFalse(databaseFile.exists())
            assertFalse(databaseFile.resolveSibling("${databaseFile.name}-wal").exists())
            assertFalse(databaseFile.resolveSibling("${databaseFile.name}-shm").exists())
            assertEquals(VaultInspection.Empty, gateway.inspect())
        }

    private class FakeVaultKeyMaterialStore : VaultKeyMaterialStore {
        var createdKey: ByteArray = DATABASE_KEY.copyOf()
        var persistedKey: ByteArray? = null
            private set
        var unlockFailure: Exception? = null
        var destroyCalled = false
            private set

        override fun materialStatus(): VaultKeyMaterialStatus =
            if (persistedKey == null) VaultKeyMaterialStatus.EMPTY else VaultKeyMaterialStatus.READY

        override fun createDatabaseKey(): ByteArray {
            check(materialStatus() == VaultKeyMaterialStatus.EMPTY)
            persistedKey = createdKey.copyOf()
            return createdKey.copyOf()
        }

        override fun unlockDatabaseKey(): ByteArray {
            unlockFailure?.let { throw it }
            return checkNotNull(persistedKey).copyOf()
        }

        override fun destroy() {
            destroyCalled = true
            persistedKey?.fill(0)
            persistedKey = null
        }

        fun removeMaterial() {
            persistedKey?.fill(0)
            persistedKey = null
        }
    }

    private companion object {
        val DATABASE_KEY = ByteArray(32) { index -> (index + 1).toByte() }
        const val INVALID_KEY_BYTES = 31
        const val CREATED_AT_MILLIS = 1_725_000_000_000L
    }
}
