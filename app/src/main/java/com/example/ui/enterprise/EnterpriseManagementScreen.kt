package com.example.ui.enterprise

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
import androidx.compose.runtime.*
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
import com.example.ui.components.formatNumber
import com.example.ui.theme.*

@Composable
fun EnterpriseManagementScreen(
    currentFarm: FarmEntity?,
    allAuthorizedFarms: List<FarmEntity>,
    archivedFarms: List<FarmEntity>,
    enterprises: List<EnterpriseEntity>,
    allEnterprises: List<EnterpriseEntity>,
    selectedEnterprise: EnterpriseEntity?,
    livestockGroups: List<LivestockGroupEntity>,
    cropCycles: List<CropCycleEntity>,
    allPlatformLivestock: List<LivestockGroupEntity>,
    allPlatformCrops: List<CropCycleEntity>,
    totalActiveBirds: Int,
    onSelectEnterprise: (String?) -> Unit,
    onOpenEnterpriseDashboard: (String) -> Unit,
    onCreateEnterprise: (name: String, category: EnterpriseCategory, description: String, locationOrArea: String, managerName: String) -> Unit,
    onToggleEnterpriseStatus: (EnterpriseEntity) -> Unit,
    onArchiveEnterprise: (EnterpriseEntity) -> Unit,
    onEditFarm: (name: String, district: String, location: String, size: Double, sizeUnit: String, ownership: String, manager: String, goal: String, currency: String) -> Unit,
    onSelectFarm: (FarmEntity) -> Unit,
    onAddNewFarm: () -> Unit,
    onRestoreFarm: (FarmEntity) -> Unit,
    onAddLivestockGroup: (enterpriseId: String, name: String, species: EnterpriseCategory, categoryLabel: String, count: Int, breedingCount: Int, housing: String, avgWeight: Double, notes: String) -> Unit,
    onLogLivestockUpdate: (LivestockGroupEntity, addedOffspring: Int, soldOrLost: Int, addedFeedKg: Double, healthNote: String?) -> Unit,
    onAddCropCycle: (enterpriseId: String, cropName: String, variety: String, field: String, area: Double, areaUnit: String, fertilizer: String, irrigation: String, notes: String) -> Unit,
    onUpdateCropCycle: (CropCycleEntity, fertilizer: String?, irrigation: String?, pestNote: String?, addedHarvestKg: Double, status: CropStatus?) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var showAddEnterpriseDialog by remember { mutableStateOf(false) }
    var showEditFarmDialog by remember { mutableStateOf(false) }
    var enterpriseForLivestock by remember { mutableStateOf<EnterpriseEntity?>(null) }
    var enterpriseForCrop by remember { mutableStateOf<EnterpriseEntity?>(null) }
    var enterpriseToArchive by remember { mutableStateOf<EnterpriseEntity?>(null) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        Text(
            text = "Farms & Enterprises",
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = "Manage multi-enterprise operations, farm profiles, livestock herds, and crops",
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
                text = { Text("Enterprises (${enterprises.size})", fontWeight = FontWeight.Bold, fontSize = 12.sp) },
                modifier = Modifier.testTag("tab_enterprises_list")
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text("Farms (${allAuthorizedFarms.size})", fontWeight = FontWeight.Bold, fontSize = 12.sp) },
                modifier = Modifier.testTag("tab_farms_portfolio")
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        if (selectedTab == 0) {
            EnterprisesSection(
                currentFarm = currentFarm,
                enterprises = enterprises,
                selectedEnterprise = selectedEnterprise,
                livestockGroups = livestockGroups,
                cropCycles = cropCycles,
                onSelectEnterprise = onSelectEnterprise,
                onOpenEnterpriseDashboard = onOpenEnterpriseDashboard,
                onOpenAddEnterprise = { showAddEnterpriseDialog = true },
                onToggleStatus = onToggleEnterpriseStatus,
                onRequestArchive = { enterpriseToArchive = it },
                onOpenAddLivestock = { enterpriseForLivestock = it },
                onLogLivestockUpdate = onLogLivestockUpdate,
                onOpenAddCrop = { enterpriseForCrop = it },
                onUpdateCropCycle = onUpdateCropCycle
            )
        } else {
            MultiFarmPortfolioSection(
                currentFarm = currentFarm,
                allAuthorizedFarms = allAuthorizedFarms,
                archivedFarms = archivedFarms,
                allEnterprises = allEnterprises,
                allPlatformLivestock = allPlatformLivestock,
                allPlatformCrops = allPlatformCrops,
                totalActiveBirds = totalActiveBirds,
                onOpenEditFarm = { showEditFarmDialog = true },
                onSelectFarm = onSelectFarm,
                onAddNewFarm = onAddNewFarm,
                onRestoreFarm = onRestoreFarm
            )
        }
    }

    if (showAddEnterpriseDialog) {
        AddEnterpriseDialog(
            onDismiss = { showAddEnterpriseDialog = false },
            onConfirm = { name, cat, desc, loc, mgr ->
                onCreateEnterprise(name, cat, desc, loc, mgr)
                showAddEnterpriseDialog = false
            }
        )
    }

    if (showEditFarmDialog && currentFarm != null) {
        EditFarmDialog(
            farm = currentFarm,
            onDismiss = { showEditFarmDialog = false },
            onConfirm = { n, d, l, s, u, o, m, g, c ->
                onEditFarm(n, d, l, s, u, o, m, g, c)
                showEditFarmDialog = false
            }
        )
    }

    enterpriseForLivestock?.let { ent ->
        AddLivestockGroupDialog(
            enterprise = ent,
            onDismiss = { enterpriseForLivestock = null },
            onConfirm = { name, cat, count, breeding, house, weight, notes ->
                onAddLivestockGroup(ent.id, name, ent.category, cat, count, breeding, house, weight, notes)
                enterpriseForLivestock = null
            }
        )
    }

    enterpriseForCrop?.let { ent ->
        AddCropCycleDialog(
            enterprise = ent,
            onDismiss = { enterpriseForCrop = null },
            onConfirm = { cropName, variety, field, area, unit, fert, irr, notes ->
                onAddCropCycle(ent.id, cropName, variety, field, area, unit, fert, irr, notes)
                enterpriseForCrop = null
            }
        )
    }

    enterpriseToArchive?.let { ent ->
        AlertDialog(
            onDismissRequest = { enterpriseToArchive = null },
            title = { Text("Archive Enterprise?", fontWeight = FontWeight.Bold) },
            text = { Text("Archive '${ent.name}'? Historical records remain preserved in the database.") },
            confirmButton = {
                Button(
                    onClick = {
                        onArchiveEnterprise(ent)
                        enterpriseToArchive = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = StatusError)
                ) { Text("Archive") }
            },
            dismissButton = { TextButton(onClick = { enterpriseToArchive = null }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun EnterprisesSection(
    currentFarm: FarmEntity?,
    enterprises: List<EnterpriseEntity>,
    selectedEnterprise: EnterpriseEntity?,
    livestockGroups: List<LivestockGroupEntity>,
    cropCycles: List<CropCycleEntity>,
    onSelectEnterprise: (String?) -> Unit,
    onOpenEnterpriseDashboard: (String) -> Unit,
    onOpenAddEnterprise: () -> Unit,
    onToggleStatus: (EnterpriseEntity) -> Unit,
    onRequestArchive: (EnterpriseEntity) -> Unit,
    onOpenAddLivestock: (EnterpriseEntity) -> Unit,
    onLogLivestockUpdate: (LivestockGroupEntity, Int, Int, Double, String?) -> Unit,
    onOpenAddCrop: (EnterpriseEntity) -> Unit,
    onUpdateCropCycle: (CropCycleEntity, String?, String?, String?, Double, CropStatus?) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "${currentFarm?.name ?: "Active Farm"} Units",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
        )
        Button(
            onClick = onOpenAddEnterprise,
            shape = RoundedCornerShape(10.dp),
            colors = ButtonDefaults.buttonColors(containerColor = ShambaGreen800),
            modifier = Modifier.testTag("add_enterprise_button")
        ) {
            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text("Add Enterprise", fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
    }

    Spacer(modifier = Modifier.height(12.dp))

    if (enterprises.isEmpty()) {
        EmptyStateView(
            title = "No Enterprises Registered",
            description = "Register poultry, piggery, cattle, goats, sheep, or crop units under this farm.",
            icon = Icons.Default.Category,
            actionButtonText = "Add First Enterprise",
            onActionClick = onOpenAddEnterprise
        )
    } else {
        enterprises.forEach { ent ->
            val isSelected = selectedEnterprise?.id == ent.id
            val entLivestock = livestockGroups.filter { it.enterpriseId == ent.id }
            val entCrops = cropCycles.filter { it.enterpriseId == ent.id }

            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (isSelected) ShambaGreen50 else MaterialTheme.colorScheme.surface
                ),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 5.dp)
                    .clickable { onSelectEnterprise(if (isSelected) null else ent.id) }
                    .testTag("enterprise_card_${ent.id}")
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(ent.name, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                            Text(
                                "${ent.category.displayName} • ${ent.locationOrArea.ifBlank { "Farm Block" }}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (ent.status == EnterpriseStatus.ACTIVE) ShambaGreen100 else HarvestGoldLight
                        ) {
                            Text(
                                ent.status.name,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (ent.status == EnterpriseStatus.ACTIVE) ShambaGreen900 else Color(0xFF78350F),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    if (ent.description.isNotBlank()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(ent.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { onOpenEnterpriseDashboard(ent.id) },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            shape = RoundedCornerShape(8.dp)
                        ) { Text("Dashboard", fontSize = 11.sp) }

                        if (ent.category in listOf(
                                EnterpriseCategory.PIGS,
                                EnterpriseCategory.CATTLE,
                                EnterpriseCategory.GOATS,
                                EnterpriseCategory.SHEEP,
                                EnterpriseCategory.OTHER_LIVESTOCK,
                                EnterpriseCategory.MIXED_AGRICULTURE
                            )
                        ) {
                            OutlinedButton(
                                onClick = { onOpenAddLivestock(ent) },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                shape = RoundedCornerShape(8.dp)
                            ) { Text("+ Herd (${entLivestock.sumOf { it.currentCount }})", fontSize = 11.sp) }
                        }

                        if (ent.category == EnterpriseCategory.CROP_PRODUCTION || ent.category == EnterpriseCategory.MIXED_AGRICULTURE) {
                            OutlinedButton(
                                onClick = { onOpenAddCrop(ent) },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                shape = RoundedCornerShape(8.dp)
                            ) { Text("+ Crop (${entCrops.size})", fontSize = 11.sp) }
                        }

                        Spacer(modifier = Modifier.weight(1f))
                        IconButton(onClick = { onToggleStatus(ent) }, modifier = Modifier.size(32.dp)) {
                            Icon(
                                if (ent.status == EnterpriseStatus.ACTIVE) Icons.Default.PauseCircle else Icons.Default.PlayCircle,
                                contentDescription = "Toggle Enterprise Status",
                                tint = ShambaGreen800,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        IconButton(onClick = { onRequestArchive(ent) }, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Default.Archive, contentDescription = "Archive Enterprise", tint = StatusError, modifier = Modifier.size(18.dp))
                        }
                    }

                    if (entLivestock.isNotEmpty()) {
                        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                        entLivestock.forEach { group ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${group.name} (${group.currentCount} head)", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                    Text(
                                        "${group.categoryLabel} • Feed: ${"%.0f".format(group.feedConsumedKg)}kg • ${group.healthStatus}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    TextButton(onClick = { onLogLivestockUpdate(group, 1, 0, 0.0, null) }) { Text("+1 Birth", fontSize = 11.sp) }
                                    TextButton(onClick = { onLogLivestockUpdate(group, 0, 0, 25.0, null) }) { Text("+25kg Feed", fontSize = 11.sp) }
                                }
                            }
                        }
                    }

                    if (entCrops.isNotEmpty()) {
                        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                        entCrops.forEach { cycle ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${cycle.cropName} (${cycle.cultivatedArea} ${cycle.areaUnit})", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                    Text(
                                        "Status: ${cycle.status.name} • Harvested: ${"%.0f".format(cycle.harvestedQuantityKg)}kg",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                TextButton(onClick = { onUpdateCropCycle(cycle, null, null, null, 50.0, null) }) {
                                    Text("+50kg Harvest", fontSize = 11.sp)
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
private fun MultiFarmPortfolioSection(
    currentFarm: FarmEntity?,
    allAuthorizedFarms: List<FarmEntity>,
    archivedFarms: List<FarmEntity>,
    allEnterprises: List<EnterpriseEntity>,
    allPlatformLivestock: List<LivestockGroupEntity>,
    allPlatformCrops: List<CropCycleEntity>,
    totalActiveBirds: Int,
    onOpenEditFarm: () -> Unit,
    onSelectFarm: (FarmEntity) -> Unit,
    onAddNewFarm: () -> Unit,
    onRestoreFarm: (FarmEntity) -> Unit
) {
    val totalAcres = allAuthorizedFarms.sumOf { it.farmSize }
    val totalOtherLivestock = allPlatformLivestock.sumOf { it.currentCount }

    Text("Consolidated Multi-Farm Overview", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
    Spacer(modifier = Modifier.height(10.dp))

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        ShambaStatCard(
            title = "Authorized Farms",
            value = formatNumber(allAuthorizedFarms.size),
            icon = Icons.Default.Domain,
            accentColor = ShambaGreen800,
            subtitle = "${"%.1f".format(totalAcres)} total acres",
            modifier = Modifier.weight(1f)
        )
        ShambaStatCard(
            title = "Total Enterprises",
            value = formatNumber(allEnterprises.size),
            icon = Icons.Default.Category,
            accentColor = HarvestGold,
            subtitle = "${formatNumber(totalActiveBirds)} birds • $totalOtherLivestock livestock",
            modifier = Modifier.weight(1f)
        )
    }

    Spacer(modifier = Modifier.height(14.dp))

    currentFarm?.let { farm ->
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = ShambaGreen50),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Active Farm Profile", style = MaterialTheme.typography.labelMedium, color = ShambaGreen800, fontWeight = FontWeight.Bold)
                        Text(farm.name, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                        Text("${farm.district} • ${farm.farmSize} ${farm.sizeUnit} • ${farm.ownershipType}", style = MaterialTheme.typography.bodySmall)
                    }
                    Button(
                        onClick = onOpenEditFarm,
                        colors = ButtonDefaults.buttonColors(containerColor = ShambaGreen800),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.testTag("edit_farm_button")
                    ) { Text("Edit", fontSize = 12.sp) }
                }
            }
        }
        Spacer(modifier = Modifier.height(14.dp))
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("Your Farms", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
        TextButton(onClick = onAddNewFarm) { Text("+ New Farm", fontWeight = FontWeight.Bold) }
    }

    allAuthorizedFarms.forEach { farm ->
        val entCount = allEnterprises.count { it.farmId == farm.id }
        val cropCount = allPlatformCrops.count { it.farmId == farm.id }
        Card(
            shape = RoundedCornerShape(12.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp)
                .clickable { onSelectFarm(farm) }
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(farm.name, fontWeight = FontWeight.Bold)
                    Text("${farm.district} • $entCount enterprises • $cropCount crop cycles", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (farm.id == currentFarm?.id) {
                    Icon(Icons.Default.CheckCircle, contentDescription = "Active Farm", tint = ShambaGreen800)
                }
            }
        }
    }

    if (archivedFarms.isNotEmpty()) {
        Spacer(modifier = Modifier.height(16.dp))
        Text("Archived Farms", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.onSurfaceVariant)
        archivedFarms.forEach { archived ->
            Card(
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(archived.name, fontWeight = FontWeight.SemiBold)
                        Text(archived.district, style = MaterialTheme.typography.bodySmall)
                    }
                    TextButton(onClick = { onRestoreFarm(archived) }) { Text("Restore") }
                }
            }
        }
    }
}
