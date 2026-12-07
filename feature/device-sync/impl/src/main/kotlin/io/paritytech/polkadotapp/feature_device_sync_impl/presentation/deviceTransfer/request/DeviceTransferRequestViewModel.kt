package io.paritytech.polkadotapp.feature_device_sync_impl.presentation.deviceTransfer.request

import dagger.hilt.android.lifecycle.HiltViewModel
import io.paritytech.polkadotapp.common.presentation.notification.AppNotifier
import io.paritytech.polkadotapp.common.presentation.notification.error
import io.paritytech.polkadotapp.common.presentation.resources.ContextManager
import io.paritytech.polkadotapp.common.presentation.screens.BaseViewModel
import io.paritytech.polkadotapp.feature_device_sync_api.domain.transfer.DeviceTransferRequest
import io.paritytech.polkadotapp.feature_device_sync_impl.domain.deviceTransfer.request.DeviceTransferRequestInteractor
import io.paritytech.polkadotapp.feature_device_sync_impl.presentation.deviceTransfer.DeviceTransferRouter
import io.paritytech.polkadotapp.feature_device_sync_impl.presentation.deviceTransfer.receiver.models.DeviceTransferPhoneModel
import io.paritytech.polkadotapp.feature_device_sync_impl.presentation.deviceTransfer.request.models.DeviceTransferRequestUiState
import io.paritytech.polkadotapp.feature_device_sync_impl.presentation.deviceTransfer.sender.DeviceTransferSenderPayload
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject
import io.paritytech.polkadotapp.common.R as RCommon

@HiltViewModel
class DeviceTransferRequestViewModel @Inject constructor(
    private val interactor: DeviceTransferRequestInteractor,
    private val router: DeviceTransferRouter,
    private val appNotifier: AppNotifier,
    private val contextManager: ContextManager,
) : BaseViewModel(), DeviceTransferRequestContract {
    private val closedRequestId = MutableStateFlow<String?>(null)
    private val pendingPaymentsWarningRequestId = MutableStateFlow<String?>(null)

    private val offeredRequest: StateFlow<DeviceTransferRequest?> = combine(
        interactor.observePendingRequest(),
        closedRequestId,
    ) { request, closedId ->
        request?.takeIf { it.requestId != closedId }
    }.stateIn(this, SharingStarted.Eagerly, null)

    override val state: StateFlow<DeviceTransferRequestUiState?> = combine(
        offeredRequest,
        pendingPaymentsWarningRequestId,
    ) { request, warningRequestId ->
        request?.let {
            DeviceTransferRequestUiState(
                newPhone = DeviceTransferPhoneModel(model = it.deviceModel, operatingSystem = it.operatingSystem),
                isPendingPaymentsWarningVisible = it.requestId == warningRequestId,
            )
        }
    }.stateIn(this, SharingStarted.Eagerly, null)

    init {
        launch {
            var previous: DeviceTransferRequest? = null
            offeredRequest.collect { request ->
                val withdrawnRequest = previous.takeIf { request == null }
                if (withdrawnRequest != null && withdrawnRequest.requestId != closedRequestId.value) showRequestWithdrawn()
                previous = request
            }
        }
    }

    override fun onTransferClick() {
        val request = offeredRequest.value ?: return

        launch {
            if (interactor.hasPendingPayments()) {
                pendingPaymentsWarningRequestId.value = request.requestId
            } else {
                confirm(request)
            }
        }
    }

    override fun onTransferAnywayClick() {
        offeredRequest.value?.let(::confirm)
    }

    override fun onDeclineClick() {
        val request = offeredRequest.value ?: return

        closedRequestId.value = request.requestId
        interactor.decline(request)
    }

    override fun onRequestSheetDismissed() {
        offeredRequest.value?.let { closedRequestId.value = it.requestId }
    }

    override fun onPendingPaymentsWarningDismissed() {
        pendingPaymentsWarningRequestId.value = null
    }

    private fun confirm(request: DeviceTransferRequest) {
        if (offeredRequest.value?.requestId != request.requestId) return

        closedRequestId.value = request.requestId
        interactor.confirm(request)
        router.openDeviceTransferSender(
            DeviceTransferSenderPayload(deviceModel = request.deviceModel, operatingSystem = request.operatingSystem),
        )
    }

    private fun showRequestWithdrawn() {
        appNotifier.error(contextManager.applicationContext.getString(RCommon.string.device_transfer_request_withdrawn))
    }
}
