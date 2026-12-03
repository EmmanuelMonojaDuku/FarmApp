package com.example.ui.poultry

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.BirdType
import com.example.data.model.BreedEntity
import com.example.data.model.PoultryBatchEntity
import com.example.ui.theme.ShambaGreen800
import com.example.ui.theme.StatusError

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddBatchDialog(
    breeds: List<BreedEntity>,
    currency: String,
    onDismiss: () -> Unit,
    onConfirm: (name: String, breedId: String, breedName: String, type: BirdType, qty: Int, age: Int, house: String, cost: Double, supplier: String, notes: String) -> Unit
) {
    var batchName by remember { mutableStateOf("") }
    var selectedBreed by remember(breeds) { mutableStateOf(breeds.firstOrNull()) }
    var selectedBirdType by remember { mutableStateOf(BirdType.LAYERS) }
    var quantity by remember { mutableStateOf("200") }
    var ageInWeeks by remember { mutableStateOf("1") }
    var housingLocation by remember { mutableStateOf("Pen 1") }
    var costPerBird by remember { mutableStateOf(if (currency == "USD") "1.2" else "3500") }
    var supplier by remember { mutableStateOf("Certified Hatchery") }
    var notes by remember { mutableStateOf("") }

    var expandedBreed by remember { mutableStateOf(false) }
    var expandedType by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add New Poultry Batch", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = batchName,
                    onValueChange = { batchName = it },
                    label = { Text("Batch Name *") },
                    placeholder = { Text("e.g. Kuroiler Brood A") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("add_batch_name_input")
                )

                ExposedDropdownMenuBox(
                    expanded = expandedBreed,
                    onExpandedChange = { expandedBreed = !expandedBreed }
                ) {
                    OutlinedTextField(
                        value = selectedBreed?.name ?: "ISA Brown",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Breed *") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expandedBreed) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                    )
                    ExposedDropdownMenu(
                        expanded = expandedBreed,
                        onDismissRequest = { expandedBreed = false }
                    ) {
                        breeds.forEach { breed ->
                            DropdownMenuItem(
                                text = { Text("${breed.name} (${breed.category})") },
                                onClick = {
                                    selectedBreed = breed
                                    if (batchName.isBlank()) {
                                        batchName = "${breed.name} Flock"
                                    }
                                    expandedBreed = false
                                }
                            )
                        }
                    }
                }

                ExposedDropdownMenuBox(
                    expanded = expandedType,
                    onExpandedChange = { expandedType = !expandedType }
                ) {
                    OutlinedTextField(
                        value = selectedBirdType.name,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Bird Category *") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expandedType) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                    )
                    ExposedDropdownMenu(
                        expanded = expandedType,
                        onDismissRequest = { expandedType = false }
                    ) {
                        BirdType.entries.forEach { type ->
                            DropdownMenuItem(
                                text = { Text(type.name) },
                                onClick = {
                                    selectedBirdType = type
                                    expandedType = false
                                }
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = quantity,
                        onValueChange = { quantity = it },
                        label = { Text("Quantity *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("add_batch_qty_input")
                    )

                    OutlinedTextField(
                        value = ageInWeeks,
                        onValueChange = { ageInWeeks = it },
                        label = { Text("Age (Wks)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = costPerBird,
                        onValueChange = { costPerBird = it },
                        label = { Text("Cost/Bird ($currency)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )

                    OutlinedTextField(
                        value = housingLocation,
                        onValueChange = { housingLocation = it },
                        label = { Text("Housing / Pen") },
                        modifier = Modifier.weight(1f)
                    )
                }

                OutlinedTextField(
                    value = supplier,
                    onValueChange = { supplier = it },
                    label = { Text("Supplier / Hatchery") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes / Observations") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val qty = (quantity.toIntOrNull() ?: 100).coerceAtLeast(1)
                    val age = (ageInWeeks.toIntOrNull() ?: 1).coerceAtLeast(0)
                    val cost = (costPerBird.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0)
                    val breedId = selectedBreed?.id ?: "breed_isa_brown"
                    val breedName = selectedBreed?.name ?: "ISA Brown"
                    val name = if (batchName.isBlank()) "$breedName Batch" else batchName.trim()

                    onConfirm(name, breedId, breedName, selectedBirdType, qty, age, housingLocation.trim(), cost, supplier.trim(), notes.trim())
                },
                colors = ButtonDefaults.buttonColors(containerColor = ShambaGreen800),
                modifier = Modifier.testTag("submit_add_batch_button")
            ) {
                Text("Create Batch")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecordMortalityDialog(
    batches: List<PoultryBatchEntity>,
    onDismiss: () -> Unit,
    onConfirm: (batch: PoultryBatchEntity, count: Int, age: Int, cause: String, symptoms: String, notes: String) -> Unit
) {
    var selectedBatch by remember(batches) { mutableStateOf(batches.firstOrNull()) }
    var countText by remember { mutableStateOf("1") }
    var cause by remember { mutableStateOf("Heat Stress / Dehydration") }
    var symptoms by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }

    var expandedBatch by remember { mutableStateOf(false) }
    var expandedCause by remember { mutableStateOf(false) }

    val commonCauses = listOf(
        "Coccidiosis",
        "Heat Stress / Dehydration",
        "Newcastle Disease (ND)",
        "Gumboro (IBD)",
        "Fowl Pox",
        "Predator / Trauma",
        "Suffocation / Crushing",
        "Unknown / Natural"
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Record Flock Mortality", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (batches.isEmpty()) {
                    Text(
                        text = "No active batches with remaining birds found. Add a batch first.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = StatusError
                    )
                } else {
                    Text(
                        text = "Recording mortality automatically deducts from the active bird count.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    ExposedDropdownMenuBox(
                        expanded = expandedBatch,
                        onExpandedChange = { expandedBatch = !expandedBatch }
                    ) {
                        OutlinedTextField(
                            value = selectedBatch?.let { "${it.batchName} (${it.currentQuantity} birds)" } ?: "Select Batch",
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Poultry Batch *") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expandedBatch) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                        )
                        ExposedDropdownMenu(
                            expanded = expandedBatch,
                            onDismissRequest = { expandedBatch = false }
                        ) {
                            batches.forEach { batch ->
                                DropdownMenuItem(
                                    text = { Text("${batch.batchName} (${batch.currentQuantity} birds)") },
                                    onClick = {
                                        selectedBatch = batch
                                        expandedBatch = false
                                    }
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = countText,
                        onValueChange = { countText = it },
                        label = { Text("Number of Dead Birds *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("mortality_count_input")
                    )

                    ExposedDropdownMenuBox(
                        expanded = expandedCause,
                        onExpandedChange = { expandedCause = !expandedCause }
                    ) {
                        OutlinedTextField(
                            value = cause,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Suspected Cause *") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expandedCause) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                        )
                        ExposedDropdownMenu(
                            expanded = expandedCause,
                            onDismissRequest = { expandedCause = false }
                        ) {
                            commonCauses.forEach { item ->
                                DropdownMenuItem(
                                    text = { Text(item) },
                                    onClick = {
                                        cause = item
                                        expandedCause = false
                                    }
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = symptoms,
                        onValueChange = { symptoms = it },
                        label = { Text("Observed Symptoms") },
                        placeholder = { Text("e.g. Ruffled feathers, lethargy") },
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("Action taken / Notes") },
                        placeholder = { Text("e.g. Isolated pen, sanitized drinkers") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            if (batches.isNotEmpty()) {
                Button(
                    onClick = {
                        val count = countText.toIntOrNull() ?: 1
                        val batch = selectedBatch
                        if (batch != null && count > 0) {
                            onConfirm(batch, count, batch.ageInWeeksAtAcquisition, cause, symptoms.trim(), notes.trim())
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = StatusError),
                    modifier = Modifier.testTag("submit_mortality_button")
                ) {
                    Text("Log Mortality")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun AddBreedDialog(
    onDismiss: () -> Unit,
    onConfirm: (BreedEntity) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Dual Purpose") }
    var description by remember { mutableStateOf("") }
    var maturityWeeks by remember { mutableStateOf("18") }
    var targetWeight by remember { mutableStateOf("2.5") }
    var expectedEggs by remember { mutableStateOf("180") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Breed to Catalog", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Breed Name *") },
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = category,
                    onValueChange = { category = it },
                    label = { Text("Category (Layer, Broiler, Dual)") },
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Description & Performance") },
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = maturityWeeks,
                        onValueChange = { maturityWeeks = it },
                        label = { Text("Maturity (Wks)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )

                    OutlinedTextField(
                        value = targetWeight,
                        onValueChange = { targetWeight = it },
                        label = { Text("Weight (Kg)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                }

                OutlinedTextField(
                    value = expectedEggs,
                    onValueChange = { expectedEggs = it },
                    label = { Text("Expected Eggs / Year") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.isNotBlank()) {
                        onConfirm(
                            BreedEntity(
                                name = name.trim(),
                                category = category.trim(),
                                description = description.trim().ifBlank { "Custom farm breed profile." },
                                expectedMaturityWeeks = maturityWeeks.toIntOrNull() ?: 18,
                                targetWeightKg = targetWeight.toDoubleOrNull() ?: 2.5,
                                expectedEggsPerYear = expectedEggs.toIntOrNull() ?: 0,
                                isEastAfricanStandard = false,
                                isCustom = true
                            )
                        )
                    }
                },
                enabled = name.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = ShambaGreen800)
            ) {
                Text("Save Breed")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
