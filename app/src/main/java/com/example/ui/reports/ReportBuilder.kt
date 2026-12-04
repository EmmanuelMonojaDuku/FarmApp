package com.example.ui.reports

import com.example.data.model.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class ReportType(val title: String) {
    FARM_PERFORMANCE("Farm performance"),
    INCOME_EXPENSE("Income & expenses"),
    SALES("Sales"),
    ENTERPRISE_PROFIT("Enterprise profitability"),
    CROP_PRODUCTION("Crop production"),
    LIVESTOCK("Livestock"),
    MORTALITY("Mortality"),
    FEED("Feed consumption"),
    INVENTORY("Inventory"),
    CUSTOMERS_SUPPLIERS("Customers & suppliers"),
    WORKFORCE("Workforce & attendance"),
    LOANS_ASSETS("Loans & assets")
}

data class ReportTable(
    val title: String,
    val subtitle: String,
    val headers: List<String>,
    val rows: List<List<String>>,
    val summary: List<Pair<String, String>> = emptyList()
)

/** Everything a report can draw on, already scoped to the selected farm (and enterprise, if any). */
data class ReportData(
    val farm: FarmEntity?,
    val enterprises: List<EnterpriseEntity> = emptyList(),
    val transactions: List<FinancialTransactionEntity> = emptyList(),
    val invoices: List<FinancialInvoiceEntity> = emptyList(),
    val accounts: List<CustomerAccountEntity> = emptyList(),
    val batches: List<PoultryBatchEntity> = emptyList(),
    val mortality: List<MortalityRecordEntity> = emptyList(),
    val eggs: List<EggCollectionEntity> = emptyList(),
    val feed: List<FeedInventoryEntity> = emptyList(),
    val supplies: List<SupplyItemEntity> = emptyList(),
    val livestock: List<LivestockGroupEntity> = emptyList(),
    val crops: List<CropCycleEntity> = emptyList(),
    val attendance: List<AttendanceEntity> = emptyList(),
    val loans: List<LoanEntity> = emptyList(),
    val assets: List<AssetEntity> = emptyList(),
    val equipment: List<EquipmentEntity> = emptyList()
)

/** Inclusive date range in epoch millis; null bound = open ended. */
data class DateRange(val from: Long? = null, val to: Long? = null) {
    fun contains(t: Long) = (from == null || t >= from) && (to == null || t <= to)
    companion object {
        fun lastDays(days: Int, now: Long = System.currentTimeMillis()) = DateRange(now - days * 86_400_000L, now)
        val ALL = DateRange()
    }
}

object ReportBuilder {
    private fun date(t: Long?): String =
        if (t == null) "" else SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(t))

    private fun money(minor: Long) = MoneyMath.toMajorString(minor)

    private fun txMinor(t: FinancialTransactionEntity) = t.amountMinor

    fun build(type: ReportType, data: ReportData, range: DateRange): ReportTable {
        val currency = data.farm?.currency ?: ""
        val farmName = data.farm?.name ?: "Farm"
        val sub = "$farmName • ${if (range.from == null && range.to == null) "All dates" else "${date(range.from)} to ${date(range.to)}"}" +
            if (currency.isNotBlank()) " • $currency" else ""
        val entName = data.enterprises.associate { it.id to it.name }

        return when (type) {
            ReportType.INCOME_EXPENSE -> {
                val tx = data.transactions.filter { range.contains(it.date) }.sortedBy { it.date }
                val inc = tx.filter { it.type == TransactionType.INCOME }.sumOf(::txMinor)
                val exp = tx.filter { it.type == TransactionType.EXPENSE }.sumOf(::txMinor)
                ReportTable(type.title, sub,
                    listOf("Date", "Type", "Category", "Description", "Enterprise", "Counterparty", "Method", "Amount"),
                    tx.map { listOf(date(it.date), it.type.name, it.category, it.description, entName[it.enterpriseId] ?: "", it.counterpartyName, it.paymentMethod, money(txMinor(it))) },
                    listOf("Total income" to money(inc), "Total expenses" to money(exp), "Net profit" to money(inc - exp)))
            }
            ReportType.SALES -> {
                val tx = data.transactions.filter { it.type == TransactionType.INCOME && range.contains(it.date) }.sortedBy { it.date }
                val byCat = tx.groupBy { it.category }.mapValues { e -> e.value.sumOf(::txMinor) }
                ReportTable(type.title, sub,
                    listOf("Date", "Category", "Description", "Customer", "Method", "Amount"),
                    tx.map { listOf(date(it.date), it.category, it.description, it.counterpartyName, it.paymentMethod, money(txMinor(it))) },
                    listOf("Total sales" to money(tx.sumOf(::txMinor)), "Transactions" to tx.size.toString()) +
                        byCat.entries.sortedByDescending { it.value }.map { "• ${it.key}" to money(it.value) })
            }
            ReportType.ENTERPRISE_PROFIT -> {
                val tx = data.transactions.filter { range.contains(it.date) }
                val rows = data.enterprises.map { e ->
                    val mine = tx.filter { it.enterpriseId == e.id }
                    val inc = mine.filter { it.type == TransactionType.INCOME }.sumOf(::txMinor)
                    val exp = mine.filter { it.type == TransactionType.EXPENSE }.sumOf(::txMinor)
                    listOf(e.name, e.category.name, e.status.name, money(inc), money(exp), money(inc - exp), margin(inc, exp))
                }
                val un = tx.filter { it.enterpriseId == null }
                val uInc = un.filter { it.type == TransactionType.INCOME }.sumOf(::txMinor)
                val uExp = un.filter { it.type == TransactionType.EXPENSE }.sumOf(::txMinor)
                ReportTable(type.title, sub, listOf("Enterprise", "Category", "Status", "Income", "Expenses", "Profit", "Margin"),
                    rows + listOf(listOf("(Unassigned)", "", "", money(uInc), money(uExp), money(uInc - uExp), margin(uInc, uExp))))
            }
            ReportType.FARM_PERFORMANCE -> {
                val tx = data.transactions.filter { range.contains(it.date) }
                val inc = tx.filter { it.type == TransactionType.INCOME }.sumOf(::txMinor)
                val exp = tx.filter { it.type == TransactionType.EXPENSE }.sumOf(::txMinor)
                val birds = data.batches.filter { it.status == BatchStatus.ACTIVE }.sumOf { it.currentQuantity }
                val dead = data.mortality.filter { range.contains(it.date) }.sumOf { it.numberOfBirds }
                val eggs = data.eggs.filter { range.contains(it.date) }.sumOf { it.goodEggs }
                val harvest = data.crops.sumOf { it.harvestedQuantityKg }
                val receivable = data.invoices.filter { it.invoiceType == InvoiceType.RECEIVABLE }.sumOf { it.totalMinor - it.paidMinor }
                val payable = data.invoices.filter { it.invoiceType == InvoiceType.PAYABLE }.sumOf { it.totalMinor - it.paidMinor }
                val rows = listOf(
                    listOf("Income", money(inc)), listOf("Expenses", money(exp)), listOf("Net profit", money(inc - exp)),
                    listOf("Profit margin", margin(inc, exp)),
                    listOf("Active enterprises", data.enterprises.count { it.status == EnterpriseStatus.ACTIVE }.toString()),
                    listOf("Active poultry birds", birds.toString()), listOf("Livestock (other species)", data.livestock.sumOf { it.currentCount }.toString()),
                    listOf("Bird deaths in period", dead.toString()), listOf("Good eggs collected", eggs.toString()),
                    listOf("Crop harvested (kg)", "%.1f".format(harvest)), listOf("Receivables outstanding", money(receivable)),
                    listOf("Payables outstanding", money(payable)),
                    listOf("Loans outstanding", money(data.loans.filter { it.status == LoanStatus.ACTIVE }.sumOf { it.outstandingMinor })),
                    listOf("Asset book value", money(data.assets.sumOf { it.currentValueMinor }))
                )
                ReportTable(type.title, sub, listOf("Measure", "Value"), rows)
            }
            ReportType.CROP_PRODUCTION -> {
                val crops = data.crops.filter { range.contains(it.plantingDate) }.sortedBy { it.plantingDate }
                ReportTable(type.title, sub,
                    listOf("Crop", "Variety", "Field", "Area", "Unit", "Planted", "Expected harvest", "Status", "Harvested kg", "Yield kg/area"),
                    crops.map { listOf(it.cropName, it.variety, it.fieldLocation, it.cultivatedArea.toString(), it.areaUnit, date(it.plantingDate), date(it.expectedHarvestDate), it.status.name,
                        "%.1f".format(it.harvestedQuantityKg), if (it.cultivatedArea > 0) "%.1f".format(it.harvestedQuantityKg / it.cultivatedArea) else "") },
                    listOf("Cycles" to crops.size.toString(), "Total harvested kg" to "%.1f".format(crops.sumOf { it.harvestedQuantityKg })))
            }
            ReportType.LIVESTOCK -> {
                val rows = data.batches.map { listOf("Poultry", it.batchName, it.breedName, it.initialQuantity.toString(), it.currentQuantity.toString(), it.status.name, date(it.acquisitionDate)) } +
                    data.livestock.map { listOf(it.species.name, it.name, it.categoryLabel, it.initialCount.toString(), it.currentCount.toString(), it.healthStatus, date(it.updatedAt)) }
                ReportTable(type.title, sub, listOf("Species", "Group / batch", "Breed / category", "Initial", "Current", "Status / health", "Date"), rows,
                    listOf("Total current head" to (data.batches.sumOf { it.currentQuantity } + data.livestock.sumOf { it.currentCount }).toString()))
            }
            ReportType.MORTALITY -> {
                val m = data.mortality.filter { range.contains(it.date) }.sortedBy { it.date }
                val byCause = m.groupBy { it.suspectedCause.ifBlank { "Unknown" } }.mapValues { e -> e.value.sumOf { it.numberOfBirds } }
                ReportTable(type.title, sub, listOf("Date", "Batch", "Deaths", "Age (weeks)", "Suspected cause", "Symptoms", "Recorded by"),
                    m.map { listOf(date(it.date), it.batchName, it.numberOfBirds.toString(), it.ageInWeeksCaption(), it.suspectedCause, it.symptoms, it.recordedBy) },
                    listOf("Total deaths" to m.sumOf { it.numberOfBirds }.toString()) + byCause.entries.sortedByDescending { it.value }.map { "• ${it.key}" to it.value.toString() })
            }
            ReportType.FEED -> ReportTable(type.title, "$sub • cumulative stock figures",
                listOf("Feed type", "Opening kg", "Purchased kg", "Consumed kg", "In stock kg", "Cost per kg", "Stock value"),
                data.feed.map { listOf(it.feedType, "%.1f".format(it.openingKg), "%.1f".format(it.purchasedKg), "%.1f".format(it.consumedKg), "%.1f".format(it.currentStockKg), "%.2f".format(it.costPerKg), "%.2f".format(it.currentStockKg * it.costPerKg)) },
                listOf("Total consumed kg" to "%.1f".format(data.feed.sumOf { it.consumedKg })))
            ReportType.INVENTORY -> ReportTable(type.title, sub,
                listOf("Item", "Category", "Quantity", "Unit", "Reorder level", "Status", "Unit cost", "Supplier"),
                data.supplies.sortedBy { it.name }.map { listOf(it.name, it.category.name, it.quantity.toString(), it.unit, it.reorderLevel.toString(), if (it.isLowStock) "LOW" else "OK", money(it.unitCostMinor), it.supplierName) },
                listOf("Low-stock items" to data.supplies.count { it.isLowStock }.toString(), "Items" to data.supplies.size.toString()))
            ReportType.CUSTOMERS_SUPPLIERS -> {
                val rows = data.accounts.sortedBy { it.accountType }.map { a ->
                    val inv = data.invoices.filter { it.counterpartyName.equals(a.name, true) }
                    listOf(a.accountType.displayName, a.name, a.phone, a.location, inv.size.toString(), money(inv.sumOf { it.totalMinor }), money(inv.sumOf { it.totalMinor - it.paidMinor }))
                }
                ReportTable(type.title, sub, listOf("Type", "Name", "Phone", "Location", "Invoices", "Total billed", "Outstanding"), rows,
                    listOf("Customers" to data.accounts.count { it.accountType == AccountType.CUSTOMER }.toString(), "Suppliers" to data.accounts.count { it.accountType == AccountType.SUPPLIER }.toString()))
            }
            ReportType.WORKFORCE -> {
                val days = 86_400_000L
                val a = data.attendance.filter { range.contains(it.dayEpoch * days) }.sortedWith(compareBy({ it.dayEpoch }, { it.workerName }))
                val perWorker = a.groupBy { it.workerName }.map { (n, list) ->
                    "• $n" to "${list.count { it.status == AttendanceStatus.PRESENT || it.status == AttendanceStatus.LATE }} present / ${list.count { it.status == AttendanceStatus.ABSENT }} absent"
                }
                ReportTable(type.title, sub, listOf("Date", "Worker", "Status", "Check-in", "Check-out", "Hours", "Notes"),
                    a.map { r ->
                        val hrs = if (r.checkInAt != null && r.checkOutAt != null) "%.1f".format((r.checkOutAt - r.checkInAt) / 3_600_000.0) else ""
                        listOf(date(r.dayEpoch * days), r.workerName, r.status.displayName, time(r.checkInAt), time(r.checkOutAt), hrs, r.notes)
                    }, perWorker)
            }
            ReportType.LOANS_ASSETS -> {
                val rows = data.loans.map { listOf("Loan", it.lender, it.status.displayName, money(it.principalMinor), money(it.outstandingMinor), date(it.nextPaymentDue)) } +
                    data.assets.map { listOf("Asset", it.name, it.category.displayName, money(it.purchaseCostMinor), money(it.currentValueMinor), date(it.purchaseDate)) }
                ReportTable(type.title, sub, listOf("Kind", "Name", "Status / category", "Principal / cost", "Outstanding / value", "Date"), rows,
                    listOf("Outstanding loans" to money(data.loans.filter { it.status == LoanStatus.ACTIVE }.sumOf { it.outstandingMinor }),
                        "Asset value" to money(data.assets.sumOf { it.currentValueMinor }),
                        "Net position" to money(data.assets.sumOf { it.currentValueMinor } - data.loans.filter { it.status == LoanStatus.ACTIVE }.sumOf { it.outstandingMinor })))
            }
        }
    }

    private fun MortalityRecordEntity.ageInWeeksCaption() = ageInWeeks.toString()
    private fun margin(income: Long, expense: Long) = if (income > 0) "%.1f%%".format((income - expense) * 100.0 / income) else "n/a"
    private fun time(t: Long?) = if (t == null) "" else SimpleDateFormat("HH:mm", Locale.US).format(Date(t))
}
