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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.MoneyMath
import com.example.ui.components.EmptyStateView
import com.example.ui.components.ShambaStatCard
import com.example.ui.theme.*

@Composable
fun EnterpriseProfitabilityTab(
    summary: FinanceAdvancedSummary,
    currency: String,
    onExportCsv: () -> Unit,
    onOpenRecordTransaction: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        ShambaStatCard(
            title = "Farm Net Profit",
            value = MoneyMath.formatMinor(summary.netProfitMinor, currency),
            icon = Icons.Default.AccountBalanceWallet,
            accentColor = if (summary.netProfitMinor >= 0L) StatusSuccess else StatusError,
            subtitle = "${"%.1f".format(summary.profitMarginPct)}% overall margin",
            modifier = Modifier.weight(1f)
        )
        ShambaStatCard(
            title = "Receivables Due",
            value = MoneyMath.formatMinor(summary.totalReceivableOutstandingMinor, currency),
            icon = Icons.Default.RequestQuote,
            accentColor = HarvestGold,
            subtitle = "Payables: ${MoneyMath.formatMinor(summary.totalPayableOutstandingMinor, currency)}",
            modifier = Modifier.weight(1f)
        )
    }

    Spacer(modifier = Modifier.height(12.dp))

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "Profitability by Enterprise",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface
        )
        OutlinedButton(
            onClick = onExportCsv,
            shape = RoundedCornerShape(10.dp),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
            modifier = Modifier.testTag("export_finance_csv_button")
        ) {
            Icon(Icons.Default.FileDownload, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Export CSV", fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
    }

    Spacer(modifier = Modifier.height(8.dp))

    summary.topProfitEnterprise?.let { best ->
        Card(
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = ShambaGreen50),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.EmojiEvents, contentDescription = null, tint = ShambaGreen800)
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Top Profit Contributor: ${best.enterpriseName}",
                        fontWeight = FontWeight.Bold,
                        color = ShambaGreen900,
                        fontSize = 13.sp
                    )
                    Text(
                        text = "Net ${MoneyMath.formatMinor(best.netProfitMinor, currency)} (${"%.1f".format(best.marginPct)}% margin) • Top item: ${best.topCategory}",
                        style = MaterialTheme.typography.bodySmall,
                        color = ShambaGreen900.copy(alpha = 0.85f)
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
    }

    if (summary.enterpriseBreakdown.isEmpty()) {
        EmptyStateView(
            title = "No Enterprise Financials Yet",
            description = "Record income and expenses per enterprise to rank profitability across units.",
            icon = Icons.Default.BarChart,
            actionButtonText = "Record Entry",
            onActionClick = onOpenRecordTransaction
        )
    } else {
        summary.enterpriseBreakdown.forEach { item ->
            val isProfitable = item.netProfitMinor >= 0L
            val maxFlow = (item.incomeMinor + item.expenseMinor).coerceAtLeast(1L)
            val incomeFraction = (item.incomeMinor.toFloat() / maxFlow.toFloat()).coerceIn(0f, 1f)

            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 5.dp)
                    .testTag("profit_card_${item.enterpriseId ?: "shared"}")
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.enterpriseName, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                            Text(
                                "${item.categoryLabel} • ${item.transactionCount} entries • ${"%.0f".format(item.revenueSharePct)}% rev share",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (isProfitable) ShambaGreen100 else StatusError.copy(alpha = 0.14f)
                        ) {
                            Text(
                                text = MoneyMath.formatMinor(item.netProfitMinor, currency),
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                                color = if (isProfitable) ShambaGreen900 else StatusError,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    LinearProgressIndicator(
                        progress = { incomeFraction },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp)),
                        color = ShambaGreen700,
                        trackColor = StatusError.copy(alpha = 0.25f)
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Income: ${MoneyMath.formatMinor(item.incomeMinor, currency)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = StatusSuccess,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Cost: ${MoneyMath.formatMinor(item.expenseMinor, currency)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = StatusError,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}
