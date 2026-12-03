package com.example.data.repository

import com.example.data.database.SyncDao
import com.example.data.model.SyncEntityType
import com.example.data.model.SyncOperation
import com.example.data.model.SyncQueueEntity
import com.example.data.model.SyncQueueStatus

internal suspend fun SyncDao?.enqueueUpsert(
    entityType: SyncEntityType,
    entityId: String,
    farmId: String,
    title: String,
    clientUpdatedAt: Long = System.currentTimeMillis()
) {
    if (this == null) return
    enqueue(
        SyncQueueEntity(
            entityType = entityType,
            entityId = entityId,
            farmId = farmId,
            title = title,
            operation = SyncOperation.UPSERT,
            status = SyncQueueStatus.PENDING,
            retryCount = 0,
            lastError = null,
            clientUpdatedAt = clientUpdatedAt,
            createdAt = clientUpdatedAt,
            updatedAt = clientUpdatedAt
        )
    )
}

internal suspend fun SyncDao?.enqueueDelete(
    entityType: SyncEntityType,
    entityId: String,
    farmId: String,
    title: String,
    clientUpdatedAt: Long = System.currentTimeMillis()
) {
    if (this == null) return
    enqueue(
        SyncQueueEntity(
            entityType = entityType,
            entityId = entityId,
            farmId = farmId,
            title = title,
            operation = SyncOperation.DELETE,
            status = SyncQueueStatus.PENDING,
            retryCount = 0,
            lastError = null,
            clientUpdatedAt = clientUpdatedAt,
            createdAt = clientUpdatedAt,
            updatedAt = clientUpdatedAt
        )
    )
}
