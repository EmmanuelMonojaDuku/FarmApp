package com.example.ui.assistant

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.AiForecastReport
import com.example.ai.ShambaAiService
import com.example.data.model.*
import com.example.ui.analytics.AnalyticsCalculator
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.content
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

private const val TAG = "AssistantViewModel"

data class ChatMessage(
    val id: String,
    val isUser: Boolean,
    val text: String
)

sealed interface ChatUiState {
    data object Idle : ChatUiState
    data object Loading : ChatUiState
    data class Streaming(val partialText: String) : ChatUiState
    data class Error(val message: String) : ChatUiState
}

sealed interface ForecastUiState {
    data object Idle : ForecastUiState
    data object Loading : ForecastUiState
    data class Success(val report: AiForecastReport) : ForecastUiState
    data class Error(val message: String) : ForecastUiState
}

class AssistantViewModel(
    private val aiService: ShambaAiService = ShambaAiService()
) : ViewModel() {

    private val _messages = MutableStateFlow<List<ChatMessage>>(emptyList())
    val messages: StateFlow<List<ChatMessage>> = _messages.asStateFlow()

    private val _chatState = MutableStateFlow<ChatUiState>(ChatUiState.Idle)
    val chatState: StateFlow<ChatUiState> = _chatState.asStateFlow()

    private val _forecastState = MutableStateFlow<ForecastUiState>(ForecastUiState.Idle)
    val forecastState: StateFlow<ForecastUiState> = _forecastState.asStateFlow()

    private val conversationHistory = mutableListOf<Content>()

    fun buildFarmContext(
        farm: FarmEntity?,
        batches: List<PoultryBatchEntity>,
        feedItems: List<FeedInventoryEntity>,
        vaccinations: List<VaccinationRecordEntity>,
        eggCollections: List<EggCollectionEntity>,
        transactions: List<FinancialTransactionEntity>,
        mortalityRecords: List<MortalityRecordEntity>,
        allFarms: List<FarmEntity> = emptyList(),
        enterprises: List<EnterpriseEntity> = emptyList(),
        selectedEnterprise: EnterpriseEntity? = null,
        livestockGroups: List<LivestockGroupEntity> = emptyList(),
        cropCycles: List<CropCycleEntity> = emptyList(),
        budgets: List<FinancialBudgetEntity> = emptyList(),
        invoices: List<FinancialInvoiceEntity> = emptyList(),
        healthRecords: List<HealthRecordEntity> = emptyList(),
        farmTasks: List<FarmTaskEntity> = emptyList(),
        supplyItems: List<SupplyItemEntity> = emptyList()
    ): String {
        val currency = farm?.currency ?: "UGX"
        val summary = AnalyticsCalculator.compute(
            batches = batches,
            feedItems = feedItems,
            eggCollections = eggCollections,
            transactions = transactions,
            mortalityRecords = mortalityRecords,
            currency = currency
        )
        val finAdv = com.example.ui.finance.EnterpriseProfitabilityCalculator.compute(
            enterprises = enterprises,
            transactions = transactions,
            budgets = budgets,
            invoices = invoices
        )
        val batchSummary = batches.take(5).joinToString("; ") {
            "${it.batchName} (${it.breedName}, ${it.currentQuantity}/${it.initialQuantity} birds, ${it.housingLocation})"
        }.ifBlank { "No poultry batches recorded yet" }

        val pendingVaccines = vaccinations.filter { !it.isCompleted }
            .take(4)
            .joinToString("; ") { "${it.timingLabel}: ${it.vaccineName}" }
            .ifBlank { "All scheduled vaccines completed" }

        val enterpriseListSummary = enterprises.joinToString("; ") {
            "${it.name} [${it.category.displayName}, ${it.status.name}]"
        }.ifBlank { "Single Poultry Farm" }

        val livestockSummary = livestockGroups.take(4).joinToString("; ") {
            "${it.name} (${it.species.displayName}: ${it.currentCount} head, ${it.breedingCount} breeding, ${it.offspringCount} offspring)"
        }.ifBlank { "None" }

        val cropSummary = cropCycles.take(4).joinToString("; ") {
            "${it.cropName} (${it.cultivatedArea} ${it.areaUnit}, ${it.status.name}, harvested ${"%.0f".format(it.harvestedQuantityKg)}kg)"
        }.ifBlank { "None" }

        val profitSummary = finAdv.enterpriseBreakdown.joinToString("; ") {
            "${it.enterpriseName}: Net=${MoneyMath.formatMinor(it.netProfitMinor, currency)} (${"%.0f".format(it.marginPct)}%)"
        }.ifBlank { "No enterprise P&L yet" }

        val budgetAlerts = finAdv.budgetItems.filter { it.isAlertTriggered || it.isExceeded }
            .joinToString("; ") { "${it.budget.category} (${"%.0f".format(it.utilizationPct)}% used)" }
            .ifBlank { "All budgets within limits" }

        val activeHealth = healthRecords.filter { it.status != HealthRecordStatus.RESOLVED }
            .take(4)
            .joinToString("; ") { "${it.subjectLabel}: ${it.conditionOrTreatment} [${it.status.displayName}]" }
            .ifBlank { "No active treatments" }

        val openTasks = farmTasks.filter { !it.isCompleted }
            .take(4)
            .joinToString("; ") { "[${it.priority.displayName}] ${it.title} (${it.assigneeName})" }
            .ifBlank { "No pending tasks" }

        val lowSupplies = supplyItems.filter { it.isLowStock }
            .joinToString("; ") { "${it.name} (${"%.1f".format(it.quantity)} ${it.unit})" }
            .ifBlank { "Supplies stocked" }

        return """
            [LIVE MULTI-ENTERPRISE FARM SNAPSHOT]
            Active Farm: ${farm?.name ?: "ShambaHub Farm"} in ${farm?.district ?: "Uganda"} (${farm?.farmSize ?: 0.0} ${farm?.sizeUnit ?: "Acres"}, Currency: $currency)
            Authorized Farms Count: ${allFarms.size.coerceAtLeast(1)}
            Selected Enterprise View: ${selectedEnterprise?.let { "${it.name} (${it.category.displayName})" } ?: "Consolidated All Enterprises"}
            Registered Enterprises: $enterpriseListSummary
            Enterprise Profitability: $profitSummary
            Budget Alerts: $budgetAlerts
            Credit Ledger: Receivables=${MoneyMath.formatMinor(finAdv.totalReceivableOutstandingMinor, currency)}, Payables=${MoneyMath.formatMinor(finAdv.totalPayableOutstandingMinor, currency)}, Overdue=${finAdv.overdueInvoiceCount}
            Poultry Batches: $batchSummary
            Total Active Birds: ${batches.filter { it.status == BatchStatus.ACTIVE }.sumOf { it.currentQuantity }}
            Other Livestock Herds: $livestockSummary
            Crop Cycles: $cropSummary
            Total Poultry Mortality Incidents: ${mortalityRecords.sumOf { it.numberOfBirds }} birds
            Feed Stock Remaining: ${"%.0f".format(summary.totalFeedRemainingKg)} kg (~${summary.feedDaysRemaining} days runway at ${"%.1f".format(summary.estimatedDailyFeedKg)} kg/day)
            Pending Vaccines: $pendingVaccines
            Active Health & Vet Surveillance: $activeHealth
            Open Operations Tasks: $openTasks
            Low General Supplies Alert: $lowSupplies
            Eggs Collected: ${summary.totalGoodEggs} good eggs (${summary.totalTrays} trays), Est. Lay Rate: ${"%.1f".format(summary.avgLayRatePct)}%
            Financials: Income=$currency ${"%.0f".format(summary.totalIncome)}, Expenses=$currency ${"%.0f".format(summary.totalExpenses)}, Net Profit=$currency ${"%.0f".format(summary.netProfit)}
        """.trimIndent()
    }

    fun sendMessage(
        userText: String,
        farmContext: String
    ) {
        val cleanText = userText.trim()
        if (cleanText.isBlank() || _chatState.value is ChatUiState.Loading || _chatState.value is ChatUiState.Streaming) {
            return
        }

        val userMsg = ChatMessage(
            id = "u_${System.currentTimeMillis()}",
            isUser = true,
            text = cleanText
        )
        _messages.value = _messages.value + userMsg
        _chatState.value = ChatUiState.Loading

        val contextualPrompt = "$farmContext\n\nFarmer question: $cleanText"

        viewModelScope.launch {
            try {
                val reply = aiService.streamChatReply(
                    history = conversationHistory.toList(),
                    userPromptWithContext = contextualPrompt,
                    onStreamingText = { partial ->
                        _chatState.value = ChatUiState.Streaming(partial)
                    }
                )
                if (reply.isNotBlank()) {
                    conversationHistory.add(content("user") { text(cleanText) })
                    conversationHistory.add(content("model") { text(reply) })
                    _messages.value = _messages.value + ChatMessage(
                        id = "m_${System.currentTimeMillis()}",
                        isUser = false,
                        text = reply
                    )
                    _chatState.value = ChatUiState.Idle
                } else {
                    _chatState.value = ChatUiState.Error("ShambaAI returned an empty response. Please try again.")
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Chat generation timed out", e)
                _chatState.value = ChatUiState.Error("Request timed out. Check internet connection and try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Chat generation failed", e)
                _chatState.value = ChatUiState.Error(e.localizedMessage ?: "Failed to reach ShambaAI.")
            }
        }
    }

    fun generateForecast(farmContext: String, currency: String) {
        if (_forecastState.value is ForecastUiState.Loading) return
        _forecastState.value = ForecastUiState.Loading

        val prompt = """
            Analyze the poultry farm data below and generate a 30-day sales, production, and feed risk forecast in $currency.
            Be realistic for Ugandan / East African poultry economics and reference the actual numbers.
            $farmContext
        """.trimIndent()

        viewModelScope.launch {
            try {
                val report = aiService.generateStructuredForecast(prompt)
                _forecastState.value = ForecastUiState.Success(report)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI forecast timed out", e)
                _forecastState.value = ForecastUiState.Error("AI forecast timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI forecast failed", e)
                _forecastState.value = ForecastUiState.Error(e.localizedMessage ?: "Failed to generate AI forecast.")
            }
        }
    }

    fun clearChat() {
        conversationHistory.clear()
        _messages.value = emptyList()
        _chatState.value = ChatUiState.Idle
    }
}
