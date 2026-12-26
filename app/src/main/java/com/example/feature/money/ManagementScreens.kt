package com.example.feature.money

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Unarchive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.common.CurrencyFormatter
import com.example.core.database.AccountEntity
import com.example.core.database.CategoryEntity
import com.example.core.database.WorkspaceEntity
import com.example.core.design.IconBadge
import com.example.core.design.IndonesianInstitutions
import com.example.core.design.InstitutionLogoBadge
import com.example.core.design.RdEmptyStateCard
import com.example.core.design.RdMonthSelector
import com.example.core.design.RdStatusPill
import com.example.core.design.accountIconForKind
import com.example.core.design.categoryIconForKey
import com.example.core.design.workspaceIconForType
import com.example.core.domain.AccountKind
import com.example.core.domain.BudgetStatus
import com.example.core.domain.CategoryType
import com.example.core.domain.LedgerCalculator
import com.example.core.domain.WorkspaceSnapshot
import com.example.core.domain.WorkspaceType
import com.example.ui.theme.ForestInk
import com.example.ui.theme.RdLime
import com.example.ui.theme.RdMint
import com.example.ui.theme.RdNegative
import com.example.ui.theme.RdNegativeContainer
import com.example.ui.theme.RdPaper
import com.example.ui.theme.RdPositive
import com.example.ui.theme.RdPositiveContainer
import com.example.ui.theme.RdWarning
import com.example.ui.theme.RdWarningContainer
import com.example.ui.theme.TabularAmountStyle

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AccountsScreen(
    snapshot: WorkspaceSnapshot?,
    balanceHidden: Boolean,
    isDemoMode: Boolean,
    onBack: () -> Unit,
    onCreateAccount: (String, AccountKind, Long) -> Unit,
    onUpdateAccount: (String, String, AccountKind) -> Unit,
    onArchiveAccount: (String, Boolean) -> Unit,
    onDeleteAccount: (String) -> Unit
) {
    BackHandler(onBack = onBack)
    val balances = remember(snapshot) { snapshot?.let { LedgerCalculator.computeAccountBalances(it) }.orEmpty() }
    var showCreateDialog by remember { mutableStateOf(false) }
    var editingAccount by remember { mutableStateOf<AccountEntity?>(null) }

    Scaffold(
        containerColor = RdPaper,
        topBar = {
            TopAppBar(
                title = { Text("Rekening IDR") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_back))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = RdPaper)
            )
        },
        floatingActionButton = {
            if (!isDemoMode) {
                FloatingActionButton(
                    onClick = { showCreateDialog = true },
                    containerColor = RdLime,
                    contentColor = ForestInk,
                    modifier = Modifier.testTag("accounts_add_fab")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = "Tambah rekening")
                }
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = innerPadding.calculateTopPadding() + 8.dp,
                bottom = innerPadding.calculateBottomPadding() + 88.dp
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Text(
                    text = "Saldo awal tidak dihitung sebagai pemasukan. Rekening yang sudah memiliki riwayat transaksi hanya dapat diarsipkan.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (balances.isEmpty()) {
                item {
                    RdEmptyStateCard(
                        title = stringResource(R.string.empty_account_title),
                        body = stringResource(R.string.empty_account_body),
                        actionLabel = if (!isDemoMode) "Tambah Rekening" else null,
                        onAction = { showCreateDialog = true }
                    )
                }
            } else {
                items(balances, key = { it.account.id }) { item ->
                    val kind = AccountKind.fromCode(item.account.kind)
                    val archived = item.account.archivedAtUtc != null
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        color = if (archived) MaterialTheme.colorScheme.surfaceContainer else MaterialTheme.colorScheme.surfaceContainerLowest
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                val matchedPreset = remember(item.account.name, kind) {
                                    IndonesianInstitutions.matchByName(item.account.name, kind)
                                }
                                if (matchedPreset != null) {
                                    InstitutionLogoBadge(preset = matchedPreset, size = 40.dp)
                                } else {
                                    IconBadge(
                                        icon = accountIconForKind(kind),
                                        containerColor = if (archived) MaterialTheme.colorScheme.surfaceVariant else RdMint.copy(alpha = 0.55f),
                                        iconTint = ForestInk
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(item.account.name, style = MaterialTheme.typography.titleMedium, color = ForestInk)
                                    Text(
                                        text = "${kind.labelId} • ${item.transactionCount} transaksi${if (archived) " • Diarsipkan" else ""}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = CurrencyFormatter.formatIdr(item.balanceMinor, balanceHidden),
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold).merge(TabularAmountStyle),
                                    color = if (item.balanceMinor < 0L) RdNegative else ForestInk
                                )
                            }
                            if (!isDemoMode) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End
                                ) {
                                    IconButton(onClick = { editingAccount = item.account }) {
                                        Icon(Icons.Filled.Edit, contentDescription = "Ubah rekening")
                                    }
                                    IconButton(onClick = { onArchiveAccount(item.account.id, !archived) }) {
                                        Icon(
                                            if (archived) Icons.Filled.Unarchive else Icons.Filled.Archive,
                                            contentDescription = if (archived) "Aktifkan kembali" else "Arsipkan rekening"
                                        )
                                    }
                                    if (item.transactionCount == 0) {
                                        IconButton(onClick = { onDeleteAccount(item.account.id) }) {
                                            Icon(Icons.Filled.DeleteOutline, contentDescription = "Hapus rekening kosong", tint = RdNegative)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        AccountFormDialog(
            title = "Tambah Rekening IDR",
            initialName = "",
            initialKind = AccountKind.BANK,
            showOpeningBalance = true,
            onDismiss = { showCreateDialog = false },
            onSave = { name, kind, opening ->
                showCreateDialog = false
                onCreateAccount(name, kind, opening)
            }
        )
    }

    editingAccount?.let { acc ->
        AccountFormDialog(
            title = "Ubah Rekening",
            initialName = acc.name,
            initialKind = AccountKind.fromCode(acc.kind),
            showOpeningBalance = false,
            onDismiss = { editingAccount = null },
            onSave = { name, kind, _ ->
                editingAccount = null
                onUpdateAccount(acc.id, name, kind)
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun AccountFormDialog(
    title: String,
    initialName: String,
    initialKind: AccountKind,
    showOpeningBalance: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, AccountKind, Long) -> Unit
) {
    var name by remember { mutableStateOf(initialName) }
    var kind by remember { mutableStateOf(initialKind) }
    var openingDigits by remember { mutableStateOf("") }
    var dropdownExpanded by remember { mutableStateOf(false) }

    val presets = remember(kind) { IndonesianInstitutions.presetsForKind(kind) }
    val initialMatch = remember(initialName, initialKind) {
        if (initialName.isBlank()) null else IndonesianInstitutions.matchByName(initialName, initialKind)
    }
    var selectedPresetId by remember {
        mutableStateOf(
            when {
                initialMatch != null -> initialMatch.id
                initialName.isNotBlank() -> "manual"
                else -> ""
            }
        )
    }
    val selectedPreset = presets.firstOrNull { it.id == selectedPresetId }
    val isManualMode = selectedPresetId == "manual" || (selectedPresetId.isBlank() && name.isNotBlank())
    val dropdownLabel = when {
        selectedPreset != null -> selectedPreset.displayName
        isManualMode -> "Lainnya (Isi Manual)"
        else -> "Pilih ${kind.labelId}"
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    AccountKind.entries.forEach { k ->
                        FilterChip(
                            selected = kind == k,
                            onClick = {
                                if (kind != k) {
                                    kind = k
                                    selectedPresetId = ""
                                    dropdownExpanded = false
                                }
                            },
                            label = { Text(k.labelId) }
                        )
                    }
                }

                ExposedDropdownMenuBox(
                    expanded = dropdownExpanded,
                    onExpandedChange = { dropdownExpanded = it }
                ) {
                    OutlinedTextField(
                        value = dropdownLabel,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Pilih Bank / E-Wallet") },
                        leadingIcon = if (selectedPreset != null) {
                            {
                                InstitutionLogoBadge(
                                    preset = selectedPreset,
                                    size = 28.dp,
                                    cornerRadius = 8.dp
                                )
                            }
                        } else null,
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = dropdownExpanded) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                            .testTag("account_preset_dropdown")
                    )
                    ExposedDropdownMenu(
                        expanded = dropdownExpanded,
                        onDismissRequest = { dropdownExpanded = false }
                    ) {
                        presets.forEach { preset ->
                            DropdownMenuItem(
                                text = {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        InstitutionLogoBadge(preset = preset, size = 30.dp, cornerRadius = 8.dp)
                                        Text(preset.displayName, style = MaterialTheme.typography.bodyMedium)
                                    }
                                },
                                onClick = {
                                    selectedPresetId = preset.id
                                    name = preset.displayName
                                    dropdownExpanded = false
                                }
                            )
                        }
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = "Lainnya (Isi Manual)",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = ForestInk
                                )
                            },
                            onClick = {
                                selectedPresetId = "manual"
                                if (presets.any { it.displayName == name }) name = ""
                                dropdownExpanded = false
                            }
                        )
                    }
                }

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(40) },
                    label = { Text(if (isManualMode) "Nama Rekening (Manual)" else "Label Rekening (bisa diedit)") },
                    placeholder = { Text("Misal: BCA Payroll, GoPay Utama") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("account_name_input")
                )

                if (showOpeningBalance) {
                    OutlinedTextField(
                        value = openingDigits,
                        onValueChange = { openingDigits = CurrencyFormatter.sanitizeDigitsOnly(it) },
                        label = { Text("Saldo Awal IDR (opsional)") },
                        prefix = { Text("Rp ") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("account_opening_input")
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = name.isNotBlank(),
                onClick = {
                    val opening = CurrencyFormatter.parseIdrInput(openingDigits, requirePositive = false) ?: 0L
                    onSave(name.trim(), kind, opening)
                },
                modifier = Modifier.testTag("account_save_button")
            ) { Text("Simpan") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoriesScreen(
    snapshot: WorkspaceSnapshot?,
    isDemoMode: Boolean,
    onBack: () -> Unit,
    onCreateCategory: (String, CategoryType) -> Unit,
    onArchiveCategory: (String, Boolean) -> Unit
) {
    BackHandler(onBack = onBack)
    var showAdd by remember { mutableStateOf(false) }
    var filterType by remember { mutableStateOf(CategoryType.EXPENSE) }
    val categories = remember(snapshot, filterType) {
        snapshot?.categories?.filter { it.type == filterType.name }.orEmpty()
    }

    Scaffold(
        containerColor = RdPaper,
        topBar = {
            TopAppBar(
                title = { Text("Kategori") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_back))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = RdPaper)
            )
        },
        floatingActionButton = {
            if (!isDemoMode) {
                FloatingActionButton(
                    onClick = { showAdd = true },
                    containerColor = RdLime,
                    contentColor = ForestInk
                ) {
                    Icon(Icons.Filled.Add, contentDescription = "Tambah kategori")
                }
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = innerPadding.calculateTopPadding() + 8.dp,
                bottom = innerPadding.calculateBottomPadding() + 88.dp
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CategoryType.entries.forEach { t ->
                        FilterChip(
                            selected = filterType == t,
                            onClick = { filterType = t },
                            label = { Text(t.labelId) }
                        )
                    }
                }
            }
            items(categories, key = { it.id }) { cat ->
                val archived = cat.archivedAtUtc != null
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = if (archived) MaterialTheme.colorScheme.surfaceContainer else MaterialTheme.colorScheme.surfaceContainerLowest
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        IconBadge(
                            icon = categoryIconForKey(cat.iconKey),
                            containerColor = if (filterType == CategoryType.INCOME) RdPositiveContainer else RdNegativeContainer,
                            iconTint = if (filterType == CategoryType.INCOME) RdPositive else RdNegative
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(cat.name, style = MaterialTheme.typography.titleSmall, color = ForestInk)
                            if (archived) {
                                Text("Diarsipkan", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        if (!isDemoMode) {
                            IconButton(onClick = { onArchiveCategory(cat.id, !archived) }) {
                                Icon(
                                    if (archived) Icons.Filled.Unarchive else Icons.Filled.Archive,
                                    contentDescription = if (archived) "Aktifkan" else "Arsipkan"
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAdd) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAdd = false },
            title = { Text("Tambah Kategori ${filterType.labelId}") },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(40) },
                    label = { Text("Nama Kategori") },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(
                    enabled = name.isNotBlank(),
                    onClick = {
                        showAdd = false
                        onCreateCategory(name.trim(), filterType)
                    }
                ) { Text("Simpan") }
            },
            dismissButton = { TextButton(onClick = { showAdd = false }) { Text("Batal") } }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BudgetsScreen(
    snapshot: WorkspaceSnapshot?,
    yearMonth: String,
    balanceHidden: Boolean,
    isDemoMode: Boolean,
    onShiftMonth: (Int) -> Unit,
    onBack: () -> Unit,
    onSaveBudgetLimit: (String, Long) -> Unit
) {
    BackHandler(onBack = onBack)
    val summary = remember(snapshot) { snapshot?.let { LedgerCalculator.computeCashflowSummary(it) } }
    val expenseCategories = remember(snapshot) {
        snapshot?.categories?.filter { it.type == CategoryType.EXPENSE.name && it.archivedAtUtc == null }.orEmpty()
    }
    var editingCategory by remember { mutableStateOf<CategoryEntity?>(null) }

    Scaffold(
        containerColor = RdPaper,
        topBar = {
            TopAppBar(
                title = { Text("Anggaran Bulanan") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_back))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = RdPaper)
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = innerPadding.calculateTopPadding() + 8.dp,
                bottom = innerPadding.calculateBottomPadding() + 28.dp
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                RdMonthSelector(yearMonth, onPrevious = { onShiftMonth(-1) }, onNext = { onShiftMonth(1) })
            }
            items(expenseCategories, key = { it.id }) { cat ->
                val cmp = summary?.budgetComparisons?.firstOrNull { it.category.id == cat.id }
                val limit = snapshot?.budgetLimitsByCategory?.get(cat.id) ?: 0L
                val actual = cmp?.actualMinor ?: 0L
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .let { if (!isDemoMode) it.clickable { editingCategory = cat } else it },
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLowest
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(cat.name, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = ForestInk)
                            if (cmp != null) {
                                val (bg, fg) = when (cmp.status) {
                                    BudgetStatus.OVER -> RdNegativeContainer to RdNegative
                                    BudgetStatus.WARNING -> RdWarningContainer to RdWarning
                                    else -> RdPositiveContainer to RdPositive
                                }
                                RdStatusPill(cmp.status.labelId, bg, fg)
                            } else {
                                Text("Ketuk untuk atur", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        if (limit > 0L) {
                            LinearProgressIndicator(
                                progress = { (actual.toFloat() / limit.toFloat()).coerceIn(0f, 1f) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(RoundedCornerShape(99.dp)),
                                color = if (actual > limit) RdNegative else RdPositive,
                                trackColor = MaterialTheme.colorScheme.surfaceVariant
                            )
                            Text(
                                text = "Realisasi ${CurrencyFormatter.formatIdr(actual, balanceHidden)} dari ${CurrencyFormatter.formatIdr(limit, balanceHidden)}",
                                style = MaterialTheme.typography.labelSmall.merge(TabularAmountStyle),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }

    editingCategory?.let { cat ->
        val existingLimit = snapshot?.budgetLimitsByCategory?.get(cat.id) ?: 0L
        var digits by remember { mutableStateOf(if (existingLimit > 0L) existingLimit.toString() else "") }
        AlertDialog(
            onDismissRequest = { editingCategory = null },
            title = { Text("Anggaran: ${cat.name}") },
            text = {
                OutlinedTextField(
                    value = digits,
                    onValueChange = { digits = CurrencyFormatter.sanitizeDigitsOnly(it) },
                    label = { Text("Batas Bulanan IDR (0 untuk hapus)") },
                    prefix = { Text("Rp ") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true
                )
            },
            confirmButton = {
                Button(onClick = {
                    val value = CurrencyFormatter.parseIdrInput(digits, requirePositive = false) ?: 0L
                    editingCategory = null
                    onSaveBudgetLimit(cat.id, value)
                }) { Text("Simpan") }
            },
            dismissButton = { TextButton(onClick = { editingCategory = null }) { Text("Batal") } }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun WorkspacesScreen(
    workspaces: List<WorkspaceEntity>,
    activeWorkspaceId: String?,
    onBack: () -> Unit,
    onSelectWorkspace: (String) -> Unit,
    onCreateWorkspace: (String, WorkspaceType) -> Unit
) {
    BackHandler(onBack = onBack)
    var showCreate by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = RdPaper,
        topBar = {
            TopAppBar(
                title = { Text("Workspace Terpisah") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_back))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = RdPaper)
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showCreate = true },
                containerColor = RdLime,
                contentColor = ForestInk,
                modifier = Modifier.testTag("workspaces_add_fab")
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Buat workspace")
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = innerPadding.calculateTopPadding() + 8.dp,
                bottom = innerPadding.calculateBottomPadding() + 88.dp
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Text(
                    text = stringResource(R.string.ws_switcher_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            items(workspaces, key = { it.id }) { ws ->
                val type = WorkspaceType.fromCode(ws.type)
                val isSelected = ws.id == activeWorkspaceId
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectWorkspace(ws.id) },
                    shape = RoundedCornerShape(18.dp),
                    color = if (isSelected) RdLime.copy(alpha = 0.55f) else MaterialTheme.colorScheme.surfaceContainerLowest
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        IconBadge(
                            icon = workspaceIconForType(type),
                            containerColor = RdMint.copy(alpha = 0.6f),
                            iconTint = ForestInk
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(ws.name, style = MaterialTheme.typography.titleMedium, color = ForestInk)
                            Text("${type.labelId} • IDR", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (isSelected) {
                            Icon(Icons.Filled.CheckCircle, contentDescription = "Aktif", tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        }
    }

    if (showCreate) {
        var name by remember { mutableStateOf("") }
        var type by remember { mutableStateOf(WorkspaceType.BUSINESS) }
        AlertDialog(
            onDismissRequest = { showCreate = false },
            title = { Text("Buat Workspace Baru") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it.take(60) },
                        label = { Text("Nama Workspace") },
                        singleLine = true
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        WorkspaceType.entries.forEach { t ->
                            FilterChip(
                                selected = type == t,
                                onClick = { type = t },
                                label = { Text(t.labelId) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = name.isNotBlank(),
                    onClick = {
                        showCreate = false
                        onCreateWorkspace(name.trim(), type)
                    }
                ) { Text("Buat") }
            },
            dismissButton = { TextButton(onClick = { showCreate = false }) { Text("Batal") } }
        )
    }
}
