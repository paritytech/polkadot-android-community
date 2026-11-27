package io.paritytech.polkadotapp.feature_settings_impl.presentation.backup.mnemonic

import dagger.hilt.android.lifecycle.HiltViewModel
import io.novasama.substrate_sdk_android.encrypt.mnemonic.Mnemonic
import io.paritytech.polkadotapp.common.presentation.screens.BaseViewModel
import io.paritytech.polkadotapp.common.utils.flowOf
import io.paritytech.polkadotapp.common.utils.stateInBackground
import io.paritytech.polkadotapp.design.components.mnemonic.model.Word
import io.paritytech.polkadotapp.design.components.mnemonic.model.toWordList
import io.paritytech.polkadotapp.feature_backup_api.mnemonic.model.ConfirmMnemonicPayload
import io.paritytech.polkadotapp.feature_backup_api.mnemonic.model.parcel.toParcelable
import io.paritytech.polkadotapp.feature_settings_impl.SettingsRouter
import io.paritytech.polkadotapp.feature_settings_impl.domain.interactors.MnemonicRevealInteractor
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@HiltViewModel
class MnemonicRevealViewModel @Inject constructor(
    private val router: SettingsRouter,
    private val interactor: MnemonicRevealInteractor
) : BaseViewModel() {
    private val mnemonic: StateFlow<Mnemonic?> = flowOf { interactor.getMnemonic() }
        .stateInBackground(SharingStarted.Eagerly, null)

    val words: StateFlow<ImmutableList<Word>> = mnemonic
        .map { it?.wordList.orEmpty().toWordList().toImmutableList() }
        .stateIn(this, SharingStarted.Eagerly, persistentListOf())

    val isMnemonicHidden: StateFlow<Boolean>
        field = MutableStateFlow(true)

    val isWrittenDownActionVisible: StateFlow<Boolean> = interactor.observeIsFirstTimePhraseConfirmationRelevant()
        .stateIn(this, SharingStarted.Eagerly, false)

    fun back() {
        router.back()
    }

    fun revealMnemonic() {
        isMnemonicHidden.value = false
    }

    fun onWrittenDown() {
        val shownMnemonic = mnemonic.value ?: return
        if (isMnemonicHidden.value) return

        val payload = ConfirmMnemonicPayload(shownMnemonic.toParcelable(), ConfirmMnemonicPayload.Purpose.CONFIRM_BACKUP)
        router.openConfirmMnemonic(payload)
    }
}
