package com.example.ui.team

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.model.FarmEntity
import com.example.security.FarmRole
import com.example.ui.components.EmptyStateView
import com.example.ui.platform.ScreenHeader
import com.google.firebase.auth.FirebaseUser

/**
 * Team & sharing. Membership and roles are stored in Firestore and enforced by its security rules. Farm records
 * themselves are NOT shared yet (they still sync per account), and this screen says so.
 */
@Composable
fun TeamScreen(farm: FarmEntity?, firebaseUser: FirebaseUser?, localUserId: String?, vm: TeamViewModel = viewModel()) {
    val isOwner = farm != null && localUserId != null && farm.ownerUserId == localUserId
    val s by vm.state.collectAsState()
    val signedIn = firebaseUser != null && !firebaseUser.isAnonymous
    LaunchedEffect(farm?.id, signedIn) { if (signedIn) vm.refresh(farm) }

    Column(Modifier.fillMaxSize().testTag("team_screen")) {
        ScreenHeader("Team & sharing", "Invite people and give each a role")
        if (!signedIn) {
            Box(Modifier.padding(16.dp)) {
                EmptyStateView("Sign in with Google first", "Sharing a farm uses your Google account so invitations can be matched to the right person. Open Settings and connect Google.", Icons.Default.Lock)
            }
            return@Column
        }
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)) {
                    Text(
                        "People you invite get a role on this farm, enforced by the cloud rules. Records sync when you tap Sync: " +
                            "each person downloads only what their role may read.",
                        style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(12.dp)
                    )
                }
            }
            if (s.loading) item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
            s.error?.let { e -> item { Text(e, color = MaterialTheme.colorScheme.error, modifier = Modifier.testTag("team_error")) } }
            s.message?.let { m -> item { Text(m, color = MaterialTheme.colorScheme.primary, modifier = Modifier.testTag("team_message")) } }

            if (s.myInvitations.isNotEmpty()) {
                item { Text("Invitations for you", style = MaterialTheme.typography.titleSmall) }
                items(s.myInvitations, key = { it.farmId }) { inv ->
                    Card { Row(Modifier.padding(12.dp).fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Join a farm as ${inv.roleLabel}", Modifier.weight(1f))
                        Button(onClick = { localUserId?.let { vm.accept(inv, it) } }, enabled = !s.loading && localUserId != null) { Text("Accept") }
                    } }
                }
            }

            if (farm == null) {
                item { Text("Create or select a farm first.") }
            } else if (!s.shared) {
                item {
                    if (isOwner) {
                        Button(onClick = { localUserId?.let { vm.share(farm, firebaseUser!!.uid, it) } }, enabled = !s.loading && localUserId != null, modifier = Modifier.fillMaxWidth().testTag("share_farm_button")) { Text("Share ${farm.name}") }
                    } else Text("Only the farm owner can share this farm.")
                }
            } else {
                item { Text("Members", style = MaterialTheme.typography.titleSmall) }
                items(s.members, key = { it.uid }) { m -> MemberRow(m, canManage = isOwner && !m.isOwner, onRole = { vm.changeRole(farm, m, it) }, onRemove = { vm.remove(farm, m) }) }
                if (s.invites.isNotEmpty()) {
                    item { Text("Pending invitations", style = MaterialTheme.typography.titleSmall) }
                    items(s.invites, key = { it.email }) { inv ->
                        Card { Row(Modifier.padding(12.dp).fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${inv.email} · ${inv.roleLabel}", Modifier.weight(1f))
                            if (isOwner) TextButton(onClick = { vm.withdraw(farm, inv.email) }) { Text("Withdraw") }
                        } }
                    }
                }
                if (!isOwner) item {
                    var confirmLeave by remember { mutableStateOf(false) }
                    OutlinedButton(onClick = { confirmLeave = true }, modifier = Modifier.testTag("leave_farm_button")) { Text("Leave this farm") }
                    if (confirmLeave) AlertDialog(
                        onDismissRequest = { confirmLeave = false },
                        title = { Text("Leave ${farm.name}?") },
                        text = { Text("Its records are removed from this phone. The owner keeps them.") },
                        confirmButton = { TextButton(onClick = { confirmLeave = false; vm.leave(farm) }) { Text("Leave") } },
                        dismissButton = { TextButton(onClick = { confirmLeave = false }) { Text("Cancel") } }
                    )
                }
                if (isOwner) item { InviteForm(enabled = !s.loading) { email, role -> vm.invite(farm, email, role) } }
            }
        }
    }
}

@Composable
private fun MemberRow(m: com.example.cloud.SharedMember, canManage: Boolean, onRole: (FarmRole) -> Unit, onRemove: () -> Unit) {
    var menu by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf(false) }
    Card { Column(Modifier.padding(12.dp)) {
        Text(m.name.ifBlank { m.email }, style = MaterialTheme.typography.titleSmall)
        Text("${m.email} · ${m.roleLabel}", style = MaterialTheme.typography.bodySmall)
        if (canManage) Row {
            Box {
                TextButton(onClick = { menu = true }) { Text("Change role") }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    FarmRole.assignable.forEach { r -> DropdownMenuItem(text = { Text(r.label) }, onClick = { menu = false; onRole(r) }) }
                }
            }
            TextButton(onClick = { confirm = true }) { Text("Remove", color = MaterialTheme.colorScheme.error) }
        }
    } }
    if (confirm) AlertDialog(
        onDismissRequest = { confirm = false },
        title = { Text("Remove ${m.name.ifBlank { m.email }}?") },
        text = { Text("They lose access to this farm immediately.") },
        confirmButton = { TextButton(onClick = { confirm = false; onRemove() }) { Text("Remove") } },
        dismissButton = { TextButton(onClick = { confirm = false }) { Text("Cancel") } }
    )
}

@Composable
private fun InviteForm(enabled: Boolean, onInvite: (String, FarmRole) -> Unit) {
    var email by remember { mutableStateOf("") }
    var role by remember { mutableStateOf(FarmRole.WORKER) }
    var menu by remember { mutableStateOf(false) }
    Card { Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Invite someone", style = MaterialTheme.typography.titleSmall)
        OutlinedTextField(email, { email = it }, label = { Text("Their Google account email") }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("invite_email"))
        Box {
            OutlinedButton(onClick = { menu = true }) { Text("Role: ${role.label}") }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                FarmRole.assignable.forEach { r -> DropdownMenuItem(text = { Text(r.label) }, onClick = { role = r; menu = false }) }
            }
        }
        Button(onClick = { onInvite(email, role); email = "" }, enabled = enabled && email.isNotBlank(), modifier = Modifier.testTag("invite_send")) { Text("Send invitation") }
    } }
}
