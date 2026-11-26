package io.paritytech.polkadotapp.tools_backup_impl.domain

import android.os.Build
import androidx.annotation.ChecksSdkIntAtLeast
import io.paritytech.polkadotapp.common.data.time.TimeProvider
import io.paritytech.polkadotapp.tools_backup_api.domain.PasskeyCredentialId
import io.paritytech.polkadotapp.tools_backup_api.domain.PasskeyPresence
import io.paritytech.polkadotapp.tools_backup_api.domain.PasskeyWallet
import io.paritytech.polkadotapp.tools_backup_api.domain.WalletPasskeysService
import io.paritytech.polkadotapp.tools_backup_api.domain.error.PasskeyError
import io.paritytech.polkadotapp.tools_backup_impl.data.passkey.PasskeyConfig
import io.paritytech.polkadotapp.tools_backup_impl.data.passkey.PasskeyCredentials
import io.paritytech.polkadotapp.tools_backup_impl.data.passkey.PasskeyOutput
import javax.inject.Inject
import kotlin.time.ExperimentalTime

private const val WALLET_ENTROPY_SIZE = 16

internal class RealWalletPasskeysService @Inject constructor(
    private val credentials: PasskeyCredentials,
    private val config: PasskeyConfig,
    private val timeProvider: TimeProvider,
) : WalletPasskeysService {
    override fun isAvailable(): Boolean = config.rpId.isNotEmpty()

    @OptIn(ExperimentalTime::class)
    override suspend fun createWalletPasskey(): Result<PasskeyWallet> {
        val createdAt = timeProvider.now()

        return credentials.register(createdAt).map(::toPasskeyWallet)
    }

    override suspend fun recoverWalletFromPasskey(): Result<PasskeyWallet> {
        return credentials.assertPasskey(allowed = null).map(::toPasskeyWallet)
    }

    override suspend fun deriveWalletFromPasskey(id: PasskeyCredentialId): Result<PasskeyWallet> {
        return credentials.assertPasskey(allowed = id).map(::toPasskeyWallet)
    }

    override suspend fun findPasskeySilently(id: PasskeyCredentialId): Result<PasskeyPresence> {
        if (canFindPasskeySilently()) return credentials.findPasskeyPresence(id)

        val sdkVersion = Build.VERSION.SDK_INT
        val cause = IllegalStateException("Silent passkey check needs API 34 or newer, running $sdkVersion")
        return Result.failure(PasskeyError.Unavailable(cause))
    }

    @ChecksSdkIntAtLeast(api = Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    override fun canFindPasskeySilently(): Boolean {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE
    }
}

private fun toPasskeyWallet(output: PasskeyOutput): PasskeyWallet {
    return PasskeyWallet(output.passkeyId, output.prfOutput.copyOf(WALLET_ENTROPY_SIZE))
}
