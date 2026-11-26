package io.paritytech.polkadotapp.feature_backup_impl.presentation.createWallet

import android.os.Bundle
import android.view.View
import androidx.compose.runtime.Composable
import androidx.fragment.app.viewModels
import dagger.hilt.android.AndroidEntryPoint
import io.paritytech.polkadotapp.common.presentation.screens.BaseComposeFragment
import io.paritytech.polkadotapp.feature_backup_api.presentation.CreateWalletPayload
import io.paritytech.polkadotapp.feature_backup_api.presentation.CreateWalletResult
import io.paritytech.polkadotapp.feature_backup_impl.presentation.createWallet.compose.CreateWalletScreen

@AndroidEntryPoint
class CreateWalletFragment : BaseComposeFragment<CreateWalletViewModel>() {
    override val viewModel: CreateWalletViewModel by viewModels()

    @Composable
    override fun Screen() {
        CreateWalletScreen(viewModel)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        observeResult<CreateWalletResult>(CreateWalletPayload.REQUEST_KEY) { result ->
            when (result) {
                CreateWalletResult.CREATED -> viewModel.onWalletCreatedWithPhrase()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.onScreenResumed()
    }
}
