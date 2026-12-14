package io.paritytech.polkadotapp.feature_device_sync_impl.presentation.deviceTransfer.sender

import androidx.lifecycle.SavedStateHandle
import dagger.hilt.android.lifecycle.HiltViewModel
import io.paritytech.polkadotapp.common.presentation.notification.AppNotifier
import io.paritytech.polkadotapp.common.presentation.notification.error
import io.paritytech.polkadotapp.common.presentation.resources.ContextManager
import io.paritytech.polkadotapp.common.presentation.screens.BaseViewModel
import io.paritytech.polkadotapp.feature_device_sync_api.domain.transfer.DeviceTransferFailure
import io.paritytech.polkadotapp.feature_device_sync_api.domain.transfer.DeviceTransferState
import io.paritytech.polkadotapp.feature_device_sync_api.presentation.DeviceTransferRouter
import io.paritytech.polkadotapp.feature_device_sync_api.presentation.DeviceTransferSenderPayload
import io.paritytech.polkadotapp.feature_device_sync_impl.domain.deviceTransfer.sender.DeviceTransferSenderInteractor
import io.paritytech.polkadotapp.feature_device_sync_impl.presentation.deviceTransfer.receiver.models.DeviceTransferPhoneModel
import io.paritytech.polkadotapp.feature_device_sync_impl.presentation.deviceTransfer.sender.models.DeviceTransferSenderScreen
import io.paritytech.polkadotapp.feature_device_sync_impl.presentation.deviceTransfer.sender.models.DeviceTransferSenderUiState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.scan
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject
import io.paritytech.polkadotapp.common.R as RCommon

@HiltViewModel
class DeviceTransferSenderViewModel @Inject constructor(
    private val interactor: DeviceTransferSenderInteractor,
    private val router: DeviceTransferRouter,
    private val appNotifier: AppNotifier,
    private val contextManager: ContextManager,
    savedStateHandle: SavedStateHandle,
) : BaseViewModel(), DeviceTransferSenderContract {
    private val payload: DeviceTransferSenderPayload = savedStateHandle.getPayload()
    private val newPhone = DeviceTransferPhoneModel(model = payload.deviceModel, operatingSystem = payload.operatingSystem)
    private val isCancelConfirmationRequested = MutableStateFlow(false)

    private val screen: StateFlow<DeviceTransferSenderScreen> = interactor.observeTransferState()
        .scan<DeviceTransferState, DeviceTransferSenderScreen>(DeviceTransferSenderScreen.Connecting) { previous, transferState ->
            transferState.toScreen(previous)
        }
        .stateIn(this, SharingStarted.Eagerly, DeviceTransferSenderScreen.Connecting)

    override val state: StateFlow<DeviceTransferSenderUiState> = combine(
        screen,
        isCancelConfirmationRequested,
    ) { screen, isCancelConfirmationRequested ->
        DeviceTransferSenderUiState(
            screen = screen,
            newPhone = newPhone,
            isCancelConfirmationVisible = isCancelConfirmationRequested && screen.isTransferring(),
        )
    }.stateIn(
        this,
        SharingStarted.Eagerly,
        DeviceTransferSenderUiState(
            screen = DeviceTransferSenderScreen.Connecting,
            newPhone = newPhone,
            isCancelConfirmationVisible = false,
        ),
    )

    init {
        launch {
            interactor.observeTransferState().collectLatest(::closeWhenTransferEnds)
        }
    }

    override fun onCancelClick() {
        if (screen.value.isTransferring()) {
            isCancelConfirmationRequested.value = true
        } else {
            interactor.cancelTransfer()
        }
    }

    override fun onCancelTransferConfirmed() {
        isCancelConfirmationRequested.value = false
        if (screen.value.isTransferring()) interactor.cancelTransfer()
    }

    override fun onCancelConfirmationDismissed() {
        isCancelConfirmationRequested.value = false
    }

    override fun onBackToChatsClick() {
        router.openMain()
    }

    override fun onBackClick() {
        when (screen.value) {
            DeviceTransferSenderScreen.Connecting,
            is DeviceTransferSenderScreen.SendingData,
            DeviceTransferSenderScreen.SendingFiles,
            is DeviceTransferSenderScreen.Reconnecting -> onCancelClick()

            DeviceTransferSenderScreen.Finishing -> Unit
            DeviceTransferSenderScreen.CancelledOnNewPhone -> router.openMain()
        }
    }

    private suspend fun closeWhenTransferEnds(transferState: DeviceTransferState) {
        when (transferState) {
            DeviceTransferState.Idle -> router.openMain()

            DeviceTransferState.Completed -> {
                val isHandedOver = interactor.awaitHandOver()
                if (!isHandedOver) router.openMain()
            }

            is DeviceTransferState.Failed -> when (transferState.reason) {
                DeviceTransferFailure.CANCELLED_BY_PEER -> Unit
                DeviceTransferFailure.CANCELLED -> router.openMain()
                else -> {
                    appNotifier.error(contextManager.applicationContext.getString(RCommon.string.device_transfer_sender_failed))
                    router.openMain()
                }
            }

            else -> Unit
        }
    }

    private fun DeviceTransferState.toScreen(previous: DeviceTransferSenderScreen): DeviceTransferSenderScreen = when (this) {
        DeviceTransferState.Idle,
        DeviceTransferState.WaitingForSender,
        DeviceTransferState.Connecting,
        DeviceTransferState.Transferring -> DeviceTransferSenderScreen.Connecting

        is DeviceTransferState.Syncing -> if (appliedChanges < totalChanges) {
            DeviceTransferSenderScreen.SendingData(appliedChanges.toFloat() / totalChanges)
        } else {
            DeviceTransferSenderScreen.SendingFiles
        }

        is DeviceTransferState.Files -> DeviceTransferSenderScreen.SendingFiles
        DeviceTransferState.Reconnecting -> DeviceTransferSenderScreen.Reconnecting(previous.lastDataFraction())
        DeviceTransferState.Finalizing,
        DeviceTransferState.Completed -> DeviceTransferSenderScreen.Finishing

        is DeviceTransferState.Failed -> if (reason == DeviceTransferFailure.CANCELLED_BY_PEER) {
            DeviceTransferSenderScreen.CancelledOnNewPhone
        } else {
            DeviceTransferSenderScreen.Finishing
        }
    }

    private fun DeviceTransferSenderScreen.lastDataFraction(): Float? = when (this) {
        is DeviceTransferSenderScreen.SendingData -> fraction
        is DeviceTransferSenderScreen.Reconnecting -> lastDataFraction
        DeviceTransferSenderScreen.SendingFiles -> null
        DeviceTransferSenderScreen.Connecting,
        DeviceTransferSenderScreen.Finishing,
        DeviceTransferSenderScreen.CancelledOnNewPhone -> 0f
    }

    private fun DeviceTransferSenderScreen.isTransferring(): Boolean = when (this) {
        is DeviceTransferSenderScreen.SendingData,
        DeviceTransferSenderScreen.SendingFiles,
        is DeviceTransferSenderScreen.Reconnecting -> true

        DeviceTransferSenderScreen.Connecting,
        DeviceTransferSenderScreen.Finishing,
        DeviceTransferSenderScreen.CancelledOnNewPhone -> false
    }
}
