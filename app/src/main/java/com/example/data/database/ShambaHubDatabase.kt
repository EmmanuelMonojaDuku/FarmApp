package com.example.data.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.model.*
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Database(
    entities = [
        UserEntity::class,
        FarmEntity::class,
        FarmMemberEntity::class,
        BreedEntity::class,
        PoultryBatchEntity::class,
        MortalityRecordEntity::class,
        FeedInventoryEntity::class,
        VaccinationRecordEntity::class,
        EggCollectionEntity::class,
        FinancialTransactionEntity::class,
        NotificationEntity::class,
        AuditLogEntity::class,
        EnterpriseEntity::class,
        LivestockGroupEntity::class,
        CropCycleEntity::class,
        FinancialBudgetEntity::class,
        FinancialInvoiceEntity::class,
        CustomerAccountEntity::class,
        SyncQueueEntity::class,
        SyncConflictEntity::class,
        SyncCheckpointEntity::class,
        HealthRecordEntity::class,
        FarmTaskEntity::class,
        SupplyItemEntity::class,
        AttendanceEntity::class,
        LoanEntity::class,
        AssetEntity::class,
        EquipmentEntity::class,
        EquipmentMaintenanceEntity::class,
        BreedingRecordEntity::class,
        NotificationPrefsEntity::class,
        SharedFarmLinkEntity::class
    ],
    version = 8,
    exportSchema = true
)
@TypeConverters(Converters::class)
abstract class ShambaHubDatabase : RoomDatabase() {

    abstract fun userDao(): UserDao
    abstract fun farmDao(): FarmDao
    abstract fun farmMemberDao(): FarmMemberDao
    abstract fun breedDao(): BreedDao
    abstract fun poultryDao(): PoultryDao
    abstract fun operationsDao(): OperationsDao
    abstract fun operationsModuleDao(): OperationsModuleDao
    abstract fun financeDao(): FinanceDao
    abstract fun financeAdvancedDao(): FinanceAdvancedDao
    abstract fun notificationDao(): NotificationDao
    abstract fun auditLogDao(): AuditLogDao
    abstract fun enterpriseDao(): EnterpriseDao
    abstract fun livestockDao(): LivestockDao
    abstract fun cropDao(): CropDao
    abstract fun syncDao(): SyncDao
    abstract fun platformDao(): PlatformDao

    companion object {
        // MIGRATION_6_7 SQL is copied from Room's generated schema for the new entities.
        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS `attendance_records` (`id` TEXT NOT NULL, `farmId` TEXT NOT NULL, `workerName` TEXT NOT NULL, `workerUserId` TEXT, `dayEpoch` INTEGER NOT NULL, `status` TEXT NOT NULL, `checkInAt` INTEGER, `checkOutAt` INTEGER, `notes` TEXT NOT NULL, `recordedBy` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, PRIMARY KEY(`id`))")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_attendance_records_farmId` ON `attendance_records` (`farmId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_attendance_records_dayEpoch` ON `attendance_records` (`dayEpoch`)")
                db.execSQL("CREATE TABLE IF NOT EXISTS `loans` (`id` TEXT NOT NULL, `farmId` TEXT NOT NULL, `lender` TEXT NOT NULL, `purpose` TEXT NOT NULL, `principalMinor` INTEGER NOT NULL, `outstandingMinor` INTEGER NOT NULL, `interestRatePct` REAL NOT NULL, `startDate` INTEGER NOT NULL, `nextPaymentDue` INTEGER, `installmentMinor` INTEGER NOT NULL, `status` TEXT NOT NULL, `notes` TEXT NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`id`))")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_loans_farmId` ON `loans` (`farmId`)")
                db.execSQL("CREATE TABLE IF NOT EXISTS `farm_assets` (`id` TEXT NOT NULL, `farmId` TEXT NOT NULL, `name` TEXT NOT NULL, `category` TEXT NOT NULL, `purchaseDate` INTEGER NOT NULL, `purchaseCostMinor` INTEGER NOT NULL, `currentValueMinor` INTEGER NOT NULL, `location` TEXT NOT NULL, `notes` TEXT NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`id`))")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_farm_assets_farmId` ON `farm_assets` (`farmId`)")
                db.execSQL("CREATE TABLE IF NOT EXISTS `equipment` (`id` TEXT NOT NULL, `farmId` TEXT NOT NULL, `name` TEXT NOT NULL, `equipmentType` TEXT NOT NULL, `serialNumber` TEXT NOT NULL, `status` TEXT NOT NULL, `purchaseDate` INTEGER, `lastServiceAt` INTEGER, `nextServiceDueAt` INTEGER, `hoursUsed` REAL NOT NULL, `notes` TEXT NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`id`))")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_equipment_farmId` ON `equipment` (`farmId`)")
                db.execSQL("CREATE TABLE IF NOT EXISTS `equipment_maintenance` (`id` TEXT NOT NULL, `farmId` TEXT NOT NULL, `equipmentId` TEXT NOT NULL, `performedAt` INTEGER NOT NULL, `description` TEXT NOT NULL, `costMinor` INTEGER NOT NULL, `performedBy` TEXT NOT NULL, PRIMARY KEY(`id`))")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_equipment_maintenance_farmId` ON `equipment_maintenance` (`farmId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_equipment_maintenance_equipmentId` ON `equipment_maintenance` (`equipmentId`)")
                db.execSQL("CREATE TABLE IF NOT EXISTS `breeding_records` (`id` TEXT NOT NULL, `farmId` TEXT NOT NULL, `enterpriseId` TEXT, `species` TEXT NOT NULL, `damLabel` TEXT NOT NULL, `sireLabel` TEXT NOT NULL, `matingDate` INTEGER NOT NULL, `expectedBirthDate` INTEGER, `outcome` TEXT NOT NULL, `birthDate` INTEGER, `offspringCount` INTEGER NOT NULL, `offspringLost` INTEGER NOT NULL, `notes` TEXT NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`id`))")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_breeding_records_farmId` ON `breeding_records` (`farmId`)")
                db.execSQL("CREATE TABLE IF NOT EXISTS `notification_preferences` (`farmId` TEXT NOT NULL, `vaccinationReminders` INTEGER NOT NULL, `medicationReminders` INTEGER NOT NULL, `lowStockAlerts` INTEGER NOT NULL, `paymentReminders` INTEGER NOT NULL, `taskDeadlines` INTEGER NOT NULL, `equipmentService` INTEGER NOT NULL, `productionAlerts` INTEGER NOT NULL, `weatherAlerts` INTEGER NOT NULL, `aiAlerts` INTEGER NOT NULL, `smsEnabled` INTEGER NOT NULL, `smsNumber` TEXT NOT NULL, `emailEnabled` INTEGER NOT NULL, `emailAddress` TEXT NOT NULL, `whatsappEnabled` INTEGER NOT NULL, `whatsappNumber` TEXT NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`farmId`))")
            }
        }

        val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS `shared_farm_links` (`farmId` TEXT NOT NULL, `ownerUid` TEXT NOT NULL, `isOwner` INTEGER NOT NULL, `localUserId` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, PRIMARY KEY(`farmId`))")
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `farms` ADD COLUMN `farmSize` REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE `farms` ADD COLUMN `sizeUnit` TEXT NOT NULL DEFAULT 'Acres'")
                db.execSQL("ALTER TABLE `farms` ADD COLUMN `ownershipType` TEXT NOT NULL DEFAULT 'Owner-Operated'")
                db.execSQL("ALTER TABLE `farms` ADD COLUMN `managerName` TEXT NOT NULL DEFAULT ''")

                db.execSQL("ALTER TABLE `poultry_batches` ADD COLUMN `enterpriseId` TEXT")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_poultry_batches_enterpriseId` ON `poultry_batches` (`enterpriseId`)")

                db.execSQL("ALTER TABLE `financial_transactions` ADD COLUMN `enterpriseId` TEXT")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_financial_transactions_enterpriseId` ON `financial_transactions` (`enterpriseId`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `enterprises` (
                        `id` TEXT NOT NULL,
                        `farmId` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `category` TEXT NOT NULL,
                        `description` TEXT NOT NULL,
                        `locationOrArea` TEXT NOT NULL,
                        `startDate` INTEGER NOT NULL,
                        `status` TEXT NOT NULL,
                        `assignedManagerName` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`),
                        FOREIGN KEY(`farmId`) REFERENCES `farms`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_enterprises_farmId` ON `enterprises` (`farmId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_enterprises_category` ON `enterprises` (`category`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `livestock_groups` (
                        `id` TEXT NOT NULL,
                        `farmId` TEXT NOT NULL,
                        `enterpriseId` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `species` TEXT NOT NULL,
                        `categoryLabel` TEXT NOT NULL,
                        `initialCount` INTEGER NOT NULL,
                        `currentCount` INTEGER NOT NULL,
                        `breedingCount` INTEGER NOT NULL,
                        `offspringCount` INTEGER NOT NULL,
                        `avgWeightKg` REAL NOT NULL,
                        `feedConsumedKg` REAL NOT NULL,
                        `housingArea` TEXT NOT NULL,
                        `healthStatus` TEXT NOT NULL,
                        `notes` TEXT NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`),
                        FOREIGN KEY(`farmId`) REFERENCES `farms`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
                        FOREIGN KEY(`enterpriseId`) REFERENCES `enterprises`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_livestock_groups_farmId` ON `livestock_groups` (`farmId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_livestock_groups_enterpriseId` ON `livestock_groups` (`enterpriseId`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `crop_cycles` (
                        `id` TEXT NOT NULL,
                        `farmId` TEXT NOT NULL,
                        `enterpriseId` TEXT NOT NULL,
                        `cropName` TEXT NOT NULL,
                        `variety` TEXT NOT NULL,
                        `fieldLocation` TEXT NOT NULL,
                        `cultivatedArea` REAL NOT NULL,
                        `areaUnit` TEXT NOT NULL,
                        `plantingDate` INTEGER NOT NULL,
                        `expectedHarvestDate` INTEGER,
                        `fertilizerApplied` TEXT NOT NULL,
                        `irrigationSchedule` TEXT NOT NULL,
                        `pestDiseaseNotes` TEXT NOT NULL,
                        `harvestedQuantityKg` REAL NOT NULL,
                        `status` TEXT NOT NULL,
                        `notes` TEXT NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`),
                        FOREIGN KEY(`farmId`) REFERENCES `farms`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
                        FOREIGN KEY(`enterpriseId`) REFERENCES `enterprises`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_crop_cycles_farmId` ON `crop_cycles` (`farmId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_crop_cycles_enterpriseId` ON `crop_cycles` (`enterpriseId`)")
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `financial_transactions` ADD COLUMN `amountMinor` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `financial_transactions` ADD COLUMN `paymentMethod` TEXT NOT NULL DEFAULT 'Cash'")
                db.execSQL("ALTER TABLE `financial_transactions` ADD COLUMN `counterpartyName` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `financial_transactions` ADD COLUMN `referenceCode` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `financial_transactions` ADD COLUMN `isTaxable` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `financial_transactions` ADD COLUMN `taxAmountMinor` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("UPDATE `financial_transactions` SET `amountMinor` = CAST(ROUND(`amount` * 100.0) AS INTEGER)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `financial_budgets` (
                        `id` TEXT NOT NULL,
                        `farmId` TEXT NOT NULL,
                        `enterpriseId` TEXT,
                        `category` TEXT NOT NULL,
                        `periodLabel` TEXT NOT NULL,
                        `allocatedMinor` INTEGER NOT NULL,
                        `alertThresholdPct` INTEGER NOT NULL,
                        `notes` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`),
                        FOREIGN KEY(`farmId`) REFERENCES `farms`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_financial_budgets_farmId` ON `financial_budgets` (`farmId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_financial_budgets_enterpriseId` ON `financial_budgets` (`enterpriseId`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `financial_invoices` (
                        `id` TEXT NOT NULL,
                        `farmId` TEXT NOT NULL,
                        `enterpriseId` TEXT,
                        `invoiceType` TEXT NOT NULL,
                        `invoiceNumber` TEXT NOT NULL,
                        `counterpartyName` TEXT NOT NULL,
                        `counterpartyPhone` TEXT NOT NULL,
                        `description` TEXT NOT NULL,
                        `totalMinor` INTEGER NOT NULL,
                        `paidMinor` INTEGER NOT NULL,
                        `dueDate` INTEGER NOT NULL,
                        `status` TEXT NOT NULL,
                        `notes` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`),
                        FOREIGN KEY(`farmId`) REFERENCES `farms`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_financial_invoices_farmId` ON `financial_invoices` (`farmId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_financial_invoices_enterpriseId` ON `financial_invoices` (`enterpriseId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_financial_invoices_status` ON `financial_invoices` (`status`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `customer_accounts` (
                        `id` TEXT NOT NULL,
                        `farmId` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `phone` TEXT NOT NULL,
                        `accountType` TEXT NOT NULL,
                        `location` TEXT NOT NULL,
                        `notes` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`),
                        FOREIGN KEY(`farmId`) REFERENCES `farms`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_customer_accounts_farmId` ON `customer_accounts` (`farmId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_customer_accounts_accountType` ON `customer_accounts` (`accountType`)")
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `sync_queue` (
                        `id` TEXT NOT NULL,
                        `entityType` TEXT NOT NULL,
                        `entityId` TEXT NOT NULL,
                        `farmId` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `operation` TEXT NOT NULL,
                        `status` TEXT NOT NULL,
                        `retryCount` INTEGER NOT NULL,
                        `lastError` TEXT,
                        `clientUpdatedAt` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_sync_queue_status` ON `sync_queue` (`status`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_sync_queue_farmId` ON `sync_queue` (`farmId`)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_sync_queue_entityType_entityId` ON `sync_queue` (`entityType`, `entityId`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `sync_conflicts` (
                        `id` TEXT NOT NULL,
                        `entityType` TEXT NOT NULL,
                        `entityId` TEXT NOT NULL,
                        `farmId` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `localSummary` TEXT NOT NULL,
                        `cloudSummary` TEXT NOT NULL,
                        `cloudPayloadJson` TEXT NOT NULL,
                        `localUpdatedAt` INTEGER NOT NULL,
                        `cloudUpdatedAt` INTEGER NOT NULL,
                        `detectedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_sync_conflicts_farmId` ON `sync_conflicts` (`farmId`)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_sync_conflicts_entityType_entityId` ON `sync_conflicts` (`entityType`, `entityId`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `sync_checkpoints` (
                        `id` TEXT NOT NULL,
                        `firebaseUid` TEXT NOT NULL,
                        `googleEmail` TEXT NOT NULL,
                        `lastPullAtMillis` INTEGER NOT NULL,
                        `lastPushAtMillis` INTEGER NOT NULL,
                        `lastResultSummary` TEXT NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `health_records` (
                        `id` TEXT NOT NULL,
                        `farmId` TEXT NOT NULL,
                        `enterpriseId` TEXT,
                        `subjectLabel` TEXT NOT NULL,
                        `recordType` TEXT NOT NULL,
                        `conditionOrTreatment` TEXT NOT NULL,
                        `symptoms` TEXT NOT NULL,
                        `medicationName` TEXT NOT NULL,
                        `dosage` TEXT NOT NULL,
                        `vetName` TEXT NOT NULL,
                        `withdrawalDays` INTEGER NOT NULL,
                        `costMinor` INTEGER NOT NULL,
                        `status` TEXT NOT NULL,
                        `notes` TEXT NOT NULL,
                        `recordedBy` TEXT NOT NULL,
                        `recordedAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`),
                        FOREIGN KEY(`farmId`) REFERENCES `farms`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_health_records_farmId` ON `health_records` (`farmId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_health_records_enterpriseId` ON `health_records` (`enterpriseId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_health_records_status` ON `health_records` (`status`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `farm_tasks` (
                        `id` TEXT NOT NULL,
                        `farmId` TEXT NOT NULL,
                        `enterpriseId` TEXT,
                        `title` TEXT NOT NULL,
                        `description` TEXT NOT NULL,
                        `category` TEXT NOT NULL,
                        `priority` TEXT NOT NULL,
                        `assigneeName` TEXT NOT NULL,
                        `dueAtMillis` INTEGER NOT NULL,
                        `isRecurringDaily` INTEGER NOT NULL,
                        `isCompleted` INTEGER NOT NULL,
                        `completedAtMillis` INTEGER,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`),
                        FOREIGN KEY(`farmId`) REFERENCES `farms`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_farm_tasks_farmId` ON `farm_tasks` (`farmId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_farm_tasks_enterpriseId` ON `farm_tasks` (`enterpriseId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_farm_tasks_isCompleted` ON `farm_tasks` (`isCompleted`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `supply_items` (
                        `id` TEXT NOT NULL,
                        `farmId` TEXT NOT NULL,
                        `enterpriseId` TEXT,
                        `name` TEXT NOT NULL,
                        `category` TEXT NOT NULL,
                        `quantity` REAL NOT NULL,
                        `unit` TEXT NOT NULL,
                        `reorderLevel` REAL NOT NULL,
                        `unitCostMinor` INTEGER NOT NULL,
                        `supplierName` TEXT NOT NULL,
                        `notes` TEXT NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`),
                        FOREIGN KEY(`farmId`) REFERENCES `farms`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_supply_items_farmId` ON `supply_items` (`farmId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_supply_items_category` ON `supply_items` (`category`)")
            }
        }

        /** Every migration, in order. `MigrationCoverageTest` fails if a version bump has no migration here. */
        val ALL_MIGRATIONS: Array<Migration> get() = arrayOf(MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8)

        @Volatile
        private var INSTANCE: ShambaHubDatabase? = null

        fun getDatabase(context: Context, scope: CoroutineScope): ShambaHubDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    ShambaHubDatabase::class.java,
                    "shambahub_database"
                )
                    .addMigrations(*ALL_MIGRATIONS)
                    // Only the long-dead version 1 may be wiped. Every other schema change must ship a migration: a
                    // missing one now fails loudly instead of silently deleting the farmer's records.
                    .fallbackToDestructiveMigrationFrom(true, 1)
                    .addCallback(ShambaDatabaseCallback(scope))
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }

    private class ShambaDatabaseCallback(
        private val scope: CoroutineScope
    ) : Callback() {
        override fun onCreate(db: SupportSQLiteDatabase) {
            super.onCreate(db)
            INSTANCE?.let { database ->
                scope.launch(Dispatchers.IO) {
                    populateInitialData(database)
                }
            }
        }
    }
}

suspend fun populateInitialData(db: ShambaHubDatabase) {
    val breedDao = db.breedDao()
    val userDao = db.userDao()
    val farmDao = db.farmDao()
    val farmMemberDao = db.farmMemberDao()
    val poultryDao = db.poultryDao()
    val opsDao = db.operationsDao()
    val financeDao = db.financeDao()
    val auditLogDao = db.auditLogDao()
    val enterpriseDao = db.enterpriseDao()
    val livestockDao = db.livestockDao()
    val cropDao = db.cropDao()
    val financeAdvancedDao = db.financeAdvancedDao()

    if (breedDao.getBreedCount() == 0) {
        val standardBreeds = listOf(
            BreedEntity(
                id = "breed_isa_brown",
                name = "ISA Brown",
                category = "Commercial Layer",
                description = "High-yield commercial layer ideal for intensive and semi-intensive East African egg farms.",
                expectedMaturityWeeks = 18,
                targetWeightKg = 2.0,
                expectedEggsPerYear = 300,
                isEastAfricanStandard = true
            ),
            BreedEntity(
                id = "breed_kuroiler",
                name = "Kuroiler",
                category = "Dual Purpose",
                description = "Hardy, scavenging-capable hybrid bred for rural and peri-urban Uganda; excels in both meat & eggs.",
                expectedMaturityWeeks = 16,
                targetWeightKg = 3.2,
                expectedEggsPerYear = 180,
                isEastAfricanStandard = true
            ),
            BreedEntity(
                id = "breed_sasso",
                name = "Sasso",
                category = "Colored Dual Purpose",
                description = "Slow-growing rustic colored bird prized for tasty meat and high disease tolerance.",
                expectedMaturityWeeks = 12,
                targetWeightKg = 2.8,
                expectedEggsPerYear = 160,
                isEastAfricanStandard = true
            ),
            BreedEntity(
                id = "breed_cobb_500",
                name = "Cobb 500",
                category = "Commercial Broiler",
                description = "Fastest growing meat broiler reaching market weight (2.2kg+) in 5 to 6 weeks with optimal feed conversion.",
                expectedMaturityWeeks = 6,
                targetWeightKg = 2.3,
                expectedEggsPerYear = 0,
                isEastAfricanStandard = true
            ),
            BreedEntity(
                id = "breed_rainbow_rooster",
                name = "Rainbow Rooster",
                category = "Dual Purpose",
                description = "Multi-colored resilient bird adapted to tropical climates and free-range smallholder systems.",
                expectedMaturityWeeks = 15,
                targetWeightKg = 2.9,
                expectedEggsPerYear = 175,
                isEastAfricanStandard = true
            ),
            BreedEntity(
                id = "breed_local_kienyeji",
                name = "Local / Kienyeji",
                category = "Indigenous",
                description = "Native East African chicken with superior heat tolerance, foraging ability, and organic market premium.",
                expectedMaturityWeeks = 22,
                targetWeightKg = 1.9,
                expectedEggsPerYear = 110,
                isEastAfricanStandard = true
            )
        )
        breedDao.insertBreeds(standardBreeds)
    }

    val demoFarmId = "farm_wakiso_sunrise"
    val farmerId = "user_demo_farmer"
    val workerId = "user_demo_worker"
    val adminId = "user_demo_admin"

    if (userDao.getUserById(farmerId) == null) {
        userDao.insertUser(
            UserEntity(
                id = farmerId,
                fullName = "Mukasa Daniel",
                email = "mukasa@shambahub.ug",
                passwordHash = hashPassword("demo1234"),
                phoneNumber = "+256 701 445 890",
                role = UserRole.FARMER,
                activeFarmId = demoFarmId,
                emailVerified = true
            )
        )
        userDao.insertUser(
            UserEntity(
                id = workerId,
                fullName = "Kato Joseph",
                email = "kato@shambahub.ug",
                passwordHash = hashPassword("demo1234"),
                phoneNumber = "+256 772 318 220",
                role = UserRole.FARM_WORKER,
                activeFarmId = demoFarmId,
                emailVerified = true
            )
        )
        userDao.insertUser(
            UserEntity(
                id = adminId,
                fullName = "Nakato Sarah",
                email = "nakato@shambahub.ug",
                passwordHash = hashPassword("demo1234"),
                phoneNumber = "+256 752 908 112",
                role = UserRole.ADMIN,
                activeFarmId = demoFarmId,
                emailVerified = true
            )
        )

        farmDao.insertFarm(
            FarmEntity(
                id = demoFarmId,
                ownerUserId = farmerId,
                name = "Wakiso Sunrise Poultry",
                location = "Matugga, off Gulu Highway",
                district = "Wakiso",
                farmType = FarmType.MIXED,
                primaryPoultryType = BirdType.LAYERS,
                approximateBirds = 750,
                productionGoal = "Supplying fresh trays to Kampala & Wakiso markets",
                currency = "UGX",
                farmSize = 6.5,
                sizeUnit = "Acres",
                ownershipType = "Owner-Operated",
                managerName = "Mukasa Daniel"
            )
        )

        val poultryEntId = "ent_wakiso_poultry"
        val piggeryEntId = "ent_wakiso_piggery"
        val cropsEntId = "ent_wakiso_crops"

        enterpriseDao.insertEnterprise(
            EnterpriseEntity(
                id = poultryEntId,
                farmId = demoFarmId,
                name = "Layer & Kuroiler Poultry Unit",
                category = EnterpriseCategory.POULTRY,
                description = "Commercial egg layers and dual-purpose Kuroilers",
                locationOrArea = "Houses A & B (1.2 Acres)",
                assignedManagerName = "Kato Joseph"
            )
        )
        enterpriseDao.insertEnterprise(
            EnterpriseEntity(
                id = piggeryEntId,
                farmId = demoFarmId,
                name = "Matugga Piggery Block",
                category = EnterpriseCategory.PIGS,
                description = "Camborough & Large White breeding sows and growers",
                locationOrArea = "Piggery Pens 1-4 (0.8 Acres)",
                assignedManagerName = "Kato Joseph"
            )
        )
        enterpriseDao.insertEnterprise(
            EnterpriseEntity(
                id = cropsEntId,
                farmId = demoFarmId,
                name = "Maize & Matooke Gardens",
                category = EnterpriseCategory.CROP_PRODUCTION,
                description = "Rain-fed maize grain for poultry feed & East African highland bananas",
                locationOrArea = "Lower Plot (4.5 Acres)",
                assignedManagerName = "Mukasa Daniel"
            )
        )

        livestockDao.insertLivestockGroup(
            LivestockGroupEntity(
                id = "livestock_pigs_1",
                farmId = demoFarmId,
                enterpriseId = piggeryEntId,
                name = "Breeding Sows & Growers",
                species = EnterpriseCategory.PIGS,
                categoryLabel = "Camborough Sows & Fatteners",
                initialCount = 24,
                currentCount = 22,
                breedingCount = 6,
                offspringCount = 14,
                avgWeightKg = 68.5,
                feedConsumedKg = 340.0,
                housingArea = "Concrete Pen 1 & 2",
                healthStatus = "Dewormed & Iron-supplemented",
                notes = "Next farrowing expected in 3 weeks"
            )
        )

        cropDao.insertCropCycle(
            CropCycleEntity(
                id = "crop_maize_1",
                farmId = demoFarmId,
                enterpriseId = cropsEntId,
                cropName = "Longe 10H Maize",
                variety = "Hybrid Yellow Maize",
                fieldLocation = "Lower Plot Block A",
                cultivatedArea = 3.0,
                areaUnit = "Acres",
                plantingDate = System.currentTimeMillis() - 1000L * 60 * 60 * 24 * 62,
                expectedHarvestDate = System.currentTimeMillis() + 1000L * 60 * 60 * 24 * 45,
                fertilizerApplied = "DAP at planting, Urea top-dress (Wk 4)",
                irrigationSchedule = "Rain-fed + supplementary drip",
                pestDiseaseNotes = "Scouted for Fall Armyworm — clean",
                harvestedQuantityKg = 0.0,
                status = CropStatus.GROWING,
                notes = "Grain earmarked for on-farm poultry mash mixing"
            )
        )

        farmMemberDao.insertMember(
            FarmMemberEntity(
                id = "member_kato_wakiso",
                farmId = demoFarmId,
                userId = workerId,
                memberName = "Kato Joseph",
                memberEmail = "kato@shambahub.ug",
                roleLabel = "Poultry Attendant",
                canManagePoultry = true,
                canRecordFeed = true,
                canRecordHealth = true,
                canRecordMortality = true,
                canRecordEggs = true,
                canViewFinance = false,
                canManageSettings = false
            )
        )

        poultryDao.insertBatch(
            PoultryBatchEntity(
                id = "batch_isa_1",
                farmId = demoFarmId,
                enterpriseId = poultryEntId,
                batchName = "ISA Brown Layers - House A",
                breedId = "breed_isa_brown",
                breedName = "ISA Brown",
                birdType = BirdType.LAYERS,
                initialQuantity = 500,
                currentQuantity = 492,
                acquisitionDate = System.currentTimeMillis() - 1000L * 60 * 60 * 24 * 120,
                ageInWeeksAtAcquisition = 1,
                housingLocation = "Layer House A",
                costPerBird = 4200.0,
                totalAcquisitionCost = 2100000.0,
                supplier = "Ugachick Poultry Breeders",
                notes = "Peak laying phase, strong shell quality"
            )
        )
        poultryDao.insertBatch(
            PoultryBatchEntity(
                id = "batch_kuroiler_1",
                farmId = demoFarmId,
                enterpriseId = poultryEntId,
                batchName = "Kuroiler Brood - House B",
                breedId = "breed_kuroiler",
                breedName = "Kuroiler",
                birdType = BirdType.KUROILERS,
                initialQuantity = 250,
                currentQuantity = 246,
                acquisitionDate = System.currentTimeMillis() - 1000L * 60 * 60 * 24 * 45,
                ageInWeeksAtAcquisition = 1,
                housingLocation = "Deep Litter Pen B",
                costPerBird = 3500.0,
                totalAcquisitionCost = 875000.0,
                supplier = "Biyinzika Poultry International",
                notes = "Healthy growth, dual purpose stock"
            )
        )

        opsDao.insertFeedInventories(
            listOf(
                FeedInventoryEntity(
                    id = "feed_layers_mash",
                    farmId = demoFarmId,
                    feedType = "Layers Mash (Kaffi)",
                    openingKg = 500.0,
                    purchasedKg = 1000.0,
                    consumedKg = 420.0,
                    costPerKg = 2200.0
                ),
                FeedInventoryEntity(
                    id = "feed_chick_starter",
                    farmId = demoFarmId,
                    feedType = "Chick & Duck Mash",
                    openingKg = 250.0,
                    purchasedKg = 500.0,
                    consumedKg = 180.0,
                    costPerKg = 2600.0
                ),
                FeedInventoryEntity(
                    id = "feed_growers_mash",
                    farmId = demoFarmId,
                    feedType = "Growers Mash",
                    openingKg = 300.0,
                    purchasedKg = 400.0,
                    consumedKg = 310.0,
                    costPerKg = 2100.0
                )
            )
        )

        opsDao.insertVaccinations(
            listOf(
                VaccinationRecordEntity(
                    id = "vac_day1",
                    farmId = demoFarmId,
                    timingLabel = "Day 1",
                    vaccineName = "Marek's Disease (HVT)",
                    administrationMethod = "Administered at Hatchery (Subcutaneous)",
                    isCompleted = true,
                    completedDate = System.currentTimeMillis() - 1000L * 60 * 60 * 24 * 44
                ),
                VaccinationRecordEntity(
                    id = "vac_day7",
                    farmId = demoFarmId,
                    timingLabel = "Day 7",
                    vaccineName = "Gumboro (IBD - Intermediate)",
                    administrationMethod = "Eye drop or clean unchlorinated drinking water",
                    isCompleted = true,
                    completedDate = System.currentTimeMillis() - 1000L * 60 * 60 * 24 * 38
                ),
                VaccinationRecordEntity(
                    id = "vac_day14",
                    farmId = demoFarmId,
                    timingLabel = "Day 14",
                    vaccineName = "Newcastle (ND Clone 30 / Lasota)",
                    administrationMethod = "Eye drop or drinking water with skimmed milk",
                    isCompleted = true,
                    completedDate = System.currentTimeMillis() - 1000L * 60 * 60 * 24 * 31
                ),
                VaccinationRecordEntity(
                    id = "vac_day21",
                    farmId = demoFarmId,
                    timingLabel = "Day 21",
                    vaccineName = "Gumboro 2nd Dose",
                    administrationMethod = "Drinking water booster",
                    isCompleted = false
                ),
                VaccinationRecordEntity(
                    id = "vac_day28",
                    farmId = demoFarmId,
                    timingLabel = "Day 28",
                    vaccineName = "Newcastle 2nd Booster",
                    administrationMethod = "Drinking water / Spray",
                    isCompleted = false
                ),
                VaccinationRecordEntity(
                    id = "vac_week6",
                    farmId = demoFarmId,
                    timingLabel = "Week 6",
                    vaccineName = "Fowl Pox Vaccine",
                    administrationMethod = "Wing web stab",
                    isCompleted = false
                ),
                VaccinationRecordEntity(
                    id = "vac_week8",
                    farmId = demoFarmId,
                    timingLabel = "Week 8",
                    vaccineName = "Deworming (Piperazine/Levamisole)",
                    administrationMethod = "Oral in drinking water",
                    isCompleted = false
                )
            )
        )

        financeDao.insertEggCollection(
            EggCollectionEntity(
                id = "egg_sample_1",
                farmId = demoFarmId,
                batchId = "batch_isa_1",
                batchName = "ISA Brown Layers - House A",
                goodEggs = 415,
                brokenEggs = 6,
                spoiledEggs = 2,
                notes = "Morning & afternoon collection",
                date = System.currentTimeMillis() - 1000L * 60 * 60 * 12
            )
        )

        financeDao.insertTransactions(
            listOf(
                FinancialTransactionEntity(
                    id = "tx_1",
                    farmId = demoFarmId,
                    enterpriseId = poultryEntId,
                    type = TransactionType.INCOME,
                    category = "Egg Sales",
                    description = "Sold 14 trays of eggs (Matugga market)",
                    amount = 182000.0,
                    date = System.currentTimeMillis() - 1000L * 60 * 60 * 24 * 2
                ),
                FinancialTransactionEntity(
                    id = "tx_2",
                    farmId = demoFarmId,
                    enterpriseId = poultryEntId,
                    type = TransactionType.INCOME,
                    category = "Egg Sales",
                    description = "Wholesale 20 trays to Kampala bakery",
                    amount = 260000.0,
                    date = System.currentTimeMillis() - 1000L * 60 * 60 * 24
                ),
                FinancialTransactionEntity(
                    id = "tx_3",
                    farmId = demoFarmId,
                    enterpriseId = poultryEntId,
                    type = TransactionType.EXPENSE,
                    category = "Poultry Feed",
                    description = "4 bags Layers Mash (200kg)",
                    amount = 220000.0,
                    date = System.currentTimeMillis() - 1000L * 60 * 60 * 24 * 3
                ),
                FinancialTransactionEntity(
                    id = "tx_4",
                    farmId = demoFarmId,
                    enterpriseId = poultryEntId,
                    type = TransactionType.EXPENSE,
                    category = "Veterinary & Vaccines",
                    description = "Multivitamins & Gumboro booster",
                    amount = 55000.0,
                    date = System.currentTimeMillis() - 1000L * 60 * 60 * 24 * 4
                ),
                FinancialTransactionEntity(
                    id = "tx_5",
                    farmId = demoFarmId,
                    enterpriseId = piggeryEntId,
                    type = TransactionType.EXPENSE,
                    category = "Pig Feed & Supplements",
                    description = "Sow & Weaner meal + mineral premix",
                    amount = 145000.0,
                    date = System.currentTimeMillis() - 1000L * 60 * 60 * 24 * 2
                ),
                FinancialTransactionEntity(
                    id = "tx_6",
                    farmId = demoFarmId,
                    enterpriseId = cropsEntId,
                    type = TransactionType.EXPENSE,
                    category = "Seeds & Fertilizer",
                    description = "Urea top-dressing for 3-acre Maize plot",
                    amount = 110000.0,
                    amountMinor = 11000000L,
                    paymentMethod = "Cash",
                    counterpartyName = "Matugga Agro-Input Store",
                    date = System.currentTimeMillis() - 1000L * 60 * 60 * 24 * 5
                )
            )
        )

        financeAdvancedDao.insertBudgets(
            listOf(
                FinancialBudgetEntity(
                    id = "bud_poultry_feed",
                    farmId = demoFarmId,
                    enterpriseId = poultryEntId,
                    category = "Poultry Feed",
                    periodLabel = "December 2026",
                    allocatedMinor = 35000000L,
                    alertThresholdPct = 80,
                    notes = "Layers mash + Chick starter allocation"
                ),
                FinancialBudgetEntity(
                    id = "bud_piggery_feed",
                    farmId = demoFarmId,
                    enterpriseId = piggeryEntId,
                    category = "Pig Feed & Supplements",
                    periodLabel = "December 2026",
                    allocatedMinor = 18000000L,
                    alertThresholdPct = 85,
                    notes = "Sow & Weaner concentrate monthly budget"
                ),
                FinancialBudgetEntity(
                    id = "bud_crop_inputs",
                    farmId = demoFarmId,
                    enterpriseId = cropsEntId,
                    category = "Seeds & Fertilizer",
                    periodLabel = "Season B 2026",
                    allocatedMinor = 15000000L,
                    alertThresholdPct = 80,
                    notes = "Maize & Matooke fertilizer inputs"
                )
            )
        )

        financeAdvancedDao.insertInvoices(
            listOf(
                FinancialInvoiceEntity(
                    id = "inv_rec_1",
                    farmId = demoFarmId,
                    enterpriseId = poultryEntId,
                    invoiceType = InvoiceType.RECEIVABLE,
                    invoiceNumber = "INV-2026-041",
                    counterpartyName = "Kampala Fresh Bakery Ltd",
                    counterpartyPhone = "+256 772 884 120",
                    description = "25 trays Grade-A brown eggs (credit terms 7 days)",
                    totalMinor = 32500000L,
                    paidMinor = 12500000L,
                    dueDate = System.currentTimeMillis() + 1000L * 60 * 60 * 24 * 4,
                    status = InvoiceStatus.PARTIAL
                ),
                FinancialInvoiceEntity(
                    id = "inv_pay_1",
                    farmId = demoFarmId,
                    enterpriseId = piggeryEntId,
                    invoiceType = InvoiceType.PAYABLE,
                    invoiceNumber = "SUP-2026-019",
                    counterpartyName = "Kaffi Agro-Feeds Uganda",
                    counterpartyPhone = "+256 704 210 905",
                    description = "10 bags Sow & Weaner + Vitamin premix",
                    totalMinor = 28000000L,
                    paidMinor = 0L,
                    dueDate = System.currentTimeMillis() + 1000L * 60 * 60 * 24 * 6,
                    status = InvoiceStatus.UNPAID
                )
            )
        )

        financeAdvancedDao.insertAccounts(
            listOf(
                CustomerAccountEntity(
                    id = "acc_kampala_bakery",
                    farmId = demoFarmId,
                    name = "Kampala Fresh Bakery Ltd",
                    phone = "+256 772 884 120",
                    accountType = AccountType.CUSTOMER,
                    location = "Ntinda, Kampala",
                    notes = "Weekly standing order of 20-30 trays"
                ),
                CustomerAccountEntity(
                    id = "acc_kaffi_feeds",
                    farmId = demoFarmId,
                    name = "Kaffi Agro-Feeds Uganda",
                    phone = "+256 704 210 905",
                    accountType = AccountType.SUPPLIER,
                    location = "Kawempe, Kampala",
                    notes = "Primary bulk feed & premix supplier"
                )
            )
        )

        val opsModuleDao = db.operationsModuleDao()
        val now = System.currentTimeMillis()
        opsModuleDao.insertHealthRecords(
            listOf(
                HealthRecordEntity(
                    id = "health_1",
                    farmId = demoFarmId,
                    enterpriseId = poultryEntId,
                    subjectLabel = "ISA Brown Layers - House A",
                    recordType = HealthRecordType.MEDICATION,
                    conditionOrTreatment = "Post-vaccine vitamin & electrolyte boost",
                    symptoms = "Mild heat stress during afternoon hours",
                    medicationName = "Aliseryl WS + Multivitamin",
                    dosage = "1 g per 2 L drinking water for 3 days",
                    vetName = "Dr. Ssemogerere (Wakiso Vet)",
                    withdrawalDays = 0,
                    costMinor = 3500000L,
                    status = HealthRecordStatus.MONITORING,
                    notes = "Monitor water intake and afternoon ventilation",
                    recordedBy = "Kato Joseph",
                    recordedAt = now - 1000L * 60 * 60 * 18,
                    updatedAt = now - 1000L * 60 * 60 * 18
                ),
                HealthRecordEntity(
                    id = "health_2",
                    farmId = demoFarmId,
                    enterpriseId = piggeryEntId,
                    subjectLabel = "Breeding Sows & Growers",
                    recordType = HealthRecordType.DEWORMING,
                    conditionOrTreatment = "Routine quarterly deworming & iron check",
                    symptoms = "Preventive routine check",
                    medicationName = "Ivermectin 1% Injectable",
                    dosage = "1 ml per 33 kg body weight",
                    vetName = "Dr. Ssemogerere (Wakiso Vet)",
                    withdrawalDays = 14,
                    costMinor = 4500000L,
                    status = HealthRecordStatus.RESOLVED,
                    notes = "Next booster due in 90 days",
                    recordedBy = "Mukasa Daniel",
                    recordedAt = now - 1000L * 60 * 60 * 24 * 6,
                    updatedAt = now - 1000L * 60 * 60 * 24 * 6
                )
            )
        )

        opsModuleDao.insertTasks(
            listOf(
                FarmTaskEntity(
                    id = "task_1",
                    farmId = demoFarmId,
                    enterpriseId = poultryEntId,
                    title = "Deliver 25 egg trays to Kampala Fresh Bakery",
                    description = "Confirm payment receipt for INV-2026-041 upon delivery",
                    category = TaskCategory.SALES_DELIVERY,
                    priority = TaskPriority.HIGH,
                    assigneeName = "Mukasa Daniel",
                    dueAtMillis = now + 1000L * 60 * 60 * 6,
                    isRecurringDaily = false,
                    isCompleted = false
                ),
                FarmTaskEntity(
                    id = "task_2",
                    farmId = demoFarmId,
                    enterpriseId = poultryEntId,
                    title = "Sanitize footbath & turn deep litter (House B)",
                    description = "Refresh Virukill disinfectant at House A & B entrances",
                    category = TaskCategory.CLEANING_BIOSECURITY,
                    priority = TaskPriority.URGENT,
                    assigneeName = "Kato Joseph",
                    dueAtMillis = now + 1000L * 60 * 60 * 3,
                    isRecurringDaily = true,
                    isCompleted = false
                ),
                FarmTaskEntity(
                    id = "task_3",
                    farmId = demoFarmId,
                    enterpriseId = cropsEntId,
                    title = "Scout Maize Block A for Fall Armyworm",
                    description = "Inspect leaf whorls across lower plot rows",
                    category = TaskCategory.CROP_FIELD,
                    priority = TaskPriority.MEDIUM,
                    assigneeName = "Kato Joseph",
                    dueAtMillis = now + 1000L * 60 * 60 * 24,
                    isRecurringDaily = false,
                    isCompleted = false
                )
            )
        )

        opsModuleDao.insertSupplyItems(
            listOf(
                SupplyItemEntity(
                    id = "sup_trays",
                    farmId = demoFarmId,
                    enterpriseId = poultryEntId,
                    name = "30-Egg Paper Packaging Trays",
                    category = SupplyCategory.PACKAGING_TRAYS,
                    quantity = 65.0,
                    unit = "bundles",
                    reorderLevel = 20.0,
                    unitCostMinor = 150000L,
                    supplierName = "Matugga Agro-Input Store",
                    notes = "Standard Kampala wholesale trays"
                ),
                SupplyItemEntity(
                    id = "sup_disinfectant",
                    farmId = demoFarmId,
                    enterpriseId = poultryEntId,
                    name = "Virukill Poultry Disinfectant",
                    category = SupplyCategory.DISINFECTANT,
                    quantity = 3.0,
                    unit = "liters",
                    reorderLevel = 5.0,
                    unitCostMinor = 4200000L,
                    supplierName = "Kaffi Agro-Feeds Uganda",
                    notes = "Low stock alert — restock before next cleanout"
                ),
                SupplyItemEntity(
                    id = "sup_vaccine_vials",
                    farmId = demoFarmId,
                    enterpriseId = poultryEntId,
                    name = "Newcastle Lasota 1000-Dose Vials",
                    category = SupplyCategory.MEDICATION_VACCINE,
                    quantity = 4.0,
                    unit = "vials",
                    reorderLevel = 2.0,
                    unitCostMinor = 1800000L,
                    supplierName = "Kampala Vet Depot",
                    notes = "Keep refrigerated 2-8°C"
                )
            )
        )

        auditLogDao.insertLog(
            AuditLogEntity(
                farmId = demoFarmId,
                userId = farmerId,
                actorName = "Mukasa Daniel",
                action = "FARM_INITIALIZED",
                details = "Wakiso Sunrise Poultry workspace initialized with 738 active birds"
            )
        )
    }
}

/** Hashes a password for storage. See [com.example.security.PasswordHasher] for the scheme. */
fun hashPassword(password: String): String = com.example.security.PasswordHasher.hash(password)
