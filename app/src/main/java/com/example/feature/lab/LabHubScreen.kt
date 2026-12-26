package com.example.feature.lab

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Celebration
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Construction
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.design.IconBadge
import com.example.core.design.RdHeroGeometricCard
import com.example.core.design.RdMotion
import com.example.core.design.RdStickerCard
import com.example.core.design.rdBounceClick
import com.example.ui.theme.ForestInk
import com.example.ui.theme.LocalReduceMotion
import com.example.ui.theme.RdLime
import com.example.ui.theme.RdMint
import com.example.ui.theme.RdPaper
import com.example.ui.theme.RdPositive
import com.example.ui.theme.RdPositiveContainer
import com.example.ui.theme.RdWarning
import com.example.ui.theme.RdWarningContainer

private data class LabToolCardModel(
    val module: LabModule,
    val title: String,
    val badge: String,
    val description: String,
    val icon: ImageVector,
    val accentBg: Color,
    val accentFg: Color,
    val testTag: String
)

@Composable
fun LabHubScreen(
    labVm: LabViewModel,
    contentPadding: PaddingValues
) {
    val activeModule by labVm.activeModule.collectAsStateWithLifecycle()
    val store by labVm.data.collectAsStateWithLifecycle()
    val warning by labVm.storageWarning.collectAsStateWithLifecycle()
    val reduceMotion = LocalReduceMotion.current

    BackHandler(enabled = activeModule != LabModule.HUB) {
        labVm.backToHub()
    }

    AnimatedContent(
        targetState = activeModule,
        transitionSpec = {
            if (reduceMotion) {
                fadeIn(RdMotion.quickTween(1)) togetherWith fadeOut(RdMotion.quickTween(1))
            } else {
                val enteringSub = targetState != LabModule.HUB
                if (enteringSub) {
                    (slideInHorizontally(RdMotion.quickTween(260)) { it / 5 } + fadeIn(RdMotion.quickTween(200)))
                        .togetherWith(slideOutHorizontally(RdMotion.quickTween(200)) { -it / 8 } + fadeOut(RdMotion.quickTween(150)))
                } else {
                    (slideInHorizontally(RdMotion.quickTween(240)) { -it / 8 } + fadeIn(RdMotion.quickTween(200)))
                        .togetherWith(slideOutHorizontally(RdMotion.quickTween(220)) { it / 5 } + fadeOut(RdMotion.quickTween(150)))
                }
            }
        },
        label = "lab_module_transition"
    ) { module ->
        when (module) {
            LabModule.HUB -> {
                val cards = listOf(
                    LabToolCardModel(
                        module = LabModule.GOALS,
                        title = "RD Goals",
                        badge = "${store.goals.size} Target",
                        description = "Simpan target dana darurat, pendidikan, rumah, sampai ibadah dengan progres yang jelas.",
                        icon = Icons.Filled.Flag,
                        accentBg = RdLime,
                        accentFg = ForestInk,
                        testTag = "lab_open_goals"
                    ),
                    LabToolCardModel(
                        module = LabModule.CALCULATORS,
                        title = "Financial Lab",
                        badge = "8 Kalkulator",
                        description = "Cek kesehatan dompet, aturan 50/30/20, cicilan, dana darurat, investasi, sampai BEP.",
                        icon = Icons.Filled.Calculate,
                        accentBg = RdMint,
                        accentFg = ForestInk,
                        testTag = "lab_open_calculators"
                    ),
                    LabToolCardModel(
                        module = LabModule.PROJECTS,
                        title = "RD Projects & RAB",
                        badge = "${store.projects.size} Proyek",
                        description = "Susun RAB rapi, bandingin rencana vs realita, dan pantau pembayaran tiap pos.",
                        icon = Icons.Filled.Construction,
                        accentBg = RdWarningContainer,
                        accentFg = RdWarning,
                        testTag = "lab_open_projects"
                    ),
                    LabToolCardModel(
                        module = LabModule.WEDDING,
                        title = "RD Wedding Planner",
                        badge = "${store.weddingPlan.vendors.size} Vendor",
                        description = "Atur budget nikah, hitungan katering per tamu, dan jadwal DP vendor biar tenang.",
                        icon = Icons.Filled.Celebration,
                        accentBg = Color(0xFFFFE5EE),
                        accentFg = Color(0xFF9C1D4B),
                        testTag = "lab_open_wedding"
                    ),
                    LabToolCardModel(
                        module = LabModule.SHARIA,
                        title = "RD Sharia",
                        badge = "Zakat & Waris",
                        description = "Hitung zakat fitrah, emas, perak, tabungan, dagangan, plus pembagian waris.",
                        icon = Icons.Filled.VerifiedUser,
                        accentBg = RdPositiveContainer,
                        accentFg = RdPositive,
                        testTag = "lab_open_sharia"
                    )
                )

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = contentPadding.calculateTopPadding() + 8.dp,
                        bottom = contentPadding.calculateBottomPadding() + 28.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        RdHeroGeometricCard(containerColor = RdMint) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = ForestInk
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = RdLime, modifier = Modifier.size(13.dp))
                                        Text(
                                            "SIAP PAKAI",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = RdLime
                                        )
                                    }
                                }
                                Text(
                                    text = "Alat Finansial",
                                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                    color = ForestInk
                                )
                                Text(
                                    text = "Kalkulator & planner buat ngejar target nabung, proyek, sampai itungan syariah.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ForestInk.copy(alpha = 0.85f)
                                )
                            }
                        }
                    }

                    if (warning != null) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = RdWarningContainer,
                                border = BorderStroke(1.5.dp, RdWarning)
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Filled.Warning, contentDescription = null, tint = RdWarning, modifier = Modifier.size(18.dp))
                                    Text(warning.orEmpty(), style = MaterialTheme.typography.bodySmall, color = ForestInk)
                                }
                            }
                        }
                    }

                    items(cards, key = { it.module.name }) { card ->
                        RdStickerCard(
                            containerColor = RdPaper,
                            shadowOffset = 3.dp,
                            modifier = Modifier
                                .testTag(card.testTag)
                                .rdBounceClick(pressedScale = 0.97f) { labVm.openModule(card.module) }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = card.accentBg,
                                    border = BorderStroke(1.5.dp, ForestInk)
                                ) {
                                    Box(
                                        modifier = Modifier.size(46.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(card.icon, contentDescription = null, tint = card.accentFg, modifier = Modifier.size(23.dp))
                                    }
                                }
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = card.title,
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                            color = ForestInk
                                        )
                                        Surface(
                                            shape = RoundedCornerShape(999.dp),
                                            color = card.accentBg,
                                            border = BorderStroke(1.dp, ForestInk)
                                        ) {
                                            Text(
                                                text = card.badge,
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                color = card.accentFg,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = card.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Icon(
                                    Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                    contentDescription = "Buka ${card.title}",
                                    tint = ForestInk
                                )
                            }
                        }
                    }
                }
            }
            LabModule.GOALS -> GoalsScreen(labVm = labVm, contentPadding = contentPadding)
            LabModule.CALCULATORS -> FinancialCalculatorsScreen(onBack = { labVm.backToHub() }, contentPadding = contentPadding)
            LabModule.PROJECTS -> ProjectsRabScreen(labVm = labVm, contentPadding = contentPadding)
            LabModule.WEDDING -> WeddingPlannerScreen(labVm = labVm, contentPadding = contentPadding)
            LabModule.SHARIA -> ShariaScreen(onBack = { labVm.backToHub() }, contentPadding = contentPadding)
        }
    }
}

/** Shared header row for all Lab sub-modules with a 48.dp back button. */
@Composable
internal fun LabSubHeader(
    title: String,
    subtitle: String,
    onBack: () -> Unit,
    trailing: @Composable (() -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = RdPaper,
            border = BorderStroke(1.5.dp, ForestInk)
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("lab_sub_back_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali ke Lab", tint = ForestInk)
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = ForestInk
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        trailing?.invoke()
    }
}
