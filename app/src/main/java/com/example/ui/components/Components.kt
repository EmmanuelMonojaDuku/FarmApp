package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.FarmEntity
import com.example.data.model.UserEntity
import com.example.ui.theme.*
import java.text.NumberFormat
import java.util.Locale

fun formatNumber(value: Int): String {
    return NumberFormat.getNumberInstance(Locale.US).format(value)
}

fun formatCurrency(amount: Double, currency: String): String {
    val formatted = NumberFormat.getNumberInstance(Locale.US).apply {
        maximumFractionDigits = if (currency == "USD") 2 else 0
        minimumFractionDigits = if (currency == "USD") 2 else 0
    }.format(amount)
    return if (currency == "USD") "$$formatted" else "$currency $formatted"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShambaTopAppBar(
    currentFarm: FarmEntity?,
    allFarms: List<FarmEntity>,
    currentUser: UserEntity?,
    syncStatus: String,
    unreadNotificationsCount: Int = 0,
    onSelectFarm: (FarmEntity) -> Unit,
    onAddNewFarm: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenSettings: () -> Unit = {},
    onOpenEnterprises: () -> Unit = {},
    onOpenSyncQueue: () -> Unit = {},
    onOpenMenu: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var expandedFarmMenu by remember { mutableStateOf(false) }

    TopAppBar(
        modifier = modifier,
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.surface,
            titleContentColor = MaterialTheme.colorScheme.onSurface
        ),
        navigationIcon = {
            if (onOpenMenu != null) {
                IconButton(onClick = onOpenMenu, modifier = Modifier.testTag("open_drawer")) {
                    Icon(Icons.Default.Menu, contentDescription = "Open modules menu")
                }
            }
        },
        title = {
            Box {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { expandedFarmMenu = true }
                        .padding(horizontal = 6.dp, vertical = 4.dp)
                        .testTag("farm_switcher_button"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(ShambaGreen100),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Agriculture,
                            contentDescription = "Active Farm",
                            tint = ShambaGreen800,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = currentFarm?.name ?: "ShambaHub",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.widthIn(max = 140.dp)
                            )
                            Icon(
                                imageVector = Icons.Default.ArrowDropDown,
                                contentDescription = "Switch Farm",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = "${currentFarm?.district ?: "East Africa"} • ${currentUser?.role?.name ?: "FARMER"}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                DropdownMenu(
                    expanded = expandedFarmMenu,
                    onDismissRequest = { expandedFarmMenu = false }
                ) {
                    allFarms.forEach { farm ->
                        DropdownMenuItem(
                            text = {
                                Column {
                                    Text(
                                        text = farm.name,
                                        fontWeight = if (farm.id == currentFarm?.id) FontWeight.Bold else FontWeight.Normal
                                    )
                                    Text(
                                        text = "${farm.district} • ${farm.currency}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = if (farm.id == currentFarm?.id) Icons.Default.CheckCircle else Icons.Default.Agriculture,
                                    contentDescription = null,
                                    tint = if (farm.id == currentFarm?.id) ShambaGreen800 else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            },
                            onClick = {
                                onSelectFarm(farm)
                                expandedFarmMenu = false
                            }
                        )
                    }
                    HorizontalDivider()
                    DropdownMenuItem(
                        text = { Text("Add Another Farm", fontWeight = FontWeight.SemiBold, color = ShambaGreen800) },
                        leadingIcon = { Icon(Icons.Default.AddBusiness, contentDescription = null, tint = ShambaGreen800) },
                        onClick = {
                            expandedFarmMenu = false
                            onAddNewFarm()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Manage Farms & Enterprises", fontWeight = FontWeight.SemiBold) },
                        leadingIcon = { Icon(Icons.Default.Category, contentDescription = null, tint = ShambaGreen800) },
                        onClick = {
                            expandedFarmMenu = false
                            onOpenEnterprises()
                        }
                    )
                }
            }
        },
        actions = {
            val isCloudSynced = syncStatus == "Cloud Synced"
            val isSyncingOrPending = syncStatus.contains("Syncing") || syncStatus.contains("Pending") || syncStatus.contains("(")
            val pillColor = when {
                isCloudSynced -> ShambaGreen100
                isSyncingOrPending -> HarvestGoldLight
                else -> MaterialTheme.colorScheme.surfaceVariant
            }
            val pillTint = when {
                isCloudSynced -> ShambaGreen800
                isSyncingOrPending -> EarthBrown
                else -> MaterialTheme.colorScheme.onSurfaceVariant
            }
            val pillIcon = when {
                isCloudSynced -> Icons.Default.CloudDone
                syncStatus.contains("Syncing") -> Icons.Default.Sync
                isSyncingOrPending -> Icons.Default.CloudQueue
                else -> Icons.Default.OfflinePin
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = pillColor,
                modifier = Modifier
                    .padding(end = 4.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onOpenSyncQueue() }
                    .testTag("sync_status_badge")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = pillIcon,
                        contentDescription = "Sync Status: $syncStatus",
                        tint = pillTint,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = syncStatus,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = pillTint,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            IconButton(onClick = onOpenNotifications) {
                BadgedBox(
                    badge = {
                        if (unreadNotificationsCount > 0) {
                            Badge { Text(unreadNotificationsCount.toString()) }
                        }
                    }
                ) {
                    Icon(
                        imageVector = Icons.Default.NotificationsNone,
                        contentDescription = "Notifications"
                    )
                }
            }

            IconButton(
                onClick = onOpenSettings,
                modifier = Modifier.testTag("nav_settings_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Settings,
                    contentDescription = "Settings"
                )
            }
        }
    )
}

@Composable
fun ShambaStatCard(
    title: String,
    value: String,
    icon: ImageVector,
    accentColor: Color,
    subtitle: String? = null,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = modifier.then(
            if (onClick != null) Modifier.clickable { onClick() } else Modifier
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(accentColor.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = accentColor,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold, fontSize = 20.sp),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            if (!subtitle.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun EmptyStateView(
    title: String,
    description: String,
    icon: ImageVector,
    actionButtonText: String? = null,
    onActionClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(ShambaGreen100),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = ShambaGreen800,
                    modifier = Modifier.size(28.dp)
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            if (actionButtonText != null && onActionClick != null) {
                Spacer(modifier = Modifier.height(16.dp))
                Button(
                    onClick = onActionClick,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ShambaGreen800)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(actionButtonText, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
