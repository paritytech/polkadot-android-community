package io.paritytech.polkadotapp.feature_device_sync_impl.presentation.deviceTransfer.installationCheck

import dagger.hilt.android.lifecycle.HiltViewModel
import io.paritytech.polkadotapp.common.presentation.screens.BaseViewModel
import io.paritytech.polkadotapp.feature_device_sync_api.domain.activeInstallation.InstallationStatus
import io.paritytech.polkadotapp.feature_device_sync_impl.domain.deviceTransfer.installationCheck.InstallationCheckInteractor
import io.paritytech.polkadotapp.feature_device_sync_impl.presentation.deviceTransfer.DeviceTransferRouter
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class InstallationCheckViewModel @Inject constructor(
    private val interactor: InstallationCheckInteractor,
    private val router: DeviceTransferRouter,
) : BaseViewModel() {
    init {
        launch {
            when (interactor.awaitSettledStatus()) {
                InstallationStatus.Active -> router.openMain()
                is InstallationStatus.Inactive,
                InstallationStatus.Unreadable -> router.openDeviceTransferReceiver()

                InstallationStatus.Unknown -> Unit
            }
        }
    }
}
