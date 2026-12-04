package com.example.ui.modules

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.*
import com.example.ui.components.EmptyStateView
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private fun fmt(millis: Long): String =
    SimpleDateFormat("d MMM yyyy", Locale.getDefault()).format(Date(millis))

@Composable
private fun ModuleHeader(title: String, subtitle: String) {
    Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
        Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun RowCard(title: String, detail: String, trailing: String? = null, container: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.surfaceVariant) {
    Card(colors = CardDefaults.cardColors(containerColor = container), modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, fontWeight = FontWeight.SemiBold)
                Text(detail, style = MaterialTheme.typography.bodySmall)
            }
            if (trailing != null) Text(trailing, style = MaterialTheme.typography.labelMedium)
        }
    }
}

/** Crop Management: production cycles for the selected enterprise (edit via Enterprises). */
@Composable
fun CropsScreen(
    cropCycles: List<CropCycleEntity>,
    onManageCrops: () -> Unit
) {
    Column(Modifier.fillMaxSize()) {
        ModuleHeader("Crop Management", "Fields, planting, inputs, pests and harvests")
        if (cropCycles.isEmpty()) {
            Box(Modifier.padding(16.dp)) {
                EmptyStateView(
                    title = "No crop cycles yet",
                    description = "Create a crop enterprise, then add a production cycle to track planting, inputs and harvest.",
                    icon = Icons.Default.Grass,
                    actionButtonText = "Open Enterprises",
                    onActionClick = onManageCrops
                )
            }
        } else {
            val totalArea = cropCycles.sumOf { it.cultivatedArea }
            val harvested = cropCycles.sumOf { it.harvestedQuantityKg }
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    RowCard("Summary", "${cropCycles.size} cycles • %.1f area • %.0f kg harvested".format(totalArea, harvested))
                }
                items(cropCycles, key = { it.id }) { c ->
                    RowCard(
                        title = "${c.cropName}${if (c.variety.isNotBlank()) " (${c.variety})" else ""}",
                        detail = buildString {
                            append("${c.fieldLocation.ifBlank { "Field n/a" }} • ${c.cultivatedArea} ${c.areaUnit} • planted ${fmt(c.plantingDate)}")
                            if (c.fertilizerApplied.isNotBlank()) append("\nFertilizer: ${c.fertilizerApplied}")
                            if (c.irrigationSchedule.isNotBlank()) append("\nIrrigation: ${c.irrigationSchedule}")
                            if (c.pestDiseaseNotes.isNotBlank()) append("\nPests/disease: ${c.pestDiseaseNotes}")
                            if (c.harvestedQuantityKg > 0) append("\nHarvested: ${c.harvestedQuantityKg} kg")
                        },
                        trailing = c.status.name.replace('_', ' ')
                    )
                }
                item { OutlinedButton(onClick = onManageCrops, modifier = Modifier.fillMaxWidth()) { Text("Add or update cycles in Enterprises") } }
            }
        }
    }
}

/** Planning & Tasks: tasks grouped by overdue / upcoming / done with completion toggling. */
@Composable
fun PlanningScreen(
    tasks: List<FarmTaskEntity>,
    onToggleTask: (FarmTaskEntity) -> Unit
) {
    val now = System.currentTimeMillis()
    val overdue = tasks.filter { !it.isCompleted && it.dueAtMillis < now }.sortedBy { it.dueAtMillis }
    val upcoming = tasks.filter { !it.isCompleted && it.dueAtMillis >= now }.sortedBy { it.dueAtMillis }
    val done = tasks.filter { it.isCompleted }.sortedByDescending { it.completedAtMillis ?: 0L }
    Column(Modifier.fillMaxSize()) {
        ModuleHeader("Planning & Tasks", "${overdue.size} overdue • ${upcoming.size} upcoming • ${done.size} done")
        if (tasks.isEmpty()) {
            Box(Modifier.padding(16.dp)) {
                EmptyStateView(
                    title = "No tasks scheduled",
                    description = "Create tasks from Farm Operations; they will appear here by deadline.",
                    icon = Icons.Default.EventNote
                )
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                fun section(label: String, list: List<FarmTaskEntity>, overdueStyle: Boolean) {
                    if (list.isEmpty()) return
                    item { Text(label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold) }
                    items(list, key = { it.id }) { t ->
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = if (overdueStyle) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surfaceVariant
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(checked = t.isCompleted, onCheckedChange = { onToggleTask(t) })
                                Column(Modifier.weight(1f)) {
                                    Text(t.title, fontWeight = FontWeight.SemiBold)
                                    Text("${t.category.displayName} • ${t.priority.displayName} • ${t.assigneeName} • due ${fmt(t.dueAtMillis)}", style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                }
                section("Overdue", overdue, true)
                section("Upcoming", upcoming, false)
                section("Completed", done.take(20), false)
            }
        }
    }
}

/** People & Workforce: staff with permissions, plus customers and suppliers (kept separate). */
@Composable
fun PeopleScreen(
    members: List<FarmMemberEntity>,
    accounts: List<CustomerAccountEntity>,
    canSeeStaff: Boolean
) {
    var tab by androidx.compose.runtime.remember { androidx.compose.runtime.mutableIntStateOf(0) }
    val titles = buildList {
        if (canSeeStaff) add("Workers")
        add("Customers")
        add("Suppliers")
    }
    val idx = tab.coerceIn(0, titles.lastIndex)
    Column(Modifier.fillMaxSize()) {
        ModuleHeader("People & Workforce", "Staff, customers and suppliers")
        TabRow(selectedTabIndex = idx) {
            titles.forEachIndexed { i, t -> Tab(selected = idx == i, onClick = { tab = i }, text = { Text(t) }) }
        }
        val label = titles[idx]
        val list: List<Any> = when (label) {
            "Workers" -> members
            "Customers" -> accounts.filter { it.accountType == AccountType.CUSTOMER }
            else -> accounts.filter { it.accountType == AccountType.SUPPLIER }
        }
        if (list.isEmpty()) {
            Box(Modifier.padding(16.dp)) {
                EmptyStateView(
                    title = "No ${label.lowercase()} yet",
                    description = if (label == "Workers") "Invite workers from Settings to see them here." else "Add them from Finance (invoices) or Farm Operations.",
                    icon = Icons.Default.People
                )
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(list) { item ->
                    when (item) {
                        is FarmMemberEntity -> RowCard(
                            item.memberName,
                            "${item.roleLabel} • ${item.memberEmail}\n" +
                                listOfNotNull(
                                    "Poultry".takeIf { item.canManagePoultry },
                                    "Feed".takeIf { item.canRecordFeed },
                                    "Health".takeIf { item.canRecordHealth },
                                    "Finance".takeIf { item.canViewFinance },
                                    "Settings".takeIf { item.canManageSettings }
                                ).joinToString(", ").ifBlank { "No permissions" }
                        )
                        is CustomerAccountEntity -> RowCard(
                            item.name,
                            listOf(item.phone, item.location).filter { it.isNotBlank() }.joinToString(" • ").ifBlank { "No contact details" }
                        )
                    }
                }
            }
        }
    }
}

/** Notifications: persisted history with read/unread state. */
@Composable
fun NotificationsScreen(
    notifications: List<NotificationEntity>,
    onMarkAllRead: () -> Unit
) {
    val unread = notifications.count { !it.isRead }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { ModuleHeader("Notifications", "$unread unread • ${notifications.size} total") }
            TextButton(onClick = onMarkAllRead, enabled = unread > 0) { Text("Mark all read") }
        }
        if (notifications.isEmpty()) {
            Box(Modifier.padding(16.dp)) {
                EmptyStateView(
                    title = "You're all caught up",
                    description = "Vaccination, stock and task alerts will show up here.",
                    icon = Icons.Default.NotificationsNone
                )
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(notifications, key = { it.id }) { n ->
                    RowCard(
                        title = (if (n.isRead) "" else "● ") + n.title,
                        detail = n.message,
                        trailing = fmt(n.createdAt),
                        container = if (n.isRead) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.primaryContainer
                    )
                }
            }
        }
    }
}

/** Honest placeholder for modules whose backend is not built yet. */
@Composable
fun NotYetAvailableScreen(title: String, description: String) {
    Column(Modifier.fillMaxSize()) {
        ModuleHeader(title, "Planned module")
        Box(Modifier.padding(16.dp)) {
            EmptyStateView(title = "$title is not built yet", description = description, icon = Icons.Default.Construction)
        }
    }
}
