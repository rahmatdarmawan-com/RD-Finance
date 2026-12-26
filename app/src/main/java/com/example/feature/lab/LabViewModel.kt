package com.example.feature.lab

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.RdFinanceApplication
import com.example.core.lab.GoalCategory
import com.example.core.lab.LabRepository
import com.example.core.lab.LabStoreData
import com.example.core.lab.RabItem
import com.example.core.lab.RabItemStatus
import com.example.core.lab.VendorPaymentStatus
import com.example.core.lab.WeddingVendor
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

enum class LabModule {
    HUB,
    GOALS,
    CALCULATORS,
    PROJECTS,
    WEDDING,
    SHARIA
}

class LabViewModel(private val repository: LabRepository) : ViewModel() {

    val data: StateFlow<LabStoreData> = repository.data
    val storageWarning: StateFlow<String?> = repository.storageWarning

    private val _activeModule = MutableStateFlow(LabModule.HUB)
    val activeModule: StateFlow<LabModule> = _activeModule.asStateFlow()

    init {
        viewModelScope.launch {
            repository.ensureLoaded()
        }
    }

    fun openModule(module: LabModule) {
        _activeModule.value = module
    }

    fun backToHub() {
        _activeModule.value = LabModule.HUB
    }

    // ---- RD Goals ----
    fun addGoal(title: String, category: GoalCategory, targetMinor: Long, targetDateLabel: String, note: String) {
        viewModelScope.launch {
            repository.addGoal(title, category, targetMinor, targetDateLabel, note)
        }
    }

    fun adjustGoalBalance(goalId: String, deltaMinor: Long) {
        viewModelScope.launch {
            repository.adjustGoalBalance(goalId, deltaMinor)
        }
    }

    fun deleteGoal(goalId: String) {
        viewModelScope.launch {
            repository.deleteGoal(goalId)
        }
    }

    // ---- RD Projects & RAB ----
    fun addProject(name: String, fundingSource: String, downPaymentMinor: Long) {
        viewModelScope.launch {
            repository.addProject(name, fundingSource, downPaymentMinor)
        }
    }

    fun deleteProject(projectId: String) {
        viewModelScope.launch {
            repository.deleteProject(projectId)
        }
    }

    fun addRabItem(
        projectId: String,
        groupName: String,
        itemName: String,
        estimatedMinor: Long,
        actualMinor: Long,
        status: RabItemStatus
    ) {
        viewModelScope.launch {
            repository.addRabItem(projectId, groupName, itemName, estimatedMinor, actualMinor, status)
        }
    }

    fun updateRabItem(projectId: String, item: RabItem) {
        viewModelScope.launch {
            repository.updateRabItem(projectId, item)
        }
    }

    fun deleteRabItem(projectId: String, itemId: String) {
        viewModelScope.launch {
            repository.deleteRabItem(projectId, itemId)
        }
    }

    // ---- RD Wedding Planner ----
    fun updateWeddingConfig(coupleTitle: String, guestCount: Int, cateringPerPaxMinor: Long, targetBudgetMinor: Long) {
        viewModelScope.launch {
            repository.updateWeddingConfig(coupleTitle, guestCount, cateringPerPaxMinor, targetBudgetMinor)
        }
    }

    fun applyWeddingTemplate() {
        viewModelScope.launch {
            repository.applyWeddingTemplate()
        }
    }

    fun addWeddingVendor(
        category: String,
        name: String,
        contractMinor: Long,
        paidMinor: Long,
        status: VendorPaymentStatus,
        dueLabel: String
    ) {
        viewModelScope.launch {
            repository.addWeddingVendor(category, name, contractMinor, paidMinor, status, dueLabel)
        }
    }

    fun updateWeddingVendor(vendor: WeddingVendor) {
        viewModelScope.launch {
            repository.updateWeddingVendor(vendor)
        }
    }

    fun deleteWeddingVendor(vendorId: String) {
        viewModelScope.launch {
            repository.deleteWeddingVendor(vendorId)
        }
    }

    companion object {
        fun factory(app: RdFinanceApplication): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    val repo = LabRepository(app.applicationContext, app.keyManager)
                    return LabViewModel(repo) as T
                }
            }
    }
}
