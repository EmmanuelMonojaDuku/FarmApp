package com.example.platform

import com.example.data.model.*
import com.example.ui.navigation.MainTab
import com.example.ui.navigation.isAllowedFor
import com.example.ui.navigation.visibleModules
import com.example.ui.notifications.AlertEngine
import com.example.ui.notifications.Channel
import com.example.ui.notifications.ExternalChannels
import com.example.ui.reports.*
import com.example.ui.settings.presetFor
import org.junit.Assert.*
import org.junit.Test
import java.io.ByteArrayInputStream
import java.util.zip.ZipInputStream

class PlatformLogicTest {
    private val now = 1_700_000_000_000L
    private val day = 86_400_000L
    private val farm = FarmEntity(id = "f1", ownerUserId = "u1", name = "Test Farm", location = "Kampala", district = "Wakiso", currency = "UGX")

    private fun tx(type: TransactionType, amount: Double, ageDays: Int, cat: String = "Eggs", ent: String? = null) =
        FinancialTransactionEntity(farmId = "f1", enterpriseId = ent, type = type, category = cat, description = "d", amount = amount, date = now - ageDays * day)

    // ── Navigation / authorization ──
    @Test fun ownerSeesTwelveModulesAndNotPlatformAdmin() {
        val mods = visibleModules(UserRole.FARMER, null)
        assertEquals(12, mods.size)
        assertFalse(MainTab.ADMIN in mods)
    }

    @Test fun workerWithoutFinancePermissionCannotSeeFinanceReportsOrPeople() {
        val w = FarmMemberEntity(farmId = "f1", userId = "w", memberName = "W", memberEmail = "w@x", canViewFinance = false)
        val mods = visibleModules(UserRole.FARM_WORKER, w)
        assertFalse(MainTab.FINANCE in mods); assertFalse(MainTab.REPORTS in mods)
        assertFalse(MainTab.PEOPLE in mods); assertFalse(MainTab.MARKETPLACE in mods)
        assertTrue(MainTab.OVERVIEW in mods && MainTab.PLANNING in mods && MainTab.NOTIFICATIONS in mods)
    }

    @Test fun financePermissionUnlocksFinanceAndReports() {
        val w = FarmMemberEntity(farmId = "f1", userId = "w", memberName = "W", memberEmail = "w@x", canViewFinance = true)
        assertTrue(MainTab.FINANCE.isAllowedFor(UserRole.FARM_WORKER, w)); assertTrue(MainTab.REPORTS.isAllowedFor(UserRole.FARM_WORKER, w))
    }

    @Test fun adminSeesAdminConsole() = assertTrue(MainTab.ADMIN in visibleModules(UserRole.ADMIN, null))

    @Test fun rolePresetsGrantExpectedPermissions() {
        val m = FarmMemberEntity(farmId = "f1", userId = "w", memberName = "W", memberEmail = "w@x")
        assertTrue(presetFor(m, "Farm Manager").canViewFinance)
        assertFalse(presetFor(m, "Supervisor").canViewFinance)
        assertTrue(presetFor(m, "Supervisor").canRecordHealth)
        assertFalse(presetFor(m, "Farm Worker").canRecordHealth)
        assertFalse(presetFor(m, "Farm Manager").canManageSettings)
    }

    // ── Reports ──
    @Test fun incomeExpenseReportTotalsAndRespectsDateRange() {
        val data = ReportData(farm, transactions = listOf(tx(TransactionType.INCOME, 1000.0, 1), tx(TransactionType.EXPENSE, 400.0, 2), tx(TransactionType.INCOME, 9999.0, 200)))
        val t = ReportBuilder.build(ReportType.INCOME_EXPENSE, data, DateRange.lastDays(30, now))
        assertEquals(2, t.rows.size)
        assertEquals("1000.00", t.summary.first { it.first == "Total income" }.second)
        assertEquals("600.00", t.summary.first { it.first == "Net profit" }.second)
        assertEquals(3, ReportBuilder.build(ReportType.INCOME_EXPENSE, data, DateRange.ALL).rows.size)
    }

    @Test fun enterpriseProfitabilityGroupsByEnterprise() {
        val e = EnterpriseEntity(id = "e1", farmId = "f1", name = "Layers", category = EnterpriseCategory.POULTRY)
        val data = ReportData(farm, enterprises = listOf(e), transactions = listOf(tx(TransactionType.INCOME, 500.0, 1, ent = "e1"), tx(TransactionType.EXPENSE, 200.0, 1, ent = "e1"), tx(TransactionType.EXPENSE, 50.0, 1)))
        val t = ReportBuilder.build(ReportType.ENTERPRISE_PROFIT, data, DateRange.ALL)
        assertEquals("300.00", t.rows.first { it[0] == "Layers" }[5])
        assertEquals("-50.00", t.rows.first { it[0] == "(Unassigned)" }[5])
    }

    @Test fun everyReportTypeBuildsOnEmptyData() {
        ReportType.entries.forEach { type -> assertNotNull(ReportBuilder.build(type, ReportData(farm), DateRange.ALL)) }
        ReportType.entries.forEach { type -> assertNotNull(ReportBuilder.build(type, ReportData(null), DateRange.ALL)) }
    }

    @Test fun workforceReportCountsPresentAndAbsent() {
        val d = now / day
        val att = listOf(
            AttendanceEntity(farmId = "f1", workerName = "Amina", dayEpoch = d, status = AttendanceStatus.PRESENT),
            AttendanceEntity(farmId = "f1", workerName = "Amina", dayEpoch = d - 1, status = AttendanceStatus.ABSENT)
        )
        val t = ReportBuilder.build(ReportType.WORKFORCE, ReportData(farm, attendance = att), DateRange.ALL)
        assertEquals(2, t.rows.size)
        assertEquals("1 present / 1 absent", t.summary.first { it.first == "• Amina" }.second)
    }

    // ── Export formats ──
    private val sample = ReportTable("Sales, Q1", "Test Farm", listOf("Name", "Amount", "Phone"),
        listOf(listOf("=cmd|' /C calc'!A0", "1,200.50", "+256700000001"), listOf("He said \"hi\", ok", "7", "0772000000")),
        listOf("Total" to "1207.50"))

    @Test fun csvQuotesEscapesAndNeutralisesFormulas() {
        val csv = ReportFormats.csv(sample)
        assertTrue(csv.contains("\"Sales, Q1\""))
        assertTrue("formula must be neutralised", csv.contains("'=cmd"))
        assertTrue(csv.contains("\"He said \"\"hi\"\", ok\""))
        assertTrue(csv.contains("\"1,200.50\""))
    }

    @Test fun xlsxIsValidZipWithSheetAndKeepsPhoneNumbersAsText() {
        val bytes = ReportFormats.xlsx(sample)
        val names = mutableListOf<String>(); var sheet = ""
        ZipInputStream(ByteArrayInputStream(bytes)).use { z ->
            var e = z.nextEntry
            while (e != null) { names += e.name; if (e.name == "xl/worksheets/sheet1.xml") sheet = z.readBytes().toString(Charsets.UTF_8); e = z.nextEntry }
        }
        assertTrue(names.containsAll(listOf("[Content_Types].xml", "_rels/.rels", "xl/workbook.xml", "xl/worksheets/sheet1.xml")))
        assertTrue(sheet.contains("<v>1200.50</v>"))
        assertTrue("+256 phone stays text", sheet.contains("+256700000001</t>"))
        assertTrue("leading-zero phone stays text", sheet.contains("0772000000</t>"))
        assertTrue(sheet.contains("&quot;hi&quot;"))
    }

    // ── Alerts ──
    private fun alerts(prefs: NotificationPrefsEntity? = null, tasks: List<FarmTaskEntity> = emptyList(), supplies: List<SupplyItemEntity> = emptyList(),
                       loans: List<LoanEntity> = emptyList(), equipment: List<EquipmentEntity> = emptyList(), breeding: List<BreedingRecordEntity> = emptyList()) =
        AlertEngine.evaluate("f1", prefs, now, tasks, supplies, emptyList(), emptyList(), emptyList(), emptyList(), loans, equipment, breeding)

    @Test fun overdueTaskRaisesHighPriorityAlertWithStableId() {
        val task = FarmTaskEntity(id = "t1", farmId = "f1", title = "Clean house", dueAtMillis = now - 2 * day)
        val a = alerts(tasks = listOf(task)); val b = alerts(tasks = listOf(task))
        assertEquals(1, a.size); assertEquals("HIGH", a[0].priority)
        assertEquals("same condition, same day, same id", a[0].id, b[0].id)
    }

    @Test fun disabledPreferencesSuppressAlerts() {
        val task = FarmTaskEntity(id = "t1", farmId = "f1", title = "Clean house", dueAtMillis = now - day)
        assertTrue(alerts(NotificationPrefsEntity(farmId = "f1", taskDeadlines = false), tasks = listOf(task)).isEmpty())
    }

    @Test fun completedTasksDoNotAlert() {
        assertTrue(alerts(tasks = listOf(FarmTaskEntity(farmId = "f1", title = "x", dueAtMillis = now - day, isCompleted = true))).isEmpty())
    }

    @Test fun loanEquipmentAndBirthAlerts() {
        val loan = LoanEntity(id = "l1", farmId = "f1", lender = "SACCO", principalMinor = 1000, outstandingMinor = 500, installmentMinor = 100, nextPaymentDue = now + day)
        val eq = EquipmentEntity(id = "e1", farmId = "f1", name = "Pump", status = EquipmentStatus.BROKEN)
        val br = BreedingRecordEntity(id = "b1", farmId = "f1", species = "Goat", damLabel = "G1", outcome = BreedingOutcome.PREGNANT, expectedBirthDate = now + 2 * day)
        val ids = alerts(loans = listOf(loan), equipment = listOf(eq), breeding = listOf(br)).map { it.id.substringAfter("auto:").substringBefore(':') }
        assertTrue(ids.containsAll(listOf("loan", "broken", "birth")))
    }

    // ── Channels ──
    @Test fun channelsRequireEnablementAndAddress() {
        assertFalse(ExternalChannels.isConfigured(null, Channel.SMS))
        val p = NotificationPrefsEntity(farmId = "f1", smsEnabled = true, smsNumber = "", emailEnabled = true, emailAddress = "a@b.co", whatsappEnabled = false, whatsappNumber = "+256700000001")
        assertFalse(ExternalChannels.isConfigured(p, Channel.SMS))
        assertTrue(ExternalChannels.isConfigured(p, Channel.EMAIL))
        assertFalse(ExternalChannels.isConfigured(p, Channel.WHATSAPP))
        assertEquals("256700000001", ExternalChannels.digits("+256 700-000001"))
    }
}
