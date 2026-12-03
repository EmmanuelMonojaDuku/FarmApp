package com.example.ui.dashboard

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
fun EnterpriseSwitcherBar(
    enterprises: List<EnterpriseEntity>,
    selectedEnterprise: EnterpriseEntity?,
    onSelectEnterprise: (String?) -> Unit,
    onManageEnterprises: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Enterprise Scope",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            TextButton(
                onClick = onManageEnterprises,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                modifier = Modifier.testTag("manage_enterprises_button")
            ) {
                Icon(Icons.Default.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Farms & Enterprises", fontWeight = FontWeight.Bold, fontSize = 12.sp)
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = selectedEnterprise == null,
                onClick = { onSelectEnterprise(null) },
                label = { Text("All Enterprises", fontSize = 12.sp, fontWeight = FontWeight.SemiBold) },
                modifier = Modifier.testTag("enterprise_chip_all")
            )
            enterprises.forEach { ent ->
                FilterChip(
                    selected = selectedEnterprise?.id == ent.id,
                    onClick = { onSelectEnterprise(ent.id) },
                    label = { Text("${ent.name} (${ent.category.displayName})", fontSize = 12.sp) },
                    modifier = Modifier.testTag("enterprise_chip_${ent.id}")
                )
            }
        }
    }
}

@Composable
fun ConsolidatedEnterpriseOverviewSection(
    enterprises: List<EnterpriseEntity>,
    batches: List<PoultryBatchEntity>,
    livestockGroups: List<LivestockGroupEntity>,
    cropCycles: List<CropCycleEntity>,
    transactions: List<FinancialTransactionEntity>,
    currency: String,
    onSelectEnterprise: (String) -> Unit,
    onManageEnterprises: () -> Unit
) {
    val totalBirds = batches.filter { it.status == BatchStatus.ACTIVE }.sumOf { it.currentQuantity }
    val totalLivestock = livestockGroups.sumOf { it.currentCount }
    val totalCropAcres = cropCycles.sumOf { it.cultivatedArea }
    val netProfit = transactions.sumOf { if (it.type == TransactionType.INCOME) it.amount else -it.amount }

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        ShambaStatCard(
            title = "Active Enterprises",
            value = formatNumber(enterprises.size),
            icon = Icons.Default.Category,
            accentColor = ShambaGreen700,
            subtitle = "${formatNumber(totalBirds)} birds • $totalLivestock livestock",
            modifier = Modifier.weight(1f),
            onClick = onManageEnterprises
        )
        ShambaStatCard(
            title = "Cultivated Area",
            value = "${"%.1f".format(totalCropAcres)} ac",
            icon = Icons.Default.Grass,
            accentColor = EarthBrown,
            subtitle = "${cropCycles.size} active crop cycles",
            modifier = Modifier.weight(1f),
            onClick = onManageEnterprises
        )
    }

    Spacer(modifier = Modifier.height(12.dp))

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Farm Enterprise Breakdown", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                Text(
                    text = "Net: ${formatCurrency(netProfit, currency)}",
                    fontWeight = FontWeight.Bold,
                    color = if (netProfit >= 0) StatusSuccess else StatusError,
                    style = MaterialTheme.typography.labelMedium
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            enterprises.forEach { ent ->
                val entTx = transactions.filter { it.enterpriseId == ent.id }
                val entProfit = entTx.sumOf { if (it.type == TransactionType.INCOME) it.amount else -it.amount }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectEnterprise(ent.id) }
                        .padding(vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(ent.name, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        Text(ent.category.displayName, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(
                        text = formatCurrency(entProfit, currency),
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                        color = if (entProfit >= 0) ShambaGreen800 else StatusError
                    )
                }
            }
        }
    }
}

@Composable
fun LivestockEnterpriseDashboardSection(
    enterprise: EnterpriseEntity,
    livestockGroups: List<LivestockGroupEntity>,
    transactions: List<FinancialTransactionEntity>,
    currency: String,
    onManageEnterprises: () -> Unit
) {
    val entGroups = livestockGroups.filter { it.enterpriseId == enterprise.id }
    val totalAnimals = entGroups.sumOf { it.currentCount }
    val breedingCount = entGroups.sumOf { it.breedingCount }
    val offspringCount = entGroups.sumOf { it.offspringCount }
    val feedUsed = entGroups.sumOf { it.feedConsumedKg }
    val entTx = transactions.filter { it.enterpriseId == enterprise.id }
    val entNet = entTx.sumOf { if (it.type == TransactionType.INCOME) it.amount else -it.amount }

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        ShambaStatCard(
            title = "Total ${enterprise.category.displayName}",
            value = formatNumber(totalAnimals),
            icon = Icons.Default.Pets,
            accentColor = ShambaGreen700,
            subtitle = "$breedingCount breeding • $offspringCount offspring",
            modifier = Modifier.weight(1f),
            onClick = onManageEnterprises
        )
        ShambaStatCard(
            title = "Feed & Net",
            value = "${"%.0f".format(feedUsed)} kg",
            icon = Icons.Default.Inventory2,
            accentColor = EarthBrown,
            subtitle = "Net: ${formatCurrency(entNet, currency)}",
            modifier = Modifier.weight(1f),
            onClick = onManageEnterprises
        )
    }

    Spacer(modifier = Modifier.height(14.dp))

    if (entGroups.isEmpty()) {
        EmptyStateView(
            title = "No ${enterprise.category.displayName} Herds Yet",
            description = "Add animal groups, breeding stock, and pens under ${enterprise.name}.",
            icon = Icons.Default.Pets,
            actionButtonText = "Manage ${enterprise.category.displayName}",
            onActionClick = onManageEnterprises
        )
    } else {
        entGroups.forEach { group ->
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
                    .clickable { onManageEnterprises() }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(group.name, fontWeight = FontWeight.Bold)
                        Text("${group.categoryLabel} • ${group.housingArea}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text("${group.currentCount} head", fontWeight = FontWeight.ExtraBold, color = ShambaGreen800)
                }
            }
        }
    }
}

@Composable
fun CropEnterpriseDashboardSection(
    enterprise: EnterpriseEntity,
    cropCycles: List<CropCycleEntity>,
    transactions: List<FinancialTransactionEntity>,
    currency: String,
    onManageEnterprises: () -> Unit
) {
    val entCrops = cropCycles.filter { it.enterpriseId == enterprise.id }
    val activeCount = entCrops.count { it.status != CropStatus.HARVESTED && it.status != CropStatus.FAILED }
    val totalArea = entCrops.sumOf { it.cultivatedArea }
    val harvestedKg = entCrops.sumOf { it.harvestedQuantityKg }
    val entTx = transactions.filter { it.enterpriseId == enterprise.id }
    val entNet = entTx.sumOf { if (it.type == TransactionType.INCOME) it.amount else -it.amount }

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        ShambaStatCard(
            title = "Active Crop Cycles",
            value = formatNumber(activeCount),
            icon = Icons.Default.Grass,
            accentColor = ShambaGreen700,
            subtitle = "${"%.1f".format(totalArea)} acres cultivated",
            modifier = Modifier.weight(1f),
            onClick = onManageEnterprises
        )
        ShambaStatCard(
            title = "Harvest Yield",
            value = "${"%.0f".format(harvestedKg)} kg",
            icon = Icons.Default.Agriculture,
            accentColor = HarvestGold,
            subtitle = "Net: ${formatCurrency(entNet, currency)}",
            modifier = Modifier.weight(1f),
            onClick = onManageEnterprises
        )
    }

    Spacer(modifier = Modifier.height(14.dp))

    if (entCrops.isEmpty()) {
        EmptyStateView(
            title = "No Crop Cycles Yet",
            description = "Record planted acreage, fertilizer, irrigation, and harvest output for ${enterprise.name}.",
            icon = Icons.Default.Grass,
            actionButtonText = "Start Crop Cycle",
            onActionClick = onManageEnterprises
        )
    } else {
        entCrops.forEach { cycle ->
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
                    .clickable { onManageEnterprises() }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${cycle.cropName} (${cycle.variety.ifBlank { cycle.status.name }})", fontWeight = FontWeight.Bold)
                        Text("${cycle.fieldLocation} • ${cycle.fertilizerApplied}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text("${cycle.cultivatedArea} ${cycle.areaUnit}", fontWeight = FontWeight.ExtraBold, color = ShambaGreen800)
                }
            }
        }
    }
}
