package io.paritytech.polkadotapp.feature_device_sync_impl.presentation.deviceTransfer.sender.models

import io.paritytech.polkadotapp.feature_device_sync_impl.presentation.deviceTransfer.receiver.models.DeviceTransferPhoneModel

data class DeviceTransferSenderUiState(
    val screen: DeviceTransferSenderScreen,
    val newPhone: DeviceTransferPhoneModel,
    val isCancelConfirmationVisible: Boolean,
)

sealed interface DeviceTransferSenderScreen {
    data object Connecting : DeviceTransferSenderScreen

    data class SendingData(val fraction: Float) : DeviceTransferSenderScreen

    data object SendingFiles : DeviceTransferSenderScreen

    data class Reconnecting(val lastDataFraction: Float?) : DeviceTransferSenderScreen

    data object Finishing : DeviceTransferSenderScreen

    data object CancelledOnNewPhone : DeviceTransferSenderScreen
}
