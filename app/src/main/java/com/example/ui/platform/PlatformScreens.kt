package com.example.ui.platform

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.data.model.*
import com.example.ui.components.EmptyStateView
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private fun d(t: Long?) = if (t == null) "–" else SimpleDateFormat("d MMM yyyy", Locale.getDefault()).format(Date(t))
private fun hm(t: Long?) = if (t == null) "–" else SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(t))
private fun money(minor: Long, cur: String) = "$cur ${MoneyMath.toMajorString(minor, 0)}"

@Composable
private fun <T> ListBody(
    items: List<T>,
    emptyTitle: String,
    emptyText: String,
    emptyIcon: androidx.compose.ui.graphics.vector.ImageVector,
    row: @Composable (T) -> Unit
) {
    if (items.isEmpty()) {
        Box(Modifier.padding(16.dp)) { EmptyStateView(title = emptyTitle, description = emptyText, icon = emptyIcon) }
    } else {
        LazyColumn(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(items) { row(it) }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}

// ───────────────────────────── Attendance ─────────────────────────────

@Composable
fun AttendanceScreen(
    members: List<FarmMemberEntity>,
    records: List<AttendanceEntity>,
    today: Long,
    canEdit: Boolean,
    actor: String,
    vm: PlatformViewModel
) {
    var markFor by remember { mutableStateOf<String?>(null) }
    var addName by remember { mutableStateOf(false) }
    // Workers from members plus anyone already recorded (casual labour).
    val names = (members.map { it.memberName } + records.map { it.workerName }).distinct().sorted()
    val todayByName = records.filter { it.dayEpoch == today }.associateBy { it.workerName }
    val present = todayByName.values.count { it.status == AttendanceStatus.PRESENT || it.status == AttendanceStatus.LATE }

    Column(Modifier.fillMaxSize()) {
        ScreenHeader("Attendance", "Today: $present present of ${names.size} workers", if (canEdit) "Add worker" else null) { addName = true }
        ListBody(names, "No workers yet", "Add a worker (or invite staff from Settings) to start recording attendance.", Icons.Default.Groups) { n ->
            val rec = todayByName[n]
            InfoCard(
                title = n,
                detail = if (rec == null) "Not marked today" else "${rec.status.displayName} • in ${hm(rec.checkInAt)} • out ${hm(rec.checkOutAt)}" + if (rec.notes.isNotBlank()) "\n${rec.notes}" else "",
                trailing = rec?.status?.displayName,
                highlight = rec?.status == AttendanceStatus.ABSENT
            ) {
                if (canEdit) {
                    TextButton(onClick = { markFor = n }) { Text(if (rec == null) "Mark" else "Update") }
                    if (rec != null && rec.checkInAt != null && rec.checkOutAt == null) TextButton(onClick = { vm.checkOut(rec, actor) }) { Text("Check out") }
                }
            }
        }
    }

    markFor?.let { name ->
        FormDialog(
            title = "Attendance: $name",
            fields = listOf(
                Field("status", "Status", FieldKind.CHOICE, options = AttendanceStatus.entries.map { it.displayName }),
                Field("notes", "Notes", multiline = true)
            ),
            onDismiss = { markFor = null }
        ) { v ->
            val status = AttendanceStatus.entries.first { it.displayName == v["status"] }
            vm.markAttendance(name, members.firstOrNull { it.memberName == name }?.userId, status, v["notes"].orEmpty(), actor)
            markFor = null
        }
    }
    if (addName) {
        FormDialog("Add worker", listOf(Field("name", "Worker name", required = true)), onDismiss = { addName = false }) { v ->
            vm.markAttendance(v["name"]!!, null, AttendanceStatus.PRESENT, "", actor)
            addName = false
        }
    }
}

// ───────────────────────────── Loans & assets ─────────────────────────────

@Composable
fun LoansAssetsScreen(
    loans: List<LoanEntity>,
    assets: List<AssetEntity>,
    currency: String,
    canEdit: Boolean,
    actor: String,
    vm: PlatformViewModel
) {
    SubNav(listOf("Loans & liabilities", "Assets")) { _, label ->
        if (label.startsWith("Loans")) LoansTab(loans, assets, currency, canEdit, actor, vm) else AssetsTab(loans, assets, currency, canEdit, actor, vm)
    }
}

@Composable
private fun LoansTab(loans: List<LoanEntity>, assets: List<AssetEntity>, cur: String, canEdit: Boolean, actor: String, vm: PlatformViewModel) {
    var adding by remember { mutableStateOf(false) }
    var repaying by remember { mutableStateOf<LoanEntity?>(null) }
    val outstanding = loans.filter { it.status == LoanStatus.ACTIVE }.sumOf { it.outstandingMinor }
    val assetValue = assets.sumOf { it.currentValueMinor }
    Column(Modifier.fillMaxSize()) {
        ScreenHeader("Loans & liabilities", "Outstanding ${money(outstanding, cur)} • Net position ${money(assetValue - outstanding, cur)}", if (canEdit) "Add loan" else null) { adding = true }
        ListBody(loans, "No loans recorded", "Track bank, SACCO or supplier loans and their repayments.", Icons.Default.AccountBalance) { l ->
            InfoCard(
                title = l.lender + if (l.purpose.isNotBlank()) " – ${l.purpose}" else "",
                detail = "Principal ${money(l.principalMinor, cur)} • outstanding ${money(l.outstandingMinor, cur)} • ${l.interestRatePct}% interest\n" +
                    "Started ${d(l.startDate)} • next payment ${d(l.nextPaymentDue)}" + if (l.installmentMinor > 0) " (${money(l.installmentMinor, cur)})" else "",
                trailing = l.status.displayName,
                highlight = l.status == LoanStatus.ACTIVE && (l.nextPaymentDue ?: Long.MAX_VALUE) < System.currentTimeMillis()
            ) {
                if (canEdit) {
                    if (l.status == LoanStatus.ACTIVE) TextButton(onClick = { repaying = l }) { Text("Record repayment") }
                    TextButton(onClick = { vm.deleteLoan(l, actor) }) { Text("Delete") }
                }
            }
        }
    }
    if (adding) FormDialog("Add loan", listOf(
        Field("lender", "Lender", required = true), Field("purpose", "Purpose"),
        Field("principal", "Principal amount", FieldKind.MONEY, required = true),
        Field("rate", "Interest rate %", FieldKind.NUMBER, initial = "0"),
        Field("installment", "Instalment amount", FieldKind.MONEY),
        Field("next", "Next payment due", FieldKind.DATE)
    ), onDismiss = { adding = false }) { v ->
        val principal = MoneyMath.parseToMinorUnits(v["principal"]!!)!!
        vm.saveLoan(LoanEntity(farmId = "", lender = v["lender"]!!, purpose = v["purpose"].orEmpty(), principalMinor = principal, outstandingMinor = principal,
            interestRatePct = v["rate"]?.toDoubleOrNull() ?: 0.0, installmentMinor = MoneyMath.parseToMinorUnits(v["installment"].orEmpty()) ?: 0L,
            nextPaymentDue = FormParse.date(v["next"].orEmpty())), actor)
        adding = false
    }
    repaying?.let { loan ->
        FormDialog("Repayment: ${loan.lender}", listOf(Field("amount", "Amount paid", FieldKind.MONEY, required = true)), "Record", { repaying = null }) { v ->
            vm.repayLoan(loan, MoneyMath.parseToMinorUnits(v["amount"]!!)!!, actor); repaying = null
        }
    }
}

@Composable
private fun AssetsTab(loans: List<LoanEntity>, assets: List<AssetEntity>, cur: String, canEdit: Boolean, actor: String, vm: PlatformViewModel) {
    var adding by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize()) {
        ScreenHeader("Assets", "Book value ${money(assets.sumOf { it.currentValueMinor }, cur)} across ${assets.size} assets", if (canEdit) "Add asset" else null) { adding = true }
        ListBody(assets, "No assets recorded", "Record land, buildings, vehicles and machinery to see your net worth.", Icons.Default.Business) { a ->
            InfoCard(a.name, "${a.category.displayName} • bought ${d(a.purchaseDate)} for ${money(a.purchaseCostMinor, cur)}\nValue now ${money(a.currentValueMinor, cur)}" +
                (if (a.location.isNotBlank()) " • ${a.location}" else ""), a.category.displayName) {
                if (canEdit) TextButton(onClick = { vm.deleteAsset(a, actor) }) { Text("Delete") }
            }
        }
    }
    if (adding) FormDialog("Add asset", listOf(
        Field("name", "Name", required = true),
        Field("category", "Category", FieldKind.CHOICE, options = AssetCategory.entries.map { it.displayName }),
        Field("cost", "Purchase cost", FieldKind.MONEY), Field("value", "Current value", FieldKind.MONEY),
        Field("date", "Purchase date", FieldKind.DATE), Field("location", "Location")
    ), onDismiss = { adding = false }) { v ->
        val cost = MoneyMath.parseToMinorUnits(v["cost"].orEmpty()) ?: 0L
        vm.saveAsset(AssetEntity(farmId = "", name = v["name"]!!, category = AssetCategory.entries.first { it.displayName == v["category"] },
            purchaseCostMinor = cost, currentValueMinor = MoneyMath.parseToMinorUnits(v["value"].orEmpty()) ?: cost,
            purchaseDate = FormParse.date(v["date"].orEmpty()) ?: System.currentTimeMillis(), location = v["location"].orEmpty()), actor)
        adding = false
    }
}

// ───────────────────────────── Equipment ─────────────────────────────

@Composable
fun EquipmentScreen(
    items: List<EquipmentEntity>,
    history: List<EquipmentMaintenanceEntity>,
    currency: String,
    canEdit: Boolean,
    actor: String,
    vm: PlatformViewModel
) {
    var adding by remember { mutableStateOf(false) }
    var servicing by remember { mutableStateOf<EquipmentEntity?>(null) }
    val now = System.currentTimeMillis()
    val due = items.count { it.status != EquipmentStatus.RETIRED && (it.nextServiceDueAt ?: Long.MAX_VALUE) < now + 7 * 86_400_000L }
    Column(Modifier.fillMaxSize()) {
        ScreenHeader("Equipment & machinery", "${items.size} items • $due need service within a week", if (canEdit) "Add equipment" else null) { adding = true }
        ListBody(items, "No equipment yet", "Register tractors, pumps, incubators and tools to schedule maintenance.", Icons.Default.Build) { e ->
            val last = history.filter { it.equipmentId == e.id }.take(2)
            InfoCard(
                title = e.name + if (e.equipmentType.isNotBlank()) " (${e.equipmentType})" else "",
                detail = "Serial ${e.serialNumber.ifBlank { "–" }} • ${e.hoursUsed} h used\nLast service ${d(e.lastServiceAt)} • next due ${d(e.nextServiceDueAt)}" +
                    last.joinToString("") { "\n• ${d(it.performedAt)}: ${it.description} (${money(it.costMinor, currency)})" },
                trailing = e.status.displayName,
                highlight = e.status == EquipmentStatus.BROKEN || (e.nextServiceDueAt ?: Long.MAX_VALUE) < now
            ) {
                if (canEdit) {
                    TextButton(onClick = { servicing = e }) { Text("Log service") }
                    if (e.status != EquipmentStatus.BROKEN) TextButton(onClick = { vm.saveEquipment(e.copy(status = EquipmentStatus.BROKEN), actor) }) { Text("Mark broken") }
                    TextButton(onClick = { vm.deleteEquipment(e, actor) }) { Text("Delete") }
                }
            }
        }
    }
    if (adding) FormDialog("Add equipment", listOf(
        Field("name", "Name", required = true), Field("type", "Type (tractor, pump…)"), Field("serial", "Serial number"),
        Field("hours", "Hours used", FieldKind.NUMBER, initial = "0"), Field("next", "Next service due", FieldKind.DATE)
    ), onDismiss = { adding = false }) { v ->
        vm.saveEquipment(EquipmentEntity(farmId = "", name = v["name"]!!, equipmentType = v["type"].orEmpty(), serialNumber = v["serial"].orEmpty(),
            hoursUsed = v["hours"]?.toDoubleOrNull() ?: 0.0, nextServiceDueAt = FormParse.date(v["next"].orEmpty())), actor)
        adding = false
    }
    servicing?.let { e ->
        FormDialog("Service: ${e.name}", listOf(
            Field("desc", "Work done", required = true, multiline = true), Field("cost", "Cost", FieldKind.MONEY), Field("next", "Next service due", FieldKind.DATE)
        ), "Log", { servicing = null }) { v ->
            vm.logMaintenance(e, v["desc"]!!, MoneyMath.parseToMinorUnits(v["cost"].orEmpty()) ?: 0L, FormParse.date(v["next"].orEmpty()), actor)
            servicing = null
        }
    }
}

// ───────────────────────────── Breeding ─────────────────────────────

private val GESTATION_DAYS = mapOf("Cattle" to 283, "Goat" to 150, "Sheep" to 147, "Pig" to 114, "Rabbit" to 31, "Poultry (incubation)" to 21, "Other" to 0)

@Composable
fun BreedingScreen(records: List<BreedingRecordEntity>, canEdit: Boolean, actor: String, vm: PlatformViewModel) {
    var adding by remember { mutableStateOf(false) }
    var updating by remember { mutableStateOf<BreedingRecordEntity?>(null) }
    val active = records.count { it.outcome == BreedingOutcome.MATED || it.outcome == BreedingOutcome.PREGNANT }
    val born = records.sumOf { it.offspringCount }
    Column(Modifier.fillMaxSize()) {
        ScreenHeader("Breeding & births", "$active in progress • $born offspring recorded", if (canEdit) "Record mating" else null) { adding = true }
        ListBody(records, "No breeding records", "Record matings, expected birth dates, births and hatches for all species.", Icons.Default.ChildFriendly) { r ->
            InfoCard(
                title = "${r.species}: ${r.damLabel}" + if (r.sireLabel.isNotBlank()) " × ${r.sireLabel}" else "",
                detail = "Mated ${d(r.matingDate)} • expected ${d(r.expectedBirthDate)}" +
                    (if (r.outcome == BreedingOutcome.BORN) "\nBorn ${d(r.birthDate)}: ${r.offspringCount} alive, ${r.offspringLost} lost" else "") +
                    (if (r.notes.isNotBlank()) "\n${r.notes}" else ""),
                trailing = r.outcome.displayName,
                highlight = r.outcome == BreedingOutcome.FAILED
            ) {
                if (canEdit) {
                    if (r.outcome == BreedingOutcome.MATED) TextButton(onClick = { vm.saveBreeding(r.copy(outcome = BreedingOutcome.PREGNANT), actor) }) { Text("Confirm pregnancy") }
                    if (r.outcome == BreedingOutcome.MATED || r.outcome == BreedingOutcome.PREGNANT) {
                        TextButton(onClick = { updating = r }) { Text("Record birth") }
                        TextButton(onClick = { vm.saveBreeding(r.copy(outcome = BreedingOutcome.FAILED), actor) }) { Text("Failed") }
                    }
                    TextButton(onClick = { vm.deleteBreeding(r, actor) }) { Text("Delete") }
                }
            }
        }
    }
    if (adding) FormDialog("Record mating", listOf(
        Field("species", "Species", FieldKind.CHOICE, options = GESTATION_DAYS.keys.toList()),
        Field("dam", "Dam / female (tag or name)", required = true), Field("sire", "Sire / male"),
        Field("date", "Mating date", FieldKind.DATE, initial = FormParse.dateText(System.currentTimeMillis())),
        Field("notes", "Notes", multiline = true)
    ), onDismiss = { adding = false }) { v ->
        val mated = FormParse.date(v["date"].orEmpty()) ?: System.currentTimeMillis()
        val days = GESTATION_DAYS[v["species"]] ?: 0
        vm.saveBreeding(BreedingRecordEntity(farmId = "", species = v["species"]!!, damLabel = v["dam"]!!, sireLabel = v["sire"].orEmpty(), matingDate = mated,
            expectedBirthDate = if (days > 0) mated + days * 86_400_000L else null, notes = v["notes"].orEmpty()), actor)
        adding = false
    }
    updating?.let { r ->
        FormDialog("Birth: ${r.damLabel}", listOf(
            Field("alive", "Offspring alive", FieldKind.NUMBER, required = true), Field("lost", "Offspring lost", FieldKind.NUMBER, initial = "0"),
            Field("date", "Birth date", FieldKind.DATE, initial = FormParse.dateText(System.currentTimeMillis()))
        ), "Save", { updating = null }) { v ->
            vm.saveBreeding(r.copy(outcome = BreedingOutcome.BORN, offspringCount = v["alive"]!!.toDouble().toInt(), offspringLost = v["lost"]?.toDoubleOrNull()?.toInt() ?: 0,
                birthDate = FormParse.date(v["date"].orEmpty()) ?: System.currentTimeMillis()), actor)
            updating = null
        }
    }
}
