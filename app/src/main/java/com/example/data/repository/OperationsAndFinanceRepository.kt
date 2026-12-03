package com.example.data.repository

import com.example.data.database.FinanceDao
import com.example.data.database.OperationsDao
import com.example.data.database.SyncDao
import com.example.data.model.*
import kotlinx.coroutines.flow.Flow

class OperationsRepository(
    private val operationsDao: OperationsDao,
    private val syncDao: SyncDao? = null
) {
    fun getFeedInventoryForFarm(farmId: String): Flow<List<FeedInventoryEntity>> =
        operationsDao.getFeedInventoryForFarm(farmId)

    fun getVaccinationsForFarm(farmId: String): Flow<List<VaccinationRecordEntity>> =
        operationsDao.getVaccinationsForFarm(farmId)

    suspend fun addOrRestockFeed(
        farmId: String,
        feedType: String,
        addedKg: Double,
        costPerKg: Double,
        existingItem: FeedInventoryEntity?
    ) {
        val saved = if (existingItem != null) {
            existingItem.copy(
                purchasedKg = existingItem.purchasedKg + addedKg,
                costPerKg = costPerKg,
                updatedAt = System.currentTimeMillis()
            ).also { operationsDao.updateFeedInventory(it) }
        } else {
            FeedInventoryEntity(
                farmId = farmId,
                feedType = feedType,
                openingKg = 0.0,
                purchasedKg = addedKg,
                consumedKg = 0.0,
                costPerKg = costPerKg
            ).also { operationsDao.insertFeedInventory(it) }
        }
        syncDao.enqueueUpsert(SyncEntityType.FEED_INVENTORY, saved.id, farmId, saved.feedType, saved.updatedAt)
    }

    suspend fun logFeedConsumption(item: FeedInventoryEntity, consumedKg: Double) {
        val maxConsumable = item.currentStockKg
        val actualConsumed = consumedKg.coerceIn(0.0, maxConsumable)
        val updated = item.copy(
            consumedKg = item.consumedKg + actualConsumed,
            updatedAt = System.currentTimeMillis()
        )
        operationsDao.updateFeedInventory(updated)
        syncDao.enqueueUpsert(SyncEntityType.FEED_INVENTORY, updated.id, updated.farmId, updated.feedType, updated.updatedAt)
    }

    suspend fun toggleVaccinationCompleted(record: VaccinationRecordEntity) {
        val nextCompleted = !record.isCompleted
        val updated = record.copy(
            isCompleted = nextCompleted,
            completedDate = if (nextCompleted) System.currentTimeMillis() else null
        )
        operationsDao.updateVaccination(updated)
        syncDao.enqueueUpsert(SyncEntityType.VACCINATION, updated.id, updated.farmId, updated.vaccineName)
    }

    suspend fun addVaccination(
        farmId: String,
        timingLabel: String,
        vaccineName: String,
        method: String
    ) {
        val record = VaccinationRecordEntity(
            farmId = farmId,
            timingLabel = timingLabel,
            vaccineName = vaccineName,
            administrationMethod = method
        )
        operationsDao.insertVaccination(record)
        syncDao.enqueueUpsert(SyncEntityType.VACCINATION, record.id, farmId, record.vaccineName)
    }
}

class FinanceRepository(
    private val financeDao: FinanceDao,
    private val syncDao: SyncDao? = null
) {
    fun getEggCollectionsForFarm(farmId: String): Flow<List<EggCollectionEntity>> =
        financeDao.getEggCollectionsForFarm(farmId)

    fun getTransactionsForFarm(farmId: String): Flow<List<FinancialTransactionEntity>> =
        financeDao.getTransactionsForFarm(farmId)

    suspend fun recordEggCollection(
        farmId: String,
        batchId: String,
        batchName: String,
        goodEggs: Int,
        brokenEggs: Int,
        spoiledEggs: Int,
        notes: String
    ) {
        val record = EggCollectionEntity(
            farmId = farmId,
            batchId = batchId,
            batchName = batchName,
            goodEggs = goodEggs,
            brokenEggs = brokenEggs,
            spoiledEggs = spoiledEggs,
            notes = notes
        )
        financeDao.insertEggCollection(record)
        syncDao.enqueueUpsert(SyncEntityType.EGG_COLLECTION, record.id, farmId, "$batchName ($goodEggs eggs)", record.date)
    }

    suspend fun recordTransaction(
        farmId: String,
        type: TransactionType,
        category: String,
        description: String,
        amount: Double,
        enterpriseId: String? = null,
        amountMinor: Long = MoneyMath.fromDouble(amount),
        paymentMethod: String = "Cash",
        counterpartyName: String = "",
        referenceCode: String = "",
        isTaxable: Boolean = false,
        taxAmountMinor: Long = 0L
    ) {
        val tx = FinancialTransactionEntity(
            farmId = farmId,
            enterpriseId = enterpriseId,
            type = type,
            category = category,
            description = description,
            amount = MoneyMath.toMajorDouble(amountMinor),
            amountMinor = amountMinor,
            paymentMethod = paymentMethod,
            counterpartyName = counterpartyName,
            referenceCode = referenceCode,
            isTaxable = isTaxable,
            taxAmountMinor = taxAmountMinor
        )
        financeDao.insertTransaction(tx)
        syncDao.enqueueUpsert(SyncEntityType.TRANSACTION, tx.id, farmId, "${tx.category}: ${tx.description.take(30)}", tx.date)
    }
}
