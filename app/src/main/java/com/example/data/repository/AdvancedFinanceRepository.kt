package com.example.data.repository

import com.example.data.database.AuditLogDao
import com.example.data.database.FinanceAdvancedDao
import com.example.data.database.FinanceDao
import com.example.data.database.SyncDao
import com.example.data.model.*
import kotlinx.coroutines.flow.Flow

class AdvancedFinanceRepository(
    private val financeDao: FinanceDao,
    private val advancedDao: FinanceAdvancedDao,
    private val auditLogDao: AuditLogDao? = null,
    private val syncDao: SyncDao? = null
) {
    fun getBudgetsForFarm(farmId: String): Flow<List<FinancialBudgetEntity>> =
        advancedDao.getBudgetsForFarm(farmId)

    fun getInvoicesForFarm(farmId: String): Flow<List<FinancialInvoiceEntity>> =
        advancedDao.getInvoicesForFarm(farmId)

    fun getAccountsForFarm(farmId: String): Flow<List<CustomerAccountEntity>> =
        advancedDao.getAccountsForFarm(farmId)

    suspend fun createBudget(
        farmId: String,
        enterpriseId: String?,
        category: String,
        periodLabel: String,
        allocatedMinor: Long,
        alertThresholdPct: Int,
        notes: String,
        actorName: String
    ): FinancialBudgetEntity {
        val budget = FinancialBudgetEntity(
            farmId = farmId,
            enterpriseId = enterpriseId,
            category = category.trim(),
            periodLabel = periodLabel.trim().ifBlank { "Monthly" },
            allocatedMinor = allocatedMinor.coerceAtLeast(0L),
            alertThresholdPct = alertThresholdPct.coerceIn(10, 100),
            notes = notes.trim()
        )
        advancedDao.insertBudget(budget)
        syncDao.enqueueUpsert(SyncEntityType.BUDGET, budget.id, farmId, "${budget.category} (${budget.periodLabel})", budget.updatedAt)
        auditLogDao?.insertLog(
            AuditLogEntity(
                farmId = farmId,
                actorName = actorName,
                action = "BUDGET_CREATED",
                details = "Budget '${budget.category}' (${budget.periodLabel}) set to ${MoneyMath.toMajorString(budget.allocatedMinor, 0)}"
            )
        )
        return budget
    }

    suspend fun deleteBudget(budget: FinancialBudgetEntity, actorName: String) {
        advancedDao.deleteBudget(budget.id)
        syncDao.enqueueDelete(SyncEntityType.BUDGET, budget.id, budget.farmId, "${budget.category} (${budget.periodLabel})")
        auditLogDao?.insertLog(
            AuditLogEntity(
                farmId = budget.farmId,
                actorName = actorName,
                action = "BUDGET_DELETED",
                details = "Removed budget '${budget.category}'"
            )
        )
    }

    suspend fun createInvoice(
        farmId: String,
        enterpriseId: String?,
        invoiceType: InvoiceType,
        counterpartyName: String,
        counterpartyPhone: String,
        description: String,
        totalMinor: Long,
        dueInDays: Int,
        notes: String,
        actorName: String
    ): FinancialInvoiceEntity {
        val prefix = if (invoiceType == InvoiceType.RECEIVABLE) "INV" else "SUP"
        val suffix = (System.currentTimeMillis() % 100000L).toString().padStart(5, '0')
        val invoice = FinancialInvoiceEntity(
            farmId = farmId,
            enterpriseId = enterpriseId,
            invoiceType = invoiceType,
            invoiceNumber = "$prefix-$suffix",
            counterpartyName = counterpartyName.trim(),
            counterpartyPhone = counterpartyPhone.trim(),
            description = description.trim(),
            totalMinor = totalMinor.coerceAtLeast(0L),
            paidMinor = 0L,
            dueDate = System.currentTimeMillis() + dueInDays.coerceAtLeast(0) * 86_400_000L,
            status = InvoiceStatus.UNPAID,
            notes = notes.trim()
        )
        advancedDao.insertInvoice(invoice)
        syncDao.enqueueUpsert(SyncEntityType.INVOICE, invoice.id, farmId, "${invoice.invoiceNumber} (${invoice.counterpartyName})", invoice.updatedAt)
        auditLogDao?.insertLog(
            AuditLogEntity(
                farmId = farmId,
                actorName = actorName,
                action = "INVOICE_CREATED",
                details = "Created ${invoiceType.name} ${invoice.invoiceNumber} for ${invoice.counterpartyName}"
            )
        )
        return invoice
    }

    suspend fun recordInvoicePayment(
        invoice: FinancialInvoiceEntity,
        paymentMinor: Long,
        paymentMethod: String,
        actorName: String
    ): FinancialInvoiceEntity {
        val remaining = invoice.balanceMinor
        val applied = paymentMinor.coerceIn(0L, remaining)
        if (applied <= 0L) return invoice

        val newPaid = invoice.paidMinor + applied
        val newStatus = if (newPaid >= invoice.totalMinor) InvoiceStatus.PAID else InvoiceStatus.PARTIAL
        val updated = invoice.copy(
            paidMinor = newPaid,
            status = newStatus,
            updatedAt = System.currentTimeMillis()
        )
        advancedDao.updateInvoice(updated)
        syncDao.enqueueUpsert(SyncEntityType.INVOICE, updated.id, updated.farmId, "${updated.invoiceNumber} (${updated.status.name})", updated.updatedAt)

        val txType = if (invoice.invoiceType == InvoiceType.RECEIVABLE) TransactionType.INCOME else TransactionType.EXPENSE
        val txCategory = if (invoice.invoiceType == InvoiceType.RECEIVABLE) "Receivable Settlement" else "Payable Settlement"
        val settlementTx = FinancialTransactionEntity(
            farmId = invoice.farmId,
            enterpriseId = invoice.enterpriseId,
            type = txType,
            category = txCategory,
            description = "${invoice.invoiceNumber}: ${invoice.counterpartyName} (${invoice.description})",
            amount = MoneyMath.toMajorDouble(applied),
            amountMinor = applied,
            paymentMethod = paymentMethod,
            counterpartyName = invoice.counterpartyName,
            referenceCode = invoice.invoiceNumber
        )
        financeDao.insertTransaction(settlementTx)
        syncDao.enqueueUpsert(SyncEntityType.TRANSACTION, settlementTx.id, invoice.farmId, "${settlementTx.category}: ${invoice.invoiceNumber}", settlementTx.date)

        auditLogDao?.insertLog(
            AuditLogEntity(
                farmId = invoice.farmId,
                actorName = actorName,
                action = "INVOICE_PAYMENT_RECORDED",
                details = "Applied payment on ${invoice.invoiceNumber} (${newStatus.name})"
            )
        )
        return updated
    }

    suspend fun createCustomerAccount(
        farmId: String,
        name: String,
        phone: String,
        accountType: AccountType,
        location: String,
        notes: String,
        actorName: String
    ): CustomerAccountEntity {
        val account = CustomerAccountEntity(
            farmId = farmId,
            name = name.trim(),
            phone = phone.trim(),
            accountType = accountType,
            location = location.trim(),
            notes = notes.trim()
        )
        advancedDao.insertAccount(account)
        auditLogDao?.insertLog(
            AuditLogEntity(
                farmId = farmId,
                actorName = actorName,
                action = "ACCOUNT_ADDED",
                details = "Added ${accountType.displayName} '${account.name}'"
            )
        )
        return account
    }
}
