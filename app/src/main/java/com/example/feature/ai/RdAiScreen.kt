package com.example.feature.ai

import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.StopCircle
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.example.R
import com.example.core.ai.RdAiChatMessage
import com.example.core.ai.RdAiMode
import com.example.core.ai.RdAiParsedDraft
import com.example.core.ai.RdAiPayloadRedactor
import com.example.core.ai.RdAiUiState
import com.example.core.design.RdAiThinkingBubble
import com.example.core.domain.WorkspaceSnapshot
import com.example.ui.theme.ForestInk
import com.example.ui.theme.RdGreen
import com.example.ui.theme.RdLime
import com.example.ui.theme.RdMint
import com.example.ui.theme.RdNegative
import com.example.ui.theme.RdNegativeContainer
import com.example.ui.theme.RdPaper
import com.example.ui.theme.RdWarning
import com.example.ui.theme.RdWarningContainer

/**
 * Calm, editorial Asisten Keuangan screen with zero generic AI styling or stacked boxes.
 * Uses clean typography, hairline dividers, underline tabs, and a direct receipt-camera shortcut.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RdAiScreen(
    aiState: RdAiUiState,
    snapshot: WorkspaceSnapshot?,
    yearMonth: String,
    isDemoMode: Boolean,
    consentAccepted: Boolean,
    shareAggregateSummary: Boolean,
    contentPadding: PaddingValues,
    onAcceptConsent: (shareSummary: Boolean) -> Unit,
    onToggleShareSummary: (Boolean) -> Unit,
    onChangeMode: (RdAiMode) -> Unit,
    onSendChat: (String) -> Unit,
    onParseDrafts: (String) -> Unit,
    onOpenCameraScanner: () -> Unit,
    onOpenVoiceRecorder: () -> Unit = {},
    onCancelGeneration: () -> Unit,
    onRetryLastPrompt: () -> Unit,
    onRegenerateLastResponse: () -> Unit = {},
    onClearChat: () -> Unit,
    onUpdateDraft: (RdAiParsedDraft) -> Unit,
    onSaveDraft: (RdAiParsedDraft) -> Unit,
    onDismissDraft: (String) -> Unit,
    onClearDrafts: () -> Unit
) {
    var chatInput by rememberSaveable { mutableStateOf("") }
    var draftInput by rememberSaveable { mutableStateOf("") }
    var showPayloadDialog by remember { mutableStateOf(false) }
    val coroutineScope = rememberCoroutineScope()

    val redactedPreview = remember(snapshot, yearMonth) {
        RdAiPayloadRedactor.buildRedactedSummaryJson(snapshot, yearMonth)
    }
    val listState = rememberLazyListState()

    val isNearBottom by remember {
        derivedStateOf {
            val info = listState.layoutInfo
            val lastVisible = info.visibleItemsInfo.lastOrNull()?.index ?: 0
            info.totalItemsCount <= 1 || lastVisible >= info.totalItemsCount - 2
        }
    }
    val showScrollToBottom by remember {
        derivedStateOf {
            aiState.mode == RdAiMode.CHAT &&
                aiState.messages.size >= 2 &&
                !isNearBottom
        }
    }

    // Auto-scroll smoothly only when the user is already near the bottom
    val lastMsgLength = aiState.messages.lastOrNull()?.text?.length ?: 0
    LaunchedEffect(aiState.messages.size, aiState.isGenerating) {
        if (aiState.mode == RdAiMode.CHAT && aiState.messages.isNotEmpty() && isNearBottom) {
            val target = listState.layoutInfo.totalItemsCount.coerceAtLeast(1) - 1
            listState.animateScrollToItem(target)
        }
    }
    LaunchedEffect(lastMsgLength) {
        if (aiState.mode == RdAiMode.CHAT && aiState.isGenerating && isNearBottom && listState.layoutInfo.totalItemsCount > 0) {
            listState.scrollToItem(listState.layoutInfo.totalItemsCount - 1)
        }
    }

    // Preserve failed prompt in the input field if empty so user can tweak/retry immediately
    LaunchedEffect(aiState.lastFailedPrompt) {
        val failed = aiState.lastFailedPrompt
        if (!failed.isNullOrBlank() && aiState.mode == RdAiMode.CHAT && chatInput.isBlank()) {
            chatInput = failed
        }
    }

    val starterPrompts = remember {
        listOf(
            "Recap arus kas bulan ini",
            "Pos paling boros apa ya?",
            "Prinsip investasi syariah untuk pemula"
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(RdPaper)
            .imePadding()
            .padding(
                top = contentPadding.calculateTopPadding(),
                bottom = contentPadding.calculateBottomPadding()
            )
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 20.dp,
                    end = 20.dp,
                    top = 12.dp,
                    bottom = 24.dp
                ),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
            // Editorial flat header (no gradient card, no sparkle badge, no robotic jargon)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.ai_placeholder_title),
                                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                                color = ForestInk
                            )
                            Spacer(Modifier.height(4.dp))
                            Box(
                                modifier = Modifier
                                    .width(44.dp)
                                    .height(4.dp)
                                    .background(RdLime, RoundedCornerShape(2.dp))
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = onOpenVoiceRecorder,
                                modifier = Modifier.testTag("assistant_mic_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Mic,
                                    contentDescription = "Rekam suara VN transaksi",
                                    tint = ForestInk
                                )
                            }
                            IconButton(
                                onClick = onOpenCameraScanner,
                                modifier = Modifier.testTag("assistant_camera_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.CameraAlt,
                                    contentDescription = "Foto struk belanja",
                                    tint = ForestInk
                                )
                            }
                            if (consentAccepted && aiState.mode == RdAiMode.CHAT && aiState.messages.isNotEmpty()) {
                                IconButton(
                                    onClick = onClearChat,
                                    modifier = Modifier.testTag("ai_clear_chat_button")
                                ) {
                                    Icon(
                                        Icons.Filled.DeleteOutline,
                                        contentDescription = "Bersihkan percakapan",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                    Text(
                        text = stringResource(R.string.ai_placeholder_body),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (!consentAccepted) {
                item {
                    HorizontalDivider(color = ForestInk.copy(alpha = 0.08f))
                }
                item {
                    RdAiConsentCard(
                        shareSummaryDefault = shareAggregateSummary,
                        redactedPayloadPreview = redactedPreview,
                        onAccept = onAcceptConsent
                    )
                }
                return@LazyColumn
            }

            // Clean underline tab bar (Tanya Jawab / Tulis Cepat)
            item {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(24.dp)
                    ) {
                        EditorialTab(
                            label = "Tanya Jawab",
                            selected = aiState.mode == RdAiMode.CHAT,
                            testTag = "ai_mode_chat",
                            onClick = { onChangeMode(RdAiMode.CHAT) }
                        )
                        EditorialTab(
                            label = "Catat Cepat",
                            selected = aiState.mode == RdAiMode.DRAFT,
                            testTag = "ai_mode_draft",
                            onClick = { onChangeMode(RdAiMode.DRAFT) }
                        )
                    }
                    HorizontalDivider(color = ForestInk.copy(alpha = 0.10f))
                }
            }

            // Subtle privacy line instead of a heavy boxed card
            if (aiState.mode == RdAiMode.CHAT) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (shareAggregateSummary) "Sertakan ringkasan bulan ini" else "Tanpa ringkasan angka",
                                style = MaterialTheme.typography.labelLarge,
                                color = ForestInk
                            )
                            Text(
                                text = "Nama rekening dan catatan pribadi tidak dikirim",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(
                            onClick = { showPayloadDialog = true },
                            modifier = Modifier.testTag("ai_inspect_payload_button")
                        ) {
                            Icon(
                                Icons.Filled.Visibility,
                                contentDescription = "Lihat contoh angka yang dikirim",
                                tint = ForestInk.copy(alpha = 0.72f)
                            )
                        }
                        Switch(
                            checked = shareAggregateSummary,
                            onCheckedChange = onToggleShareSummary
                        )
                    }
                }
            }

            // Honest Error Row
            if (aiState.errorMessage != null) {
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        color = RdNegativeContainer
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Filled.ErrorOutline, contentDescription = null, tint = RdNegative)
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = aiState.errorMessage,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ForestInk
                                )
                                if (aiState.lastFailedPrompt != null) {
                                    TextButton(
                                        onClick = onRetryLastPrompt,
                                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)
                                    ) {
                                        Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(stringResource(R.string.action_retry), color = RdNegative)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (aiState.mode == RdAiMode.CHAT) {
                if (aiState.messages.isEmpty() && !aiState.isGenerating) {
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = "Mulai dari pertanyaan cepat",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            starterPrompts.forEach { prompt ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { onSendChat(prompt) }
                                        .padding(vertical = 10.dp, horizontal = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = prompt,
                                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                                        color = ForestInk
                                    )
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.Send,
                                        contentDescription = null,
                                        tint = RdGreen,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                HorizontalDivider(color = ForestInk.copy(alpha = 0.06f))
                            }
                        }
                    }
                }

                val lastAssistantIndex = aiState.messages.indexOfLast { !it.isUser }
                itemsIndexed(aiState.messages, key = { _, m -> m.id }) { idx, msg ->
                    if (!msg.isUser && msg.text.isBlank() && msg.isStreaming) {
                        RdAiThinkingBubble(statusText = aiState.activeStatusText)
                    } else {
                        EditorialMessageRow(
                            msg = msg,
                            isLastAssistant = idx == lastAssistantIndex,
                            isGenerating = aiState.isGenerating,
                            onRegenerate = onRegenerateLastResponse
                        )
                    }
                }
            } else {
                // TULIS CEPAT / DRAFT PARSER MODE (flat editorial flow)
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = "Tulis transaksi, rekam suara, atau foto struk. Hasilnya menjadi draf yang dapat kamu periksa sebelum disimpan.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedTextField(
                            value = draftInput,
                            onValueChange = { draftInput = it.take(500) },
                            placeholder = { Text(stringResource(R.string.ai_draft_hint)) },
                            minLines = 2,
                            maxLines = 4,
                            shape = RoundedCornerShape(12.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                unfocusedContainerColor = Color.White,
                                focusedContainerColor = Color.White,
                                unfocusedBorderColor = ForestInk.copy(alpha = 0.14f)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("ai_draft_input")
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(
                                "bensin 100 ribu dan parkir 2 ribu",
                                "terima gaji 5 juta hari ini",
                                "makan siang 45rb dan kopi 22rb"
                            ).forEach { sample ->
                                Text(
                                    text = "“$sample”",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = RdGreen,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(RdMint.copy(alpha = 0.35f))
                                        .clickable { draftInput = sample }
                                        .padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { onParseDrafts(draftInput) },
                                enabled = !aiState.isGenerating && draftInput.isNotBlank(),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1.2f)
                                    .height(48.dp)
                                    .testTag("ai_parse_draft_button")
                            ) {
                                Text("Susun Draf", maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = onOpenVoiceRecorder,
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp),
                                modifier = Modifier
                                    .weight(0.95f)
                                    .height(48.dp)
                                    .testTag("ai_voice_note_button")
                            ) {
                                Icon(Icons.Filled.Mic, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Rekam VN", maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = onOpenCameraScanner,
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp),
                                modifier = Modifier
                                    .weight(0.95f)
                                    .height(48.dp)
                            ) {
                                Icon(Icons.Filled.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Struk", maxLines = 1)
                            }
                        }
                        if (aiState.drafts.isNotEmpty()) {
                            TextButton(
                                onClick = onClearDrafts,
                                contentPadding = PaddingValues(0.dp)
                            ) {
                                Text("Bersihkan daftar draf", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }

                if (aiState.isGenerating) {
                    item {
                        RdAiThinkingBubble(statusText = aiState.activeStatusText)
                    }
                }

                if (!aiState.draftSummary.isNullOrBlank()) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            HorizontalDivider(color = ForestInk.copy(alpha = 0.08f))
                            Text(
                                text = aiState.draftSummary,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                color = ForestInk,
                                modifier = Modifier.padding(top = 6.dp)
                            )
                        }
                    }
                }

                if (aiState.draftWarnings.isNotEmpty()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = RdWarningContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("Perlu dicek lagi:", style = MaterialTheme.typography.labelLarge, color = RdWarning)
                                aiState.draftWarnings.forEach { w ->
                                    Text("• $w", style = MaterialTheme.typography.bodySmall, color = ForestInk)
                                }
                            }
                        }
                    }
                }

                items(aiState.drafts, key = { it.id }) { draft ->
                    RdAiDraftCard(
                        draft = draft,
                        snapshot = snapshot,
                        isDemoMode = isDemoMode,
                        onChange = onUpdateDraft,
                        onSave = onSaveDraft,
                        onDismiss = { onDismissDraft(draft.id) }
                    )
                }
            }
        }

            // Floating Scroll-to-Bottom button when reading earlier messages
            androidx.compose.animation.AnimatedVisibility(
                visible = showScrollToBottom,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 16.dp, bottom = 12.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = RdPaper,
                    border = BorderStroke(1.25.dp, ForestInk.copy(alpha = 0.25f)),
                    shadowElevation = 2.dp
                ) {
                    IconButton(
                        onClick = {
                            coroutineScope.launch {
                                val target = listState.layoutInfo.totalItemsCount.coerceAtLeast(1) - 1
                                listState.animateScrollToItem(target)
                            }
                        },
                        modifier = Modifier.testTag("ai_scroll_to_bottom_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ArrowDownward,
                            contentDescription = "Lompat ke pesan terbaru",
                            tint = ForestInk,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        // Clean bottom composer bar (with camera shortcut!)
        AnimatedVisibility(visible = consentAccepted && aiState.mode == RdAiMode.CHAT) {
            Column(modifier = Modifier.background(Color.White)) {
                HorizontalDivider(color = ForestInk.copy(alpha = 0.08f))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    IconButton(
                        onClick = onOpenVoiceRecorder,
                        modifier = Modifier.testTag("composer_mic_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Mic,
                            contentDescription = "Rekam suara VN",
                            tint = ForestInk
                        )
                    }
                    IconButton(
                        onClick = onOpenCameraScanner,
                        modifier = Modifier.testTag("composer_camera_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CameraAlt,
                            contentDescription = "Scan foto struk",
                            tint = ForestInk
                        )
                    }
                    OutlinedTextField(
                        value = chatInput,
                        onValueChange = { chatInput = it.take(800) },
                        placeholder = { Text(stringResource(R.string.ai_input_hint)) },
                        maxLines = 3,
                        shape = RoundedCornerShape(20.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            unfocusedContainerColor = RdPaper,
                            focusedContainerColor = RdPaper,
                            unfocusedBorderColor = ForestInk.copy(alpha = 0.12f)
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("ai_chat_input")
                    )
                    if (aiState.isGenerating) {
                        FilledIconButton(
                            onClick = onCancelGeneration,
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = RdNegativeContainer,
                                contentColor = RdNegative
                            ),
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("ai_stop_button")
                        ) {
                            Icon(Icons.Filled.StopCircle, contentDescription = "Hentikan")
                        }
                    } else {
                        FilledIconButton(
                            onClick = {
                                val text = chatInput.trim()
                                if (text.isNotEmpty()) {
                                    chatInput = ""
                                    onSendChat(text)
                                }
                            },
                            enabled = chatInput.isNotBlank(),
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = RdGreen,
                                contentColor = RdPaper
                            ),
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("ai_send_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Kirim pesan")
                        }
                    }
                }
            }
        }
    }

    if (showPayloadDialog) {
        RdAiPayloadPreviewDialog(
            payloadJson = redactedPreview,
            onDismiss = { showPayloadDialog = false }
        )
    }
}

@Composable
private fun EditorialTab(
    label: String,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp)
            .testTag(testTag),
        horizontalAlignment = Alignment.Start
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            ),
            color = if (selected) ForestInk else MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(6.dp))
        Box(
            modifier = Modifier
                .width(if (selected) 36.dp else 0.dp)
                .height(3.dp)
                .background(if (selected) RdGreen else Color.Transparent, RoundedCornerShape(2.dp))
        )
    }
}

@Suppress("DEPRECATION")
@Composable
private fun EditorialMessageRow(
    msg: RdAiChatMessage,
    isLastAssistant: Boolean,
    isGenerating: Boolean,
    onRegenerate: () -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var copiedRecently by remember(msg.id) { mutableStateOf(false) }

    LaunchedEffect(copiedRecently) {
        if (copiedRecently) {
            delay(1800L)
            copiedRecently = false
        }
    }

    if (msg.isUser) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End
        ) {
            Surface(
                modifier = Modifier.widthIn(max = 290.dp),
                shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomStart = 18.dp, bottomEnd = 4.dp),
                color = RdGreen
            ) {
                Text(
                    text = msg.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = RdPaper,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                )
            }
        }
    } else {
        // Editorial reply with full-height lime margin rule & proper Markdown rendering
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .width(3.dp)
                        .fillMaxHeight()
                        .background(RdLime, RoundedCornerShape(2.dp))
                )
                Column(modifier = Modifier.weight(1f)) {
                    RdMarkdownContent(
                        markdown = msg.text,
                        isStreaming = msg.isStreaming
                    )
                    if (msg.isStreaming) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Menulis jawaban…",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (!msg.isStreaming && msg.text.isNotBlank()) {
                val plainText = remember(msg.text) { RdMarkdownParser.toPlainText(msg.text) }
                Row(
                    modifier = Modifier.padding(start = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    IconButton(
                        onClick = {
                            clipboard.setText(AnnotatedString(plainText))
                            copiedRecently = true
                        },
                        modifier = Modifier.testTag("ai_copy_message_button")
                    ) {
                        Icon(
                            imageVector = if (copiedRecently) Icons.Filled.Check else Icons.Filled.ContentCopy,
                            contentDescription = if (copiedRecently) "Jawaban disalin" else "Salin jawaban",
                            tint = if (copiedRecently) RdGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    IconButton(
                        onClick = {
                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, "$plainText\n\n— RD Finance")
                            }
                            runCatching {
                                context.startActivity(Intent.createChooser(sendIntent, "Bagikan jawaban"))
                            }
                        },
                        modifier = Modifier.testTag("ai_share_message_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Share,
                            contentDescription = "Bagikan jawaban",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    if (isLastAssistant && !isGenerating) {
                        IconButton(
                            onClick = onRegenerate,
                            modifier = Modifier.testTag("ai_regenerate_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Refresh,
                                contentDescription = "Buat ulang jawaban",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }
                    if (copiedRecently) {
                        Text(
                            text = "Disalin",
                            style = MaterialTheme.typography.labelSmall,
                            color = RdGreen
                        )
                    }
                }
            }
        }
    }
}
