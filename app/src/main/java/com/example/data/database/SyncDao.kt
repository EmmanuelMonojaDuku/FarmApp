package com.example.data.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.data.model.*
import kotlinx.coroutines.flow.Flow

@Dao
interface SyncDao {
    @Query("SELECT * FROM farm_members WHERE farmId = :farmId AND userId = :userId LIMIT 1")
    suspend fun getFarmMember(farmId: String, userId: String): FarmMemberEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFarmMember(member: FarmMemberEntity)

    /** Removes a farm and, through the cascading foreign keys, every record that belongs to it. */
    @Query("DELETE FROM farms WHERE id = :farmId")
    suspend fun deleteFarmCascade(farmId: String)

    @Query("DELETE FROM sync_queue WHERE farmId = :farmId")
    suspend fun deleteQueueForFarm(farmId: String)

    @Query("SELECT * FROM shared_farm_links WHERE farmId = :farmId")
    suspend fun getSharedLink(farmId: String): SharedFarmLinkEntity?

    @Query("SELECT * FROM shared_farm_links")
    suspend fun getSharedLinks(): List<SharedFarmLinkEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSharedLink(link: SharedFarmLinkEntity)

    @Query("DELETE FROM shared_farm_links WHERE farmId = :farmId")
    suspend fun deleteSharedLink(farmId: String)

    @Query("SELECT * FROM sync_queue ORDER BY CASE WHEN status = 'CONFLICT' THEN 0 WHEN status = 'FAILED' THEN 1 WHEN status = 'PENDING' THEN 2 WHEN status = 'SYNCING' THEN 3 ELSE 4 END, updatedAt DESC")
    fun observeAllQueueItems(): Flow<List<SyncQueueEntity>>

    @Query("SELECT COUNT(*) FROM sync_queue WHERE status IN ('PENDING', 'FAILED', 'CONFLICT', 'SYNCING')")
    fun observeUnsyncedCount(): Flow<Int>

    @Query("SELECT * FROM sync_queue WHERE status IN ('PENDING', 'FAILED') ORDER BY createdAt ASC")
    suspend fun getActionableQueueItems(): List<SyncQueueEntity>

    @Query("SELECT COUNT(*) FROM sync_queue")
    suspend fun getTotalQueueCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun enqueue(item: SyncQueueEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun enqueueAll(items: List<SyncQueueEntity>)

    @Query("UPDATE sync_queue SET status = :status, updatedAt = :now WHERE id = :id")
    suspend fun updateStatus(id: String, status: SyncQueueStatus, now: Long = System.currentTimeMillis())

    @Query("UPDATE sync_queue SET status = 'SYNCED', lastError = NULL, updatedAt = :now WHERE id = :id")
    suspend fun markSynced(id: String, now: Long = System.currentTimeMillis())

    @Query("UPDATE sync_queue SET status = 'FAILED', retryCount = retryCount + 1, lastError = :error, updatedAt = :now WHERE id = :id")
    suspend fun markFailed(id: String, error: String, now: Long = System.currentTimeMillis())

    @Query("UPDATE sync_queue SET status = 'CONFLICT', lastError = :error, updatedAt = :now WHERE id = :id")
    suspend fun markConflict(id: String, error: String, now: Long = System.currentTimeMillis())

    @Query("UPDATE sync_queue SET status = 'PENDING', clientUpdatedAt = :now, updatedAt = :now, lastError = NULL WHERE entityType = :entityType AND entityId = :entityId")
    suspend fun resetQueueItemToPending(entityType: SyncEntityType, entityId: String, now: Long = System.currentTimeMillis())

    @Query("UPDATE sync_queue SET status = 'SYNCED', lastError = NULL, updatedAt = :now WHERE entityType = :entityType AND entityId = :entityId")
    suspend fun markEntitySynced(entityType: SyncEntityType, entityId: String, now: Long = System.currentTimeMillis())

    @Query("DELETE FROM sync_queue WHERE status = 'SYNCED'")
    suspend fun clearSyncedHistory()

    @Query("SELECT * FROM sync_conflicts ORDER BY detectedAt DESC")
    fun observeConflicts(): Flow<List<SyncConflictEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertConflict(conflict: SyncConflictEntity)

    @Query("DELETE FROM sync_conflicts WHERE entityType = :entityType AND entityId = :entityId")
    suspend fun deleteConflict(entityType: SyncEntityType, entityId: String)

    @Query("SELECT * FROM sync_checkpoints WHERE id = 'cloud_primary' LIMIT 1")
    fun observeCheckpoint(): Flow<SyncCheckpointEntity?>

    @Query("SELECT * FROM sync_checkpoints WHERE id = 'cloud_primary' LIMIT 1")
    suspend fun getCheckpoint(): SyncCheckpointEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCheckpoint(checkpoint: SyncCheckpointEntity)

    // Snapshot & lookup queries for sync serialization and cloud reconciliation
    @Query("SELECT * FROM farms WHERE id = :id LIMIT 1")
    suspend fun getFarmById(id: String): FarmEntity?

    @Query("SELECT * FROM farms")
    suspend fun getAllFarmsOnce(): List<FarmEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFarm(farm: FarmEntity)

    @Query("SELECT * FROM enterprises WHERE id = :id LIMIT 1")
    suspend fun getEnterpriseById(id: String): EnterpriseEntity?

    @Query("SELECT * FROM enterprises")
    suspend fun getAllEnterprisesOnce(): List<EnterpriseEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertEnterprise(enterprise: EnterpriseEntity)

    @Query("SELECT * FROM livestock_groups WHERE id = :id LIMIT 1")
    suspend fun getLivestockById(id: String): LivestockGroupEntity?

    @Query("SELECT * FROM livestock_groups")
    suspend fun getAllLivestockOnce(): List<LivestockGroupEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLivestockGroup(group: LivestockGroupEntity)

    @Query("SELECT * FROM crop_cycles WHERE id = :id LIMIT 1")
    suspend fun getCropCycleById(id: String): CropCycleEntity?

    @Query("SELECT * FROM crop_cycles")
    suspend fun getAllCropCyclesOnce(): List<CropCycleEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCropCycle(cycle: CropCycleEntity)

    @Query("SELECT * FROM poultry_batches WHERE id = :id LIMIT 1")
    suspend fun getPoultryBatchById(id: String): PoultryBatchEntity?

    @Query("SELECT * FROM poultry_batches")
    suspend fun getAllPoultryBatchesOnce(): List<PoultryBatchEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPoultryBatch(batch: PoultryBatchEntity)

    @Query("SELECT * FROM financial_transactions WHERE id = :id LIMIT 1")
    suspend fun getTransactionById(id: String): FinancialTransactionEntity?

    @Query("SELECT * FROM financial_transactions")
    suspend fun getAllTransactionsOnce(): List<FinancialTransactionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTransaction(tx: FinancialTransactionEntity)

    @Query("SELECT * FROM financial_budgets WHERE id = :id LIMIT 1")
    suspend fun getBudgetById(id: String): FinancialBudgetEntity?

    @Query("SELECT * FROM financial_budgets")
    suspend fun getAllBudgetsOnce(): List<FinancialBudgetEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBudget(budget: FinancialBudgetEntity)

    @Query("DELETE FROM financial_budgets WHERE id = :id")
    suspend fun deleteBudgetById(id: String)

    @Query("SELECT * FROM financial_invoices WHERE id = :id LIMIT 1")
    suspend fun getInvoiceById(id: String): FinancialInvoiceEntity?

    @Query("SELECT * FROM financial_invoices")
    suspend fun getAllInvoicesOnce(): List<FinancialInvoiceEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertInvoice(invoice: FinancialInvoiceEntity)

    @Query("SELECT * FROM feed_inventory WHERE id = :id LIMIT 1")
    suspend fun getFeedInventoryById(id: String): FeedInventoryEntity?

    @Query("SELECT * FROM feed_inventory")
    suspend fun getAllFeedInventoriesOnce(): List<FeedInventoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFeedInventory(item: FeedInventoryEntity)

    @Query("SELECT * FROM vaccination_records WHERE id = :id LIMIT 1")
    suspend fun getVaccinationById(id: String): VaccinationRecordEntity?

    @Query("SELECT * FROM vaccination_records")
    suspend fun getAllVaccinationsOnce(): List<VaccinationRecordEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertVaccination(record: VaccinationRecordEntity)

    @Query("SELECT * FROM egg_collections WHERE id = :id LIMIT 1")
    suspend fun getEggCollectionById(id: String): EggCollectionEntity?

    @Query("SELECT * FROM egg_collections")
    suspend fun getAllEggCollectionsOnce(): List<EggCollectionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertEggCollection(record: EggCollectionEntity)

    @Query("SELECT * FROM mortality_records WHERE id = :id LIMIT 1")
    suspend fun getMortalityById(id: String): MortalityRecordEntity?

    @Query("SELECT * FROM mortality_records")
    suspend fun getAllMortalitiesOnce(): List<MortalityRecordEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMortality(record: MortalityRecordEntity)

    @Query("SELECT * FROM health_records WHERE id = :id LIMIT 1")
    suspend fun getHealthRecordById(id: String): HealthRecordEntity?

    @Query("SELECT * FROM health_records")
    suspend fun getAllHealthRecordsOnce(): List<HealthRecordEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertHealthRecord(record: HealthRecordEntity)

    @Query("SELECT * FROM farm_tasks WHERE id = :id LIMIT 1")
    suspend fun getFarmTaskById(id: String): FarmTaskEntity?

    @Query("SELECT * FROM farm_tasks")
    suspend fun getAllFarmTasksOnce(): List<FarmTaskEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFarmTask(task: FarmTaskEntity)

    @Query("DELETE FROM farm_tasks WHERE id = :id")
    suspend fun deleteFarmTaskById(id: String)

    @Query("SELECT * FROM supply_items WHERE id = :id LIMIT 1")
    suspend fun getSupplyItemById(id: String): SupplyItemEntity?

    @Query("SELECT * FROM supply_items")
    suspend fun getAllSupplyItemsOnce(): List<SupplyItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSupplyItem(item: SupplyItemEntity)

    @Query("SELECT * FROM customer_accounts WHERE id = :id LIMIT 1")
    suspend fun getCustomerAccountById(id: String): CustomerAccountEntity?

    @Query("SELECT * FROM customer_accounts")
    suspend fun getAllCustomerAccountsOnce(): List<CustomerAccountEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCustomerAccount(account: CustomerAccountEntity)

    @Query("DELETE FROM customer_accounts WHERE id = :id")
    suspend fun deleteCustomerAccountById(id: String)
}
