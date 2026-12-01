package io.paritytech.polkadotapp.feature_backup_impl.mnemonic.confirm

import androidx.compose.runtime.Composable
import androidx.fragment.app.viewModels
import dagger.hilt.android.AndroidEntryPoint
import io.paritytech.polkadotapp.common.presentation.screens.BaseComposeFragment
import io.paritytech.polkadotapp.common.utils.toPayloadBundle
import io.paritytech.polkadotapp.design.utils.ScreenCaptureProtectionEffect
import io.paritytech.polkadotapp.design.utils.SensitiveScreenEffect
import io.paritytech.polkadotapp.feature_backup_api.mnemonic.model.ConfirmMnemonicPayload
import io.paritytech.polkadotapp.feature_backup_impl.mnemonic.confirm.compose.ConfirmMnemonicScreen

@AndroidEntryPoint
class ConfirmMnemonicFragment : BaseComposeFragment<ConfirmMnemonicViewModel>() {
    override val viewModel: ConfirmMnemonicViewModel by viewModels()

    @Composable
    override fun Screen() {
        SensitiveScreenEffect()
        ScreenCaptureProtectionEffect()
        ConfirmMnemonicScreen(viewModel)
    }

    companion object {
        fun createBundle(payload: ConfirmMnemonicPayload) = payload.toPayloadBundle()
    }
}
