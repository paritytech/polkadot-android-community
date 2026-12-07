package io.paritytech.polkadotapp.feature_device_sync_api.domain.activeInstallation

import io.paritytech.polkadotapp.feature_device_sync_api.domain.transfer.DeviceTransferSenderCoordinator
import io.paritytech.polkadotapp.feature_device_sync_api.domain.transfer.DeviceTransferState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged

interface ActiveInstallationManager {
    val status: StateFlow<InstallationStatus>

    suspend fun activateThisInstallation(): Result<Unit>
}

fun ActiveInstallationManager.isActive(): Boolean = status.value == InstallationStatus.Active

fun ActiveInstallationManager.isActiveAndNotSending(senderCoordinator: DeviceTransferSenderCoordinator): Boolean {
    return isActive() && !senderCoordinator.state.value.isSending()
}

fun ActiveInstallationManager.isReplaced(): Boolean = status.value.isReplaced()

fun InstallationStatus.isReplaced(): Boolean = when (this) {
    is InstallationStatus.Inactive, InstallationStatus.Unreadable -> true
    InstallationStatus.Active, InstallationStatus.Unknown -> false
}

suspend fun ActiveInstallationManager.runWhileActiveAndNotSending(
    senderCoordinator: DeviceTransferSenderCoordinator,
    block: suspend CoroutineScope.() -> Unit,
) {
    combine(status, senderCoordinator.state) { installationStatus, senderState ->
        installationStatus == InstallationStatus.Active && !senderState.isSending()
    }
        .distinctUntilChanged()
        .collectLatest { canRun ->
            if (canRun) coroutineScope { block() }
        }
}

private fun DeviceTransferState.isSending(): Boolean = when (this) {
    DeviceTransferState.Idle, DeviceTransferState.Completed, is DeviceTransferState.Failed -> false
    else -> true
}
