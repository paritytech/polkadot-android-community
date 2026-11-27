package io.paritytech.polkadotapp.feature_backup_impl.recover

import dagger.hilt.android.lifecycle.HiltViewModel
import io.paritytech.polkadotapp.common.presentation.screens.BaseViewModel
import io.paritytech.polkadotapp.common.utils.logFailure
import io.paritytech.polkadotapp.feature_backup_api.presentation.RecoverOptionsPayload
import io.paritytech.polkadotapp.feature_backup_impl.BackupRouter
import io.paritytech.polkadotapp.feature_backup_impl.presentation.common.ensureState
import io.paritytech.polkadotapp.feature_backup_impl.recover.RecoverOptionsState.Failed
import io.paritytech.polkadotapp.feature_backup_impl.recover.RecoverOptionsState.Options
import io.paritytech.polkadotapp.feature_backup_impl.recover.RecoverOptionsState.Restoring
import io.paritytech.polkadotapp.feature_backup_impl.recover.domain.RecoverOptionsInteractor
import io.paritytech.polkadotapp.feature_backup_impl.recover.model.RecoverOptionsUiState
import io.paritytech.polkadotapp.tools_passkeys_api.domain.error.PasskeyError
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@HiltViewModel
class RecoverOptionsViewModel @Inject constructor(
    private val router: BackupRouter,
    private val interactor: RecoverOptionsInteractor,
) : BaseViewModel(), RecoverOptionsContract {
    private val options = Options(isPasskeyRestoreAvailable = interactor.isPasskeyRestoreAvailable())

    private val recoverState = MutableStateFlow<RecoverOptionsState>(options)

    override val state: StateFlow<RecoverOptionsUiState> = recoverState
        .map { it.toUiState() }
        .stateIn(this, SharingStarted.Eagerly, recoverState.value.toUiState())

    override fun onRestoreFromPasskey() = recoverState.ensureState<_, Options>(this, loading = { Restoring }) {
        restoreFromPasskey()
    }

    override fun onTryAgain() = recoverState.ensureState<_, Failed>(this, loading = { Restoring }) {
        restoreFromPasskey()
    }

    override fun onOpenScreenLockSettings() {
        if (recoverState.value != Failed(RestoreFailure.NO_SCREEN_LOCK)) return

        router.openScreenLockSettings()
    }

    override fun onImportRecoveryPhrase() {
        if (recoverState.value == Restoring) return

        router.openRecoverMnemonic()
    }

    override fun onBackClick() {
        when (recoverState.value) {
            is Options -> router.back()
            is Failed -> recoverState.value = options
            Restoring -> Unit
        }
    }

    private suspend fun restoreFromPasskey() {
        interactor.restoreFromPasskey()
            .logFailure("Restoring the wallet from a passkey failed")
            .onSuccess {
                router.backWithResult(RecoverOptionsPayload.REQUEST_KEY, RecoverOptionsPayload.Result.RESTORED)
            }
            .onFailure { recoverState.value = stateAfterFailure(it) }
    }

    private fun stateAfterFailure(error: Throwable): RecoverOptionsState {
        if (error == PasskeyError.Cancelled) return options

        return Failed(error.toRestoreFailure())
    }
}
