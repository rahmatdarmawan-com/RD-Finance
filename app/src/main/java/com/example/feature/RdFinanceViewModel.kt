package com.example.feature

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.DatabaseInitState
import com.example.RdFinanceApplication
import com.example.core.common.DateUtilsId
import com.example.core.database.BackupManifestEntity
import com.example.core.database.UserPreferences
import com.example.core.database.UserPreferencesDataStore
import com.example.core.database.WorkspaceEntity
import com.example.core.domain.AccountKind
import com.example.core.domain.CategoryType
import com.example.core.domain.DemoIsolatedData
import com.example.core.domain.DomainResult
import com.example.core.domain.RdFinanceRepository
import com.example.core.domain.TransactionType
import com.example.core.domain.WorkspaceSnapshot
import com.example.core.domain.WorkspaceType
import com.example.core.export.BackupPreview
import com.example.core.export.CsvExporter
import com.example.core.export.LocalBackupManager
import com.example.core.export.XlsxExporter
import com.example.core.security.KeystoreKeyManager
import com.example.core.security.PinHasher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

enum class MainTab { HOME, TRANSACTIONS, AI, LAB, REPORTS }

sealed class AppDestination {
    data object MainTabs : AppDestination()
    data object Accounts : AppDestination()
    data object Categories : AppDestination()
    data object Budgets : AppDestination()
    data object Workspaces : AppDestination()
    data object Settings : AppDestination()
    data object About : AppDestination()
    data object BackupAndExport : AppDestination()
    data object Security : AppDestination()
    data object Permissions : AppDestination()
    data object AiDiagnostics : AppDestination()
    data object ReceiptScanner : AppDestination()
}

data class RdMainUiState(
    val isLoading: Boolean = true,
    val encryptionError: String? = null,
    val preferences: UserPreferences = UserPreferences(),
    val isLocked: Boolean = false,
    val failedPinAttempts: Int = 0,
    val pinLockoutUntilMillis: Long = 0L,
    val isDemoMode: Boolean = false,
    val balanceHidden: Boolean = false,
    val workspaces: List<WorkspaceEntity> = emptyList(),
    val activeSnapshot: WorkspaceSnapshot? = null,
    val backupManifests: List<BackupManifestEntity> = emptyList(),
    val selectedYearMonth: String = DateUtilsId.currentYearMonth(),
    val pendingBackupPreview: BackupPreview? = null,
    val isBusy: Boolean = false
)

@OptIn(ExperimentalCoroutinesApi::class)
class RdFinanceViewModel(
    private val preferencesStore: UserPreferencesDataStore,
    private val repository: RdFinanceRepository?,
    private val backupManager: LocalBackupManager?,
    private val keyManager: KeystoreKeyManager?,
    private val encryptionError: String?
) : ViewModel() {

    private val _selectedYearMonth = MutableStateFlow(DateUtilsId.currentYearMonth())
    private val _isDemoMode = MutableStateFlow(false)
    private val _balanceHidden = MutableStateFlow(false)
    private val _isLocked = MutableStateFlow(false)
    private val _failedPinAttempts = MutableStateFlow(0)
    private val _pinLockoutUntil = MutableStateFlow(0L)
    private val _pendingBackupPreview = MutableStateFlow<BackupPreview?>(null)
    private val _isBusy = MutableStateFlow(false)
    private val _currentTab = MutableStateFlow(MainTab.HOME)
    val currentTab: StateFlow<MainTab> = _currentTab.asStateFlow()

    private val _destinationStack = MutableStateFlow<List<AppDestination>>(listOf(AppDestination.MainTabs))
    val destinationStack: StateFlow<List<AppDestination>> = _destinationStack.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private var lastBackgroundTimestampMillis: Long = 0L
    private var initialLockApplied: Boolean = false
    private var initialHideApplied: Boolean = false

    private val workspacesFlow = repository?.observeWorkspaces() ?: flowOf(emptyList())
    private val manifestsFlow = repository?.observeBackupManifests() ?: flowOf(emptyList())

    private val activeSnapshotFlow = combine(
        preferencesStore.preferencesFlow,
        workspacesFlow,
        _selectedYearMonth,
        _isDemoMode
    ) { prefs, workspaces, yearMonth, demo ->
        Triple(prefs, workspaces, Pair(yearMonth, demo))
    }.flatMapLatest { (prefs, workspaces, ymAndDemo) ->
        val (yearMonth, demo) = ymAndDemo
        if (demo) {
            flowOf(DemoIsolatedData.buildSampleSnapshot(yearMonth))
        } else if (repository == null) {
            flowOf(null)
        } else {
            val activeId = prefs.activeWorkspaceId?.takeIf { id -> workspaces.any { it.id == id } }
                ?: workspaces.firstOrNull()?.id
            if (activeId == null) flowOf(null)
            else repository.observeWorkspaceSnapshot(activeId, yearMonth)
        }
    }

    val uiState: StateFlow<RdMainUiState> = combine(
        combine(preferencesStore.preferencesFlow, workspacesFlow, activeSnapshotFlow, manifestsFlow) { p, w, s, m ->
            Quad(p, w, s, m)
        },
        combine(_selectedYearMonth, _isDemoMode, _balanceHidden, _isLocked) { ym, demo, hide, lock ->
            Quad(ym, demo, hide, lock)
        },
        combine(_failedPinAttempts, _pinLockoutUntil, _pendingBackupPreview, _isBusy) { fa, lu, pv, busy ->
            Quad(fa, lu, pv, busy)
        }
    ) { (prefs, workspaces, snapshot, manifests), (ym, demo, hide, locked), (fa, lu, preview, busy) ->
        if (!initialLockApplied) {
            initialLockApplied = true
            if (prefs.appLockEnabled) _isLocked.value = true
        }
        if (!initialHideApplied) {
            initialHideApplied = true
            if (prefs.hideBalanceDefault) _balanceHidden.value = true
        }
        RdMainUiState(
            isLoading = false,
            encryptionError = encryptionError,
            preferences = prefs,
            isLocked = locked && prefs.appLockEnabled,
            failedPinAttempts = fa,
            pinLockoutUntilMillis = lu,
            isDemoMode = demo,
            balanceHidden = hide,
            workspaces = workspaces,
            activeSnapshot = snapshot,
            backupManifests = manifests,
            selectedYearMonth = ym,
            pendingBackupPreview = preview,
            isBusy = busy
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = RdMainUiState(isLoading = true, encryptionError = encryptionError)
    )

    private data class Quad<A, B, C, D>(val a: A, val b: B, val c: C, val d: D)

    fun selectTab(tab: MainTab) {
        _currentTab.value = tab
    }

    fun navigateTo(destination: AppDestination) {
        if (_destinationStack.value.lastOrNull() != destination) {
            _destinationStack.value = _destinationStack.value + destination
        }
    }

    fun navigateBack(): Boolean {
        val stack = _destinationStack.value
        return if (stack.size > 1) {
            _destinationStack.value = stack.dropLast(1)
            true
        } else false
    }

    fun toggleBalanceVisibility() {
        _balanceHidden.value = !_balanceHidden.value
    }

    fun shiftMonth(delta: Int) {
        _selectedYearMonth.value = DateUtilsId.shiftYearMonth(_selectedYearMonth.value, delta)
    }

    fun enterIsolatedDemoMode() {
        _isDemoMode.value = true
        _currentTab.value = MainTab.HOME
        _destinationStack.value = listOf(AppDestination.MainTabs)
        _messages.tryEmit("Mode Demo Terisolasi aktif. Data tidak masuk database.")
    }

    fun exitIsolatedDemoMode() {
        _isDemoMode.value = false
        _currentTab.value = MainTab.HOME
        _destinationStack.value = listOf(AppDestination.MainTabs)
    }

    fun onAppPaused() {
        lastBackgroundTimestampMillis = System.currentTimeMillis()
    }

    fun onAppResumed() {
        val prefs = uiState.value.preferences
        if (!prefs.appLockEnabled) return
        if (lastBackgroundTimestampMillis == 0L) return
        val elapsedSeconds = (System.currentTimeMillis() - lastBackgroundTimestampMillis) / 1000L
        if (elapsedSeconds >= prefs.lockTimeoutSeconds) {
            _isLocked.value = true
        }
    }

    fun lockNow() {
        if (uiState.value.preferences.appLockEnabled) {
            _isLocked.value = true
        }
    }

    fun unlockViaBiometric() {
        _isLocked.value = false
        _failedPinAttempts.value = 0
        _pinLockoutUntil.value = 0L
    }

    fun verifyPinAndUnlock(pin: String): Boolean {
        val now = System.currentTimeMillis()
        if (now < _pinLockoutUntil.value) {
            val sec = ((_pinLockoutUntil.value - now) / 1000L) + 1
            _messages.tryEmit("Terlalu banyak percobaan. Tunggu $sec detik.")
            return false
        }
        val prefs = uiState.value.preferences
        val hash = prefs.pinHashBase64
        val salt = prefs.pinSaltBase64
        if (hash.isNullOrBlank() || salt.isNullOrBlank()) {
            _isLocked.value = false
            return true
        }
        val ok = PinHasher.verifyPin(pin, hash, salt)
        if (ok) {
            _isLocked.value = false
            _failedPinAttempts.value = 0
            _pinLockoutUntil.value = 0L
        } else {
            val attempts = _failedPinAttempts.value + 1
            _failedPinAttempts.value = attempts
            if (attempts >= 5) {
                _pinLockoutUntil.value = now + 30_000L
                _messages.tryEmit("PIN salah 5 kali. Dikunci sementara 30 detik.")
            } else {
                _messages.tryEmit("PIN tidak cocok (${attempts}/5).")
            }
        }
        return ok
    }

    fun completeOnboarding(
        workspaceName: String,
        type: WorkspaceType,
        goldPricePerGramIdr: Long = UserPreferences.DEFAULT_GOLD_PRICE_PER_GRAM_IDR
    ) {
        val repo = repository ?: return
        viewModelScope.launch {
            _isBusy.value = true
            if (goldPricePerGramIdr > 0L) {
                preferencesStore.setGoldPricePerGramIdr(goldPricePerGramIdr)
            }
            when (val res = repo.createWorkspace(workspaceName, type, includeDefaultCategories = true)) {
                is DomainResult.Success -> {
                    _isDemoMode.value = false
                    preferencesStore.setOnboardingCompleted(true, res.data.id)
                    _messages.tryEmit("Ruang '${res.data.name}' siap digunakan.")
                }
                is DomainResult.Error -> _messages.tryEmit(res.message)
            }
            _isBusy.value = false
        }
    }

    fun updateGoldPricePerGramIdr(priceIdr: Long) {
        if (priceIdr <= 0L) return
        viewModelScope.launch {
            preferencesStore.setGoldPricePerGramIdr(priceIdr)
            _messages.tryEmit("Acuan harga emas diperbarui.")
        }
    }

    fun updateHaulStartDateMillis(startMillis: Long?) {
        viewModelScope.launch {
            preferencesStore.setHaulStartDateMillis(startMillis)
            _messages.tryEmit(
                if (startMillis == null) "Tanggal mulai haul dihapus."
                else "Tanggal mulai haul disimpan."
            )
        }
    }

    fun selectWorkspace(workspaceId: String) {
        viewModelScope.launch {
            _isDemoMode.value = false
            preferencesStore.setActiveWorkspaceId(workspaceId)
        }
    }

    fun createWorkspace(name: String, type: WorkspaceType, switchToNew: Boolean = true) {
        val repo = repository ?: return
        viewModelScope.launch {
            when (val res = repo.createWorkspace(name, type, includeDefaultCategories = true)) {
                is DomainResult.Success -> {
                    if (switchToNew) {
                        _isDemoMode.value = false
                        preferencesStore.setActiveWorkspaceId(res.data.id)
                    }
                    _messages.tryEmit("Workspace '${res.data.name}' dibuat.")
                }
                is DomainResult.Error -> _messages.tryEmit(res.message)
            }
        }
    }

    fun renameWorkspace(workspaceId: String, newName: String) {
        val repo = repository ?: return
        viewModelScope.launch {
            when (val res = repo.renameWorkspace(workspaceId, newName)) {
                is DomainResult.Success -> _messages.tryEmit("Nama workspace diperbarui.")
                is DomainResult.Error -> _messages.tryEmit(res.message)
            }
        }
    }

    fun createAccount(name: String, kind: AccountKind, openingBalanceMinor: Long) {
        val repo = repository ?: return
        val wsId = ensureRealWorkspaceId() ?: return
        viewModelScope.launch {
            when (val res = repo.createAccount(wsId, name, kind, openingBalanceMinor)) {
                is DomainResult.Success -> _messages.tryEmit("Rekening '${res.data.name}' ditambahkan.")
                is DomainResult.Error -> _messages.tryEmit(res.message)
            }
        }
    }

    fun updateAccount(accountId: String, name: String, kind: AccountKind) {
        val repo = repository ?: return
        if (blockIfDemo()) return
        viewModelScope.launch {
            when (val res = repo.updateAccount(accountId, name, kind)) {
                is DomainResult.Success -> _messages.tryEmit("Rekening diperbarui.")
                is DomainResult.Error -> _messages.tryEmit(res.message)
            }
        }
    }

    fun setAccountArchived(accountId: String, archived: Boolean) {
        val repo = repository ?: return
        if (blockIfDemo()) return
        viewModelScope.launch {
            when (val res = repo.setAccountArchived(accountId, archived)) {
                is DomainResult.Success -> _messages.tryEmit(if (archived) "Rekening diarsipkan." else "Rekening diaktifkan lagi.")
                is DomainResult.Error -> _messages.tryEmit(res.message)
            }
        }
    }

    fun deleteAccountIfUnused(accountId: String) {
        val repo = repository ?: return
        if (blockIfDemo()) return
        viewModelScope.launch {
            when (val res = repo.deleteAccountIfUnused(accountId)) {
                is DomainResult.Success -> _messages.tryEmit("Rekening kosong dihapus.")
                is DomainResult.Error -> _messages.tryEmit(res.message)
            }
        }
    }

    fun createCategory(name: String, type: CategoryType) {
        val repo = repository ?: return
        val wsId = ensureRealWorkspaceId() ?: return
        viewModelScope.launch {
            when (val res = repo.createCategory(wsId, name, type)) {
                is DomainResult.Success -> _messages.tryEmit("Kategori '${res.data.name}' ditambahkan.")
                is DomainResult.Error -> _messages.tryEmit(res.message)
            }
        }
    }

    fun setCategoryArchived(categoryId: String, archived: Boolean) {
        val repo = repository ?: return
        if (blockIfDemo()) return
        viewModelScope.launch {
            when (val res = repo.setCategoryArchived(categoryId, archived)) {
                is DomainResult.Success -> _messages.tryEmit(if (archived) "Kategori diarsipkan." else "Kategori diaktifkan lagi.")
                is DomainResult.Error -> _messages.tryEmit(res.message)
            }
        }
    }

    fun recordTransaction(
        type: TransactionType,
        amountMinor: Long,
        feeMinor: Long,
        accountId: String,
        toAccountId: String?,
        categoryId: String?,
        occurredAtUtc: Long,
        note: String,
        referenceTxId: String? = null
    ) {
        val repo = repository ?: return
        val wsId = ensureRealWorkspaceId() ?: return
        viewModelScope.launch {
            when (val res = repo.recordTransaction(
                workspaceId = wsId,
                type = type,
                amountMinor = amountMinor,
                feeMinor = feeMinor,
                accountId = accountId,
                toAccountId = toAccountId,
                categoryId = categoryId,
                occurredAtUtc = occurredAtUtc,
                note = note,
                referenceTxId = referenceTxId
            )) {
                is DomainResult.Success -> _messages.tryEmit("${type.labelId} berhasil dicatat.")
                is DomainResult.Error -> _messages.tryEmit(res.message)
            }
        }
    }

    fun editTransaction(
        txId: String,
        amountMinor: Long,
        feeMinor: Long,
        accountId: String,
        toAccountId: String?,
        categoryId: String?,
        occurredAtUtc: Long,
        note: String
    ) {
        val repo = repository ?: return
        if (blockIfDemo()) return
        viewModelScope.launch {
            when (val res = repo.editTransaction(txId, amountMinor, feeMinor, accountId, toAccountId, categoryId, occurredAtUtc, note)) {
                is DomainResult.Success -> _messages.tryEmit("Transaksi diperbarui (revisi #${res.data.revisionNumber}).")
                is DomainResult.Error -> _messages.tryEmit(res.message)
            }
        }
    }

    fun voidTransaction(txId: String) {
        val repo = repository ?: return
        if (blockIfDemo()) return
        viewModelScope.launch {
            when (val res = repo.voidTransaction(txId)) {
                is DomainResult.Success -> _messages.tryEmit("Transaksi dibatalkan. Saldo telah disesuaikan.")
                is DomainResult.Error -> _messages.tryEmit(res.message)
            }
        }
    }

    fun upsertBudgetLimit(categoryId: String, limitMinor: Long) {
        val repo = repository ?: return
        val wsId = ensureRealWorkspaceId() ?: return
        val ym = _selectedYearMonth.value
        viewModelScope.launch {
            when (val res = repo.upsertBudgetLimit(wsId, ym, categoryId, limitMinor)) {
                is DomainResult.Success -> _messages.tryEmit("Anggaran diperbarui.")
                is DomainResult.Error -> _messages.tryEmit(res.message)
            }
        }
    }

    fun updateHideBalanceDefault(hidden: Boolean) {
        viewModelScope.launch {
            preferencesStore.setHideBalanceDefault(hidden)
            _balanceHidden.value = hidden
        }
    }

    fun updateReduceMotion(enabled: Boolean) {
        viewModelScope.launch {
            preferencesStore.setReduceMotion(enabled)
        }
    }

    fun updateAiConsent(accepted: Boolean, shareAggregateSummary: Boolean) {
        viewModelScope.launch {
            preferencesStore.setAiConsent(accepted, shareAggregateSummary)
            if (accepted) _messages.tryEmit("Asisten dan pemindai struk siap digunakan.")
        }
    }

    fun updateAiShareAggregateSummary(share: Boolean) {
        viewModelScope.launch {
            preferencesStore.setAiShareAggregateSummary(share)
        }
    }

    fun setAppLockEnabled(enabled: Boolean, pinIfNeeded: String? = null) {
        viewModelScope.launch {
            if (enabled && !pinIfNeeded.isNullOrBlank()) {
                val hashed = PinHasher.hashPin(pinIfNeeded)
                preferencesStore.setPinHash(hashed.hashBase64, hashed.saltBase64)
            }
            preferencesStore.setAppLockEnabled(enabled)
            _messages.tryEmit(if (enabled) "Kunci aplikasi aktif." else "Kunci aplikasi dinonaktifkan.")
        }
    }

    fun updatePin(newPin: String) {
        viewModelScope.launch {
            runCatching { PinHasher.hashPin(newPin) }
                .onSuccess { hashed ->
                    preferencesStore.setPinHash(hashed.hashBase64, hashed.saltBase64)
                    preferencesStore.setAppLockEnabled(true)
                    _messages.tryEmit("PIN 6 angka berhasil disimpan.")
                }
                .onFailure { _messages.tryEmit(it.message ?: "PIN tidak valid.") }
        }
    }

    fun updateLockTimeout(seconds: Int) {
        viewModelScope.launch {
            preferencesStore.setLockTimeoutSeconds(seconds)
        }
    }

    fun emitMessage(message: String) {
        _messages.tryEmit(message)
    }

    fun exportXlsxToUri(context: Context, uri: Uri) {
        val snapshot = uiState.value.activeSnapshot
        if (snapshot == null) {
            _messages.tryEmit("Pilih workspace terlebih dahulu.")
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val out = context.contentResolver.openOutputStream(uri)
                        ?: error("Tidak dapat membuka tujuan file.")
                    out.use { XlsxExporter.writeToOutputStream(snapshot, it) }
                }
            }
            _isBusy.value = false
            result.onSuccess {
                _messages.tryEmit("File XLSX tersimpan. Perlu diketahui file ini tidak terenkripsi.")
            }.onFailure {
                _messages.tryEmit("Gagal menyimpan XLSX: ${it.message}")
            }
        }
    }

    fun exportCsvToUri(context: Context, uri: Uri) {
        val snapshot = uiState.value.activeSnapshot
        if (snapshot == null) {
            _messages.tryEmit("Pilih workspace terlebih dahulu.")
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val out = context.contentResolver.openOutputStream(uri)
                        ?: error("Tidak dapat membuka tujuan file CSV.")
                    out.use { CsvExporter.writeToOutputStream(snapshot, it) }
                }
            }
            _isBusy.value = false
            result.onSuccess {
                _messages.tryEmit("File CSV tersimpan. Perlu diketahui file ini tidak terenkripsi.")
            }.onFailure {
                _messages.tryEmit("Gagal menyimpan CSV: ${it.message}")
            }
        }
    }

    fun exportEncryptedBackupToUri(context: Context, uri: Uri, passphrase: String) {
        val bm = backupManager ?: return
        val repo = repository ?: return
        if (blockIfDemo()) return
        viewModelScope.launch {
            _isBusy.value = true
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val created = bm.createEncryptedBackup(passphrase)
                    val out = context.contentResolver.openOutputStream(uri)
                        ?: error("Tidak dapat membuka lokasi backup.")
                    out.use { it.write(created.encryptedBytes); it.flush() }
                    repo.recordBackupManifest(created.manifest)
                    created.manifest
                }
            }
            _isBusy.value = false
            result.onSuccess { m ->
                _messages.tryEmit("Backup tersimpan (${m.workspaceCount} ruang, ${m.transactionCount} transaksi).")
            }.onFailure {
                _messages.tryEmit("Gagal membuat backup: ${it.message}")
            }
        }
    }

    fun readAndVerifyBackupUri(context: Context, uri: Uri, passphrase: String) {
        val bm = backupManager ?: return
        viewModelScope.launch {
            _isBusy.value = true
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                        ?: error("Tidak dapat membaca file backup.")
                    bm.decryptAndVerifyBackup(bytes, passphrase).getOrThrow()
                }
            }
            _isBusy.value = false
            result.onSuccess { preview ->
                _pendingBackupPreview.value = preview
            }.onFailure {
                _messages.tryEmit("Gagal membuka backup: ${it.message}")
            }
        }
    }

    fun dismissBackupPreview() {
        _pendingBackupPreview.value = null
    }

    fun confirmRestoreFromPreview(context: Context) {
        val preview = _pendingBackupPreview.value ?: return
        val bm = backupManager ?: return
        val km = keyManager
        viewModelScope.launch {
            _isBusy.value = true
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    // Save a local pre-restore safety snapshot encrypted via Android Keystore (no predictable passphrase)
                    if (km != null) {
                        val safetyFile = File(context.noBackupFilesDir, "pre_restore_snapshot.bin")
                        val randomPass = ByteArray(24).also { java.security.SecureRandom().nextBytes(it) }
                            .joinToString("") { "%02x".format(it) }
                        val safetyResult = bm.createEncryptedBackup(
                            passphrase = randomPass,
                            iterations = 10_000,
                            destinationType = "PRE_RESTORE"
                        )
                        val wrapped = km.encryptLocalSnapshot(safetyResult.encryptedBytes)
                        safetyFile.writeBytes(wrapped)
                    }
                    bm.restoreReplaceAtomically(preview).getOrThrow()
                }
            }
            _isBusy.value = false
            _pendingBackupPreview.value = null
            result.onSuccess { firstWsId ->
                _isDemoMode.value = false
                if (firstWsId != null) {
                    preferencesStore.setOnboardingCompleted(true, firstWsId)
                }
                _messages.tryEmit("Data berhasil dipulihkan dan saldo terverifikasi.")
            }.onFailure {
                _messages.tryEmit("Pemulihan dibatalkan, data lama tetap aman: ${it.message}")
            }
        }
    }

    fun wipeAllLocalData() {
        val repo = repository ?: return
        viewModelScope.launch {
            _isBusy.value = true
            repo.wipeAllLocalData()
            preferencesStore.clearAll()
            _isDemoMode.value = false
            _destinationStack.value = listOf(AppDestination.MainTabs)
            _currentTab.value = MainTab.HOME
            _isBusy.value = false
            _messages.tryEmit("Seluruh data lokal telah dihapus.")
        }
    }

    private fun blockIfDemo(): Boolean {
        if (_isDemoMode.value) {
            _messages.tryEmit("Keluar dari Mode Demo untuk menyimpan perubahan.")
            return true
        }
        return false
    }

    private fun ensureRealWorkspaceId(): String? {
        if (blockIfDemo()) return null
        val id = uiState.value.activeSnapshot?.workspace?.id
        if (id == null) _messages.tryEmit("Buat workspace terlebih dahulu.")
        return id
    }

    companion object {
        fun factory(app: RdFinanceApplication): ViewModelProvider.Factory {
            return object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    val state = app.dbInitState
                    return when (state) {
                        is DatabaseInitState.Ready -> RdFinanceViewModel(
                            preferencesStore = app.preferencesDataStore,
                            repository = state.repository,
                            backupManager = state.backupManager,
                            keyManager = app.keyManager,
                            encryptionError = null
                        )
                        is DatabaseInitState.BlockedEncryptionFailure -> RdFinanceViewModel(
                            preferencesStore = app.preferencesDataStore,
                            repository = null,
                            backupManager = null,
                            keyManager = app.keyManager,
                            encryptionError = state.reason
                        )
                    } as T
                }
            }
        }
    }
}
