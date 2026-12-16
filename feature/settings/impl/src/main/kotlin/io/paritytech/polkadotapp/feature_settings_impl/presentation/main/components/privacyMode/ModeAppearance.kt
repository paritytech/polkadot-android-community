package io.paritytech.polkadotapp.feature_settings_impl.presentation.main.components.privacyMode

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import io.paritytech.polkadotapp.design.components.icon.NovaIcons
import io.paritytech.polkadotapp.design.components.icon.vectors.BoltCircleFilled
import io.paritytech.polkadotapp.design.components.icon.vectors.ShieldHalf
import io.paritytech.polkadotapp.design.components.icon.vectors.VisibilityOffOutlined
import io.paritytech.polkadotapp.feature_coinage_api.domain.recycling.RecyclingStrategyType
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import io.paritytech.polkadotapp.common.R as RCommon

@Immutable
internal data class ModeAppearance(
    val label: String,
    val bullets: ImmutableList<String>,
    val icon: ImageVector,
    val colors: ModeColors
)

@Composable
internal fun RecyclingStrategyType.appearance(): ModeAppearance = when (this) {
    RecyclingStrategyType.MIN_PRIVACY -> ModeAppearance(
        label = stringResource(RCommon.string.payment_privacy_mode_fastest_label),
        bullets = persistentListOf(
            stringResource(RCommon.string.payment_privacy_mode_fastest_bullet_1),
            stringResource(RCommon.string.payment_privacy_mode_fastest_bullet_2),
            stringResource(RCommon.string.payment_privacy_mode_fastest_bullet_3)
        ),
        icon = NovaIcons.BoltCircleFilled,
        colors = PrivacyModeColors.Fastest
    )

    RecyclingStrategyType.BALANCED -> ModeAppearance(
        label = stringResource(RCommon.string.payment_privacy_mode_balanced_label),
        bullets = persistentListOf(
            stringResource(RCommon.string.payment_privacy_mode_balanced_bullet_1),
            stringResource(RCommon.string.payment_privacy_mode_balanced_bullet_2),
            stringResource(RCommon.string.payment_privacy_mode_balanced_bullet_3)
        ),
        icon = NovaIcons.ShieldHalf,
        colors = PrivacyModeColors.Balanced
    )

    RecyclingStrategyType.MAX_PRIVACY -> ModeAppearance(
        label = stringResource(RCommon.string.payment_privacy_mode_most_private_label),
        bullets = persistentListOf(
            stringResource(RCommon.string.payment_privacy_mode_most_private_bullet_1),
            stringResource(RCommon.string.payment_privacy_mode_most_private_bullet_2),
            stringResource(RCommon.string.payment_privacy_mode_most_private_bullet_3)
        ),
        icon = NovaIcons.VisibilityOffOutlined,
        colors = PrivacyModeColors.MostPrivate
    )
}
