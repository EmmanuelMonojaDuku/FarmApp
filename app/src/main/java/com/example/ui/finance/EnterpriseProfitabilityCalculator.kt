package com.example.ui.finance

import com.example.data.model.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class EnterpriseProfitabilityItem(
    val enterpriseId: String?,
    val enterpriseName: String,
    val categoryLabel: String,
    val incomeMinor: Long,
    val expenseMinor: Long,
    val netProfitMinor: Long,
    val marginPct: Double,
    val revenueSharePct: Double,
    val transactionCount: Int,
    val topCategory: String
)

data class BudgetUtilizationItem(
    val budget: FinancialBudgetEntity,
    val enterpriseName: String,
    val spentMinor: Long,
    val remainingMinor: Long,
    val utilizationPct: Double,
    val isAlertTriggered: Boolean,
    val isExceeded: Boolean
)

data class FinanceAdvancedSummary(
    val totalIncomeMinor: Long,
    val totalExpenseMinor: Long,
    val netProfitMinor: Long,
    val profitMarginPct: Double,
    val enterpriseBreakdown: List<EnterpriseProfitabilityItem>,
    val topProfitEnterprise: EnterpriseProfitabilityItem?,
    val topCostEnterprise: EnterpriseProfitabilityItem?,
    val budgetItems: List<BudgetUtilizationItem>,
    val totalReceivableOutstandingMinor: Long,
    val totalPayableOutstandingMinor: Long,
    val overdueInvoiceCount: Int
)

object EnterpriseProfitabilityCalculator {

    fun compute(
        enterprises: List<EnterpriseEntity>,
        transactions: List<FinancialTransactionEntity>,
        budgets: List<FinancialBudgetEntity>,
        invoices: List<FinancialInvoiceEntity>,
        nowMillis: Long = System.currentTimeMillis()
    ): FinanceAdvancedSummary {
        val totalIncomeMinor = transactions
            .filter { it.type == TransactionType.INCOME }
            .sumOf { MoneyMath.effectiveMinor(it) }
        val totalExpenseMinor = transactions
            .filter { it.type == TransactionType.EXPENSE }
            .sumOf { MoneyMath.effectiveMinor(it) }
        val netProfitMinor = totalIncomeMinor - totalExpenseMinor
        val marginPct = if (totalIncomeMinor > 0L) MoneyMath.percentage(netProfitMinor, totalIncomeMinor) else 0.0

        val enterpriseMap = enterprises.associateBy { it.id }

        val perEnterprise = enterprises.map { ent ->
            val entTxs = transactions.filter { it.enterpriseId == ent.id }
            buildProfitabilityItem(
                enterpriseId = ent.id,
                name = ent.name,
                categoryLabel = ent.category.displayName,
                txs = entTxs,
                totalFarmIncomeMinor = totalIncomeMinor
            )
        }.toMutableList()

        val unallocatedTxs = transactions.filter { it.enterpriseId == null || !enterpriseMap.containsKey(it.enterpriseId) }
        if (unallocatedTxs.isNotEmpty()) {
            perEnterprise.add(
                buildProfitabilityItem(
                    enterpriseId = null,
                    name = "Shared Farm Operations",
                    categoryLabel = "Farm-Wide",
                    txs = unallocatedTxs,
                    totalFarmIncomeMinor = totalIncomeMinor
                )
            )
        }

        val sortedBreakdown = perEnterprise.sortedByDescending { it.netProfitMinor }
        val topProfit = sortedBreakdown.firstOrNull { it.netProfitMinor > 0L } ?: sortedBreakdown.firstOrNull()
        val topCost = sortedBreakdown.maxByOrNull { it.expenseMinor }

        val expenseTransactions = transactions.filter { it.type == TransactionType.EXPENSE }
        val budgetItems = budgets.map { budget ->
            val matchingExpenses = expenseTransactions.filter { tx ->
                val enterpriseMatch = budget.enterpriseId == null || tx.enterpriseId == budget.enterpriseId
                val categoryMatch = tx.category.equals(budget.category, ignoreCase = true) ||
                    tx.category.contains(budget.category, ignoreCase = true) ||
                    budget.category.contains(tx.category, ignoreCase = true)
                enterpriseMatch && categoryMatch
            }
            val spentMinor = matchingExpenses.sumOf { MoneyMath.effectiveMinor(it) }
            val remainingMinor = (budget.allocatedMinor - spentMinor).coerceAtLeast(0L)
            val utilizationPct = if (budget.allocatedMinor > 0L) {
                MoneyMath.percentage(spentMinor, budget.allocatedMinor)
            } else 0.0
            BudgetUtilizationItem(
                budget = budget,
                enterpriseName = budget.enterpriseId?.let { enterpriseMap[it]?.name } ?: "All Enterprises",
                spentMinor = spentMinor,
                remainingMinor = remainingMinor,
                utilizationPct = utilizationPct,
                isAlertTriggered = utilizationPct >= budget.alertThresholdPct.toDouble(),
                isExceeded = spentMinor > budget.allocatedMinor
            )
        }.sortedByDescending { it.utilizationPct }

        val receivableOutstanding = invoices
            .filter { it.invoiceType == InvoiceType.RECEIVABLE && it.balanceMinor > 0L }
            .sumOf { it.balanceMinor }
        val payableOutstanding = invoices
            .filter { it.invoiceType == InvoiceType.PAYABLE && it.balanceMinor > 0L }
            .sumOf { it.balanceMinor }
        val overdueCount = invoices.count { it.effectiveStatus(nowMillis) == InvoiceStatus.OVERDUE }

        return FinanceAdvancedSummary(
            totalIncomeMinor = totalIncomeMinor,
            totalExpenseMinor = totalExpenseMinor,
            netProfitMinor = netProfitMinor,
            profitMarginPct = marginPct,
            enterpriseBreakdown = sortedBreakdown,
            topProfitEnterprise = topProfit,
            topCostEnterprise = topCost,
            budgetItems = budgetItems,
            totalReceivableOutstandingMinor = receivableOutstanding,
            totalPayableOutstandingMinor = payableOutstanding,
            overdueInvoiceCount = overdueCount
        )
    }

    private fun buildProfitabilityItem(
        enterpriseId: String?,
        name: String,
        categoryLabel: String,
        txs: List<FinancialTransactionEntity>,
        totalFarmIncomeMinor: Long
    ): EnterpriseProfitabilityItem {
        val incMinor = txs.filter { it.type == TransactionType.INCOME }.sumOf { MoneyMath.effectiveMinor(it) }
        val expMinor = txs.filter { it.type == TransactionType.EXPENSE }.sumOf { MoneyMath.effectiveMinor(it) }
        val netMinor = incMinor - expMinor
        val margin = if (incMinor > 0L) MoneyMath.percentage(netMinor, incMinor) else if (expMinor > 0L) -100.0 else 0.0
        val share = if (totalFarmIncomeMinor > 0L) MoneyMath.percentage(incMinor, totalFarmIncomeMinor) else 0.0
        val topCategory = txs.groupBy { it.category }
            .maxByOrNull { (_, list) -> list.sumOf { MoneyMath.effectiveMinor(it) } }
            ?.key ?: "No activity"

        return EnterpriseProfitabilityItem(
            enterpriseId = enterpriseId,
            enterpriseName = name,
            categoryLabel = categoryLabel,
            incomeMinor = incMinor,
            expenseMinor = expMinor,
            netProfitMinor = netMinor,
            marginPct = margin,
            revenueSharePct = share,
            transactionCount = txs.size,
            topCategory = topCategory
        )
    }

    fun buildFinancialCsvReport(
        farmName: String,
        currency: String,
        summary: FinanceAdvancedSummary,
        transactions: List<FinancialTransactionEntity>,
        invoices: List<FinancialInvoiceEntity>,
        enterpriseNames: Map<String, String>
    ): String {
        val dateFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val sb = StringBuilder()
        sb.appendLine("ShambaHub Financial Statement")
        sb.appendLine("Farm,${csvCell(farmName)},Currency,$currency")
        sb.appendLine("Total Income,${MoneyMath.toMajorString(summary.totalIncomeMinor, 2)}")
        sb.appendLine("Total Expenses,${MoneyMath.toMajorString(summary.totalExpenseMinor, 2)}")
        sb.appendLine("Net Profit,${MoneyMath.toMajorString(summary.netProfitMinor, 2)}")
        sb.appendLine("Profit Margin %,${"%.2f".format(summary.profitMarginPct)}")
        sb.appendLine()
        sb.appendLine("ENTERPRISE PROFITABILITY")
        sb.appendLine("Enterprise,Category,Income,Expenses,Net Profit,Margin %,Transactions")
        summary.enterpriseBreakdown.forEach { item ->
            sb.appendLine(
                listOf(
                    csvCell(item.enterpriseName),
                    csvCell(item.categoryLabel),
                    MoneyMath.toMajorString(item.incomeMinor, 2),
                    MoneyMath.toMajorString(item.expenseMinor, 2),
                    MoneyMath.toMajorString(item.netProfitMinor, 2),
                    "${"%.1f".format(item.marginPct)}%",
                    item.transactionCount.toString()
                ).joinToString(",")
            )
        }
        sb.appendLine()
        sb.appendLine("RECEIVABLES & PAYABLES")
        sb.appendLine("Number,Type,Counterparty,Total,Paid,Balance,Due Date,Status")
        invoices.forEach { inv ->
            sb.appendLine(
                listOf(
                    csvCell(inv.invoiceNumber),
                    csvCell(inv.invoiceType.name),
                    csvCell(inv.counterpartyName),
                    MoneyMath.toMajorString(inv.totalMinor, 2),
                    MoneyMath.toMajorString(inv.paidMinor, 2),
                    MoneyMath.toMajorString(inv.balanceMinor, 2),
                    dateFmt.format(Date(inv.dueDate)),
                    inv.effectiveStatus().name
                ).joinToString(",")
            )
        }
        sb.appendLine()
        sb.appendLine("TRANSACTION LEDGER")
        sb.appendLine("Date,Type,Enterprise,Category,Description,Payment Method,Counterparty,Amount")
        transactions.forEach { tx ->
            val entName = tx.enterpriseId?.let { enterpriseNames[it] } ?: "Farm-Wide"
            sb.appendLine(
                listOf(
                    dateFmt.format(Date(tx.date)),
                    tx.type.name,
                    csvCell(entName),
                    csvCell(tx.category),
                    csvCell(tx.description),
                    csvCell(tx.paymentMethod),
                    csvCell(tx.counterpartyName),
                    MoneyMath.toMajorString(MoneyMath.effectiveMinor(tx), 2)
                ).joinToString(",")
            )
        }
        return sb.toString()
    }

    private fun csvCell(value: String): String {
        val escaped = value.replace("\"", "\"\"")
        return "\"$escaped\""
    }
}
