package io.paritytech.polkadotapp.feature_device_sync_impl.domain.deviceTransfer.request

import io.paritytech.polkadotapp.common.utils.logFailure
import io.paritytech.polkadotapp.common.utils.runCancellableCatching
import io.paritytech.polkadotapp.feature_chats_api.domain.interactors.PendingPaymentsUseCase
import io.paritytech.polkadotapp.feature_device_sync_api.domain.transfer.DeviceTransferRequest
import io.paritytech.polkadotapp.feature_device_sync_api.domain.transfer.DeviceTransferRequestListener
import io.paritytech.polkadotapp.feature_device_sync_api.domain.transfer.DeviceTransferSenderCoordinator
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

class DeviceTransferRequestInteractor @Inject constructor(
    private val requestListener: DeviceTransferRequestListener,
    private val senderCoordinator: DeviceTransferSenderCoordinator,
    private val pendingPaymentsUseCase: PendingPaymentsUseCase,
) {
    fun observePendingRequest(): Flow<DeviceTransferRequest?> = requestListener.observePendingRequest()

    suspend fun hasPendingPayments(): Boolean {
        return runCancellableCatching { pendingPaymentsUseCase.countPendingPayments() }
            .logFailure("Device transfer: failed to count pending payments")
            .map { !it.isEmpty }
            .getOrDefault(false)
    }

    fun confirm(request: DeviceTransferRequest) {
        senderCoordinator.confirm(request)
    }

    fun decline(request: DeviceTransferRequest) {
        senderCoordinator.reject(request)
    }
}
