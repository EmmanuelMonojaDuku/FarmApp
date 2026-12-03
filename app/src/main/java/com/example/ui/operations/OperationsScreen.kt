package com.example.ui.operations

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.*
import com.example.ui.theme.*

@Composable
fun OperationsScreen(
    currentFarm: FarmEntity?,
    feedItems: List<FeedInventoryEntity>,
    vaccinations: List<VaccinationRecordEntity>,
    onAddOrRestockFeed: (feedType: String, addedKg: Double, costPerKg: Double, existing: FeedInventoryEntity?) -> Unit,
    onLogFeedConsumption: (item: FeedInventoryEntity, consumedKg: Double) -> Unit,
    onToggleVaccination: (VaccinationRecordEntity) -> Unit,
    onAddVaccination: (timing: String, name: String, method: String) -> Unit,
    enterprises: List<EnterpriseEntity> = emptyList(),
    selectedEnterprise: EnterpriseEntity? = null,
    healthRecords: List<HealthRecordEntity> = emptyList(),
    farmTasks: List<FarmTaskEntity> = emptyList(),
    supplyItems: List<SupplyItemEntity> = emptyList(),
    customerAccounts: List<CustomerAccountEntity> = emptyList(),
    invoices: List<FinancialInvoiceEntity> = emptyList(),
    transactions: List<FinancialTransactionEntity> = emptyList(),
    onRecordHealthEvent: (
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
        notes: String
    ) -> Unit = { _, _, _, _, _, _, _, _, _, _, _ -> },
    onCycleHealthStatus: (HealthRecordEntity) -> Unit = {},
    onCreateTask: (
        enterpriseId: String?,
        title: String,
        description: String,
        category: TaskCategory,
        priority: TaskPriority,
        assigneeName: String,
        dueInHours: Int,
        isRecurringDaily: Boolean
    ) -> Unit = { _, _, _, _, _, _, _, _ -> },
    onToggleTaskCompleted: (FarmTaskEntity) -> Unit = {},
    onDeleteTask: (FarmTaskEntity) -> Unit = {},
    onAddOrRestockSupply: (
        enterpriseId: String?,
        name: String,
        category: SupplyCategory,
        addedQty: Double,
        unit: String,
        reorderLevel: Double,
        unitCostMinor: Long,
        supplierName: String,
        notes: String,
        existing: SupplyItemEntity?
    ) -> Unit = { _, _, _, _, _, _, _, _, _, _ -> },
    onLogSupplyUsage: (SupplyItemEntity, Double) -> Unit = { _, _ -> },
    onSaveCustomerAccount: (
        existing: CustomerAccountEntity?,
        name: String,
        phone: String,
        accountType: AccountType,
        location: String,
        notes: String
    ) -> Unit = { _, _, _, _, _, _ -> },
    onDeleteCustomerAccount: (CustomerAccountEntity) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val scrollState = rememberScrollState()
    val currency = currentFarm?.currency ?: "UGX"
    var selectedTab by remember { mutableIntStateOf(0) }

    var showRestockFeedDialog by remember { mutableStateOf(false) }
    var selectedFeedForUsage by remember { mutableStateOf<FeedInventoryEntity?>(null) }
    var showAddVaccineDialog by remember { mutableStateOf(false) }
    var showAddHealthDialog by remember { mutableStateOf(false) }
    var showAddTaskDialog by remember { mutableStateOf(false) }
    var showAddSupplyDialog by remember { mutableStateOf(false) }
    var supplyToRestock by remember { mutableStateOf<SupplyItemEntity?>(null) }
    var supplyForUsage by remember { mutableStateOf<SupplyItemEntity?>(null) }
    var showAddAccountDialog by remember { mutableStateOf(false) }
    var accountToEdit by remember { mutableStateOf<CustomerAccountEntity?>(null) }

    val scopedHealth = remember(healthRecords, selectedEnterprise) {
        val ent = selectedEnterprise
        if (ent == null) healthRecords else healthRecords.filter { it.enterpriseId == ent.id || it.enterpriseId == null }
    }
    val scopedTasks = remember(farmTasks, selectedEnterprise) {
        val ent = selectedEnterprise
        if (ent == null) farmTasks else farmTasks.filter { it.enterpriseId == ent.id || it.enterpriseId == null }
    }
    val scopedSupplies = remember(supplyItems, selectedEnterprise) {
        val ent = selectedEnterprise
        if (ent == null) supplyItems else supplyItems.filter { it.enterpriseId == ent.id || it.enterpriseId == null }
    }

    val activeTreatments = scopedHealth.count { it.status == HealthRecordStatus.ACTIVE_TREATMENT }
    val pendingTasks = scopedTasks.count { !it.isCompleted }
    val lowSupplies = scopedSupplies.count { it.isLowStock }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(16.dp)
    ) {
        Text(
            text = "Farm Operations Hub",
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = selectedEnterprise?.let { "Scoped to ${it.name} (${it.category.displayName})" }
                ?: "Feed & agro-inputs, veterinary surveillance, crew tasks, and contacts",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OpsSummaryPill(
                label = "$pendingTasks Pending Tasks",
                bg = ShambaGreen100,
                fg = ShambaGreen900
            )
            OpsSummaryPill(
                label = "$activeTreatments Active Treatments",
                bg = if (activeTreatments > 0) MaterialTheme.colorScheme.errorContainer else ShambaGreen50,
                fg = if (activeTreatments > 0) StatusError else ShambaGreen800
            )
            OpsSummaryPill(
                label = "$lowSupplies Low Supplies",
                bg = if (lowSupplies > 0) HarvestGoldLight else ShambaGreen50,
                fg = if (lowSupplies > 0) HarvestGold else ShambaGreen800
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        ScrollableTabRow(
            selectedTabIndex = selectedTab,
            edgePadding = 2.dp,
            containerColor = Color.Transparent,
            contentColor = ShambaGreen800
        ) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text("Feed & Supplies") },
                modifier = Modifier.testTag("ops_tab_feed")
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text("Health & Vet") },
                modifier = Modifier.testTag("ops_tab_health")
            )
            Tab(
                selected = selectedTab == 2,
                onClick = { selectedTab = 2 },
                text = { Text("Tasks ($pendingTasks)") },
                modifier = Modifier.testTag("ops_tab_tasks")
            )
            Tab(
                selected = selectedTab == 3,
                onClick = { selectedTab = 3 },
                text = { Text("Directory (${customerAccounts.size})") },
                modifier = Modifier.testTag("ops_tab_contacts")
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        when (selectedTab) {
            0 -> FeedAndSuppliesTab(
                currency = currency,
                feedItems = feedItems,
                supplyItems = scopedSupplies,
                onRestockFeedClick = { showRestockFeedDialog = true },
                onLogFeedUsageClick = { item -> selectedFeedForUsage = item },
                onAddSupplyClick = { showAddSupplyDialog = true },
                onRestockSupplyClick = { item -> supplyToRestock = item },
                onLogSupplyUsageClick = { item -> supplyForUsage = item }
            )

            1 -> HealthAndVetTab(
                currency = currency,
                vaccinations = vaccinations,
                healthRecords = scopedHealth,
                onAddVaccinationClick = { showAddVaccineDialog = true },
                onToggleVaccination = onToggleVaccination,
                onAddHealthRecordClick = { showAddHealthDialog = true },
                onCycleHealthStatus = onCycleHealthStatus
            )

            2 -> TasksAndAlertsTab(
                farmTasks = scopedTasks,
                onAddTaskClick = { showAddTaskDialog = true },
                onToggleTask = onToggleTaskCompleted,
                onDeleteTask = onDeleteTask
            )

            3 -> CustomersAndSuppliersTab(
                currency = currency,
                accounts = customerAccounts,
                invoices = invoices,
                transactions = transactions,
                onAddAccountClick = { showAddAccountDialog = true },
                onEditAccountClick = { acc -> accountToEdit = acc },
                onDeleteAccount = onDeleteCustomerAccount
            )
        }
    }

    if (showRestockFeedDialog) {
        RestockFeedDialog(
            existingFeeds = feedItems,
            currency = currency,
            onDismiss = { showRestockFeedDialog = false },
            onConfirm = { feedType, kg, cost, existing ->
                onAddOrRestockFeed(feedType, kg, cost, existing)
                showRestockFeedDialog = false
            }
        )
    }

    selectedFeedForUsage?.let { item ->
        LogFeedUsageDialog(
            item = item,
            onDismiss = { selectedFeedForUsage = null },
            onConfirm = { usedKg ->
                onLogFeedConsumption(item, usedKg)
                selectedFeedForUsage = null
            }
        )
    }

    if (showAddVaccineDialog) {
        AddVaccinationDialog(
            onDismiss = { showAddVaccineDialog = false },
            onConfirm = { timing, name, method ->
                onAddVaccination(timing, name, method)
                showAddVaccineDialog = false
            }
        )
    }

    if (showAddHealthDialog) {
        AddHealthRecordDialog(
            enterprises = enterprises,
            selectedEnterpriseId = selectedEnterprise?.id,
            currency = currency,
            onDismiss = { showAddHealthDialog = false },
            onConfirm = { entId, subject, type, condition, symptoms, med, dosage, vet, wd, costMinor, notes ->
                onRecordHealthEvent(entId, subject, type, condition, symptoms, med, dosage, vet, wd, costMinor, notes)
                showAddHealthDialog = false
            }
        )
    }

    if (showAddTaskDialog) {
        AddFarmTaskDialog(
            enterprises = enterprises,
            selectedEnterpriseId = selectedEnterprise?.id,
            onDismiss = { showAddTaskDialog = false },
            onConfirm = { entId, title, desc, cat, prio, assignee, hours, daily ->
                onCreateTask(entId, title, desc, cat, prio, assignee, hours, daily)
                showAddTaskDialog = false
            }
        )
    }

    if (showAddSupplyDialog || supplyToRestock != null) {
        AddOrRestockSupplyDialog(
            existingItem = supplyToRestock,
            enterprises = enterprises,
            selectedEnterpriseId = selectedEnterprise?.id,
            currency = currency,
            onDismiss = {
                showAddSupplyDialog = false
                supplyToRestock = null
            },
            onConfirm = { entId, name, cat, qty, unit, reorder, costMinor, supplier, notes ->
                onAddOrRestockSupply(entId, name, cat, qty, unit, reorder, costMinor, supplier, notes, supplyToRestock)
                showAddSupplyDialog = false
                supplyToRestock = null
            }
        )
    }

    supplyForUsage?.let { item ->
        LogSupplyUsageDialog(
            item = item,
            onDismiss = { supplyForUsage = null },
            onConfirm = { qty ->
                onLogSupplyUsage(item, qty)
                supplyForUsage = null
            }
        )
    }

    if (showAddAccountDialog || accountToEdit != null) {
        CustomerAccountDialog(
            existing = accountToEdit,
            onDismiss = {
                showAddAccountDialog = false
                accountToEdit = null
            },
            onConfirm = { name, phone, type, location, notes ->
                onSaveCustomerAccount(accountToEdit, name, phone, type, location, notes)
                showAddAccountDialog = false
                accountToEdit = null
            }
        )
    }
}

@Composable
private fun OpsSummaryPill(
    label: String,
    bg: Color,
    fg: Color
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = bg
    ) {
        Text(
            text = label,
            color = fg,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
        )
    }
}
