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
import com.example.data.model.EnterpriseCategory
import com.example.data.model.FarmEntity
import com.example.data.model.UserRole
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
class Module1EnterpriseTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun `enterprise repository isolates enterprises and records per farm`() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            ShambaHubDatabase::class.java
        ).allowMainThreadQueries().build()

        try {
            val farmRepo = FarmRepository(
                farmDao = db.farmDao(),
                notificationDao = db.notificationDao(),
                operationsDao = db.operationsDao(),
                auditLogDao = db.auditLogDao(),
                enterpriseDao = db.enterpriseDao()
            )
            val entRepo = EnterpriseRepository(
                enterpriseDao = db.enterpriseDao(),
                livestockDao = db.livestockDao(),
                cropDao = db.cropDao(),
                auditLogDao = db.auditLogDao()
            )

            val farmA = farmRepo.createFarm(
                ownerUserId = "owner_1",
                name = "Mukono Valley Farm",
                location = "Seeta",
                district = "Mukono",
                farmType = com.example.data.model.FarmType.MIXED,
                primaryPoultryType = com.example.data.model.BirdType.LAYERS,
                approximateBirds = 300,
                productionGoal = "Eggs and Maize",
                currency = "UGX"
            )
            val farmB = farmRepo.createFarm(
                ownerUserId = "owner_2",
                name = "Jinja River Farm",
                location = "Bugembe",
                district = "Jinja",
                farmType = com.example.data.model.FarmType.LAYER,
                primaryPoultryType = com.example.data.model.BirdType.LAYERS,
                approximateBirds = 150,
                productionGoal = "Table eggs",
                currency = "UGX"
            )

            val cropEnt = entRepo.createEnterprise(
                farmId = farmA.id,
                name = "Mukono Beans Block",
                category = EnterpriseCategory.CROP_PRODUCTION,
                description = "NABE 15 Beans",
                locationOrArea = "4 Acres",
                assignedManagerName = "Owner",
                actorName = "Owner"
            )
            entRepo.createCropCycle(
                farmId = farmA.id,
                enterpriseId = cropEnt.id,
                cropName = "NABE 15 Beans",
                variety = "Climbing",
                fieldLocation = "East Field",
                cultivatedArea = 4.0,
                areaUnit = "Acres",
                fertilizerApplied = "DAP",
                irrigationSchedule = "Rain-fed",
                notes = "",
                actorName = "Owner"
            )

            val farmAEnterprises = entRepo.getEnterprisesForFarm(farmA.id).first()
            val farmBEnterprises = entRepo.getEnterprisesForFarm(farmB.id).first()
            val owner1Farms = farmRepo.getFarmsForUser("owner_1", UserRole.FARMER).first()

            assertEquals(2, farmAEnterprises.size)
            assertEquals(1, farmBEnterprises.size)
            assertEquals(1, owner1Farms.size)
            assertTrue(entRepo.getCropsForFarm(farmB.id).first().isEmpty())

            farmRepo.archiveFarm(farmA.id, "Owner")
            assertTrue(farmRepo.getFarmsForUser("owner_1", UserRole.FARMER).first().isEmpty())
            farmRepo.restoreFarm(farmA.id, "Owner")
            assertEquals(1, farmRepo.getFarmsForUser("owner_1", UserRole.FARMER).first().size)
        } finally {
            db.close()
        }
    }

    @Test
    fun `farmer can switch enterprises on dashboard and create enterprise`() {
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("public_sign_in").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("demo_farmer_button").performScrollTo().performClick()
        composeTestRule.waitUntil(timeoutMillis = 8000) {
            runCatching {
                composeTestRule.onNodeWithTag("enterprise_chip_all").assertIsDisplayed()
                true
            }.getOrDefault(false)
        }

        // Consolidated view
        composeTestRule.onNodeWithText("Consolidated Farm Overview").assertIsDisplayed()

        // Switch to Piggery enterprise
        composeTestRule.onNodeWithTag("enterprise_chip_ent_wakiso_piggery").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Matugga Piggery Block Overview").assertIsDisplayed()
        composeTestRule.onNodeWithText("Breeding Sows & Growers").assertIsDisplayed()

        // Switch to Crop enterprise
        composeTestRule.onNodeWithTag("enterprise_chip_ent_wakiso_crops").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Maize & Matooke Gardens Overview").assertIsDisplayed()
        composeTestRule.onNodeWithText("Longe 10H Maize (Hybrid Yellow Maize)").assertIsDisplayed()

        // Navigate to Farms & Enterprises management screen
        composeTestRule.onNodeWithTag("manage_enterprises_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Farms & Enterprises").assertIsDisplayed()

        // Add a new Dairy Cattle enterprise
        composeTestRule.onNodeWithTag("add_enterprise_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("enterprise_category_chip_CATTLE").performClick()
        composeTestRule.onNodeWithTag("enterprise_name_input").performScrollTo().performTextInput("Highland Dairy Shed")
        composeTestRule.onNodeWithTag("confirm_add_enterprise_button").performClick()
        composeTestRule.waitUntil(timeoutMillis = 5000) {
            runCatching {
                composeTestRule.onNodeWithText("Highland Dairy Shed").performScrollTo().assertIsDisplayed()
                true
            }.getOrDefault(false)
        }

        // Open Multi-Farm Portfolio tab
        composeTestRule.onNodeWithTag("tab_farms_portfolio").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Consolidated Multi-Farm Overview").assertIsDisplayed()
        composeTestRule.onNodeWithTag("edit_farm_button").assertIsDisplayed()
    }
}
