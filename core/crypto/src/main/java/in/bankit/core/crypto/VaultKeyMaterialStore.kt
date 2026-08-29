package `in`.bankit.core.crypto

interface VaultKeyMaterialStore {
    fun materialStatus(): VaultKeyMaterialStatus

    fun createDatabaseKey(): ByteArray

    fun unlockDatabaseKey(): ByteArray

    fun destroy()
}
