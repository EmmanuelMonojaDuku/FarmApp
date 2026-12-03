package com.example.ui.operations

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.database.ShambaHubDatabase
import com.example.data.model.*
import com.example.data.repository.OperationsModuleRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

class OperationsModuleViewModel(application: Application) : AndroidViewModel(application) {
    private val database = ShambaHubDatabase.getDatabase(application, viewModelScope)
    private val repository = OperationsModuleRepository(
        opsModuleDao = database.operationsModuleDao(),
        financeAdvancedDao = database.financeAdvancedDao(),
        auditLogDao = database.auditLogDao(),
        syncDao = database.syncDao()
    )

    private val _activeFarmId = MutableStateFlow<String?>(null)

    fun setFarmId(farmId: String?) {
        if (_activeFarmId.value != farmId) {
            _activeFarmId.value = farmId
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    val healthRecords: StateFlow<List<HealthRecordEntity>> = _activeFarmId.flatMapLatest { farmId ->
        if (farmId != null) repository.getHealthRecordsForFarm(farmId) else flowOf(emptyList())
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    val farmTasks: StateFlow<List<FarmTaskEntity>> = _activeFarmId.flatMapLatest { farmId ->
        if (farmId != null) repository.getTasksForFarm(farmId) else flowOf(emptyList())
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    val supplyItems: StateFlow<List<SupplyItemEntity>> = _activeFarmId.flatMapLatest { farmId ->
        if (farmId != null) repository.getSupplyItemsForFarm(farmId) else flowOf(emptyList())
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    val customerAccounts: StateFlow<List<CustomerAccountEntity>> = _activeFarmId.flatMapLatest { farmId ->
        if (farmId != null) repository.getAccountsForFarm(farmId) else flowOf(emptyList())
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun recordHealthEvent(
        farmId: String,
        enterpriseId: String?,
        subjectLabel: String,
        recordType: HealthRecordType,
        conditionOrTreatment: String,
        symptoms: String,
        medicationName: String,
        dosage: String,
        vetName: String,
        withdrawalDays: Int,
        costMinor: Long,
        notes: String,
        actorName: String
    ) {
        viewModelScope.launch {
            repository.recordHealthEvent(
                farmId, enterpriseId, subjectLabel, recordType, conditionOrTreatment,
                symptoms, medicationName, dosage, vetName, withdrawalDays, costMinor, notes, actorName
            )
        }
    }

    fun cycleHealthStatus(record: HealthRecordEntity, actorName: String) {
        viewModelScope.launch {
            repository.cycleHealthStatus(record, actorName)
        }
    }

    fun createTask(
        farmId: String,
        enterpriseId: String?,
        title: String,
        description: String,
        category: TaskCategory,
        priority: TaskPriority,
        assigneeName: String,
        dueInHours: Int,
        isRecurringDaily: Boolean,
        actorName: String
    ) {
        viewModelScope.launch {
            repository.createTask(
                farmId, enterpriseId, title, description, category, priority,
                assigneeName, dueInHours, isRecurringDaily, actorName
            )
        }
    }

    fun toggleTaskCompleted(task: FarmTaskEntity, actorName: String) {
        viewModelScope.launch {
            repository.toggleTaskCompleted(task, actorName)
        }
    }

    fun deleteTask(task: FarmTaskEntity, actorName: String) {
        viewModelScope.launch {
            repository.deleteTask(task, actorName)
        }
    }

    fun addOrRestockSupply(
        farmId: String,
        enterpriseId: String?,
        name: String,
        category: SupplyCategory,
        addedQty: Double,
        unit: String,
        reorderLevel: Double,
        unitCostMinor: Long,
        supplierName: String,
        notes: String,
        existingItem: SupplyItemEntity?,
        actorName: String
    ) {
        viewModelScope.launch {
            repository.addOrRestockSupply(
                farmId, enterpriseId, name, category, addedQty, unit,
                reorderLevel, unitCostMinor, supplierName, notes, existingItem, actorName
            )
        }
    }

    fun logSupplyUsage(item: SupplyItemEntity, usedQty: Double, actorName: String) {
        viewModelScope.launch {
            repository.logSupplyUsage(item, usedQty, actorName)
        }
    }

    fun saveCustomerAccount(
        farmId: String,
        existing: CustomerAccountEntity?,
        name: String,
        phone: String,
        accountType: AccountType,
        location: String,
        notes: String,
        actorName: String
    ) {
        viewModelScope.launch {
            repository.saveCustomerAccount(farmId, existing, name, phone, accountType, location, notes, actorName)
        }
    }

    fun deleteCustomerAccount(account: CustomerAccountEntity, actorName: String) {
        viewModelScope.launch {
            repository.deleteCustomerAccount(account, actorName)
        }
    }
}
