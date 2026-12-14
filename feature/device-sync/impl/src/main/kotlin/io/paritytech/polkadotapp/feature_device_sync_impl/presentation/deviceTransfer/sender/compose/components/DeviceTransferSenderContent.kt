package io.paritytech.polkadotapp.feature_device_sync_impl.presentation.deviceTransfer.sender.compose.components

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import io.paritytech.polkadotapp.design.components.button.common.PolkadotButtonStyle
import io.paritytech.polkadotapp.design.components.button.default.PolkadotTextButton
import io.paritytech.polkadotapp.design.components.icon.NovaIcons
import io.paritytech.polkadotapp.design.components.icon.vectors.AlertOutlined
import io.paritytech.polkadotapp.design.theme.PolkadotTheme
import io.paritytech.polkadotapp.feature_device_sync_impl.presentation.deviceTransfer.components.DeviceTransferDeviceCard
import io.paritytech.polkadotapp.feature_device_sync_impl.presentation.deviceTransfer.components.DeviceTransferDoneRow
import io.paritytech.polkadotapp.feature_device_sync_impl.presentation.deviceTransfer.components.DeviceTransferIllustration
import io.paritytech.polkadotapp.feature_device_sync_impl.presentation.deviceTransfer.components.DeviceTransferProgressBar
import io.paritytech.polkadotapp.feature_device_sync_impl.presentation.deviceTransfer.components.DeviceTransferScreenLayout
import io.paritytech.polkadotapp.feature_device_sync_impl.presentation.deviceTransfer.components.DeviceTransferStatusIcon
import io.paritytech.polkadotapp.feature_device_sync_impl.presentation.deviceTransfer.components.DeviceTransferWaitingRow
import io.paritytech.polkadotapp.feature_device_sync_impl.presentation.deviceTransfer.components.icons.WiFiOff
import io.paritytech.polkadotapp.feature_device_sync_impl.presentation.deviceTransfer.receiver.models.DeviceTransferPhoneModel
import io.paritytech.polkadotapp.feature_device_sync_impl.presentation.deviceTransfer.sender.models.DeviceTransferSenderScreen
import io.paritytech.polkadotapp.feature_device_sync_impl.presentation.deviceTransfer.sender.models.DeviceTransferSenderUiState
import kotlin.math.roundToInt
import io.paritytech.polkadotapp.common.R as RCommon

@Composable
fun DeviceTransferSenderContent(
    state: DeviceTransferSenderUiState,
    onCancelClick: () -> Unit,
    onBackToChatsClick: () -> Unit,
) {
    val screen = state.screen
    val newPhone = state.newPhone

    DeviceTransferScreenLayout(
        title = stringResource(screen.titleRes()),
        message = screen.messageRes()?.let { stringResource(it, newPhone.model) },
        header = { SenderHeader(screen) },
        details = { SenderDetails(screen, newPhone) },
        buttons = {
            when (screen) {
                DeviceTransferSenderScreen.Connecting ->
                    SenderButton(RCommon.string.common_cancel, PolkadotButtonStyle.ghost(), onCancelClick)

                is DeviceTransferSenderScreen.SendingData,
                DeviceTransferSenderScreen.SendingFiles,
                is DeviceTransferSenderScreen.Reconnecting ->
                    SenderButton(RCommon.string.device_transfer_receiver_action_cancel_transfer, PolkadotButtonStyle.ghost(), onCancelClick)

                DeviceTransferSenderScreen.Finishing -> Unit

                DeviceTransferSenderScreen.CancelledOnNewPhone ->
                    SenderButton(RCommon.string.device_transfer_sender_action_back_to_chats, PolkadotButtonStyle.primary(), onBackToChatsClick)
            }
        },
    )
}

@Composable
private fun SenderHeader(screen: DeviceTransferSenderScreen) {
    when (screen) {
        is DeviceTransferSenderScreen.Reconnecting ->
            DeviceTransferStatusIcon(imageVector = WiFiOff, tint = PolkadotTheme.colors.fg.warning)

        DeviceTransferSenderScreen.CancelledOnNewPhone ->
            DeviceTransferStatusIcon(imageVector = NovaIcons.AlertOutlined, tint = PolkadotTheme.colors.fg.warning)

        else -> DeviceTransferIllustration()
    }
}

@Composable
private fun SenderDetails(screen: DeviceTransferSenderScreen, newPhone: DeviceTransferPhoneModel) {
    when (screen) {
        DeviceTransferSenderScreen.Connecting -> {
            DeviceTransferDeviceCard(model = newPhone.model, detail = newPhone.operatingSystem)
            DeviceTransferWaitingRow(text = stringResource(RCommon.string.device_transfer_waiting_secure_connection))
        }

        is DeviceTransferSenderScreen.SendingData -> DataProgress(fraction = screen.fraction, detail = null)

        DeviceTransferSenderScreen.SendingFiles -> {
            DeviceTransferDoneRow(text = stringResource(RCommon.string.device_transfer_progress_data))
            DeviceTransferWaitingRow(text = stringResource(RCommon.string.device_transfer_sender_files))
        }

        is DeviceTransferSenderScreen.Reconnecting -> {
            val fraction = screen.lastDataFraction
            if (fraction != null) {
                DataProgress(
                    fraction = fraction,
                    detail = stringResource(RCommon.string.device_transfer_progress_paused, (fraction * 100).roundToInt()),
                )
            } else {
                DeviceTransferDoneRow(text = stringResource(RCommon.string.device_transfer_progress_data))
            }
        }

        DeviceTransferSenderScreen.Finishing -> {
            DeviceTransferDoneRow(text = stringResource(RCommon.string.device_transfer_progress_data))
            DeviceTransferWaitingRow(text = stringResource(RCommon.string.device_transfer_sender_waiting_new_phone, newPhone.model))
        }

        DeviceTransferSenderScreen.CancelledOnNewPhone -> Unit
    }
}

@Composable
private fun DataProgress(fraction: Float, detail: String?) {
    DeviceTransferProgressBar(
        label = stringResource(RCommon.string.device_transfer_progress_data),
        fraction = fraction,
        detail = detail,
    )
}

@Composable
private fun SenderButton(@StringRes textRes: Int, style: PolkadotButtonStyle, onClick: () -> Unit) {
    PolkadotTextButton(
        modifier = Modifier.fillMaxWidth(),
        text = stringResource(textRes),
        style = style,
        onClick = onClick,
    )
}

@StringRes
private fun DeviceTransferSenderScreen.titleRes(): Int = when (this) {
    DeviceTransferSenderScreen.Connecting -> RCommon.string.device_transfer_sender_title_connecting
    is DeviceTransferSenderScreen.SendingData,
    DeviceTransferSenderScreen.SendingFiles -> RCommon.string.device_transfer_sender_title_sending

    is DeviceTransferSenderScreen.Reconnecting -> RCommon.string.device_transfer_receiver_title_connection_lost
    DeviceTransferSenderScreen.Finishing -> RCommon.string.device_transfer_receiver_title_finishing
    DeviceTransferSenderScreen.CancelledOnNewPhone -> RCommon.string.device_transfer_receiver_title_cancelled
}

@StringRes
private fun DeviceTransferSenderScreen.messageRes(): Int? = when (this) {
    is DeviceTransferSenderScreen.SendingData,
    DeviceTransferSenderScreen.SendingFiles -> RCommon.string.device_transfer_sender_body_sending

    is DeviceTransferSenderScreen.Reconnecting -> RCommon.string.device_transfer_sender_body_connection_lost
    DeviceTransferSenderScreen.CancelledOnNewPhone -> RCommon.string.device_transfer_sender_body_cancelled
    DeviceTransferSenderScreen.Connecting,
    DeviceTransferSenderScreen.Finishing -> null
}

@Preview
@Composable
private fun DeviceTransferSenderContentPreview() {
    PolkadotTheme {
        DeviceTransferSenderContent(
            state = DeviceTransferSenderUiState(
                screen = DeviceTransferSenderScreen.SendingData(fraction = 0.42f),
                newPhone = DeviceTransferPhoneModel(model = "Pixel 10 Pro", operatingSystem = "Android 17"),
                isCancelConfirmationVisible = false,
            ),
            onCancelClick = {},
            onBackToChatsClick = {},
        )
    }
}
