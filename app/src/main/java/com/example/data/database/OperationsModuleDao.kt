package com.example.data.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.model.FarmTaskEntity
import com.example.data.model.HealthRecordEntity
import com.example.data.model.SupplyItemEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface OperationsModuleDao {
    @Query("SELECT * FROM health_records WHERE farmId = :farmId ORDER BY recordedAt DESC")
    fun getHealthRecordsForFarm(farmId: String): Flow<List<HealthRecordEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHealthRecord(record: HealthRecordEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertHealthRecords(records: List<HealthRecordEntity>)

    @Update
    suspend fun updateHealthRecord(record: HealthRecordEntity)

    @Query("SELECT * FROM farm_tasks WHERE farmId = :farmId ORDER BY isCompleted ASC, dueAtMillis ASC")
    fun getTasksForFarm(farmId: String): Flow<List<FarmTaskEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTask(task: FarmTaskEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertTasks(tasks: List<FarmTaskEntity>)

    @Update
    suspend fun updateTask(task: FarmTaskEntity)

    @Query("DELETE FROM farm_tasks WHERE id = :taskId")
    suspend fun deleteTask(taskId: String)

    @Query("SELECT * FROM supply_items WHERE farmId = :farmId ORDER BY name ASC")
    fun getSupplyItemsForFarm(farmId: String): Flow<List<SupplyItemEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSupplyItem(item: SupplyItemEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertSupplyItems(items: List<SupplyItemEntity>)

    @Update
    suspend fun updateSupplyItem(item: SupplyItemEntity)
}
