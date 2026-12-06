package com.example.cloud

import com.example.data.database.SyncDao
import com.example.data.model.*
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import org.json.JSONObject

internal fun isValidCloudId(id: String): Boolean =
    id.isNotEmpty() && id.length <= 128 && id.matches(Regex("^[a-zA-Z0-9_\\-]+$"))

internal suspend fun buildModule4CloudPayload(
    syncDao: SyncDao,
    uid: String,
    entityType: SyncEntityType,
    entityId: String,
    queueClientUpdatedAt: Long
): Map<String, Any?>? = when (entityType) {
    SyncEntityType.HEALTH_RECORD -> {
        val e = syncDao.getHealthRecordById(entityId) ?: return null
        mapOf(
            "userId" to uid,
            "farmId" to e.farmId,
            "enterpriseId" to e.enterpriseId?.takeIf { isValidCloudId(it) },
            "subjectLabel" to e.subjectLabel.trim().take(120).ifBlank { "General Flock" },
            "recordType" to e.recordType.name,
            "conditionOrTreatment" to e.conditionOrTreatment.trim().take(200).ifBlank { "Health Check" },
            "symptoms" to e.symptoms.trim().take(300),
            "medicationName" to e.medicationName.trim().take(120),
            "dosage" to e.dosage.trim().take(120),
            "vetName" to e.vetName.trim().take(120),
            "withdrawalDays" to e.withdrawalDays.coerceAtLeast(0),
            "costMinor" to e.costMinor.coerceAtLeast(0L),
            "status" to e.status.name,
            "notes" to e.notes.trim().take(500),
            "recordedBy" to e.recordedBy.trim().take(120).ifBlank { "Farmer" },
            "recordedAt" to e.recordedAt.coerceAtLeast(0L),
            "clientUpdatedAt" to maxOf(e.updatedAt, queueClientUpdatedAt)
        )
    }
    SyncEntityType.FARM_TASK -> {
        val e = syncDao.getFarmTaskById(entityId) ?: return null
        mapOf(
            "userId" to uid,
            "farmId" to e.farmId,
            "enterpriseId" to e.enterpriseId?.takeIf { isValidCloudId(it) },
            "title" to e.title.trim().take(160).ifBlank { "Farm Task" },
            "description" to e.description.trim().take(400),
            "category" to e.category.name,
            "priority" to e.priority.name,
            "assigneeName" to e.assigneeName.trim().take(120).ifBlank { "Farm Team" },
            "dueAtMillis" to e.dueAtMillis.coerceAtLeast(0L),
            "recurringDaily" to e.isRecurringDaily,
            "completed" to e.isCompleted,
            "completedAtMillis" to e.completedAtMillis?.coerceAtLeast(0L),
            "clientUpdatedAt" to maxOf(e.updatedAt, queueClientUpdatedAt)
        )
    }
    SyncEntityType.SUPPLY_ITEM -> {
        val e = syncDao.getSupplyItemById(entityId) ?: return null
        mapOf(
            "userId" to uid,
            "farmId" to e.farmId,
            "enterpriseId" to e.enterpriseId?.takeIf { isValidCloudId(it) },
            "name" to e.name.trim().take(120).ifBlank { "Farm Supply" },
            "category" to e.category.name,
            "quantity" to e.quantity.coerceAtLeast(0.0),
            "unit" to e.unit.trim().take(40).ifBlank { "units" },
            "reorderLevel" to e.reorderLevel.coerceAtLeast(0.0),
            "unitCostMinor" to e.unitCostMinor.coerceAtLeast(0L),
            "supplierName" to e.supplierName.trim().take(120),
            "notes" to e.notes.trim().take(500),
            "clientUpdatedAt" to maxOf(e.updatedAt, queueClientUpdatedAt)
        )
    }
    SyncEntityType.CUSTOMER_ACCOUNT -> {
        val e = syncDao.getCustomerAccountById(entityId) ?: return null
        mapOf(
            "userId" to uid,
            "farmId" to e.farmId,
            "name" to e.name.trim().take(120).ifBlank { "Contact" },
            "phone" to e.phone.trim().take(40),
            "accountType" to e.accountType.name,
            "location" to e.location.trim().take(160),
            "notes" to e.notes.trim().take(500),
            "clientUpdatedAt" to maxOf(e.createdAt, queueClientUpdatedAt)
        )
    }
    else -> null
}

internal suspend fun pullModule4Collections(
    db: FirebaseFirestore,
    syncDao: SyncDao,
    base: DocumentReference
): Int {
    var total = 0
    total += pullCollection(base, "healthRecords") { doc ->
        val remoteUpdated = doc.getLong("clientUpdatedAt") ?: 0L
        val local = syncDao.getHealthRecordById(doc.id)
        if (local == null || remoteUpdated > local.updatedAt) {
            applyHealthRecordDoc(syncDao, doc)
            true
        } else false
    }
    total += pullCollection(base, "farmTasks") { doc ->
        val remoteUpdated = doc.getLong("clientUpdatedAt") ?: 0L
        val local = syncDao.getFarmTaskById(doc.id)
        if (local == null || remoteUpdated > local.updatedAt) {
            applyFarmTaskDoc(syncDao, doc)
            true
        } else false
    }
    total += pullCollection(base, "supplyItems") { doc ->
        val remoteUpdated = doc.getLong("clientUpdatedAt") ?: 0L
        val local = syncDao.getSupplyItemById(doc.id)
        if (local == null || remoteUpdated > local.updatedAt) {
            applySupplyItemDoc(syncDao, doc)
            true
        } else false
    }
    total += pullCollection(base, "customerAccounts") { doc ->
        val local = syncDao.getCustomerAccountById(doc.id)
        if (local == null) {
            applyCustomerAccountDoc(syncDao, doc)
            true
        } else false
    }
    return total
}

private suspend fun pullCollection(
    base: DocumentReference,
    collection: String,
    onDoc: suspend (DocumentSnapshot) -> Boolean
): Int {
    val path = base.path + "/" + collection
    return try {
        val snap = base.collection(collection).get().await()
        var count = 0
        for (doc in snap.documents) {
            if (onDoc(doc)) count++
        }
        count
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        if (e is FirebaseFirestoreException) handleFirestoreError(e, OperationType.LIST, path)
        0
    }
}

private suspend fun applyHealthRecordDoc(syncDao: SyncDao, doc: DocumentSnapshot) {
    val farmId = doc.getString("farmId") ?: return
    syncDao.getFarmById(farmId) ?: return
    syncDao.upsertHealthRecord(
        HealthRecordEntity(
            id = doc.id,
            farmId = farmId,
            enterpriseId = doc.getString("enterpriseId"),
            subjectLabel = doc.getString("subjectLabel") ?: "General Flock",
            recordType = enumValues<HealthRecordType>().firstOrNull { it.name == doc.getString("recordType") } ?: HealthRecordType.MEDICATION,
            conditionOrTreatment = doc.getString("conditionOrTreatment") ?: return,
            symptoms = doc.getString("symptoms") ?: "",
            medicationName = doc.getString("medicationName") ?: "",
            dosage = doc.getString("dosage") ?: "",
            vetName = doc.getString("vetName") ?: "",
            withdrawalDays = (doc.getLong("withdrawalDays") ?: 0L).toInt(),
            costMinor = doc.getLong("costMinor") ?: 0L,
            status = enumValues<HealthRecordStatus>().firstOrNull { it.name == doc.getString("status") } ?: HealthRecordStatus.ACTIVE_TREATMENT,
            notes = doc.getString("notes") ?: "",
            recordedBy = doc.getString("recordedBy") ?: "Farmer",
            recordedAt = doc.getLong("recordedAt") ?: System.currentTimeMillis(),
            updatedAt = doc.getLong("clientUpdatedAt") ?: System.currentTimeMillis()
        )
    )
}

private suspend fun applyFarmTaskDoc(syncDao: SyncDao, doc: DocumentSnapshot) {
    val farmId = doc.getString("farmId") ?: return
    syncDao.getFarmById(farmId) ?: return
    syncDao.upsertFarmTask(
        FarmTaskEntity(
            id = doc.id,
            farmId = farmId,
            enterpriseId = doc.getString("enterpriseId"),
            title = doc.getString("title") ?: return,
            description = doc.getString("description") ?: "",
            category = enumValues<TaskCategory>().firstOrNull { it.name == doc.getString("category") } ?: TaskCategory.GENERAL,
            priority = enumValues<TaskPriority>().firstOrNull { it.name == doc.getString("priority") } ?: TaskPriority.MEDIUM,
            assigneeName = doc.getString("assigneeName") ?: "Farm Team",
            dueAtMillis = doc.getLong("dueAtMillis") ?: System.currentTimeMillis(),
            isRecurringDaily = doc.getBoolean("recurringDaily") ?: false,
            isCompleted = doc.getBoolean("completed") ?: false,
            completedAtMillis = doc.getLong("completedAtMillis"),
            updatedAt = doc.getLong("clientUpdatedAt") ?: System.currentTimeMillis()
        )
    )
}

private suspend fun applySupplyItemDoc(syncDao: SyncDao, doc: DocumentSnapshot) {
    val farmId = doc.getString("farmId") ?: return
    syncDao.getFarmById(farmId) ?: return
    syncDao.upsertSupplyItem(
        SupplyItemEntity(
            id = doc.id,
            farmId = farmId,
            enterpriseId = doc.getString("enterpriseId"),
            name = doc.getString("name") ?: return,
            category = enumValues<SupplyCategory>().firstOrNull { it.name == doc.getString("category") } ?: SupplyCategory.OTHER,
            quantity = doc.getDouble("quantity") ?: 0.0,
            unit = doc.getString("unit") ?: "units",
            reorderLevel = doc.getDouble("reorderLevel") ?: 5.0,
            unitCostMinor = doc.getLong("unitCostMinor") ?: 0L,
            supplierName = doc.getString("supplierName") ?: "",
            notes = doc.getString("notes") ?: "",
            updatedAt = doc.getLong("clientUpdatedAt") ?: System.currentTimeMillis()
        )
    )
}

private suspend fun applyCustomerAccountDoc(syncDao: SyncDao, doc: DocumentSnapshot) {
    val farmId = doc.getString("farmId") ?: return
    syncDao.getFarmById(farmId) ?: return
    syncDao.upsertCustomerAccount(
        CustomerAccountEntity(
            id = doc.id,
            farmId = farmId,
            name = doc.getString("name") ?: return,
            phone = doc.getString("phone") ?: "",
            accountType = enumValues<AccountType>().firstOrNull { it.name == doc.getString("accountType") } ?: AccountType.CUSTOMER,
            location = doc.getString("location") ?: "",
            notes = doc.getString("notes") ?: ""
        )
    )
}

internal suspend fun applyModule4CloudJsonToRoom(
    syncDao: SyncDao,
    type: SyncEntityType,
    id: String,
    json: JSONObject
) {
    when (type) {
        SyncEntityType.HEALTH_RECORD -> {
            val existing = syncDao.getHealthRecordById(id) ?: return
            syncDao.upsertHealthRecord(
                existing.copy(
                    status = enumValues<HealthRecordStatus>().firstOrNull { it.name == json.optString("status") } ?: existing.status,
                    notes = json.optString("notes", existing.notes),
                    updatedAt = json.optLong("clientUpdatedAt", System.currentTimeMillis())
                )
            )
        }
        SyncEntityType.FARM_TASK -> {
            val existing = syncDao.getFarmTaskById(id) ?: return
            syncDao.upsertFarmTask(
                existing.copy(
                    title = json.optString("title", existing.title),
                    isCompleted = json.optBoolean("completed", existing.isCompleted),
                    updatedAt = json.optLong("clientUpdatedAt", System.currentTimeMillis())
                )
            )
        }
        SyncEntityType.SUPPLY_ITEM -> {
            val existing = syncDao.getSupplyItemById(id) ?: return
            syncDao.upsertSupplyItem(
                existing.copy(
                    quantity = if (json.has("quantity")) json.optDouble("quantity", existing.quantity) else existing.quantity,
                    notes = json.optString("notes", existing.notes),
                    updatedAt = json.optLong("clientUpdatedAt", System.currentTimeMillis())
                )
            )
        }
        SyncEntityType.CUSTOMER_ACCOUNT -> {
            val existing = syncDao.getCustomerAccountById(id) ?: return
            syncDao.upsertCustomerAccount(
                existing.copy(
                    name = json.optString("name", existing.name),
                    phone = json.optString("phone", existing.phone),
                    location = json.optString("location", existing.location),
                    notes = json.optString("notes", existing.notes)
                )
            )
        }
        else -> Unit
    }
}
