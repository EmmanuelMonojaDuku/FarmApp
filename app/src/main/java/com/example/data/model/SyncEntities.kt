package com.example.data.model

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.UUID

enum class SyncEntityType(val displayLabel: String) {
    FARM("Farm"),
    ENTERPRISE("Enterprise"),
    LIVESTOCK_GROUP("Livestock Herd"),
    CROP_CYCLE("Crop Cycle"),
    POULTRY_BATCH("Poultry Batch"),
    TRANSACTION("Financial Transaction"),
    BUDGET("Budget"),
    INVOICE("Invoice"),
    FEED_INVENTORY("Feed Stock"),
    VACCINATION("Vaccination"),
    EGG_COLLECTION("Egg Collection"),
    MORTALITY("Mortality Record"),
    HEALTH_RECORD("Health & Vet Record"),
    FARM_TASK("Farm Task"),
    SUPPLY_ITEM("Supply Stock"),
    CUSTOMER_ACCOUNT("Customer / Supplier")
}

enum class SyncOperation {
    UPSERT,
    DELETE
}

enum class SyncQueueStatus {
    PENDING,
    SYNCING,
    SYNCED,
    CONFLICT,
    FAILED
}

@Entity(
    tableName = "sync_queue",
    indices = [
        Index(value = ["status"]),
        Index(value = ["farmId"]),
        Index(value = ["entityType", "entityId"], unique = true)
    ]
)
data class SyncQueueEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val entityType: SyncEntityType,
    val entityId: String,
    val farmId: String,
    val title: String,
    val operation: SyncOperation = SyncOperation.UPSERT,
    val status: SyncQueueStatus = SyncQueueStatus.PENDING,
    val retryCount: Int = 0,
    val lastError: String? = null,
    val clientUpdatedAt: Long = System.currentTimeMillis(),
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "sync_conflicts",
    indices = [
        Index(value = ["farmId"]),
        Index(value = ["entityType", "entityId"], unique = true)
    ]
)
data class SyncConflictEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val entityType: SyncEntityType,
    val entityId: String,
    val farmId: String,
    val title: String,
    val localSummary: String,
    val cloudSummary: String,
    val cloudPayloadJson: String,
    val localUpdatedAt: Long,
    val cloudUpdatedAt: Long,
    val detectedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "sync_checkpoints")
data class SyncCheckpointEntity(
    @PrimaryKey val id: String = "cloud_primary",
    val firebaseUid: String = "",
    val googleEmail: String = "",
    val lastPullAtMillis: Long = 0L,
    val lastPushAtMillis: Long = 0L,
    val lastResultSummary: String = "Offline Ready"
)

/**
 * A farm this device shares through Cloud Firestore (`sharedFarms/{farmId}`). Records of a linked farm sync to the shared
 * farm instead of the user's private area. [isOwner] is true on the owner's device; on a member's device the local farm is
 * a copy created when the invitation was accepted, and it is removed again if the membership ends.
 */
@Entity(tableName = "shared_farm_links")
data class SharedFarmLinkEntity(
    @PrimaryKey val farmId: String,
    val ownerUid: String,
    val isOwner: Boolean,
    /** The local account on this device that holds the membership (its [UserEntity.id]). */
    val localUserId: String,
    val createdAt: Long = System.currentTimeMillis()
)
