package io.paritytech.polkadotapp.feature_usernames_impl.domain.claimUnavailable

import io.paritytech.polkadotapp.feature_account_api.data.repository.AccountRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject

class ClaimUnavailableInteractor @Inject constructor(
    private val accountRepository: AccountRepository,
) {
    fun observeCanRecoverWallet(): Flow<Boolean> {
        return accountRepository.areAccountsInitializedFlow().map { walletExists -> !walletExists }
    }
}
