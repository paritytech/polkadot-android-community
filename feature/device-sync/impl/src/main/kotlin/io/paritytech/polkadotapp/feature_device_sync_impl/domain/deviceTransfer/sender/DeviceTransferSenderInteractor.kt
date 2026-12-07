package io.paritytech.polkadotapp.feature_device_sync_impl.domain.deviceTransfer.sender

import io.paritytech.polkadotapp.feature_device_sync_api.domain.activeInstallation.ActiveInstallationManager
import io.paritytech.polkadotapp.feature_device_sync_api.domain.activeInstallation.InstallationStatus
import io.paritytech.polkadotapp.feature_device_sync_api.domain.transfer.DeviceTransferSenderCoordinator
import io.paritytech.polkadotapp.feature_device_sync_api.domain.transfer.DeviceTransferState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject
import kotlin.time.Duration.Companion.seconds

class DeviceTransferSenderInteractor @Inject constructor(
    private val senderCoordinator: DeviceTransferSenderCoordinator,
    private val activeInstallationManager: ActiveInstallationManager,
) {
    private companion object {
        val HAND_OVER_TIMEOUT = 120.seconds
    }

    fun observeTransferState(): Flow<DeviceTransferState> = senderCoordinator.state

    fun cancelTransfer() {
        senderCoordinator.cancel()
    }

    suspend fun awaitHandOver(): Boolean {
        val replacedStatus = withTimeoutOrNull(HAND_OVER_TIMEOUT) {
            activeInstallationManager.status.first { it != InstallationStatus.Unknown && it != InstallationStatus.Active }
        }
        return replacedStatus != null
    }
}
