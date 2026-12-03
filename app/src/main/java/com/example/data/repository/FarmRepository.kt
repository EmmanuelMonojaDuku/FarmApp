package com.example.data.repository

import com.example.data.database.*
import com.example.data.model.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class FarmRepository(
    private val farmDao: FarmDao,
    private val notificationDao: NotificationDao,
    private val operationsDao: OperationsDao? = null,
    private val farmMemberDao: FarmMemberDao? = null,
    private val userDao: UserDao? = null,
    private val auditLogDao: AuditLogDao? = null,
    private val enterpriseDao: EnterpriseDao? = null,
    private val syncDao: SyncDao? = null
) {
    private val _activeFarm = MutableStateFlow<FarmEntity?>(null)
    val activeFarm: StateFlow<FarmEntity?> = _activeFarm.asStateFlow()

    fun getFarmsForUser(userId: String, role: UserRole = UserRole.FARMER): Flow<List<FarmEntity>> {
        return when (role) {
            UserRole.FARMER -> farmDao.getFarmsForUser(userId)
            UserRole.FARM_WORKER -> farmDao.getMemberFarmsForUser(userId)
            UserRole.ADMIN -> farmDao.getAllFarms()
        }
    }

    fun getArchivedFarmsForUser(userId: String, role: UserRole = UserRole.FARMER): Flow<List<FarmEntity>> {
        return if (role == UserRole.FARMER) {
            farmDao.getArchivedFarmsForUser(userId)
        } else {
            farmDao.getAllArchivedFarms()
        }
    }

    fun getAllFarms(): Flow<List<FarmEntity>> = farmDao.getAllFarms()

    fun getAllAuditLogs(): Flow<List<AuditLogEntity>> =
        auditLogDao?.getAllAuditLogs() ?: kotlinx.coroutines.flow.flowOf(emptyList())

    fun getMembersForFarm(farmId: String): Flow<List<FarmMemberEntity>> =
        farmMemberDao?.getMembersForFarm(farmId) ?: kotlinx.coroutines.flow.flowOf(emptyList())

    fun observeMemberPermissions(farmId: String, userId: String): Flow<FarmMemberEntity?> =
        farmMemberDao?.observeMember(farmId, userId) ?: kotlinx.coroutines.flow.flowOf(null)

    fun setActiveFarm(farm: FarmEntity?) {
        _activeFarm.value = farm
    }

    suspend fun createFarm(
        ownerUserId: String,
        name: String,
        location: String,
        district: String,
        farmType: FarmType,
        primaryPoultryType: BirdType,
        approximateBirds: Int,
        productionGoal: String,
        currency: String
    ): FarmEntity {
        val farm = FarmEntity(
            ownerUserId = ownerUserId,
            name = name,
            location = location,
            district = district,
            farmType = farmType,
            primaryPoultryType = primaryPoultryType,
            approximateBirds = approximateBirds,
            productionGoal = productionGoal,
            currency = currency
        )
        farmDao.insertFarm(farm)

        val initialEnterprise = EnterpriseEntity(
            farmId = farm.id,
            name = "$name — Poultry Unit",
            category = EnterpriseCategory.POULTRY,
            description = productionGoal.ifBlank { "Primary poultry operation" },
            locationOrArea = location.ifBlank { district },
            assignedManagerName = "Farm Owner"
        )
        enterpriseDao?.insertEnterprise(initialEnterprise)

        val initialVaccines = listOf(
            VaccinationRecordEntity(farmId = farm.id, timingLabel = "Day 1", vaccineName = "Marek's Disease (HVT)", administrationMethod = "Administered at Hatchery (Subcutaneous)"),
            VaccinationRecordEntity(farmId = farm.id, timingLabel = "Day 7", vaccineName = "Gumboro (IBD - Intermediate)", administrationMethod = "Eye drop or clean unchlorinated drinking water"),
            VaccinationRecordEntity(farmId = farm.id, timingLabel = "Day 14", vaccineName = "Newcastle (ND Clone 30 / Lasota)", administrationMethod = "Eye drop or drinking water with skimmed milk"),
            VaccinationRecordEntity(farmId = farm.id, timingLabel = "Day 21", vaccineName = "Gumboro 2nd Dose", administrationMethod = "Drinking water booster"),
            VaccinationRecordEntity(farmId = farm.id, timingLabel = "Day 28", vaccineName = "Newcastle 2nd Booster", administrationMethod = "Drinking water / Spray"),
            VaccinationRecordEntity(farmId = farm.id, timingLabel = "Week 6", vaccineName = "Fowl Pox Vaccine", administrationMethod = "Wing web stab"),
            VaccinationRecordEntity(farmId = farm.id, timingLabel = "Week 8", vaccineName = "Deworming (Piperazine/Levamisole)", administrationMethod = "Oral in drinking water")
        )
        operationsDao?.insertVaccinations(initialVaccines)

        syncDao.enqueueUpsert(SyncEntityType.FARM, farm.id, farm.id, farm.name, farm.updatedAt)
        syncDao.enqueueUpsert(SyncEntityType.ENTERPRISE, initialEnterprise.id, farm.id, initialEnterprise.name, initialEnterprise.updatedAt)
        initialVaccines.forEach { v ->
            syncDao.enqueueUpsert(SyncEntityType.VACCINATION, v.id, farm.id, v.vaccineName)
        }

        notificationDao.insertNotification(
            NotificationEntity(
                farmId = farm.id,
                title = "Welcome to $name",
                message = "Your multi-enterprise farm register is active and offline-ready.",
                priority = "INFO"
            )
        )

        auditLogDao?.insertLog(
            AuditLogEntity(
                farmId = farm.id,
                userId = ownerUserId,
                actorName = "Farm Owner",
                action = "FARM_CREATED",
                details = "Created farm '$name' in $district ($currency)"
            )
        )
        _activeFarm.value = farm
        return farm
    }

    suspend fun updateFarm(farm: FarmEntity) {
        farmDao.updateFarm(farm)
        syncDao.enqueueUpsert(SyncEntityType.FARM, farm.id, farm.id, farm.name, farm.updatedAt)
        if (_activeFarm.value?.id == farm.id) {
            _activeFarm.value = farm
        }
    }

    suspend fun editFarmDetails(
        farm: FarmEntity,
        name: String,
        district: String,
        location: String,
        farmSize: Double,
        sizeUnit: String,
        ownershipType: String,
        managerName: String,
        productionGoal: String,
        currency: String,
        actorName: String
    ) {
        val updated = farm.copy(
            name = name.trim().ifBlank { farm.name },
            district = district.trim().ifBlank { farm.district },
            location = location.trim(),
            farmSize = farmSize.coerceAtLeast(0.0),
            sizeUnit = sizeUnit,
            ownershipType = ownershipType.trim().ifBlank { "Owner-Operated" },
            managerName = managerName.trim(),
            productionGoal = productionGoal.trim(),
            currency = currency,
            updatedAt = System.currentTimeMillis()
        )
        farmDao.updateFarm(updated)
        syncDao.enqueueUpsert(SyncEntityType.FARM, updated.id, updated.id, updated.name, updated.updatedAt)
        if (_activeFarm.value?.id == updated.id) {
            _activeFarm.value = updated
        }
        auditLogDao?.insertLog(
            AuditLogEntity(
                farmId = updated.id,
                actorName = actorName,
                action = "FARM_UPDATED",
                details = "Updated farm profile '${updated.name}' (${updated.farmSize} ${updated.sizeUnit})"
            )
        )
    }

    suspend fun archiveFarm(farmId: String, actorName: String) {
        val now = System.currentTimeMillis()
        farmDao.archiveFarm(farmId, now)
        val farm = farmDao.getFarmById(farmId)
        syncDao.enqueueUpsert(SyncEntityType.FARM, farmId, farmId, farm?.name ?: "Archived Farm", now)
        if (_activeFarm.value?.id == farmId) {
            _activeFarm.value = null
        }
        auditLogDao?.insertLog(
            AuditLogEntity(
                farmId = farmId,
                actorName = actorName,
                action = "FARM_ARCHIVED",
                details = "Soft-archived farm $farmId"
            )
        )
    }

    suspend fun restoreFarm(farmId: String, actorName: String) {
        val now = System.currentTimeMillis()
        farmDao.restoreFarm(farmId, now)
        val farm = farmDao.getFarmById(farmId)
        syncDao.enqueueUpsert(SyncEntityType.FARM, farmId, farmId, farm?.name ?: "Restored Farm", now)
        auditLogDao?.insertLog(
            AuditLogEntity(
                farmId = farmId,
                actorName = actorName,
                action = "FARM_RESTORED",
                details = "Restored farm $farmId from archive"
            )
        )
    }

    suspend fun updateMemberPermissions(member: FarmMemberEntity, actorName: String) {
        farmMemberDao?.updateMember(member.copy(updatedAt = System.currentTimeMillis()))
        auditLogDao?.insertLog(
            AuditLogEntity(
                farmId = member.farmId,
                actorName = actorName,
                action = "WORKER_PERMISSIONS_UPDATED",
                details = "Updated permissions for ${member.memberName}"
            )
        )
    }

    suspend fun inviteWorkerByEmail(farmId: String, email: String, actorName: String): Result<FarmMemberEntity> {
        val cleanEmail = email.trim().lowercase()
        val user = userDao?.getUserByEmail(cleanEmail)
            ?: return Result.failure(Exception("No registered user found with email $cleanEmail"))
        val existing = farmMemberDao?.getMember(farmId, user.id)
        if (existing != null) {
            return Result.failure(Exception("${user.fullName} is already assigned to this farm."))
        }
        val member = FarmMemberEntity(
            farmId = farmId,
            userId = user.id,
            memberName = user.fullName,
            memberEmail = user.email
        )
        farmMemberDao?.insertMember(member)
        auditLogDao?.insertLog(
            AuditLogEntity(
                farmId = farmId,
                actorName = actorName,
                action = "WORKER_ADDED",
                details = "Added ${user.fullName} to farm team"
            )
        )
        return Result.success(member)
    }

    fun getNotificationsForFarm(farmId: String): Flow<List<NotificationEntity>> {
        return notificationDao.getNotificationsForFarm(farmId)
    }
}
