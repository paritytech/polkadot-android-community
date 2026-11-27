package io.paritytech.polkadotapp.feature_device_sync_impl.domain.deviceTransfer.receiver

import io.paritytech.polkadotapp.feature_device_sync_api.domain.activeInstallation.ActiveInstallation
import io.paritytech.polkadotapp.feature_device_sync_api.domain.activeInstallation.ActiveInstallationManager
import io.paritytech.polkadotapp.feature_device_sync_api.domain.activeInstallation.InstallationStatus
import io.paritytech.polkadotapp.feature_device_sync_api.domain.transfer.DeviceTransferReceiverCoordinator
import io.paritytech.polkadotapp.feature_device_sync_api.domain.transfer.DeviceTransferState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import javax.inject.Inject

class DeviceTransferReceiverInteractor @Inject constructor(
    private val receiverCoordinator: DeviceTransferReceiverCoordinator,
    private val activeInstallationManager: ActiveInstallationManager,
) {
    fun observeTransferState(): Flow<DeviceTransferState> = receiverCoordinator.state

    fun observeOldPhone(): Flow<ActiveInstallation?> {
        return activeInstallationManager.status
            .map { status -> (status as? InstallationStatus.Inactive)?.activeInstallation }
            .distinctUntilChanged()
    }

    fun startTransfer() {
        receiverCoordinator.start()
    }

    fun cancelTransfer() {
        receiverCoordinator.cancel()
    }

    suspend fun activateWithoutTransfer(): Result<Unit> {
        return receiverCoordinator.activateWithoutTransfer()
    }
}
