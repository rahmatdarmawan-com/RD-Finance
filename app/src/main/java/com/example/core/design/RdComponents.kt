package com.example.core.design

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.runtime.getValue
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.BusinessCenter
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Celebration
import androidx.compose.material.icons.filled.Construction
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.FolderSpecial
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Label
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.MedicalServices
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.VolunteerActivism
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.core.common.DateUtilsId
import com.example.core.domain.AccountKind
import com.example.core.domain.WorkspaceType
import com.example.ui.theme.ForestInk
import com.example.ui.theme.RdDeep
import com.example.ui.theme.RdGreen
import com.example.ui.theme.RdLime
import com.example.ui.theme.RdMint
import com.example.ui.theme.RdPositive
import com.example.ui.theme.RdSage

/** Custom playful geometric RD Finance emblem rendered with native Canvas. */
@Composable
fun RdLogoMark(
    size: Dp = 56.dp,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(size)
            .semantics { contentDescription = "Logo RD Finance" },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size)) {
            val w = this.size.width
            val h = this.size.height
            drawRoundRect(
                brush = Brush.linearGradient(listOf(RdDeep, RdGreen)),
                size = Size(w, h),
                cornerRadius = CornerRadius(w * 0.28f, h * 0.28f)
            )
            // Soft geometric sage quarter circle
            drawCircle(
                color = RdSage.copy(alpha = 0.28f),
                radius = w * 0.34f,
                center = Offset(w * 0.85f, h * 0.18f)
            )
            // Inner lime rounded wallet bar
            drawRoundRect(
                color = RdLime,
                topLeft = Offset(w * 0.17f, h * 0.27f),
                size = Size(w * 0.66f, h * 0.46f),
                cornerRadius = CornerRadius(w * 0.14f, h * 0.14f)
            )
            // Positive growth coin dot
            drawCircle(
                color = RdPositive,
                radius = w * 0.085f,
                center = Offset(w * 0.78f, h * 0.27f)
            )
        }
        Text(
            text = "RD",
            style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = FontWeight.Bold,
                color = ForestInk
            )
        )
    }
}

/**
 * Gen-Z playground neo-sticker hero card: crisp ForestInk outline, hard offset shadow,
 * flat electric-lime color block, subtle dot-grid texture, and tiny playful geometric marks.
 * Zero glassy gradients or generic translucent circle blobs.
 */
@Composable
fun RdHeroGeometricCard(
    containerColor: Color = RdLime,
    shadowColor: Color = ForestInk,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(end = 5.dp, bottom = 5.dp)
    ) {
        // Hard offset sticker shadow
        Box(
            modifier = Modifier
                .matchParentSize()
                .padding(start = 5.dp, top = 5.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(shadowColor)
        )
        // Main crisp ink-bordered card
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(containerColor)
                .border(
                    width = 2.dp,
                    color = ForestInk,
                    shape = RoundedCornerShape(22.dp)
                )
        ) {
            // Subtle architectural dot grid + playful corner spark mark
            Canvas(modifier = Modifier.matchParentSize()) {
                val step = 18.dp.toPx()
                val dotR = 1.35.dp.toPx()
                var x = step * 0.7f
                while (x < size.width - step * 0.3f) {
                    var y = step * 0.7f
                    while (y < size.height - step * 0.3f) {
                        drawCircle(
                            color = ForestInk.copy(alpha = 0.08f),
                            radius = dotR,
                            center = Offset(x, y)
                        )
                        y += step
                    }
                    x += step
                }
                // Small flat corner ticket tab decoration (top-right behind eye button area)
                drawRoundRect(
                    color = ForestInk.copy(alpha = 0.08f),
                    topLeft = Offset(size.width - 74.dp.toPx(), -14.dp.toPx()),
                    size = Size(88.dp.toPx(), 42.dp.toPx()),
                    cornerRadius = CornerRadius(14.dp.toPx(), 14.dp.toPx())
                )
            }
            Box(modifier = Modifier.padding(18.dp)) {
                content()
            }
        }
    }
}

/** Playful Gen-Z sticker card with crisp ink border and optional hard offset shadow. */
@Composable
fun RdStickerCard(
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerLowest,
    borderColor: Color = ForestInk,
    shadowOffset: Dp = 3.dp,
    cornerRadius: Dp = 18.dp,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val opaqueContainer = if (containerColor.alpha < 1f) {
        androidx.compose.ui.graphics.Color(
            red = containerColor.red * containerColor.alpha + com.example.ui.theme.RdPaper.red * (1f - containerColor.alpha),
            green = containerColor.green * containerColor.alpha + com.example.ui.theme.RdPaper.green * (1f - containerColor.alpha),
            blue = containerColor.blue * containerColor.alpha + com.example.ui.theme.RdPaper.blue * (1f - containerColor.alpha),
            alpha = 1f
        )
    } else {
        containerColor
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(end = shadowOffset, bottom = shadowOffset)
    ) {
        if (shadowOffset > 0.dp) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .padding(start = shadowOffset, top = shadowOffset)
                    .clip(RoundedCornerShape(cornerRadius))
                    .background(borderColor)
            )
        }
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(cornerRadius),
            color = opaqueContainer,
            border = BorderStroke(1.75.dp, borderColor)
        ) {
            content()
        }
    }
}

/** Accessible pill badge combining an icon and text so status is never conveyed by color alone. */
@Composable
fun RdStatusPill(
    text: String,
    containerColor: Color,
    contentColor: Color,
    icon: ImageVector? = null,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        color = containerColor,
        contentColor = contentColor
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp)
                )
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold)
            )
        }
    }
}

/** Playful geometric empty state card for zero-data screens. */
@Composable
fun RdEmptyStateCard(
    title: String,
    body: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    actionTestTag: String = "empty_action_button",
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        tonalElevation = 1.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Canvas(modifier = Modifier.size(88.dp)) {
                val w = size.width
                val h = size.height
                drawCircle(color = RdLime.copy(alpha = 0.65f), radius = w * 0.42f, center = Offset(w * 0.5f, h * 0.5f))
                drawRoundRect(
                    color = RdGreen,
                    topLeft = Offset(w * 0.22f, h * 0.32f),
                    size = Size(w * 0.56f, h * 0.36f),
                    cornerRadius = CornerRadius(18f, 18f)
                )
                drawRoundRect(
                    color = RdMint,
                    topLeft = Offset(w * 0.30f, h * 0.42f),
                    size = Size(w * 0.24f, h * 0.08f),
                    cornerRadius = CornerRadius(8f, 8f)
                )
                drawCircle(color = RdSage, radius = w * 0.09f, center = Offset(w * 0.72f, h * 0.30f))
            }
            Spacer(Modifier.height(14.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            if (actionLabel != null && onAction != null) {
                Spacer(Modifier.height(16.dp))
                Button(
                    onClick = onAction,
                    modifier = Modifier.testTag(actionTestTag),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(actionLabel)
                }
            }
        }
    }
}

/** Accessible period selector ensuring 48.dp minimum touch targets on arrow buttons. */
@Composable
fun RdMonthSelector(
    yearMonth: String,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(
                onClick = onPrevious,
                modifier = Modifier.testTag("month_prev_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                    contentDescription = "Bulan sebelumnya"
                )
            }
            val reduceMotion = com.example.ui.theme.LocalReduceMotion.current
            if (reduceMotion) {
                Text(
                    text = DateUtilsId.formatMonthLabel(yearMonth),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface
                )
            } else {
                AnimatedContent(
                    targetState = yearMonth,
                    transitionSpec = {
                        val forward = targetState >= initialState
                        (slideInHorizontally(RdMotion.quickTween(200)) { if (forward) it / 4 else -it / 4 } + fadeIn(RdMotion.quickTween(180)))
                            .togetherWith(slideOutHorizontally(RdMotion.quickTween(180)) { if (forward) -it / 4 else it / 4 } + fadeOut(RdMotion.quickTween(150)))
                    },
                    label = "month_label_swap"
                ) { ym ->
                    Text(
                        text = DateUtilsId.formatMonthLabel(ym),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
            IconButton(
                onClick = onNext,
                modifier = Modifier.testTag("month_next_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = "Bulan berikutnya"
                )
            }
        }
    }
}

@Composable
fun IconBadge(
    icon: ImageVector,
    containerColor: Color,
    iconTint: Color,
    size: Dp = 42.dp
) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(containerColor),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(20.dp)
        )
    }
}

fun workspaceIconForType(type: WorkspaceType): ImageVector = when (type) {
    WorkspaceType.PERSONAL -> Icons.Filled.Person
    WorkspaceType.FAMILY -> Icons.Filled.Home
    WorkspaceType.ORGANIZATION -> Icons.Filled.Groups
    WorkspaceType.BUSINESS -> Icons.Filled.BusinessCenter
    WorkspaceType.PROJECT -> Icons.Filled.FolderSpecial
}

fun accountIconForKind(kind: AccountKind): ImageVector = when (kind) {
    AccountKind.CASH -> Icons.Filled.Payments
    AccountKind.BANK -> Icons.Filled.AccountBalance
    AccountKind.EWALLET -> Icons.Filled.AccountBalanceWallet
    AccountKind.INVESTMENT -> Icons.Filled.ShowChart
}

fun categoryIconForKey(key: String): ImageVector = when (key) {
    "payments" -> Icons.Filled.Payments
    "trending_up" -> Icons.Filled.TrendingUp
    "restaurant" -> Icons.Filled.Restaurant
    "directions_car" -> Icons.Filled.DirectionsCar
    "shopping_bag" -> Icons.Filled.ShoppingBag
    "shopping_cart" -> Icons.Filled.ShoppingCart
    "receipt_long" -> Icons.Filled.ReceiptLong
    "celebration" -> Icons.Filled.Celebration
    "medical_services" -> Icons.Filled.MedicalServices
    "storefront" -> Icons.Filled.Storefront
    "inventory" -> Icons.Filled.Inventory2
    "settings" -> Icons.Filled.Settings
    "local_shipping" -> Icons.Filled.LocalShipping
    "campaign" -> Icons.Filled.Campaign
    "volunteer_activism" -> Icons.Filled.VolunteerActivism
    "savings" -> Icons.Filled.Savings
    "school" -> Icons.Filled.School
    "construction" -> Icons.Filled.Construction
    "group" -> Icons.Filled.Group
    "account_balance" -> Icons.Filled.AccountBalance
    "card" -> Icons.Filled.CreditCard
    else -> Icons.Filled.Label
}
