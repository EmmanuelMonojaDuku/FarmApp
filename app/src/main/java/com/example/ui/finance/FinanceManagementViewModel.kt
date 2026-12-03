package com.example.ui.finance

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.database.ShambaHubDatabase
import com.example.data.model.*
import com.example.data.repository.AdvancedFinanceRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

class FinanceManagementViewModel(application: Application) : AndroidViewModel(application) {
    private val database = ShambaHubDatabase.getDatabase(application, viewModelScope)
    private val repository = AdvancedFinanceRepository(
        financeDao = database.financeDao(),
        advancedDao = database.financeAdvancedDao(),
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
    val budgets: StateFlow<List<FinancialBudgetEntity>> = _activeFarmId.flatMapLatest { farmId ->
        if (farmId != null) repository.getBudgetsForFarm(farmId) else flowOf(emptyList())
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    val invoices: StateFlow<List<FinancialInvoiceEntity>> = _activeFarmId.flatMapLatest { farmId ->
        if (farmId != null) repository.getInvoicesForFarm(farmId) else flowOf(emptyList())
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    val accounts: StateFlow<List<CustomerAccountEntity>> = _activeFarmId.flatMapLatest { farmId ->
        if (farmId != null) repository.getAccountsForFarm(farmId) else flowOf(emptyList())
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun createBudget(
        farmId: String,
        enterpriseId: String?,
        category: String,
        periodLabel: String,
        allocatedMinor: Long,
        thresholdPct: Int,
        notes: String,
        actorName: String
    ) {
        viewModelScope.launch {
            repository.createBudget(farmId, enterpriseId, category, periodLabel, allocatedMinor, thresholdPct, notes, actorName)
        }
    }

    fun deleteBudget(budget: FinancialBudgetEntity, actorName: String) {
        viewModelScope.launch {
            repository.deleteBudget(budget, actorName)
        }
    }

    fun createInvoice(
        farmId: String,
        enterpriseId: String?,
        type: InvoiceType,
        counterparty: String,
        phone: String,
        description: String,
        totalMinor: Long,
        dueInDays: Int,
        notes: String,
        actorName: String
    ) {
        viewModelScope.launch {
            repository.createInvoice(farmId, enterpriseId, type, counterparty, phone, description, totalMinor, dueInDays, notes, actorName)
        }
    }

    fun recordInvoicePayment(
        invoice: FinancialInvoiceEntity,
        paymentMinor: Long,
        paymentMethod: String,
        actorName: String
    ) {
        viewModelScope.launch {
            repository.recordInvoicePayment(invoice, paymentMinor, paymentMethod, actorName)
        }
    }
}
