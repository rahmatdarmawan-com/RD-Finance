package com.example.core.design

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.ui.theme.ForestInk
import com.example.ui.theme.LocalReduceMotion
import com.example.ui.theme.RdDeep
import com.example.ui.theme.RdGreen
import com.example.ui.theme.RdLime
import com.example.ui.theme.RdMint
import com.example.ui.theme.RdPaper
import com.example.ui.theme.RdSage
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private val DefaultLoadingMessages = listOf(
    "Lagi nyiapin dompet kamu…",
    "Koin lagi jalan masuk satu-satu…",
    "Bentar, ngecek saldo & catatan…",
    "Dikit lagi beres!"
)

// Warm gold-amber accents reserved specifically for the coin illustration
private val CoinGold = Color(0xFFE9B949)
private val CoinGoldRim = Color(0xFFC08A1A)
private val CoinHighlight = Color(0xFFFFE599)

/**
 * Slow, charming full-screen loading animation featuring golden coins strolling/hopping
 * along a stepping path and gently dropping into an open geometric RD wallet (no eyes/face),
 * paired with soft synthesized coin-drop chimes. Honors Reduce Motion.
 */
@Composable
fun RdCuteLoadingScreen(
    messages: List<String> = DefaultLoadingMessages,
    subtitle: String = "Nyiapin ruang keuangan kamu",
    enableSoundByDefault: Boolean = true,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val reduceMotion = LocalReduceMotion.current
    var soundEnabled by remember { mutableStateOf(enableSoundByDefault) }
    var messageIndex by remember { mutableIntStateOf(0) }
    var dropTick by remember { mutableIntStateOf(0) }

    LaunchedEffect(messages, reduceMotion) {
        if (!reduceMotion && messages.size > 1) {
            while (true) {
                delay(3500L)
                messageIndex = (messageIndex + 1) % messages.size
            }
        }
    }

    LaunchedEffect(soundEnabled, dropTick, reduceMotion) {
        if (soundEnabled && !reduceMotion && dropTick > 0) {
            RdCoinSoundPlayer.playCoinDrop(context, pitchStep = dropTick)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(RdPaper, RdMint.copy(alpha = 0.24f), RdPaper)
                )
            )
            .safeDrawingPadding()
            .semantics { contentDescription = "Memuat RD Finance" }
    ) {
        // Discrete mute toggle in top-right corner
        if (!reduceMotion) {
            IconButton(
                onClick = { soundEnabled = !soundEnabled },
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(12.dp)
                    .testTag("loading_sound_toggle")
            ) {
                Icon(
                    imageVector = if (soundEnabled) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                    contentDescription = if (soundEnabled) "Matikan efek suara koin" else "Nyalakan efek suara koin",
                    tint = ForestInk.copy(alpha = 0.72f)
                )
            }
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = 24.dp)
        ) {
            RdCoinsToWalletAnimation(
                width = 252.dp,
                height = 148.dp,
                animated = !reduceMotion,
                cycleDurationMs = 7000,
                onCoinDropped = { dropTick += 1 }
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = "RD Finance",
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                color = ForestInk
            )
            if (reduceMotion) {
                Text(
                    text = messages.firstOrNull().orEmpty(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            } else {
                AnimatedContent(
                    targetState = messages[messageIndex % messages.size],
                    transitionSpec = {
                        (slideInVertically(RdMotion.quickTween(340)) { it / 2 } + fadeIn(RdMotion.quickTween(280)))
                            .togetherWith(slideOutVertically(RdMotion.quickTween(280)) { -it / 2 } + fadeOut(RdMotion.quickTween(200)))
                    },
                    label = "wallet_loading_copy"
                ) { msg ->
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                        color = ForestInk.copy(alpha = 0.85f),
                        textAlign = TextAlign.Center
                    )
                }
            }
            RdHoppingDots(animated = !reduceMotion)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/** Compact inline progress indicator reusing the eye-free coins-to-wallet illustration. */
@Composable
fun RdAiThinkingBubble(
    statusText: String = "Menyiapkan jawaban...",
    playSound: Boolean = false,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val reduceMotion = LocalReduceMotion.current
    var dropTick by remember { mutableIntStateOf(0) }

    LaunchedEffect(playSound, dropTick, reduceMotion) {
        if (playSound && !reduceMotion && dropTick > 0) {
            RdCoinSoundPlayer.playCoinDrop(context, pitchStep = dropTick)
        }
    }

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = RdMint.copy(alpha = 0.30f)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            RdCoinsToWalletAnimation(
                width = 88.dp,
                height = 52.dp,
                animated = !reduceMotion,
                cycleDurationMs = 5400,
                onCoinDropped = { dropTick += 1 }
            )
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                    color = ForestInk
                )
                RdHoppingDots(
                    dotSize = 6.dp,
                    dotColor = RdGreen,
                    animated = !reduceMotion
                )
            }
        }
    }
}

/**
 * Pure geometric illustration: golden coins strolling along a path on the left and hopping
 * smoothly right into the open slot of an eye-free RD wallet on the right.
 */
@Composable
fun RdCoinsToWalletAnimation(
    width: Dp = 220.dp,
    height: Dp = 128.dp,
    animated: Boolean = true,
    cycleDurationMs: Int = 7000,
    onCoinDropped: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val coinCount = 3
    val phase = if (animated) {
        val transition = rememberInfiniteTransition(label = "coins_wallet_loop")
        val p by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = cycleDurationMs, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "coins_wallet_phase"
        )
        p
    } else {
        0.52f
    }

    // Fire a gentle callback once per coin entering the wallet opening
    val currentBucket = if (animated) {
        var bucket = -1
        for (i in 0 until coinCount) {
            val localP = (phase + i.toFloat() / coinCount) % 1f
            if (localP in 0.79f..0.85f) {
                bucket = i
                break
            }
        }
        bucket
    } else -1

    LaunchedEffect(currentBucket) {
        if (animated && currentBucket >= 0) {
            onCoinDropped?.invoke()
        }
    }

    // Calculate subtle wallet squash-and-bounce whenever any coin drops in
    val walletImpact = if (animated) {
        var peak = 0f
        for (i in 0 until coinCount) {
            val localP = (phase + i.toFloat() / coinCount) % 1f
            if (localP in 0.78f..0.95f) {
                val u = (localP - 0.78f) / 0.17f
                val pulse = sin(u * PI.toFloat())
                if (pulse > peak) peak = pulse
            }
        }
        peak
    } else 0f

    Canvas(
        modifier = modifier
            .width(width)
            .height(height)
            .semantics { contentDescription = "Animasi koin berjalan masuk ke dompet RD Finance" }
    ) {
        val w = size.width
        val h = size.height

        // Wallet anchors (positioned cleanly on the right side)
        val walletBaseW = w * 0.34f
        val walletBaseH = h * 0.44f
        val walletCenterX = w * 0.76f
        val walletBottomY = h * 0.80f
        val walletSlotY = walletBottomY - walletBaseH * 0.86f

        val squashX = 1f + walletImpact * 0.08f
        val squashY = 1f - walletImpact * 0.09f
        val walletW = walletBaseW * squashX
        val walletH = walletBaseH * squashY
        val walletLeft = walletCenterX - walletW / 2f
        val walletTop = walletBottomY - walletH

        // Soft dotted ground path leading to the wallet
        val groundY = h * 0.82f
        drawLine(
            color = RdSage.copy(alpha = 0.42f),
            start = Offset(w * 0.08f, groundY),
            end = Offset(walletLeft - w * 0.03f, groundY),
            strokeWidth = h * 0.022f,
            cap = StrokeCap.Round,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(w * 0.025f, w * 0.025f), 0f)
        )

        // Ground shadow under wallet
        drawOval(
            color = ForestInk.copy(alpha = 0.13f),
            topLeft = Offset(walletCenterX - walletBaseW * 0.56f, h * 0.80f),
            size = Size(walletBaseW * 1.12f, h * 0.09f)
        )

        // 1) Wallet BACK layer (drawn BEHIND falling coins so coins drop INSIDE)
        val backTop = walletTop - walletH * 0.12f
        drawRoundRect(
            brush = Brush.verticalGradient(listOf(RdDeep, RdGreen)),
            topLeft = Offset(walletLeft, backTop),
            size = Size(walletW, walletH * 1.12f),
            cornerRadius = CornerRadius(walletW * 0.16f, walletW * 0.16f)
        )
        // Subtle lime card peeking out of wallet interior
        drawRoundRect(
            color = RdLime.copy(alpha = 0.85f),
            topLeft = Offset(walletLeft + walletW * 0.14f, backTop - walletH * 0.08f),
            size = Size(walletW * 0.52f, walletH * 0.28f),
            cornerRadius = CornerRadius(walletW * 0.08f, walletW * 0.08f)
        )
        // Dark interior pocket shadow strip
        drawRoundRect(
            color = ForestInk.copy(alpha = 0.55f),
            topLeft = Offset(walletLeft + walletW * 0.08f, walletTop + walletH * 0.02f),
            size = Size(walletW * 0.84f, walletH * 0.14f),
            cornerRadius = CornerRadius(walletW * 0.06f, walletW * 0.06f)
        )

        // 2) Walking & hopping coins (clipped below the wallet pocket lip so they vanish inside!)
        val coinRadius = h * 0.115f
        for (i in 0 until coinCount) {
            val localP = (phase + i.toFloat() / coinCount) % 1f
            if (localP > 0.90f) continue // resting inside wallet before next cycle

            val coinPos: Offset
            val coinAlpha: Float
            val coinTilt: Float
            val coinSpinScaleX: Float

            when {
                // Fade in calmly at the far left
                localP < 0.10f -> {
                    val u = localP / 0.10f
                    val eased = u * u * (3f - 2f * u)
                    coinPos = Offset(w * 0.08f + eased * w * 0.05f, groundY - coinRadius)
                    coinAlpha = eased
                    coinTilt = 0f
                    coinSpinScaleX = 1f
                }
                // Deliberate, cheerful unhurried walking hops along the ground path
                localP < 0.58f -> {
                    val u = (localP - 0.10f) / 0.48f
                    val easedX = u * 0.96f + 0.04f * (1f - cos(u * PI.toFloat())) * 0.5f
                    val x = w * 0.13f + easedX * (walletLeft - w * 0.17f)
                    val stepBounce = abs(sin(u * 3f * PI.toFloat()))
                    val y = groundY - coinRadius - stepBounce * h * 0.115f
                    coinPos = Offset(x, y)
                    coinAlpha = 1f
                    coinTilt = sin(u * 6f * PI.toFloat()) * 11f
                    coinSpinScaleX = 0.84f + 0.16f * abs(cos(u * 2f * PI.toFloat()))
                }
                // Graceful slow arc jump aimed right above the open wallet slot
                localP < 0.79f -> {
                    val u = (localP - 0.58f) / 0.21f
                    val eased = u * u * (3f - 2f * u)
                    val startX = walletLeft - w * 0.04f
                    val startY = groundY - coinRadius
                    val targetX = walletCenterX
                    val targetY = walletSlotY - coinRadius * 0.95f
                    val x = startX + (targetX - startX) * eased
                    val arcLift = sin(u * PI.toFloat()) * h * 0.25f
                    val y = startY + (targetY - startY) * eased - arcLift
                    coinPos = Offset(x, y)
                    coinAlpha = 1f
                    coinTilt = eased * 82f
                    coinSpinScaleX = 0.88f + 0.12f * cos(u * PI.toFloat())
                }
                // Plop straight down inside the open wallet pocket
                else -> {
                    val u = (localP - 0.79f) / 0.11f
                    val eased = u * u
                    val startY = walletSlotY - coinRadius * 0.95f
                    val endY = walletTop + walletH * 0.34f
                    coinPos = Offset(walletCenterX, startY + (endY - startY) * eased)
                    coinAlpha = (1f - eased * 0.85f).coerceIn(0f, 1f)
                    coinTilt = 82f + eased * 20f
                    coinSpinScaleX = 0.92f
                }
            }

            // Soft coin shadow while walking on the path
            if (localP < 0.58f) {
                val heightAboveGround = ((groundY - coinRadius) - coinPos.y).coerceAtLeast(0f)
                val sScale = (1f - heightAboveGround / (h * 0.30f)).coerceIn(0.45f, 1f)
                drawOval(
                    color = ForestInk.copy(alpha = 0.12f * coinAlpha * sScale),
                    topLeft = Offset(coinPos.x - coinRadius * 0.72f * sScale, groundY - h * 0.02f),
                    size = Size(coinRadius * 1.44f * sScale, h * 0.04f)
                )
            }

            // Clip so coins sliding into the wallet vanish smoothly behind the front flap
            clipRect(left = 0f, top = 0f, right = w, bottom = if (localP >= 0.78f) walletTop + walletH * 0.26f else h) {
                drawGeometricCoin(
                    center = coinPos,
                    radius = coinRadius,
                    alpha = coinAlpha,
                    tiltDeg = coinTilt,
                    scaleX = coinSpinScaleX
                )
            }
        }

        // 3) Wallet FRONT pouch (no eyes, no face — pure crisp stitched RD leather wallet!)
        drawRoundRect(
            brush = Brush.linearGradient(listOf(RdGreen, RdDeep)),
            topLeft = Offset(walletLeft, walletTop + walletH * 0.10f),
            size = Size(walletW, walletH * 0.90f),
            cornerRadius = CornerRadius(walletW * 0.16f, walletW * 0.16f)
        )
        // Subtle stitched seam line along top rim of front pouch
        drawLine(
            color = RdLime.copy(alpha = 0.55f),
            start = Offset(walletLeft + walletW * 0.10f, walletTop + walletH * 0.18f),
            end = Offset(walletLeft + walletW * 0.90f, walletTop + walletH * 0.18f),
            strokeWidth = h * 0.015f,
            cap = StrokeCap.Round,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(walletW * 0.08f, walletW * 0.06f), 0f)
        )
        // Geometric side clasp flap + snap button (gives unmistakable wallet silhouette)
        val claspW = walletW * 0.34f
        val claspH = walletH * 0.28f
        val claspLeft = walletLeft + walletW - claspW + walletW * 0.04f
        val claspTop = walletTop + walletH * 0.42f
        drawRoundRect(
            color = RdDeep,
            topLeft = Offset(claspLeft, claspTop),
            size = Size(claspW, claspH),
            cornerRadius = CornerRadius(claspH * 0.5f, claspH * 0.5f)
        )
        drawCircle(
            color = CoinGold,
            radius = claspH * 0.24f,
            center = Offset(claspLeft + claspH * 0.52f, claspTop + claspH * 0.5f)
        )

        // Subtle celebratory glint pips popping above wallet lip on each coin catch
        if (walletImpact > 0.08f) {
            val lift = walletImpact * h * 0.14f
            val pipAlpha = walletImpact
            val pipY = backTop - h * 0.08f - lift
            drawLine(
                color = CoinGold.copy(alpha = pipAlpha),
                start = Offset(walletCenterX, pipY + h * 0.05f),
                end = Offset(walletCenterX, pipY - h * 0.03f),
                strokeWidth = h * 0.025f,
                cap = StrokeCap.Round
            )
            drawLine(
                color = RdLime.copy(alpha = pipAlpha),
                start = Offset(walletCenterX - w * 0.06f, pipY + h * 0.07f),
                end = Offset(walletCenterX - w * 0.10f, pipY + h * 0.01f),
                strokeWidth = h * 0.022f,
                cap = StrokeCap.Round
            )
            drawLine(
                color = RdSage.copy(alpha = pipAlpha),
                start = Offset(walletCenterX + w * 0.06f, pipY + h * 0.07f),
                end = Offset(walletCenterX + w * 0.10f, pipY + h * 0.01f),
                strokeWidth = h * 0.022f,
                cap = StrokeCap.Round
            )
        }
    }
}

private fun DrawScope.drawGeometricCoin(
    center: Offset,
    radius: Float,
    alpha: Float,
    tiltDeg: Float,
    scaleX: Float
) {
    rotate(degrees = tiltDeg, pivot = center) {
        val w = radius * 2f * scaleX
        val h = radius * 2f
        val topLeft = Offset(center.x - w / 2f, center.y - h / 2f)
        // Outer coin rim
        drawOval(
            color = CoinGoldRim.copy(alpha = alpha),
            topLeft = topLeft,
            size = Size(w, h)
        )
        // Inner warm gold face
        val inset = radius * 0.14f
        drawOval(
            color = CoinGold.copy(alpha = alpha),
            topLeft = Offset(topLeft.x + inset * scaleX, topLeft.y + inset),
            size = Size(w - inset * 2f * scaleX, h - inset * 2f)
        )
        // Center crisp embossed diamond glint (clean geometric currency mark, no text clutter)
        val innerR = radius * 0.44f
        val diamond = Path().apply {
            moveTo(center.x, center.y - innerR)
            lineTo(center.x + innerR * 0.72f * scaleX, center.y)
            lineTo(center.x, center.y + innerR)
            lineTo(center.x - innerR * 0.72f * scaleX, center.y)
            close()
        }
        drawPath(
            path = diamond,
            color = CoinHighlight.copy(alpha = alpha * 0.85f)
        )
        // Crisp inner ring
        drawOval(
            color = CoinGoldRim.copy(alpha = alpha * 0.45f),
            topLeft = Offset(topLeft.x + inset * 1.8f * scaleX, topLeft.y + inset * 1.8f),
            size = Size(w - inset * 3.6f * scaleX, h - inset * 3.6f),
            style = Stroke(width = radius * 0.08f)
        )
    }
}

/** Gentle, slower staggered hopping dots indicator. */
@Composable
fun RdHoppingDots(
    dotCount: Int = 3,
    dotSize: Dp = 8.dp,
    dotColor: Color = RdGreen,
    animated: Boolean = true,
    modifier: Modifier = Modifier
) {
    val progress = if (animated) {
        val transition = rememberInfiniteTransition(label = "hopping_dots")
        val p by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2200, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "hopping_dots_progress"
        )
        p
    } else {
        0f
    }

    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(dotSize * 0.75f),
        verticalAlignment = Alignment.CenterVertically
    ) {
        repeat(dotCount) { idx ->
            val phase = (progress + idx * 0.24f) % 1f
            val lift = if (animated) sin(phase * PI.toFloat()).coerceAtLeast(0f) else 0f
            Box(
                modifier = Modifier
                    .offset { IntOffset(0, (-lift * dotSize.toPx() * 0.75f).roundToInt()) }
                    .graphicsLayer {
                        val s = 0.88f + lift * 0.22f
                        scaleX = s
                        scaleY = s
                        alpha = 0.45f + lift * 0.55f
                    }
                    .size(dotSize)
                    .background(if (idx == 1) CoinGold else dotColor, CircleShape)
            )
        }
    }
}
