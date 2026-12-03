package com.example.ui.enterprise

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
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.*
import com.example.ui.theme.ShambaGreen800

@Composable
private fun ShambaModalDialog(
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
fun EditFarmDialog(
    farm: FarmEntity,
    onDismiss: () -> Unit,
    onConfirm: (name: String, district: String, location: String, size: Double, sizeUnit: String, ownership: String, manager: String, goal: String, currency: String) -> Unit
) {
    var name by remember { mutableStateOf(farm.name) }
    var district by remember { mutableStateOf(farm.district) }
    var location by remember { mutableStateOf(farm.location) }
    var farmSize by remember { mutableStateOf(if (farm.farmSize > 0) farm.farmSize.toString() else "2.5") }
    var sizeUnit by remember { mutableStateOf(farm.sizeUnit.ifBlank { "Acres" }) }
    var ownership by remember { mutableStateOf(farm.ownershipType.ifBlank { "Owner-Operated" }) }
    var manager by remember { mutableStateOf(farm.managerName) }
    var goal by remember { mutableStateOf(farm.productionGoal) }
    var currency by remember { mutableStateOf(farm.currency) }

    ShambaModalDialog(
        title = "Edit Farm Details",
        onDismiss = onDismiss,
        confirmButton = {
            Button(
                onClick = {
                    onConfirm(name, district, location, farmSize.toDoubleOrNull() ?: 0.0, sizeUnit.ifBlank { "Acres" }, ownership, manager, goal, currency)
                },
                enabled = name.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = ShambaGreen800),
                modifier = Modifier.testTag("save_farm_edit_button")
            ) { Text("Save Changes") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    ) {
        OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Farm Name *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = district, onValueChange = { district = it }, label = { Text("District / Region *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = location, onValueChange = { location = it }, label = { Text("Location / Village") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = farmSize,
                onValueChange = { farmSize = it },
                label = { Text("Farm Size") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = sizeUnit,
                onValueChange = { sizeUnit = it },
                label = { Text("Unit") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
        }
        OutlinedTextField(value = ownership, onValueChange = { ownership = it }, label = { Text("Ownership / Management") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = manager, onValueChange = { manager = it }, label = { Text("Farm Manager Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = goal, onValueChange = { goal = it }, label = { Text("Production Goal") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("UGX", "KES", "TZS", "USD").forEach { code ->
                FilterChip(selected = currency == code, onClick = { currency = code }, label = { Text(code, fontSize = 11.sp) })
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddEnterpriseDialog(
    onDismiss: () -> Unit,
    onConfirm: (name: String, category: EnterpriseCategory, description: String, locationOrArea: String, managerName: String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(EnterpriseCategory.CROP_PRODUCTION) }
    var description by remember { mutableStateOf("") }
    var locationOrArea by remember { mutableStateOf("") }
    var managerName by remember { mutableStateOf("") }

    ShambaModalDialog(
        title = "Add Agricultural Enterprise",
        onDismiss = onDismiss,
        confirmButton = {
            Button(
                onClick = { onConfirm(name, category, description, locationOrArea, managerName) },
                enabled = name.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = ShambaGreen800),
                modifier = Modifier.testTag("confirm_add_enterprise_button")
            ) { Text("Create Enterprise") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    ) {
        Text(
            text = "Enterprise Type *",
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            EnterpriseCategory.entries.forEach { item ->
                FilterChip(
                    selected = category == item,
                    onClick = { category = item },
                    label = { Text(item.displayName, fontSize = 11.sp) },
                    modifier = Modifier.testTag("enterprise_category_chip_${item.name}")
                )
            }
        }
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("Enterprise Name *") },
            placeholder = { Text("e.g. North Block Maize or Piggery Unit") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("enterprise_name_input")
        )
        OutlinedTextField(
            value = locationOrArea,
            onValueChange = { locationOrArea = it },
            label = { Text("Location / Production Area") },
            placeholder = { Text("e.g. Lower Plot (2 Acres) or Pen B") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = managerName,
            onValueChange = { managerName = it },
            label = { Text("Assigned Manager") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = description,
            onValueChange = { description = it },
            label = { Text("Description") },
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
fun AddLivestockGroupDialog(
    enterprise: EnterpriseEntity,
    onDismiss: () -> Unit,
    onConfirm: (name: String, categoryLabel: String, count: Int, breedingCount: Int, housing: String, avgWeight: Double, notes: String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var categoryLabel by remember { mutableStateOf(if (enterprise.category == EnterpriseCategory.PIGS) "Growers & Sows" else "Dairy / Breeding Herd") }
    var count by remember { mutableStateOf("10") }
    var breeding by remember { mutableStateOf("2") }
    var housing by remember { mutableStateOf(enterprise.locationOrArea.ifBlank { "Main Pen" }) }
    var weight by remember { mutableStateOf("45") }
    var notes by remember { mutableStateOf("") }

    ShambaModalDialog(
        title = "Add ${enterprise.category.displayName} Group",
        onDismiss = onDismiss,
        confirmButton = {
            Button(
                onClick = {
                    val c = count.toIntOrNull() ?: 0
                    if (name.isNotBlank() && c > 0) {
                        onConfirm(name, categoryLabel, c, breeding.toIntOrNull() ?: 0, housing, weight.toDoubleOrNull() ?: 0.0, notes)
                    }
                },
                enabled = name.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = ShambaGreen800)
            ) { Text("Save Herd") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    ) {
        OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Group / Herd Name *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = categoryLabel, onValueChange = { categoryLabel = it }, label = { Text("Category (e.g. Sows, Calves, Does)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(value = count, onValueChange = { count = it }, label = { Text("Head Count *") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
            OutlinedTextField(value = breeding, onValueChange = { breeding = it }, label = { Text("Breeding") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(value = housing, onValueChange = { housing = it }, label = { Text("Pen / Paddock") }, singleLine = true, modifier = Modifier.weight(1f))
            OutlinedTextField(value = weight, onValueChange = { weight = it }, label = { Text("Avg Kg") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
        }
        OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes") }, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
fun AddCropCycleDialog(
    enterprise: EnterpriseEntity,
    onDismiss: () -> Unit,
    onConfirm: (cropName: String, variety: String, field: String, area: Double, areaUnit: String, fertilizer: String, irrigation: String, notes: String) -> Unit
) {
    var cropName by remember { mutableStateOf("") }
    var variety by remember { mutableStateOf("") }
    var field by remember { mutableStateOf(enterprise.locationOrArea.ifBlank { "Block A" }) }
    var area by remember { mutableStateOf("2.0") }
    var areaUnit by remember { mutableStateOf("Acres") }
    var fertilizer by remember { mutableStateOf("DAP / NPK basal") }
    var irrigation by remember { mutableStateOf("Rain-fed") }
    var notes by remember { mutableStateOf("") }

    ShambaModalDialog(
        title = "Start Crop Cycle",
        onDismiss = onDismiss,
        confirmButton = {
            Button(
                onClick = {
                    val a = area.toDoubleOrNull() ?: 0.0
                    if (cropName.isNotBlank() && a > 0) {
                        onConfirm(cropName, variety, field, a, areaUnit.ifBlank { "Acres" }, fertilizer, irrigation, notes)
                    }
                },
                enabled = cropName.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = ShambaGreen800)
            ) { Text("Start Cycle") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    ) {
        OutlinedTextField(value = cropName, onValueChange = { cropName = it }, label = { Text("Crop Name (e.g. Maize, Beans, Coffee) *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = variety, onValueChange = { variety = it }, label = { Text("Variety / Cultivar") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(value = area, onValueChange = { area = it }, label = { Text("Area *") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
            OutlinedTextField(value = areaUnit, onValueChange = { areaUnit = it }, label = { Text("Unit") }, singleLine = true, modifier = Modifier.weight(1f))
        }
        OutlinedTextField(value = field, onValueChange = { field = it }, label = { Text("Field / Garden Location") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = fertilizer, onValueChange = { fertilizer = it }, label = { Text("Fertilizer Plan") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = irrigation, onValueChange = { irrigation = it }, label = { Text("Irrigation Method") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes") }, modifier = Modifier.fillMaxWidth())
    }
}

