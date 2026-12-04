package com.example.data.model

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.UUID

enum class AttendanceStatus(val displayName: String) {
    PRESENT("Present"), LATE("Late"), ABSENT("Absent"), LEAVE("On leave")
}

@Entity(tableName = "attendance_records", indices = [Index(value = ["farmId"]), Index(value = ["dayEpoch"])])
data class AttendanceEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val farmId: String,
    val workerName: String,
    val workerUserId: String? = null,
    /** Days since 1970-01-01 (UTC) so one record per worker per day is easy to enforce. */
    val dayEpoch: Long,
    val status: AttendanceStatus = AttendanceStatus.PRESENT,
    val checkInAt: Long? = null,
    val checkOutAt: Long? = null,
    val notes: String = "",
    val recordedBy: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

enum class LoanStatus(val displayName: String) { ACTIVE("Active"), PAID_OFF("Paid off"), DEFAULTED("Defaulted") }

@Entity(tableName = "loans", indices = [Index(value = ["farmId"])])
data class LoanEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val farmId: String,
    val lender: String,
    val purpose: String = "",
    val principalMinor: Long,
    val outstandingMinor: Long,
    val interestRatePct: Double = 0.0,
    val startDate: Long = System.currentTimeMillis(),
    val nextPaymentDue: Long? = null,
    val installmentMinor: Long = 0L,
    val status: LoanStatus = LoanStatus.ACTIVE,
    val notes: String = "",
    val updatedAt: Long = System.currentTimeMillis()
)

enum class AssetCategory(val displayName: String) {
    LAND("Land"), BUILDING("Buildings"), VEHICLE("Vehicles"), MACHINERY("Machinery"),
    LIVESTOCK("Livestock"), OTHER("Other")
}

@Entity(tableName = "farm_assets", indices = [Index(value = ["farmId"])])
data class AssetEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val farmId: String,
    val name: String,
    val category: AssetCategory = AssetCategory.OTHER,
    val purchaseDate: Long = System.currentTimeMillis(),
    val purchaseCostMinor: Long = 0L,
    val currentValueMinor: Long = 0L,
    val location: String = "",
    val notes: String = "",
    val updatedAt: Long = System.currentTimeMillis()
)

enum class EquipmentStatus(val displayName: String) {
    OPERATIONAL("Operational"), NEEDS_SERVICE("Needs service"), BROKEN("Broken"), RETIRED("Retired")
}

@Entity(tableName = "equipment", indices = [Index(value = ["farmId"])])
data class EquipmentEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val farmId: String,
    val name: String,
    val equipmentType: String = "",
    val serialNumber: String = "",
    val status: EquipmentStatus = EquipmentStatus.OPERATIONAL,
    val purchaseDate: Long? = null,
    val lastServiceAt: Long? = null,
    val nextServiceDueAt: Long? = null,
    val hoursUsed: Double = 0.0,
    val notes: String = "",
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "equipment_maintenance", indices = [Index(value = ["farmId"]), Index(value = ["equipmentId"])])
data class EquipmentMaintenanceEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val farmId: String,
    val equipmentId: String,
    val performedAt: Long = System.currentTimeMillis(),
    val description: String,
    val costMinor: Long = 0L,
    val performedBy: String = ""
)

enum class BreedingOutcome(val displayName: String) {
    MATED("Mated"), PREGNANT("Pregnant / incubating"), BORN("Born / hatched"), FAILED("Failed")
}

@Entity(tableName = "breeding_records", indices = [Index(value = ["farmId"])])
data class BreedingRecordEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val farmId: String,
    val enterpriseId: String? = null,
    val species: String,
    val damLabel: String,
    val sireLabel: String = "",
    val matingDate: Long = System.currentTimeMillis(),
    val expectedBirthDate: Long? = null,
    val outcome: BreedingOutcome = BreedingOutcome.MATED,
    val birthDate: Long? = null,
    val offspringCount: Int = 0,
    val offspringLost: Int = 0,
    val notes: String = "",
    val updatedAt: Long = System.currentTimeMillis()
)

/** One row per farm: which alert types are on, and which external channels are configured. */
@Entity(tableName = "notification_preferences")
data class NotificationPrefsEntity(
    @PrimaryKey val farmId: String,
    val vaccinationReminders: Boolean = true,
    val medicationReminders: Boolean = true,
    val lowStockAlerts: Boolean = true,
    val paymentReminders: Boolean = true,
    val taskDeadlines: Boolean = true,
    val equipmentService: Boolean = true,
    val productionAlerts: Boolean = true,
    val weatherAlerts: Boolean = false,
    val aiAlerts: Boolean = true,
    val smsEnabled: Boolean = false,
    val smsNumber: String = "",
    val emailEnabled: Boolean = false,
    val emailAddress: String = "",
    val whatsappEnabled: Boolean = false,
    val whatsappNumber: String = "",
    val updatedAt: Long = System.currentTimeMillis()
)
