package com.example.core.design

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import com.example.ui.theme.LocalReduceMotion
import kotlinx.coroutines.delay

/** Standard playful-yet-calm spring presets honoring RD Finance's visual direction. */
object RdMotion {
    const val TAB_TRANSITION_MS = 260
    const val SCREEN_TRANSITION_MS = 280
    const val CHART_ANIM_MS = 650

    fun <T> bouncySpring() = spring<T>(
        dampingRatio = 0.62f,
        stiffness = Spring.StiffnessMediumLow
    )

    fun <T> smoothSpring() = spring<T>(
        dampingRatio = 0.85f,
        stiffness = Spring.StiffnessMedium
    )

    fun <T> quickTween(durationMs: Int = 220) = tween<T>(
        durationMillis = durationMs,
        easing = FastOutSlowInEasing
    )
}

/**
 * Tactile spring press-scale modifier that gives cards, quick actions, and chips a playful bounce.
 * Automatically disables scaling when user enables "Kurangi Animasi" (Reduce Motion).
 */
@Composable
fun Modifier.rdBounceClick(
    pressedScale: Float = 0.95f,
    enabled: Boolean = true,
    onClick: () -> Unit
): Modifier {
    val reduceMotion = LocalReduceMotion.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (!reduceMotion && isPressed) pressedScale else 1f,
        animationSpec = RdMotion.bouncySpring(),
        label = "rd_bounce_scale"
    )
    return this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .clickable(
            interactionSource = interactionSource,
            indication = androidx.compose.foundation.LocalIndication.current,
            enabled = enabled,
            onClick = onClick
        )
}

/**
 * Subtle staggered fade + upward spring reveal for dashboard and report cards.
 * Renders immediately with zero animation when Reduce Motion is enabled.
 */
@Composable
fun RdAnimatedReveal(
    delayMillis: Int = 0,
    content: @Composable () -> Unit
) {
    val reduceMotion = LocalReduceMotion.current
    if (reduceMotion) {
        content()
        return
    }
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (delayMillis > 0) delay(delayMillis.toLong())
        visible = true
    }
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(animationSpec = RdMotion.quickTween(240)) +
            slideInVertically(
                animationSpec = spring(
                    dampingRatio = 0.78f,
                    stiffness = Spring.StiffnessMediumLow
                ),
                initialOffsetY = { it / 6 }
            )
    ) {
        content()
    }
}
