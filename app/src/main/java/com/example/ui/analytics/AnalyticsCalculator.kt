package com.example.ui.analytics

import com.example.data.model.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class DailyFinancialPoint(
    val label: String,
    val income: Double,
    val expense: Double
)

data class CategoryBreakdown(
    val category: String,
    val amount: Double,
    val sharePct: Float
)

data class EggTrendPoint(
    val label: String,
    val goodEggs: Int,
    val damagedEggs: Int
)

data class FarmAnalyticsSummary(
    val totalIncome: Double,
    val totalExpenses: Double,
    val netProfit: Double,
    val profitMarginPct: Double,
    val totalSalesCount: Int,
    val avgDailyRevenue: Double,
    val projected30DayRevenue: Double,
    val projected30DayProfit: Double,
    val totalGoodEggs: Int,
    val totalTrays: Int,
    val avgLayRatePct: Double,
    val projected30DayEggs: Int,
    val totalFeedRemainingKg: Double,
    val estimatedDailyFeedKg: Double,
    val feedDaysRemaining: Int,
    val financialSeries: List<DailyFinancialPoint>,
    val salesBreakdown: List<CategoryBreakdown>,
    val eggSeries: List<EggTrendPoint>,
    val insights: List<String>
)

object AnalyticsCalculator {

    fun compute(
        batches: List<PoultryBatchEntity>,
        feedItems: List<FeedInventoryEntity>,
        eggCollections: List<EggCollectionEntity>,
        transactions: List<FinancialTransactionEntity>,
        mortalityRecords: List<MortalityRecordEntity>,
        currency: String
    ): FarmAnalyticsSummary {
        val incomes = transactions.filter { it.type == TransactionType.INCOME }
        val expenses = transactions.filter { it.type == TransactionType.EXPENSE }

        val totalIncomeMinor = incomes.sumOf { MoneyMath.effectiveMinor(it) }
        val totalExpensesMinor = expenses.sumOf { MoneyMath.effectiveMinor(it) }
        val netProfitMinor = totalIncomeMinor - totalExpensesMinor

        val totalIncome = MoneyMath.toMajorDouble(totalIncomeMinor)
        val totalExpenses = MoneyMath.toMajorDouble(totalExpensesMinor)
        val netProfit = MoneyMath.toMajorDouble(netProfitMinor)
        val profitMarginPct = if (totalIncomeMinor > 0L) MoneyMath.percentage(netProfitMinor, totalIncomeMinor) else 0.0

        val dayFormatter = SimpleDateFormat("dd MMM", Locale.getDefault())
        val groupedByDay = transactions.groupBy { dayFormatter.format(Date(it.date)) }
        val financialSeries = groupedByDay.entries
            .take(7)
            .map { (day, list) ->
                val dayIncomeMinor = list.filter { it.type == TransactionType.INCOME }.sumOf { MoneyMath.effectiveMinor(it) }
                val dayExpenseMinor = list.filter { it.type == TransactionType.EXPENSE }.sumOf { MoneyMath.effectiveMinor(it) }
                DailyFinancialPoint(
                    label = day,
                    income = MoneyMath.toMajorDouble(dayIncomeMinor),
                    expense = MoneyMath.toMajorDouble(dayExpenseMinor)
                )
            }
            .reversed()

        val salesByCategory = incomes.groupBy { it.category }
            .map { (cat, list) ->
                val sumMinor = list.sumOf { MoneyMath.effectiveMinor(it) }
                CategoryBreakdown(
                    category = cat,
                    amount = MoneyMath.toMajorDouble(sumMinor),
                    sharePct = if (totalIncomeMinor > 0L) MoneyMath.percentage(sumMinor, totalIncomeMinor).toFloat() else 0f
                )
            }
            .sortedByDescending { it.amount }

        val activeDayCount = groupedByDay.size.coerceAtLeast(1)
        val avgDailyRevenue = totalIncome / activeDayCount
        val avgDailyExpense = totalExpenses / activeDayCount
        val projected30DayRevenue = avgDailyRevenue * 30.0
        val projected30DayProfit = (avgDailyRevenue - avgDailyExpense) * 30.0

        val totalGoodEggs = eggCollections.sumOf { it.goodEggs }
        val totalTrays = totalGoodEggs / 30
        val layerBirds = batches
            .filter { it.status == BatchStatus.ACTIVE && (it.birdType == BirdType.LAYERS || it.birdType == BirdType.KUROILERS) }
            .sumOf { it.currentQuantity }
        val latestGoodEggs = eggCollections.firstOrNull()?.goodEggs ?: 0
        val avgLayRatePct = if (layerBirds > 0 && eggCollections.isNotEmpty()) {
            val avgPerCollection = eggCollections.map { it.goodEggs }.average()
            ((avgPerCollection / layerBirds) * 100.0).coerceIn(0.0, 100.0)
        } else 0.0
        val avgDailyEggs = if (eggCollections.isNotEmpty()) {
            eggCollections.map { it.goodEggs }.average().toInt()
        } else (layerBirds * 0.72).toInt()
        val projected30DayEggs = avgDailyEggs * 30

        val eggSeries = eggCollections
            .take(7)
            .map {
                EggTrendPoint(
                    label = dayFormatter.format(Date(it.date)),
                    goodEggs = it.goodEggs,
                    damagedEggs = it.brokenEggs + it.spoiledEggs
                )
            }
            .reversed()

        val activeBirds = batches.filter { it.status == BatchStatus.ACTIVE }.sumOf { it.currentQuantity }
        val totalFeedRemainingKg = feedItems.sumOf { it.currentStockKg }
        // East African average ~0.115 kg per bird/day across layers & growers
        val estimatedDailyFeedKg = (activeBirds * 0.115).coerceAtLeast(if (activeBirds > 0) 5.0 else 0.0)
        val feedDaysRemaining = if (estimatedDailyFeedKg > 0) {
            (totalFeedRemainingKg / estimatedDailyFeedKg).toInt()
        } else 0

        val insights = buildList {
            if (totalFeedRemainingKg > 0 && feedDaysRemaining <= 10) {
                add("Feed stock is projected to last ~$feedDaysRemaining days at ${"%.1f".format(estimatedDailyFeedKg)} kg/day. Plan restocking soon.")
            } else if (totalFeedRemainingKg > 0) {
                add("Current feed reserves (${"%.0f".format(totalFeedRemainingKg)} kg) cover ~$feedDaysRemaining days for $activeBirds birds.")
            }
            if (avgLayRatePct > 0) {
                add("Estimated flock lay rate is ${"%.1f".format(avgLayRatePct)}% ($latestGoodEggs good eggs in latest collection).")
            }
            if (totalIncome > 0) {
                val topSource = salesByCategory.firstOrNull()?.category ?: "Sales"
                add("$topSource drives ${"%.0f".format(salesByCategory.firstOrNull()?.sharePct ?: 100f)}% of total revenue ($currency).")
            }
            val totalDeaths = mortalityRecords.sumOf { it.numberOfBirds }
            if (totalDeaths > 0 && activeBirds + totalDeaths > 0) {
                val rate = (totalDeaths.toDouble() / (activeBirds + totalDeaths)) * 100.0
                if (rate > 3.0) {
                    add("Mortality rate is ${"%.1f".format(rate)}%. Review biosecurity & vaccination timing.")
                } else {
                    add("Flock livability is healthy with ${"%.1f".format(100.0 - rate)}% survival across active batches.")
                }
            }
        }

        return FarmAnalyticsSummary(
            totalIncome = totalIncome,
            totalExpenses = totalExpenses,
            netProfit = netProfit,
            profitMarginPct = profitMarginPct,
            totalSalesCount = incomes.size,
            avgDailyRevenue = avgDailyRevenue,
            projected30DayRevenue = projected30DayRevenue,
            projected30DayProfit = projected30DayProfit,
            totalGoodEggs = totalGoodEggs,
            totalTrays = totalTrays,
            avgLayRatePct = avgLayRatePct,
            projected30DayEggs = projected30DayEggs,
            totalFeedRemainingKg = totalFeedRemainingKg,
            estimatedDailyFeedKg = estimatedDailyFeedKg,
            feedDaysRemaining = feedDaysRemaining,
            financialSeries = financialSeries,
            salesBreakdown = salesByCategory,
            eggSeries = eggSeries,
            insights = insights
        )
    }
}
