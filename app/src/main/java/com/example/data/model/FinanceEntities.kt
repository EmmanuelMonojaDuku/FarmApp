package com.example.data.model

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.UUID

enum class InvoiceType(val displayName: String) {
    RECEIVABLE("Customer Receivable"),
    PAYABLE("Supplier Payable")
}

enum class InvoiceStatus {
    UNPAID,
    PARTIAL,
    PAID,
    OVERDUE
}

enum class AccountType(val displayName: String) {
    CUSTOMER("Customer"),
    SUPPLIER("Supplier")
}

@Entity(
    tableName = "financial_budgets",
    foreignKeys = [
        ForeignKey(
            entity = FarmEntity::class,
            parentColumns = ["id"],
            childColumns = ["farmId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["farmId"]), Index(value = ["enterpriseId"])]
)
data class FinancialBudgetEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val farmId: String,
    val enterpriseId: String? = null,
    val category: String,
    val periodLabel: String,
    val allocatedMinor: Long,
    val alertThresholdPct: Int = 85,
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "financial_invoices",
    foreignKeys = [
        ForeignKey(
            entity = FarmEntity::class,
            parentColumns = ["id"],
            childColumns = ["farmId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["farmId"]), Index(value = ["enterpriseId"]), Index(value = ["status"])]
)
data class FinancialInvoiceEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val farmId: String,
    val enterpriseId: String? = null,
    val invoiceType: InvoiceType,
    val invoiceNumber: String,
    val counterpartyName: String,
    val counterpartyPhone: String = "",
    val description: String,
    val totalMinor: Long,
    val paidMinor: Long = 0L,
    val dueDate: Long,
    val status: InvoiceStatus = InvoiceStatus.UNPAID,
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
) {
    val balanceMinor: Long
        get() = (totalMinor - paidMinor).coerceAtLeast(0L)

    fun effectiveStatus(nowMillis: Long = System.currentTimeMillis()): InvoiceStatus {
        return when {
            paidMinor >= totalMinor && totalMinor > 0L -> InvoiceStatus.PAID
            dueDate < nowMillis && balanceMinor > 0L -> InvoiceStatus.OVERDUE
            paidMinor > 0L -> InvoiceStatus.PARTIAL
            else -> status
        }
    }
}

@Entity(
    tableName = "customer_accounts",
    foreignKeys = [
        ForeignKey(
            entity = FarmEntity::class,
            parentColumns = ["id"],
            childColumns = ["farmId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["farmId"]), Index(value = ["accountType"])]
)
data class CustomerAccountEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val farmId: String,
    val name: String,
    val phone: String = "",
    val accountType: AccountType = AccountType.CUSTOMER,
    val location: String = "",
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis()
)
