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
import com.example.data.repository.AdvancedFinanceRepository
import com.example.data.repository.EnterpriseRepository
import com.example.data.repository.FarmRepository
import com.example.ui.finance.EnterpriseProfitabilityCalculator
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
class Module2FinanceTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun `money math avoids floating point drift`() {
        val tenCents = MoneyMath.parseToMinorUnits("0.10")!!
        val twentyCents = MoneyMath.parseToMinorUnits("0.20")!!
        val sum = tenCents + twentyCents
        assertEquals(30L, sum)
        assertEquals("0.30", MoneyMath.toMajorString(sum, 2))
        assertEquals(18000L, MoneyMath.computeTaxMinor(100000L, 18))
    }

    @Test
    fun `budgets, invoice settlements, enterprise profitability, and worker farm isolation work`() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            ShambaHubDatabase::class.java
        ).allowMainThreadQueries().build()

        try {
            val farmRepo = FarmRepository(
                farmDao = db.farmDao(),
                notificationDao = db.notificationDao(),
                operationsDao = db.operationsDao(),
                farmMemberDao = db.farmMemberDao(),
                userDao = db.userDao(),
                auditLogDao = db.auditLogDao(),
                enterpriseDao = db.enterpriseDao()
            )
            val entRepo = EnterpriseRepository(
                enterpriseDao = db.enterpriseDao(),
                livestockDao = db.livestockDao(),
                cropDao = db.cropDao(),
                auditLogDao = db.auditLogDao()
            )
            val advRepo = AdvancedFinanceRepository(
                financeDao = db.financeDao(),
                advancedDao = db.financeAdvancedDao(),
                auditLogDao = db.auditLogDao()
            )

            // Worker isolation check: worker with no membership sees 0 farms; after invite sees 1
            val farm1 = farmRepo.createFarm(
                ownerUserId = "owner_1",
                name = "Entebbe Farm",
                location = "Kiwafu",
                district = "Wakiso",
                farmType = FarmType.MIXED,
                primaryPoultryType = BirdType.LAYERS,
                approximateBirds = 200,
                productionGoal = "Eggs",
                currency = "UGX"
            )
            farmRepo.createFarm(
                ownerUserId = "owner_2",
                name = "Mbale Farm",
                location = "Wanale",
                district = "Mbale",
                farmType = FarmType.LAYER,
                primaryPoultryType = BirdType.LAYERS,
                approximateBirds = 100,
                productionGoal = "Eggs",
                currency = "UGX"
            )
            val worker = UserEntity(
                id = "worker_99",
                fullName = "Test Worker",
                email = "worker99@shambahub.ug",
                passwordHash = "hash",
                phoneNumber = "+256700000000",
                role = UserRole.FARM_WORKER
            )
            db.userDao().insertUser(worker)
            assertTrue(farmRepo.getFarmsForUser(worker.id, UserRole.FARM_WORKER).first().isEmpty())
            farmRepo.inviteWorkerByEmail(farm1.id, worker.email, "Owner")
            val workerFarms = farmRepo.getFarmsForUser(worker.id, UserRole.FARM_WORKER).first()
            assertEquals(1, workerFarms.size)
            assertEquals(farm1.id, workerFarms.first().id)

            // Enterprise P&L, Budget Alert, and Receivable Settlement
            val cropEnt = entRepo.createEnterprise(
                farmId = farm1.id,
                name = "Coffee & Banana Block",
                category = EnterpriseCategory.CROP_PRODUCTION,
                description = "Robusta coffee",
                locationOrArea = "2 Acres",
                assignedManagerName = "Owner",
                actorName = "Owner"
            )
            val budget = advRepo.createBudget(
                farmId = farm1.id,
                enterpriseId = cropEnt.id,
                category = "Fertilizer",
                periodLabel = "Season B",
                allocatedMinor = 10000000L, // 100,000 UGX
                alertThresholdPct = 80,
                notes = "",
                actorName = "Owner"
            )
            db.financeDao().insertTransaction(
                FinancialTransactionEntity(
                    farmId = farm1.id,
                    enterpriseId = cropEnt.id,
                    type = TransactionType.EXPENSE,
                    category = "Fertilizer",
                    description = "NPK bags",
                    amount = 85000.0,
                    amountMinor = 8500000L
                )
            )
            val inv = advRepo.createInvoice(
                farmId = farm1.id,
                enterpriseId = cropEnt.id,
                invoiceType = InvoiceType.RECEIVABLE,
                counterpartyName = "Kampala Roasters",
                counterpartyPhone = "+256777000111",
                description = "Dry coffee parchment",
                totalMinor = 25000000L,
                dueInDays = 7,
                notes = "",
                actorName = "Owner"
            )
            advRepo.recordInvoicePayment(inv, 25000000L, "Mobile Money", "Owner")

            val txs = db.financeDao().getTransactionsForFarm(farm1.id).first()
            val invoices = advRepo.getInvoicesForFarm(farm1.id).first()
            val enterprises = entRepo.getEnterprisesForFarm(farm1.id).first()
            val summary = EnterpriseProfitabilityCalculator.compute(
                enterprises = enterprises,
                transactions = txs,
                budgets = listOf(budget),
                invoices = invoices
            )

            assertEquals(InvoiceStatus.PAID, invoices.first().effectiveStatus())
            assertEquals(0L, summary.totalReceivableOutstandingMinor)
            assertEquals(16500000L, summary.netProfitMinor) // 250,000 - 85,000 UGX
            assertTrue(summary.budgetItems.first().isAlertTriggered) // 85% >= 80%
            val csv = EnterpriseProfitabilityCalculator.buildFinancialCsvReport(
                farmName = farm1.name,
                currency = "UGX",
                summary = summary,
                transactions = txs,
                invoices = invoices,
                enterpriseNames = enterprises.associate { it.id to it.name }
            )
            assertTrue(csv.contains("Coffee & Banana Block"))
            assertTrue(csv.contains("Kampala Roasters"))
        } finally {
            db.close()
        }
    }

    @Test
    fun `farmer can view enterprise P&L, export CSV, create budget, and settle receivable invoice`() {
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("public_sign_in").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("demo_farmer_button").performScrollTo().performClick()
        composeTestRule.waitUntil(timeoutMillis = 8000) {
            runCatching {
                composeTestRule.onNodeWithTag("nav_tab_finance").assertIsDisplayed()
                true
            }.getOrDefault(false)
        }

        composeTestRule.onNodeWithTag("nav_tab_finance").performClick()
        composeTestRule.waitForIdle()

        // Enterprise P&L tab + CSV export preview
        composeTestRule.onNodeWithTag("finance_tab_profitability").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Profitability by Enterprise").assertIsDisplayed()
        composeTestRule.onNodeWithTag("export_finance_csv_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("csv_preview_text").assertIsDisplayed()
        composeTestRule.onNodeWithText("Close").performClick()
        composeTestRule.waitForIdle()

        // Budgets & Bills tab: create a budget and settle seeded receivable inv_rec_1
        composeTestRule.onNodeWithTag("finance_tab_budgets").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("add_budget_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("budget_amount_input").performScrollTo().performTextInput("200000")
        composeTestRule.onNodeWithTag("confirm_add_budget_button").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("pay_invoice_button_inv_rec_1").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("confirm_invoice_payment_button").performClick()
        composeTestRule.waitUntil(timeoutMillis = 5000) {
            runCatching {
                composeTestRule.onNodeWithText("PAID").performScrollTo().assertIsDisplayed()
                true
            }.getOrDefault(false)
        }
    }
}
