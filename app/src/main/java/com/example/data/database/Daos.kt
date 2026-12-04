package com.example.data.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.model.*
import kotlinx.coroutines.flow.Flow

@Dao
interface UserDao {
    @Query("SELECT * FROM users WHERE email = :email LIMIT 1")
    suspend fun getUserByEmail(email: String): UserEntity?

    @Query("SELECT * FROM users WHERE id = :id LIMIT 1")
    suspend fun getUserById(id: String): UserEntity?

    @Query("SELECT * FROM users WHERE role = :role LIMIT 1")
    suspend fun getFirstUserByRole(role: UserRole): UserEntity?

    @Query("SELECT * FROM users ORDER BY createdAt DESC")
    fun getAllUsers(): Flow<List<UserEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertUser(user: UserEntity)

    @Update
    suspend fun updateUser(user: UserEntity)

    @Query("UPDATE users SET activeFarmId = :farmId, updatedAt = :updatedAt WHERE id = :userId")
    suspend fun updateActiveFarm(userId: String, farmId: String, updatedAt: Long = System.currentTimeMillis())

    @Query("UPDATE users SET passwordHash = :passwordHash, updatedAt = :updatedAt WHERE id = :userId")
    suspend fun updatePasswordHash(userId: String, passwordHash: String, updatedAt: Long = System.currentTimeMillis())

    @Query("UPDATE users SET emailVerified = 1, updatedAt = :updatedAt WHERE id = :userId")
    suspend fun markEmailVerified(userId: String, updatedAt: Long = System.currentTimeMillis())
}

@Dao
interface FarmDao {
    @Query("SELECT * FROM farms WHERE ownerUserId = :userId AND isArchived = 0 ORDER BY createdAt ASC")
    fun getFarmsForUser(userId: String): Flow<List<FarmEntity>>

    @Query(
        """
        SELECT f.* FROM farms f
        INNER JOIN farm_members fm ON f.id = fm.farmId
        WHERE fm.userId = :userId AND f.isArchived = 0
        ORDER BY f.createdAt ASC
        """
    )
    fun getMemberFarmsForUser(userId: String): Flow<List<FarmEntity>>

    @Query("SELECT * FROM farms WHERE ownerUserId = :userId AND isArchived = 1 ORDER BY updatedAt DESC")
    fun getArchivedFarmsForUser(userId: String): Flow<List<FarmEntity>>

    @Query("SELECT * FROM farms WHERE isArchived = 0 ORDER BY createdAt ASC")
    fun getAllFarms(): Flow<List<FarmEntity>>

    @Query("SELECT * FROM farms WHERE isArchived = 1 ORDER BY updatedAt DESC")
    fun getAllArchivedFarms(): Flow<List<FarmEntity>>

    @Query("SELECT * FROM farms WHERE id = :farmId LIMIT 1")
    suspend fun getFarmById(farmId: String): FarmEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFarm(farm: FarmEntity)

    @Update
    suspend fun updateFarm(farm: FarmEntity)

    @Query("UPDATE farms SET isArchived = 1, updatedAt = :updatedAt WHERE id = :farmId")
    suspend fun archiveFarm(farmId: String, updatedAt: Long = System.currentTimeMillis())

    @Query("UPDATE farms SET isArchived = 0, updatedAt = :updatedAt WHERE id = :farmId")
    suspend fun restoreFarm(farmId: String, updatedAt: Long = System.currentTimeMillis())
}

@Dao
interface FarmMemberDao {
    @Query("SELECT * FROM farm_members WHERE farmId = :farmId ORDER BY createdAt ASC")
    fun getMembersForFarm(farmId: String): Flow<List<FarmMemberEntity>>

    @Query("SELECT * FROM farm_members WHERE farmId = :farmId AND userId = :userId LIMIT 1")
    fun observeMember(farmId: String, userId: String): Flow<FarmMemberEntity?>

    @Query("SELECT * FROM farm_members WHERE farmId = :farmId AND userId = :userId LIMIT 1")
    suspend fun getMember(farmId: String, userId: String): FarmMemberEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMember(member: FarmMemberEntity)

    @Update
    suspend fun updateMember(member: FarmMemberEntity)
}

@Dao
interface BreedDao {
    @Query("SELECT * FROM breeds ORDER BY isEastAfricanStandard DESC, name ASC")
    fun getAllBreeds(): Flow<List<BreedEntity>>

    @Query("SELECT COUNT(*) FROM breeds")
    suspend fun getBreedCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBreed(breed: BreedEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertBreeds(breeds: List<BreedEntity>)
}

@Dao
interface PoultryDao {
    @Query("SELECT * FROM poultry_batches WHERE farmId = :farmId ORDER BY createdAt DESC")
    fun getBatchesForFarm(farmId: String): Flow<List<PoultryBatchEntity>>

    @Query("SELECT SUM(currentQuantity) FROM poultry_batches WHERE farmId = :farmId AND status = 'ACTIVE'")
    fun getTotalActiveBirds(farmId: String): Flow<Int?>

    @Query("SELECT SUM(currentQuantity) FROM poultry_batches WHERE status = 'ACTIVE'")
    fun getTotalPlatformBirds(): Flow<Int?>

    @Query("SELECT COUNT(*) FROM poultry_batches WHERE farmId = :farmId AND status = 'ACTIVE'")
    fun getActiveBatchesCount(farmId: String): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBatch(batch: PoultryBatchEntity)

    @Update
    suspend fun updateBatch(batch: PoultryBatchEntity)

    @Query("SELECT * FROM mortality_records WHERE farmId = :farmId ORDER BY date DESC")
    fun getMortalityForFarm(farmId: String): Flow<List<MortalityRecordEntity>>

    @Query("SELECT SUM(numberOfBirds) FROM mortality_records WHERE farmId = :farmId")
    fun getTotalMortality(farmId: String): Flow<Int?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMortality(record: MortalityRecordEntity)
}

@Dao
interface OperationsDao {
    @Query("SELECT * FROM feed_inventory WHERE farmId = :farmId ORDER BY feedType ASC")
    fun getFeedInventoryForFarm(farmId: String): Flow<List<FeedInventoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFeedInventory(item: FeedInventoryEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertFeedInventories(items: List<FeedInventoryEntity>)

    @Update
    suspend fun updateFeedInventory(item: FeedInventoryEntity)

    @Query("SELECT * FROM vaccination_records WHERE farmId = :farmId")
    fun getVaccinationsForFarm(farmId: String): Flow<List<VaccinationRecordEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertVaccination(record: VaccinationRecordEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertVaccinations(records: List<VaccinationRecordEntity>)

    @Update
    suspend fun updateVaccination(record: VaccinationRecordEntity)
}

@Dao
interface FinanceDao {
    @Query("SELECT * FROM egg_collections WHERE farmId = :farmId ORDER BY date DESC")
    fun getEggCollectionsForFarm(farmId: String): Flow<List<EggCollectionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEggCollection(record: EggCollectionEntity)

    @Query("SELECT * FROM financial_transactions WHERE farmId = :farmId ORDER BY date DESC")
    fun getTransactionsForFarm(farmId: String): Flow<List<FinancialTransactionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTransaction(transaction: FinancialTransactionEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertTransactions(transactions: List<FinancialTransactionEntity>)
}

@Dao
interface NotificationDao {
    @Query("SELECT * FROM notifications WHERE farmId = :farmId ORDER BY createdAt DESC")
    fun getNotificationsForFarm(farmId: String): Flow<List<NotificationEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNotification(notification: NotificationEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIfAbsent(notification: NotificationEntity)

    @Query("UPDATE notifications SET isRead = 1 WHERE id = :id")
    suspend fun markRead(id: String)

    @Query("UPDATE notifications SET isRead = 1 WHERE farmId = :farmId")
    suspend fun markAllRead(farmId: String)
}

@Dao
interface AuditLogDao {
    @Query("SELECT * FROM audit_logs ORDER BY createdAt DESC LIMIT 100")
    fun getAllAuditLogs(): Flow<List<AuditLogEntity>>

    @Query("SELECT * FROM audit_logs WHERE farmId = :farmId ORDER BY createdAt DESC LIMIT 50")
    fun getAuditLogsForFarm(farmId: String): Flow<List<AuditLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLog(log: AuditLogEntity)
}
