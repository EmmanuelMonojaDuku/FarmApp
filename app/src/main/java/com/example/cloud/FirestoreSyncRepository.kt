package com.example.cloud

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.example.R
import com.example.data.database.SyncDao
import com.example.data.model.*
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONObject

data class SyncExecutionReport(
    val pushedCount: Int,
    val pulledCount: Int,
    val conflictCount: Int,
    val failedCount: Int,
    val summary: String
)

class FirestoreSyncRepository(
    private val db: FirebaseFirestore,
    private val syncDao: SyncDao,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context, syncDao: SyncDao) : this(
        db = FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        ),
        syncDao = syncDao
    )

    private fun requireUserId(): String {
        return auth.currentUser?.takeUnless { it.isAnonymous }?.uid
            ?: throw IllegalStateException("Google Sign-In is required before syncing with Cloud Firestore.")
    }

    fun observeQueueItems(): Flow<List<SyncQueueEntity>> = syncDao.observeAllQueueItems()

    fun observeUnsyncedCount(): Flow<Int> = syncDao.observeUnsyncedCount()

    fun observeConflicts(): Flow<List<SyncConflictEntity>> = syncDao.observeConflicts()

    fun observeCheckpoint(): Flow<SyncCheckpointEntity?> = syncDao.observeCheckpoint()

    fun isNetworkOnline(context: Context): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    suspend fun queueLocalWorkspaceSnapshot(onlyFarmId: String? = null) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val batch = buildList {
            syncDao.getAllFarmsOnce().filter { onlyFarmId == null || it.id == onlyFarmId }.forEach {
                add(SyncQueueEntity(entityType = SyncEntityType.FARM, entityId = it.id, farmId = it.id, title = it.name, clientUpdatedAt = it.updatedAt, createdAt = now, updatedAt = now))
            }
            syncDao.getAllEnterprisesOnce().filter { onlyFarmId == null || it.farmId == onlyFarmId }.forEach {
                add(SyncQueueEntity(entityType = SyncEntityType.ENTERPRISE, entityId = it.id, farmId = it.farmId, title = it.name, clientUpdatedAt = it.updatedAt, createdAt = now, updatedAt = now))
            }
            syncDao.getAllLivestockOnce().filter { onlyFarmId == null || it.farmId == onlyFarmId }.forEach {
                add(SyncQueueEntity(entityType = SyncEntityType.LIVESTOCK_GROUP, entityId = it.id, farmId = it.farmId, title = it.name, clientUpdatedAt = it.updatedAt, createdAt = now, updatedAt = now))
            }
            syncDao.getAllCropCyclesOnce().filter { onlyFarmId == null || it.farmId == onlyFarmId }.forEach {
                add(SyncQueueEntity(entityType = SyncEntityType.CROP_CYCLE, entityId = it.id, farmId = it.farmId, title = it.cropName, clientUpdatedAt = it.updatedAt, createdAt = now, updatedAt = now))
            }
            syncDao.getAllPoultryBatchesOnce().filter { onlyFarmId == null || it.farmId == onlyFarmId }.forEach {
                add(SyncQueueEntity(entityType = SyncEntityType.POULTRY_BATCH, entityId = it.id, farmId = it.farmId, title = it.batchName, clientUpdatedAt = it.createdAt, createdAt = now, updatedAt = now))
            }
            syncDao.getAllTransactionsOnce().filter { onlyFarmId == null || it.farmId == onlyFarmId }.forEach {
                add(SyncQueueEntity(entityType = SyncEntityType.TRANSACTION, entityId = it.id, farmId = it.farmId, title = "${it.category}: ${it.description.take(28)}", clientUpdatedAt = it.date, createdAt = now, updatedAt = now))
            }
            syncDao.getAllBudgetsOnce().filter { onlyFarmId == null || it.farmId == onlyFarmId }.forEach {
                add(SyncQueueEntity(entityType = SyncEntityType.BUDGET, entityId = it.id, farmId = it.farmId, title = it.category, clientUpdatedAt = it.updatedAt, createdAt = now, updatedAt = now))
            }
            syncDao.getAllInvoicesOnce().filter { onlyFarmId == null || it.farmId == onlyFarmId }.forEach {
                add(SyncQueueEntity(entityType = SyncEntityType.INVOICE, entityId = it.id, farmId = it.farmId, title = it.invoiceNumber, clientUpdatedAt = it.updatedAt, createdAt = now, updatedAt = now))
            }
            syncDao.getAllFeedInventoriesOnce().filter { onlyFarmId == null || it.farmId == onlyFarmId }.forEach {
                add(SyncQueueEntity(entityType = SyncEntityType.FEED_INVENTORY, entityId = it.id, farmId = it.farmId, title = it.feedType, clientUpdatedAt = it.updatedAt, createdAt = now, updatedAt = now))
            }
            syncDao.getAllVaccinationsOnce().filter { onlyFarmId == null || it.farmId == onlyFarmId }.forEach {
                add(SyncQueueEntity(entityType = SyncEntityType.VACCINATION, entityId = it.id, farmId = it.farmId, title = it.vaccineName, clientUpdatedAt = it.completedDate ?: now, createdAt = now, updatedAt = now))
            }
            syncDao.getAllEggCollectionsOnce().filter { onlyFarmId == null || it.farmId == onlyFarmId }.forEach {
                add(SyncQueueEntity(entityType = SyncEntityType.EGG_COLLECTION, entityId = it.id, farmId = it.farmId, title = "${it.batchName} (${it.goodEggs} eggs)", clientUpdatedAt = it.date, createdAt = now, updatedAt = now))
            }
            syncDao.getAllMortalitiesOnce().filter { onlyFarmId == null || it.farmId == onlyFarmId }.forEach {
                add(SyncQueueEntity(entityType = SyncEntityType.MORTALITY, entityId = it.id, farmId = it.farmId, title = "${it.batchName} (-${it.numberOfBirds})", clientUpdatedAt = it.date, createdAt = now, updatedAt = now))
            }
            syncDao.getAllHealthRecordsOnce().filter { onlyFarmId == null || it.farmId == onlyFarmId }.forEach {
                add(SyncQueueEntity(entityType = SyncEntityType.HEALTH_RECORD, entityId = it.id, farmId = it.farmId, title = "${it.recordType.displayName}: ${it.conditionOrTreatment}", clientUpdatedAt = it.updatedAt, createdAt = now, updatedAt = now))
            }
            syncDao.getAllFarmTasksOnce().filter { onlyFarmId == null || it.farmId == onlyFarmId }.forEach {
                add(SyncQueueEntity(entityType = SyncEntityType.FARM_TASK, entityId = it.id, farmId = it.farmId, title = it.title, clientUpdatedAt = it.updatedAt, createdAt = now, updatedAt = now))
            }
            syncDao.getAllSupplyItemsOnce().filter { onlyFarmId == null || it.farmId == onlyFarmId }.forEach {
                add(SyncQueueEntity(entityType = SyncEntityType.SUPPLY_ITEM, entityId = it.id, farmId = it.farmId, title = it.name, clientUpdatedAt = it.updatedAt, createdAt = now, updatedAt = now))
            }
            syncDao.getAllCustomerAccountsOnce().filter { onlyFarmId == null || it.farmId == onlyFarmId }.forEach {
                add(SyncQueueEntity(entityType = SyncEntityType.CUSTOMER_ACCOUNT, entityId = it.id, farmId = it.farmId, title = "${it.accountType.displayName}: ${it.name}", clientUpdatedAt = it.createdAt, createdAt = now, updatedAt = now))
            }
        }
        if (batch.isNotEmpty()) {
            syncDao.enqueueAll(batch)
        }
    }

    suspend fun clearSyncedHistory() = withContext(Dispatchers.IO) {
        syncDao.clearSyncedHistory()
    }

    suspend fun syncNow(
        userEmail: String,
        fullName: String,
        role: UserRole,
        activeFarmId: String?
    ): Result<SyncExecutionReport> = withContext(Dispatchers.IO) {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return@withContext Result.failure(e)
        }

        try {
            val now = System.currentTimeMillis()
            upsertCloudUserProfile(uid, userEmail, fullName, role, activeFarmId, now)

            if (syncDao.getTotalQueueCount() == 0) {
                queueLocalWorkspaceSnapshot()
            }

            reconcileSharedMemberships(uid)

            var pushed = 0
            var conflicts = 0
            var failed = 0

            val pending = syncDao.getActionableQueueItems()
            for (item in pending) {
                syncDao.updateStatus(item.id, SyncQueueStatus.SYNCING, System.currentTimeMillis())
                val outcome = pushSingleQueueItem(uid, item, forceOverwrite = false)
                when (outcome) {
                    PushOutcome.SYNCED -> pushed++
                    PushOutcome.CONFLICT -> conflicts++
                    PushOutcome.FAILED -> failed++
                }
            }

            val pulled = pullAndReconcileFromCloud(uid)
            val finishTime = System.currentTimeMillis()
            val summary = buildString {
                append("Synced $pushed up, $pulled down")
                if (conflicts > 0) append(" • $conflicts conflict(s)")
                if (failed > 0) append(" • $failed retry pending")
            }

            syncDao.upsertCheckpoint(
                SyncCheckpointEntity(
                    firebaseUid = uid,
                    googleEmail = auth.currentUser?.email ?: userEmail,
                    lastPullAtMillis = finishTime,
                    lastPushAtMillis = finishTime,
                    lastResultSummary = summary
                )
            )
            Result.success(
                SyncExecutionReport(
                    pushedCount = pushed,
                    pulledCount = pulled,
                    conflictCount = conflicts,
                    failedCount = failed,
                    summary = summary
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/$uid")
            Result.failure(e)
        }
    }

    suspend fun resolveConflictKeepLocal(conflict: SyncConflictEntity): Result<Unit> = withContext(Dispatchers.IO) {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return@withContext Result.failure(e)
        }
        return@withContext try {
            val now = System.currentTimeMillis()
            syncDao.deleteConflict(conflict.entityType, conflict.entityId)
            syncDao.resetQueueItemToPending(conflict.entityType, conflict.entityId, now)
            val queueItem = SyncQueueEntity(
                entityType = conflict.entityType,
                entityId = conflict.entityId,
                farmId = conflict.farmId,
                title = conflict.title,
                operation = SyncOperation.UPSERT,
                status = SyncQueueStatus.SYNCING,
                clientUpdatedAt = now,
                updatedAt = now
            )
            syncDao.enqueue(queueItem)
            val outcome = pushSingleQueueItem(uid, queueItem, forceOverwrite = true)
            if (outcome == PushOutcome.SYNCED) Result.success(Unit)
            else Result.failure(IllegalStateException("Retry required pushing resolved record."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/$uid")
            Result.failure(e)
        }
    }

    suspend fun resolveConflictUseCloud(conflict: SyncConflictEntity): Result<Unit> = withContext(Dispatchers.IO) {
        return@withContext try {
            val json = JSONObject(conflict.cloudPayloadJson)
            applyCloudJsonToRoom(conflict.entityType, conflict.entityId, json)
            syncDao.deleteConflict(conflict.entityType, conflict.entityId)
            syncDao.markEntitySynced(conflict.entityType, conflict.entityId, System.currentTimeMillis())
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private suspend fun upsertCloudUserProfile(
        uid: String,
        email: String,
        fullName: String,
        role: UserRole,
        activeFarmId: String?,
        lastSyncedAtMillis: Long
    ) {
        val docRef = db.collection("users").document(uid)
        val snap = docRef.get().await()
        val cleanEmail = (auth.currentUser?.email ?: email).trim().take(200).ifBlank { "farmer@shambahub.ug" }
        val cleanName = fullName.trim().take(120).ifBlank { "ShambaHub Farmer" }
        val cleanActiveFarm = activeFarmId?.takeIf { isValidFirestoreId(it) }

        if (!snap.exists()) {
            val createMap = mapOf(
                "userId" to uid,
                "email" to cleanEmail,
                "fullName" to cleanName,
                "role" to role.name,
                "activeFarmId" to cleanActiveFarm,
                "lastSyncedAtMillis" to lastSyncedAtMillis,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            docRef.set(createMap).await()
        } else {
            val updateMap = mapOf(
                "email" to cleanEmail,
                "fullName" to cleanName,
                "role" to role.name,
                "activeFarmId" to cleanActiveFarm,
                "lastSyncedAtMillis" to lastSyncedAtMillis,
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            docRef.update(updateMap).await()
        }
    }

    private enum class PushOutcome { SYNCED, CONFLICT, FAILED }

    private suspend fun pushSingleQueueItem(
        uid: String,
        item: SyncQueueEntity,
        forceOverwrite: Boolean
    ): PushOutcome {
        if (!isValidFirestoreId(uid) || !isValidFirestoreId(item.entityId)) {
            syncDao.markFailed(item.id, "Invalid document identifier format.")
            return PushOutcome.FAILED
        }
        val collectionName = collectionForEntityType(item.entityType)
        // Records of a shared farm live in the shared farm; the farm document itself is described by sharedFarms/{id}.
        val sharedLink = syncDao.getSharedLink(item.farmId)
        if (sharedLink != null && item.entityType == SyncEntityType.FARM) {
            syncDao.markSynced(item.id)
            return PushOutcome.SYNCED
        }
        val docRef = (if (sharedLink != null) db.collection("sharedFarms").document(item.farmId) else db.collection("users").document(uid))
            .collection(collectionName).document(item.entityId)

        return try {
            if (item.operation == SyncOperation.DELETE) {
                docRef.delete().await()
                syncDao.markSynced(item.id)
                PushOutcome.SYNCED
            } else {
                val payload = buildFirestorePayload(uid, item.entityType, item.entityId, item.clientUpdatedAt)
                if (payload == null) {
                    syncDao.markSynced(item.id)
                    return PushOutcome.SYNCED
                }
                val remoteSnap = docRef.get().await()
                if (!remoteSnap.exists()) {
                    docRef.set(payload.createMap).await()
                    syncDao.markSynced(item.id)
                    PushOutcome.SYNCED
                } else {
                    val remoteClientUpdated = remoteSnap.getLong("clientUpdatedAt") ?: 0L
                    if (!forceOverwrite && remoteClientUpdated > item.clientUpdatedAt) {
                        val cloudJson = snapshotToJson(remoteSnap)
                        syncDao.insertConflict(
                            SyncConflictEntity(
                                entityType = item.entityType,
                                entityId = item.entityId,
                                farmId = item.farmId,
                                title = item.title,
                                localSummary = "Local edit (${formatShortDelta(item.clientUpdatedAt)})",
                                cloudSummary = "Cloud version (${formatShortDelta(remoteClientUpdated)})",
                                cloudPayloadJson = cloudJson.toString(),
                                localUpdatedAt = item.clientUpdatedAt,
                                cloudUpdatedAt = remoteClientUpdated
                            )
                        )
                        syncDao.markConflict(item.id, "Newer record exists in Cloud Firestore.")
                        PushOutcome.CONFLICT
                    } else {
                        docRef.update(payload.updateMap).await()
                        syncDao.markSynced(item.id)
                        PushOutcome.SYNCED
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val op = if (item.operation == SyncOperation.DELETE) OperationType.DELETE else OperationType.WRITE
            handleFirestoreError(e, op, docRef.path)
            syncDao.markFailed(item.id, e.localizedMessage ?: "Cloud write error")
            PushOutcome.FAILED
        }
    }

    private data class PayloadPair(
        val createMap: Map<String, Any>,
        val updateMap: Map<String, Any>
    )

    @Suppress("UNCHECKED_CAST")
    private suspend fun buildFirestorePayload(
        uid: String,
        entityType: SyncEntityType,
        entityId: String,
        queueClientUpdatedAt: Long
    ): PayloadPair? {
        val rawFull: Map<String, Any?> = when (entityType) {
            SyncEntityType.FARM -> {
                val e = syncDao.getFarmById(entityId) ?: return null
                mapOf(
                    "userId" to uid,
                    "name" to e.name.trim().take(120).ifBlank { "Unnamed Farm" },
                    "location" to e.location.trim().take(200),
                    "district" to e.district.trim().take(80).ifBlank { "Uganda" },
                    "farmType" to e.farmType.name,
                    "primaryPoultryType" to e.primaryPoultryType.name.take(40),
                    "approximateBirds" to e.approximateBirds.coerceAtLeast(0),
                    "productionGoal" to e.productionGoal.trim().take(300),
                    "currency" to e.currency.takeIf { it in setOf("UGX", "KES", "TZS", "USD") }.let { it ?: "UGX" },
                    "farmSize" to e.farmSize.coerceAtLeast(0.0),
                    "sizeUnit" to e.sizeUnit.trim().take(30).ifBlank { "Acres" },
                    "ownershipType" to e.ownershipType.trim().take(60),
                    "managerName" to e.managerName.trim().take(120),
                    "archived" to e.isArchived,
                    "clientUpdatedAt" to maxOf(e.updatedAt, queueClientUpdatedAt)
                )
            }
            SyncEntityType.ENTERPRISE -> {
                val e = syncDao.getEnterpriseById(entityId) ?: return null
                mapOf(
                    "userId" to uid,
                    "farmId" to e.farmId,
                    "name" to e.name.trim().take(120).ifBlank { "Enterprise" },
                    "category" to e.category.name.take(40),
                    "description" to e.description.trim().take(300),
                    "locationOrArea" to e.locationOrArea.trim().take(150),
                    "startDate" to e.startDate.coerceAtLeast(0L),
                    "status" to e.status.name,
                    "assignedManagerName" to e.assignedManagerName.trim().take(120),
                    "clientUpdatedAt" to maxOf(e.updatedAt, queueClientUpdatedAt)
                )
            }
            SyncEntityType.LIVESTOCK_GROUP -> {
                val e = syncDao.getLivestockById(entityId) ?: return null
                mapOf(
                    "userId" to uid,
                    "farmId" to e.farmId,
                    "enterpriseId" to e.enterpriseId,
                    "name" to e.name.trim().take(120).ifBlank { "Herd Group" },
                    "species" to e.species.name.take(40),
                    "categoryLabel" to e.categoryLabel.trim().take(120).ifBlank { "Livestock" },
                    "initialCount" to e.initialCount.coerceAtLeast(0),
                    "currentCount" to e.currentCount.coerceAtLeast(0),
                    "breedingCount" to e.breedingCount.coerceAtLeast(0),
                    "offspringCount" to e.offspringCount.coerceAtLeast(0),
                    "avgWeightKg" to e.avgWeightKg.coerceAtLeast(0.0),
                    "feedConsumedKg" to e.feedConsumedKg.coerceAtLeast(0.0),
                    "housingArea" to e.housingArea.trim().take(120),
                    "healthStatus" to e.healthStatus.trim().take(120),
                    "notes" to e.notes.trim().take(500),
                    "clientUpdatedAt" to maxOf(e.updatedAt, queueClientUpdatedAt)
                )
            }
            SyncEntityType.CROP_CYCLE -> {
                val e = syncDao.getCropCycleById(entityId) ?: return null
                mapOf(
                    "userId" to uid,
                    "farmId" to e.farmId,
                    "enterpriseId" to e.enterpriseId,
                    "cropName" to e.cropName.trim().take(120).ifBlank { "Crop Cycle" },
                    "variety" to e.variety.trim().take(120),
                    "fieldLocation" to e.fieldLocation.trim().take(120),
                    "cultivatedArea" to e.cultivatedArea.coerceAtLeast(0.0),
                    "areaUnit" to e.areaUnit.trim().take(30).ifBlank { "Acres" },
                    "plantingDate" to e.plantingDate.coerceAtLeast(0L),
                    "expectedHarvestDate" to e.expectedHarvestDate?.coerceAtLeast(0L),
                    "fertilizerApplied" to e.fertilizerApplied.trim().take(200),
                    "irrigationSchedule" to e.irrigationSchedule.trim().take(200),
                    "pestDiseaseNotes" to e.pestDiseaseNotes.trim().take(300),
                    "harvestedQuantityKg" to e.harvestedQuantityKg.coerceAtLeast(0.0),
                    "status" to e.status.name,
                    "notes" to e.notes.trim().take(500),
                    "clientUpdatedAt" to maxOf(e.updatedAt, queueClientUpdatedAt)
                )
            }
            SyncEntityType.POULTRY_BATCH -> {
                val e = syncDao.getPoultryBatchById(entityId) ?: return null
                mapOf(
                    "userId" to uid,
                    "farmId" to e.farmId,
                    "enterpriseId" to e.enterpriseId?.takeIf { isValidFirestoreId(it) },
                    "batchName" to e.batchName.trim().take(120).ifBlank { "Batch" },
                    "breedId" to e.breedId.trim().take(128).ifBlank { "custom" },
                    "breedName" to e.breedName.trim().take(120).ifBlank { "Poultry" },
                    "birdType" to e.birdType.name.take(40),
                    "initialQuantity" to e.initialQuantity.coerceAtLeast(0),
                    "currentQuantity" to e.currentQuantity.coerceAtLeast(0),
                    "acquisitionDate" to e.acquisitionDate.coerceAtLeast(0L),
                    "ageInWeeksAtAcquisition" to e.ageInWeeksAtAcquisition.coerceAtLeast(0),
                    "housingLocation" to e.housingLocation.trim().take(120),
                    "costPerBird" to e.costPerBird.coerceAtLeast(0.0),
                    "totalAcquisitionCost" to e.totalAcquisitionCost.coerceAtLeast(0.0),
                    "supplier" to e.supplier.trim().take(120),
                    "status" to e.status.name,
                    "notes" to e.notes.trim().take(500),
                    "clientUpdatedAt" to maxOf(e.createdAt, queueClientUpdatedAt)
                )
            }
            SyncEntityType.TRANSACTION -> {
                val e = syncDao.getTransactionById(entityId) ?: return null
                mapOf(
                    "userId" to uid,
                    "farmId" to e.farmId,
                    "enterpriseId" to e.enterpriseId?.takeIf { isValidFirestoreId(it) },
                    "type" to e.type.name,
                    "category" to e.category.trim().take(80).ifBlank { "General" },
                    "description" to e.description.trim().take(300),
                    "amount" to e.amount.coerceAtLeast(0.0),
                    "amountMinor" to MoneyMath.effectiveMinor(e).coerceAtLeast(0L),
                    "paymentMethod" to e.paymentMethod.trim().take(60).ifBlank { "Cash" },
                    "counterpartyName" to e.counterpartyName.trim().take(120),
                    "referenceCode" to e.referenceCode.trim().take(80),
                    "taxable" to e.isTaxable,
                    "taxAmountMinor" to e.taxAmountMinor.coerceAtLeast(0L),
                    "date" to e.date.coerceAtLeast(0L),
                    "clientUpdatedAt" to maxOf(e.date, queueClientUpdatedAt)
                )
            }
            SyncEntityType.BUDGET -> {
                val e = syncDao.getBudgetById(entityId) ?: return null
                mapOf(
                    "userId" to uid,
                    "farmId" to e.farmId,
                    "enterpriseId" to e.enterpriseId?.takeIf { isValidFirestoreId(it) },
                    "category" to e.category.trim().take(80).ifBlank { "Budget" },
                    "periodLabel" to e.periodLabel.trim().take(60).ifBlank { "Monthly" },
                    "allocatedMinor" to e.allocatedMinor.coerceAtLeast(0L),
                    "alertThresholdPct" to e.alertThresholdPct.coerceIn(1, 100),
                    "notes" to e.notes.trim().take(500),
                    "clientUpdatedAt" to maxOf(e.updatedAt, queueClientUpdatedAt)
                )
            }
            SyncEntityType.INVOICE -> {
                val e = syncDao.getInvoiceById(entityId) ?: return null
                mapOf(
                    "userId" to uid,
                    "farmId" to e.farmId,
                    "enterpriseId" to e.enterpriseId?.takeIf { isValidFirestoreId(it) },
                    "invoiceType" to e.invoiceType.name,
                    "invoiceNumber" to e.invoiceNumber.trim().take(60).ifBlank { "INV-000" },
                    "counterpartyName" to e.counterpartyName.trim().take(120).ifBlank { "Customer" },
                    "counterpartyPhone" to e.counterpartyPhone.trim().take(40),
                    "description" to e.description.trim().take(300),
                    "totalMinor" to e.totalMinor.coerceAtLeast(0L),
                    "paidMinor" to e.paidMinor.coerceAtLeast(0L),
                    "dueDate" to e.dueDate.coerceAtLeast(0L),
                    "status" to e.status.name,
                    "notes" to e.notes.trim().take(500),
                    "clientUpdatedAt" to maxOf(e.updatedAt, queueClientUpdatedAt)
                )
            }
            SyncEntityType.FEED_INVENTORY -> {
                val e = syncDao.getFeedInventoryById(entityId) ?: return null
                mapOf(
                    "userId" to uid,
                    "farmId" to e.farmId,
                    "activityType" to "FEED_INVENTORY",
                    "title" to e.feedType.trim().take(160).ifBlank { "Feed Stock" },
                    "subtitle" to "Feed Inventory",
                    "referenceId" to e.id,
                    "primaryMetric" to e.openingKg.coerceAtLeast(0.0),
                    "secondaryMetric" to e.purchasedKg.coerceAtLeast(0.0),
                    "tertiaryMetric" to e.consumedKg.coerceAtLeast(0.0),
                    "unitCost" to e.costPerKg.coerceAtLeast(0.0),
                    "completed" to true,
                    "notes" to "",
                    "activityDate" to e.updatedAt.coerceAtLeast(0L),
                    "clientUpdatedAt" to maxOf(e.updatedAt, queueClientUpdatedAt)
                )
            }
            SyncEntityType.VACCINATION -> {
                val e = syncDao.getVaccinationById(entityId) ?: return null
                mapOf(
                    "userId" to uid,
                    "farmId" to e.farmId,
                    "activityType" to "VACCINATION",
                    "title" to e.vaccineName.trim().take(160).ifBlank { "Vaccination" },
                    "subtitle" to e.timingLabel.trim().take(200),
                    "referenceId" to e.id,
                    "primaryMetric" to 0.0,
                    "secondaryMetric" to 0.0,
                    "tertiaryMetric" to 0.0,
                    "unitCost" to 0.0,
                    "completed" to e.isCompleted,
                    "notes" to e.administrationMethod.trim().take(500),
                    "activityDate" to (e.completedDate ?: 0L).coerceAtLeast(0L),
                    "clientUpdatedAt" to queueClientUpdatedAt
                )
            }
            SyncEntityType.EGG_COLLECTION -> {
                val e = syncDao.getEggCollectionById(entityId) ?: return null
                mapOf(
                    "userId" to uid,
                    "farmId" to e.farmId,
                    "activityType" to "EGG_COLLECTION",
                    "title" to e.batchName.trim().take(160).ifBlank { "Flock" },
                    "subtitle" to e.batchId.trim().take(200),
                    "referenceId" to e.batchId.trim().take(128),
                    "primaryMetric" to e.goodEggs.coerceAtLeast(0).toDouble(),
                    "secondaryMetric" to e.brokenEggs.coerceAtLeast(0).toDouble(),
                    "tertiaryMetric" to e.spoiledEggs.coerceAtLeast(0).toDouble(),
                    "unitCost" to 0.0,
                    "completed" to true,
                    "notes" to e.notes.trim().take(500),
                    "activityDate" to e.date.coerceAtLeast(0L),
                    "clientUpdatedAt" to maxOf(e.date, queueClientUpdatedAt)
                )
            }
            SyncEntityType.MORTALITY -> {
                val e = syncDao.getMortalityById(entityId) ?: return null
                mapOf(
                    "userId" to uid,
                    "farmId" to e.farmId,
                    "activityType" to "MORTALITY",
                    "title" to e.batchName.trim().take(160).ifBlank { "Mortality" },
                    "subtitle" to e.suspectedCause.trim().take(200),
                    "referenceId" to e.batchId.trim().take(128),
                    "primaryMetric" to e.numberOfBirds.coerceAtLeast(0).toDouble(),
                    "secondaryMetric" to e.ageInWeeks.coerceAtLeast(0).toDouble(),
                    "tertiaryMetric" to 0.0,
                    "unitCost" to 0.0,
                    "completed" to true,
                    "notes" to "${e.symptoms} | ${e.notes} | ${e.recordedBy}".trim().take(500),
                    "activityDate" to e.date.coerceAtLeast(0L),
                    "clientUpdatedAt" to maxOf(e.date, queueClientUpdatedAt)
                )
            }
            SyncEntityType.HEALTH_RECORD,
            SyncEntityType.FARM_TASK,
            SyncEntityType.SUPPLY_ITEM,
            SyncEntityType.CUSTOMER_ACCOUNT -> buildModule4CloudPayload(syncDao, uid, entityType, entityId, queueClientUpdatedAt) ?: return null
        }

        val createMap = (rawFull + mapOf(
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )).filterValues { it != null } as Map<String, Any>

        val immutableKeys = when (entityType) {
            SyncEntityType.FARM -> setOf("userId")
            SyncEntityType.LIVESTOCK_GROUP, SyncEntityType.CROP_CYCLE -> setOf("userId", "farmId", "enterpriseId")
            else -> setOf("userId", "farmId")
        }
        val updateMap = (rawFull.filterKeys { it !in immutableKeys } + mapOf(
            "updatedAt" to FieldValue.serverTimestamp()
        )).filterValues { it != null } as Map<String, Any>

        return PayloadPair(createMap, updateMap)
    }

    /**
     * Before anything is pushed or pulled: a farm I joined may have changed my role or removed me. A removal wipes the
     * local copy (and its queued changes); a role change updates my switches. Offline or other errors change nothing.
     */
    private suspend fun reconcileSharedMemberships(uid: String) {
        val local = SharedFarmLocal(syncDao)
        for (link in syncDao.getSharedLinks().filter { !it.isOwner }) {
            val snap = try {
                db.collection("sharedFarms").document(link.farmId).collection("members").document(uid).get().await()
            } catch (e: CancellationException) {
                throw e
            } catch (e: FirebaseFirestoreException) {
                if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) null else continue
            } catch (e: Exception) {
                continue
            }
            if (snap == null || !snap.exists()) {
                local.forget(link.farmId)
            } else {
                val switches = SharedFarmDocs.SWITCHES.associateWith { snap.getBoolean(it) == true }
                local.applyMembership(link.farmId, link.localUserId, SharedMember(uid, snap.getString("email").orEmpty(), snap.getString("name").orEmpty(), snap.getString("roleLabel").orEmpty(), switches))
            }
        }
    }

    private suspend fun pullAndReconcileFromCloud(uid: String): Int {
        var pulledCount = 0
        val base = db.collection("users").document(uid)
        pulledCount += pullFarms(uid)
        pulledCount += pullEnterprises(base)
        pulledCount += pullPoultryBatches(base)
        pulledCount += pullTransactions(base)
        pulledCount += pullBudgets(base)
        pulledCount += pullInvoices(base)
        pulledCount += pullModule4Collections(db, syncDao, base)
        pulledCount += pullSharedFarms()
        return pulledCount
    }

    /**
     * Records of every shared farm this device belongs to. A role that may not read a collection gets PERMISSION_DENIED
     * for it from the rules; that is expected, so each collection is pulled independently and denials just yield nothing.
     */
    private suspend fun pullSharedFarms(): Int {
        var count = 0
        for (link in syncDao.getSharedLinks()) {
            val base = db.collection("sharedFarms").document(link.farmId)
            count += pullEnterprises(base) + pullPoultryBatches(base) + pullTransactions(base) + pullBudgets(base) +
                pullInvoices(base) + pullModule4Collections(db, syncDao, base) + pullSharedOnlyCollections(base)
        }
        return count
    }

    private suspend fun pullSharedOnlyCollections(base: DocumentReference): Int = SharedRecordPuller(syncDao).pullAll(base)

    private suspend fun pullFarms(uid: String): Int {
        val path = "users/$uid/farms"
        return try {
            val snap = db.collection("users").document(uid).collection("farms").get().await()
            var count = 0
            for (doc in snap.documents) {
                val remoteUpdated = doc.getLong("clientUpdatedAt") ?: 0L
                val local = syncDao.getFarmById(doc.id)
                if (local == null || remoteUpdated > local.updatedAt) {
                    applyFarmDoc(doc)
                    count++
                }
            }
            count
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (e is FirebaseFirestoreException) handleFirestoreError(e, OperationType.LIST, path)
            0
        }
    }

    private suspend fun pullEnterprises(base: DocumentReference): Int {
        val path = base.path + "/enterprises"
        return try {
            val snap = base.collection("enterprises").get().await()
            var count = 0
            for (doc in snap.documents) {
                val remoteUpdated = doc.getLong("clientUpdatedAt") ?: 0L
                val local = syncDao.getEnterpriseById(doc.id)
                if (local == null || remoteUpdated > local.updatedAt) {
                    applyEnterpriseDoc(doc)
                    count++
                }
            }
            count
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (e is FirebaseFirestoreException) handleFirestoreError(e, OperationType.LIST, path)
            0
        }
    }

    private suspend fun pullPoultryBatches(base: DocumentReference): Int {
        val path = base.path + "/poultryBatches"
        return try {
            val snap = base.collection("poultryBatches").get().await()
            var count = 0
            for (doc in snap.documents) {
                val local = syncDao.getPoultryBatchById(doc.id)
                if (local == null || (doc.getLong("clientUpdatedAt") ?: 0L) > local.createdAt) {
                    applyPoultryBatchDoc(doc)
                    count++
                }
            }
            count
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (e is FirebaseFirestoreException) handleFirestoreError(e, OperationType.LIST, path)
            0
        }
    }

    private suspend fun pullTransactions(base: DocumentReference): Int {
        val path = base.path + "/financialTransactions"
        return try {
            val snap = base.collection("financialTransactions").get().await()
            var count = 0
            for (doc in snap.documents) {
                if (syncDao.getTransactionById(doc.id) == null) {
                    applyTransactionDoc(doc)
                    count++
                }
            }
            count
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (e is FirebaseFirestoreException) handleFirestoreError(e, OperationType.LIST, path)
            0
        }
    }

    private suspend fun pullBudgets(base: DocumentReference): Int {
        val path = base.path + "/financialBudgets"
        return try {
            val snap = base.collection("financialBudgets").get().await()
            var count = 0
            for (doc in snap.documents) {
                val remoteUpdated = doc.getLong("clientUpdatedAt") ?: 0L
                val local = syncDao.getBudgetById(doc.id)
                if (local == null || remoteUpdated > local.updatedAt) {
                    applyBudgetDoc(doc)
                    count++
                }
            }
            count
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (e is FirebaseFirestoreException) handleFirestoreError(e, OperationType.LIST, path)
            0
        }
    }

    private suspend fun pullInvoices(base: DocumentReference): Int {
        val path = base.path + "/financialInvoices"
        return try {
            val snap = base.collection("financialInvoices").get().await()
            var count = 0
            for (doc in snap.documents) {
                val remoteUpdated = doc.getLong("clientUpdatedAt") ?: 0L
                val local = syncDao.getInvoiceById(doc.id)
                if (local == null || remoteUpdated > local.updatedAt) {
                    applyInvoiceDoc(doc)
                    count++
                }
            }
            count
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (e is FirebaseFirestoreException) handleFirestoreError(e, OperationType.LIST, path)
            0
        }
    }

    private suspend fun applyFarmDoc(doc: DocumentSnapshot) {
        val uid = auth.currentUser?.uid ?: doc.getString("userId") ?: ""
        val existing = syncDao.getFarmById(doc.id)
        syncDao.upsertFarm(
            FarmEntity(
                id = doc.id,
                ownerUserId = existing?.ownerUserId ?: uid,
                name = doc.getString("name") ?: return,
                location = doc.getString("location") ?: "",
                district = doc.getString("district") ?: "Uganda",
                farmType = enumValues<FarmType>().firstOrNull { it.name == doc.getString("farmType") } ?: FarmType.MIXED,
                primaryPoultryType = enumValues<BirdType>().firstOrNull { it.name == doc.getString("primaryPoultryType") } ?: BirdType.LAYERS,
                approximateBirds = (doc.getLong("approximateBirds") ?: 0L).toInt(),
                productionGoal = doc.getString("productionGoal") ?: "",
                currency = doc.getString("currency") ?: "UGX",
                farmSize = doc.getDouble("farmSize") ?: 0.0,
                sizeUnit = doc.getString("sizeUnit") ?: "Acres",
                ownershipType = doc.getString("ownershipType") ?: "Owner-Operated",
                managerName = doc.getString("managerName") ?: "",
                isArchived = doc.getBoolean("archived") ?: false,
                createdAt = existing?.createdAt ?: System.currentTimeMillis(),
                updatedAt = doc.getLong("clientUpdatedAt") ?: System.currentTimeMillis()
            )
        )
    }

    private suspend fun applyEnterpriseDoc(doc: DocumentSnapshot) {
        val farmId = doc.getString("farmId") ?: return
        syncDao.getFarmById(farmId) ?: return
        syncDao.upsertEnterprise(
            EnterpriseEntity(
                id = doc.id,
                farmId = farmId,
                name = doc.getString("name") ?: return,
                category = enumValues<EnterpriseCategory>().firstOrNull { it.name == doc.getString("category") } ?: EnterpriseCategory.POULTRY,
                description = doc.getString("description") ?: "",
                locationOrArea = doc.getString("locationOrArea") ?: "",
                startDate = doc.getLong("startDate") ?: System.currentTimeMillis(),
                status = enumValues<EnterpriseStatus>().firstOrNull { it.name == doc.getString("status") } ?: EnterpriseStatus.ACTIVE,
                assignedManagerName = doc.getString("assignedManagerName") ?: "",
                updatedAt = doc.getLong("clientUpdatedAt") ?: System.currentTimeMillis()
            )
        )
    }

    private suspend fun applyPoultryBatchDoc(doc: DocumentSnapshot) {
        val farmId = doc.getString("farmId") ?: return
        syncDao.upsertPoultryBatch(
            PoultryBatchEntity(
                id = doc.id,
                farmId = farmId,
                enterpriseId = doc.getString("enterpriseId"),
                batchName = doc.getString("batchName") ?: return,
                breedId = doc.getString("breedId") ?: "breed_isa_brown",
                breedName = doc.getString("breedName") ?: "ISA Brown",
                birdType = enumValues<BirdType>().firstOrNull { it.name == doc.getString("birdType") } ?: BirdType.LAYERS,
                initialQuantity = (doc.getLong("initialQuantity") ?: 0L).toInt(),
                currentQuantity = (doc.getLong("currentQuantity") ?: 0L).toInt(),
                acquisitionDate = doc.getLong("acquisitionDate") ?: System.currentTimeMillis(),
                ageInWeeksAtAcquisition = (doc.getLong("ageInWeeksAtAcquisition") ?: 1L).toInt(),
                housingLocation = doc.getString("housingLocation") ?: "",
                costPerBird = doc.getDouble("costPerBird") ?: 0.0,
                totalAcquisitionCost = doc.getDouble("totalAcquisitionCost") ?: 0.0,
                supplier = doc.getString("supplier") ?: "",
                status = enumValues<BatchStatus>().firstOrNull { it.name == doc.getString("status") } ?: BatchStatus.ACTIVE,
                notes = doc.getString("notes") ?: ""
            )
        )
    }

    private suspend fun applyTransactionDoc(doc: DocumentSnapshot) {
        val farmId = doc.getString("farmId") ?: return
        syncDao.upsertTransaction(
            FinancialTransactionEntity(
                id = doc.id,
                farmId = farmId,
                enterpriseId = doc.getString("enterpriseId"),
                type = enumValues<TransactionType>().firstOrNull { it.name == doc.getString("type") } ?: TransactionType.INCOME,
                category = doc.getString("category") ?: "General",
                description = doc.getString("description") ?: "",
                amount = doc.getDouble("amount") ?: 0.0,
                amountMinor = doc.getLong("amountMinor") ?: 0L,
                paymentMethod = doc.getString("paymentMethod") ?: "Cash",
                counterpartyName = doc.getString("counterpartyName") ?: "",
                referenceCode = doc.getString("referenceCode") ?: "",
                isTaxable = doc.getBoolean("taxable") ?: false,
                taxAmountMinor = doc.getLong("taxAmountMinor") ?: 0L,
                date = doc.getLong("date") ?: System.currentTimeMillis()
            )
        )
    }

    private suspend fun applyBudgetDoc(doc: DocumentSnapshot) {
        val farmId = doc.getString("farmId") ?: return
        syncDao.getFarmById(farmId) ?: return
        syncDao.upsertBudget(
            FinancialBudgetEntity(
                id = doc.id,
                farmId = farmId,
                enterpriseId = doc.getString("enterpriseId"),
                category = doc.getString("category") ?: return,
                periodLabel = doc.getString("periodLabel") ?: "Monthly",
                allocatedMinor = doc.getLong("allocatedMinor") ?: 0L,
                alertThresholdPct = (doc.getLong("alertThresholdPct") ?: 85L).toInt(),
                notes = doc.getString("notes") ?: "",
                updatedAt = doc.getLong("clientUpdatedAt") ?: System.currentTimeMillis()
            )
        )
    }

    private suspend fun applyInvoiceDoc(doc: DocumentSnapshot) {
        val farmId = doc.getString("farmId") ?: return
        syncDao.getFarmById(farmId) ?: return
        syncDao.upsertInvoice(
            FinancialInvoiceEntity(
                id = doc.id,
                farmId = farmId,
                enterpriseId = doc.getString("enterpriseId"),
                invoiceType = enumValues<InvoiceType>().firstOrNull { it.name == doc.getString("invoiceType") } ?: InvoiceType.RECEIVABLE,
                invoiceNumber = doc.getString("invoiceNumber") ?: "INV-000",
                counterpartyName = doc.getString("counterpartyName") ?: "Customer",
                counterpartyPhone = doc.getString("counterpartyPhone") ?: "",
                description = doc.getString("description") ?: "",
                totalMinor = doc.getLong("totalMinor") ?: 0L,
                paidMinor = doc.getLong("paidMinor") ?: 0L,
                dueDate = doc.getLong("dueDate") ?: System.currentTimeMillis(),
                status = enumValues<InvoiceStatus>().firstOrNull { it.name == doc.getString("status") } ?: InvoiceStatus.UNPAID,
                notes = doc.getString("notes") ?: "",
                updatedAt = doc.getLong("clientUpdatedAt") ?: System.currentTimeMillis()
            )
        )
    }

    private suspend fun applyCloudJsonToRoom(type: SyncEntityType, id: String, json: JSONObject) {
        when (type) {
            SyncEntityType.FARM -> {
                val existing = syncDao.getFarmById(id) ?: return
                syncDao.upsertFarm(
                    existing.copy(
                        name = json.optString("name", existing.name),
                        district = json.optString("district", existing.district),
                        location = json.optString("location", existing.location),
                        farmType = enumValues<FarmType>().firstOrNull { it.name == json.optString("farmType") } ?: existing.farmType,
                        primaryPoultryType = enumValues<BirdType>().firstOrNull { it.name == json.optString("primaryPoultryType") } ?: existing.primaryPoultryType,
                        approximateBirds = if (json.has("approximateBirds")) json.optInt("approximateBirds", existing.approximateBirds) else existing.approximateBirds,
                        productionGoal = json.optString("productionGoal", existing.productionGoal),
                        currency = json.optString("currency", existing.currency),
                        farmSize = if (json.has("farmSize")) json.optDouble("farmSize", existing.farmSize) else existing.farmSize,
                        sizeUnit = json.optString("sizeUnit", existing.sizeUnit),
                        ownershipType = json.optString("ownershipType", existing.ownershipType),
                        managerName = json.optString("managerName", existing.managerName),
                        isArchived = json.optBoolean("archived", existing.isArchived),
                        updatedAt = json.optLong("clientUpdatedAt", System.currentTimeMillis())
                    )
                )
            }
            SyncEntityType.ENTERPRISE -> {
                val existing = syncDao.getEnterpriseById(id) ?: return
                syncDao.upsertEnterprise(
                    existing.copy(
                        name = json.optString("name", existing.name),
                        description = json.optString("description", existing.description),
                        status = enumValues<EnterpriseStatus>().firstOrNull { it.name == json.optString("status") } ?: existing.status,
                        updatedAt = json.optLong("clientUpdatedAt", System.currentTimeMillis())
                    )
                )
            }
            SyncEntityType.BUDGET -> {
                val existing = syncDao.getBudgetById(id) ?: return
                syncDao.upsertBudget(
                    existing.copy(
                        allocatedMinor = json.optLong("allocatedMinor", existing.allocatedMinor),
                        notes = json.optString("notes", existing.notes),
                        updatedAt = json.optLong("clientUpdatedAt", System.currentTimeMillis())
                    )
                )
            }
            SyncEntityType.INVOICE -> {
                val existing = syncDao.getInvoiceById(id) ?: return
                syncDao.upsertInvoice(
                    existing.copy(
                        paidMinor = json.optLong("paidMinor", existing.paidMinor),
                        status = enumValues<InvoiceStatus>().firstOrNull { it.name == json.optString("status") } ?: existing.status,
                        updatedAt = json.optLong("clientUpdatedAt", System.currentTimeMillis())
                    )
                )
            }
            else -> applyModule4CloudJsonToRoom(syncDao, type, id, json)
        }
    }

    private fun snapshotToJson(snap: DocumentSnapshot): JSONObject {
        val json = JSONObject()
        snap.data?.forEach { (k, v) ->
            if (k != "createdAt" && k != "updatedAt" && v != null) {
                json.put(k, v)
            }
        }
        return json
    }

    private fun collectionForEntityType(type: SyncEntityType): String = when (type) {
        SyncEntityType.FARM -> "farms"
        SyncEntityType.ENTERPRISE -> "enterprises"
        SyncEntityType.LIVESTOCK_GROUP -> "livestockGroups"
        SyncEntityType.CROP_CYCLE -> "cropCycles"
        SyncEntityType.POULTRY_BATCH -> "poultryBatches"
        SyncEntityType.TRANSACTION -> "financialTransactions"
        SyncEntityType.BUDGET -> "financialBudgets"
        SyncEntityType.INVOICE -> "financialInvoices"
        SyncEntityType.FEED_INVENTORY,
        SyncEntityType.VACCINATION,
        SyncEntityType.EGG_COLLECTION,
        SyncEntityType.MORTALITY -> "farmActivities"
        SyncEntityType.HEALTH_RECORD -> "healthRecords"
        SyncEntityType.FARM_TASK -> "farmTasks"
        SyncEntityType.SUPPLY_ITEM -> "supplyItems"
        SyncEntityType.CUSTOMER_ACCOUNT -> "customerAccounts"
    }

    private fun isValidFirestoreId(id: String): Boolean {
        return id.isNotEmpty() && id.length <= 128 && id.matches(Regex("^[a-zA-Z0-9_\\-]+$"))
    }

    private fun formatShortDelta(epochMs: Long): String {
        val mins = ((System.currentTimeMillis() - epochMs).coerceAtLeast(0L)) / 60_000L
        return when {
            mins < 1L -> "just now"
            mins < 60L -> "${mins}m ago"
            else -> "${mins / 60L}h ago"
        }
    }
}
