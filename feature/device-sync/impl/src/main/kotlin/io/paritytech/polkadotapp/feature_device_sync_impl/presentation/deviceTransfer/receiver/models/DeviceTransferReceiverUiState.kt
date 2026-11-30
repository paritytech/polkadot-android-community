package io.paritytech.polkadotapp.feature_device_sync_impl.presentation.deviceTransfer.receiver.models

data class DeviceTransferReceiverUiState(
    val screen: DeviceTransferReceiverScreen,
    val oldPhone: DeviceTransferPhoneModel?,
    val offersActivation: Boolean,
    val sheet: DeviceTransferReceiverSheet?,
    val activation: DeviceTransferActivationState,
)

data class DeviceTransferPhoneModel(
    val model: String,
    val operatingSystem: String,
)

sealed interface DeviceTransferReceiverScreen {
    data object Start : DeviceTransferReceiverScreen

    data object ActivePhoneUnknown : DeviceTransferReceiverScreen

    data object Waiting : DeviceTransferReceiverScreen

    data object Connecting : DeviceTransferReceiverScreen

    data class Transferring(val progress: DeviceTransferProgressModel) : DeviceTransferReceiverScreen

    data class Reconnecting(val lastProgress: DeviceTransferProgressModel?) : DeviceTransferReceiverScreen

    data object Finishing : DeviceTransferReceiverScreen

    data object Done : DeviceTransferReceiverScreen

    data object Declined : DeviceTransferReceiverScreen

    data object CancelledOnOldPhone : DeviceTransferReceiverScreen

    data object Failed : DeviceTransferReceiverScreen
}

sealed interface DeviceTransferProgressModel {
    val fraction: Float

    data class Data(override val fraction: Float) : DeviceTransferProgressModel

    data class Files(
        override val fraction: Float,
        val receivedBytes: Long,
        val totalBytes: Long,
    ) : DeviceTransferProgressModel
}

enum class DeviceTransferReceiverSheet {
    CANCEL_TRANSFER,
    ACTIVATE_WITHOUT_TRANSFER,
    ACTIVATE_WITH_UNKNOWN_ACTIVE_PHONE,
}

enum class DeviceTransferActivationState {
    IDLE,
    IN_PROGRESS,
    FAILED,
}
