package com.example.data.model

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.UUID

enum class HealthRecordType(val displayName: String) {
    VACCINATION("Vaccination"),
    MEDICATION("Medication"),
    DISEASE_INCIDENT("Disease Incident"),
    VET_VISIT("Vet Visit"),
    DEWORMING("Deworming"),
    BIOSECURITY("Biosecurity")
}

enum class HealthRecordStatus(val displayName: String) {
    ACTIVE_TREATMENT("Active Treatment"),
    MONITORING("Monitoring"),
    RESOLVED("Resolved")
}

enum class TaskPriority(val displayName: String) {
    LOW("Low"),
    MEDIUM("Medium"),
    HIGH("High"),
    URGENT("Urgent")
}

enum class TaskCategory(val displayName: String) {
    FEEDING("Feeding"),
    HEALTH_VET("Health & Vet"),
    CLEANING_BIOSECURITY("Cleaning"),
    EGG_HARVEST("Eggs & Harvest"),
    CROP_FIELD("Crop Field"),
    MAINTENANCE("Maintenance"),
    SALES_DELIVERY("Delivery"),
    GENERAL("General")
}

enum class SupplyCategory(val displayName: String) {
    MEDICATION_VACCINE("Vaccines & Meds"),
    DISINFECTANT("Disinfectants"),
    EQUIPMENT_TOOLS("Equipment & Tools"),
    SEED_FERTILIZER("Seeds & Fertilizer"),
    PACKAGING_TRAYS("Trays & Packaging"),
    OTHER("Other Supplies")
}

@Entity(
    tableName = "health_records",
    foreignKeys = [
        ForeignKey(
            entity = FarmEntity::class,
            parentColumns = ["id"],
            childColumns = ["farmId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["farmId"]), Index(value = ["enterpriseId"]), Index(value = ["status"])]
)
data class HealthRecordEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val farmId: String,
    val enterpriseId: String? = null,
    val subjectLabel: String,
    val recordType: HealthRecordType,
    val conditionOrTreatment: String,
    val symptoms: String = "",
    val medicationName: String = "",
    val dosage: String = "",
    val vetName: String = "",
    val withdrawalDays: Int = 0,
    val costMinor: Long = 0L,
    val status: HealthRecordStatus = HealthRecordStatus.ACTIVE_TREATMENT,
    val notes: String = "",
    val recordedBy: String = "Farmer",
    val recordedAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "farm_tasks",
    foreignKeys = [
        ForeignKey(
            entity = FarmEntity::class,
            parentColumns = ["id"],
            childColumns = ["farmId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["farmId"]), Index(value = ["enterpriseId"]), Index(value = ["isCompleted"])]
)
data class FarmTaskEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val farmId: String,
    val enterpriseId: String? = null,
    val title: String,
    val description: String = "",
    val category: TaskCategory = TaskCategory.GENERAL,
    val priority: TaskPriority = TaskPriority.MEDIUM,
    val assigneeName: String = "Farm Team",
    val dueAtMillis: Long = System.currentTimeMillis(),
    val isRecurringDaily: Boolean = false,
    val isCompleted: Boolean = false,
    val completedAtMillis: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "supply_items",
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
data class SupplyItemEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val farmId: String,
    val enterpriseId: String? = null,
    val name: String,
    val category: SupplyCategory,
    val quantity: Double,
    val unit: String,
    val reorderLevel: Double = 5.0,
    val unitCostMinor: Long = 0L,
    val supplierName: String = "",
    val notes: String = "",
    val updatedAt: Long = System.currentTimeMillis()
) {
    val isLowStock: Boolean
        get() = quantity <= reorderLevel
}
