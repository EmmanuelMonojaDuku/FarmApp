package com.example.data.repository

import com.example.data.database.AuditLogDao
import com.example.data.database.CropDao
import com.example.data.database.EnterpriseDao
import com.example.data.database.LivestockDao
import com.example.data.database.SyncDao
import com.example.data.model.AuditLogEntity
import com.example.data.model.CropCycleEntity
import com.example.data.model.CropStatus
import com.example.data.model.EnterpriseCategory
import com.example.data.model.EnterpriseEntity
import com.example.data.model.EnterpriseStatus
import com.example.data.model.LivestockGroupEntity
import com.example.data.model.SyncEntityType
import kotlinx.coroutines.flow.Flow

class EnterpriseRepository(
    private val enterpriseDao: EnterpriseDao,
    private val livestockDao: LivestockDao,
    private val cropDao: CropDao,
    private val auditLogDao: AuditLogDao? = null,
    private val syncDao: SyncDao? = null
) {
    fun getEnterprisesForFarm(farmId: String): Flow<List<EnterpriseEntity>> =
        enterpriseDao.getEnterprisesForFarm(farmId)

    fun getAllActiveEnterprises(): Flow<List<EnterpriseEntity>> =
        enterpriseDao.getAllActiveEnterprises()

    fun getLivestockForFarm(farmId: String): Flow<List<LivestockGroupEntity>> =
        livestockDao.getLivestockForFarm(farmId)

    fun getAllLivestock(): Flow<List<LivestockGroupEntity>> =
        livestockDao.getAllLivestock()

    fun getCropsForFarm(farmId: String): Flow<List<CropCycleEntity>> =
        cropDao.getCropsForFarm(farmId)

    fun getAllCrops(): Flow<List<CropCycleEntity>> =
        cropDao.getAllCrops()

    suspend fun createEnterprise(
        farmId: String,
        name: String,
        category: EnterpriseCategory,
        description: String,
        locationOrArea: String,
        assignedManagerName: String,
        actorName: String
    ): EnterpriseEntity {
        val enterprise = EnterpriseEntity(
            farmId = farmId,
            name = name.trim(),
            category = category,
            description = description.trim(),
            locationOrArea = locationOrArea.trim(),
            assignedManagerName = assignedManagerName.trim()
        )
        enterpriseDao.insertEnterprise(enterprise)
        syncDao.enqueueUpsert(SyncEntityType.ENTERPRISE, enterprise.id, farmId, enterprise.name, enterprise.updatedAt)
        auditLogDao?.insertLog(
            AuditLogEntity(
                farmId = farmId,
                actorName = actorName,
                action = "ENTERPRISE_CREATED",
                details = "Created ${category.displayName} enterprise '${enterprise.name}'"
            )
        )
        return enterprise
    }

    suspend fun updateEnterprise(enterprise: EnterpriseEntity, actorName: String) {
        val updated = enterprise.copy(updatedAt = System.currentTimeMillis())
        enterpriseDao.updateEnterprise(updated)
        syncDao.enqueueUpsert(SyncEntityType.ENTERPRISE, updated.id, updated.farmId, updated.name, updated.updatedAt)
        auditLogDao?.insertLog(
            AuditLogEntity(
                farmId = enterprise.farmId,
                actorName = actorName,
                action = "ENTERPRISE_UPDATED",
                details = "Updated enterprise '${enterprise.name}' (${enterprise.status.name})"
            )
        )
    }

    suspend fun archiveEnterprise(enterprise: EnterpriseEntity, actorName: String) {
        val archived = enterprise.copy(
            status = EnterpriseStatus.ARCHIVED,
            updatedAt = System.currentTimeMillis()
        )
        enterpriseDao.updateEnterprise(archived)
        syncDao.enqueueUpsert(SyncEntityType.ENTERPRISE, archived.id, archived.farmId, archived.name, archived.updatedAt)
        auditLogDao?.insertLog(
            AuditLogEntity(
                farmId = enterprise.farmId,
                actorName = actorName,
                action = "ENTERPRISE_ARCHIVED",
                details = "Archived enterprise '${enterprise.name}'"
            )
        )
    }

    suspend fun addLivestockGroup(
        farmId: String,
        enterpriseId: String,
        name: String,
        species: EnterpriseCategory,
        categoryLabel: String,
        initialCount: Int,
        breedingCount: Int,
        housingArea: String,
        avgWeightKg: Double,
        notes: String,
        actorName: String
    ) {
        val group = LivestockGroupEntity(
            farmId = farmId,
            enterpriseId = enterpriseId,
            name = name.trim(),
            species = species,
            categoryLabel = categoryLabel.trim().ifBlank { species.displayName },
            initialCount = initialCount.coerceAtLeast(1),
            currentCount = initialCount.coerceAtLeast(1),
            breedingCount = breedingCount.coerceIn(0, initialCount.coerceAtLeast(1)),
            housingArea = housingArea.trim(),
            avgWeightKg = avgWeightKg.coerceAtLeast(0.0),
            notes = notes.trim()
        )
        livestockDao.insertLivestockGroup(group)
        syncDao.enqueueUpsert(SyncEntityType.LIVESTOCK_GROUP, group.id, farmId, group.name, group.updatedAt)
        auditLogDao?.insertLog(
            AuditLogEntity(
                farmId = farmId,
                actorName = actorName,
                action = "LIVESTOCK_GROUP_ADDED",
                details = "Added ${group.currentCount} ${group.species.displayName} (${group.name})"
            )
        )
    }

    suspend fun updateLivestockGroup(
        group: LivestockGroupEntity,
        addedOffspring: Int = 0,
        soldOrLost: Int = 0,
        addedFeedKg: Double = 0.0,
        healthNote: String? = null,
        actorName: String
    ) {
        val nextCount = (group.currentCount + addedOffspring - soldOrLost).coerceAtLeast(0)
        val updated = group.copy(
            currentCount = nextCount,
            offspringCount = group.offspringCount + addedOffspring.coerceAtLeast(0),
            feedConsumedKg = group.feedConsumedKg + addedFeedKg.coerceAtLeast(0.0),
            healthStatus = healthNote?.takeIf { it.isNotBlank() } ?: group.healthStatus,
            updatedAt = System.currentTimeMillis()
        )
        livestockDao.updateLivestockGroup(updated)
        syncDao.enqueueUpsert(SyncEntityType.LIVESTOCK_GROUP, updated.id, updated.farmId, updated.name, updated.updatedAt)
        auditLogDao?.insertLog(
            AuditLogEntity(
                farmId = group.farmId,
                actorName = actorName,
                action = "LIVESTOCK_UPDATED",
                details = "Updated ${group.name}: count=${updated.currentCount}, feed=+${addedFeedKg}kg"
            )
        )
    }

    suspend fun createCropCycle(
        farmId: String,
        enterpriseId: String,
        cropName: String,
        variety: String,
        fieldLocation: String,
        cultivatedArea: Double,
        areaUnit: String,
        fertilizerApplied: String,
        irrigationSchedule: String,
        notes: String,
        actorName: String
    ) {
        val cycle = CropCycleEntity(
            farmId = farmId,
            enterpriseId = enterpriseId,
            cropName = cropName.trim(),
            variety = variety.trim(),
            fieldLocation = fieldLocation.trim(),
            cultivatedArea = cultivatedArea.coerceAtLeast(0.1),
            areaUnit = areaUnit,
            fertilizerApplied = fertilizerApplied.trim(),
            irrigationSchedule = irrigationSchedule.trim(),
            notes = notes.trim(),
            status = CropStatus.PLANTED
        )
        cropDao.insertCropCycle(cycle)
        syncDao.enqueueUpsert(SyncEntityType.CROP_CYCLE, cycle.id, farmId, cycle.cropName, cycle.updatedAt)
        auditLogDao?.insertLog(
            AuditLogEntity(
                farmId = farmId,
                actorName = actorName,
                action = "CROP_CYCLE_CREATED",
                details = "Started crop cycle '${cycle.cropName}' (${cycle.cultivatedArea} ${cycle.areaUnit})"
            )
        )
    }

    suspend fun updateCropCycle(
        cycle: CropCycleEntity,
        fertilizerUpdate: String? = null,
        irrigationUpdate: String? = null,
        pestNote: String? = null,
        addedHarvestKg: Double = 0.0,
        newStatus: CropStatus? = null,
        actorName: String
    ) {
        val totalHarvest = cycle.harvestedQuantityKg + addedHarvestKg.coerceAtLeast(0.0)
        val resolvedStatus = newStatus ?: if (addedHarvestKg > 0 && cycle.status != CropStatus.HARVESTED) {
            CropStatus.HARVESTING
        } else {
            cycle.status
        }
        val updated = cycle.copy(
            fertilizerApplied = fertilizerUpdate?.takeIf { it.isNotBlank() } ?: cycle.fertilizerApplied,
            irrigationSchedule = irrigationUpdate?.takeIf { it.isNotBlank() } ?: cycle.irrigationSchedule,
            pestDiseaseNotes = pestNote?.takeIf { it.isNotBlank() } ?: cycle.pestDiseaseNotes,
            harvestedQuantityKg = totalHarvest,
            status = resolvedStatus,
            updatedAt = System.currentTimeMillis()
        )
        cropDao.updateCropCycle(updated)
        syncDao.enqueueUpsert(SyncEntityType.CROP_CYCLE, updated.id, updated.farmId, updated.cropName, updated.updatedAt)
        auditLogDao?.insertLog(
            AuditLogEntity(
                farmId = cycle.farmId,
                actorName = actorName,
                action = "CROP_CYCLE_UPDATED",
                details = "Updated ${cycle.cropName}: status=${resolvedStatus.name}, harvest=${totalHarvest}kg"
            )
        )
    }
}
