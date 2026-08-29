package `in`.bankit.app

import android.app.Application
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import `in`.bankit.core.crypto.VaultKeyStore
import `in`.bankit.core.database.AndroidVaultGateway
import `in`.bankit.domain.vault.VaultController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class BankitApplication :
    Application(),
    DefaultLifecycleObserver {
    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val vaultGateway: AndroidVaultGateway by lazy {
        AndroidVaultGateway(
            context = this,
            keyStore = VaultKeyStore(this),
        )
    }

    val vaultController: VaultController by lazy {
        VaultController(vaultGateway)
    }

    override fun onCreate() {
        super<Application>.onCreate()
        try {
            System.loadLibrary("sqlcipher")
        } catch (_: UnsatisfiedLinkError) {
            // Ignore in tests where native binary is not bundled
        }
        ProcessLifecycleOwner.get().lifecycle.addObserver(this)
    }

    override fun onStop(owner: LifecycleOwner) {
        applicationScope.launch { vaultController.lock() }
    }
}
