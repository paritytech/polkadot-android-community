package io.paritytech.polkadotapp.feature_usernames_impl.presentation.registrationQueue.compose.components

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.progressSemantics
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.paritytech.polkadotapp.design.components.glass.QUEUE_ASPECT_RATIO
import io.paritytech.polkadotapp.design.components.glass.QueuePicture
import io.paritytech.polkadotapp.design.components.spacer.VerticalSpacer
import io.paritytech.polkadotapp.design.components.text.NovaText
import io.paritytech.polkadotapp.design.theme.PolkadotTheme
import io.paritytech.polkadotapp.design.utils.fitAspectRatio
import io.paritytech.polkadotapp.common.R as RCommon

private val PictureWidth = 240.dp

@Composable
internal fun ColumnScope.QueuePositionProgress(position: Int, progress: Float) {
    QueuePicture(
        modifier = Modifier
            .weight(1f, fill = false)
            .widthIn(max = PictureWidth)
            .fitAspectRatio(QUEUE_ASPECT_RATIO)
            .progressSemantics(value = progress.coerceIn(0f, 1f)),
        progress = progress
    )

    VerticalSpacer { small }

    NovaText(
        text = position.toString(),
        style = PolkadotTheme.typography.display.medium,
        color = PolkadotTheme.colors.fg.primary
    )
    NovaText(
        text = stringResource(RCommon.string.registration_queue_position_caption),
        style = PolkadotTheme.typography.body.medium,
        color = PolkadotTheme.colors.fg.primary
    )
}
