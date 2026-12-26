package com.example.feature.onboarding

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import com.example.R
import com.example.core.common.CurrencyFormatter
import com.example.core.database.UserPreferences
import com.example.core.design.RdLogoMark
import com.example.core.design.RdStatusPill
import com.example.core.design.workspaceIconForType
import com.example.core.domain.WorkspaceType
import com.example.ui.theme.ForestInk
import com.example.ui.theme.RdLime
import com.example.ui.theme.RdMint
import com.example.ui.theme.RdPaper
import com.example.ui.theme.TabularAmountStyle

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnboardingScreen(
    isBusy: Boolean,
    defaultGoldPricePerGramIdr: Long = UserPreferences.DEFAULT_GOLD_PRICE_PER_GRAM_IDR,
    onComplete: (workspaceName: String, type: WorkspaceType, goldPricePerGramIdr: Long) -> Unit,
    onOpenDemoPreview: () -> Unit
) {
    var selectedType by rememberSaveable { mutableStateOf(WorkspaceType.PERSONAL) }
    var workspaceName by rememberSaveable { mutableStateOf("Keuangan Pribadi") }
    var goldPriceDigits by rememberSaveable { mutableStateOf(defaultGoldPricePerGramIdr.toString()) }
    var consentChecked by rememberSaveable { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(RdPaper)
            .safeDrawingPadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 600.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 20.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                RdLogoMark(size = 56.dp)
                Column {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        color = ForestInk
                    )
                    Text(
                        text = stringResource(R.string.app_tagline),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(Modifier.height(16.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                RdStatusPill(
                    text = stringResource(R.string.onboarding_badge_local),
                    containerColor = RdLime,
                    contentColor = ForestInk,
                    icon = Icons.Filled.Lock
                )
                RdStatusPill(
                    text = stringResource(R.string.onboarding_badge_lang),
                    containerColor = RdMint,
                    contentColor = ForestInk,
                    icon = Icons.Filled.Translate
                )
            }

            Spacer(Modifier.height(20.dp))
            Text(
                text = stringResource(R.string.onboarding_title),
                style = MaterialTheme.typography.headlineMedium,
                color = ForestInk
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.onboarding_subtitle),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(Modifier.height(24.dp))
            Text(
                text = stringResource(R.string.onboarding_ws_prompt),
                style = MaterialTheme.typography.titleMedium,
                color = ForestInk
            )
            Spacer(Modifier.height(10.dp))

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                WorkspaceType.entries.forEach { type ->
                    val selected = selectedType == type
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("onboarding_ws_${type.name.lowercase()}")
                            .clickable {
                                selectedType = type
                                workspaceName = when (type) {
                                    WorkspaceType.PERSONAL -> "Keuangan Pribadi"
                                    WorkspaceType.FAMILY -> "Keuangan Keluarga"
                                    WorkspaceType.ORGANIZATION -> "Kas Organisasi"
                                    WorkspaceType.BUSINESS -> "Buku Kas Usaha"
                                    WorkspaceType.PROJECT -> "Kas Proyek"
                                }
                            },
                        shape = RoundedCornerShape(16.dp),
                        color = if (selected) RdLime.copy(alpha = 0.55f) else MaterialTheme.colorScheme.surfaceContainerLowest,
                        border = BorderStroke(
                            width = if (selected) 2.dp else 1.dp,
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = workspaceIconForType(type),
                                contentDescription = null,
                                tint = ForestInk,
                                modifier = Modifier.size(22.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = type.labelId,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = ForestInk
                                )
                                Text(
                                    text = type.shortDescId,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Filled.CheckCircle,
                                    contentDescription = "Dipilih",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
            OutlinedTextField(
                value = workspaceName,
                onValueChange = { workspaceName = it.take(60) },
                label = { Text(stringResource(R.string.onboarding_ws_name_label)) },
                placeholder = { Text(stringResource(R.string.onboarding_ws_name_placeholder)) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("onboarding_ws_name_input")
            )

            if (selectedType == WorkspaceType.PERSONAL) {
                val parsedGoldPrice = CurrencyFormatter.parseIdrInput(goldPriceDigits)
                    ?: UserPreferences.DEFAULT_GOLD_PRICE_PER_GRAM_IDR
                val nisabAmount = parsedGoldPrice * UserPreferences.NISAB_GOLD_GRAMS
                Spacer(Modifier.height(14.dp))
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Acuan Zakat Pribadi (Opsional)",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = ForestInk
                        )
                        Text(
                            text = "Buat nampilin status zakat mal di Beranda. Default Rp2.500.000/gram (acuan Desember 2026) & bisa diubah kapan aja di Pengaturan.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedTextField(
                            value = goldPriceDigits,
                            onValueChange = { goldPriceDigits = CurrencyFormatter.sanitizeDigitsOnly(it).take(10) },
                            label = { Text("Harga emas per gram (Rp)") },
                            prefix = { Text("Rp ") },
                            supportingText = {
                                Text(
                                    text = "Nisab 85 gram = ${CurrencyFormatter.formatIdr(nisabAmount)}",
                                    style = MaterialTheme.typography.labelSmall.merge(TabularAmountStyle)
                                )
                            },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("onboarding_gold_price_input")
                        )
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { consentChecked = !consentChecked },
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = consentChecked,
                        onCheckedChange = { consentChecked = it },
                        modifier = Modifier.testTag("onboarding_consent_checkbox")
                    )
                    Text(
                        text = stringResource(R.string.onboarding_privacy_consent),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(end = 8.dp)
                    )
                }
            }

            Spacer(Modifier.height(20.dp))
            Button(
                onClick = {
                    val chosenGoldPrice = CurrencyFormatter.parseIdrInput(goldPriceDigits)
                        ?.takeIf { it > 0L }
                        ?: UserPreferences.DEFAULT_GOLD_PRICE_PER_GRAM_IDR
                    onComplete(workspaceName.trim(), selectedType, chosenGoldPrice)
                },
                enabled = consentChecked && workspaceName.isNotBlank() && !isBusy,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("onboarding_start_button")
            ) {
                Text(stringResource(R.string.onboarding_start_btn))
            }
            Spacer(Modifier.height(10.dp))
            OutlinedButton(
                onClick = onOpenDemoPreview,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("onboarding_demo_button")
            ) {
                Text(stringResource(R.string.onboarding_demo_btn))
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}
