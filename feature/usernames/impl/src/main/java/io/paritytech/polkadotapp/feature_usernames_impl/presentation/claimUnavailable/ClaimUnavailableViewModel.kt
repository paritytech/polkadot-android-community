package io.paritytech.polkadotapp.feature_usernames_impl.presentation.claimUnavailable

import dagger.hilt.android.lifecycle.HiltViewModel
import io.paritytech.polkadotapp.common.presentation.screens.BaseViewModel
import io.paritytech.polkadotapp.feature_usernames_impl.domain.claimUnavailable.ClaimUnavailableInteractor
import io.paritytech.polkadotapp.feature_usernames_impl.presentation.UsernamesRouter
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@HiltViewModel
class ClaimUnavailableViewModel @Inject constructor(
    interactor: ClaimUnavailableInteractor,
    private val router: UsernamesRouter
) : BaseViewModel() {
    val showRecoverOption: StateFlow<Boolean> = interactor.observeCanRecoverWallet()
        .stateIn(this, SharingStarted.Eagerly, false)

    fun onRecoverClicked() {
        router.openRecoverOptionsFromClaimUnavailable()
    }

    fun backPressed() {
        router.back()
    }
}
