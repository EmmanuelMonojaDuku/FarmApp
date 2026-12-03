package com.example.data.database

import androidx.room.TypeConverter
import com.example.data.model.AccountType
import com.example.data.model.BatchStatus
import com.example.data.model.BirdType
import com.example.data.model.CropStatus
import com.example.data.model.EnterpriseCategory
import com.example.data.model.EnterpriseStatus
import com.example.data.model.FarmType
import com.example.data.model.HealthRecordStatus
import com.example.data.model.HealthRecordType
import com.example.data.model.InvoiceStatus
import com.example.data.model.InvoiceType
import com.example.data.model.SupplyCategory
import com.example.data.model.SyncEntityType
import com.example.data.model.SyncOperation
import com.example.data.model.SyncQueueStatus
import com.example.data.model.TaskCategory
import com.example.data.model.TaskPriority
import com.example.data.model.TransactionType
import com.example.data.model.UserRole

class Converters {
    @TypeConverter
    fun fromUserRole(value: UserRole): String = value.name

    @TypeConverter
    fun toUserRole(value: String): UserRole = enumValueOf(value)

    @TypeConverter
    fun fromFarmType(value: FarmType): String = value.name

    @TypeConverter
    fun toFarmType(value: String): FarmType = enumValueOf(value)

    @TypeConverter
    fun fromBirdType(value: BirdType): String = value.name

    @TypeConverter
    fun toBirdType(value: String): BirdType = enumValueOf(value)

    @TypeConverter
    fun fromBatchStatus(value: BatchStatus): String = value.name

    @TypeConverter
    fun toBatchStatus(value: String): BatchStatus = enumValueOf(value)

    @TypeConverter
    fun fromTransactionType(value: TransactionType): String = value.name

    @TypeConverter
    fun toTransactionType(value: String): TransactionType = enumValueOf(value)

    @TypeConverter
    fun fromEnterpriseCategory(value: EnterpriseCategory): String = value.name

    @TypeConverter
    fun toEnterpriseCategory(value: String): EnterpriseCategory = enumValueOf(value)

    @TypeConverter
    fun fromEnterpriseStatus(value: EnterpriseStatus): String = value.name

    @TypeConverter
    fun toEnterpriseStatus(value: String): EnterpriseStatus = enumValueOf(value)

    @TypeConverter
    fun fromCropStatus(value: CropStatus): String = value.name

    @TypeConverter
    fun toCropStatus(value: String): CropStatus = enumValueOf(value)

    @TypeConverter
    fun fromInvoiceType(value: InvoiceType): String = value.name

    @TypeConverter
    fun toInvoiceType(value: String): InvoiceType = enumValueOf(value)

    @TypeConverter
    fun fromInvoiceStatus(value: InvoiceStatus): String = value.name

    @TypeConverter
    fun toInvoiceStatus(value: String): InvoiceStatus = enumValueOf(value)

    @TypeConverter
    fun fromAccountType(value: AccountType): String = value.name

    @TypeConverter
    fun toAccountType(value: String): AccountType = enumValueOf(value)

    @TypeConverter
    fun fromSyncEntityType(value: SyncEntityType): String = value.name

    @TypeConverter
    fun toSyncEntityType(value: String): SyncEntityType =
        enumValues<SyncEntityType>().firstOrNull { it.name == value } ?: SyncEntityType.FARM

    @TypeConverter
    fun fromSyncOperation(value: SyncOperation): String = value.name

    @TypeConverter
    fun toSyncOperation(value: String): SyncOperation =
        enumValues<SyncOperation>().firstOrNull { it.name == value } ?: SyncOperation.UPSERT

    @TypeConverter
    fun fromSyncQueueStatus(value: SyncQueueStatus): String = value.name

    @TypeConverter
    fun toSyncQueueStatus(value: String): SyncQueueStatus =
        enumValues<SyncQueueStatus>().firstOrNull { it.name == value } ?: SyncQueueStatus.PENDING

    @TypeConverter
    fun fromHealthRecordType(value: HealthRecordType): String = value.name

    @TypeConverter
    fun toHealthRecordType(value: String): HealthRecordType =
        enumValues<HealthRecordType>().firstOrNull { it.name == value } ?: HealthRecordType.MEDICATION

    @TypeConverter
    fun fromHealthRecordStatus(value: HealthRecordStatus): String = value.name

    @TypeConverter
    fun toHealthRecordStatus(value: String): HealthRecordStatus =
        enumValues<HealthRecordStatus>().firstOrNull { it.name == value } ?: HealthRecordStatus.ACTIVE_TREATMENT

    @TypeConverter
    fun fromTaskPriority(value: TaskPriority): String = value.name

    @TypeConverter
    fun toTaskPriority(value: String): TaskPriority =
        enumValues<TaskPriority>().firstOrNull { it.name == value } ?: TaskPriority.MEDIUM

    @TypeConverter
    fun fromTaskCategory(value: TaskCategory): String = value.name

    @TypeConverter
    fun toTaskCategory(value: String): TaskCategory =
        enumValues<TaskCategory>().firstOrNull { it.name == value } ?: TaskCategory.GENERAL

    @TypeConverter
    fun fromSupplyCategory(value: SupplyCategory): String = value.name

    @TypeConverter
    fun toSupplyCategory(value: String): SupplyCategory =
        enumValues<SupplyCategory>().firstOrNull { it.name == value } ?: SupplyCategory.OTHER
}
