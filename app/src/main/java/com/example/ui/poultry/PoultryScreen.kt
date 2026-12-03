package com.example.ui.poultry

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.BirdType
import com.example.data.model.BreedEntity
import com.example.data.model.FarmEntity
import com.example.data.model.MortalityRecordEntity
import com.example.data.model.PoultryBatchEntity
import com.example.ui.components.EmptyStateView
import com.example.ui.components.formatCurrency
import com.example.ui.components.formatNumber
import com.example.ui.theme.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun PoultryScreen(
    currentFarm: FarmEntity?,
    batches: List<PoultryBatchEntity>,
    breeds: List<BreedEntity>,
    mortalityRecords: List<MortalityRecordEntity>,
    onAddBatch: (name: String, breedId: String, breedName: String, type: BirdType, qty: Int, age: Int, house: String, cost: Double, supplier: String, notes: String) -> Unit,
    onRecordMortality: (batch: PoultryBatchEntity, count: Int, age: Int, cause: String, symptoms: String, notes: String) -> Unit,
    onAddCustomBreed: (BreedEntity) -> Unit,
    isAddBatchOpenInitially: Boolean = false,
    isRecordMortalityOpenInitially: Boolean = false,
    onDialogDismissed: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var showAddBatchDialog by remember { mutableStateOf(isAddBatchOpenInitially) }
    var showMortalityDialog by remember { mutableStateOf(isRecordMortalityOpenInitially) }
    var showAddBreedDialog by remember { mutableStateOf(false) }

    LaunchedEffect(isAddBatchOpenInitially, isRecordMortalityOpenInitially) {
        if (isAddBatchOpenInitially) {
            selectedTab = 0
            showAddBatchDialog = true
        }
        if (isRecordMortalityOpenInitially) {
            selectedTab = 2
            showMortalityDialog = true
        }
    }

    val currency = currentFarm?.currency ?: "UGX"

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    when (selectedTab) {
                        0 -> showAddBatchDialog = true
                        1 -> showAddBreedDialog = true
                        2 -> showMortalityDialog = true
                    }
                },
                containerColor = ShambaGreen800,
                contentColor = Color.White,
                shape = CircleShape,
                modifier = Modifier.testTag("poultry_fab")
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add Record")
            }
        }
    ) { paddingValues ->
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Text(
                    text = "Poultry Management",
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Manage your flocks, breeds catalog, and population mortality",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(12.dp))

                TabRow(
                    selectedTabIndex = selectedTab,
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    contentColor = ShambaGreen800,
                    modifier = Modifier.clip(RoundedCornerShape(12.dp))
                ) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        text = { Text("Flocks (${batches.size})", fontWeight = FontWeight.Bold, fontSize = 13.sp) },
                        modifier = Modifier.testTag("tab_batches")
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        text = { Text("Breeds (${breeds.size})", fontWeight = FontWeight.Bold, fontSize = 13.sp) },
                        modifier = Modifier.testTag("tab_breeds")
                    )
                    Tab(
                        selected = selectedTab == 2,
                        onClick = { selectedTab = 2 },
                        text = { Text("Mortality (${mortalityRecords.size})", fontWeight = FontWeight.Bold, fontSize = 13.sp) },
                        modifier = Modifier.testTag("tab_mortality")
                    )
                }
            }

            when (selectedTab) {
                0 -> BatchesTabContent(
                    batches = batches,
                    currency = currency,
                    onOpenAddBatch = { showAddBatchDialog = true }
                )
                1 -> BreedsTabContent(breeds = breeds)
                2 -> MortalityTabContent(
                    mortalityRecords = mortalityRecords,
                    onOpenRecordMortality = { showMortalityDialog = true }
                )
            }
        }

        if (showAddBatchDialog) {
            AddBatchDialog(
                breeds = breeds,
                currency = currency,
                onDismiss = {
                    showAddBatchDialog = false
                    onDialogDismissed()
                },
                onConfirm = { name, breedId, breedName, type, qty, age, house, cost, supplier, notes ->
                    onAddBatch(name, breedId, breedName, type, qty, age, house, cost, supplier, notes)
                    showAddBatchDialog = false
                    onDialogDismissed()
                }
            )
        }

        if (showMortalityDialog) {
            RecordMortalityDialog(
                batches = batches.filter { it.currentQuantity > 0 },
                onDismiss = {
                    showMortalityDialog = false
                    onDialogDismissed()
                },
                onConfirm = { batch, count, age, cause, symptoms, notes ->
                    onRecordMortality(batch, count, age, cause, symptoms, notes)
                    showMortalityDialog = false
                    onDialogDismissed()
                }
            )
        }

        if (showAddBreedDialog) {
            AddBreedDialog(
                onDismiss = { showAddBreedDialog = false },
                onConfirm = { breed ->
                    onAddCustomBreed(breed)
                    showAddBreedDialog = false
                }
            )
        }
    }
}

@Composable
private fun BatchesTabContent(
    batches: List<PoultryBatchEntity>,
    currency: String,
    onOpenAddBatch: () -> Unit
) {
    if (batches.isEmpty()) {
        Box(modifier = Modifier.padding(16.dp)) {
            EmptyStateView(
                title = "No Batches Created",
                description = "Start your poultry register by adding a flock batch (e.g. Day-Old Chicks, Point of Lay Pullets, Broilers).",
                icon = Icons.Default.Pets,
                actionButtonText = "Add Poultry Batch",
                onActionClick = onOpenAddBatch
            )
        }
    } else {
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 84.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(batches, key = { it.id }) { batch ->
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("batch_card_${batch.id}")
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = batch.batchName,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "${batch.breedName} • ${batch.birdType.name}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (batch.currentQuantity > 0) ShambaGreen100 else MaterialTheme.colorScheme.surfaceVariant
                            ) {
                                Text(
                                    text = batch.status.name,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = if (batch.currentQuantity > 0) ShambaGreen900 else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }

                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 12.dp),
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text("Current Population", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    "${formatNumber(batch.currentQuantity)} / ${formatNumber(batch.initialQuantity)}",
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 15.sp,
                                    color = ShambaGreen800
                                )
                            }

                            Column {
                                Text("Housing Pen", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(batch.housingLocation, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                            }

                            Column(horizontalAlignment = Alignment.End) {
                                Text("Acquisition", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(formatCurrency(batch.totalAcquisitionCost, currency), fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                            }
                        }

                        if (batch.notes.isNotBlank()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Notes: ${batch.notes}",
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

@Composable
private fun BreedsTabContent(breeds: List<BreedEntity>) {
    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 84.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = ShambaGreen50),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Info, contentDescription = null, tint = ShambaGreen800)
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "East African Standard Breeds catalog pre-configured with maturity benchmarks & targets.",
                        style = MaterialTheme.typography.bodySmall,
                        color = ShambaGreen900
                    )
                }
            }
        }

        items(breeds, key = { it.id }) { breed ->
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("breed_card_${breed.id}")
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = breed.name,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = breed.category,
                                style = MaterialTheme.typography.bodySmall,
                                color = ShambaGreen800,
                                fontWeight = FontWeight.SemiBold
                            )
                        }

                        if (breed.isEastAfricanStandard) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = HarvestGoldLight
                            ) {
                                Text(
                                    text = "EA Standard",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = Color(0xFF78350F),
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = breed.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        MetricItem("Maturity", "${breed.expectedMaturityWeeks} wks")
                        MetricItem("Target Weight", "${breed.targetWeightKg} kg")
                        MetricItem("Egg Yield", if (breed.expectedEggsPerYear > 0) "${breed.expectedEggsPerYear}/yr" else "N/A (Meat)")
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricItem(label: String, value: String) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
private fun MortalityTabContent(
    mortalityRecords: List<MortalityRecordEntity>,
    onOpenRecordMortality: () -> Unit
) {
    if (mortalityRecords.isEmpty()) {
        Box(modifier = Modifier.padding(16.dp)) {
            EmptyStateView(
                title = "No Mortality Recorded",
                description = "Track mortality incidents to identify disease trends and automatically adjust flock population.",
                icon = Icons.Default.HealthAndSafety,
                actionButtonText = "Record Mortality Incident",
                onActionClick = onOpenRecordMortality
            )
        }
    } else {
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 84.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(mortalityRecords, key = { it.id }) { record ->
                val dateStr = SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date(record.date))
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(StatusError.copy(alpha = 0.12f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "-${record.numberOfBirds}",
                                    fontWeight = FontWeight.Bold,
                                    color = StatusError,
                                    fontSize = 14.sp
                                )
                            }

                            Spacer(modifier = Modifier.width(12.dp))

                            Column {
                                Text(
                                    text = "${record.batchName} (${record.numberOfBirds} birds)",
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Cause: ${record.suspectedCause} • Age: ${record.ageInWeeks} wks",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (record.symptoms.isNotBlank()) {
                                    Text(
                                        text = "Symptoms: ${record.symptoms}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        Text(
                            text = dateStr,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
