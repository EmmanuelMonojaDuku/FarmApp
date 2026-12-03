package com.example.ui.operations

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.*
import com.example.ui.components.EmptyStateView
import com.example.ui.components.formatCurrency
import com.example.ui.theme.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun FeedAndSuppliesTab(
    currency: String,
    feedItems: List<FeedInventoryEntity>,
    supplyItems: List<SupplyItemEntity>,
    onRestockFeedClick: () -> Unit,
    onLogFeedUsageClick: (FeedInventoryEntity) -> Unit,
    onAddSupplyClick: () -> Unit,
    onRestockSupplyClick: (SupplyItemEntity) -> Unit,
    onLogSupplyUsageClick: (SupplyItemEntity) -> Unit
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
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(ShambaGreen100),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Default.Inventory2,
                            contentDescription = "Feed Stock",
                            tint = ShambaGreen800,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        "Feed Inventory & Stock",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                }

                TextButton(
                    onClick = onRestockFeedClick,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("add_feed_button")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Restock", fontWeight = FontWeight.Bold)
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Current Stock = Opening + Purchased - Consumed (50 kg = 1 bag)",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(12.dp))

            if (feedItems.isEmpty()) {
                EmptyStateView(
                    title = "No Feed Stock Recorded",
                    description = "Add Chick Mash, Growers Mash, or Layers Mash to track bags and daily consumption.",
                    icon = Icons.Default.Inventory2,
                    actionButtonText = "Add Feed Stock",
                    onActionClick = onRestockFeedClick
                )
            } else {
                feedItems.forEach { item ->
                    val bags = item.currentStockKg / 50.0
                    val isLow = item.currentStockKg < 100.0
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (isLow) HarvestGoldLight.copy(alpha = 0.6f) else ShambaGreen50,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.feedType, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                                Text(
                                    text = "${"%.0f".format(item.currentStockKg)} kg (${"%.1f".format(bags)} bags) • ${formatCurrency(item.costPerKg, currency)}/kg",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (isLow) HarvestGold else ShambaGreen800,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }

                            OutlinedButton(
                                onClick = { onLogFeedUsageClick(item) },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.testTag("log_feed_usage_${item.id}")
                            ) {
                                Text("Log Use", fontSize = 12.sp)
                            }
                        }
                    }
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
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(HarvestGoldLight),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Default.Warehouse,
                            contentDescription = "Farm Supplies",
                            tint = HarvestGold,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            "Supplies & Agro-Inputs",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                        val lowCount = supplyItems.count { it.isLowStock }
                        if (lowCount > 0) {
                            Text(
                                "$lowCount item(s) below reorder threshold",
                                style = MaterialTheme.typography.labelSmall,
                                color = StatusError,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                TextButton(
                    onClick = onAddSupplyClick,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("add_supply_button")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Add Item", fontWeight = FontWeight.Bold)
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (supplyItems.isEmpty()) {
                EmptyStateView(
                    title = "No General Supplies Tracked",
                    description = "Track disinfectants, egg trays, syringes, fertilizers, and farm tools with automatic reorder alerts.",
                    icon = Icons.Default.Warehouse,
                    actionButtonText = "Add First Supply",
                    onActionClick = onAddSupplyClick
                )
            } else {
                supplyItems.forEach { item ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (item.isLowStock) MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f)
                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(item.name, fontWeight = FontWeight.Bold)
                                        if (item.isLowStock) {
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = StatusError
                                            ) {
                                                Text(
                                                    text = "LOW STOCK",
                                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                                    color = Color.White,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }
                                    Text(
                                        text = "${item.category.displayName} • Min ${"%.0f".format(item.reorderLevel)} ${item.unit}" +
                                            if (item.supplierName.isNotBlank()) " • ${item.supplierName}" else "",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = "${"%.1f".format(item.quantity)} ${item.unit}",
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (item.isLowStock) StatusError else ShambaGreen800
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = { onLogSupplyUsageClick(item) },
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.testTag("log_supply_usage_${item.id}")
                                ) {
                                    Text("Use", fontSize = 12.sp)
                                }
                                FilledTonalButton(
                                    onClick = { onRestockSupplyClick(item) },
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.testTag("restock_supply_${item.id}")
                                ) {
                                    Text("Restock", fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun HealthAndVetTab(
    currency: String,
    vaccinations: List<VaccinationRecordEntity>,
    healthRecords: List<HealthRecordEntity>,
    onAddVaccinationClick: () -> Unit,
    onToggleVaccination: (VaccinationRecordEntity) -> Unit,
    onAddHealthRecordClick: () -> Unit,
    onCycleHealthStatus: (HealthRecordEntity) -> Unit
) {
    val dateFormat = remember { SimpleDateFormat("dd MMM", Locale.getDefault()) }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "Health, Disease & Vet Log",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface
        )

        Button(
            onClick = onAddHealthRecordClick,
            shape = RoundedCornerShape(10.dp),
            colors = ButtonDefaults.buttonColors(containerColor = ShambaGreen800),
            modifier = Modifier.testTag("add_health_record_button")
        ) {
            Icon(Icons.Default.MedicalServices, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Log Event", fontWeight = FontWeight.Bold)
        }
    }

    Spacer(modifier = Modifier.height(8.dp))

    if (healthRecords.isEmpty()) {
        EmptyStateView(
            title = "No Vet or Health Events",
            description = "Log treatments, disease surveillance, deworming, and egg/meat withdrawal periods across all farm enterprises.",
            icon = Icons.Default.HealthAndSafety,
            actionButtonText = "Log Health Event",
            onActionClick = onAddHealthRecordClick
        )
    } else {
        healthRecords.forEach { record ->
            val statusColor = when (record.status) {
                HealthRecordStatus.ACTIVE_TREATMENT -> StatusError
                HealthRecordStatus.MONITORING -> StatusWarning
                HealthRecordStatus.RESOLVED -> StatusSuccess
            }
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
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
                            Text(
                                text = record.conditionOrTreatment,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = "${record.recordType.displayName} • ${record.subjectLabel} • ${dateFormat.format(Date(record.recordedAt))}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = statusColor.copy(alpha = 0.14f),
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onCycleHealthStatus(record) }
                                .testTag("cycle_health_status_${record.id}")
                        ) {
                            Text(
                                text = record.status.displayName,
                                color = statusColor,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }

                    if (record.medicationName.isNotBlank() || record.withdrawalDays > 0 || record.costMinor > 0L) {
                        Spacer(modifier = Modifier.height(6.dp))
                        val details = buildList {
                            if (record.medicationName.isNotBlank()) {
                                add("Rx: ${record.medicationName}${if (record.dosage.isNotBlank()) " (${record.dosage})" else ""}")
                            }
                            if (record.withdrawalDays > 0) add("${record.withdrawalDays}d withdrawal")
                            if (record.costMinor > 0L) add(MoneyMath.formatMinor(record.costMinor, currency))
                            if (record.vetName.isNotBlank()) add(record.vetName)
                        }.joinToString(" • ")
                        Text(
                            text = details,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (record.symptoms.isNotBlank()) {
                        Text(
                            text = "Symptoms: ${record.symptoms}",
                            style = MaterialTheme.typography.bodySmall,
                            color = Terracotta
                        )
                    }
                    if (record.notes.isNotBlank()) {
                        Text(
                            text = record.notes,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }

    Spacer(modifier = Modifier.height(20.dp))

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "Flock Vaccination Checklist",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface
        )

        TextButton(
            onClick = onAddVaccinationClick,
            modifier = Modifier.testTag("add_vaccination_button")
        ) {
            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text("Add Schedule", fontWeight = FontWeight.Bold)
        }
    }

    Spacer(modifier = Modifier.height(6.dp))

    if (vaccinations.isEmpty()) {
        EmptyStateView(
            title = "No Vaccination Tasks",
            description = "Add your flock immunization schedule (e.g. Gumboro, Newcastle, Fowl Pox).",
            icon = Icons.Default.Vaccines,
            actionButtonText = "Add Vaccination",
            onActionClick = onAddVaccinationClick
        )
    } else {
        vaccinations.forEach { vaccine ->
            Card(
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (vaccine.isCompleted) ShambaGreen50 else MaterialTheme.colorScheme.surface
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
                    .clickable { onToggleVaccination(vaccine) }
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = vaccine.isCompleted,
                        onCheckedChange = { onToggleVaccination(vaccine) }
                    )

                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (vaccine.isCompleted) ShambaGreen100 else HarvestGoldLight
                    ) {
                        Text(
                            text = vaccine.timingLabel,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = if (vaccine.isCompleted) ShambaGreen900 else Color(0xFF78350F),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = vaccine.vaccineName,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            textDecoration = if (vaccine.isCompleted) TextDecoration.LineThrough else TextDecoration.None
                        )
                        Text(
                            text = vaccine.administrationMethod,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun TasksAndAlertsTab(
    farmTasks: List<FarmTaskEntity>,
    onAddTaskClick: () -> Unit,
    onToggleTask: (FarmTaskEntity) -> Unit,
    onDeleteTask: (FarmTaskEntity) -> Unit
) {
    var filterMode by remember { mutableIntStateOf(0) } // 0 = All, 1 = Pending, 2 = Done
    val filteredTasks = remember(farmTasks, filterMode) {
        when (filterMode) {
            1 -> farmTasks.filter { !it.isCompleted }
            2 -> farmTasks.filter { it.isCompleted }
            else -> farmTasks
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Daily Operations & Tasks",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
            )
            Text(
                text = "${farmTasks.count { !it.isCompleted }} pending • ${farmTasks.count { it.isCompleted }} completed",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Button(
            onClick = onAddTaskClick,
            shape = RoundedCornerShape(10.dp),
            colors = ButtonDefaults.buttonColors(containerColor = ShambaGreen800),
            modifier = Modifier.testTag("add_farm_task_button")
        ) {
            Icon(Icons.Default.AddTask, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Add Task", fontWeight = FontWeight.Bold)
        }
    }

    Spacer(modifier = Modifier.height(10.dp))

    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        FilterChip(
            selected = filterMode == 0,
            onClick = { filterMode = 0 },
            label = { Text("All (${farmTasks.size})") },
            modifier = Modifier.testTag("task_filter_all")
        )
        FilterChip(
            selected = filterMode == 1,
            onClick = { filterMode = 1 },
            label = { Text("Pending (${farmTasks.count { !it.isCompleted }})") },
            modifier = Modifier.testTag("task_filter_pending")
        )
        FilterChip(
            selected = filterMode == 2,
            onClick = { filterMode = 2 },
            label = { Text("Done (${farmTasks.count { it.isCompleted }})") },
            modifier = Modifier.testTag("task_filter_done")
        )
    }

    Spacer(modifier = Modifier.height(10.dp))

    if (filteredTasks.isEmpty()) {
        EmptyStateView(
            title = "No Tasks Matching Filter",
            description = "Create recurring chores or urgent field tasks for poultry attendants, herdsmen, or crop teams.",
            icon = Icons.Default.Checklist,
            actionButtonText = "Schedule Task",
            onActionClick = onAddTaskClick
        )
    } else {
        filteredTasks.forEach { task ->
            val priorityColor = when (task.priority) {
                TaskPriority.URGENT -> StatusError
                TaskPriority.HIGH -> HarvestGold
                TaskPriority.MEDIUM -> StatusInfo
                TaskPriority.LOW -> ShambaGreen700
            }
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (task.isCompleted) ShambaGreen50 else MaterialTheme.colorScheme.surface
                ),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = task.isCompleted,
                        onCheckedChange = { onToggleTask(task) },
                        modifier = Modifier.testTag("task_checkbox_${task.id}")
                    )

                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = priorityColor.copy(alpha = 0.14f)
                            ) {
                                Text(
                                    text = task.priority.displayName.uppercase(),
                                    color = priorityColor,
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                            Text(
                                text = task.category.displayName,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (task.isRecurringDaily) {
                                Text(
                                    text = "• Daily",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ShambaGreen800,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = task.title,
                            fontWeight = FontWeight.Bold,
                            textDecoration = if (task.isCompleted) TextDecoration.LineThrough else TextDecoration.None
                        )
                        if (task.description.isNotBlank()) {
                            Text(
                                text = task.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = "Assignee: ${task.assigneeName}",
                            style = MaterialTheme.typography.labelSmall,
                            color = EarthBrown
                        )
                    }

                    IconButton(
                        onClick = { onDeleteTask(task) },
                        modifier = Modifier.testTag("delete_task_${task.id}")
                    ) {
                        Icon(
                            Icons.Default.DeleteOutline,
                            contentDescription = "Delete Task",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun CustomersAndSuppliersTab(
    currency: String,
    accounts: List<CustomerAccountEntity>,
    invoices: List<FinancialInvoiceEntity>,
    transactions: List<FinancialTransactionEntity>,
    onAddAccountClick: () -> Unit,
    onEditAccountClick: (CustomerAccountEntity) -> Unit,
    onDeleteAccount: (CustomerAccountEntity) -> Unit
) {
    var roleFilter by remember { mutableIntStateOf(0) } // 0 = All, 1 = Customers, 2 = Suppliers
    val filtered = remember(accounts, roleFilter) {
        when (roleFilter) {
            1 -> accounts.filter { it.accountType == AccountType.CUSTOMER }
            2 -> accounts.filter { it.accountType == AccountType.SUPPLIER }
            else -> accounts
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Customers & Suppliers CRM",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
            )
            Text(
                text = "${accounts.count { it.accountType == AccountType.CUSTOMER }} buyers • ${accounts.count { it.accountType == AccountType.SUPPLIER }} suppliers",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Button(
            onClick = onAddAccountClick,
            shape = RoundedCornerShape(10.dp),
            colors = ButtonDefaults.buttonColors(containerColor = ShambaGreen800),
            modifier = Modifier.testTag("add_customer_account_button")
        ) {
            Icon(Icons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Add Contact", fontWeight = FontWeight.Bold)
        }
    }

    Spacer(modifier = Modifier.height(10.dp))

    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        FilterChip(
            selected = roleFilter == 0,
            onClick = { roleFilter = 0 },
            label = { Text("All (${accounts.size})") },
            modifier = Modifier.testTag("contact_filter_all")
        )
        FilterChip(
            selected = roleFilter == 1,
            onClick = { roleFilter = 1 },
            label = { Text("Customers") },
            modifier = Modifier.testTag("contact_filter_customers")
        )
        FilterChip(
            selected = roleFilter == 2,
            onClick = { roleFilter = 2 },
            label = { Text("Suppliers") },
            modifier = Modifier.testTag("contact_filter_suppliers")
        )
    }

    Spacer(modifier = Modifier.height(10.dp))

    if (filtered.isEmpty()) {
        EmptyStateView(
            title = "No Contacts Found",
            description = "Save wholesale egg buyers, poultry off-takers, agro-vet dealers, and feed mills for credit & invoice tracking.",
            icon = Icons.Default.Contacts,
            actionButtonText = "Add First Contact",
            onActionClick = onAddAccountClick
        )
    } else {
        filtered.forEach { account ->
            val matchingInvoices = invoices.filter { it.counterpartyName.equals(account.name, ignoreCase = true) }
            val outstandingMinor = matchingInvoices.sumOf { it.balanceMinor }
            val txVolumeMinor = transactions
                .filter { it.counterpartyName.equals(account.name, ignoreCase = true) }
                .sumOf { MoneyMath.effectiveMinor(it) }

            val isCustomer = account.accountType == AccountType.CUSTOMER
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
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
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(if (isCustomer) ShambaGreen100 else HarvestGoldLight),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (isCustomer) Icons.Default.Storefront else Icons.Default.LocalShipping,
                                    contentDescription = account.accountType.displayName,
                                    tint = if (isCustomer) ShambaGreen800 else HarvestGold,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(account.name, fontWeight = FontWeight.Bold)
                                Text(
                                    text = listOf(account.accountType.displayName, account.phone, account.location)
                                        .filter { it.isNotBlank() }
                                        .joinToString(" • "),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Row {
                            IconButton(
                                onClick = { onEditAccountClick(account) },
                                modifier = Modifier.testTag("edit_customer_account_${account.id}")
                            ) {
                                Icon(Icons.Default.Edit, contentDescription = "Edit Contact", tint = ShambaGreen800)
                            }
                            IconButton(
                                onClick = { onDeleteAccount(account) },
                                modifier = Modifier.testTag("delete_customer_account_${account.id}")
                            ) {
                                Icon(
                                    Icons.Default.DeleteOutline,
                                    contentDescription = "Delete Contact",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    if (outstandingMinor > 0L || txVolumeMinor > 0L || account.notes.isNotBlank()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            if (outstandingMinor > 0L) {
                                Text(
                                    text = if (isCustomer) {
                                        "Receivable: ${MoneyMath.formatMinor(outstandingMinor, currency)}"
                                    } else {
                                        "Payable: ${MoneyMath.formatMinor(outstandingMinor, currency)}"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isCustomer) StatusInfo else StatusWarning,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            if (txVolumeMinor > 0L) {
                                Text(
                                    text = "Ledger Vol: ${MoneyMath.formatMinor(txVolumeMinor, currency)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ShambaGreen800,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                        if (account.notes.isNotBlank()) {
                            Text(
                                text = account.notes,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}
