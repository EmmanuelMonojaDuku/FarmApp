package com.example.data.database

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.data.model.*
import kotlinx.coroutines.flow.Flow

@Dao
interface PlatformDao {
    // Attendance
    @Query("SELECT * FROM attendance_records WHERE farmId = :farmId ORDER BY dayEpoch DESC, workerName ASC")
    fun attendanceForFarm(farmId: String): Flow<List<AttendanceEntity>>
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAttendance(record: AttendanceEntity)
    @Query("SELECT * FROM attendance_records WHERE farmId = :farmId AND dayEpoch = :day AND workerName = :worker LIMIT 1")
    suspend fun attendanceFor(farmId: String, day: Long, worker: String): AttendanceEntity?

    // Loans
    @Query("SELECT * FROM loans WHERE farmId = :farmId ORDER BY status ASC, startDate DESC")
    fun loansForFarm(farmId: String): Flow<List<LoanEntity>>
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLoan(loan: LoanEntity)
    @Delete
    suspend fun deleteLoan(loan: LoanEntity)

    // Assets
    @Query("SELECT * FROM farm_assets WHERE farmId = :farmId ORDER BY category ASC, name ASC")
    fun assetsForFarm(farmId: String): Flow<List<AssetEntity>>
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAsset(asset: AssetEntity)
    @Delete
    suspend fun deleteAsset(asset: AssetEntity)

    // Equipment
    @Query("SELECT * FROM equipment WHERE farmId = :farmId ORDER BY name ASC")
    fun equipmentForFarm(farmId: String): Flow<List<EquipmentEntity>>
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertEquipment(item: EquipmentEntity)
    @Delete
    suspend fun deleteEquipment(item: EquipmentEntity)
    @Query("SELECT * FROM equipment_maintenance WHERE farmId = :farmId ORDER BY performedAt DESC")
    fun maintenanceForFarm(farmId: String): Flow<List<EquipmentMaintenanceEntity>>
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMaintenance(record: EquipmentMaintenanceEntity)

    // Breeding
    @Query("SELECT * FROM breeding_records WHERE farmId = :farmId ORDER BY matingDate DESC")
    fun breedingForFarm(farmId: String): Flow<List<BreedingRecordEntity>>
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBreeding(record: BreedingRecordEntity)
    @Delete
    suspend fun deleteBreeding(record: BreedingRecordEntity)

    // Notification preferences
    @Query("SELECT * FROM notification_preferences WHERE farmId = :farmId LIMIT 1")
    fun prefsForFarm(farmId: String): Flow<NotificationPrefsEntity?>
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPrefs(prefs: NotificationPrefsEntity)

    // Audit (full farm history for the viewer)
    @Query("SELECT * FROM audit_logs WHERE farmId = :farmId ORDER BY createdAt DESC LIMIT 500")
    fun auditForFarm(farmId: String): Flow<List<AuditLogEntity>>
}
