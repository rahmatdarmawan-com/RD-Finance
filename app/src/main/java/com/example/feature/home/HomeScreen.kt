package com.example.feature.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import com.example.R
import com.example.core.common.CurrencyFormatter
import com.example.core.common.DateUtilsId
import com.example.core.database.TransactionEntity
import com.example.core.design.IconBadge
import com.example.core.design.RdAnimatedReveal
import com.example.core.design.RdEmptyStateCard
import com.example.core.design.RdHeroGeometricCard
import com.example.core.design.RdMonthSelector
import com.example.core.design.RdMotion
import com.example.core.design.rdBounceClick
import com.example.ui.theme.LocalReduceMotion
import com.example.core.design.RdStatusPill
import com.example.core.design.accountIconForKind
import com.example.core.design.categoryIconForKey
import com.example.core.domain.AccountKind
import com.example.core.domain.BudgetStatus
import com.example.core.domain.LedgerCalculator
import com.example.core.domain.TransactionStatus
import com.example.core.domain.TransactionType
import com.example.core.domain.WorkspaceSnapshot
import com.example.ui.theme.ForestInk
import com.example.ui.theme.RdLime
import com.example.ui.theme.RdMint
import com.example.ui.theme.RdNegative
import com.example.ui.theme.RdNegativeContainer
import com.example.ui.theme.RdPaper
import com.example.ui.theme.RdPositive
import com.example.ui.theme.RdPositiveContainer
import com.example.ui.theme.RdSage
import com.example.ui.theme.RdWarning
import com.example.ui.theme.RdWarningContainer
import com.example.core.database.UserPreferences
import com.example.core.domain.WorkspaceType
import com.example.ui.theme.TabularAmountStyle

@Composable
fun HomeScreen(
    snapshot: WorkspaceSnapshot?,
    yearMonth: String,
    balanceHidden: Boolean,
    goldPricePerGramIdr: Long = UserPreferences.DEFAULT_GOLD_PRICE_PER_GRAM_IDR,
    haulStartDateMillis: Long? = null,
    contentPadding: PaddingValues,
    onToggleHideBalance: () -> Unit,
    onShiftMonth: (Int) -> Unit,
    onQuickRecord: (TransactionType) -> Unit,
    onOpenAccounts: () -> Unit,
    onOpenBudgets: () -> Unit,
    onOpenTransactions: () -> Unit,
    onOpenSharia: () -> Unit = {},
    onSaveZakatSettings: (goldPricePerGramIdr: Long, haulStartDateMillis: Long?) -> Unit = { _, _ -> },
    onSelectTransaction: (TransactionEntity) -> Unit
) {
    var showZakatDialog by remember { mutableStateOf(false) }
    val summary = remember(snapshot) {
        snapshot?.let { LedgerCalculator.computeCashflowSummary(it) }
    }
    val accountBalances = remember(snapshot) {
        snapshot?.let { LedgerCalculator.computeAccountBalances(it) }.orEmpty()
    }
    val activeAccounts = remember(accountBalances) {
        accountBalances.filter { it.account.archivedAtUtc == null }
    }
    val recentTxs = remember(snapshot) {
        snapshot?.transactions
            ?.sortedByDescending { it.occurredAtUtc }
            ?.take(6)
            .orEmpty()
    }
    val accMap = remember(snapshot) { snapshot?.accounts?.associateBy { it.id }.orEmpty() }
    val catMap = remember(snapshot) { snapshot?.categories?.associateBy { it.id }.orEmpty() }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = contentPadding.calculateTopPadding() + 8.dp,
            bottom = contentPadding.calculateBottomPadding() + 92.dp
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            RdMonthSelector(
                yearMonth = yearMonth,
                onPrevious = { onShiftMonth(-1) },
                onNext = { onShiftMonth(1) }
            )
        }

        item {
            val reduceMotion = LocalReduceMotion.current
            RdAnimatedReveal(delayMillis = 0) {
                RdHeroGeometricCard {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = RdPaper,
                                border = BorderStroke(1.5.dp, ForestInk)
                            ) {
                                Text(
                                    text = stringResource(R.string.balance_total),
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = ForestInk,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = RdPaper,
                                border = BorderStroke(1.5.dp, ForestInk)
                            ) {
                                IconButton(
                                    onClick = onToggleHideBalance,
                                    modifier = Modifier.testTag("toggle_balance_visibility_button")
                                ) {
                                    Icon(
                                        imageVector = if (balanceHidden) Icons.Filled.Visibility else Icons.Filled.VisibilityOff,
                                        contentDescription = stringResource(R.string.balance_hidden_cd),
                                        tint = ForestInk
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        val balanceText = CurrencyFormatter.formatIdr(summary?.totalBalanceMinor ?: 0L, hidden = balanceHidden)
                        if (reduceMotion) {
                            Text(
                                text = balanceText,
                                style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Bold).merge(TabularAmountStyle),
                                color = ForestInk,
                                modifier = Modifier.testTag("home_total_balance_text")
                            )
                        } else {
                            AnimatedContent(
                                targetState = balanceText,
                                transitionSpec = {
                                    (fadeIn(RdMotion.quickTween(190)) + slideInVertically(RdMotion.quickTween(200)) { it / 3 })
                                        .togetherWith(fadeOut(RdMotion.quickTween(140)) + slideOutVertically(RdMotion.quickTween(140)) { -it / 3 })
                                },
                                label = "hero_balance_swap"
                            ) { txt ->
                                Text(
                                    text = txt,
                                    style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Bold).merge(TabularAmountStyle),
                                    color = ForestInk,
                                    modifier = Modifier.testTag("home_total_balance_text")
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        if (summary != null) {
                            Box(
                                modifier = Modifier.graphicsLayer {
                                    rotationZ = if (summary.isLedgerBalanced) -1.8f else 1.2f
                                }
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = if (summary.isLedgerBalanced) ForestInk else RdNegative,
                                    border = BorderStroke(1.5.dp, ForestInk)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (summary.isLedgerBalanced) Icons.Filled.CheckCircle else Icons.Filled.ErrorOutline,
                                            contentDescription = null,
                                            tint = if (summary.isLedgerBalanced) RdLime else RdPaper,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = if (summary.isLedgerBalanced) "SEIMBANG" else "PERLU CEK",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = if (summary.isLedgerBalanced) RdLime else RdPaper
                                        )
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(16.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            HeroFlowBox(
                                label = "Masuk",
                                amount = CurrencyFormatter.formatIdr(summary?.incomeMinor ?: 0L, hidden = balanceHidden),
                                icon = Icons.Filled.ArrowDownward,
                                tileColor = RdPositiveContainer,
                                badgeColor = RdPositive,
                                modifier = Modifier.weight(1f)
                            )
                            HeroFlowBox(
                                label = "Keluar",
                                amount = CurrencyFormatter.formatIdr(summary?.netExpenseMinor ?: 0L, hidden = balanceHidden),
                                icon = Icons.Filled.ArrowUpward,
                                tileColor = RdNegativeContainer,
                                badgeColor = RdNegative,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }

        // Quick Actions
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                QuickActionTile("Masuk", Icons.Filled.ArrowDownward, RdPositiveContainer, RdPositive, "quick_income_btn", Modifier.weight(1f)) {
                    onQuickRecord(TransactionType.INCOME)
                }
                QuickActionTile("Keluar", Icons.Filled.ArrowUpward, RdNegativeContainer, RdNegative, "quick_expense_btn", Modifier.weight(1f)) {
                    onQuickRecord(TransactionType.EXPENSE)
                }
                QuickActionTile("Transfer", Icons.Filled.SwapHoriz, RdMint.copy(alpha = 0.55f), ForestInk, "quick_transfer_btn", Modifier.weight(1f)) {
                    onQuickRecord(TransactionType.TRANSFER)
                }
                QuickActionTile("Rekening", Icons.Filled.AccountBalanceWallet, RdLime.copy(alpha = 0.65f), ForestInk, "quick_accounts_btn", Modifier.weight(1f)) {
                    onOpenAccounts()
                }
            }
        }

        // Accounts strip
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Rekening (${activeAccounts.size})",
                    style = MaterialTheme.typography.titleMedium,
                    color = ForestInk
                )
                TextButton(
                    onClick = onOpenAccounts,
                    modifier = Modifier.testTag("home_manage_accounts_button")
                ) {
                    Text("Kelola")
                }
            }
            if (activeAccounts.isEmpty()) {
                RdEmptyStateCard(
                    title = stringResource(R.string.empty_account_title),
                    body = stringResource(R.string.empty_account_body),
                    actionLabel = "Tambah Rekening",
                    onAction = onOpenAccounts,
                    actionTestTag = "home_add_first_account_button"
                )
            } else {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(activeAccounts, key = { it.account.id }) { item ->
                        val kind = AccountKind.fromCode(item.account.kind)
                        Surface(
                            modifier = Modifier
                                .width(176.dp)
                                .clickable { onOpenAccounts() },
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLowest,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = accountIconForKind(kind),
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = kind.labelId,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = item.account.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = ForestInk,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = CurrencyFormatter.formatIdr(item.balanceMinor, hidden = balanceHidden),
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold).merge(TabularAmountStyle),
                                    color = if (item.balanceMinor < 0L) RdNegative else ForestInk,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                    item {
                        Surface(
                            modifier = Modifier
                                .width(120.dp)
                                .height(104.dp)
                                .clickable { onOpenAccounts() },
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = null, tint = ForestInk)
                                Spacer(Modifier.height(4.dp))
                                Text("Tambah", style = MaterialTheme.typography.labelLarge, color = ForestInk)
                            }
                        }
                    }
                }
            }
        }

        // Budget Summary
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Budget Bulan Ini",
                    style = MaterialTheme.typography.titleMedium,
                    color = ForestInk
                )
                TextButton(
                    onClick = onOpenBudgets,
                    modifier = Modifier.testTag("home_manage_budgets_button")
                ) {
                    Text("Atur")
                }
            }
            val budgets = summary?.budgetComparisons.orEmpty()
            if (budgets.isEmpty()) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenBudgets() },
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLowest
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = stringResource(R.string.empty_budget_title),
                            style = MaterialTheme.typography.titleSmall,
                            color = ForestInk
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = stringResource(R.string.empty_budget_body),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenBudgets() },
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLowest
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        budgets.take(3).forEach { cmp ->
                            val (statusBg, statusFg, statusIcon) = when (cmp.status) {
                                BudgetStatus.OVER -> Triple(RdNegativeContainer, RdNegative, Icons.Filled.ErrorOutline)
                                BudgetStatus.WARNING -> Triple(RdWarningContainer, RdWarning, Icons.Filled.Warning)
                                else -> Triple(RdPositiveContainer, RdPositive, Icons.Filled.CheckCircle)
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(cmp.category.name, style = MaterialTheme.typography.titleSmall, color = ForestInk)
                                    RdStatusPill(cmp.status.labelId, statusBg, statusFg, statusIcon)
                                }
                                val reduceMotion = LocalReduceMotion.current
                                val animatedProgress by animateFloatAsState(
                                    targetValue = cmp.ratio.coerceIn(0f, 1f),
                                    animationSpec = if (reduceMotion) androidx.compose.animation.core.snap() else RdMotion.quickTween(550),
                                    label = "home_budget_progress"
                                )
                                LinearProgressIndicator(
                                    progress = { animatedProgress },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                        .clip(RoundedCornerShape(99.dp)),
                                    color = statusFg,
                                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                                )
                                Text(
                                    text = "${CurrencyFormatter.formatIdr(cmp.actualMinor, balanceHidden)} / ${CurrencyFormatter.formatIdr(cmp.limitMinor, balanceHidden)}",
                                    style = MaterialTheme.typography.labelSmall.merge(TabularAmountStyle),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        // Personal Zakat Mal & Haul Summary (only for Personal workspace)
        if (snapshot?.workspace?.type == WorkspaceType.PERSONAL.name) {
            item {
                ZakatHomeCard(
                    totalBalanceMinor = summary?.totalBalanceMinor ?: 0L,
                    goldPricePerGramIdr = goldPricePerGramIdr,
                    haulStartDateMillis = haulStartDateMillis,
                    balanceHidden = balanceHidden,
                    onEditSettings = { showZakatDialog = true },
                    onOpenShariaCalculator = onOpenSharia
                )
            }
        }

        // Recent Transactions
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Aktivitas Terbaru",
                    style = MaterialTheme.typography.titleMedium,
                    color = ForestInk
                )
                if (recentTxs.isNotEmpty()) {
                    TextButton(onClick = onOpenTransactions) {
                        Text("Lihat Semua")
                    }
                }
            }
        }

        if (recentTxs.isEmpty()) {
            item {
                RdEmptyStateCard(
                    title = stringResource(R.string.empty_tx_title),
                    body = stringResource(R.string.empty_tx_body),
                    actionLabel = stringResource(R.string.quick_add_prompt),
                    onAction = { onQuickRecord(TransactionType.EXPENSE) },
                    actionTestTag = "home_first_tx_button"
                )
            }
        } else {
            items(recentTxs, key = { it.id }) { tx ->
                TransactionRowCard(
                    tx = tx,
                    accountName = accMap[tx.accountId]?.name ?: "-",
                    toAccountName = tx.toAccountId?.let { accMap[it]?.name },
                    categoryName = tx.categoryId?.let { catMap[it]?.name },
                    categoryIconKey = tx.categoryId?.let { catMap[it]?.iconKey },
                    balanceHidden = balanceHidden,
                    onClick = { onSelectTransaction(tx) }
                )
            }
        }
    }

    if (showZakatDialog) {
        ZakatSettingsDialog(
            initialGoldPricePerGramIdr = goldPricePerGramIdr,
            initialHaulStartDateMillis = haulStartDateMillis,
            onDismiss = { showZakatDialog = false },
            onSave = { price, haul ->
                showZakatDialog = false
                onSaveZakatSettings(price, haul)
            }
        )
    }
}

@Composable
private fun HeroFlowBox(
    label: String,
    amount: String,
    icon: ImageVector,
    tileColor: Color,
    badgeColor: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.padding(end = 2.dp, bottom = 2.dp)
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .padding(start = 2.dp, top = 2.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(ForestInk)
        )
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            color = tileColor,
            border = BorderStroke(1.5.dp, ForestInk)
        ) {
            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(20.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(badgeColor),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(icon, contentDescription = null, tint = RdPaper, modifier = Modifier.size(13.dp))
                    }
                    Text(
                        label,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = ForestInk
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = amount,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold).merge(TabularAmountStyle),
                    color = ForestInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun QuickActionTile(
    label: String,
    icon: ImageVector,
    bg: Color,
    fg: Color,
    testTag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .padding(end = 2.dp, bottom = 2.dp)
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .padding(start = 2.dp, top = 2.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(ForestInk)
        )
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .testTag(testTag)
                .rdBounceClick(pressedScale = 0.93f, onClick = onClick),
            shape = RoundedCornerShape(16.dp),
            color = RdPaper,
            border = BorderStroke(1.5.dp, ForestInk)
        ) {
            Column(
                modifier = Modifier.padding(vertical = 11.dp, horizontal = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                IconBadge(icon = icon, containerColor = bg, iconTint = fg, size = 36.dp)
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = ForestInk,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
fun TransactionRowCard(
    tx: TransactionEntity,
    accountName: String,
    toAccountName: String?,
    categoryName: String?,
    categoryIconKey: String?,
    balanceHidden: Boolean,
    onClick: () -> Unit
) {
    val type = TransactionType.fromCode(tx.type)
    val isVoided = tx.status == TransactionStatus.VOIDED.name
    val (bg, fg, icon) = when {
        isVoided -> Triple(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant, Icons.Filled.ErrorOutline)
        type == TransactionType.INCOME -> Triple(RdPositiveContainer, RdPositive, categoryIconForKey(categoryIconKey ?: "payments"))
        type == TransactionType.REFUND -> Triple(RdPositiveContainer, RdPositive, Icons.AutoMirrored.Filled.CompareArrows)
        type == TransactionType.TRANSFER -> Triple(RdMint.copy(alpha = 0.6f), ForestInk, Icons.Filled.SwapHoriz)
        type == TransactionType.OPENING_BALANCE -> Triple(RdLime.copy(alpha = 0.7f), ForestInk, Icons.Filled.AccountBalanceWallet)
        else -> Triple(RdNegativeContainer, RdNegative, categoryIconForKey(categoryIconKey ?: "receipt_long"))
    }
    val title = when (type) {
        TransactionType.TRANSFER -> "$accountName → ${toAccountName ?: "-"}"
        TransactionType.OPENING_BALANCE -> "Saldo Awal • $accountName"
        TransactionType.REFUND -> "Refund • ${categoryName ?: accountName}"
        else -> categoryName ?: type.labelId
    }
    val amountPrefix = when (type) {
        TransactionType.INCOME, TransactionType.REFUND, TransactionType.OPENING_BALANCE -> "+"
        TransactionType.EXPENSE -> "-"
        TransactionType.TRANSFER -> ""
    }
    val amountColor = when {
        isVoided -> MaterialTheme.colorScheme.onSurfaceVariant
        type == TransactionType.INCOME || type == TransactionType.REFUND -> RdPositive
        type == TransactionType.EXPENSE -> RdNegative
        else -> ForestInk
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            IconBadge(icon = icon, containerColor = bg, iconTint = fg, size = 40.dp)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = if (isVoided) MaterialTheme.colorScheme.onSurfaceVariant else ForestInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val subtitle = buildString {
                    append(DateUtilsId.formatDateShort(tx.occurredAtUtc))
                    append(" • ")
                    append(accountName)
                    if (tx.note.isNotBlank()) {
                        append(" • ")
                        append(tx.note)
                    }
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (isVoided || tx.revisionNumber > 1 || tx.feeMinor > 0L) {
                    Spacer(Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (isVoided) {
                            RdStatusPill("Dibatalkan", MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (tx.revisionNumber > 1) {
                            RdStatusPill("Rev #${tx.revisionNumber}", RdLime.copy(alpha = 0.6f), ForestInk)
                        }
                        if (tx.feeMinor > 0L) {
                            RdStatusPill("Biaya ${CurrencyFormatter.formatIdr(tx.feeMinor, balanceHidden)}", RdWarningContainer, RdWarning)
                        }
                    }
                }
            }
            Text(
                text = if (balanceHidden) "Rp ••••" else "$amountPrefix${CurrencyFormatter.formatIdr(tx.amountMinor)}",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold).merge(TabularAmountStyle),
                color = amountColor
            )
        }
    }
}
