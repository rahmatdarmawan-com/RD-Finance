package com.example.feature.lab

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.design.RdMotion
import com.example.core.design.RdStickerCard
import com.example.core.lab.DeceasedSex
import com.example.core.lab.ShariaCalculator
import com.example.core.lab.WarisCalculationResult
import com.example.core.lab.WarisEstateInput
import com.example.core.lab.WarisHeirsInput
import com.example.ui.theme.ForestInk
import com.example.ui.theme.LocalReduceMotion
import com.example.ui.theme.RdLime
import com.example.ui.theme.RdMint
import com.example.ui.theme.RdNegativeContainer
import com.example.ui.theme.RdPaper
import com.example.ui.theme.RdPositive
import com.example.ui.theme.RdWarning
import com.example.ui.theme.RdWarningContainer
import com.example.ui.theme.TabularAmountStyle

@Composable
internal fun WarisSection() {
    val reduceMotion = LocalReduceMotion.current

    // Step 1 — Estate
    var deceasedSex by remember { mutableStateOf<DeceasedSex?>(null) }
    var grossRaw by remember { mutableStateOf("") }
    var funeralRaw by remember { mutableStateOf("") }
    var debtsRaw by remember { mutableStateOf("") }
    var willRaw by remember { mutableStateOf("") }
    var otherPropRaw by remember { mutableStateOf("") }

    var step1Error by remember { mutableStateOf<Pair<String, String>?>(null) }
    var step2Visible by remember { mutableStateOf(false) }

    // Step 2 — Immediate heirs
    var spouseCount by remember { mutableIntStateOf(0) }
    var hasFather by remember { mutableStateOf(false) }
    var hasMother by remember { mutableStateOf(false) }
    var sonsRaw by remember { mutableStateOf("") }
    var daughtersRaw by remember { mutableStateOf("") }

    // Step 2 — Expandable sections
    var showGrandSection by remember { mutableStateOf(false) }
    var grandsonsRaw by remember { mutableStateOf("") }
    var granddaughtersRaw by remember { mutableStateOf("") }
    var hasGrandfather by remember { mutableStateOf(false) }
    var hasGrandmaMaternal by remember { mutableStateOf(false) }
    var hasGrandmaPaternal by remember { mutableStateOf(false) }

    var showSiblingSection by remember { mutableStateOf(false) }
    var fullBrothersRaw by remember { mutableStateOf("") }
    var fullSistersRaw by remember { mutableStateOf("") }
    var paternalBrothersRaw by remember { mutableStateOf("") }
    var paternalSistersRaw by remember { mutableStateOf("") }
    var maternalBrothersRaw by remember { mutableStateOf("") }
    var maternalSistersRaw by remember { mutableStateOf("") }

    var showExtendedSection by remember { mutableStateOf(false) }
    var nephewsRaw by remember { mutableStateOf("") }
    var unclesRaw by remember { mutableStateOf("") }

    var warisResult by remember { mutableStateOf<WarisCalculationResult?>(null) }

    fun buildEstateInput(): WarisEstateInput? {
        val gross = ShariaCalculator.parseIdMoney(grossRaw) ?: return null
        val funeral = ShariaCalculator.parseIdMoney(funeralRaw) ?: return null
        val debts = ShariaCalculator.parseIdMoney(debtsRaw) ?: return null
        val will = ShariaCalculator.parseIdMoney(willRaw) ?: return null
        val other = ShariaCalculator.parseIdMoney(otherPropRaw) ?: return null
        return WarisEstateInput(
            deceasedSex = deceasedSex,
            grossEstateMinor = gross,
            funeralCostMinor = funeral,
            debtsMinor = debts,
            willMinor = will,
            otherPropertyMinor = other
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ShariaVerseCard(
            reference = "QS. An-Nisa’ 4:11–12",
            arabic = "يُوصِيكُمُ اللَّهُ فِي أَوْلَادِكُمْ لِلذَّكَرِ مِثْلُ حَظِّ الْأُنْثَيَيْنِ",
            meaning = "“Allah mensyariatkan bagimu tentang pembagian pusaka untuk anak-anakmu ...” (Petikan makna ayat)",
            url = "https://quran.com/id/4:11"
        )

        RdStickerCard(containerColor = RdPaper, shadowOffset = 3.dp) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    "Langkah 1 — Masukkan harta peninggalan",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = ForestInk
                )
                Text(
                    "Pilih siapa yang wafat, kemudian tuliskan jumlah harta dan kewajibannya. Semua angka rupiah boleh menggunakan titik.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Text(
                    "Yang wafat",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = ForestInk
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DeceasedSex.entries.forEach { sex ->
                        FilterChip(
                            selected = deceasedSex == sex,
                            onClick = {
                                deceasedSex = sex
                                val limit = if (sex == DeceasedSex.FEMALE) 1 else 4
                                if (spouseCount > limit) spouseCount = limit
                                step1Error = null
                                warisResult = null
                            },
                            label = { Text(sex.labelId) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("waris_sex_${sex.name.lowercase()}"),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = RdLime,
                                selectedLabelColor = ForestInk
                            )
                        )
                    }
                }

                ShariaFormattedInput(
                    label = "Total harta milik pewaris (Rp)",
                    value = grossRaw,
                    placeholder = "Contoh: 600.000.000",
                    testTag = "waris_gross_input",
                    onValueChange = { grossRaw = it; warisResult = null }
                )
                ShariaFormattedInput(
                    label = "Biaya pemakaman (Rp)",
                    value = funeralRaw,
                    placeholder = "0",
                    testTag = "waris_funeral_input",
                    onValueChange = { funeralRaw = it; warisResult = null }
                )
                ShariaFormattedInput(
                    label = "Utang pewaris (Rp)",
                    value = debtsRaw,
                    placeholder = "0",
                    testTag = "waris_debts_input",
                    onValueChange = { debtsRaw = it; warisResult = null }
                )
                ShariaFormattedInput(
                    label = "Wasiat yang sah untuk bukan ahli waris (Rp)",
                    value = willRaw,
                    placeholder = "0",
                    testTag = "waris_will_input",
                    onValueChange = { willRaw = it; warisResult = null }
                )
                ShariaFormattedInput(
                    label = "Harta milik pihak lain yang ikut tercatat (Rp)",
                    value = otherPropRaw,
                    placeholder = "0",
                    testTag = "waris_other_property_input",
                    onValueChange = { otherPropRaw = it; warisResult = null }
                )

                Button(
                    onClick = {
                        if (deceasedSex == null) {
                            step1Error = "Pilih jenis kelamin pewaris" to "Pilih laki-laki atau perempuan untuk menentukan bagian pasangan."
                            step2Visible = false
                        } else {
                            val parsed = buildEstateInput()
                            if (parsed == null) {
                                step1Error = "Periksa isian Anda" to "Periksa angka harta dan kewajiban."
                                step2Visible = false
                            } else {
                                val check = ShariaCalculator.validateEstate(parsed)
                                if (!check.isValid) {
                                    step1Error = (check.errorTitle ?: "Periksa isian Anda") to
                                        (check.errorMessage ?: "Periksa angka harta dan kewajiban.")
                                    step2Visible = false
                                } else {
                                    step1Error = null
                                    step2Visible = true
                                    warisResult = null
                                }
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ForestInk, contentColor = RdPaper),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 50.dp)
                        .testTag("waris_continue_button")
                ) {
                    Text("Lanjut pilih ahli waris", fontWeight = FontWeight.Bold)
                    Spacer(Modifier.size(8.dp))
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
                }

                step1Error?.let { (title, message) ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = RdNegativeContainer,
                        border = BorderStroke(1.25.dp, ForestInk)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(title, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = ForestInk)
                            Text(message, style = MaterialTheme.typography.bodySmall, color = ForestInk)
                        }
                    }
                }

                AnimatedVisibility(
                    visible = step2Visible,
                    enter = if (reduceMotion) fadeIn(RdMotion.quickTween(1)) else fadeIn(RdMotion.quickTween(200)) + expandVertically(),
                    exit = if (reduceMotion) fadeOut(RdMotion.quickTween(1)) else fadeOut(RdMotion.quickTween(150)) + shrinkVertically()
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        HorizontalDivider(color = ForestInk.copy(alpha = 0.2f), modifier = Modifier.padding(vertical = 4.dp))
                        Text(
                            "Langkah 2 — Siapa saja yang masih hidup?",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = ForestInk
                        )
                        Text(
                            "Isikan jumlah setiap ahli waris yang masih hidup ketika pewaris wafat. Biarkan kosong/0 bila tidak ada. Bagian yang terhalang oleh kerabat lebih dekat akan otomatis dikesampingkan.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Text(
                            "Keluarga inti",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = ForestInk
                        )

                        val maxSpouse = if (deceasedSex == DeceasedSex.FEMALE) 1 else 4
                        Text(
                            text = if (deceasedSex == DeceasedSex.FEMALE) "Suami yang masih hidup" else "Jumlah istri yang masih hidup",
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                            color = ForestInk
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            for (i in 0..maxSpouse) {
                                FilterChip(
                                    selected = spouseCount == i,
                                    onClick = { spouseCount = i },
                                    label = { Text(i.toString()) },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("waris_spouse_$i"),
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = RdLime,
                                        selectedLabelColor = ForestInk
                                    )
                                )
                            }
                        }

                        WarisSwitchRow("Ayah masih hidup?", hasFather, "waris_father_switch") { hasFather = it }
                        WarisSwitchRow("Ibu masih hidup?", hasMother, "waris_mother_switch") { hasMother = it }

                        ShariaFormattedInput("Anak laki-laki kandung", sonsRaw, testTag = "waris_sons_input") { sonsRaw = it }
                        ShariaFormattedInput("Anak perempuan kandung", daughtersRaw, testTag = "waris_daughters_input") { daughtersRaw = it }

                        WarisAccordionCard(
                            title = "Ada cucu atau kakek/nenek?",
                            expanded = showGrandSection,
                            onToggle = { showGrandSection = !showGrandSection },
                            testTag = "waris_accordion_grand"
                        ) {
                            Text(
                                "Cucu yang dimaksud adalah anak dari anak laki-laki pewaris, bukan cucu dari anak perempuan.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            ShariaFormattedInput("Cucu laki-laki dari anak laki-laki", grandsonsRaw) { grandsonsRaw = it }
                            ShariaFormattedInput("Cucu perempuan dari anak laki-laki", granddaughtersRaw) { granddaughtersRaw = it }
                            WarisSwitchRow("Kakek dari ayah masih hidup?", hasGrandfather, "waris_grandfather_switch") { hasGrandfather = it }
                            WarisSwitchRow("Nenek dari ibu masih hidup?", hasGrandmaMaternal, "waris_grandma_m_switch") { hasGrandmaMaternal = it }
                            WarisSwitchRow("Nenek dari ayah masih hidup?", hasGrandmaPaternal, "waris_grandma_p_switch") { hasGrandmaPaternal = it }
                        }

                        WarisAccordionCard(
                            title = "Ada saudara pewaris?",
                            expanded = showSiblingSection,
                            onToggle = { showSiblingSection = !showSiblingSection },
                            testTag = "waris_accordion_siblings"
                        ) {
                            ShariaFormattedInput("Saudara laki-laki kandung", fullBrothersRaw) { fullBrothersRaw = it }
                            ShariaFormattedInput("Saudara perempuan kandung", fullSistersRaw) { fullSistersRaw = it }
                            ShariaFormattedInput("Saudara laki-laki seayah", paternalBrothersRaw) { paternalBrothersRaw = it }
                            ShariaFormattedInput("Saudara perempuan seayah", paternalSistersRaw) { paternalSistersRaw = it }
                            ShariaFormattedInput("Saudara laki-laki seibu", maternalBrothersRaw) { maternalBrothersRaw = it }
                            ShariaFormattedInput("Saudara perempuan seibu", maternalSistersRaw) { maternalSistersRaw = it }
                        }

                        WarisAccordionCard(
                            title = "Ada kerabat laki-laki dari garis ayah lainnya?",
                            expanded = showExtendedSection,
                            onToggle = { showExtendedSection = !showExtendedSection },
                            testTag = "waris_accordion_extended"
                        ) {
                            ShariaFormattedInput("Keponakan laki-laki dari saudara kandung laki-laki", nephewsRaw) { nephewsRaw = it }
                            ShariaFormattedInput("Paman kandung/seayah dari pihak ayah", unclesRaw) { unclesRaw = it }
                        }

                        Button(
                            onClick = {
                                val estateInput = buildEstateInput()
                                if (estateInput == null) {
                                    warisResult = WarisCalculationResult(false, errorMessage = "Periksa angka harta dan kewajiban.")
                                    return@Button
                                }
                                fun parseCount(raw: String): Int? = ShariaCalculator.parseIdWholeNumber(raw)
                                val counts = listOf(
                                    sonsRaw, daughtersRaw, grandsonsRaw, granddaughtersRaw,
                                    fullBrothersRaw, fullSistersRaw, paternalBrothersRaw, paternalSistersRaw,
                                    maternalBrothersRaw, maternalSistersRaw, nephewsRaw, unclesRaw
                                ).map(::parseCount)

                                if (counts.any { it == null }) {
                                    warisResult = WarisCalculationResult(
                                        false,
                                        errorMessage = "Jumlah ahli waris harus berupa angka bulat yang tidak negatif."
                                    )
                                    return@Button
                                }
                                val c = counts.map { it!! }
                                warisResult = ShariaCalculator.calculateWaris(
                                    estateInput = estateInput,
                                    heirs = WarisHeirsInput(
                                        spouses = spouseCount,
                                        hasFather = hasFather,
                                        hasMother = hasMother,
                                        sons = c[0],
                                        daughters = c[1],
                                        grandsons = c[2],
                                        granddaughters = c[3],
                                        hasGrandfather = hasGrandfather,
                                        hasGrandmaMaternal = hasGrandmaMaternal,
                                        hasGrandmaPaternal = hasGrandmaPaternal,
                                        fullBrothers = c[4],
                                        fullSisters = c[5],
                                        paternalBrothers = c[6],
                                        paternalSisters = c[7],
                                        maternalBrothers = c[8],
                                        maternalSisters = c[9],
                                        nephews = c[10],
                                        uncles = c[11]
                                    )
                                )
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = ForestInk, contentColor = RdPaper),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 50.dp)
                                .testTag("waris_calculate_button")
                        ) {
                            Text("Hitung bagian waris", fontWeight = FontWeight.Bold)
                            Spacer(Modifier.size(8.dp))
                            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }

        warisResult?.let { res ->
            if (!res.success) {
                RdStickerCard(containerColor = RdNegativeContainer, shadowOffset = 2.dp) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp)
                            .testTag("waris_error_card"),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text("Periksa isian Anda", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = ForestInk)
                        Text(res.errorMessage.orEmpty(), style = MaterialTheme.typography.bodySmall, color = ForestInk)
                    }
                }
            } else {
                RdStickerCard(containerColor = RdMint.copy(alpha = 0.6f), shadowOffset = 2.dp) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            "Harta bersih yang dibagi: ${ShariaCalculator.formatRupiahId(res.netEstateMinor)}",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold).merge(TabularAmountStyle),
                            color = ForestInk
                        )
                        Text(
                            res.methodNote,
                            style = MaterialTheme.typography.bodySmall,
                            color = ForestInk.copy(alpha = 0.9f)
                        )
                    }
                }

                res.rows.forEach { row ->
                    RdStickerCard(containerColor = RdPaper, shadowOffset = 2.dp) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        "${row.name} (${row.count})",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = ForestInk
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Surface(
                                            shape = RoundedCornerShape(999.dp),
                                            color = RdLime,
                                            border = BorderStroke(1.dp, ForestInk)
                                        ) {
                                            Text(
                                                row.fractionText,
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold).merge(TabularAmountStyle),
                                                color = ForestInk,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                            )
                                        }
                                        Surface(
                                            shape = RoundedCornerShape(999.dp),
                                            color = RdMint.copy(alpha = 0.6f),
                                            border = BorderStroke(1.dp, ForestInk)
                                        ) {
                                            Text(
                                                row.percentText,
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold).merge(TabularAmountStyle),
                                                color = ForestInk,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        ShariaCalculator.formatRupiahId(row.totalAmountMinor),
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold).merge(TabularAmountStyle),
                                        color = RdPositive
                                    )
                                    val extraText = if (row.extraRp1Count > 0) {
                                        " (${row.extraRp1Count} orang +Rp1)"
                                    } else {
                                        ""
                                    }
                                    if (row.count > 1 || row.extraRp1Count > 0) {
                                        Text(
                                            "${ShariaCalculator.formatRupiahId(row.perPersonMinor)}/org$extraText",
                                            style = MaterialTheme.typography.labelSmall.merge(TabularAmountStyle),
                                            color = ForestInk.copy(alpha = 0.85f)
                                        )
                                    }
                                }
                            }
                            Text(
                                row.detail,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                RdStickerCard(containerColor = RdLime, shadowOffset = 3.dp) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp)
                            .testTag("waris_result_summary"),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            "Pembagian berhasil dihitung",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = ForestInk
                        )
                        Text(
                            ShariaCalculator.formatRupiahId(res.allocatedTotalMinor),
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold).merge(TabularAmountStyle),
                            color = ForestInk
                        )
                        Text(
                            "Total hasil pembagian sama dengan harta bersih, hingga satu rupiah terakhir.",
                            style = MaterialTheme.typography.bodySmall,
                            color = ForestInk.copy(alpha = 0.9f)
                        )
                    }
                }
            }
        }

        ShariaDisclaimerCard(
            text = "Hasil adalah simulasi faraid berdasarkan ahli waris yang dimasukkan, bukan dokumen penetapan ahli waris. Referensi: QS An-Nisa 4:11–12, 4:176 dan KHI Pasal 176–193.",
            links = listOf("Baca dalil waris (QS An-Nisa 4:176)" to "https://quran.com/id/4:176")
        )
    }
}

@Composable
private fun WarisSwitchRow(
    label: String,
    checked: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable { onCheckedChange(!checked) },
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = ForestInk, modifier = Modifier.weight(1f))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}

@Composable
private fun WarisAccordionCard(
    title: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    testTag: String,
    content: @Composable () -> Unit
) {
    val reduceMotion = LocalReduceMotion.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = RdMint.copy(alpha = 0.25f),
        border = BorderStroke(1.25.dp, ForestInk.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .testTag(testTag)
                    .clickable(onClick = onToggle)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    title,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                    color = ForestInk,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    imageVector = if (expanded) Icons.Filled.Remove else Icons.Filled.Add,
                    contentDescription = if (expanded) "Tutup $title" else "Buka $title",
                    tint = ForestInk
                )
            }
            AnimatedVisibility(
                visible = expanded,
                enter = if (reduceMotion) fadeIn(RdMotion.quickTween(1)) else fadeIn(RdMotion.quickTween(180)) + expandVertically(),
                exit = if (reduceMotion) fadeOut(RdMotion.quickTween(1)) else fadeOut(RdMotion.quickTween(140)) + shrinkVertically()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    content()
                }
            }
        }
    }
}
