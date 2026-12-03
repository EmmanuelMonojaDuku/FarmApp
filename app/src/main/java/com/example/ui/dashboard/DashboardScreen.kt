package com.example.ui.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import com.example.ui.components.formatCurrency
import com.example.ui.components.formatNumber
import com.example.ui.theme.*

@Composable
fun DashboardScreen(
    currentFarm: FarmEntity?,
    currentUser: UserEntity?,
    batches: List<PoultryBatchEntity>,
    totalBirds: Int,
    activeBatchesCount: Int,
    totalMortality: Int,
    pendingVaccinesCount: Int,
    todayEggsCount: Int,
    onNavigateToPoultry: () -> Unit,
    onNavigateToOperations: () -> Unit,
    onNavigateToFinance: () -> Unit,
    onOpenAddBatchDialog: () -> Unit,
    onOpenRecordMortalityDialog: () -> Unit,
    onNavigateToAssistant: () -> Unit = {},
    enterprises: List<EnterpriseEntity> = emptyList(),
    selectedEnterprise: EnterpriseEntity? = null,
    livestockGroups: List<LivestockGroupEntity> = emptyList(),
    cropCycles: List<CropCycleEntity> = emptyList(),
    transactions: List<FinancialTransactionEntity> = emptyList(),
    onSelectEnterprise: (String?) -> Unit = {},
    onNavigateToEnterprises: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val scrollState = rememberScrollState()
    val currency = currentFarm?.currency ?: "UGX"
    val estimatedFlockValue = batches.sumOf { it.currentQuantity * it.costPerBird }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(16.dp)
    ) {
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = ShambaGreen800),
            elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Habari, ${currentUser?.fullName?.split(" ")?.firstOrNull() ?: "Farmer"}!",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                            color = Color.White
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "${currentFarm?.name ?: "ShambaHub"} • ${currentFarm?.district ?: "Uganda"}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = ShambaGreen100
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.2f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Default.Agriculture,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = ShambaGreen900.copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Flag, contentDescription = null, tint = HarvestGold, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Goal: ${currentFarm?.productionGoal?.ifBlank { "Commercial Poultry Production" } ?: "Commercial Poultry Production"}",
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                            color = Color.White
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        if (enterprises.isNotEmpty()) {
            EnterpriseSwitcherBar(
                enterprises = enterprises,
                selectedEnterprise = selectedEnterprise,
                onSelectEnterprise = onSelectEnterprise,
                onManageEnterprises = onNavigateToEnterprises
            )
            Spacer(modifier = Modifier.height(14.dp))
        }

        Text(
            text = selectedEnterprise?.let { "${it.name} Overview" } ?: "Consolidated Farm Overview",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface
        )

        Spacer(modifier = Modifier.height(12.dp))

        when (selectedEnterprise?.category) {
            EnterpriseCategory.PIGS,
            EnterpriseCategory.CATTLE,
            EnterpriseCategory.GOATS,
            EnterpriseCategory.SHEEP,
            EnterpriseCategory.OTHER_LIVESTOCK -> {
                LivestockEnterpriseDashboardSection(
                    enterprise = selectedEnterprise,
                    livestockGroups = livestockGroups,
                    transactions = transactions,
                    currency = currency,
                    onManageEnterprises = onNavigateToEnterprises
                )
            }

            EnterpriseCategory.CROP_PRODUCTION -> {
                CropEnterpriseDashboardSection(
                    enterprise = selectedEnterprise,
                    cropCycles = cropCycles,
                    transactions = transactions,
                    currency = currency,
                    onManageEnterprises = onNavigateToEnterprises
                )
            }

            else -> {
                if (selectedEnterprise == null && enterprises.size > 1) {
                    ConsolidatedEnterpriseOverviewSection(
                        enterprises = enterprises,
                        batches = batches,
                        livestockGroups = livestockGroups,
                        cropCycles = cropCycles,
                        transactions = transactions,
                        currency = currency,
                        onSelectEnterprise = { id -> onSelectEnterprise(id) },
                        onManageEnterprises = onNavigateToEnterprises
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ShambaStatCard(
                        title = "Total Birds",
                        value = formatNumber(totalBirds),
                        icon = Icons.Default.Pets,
                        accentColor = ShambaGreen700,
                        subtitle = "$activeBatchesCount Active ${if (activeBatchesCount == 1) "Batch" else "Batches"}",
                        modifier = Modifier.weight(1f),
                        onClick = onNavigateToPoultry
                    )

                    ShambaStatCard(
                        title = "Total Mortality",
                        value = formatNumber(totalMortality),
                        icon = Icons.Default.WarningAmber,
                        accentColor = if (totalMortality > 0) StatusError else StatusSuccess,
                        subtitle = if (totalBirds + totalMortality > 0) {
                            "Rate: ${"%.1f".format((totalMortality.toFloat() / (totalBirds + totalMortality)) * 100)}%"
                        } else "0% Rate",
                        modifier = Modifier.weight(1f),
                        onClick = onOpenRecordMortalityDialog
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ShambaStatCard(
                        title = "Flock Stock Value",
                        value = formatCurrency(estimatedFlockValue, currency),
                        icon = Icons.Default.AccountBalanceWallet,
                        accentColor = HarvestGold,
                        subtitle = "Acquisition basis",
                        modifier = Modifier.weight(1f),
                        onClick = onNavigateToFinance
                    )

                    ShambaStatCard(
                        title = "Vaccination Tasks",
                        value = if (pendingVaccinesCount > 0) "$pendingVaccinesCount Pending" else "All Done",
                        icon = Icons.Default.MedicalServices,
                        accentColor = if (pendingVaccinesCount > 0) StatusInfo else StatusSuccess,
                        subtitle = "Eggs logged: ${formatNumber(todayEggsCount)}",
                        modifier = Modifier.weight(1f),
                        onClick = onNavigateToOperations
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        Text(
            text = "Quick Actions",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface
        )

        Spacer(modifier = Modifier.height(12.dp))

        val showPoultrySections = selectedEnterprise == null ||
            selectedEnterprise.category == EnterpriseCategory.POULTRY ||
            selectedEnterprise.category == EnterpriseCategory.MIXED_AGRICULTURE

        if (showPoultrySections) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onOpenAddBatchDialog,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ShambaGreen800),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("quick_add_batch_button")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("New Batch", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }

                OutlinedButton(
                    onClick = onOpenRecordMortalityDialog,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("quick_record_mortality_button")
                ) {
                    Icon(Icons.Default.RemoveCircleOutline, contentDescription = null, modifier = Modifier.size(18.dp), tint = StatusError)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Log Mortality", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        } else if (selectedEnterprise != null) {
            Button(
                onClick = onNavigateToEnterprises,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = ShambaGreen800),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Icon(Icons.Default.EditNote, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Manage ${selectedEnterprise.category.displayName} Records", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            FilledTonalButton(
                onClick = onNavigateToAssistant,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = ShambaGreen100,
                    contentColor = ShambaGreen900
                ),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("quick_ask_ai_button")
            ) {
                Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Ask ShambaAI", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }

            FilledTonalButton(
                onClick = onNavigateToFinance,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = HarvestGoldLight,
                    contentColor = Color(0xFF78350F)
                ),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("quick_sales_forecast_button")
            ) {
                Icon(Icons.Default.AutoGraph, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Sales Forecast", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
        }

        if (showPoultrySections) {
            Spacer(modifier = Modifier.height(24.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Active Poultry Batches",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )

                TextButton(onClick = onNavigateToPoultry) {
                    Text("View All", color = ShambaGreen800, fontWeight = FontWeight.Bold)
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            if (batches.isEmpty()) {
                EmptyStateView(
                    title = "No Poultry Batches Yet",
                    description = "Register your first flock of chicks, layers, or broilers to begin tracking population and growth.",
                    icon = Icons.Default.Pets,
                    actionButtonText = "Add First Batch",
                    onActionClick = onOpenAddBatchDialog
                )
            } else {
                batches.take(3).forEach { batch ->
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                            .clickable { onNavigateToPoultry() }
                            .testTag("dashboard_batch_card_${batch.id}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = batch.batchName,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "${batch.breedName} • ${batch.housingLocation}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "${formatNumber(batch.currentQuantity)} birds",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                    color = ShambaGreen800
                                )
                                Text(
                                    text = "Init: ${formatNumber(batch.initialQuantity)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = HarvestGoldLight.copy(alpha = 0.55f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.Top
            ) {
                Icon(
                    Icons.Default.Lightbulb,
                    contentDescription = null,
                    tint = HarvestGold,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = "ShambaHub Agronomy Tip",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = Color(0xFF78350F)
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Maintain clean drinkers daily and ensure brooder temperatures remain between 32°C–35°C for day-old chicks in East African humid climates.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF451A03)
                    )
                }
            }
        }
    }
}
