package com.example.ui.notifications

import com.example.data.model.*

/**
 * Pure function that turns current farm records into notifications, honouring preferences.
 * Ids are deterministic per condition per day, so evaluating repeatedly never duplicates alerts.
 */
object AlertEngine {
    private const val DAY = 86_400_000L

    fun evaluate(
        farmId: String,
        prefs: NotificationPrefsEntity?,
        now: Long,
        tasks: List<FarmTaskEntity>,
        supplies: List<SupplyItemEntity>,
        feed: List<FeedInventoryEntity>,
        vaccinations: List<VaccinationRecordEntity>,
        health: List<HealthRecordEntity>,
        invoices: List<FinancialInvoiceEntity>,
        loans: List<LoanEntity>,
        equipment: List<EquipmentEntity>,
        breeding: List<BreedingRecordEntity>
    ): List<NotificationEntity> {
        val p = prefs ?: NotificationPrefsEntity(farmId = farmId)
        val day = now / DAY
        val out = mutableListOf<NotificationEntity>()
        fun add(key: String, title: String, message: String, priority: String) {
            out += NotificationEntity(id = "auto:$key:$day", farmId = farmId, title = title, message = message, priority = priority, createdAt = now)
        }

        if (p.taskDeadlines) {
            tasks.filter { !it.isCompleted && it.dueAtMillis < now }.forEach {
                add("task-overdue:${it.id}", "Overdue task", "\"${it.title}\" was due ${daysAgo(now, it.dueAtMillis)} (${it.assigneeName}).", "HIGH")
            }
            tasks.filter { !it.isCompleted && it.dueAtMillis in now..(now + DAY) }.forEach {
                add("task-soon:${it.id}", "Task due within 24h", "\"${it.title}\" is due soon (${it.assigneeName}).", "INFO")
            }
        }
        if (p.lowStockAlerts) {
            supplies.filter { it.isLowStock }.forEach {
                add("low-supply:${it.id}", "Low stock: ${it.name}", "${it.quantity} ${it.unit} left (reorder at ${it.reorderLevel}).", "HIGH")
            }
            feed.filter { it.currentStockKg < 100.0 }.forEach {
                add("low-feed:${it.id}", "Low feed: ${it.feedType}", "%.0f kg remaining.".format(it.currentStockKg), "HIGH")
            }
        }
        if (p.vaccinationReminders) {
            vaccinations.filter { !it.isCompleted }.forEach {
                add("vaccine:${it.id}", "Vaccination pending", "${it.vaccineName} (${it.timingLabel}) has not been completed.", "INFO")
            }
        }
        if (p.medicationReminders) {
            health.filter { it.status == HealthRecordStatus.ACTIVE_TREATMENT }.forEach {
                add("treatment:${it.id}", "Active treatment", "${it.subjectLabel}: ${it.conditionOrTreatment}" +
                    (if (it.medicationName.isNotBlank()) " – ${it.medicationName} ${it.dosage}" else ""), "INFO")
            }
        }
        if (p.paymentReminders) {
            invoices.filter { it.status != InvoiceStatus.PAID && it.dueDate < now + 3 * DAY }.forEach {
                val kind = if (it.invoiceType == InvoiceType.RECEIVABLE) "Payment due from" else "Payment due to"
                val overdue = it.dueDate < now
                add("invoice:${it.id}", if (overdue) "Overdue invoice" else "Invoice due soon",
                    "$kind ${it.counterpartyName}: ${MoneyMath.toMajorString(it.totalMinor - it.paidMinor)} outstanding.", if (overdue) "HIGH" else "INFO")
            }
            loans.filter { it.status == LoanStatus.ACTIVE && (it.nextPaymentDue ?: Long.MAX_VALUE) < now + 3 * DAY }.forEach {
                add("loan:${it.id}", "Loan instalment due", "${it.lender}: instalment ${MoneyMath.toMajorString(it.installmentMinor)} due.", "HIGH")
            }
        }
        if (p.equipmentService) {
            equipment.filter { it.status != EquipmentStatus.RETIRED && (it.nextServiceDueAt ?: Long.MAX_VALUE) < now + 7 * DAY }.forEach {
                add("service:${it.id}", "Service due: ${it.name}", "Scheduled maintenance is due within a week.", "INFO")
            }
            equipment.filter { it.status == EquipmentStatus.BROKEN }.forEach {
                add("broken:${it.id}", "Equipment broken: ${it.name}", "Marked as broken – needs repair.", "HIGH")
            }
        }
        if (p.productionAlerts) {
            breeding.filter { (it.outcome == BreedingOutcome.PREGNANT || it.outcome == BreedingOutcome.MATED) && (it.expectedBirthDate ?: Long.MAX_VALUE) < now + 7 * DAY }.forEach {
                add("birth:${it.id}", "Birth expected: ${it.damLabel}", "${it.species} expected ${if ((it.expectedBirthDate ?: 0) < now) "already" else "within a week"}.", "INFO")
            }
        }
        return out
    }

    private fun daysAgo(now: Long, then: Long): String {
        val d = ((now - then) / DAY).toInt()
        return if (d <= 0) "today" else "$d day(s) ago"
    }
}
