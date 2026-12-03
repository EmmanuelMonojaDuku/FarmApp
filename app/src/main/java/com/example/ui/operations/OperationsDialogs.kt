package com.example.ui.operations

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.*
import com.example.ui.theme.ShambaGreen800

@Composable
private fun ShambaOpsModalDialog(
    title: String,
    onDismiss: () -> Unit,
    confirmButton: @Composable () -> Unit,
    dismissButton: @Composable () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 24.dp)
                .widthIn(max = 520.dp)
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(14.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 460.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    content = content
                )
                Spacer(modifier = Modifier.height(16.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    dismissButton()
                    Spacer(modifier = Modifier.width(8.dp))
                    confirmButton()
                }
            }
        }
    }
}

@Composable
fun RestockFeedDialog(
    existingFeeds: List<FeedInventoryEntity>,
    currency: String,
    onDismiss: () -> Unit,
    onConfirm: (feedType: String, addedKg: Double, costPerKg: Double, existing: FeedInventoryEntity?) -> Unit
) {
    var feedType by remember { mutableStateOf(existingFeeds.firstOrNull()?.feedType ?: "Layers Mash (Kaffi)") }
    var addedKg by remember { mutableStateOf("100") }
    var costPerKg by remember { mutableStateOf(if (currency == "USD") "0.60" else "2200") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add / Restock Feed", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = feedType,
                    onValueChange = { feedType = it },
                    label = { Text("Feed Type *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = addedKg,
                    onValueChange = { addedKg = it },
                    label = { Text("Quantity Purchased (kg) *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = costPerKg,
                    onValueChange = { costPerKg = it },
                    label = { Text("Cost per kg ($currency)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val kg = addedKg.toDoubleOrNull() ?: 50.0
                    val cost = costPerKg.toDoubleOrNull() ?: 0.0
                    val matching = existingFeeds.find { it.feedType.equals(feedType.trim(), ignoreCase = true) }
                    if (feedType.isNotBlank() && kg > 0) {
                        onConfirm(feedType.trim(), kg, cost, matching)
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = ShambaGreen800),
                modifier = Modifier.testTag("confirm_feed_restock_button")
            ) {
                Text("Save Stock")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun LogFeedUsageDialog(
    item: FeedInventoryEntity,
    onDismiss: () -> Unit,
    onConfirm: (Double) -> Unit
) {
    var usedKg by remember { mutableStateOf("25") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Log Daily Feed Usage", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("${item.feedType} — Available: ${"%.0f".format(item.currentStockKg)} kg")
                OutlinedTextField(
                    value = usedKg,
                    onValueChange = { usedKg = it },
                    label = { Text("Quantity Fed (kg) *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val kg = usedKg.toDoubleOrNull() ?: 0.0
                    if (kg > 0) onConfirm(kg)
                },
                colors = ButtonDefaults.buttonColors(containerColor = ShambaGreen800),
                modifier = Modifier.testTag("confirm_feed_usage_button")
            ) {
                Text("Record Usage")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun AddVaccinationDialog(
    onDismiss: () -> Unit,
    onConfirm: (timing: String, name: String, method: String) -> Unit
) {
    var timing by remember { mutableStateOf("Week 10") }
    var name by remember { mutableStateOf("") }
    var method by remember { mutableStateOf("Drinking water") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Vaccination Task", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = timing,
                    onValueChange = { timing = it },
                    label = { Text("Age / Timing (e.g. Day 21)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Vaccine / Medication Name *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = method,
                    onValueChange = { method = it },
                    label = { Text("Administration Method") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.isNotBlank()) {
                        onConfirm(timing.trim(), name.trim(), method.trim())
                    }
                },
                enabled = name.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = ShambaGreen800),
                modifier = Modifier.testTag("confirm_vaccination_button")
            ) {
                Text("Add Task")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun AddHealthRecordDialog(
    enterprises: List<EnterpriseEntity>,
    selectedEnterpriseId: String?,
    currency: String,
    onDismiss: () -> Unit,
    onConfirm: (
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
    ) -> Unit
) {
    var targetEntId by remember(selectedEnterpriseId, enterprises) {
        mutableStateOf(selectedEnterpriseId ?: enterprises.firstOrNull()?.id)
    }
    var recordType by remember { mutableStateOf(HealthRecordType.MEDICATION) }
    var subjectLabel by remember { mutableStateOf("Layers House A") }
    var conditionOrTreatment by remember { mutableStateOf("") }
    var symptoms by remember { mutableStateOf("") }
    var medicationName by remember { mutableStateOf("") }
    var dosage by remember { mutableStateOf("") }
    var vetName by remember { mutableStateOf("") }
    var withdrawalDays by remember { mutableStateOf("0") }
    var costText by remember { mutableStateOf("0") }
    var notes by remember { mutableStateOf("") }

    ShambaOpsModalDialog(
        title = "Log Health & Vet Event",
        onDismiss = onDismiss,
        confirmButton = {
            Button(
                onClick = {
                    if (conditionOrTreatment.isNotBlank()) {
                        val costMinor = MoneyMath.parseToMinorUnits(costText) ?: 0L
                        val wd = withdrawalDays.toIntOrNull()?.coerceAtLeast(0) ?: 0
                        onConfirm(
                            targetEntId,
                            subjectLabel.trim().ifBlank { "General Flock" },
                            recordType,
                            conditionOrTreatment.trim(),
                            symptoms.trim(),
                            medicationName.trim(),
                            dosage.trim(),
                            vetName.trim(),
                            wd,
                            costMinor,
                            notes.trim()
                        )
                    }
                },
                enabled = conditionOrTreatment.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = ShambaGreen800),
                modifier = Modifier.testTag("confirm_health_record_button")
            ) {
                Text("Save Health Record")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    ) {
        Text("Event Type", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            HealthRecordType.entries.forEach { type ->
                FilterChip(
                    selected = recordType == type,
                    onClick = { recordType = type },
                    label = { Text(type.displayName) }
                )
            }
        }

        if (enterprises.isNotEmpty()) {
            Text("Enterprise Scope", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                enterprises.forEach { ent ->
                    FilterChip(
                        selected = targetEntId == ent.id,
                        onClick = { targetEntId = ent.id },
                        label = { Text(ent.name) }
                    )
                }
            }
        }

        OutlinedTextField(
            value = subjectLabel,
            onValueChange = { subjectLabel = it },
            label = { Text("Flock / Herd / Crop Block") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("health_subject_input")
        )
        OutlinedTextField(
            value = conditionOrTreatment,
            onValueChange = { conditionOrTreatment = it },
            label = { Text("Condition or Treatment *") },
            placeholder = { Text("e.g. Coccidiosis Treatment, Swine Fever Check") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("health_condition_input")
        )
        OutlinedTextField(
            value = symptoms,
            onValueChange = { symptoms = it },
            label = { Text("Observed Symptoms") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedTextField(
                value = medicationName,
                onValueChange = { medicationName = it },
                label = { Text("Medication / Vaccine") },
                singleLine = true,
                modifier = Modifier
                    .weight(1f)
                    .testTag("health_medication_input")
            )
            OutlinedTextField(
                value = dosage,
                onValueChange = { dosage = it },
                label = { Text("Dosage") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedTextField(
                value = withdrawalDays,
                onValueChange = { withdrawalDays = it },
                label = { Text("Withdrawal (days)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = costText,
                onValueChange = { costText = it },
                label = { Text("Vet/Med Cost ($currency)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
        }
        OutlinedTextField(
            value = vetName,
            onValueChange = { vetName = it },
            label = { Text("Veterinarian / Officer Name") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = notes,
            onValueChange = { notes = it },
            label = { Text("Notes / Biosecurity Action") },
            maxLines = 2,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
fun AddFarmTaskDialog(
    enterprises: List<EnterpriseEntity>,
    selectedEnterpriseId: String?,
    onDismiss: () -> Unit,
    onConfirm: (
        enterpriseId: String?,
        title: String,
        description: String,
        category: TaskCategory,
        priority: TaskPriority,
        assigneeName: String,
        dueInHours: Int,
        isRecurringDaily: Boolean
    ) -> Unit
) {
    var targetEntId by remember(selectedEnterpriseId, enterprises) {
        mutableStateOf(selectedEnterpriseId ?: enterprises.firstOrNull()?.id)
    }
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(TaskCategory.FEEDING) }
    var priority by remember { mutableStateOf(TaskPriority.MEDIUM) }
    var assigneeName by remember { mutableStateOf("Farm Attendant") }
    var dueInHoursText by remember { mutableStateOf("12") }
    var isRecurringDaily by remember { mutableStateOf(false) }

    ShambaOpsModalDialog(
        title = "Schedule Farm Task",
        onDismiss = onDismiss,
        confirmButton = {
            Button(
                onClick = {
                    if (title.isNotBlank()) {
                        val hours = dueInHoursText.toIntOrNull()?.coerceAtLeast(1) ?: 24
                        onConfirm(
                            targetEntId,
                            title.trim(),
                            description.trim(),
                            category,
                            priority,
                            assigneeName.trim().ifBlank { "Farm Team" },
                            hours,
                            isRecurringDaily
                        )
                    }
                },
                enabled = title.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = ShambaGreen800),
                modifier = Modifier.testTag("confirm_farm_task_button")
            ) {
                Text("Save Task")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    ) {
        OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            label = { Text("Task Title *") },
            placeholder = { Text("e.g. Disinfect Brooder & Footbath") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("task_title_input")
        )
        OutlinedTextField(
            value = description,
            onValueChange = { description = it },
            label = { Text("Instructions") },
            maxLines = 2,
            modifier = Modifier.fillMaxWidth()
        )
        Text("Category", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            TaskCategory.entries.forEach { cat ->
                FilterChip(
                    selected = category == cat,
                    onClick = { category = cat },
                    label = { Text(cat.displayName) }
                )
            }
        }
        Text("Priority", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            TaskPriority.entries.forEach { prio ->
                FilterChip(
                    selected = priority == prio,
                    onClick = { priority = prio },
                    label = { Text(prio.displayName) }
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedTextField(
                value = assigneeName,
                onValueChange = { assigneeName = it },
                label = { Text("Assigned Worker") },
                singleLine = true,
                modifier = Modifier
                    .weight(1f)
                    .testTag("task_assignee_input")
            )
            OutlinedTextField(
                value = dueInHoursText,
                onValueChange = { dueInHoursText = it },
                label = { Text("Due in (hrs)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.weight(0.75f)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Repeat Daily Routine", style = MaterialTheme.typography.bodyMedium)
            Switch(
                checked = isRecurringDaily,
                onCheckedChange = { isRecurringDaily = it }
            )
        }
    }
}

@Composable
fun AddOrRestockSupplyDialog(
    existingItem: SupplyItemEntity?,
    enterprises: List<EnterpriseEntity>,
    selectedEnterpriseId: String?,
    currency: String,
    onDismiss: () -> Unit,
    onConfirm: (
        enterpriseId: String?,
        name: String,
        category: SupplyCategory,
        addedQty: Double,
        unit: String,
        reorderLevel: Double,
        unitCostMinor: Long,
        supplierName: String,
        notes: String
    ) -> Unit
) {
    var name by remember(existingItem) { mutableStateOf(existingItem?.name ?: "") }
    var category by remember(existingItem) { mutableStateOf(existingItem?.category ?: SupplyCategory.DISINFECTANT) }
    var addedQty by remember { mutableStateOf(if (existingItem != null) "10" else "20") }
    var unit by remember(existingItem) { mutableStateOf(existingItem?.unit ?: "litres") }
    var reorderLevel by remember(existingItem) { mutableStateOf((existingItem?.reorderLevel ?: 5.0).toInt().toString()) }
    var unitCostText by remember(existingItem) {
        mutableStateOf(
            if (existingItem != null && existingItem.unitCostMinor > 0L) {
                MoneyMath.toMajorString(existingItem.unitCostMinor, decimals = 0)
            } else if (currency == "USD") "5.00" else "15000"
        )
    }
    var supplierName by remember(existingItem) { mutableStateOf(existingItem?.supplierName ?: "") }
    var notes by remember(existingItem) { mutableStateOf(existingItem?.notes ?: "") }
    val targetEntId = existingItem?.enterpriseId ?: selectedEnterpriseId ?: enterprises.firstOrNull()?.id

    ShambaOpsModalDialog(
        title = if (existingItem != null) "Restock ${existingItem.name}" else "Add Farm Supply / Agro-Input",
        onDismiss = onDismiss,
        confirmButton = {
            Button(
                onClick = {
                    val qty = addedQty.toDoubleOrNull() ?: 0.0
                    val reorder = reorderLevel.toDoubleOrNull() ?: 5.0
                    val costMinor = MoneyMath.parseToMinorUnits(unitCostText) ?: 0L
                    if (name.isNotBlank() && qty > 0.0) {
                        onConfirm(
                            targetEntId,
                            name.trim(),
                            category,
                            qty,
                            unit.trim().ifBlank { "units" },
                            reorder,
                            costMinor,
                            supplierName.trim(),
                            notes.trim()
                        )
                    }
                },
                enabled = name.isNotBlank() && (addedQty.toDoubleOrNull() ?: 0.0) > 0.0,
                colors = ButtonDefaults.buttonColors(containerColor = ShambaGreen800),
                modifier = Modifier.testTag("confirm_supply_button")
            ) {
                Text(if (existingItem != null) "Add Stock" else "Save Supply")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    ) {
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            enabled = existingItem == null,
            label = { Text("Item Name *") },
            placeholder = { Text("e.g. Virkon Disinfectant, Egg Trays") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("supply_name_input")
        )
        if (existingItem == null) {
            Text("Supply Category", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SupplyCategory.entries.forEach { cat ->
                    FilterChip(
                        selected = category == cat,
                        onClick = { category = cat },
                        label = { Text(cat.displayName) }
                    )
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedTextField(
                value = addedQty,
                onValueChange = { addedQty = it },
                label = { Text("Quantity Added *") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier
                    .weight(1f)
                    .testTag("supply_qty_input")
            )
            OutlinedTextField(
                value = unit,
                onValueChange = { unit = it },
                enabled = existingItem == null,
                label = { Text("Unit") },
                singleLine = true,
                modifier = Modifier
                    .weight(1f)
                    .testTag("supply_unit_input")
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedTextField(
                value = reorderLevel,
                onValueChange = { reorderLevel = it },
                enabled = existingItem == null,
                label = { Text("Reorder Alert At") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = unitCostText,
                onValueChange = { unitCostText = it },
                label = { Text("Unit Cost ($currency)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
        }
        OutlinedTextField(
            value = supplierName,
            onValueChange = { supplierName = it },
            label = { Text("Agro-Dealer / Supplier") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = notes,
            onValueChange = { notes = it },
            label = { Text("Storage / Usage Notes") },
            maxLines = 2,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
fun LogSupplyUsageDialog(
    item: SupplyItemEntity,
    onDismiss: () -> Unit,
    onConfirm: (Double) -> Unit
) {
    var usedQty by remember { mutableStateOf("1") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Record Supply Usage", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("${item.name} — In stock: ${"%.1f".format(item.quantity)} ${item.unit}")
                OutlinedTextField(
                    value = usedQty,
                    onValueChange = { usedQty = it },
                    label = { Text("Quantity Used (${item.unit}) *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val qty = usedQty.toDoubleOrNull() ?: 0.0
                    if (qty > 0.0) onConfirm(qty)
                },
                colors = ButtonDefaults.buttonColors(containerColor = ShambaGreen800),
                modifier = Modifier.testTag("confirm_supply_usage_button")
            ) {
                Text("Log Usage")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun CustomerAccountDialog(
    existing: CustomerAccountEntity?,
    onDismiss: () -> Unit,
    onConfirm: (
        name: String,
        phone: String,
        accountType: AccountType,
        location: String,
        notes: String
    ) -> Unit
) {
    var name by remember(existing) { mutableStateOf(existing?.name ?: "") }
    var phone by remember(existing) { mutableStateOf(existing?.phone ?: "") }
    var accountType by remember(existing) { mutableStateOf(existing?.accountType ?: AccountType.CUSTOMER) }
    var location by remember(existing) { mutableStateOf(existing?.location ?: "") }
    var notes by remember(existing) { mutableStateOf(existing?.notes ?: "") }

    ShambaOpsModalDialog(
        title = if (existing != null) "Edit Contact" else "Add Customer or Supplier",
        onDismiss = onDismiss,
        confirmButton = {
            Button(
                onClick = {
                    if (name.isNotBlank()) {
                        onConfirm(
                            name.trim(),
                            phone.trim(),
                            accountType,
                            location.trim(),
                            notes.trim()
                        )
                    }
                },
                enabled = name.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = ShambaGreen800),
                modifier = Modifier.testTag("confirm_account_button")
            ) {
                Text(if (existing != null) "Update Contact" else "Save Contact")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    ) {
        Text("Account Role", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AccountType.entries.forEach { role ->
                FilterChip(
                    selected = accountType == role,
                    onClick = { accountType = role },
                    label = { Text(role.displayName) }
                )
            }
        }
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("Business / Contact Name *") },
            placeholder = { Text("e.g. Nakasero Egg Depot") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("account_name_input")
        )
        OutlinedTextField(
            value = phone,
            onValueChange = { phone = it },
            label = { Text("Phone Number") },
            placeholder = { Text("+256 7XX XXX XXX") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("account_phone_input")
        )
        OutlinedTextField(
            value = location,
            onValueChange = { location = it },
            label = { Text("District / Market / Trading Center") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("account_location_input")
        )
        OutlinedTextField(
            value = notes,
            onValueChange = { notes = it },
            label = { Text("Terms & Notes") },
            maxLines = 2,
            modifier = Modifier.fillMaxWidth()
        )
    }
}
