package com.example.ui.finance

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.*
import com.example.ui.components.EmptyStateView
import com.example.ui.components.ShambaStatCard
import com.example.ui.theme.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun BudgetsAndInvoicesTab(
    summary: FinanceAdvancedSummary,
    invoices: List<FinancialInvoiceEntity>,
    accounts: List<CustomerAccountEntity>,
    currency: String,
    onOpenAddBudget: () -> Unit,
    onDeleteBudget: (FinancialBudgetEntity) -> Unit,
    onOpenAddInvoice: () -> Unit,
    onOpenPayInvoice: (FinancialInvoiceEntity) -> Unit
) {
    val dateFmt = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        ShambaStatCard(
            title = "Receivables",
            value = MoneyMath.formatMinor(summary.totalReceivableOutstandingMinor, currency),
            icon = Icons.Default.CallReceived,
            accentColor = StatusSuccess,
            subtitle = "${invoices.count { it.invoiceType == InvoiceType.RECEIVABLE && it.balanceMinor > 0L }} open",
            modifier = Modifier.weight(1f)
        )
        ShambaStatCard(
            title = "Payables",
            value = MoneyMath.formatMinor(summary.totalPayableOutstandingMinor, currency),
            icon = Icons.Default.CallMade,
            accentColor = Terracotta,
            subtitle = "${summary.overdueInvoiceCount} overdue",
            modifier = Modifier.weight(1f)
        )
    }

    Spacer(modifier = Modifier.height(14.dp))

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Button(
            onClick = onOpenAddBudget,
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = ShambaGreen800),
            modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .testTag("add_budget_button")
        ) {
            Icon(Icons.Default.Savings, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("New Budget", fontWeight = FontWeight.Bold, fontSize = 12.sp)
        }
        OutlinedButton(
            onClick = onOpenAddInvoice,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .testTag("add_invoice_button")
        ) {
            Icon(Icons.Default.Receipt, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("New Invoice", fontWeight = FontWeight.Bold, fontSize = 12.sp)
        }
    }

    Spacer(modifier = Modifier.height(18.dp))

    Text(
        text = "Enterprise Expense Budgets (${summary.budgetItems.size})",
        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
        color = MaterialTheme.colorScheme.onSurface
    )
    Spacer(modifier = Modifier.height(8.dp))

    if (summary.budgetItems.isEmpty()) {
        EmptyStateView(
            title = "No Expense Budgets Configured",
            description = "Set category limits per enterprise to track feed, input, and veterinary spending.",
            icon = Icons.Default.AccountBalance,
            actionButtonText = "Create First Budget",
            onActionClick = onOpenAddBudget
        )
    } else {
        summary.budgetItems.forEach { item ->
            val progress = (item.utilizationPct.toFloat() / 100f).coerceIn(0f, 1f)
            val barColor = when {
                item.isExceeded -> StatusError
                item.isAlertTriggered -> StatusWarning
                else -> ShambaGreen700
            }
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.budget.category, fontWeight = FontWeight.Bold)
                            Text(
                                "${item.enterpriseName} • ${item.budget.periodLabel}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = barColor.copy(alpha = 0.14f)
                            ) {
                                Text(
                                    text = if (item.isExceeded) "OVER BUDGET" else "${"%.0f".format(item.utilizationPct)}% used",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = barColor,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                            IconButton(onClick = { onDeleteBudget(item.budget) }, modifier = Modifier.size(32.dp)) {
                                Icon(Icons.Default.DeleteOutline, contentDescription = "Delete Budget", modifier = Modifier.size(18.dp))
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp)),
                        color = barColor,
                        trackColor = barColor.copy(alpha = 0.16f)
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Spent: ${MoneyMath.formatMinor(item.spentMinor, currency)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Limit: ${MoneyMath.formatMinor(item.budget.allocatedMinor, currency)}",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }

    Spacer(modifier = Modifier.height(18.dp))

    Text(
        text = "Receivables & Payables (${invoices.size})",
        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
        color = MaterialTheme.colorScheme.onSurface
    )
    Spacer(modifier = Modifier.height(8.dp))

    if (invoices.isEmpty()) {
        EmptyStateView(
            title = "No Credit Invoices",
            description = "Track credit egg/crop sales owed to your farm and unpaid supplier feed bills.",
            icon = Icons.Default.ReceiptLong,
            actionButtonText = "Add Invoice",
            onActionClick = onOpenAddInvoice
        )
    } else {
        invoices.forEach { invoice ->
            val effectiveStatus = invoice.effectiveStatus()
            val statusColor = when (effectiveStatus) {
                InvoiceStatus.PAID -> StatusSuccess
                InvoiceStatus.OVERDUE -> StatusError
                InvoiceStatus.PARTIAL -> HarvestGold
                InvoiceStatus.UNPAID -> Color(0xFF2563EB)
            }
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${invoice.invoiceNumber} • ${invoice.counterpartyName}", fontWeight = FontWeight.Bold)
                            Text(
                                "${invoice.invoiceType.displayName} • Due ${dateFmt.format(Date(invoice.dueDate))}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = statusColor.copy(alpha = 0.14f)
                        ) {
                            Text(
                                text = effectiveStatus.name,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = statusColor,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    Text(invoice.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Total: ${MoneyMath.formatMinor(invoice.totalMinor, currency)}", style = MaterialTheme.typography.bodySmall)
                            Text(
                                text = "Balance: ${MoneyMath.formatMinor(invoice.balanceMinor, currency)}",
                                fontWeight = FontWeight.Bold,
                                color = if (invoice.balanceMinor > 0L) statusColor else StatusSuccess
                            )
                        }
                        if (invoice.balanceMinor > 0L) {
                            Button(
                                onClick = { onOpenPayInvoice(invoice) },
                                colors = ButtonDefaults.buttonColors(containerColor = ShambaGreen800),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.testTag("pay_invoice_button_${invoice.id}")
                            ) {
                                Text("Record Payment", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }

    if (accounts.isNotEmpty()) {
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = "Key Customers & Suppliers (${accounts.size})",
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(6.dp))
        accounts.forEach { acc ->
            Card(
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 3.dp)
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(acc.name, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        Text("${acc.accountType.displayName} • ${acc.location} • ${acc.phone}", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}
