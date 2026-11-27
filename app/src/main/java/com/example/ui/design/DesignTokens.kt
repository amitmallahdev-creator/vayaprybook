package com.example.ui.design

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

object BoxTokens {
    val CardCornerRadius: Dp = 16.dp
    val CompactCornerRadius: Dp = 12.dp
    val IconHolderSize: Dp = 44.dp
    val IconHolderRadius: Dp = 12.dp
    val CardBorderWidth: Dp = 1.dp
    val SelectedBorderWidth: Dp = 2.dp
    val CardShadowElevation: Dp = 1.dp
    val TileShadowElevation: Dp = 2.dp
    val CardInnerPadding: Dp = 16.dp
    val GridGap: Dp = 12.dp
    val ListGap: Dp = 10.dp
    val ScreenPadding: Dp = 16.dp
    val MinTileHeight: Dp = 112.dp

    const val PressScale: Float = 0.98f
    const val PressAnimMillis: Int = 100

    val IconHolderTintLight = Color(0xFFE8F0FD)
    val SelectedTileBgLight = Color(0xFFF2F7FF)

    fun columnsForWidth(maxWidth: Dp): Int = if (maxWidth >= 600.dp) 3 else 2
}

fun Modifier.boxPressScale(
    interactionSource: MutableInteractionSource,
    enabled: Boolean = true
): Modifier = composed {
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (enabled && pressed) BoxTokens.PressScale else 1f,
        animationSpec = tween(durationMillis = BoxTokens.PressAnimMillis),
        label = "box_press_scale"
    )
    this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}
