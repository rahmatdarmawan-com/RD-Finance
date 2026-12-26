package com.example.feature.reports

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.common.CurrencyFormatter
import com.example.core.common.DateUtilsId
import com.example.core.design.RdEmptyStateCard
import com.example.core.design.RdHeroGeometricCard
import com.example.core.design.RdMonthSelector
import com.example.core.design.RdMotion
import com.example.core.design.RdStatusPill
import com.example.core.design.RdStickerCard
import com.example.core.domain.BudgetStatus
import com.example.core.domain.LedgerCalculator
import com.example.core.domain.TransactionStatus
import com.example.core.domain.TransactionType
import com.example.core.domain.WorkspaceSnapshot
import com.example.ui.theme.ForestInk
import com.example.ui.theme.LocalReduceMotion
import com.example.ui.theme.RdGreen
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
import com.example.ui.theme.TabularAmountStyle
import java.util.Calendar
import java.util.TimeZone
import kotlin.math.roundToInt

private val ChartPalette = listOf(
    RdGreen,
    Color(0xFF42916F),
    Color(0xFFE09F3E),
    RdNegative,
    ForestInk,
    Color(0xFF5D7669),
    RdSage
)

private val IncomePalette = listOf(
    RdPositive,
    Color(0xFF3E8E68),
    Color(0xFF7CB88E),
    RdLime
)

private data class DailyReportInsights(
    val daysInMonth: Int,
    val dailyExpenseMinor: List<Long>,
    val peakDay: Int,
    val peakAmountMinor: Long,
    val activeTxCount: Int,
    val largestExpenseMinor: Long,
    val averageDailyExpenseMinor: Long
)

private fun computeDailyInsights(
    snapshot: WorkspaceSnapshot,
    yearMonth: String,
    netExpenseMinor: Long
): DailyReportInsights {
    val tz = TimeZone.getDefault()
    val (startUtc, endUtc) = DateUtilsId.monthBoundsUtc(yearMonth, tz)
    val cal = Calendar.getInstance(tz).apply { timeInMillis = startUtc }
    val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH).coerceIn(28, 31)
    val buckets = LongArray(daysInMonth)
    var txCount = 0
    var largestExpense = 0L

    snapshot.transactions.forEach { tx ->
        if (tx.workspaceId != snapshot.workspace.id) return@forEach
        if (tx.status != TransactionStatus.ACTIVE.name) return@forEach
        if (tx.occurredAtUtc < startUtc || tx.occurredAtUtc >= endUtc) return@forEach
        txCount += 1
        val type = TransactionType.fromCode(tx.type)
        val dayCal = Calendar.getInstance(tz).apply { timeInMillis = tx.occurredAtUtc }
        val dayIdx = (dayCal.get(Calendar.DAY_OF_MONTH) - 1).coerceIn(0, daysInMonth - 1)
        when (type) {
            TransactionType.EXPENSE -> {
                buckets[dayIdx] += tx.amountMinor
                if (tx.amountMinor > largestExpense) largestExpense = tx.amountMinor
            }
            TransactionType.TRANSFER -> {
                if (tx.feeMinor > 0L) buckets[dayIdx] += tx.feeMinor
            }
            TransactionType.REFUND -> {
                buckets[dayIdx] = (buckets[dayIdx] - tx.amountMinor).coerceAtLeast(0L)
            }
            else -> Unit
        }
    }

    var peakDay = 1
    var peakVal = 0L
    buckets.forEachIndexed { idx, value ->
        if (value > peakVal) {
            peakVal = value
            peakDay = idx + 1
        }
    }

    val activeDays = if (DateUtilsId.currentYearMonth() == yearMonth) {
        Calendar.getInstance(tz).get(Calendar.DAY_OF_MONTH).coerceIn(1, daysInMonth)
    } else {
        daysInMonth
    }
    val avgDaily = if (activeDays > 0) netExpenseMinor / activeDays else 0L

    return DailyReportInsights(
        daysInMonth = daysInMonth,
        dailyExpenseMinor = buckets.toList(),
        peakDay = peakDay,
        peakAmountMinor = peakVal,
        activeTxCount = txCount,
        largestExpenseMinor = largestExpense,
        averageDailyExpenseMinor = avgDaily
    )
}

@Composable
fun ReportsScreen(
    snapshot: WorkspaceSnapshot?,
    yearMonth: String,
    balanceHidden: Boolean,
    contentPadding: PaddingValues,
    onShiftMonth: (Int) -> Unit,
    onExportXlsx: () -> Unit,
    onExportCsv: () -> Unit = {},
    onShareCsv: () -> Unit = {},
    onShareXlsx: () -> Unit = {},
    onOpenBudgets: () -> Unit
) {
    val summary = remember(snapshot) { snapshot?.let { LedgerCalculator.computeCashflowSummary(it) } }
    val insights = remember(snapshot, yearMonth, summary?.netExpenseMinor) {
        if (snapshot != null && summary != null) {
            computeDailyInsights(snapshot, yearMonth, summary.netExpenseMinor)
        } else null
    }
    val reduceMotion = LocalReduceMotion.current

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = contentPadding.calculateTopPadding() + 8.dp,
            bottom = contentPadding.calculateBottomPadding() + 36.dp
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

        if (summary == null || insights == null) {
            item {
                RdEmptyStateCard(
                    title = "Belum ada ruang aktif",
                    body = "Pilih atau bikin ruang keuangan dulu biar recap bulan ini muncul."
                )
            }
        } else {
            // 1. Playground Hero Sticker Card
            item {
                ReportHeroPulseCard(
                    summary = summary,
                    averageDailyExpenseMinor = insights.averageDailyExpenseMinor,
                    balanceHidden = balanceHidden,
                    reduceMotion = reduceMotion
                )
            }

            // 2. Notice strip (concise)
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Filled.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = stringResource(R.string.report_cash_mode_notice),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // 3. Playground Bento 2x2 Insight Grid
            item {
                val totalBudgetLimit = summary.budgetComparisons.sumOf { it.limitMinor }
                val totalBudgetActual = summary.budgetComparisons.sumOf { it.actualMinor }
                val budgetPct = if (totalBudgetLimit > 0L) {
                    ((totalBudgetActual.toFloat() / totalBudgetLimit.toFloat()) * 100f).roundToInt()
                } else null
                val topCategory = summary.expenseBreakdown.firstOrNull()

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        BentoMetricCard(
                            label = "Isi Dompet Total",
                            value = CurrencyFormatter.formatIdr(summary.totalBalanceMinor, balanceHidden),
                            caption = if (summary.isLedgerBalanced) "Catatan balance" else "Perlu dicek lagi",
                            icon = Icons.Filled.AccountBalanceWallet,
                            accentBg = RdLime,
                            modifier = Modifier.weight(1f)
                        )
                        BentoMetricCard(
                            label = "Pindah Kantong",
                            value = CurrencyFormatter.formatIdr(summary.transferVolumeMinor, balanceHidden),
                            caption = if (summary.feeExpenseMinor > 0L) {
                                "Biaya ${CurrencyFormatter.formatIdr(summary.feeExpenseMinor, balanceHidden)}"
                            } else "Di luar arus kas",
                            icon = Icons.Filled.SwapHoriz,
                            accentBg = RdMint,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        BentoMetricCard(
                            label = "Transaksi Bulan Ini",
                            value = "${insights.activeTxCount} catatan",
                            caption = if (insights.largestExpenseMinor > 0L) {
                                "Terbesar ${CurrencyFormatter.formatIdr(insights.largestExpenseMinor, balanceHidden)}"
                            } else "Belum ada keluar",
                            icon = Icons.Filled.ReceiptLong,
                            accentBg = RdPositiveContainer,
                            modifier = Modifier.weight(1f)
                        )
                        BentoMetricCard(
                            label = if (budgetPct != null) "Budget Kepake" else "Pos Terbesar",
                            value = if (budgetPct != null) {
                                "$budgetPct%"
                            } else {
                                topCategory?.category?.name ?: "-"
                            },
                            caption = if (budgetPct != null) {
                                CurrencyFormatter.formatIdr(totalBudgetActual, balanceHidden)
                            } else {
                                topCategory?.let { CurrencyFormatter.formatIdr(it.totalMinor, balanceHidden) } ?: "Belum ada data"
                            },
                            icon = Icons.Filled.PieChart,
                            accentBg = if (budgetPct != null && budgetPct >= 100) RdNegativeContainer else RdWarningContainer,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // 4. Unique Daily Spending Rhythm Chart
            item {
                DailySpendingRhythmCard(
                    yearMonth = yearMonth,
                    insights = insights,
                    balanceHidden = balanceHidden,
                    reduceMotion = reduceMotion
                )
            }

            // 5. Category Expense Donut with Center Total
            item {
                RdStickerCard(
                    containerColor = RdPaper,
                    shadowOffset = 3.dp
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Text(
                            "Paling Banyak Buat Apa?",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = ForestInk
                        )
                        if (summary.expenseBreakdown.isEmpty()) {
                            Text(
                                text = "Belum ada pengeluaran bulan ini. Masih aman!",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            var targetSweep by remember(yearMonth, summary.expenseBreakdown.size) {
                                mutableFloatStateOf(if (reduceMotion) 1f else 0f)
                            }
                            LaunchedEffect(yearMonth, summary.expenseBreakdown.size) { targetSweep = 1f }
                            val sweepFactor by animateFloatAsState(
                                targetValue = targetSweep,
                                animationSpec = if (reduceMotion) snap() else RdMotion.quickTween(RdMotion.CHART_ANIM_MS),
                                label = "donut_sweep_factor"
                            )

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(176.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Canvas(modifier = Modifier.size(160.dp)) {
                                    val stroke = Stroke(width = 30f, cap = StrokeCap.Butt)
                                    var startAngle = -90f
                                    summary.expenseBreakdown.forEachIndexed { idx, item ->
                                        val rawSweep = (item.percentage * 360f).coerceAtLeast(3f)
                                        drawArc(
                                            color = ChartPalette[idx % ChartPalette.size],
                                            startAngle = startAngle,
                                            sweepAngle = (rawSweep - 2f).coerceAtLeast(1.5f) * sweepFactor,
                                            useCenter = false,
                                            style = stroke
                                        )
                                        startAngle += rawSweep
                                    }
                                }
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = "Keluar Bersih",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = CurrencyFormatter.formatIdr(summary.netExpenseMinor, balanceHidden),
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold).merge(TabularAmountStyle),
                                        color = ForestInk
                                    )
                                }
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                summary.expenseBreakdown.forEachIndexed { idx, item ->
                                    val swatch = ChartPalette[idx % ChartPalette.size]
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(10.dp)
                                                        .clip(CircleShape)
                                                        .background(swatch)
                                                )
                                                Text(
                                                    item.category.name,
                                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                                    color = ForestInk,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            Text(
                                                "${CurrencyFormatter.formatIdr(item.totalMinor, balanceHidden)} · ${(item.percentage * 100).roundToInt()}%",
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold).merge(TabularAmountStyle),
                                                color = ForestInk
                                            )
                                        }
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(5.dp)
                                                .clip(RoundedCornerShape(99.dp))
                                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f))
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxHeight()
                                                    .fillMaxWidth((item.percentage * sweepFactor).coerceIn(0.02f, 1f))
                                                    .clip(RoundedCornerShape(99.dp))
                                                    .background(swatch)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 6. Income Mix Stacked Bar (when income exists)
            if (summary.incomeBreakdown.isNotEmpty()) {
                item {
                    RdStickerCard(
                        containerColor = RdPaper,
                        shadowOffset = 3.dp
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "Asal Pemasukan",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = ForestInk
                                )
                                Text(
                                    CurrencyFormatter.formatIdr(summary.incomeMinor, balanceHidden),
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold).merge(TabularAmountStyle),
                                    color = RdPositive
                                )
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(12.dp)
                                    .clip(RoundedCornerShape(99.dp)),
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                summary.incomeBreakdown.forEachIndexed { idx, item ->
                                    Box(
                                        modifier = Modifier
                                            .weight(item.percentage.coerceAtLeast(0.04f))
                                            .fillMaxHeight()
                                            .background(IncomePalette[idx % IncomePalette.size])
                                    )
                                }
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                summary.incomeBreakdown.forEachIndexed { idx, item ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(9.dp)
                                                    .clip(CircleShape)
                                                    .background(IncomePalette[idx % IncomePalette.size])
                                            )
                                            Text(item.category.name, style = MaterialTheme.typography.bodySmall, color = ForestInk)
                                        }
                                        Text(
                                            "${CurrencyFormatter.formatIdr(item.totalMinor, balanceHidden)} (${(item.percentage * 100).roundToInt()}%)",
                                            style = MaterialTheme.typography.labelSmall.merge(TabularAmountStyle),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 7. Budget vs Actual
            item {
                RdStickerCard(
                    containerColor = RdPaper,
                    shadowOffset = 3.dp
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "Budget vs Realita",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = ForestInk
                            )
                            OutlinedButton(
                                onClick = onOpenBudgets,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.5.dp, ForestInk),
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text("Atur Budget", color = ForestInk)
                            }
                        }
                        if (summary.budgetComparisons.isEmpty()) {
                            Text(
                                text = "Budget bulan ini belum dipasang. Yuk atur biar nggak kebablasan.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            summary.budgetComparisons.forEach { cmp ->
                                val fg = when (cmp.status) {
                                    BudgetStatus.OVER -> RdNegative
                                    BudgetStatus.WARNING -> RdWarning
                                    else -> RdPositive
                                }
                                val animatedRatio by animateFloatAsState(
                                    targetValue = cmp.ratio.coerceIn(0f, 1f),
                                    animationSpec = if (reduceMotion) snap() else RdMotion.quickTween(550),
                                    label = "report_budget_bar"
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(cmp.category.name, style = MaterialTheme.typography.labelLarge, color = ForestInk)
                                        Text(cmp.status.labelId, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold), color = fg)
                                    }
                                    LinearProgressIndicator(
                                        progress = { animatedRatio },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(7.dp)
                                            .clip(RoundedCornerShape(99.dp)),
                                        color = fg,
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

            // 8. Export & Share Actions
            item {
                RdStickerCard(
                    containerColor = RdPaper,
                    shadowOffset = 3.dp
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            "Simpan & Share Recap",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = ForestInk
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = onExportXlsx,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("reports_export_xlsx_button")
                            ) {
                                Icon(Icons.Filled.FileDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Simpan XLSX", maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = onExportCsv,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("reports_export_csv_button")
                            ) {
                                Icon(Icons.Filled.TableChart, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Simpan CSV", maxLines = 1)
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = onShareCsv,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("reports_share_csv_button")
                            ) {
                                Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Bagikan CSV", maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = onShareXlsx,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("reports_share_xlsx_button")
                            ) {
                                Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Bagikan XLSX", maxLines = 1)
                            }
                        }
                        Text(
                            text = "Bagikan ke WhatsApp, Email, atau Google Drive melalui menu berbagi perangkat. File XLSX/CSV tidak terenkripsi.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ReportHeroPulseCard(
    summary: com.example.core.domain.CashflowSummary,
    averageDailyExpenseMinor: Long,
    balanceHidden: Boolean,
    reduceMotion: Boolean
) {
    val isSurplus = summary.surplusMinor >= 0L
    val savingsRate = if (summary.incomeMinor > 0L) {
        ((summary.surplusMinor.toFloat() / summary.incomeMinor.toFloat()) * 100f).roundToInt()
    } else null
    val animatedGauge by animateFloatAsState(
        targetValue = if (savingsRate != null) (savingsRate.coerceIn(0, 100) / 100f) else 0f,
        animationSpec = if (reduceMotion) snap() else RdMotion.quickTween(650),
        label = "report_savings_rate"
    )

    RdHeroGeometricCard(
        containerColor = if (isSurplus) RdLime else Color(0xFFFFD8DE),
        shadowColor = ForestInk
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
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
                        text = if (isSurplus) "Recap Surplus" else "Recap Defisit",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = ForestInk,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
                Box(
                    modifier = Modifier.graphicsLayer {
                        rotationZ = if (summary.isLedgerBalanced) 2.2f else -2.0f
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
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = if (summary.isLedgerBalanced) "SEIMBANG" else "CEK ULANG",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (summary.isLedgerBalanced) RdLime else RdPaper
                            )
                        }
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = RdPaper,
                    border = BorderStroke(1.5.dp, ForestInk)
                ) {
                    Box(
                        modifier = Modifier.size(38.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isSurplus) Icons.AutoMirrored.Filled.TrendingUp else Icons.AutoMirrored.Filled.TrendingDown,
                            contentDescription = null,
                            tint = if (isSurplus) RdPositive else RdNegative,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                Text(
                    text = CurrencyFormatter.formatIdr(summary.surplusMinor, balanceHidden, showPlus = true),
                    style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Bold).merge(TabularAmountStyle),
                    color = ForestInk
                )
            }

            // Chunky Playground Savings Rate Meter
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Sisa dari pemasukan",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = ForestInk
                    )
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = RdPaper,
                        border = BorderStroke(1.25.dp, ForestInk)
                    ) {
                        Text(
                            text = when {
                                savingsRate == null -> "Belum ada pemasukan"
                                savingsRate < 0 -> "Keluar lebih besar"
                                else -> "$savingsRate% aman"
                            },
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold).merge(TabularAmountStyle),
                            color = if (savingsRate != null && savingsRate >= 0) RdPositive else RdNegative,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(11.dp)
                        .clip(RoundedCornerShape(99.dp))
                        .background(RdPaper)
                        .border(1.5.dp, ForestInk, RoundedCornerShape(99.dp))
                ) {
                    if (animatedGauge > 0f) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(animatedGauge)
                                .clip(RoundedCornerShape(99.dp))
                                .background(if (isSurplus) RdPositive else RdNegative)
                        )
                    }
                }
            }

            // 3 crisp mini sticker tiles
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HeroMiniStat(
                    label = "Masuk",
                    value = CurrencyFormatter.formatIdr(summary.incomeMinor, balanceHidden),
                    tileColor = RdPositiveContainer,
                    valueColor = RdPositive,
                    modifier = Modifier.weight(1f)
                )
                HeroMiniStat(
                    label = "Keluar",
                    value = CurrencyFormatter.formatIdr(summary.netExpenseMinor, balanceHidden),
                    tileColor = RdNegativeContainer,
                    valueColor = RdNegative,
                    modifier = Modifier.weight(1f)
                )
                HeroMiniStat(
                    label = "Rata-rata/Hari",
                    value = CurrencyFormatter.formatIdr(averageDailyExpenseMinor, balanceHidden),
                    tileColor = RdPaper,
                    valueColor = ForestInk,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun HeroMiniStat(
    label: String,
    value: String,
    tileColor: Color,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = tileColor,
        border = BorderStroke(1.5.dp, ForestInk)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                color = ForestInk.copy(alpha = 0.8f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold).merge(TabularAmountStyle),
                color = valueColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun BentoMetricCard(
    label: String,
    value: String,
    caption: String,
    icon: ImageVector,
    accentBg: Color,
    modifier: Modifier = Modifier
) {
    RdStickerCard(
        containerColor = RdPaper,
        shadowOffset = 3.dp,
        cornerRadius = 18.dp,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(11.dp),
                color = accentBg,
                border = BorderStroke(1.5.dp, ForestInk)
            ) {
                Box(
                    modifier = Modifier.size(34.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icon, contentDescription = null, tint = ForestInk, modifier = Modifier.size(18.dp))
                }
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold).merge(TabularAmountStyle),
                color = ForestInk,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = caption,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun DailySpendingRhythmCard(
    yearMonth: String,
    insights: DailyReportInsights,
    balanceHidden: Boolean,
    reduceMotion: Boolean
) {
    var targetProgress by remember(yearMonth, insights.peakAmountMinor) {
        mutableFloatStateOf(if (reduceMotion) 1f else 0f)
    }
    LaunchedEffect(yearMonth, insights.peakAmountMinor) { targetProgress = 1f }
    val barProgress by animateFloatAsState(
        targetValue = targetProgress,
        animationSpec = if (reduceMotion) snap() else RdMotion.quickTween(RdMotion.CHART_ANIM_MS),
        label = "daily_rhythm_progress"
    )

    RdStickerCard(
        containerColor = RdPaper,
        shadowOffset = 3.dp
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        "Ritme Belanja Harian",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = ForestInk
                    )
                    Text(
                        "Pola jajan & belanja tgl 1–${insights.daysInMonth}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (insights.peakAmountMinor > 0L) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = RdWarningContainer,
                        border = BorderStroke(1.25.dp, ForestInk)
                    ) {
                        Text(
                            text = "Puncak tgl ${insights.peakDay}",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = ForestInk,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            if (insights.peakAmountMinor == 0L) {
                Text(
                    text = "Belum ada pengeluaran harian bulan ini. Santai dulu!",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                val maxVal = insights.peakAmountMinor.coerceAtLeast(1L).toFloat()
                val avgLineRatio = (insights.averageDailyExpenseMinor / maxVal).coerceIn(0f, 1f)

                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(116.dp)
                ) {
                    val count = insights.dailyExpenseMinor.size
                    val gap = 3f
                    val barW = ((size.width - gap * (count - 1)) / count).coerceAtLeast(2f)
                    val bottomY = size.height - 6f
                    val maxH = size.height - 14f

                    // Baseline
                    drawLine(
                        color = RdMint,
                        start = Offset(0f, bottomY),
                        end = Offset(size.width, bottomY),
                        strokeWidth = 2f
                    )

                    // Bars
                    insights.dailyExpenseMinor.forEachIndexed { idx, value ->
                        val x = idx * (barW + gap)
                        val h = if (value > 0L) ((value / maxVal) * maxH * barProgress).coerceAtLeast(4f) else 2f
                        val isPeak = (idx + 1) == insights.peakDay && value > 0L
                        drawRoundRect(
                            color = when {
                                isPeak -> RdNegative
                                value > 0L -> RdGreen
                                else -> RdMint.copy(alpha = 0.45f)
                            },
                            topLeft = Offset(x, bottomY - h),
                            size = Size(barW, h),
                            cornerRadius = CornerRadius(6f, 6f)
                        )
                    }

                    // Dashed average line
                    if (insights.averageDailyExpenseMinor > 0L) {
                        val avgY = bottomY - (avgLineRatio * maxH)
                        drawLine(
                            color = RdWarning.copy(alpha = 0.85f),
                            start = Offset(0f, avgY),
                            end = Offset(size.width, avgY),
                            strokeWidth = 2.2f,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("1", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        "Garis putus: rata-rata ${CurrencyFormatter.formatIdr(insights.averageDailyExpenseMinor, balanceHidden)}",
                        style = MaterialTheme.typography.labelSmall.merge(TabularAmountStyle),
                        color = RdWarning
                    )
                    Text("${insights.daysInMonth}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}
