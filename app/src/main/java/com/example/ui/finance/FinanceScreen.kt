package com.example.ui.finance

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.*
import com.example.ui.analytics.*
import com.example.ui.assistant.ForecastUiState
import com.example.ui.components.*
import com.example.ui.theme.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun FinanceScreen(
    currentFarm: FarmEntity?,
    enterprises: List<EnterpriseEntity>,
    selectedEnterprise: EnterpriseEntity?,
    batches: List<PoultryBatchEntity>,
    feedItems: List<FeedInventoryEntity>,
    mortalityRecords: List<MortalityRecordEntity>,
    eggCollections: List<EggCollectionEntity>,
    transactions: List<FinancialTransactionEntity>,
    allFarmTransactions: List<FinancialTransactionEntity>,
    budgets: List<FinancialBudgetEntity>,
    invoices: List<FinancialInvoiceEntity>,
    accounts: List<CustomerAccountEntity>,
    forecastState: ForecastUiState,
    initialSubTab: Int = 0,
    onRequestAiForecast: () -> Unit,
    onRecordEggCollection: (batch: PoultryBatchEntity?, good: Int, broken: Int, spoiled: Int, notes: String) -> Unit,
    onRecordSale: (isBirdSale: Boolean, batch: PoultryBatchEntity?, qty: Int, unitPriceMinor: Long, customer: String, paymentMethod: String, enterpriseId: String?) -> Unit,
    onRecordTransaction: (type: TransactionType, category: String, description: String, amountMinor: Long, enterpriseId: String?, paymentMethod: String, counterparty: String) -> Unit,
    onCreateBudget: (enterpriseId: String?, category: String, periodLabel: String, allocatedMinor: Long, thresholdPct: Int, notes: String) -> Unit,
    onDeleteBudget: (FinancialBudgetEntity) -> Unit,
    onCreateInvoice: (enterpriseId: String?, type: InvoiceType, counterparty: String, phone: String, description: String, totalMinor: Long, dueDays: Int, notes: String) -> Unit,
    onRecordInvoicePayment: (invoice: FinancialInvoiceEntity, paymentMinor: Long, method: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val currency = currentFarm?.currency ?: "UGX"
    var selectedTab by remember(initialSubTab) { mutableIntStateOf(initialSubTab) }
    var showEggDialog by remember { mutableStateOf(false) }
    var showSaleDialog by remember { mutableStateOf(false) }
    var showTransactionDialog by remember { mutableStateOf(false) }
    var showAddBudgetDialog by remember { mutableStateOf(false) }
    var showAddInvoiceDialog by remember { mutableStateOf(false) }
    var invoiceToPay by remember { mutableStateOf<FinancialInvoiceEntity?>(null) }
    var csvPreview by remember { mutableStateOf<String?>(null) }

    val analytics = remember(batches, feedItems, eggCollections, transactions, mortalityRecords, currency) {
        AnalyticsCalculator.compute(batches, feedItems, eggCollections, transactions, mortalityRecords, currency)
    }

    val advancedSummary = remember(enterprises, allFarmTransactions, budgets, invoices) {
        EnterpriseProfitabilityCalculator.compute(enterprises, allFarmTransactions, budgets, invoices)
    }
    val enterpriseNames = remember(enterprises) { enterprises.associate { it.id to it.name } }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        Text(
            text = "Analytics, Sales & Finance",
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = selectedEnterprise?.let { "Scoped to ${it.name} (${it.category.displayName})" }
                ?: "Enterprise P&L, budgets, receivables, and 30-day revenue forecasts",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(12.dp))

        ScrollableTabRow(
            selectedTabIndex = selectedTab,
            edgePadding = 4.dp,
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
            contentColor = ShambaGreen800,
            modifier = Modifier.clip(RoundedCornerShape(12.dp))
        ) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text("Forecast", fontWeight = FontWeight.Bold, fontSize = 12.sp) },
                modifier = Modifier.testTag("finance_tab_analytics")
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text("Enterprise P&L", fontWeight = FontWeight.Bold, fontSize = 12.sp) },
                modifier = Modifier.testTag("finance_tab_profitability")
            )
            Tab(
                selected = selectedTab == 2,
                onClick = { selectedTab = 2 },
                text = { Text("Budgets & Bills", fontWeight = FontWeight.Bold, fontSize = 12.sp) },
                modifier = Modifier.testTag("finance_tab_budgets")
            )
            Tab(
                selected = selectedTab == 3,
                onClick = { selectedTab = 3 },
                text = { Text("Ledger", fontWeight = FontWeight.Bold, fontSize = 12.sp) },
                modifier = Modifier.testTag("finance_tab_ledger")
            )
            Tab(
                selected = selectedTab == 4,
                onClick = { selectedTab = 4 },
                text = { Text("Eggs (${eggCollections.size})", fontWeight = FontWeight.Bold, fontSize = 12.sp) },
                modifier = Modifier.testTag("finance_tab_eggs")
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        when (selectedTab) {
            0 -> AnalyticsForecastTab(
                analytics = analytics,
                currency = currency,
                forecastState = forecastState,
                onRequestAiForecast = onRequestAiForecast,
                onOpenRecordSale = { showSaleDialog = true }
            )

            1 -> EnterpriseProfitabilityTab(
                summary = advancedSummary,
                currency = currency,
                onExportCsv = {
                    csvPreview = EnterpriseProfitabilityCalculator.buildFinancialCsvReport(
                        farmName = currentFarm?.name ?: "ShambaHub Farm",
                        currency = currency,
                        summary = advancedSummary,
                        transactions = allFarmTransactions,
                        invoices = invoices,
                        enterpriseNames = enterpriseNames
                    )
                },
                onOpenRecordTransaction = { showTransactionDialog = true }
            )

            2 -> BudgetsAndInvoicesTab(
                summary = advancedSummary,
                invoices = invoices,
                accounts = accounts,
                currency = currency,
                onOpenAddBudget = { showAddBudgetDialog = true },
                onDeleteBudget = onDeleteBudget,
                onOpenAddInvoice = { showAddInvoiceDialog = true },
                onOpenPayInvoice = { invoiceToPay = it }
            )

            3 -> SalesAndLedgerTab(
                analytics = analytics,
                transactions = transactions,
                enterpriseNames = enterpriseNames,
                currency = currency,
                onOpenRecordSale = { showSaleDialog = true },
                onOpenRecordTransaction = { showTransactionDialog = true }
            )

            4 -> EggLogsTab(
                analytics = analytics,
                eggCollections = eggCollections,
                onOpenEggDialog = { showEggDialog = true }
            )
        }
    }

    if (showEggDialog) {
        RecordEggCollectionDialog(
            batches = batches,
            onDismiss = { showEggDialog = false },
            onConfirm = { batch, good, broken, spoiled, notes ->
                onRecordEggCollection(batch, good, broken, spoiled, notes)
                showEggDialog = false
            }
        )
    }

    if (showSaleDialog) {
        RecordSaleDialog(
            batches = batches.filter { it.currentQuantity > 0 },
            enterprises = enterprises,
            selectedEnterpriseId = selectedEnterprise?.id,
            currency = currency,
            onDismiss = { showSaleDialog = false },
            onConfirm = { isBirdSale, batch, qty, unitPriceMinor, customer, method, entId ->
                onRecordSale(isBirdSale, batch, qty, unitPriceMinor, customer, method, entId)
                showSaleDialog = false
            }
        )
    }

    if (showTransactionDialog) {
        RecordTransactionDialog(
            currency = currency,
            enterprises = enterprises,
            selectedEnterpriseId = selectedEnterprise?.id,
            onDismiss = { showTransactionDialog = false },
            onConfirm = { type, category, desc, amountMinor, entId, method, counterparty ->
                onRecordTransaction(type, category, desc, amountMinor, entId, method, counterparty)
                showTransactionDialog = false
            }
        )
    }

    if (showAddBudgetDialog) {
        AddBudgetDialog(
            currency = currency,
            enterprises = enterprises,
            onDismiss = { showAddBudgetDialog = false },
            onConfirm = { entId, category, period, allocatedMinor, threshold, notes ->
                onCreateBudget(entId, category, period, allocatedMinor, threshold, notes)
                showAddBudgetDialog = false
            }
        )
    }

    if (showAddInvoiceDialog) {
        AddInvoiceDialog(
            currency = currency,
            enterprises = enterprises,
            onDismiss = { showAddInvoiceDialog = false },
            onConfirm = { entId, type, counterparty, phone, desc, totalMinor, dueDays, notes ->
                onCreateInvoice(entId, type, counterparty, phone, desc, totalMinor, dueDays, notes)
                showAddInvoiceDialog = false
            }
        )
    }

    invoiceToPay?.let { inv ->
        RecordInvoicePaymentDialog(
            invoice = inv,
            currency = currency,
            onDismiss = { invoiceToPay = null },
            onConfirm = { paymentMinor, method ->
                onRecordInvoicePayment(inv, paymentMinor, method)
                invoiceToPay = null
            }
        )
    }

    csvPreview?.let { csv ->
        CsvPreviewDialog(
            csvContent = csv,
            onShare = {
                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/csv"
                    putExtra(Intent.EXTRA_SUBJECT, "${currentFarm?.name ?: "ShambaHub"} Financial Statement")
                    putExtra(Intent.EXTRA_TEXT, csv)
                }
                runCatching {
                    context.startActivity(Intent.createChooser(sendIntent, "Export Financial Statement"))
                }
                csvPreview = null
            },
            onDismiss = { csvPreview = null }
        )
    }
}

@Composable
private fun AnalyticsForecastTab(
    analytics: FarmAnalyticsSummary,
    currency: String,
    forecastState: ForecastUiState,
    onRequestAiForecast: () -> Unit,
    onOpenRecordSale: () -> Unit
) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        ShambaStatCard(
            title = "30-Day Revenue Est.",
            value = formatCurrency(analytics.projected30DayRevenue, currency),
            icon = Icons.Default.AutoGraph,
            accentColor = ShambaGreen700,
            subtitle = "Avg ${formatCurrency(analytics.avgDailyRevenue, currency)}/day",
            modifier = Modifier.weight(1f)
        )
        ShambaStatCard(
            title = "Feed Runway",
            value = "${analytics.feedDaysRemaining} Days",
            icon = Icons.Default.Inventory,
            accentColor = if (analytics.feedDaysRemaining <= 10) StatusWarning else StatusSuccess,
            subtitle = "${"%.0f".format(analytics.totalFeedRemainingKg)} kg left",
            modifier = Modifier.weight(1f)
        )
    }

    Spacer(modifier = Modifier.height(12.dp))

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        ShambaStatCard(
            title = "30-Day Egg Forecast",
            value = "${formatNumber(analytics.projected30DayEggs)} eggs",
            icon = Icons.Default.Egg,
            accentColor = HarvestGold,
            subtitle = "${analytics.projected30DayEggs / 30} trays projected",
            modifier = Modifier.weight(1f)
        )
        ShambaStatCard(
            title = "Net Profit Margin",
            value = "${"%.1f".format(analytics.profitMarginPct)}%",
            icon = Icons.Default.TrendingUp,
            accentColor = if (analytics.netProfit >= 0) StatusSuccess else StatusError,
            subtitle = formatCurrency(analytics.netProfit, currency),
            modifier = Modifier.weight(1f)
        )
    }

    Spacer(modifier = Modifier.height(16.dp))

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = ShambaGreen50),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = ShambaGreen800)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "ShambaAI Smart Forecast",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = ShambaGreen900
                    )
                }
                Button(
                    onClick = onRequestAiForecast,
                    enabled = forecastState !is ForecastUiState.Loading,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ShambaGreen800),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.testTag("generate_ai_forecast_button")
                ) {
                    Text(if (forecastState is ForecastUiState.Success) "Refresh" else "Forecast", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            when (forecastState) {
                is ForecastUiState.Idle -> Text(
                    text = "Tap Forecast to analyze your multi-enterprise income, feed stock, egg output, and sales trends with Gemini AI.",
                    style = MaterialTheme.typography.bodySmall,
                    color = ShambaGreen900.copy(alpha = 0.85f)
                )
                is ForecastUiState.Loading -> Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = ShambaGreen800)
                    Spacer(modifier = Modifier.width(10.dp))
                    Text("Generating 30-day farm forecast...", style = MaterialTheme.typography.bodySmall, color = ShambaGreen900)
                }
                is ForecastUiState.Error -> Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = StatusError.copy(alpha = 0.12f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(forecastState.message, style = MaterialTheme.typography.bodySmall, color = StatusError, modifier = Modifier.padding(10.dp))
                }
                is ForecastUiState.Success -> {
                    val r = forecastState.report
                    Text(r.headline, fontWeight = FontWeight.Bold, color = ShambaGreen900)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("30-Day Revenue: ${r.projected30DayRevenue}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                    Text("30-Day Output: ${r.projected30DayEggs}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                    Text("Feed Stockout Risk: ${r.feedRiskLevel}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, color = if (r.feedRiskLevel == "HIGH") StatusError else ShambaGreen800)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(r.salesTrendSummary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(modifier = Modifier.height(8.dp))
                    r.recommendations.forEach { rec -> Text("• $rec", style = MaterialTheme.typography.bodySmall, color = ShambaGreen900) }
                }
            }
        }
    }

    Spacer(modifier = Modifier.height(16.dp))

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Income vs Expenses Trend", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                TextButton(onClick = onOpenRecordSale) { Text("+ Record Sale", fontWeight = FontWeight.Bold, fontSize = 12.sp) }
            }
            Spacer(modifier = Modifier.height(8.dp))
            if (analytics.financialSeries.isEmpty()) {
                Text("Record sales or expenses to view trends.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                IncomeExpenseBarChart(points = analytics.financialSeries)
            }
        }
    }

    Spacer(modifier = Modifier.height(16.dp))

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text("Sales Revenue Breakdown", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
            Spacer(modifier = Modifier.height(10.dp))
            if (analytics.salesBreakdown.isEmpty()) {
                Text("No sales recorded yet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                SalesBreakdownBars(breakdown = analytics.salesBreakdown, currency = currency)
            }
        }
    }

    Spacer(modifier = Modifier.height(16.dp))

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text("Egg Production Trend", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
            Spacer(modifier = Modifier.height(8.dp))
            if (analytics.eggSeries.isEmpty()) {
                Text("Log daily egg collections to visualize lay trends.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                EggTrendLineChart(points = analytics.eggSeries)
            }
        }
    }
}

@Composable
private fun SalesAndLedgerTab(
    analytics: FarmAnalyticsSummary,
    transactions: List<FinancialTransactionEntity>,
    enterpriseNames: Map<String, String>,
    currency: String,
    onOpenRecordSale: () -> Unit,
    onOpenRecordTransaction: () -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var filterType by remember { mutableStateOf<TransactionType?>(null) }

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Button(
            onClick = onOpenRecordSale,
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = ShambaGreen800),
            modifier = Modifier.weight(1f).height(48.dp).testTag("record_sale_button")
        ) {
            Icon(Icons.Default.PointOfSale, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Record Sale", fontWeight = FontWeight.Bold, fontSize = 13.sp)
        }
        OutlinedButton(
            onClick = onOpenRecordTransaction,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.weight(1f).height(48.dp).testTag("record_transaction_button")
        ) {
            Icon(Icons.Default.ReceiptLong, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Log Entry", fontWeight = FontWeight.Bold, fontSize = 13.sp)
        }
    }

    Spacer(modifier = Modifier.height(14.dp))

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        ShambaStatCard(
            title = "Total Income",
            value = formatCurrency(analytics.totalIncome, currency),
            icon = Icons.Default.TrendingUp,
            accentColor = StatusSuccess,
            subtitle = "${analytics.totalSalesCount} income entries",
            modifier = Modifier.weight(1f)
        )
        ShambaStatCard(
            title = "Total Expenses",
            value = formatCurrency(analytics.totalExpenses, currency),
            icon = Icons.Default.TrendingDown,
            accentColor = StatusError,
            subtitle = "Feed & operations",
            modifier = Modifier.weight(1f)
        )
    }

    Spacer(modifier = Modifier.height(14.dp))

    OutlinedTextField(
        value = searchQuery,
        onValueChange = { searchQuery = it },
        label = { Text("Search ledger (category, item, counterparty)") },
        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag("ledger_search_input")
    )

    Spacer(modifier = Modifier.height(8.dp))

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(selected = filterType == null, onClick = { filterType = null }, label = { Text("All") })
        FilterChip(selected = filterType == TransactionType.INCOME, onClick = { filterType = TransactionType.INCOME }, label = { Text("Income") })
        FilterChip(selected = filterType == TransactionType.EXPENSE, onClick = { filterType = TransactionType.EXPENSE }, label = { Text("Expenses") })
    }

    Spacer(modifier = Modifier.height(10.dp))

    val filtered = remember(transactions, searchQuery, filterType) {
        transactions.filter { tx ->
            val matchesType = filterType == null || tx.type == filterType
            val q = searchQuery.trim()
            val matchesQuery = q.isEmpty() ||
                tx.category.contains(q, ignoreCase = true) ||
                tx.description.contains(q, ignoreCase = true) ||
                tx.counterpartyName.contains(q, ignoreCase = true)
            matchesType && matchesQuery
        }
    }

    if (filtered.isEmpty()) {
        EmptyStateView(
            title = "No Matching Transactions",
            description = "Record sales, purchases, or invoice settlements to populate your farm ledger.",
            icon = Icons.Default.MonetizationOn,
            actionButtonText = "Record First Sale",
            onActionClick = onOpenRecordSale
        )
    } else {
        filtered.forEach { tx ->
            val dateStr = SimpleDateFormat("dd MMM", Locale.getDefault()).format(Date(tx.date))
            val isIncome = tx.type == TransactionType.INCOME
            val entLabel = tx.enterpriseId?.let { enterpriseNames[it] } ?: "Farm-Wide"
            Card(
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(tx.category, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                        Text("${tx.description} • $dateStr", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            "$entLabel • ${tx.paymentMethod}",
                            style = MaterialTheme.typography.labelSmall,
                            color = ShambaGreen800
                        )
                    }
                    Text(
                        text = "${if (isIncome) "+" else "-"}${MoneyMath.formatMinor(MoneyMath.effectiveMinor(tx), currency)}",
                        fontWeight = FontWeight.ExtraBold,
                        color = if (isIncome) StatusSuccess else StatusError
                    )
                }
            }
        }
    }
}

@Composable
private fun EggLogsTab(
    analytics: FarmAnalyticsSummary,
    eggCollections: List<EggCollectionEntity>,
    onOpenEggDialog: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier.size(36.dp).clip(CircleShape).background(HarvestGoldLight),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Egg, contentDescription = null, tint = HarvestGold, modifier = Modifier.size(20.dp))
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Text("Egg Production Summary", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                }
                TextButton(onClick = onOpenEggDialog, modifier = Modifier.testTag("log_eggs_button")) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Log Eggs", fontWeight = FontWeight.Bold)
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Column {
                    Text("Good Eggs", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(formatNumber(analytics.totalGoodEggs), fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, color = ShambaGreen800)
                }
                Column {
                    Text("Trays (30s)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("${analytics.totalTrays} trays", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("Lay Rate", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("${"%.1f".format(analytics.avgLayRatePct)}%", fontWeight = FontWeight.Bold, fontSize = 18.sp, color = HarvestGold)
                }
            }
        }
    }

    Spacer(modifier = Modifier.height(14.dp))

    if (eggCollections.isEmpty()) {
        EmptyStateView(
            title = "No Egg Collections Logged",
            description = "Record good, broken, and spoiled eggs per batch to track daily lay performance.",
            icon = Icons.Default.Egg,
            actionButtonText = "Log First Collection",
            onActionClick = onOpenEggDialog
        )
    } else {
        eggCollections.forEach { rec ->
            val dateStr = SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date(rec.date))
            Card(
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(rec.batchName, fontWeight = FontWeight.Bold)
                        Text("Good: ${rec.goodEggs} • Broken: ${rec.brokenEggs} • Spoiled: ${rec.spoiledEggs}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("${rec.totalEggs} total", fontWeight = FontWeight.Bold, color = ShambaGreen800)
                        Text(dateStr, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}
