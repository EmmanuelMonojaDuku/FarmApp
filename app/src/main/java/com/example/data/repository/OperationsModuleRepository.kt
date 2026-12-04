package com.example.data.repository

import com.example.data.database.AuditLogDao
import com.example.data.database.FinanceAdvancedDao
import com.example.data.database.OperationsModuleDao
import com.example.data.database.SyncDao
import com.example.data.model.*
import kotlinx.coroutines.flow.Flow

class OperationsModuleRepository(
    private val opsModuleDao: OperationsModuleDao,
    private val financeAdvancedDao: FinanceAdvancedDao,
    private val auditLogDao: AuditLogDao,
    private val syncDao: SyncDao? = null
) {
    fun getHealthRecordsForFarm(farmId: String): Flow<List<HealthRecordEntity>> =
        opsModuleDao.getHealthRecordsForFarm(farmId)

    fun getTasksForFarm(farmId: String): Flow<List<FarmTaskEntity>> =
        opsModuleDao.getTasksForFarm(farmId)

    fun getSupplyItemsForFarm(farmId: String): Flow<List<SupplyItemEntity>> =
        opsModuleDao.getSupplyItemsForFarm(farmId)

    fun getAccountsForFarm(farmId: String): Flow<List<CustomerAccountEntity>> =
        financeAdvancedDao.getAccountsForFarm(farmId)

    suspend fun recordHealthEvent(
        farmId: String,
        enterpriseId: String?,
        subjectLabel: String,
        recordType: HealthRecordType,
        conditionOrTreatment: String,
        symptoms: String,
        medicationName: String,
        dosage: String,
        vetName: String,
        withdrawalDays: Int,
        costMinor: Long,
        notes: String,
        actorName: String
    ): HealthRecordEntity {
        val now = System.currentTimeMillis()
        val entity = HealthRecordEntity(
            farmId = farmId,
            enterpriseId = enterpriseId,
            subjectLabel = subjectLabel.trim().ifBlank { "General Flock" },
            recordType = recordType,
            conditionOrTreatment = conditionOrTreatment.trim(),
            symptoms = symptoms.trim(),
            medicationName = medicationName.trim(),
            dosage = dosage.trim(),
            vetName = vetName.trim(),
            withdrawalDays = withdrawalDays.coerceAtLeast(0),
            costMinor = costMinor.coerceAtLeast(0L),
            status = HealthRecordStatus.ACTIVE_TREATMENT,
            notes = notes.trim(),
            recordedBy = actorName,
            recordedAt = now,
            updatedAt = now
        )
        opsModuleDao.insertHealthRecord(entity)
        syncDao.enqueueUpsert(
            entityType = SyncEntityType.HEALTH_RECORD,
            entityId = entity.id,
            farmId = farmId,
            title = "${recordType.displayName}: ${entity.conditionOrTreatment}",
            clientUpdatedAt = now
        )
        auditLogDao.insertLog(
            AuditLogEntity(
                farmId = farmId,
                actorName = actorName,
                action = "HEALTH_RECORD_ADDED",
                details = "${recordType.displayName} for ${entity.subjectLabel}: ${entity.conditionOrTreatment}"
            )
        )
        return entity
    }

    suspend fun cycleHealthStatus(record: HealthRecordEntity, actorName: String): HealthRecordEntity {
        val next = when (record.status) {
            HealthRecordStatus.ACTIVE_TREATMENT -> HealthRecordStatus.MONITORING
            HealthRecordStatus.MONITORING -> HealthRecordStatus.RESOLVED
            HealthRecordStatus.RESOLVED -> HealthRecordStatus.ACTIVE_TREATMENT
        }
        val updated = record.copy(status = next, updatedAt = System.currentTimeMillis())
        opsModuleDao.updateHealthRecord(updated)
        syncDao.enqueueUpsert(
            entityType = SyncEntityType.HEALTH_RECORD,
            entityId = updated.id,
            farmId = updated.farmId,
            title = "${updated.recordType.displayName}: ${updated.conditionOrTreatment}",
            clientUpdatedAt = updated.updatedAt
        )
        auditLogDao.insertLog(
            AuditLogEntity(
                farmId = updated.farmId,
                actorName = actorName,
                action = "HEALTH_STATUS_UPDATED",
                details = "${updated.conditionOrTreatment} -> ${next.displayName}"
            )
        )
        return updated
    }

    suspend fun createTask(
        farmId: String,
        enterpriseId: String?,
        title: String,
        description: String,
        category: TaskCategory,
        priority: TaskPriority,
        assigneeName: String,
        dueInHours: Int,
        isRecurringDaily: Boolean,
        actorName: String
    ): FarmTaskEntity {
        val now = System.currentTimeMillis()
        val task = FarmTaskEntity(
            farmId = farmId,
            enterpriseId = enterpriseId,
            title = title.trim(),
            description = description.trim(),
            category = category,
            priority = priority,
            assigneeName = assigneeName.trim().ifBlank { "Farm Team" },
            dueAtMillis = now + dueInHours.coerceAtLeast(1) * 3_600_000L,
            isRecurringDaily = isRecurringDaily,
            isCompleted = false,
            createdAt = now,
            updatedAt = now
        )
        opsModuleDao.insertTask(task)
        syncDao.enqueueUpsert(
            entityType = SyncEntityType.FARM_TASK,
            entityId = task.id,
            farmId = farmId,
            title = task.title,
            clientUpdatedAt = now
        )
        auditLogDao.insertLog(
            AuditLogEntity(
                farmId = farmId,
                actorName = actorName,
                action = "FARM_TASK_CREATED",
                details = "[${priority.displayName}] ${task.title}"
            )
        )
        return task
    }

    suspend fun toggleTaskCompleted(task: FarmTaskEntity, actorName: String): FarmTaskEntity {
        val now = System.currentTimeMillis()
        val nextCompleted = !task.isCompleted
        val updated = task.copy(
            isCompleted = nextCompleted,
            completedAtMillis = if (nextCompleted) now else null,
            updatedAt = now
        )
        opsModuleDao.updateTask(updated)
        syncDao.enqueueUpsert(
            entityType = SyncEntityType.FARM_TASK,
            entityId = updated.id,
            farmId = updated.farmId,
            title = updated.title,
            clientUpdatedAt = now
        )
        auditLogDao.insertLog(
            AuditLogEntity(
                farmId = updated.farmId,
                actorName = actorName,
                action = if (nextCompleted) "FARM_TASK_COMPLETED" else "FARM_TASK_REOPENED",
                details = updated.title
            )
        )
        return updated
    }

    suspend fun deleteTask(task: FarmTaskEntity, actorName: String) {
        opsModuleDao.deleteTask(task.id)
        syncDao.enqueueDelete(SyncEntityType.FARM_TASK, task.id, task.farmId, task.title)
        auditLogDao.insertLog(
            AuditLogEntity(
                farmId = task.farmId,
                actorName = actorName,
                action = "FARM_TASK_DELETED",
                details = task.title
            )
        )
    }

    suspend fun addOrRestockSupply(
        farmId: String,
        enterpriseId: String?,
        name: String,
        category: SupplyCategory,
        addedQty: Double,
        unit: String,
        reorderLevel: Double,
        unitCostMinor: Long,
        supplierName: String,
        notes: String,
        existingItem: SupplyItemEntity?,
        actorName: String
    ): SupplyItemEntity {
        val now = System.currentTimeMillis()
        val saved = if (existingItem != null) {
            existingItem.copy(
                quantity = (existingItem.quantity + addedQty).coerceAtLeast(0.0),
                unitCostMinor = if (unitCostMinor > 0L) unitCostMinor else existingItem.unitCostMinor,
                supplierName = supplierName.ifBlank { existingItem.supplierName },
                updatedAt = now
            ).also { opsModuleDao.updateSupplyItem(it) }
        } else {
            SupplyItemEntity(
                farmId = farmId,
                enterpriseId = enterpriseId,
                name = name.trim(),
                category = category,
                quantity = addedQty.coerceAtLeast(0.0),
                unit = unit.trim().ifBlank { "units" },
                reorderLevel = reorderLevel.coerceAtLeast(0.0),
                unitCostMinor = unitCostMinor.coerceAtLeast(0L),
                supplierName = supplierName.trim(),
                notes = notes.trim(),
                updatedAt = now
            ).also { opsModuleDao.insertSupplyItem(it) }
        }
        syncDao.enqueueUpsert(
            entityType = SyncEntityType.SUPPLY_ITEM,
            entityId = saved.id,
            farmId = farmId,
            title = saved.name,
            clientUpdatedAt = now
        )
        auditLogDao.insertLog(
            AuditLogEntity(
                farmId = farmId,
                actorName = actorName,
                action = "SUPPLY_RESTOCKED",
                details = "${saved.name}: +$addedQty ${saved.unit}"
            )
        )
        return saved
    }

    suspend fun logSupplyUsage(item: SupplyItemEntity, usedQty: Double, actorName: String): SupplyItemEntity {
        val now = System.currentTimeMillis()
        val nextQty = (item.quantity - usedQty.coerceAtLeast(0.0)).coerceAtLeast(0.0)
        val updated = item.copy(quantity = nextQty, updatedAt = now)
        opsModuleDao.updateSupplyItem(updated)
        syncDao.enqueueUpsert(
            entityType = SyncEntityType.SUPPLY_ITEM,
            entityId = updated.id,
            farmId = updated.farmId,
            title = updated.name,
            clientUpdatedAt = now
        )
        auditLogDao.insertLog(
            AuditLogEntity(
                farmId = updated.farmId,
                actorName = actorName,
                action = "SUPPLY_USED",
                details = "${updated.name}: -$usedQty ${updated.unit} (${updated.quantity} left)"
            )
        )
        return updated
    }

    suspend fun saveCustomerAccount(
        farmId: String,
        existing: CustomerAccountEntity?,
        name: String,
        phone: String,
        accountType: AccountType,
        location: String,
        notes: String,
        actorName: String
    ): CustomerAccountEntity {
        val saved = if (existing != null) {
            existing.copy(
                name = name.trim(),
                phone = phone.trim(),
                accountType = accountType,
                location = location.trim(),
                notes = notes.trim()
            ).also { financeAdvancedDao.updateAccount(it) }
        } else {
            CustomerAccountEntity(
                farmId = farmId,
                name = name.trim(),
                phone = phone.trim(),
                accountType = accountType,
                location = location.trim(),
                notes = notes.trim()
            ).also { financeAdvancedDao.insertAccount(it) }
        }
        syncDao.enqueueUpsert(
            entityType = SyncEntityType.CUSTOMER_ACCOUNT,
            entityId = saved.id,
            farmId = farmId,
            title = "${saved.accountType.displayName}: ${saved.name}",
            clientUpdatedAt = System.currentTimeMillis()
        )
        auditLogDao.insertLog(
            AuditLogEntity(
                farmId = farmId,
                actorName = actorName,
                action = if (existing != null) "CRM_ACCOUNT_UPDATED" else "CRM_ACCOUNT_CREATED",
                details = "${saved.accountType.displayName}: ${saved.name}"
            )
        )
        return saved
    }

    suspend fun deleteCustomerAccount(account: CustomerAccountEntity, actorName: String) {
        financeAdvancedDao.deleteAccount(account.id)
        syncDao.enqueueDelete(SyncEntityType.CUSTOMER_ACCOUNT, account.id, account.farmId, account.name)
        auditLogDao.insertLog(
            AuditLogEntity(
                farmId = account.farmId,
                actorName = actorName,
                action = "CRM_ACCOUNT_DELETED",
                details = account.name
            )
        )
    }
}
