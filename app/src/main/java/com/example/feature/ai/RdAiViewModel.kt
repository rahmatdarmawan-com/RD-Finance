package com.example.feature.ai

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.ai.FirebaseRdAiService
import com.example.core.ai.RdAiChatMessage
import com.example.core.ai.RdAiErrorContext
import com.example.core.ai.RdAiErrorFormatter
import com.example.core.ai.RdAiMode
import com.example.core.ai.RdAiParsedDraft
import com.example.core.ai.RdAiPayloadRedactor
import com.example.core.ai.RdAiService
import com.example.core.ai.RdAiStreamEvent
import com.example.core.ai.RdAiUiState
import com.example.core.domain.CategoryType
import com.example.core.domain.TransactionType
import com.example.core.domain.WorkspaceSnapshot
import com.example.core.domain.WorkspaceType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class RdAiViewModel(
    private val aiService: RdAiService = FirebaseRdAiService()
) : ViewModel() {

    private val _uiState = MutableStateFlow(RdAiUiState())
    val uiState: StateFlow<RdAiUiState> = _uiState.asStateFlow()

    private var activeJob: Job? = null

    fun setMode(mode: RdAiMode) {
        _uiState.update { it.copy(mode = mode, errorMessage = null) }
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null, lastFailedPrompt = null) }
    }

    fun clearChatHistory() {
        activeJob?.cancel()
        _uiState.update {
            it.copy(
                messages = emptyList(),
                isGenerating = false,
                errorMessage = null,
                lastFailedPrompt = null
            )
        }
    }

    fun cancelGeneration() {
        activeJob?.cancel()
        activeJob = null
        _uiState.update { state ->
            state.copy(
                isGenerating = false,
                messages = state.messages.map { m -> if (m.isStreaming) m.copy(isStreaming = false) else m }
            )
        }
    }

    fun sendChatPrompt(
        prompt: String,
        snapshot: WorkspaceSnapshot?,
        yearMonth: String,
        includeRedactedSummary: Boolean
    ) {
        val cleanPrompt = prompt.trim()
        if (cleanPrompt.isEmpty() || _uiState.value.isGenerating) return

        val historySnapshot = _uiState.value.messages
        val userMsg = RdAiChatMessage(
            isUser = true,
            text = cleanPrompt,
            includedSummary = includeRedactedSummary && snapshot != null
        )
        val assistantMsg = RdAiChatMessage(
            isUser = false,
            text = "",
            isStreaming = true,
            includedSummary = includeRedactedSummary && snapshot != null
        )

        val redactedJson = if (includeRedactedSummary && snapshot != null) {
            RdAiPayloadRedactor.buildRedactedSummaryJson(snapshot, yearMonth)
        } else {
            null
        }

        _uiState.update {
            it.copy(
                mode = RdAiMode.CHAT,
                messages = it.messages + userMsg + assistantMsg,
                isGenerating = true,
                activeStatusText = if (redactedJson != null) {
                    "Membaca ringkasan bulan ini…"
                } else {
                    "Menyusun jawaban…"
                },
                errorMessage = null,
                lastFailedPrompt = null
            )
        }

        val wsLabel = snapshot?.workspace?.type?.let { WorkspaceType.fromCode(it).labelId } ?: "Pribadi"
        activeJob?.cancel()
        activeJob = viewModelScope.launch {
            try {
                aiService.streamFinancialChat(
                    history = historySnapshot,
                    userPrompt = cleanPrompt,
                    redactedSummaryJson = redactedJson,
                    workspaceTypeLabel = wsLabel
                ).collect { event ->
                    when (event) {
                        is RdAiStreamEvent.Chunk -> {
                            _uiState.update { state ->
                                val updated = state.messages.map { msg ->
                                    if (msg.id == assistantMsg.id) {
                                        msg.copy(
                                            text = msg.text + event.deltaText,
                                            usedFallbackModel = event.usedFallback
                                        )
                                    } else msg
                                }
                                state.copy(
                                    messages = updated,
                                    activeStatusText = "Menulis jawaban…"
                                )
                            }
                        }
                        is RdAiStreamEvent.Completed -> {
                            _uiState.update { state ->
                                state.copy(
                                    messages = state.messages.map { msg ->
                                        if (msg.id == assistantMsg.id) {
                                            msg.copy(
                                                isStreaming = false,
                                                usedFallbackModel = event.usedFallback
                                            )
                                        } else msg
                                    },
                                    isGenerating = false
                                )
                            }
                        }
                    }
                }
            } catch (c: CancellationException) {
                throw c
            } catch (t: Throwable) {
                val errText = RdAiErrorFormatter.toUserMessage(t)
                _uiState.update { state ->
                    state.copy(
                        // Remove empty placeholder bubble on error so UI stays honest and clean
                        messages = state.messages.filterNot { it.id == assistantMsg.id && it.text.isBlank() }
                            .map { if (it.id == assistantMsg.id) it.copy(isStreaming = false) else it },
                        isGenerating = false,
                        errorMessage = errText,
                        lastFailedPrompt = cleanPrompt
                    )
                }
            }
        }
    }

    fun regenerateLastResponse(
        snapshot: WorkspaceSnapshot?,
        yearMonth: String,
        includeRedactedSummary: Boolean
    ) {
        if (_uiState.value.isGenerating) return
        val currentMessages = _uiState.value.messages
        val lastUserIdx = currentMessages.indexOfLast { it.isUser }
        if (lastUserIdx < 0) return
        val lastUserPrompt = currentMessages[lastUserIdx].text
        val trimmedHistory = currentMessages.take(lastUserIdx)
        _uiState.update { it.copy(messages = trimmedHistory, errorMessage = null) }
        sendChatPrompt(
            prompt = lastUserPrompt,
            snapshot = snapshot,
            yearMonth = yearMonth,
            includeRedactedSummary = includeRedactedSummary
        )
    }

    fun parseTextToDrafts(
        freeText: String,
        snapshot: WorkspaceSnapshot?
    ) {
        val clean = freeText.trim()
        if (clean.isEmpty() || _uiState.value.isGenerating) return

        val (expenseCats, incomeCats) = extractCategoryNames(snapshot)

        _uiState.update {
            it.copy(
                mode = RdAiMode.DRAFT,
                isGenerating = true,
                activeStatusText = "Menyusun draf transaksi…",
                errorMessage = null,
                lastFailedPrompt = null
            )
        }

        activeJob?.cancel()
        activeJob = viewModelScope.launch {
            val result = aiService.parseTransactionDrafts(
                freeText = clean,
                availableExpenseCategories = expenseCats,
                availableIncomeCategories = incomeCats
            )
            applyDraftResult(result, snapshot, retryPrompt = clean, errorContext = RdAiErrorContext.DRAFT_TEXT)
        }
    }

    fun scanReceiptBitmap(
        receiptBitmap: android.graphics.Bitmap,
        snapshot: WorkspaceSnapshot?
    ) {
        if (_uiState.value.isGenerating) return
        val (expenseCats, incomeCats) = extractCategoryNames(snapshot)

        _uiState.update {
            it.copy(
                isGenerating = true,
                activeStatusText = "Membaca detail foto struk…",
                errorMessage = null,
                lastFailedPrompt = null
            )
        }

        activeJob?.cancel()
        activeJob = viewModelScope.launch {
            val result = aiService.extractReceiptDrafts(
                receiptBitmap = receiptBitmap,
                availableExpenseCategories = expenseCats,
                availableIncomeCategories = incomeCats
            )
            applyDraftResult(result, snapshot, retryPrompt = null, errorContext = RdAiErrorContext.RECEIPT)
        }
    }

    fun parseVoiceAudio(
        audioBytes: ByteArray,
        mimeType: String = "audio/mp4",
        snapshot: WorkspaceSnapshot?
    ) {
        if (_uiState.value.isGenerating) return
        val (expenseCats, incomeCats) = extractCategoryNames(snapshot)

        _uiState.update {
            it.copy(
                mode = RdAiMode.DRAFT,
                isGenerating = true,
                activeStatusText = "Memproses rekaman suara…",
                errorMessage = null,
                lastFailedPrompt = null
            )
        }

        activeJob?.cancel()
        activeJob = viewModelScope.launch {
            val result = aiService.extractVoiceDrafts(
                audioBytes = audioBytes,
                mimeType = mimeType,
                availableExpenseCategories = expenseCats,
                availableIncomeCategories = incomeCats
            )
            applyDraftResult(result, snapshot, retryPrompt = null, errorContext = RdAiErrorContext.VOICE)
        }
    }

    private fun extractCategoryNames(snapshot: WorkspaceSnapshot?): Pair<List<String>, List<String>> {
        val expenseCats = snapshot?.categories
            ?.filter { it.type == CategoryType.EXPENSE.name && it.archivedAtUtc == null }
            ?.map { it.name }
            .orEmpty()
        val incomeCats = snapshot?.categories
            ?.filter { it.type == CategoryType.INCOME.name && it.archivedAtUtc == null }
            ?.map { it.name }
            .orEmpty()
        return expenseCats to incomeCats
    }

    private fun applyDraftResult(
        result: Result<com.example.core.ai.RdAiParseResponse>,
        snapshot: WorkspaceSnapshot?,
        retryPrompt: String?,
        errorContext: RdAiErrorContext
    ) {
        val activeAccounts = snapshot?.accounts?.filter { it.archivedAtUtc == null }.orEmpty()
        val defaultAccountId = activeAccounts.firstOrNull()?.id.orEmpty()
        val defaultToAccountId = activeAccounts.getOrNull(1)?.id.orEmpty()

        result.onSuccess { parsed ->
            val enriched = parsed.drafts.map { draft ->
                val targetCatType = when (draft.type) {
                    TransactionType.INCOME -> CategoryType.INCOME.name
                    TransactionType.EXPENSE, TransactionType.REFUND -> CategoryType.EXPENSE.name
                    else -> null
                }
                val matchingCats = if (targetCatType == null) emptyList() else {
                    snapshot?.categories
                        ?.filter { it.type == targetCatType && it.archivedAtUtc == null }
                        .orEmpty()
                }
                val bestCatId = matchingCats.firstOrNull {
                    it.name.equals(draft.categoryHint, ignoreCase = true) ||
                        (draft.categoryHint.isNotBlank() && it.name.contains(draft.categoryHint, ignoreCase = true)) ||
                        (draft.categoryHint.isNotBlank() && draft.categoryHint.contains(it.name, ignoreCase = true))
                }?.id ?: matchingCats.firstOrNull()?.id.orEmpty()

                draft.copy(
                    selectedAccountId = defaultAccountId,
                    selectedToAccountId = if (draft.type == TransactionType.TRANSFER) defaultToAccountId else "",
                    selectedCategoryId = bestCatId
                )
            }

            _uiState.update {
                it.copy(
                    drafts = enriched,
                    draftSummary = parsed.summary.ifBlank { null },
                    draftWarnings = parsed.warnings,
                    isGenerating = false,
                    errorMessage = if (enriched.isEmpty() && parsed.warnings.isEmpty()) {
                        "Nominal transaksi belum terbaca jelas. Silakan coba lagi."
                    } else null
                )
            }
        }.onFailure { t ->
            if (t is CancellationException) throw t
            _uiState.update {
                it.copy(
                    isGenerating = false,
                    errorMessage = RdAiErrorFormatter.toUserMessage(t, errorContext),
                    lastFailedPrompt = retryPrompt
                )
            }
        }
    }

    fun updateDraft(updated: RdAiParsedDraft) {
        _uiState.update { state ->
            state.copy(drafts = state.drafts.map { if (it.id == updated.id) updated else it })
        }
    }

    fun markDraftSaved(draftId: String) {
        _uiState.update { state ->
            state.copy(drafts = state.drafts.map { if (it.id == draftId) it.copy(savedToLedger = true) else it })
        }
    }

    fun dismissDraft(draftId: String) {
        _uiState.update { state ->
            state.copy(drafts = state.drafts.filterNot { it.id == draftId })
        }
    }

    fun clearAllDrafts() {
        _uiState.update {
            it.copy(drafts = emptyList(), draftSummary = null, draftWarnings = emptyList(), errorMessage = null)
        }
    }

    companion object {
        fun factory(appContext: Context? = null): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return RdAiViewModel(FirebaseRdAiService(appContext?.applicationContext)) as T
            }
        }
    }
}
