package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.cloud.FirestoreSyncRepository
import com.example.data.database.ShambaHubDatabase
import com.example.data.model.*
import com.example.data.repository.AdvancedFinanceRepository
import com.example.data.repository.EnterpriseRepository
import com.example.data.repository.FarmRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp")
class Module3SyncTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun `outbox queue automatically tracks and coalesces offline mutations`() = runBlocking {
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
            val entRepo = EnterpriseRepository(
                enterpriseDao = db.enterpriseDao(),
                livestockDao = db.livestockDao(),
                cropDao = db.cropDao(),
                auditLogDao = db.auditLogDao(),
                syncDao = syncDao
            )
            val advRepo = AdvancedFinanceRepository(
                financeDao = db.financeDao(),
                advancedDao = db.financeAdvancedDao(),
                auditLogDao = db.auditLogDao(),
                syncDao = syncDao
            )

            val farm = farmRepo.createFarm(
                ownerUserId = "owner_sync_1",
                name = "Masaka Highlands",
                location = "Nyendo",
                district = "Masaka",
                farmType = FarmType.MIXED,
                primaryPoultryType = BirdType.LAYERS,
                approximateBirds = 350,
                productionGoal = "Meat & Eggs",
                currency = "UGX"
            )
            // Update farm again to verify coalescing (still 1 FARM row in outbox)
            farmRepo.updateFarm(farm.copy(name = "Masaka Highlands v2", updatedAt = System.currentTimeMillis() + 100L))

            val ent = entRepo.createEnterprise(
                farmId = farm.id,
                name = "Kuroiler Shed B",
                category = EnterpriseCategory.POULTRY,
                description = "Free-range dual purpose",
                locationOrArea = "Block B",
                assignedManagerName = "Owner",
                actorName = "Owner"
            )
            advRepo.createBudget(
                farmId = farm.id,
                enterpriseId = ent.id,
                category = "Feed",
                periodLabel = "Q3",
                allocatedMinor = 45000000L,
                alertThresholdPct = 80,
                notes = "Starter ration",
                actorName = "Owner"
            )

            val queued = syncDao.observeAllQueueItems().first()
            val farmQueueEntries = queued.filter { it.entityType == SyncEntityType.FARM && it.entityId == farm.id }
            assertEquals(1, farmQueueEntries.size)
            assertEquals("Masaka Highlands v2", farmQueueEntries.first().title)
            assertTrue(queued.any { it.entityType == SyncEntityType.ENTERPRISE && it.entityId == ent.id })
            assertTrue(queued.any { it.entityType == SyncEntityType.BUDGET })
            assertTrue(queued.all { it.status == SyncQueueStatus.PENDING })
        } finally {
            db.close()
        }
    }

    @Test
    fun `cloud conflict resolution applies remote farm snapshot into Room and clears conflict`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<android.app.Application>()
        val db = Room.inMemoryDatabaseBuilder(
            context,
            ShambaHubDatabase::class.java
        ).allowMainThreadQueries().build()

        try {
            val syncDao = db.syncDao()
            val syncRepo = FirestoreSyncRepository(context, syncDao)

            val localFarm = FarmEntity(
                id = "farm_conflict_1",
                ownerUserId = "owner_1",
                name = "Local Name",
                location = "Wakiso",
                district = "Wakiso",
                currency = "UGX",
                updatedAt = 1000L
            )
            db.farmDao().insertFarm(localFarm)

            val cloudJson = """
                {
                  "name": "Cloud Verified Farm",
                  "location": "Entebbe Road",
                  "district": "Wakiso",
                  "farmType": "LAYER",
                  "primaryPoultryType": "LAYERS",
                  "approximateBirds": 600,
                  "productionGoal": "Eggs",
                  "currency": "KES",
                  "farmSize": 4.5,
                  "sizeUnit": "Acres",
                  "ownershipType": "Owner-Operated",
                  "managerName": "Grace",
                  "archived": false,
                  "clientUpdatedAt": 5000
                }
            """.trimIndent()

            val conflict = SyncConflictEntity(
                entityType = SyncEntityType.FARM,
                entityId = localFarm.id,
                farmId = localFarm.id,
                title = localFarm.name,
                localSummary = "Local 1000",
                cloudSummary = "Cloud 5000",
                cloudPayloadJson = cloudJson,
                localUpdatedAt = 1000L,
                cloudUpdatedAt = 5000L
            )
            syncDao.insertConflict(conflict)

            val result = syncRepo.resolveConflictUseCloud(syncDao.observeConflicts().first().first())
            assertTrue(result.isSuccess)

            val updatedFarm = syncDao.getFarmById(localFarm.id)!!
            assertEquals("Cloud Verified Farm", updatedFarm.name)
            assertEquals("KES", updatedFarm.currency)
            assertEquals(600, updatedFarm.approximateBirds)
            assertTrue(syncDao.observeConflicts().first().isEmpty())
        } finally {
            db.close()
        }
    }

    @Test
    fun `user can open sync queue modal from top bar, queue local snapshot, and view cloud settings`() {
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("public_sign_in").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("demo_farmer_button").performScrollTo().performClick()
        composeTestRule.waitUntil(timeoutMillis = 8000) {
            runCatching {
                composeTestRule.onNodeWithTag("sync_status_badge").assertIsDisplayed()
                true
            }.getOrDefault(false)
        }

        // Open Sync Queue Modal from TopAppBar badge
        composeTestRule.onNodeWithTag("sync_status_badge").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("sync_queue_modal").assertIsDisplayed()
        composeTestRule.onNodeWithTag("sync_now_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("queue_all_local_button").performClick()

        composeTestRule.waitUntil(timeoutMillis = 5000) {
            runCatching {
                composeTestRule.onAllNodesWithText("PENDING").onFirst().assertIsDisplayed()
                true
            }.getOrDefault(false)
        }

        // Close modal and navigate to Settings to check Cloud Sync card
        composeTestRule.onNodeWithContentDescription("Close Sync Modal").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("nav_settings_button").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("open_sync_queue_button").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("google_sign_in_button").performScrollTo().assertIsDisplayed()
    }
}
