package io.paritytech.polkadotapp.tools_backup_impl.domain

import io.paritytech.polkadotapp.common.data.time.TimeProvider
import io.paritytech.polkadotapp.common.utils.blake2b256
import io.paritytech.polkadotapp.tools_backup_api.domain.PasskeyPresence
import io.paritytech.polkadotapp.tools_backup_api.domain.PasskeyWallet
import io.paritytech.polkadotapp.tools_backup_api.domain.WalletPasskeysService
import io.paritytech.polkadotapp.tools_passkeys_api.domain.PasskeyId
import io.paritytech.polkadotapp.tools_passkeys_api.domain.PasskeysService
import io.paritytech.polkadotapp.tools_passkeys_api.domain.PrfPasskey
import javax.inject.Inject
import kotlin.time.ExperimentalTime

private const val WALLET_ENTROPY_SIZE = 16
private const val WALLET_PRF_SALT_LABEL = "polkadot-app/wallet-entropy/v1"
private const val WALLET_PASSKEY_NAME_PREFIX = "Polkadot App wallet · "

internal class RealWalletPasskeysService @Inject constructor(
    private val passkeysService: PasskeysService,
    private val timeProvider: TimeProvider,
) : WalletPasskeysService {
    private val walletPrfSalt = WALLET_PRF_SALT_LABEL.encodeToByteArray().blake2b256()

    override fun isAvailable(): Boolean = passkeysService.isAvailable()

    @OptIn(ExperimentalTime::class)
    override suspend fun createWalletPasskey(): Result<PasskeyWallet> {
        val createdAt = timeProvider.now()
        val name = WALLET_PASSKEY_NAME_PREFIX + formatPasskeyDate(createdAt)

        return passkeysService.registerPrfPasskey(name, walletPrfSalt).map(::toPasskeyWallet)
    }

    override suspend fun recoverWalletFromPasskey(): Result<PasskeyWallet> {
        return passkeysService.getPrfPasskey(allowedId = null, walletPrfSalt).map(::toPasskeyWallet)
    }

    override suspend fun deriveWalletFromPasskey(id: PasskeyId): Result<PasskeyWallet> {
        return passkeysService.getPrfPasskey(allowedId = id, walletPrfSalt).map(::toPasskeyWallet)
    }

    override suspend fun findPasskeySilently(id: PasskeyId): Result<PasskeyPresence> {
        return passkeysService.checkPrfPasskeyExists(id).map(::toPasskeyPresence)
    }

    override fun canFindPasskeySilently(): Boolean = passkeysService.canCheckPrfPasskeyExists()
}

private fun toPasskeyWallet(passkey: PrfPasskey): PasskeyWallet {
    return PasskeyWallet(passkey.id, passkey.prfOutput.copyOf(WALLET_ENTROPY_SIZE))
}

private fun toPasskeyPresence(exists: Boolean): PasskeyPresence {
    return if (exists) PasskeyPresence.FOUND else PasskeyPresence.MISSING
}
