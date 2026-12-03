package com.example.data.repository

import com.example.data.database.BreedDao
import com.example.data.database.PoultryDao
import com.example.data.database.SyncDao
import com.example.data.model.*
import kotlinx.coroutines.flow.Flow

class PoultryRepository(
    private val poultryDao: PoultryDao,
    private val breedDao: BreedDao,
    private val syncDao: SyncDao? = null
) {
    fun getBatchesForFarm(farmId: String): Flow<List<PoultryBatchEntity>> =
        poultryDao.getBatchesForFarm(farmId)

    fun getAllBreeds(): Flow<List<BreedEntity>> =
        breedDao.getAllBreeds()

    fun getTotalActiveBirds(farmId: String): Flow<Int?> =
        poultryDao.getTotalActiveBirds(farmId)

    fun getActiveBatchesCount(farmId: String): Flow<Int> =
        poultryDao.getActiveBatchesCount(farmId)

    fun getMortalityForFarm(farmId: String): Flow<List<MortalityRecordEntity>> =
        poultryDao.getMortalityForFarm(farmId)

    fun getTotalMortality(farmId: String): Flow<Int?> =
        poultryDao.getTotalMortality(farmId)

    suspend fun createBatch(
        farmId: String,
        enterpriseId: String? = null,
        batchName: String,
        breedId: String,
        breedName: String,
        birdType: BirdType,
        quantity: Int,
        acquisitionDate: Long,
        ageInWeeks: Int,
        housingLocation: String,
        costPerBird: Double,
        supplier: String,
        notes: String
    ): PoultryBatchEntity {
        val batch = PoultryBatchEntity(
            farmId = farmId,
            enterpriseId = enterpriseId,
            batchName = batchName,
            breedId = breedId,
            breedName = breedName,
            birdType = birdType,
            initialQuantity = quantity,
            currentQuantity = quantity,
            acquisitionDate = acquisitionDate,
            ageInWeeksAtAcquisition = ageInWeeks,
            housingLocation = housingLocation,
            costPerBird = costPerBird,
            totalAcquisitionCost = quantity * costPerBird,
            supplier = supplier,
            notes = notes
        )
        poultryDao.insertBatch(batch)
        syncDao.enqueueUpsert(SyncEntityType.POULTRY_BATCH, batch.id, farmId, batch.batchName, batch.createdAt)
        return batch
    }

    suspend fun recordMortality(
        batch: PoultryBatchEntity,
        count: Int,
        ageInWeeks: Int,
        suspectedCause: String,
        symptoms: String,
        notes: String,
        recordedBy: String
    ) {
        val actualCount = count.coerceIn(1, batch.currentQuantity.coerceAtLeast(1))
        val record = MortalityRecordEntity(
            farmId = batch.farmId,
            batchId = batch.id,
            batchName = batch.batchName,
            numberOfBirds = actualCount,
            ageInWeeks = ageInWeeks,
            suspectedCause = suspectedCause,
            symptoms = symptoms,
            notes = notes,
            recordedBy = recordedBy
        )
        poultryDao.insertMortality(record)
        syncDao.enqueueUpsert(SyncEntityType.MORTALITY, record.id, batch.farmId, "${batch.batchName} (-$actualCount)", record.date)

        val remaining = (batch.currentQuantity - actualCount).coerceAtLeast(0)
        val newStatus = if (remaining == 0) BatchStatus.COMPLETED else batch.status
        val updatedBatch = batch.copy(currentQuantity = remaining, status = newStatus)
        poultryDao.updateBatch(updatedBatch)
        syncDao.enqueueUpsert(SyncEntityType.POULTRY_BATCH, updatedBatch.id, updatedBatch.farmId, updatedBatch.batchName)
    }

    suspend fun recordBirdSale(batch: PoultryBatchEntity, count: Int) {
        val actualCount = count.coerceIn(1, batch.currentQuantity.coerceAtLeast(1))
        val remaining = (batch.currentQuantity - actualCount).coerceAtLeast(0)
        val newStatus = if (remaining == 0) BatchStatus.SOLD else batch.status
        val updatedBatch = batch.copy(currentQuantity = remaining, status = newStatus)
        poultryDao.updateBatch(updatedBatch)
        syncDao.enqueueUpsert(SyncEntityType.POULTRY_BATCH, updatedBatch.id, updatedBatch.farmId, updatedBatch.batchName)
    }

    suspend fun addCustomBreed(breed: BreedEntity) {
        breedDao.insertBreed(breed)
    }
}
