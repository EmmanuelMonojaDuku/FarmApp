package com.example.data.model

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.UUID

enum class UserRole {
    FARMER,
    FARM_WORKER,
    ADMIN
}

enum class FarmType {
    LAYER,
    BROILER,
    BREEDER,
    MIXED,
    INDIGENOUS,
    OTHER
}

enum class BirdType {
    LAYERS,
    BROILERS,
    COCKERELS,
    CHICKS,
    BREEDERS,
    KUROILERS,
    KIENYEJI,
    DUCKS,
    TURKEYS,
    OTHER
}

enum class BatchStatus {
    ACTIVE,
    SOLD,
    COMPLETED
}

enum class TransactionType {
    INCOME,
    EXPENSE
}

enum class EnterpriseCategory(val displayName: String) {
    POULTRY("Poultry"),
    PIGS("Pigs"),
    CATTLE("Cattle"),
    GOATS("Goats"),
    SHEEP("Sheep"),
    OTHER_LIVESTOCK("Other Livestock"),
    CROP_PRODUCTION("Crop Production"),
    MIXED_AGRICULTURE("Mixed Agriculture"),
    OTHER("Other Enterprise")
}

enum class EnterpriseStatus {
    ACTIVE,
    PAUSED,
    HARVESTED,
    ARCHIVED
}

enum class CropStatus {
    LAND_PREP,
    PLANTED,
    GROWING,
    HARVESTING,
    HARVESTED,
    FAILED
}

@Entity(
    tableName = "users",
    indices = [Index(value = ["email"], unique = true)]
)
data class UserEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val fullName: String,
    val email: String,
    val passwordHash: String,
    val phoneNumber: String,
    val role: UserRole = UserRole.FARMER,
    val activeFarmId: String? = null,
    val emailVerified: Boolean = false,
    val isActive: Boolean = true,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "farms",
    indices = [Index(value = ["ownerUserId"])]
)
data class FarmEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val ownerUserId: String,
    val name: String,
    val location: String,
    val district: String,
    val farmType: FarmType = FarmType.MIXED,
    val primaryPoultryType: BirdType = BirdType.LAYERS,
    val approximateBirds: Int = 0,
    val productionGoal: String = "",
    val currency: String = "UGX",
    val farmSize: Double = 0.0,
    val sizeUnit: String = "Acres",
    val ownershipType: String = "Owner-Operated",
    val managerName: String = "",
    val isArchived: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "farm_members",
    foreignKeys = [
        ForeignKey(
            entity = FarmEntity::class,
            parentColumns = ["id"],
            childColumns = ["farmId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = UserEntity::class,
            parentColumns = ["id"],
            childColumns = ["userId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["farmId"]), Index(value = ["userId"])]
)
data class FarmMemberEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val farmId: String,
    val userId: String,
    val memberName: String,
    val memberEmail: String,
    val roleLabel: String = "Farm Worker",
    val canManagePoultry: Boolean = true,
    val canRecordFeed: Boolean = true,
    val canRecordHealth: Boolean = true,
    val canRecordMortality: Boolean = true,
    val canRecordEggs: Boolean = true,
    val canViewFinance: Boolean = false,
    val canManageSettings: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "breeds")
data class BreedEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val name: String,
    val category: String,
    val description: String,
    val expectedMaturityWeeks: Int,
    val targetWeightKg: Double,
    val expectedEggsPerYear: Int,
    val isEastAfricanStandard: Boolean = true,
    val isCustom: Boolean = false
)

@Entity(
    tableName = "poultry_batches",
    indices = [Index(value = ["farmId"]), Index(value = ["enterpriseId"])]
)
data class PoultryBatchEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val farmId: String,
    val enterpriseId: String? = null,
    val batchName: String,
    val breedId: String,
    val breedName: String,
    val birdType: BirdType,
    val initialQuantity: Int,
    val currentQuantity: Int,
    val acquisitionDate: Long,
    val ageInWeeksAtAcquisition: Int,
    val housingLocation: String,
    val costPerBird: Double,
    val totalAcquisitionCost: Double,
    val supplier: String,
    val status: BatchStatus = BatchStatus.ACTIVE,
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "mortality_records",
    indices = [Index(value = ["farmId"]), Index(value = ["batchId"])]
)
data class MortalityRecordEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val farmId: String,
    val batchId: String,
    val batchName: String,
    val numberOfBirds: Int,
    val ageInWeeks: Int,
    val suspectedCause: String,
    val symptoms: String,
    val notes: String,
    val recordedBy: String,
    val date: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "feed_inventory",
    indices = [Index(value = ["farmId"])]
)
data class FeedInventoryEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val farmId: String,
    val feedType: String,
    val openingKg: Double,
    val purchasedKg: Double,
    val consumedKg: Double,
    val costPerKg: Double,
    val updatedAt: Long = System.currentTimeMillis()
) {
    val currentStockKg: Double
        get() = (openingKg + purchasedKg - consumedKg).coerceAtLeast(0.0)
}

@Entity(
    tableName = "vaccination_records",
    indices = [Index(value = ["farmId"])]
)
data class VaccinationRecordEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val farmId: String,
    val timingLabel: String,
    val vaccineName: String,
    val administrationMethod: String,
    val isCompleted: Boolean = false,
    val completedDate: Long? = null
)

@Entity(
    tableName = "egg_collections",
    indices = [Index(value = ["farmId"])]
)
data class EggCollectionEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val farmId: String,
    val batchId: String,
    val batchName: String,
    val goodEggs: Int,
    val brokenEggs: Int,
    val spoiledEggs: Int,
    val notes: String = "",
    val date: Long = System.currentTimeMillis()
) {
    val totalEggs: Int
        get() = goodEggs + brokenEggs + spoiledEggs
}

@Entity(
    tableName = "financial_transactions",
    indices = [Index(value = ["farmId"]), Index(value = ["enterpriseId"])]
)
data class FinancialTransactionEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val farmId: String,
    val enterpriseId: String? = null,
    val type: TransactionType,
    val category: String,
    val description: String,
    val amount: Double,
    val amountMinor: Long = MoneyMath.fromDouble(amount),
    val paymentMethod: String = "Cash",
    val counterpartyName: String = "",
    val referenceCode: String = "",
    val isTaxable: Boolean = false,
    val taxAmountMinor: Long = 0L,
    val date: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "notifications",
    indices = [Index(value = ["farmId"])]
)
data class NotificationEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val farmId: String,
    val title: String,
    val message: String,
    val priority: String = "INFO",
    val isRead: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "audit_logs",
    indices = [Index(value = ["farmId"]), Index(value = ["createdAt"])]
)
data class AuditLogEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val farmId: String? = null,
    val userId: String? = null,
    val actorName: String,
    val action: String,
    val details: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "enterprises",
    foreignKeys = [
        ForeignKey(
            entity = FarmEntity::class,
            parentColumns = ["id"],
            childColumns = ["farmId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["farmId"]), Index(value = ["category"])]
)
data class EnterpriseEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val farmId: String,
    val name: String,
    val category: EnterpriseCategory,
    val description: String = "",
    val locationOrArea: String = "",
    val startDate: Long = System.currentTimeMillis(),
    val status: EnterpriseStatus = EnterpriseStatus.ACTIVE,
    val assignedManagerName: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "livestock_groups",
    foreignKeys = [
        ForeignKey(
            entity = FarmEntity::class,
            parentColumns = ["id"],
            childColumns = ["farmId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = EnterpriseEntity::class,
            parentColumns = ["id"],
            childColumns = ["enterpriseId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["farmId"]), Index(value = ["enterpriseId"])]
)
data class LivestockGroupEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val farmId: String,
    val enterpriseId: String,
    val name: String,
    val species: EnterpriseCategory,
    val categoryLabel: String,
    val initialCount: Int,
    val currentCount: Int,
    val breedingCount: Int = 0,
    val offspringCount: Int = 0,
    val avgWeightKg: Double = 0.0,
    val feedConsumedKg: Double = 0.0,
    val housingArea: String = "",
    val healthStatus: String = "Healthy",
    val notes: String = "",
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "crop_cycles",
    foreignKeys = [
        ForeignKey(
            entity = FarmEntity::class,
            parentColumns = ["id"],
            childColumns = ["farmId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = EnterpriseEntity::class,
            parentColumns = ["id"],
            childColumns = ["enterpriseId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["farmId"]), Index(value = ["enterpriseId"])]
)
data class CropCycleEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val farmId: String,
    val enterpriseId: String,
    val cropName: String,
    val variety: String = "",
    val fieldLocation: String = "",
    val cultivatedArea: Double = 1.0,
    val areaUnit: String = "Acres",
    val plantingDate: Long = System.currentTimeMillis(),
    val expectedHarvestDate: Long? = null,
    val fertilizerApplied: String = "",
    val irrigationSchedule: String = "",
    val pestDiseaseNotes: String = "",
    val harvestedQuantityKg: Double = 0.0,
    val status: CropStatus = CropStatus.GROWING,
    val notes: String = "",
    val updatedAt: Long = System.currentTimeMillis()
)
