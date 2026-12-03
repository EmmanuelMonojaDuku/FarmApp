package com.example.ui.settings

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.data.model.AuditLogEntity
import com.example.data.model.FarmMemberEntity
import com.example.ui.components.EmptyStateView
import com.example.ui.platform.InfoCard
import com.example.ui.platform.ScreenHeader
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val ROLE_LABELS = listOf("Farm Worker", "Supervisor", "Farm Manager")

/** Preset permission bundles per role label; owners can still fine-tune each switch afterwards. */
fun presetFor(m: FarmMemberEntity, role: String): FarmMemberEntity = when (role) {
    "Farm Manager" -> m.copy(roleLabel = role, canManagePoultry = true, canRecordFeed = true, canRecordHealth = true, canRecordMortality = true, canRecordEggs = true, canViewFinance = true, canManageSettings = false)
    "Supervisor" -> m.copy(roleLabel = role, canManagePoultry = true, canRecordFeed = true, canRecordHealth = true, canRecordMortality = true, canRecordEggs = true, canViewFinance = false, canManageSettings = false)
    else -> m.copy(roleLabel = role, canManagePoultry = true, canRecordFeed = true, canRecordHealth = false, canRecordMortality = true, canRecordEggs = true, canViewFinance = false, canManageSettings = false)
}

@Composable
fun PermissionEditorScreen(members: List<FarmMemberEntity>, canEdit: Boolean, onSave: (FarmMemberEntity) -> Unit) {
    Column(Modifier.fillMaxSize()) {
        ScreenHeader("Roles & permissions", if (canEdit) "Control what each worker can see and record" else "Only the farm owner can edit permissions")
        if (!canEdit) {
            Box(Modifier.padding(16.dp)) { EmptyStateView("Owner access only", "Ask the farm owner to change roles and permissions.", Icons.Default.Lock) }
        } else if (members.isEmpty()) {
            Box(Modifier.padding(16.dp)) { EmptyStateView("No staff yet", "Workers added to this farm will appear here with editable permissions.", Icons.Default.Lock) }
        } else {
            LazyColumn(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(members, key = { it.id }) { m ->
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                        Column(Modifier.padding(12.dp)) {
                            Text(m.memberName, style = MaterialTheme.typography.titleSmall)
                            Text(m.memberEmail, style = MaterialTheme.typography.bodySmall)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(vertical = 6.dp)) {
                                ROLE_LABELS.forEach { r -> FilterChip(selected = m.roleLabel == r, onClick = { onSave(presetFor(m, r)) }, label = { Text(r) }) }
                            }
                            Perm("Manage livestock & flocks", m.canManagePoultry) { onSave(m.copy(canManagePoultry = it)) }
                            Perm("Record feed, stock & crops", m.canRecordFeed) { onSave(m.copy(canRecordFeed = it)) }
                            Perm("Record health & vaccination", m.canRecordHealth) { onSave(m.copy(canRecordHealth = it)) }
                            Perm("Record mortality", m.canRecordMortality) { onSave(m.copy(canRecordMortality = it)) }
                            Perm("Record eggs & produce", m.canRecordEggs) { onSave(m.copy(canRecordEggs = it)) }
                            Perm("View finance & reports", m.canViewFinance) { onSave(m.copy(canViewFinance = it)) }
                            Perm("Manage farm settings", m.canManageSettings) { onSave(m.copy(canManageSettings = it)) }
                        }
                    }
                }
                item { Spacer(Modifier.height(24.dp)) }
            }
        }
    }
}

@Composable
private fun Perm(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium); Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
fun AuditHistoryScreen(logs: List<AuditLogEntity>) {
    var query by remember { mutableStateOf("") }
    val fmt = remember { SimpleDateFormat("d MMM yyyy HH:mm", Locale.getDefault()) }
    val shown = remember(logs, query) {
        if (query.isBlank()) logs else logs.filter { listOf(it.actorName, it.action, it.details).any { s -> s.contains(query, ignoreCase = true) } }
    }
    Column(Modifier.fillMaxSize()) {
        ScreenHeader("Audit history", "${logs.size} recorded actions (latest 500)")
        OutlinedTextField(query, { query = it }, label = { Text("Filter by person, action or detail") }, singleLine = true, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp))
        if (shown.isEmpty()) {
            Box(Modifier.padding(16.dp)) { EmptyStateView("No matching activity", "Changes to records, permissions and finances will be listed here.", Icons.Default.History) }
        } else {
            LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(shown, key = { it.id }) { l -> InfoCard(l.action.replace('_', ' '), "${l.actorName} • ${fmt.format(Date(l.createdAt))}\n${l.details}") }
            }
        }
    }
}
