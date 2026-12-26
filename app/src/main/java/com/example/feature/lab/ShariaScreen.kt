package com.example.feature.lab

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.design.RdStickerCard
import com.example.core.lab.FitrahMeasure
import com.example.core.lab.ShariaCalculator
import com.example.core.lab.ZakatCalculationResult
import com.example.core.lab.ZakatType
import com.example.ui.theme.ForestInk
import com.example.ui.theme.RdLime
import com.example.ui.theme.RdMint
import com.example.ui.theme.RdNegativeContainer
import com.example.ui.theme.RdPaper
import com.example.ui.theme.RdPositive
import com.example.ui.theme.RdWarning
import com.example.ui.theme.RdWarningContainer
import com.example.ui.theme.TabularAmountStyle

@Composable
fun ShariaScreen(
    onBack: () -> Unit,
    contentPadding: PaddingValues
) {
    var tabIndex by remember { mutableIntStateOf(0) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = contentPadding.calculateTopPadding() + 8.dp,
            bottom = contentPadding.calculateBottomPadding() + 32.dp
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            LabSubHeader(
                title = "RD Sharia",
                subtitle = "Kalkulator Zakat & Waris (Faraid) selaras sharia.rahmatdarmawan.com",
                onBack = onBack
            )
        }

        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = RdPaper,
                border = BorderStroke(2.dp, ForestInk)
            ) {
                SecondaryTabRow(
                    selectedTabIndex = tabIndex,
                    containerColor = RdPaper,
                    contentColor = ForestInk
                ) {
                    Tab(
                        selected = tabIndex == 0,
                        onClick = { tabIndex = 0 },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("sharia_tab_zakat"),
                        text = {
                            Text(
                                "Zakat",
                                fontWeight = if (tabIndex == 0) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    )
                    Tab(
                        selected = tabIndex == 1,
                        onClick = { tabIndex = 1 },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("sharia_tab_waris"),
                        text = {
                            Text(
                                "Waris (Faraid)",
                                fontWeight = if (tabIndex == 1) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    )
                }
            }
        }

        if (tabIndex == 0) {
            item { ZakatSection() }
        } else {
            item { WarisSection() }
        }
    }
}

@Composable
private fun ZakatSection() {
    var selectedType by remember { mutableStateOf(ZakatType.FITRAH) }
    var peopleRaw by remember { mutableStateOf("") }
    var fitrahMeasure by remember { mutableStateOf(FitrahMeasure.STANDARD_2_5) }
    var amountRaw by remember { mutableStateOf("") }
    var pricePerGramRaw by remember { mutableStateOf("") }
    var debtRaw by remember { mutableStateOf("") }
    var haulReached by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<ZakatCalculationResult?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ShariaVerseCard(
            reference = "QS. At-Taubah 9:103",
            arabic = "خُذْ مِنْ أَمْوَالِهِمْ صَدَقَةً تُطَهِّرُهُمْ وَتُزَكِّيهِمْ بِهَا",
            meaning = "“Ambillah zakat dari sebagian harta mereka, dengan zakat itu engkau membersihkan dan menyucikan mereka.” (Petikan makna ayat)",
            url = "https://quran.kemenag.go.id/quran/per-ayat/surah/9?from=103"
        )

        RdStickerCard(containerColor = RdPaper, shadowOffset = 3.dp) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    "Hitung zakat saya",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = ForestInk
                )
                Text(
                    "Pilih jenis zakat. Kolom yang diperlukan akan muncul sesuai pilihan. Nisab adalah batas minimal harta, sedangkan haul adalah satu tahun Hijriah bagi harta yang mensyaratkannya.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Text(
                    "Jenis zakat",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = ForestInk
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ZakatType.entries.forEach { zt ->
                        FilterChip(
                            selected = selectedType == zt,
                            onClick = {
                                selectedType = zt
                                result = null
                            },
                            label = { Text(zt.shortLabel) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("zakat_type_${zt.name.lowercase()}"),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = RdLime,
                                selectedLabelColor = ForestInk
                            )
                        )
                    }
                }

                if (selectedType == ZakatType.FITRAH) {
                    ShariaFormattedInput(
                        label = "Berapa orang yang dibayarkan?",
                        value = peopleRaw,
                        placeholder = "Contoh: 4",
                        allowDecimal = false,
                        testTag = "zakat_fitrah_people_input",
                        onValueChange = { peopleRaw = it }
                    )

                    Text(
                        "Takaran beras per orang",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = ForestInk
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        FitrahMeasure.entries.forEach { measure ->
                            val active = fitrahMeasure == measure
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (active) RdLime.copy(alpha = 0.7f) else RdPaper,
                                border = BorderStroke(if (active) 2.dp else 1.25.dp, ForestInk),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("zakat_fitrah_${measure.name.lowercase()}")
                                    .clickable { fitrahMeasure = measure }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = if (active) "●" else "○",
                                        color = ForestInk,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = measure.labelId,
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            fontWeight = if (active) FontWeight.Bold else FontWeight.Normal
                                        ),
                                        color = ForestInk
                                    )
                                }
                            }
                        }
                    }

                    Text(
                        selectedType.thresholdInfo,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    ShariaFormattedInput(
                        label = selectedType.amountLabel,
                        value = amountRaw,
                        placeholder = if (selectedType.isGrams) "Contoh: 100 atau 85,5" else "Contoh: 150.000.000",
                        allowDecimal = selectedType.isGrams,
                        testTag = "zakat_amount_input",
                        onValueChange = { amountRaw = it }
                    )

                    ShariaFormattedInput(
                        label = selectedType.secondaryLabel,
                        value = pricePerGramRaw,
                        placeholder = "Contoh: 1.750.000",
                        allowDecimal = false,
                        testTag = "zakat_price_input",
                        onValueChange = { pricePerGramRaw = it }
                    )

                    if (selectedType == ZakatType.TRADE) {
                        ShariaFormattedInput(
                            label = "Utang usaha yang segera jatuh tempo (Rp)",
                            value = debtRaw,
                            placeholder = "0",
                            allowDecimal = false,
                            testTag = "zakat_trade_debt_input",
                            onValueChange = { debtRaw = it }
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = RdWarningContainer,
                        border = BorderStroke(1.25.dp, RdWarning)
                    ) {
                        Text(
                            selectedType.thresholdInfo,
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                            color = ForestInk,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp)
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clickable { haulReached = !haulReached },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = haulReached,
                            onCheckedChange = { haulReached = it },
                            colors = CheckboxDefaults.colors(checkedColor = ForestInk, checkmarkColor = RdLime),
                            modifier = Modifier.testTag("zakat_haul_checkbox")
                        )
                        Text(
                            "Harta ini telah memenuhi haul (satu tahun Hijriah)",
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                            color = ForestInk
                        )
                    }

                    Text(
                        "Harga pasar tidak diisi otomatis agar tidak menampilkan angka lama sebagai harga terkini. Gunakan harga terpercaya hari ini; untuk emas dapat dibandingkan dengan acuan BAZNAS atau harga buyback setempat.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    ShariaExternalLink(
                        label = "Rujukan nisab dan zakat emas BAZNAS",
                        url = "https://baznas.go.id/zakatemas",
                        testTag = "zakat_baznas_gold_link"
                    )
                }

                Button(
                    onClick = {
                        result = ShariaCalculator.calculateZakat(
                            type = selectedType,
                            peopleRaw = peopleRaw,
                            fitrahMeasure = fitrahMeasure,
                            amountRaw = amountRaw,
                            pricePerGramRaw = pricePerGramRaw,
                            shortTermDebtRaw = debtRaw,
                            haulReached = haulReached
                        )
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ForestInk, contentColor = RdPaper),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 50.dp)
                        .testTag("zakat_calculate_button")
                ) {
                    Text("Hitung zakat", fontWeight = FontWeight.Bold)
                    Spacer(Modifier.size(8.dp))
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
                }
            }
        }

        result?.let { res ->
            val bg = when {
                res.isError -> RdNegativeContainer
                res.isPayableNow -> RdLime
                else -> RdMint.copy(alpha = 0.65f)
            }
            RdStickerCard(containerColor = bg, shadowOffset = 3.dp) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                        .testTag("zakat_result_card"),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = res.title,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = ForestInk
                    )
                    Text(
                        text = res.primaryValue,
                        style = MaterialTheme.typography.headlineSmall
                            .copy(fontWeight = FontWeight.Bold)
                            .merge(TabularAmountStyle),
                        color = ForestInk
                    )
                    Text(
                        text = res.detail,
                        style = MaterialTheme.typography.bodySmall,
                        color = ForestInk.copy(alpha = 0.9f)
                    )
                }
            }
        }

        ShariaDisclaimerCard(
            text = "Perhitungan bersifat edukatif. Jenis harta, utang yang dapat dikurangkan, haul, dan pembayaran fitrah dalam uang memiliki rincian serta perbedaan pendapat fikih. Tanyakan kasus khusus kepada amil atau ulama yang kompeten.",
            links = listOf(
                "BAZNAS — Zakat emas/perak" to "https://baznas.go.id/zakatemas",
                "BAZNAS — Zakat fitrah" to "https://baznas.go.id/zakatfitrah"
            )
        )
    }
}

@Composable
internal fun ShariaVerseCard(
    reference: String,
    arabic: String,
    meaning: String,
    url: String
) {
    val uriHandler = LocalUriHandler.current
    val warmCream = androidx.compose.ui.graphics.Color(0xFFFFF8E7)
    val warmAccent = androidx.compose.ui.graphics.Color(0xFFF6C453)
    RdStickerCard(containerColor = warmCream, borderColor = ForestInk, shadowOffset = 4.dp, cornerRadius = 22.dp) {
        androidx.compose.foundation.layout.Box(modifier = Modifier.fillMaxWidth()) {
            androidx.compose.foundation.Canvas(modifier = Modifier.matchParentSize()) {
                // Playful subtle dot-grid & warm corner sun arc for Gen-Z sticker vibe
                val dotR = 1.4.dp.toPx()
                val step = 20.dp.toPx()
                var x = step * 0.6f
                while (x < size.width - step * 0.4f) {
                    var y = step * 0.6f
                    while (y < size.height - step * 0.4f) {
                        drawCircle(
                            color = ForestInk.copy(alpha = 0.055f),
                            radius = dotR,
                            center = androidx.compose.ui.geometry.Offset(x, y)
                        )
                        y += step
                    }
                    x += step
                }
                drawCircle(
                    color = warmAccent.copy(alpha = 0.28f),
                    radius = 52.dp.toPx(),
                    center = androidx.compose.ui.geometry.Offset(size.width - 10.dp.toPx(), 10.dp.toPx())
                )
                drawCircle(
                    color = RdLime.copy(alpha = 0.65f),
                    radius = 28.dp.toPx(),
                    center = androidx.compose.ui.geometry.Offset(18.dp.toPx(), size.height - 6.dp.toPx())
                )
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = ForestInk,
                        border = BorderStroke(1.5.dp, ForestInk)
                    ) {
                        Text(
                            text = reference,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = RdLime,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = warmAccent,
                        border = BorderStroke(1.25.dp, ForestInk)
                    ) {
                        Text(
                            text = "DALIL",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                            color = ForestInk,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
                Text(
                    text = arabic,
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontSize = 26.sp,
                        lineHeight = 44.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = ForestInk,
                    textAlign = TextAlign.End,
                    modifier = Modifier.fillMaxWidth()
                )
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = androidx.compose.ui.graphics.Color.White,
                    border = BorderStroke(1.25.dp, ForestInk.copy(alpha = 0.25f))
                ) {
                    Text(
                        text = meaning,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontWeight = FontWeight.Medium,
                            lineHeight = 19.sp
                        ),
                        color = ForestInk,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    )
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = RdLime,
                    border = BorderStroke(1.5.dp, ForestInk),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clickable { runCatching { uriHandler.openUri(url) } }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Baca sumber ayat",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = ForestInk
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                            contentDescription = "Buka sumber ayat",
                            tint = ForestInk,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun ShariaDisclaimerCard(
    text: String,
    links: List<Pair<String, String>>
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = RdPaper,
        border = BorderStroke(1.25.dp, ForestInk.copy(alpha = 0.35f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            links.forEach { (label, url) ->
                ShariaExternalLink(label = label, url = url)
            }
        }
    }
}

@Composable
internal fun ShariaExternalLink(
    label: String,
    url: String,
    testTag: String? = null
) {
    val uriHandler = LocalUriHandler.current
    Row(
        modifier = Modifier
            .heightIn(min = 48.dp)
            .let { if (testTag != null) it.testTag(testTag) else it }
            .clickable { runCatching { uriHandler.openUri(url) } }
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = FontWeight.Bold,
                textDecoration = TextDecoration.Underline
            ),
            color = RdPositive
        )
        Icon(
            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
            contentDescription = "Buka $label",
            tint = RdPositive,
            modifier = Modifier.size(14.dp)
        )
    }
}

@Composable
internal fun ShariaFormattedInput(
    label: String,
    value: String,
    placeholder: String = "0",
    allowDecimal: Boolean = false,
    testTag: String? = null,
    onValueChange: (String) -> Unit
) {
    OutlinedTextField(
        value = value,
        onValueChange = { raw ->
            val allowed = raw.filter { ch ->
                ch.isDigit() || ch == '.' || (allowDecimal && ch == ',')
            }
            onValueChange(allowed)
        },
        label = { Text(label) },
        placeholder = { Text(placeholder) },
        textStyle = MaterialTheme.typography.bodyLarge.merge(TabularAmountStyle),
        keyboardOptions = KeyboardOptions(
            keyboardType = if (allowDecimal) KeyboardType.Decimal else KeyboardType.Number
        ),
        singleLine = true,
        modifier = Modifier
            .fillMaxWidth()
            .let { if (testTag != null) it.testTag(testTag) else it }
    )
}
