package io.paritytech.polkadotapp.feature_backup_impl.presentation.createWallet

import dagger.hilt.android.lifecycle.HiltViewModel
import io.paritytech.polkadotapp.common.presentation.screens.BaseViewModel
import io.paritytech.polkadotapp.common.utils.logFailure
import io.paritytech.polkadotapp.feature_backup_api.presentation.CreateWalletPayload
import io.paritytech.polkadotapp.feature_backup_impl.BackupRouter
import io.paritytech.polkadotapp.feature_backup_impl.domain.createWallet.CreateWalletInteractor
import io.paritytech.polkadotapp.feature_backup_impl.presentation.common.ensureState
import io.paritytech.polkadotapp.feature_backup_impl.presentation.createWallet.CreateWalletState.CanCreatePasskey
import io.paritytech.polkadotapp.feature_backup_impl.presentation.createWallet.CreateWalletState.CreatingPasskey
import io.paritytech.polkadotapp.feature_backup_impl.presentation.createWallet.CreateWalletState.Finishing
import io.paritytech.polkadotapp.feature_backup_impl.presentation.createWallet.CreateWalletState.Intro
import io.paritytech.polkadotapp.feature_backup_impl.presentation.createWallet.CreateWalletState.PasskeyFailed
import io.paritytech.polkadotapp.feature_backup_impl.presentation.createWallet.model.CreateWalletUiState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@HiltViewModel
class CreateWalletViewModel @Inject constructor(
    private val interactor: CreateWalletInteractor,
    private val router: BackupRouter,
) : BaseViewModel(), CreateWalletContract {
    private val walletState = MutableStateFlow<CreateWalletState>(Intro)

    override val state: StateFlow<CreateWalletUiState> = walletState
        .map { it.toUiState() }
        .stateIn(this, SharingStarted.Eagerly, walletState.value.toUiState())

    override fun onCreatePasskey() {
        val current = walletState.value as? CanCreatePasskey ?: return
        if (!interactor.isScreenLockSet()) {
            walletState.compareAndSet(current, PasskeyFailed.NoScreenLock)
            return
        }

        walletState.ensureState<_, CanCreatePasskey>(this, loading = { CreatingPasskey }) { createPasskeyWallet() }
    }

    override fun onOpenScreenLockSettings() {
        if (walletState.value != PasskeyFailed.NoScreenLock) return

        router.openScreenLockSettings()
    }

    fun onScreenResumed() {
        if (walletState.value != PasskeyFailed.NoScreenLock || !interactor.isScreenLockSet()) return

        onCreatePasskey()
    }

    // The failure stays, so Back from the phrase screen shows it again.
    override fun onUsePhrase() {
        if (walletState.value !is PasskeyFailed) return

        router.openWriteDownPhrase()
    }

    fun onWalletCreatedWithPhrase() {
        finish()
    }

    override fun onBackClick() {
        if (walletState.value.isBusy()) return

        router.back()
    }

    private suspend fun createPasskeyWallet() {
        interactor.createPasskeyWallet()
            .logFailure("Creating the passkey wallet failed")
            .onSuccess { finish() }
            .onFailure { walletState.value = it.toPasskeyFailed() }
    }

    private fun finish() {
        walletState.value = Finishing
        router.backWithResult(CreateWalletPayload.REQUEST_KEY, CreateWalletPayload.Result.CREATED)
    }
}
