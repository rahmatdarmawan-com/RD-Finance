package com.example

import android.content.ActivityNotFoundException
import android.os.Bundle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.PieChart
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.core.ai.RdAiMode
import com.example.core.database.TransactionEntity
import com.example.core.design.RdCuteLoadingScreen
import com.example.core.design.RdLogoMark
import com.example.core.design.RdMotion
import com.example.core.design.RdStatusPill
import com.example.core.design.workspaceIconForType
import com.example.core.security.configureAppCheck
import com.example.ui.theme.LocalReduceMotion
import com.example.core.domain.TransactionType
import com.example.core.domain.WorkspaceType
import com.example.feature.AppDestination
import com.example.feature.MainTab
import com.example.feature.RdFinanceViewModel
import com.example.core.export.ShareExportHelper
import com.example.feature.ai.RdAiScreen
import com.example.feature.ai.RdAiViewModel
import com.example.feature.ai.VoiceNoteBottomSheet
import com.example.feature.camera.ReceiptScannerScreen
import com.example.feature.home.HomeScreen
import com.example.feature.money.AccountsScreen
import com.example.feature.money.AddEditTransactionSheet
import com.example.feature.money.BudgetsScreen
import com.example.feature.money.CategoriesScreen
import com.example.feature.money.QuickAddActionSheet
import com.example.feature.money.TransactionDetailSheet
import com.example.feature.money.TransactionsScreen
import com.example.feature.money.WorkspacesScreen
import com.example.feature.lab.LabHubScreen
import com.example.feature.lab.LabModule
import com.example.feature.lab.LabViewModel
import com.example.feature.onboarding.OnboardingScreen
import com.example.feature.reports.ReportsScreen
import com.example.feature.security.AppLockScreen
import com.example.feature.settings.AboutScreen
import com.example.feature.settings.AiDiagnosticsScreen
import com.example.feature.settings.BackupAndExportScreen
import com.example.feature.settings.PermissionsStatusScreen
import com.example.feature.settings.SecuritySettingsScreen
import com.example.feature.settings.SettingsScreen
import com.example.ui.theme.ForestInk
import com.example.ui.theme.RdFinanceTheme
import com.example.ui.theme.RdLime
import com.example.ui.theme.RdMint
import com.example.ui.theme.RdNegative
import com.example.ui.theme.RdNegativeContainer
import com.example.ui.theme.RdPaper
import com.example.ui.theme.RdWarning
import com.example.ui.theme.RdWarningContainer

class MainActivity : FragmentActivity() {
    private var appViewModel: RdFinanceViewModel? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // CRITICAL: Configure Firebase App Check with launch intent BEFORE setContent, ViewModels, or Firebase calls.
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        val app = application as RdFinanceApplication
        setContent {
            val vm: RdFinanceViewModel = viewModel(factory = RdFinanceViewModel.factory(app))
            val aiVm: RdAiViewModel = viewModel(factory = RdAiViewModel.factory())
            val labVm: LabViewModel = viewModel(factory = LabViewModel.factory(app))
            appViewModel = vm
            val uiState by vm.uiState.collectAsStateWithLifecycle()
            RdFinanceTheme(reduceMotion = uiState.preferences.reduceMotion) {
                RdFinanceRoot(vm = vm, aiVm = aiVm, labVm = labVm)
            }
        }
    }

    override fun onPause() {
        super.onPause()
        appViewModel?.onAppPaused()
    }

    override fun onResume() {
        super.onResume()
        appViewModel?.onAppResumed()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RdFinanceRoot(vm: RdFinanceViewModel, aiVm: RdAiViewModel, labVm: LabViewModel) {
    val context = LocalContext.current
    val uiState by vm.uiState.collectAsStateWithLifecycle()
    val aiState by aiVm.uiState.collectAsStateWithLifecycle()
    val currentTab by vm.currentTab.collectAsStateWithLifecycle()
    val stack by vm.destinationStack.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    // SAF Launchers
    var pendingBackupPassphrase by remember { mutableStateOf<String?>(null) }
    var pendingRestorePassphrase by remember { mutableStateOf<String?>(null) }

    val xlsxExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
    ) { uri ->
        if (uri != null) vm.exportXlsxToUri(context, uri)
    }

    val csvExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) vm.exportCsvToUri(context, uri)
    }

    val backupCreateLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        val pass = pendingBackupPassphrase
        pendingBackupPassphrase = null
        if (uri != null && !pass.isNullOrBlank()) {
            vm.exportEncryptedBackupToUri(context, uri, pass)
        }
    }

    val backupOpenLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        val pass = pendingRestorePassphrase
        pendingRestorePassphrase = null
        if (uri != null && !pass.isNullOrBlank()) {
            vm.readAndVerifyBackupUri(context, uri, pass)
        }
    }

    LaunchedEffect(vm) {
        vm.messages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    // Fail-closed encryption guard
    val encryptionErr = uiState.encryptionError
    if (encryptionErr != null) {
        EncryptionBlockedScreen(reason = encryptionErr)
        return
    }

    val reduceMotionSplash = LocalReduceMotion.current
    var splashHoldDone by remember { mutableStateOf(reduceMotionSplash) }
    LaunchedEffect(reduceMotionSplash) {
        if (reduceMotionSplash) {
            splashHoldDone = true
        } else {
            // Let the user comfortably enjoy the slow coins-walking-into-wallet animation on startup
            kotlinx.coroutines.delay(4500L)
            splashHoldDone = true
        }
    }

    if (uiState.isLoading || !splashHoldDone) {
        RdCuteLoadingScreen()
        return
    }

    if (uiState.isLocked) {
        AppLockScreen(
            hasPinConfigured = uiState.preferences.hasPinConfigured,
            failedAttempts = uiState.failedPinAttempts,
            onBiometricSuccess = { vm.unlockViaBiometric() },
            onVerifyPin = { vm.verifyPinAndUnlock(it) }
        )
        return
    }

    if (!uiState.preferences.onboardingCompleted && !uiState.isDemoMode) {
        OnboardingScreen(
            isBusy = uiState.isBusy,
            defaultGoldPricePerGramIdr = uiState.preferences.goldPricePerGramIdr,
            onComplete = { name, type, goldPrice -> vm.completeOnboarding(name, type, goldPrice) },
            onOpenDemoPreview = { vm.enterIsolatedDemoMode() }
        )
        return
    }

    // Modal state for transactions & workspace switcher
    var showWorkspaceSheet by remember { mutableStateOf(false) }
    var showQuickAddSheet by remember { mutableStateOf(false) }
    var showVoiceNoteSheet by remember { mutableStateOf(false) }
    var formInitialType by remember { mutableStateOf<TransactionType?>(null) }
    var editingTx by remember { mutableStateOf<TransactionEntity?>(null) }
    var refundFromTx by remember { mutableStateOf<TransactionEntity?>(null) }
    var selectedDetailTx by remember { mutableStateOf<TransactionEntity?>(null) }

    val destination = stack.lastOrNull() ?: AppDestination.MainTabs

    fun shareCsvSafe() {
        val snap = uiState.activeSnapshot ?: run {
            vm.emitMessage("Pilih workspace terlebih dahulu.")
            return
        }
        ShareExportHelper.shareCsv(context, snap, uiState.selectedYearMonth)
            .onFailure { vm.emitMessage("Gagal membagikan CSV: ${it.message ?: "tidak ada aplikasi tujuan"}") }
    }

    fun shareXlsxSafe() {
        val snap = uiState.activeSnapshot ?: run {
            vm.emitMessage("Pilih workspace terlebih dahulu.")
            return
        }
        ShareExportHelper.shareXlsx(context, snap, uiState.selectedYearMonth)
            .onFailure { vm.emitMessage("Gagal membagikan XLSX: ${it.message ?: "tidak ada aplikasi tujuan"}") }
    }

    fun triggerXlsxSaf() {
        val wsSlug = ShareExportHelper.sanitizeFileName(uiState.activeSnapshot?.workspace?.name ?: "rdfinance")
        try {
            xlsxExportLauncher.launch("RD_Finance_${wsSlug}_${uiState.selectedYearMonth}.xlsx")
        } catch (_: ActivityNotFoundException) {
            vm.emitMessage("Pemilih file tidak tersedia; membuka menu Bagikan XLSX.")
            shareXlsxSafe()
        } catch (e: Exception) {
            vm.emitMessage("Dialihkan ke menu Bagikan XLSX: ${e.message ?: "pemilih file tidak tersedia"}")
            shareXlsxSafe()
        }
    }

    fun triggerCsvSaf() {
        val wsSlug = ShareExportHelper.sanitizeFileName(uiState.activeSnapshot?.workspace?.name ?: "rdfinance")
        try {
            csvExportLauncher.launch("RD_Finance_${wsSlug}_${uiState.selectedYearMonth}.csv")
        } catch (_: ActivityNotFoundException) {
            vm.emitMessage("Pemilih file tidak tersedia; membuka menu Bagikan CSV.")
            shareCsvSafe()
        } catch (e: Exception) {
            vm.emitMessage("Dialihkan ke menu Bagikan CSV: ${e.message ?: "pemilih file tidak tersedia"}")
            shareCsvSafe()
        }
    }

    fun triggerCalendarReminder() {
        val wsName = uiState.activeSnapshot?.workspace?.name ?: "RD Finance"
        ShareExportHelper.openCalendarReminder(
            context = context,
            title = "Review & Backup $wsName",
            description = "Waktunya memeriksa arus kas, budget bulanan, dan menyimpan backup .rdfbackup."
        ).onFailure {
            vm.emitMessage("Aplikasi Kalender tidak ditemukan di perangkat ini.")
        }
    }

    val reduceMotion = LocalReduceMotion.current

    Box(modifier = Modifier.fillMaxSize()) {
        AnimatedContent(
            targetState = Pair(destination, stack.size),
            transitionSpec = {
                if (reduceMotion) {
                    fadeIn(RdMotion.quickTween(1)) togetherWith fadeOut(RdMotion.quickTween(1))
                } else {
                    val pushing = targetState.second >= initialState.second
                    if (pushing) {
                        (slideInHorizontally(RdMotion.quickTween(RdMotion.SCREEN_TRANSITION_MS)) { it / 5 } + fadeIn(RdMotion.quickTween(220)))
                            .togetherWith(slideOutHorizontally(RdMotion.quickTween(RdMotion.SCREEN_TRANSITION_MS)) { -it / 8 } + fadeOut(RdMotion.quickTween(180)))
                    } else {
                        (slideInHorizontally(RdMotion.quickTween(RdMotion.SCREEN_TRANSITION_MS)) { -it / 8 } + fadeIn(RdMotion.quickTween(220)))
                            .togetherWith(slideOutHorizontally(RdMotion.quickTween(RdMotion.SCREEN_TRANSITION_MS)) { it / 5 } + fadeOut(RdMotion.quickTween(180)))
                    }
                }
            },
            label = "screen_stack_transition"
        ) { (dest, _) ->
        when (dest) {
            AppDestination.MainTabs -> {
                val activeWs = uiState.activeSnapshot?.workspace
                Scaffold(
                    containerColor = RdPaper,
                    contentWindowInsets = WindowInsets.navigationBars,
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    topBar = {
                        Column(modifier = Modifier.background(RdPaper)) {
                            TopAppBar(
                                colors = TopAppBarDefaults.topAppBarColors(containerColor = RdPaper),
                                title = {
                                    Surface(
                                        modifier = Modifier
                                            .testTag("header_workspace_switcher")
                                            .clickable { showWorkspaceSheet = true },
                                        shape = RoundedCornerShape(999.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainerLowest
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            RdLogoMark(size = 24.dp)
                                            Text(
                                                text = activeWs?.name ?: stringResource(R.string.app_name),
                                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                                color = ForestInk,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Icon(
                                                Icons.Filled.KeyboardArrowDown,
                                                contentDescription = "Ganti workspace",
                                                tint = ForestInk,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                },
                                actions = {
                                    IconButton(
                                        onClick = { vm.navigateTo(AppDestination.Settings) },
                                        modifier = Modifier.testTag("header_settings_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.AccountCircle,
                                            contentDescription = "Pengaturan dan Tentang Kami",
                                            tint = ForestInk
                                        )
                                    }
                                }
                            )
                            if (uiState.isDemoMode) {
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 4.dp),
                                    shape = RoundedCornerShape(12.dp),
                                    color = RdWarningContainer
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = stringResource(R.string.demo_banner_title),
                                                style = MaterialTheme.typography.labelLarge,
                                                color = RdWarning
                                            )
                                            Text(
                                                text = stringResource(R.string.demo_banner_body),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = ForestInk
                                            )
                                        }
                                        TextButton(onClick = { vm.exitIsolatedDemoMode() }) {
                                            Text(stringResource(R.string.demo_exit), color = RdWarning)
                                        }
                                    }
                                }
                            }
                        }
                    },
                    floatingActionButton = {
                        AnimatedVisibility(
                            visible = currentTab == MainTab.HOME || currentTab == MainTab.TRANSACTIONS,
                            enter = if (reduceMotion) fadeIn(RdMotion.quickTween(1)) else scaleIn(RdMotion.bouncySpring()) + fadeIn(RdMotion.quickTween(180)),
                            exit = if (reduceMotion) fadeOut(RdMotion.quickTween(1)) else scaleOut(RdMotion.quickTween(140)) + fadeOut(RdMotion.quickTween(140))
                        ) {
                            FloatingActionButton(
                                onClick = { showQuickAddSheet = true },
                                containerColor = RdLime,
                                contentColor = ForestInk,
                                modifier = Modifier.testTag("main_add_fab")
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = "Catat transaksi")
                            }
                        }
                    },
                    bottomBar = {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
                        ) {
                            val navColors = NavigationBarItemDefaults.colors(
                                selectedIconColor = ForestInk,
                                selectedTextColor = ForestInk,
                                indicatorColor = RdLime,
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            @Composable
                            fun NavPopIcon(selected: Boolean, filled: androidx.compose.ui.graphics.vector.ImageVector, outlined: androidx.compose.ui.graphics.vector.ImageVector) {
                                val iconScale by animateFloatAsState(
                                    targetValue = if (selected && !reduceMotion) 1.15f else 1f,
                                    animationSpec = RdMotion.bouncySpring(),
                                    label = "nav_icon_pop"
                                )
                                Icon(
                                    imageVector = if (selected) filled else outlined,
                                    contentDescription = null,
                                    modifier = Modifier.graphicsLayer {
                                        scaleX = iconScale
                                        scaleY = iconScale
                                    }
                                )
                            }
                            NavigationBarItem(
                                selected = currentTab == MainTab.HOME,
                                onClick = { vm.selectTab(MainTab.HOME) },
                                icon = { NavPopIcon(currentTab == MainTab.HOME, Icons.Filled.Home, Icons.Outlined.Home) },
                                label = { Text(stringResource(R.string.nav_home)) },
                                colors = navColors,
                                modifier = Modifier.testTag("nav_home")
                            )
                            NavigationBarItem(
                                selected = currentTab == MainTab.TRANSACTIONS,
                                onClick = { vm.selectTab(MainTab.TRANSACTIONS) },
                                icon = { NavPopIcon(currentTab == MainTab.TRANSACTIONS, Icons.AutoMirrored.Filled.ReceiptLong, Icons.AutoMirrored.Outlined.ReceiptLong) },
                                label = { Text(stringResource(R.string.nav_transactions)) },
                                colors = navColors,
                                modifier = Modifier.testTag("nav_transactions")
                            )
                            NavigationBarItem(
                                selected = currentTab == MainTab.AI,
                                onClick = { vm.selectTab(MainTab.AI) },
                                icon = { NavPopIcon(currentTab == MainTab.AI, Icons.Filled.Forum, Icons.Outlined.Forum) },
                                label = { Text(stringResource(R.string.nav_ai)) },
                                colors = navColors,
                                modifier = Modifier.testTag("nav_ai")
                            )
                            NavigationBarItem(
                                selected = currentTab == MainTab.LAB,
                                onClick = { vm.selectTab(MainTab.LAB) },
                                icon = { NavPopIcon(currentTab == MainTab.LAB, Icons.Filled.Science, Icons.Outlined.Science) },
                                label = { Text(stringResource(R.string.nav_lab)) },
                                colors = navColors,
                                modifier = Modifier.testTag("nav_lab")
                            )
                            NavigationBarItem(
                                selected = currentTab == MainTab.REPORTS,
                                onClick = { vm.selectTab(MainTab.REPORTS) },
                                icon = { NavPopIcon(currentTab == MainTab.REPORTS, Icons.Filled.PieChart, Icons.Outlined.PieChart) },
                                label = { Text(stringResource(R.string.nav_reports)) },
                                colors = navColors,
                                modifier = Modifier.testTag("nav_reports")
                            )
                        }
                    }
                ) { innerPadding ->
                    AnimatedContent(
                        targetState = currentTab,
                        transitionSpec = {
                            if (reduceMotion) {
                                fadeIn(RdMotion.quickTween(1)) togetherWith fadeOut(RdMotion.quickTween(1))
                            } else {
                                val forward = targetState.ordinal >= initialState.ordinal
                                (slideInHorizontally(RdMotion.quickTween(RdMotion.TAB_TRANSITION_MS)) { if (forward) it / 7 else -it / 7 } +
                                    fadeIn(RdMotion.quickTween(210)))
                                    .togetherWith(
                                        slideOutHorizontally(RdMotion.quickTween(200)) { if (forward) -it / 10 else it / 10 } +
                                            fadeOut(RdMotion.quickTween(140))
                                    )
                            }
                        },
                        label = "bottom_tab_transition"
                    ) { tab ->
                        when (tab) {
                            MainTab.HOME -> HomeScreen(
                                snapshot = uiState.activeSnapshot,
                                yearMonth = uiState.selectedYearMonth,
                                balanceHidden = uiState.balanceHidden,
                                goldPricePerGramIdr = uiState.preferences.goldPricePerGramIdr,
                                haulStartDateMillis = uiState.preferences.haulStartDateMillis,
                                contentPadding = innerPadding,
                                onToggleHideBalance = { vm.toggleBalanceVisibility() },
                                onShiftMonth = { vm.shiftMonth(it) },
                                onQuickRecord = { type -> formInitialType = type },
                                onOpenAccounts = { vm.navigateTo(AppDestination.Accounts) },
                                onOpenBudgets = { vm.navigateTo(AppDestination.Budgets) },
                                onOpenTransactions = { vm.selectTab(MainTab.TRANSACTIONS) },
                                onOpenSharia = {
                                    labVm.openModule(LabModule.SHARIA)
                                    vm.selectTab(MainTab.LAB)
                                },
                                onSaveZakatSettings = { price, haul ->
                                    vm.updateGoldPricePerGramIdr(price)
                                    vm.updateHaulStartDateMillis(haul)
                                },
                                onSelectTransaction = { selectedDetailTx = it }
                            )
                            MainTab.TRANSACTIONS -> TransactionsScreen(
                                snapshot = uiState.activeSnapshot,
                                yearMonth = uiState.selectedYearMonth,
                                balanceHidden = uiState.balanceHidden,
                                contentPadding = innerPadding,
                                onShiftMonth = { vm.shiftMonth(it) },
                                onOpenQuickAdd = { showQuickAddSheet = true },
                                onSelectTransaction = { selectedDetailTx = it }
                            )
                            MainTab.AI -> RdAiScreen(
                                aiState = aiState,
                                snapshot = uiState.activeSnapshot,
                                yearMonth = uiState.selectedYearMonth,
                                isDemoMode = uiState.isDemoMode,
                                consentAccepted = uiState.preferences.aiConsentAccepted,
                                shareAggregateSummary = uiState.preferences.aiShareAggregateSummary,
                                contentPadding = innerPadding,
                                onAcceptConsent = { share -> vm.updateAiConsent(true, share) },
                                onToggleShareSummary = { share -> vm.updateAiShareAggregateSummary(share) },
                                onChangeMode = { mode -> aiVm.setMode(mode) },
                                onSendChat = { prompt ->
                                    aiVm.sendChatPrompt(
                                        prompt = prompt,
                                        snapshot = uiState.activeSnapshot,
                                        yearMonth = uiState.selectedYearMonth,
                                        includeRedactedSummary = uiState.preferences.aiShareAggregateSummary
                                    )
                                },
                                onParseDrafts = { text ->
                                    aiVm.parseTextToDrafts(text, uiState.activeSnapshot)
                                },
                                onOpenCameraScanner = { vm.navigateTo(AppDestination.ReceiptScanner) },
                                onOpenVoiceRecorder = { showVoiceNoteSheet = true },
                                onCancelGeneration = { aiVm.cancelGeneration() },
                                onRetryLastPrompt = {
                                    val failed = aiState.lastFailedPrompt ?: return@RdAiScreen
                                    if (aiState.mode == RdAiMode.CHAT) {
                                        aiVm.sendChatPrompt(
                                            prompt = failed,
                                            snapshot = uiState.activeSnapshot,
                                            yearMonth = uiState.selectedYearMonth,
                                            includeRedactedSummary = uiState.preferences.aiShareAggregateSummary
                                        )
                                    } else {
                                        aiVm.parseTextToDrafts(failed, uiState.activeSnapshot)
                                    }
                                },
                                onRegenerateLastResponse = {
                                    aiVm.regenerateLastResponse(
                                        snapshot = uiState.activeSnapshot,
                                        yearMonth = uiState.selectedYearMonth,
                                        includeRedactedSummary = uiState.preferences.aiShareAggregateSummary
                                    )
                                },
                                onClearChat = { aiVm.clearChatHistory() },
                                onUpdateDraft = { aiVm.updateDraft(it) },
                                onSaveDraft = { draft ->
                                    vm.recordTransaction(
                                        type = draft.type,
                                        amountMinor = draft.amountMinor,
                                        feeMinor = 0L,
                                        accountId = draft.selectedAccountId,
                                        toAccountId = if (draft.type == TransactionType.TRANSFER) draft.selectedToAccountId else null,
                                        categoryId = if (draft.type == TransactionType.TRANSFER) null else draft.selectedCategoryId,
                                        occurredAtUtc = draft.occurredAtUtc,
                                        note = draft.note
                                    )
                                    aiVm.markDraftSaved(draft.id)
                                },
                                onDismissDraft = { aiVm.dismissDraft(it) },
                                onClearDrafts = { aiVm.clearAllDrafts() }
                            )
                            MainTab.LAB -> LabHubScreen(labVm = labVm, contentPadding = innerPadding)
                            MainTab.REPORTS -> ReportsScreen(
                                snapshot = uiState.activeSnapshot,
                                yearMonth = uiState.selectedYearMonth,
                                balanceHidden = uiState.balanceHidden,
                                contentPadding = innerPadding,
                                onShiftMonth = { vm.shiftMonth(it) },
                                onExportXlsx = { triggerXlsxSaf() },
                                onExportCsv = { triggerCsvSaf() },
                                onShareCsv = { shareCsvSafe() },
                                onShareXlsx = { shareXlsxSafe() },
                                onOpenBudgets = { vm.navigateTo(AppDestination.Budgets) }
                            )
                        }
                    }
                }
            }
            AppDestination.Accounts -> AccountsScreen(
                snapshot = uiState.activeSnapshot,
                balanceHidden = uiState.balanceHidden,
                isDemoMode = uiState.isDemoMode,
                onBack = { vm.navigateBack() },
                onCreateAccount = { n, k, o -> vm.createAccount(n, k, o) },
                onUpdateAccount = { id, n, k -> vm.updateAccount(id, n, k) },
                onArchiveAccount = { id, a -> vm.setAccountArchived(id, a) },
                onDeleteAccount = { id -> vm.deleteAccountIfUnused(id) }
            )
            AppDestination.Categories -> CategoriesScreen(
                snapshot = uiState.activeSnapshot,
                isDemoMode = uiState.isDemoMode,
                onBack = { vm.navigateBack() },
                onCreateCategory = { n, t -> vm.createCategory(n, t) },
                onArchiveCategory = { id, a -> vm.setCategoryArchived(id, a) }
            )
            AppDestination.Budgets -> BudgetsScreen(
                snapshot = uiState.activeSnapshot,
                yearMonth = uiState.selectedYearMonth,
                balanceHidden = uiState.balanceHidden,
                isDemoMode = uiState.isDemoMode,
                onShiftMonth = { vm.shiftMonth(it) },
                onBack = { vm.navigateBack() },
                onSaveBudgetLimit = { catId, limit -> vm.upsertBudgetLimit(catId, limit) }
            )
            AppDestination.Workspaces -> WorkspacesScreen(
                workspaces = uiState.workspaces,
                activeWorkspaceId = uiState.activeSnapshot?.workspace?.id,
                onBack = { vm.navigateBack() },
                onSelectWorkspace = { id ->
                    vm.selectWorkspace(id)
                    vm.navigateBack()
                },
                onCreateWorkspace = { n, t -> vm.createWorkspace(n, t) }
            )
            AppDestination.Settings -> SettingsScreen(
                preferences = uiState.preferences,
                isDemoMode = uiState.isDemoMode,
                onBack = { vm.navigateBack() },
                onOpenWorkspaces = { vm.navigateTo(AppDestination.Workspaces) },
                onOpenAccounts = { vm.navigateTo(AppDestination.Accounts) },
                onOpenCategories = { vm.navigateTo(AppDestination.Categories) },
                onOpenBudgets = { vm.navigateTo(AppDestination.Budgets) },
                onOpenBackupAndExport = { vm.navigateTo(AppDestination.BackupAndExport) },
                onOpenSecurity = { vm.navigateTo(AppDestination.Security) },
                onOpenPermissions = { vm.navigateTo(AppDestination.Permissions) },
                onOpenAiDiagnostics = { vm.navigateTo(AppDestination.AiDiagnostics) },
                onOpenAbout = { vm.navigateTo(AppDestination.About) },
                onToggleDemoMode = {
                    if (uiState.isDemoMode) vm.exitIsolatedDemoMode()
                    else vm.enterIsolatedDemoMode()
                },
                onToggleHideBalanceDefault = { vm.updateHideBalanceDefault(it) },
                onToggleReduceMotion = { vm.updateReduceMotion(it) },
                onSaveZakatSettings = { price, haul ->
                    vm.updateGoldPricePerGramIdr(price)
                    vm.updateHaulStartDateMillis(haul)
                },
                onWipeAllData = { vm.wipeAllLocalData() }
            )
            AppDestination.Security -> SecuritySettingsScreen(
                preferences = uiState.preferences,
                onBack = { vm.navigateBack() },
                onSetLockEnabled = { enabled, pin -> vm.setAppLockEnabled(enabled, pin) },
                onUpdatePin = { vm.updatePin(it) },
                onUpdateTimeout = { vm.updateLockTimeout(it) },
                onLockNow = { vm.lockNow() }
            )
            AppDestination.Permissions -> PermissionsStatusScreen(
                onBack = { vm.navigateBack() }
            )
            AppDestination.AiDiagnostics -> AiDiagnosticsScreen(
                onBack = { vm.navigateBack() }
            )
            AppDestination.BackupAndExport -> BackupAndExportScreen(
                manifests = uiState.backupManifests,
                pendingPreview = uiState.pendingBackupPreview,
                isBusy = uiState.isBusy,
                onBack = { vm.navigateBack() },
                onTriggerXlsxExport = { triggerXlsxSaf() },
                onTriggerCsvExport = { triggerCsvSaf() },
                onShareCsv = { shareCsvSafe() },
                onShareXlsx = { shareXlsxSafe() },
                onOpenCalendarReminder = { triggerCalendarReminder() },
                onTriggerBackupCreate = { pass ->
                    pendingBackupPassphrase = pass
                    try {
                        backupCreateLauncher.launch("RD_Finance_Backup_${uiState.selectedYearMonth}.rdfbackup")
                    } catch (_: ActivityNotFoundException) {
                        pendingBackupPassphrase = null
                        vm.emitMessage("Pemilih file tidak tersedia di perangkat ini.")
                    }
                },
                onTriggerRestorePick = { pass ->
                    pendingRestorePassphrase = pass
                    try {
                        backupOpenLauncher.launch(arrayOf("*/*"))
                    } catch (_: ActivityNotFoundException) {
                        pendingRestorePassphrase = null
                        vm.emitMessage("Pemilih file tidak tersedia di perangkat ini.")
                    }
                },
                onConfirmRestore = { vm.confirmRestoreFromPreview(context) },
                onDismissPreview = { vm.dismissBackupPreview() }
            )
            AppDestination.About -> AboutScreen(onBack = { vm.navigateBack() })
            AppDestination.ReceiptScanner -> ReceiptScannerScreen(
                aiState = aiState,
                snapshot = uiState.activeSnapshot,
                isDemoMode = uiState.isDemoMode,
                consentAccepted = uiState.preferences.aiConsentAccepted,
                shareAggregateSummary = uiState.preferences.aiShareAggregateSummary,
                redactedPayloadPreview = remember(uiState.activeSnapshot, uiState.selectedYearMonth) {
                    com.example.core.ai.RdAiPayloadRedactor.buildRedactedSummaryJson(
                        uiState.activeSnapshot,
                        uiState.selectedYearMonth
                    )
                },
                onAcceptConsent = { share -> vm.updateAiConsent(true, share) },
                onScanBitmap = { bmp -> aiVm.scanReceiptBitmap(bmp, uiState.activeSnapshot) },
                onUpdateDraft = { aiVm.updateDraft(it) },
                onSaveDraft = { draft ->
                    vm.recordTransaction(
                        type = draft.type,
                        amountMinor = draft.amountMinor,
                        feeMinor = 0L,
                        accountId = draft.selectedAccountId,
                        toAccountId = if (draft.type == TransactionType.TRANSFER) draft.selectedToAccountId else null,
                        categoryId = if (draft.type == TransactionType.TRANSFER) null else draft.selectedCategoryId,
                        occurredAtUtc = draft.occurredAtUtc,
                        note = draft.note
                    )
                    aiVm.markDraftSaved(draft.id)
                },
                onDismissDraft = { aiVm.dismissDraft(it) },
                onClearResults = { aiVm.clearAllDrafts() },
                onBack = { vm.navigateBack() }
            )
        }
        }

        // Snackbar overlay for secondary destinations too
        if (destination != AppDestination.MainTabs) {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 24.dp)
            )
        }
    }

    if (showWorkspaceSheet) {
        ModalBottomSheet(onDismissRequest = { showWorkspaceSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(stringResource(R.string.ws_switcher_title), style = MaterialTheme.typography.headlineSmall, color = ForestInk)
                Text(stringResource(R.string.ws_switcher_subtitle), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                uiState.workspaces.forEach { ws ->
                    val type = WorkspaceType.fromCode(ws.type)
                    val active = ws.id == uiState.activeSnapshot?.workspace?.id && !uiState.isDemoMode
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                showWorkspaceSheet = false
                                vm.selectWorkspace(ws.id)
                            },
                        shape = RoundedCornerShape(14.dp),
                        color = if (active) RdLime.copy(alpha = 0.6f) else MaterialTheme.colorScheme.surfaceContainerLowest
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(workspaceIconForType(type), contentDescription = null, tint = ForestInk)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(ws.name, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = ForestInk)
                                Text(type.labelId, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            if (active) Icon(Icons.Filled.CheckCircle, contentDescription = "Aktif", tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
                Button(
                    onClick = {
                        showWorkspaceSheet = false
                        vm.navigateTo(AppDestination.Workspaces)
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Kelola / Buat Workspace")
                }
            }
        }
    }

    if (showQuickAddSheet) {
        QuickAddActionSheet(
            onDismiss = { showQuickAddSheet = false },
            onSelectType = { type ->
                showQuickAddSheet = false
                formInitialType = type
            },
            onOpenAiDrafts = {
                showQuickAddSheet = false
                aiVm.setMode(RdAiMode.DRAFT)
                vm.selectTab(MainTab.AI)
            },
            onOpenReceiptScanner = {
                showQuickAddSheet = false
                vm.navigateTo(AppDestination.ReceiptScanner)
            },
            onOpenVoiceRecorder = {
                showQuickAddSheet = false
                showVoiceNoteSheet = true
            }
        )
    }

    if (showVoiceNoteSheet) {
        VoiceNoteBottomSheet(
            consentAccepted = uiState.preferences.aiConsentAccepted,
            onAcceptConsent = { vm.updateAiConsent(true, uiState.preferences.aiShareAggregateSummary) },
            onAudioReady = { bytes, mimeType ->
                showVoiceNoteSheet = false
                aiVm.setMode(RdAiMode.DRAFT)
                vm.selectTab(MainTab.AI)
                aiVm.parseVoiceAudio(bytes, mimeType, uiState.activeSnapshot)
            },
            onDismiss = { showVoiceNoteSheet = false }
        )
    }

    val activeSnap = uiState.activeSnapshot
    if (formInitialType != null && activeSnap != null) {
        AddEditTransactionSheet(
            snapshot = activeSnap,
            initialType = formInitialType!!,
            onDismiss = { formInitialType = null },
            onOpenAccounts = { vm.navigateTo(AppDestination.Accounts) },
            onSave = { type, amount, fee, accId, toId, catId, date, note, refId ->
                formInitialType = null
                vm.recordTransaction(type, amount, fee, accId, toId, catId, date, note, refId)
            }
        )
    }

    val detail = selectedDetailTx
    if (detail != null && activeSnap != null) {
        TransactionDetailSheet(
            tx = detail,
            snapshot = activeSnap,
            balanceHidden = uiState.balanceHidden,
            isDemoMode = uiState.isDemoMode,
            onDismiss = { selectedDetailTx = null },
            onEdit = {
                selectedDetailTx = null
                editingTx = detail
            },
            onRefund = {
                selectedDetailTx = null
                refundFromTx = detail
            },
            onVoid = {
                selectedDetailTx = null
                vm.voidTransaction(detail.id)
            }
        )
    }

    if (editingTx != null && activeSnap != null) {
        AddEditTransactionSheet(
            snapshot = activeSnap,
            initialType = TransactionType.fromCode(editingTx!!.type),
            editingTx = editingTx,
            onDismiss = { editingTx = null },
            onOpenAccounts = { vm.navigateTo(AppDestination.Accounts) },
            onSave = { _, amount, fee, accId, toId, catId, date, note, _ ->
                val id = editingTx!!.id
                editingTx = null
                vm.editTransaction(id, amount, fee, accId, toId, catId, date, note)
            }
        )
    }

    if (refundFromTx != null && activeSnap != null) {
        AddEditTransactionSheet(
            snapshot = activeSnap,
            initialType = TransactionType.REFUND,
            refundFromTx = refundFromTx,
            onDismiss = { refundFromTx = null },
            onOpenAccounts = { vm.navigateTo(AppDestination.Accounts) },
            onSave = { type, amount, fee, accId, toId, catId, date, note, refId ->
                refundFromTx = null
                vm.recordTransaction(type, amount, fee, accId, toId, catId, date, note, refId)
            }
        )
    }
}

@Composable
private fun EncryptionBlockedScreen(reason: String) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(RdPaper)
            .safeDrawingPadding()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = RdNegativeContainer
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(Icons.Filled.ErrorOutline, contentDescription = null, tint = RdNegative, modifier = Modifier.size(48.dp))
                Text(
                    text = stringResource(R.string.encryption_error_title),
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    color = RdNegative
                )
                Text(
                    text = stringResource(R.string.encryption_error_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = ForestInk
                )
                RdStatusPill(
                    text = "AKSES DIKUNCI DEMI AMAN",
                    containerColor = RdNegative,
                    contentColor = RdPaper
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = reason,
                    style = MaterialTheme.typography.bodySmall,
                    color = ForestInk
                )
            }
        }
    }
}
