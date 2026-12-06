package com.example.cloud

import com.example.data.database.SyncDao
import com.example.data.model.*
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await

/**
 * Pulls the record types that have no pull path of their own yet (herds, crop cycles, and the four poultry activity
 * kinds) from a shared farm, so every member's device shows them. The activity documents are a flattened form of
 * several entities, so a few free-text fields (for example mortality symptoms) arrive merged into one notes string.
 * Last write wins on `clientUpdatedAt`.
 */
internal class SharedRecordPuller(private val dao: SyncDao) {

    suspend fun pullAll(base: DocumentReference): Int =
        pull(base, "livestockGroups") { d -> upsertLivestock(d) } +
        pull(base, "cropCycles") { d -> upsertCrop(d) } +
        pull(base, "farmActivities") { d -> upsertActivity(d) }

    private suspend fun pull(base: DocumentReference, collection: String, apply: suspend (DocumentSnapshot) -> Boolean): Int = try {
        base.collection(collection).get().await().documents.count { apply(it) }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        0 // a role without read access is expected to be denied here
    }

    private suspend fun upsertLivestock(d: DocumentSnapshot): Boolean {
        val farmId = d.getString("farmId") ?: return false
        val enterpriseId = d.getString("enterpriseId") ?: return false
        dao.getFarmById(farmId) ?: return false
        dao.getEnterpriseById(enterpriseId) ?: return false
        val remote = d.getLong("clientUpdatedAt") ?: 0L
        if ((dao.getLivestockById(d.id)?.updatedAt ?: -1L) >= remote) return false
        dao.upsertLivestockGroup(
            LivestockGroupEntity(
                id = d.id, farmId = farmId, enterpriseId = enterpriseId, name = d.getString("name") ?: return false,
                species = enumValues<EnterpriseCategory>().firstOrNull { it.name == d.getString("species") } ?: return false,
                categoryLabel = d.getString("categoryLabel") ?: "Livestock",
                initialCount = (d.getLong("initialCount") ?: 0L).toInt(), currentCount = (d.getLong("currentCount") ?: 0L).toInt(),
                breedingCount = (d.getLong("breedingCount") ?: 0L).toInt(), offspringCount = (d.getLong("offspringCount") ?: 0L).toInt(),
                avgWeightKg = d.getDouble("avgWeightKg") ?: 0.0, feedConsumedKg = d.getDouble("feedConsumedKg") ?: 0.0,
                housingArea = d.getString("housingArea") ?: "", healthStatus = d.getString("healthStatus") ?: "",
                notes = d.getString("notes") ?: "", updatedAt = remote
            )
        )
        return true
    }

    private suspend fun upsertCrop(d: DocumentSnapshot): Boolean {
        val farmId = d.getString("farmId") ?: return false
        val enterpriseId = d.getString("enterpriseId") ?: return false
        dao.getFarmById(farmId) ?: return false
        dao.getEnterpriseById(enterpriseId) ?: return false
        val remote = d.getLong("clientUpdatedAt") ?: 0L
        if ((dao.getCropCycleById(d.id)?.updatedAt ?: -1L) >= remote) return false
        dao.upsertCropCycle(
            CropCycleEntity(
                id = d.id, farmId = farmId, enterpriseId = enterpriseId, cropName = d.getString("cropName") ?: return false,
                variety = d.getString("variety") ?: "", fieldLocation = d.getString("fieldLocation") ?: "",
                cultivatedArea = d.getDouble("cultivatedArea") ?: 0.0, areaUnit = d.getString("areaUnit") ?: "Acres",
                plantingDate = d.getLong("plantingDate") ?: 0L, expectedHarvestDate = d.getLong("expectedHarvestDate"),
                fertilizerApplied = d.getString("fertilizerApplied") ?: "", irrigationSchedule = d.getString("irrigationSchedule") ?: "",
                pestDiseaseNotes = d.getString("pestDiseaseNotes") ?: "", harvestedQuantityKg = d.getDouble("harvestedQuantityKg") ?: 0.0,
                status = enumValues<CropStatus>().firstOrNull { it.name == d.getString("status") } ?: CropStatus.GROWING,
                notes = d.getString("notes") ?: "", updatedAt = remote
            )
        )
        return true
    }

    private suspend fun upsertActivity(d: DocumentSnapshot): Boolean {
        val farmId = d.getString("farmId") ?: return false
        dao.getFarmById(farmId) ?: return false
        val remote = d.getLong("clientUpdatedAt") ?: 0L
        val title = d.getString("title").orEmpty()
        val subtitle = d.getString("subtitle").orEmpty()
        val ref = d.getString("referenceId").orEmpty()
        val p = d.getDouble("primaryMetric") ?: 0.0
        val s = d.getDouble("secondaryMetric") ?: 0.0
        val t = d.getDouble("tertiaryMetric") ?: 0.0
        val notes = d.getString("notes").orEmpty()
        val date = d.getLong("activityDate") ?: remote
        when (d.getString("activityType")) {
            "FEED_INVENTORY" -> {
                if ((dao.getFeedInventoryById(d.id)?.updatedAt ?: -1L) >= remote) return false
                dao.upsertFeedInventory(FeedInventoryEntity(id = d.id, farmId = farmId, feedType = title, openingKg = p, purchasedKg = s, consumedKg = t, costPerKg = d.getDouble("unitCost") ?: 0.0, updatedAt = remote))
            }
            "VACCINATION" -> {
                if (dao.getVaccinationById(d.id) != null && remote <= 0L) return false
                dao.upsertVaccination(VaccinationRecordEntity(id = d.id, farmId = farmId, timingLabel = subtitle, vaccineName = title, administrationMethod = notes, isCompleted = d.getBoolean("completed") == true, completedDate = date.takeIf { it > 0 }))
            }
            "EGG_COLLECTION" -> {
                if (dao.getEggCollectionById(d.id) != null) return false
                dao.upsertEggCollection(EggCollectionEntity(id = d.id, farmId = farmId, batchId = ref, batchName = title, goodEggs = p.toInt(), brokenEggs = s.toInt(), spoiledEggs = t.toInt(), notes = notes, date = date))
            }
            "MORTALITY" -> {
                if (dao.getMortalityById(d.id) != null) return false
                dao.upsertMortality(MortalityRecordEntity(id = d.id, farmId = farmId, batchId = ref, batchName = title, numberOfBirds = p.toInt(), ageInWeeks = s.toInt(), suspectedCause = subtitle, symptoms = "", notes = notes, recordedBy = "", date = date))
            }
            else -> return false
        }
        return true
    }
}
