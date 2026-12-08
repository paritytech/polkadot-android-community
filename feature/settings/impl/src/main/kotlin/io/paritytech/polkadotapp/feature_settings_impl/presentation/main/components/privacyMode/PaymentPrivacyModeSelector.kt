package io.paritytech.polkadotapp.feature_settings_impl.presentation.main.components.privacyMode

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.LayoutDirection
import io.paritytech.polkadotapp.common.presentation.paymentAsset.LocalPaymentAssetBrand
import io.paritytech.polkadotapp.common.presentation.paymentAsset.PaymentAssetBrand
import io.paritytech.polkadotapp.design.components.glass.GlassSwitchOption
import io.paritytech.polkadotapp.design.components.glass.GlassSwitchPicture
import io.paritytech.polkadotapp.design.components.spacer.VerticalSpacer
import io.paritytech.polkadotapp.design.components.surface.PolkadotSurface
import io.paritytech.polkadotapp.design.theme.PolkadotTheme
import io.paritytech.polkadotapp.feature_coinage_api.domain.recycling.RecyclingStrategyType
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * The primary operating-mode control of the payment system: how much of what the user receives is held back
 * to gain privacy before it can be spent again.
 *
 * It is a switch with a place for each of the three modes, showing the mode's icon and name. A glass lens
 * rests on the selected one (a raised plate where glass cannot be drawn) and is moved either by tapping a
 * mode or by dragging, in which case it settles on the nearest mode on release. The lens has nowhere to
 * rest between two modes.
 *
 * Quota is deliberately absent from the copy — it is managed automatically and the user cannot act on it.
 */
@Composable
fun PaymentPrivacyModeSelector(
    modifier: Modifier = Modifier,
    shape: Shape,
    selectedMode: RecyclingStrategyType,
    onModeSelected: (RecyclingStrategyType) -> Unit,
    onInfoClick: () -> Unit
) {
    PolkadotSurface(
        modifier = modifier,
        shape = shape,
        color = PolkadotTheme.colors.bg.surface.container
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = PolkadotTheme.spacings.mediumIncreased,
                    end = PolkadotTheme.spacings.mediumIncreased,
                    bottom = PolkadotTheme.spacings.small
                )
        ) {
            PrivacyModeHeader(onInfoClick = onInfoClick)

            ModeSelector(
                selectedMode = selectedMode,
                onModeSelected = onModeSelected
            )
        }
    }
}

@Composable
private fun ModeSelector(
    selectedMode: RecyclingStrategyType,
    onModeSelected: (RecyclingStrategyType) -> Unit
) {
    val modes = RecyclingStrategyType.entries
    val appearances = modes.map { it.appearance() }.toImmutableList()
    val selectedIndex = modes.indexOf(selectedMode)
    val currentSelectedIndex by rememberUpdatedState(selectedIndex)
    val currentOnModeSelected by rememberUpdatedState(onModeSelected)

    val scope = rememberCoroutineScope()
    // Position is held as a fractional mode index rather than pixels, so it is already correct on the first
    // frame — before the row has been measured and a pixel anchor could be known.
    val position = remember { Animatable(selectedIndex.toFloat()) }
    var isDragging by remember { mutableStateOf(false) }

    val interactionSources = remember { List(modes.size) { MutableInteractionSource() }.toImmutableList() }
    val options = remember(appearances) {
        appearances
            .map {
                GlassSwitchOption(
                    icon = it.icon,
                    label = it.label,
                    color = it.colors.selected.fillTop,
                    colorOnLight = it.colors.selected.fillBottom
                )
            }
            .toImmutableList()
    }

    val haptics = LocalHapticFeedback.current
    val isMirrored = LocalLayoutDirection.current == LayoutDirection.Rtl

    val nearestIndex by remember {
        derivedStateOf { position.value.roundToInt().coerceIn(modes.indices) }
    }

    // Outside a drag the selected mode is the truth; only while a finger is down does the nearest one lead,
    // so the description follows the lens rather than the mode still committed.
    val highlightedIndex = if (isDragging) nearestIndex else selectedIndex

    LaunchedEffect(selectedIndex, isDragging) {
        if (!isDragging && position.value != selectedIndex.toFloat()) {
            position.animateTo(selectedIndex.toFloat(), SELECTION_ANIMATION)
        }
    }

    Column {
        Box(modifier = Modifier.fillMaxWidth()) {
            // The picture carries no semantics of its own; the touch targets below describe each mode in one
            // node, so a screen reader reads a mode once rather than as loose fragments.
            GlassSwitchPicture(
                modifier = Modifier
                    .fillMaxWidth()
                    .clearAndSetSemantics { },
                position = { position.value },
                options = options,
                labelStyle = PolkadotTheme.typography.label.smallEmphasized,
                surface = PolkadotTheme.colors.bg.surface.container
            )

            // The drag lives on the parent of the touch targets: a tap never crosses the slop, so it reaches
            // the cell below, and once a drag starts the cell's own click is cancelled.
            Row(
                modifier = Modifier
                    .matchParentSize()
                    .selectableGroup()
                    .pointerInput(modes.size, isMirrored) {
                        // The mode the lens was last nearest to, so a tick fires on crossing into another
                        // and not on every pointer sample.
                        var crossedInto = 0

                        detectHorizontalDragGestures(
                            onDragStart = {
                                isDragging = true
                                crossedInto = position.value.roundToInt()
                            },
                            onDragCancel = {
                                scope.launch {
                                    position.animateTo(currentSelectedIndex.toFloat(), SELECTION_ANIMATION)
                                    isDragging = false
                                }
                            },
                            onDragEnd = {
                                val nearest = position.value.roundToInt().coerceIn(modes.indices)
                                if (nearest != currentSelectedIndex) {
                                    haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                                }
                                currentOnModeSelected(modes[nearest])

                                scope.launch {
                                    position.animateTo(nearest.toFloat(), SELECTION_ANIMATION)
                                    isDragging = false
                                }
                            },
                            onHorizontalDrag = { change, _ ->
                                change.consume()

                                val place = size.width.toFloat() / modes.size
                                if (place > 0f) {
                                    // A mode sits in the middle of its place, so the lens is centered under
                                    // the finger. The first mode is on the right where reading runs that way.
                                    val across = change.position.x / place - HALF_PLACE
                                    val dragged = if (isMirrored) modes.lastIndex - across else across
                                    val clamped = dragged.coerceIn(0f, modes.lastIndex.toFloat())

                                    val nearest = clamped.roundToInt()
                                    if (nearest != crossedInto) {
                                        crossedInto = nearest
                                        haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                    }

                                    scope.launch { position.snapTo(clamped) }
                                }
                            }
                        )
                    }
            ) {
                modes.forEachIndexed { index, mode ->
                    ModeTouchTarget(
                        appearance = appearances[index],
                        isSelected = mode == selectedMode,
                        interactionSource = interactionSources[index],
                        onClick = {
                            if (mode != selectedMode) {
                                haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                            }
                            onModeSelected(mode)
                        }
                    )
                }
            }
        }

        VerticalSpacer { small }

        SelectedModeDescription(appearance = appearances[highlightedIndex])
    }
}

private const val HALF_PLACE = 0.5f
private val SELECTION_ANIMATION = tween<Float>(durationMillis = 200, easing = FastOutSlowInEasing)

@Preview
@Composable
private fun PaymentPrivacyModeSelectorPreview() = CompositionLocalProvider(
    LocalPaymentAssetBrand provides PaymentAssetBrand.mocked
) {
    PolkadotTheme {
        Column(
            modifier = Modifier.padding(PolkadotTheme.spacings.mediumIncreased)
        ) {
            RecyclingStrategyType.entries.forEach { mode ->
                PaymentPrivacyModeSelector(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(PolkadotTheme.radii.large),
                    selectedMode = mode,
                    onModeSelected = {},
                    onInfoClick = {}
                )

                VerticalSpacer { mediumIncreased }
            }
        }
    }
}
