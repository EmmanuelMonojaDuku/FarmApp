package com.example.ui.platform

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.database.ShambaHubDatabase
import com.example.data.model.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

/** State and actions for attendance, loans, assets, equipment, breeding, preferences and audit. */
class PlatformViewModel(application: Application) : AndroidViewModel(application) {
    private val db = ShambaHubDatabase.getDatabase(application, viewModelScope)
    private val dao = db.platformDao()
    private val auditDao = db.auditLogDao()
    private val memberDao = db.farmMemberDao()

    private val farmId = MutableStateFlow<String?>(null)
    fun setFarmId(id: String?) { if (farmId.value != id) farmId.value = id }

    private fun <T> scoped(source: (String) -> Flow<List<T>>): StateFlow<List<T>> =
        @OptIn(ExperimentalCoroutinesApi::class)
        farmId.flatMapLatest { id -> if (id == null) flowOf(emptyList()) else source(id) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val attendance = scoped(dao::attendanceForFarm)
    val loans = scoped(dao::loansForFarm)
    val assets = scoped(dao::assetsForFarm)
    val equipment = scoped(dao::equipmentForFarm)
    val maintenance = scoped(dao::maintenanceForFarm)
    val breeding = scoped(dao::breedingForFarm)
    val audit = scoped(dao::auditForFarm)

    @OptIn(ExperimentalCoroutinesApi::class)
    val prefs: StateFlow<NotificationPrefsEntity?> = farmId.flatMapLatest { id ->
        if (id == null) flowOf(null) else dao.prefsForFarm(id)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    private fun log(actor: String, action: String, details: String) {
        val id = farmId.value ?: return
        viewModelScope.launch(Dispatchers.IO) {
            auditDao.insertLog(AuditLogEntity(farmId = id, actorName = actor, action = action, details = details))
        }
    }

    private fun io(block: suspend () -> Unit) { viewModelScope.launch(Dispatchers.IO) { block() } }

    // Attendance ----------------------------------------------------------------------
    fun today(): Long = System.currentTimeMillis() / DAY_MS

    fun markAttendance(worker: String, userId: String?, status: AttendanceStatus, notes: String, actor: String, day: Long = today()) {
        val id = farmId.value ?: return
        io {
            val existing = dao.attendanceFor(id, day, worker)
            val now = System.currentTimeMillis()
            val record = (existing ?: AttendanceEntity(farmId = id, workerName = worker, workerUserId = userId, dayEpoch = day))
                .copy(
                    status = status,
                    notes = notes,
                    recordedBy = actor,
                    checkInAt = existing?.checkInAt ?: if (status == AttendanceStatus.PRESENT || status == AttendanceStatus.LATE) now else null
                )
            dao.upsertAttendance(record)
        }
        log(actor, "ATTENDANCE", "$worker marked ${status.displayName}")
    }

    fun checkOut(record: AttendanceEntity, actor: String) {
        io { dao.upsertAttendance(record.copy(checkOutAt = System.currentTimeMillis())) }
        log(actor, "ATTENDANCE", "${record.workerName} checked out")
    }

    // Loans ---------------------------------------------------------------------------
    fun saveLoan(loan: LoanEntity, actor: String) {
        io { dao.upsertLoan(loan.copy(farmId = farmId.value ?: loan.farmId, updatedAt = System.currentTimeMillis())) }
        log(actor, "LOAN_SAVED", "${loan.lender} outstanding ${loan.outstandingMinor}")
    }

    fun repayLoan(loan: LoanEntity, amountMinor: Long, actor: String) {
        val left = (loan.outstandingMinor - amountMinor).coerceAtLeast(0)
        io {
            dao.upsertLoan(
                loan.copy(
                    outstandingMinor = left,
                    status = if (left == 0L) LoanStatus.PAID_OFF else loan.status,
                    updatedAt = System.currentTimeMillis()
                )
            )
        }
        log(actor, "LOAN_REPAYMENT", "${loan.lender} repaid $amountMinor, remaining $left")
    }

    fun deleteLoan(loan: LoanEntity, actor: String) { io { dao.deleteLoan(loan) }; log(actor, "LOAN_DELETED", loan.lender) }

    // Assets --------------------------------------------------------------------------
    fun saveAsset(asset: AssetEntity, actor: String) {
        io { dao.upsertAsset(asset.copy(farmId = farmId.value ?: asset.farmId, updatedAt = System.currentTimeMillis())) }
        log(actor, "ASSET_SAVED", asset.name)
    }
    fun deleteAsset(asset: AssetEntity, actor: String) { io { dao.deleteAsset(asset) }; log(actor, "ASSET_DELETED", asset.name) }

    // Equipment -----------------------------------------------------------------------
    fun saveEquipment(item: EquipmentEntity, actor: String) {
        io { dao.upsertEquipment(item.copy(farmId = farmId.value ?: item.farmId, updatedAt = System.currentTimeMillis())) }
        log(actor, "EQUIPMENT_SAVED", item.name)
    }
    fun deleteEquipment(item: EquipmentEntity, actor: String) { io { dao.deleteEquipment(item) }; log(actor, "EQUIPMENT_DELETED", item.name) }

    fun logMaintenance(item: EquipmentEntity, description: String, costMinor: Long, nextDueAt: Long?, actor: String) {
        val id = farmId.value ?: return
        io {
            val now = System.currentTimeMillis()
            dao.insertMaintenance(
                EquipmentMaintenanceEntity(farmId = id, equipmentId = item.id, performedAt = now, description = description, costMinor = costMinor, performedBy = actor)
            )
            dao.upsertEquipment(
                item.copy(
                    lastServiceAt = now,
                    nextServiceDueAt = nextDueAt,
                    status = if (item.status == EquipmentStatus.RETIRED) item.status else EquipmentStatus.OPERATIONAL,
                    updatedAt = now
                )
            )
        }
        log(actor, "EQUIPMENT_SERVICED", "${item.name}: $description")
    }

    // Breeding ------------------------------------------------------------------------
    fun saveBreeding(record: BreedingRecordEntity, actor: String) {
        io { dao.upsertBreeding(record.copy(farmId = farmId.value ?: record.farmId, updatedAt = System.currentTimeMillis())) }
        log(actor, "BREEDING_SAVED", "${record.species}: ${record.damLabel} (${record.outcome.displayName})")
    }
    fun deleteBreeding(record: BreedingRecordEntity, actor: String) { io { dao.deleteBreeding(record) }; log(actor, "BREEDING_DELETED", record.damLabel) }

    // Preferences ---------------------------------------------------------------------
    fun savePrefs(prefs: NotificationPrefsEntity, actor: String) {
        io { dao.upsertPrefs(prefs.copy(updatedAt = System.currentTimeMillis())) }
        log(actor, "NOTIFICATION_PREFS", "Notification preferences updated")
    }

    // Permissions ---------------------------------------------------------------------
    fun updateMember(member: FarmMemberEntity, actor: String) {
        io { memberDao.updateMember(member) }
        log(actor, "PERMISSIONS_CHANGED", "${member.memberName}: ${member.roleLabel}")
    }

    /** Insert alerts produced by [com.example.ui.notifications.AlertEngine]; ids are deterministic so repeats are ignored. */
    fun postAlerts(alerts: List<NotificationEntity>) {
        if (alerts.isEmpty()) return
        io { alerts.forEach { db.notificationDao().insertIfAbsent(it) } }
    }

    companion object { const val DAY_MS = 86_400_000L }
}
