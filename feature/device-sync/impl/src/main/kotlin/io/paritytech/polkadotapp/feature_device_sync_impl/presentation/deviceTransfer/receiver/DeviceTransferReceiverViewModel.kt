package io.paritytech.polkadotapp.feature_device_sync_impl.presentation.deviceTransfer.receiver

import dagger.hilt.android.lifecycle.HiltViewModel
import io.paritytech.polkadotapp.common.presentation.screens.BaseViewModel
import io.paritytech.polkadotapp.common.utils.logFailure
import io.paritytech.polkadotapp.feature_device_sync_api.domain.activeInstallation.InstallationStatus
import io.paritytech.polkadotapp.feature_device_sync_api.domain.transfer.DeviceTransferFailure
import io.paritytech.polkadotapp.feature_device_sync_api.domain.transfer.DeviceTransferState
import io.paritytech.polkadotapp.feature_device_sync_impl.domain.deviceTransfer.receiver.DeviceTransferReceiverInteractor
import io.paritytech.polkadotapp.feature_device_sync_impl.presentation.deviceTransfer.DeviceTransferRouter
import io.paritytech.polkadotapp.feature_device_sync_impl.presentation.deviceTransfer.receiver.models.DeviceTransferActivationState
import io.paritytech.polkadotapp.feature_device_sync_impl.presentation.deviceTransfer.receiver.models.DeviceTransferPhoneModel
import io.paritytech.polkadotapp.feature_device_sync_impl.presentation.deviceTransfer.receiver.models.DeviceTransferProgressModel
import io.paritytech.polkadotapp.feature_device_sync_impl.presentation.deviceTransfer.receiver.models.DeviceTransferReceiverScreen
import io.paritytech.polkadotapp.feature_device_sync_impl.presentation.deviceTransfer.receiver.models.DeviceTransferReceiverSheet
import io.paritytech.polkadotapp.feature_device_sync_impl.presentation.deviceTransfer.receiver.models.DeviceTransferReceiverUiState
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.scan
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.launch
import javax.inject.Inject
import kotlin.time.Duration.Companion.seconds

@HiltViewModel
class DeviceTransferReceiverViewModel @Inject constructor(
    private val interactor: DeviceTransferReceiverInteractor,
    private val router: DeviceTransferRouter,
) : BaseViewModel(), DeviceTransferReceiverContract {
    private companion object {
        val OLD_PHONE_ANSWER_DELAY = 5.seconds
    }

    private val sheet = MutableStateFlow<DeviceTransferReceiverSheet?>(null)
    private val activation = MutableStateFlow(DeviceTransferActivationState.IDLE)

    private val screen: StateFlow<DeviceTransferReceiverScreen> = interactor.observeTransferState()
        .scan<DeviceTransferState, DeviceTransferReceiverScreen>(DeviceTransferReceiverScreen.Start) { previous, transferState ->
            transferState.toScreen(previous)
        }
        .stateIn(this, SharingStarted.Eagerly, DeviceTransferReceiverScreen.Start)

    @OptIn(ExperimentalCoroutinesApi::class)
    private val isOldPhoneSilent = screen
        .map { it == DeviceTransferReceiverScreen.Waiting }
        .distinctUntilChanged()
        .transformLatest { isWaiting ->
            emit(false)
            if (isWaiting) {
                delay(OLD_PHONE_ANSWER_DELAY)
                emit(true)
            }
        }

    override val state: StateFlow<DeviceTransferReceiverUiState> = combine(
        screen,
        interactor.observeInstallationStatus(),
        isOldPhoneSilent,
        sheet,
        activation,
    ) { transferScreen, installationStatus, isOldPhoneSilent, sheet, activation ->
        val screen = transferScreen.withInstallationStatus(installationStatus)
        val oldPhone = (installationStatus as? InstallationStatus.Inactive)?.activeInstallation

        DeviceTransferReceiverUiState(
            screen = screen,
            oldPhone = oldPhone?.let { DeviceTransferPhoneModel(model = it.deviceModel, operatingSystem = it.operatingSystem) },
            offersActivation = screen.offersActivation() || (screen == DeviceTransferReceiverScreen.Waiting && isOldPhoneSilent),
            sheet = sheet,
            activation = activation,
        )
    }.stateIn(
        this,
        SharingStarted.Eagerly,
        DeviceTransferReceiverUiState(
            screen = DeviceTransferReceiverScreen.Start,
            oldPhone = null,
            offersActivation = false,
            sheet = null,
            activation = DeviceTransferActivationState.IDLE,
        ),
    )

    override fun onTransferClick() {
        interactor.startTransfer()
    }

    override fun onCancelClick() {
        if (state.value.screen.isTransferring()) {
            sheet.value = DeviceTransferReceiverSheet.CANCEL_TRANSFER
        } else {
            interactor.cancelTransfer()
        }
    }

    override fun onCancelTransferConfirmed() {
        sheet.value = null
        if (state.value.screen.isTransferring()) interactor.cancelTransfer()
    }

    override fun onNoAccessClick() {
        sheet.value = DeviceTransferReceiverSheet.ACTIVATE_WITHOUT_TRANSFER
    }

    override fun onMakeThisPhoneActiveClick() {
        sheet.value = DeviceTransferReceiverSheet.ACTIVATE_WITH_UNKNOWN_ACTIVE_PHONE
    }

    override fun onActivationConfirmed() {
        if (activation.value == DeviceTransferActivationState.IN_PROGRESS || !state.value.offersActivation) return

        activation.value = DeviceTransferActivationState.IN_PROGRESS
        launch {
            interactor.activateWithoutTransfer()
                .logFailure("Device transfer: activation without a transfer failed")
                .onSuccess { router.openMain() }
                .onFailure {
                    sheet.value = null
                    activation.value = DeviceTransferActivationState.FAILED
                }
        }
    }

    override fun onSheetDismissed() {
        if (activation.value != DeviceTransferActivationState.IN_PROGRESS) sheet.value = null
    }

    override fun onActivationErrorDismissed() {
        activation.value = DeviceTransferActivationState.IDLE
    }

    override fun onContinueClick() {
        router.openMain()
    }

    override fun onBackClick() {
        when (state.value.screen) {
            DeviceTransferReceiverScreen.Waiting,
            DeviceTransferReceiverScreen.Connecting,
            is DeviceTransferReceiverScreen.Transferring,
            is DeviceTransferReceiverScreen.Reconnecting -> onCancelClick()

            else -> router.back()
        }
    }

    private fun DeviceTransferState.toScreen(previous: DeviceTransferReceiverScreen): DeviceTransferReceiverScreen = when (this) {
        DeviceTransferState.Idle -> DeviceTransferReceiverScreen.Start
        DeviceTransferState.WaitingForSender -> DeviceTransferReceiverScreen.Waiting
        DeviceTransferState.Connecting,
        DeviceTransferState.Transferring -> DeviceTransferReceiverScreen.Connecting

        DeviceTransferState.Reconnecting -> DeviceTransferReceiverScreen.Reconnecting(previous.lastProgress())
        is DeviceTransferState.Syncing -> DeviceTransferReceiverScreen.Transferring(
            DeviceTransferProgressModel.Data(fraction(appliedChanges.toLong(), totalChanges.toLong())),
        )

        is DeviceTransferState.Files -> DeviceTransferReceiverScreen.Transferring(
            DeviceTransferProgressModel.Files(
                fraction = fraction(receivedBytes.inWholeBytes, totalBytes.inWholeBytes),
                receivedBytes = receivedBytes.inWholeBytes,
                totalBytes = totalBytes.inWholeBytes,
            ),
        )

        DeviceTransferState.Finalizing -> DeviceTransferReceiverScreen.Finishing
        DeviceTransferState.Completed -> DeviceTransferReceiverScreen.Done
        is DeviceTransferState.Failed -> reason.toScreen()
    }

    private fun DeviceTransferFailure.toScreen(): DeviceTransferReceiverScreen = when (this) {
        DeviceTransferFailure.CANCELLED -> DeviceTransferReceiverScreen.Start
        DeviceTransferFailure.REJECTED -> DeviceTransferReceiverScreen.Declined
        DeviceTransferFailure.CANCELLED_BY_PEER -> DeviceTransferReceiverScreen.CancelledOnOldPhone
        DeviceTransferFailure.EXPIRED,
        DeviceTransferFailure.ABORTED,
        DeviceTransferFailure.TIMED_OUT,
        DeviceTransferFailure.FAILED -> DeviceTransferReceiverScreen.Failed
    }

    private fun DeviceTransferReceiverScreen.withInstallationStatus(status: InstallationStatus): DeviceTransferReceiverScreen {
        val isReplacedAfterTransfer = this == DeviceTransferReceiverScreen.Done && status != InstallationStatus.Active
        val screen = if (isReplacedAfterTransfer) DeviceTransferReceiverScreen.Start else this
        val isActivePhoneUnknown = screen == DeviceTransferReceiverScreen.Start && status == InstallationStatus.Unreadable
        return if (isActivePhoneUnknown) DeviceTransferReceiverScreen.ActivePhoneUnknown else screen
    }

    private fun DeviceTransferReceiverScreen.lastProgress(): DeviceTransferProgressModel? = when (this) {
        is DeviceTransferReceiverScreen.Transferring -> progress
        is DeviceTransferReceiverScreen.Reconnecting -> lastProgress
        else -> null
    }

    private fun DeviceTransferReceiverScreen.isTransferring(): Boolean {
        return this is DeviceTransferReceiverScreen.Transferring || this is DeviceTransferReceiverScreen.Reconnecting
    }

    private fun DeviceTransferReceiverScreen.offersActivation(): Boolean {
        return this == DeviceTransferReceiverScreen.ActivePhoneUnknown ||
            this == DeviceTransferReceiverScreen.Declined ||
            this == DeviceTransferReceiverScreen.CancelledOnOldPhone ||
            this == DeviceTransferReceiverScreen.Failed
    }

    private fun fraction(part: Long, whole: Long): Float {
        return if (whole > 0) (part.toFloat() / whole).coerceAtMost(1f) else 1f
    }
}
