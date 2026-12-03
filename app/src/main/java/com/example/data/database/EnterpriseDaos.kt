package com.example.data.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.model.CropCycleEntity
import com.example.data.model.EnterpriseEntity
import com.example.data.model.LivestockGroupEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface EnterpriseDao {
    @Query("SELECT * FROM enterprises WHERE farmId = :farmId AND status != 'ARCHIVED' ORDER BY createdAt ASC")
    fun getEnterprisesForFarm(farmId: String): Flow<List<EnterpriseEntity>>

    @Query("SELECT * FROM enterprises WHERE status != 'ARCHIVED' ORDER BY createdAt ASC")
    fun getAllActiveEnterprises(): Flow<List<EnterpriseEntity>>

    @Query("SELECT COUNT(*) FROM enterprises WHERE farmId = :farmId")
    suspend fun getEnterpriseCountForFarm(farmId: String): Int

    @Query("SELECT * FROM enterprises WHERE id = :enterpriseId LIMIT 1")
    suspend fun getEnterpriseById(enterpriseId: String): EnterpriseEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEnterprise(enterprise: EnterpriseEntity)

    @Update
    suspend fun updateEnterprise(enterprise: EnterpriseEntity)
}

@Dao
interface LivestockDao {
    @Query("SELECT * FROM livestock_groups WHERE farmId = :farmId ORDER BY updatedAt DESC")
    fun getLivestockForFarm(farmId: String): Flow<List<LivestockGroupEntity>>

    @Query("SELECT * FROM livestock_groups ORDER BY updatedAt DESC")
    fun getAllLivestock(): Flow<List<LivestockGroupEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLivestockGroup(group: LivestockGroupEntity)

    @Update
    suspend fun updateLivestockGroup(group: LivestockGroupEntity)
}

@Dao
interface CropDao {
    @Query("SELECT * FROM crop_cycles WHERE farmId = :farmId ORDER BY updatedAt DESC")
    fun getCropsForFarm(farmId: String): Flow<List<CropCycleEntity>>

    @Query("SELECT * FROM crop_cycles ORDER BY updatedAt DESC")
    fun getAllCrops(): Flow<List<CropCycleEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCropCycle(cycle: CropCycleEntity)

    @Update
    suspend fun updateCropCycle(cycle: CropCycleEntity)
}
