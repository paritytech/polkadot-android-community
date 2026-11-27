package io.paritytech.polkadotapp.feature_device_sync_impl.presentation.deviceTransfer.receiver.compose.components

import android.text.format.Formatter
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import io.paritytech.polkadotapp.design.components.button.common.PolkadotButtonStyle
import io.paritytech.polkadotapp.design.components.button.default.PolkadotTextButton
import io.paritytech.polkadotapp.design.components.icon.NovaIcons
import io.paritytech.polkadotapp.design.components.icon.vectors.AlertOutlined
import io.paritytech.polkadotapp.design.components.icon.vectors.CheckCircleOutlined
import io.paritytech.polkadotapp.design.components.icon.vectors.WiFiOff
import io.paritytech.polkadotapp.design.theme.PolkadotTheme
import io.paritytech.polkadotapp.feature_device_sync_impl.presentation.deviceTransfer.components.DeviceTransferDeviceCard
import io.paritytech.polkadotapp.feature_device_sync_impl.presentation.deviceTransfer.components.DeviceTransferDoneRow
import io.paritytech.polkadotapp.feature_device_sync_impl.presentation.deviceTransfer.components.DeviceTransferIllustration
import io.paritytech.polkadotapp.feature_device_sync_impl.presentation.deviceTransfer.components.DeviceTransferProgressBar
import io.paritytech.polkadotapp.feature_device_sync_impl.presentation.deviceTransfer.components.DeviceTransferScreenLayout
import io.paritytech.polkadotapp.feature_device_sync_impl.presentation.deviceTransfer.components.DeviceTransferStatusIcon
import io.paritytech.polkadotapp.feature_device_sync_impl.presentation.deviceTransfer.components.DeviceTransferWaitingRow
import io.paritytech.polkadotapp.feature_device_sync_impl.presentation.deviceTransfer.receiver.models.DeviceTransferActivationState
import io.paritytech.polkadotapp.feature_device_sync_impl.presentation.deviceTransfer.receiver.models.DeviceTransferPhoneModel
import io.paritytech.polkadotapp.feature_device_sync_impl.presentation.deviceTransfer.receiver.models.DeviceTransferProgressModel
import io.paritytech.polkadotapp.feature_device_sync_impl.presentation.deviceTransfer.receiver.models.DeviceTransferReceiverScreen
import io.paritytech.polkadotapp.feature_device_sync_impl.presentation.deviceTransfer.receiver.models.DeviceTransferReceiverUiState
import kotlin.math.roundToInt
import io.paritytech.polkadotapp.common.R as RCommon

@Composable
fun DeviceTransferReceiverContent(
    state: DeviceTransferReceiverUiState,
    onTransferClick: () -> Unit,
    onCancelClick: () -> Unit,
    onNoAccessClick: () -> Unit,
    onMakeThisPhoneActiveClick: () -> Unit,
    onContinueClick: () -> Unit,
) {
    val screen = state.screen

    DeviceTransferScreenLayout(
        title = stringResource(screen.titleRes()),
        message = screen.messageRes()?.let { stringResource(it) },
        header = { ReceiverHeader(screen) },
        details = { ReceiverDetails(screen, state.oldPhone) },
        buttons = {
            ReceiverButtons(
                screen = screen,
                offersActivation = state.offersActivation,
                onTransferClick = onTransferClick,
                onCancelClick = onCancelClick,
                onNoAccessClick = onNoAccessClick,
                onMakeThisPhoneActiveClick = onMakeThisPhoneActiveClick,
                onContinueClick = onContinueClick,
            )
        },
    )
}

@Composable
private fun ReceiverHeader(screen: DeviceTransferReceiverScreen) {
    when (screen) {
        DeviceTransferReceiverScreen.ActivePhoneUnknown,
        DeviceTransferReceiverScreen.Declined,
        DeviceTransferReceiverScreen.CancelledOnOldPhone ->
            DeviceTransferStatusIcon(imageVector = NovaIcons.AlertOutlined, tint = PolkadotTheme.colors.fg.warning)

        DeviceTransferReceiverScreen.Failed ->
            DeviceTransferStatusIcon(imageVector = NovaIcons.AlertOutlined, tint = PolkadotTheme.colors.fg.error)

        is DeviceTransferReceiverScreen.Reconnecting ->
            DeviceTransferStatusIcon(imageVector = NovaIcons.WiFiOff, tint = PolkadotTheme.colors.fg.warning)

        DeviceTransferReceiverScreen.Done ->
            DeviceTransferStatusIcon(imageVector = NovaIcons.CheckCircleOutlined, tint = PolkadotTheme.colors.fg.success)

        else -> DeviceTransferIllustration()
    }
}

@Composable
private fun ReceiverDetails(screen: DeviceTransferReceiverScreen, oldPhone: DeviceTransferPhoneModel?) {
    when (screen) {
        DeviceTransferReceiverScreen.Waiting -> {
            oldPhone?.let { ActiveOldPhoneCard(it) }
            DeviceTransferWaitingRow(text = stringResource(RCommon.string.device_transfer_waiting_old_phone))
        }

        DeviceTransferReceiverScreen.Connecting -> {
            oldPhone?.let { DeviceTransferDeviceCard(model = it.model, detail = it.operatingSystem) }
            DeviceTransferWaitingRow(text = stringResource(RCommon.string.device_transfer_waiting_secure_connection))
        }

        is DeviceTransferReceiverScreen.Transferring -> TransferProgress(screen.progress)

        is DeviceTransferReceiverScreen.Reconnecting -> screen.lastProgress?.let { progress ->
            DeviceTransferProgressBar(
                label = stringResource(progress.labelRes()),
                fraction = progress.fraction,
                detail = stringResource(RCommon.string.device_transfer_progress_paused, progress.percent()),
            )
        }

        DeviceTransferReceiverScreen.Finishing -> {
            DeviceTransferDoneRow(text = stringResource(RCommon.string.device_transfer_progress_data))
            DeviceTransferProgressBar(label = stringResource(RCommon.string.device_transfer_progress_files), fraction = 1f, detail = null)
        }

        DeviceTransferReceiverScreen.Declined -> oldPhone?.let { ActiveOldPhoneCard(it) }

        else -> Unit
    }
}

@Composable
private fun ActiveOldPhoneCard(oldPhone: DeviceTransferPhoneModel) {
    DeviceTransferDeviceCard(
        model = oldPhone.model,
        detail = stringResource(RCommon.string.device_transfer_device_active_now, oldPhone.operatingSystem),
    )
}

@Composable
private fun TransferProgress(progress: DeviceTransferProgressModel) {
    when (progress) {
        is DeviceTransferProgressModel.Data -> DeviceTransferProgressBar(
            label = stringResource(RCommon.string.device_transfer_progress_data),
            fraction = progress.fraction,
            detail = null,
        )

        is DeviceTransferProgressModel.Files -> {
            val context = LocalContext.current
            DeviceTransferDoneRow(text = stringResource(RCommon.string.device_transfer_progress_data))
            DeviceTransferProgressBar(
                label = stringResource(RCommon.string.device_transfer_progress_files),
                fraction = progress.fraction,
                detail = stringResource(
                    RCommon.string.device_transfer_progress_bytes,
                    Formatter.formatShortFileSize(context, progress.receivedBytes),
                    Formatter.formatShortFileSize(context, progress.totalBytes),
                ),
            )
        }
    }
}

@Composable
private fun ReceiverButtons(
    screen: DeviceTransferReceiverScreen,
    offersActivation: Boolean,
    onTransferClick: () -> Unit,
    onCancelClick: () -> Unit,
    onNoAccessClick: () -> Unit,
    onMakeThisPhoneActiveClick: () -> Unit,
    onContinueClick: () -> Unit,
) {
    when (screen) {
        DeviceTransferReceiverScreen.Start ->
            ReceiverButton(RCommon.string.device_transfer_receiver_action_transfer, PolkadotButtonStyle.primary(), onTransferClick)

        DeviceTransferReceiverScreen.ActivePhoneUnknown ->
            ReceiverButton(RCommon.string.device_transfer_make_active_action, PolkadotButtonStyle.primary(), onMakeThisPhoneActiveClick)

        DeviceTransferReceiverScreen.Waiting -> {
            if (offersActivation) {
                ReceiverButton(RCommon.string.device_transfer_receiver_action_no_access, PolkadotButtonStyle.secondary(), onNoAccessClick)
            }
            ReceiverButton(RCommon.string.common_cancel, PolkadotButtonStyle.ghost(), onCancelClick)
        }

        DeviceTransferReceiverScreen.Connecting ->
            ReceiverButton(RCommon.string.common_cancel, PolkadotButtonStyle.ghost(), onCancelClick)

        is DeviceTransferReceiverScreen.Transferring,
        is DeviceTransferReceiverScreen.Reconnecting ->
            ReceiverButton(RCommon.string.device_transfer_receiver_action_cancel_transfer, PolkadotButtonStyle.ghost(), onCancelClick)

        DeviceTransferReceiverScreen.Finishing -> Unit

        DeviceTransferReceiverScreen.Done ->
            ReceiverButton(RCommon.string.common_continue, PolkadotButtonStyle.primary(), onContinueClick)

        DeviceTransferReceiverScreen.Declined -> {
            ReceiverButton(RCommon.string.device_transfer_receiver_action_send_new_request, PolkadotButtonStyle.primary(), onTransferClick)
            ReceiverButton(RCommon.string.device_transfer_receiver_action_no_access, PolkadotButtonStyle.ghost(), onNoAccessClick)
        }

        DeviceTransferReceiverScreen.CancelledOnOldPhone,
        DeviceTransferReceiverScreen.Failed -> {
            ReceiverButton(RCommon.string.device_transfer_receiver_action_try_again, PolkadotButtonStyle.primary(), onTransferClick)
            ReceiverButton(RCommon.string.device_transfer_receiver_action_no_access, PolkadotButtonStyle.ghost(), onNoAccessClick)
        }
    }
}

@Composable
private fun ReceiverButton(@StringRes textRes: Int, style: PolkadotButtonStyle, onClick: () -> Unit) {
    PolkadotTextButton(
        modifier = Modifier.fillMaxWidth(),
        text = stringResource(textRes),
        style = style,
        onClick = onClick,
    )
}

@StringRes
private fun DeviceTransferReceiverScreen.titleRes(): Int = when (this) {
    DeviceTransferReceiverScreen.Start -> RCommon.string.device_transfer_receiver_title_start
    DeviceTransferReceiverScreen.ActivePhoneUnknown -> RCommon.string.device_transfer_receiver_title_active_phone_unknown
    DeviceTransferReceiverScreen.Waiting -> RCommon.string.device_transfer_receiver_title_waiting
    DeviceTransferReceiverScreen.Connecting -> RCommon.string.device_transfer_receiver_title_connecting
    is DeviceTransferReceiverScreen.Transferring -> RCommon.string.device_transfer_receiver_title_transferring
    is DeviceTransferReceiverScreen.Reconnecting -> RCommon.string.device_transfer_receiver_title_connection_lost
    DeviceTransferReceiverScreen.Finishing -> RCommon.string.device_transfer_receiver_title_finishing
    DeviceTransferReceiverScreen.Done -> RCommon.string.device_transfer_receiver_title_done
    DeviceTransferReceiverScreen.Declined -> RCommon.string.device_transfer_receiver_title_declined
    DeviceTransferReceiverScreen.CancelledOnOldPhone -> RCommon.string.device_transfer_receiver_title_cancelled
    DeviceTransferReceiverScreen.Failed -> RCommon.string.device_transfer_receiver_title_failed
}

@StringRes
private fun DeviceTransferReceiverScreen.messageRes(): Int? = when (this) {
    DeviceTransferReceiverScreen.Start -> RCommon.string.device_transfer_receiver_body_start
    DeviceTransferReceiverScreen.ActivePhoneUnknown -> RCommon.string.device_transfer_receiver_body_active_phone_unknown
    DeviceTransferReceiverScreen.Waiting -> RCommon.string.device_transfer_receiver_body_waiting
    DeviceTransferReceiverScreen.Connecting -> null
    is DeviceTransferReceiverScreen.Transferring,
    DeviceTransferReceiverScreen.Finishing -> RCommon.string.device_transfer_receiver_body_transferring

    is DeviceTransferReceiverScreen.Reconnecting -> RCommon.string.device_transfer_receiver_body_connection_lost
    DeviceTransferReceiverScreen.Done -> RCommon.string.device_transfer_receiver_body_done
    DeviceTransferReceiverScreen.Declined -> RCommon.string.device_transfer_receiver_body_declined
    DeviceTransferReceiverScreen.CancelledOnOldPhone -> RCommon.string.device_transfer_receiver_body_cancelled
    DeviceTransferReceiverScreen.Failed -> RCommon.string.device_transfer_receiver_body_failed
}

@StringRes
private fun DeviceTransferProgressModel.labelRes(): Int = when (this) {
    is DeviceTransferProgressModel.Data -> RCommon.string.device_transfer_progress_data
    is DeviceTransferProgressModel.Files -> RCommon.string.device_transfer_progress_files
}

private fun DeviceTransferProgressModel.percent(): Int = (fraction * 100).roundToInt()

@Preview
@Composable
private fun DeviceTransferReceiverContentPreview() {
    PolkadotTheme {
        DeviceTransferReceiverContent(
            state = DeviceTransferReceiverUiState(
                screen = DeviceTransferReceiverScreen.Transferring(
                    DeviceTransferProgressModel.Files(fraction = 0.64f, receivedBytes = 1_200_000_000, totalBytes = 1_900_000_000),
                ),
                oldPhone = DeviceTransferPhoneModel(model = "iPhone 15", operatingSystem = "iOS 26.0"),
                offersActivation = false,
                sheet = null,
                activation = DeviceTransferActivationState.IDLE,
            ),
            onTransferClick = {},
            onCancelClick = {},
            onNoAccessClick = {},
            onMakeThisPhoneActiveClick = {},
            onContinueClick = {},
        )
    }
}
