package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.database.ShambaHubDatabase
import com.example.data.model.*
import com.example.data.repository.FarmRepository
import com.example.data.repository.OperationsModuleRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp")
class Module4OperationsTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun `operations repository manages health, tasks, supplies low-stock, CRM accounts, and sync outbox`() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            ShambaHubDatabase::class.java
        ).allowMainThreadQueries().build()

        try {
            val syncDao = db.syncDao()
            val farmRepo = FarmRepository(
                farmDao = db.farmDao(),
                notificationDao = db.notificationDao(),
                operationsDao = db.operationsDao(),
                farmMemberDao = db.farmMemberDao(),
                userDao = db.userDao(),
                auditLogDao = db.auditLogDao(),
                enterpriseDao = db.enterpriseDao(),
                syncDao = syncDao
            )
            val farm = farmRepo.createFarm(
                ownerUserId = "owner_ops_1",
                name = "Mukono Integrated Farm",
                location = "Seeta",
                district = "Mukono",
                farmType = FarmType.MIXED,
                primaryPoultryType = BirdType.LAYERS,
                approximateBirds = 500,
                productionGoal = "Eggs & Dairy",
                currency = "UGX"
            )

            val opsRepo = OperationsModuleRepository(
                opsModuleDao = db.operationsModuleDao(),
                financeAdvancedDao = db.financeAdvancedDao(),
                auditLogDao = db.auditLogDao(),
                syncDao = syncDao
            )

            // 1. Health Surveillance + lifecycle status cycling
            val health = opsRepo.recordHealthEvent(
                farmId = farm.id,
                enterpriseId = null,
                subjectLabel = "Layers House B",
                recordType = HealthRecordType.DISEASE_INCIDENT,
                conditionOrTreatment = "Mild Respiratory Check",
                symptoms = "Sneezing in 4 birds",
                medicationName = "Tylosin",
                dosage = "1g per 2L water",
                vetName = "Dr. Kato",
                withdrawalDays = 5,
                costMinor = 4500000L,
                notes = "Isolated pen 2",
                actorName = "Owner"
            )
            assertEquals(HealthRecordStatus.ACTIVE_TREATMENT, health.status)
            val monitoring = opsRepo.cycleHealthStatus(health, "Owner")
            assertEquals(HealthRecordStatus.MONITORING, monitoring.status)
            val resolved = opsRepo.cycleHealthStatus(monitoring, "Owner")
            assertEquals(HealthRecordStatus.RESOLVED, resolved.status)

            // 2. Tasks & completion toggling + deletion
            val task = opsRepo.createTask(
                farmId = farm.id,
                enterpriseId = null,
                title = "Sanitize egg grading room",
                description = "Use Virkon 1:100",
                category = TaskCategory.CLEANING_BIOSECURITY,
                priority = TaskPriority.HIGH,
                assigneeName = "Grace",
                dueInHours = 6,
                isRecurringDaily = true,
                actorName = "Owner"
            )
            assertFalse(task.isCompleted)
            val doneTask = opsRepo.toggleTaskCompleted(task, "Grace")
            assertTrue(doneTask.isCompleted)
            opsRepo.deleteTask(doneTask, "Owner")
            assertTrue(opsRepo.getTasksForFarm(farm.id).first().isEmpty())

            // 3. General Supplies & low-stock transition
            val supply = opsRepo.addOrRestockSupply(
                farmId = farm.id,
                enterpriseId = null,
                name = "Egg Packing Trays",
                category = SupplyCategory.PACKAGING_TRAYS,
                addedQty = 20.0,
                unit = "bundles",
                reorderLevel = 8.0,
                unitCostMinor = 1200000L,
                supplierName = "Kampala Packaging",
                notes = "30-cell moulded pulp",
                existingItem = null,
                actorName = "Owner"
            )
            assertFalse(supply.isLowStock)
            val afterUse = opsRepo.logSupplyUsage(supply, 15.0, "Grace")
            assertEquals(5.0, afterUse.quantity, 0.01)
            assertTrue(afterUse.isLowStock)

            // 4. Customer/Supplier CRM create -> edit -> delete
            val contact = opsRepo.saveCustomerAccount(
                farmId = farm.id,
                existing = null,
                name = "Busega Agro Vet",
                phone = "+256772112233",
                accountType = AccountType.SUPPLIER,
                location = "Kampala",
                notes = "Vaccines and disinfectants",
                actorName = "Owner"
            )
            val updatedContact = opsRepo.saveCustomerAccount(
                farmId = farm.id,
                existing = contact,
                name = "Busega Agro Vet Ltd",
                phone = "+256772112233",
                accountType = AccountType.SUPPLIER,
                location = "Wakiso",
                notes = "Net 14 days",
                actorName = "Owner"
            )
            assertEquals("Busega Agro Vet Ltd", updatedContact.name)
            assertEquals(1, opsRepo.getAccountsForFarm(farm.id).first().size)

            // Verify all 4 Module 4 entity types entered Sync Outbox cleanly
            val outbox = syncDao.observeAllQueueItems().first()
            assertTrue(outbox.any { it.entityType == SyncEntityType.HEALTH_RECORD && it.entityId == health.id })
            assertTrue(outbox.any { it.entityType == SyncEntityType.FARM_TASK && it.entityId == task.id && it.operation == SyncOperation.DELETE })
            assertTrue(outbox.any { it.entityType == SyncEntityType.SUPPLY_ITEM && it.entityId == supply.id })
            assertTrue(outbox.any { it.entityType == SyncEntityType.CUSTOMER_ACCOUNT && it.entityId == contact.id })
        } finally {
            db.close()
        }
    }

    @Test
    fun `farmer can manage feed supplies, log health event, toggle task, and add CRM contact in Operations Hub`() {
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("public_sign_in").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("demo_farmer_button").performScrollTo().performClick()
        composeTestRule.waitUntil(timeoutMillis = 8000) {
            runCatching {
                composeTestRule.onNodeWithTag("nav_tab_operations").assertIsDisplayed()
                true
            }.getOrDefault(false)
        }

        composeTestRule.onNodeWithTag("nav_tab_operations").performClick()
        composeTestRule.waitForIdle()

        // Tab 0: Feed & Supplies
        composeTestRule.onNodeWithTag("add_feed_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("add_supply_button").performScrollTo().assertIsDisplayed()

        // Tab 1: Health & Vet -> add a health record
        composeTestRule.onNodeWithTag("ops_tab_health").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("add_health_record_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("health_condition_input").performScrollTo().performTextInput("Fowl Coryza Check")
        composeTestRule.onNodeWithTag("confirm_health_record_button").performClick()
        composeTestRule.waitUntil(timeoutMillis = 5000) {
            runCatching {
                composeTestRule.onNodeWithText("Fowl Coryza Check").assertIsDisplayed()
                true
            }.getOrDefault(false)
        }

        // Tab 2: Tasks & Schedule -> create a task & toggle seeded task
        composeTestRule.onNodeWithTag("ops_tab_tasks").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("task_checkbox_task_1").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("add_farm_task_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("task_title_input").performScrollTo().performTextInput("Flush Layer Drinkers")
        composeTestRule.onNodeWithTag("confirm_farm_task_button").performClick()
        composeTestRule.waitUntil(timeoutMillis = 5000) {
            runCatching {
                composeTestRule.onNodeWithText("Flush Layer Drinkers").assertIsDisplayed()
                true
            }.getOrDefault(false)
        }

        // Tab 3: Directory (Customers & Suppliers CRM) -> add a new buyer
        composeTestRule.onNodeWithTag("ops_tab_contacts").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("add_customer_account_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("account_name_input").performScrollTo().performTextInput("Entebbe Fresh Mart")
        composeTestRule.onNodeWithTag("account_phone_input").performScrollTo().performTextInput("+256700889900")
        composeTestRule.onNodeWithTag("confirm_account_button").performClick()
        composeTestRule.waitUntil(timeoutMillis = 5000) {
            runCatching {
                composeTestRule.onNodeWithText("Entebbe Fresh Mart").assertIsDisplayed()
                true
            }.getOrDefault(false)
        }
    }
}
