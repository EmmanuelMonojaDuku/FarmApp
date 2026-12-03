package com.example.ui.sync

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.credentials.CredentialManager
import com.example.cloud.GoogleSignInButton
import com.example.data.model.SyncCheckpointEntity
import com.example.data.model.SyncConflictEntity
import com.example.data.model.SyncQueueEntity
import com.example.data.model.SyncQueueStatus
import com.example.ui.theme.*
import com.google.firebase.auth.FirebaseUser
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SyncQueueModal(
    firebaseUser: FirebaseUser?,
    isOnline: Boolean,
    isSyncing: Boolean,
    syncStatus: String,
    syncMessage: String?,
    queueItems: List<SyncQueueEntity>,
    conflicts: List<SyncConflictEntity>,
    checkpoint: SyncCheckpointEntity?,
    onDismiss: () -> Unit,
    onGoogleSignInSuccess: (FirebaseUser) -> Unit,
    onSyncNow: () -> Unit,
    onQueueAllLocal: () -> Unit,
    onClearSynced: () -> Unit,
    onResolveKeepLocal: (SyncConflictEntity) -> Unit,
    onResolveUseCloud: (SyncConflictEntity) -> Unit,
    onDisconnectCloud: (CredentialManager) -> Unit
) {
    val context = LocalContext.current
    val credentialManager = remember(context) { CredentialManager.create(context) }
    var authError by remember { mutableStateOf<String?>(null) }

    val pendingCount = queueItems.count { it.status == SyncQueueStatus.PENDING || it.status == SyncQueueStatus.FAILED }
    val syncedCount = queueItems.count { it.status == SyncQueueStatus.SYNCED }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .widthIn(max = 560.dp)
                .testTag("sync_queue_modal")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (firebaseUser != null) Icons.Default.CloudDone else Icons.Default.CloudOff,
                            contentDescription = null,
                            tint = if (firebaseUser != null) ShambaGreen800 else EarthBrown,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = "Cloud Sync & Offline Queue",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                            )
                            Text(
                                text = "$syncStatus • ${if (isOnline) "Network Online" else "No Internet"}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close Sync Modal")
                    }
                }

                // Connection / Auth card
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (firebaseUser != null) ShambaGreen50 else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (firebaseUser != null) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Google Cloud Connected",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = ShambaGreen900
                                    )
                                    Text(
                                        text = firebaseUser.email ?: firebaseUser.uid,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ShambaGreen800,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                TextButton(onClick = { onDisconnectCloud(credentialManager) }) {
                                    Text("Disconnect", color = StatusError)
                                }
                            }
                        } else {
                            Text(
                                text = "Offline-first Room database is active. Sign in with Google to synchronize queued records securely to Cloud Firestore.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            GoogleSignInButton(
                                label = "Sign in with Google for Cloud Sync",
                                testTagName = "sync_modal_google_signin_button",
                                onAuthSuccess = { user ->
                                    authError = null
                                    onGoogleSignInSuccess(user)
                                },
                                onAuthError = { msg -> authError = msg }
                            )
                        }
                        if (checkpoint != null && checkpoint.lastPushAtMillis > 0L) {
                            val fmt = remember { SimpleDateFormat("dd MMM, HH:mm", Locale.getDefault()) }
                            Text(
                                text = "Last sync (${fmt.format(Date(checkpoint.lastPushAtMillis))}): ${checkpoint.lastResultSummary}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                val banner = authError ?: syncMessage
                if (!banner.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (authError != null) StatusError.copy(alpha = 0.12f) else ShambaGreen100,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = banner,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (authError != null) StatusError else ShambaGreen900,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                // Action Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onSyncNow,
                        enabled = !isSyncing,
                        colors = ButtonDefaults.buttonColors(containerColor = ShambaGreen800),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("sync_now_button")
                    ) {
                        if (isSyncing) {
                            CircularProgressIndicator(
                                color = Color.White,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Syncing...")
                        } else {
                            Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Sync Now")
                        }
                    }

                    OutlinedButton(
                        onClick = onQueueAllLocal,
                        enabled = !isSyncing,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("queue_all_local_button")
                    ) {
                        Icon(Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Queue All")
                    }
                }

                // Conflicts Section
                if (conflicts.isNotEmpty()) {
                    Text(
                        text = "Sync Conflicts (${conflicts.size})",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = StatusError
                    )
                    conflicts.take(3).forEach { conflict ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = StatusError.copy(alpha = 0.08f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "${conflict.entityType.displayLabel}: ${conflict.title}",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold)
                                )
                                Text(
                                    text = "${conflict.localSummary} vs ${conflict.cloudSummary}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(
                                        onClick = { onResolveKeepLocal(conflict) },
                                        modifier = Modifier.weight(1f)
                                    ) { Text("Keep Local") }
                                    Button(
                                        onClick = { onResolveUseCloud(conflict) },
                                        colors = ButtonDefaults.buttonColors(containerColor = HarvestGold),
                                        modifier = Modifier.weight(1f)
                                    ) { Text("Use Cloud") }
                                }
                            }
                        }
                    }
                }

                // Outbox Queue Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Outbox Queue ($pendingCount pending • $syncedCount synced)",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                    )
                    if (syncedCount > 0) {
                        TextButton(
                            onClick = onClearSynced,
                            modifier = Modifier.testTag("clear_synced_button")
                        ) {
                            Text("Clear Synced")
                        }
                    }
                }

                if (queueItems.isEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "No queued mutations yet. Any farm, batch, livestock, crop, or financial edit offline queues automatically here.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 260.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(queueItems, key = { it.id }) { item ->
                            val badgeColor = when (item.status) {
                                SyncQueueStatus.SYNCED -> ShambaGreen800
                                SyncQueueStatus.PENDING -> HarvestGold
                                SyncQueueStatus.SYNCING -> StatusInfo
                                SyncQueueStatus.CONFLICT,
                                SyncQueueStatus.FAILED -> StatusError
                            }
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${item.entityType.displayLabel} • ${item.title}",
                                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = buildString {
                                                append(item.operation.name)
                                                if (item.retryCount > 0) append(" • Retries: ${item.retryCount}")
                                                if (!item.lastError.isNullOrBlank()) append(" • ${item.lastError}")
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (!item.lastError.isNullOrBlank()) StatusError else MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = badgeColor.copy(alpha = 0.14f)
                                    ) {
                                        Text(
                                            text = item.status.name,
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = badgeColor,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
