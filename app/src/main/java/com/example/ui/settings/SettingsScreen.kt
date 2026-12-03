package com.example.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import com.example.cloud.GoogleSignInButton
import com.example.data.model.FarmEntity
import com.example.data.model.FarmMemberEntity
import com.example.data.model.UserEntity
import com.example.data.model.UserRole
import com.example.ui.theme.*
import com.google.firebase.auth.FirebaseUser

@Composable
fun SettingsScreen(
    currentFarm: FarmEntity?,
    currentUser: UserEntity?,
    farmMembers: List<FarmMemberEntity>,
    onUpdateFarmCurrency: (String) -> Unit,
    onVerifyEmail: () -> Unit,
    onChangePassword: (currentPass: String, newPass: String, onResult: (Result<Unit>) -> Unit) -> Unit,
    onUpdateWorkerPermission: (FarmMemberEntity) -> Unit,
    onInviteWorker: (email: String, onResult: (Result<FarmMemberEntity>) -> Unit) -> Unit,
    onArchiveFarm: (FarmEntity) -> Unit,
    onLogout: () -> Unit,
    firebaseUser: FirebaseUser? = null,
    unsyncedCount: Int = 0,
    syncStatus: String = "Offline Ready",
    onOpenSyncQueue: () -> Unit = {},
    onGoogleCloudConnected: (FirebaseUser) -> Unit = {},
    onTriggerSyncNow: () -> Unit = {},
    onLogoutWithCredentialManager: (CredentialManager) -> Unit = { onLogout() },
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val scrollState = rememberScrollState()
    var showCurrencyDialog by remember { mutableStateOf(false) }
    var showPasswordDialog by remember { mutableStateOf(false) }
    var showInviteWorkerDialog by remember { mutableStateOf(false) }
    var showArchiveConfirmDialog by remember { mutableStateOf(false) }
    var statusBanner by remember { mutableStateOf<String?>(null) }

    val canManageFarm = currentUser?.role == UserRole.FARMER || currentUser?.role == UserRole.ADMIN

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(16.dp)
    ) {
        Text(
            text = "Farm & App Settings",
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = "Configure farm profile, worker permissions, security, and currency",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        if (statusBanner != null) {
            Spacer(modifier = Modifier.height(10.dp))
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = ShambaGreen100,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(statusBanner ?: "", style = MaterialTheme.typography.bodySmall, color = ShambaGreen900, modifier = Modifier.weight(1f))
                    TextButton(onClick = { statusBanner = null }) { Text("Dismiss") }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Person,
                        contentDescription = "User Avatar",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(28.dp)
                    )
                }

                Spacer(modifier = Modifier.width(14.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = currentUser?.fullName ?: "Farmer",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = currentUser?.email ?: "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = ShambaGreen100
                        ) {
                            Text(
                                text = "Role: ${currentUser?.role?.name ?: "FARMER"}",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = ShambaGreen900,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }

                        if (currentUser?.emailVerified == true) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = ShambaGreen100
                            ) {
                                Text(
                                    text = "Email Verified",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = ShambaGreen800,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        } else {
                            OutlinedButton(
                                onClick = {
                                    onVerifyEmail()
                                    statusBanner = "Email verified for ${currentUser?.email}"
                                },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                modifier = Modifier.height(28.dp)
                            ) {
                                Text("Verify Email", fontSize = 11.sp)
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = "Active Farm Profile",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface
        )

        Spacer(modifier = Modifier.height(8.dp))

        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                SettingItem(
                    icon = Icons.Default.Agriculture,
                    title = "Farm Name",
                    value = currentFarm?.name ?: "N/A"
                )
                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                SettingItem(
                    icon = Icons.Default.LocationOn,
                    title = "Location / District",
                    value = currentFarm?.district ?: "Uganda"
                )
                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                SettingItem(
                    icon = Icons.Default.Category,
                    title = "Farm Specialization",
                    value = "${currentFarm?.farmType?.name ?: "MIXED"} Poultry"
                )
                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                SettingItem(
                    icon = Icons.Default.MonetizationOn,
                    title = "Default Currency",
                    value = "${currentFarm?.currency ?: "UGX"} (Tap to change)",
                    onClick = if (canManageFarm) ({ showCurrencyDialog = true }) else null
                )
                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                SettingItem(
                    icon = Icons.Default.Lock,
                    title = "Account Security",
                    value = "Change Password",
                    onClick = { showPasswordDialog = true }
                )
            }
        }

        if (canManageFarm && currentFarm != null) {
            Spacer(modifier = Modifier.height(20.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Farm Workers & Access Control",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                TextButton(onClick = { showInviteWorkerDialog = true }) {
                    Icon(Icons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Add Worker")
                }
            }

            if (farmMembers.isEmpty()) {
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "No farm workers assigned yet. Tap 'Add Worker' to grant role-scoped farm access.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            } else {
                farmMembers.forEach { member ->
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(member.memberName, fontWeight = FontWeight.Bold)
                            Text("${member.memberEmail} • ${member.roleLabel}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Manage Flocks & Mortality", style = MaterialTheme.typography.bodySmall)
                                Switch(
                                    checked = member.canManagePoultry,
                                    onCheckedChange = { onUpdateWorkerPermission(member.copy(canManagePoultry = it)) }
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Record Feed & Health", style = MaterialTheme.typography.bodySmall)
                                Switch(
                                    checked = member.canRecordFeed,
                                    onCheckedChange = { onUpdateWorkerPermission(member.copy(canRecordFeed = it, canRecordHealth = it)) }
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("View Finance & Egg Sales", style = MaterialTheme.typography.bodySmall)
                                Switch(
                                    checked = member.canViewFinance,
                                    onCheckedChange = { onUpdateWorkerPermission(member.copy(canViewFinance = it)) }
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = ShambaGreen50),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (firebaseUser != null) Icons.Default.CloudDone else Icons.Default.CloudQueue,
                        contentDescription = null,
                        tint = ShambaGreen800,
                        modifier = Modifier.size(28.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Cloud Sync & Offline Queue", fontWeight = FontWeight.Bold, color = ShambaGreen900)
                        Text(
                            text = if (firebaseUser != null) {
                                "Connected: ${firebaseUser.email ?: firebaseUser.uid} • $syncStatus ($unsyncedCount pending)"
                            } else {
                                "Offline-first Room database • $unsyncedCount local change(s) pending backup."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = ShambaGreen900.copy(alpha = 0.85f)
                        )
                    }
                }

                if (firebaseUser == null) {
                    GoogleSignInButton(
                        label = "Connect Google Cloud Sync",
                        onAuthSuccess = onGoogleCloudConnected,
                        onAuthError = { msg -> statusBanner = msg }
                    )
                } else {
                    Button(
                        onClick = onTriggerSyncNow,
                        colors = ButtonDefaults.buttonColors(containerColor = ShambaGreen800),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Sync Now", fontWeight = FontWeight.Bold)
                    }
                }

                OutlinedButton(
                    onClick = onOpenSyncQueue,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("open_sync_queue_button")
                ) {
                    Icon(Icons.Default.Storage, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Open Sync Queue ($unsyncedCount pending)")
                }
            }
        }

        if (canManageFarm && currentFarm != null) {
            Spacer(modifier = Modifier.height(14.dp))
            TextButton(
                onClick = { showArchiveConfirmDialog = true },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.Archive, contentDescription = null, tint = StatusWarning, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Archive Active Farm", color = StatusWarning, fontWeight = FontWeight.SemiBold)
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        OutlinedButton(
            onClick = { onLogoutWithCredentialManager(credentialManager) },
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = StatusError),
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .testTag("logout_button")
        ) {
            Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Log Out of ShambaHub", fontWeight = FontWeight.Bold)
        }

        Spacer(modifier = Modifier.height(20.dp))
    }

    if (showCurrencyDialog) {
        val currencies = listOf(
            "UGX" to "Ugandan Shilling (UGX)",
            "KES" to "Kenyan Shilling (KES)",
            "TZS" to "Tanzanian Shilling (TZS)",
            "USD" to "US Dollar ($)"
        )
        AlertDialog(
            onDismissRequest = { showCurrencyDialog = false },
            title = { Text("Select Farm Currency") },
            text = {
                Column {
                    currencies.forEach { (code, label) ->
                        val isSelected = currentFarm?.currency == code
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (isSelected) ShambaGreen100 else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .clickable {
                                    onUpdateFarmCurrency(code)
                                    showCurrencyDialog = false
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(label, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal)
                                if (isSelected) {
                                    Icon(Icons.Default.Check, contentDescription = null, tint = ShambaGreen800)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showCurrencyDialog = false }) { Text("Close") }
            }
        )
    }

    if (showPasswordDialog) {
        var currentPass by remember { mutableStateOf("") }
        var newPass by remember { mutableStateOf("") }
        var passError by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { showPasswordDialog = false },
            title = { Text("Change Password", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (passError != null) {
                        Text(passError ?: "", color = StatusError, style = MaterialTheme.typography.bodySmall)
                    }
                    OutlinedTextField(
                        value = currentPass,
                        onValueChange = { currentPass = it; passError = null },
                        label = { Text("Current Password") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = newPass,
                        onValueChange = { newPass = it; passError = null },
                        label = { Text("New Password (min 6 chars)") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onChangePassword(currentPass, newPass) { result ->
                            result.fold(
                                onSuccess = {
                                    showPasswordDialog = false
                                    statusBanner = "Password updated successfully."
                                },
                                onFailure = { passError = it.message }
                            )
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ShambaGreen800)
                ) { Text("Update") }
            },
            dismissButton = {
                TextButton(onClick = { showPasswordDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showInviteWorkerDialog) {
        var workerEmail by remember { mutableStateOf("") }
        var inviteError by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { showInviteWorkerDialog = false },
            title = { Text("Assign Farm Worker", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Enter the registered email of a Farm Worker account (e.g. kato@shambahub.ug).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (inviteError != null) {
                        Text(inviteError ?: "", color = StatusError, style = MaterialTheme.typography.bodySmall)
                    }
                    OutlinedTextField(
                        value = workerEmail,
                        onValueChange = { workerEmail = it; inviteError = null },
                        label = { Text("Worker Email *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onInviteWorker(workerEmail) { result ->
                            result.fold(
                                onSuccess = {
                                    showInviteWorkerDialog = false
                                    statusBanner = "Assigned ${it.memberName} to ${currentFarm?.name}."
                                },
                                onFailure = { inviteError = it.message }
                            )
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ShambaGreen800)
                ) { Text("Assign") }
            },
            dismissButton = {
                TextButton(onClick = { showInviteWorkerDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showArchiveConfirmDialog && currentFarm != null) {
        AlertDialog(
            onDismissRequest = { showArchiveConfirmDialog = false },
            title = { Text("Archive ${currentFarm.name}?", fontWeight = FontWeight.Bold) },
            text = {
                Text("This will soft-archive the farm from active lists. If you have no other active farms, you will be guided to set up a new farm.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showArchiveConfirmDialog = false
                        onArchiveFarm(currentFarm)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = StatusError)
                ) { Text("Archive") }
            },
            dismissButton = {
                TextButton(onClick = { showArchiveConfirmDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun SettingItem(
    icon: ImageVector,
    title: String,
    value: String,
    onClick: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            Icon(icon, contentDescription = null, tint = ShambaGreen800, modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.width(10.dp))
            Text(title, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
