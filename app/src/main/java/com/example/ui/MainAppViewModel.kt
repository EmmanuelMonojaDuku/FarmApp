package com.example.ui

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.credentials.CredentialManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.cloud.FirestoreSyncRepository
import com.example.cloud.authStateFlow
import com.example.cloud.googleUserFlow
import kotlinx.coroutines.tasks.await
import com.example.cloud.signOutGoogleCloud
import com.example.data.database.ShambaHubDatabase
import com.example.data.database.populateInitialData
import com.example.data.model.*
import com.example.data.repository.*
import com.example.ui.navigation.MainTab
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

sealed interface AppRouteState {
    data object Unauthenticated : AppRouteState
    data object LoadingFarms : AppRouteState
    data class Onboarding(val user: UserEntity, val canCancel: Boolean) : AppRouteState
    data class Main(val user: UserEntity) : AppRouteState
}

class MainAppViewModel(application: Application) : AndroidViewModel(application) {
    private val database = ShambaHubDatabase.getDatabase(application, viewModelScope)

    val authRepository = AuthRepository(database.userDao(), database.farmDao(), database.auditLogDao())
    val farmRepository = FarmRepository(
        farmDao = database.farmDao(),
        notificationDao = database.notificationDao(),
        operationsDao = database.operationsDao(),
        farmMemberDao = database.farmMemberDao(),
        userDao = database.userDao(),
        auditLogDao = database.auditLogDao(),
        enterpriseDao = database.enterpriseDao(),
        syncDao = database.syncDao()
    )
    val enterpriseRepository = EnterpriseRepository(
        enterpriseDao = database.enterpriseDao(),
        livestockDao = database.livestockDao(),
        cropDao = database.cropDao(),
        auditLogDao = database.auditLogDao(),
        syncDao = database.syncDao()
    )
    val poultryRepository = PoultryRepository(database.poultryDao(), database.breedDao(), database.syncDao())
    val operationsRepository = OperationsRepository(database.operationsDao(), database.syncDao())
    val financeRepository = FinanceRepository(database.financeDao(), database.syncDao())
    val syncRepository = FirestoreSyncRepository(application, database.syncDao())

    init {
        viewModelScope.launch(Dispatchers.IO) {
            populateInitialData(database)
        }
    }

    val currentUser: StateFlow<UserEntity?> = authRepository.currentUser
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val _isCreatingNewFarm = MutableStateFlow(false)

    @OptIn(ExperimentalCoroutinesApi::class)
    val userFarmsState: StateFlow<List<FarmEntity>?> = currentUser.flatMapLatest { user ->
        if (user == null) {
            flowOf(emptyList())
        } else {
            farmRepository.getFarmsForUser(user.id, user.role)
                .map<List<FarmEntity>, List<FarmEntity>?> { it }
                .onStart { emit(null) }
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val userFarms: StateFlow<List<FarmEntity>> = userFarmsState
        .map { it ?: emptyList() }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val routeState: StateFlow<AppRouteState> = combine(
        currentUser,
        userFarmsState,
        _isCreatingNewFarm
    ) { user, farmsOrNull, creatingNewFarm ->
        when {
            user == null -> AppRouteState.Unauthenticated
            farmsOrNull == null -> AppRouteState.LoadingFarms
            farmsOrNull.isEmpty() || creatingNewFarm -> AppRouteState.Onboarding(
                user = user,
                canCancel = farmsOrNull.isNotEmpty()
            )
            else -> AppRouteState.Main(user)
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, AppRouteState.Unauthenticated)

    val activeFarm: StateFlow<FarmEntity?> = farmRepository.activeFarm
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    init {
        viewModelScope.launch {
            combine(currentUser, userFarms) { user, farms -> user to farms }
                .collect { (user, farms) ->
                    if (user != null && farms.isNotEmpty()) {
                        val currentActive = activeFarm.value
                        if (currentActive == null || farms.none { it.id == currentActive.id }) {
                            val preferred = farms.find { it.id == user.activeFarmId } ?: farms.first()
                            farmRepository.setActiveFarm(preferred)
                        }
                    } else if (user == null) {
                        farmRepository.setActiveFarm(null)
                    }
                }
        }
    }

    /**
     * The signed-in user as seen on the active farm. On a farm that was shared with them (its local copy is not owned by
     * them) an account-level owner is treated as a farm worker, so the role the farm owner granted decides what they see.
     */
    val effectiveUser: StateFlow<UserEntity?> = combine(currentUser, activeFarm) { user, farm ->
        com.example.security.effectiveUserOnFarm(user, farm)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    @OptIn(ExperimentalCoroutinesApi::class)
    val currentWorkerPermissions: StateFlow<FarmMemberEntity?> = combine(activeFarm, effectiveUser) { farm, user ->
        farm to user
    }.flatMapLatest { (farm, user) ->
        if (farm != null && user != null && user.role == UserRole.FARM_WORKER) {
            farmRepository.observeMemberPermissions(farm.id, user.id)
        } else {
            flowOf(null)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    @OptIn(ExperimentalCoroutinesApi::class)
    val farmMembers: StateFlow<List<FarmMemberEntity>> = activeFarm.flatMapLatest { farm ->
        if (farm != null) farmRepository.getMembersForFarm(farm.id) else flowOf(emptyList())
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allUsers: StateFlow<List<UserEntity>> = authRepository.getAllUsers()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allFarms: StateFlow<List<FarmEntity>> = farmRepository.getAllFarms()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val auditLogs: StateFlow<List<AuditLogEntity>> = farmRepository.getAllAuditLogs()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val totalPlatformBirds: StateFlow<Int> = database.poultryDao().getTotalPlatformBirds()
        .map { it ?: 0 }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    @OptIn(ExperimentalCoroutinesApi::class)
    val batches: StateFlow<List<PoultryBatchEntity>> = activeFarm.flatMapLatest { farm ->
        if (farm != null) poultryRepository.getBatchesForFarm(farm.id) else flowOf(emptyList())
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val breeds: StateFlow<List<BreedEntity>> = poultryRepository.getAllBreeds()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    val totalActiveBirds: StateFlow<Int> = activeFarm.flatMapLatest { farm ->
        if (farm != null) poultryRepository.getTotalActiveBirds(farm.id).map { it ?: 0 } else flowOf(0)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    @OptIn(ExperimentalCoroutinesApi::class)
    val activeBatchesCount: StateFlow<Int> = activeFarm.flatMapLatest { farm ->
        if (farm != null) poultryRepository.getActiveBatchesCount(farm.id) else flowOf(0)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    @OptIn(ExperimentalCoroutinesApi::class)
    val mortalityRecords: StateFlow<List<MortalityRecordEntity>> = activeFarm.flatMapLatest { farm ->
        if (farm != null) poultryRepository.getMortalityForFarm(farm.id) else flowOf(emptyList())
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    val totalMortalityCount: StateFlow<Int> = activeFarm.flatMapLatest { farm ->
        if (farm != null) poultryRepository.getTotalMortality(farm.id).map { it ?: 0 } else flowOf(0)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    @OptIn(ExperimentalCoroutinesApi::class)
    val feedItems: StateFlow<List<FeedInventoryEntity>> = activeFarm.flatMapLatest { farm ->
        if (farm != null) operationsRepository.getFeedInventoryForFarm(farm.id) else flowOf(emptyList())
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    val vaccinations: StateFlow<List<VaccinationRecordEntity>> = activeFarm.flatMapLatest { farm ->
        if (farm != null) operationsRepository.getVaccinationsForFarm(farm.id) else flowOf(emptyList())
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    val eggCollections: StateFlow<List<EggCollectionEntity>> = activeFarm.flatMapLatest { farm ->
        if (farm != null) financeRepository.getEggCollectionsForFarm(farm.id) else flowOf(emptyList())
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    val transactions: StateFlow<List<FinancialTransactionEntity>> = activeFarm.flatMapLatest { farm ->
        if (farm != null) financeRepository.getTransactionsForFarm(farm.id) else flowOf(emptyList())
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    val notifications: StateFlow<List<NotificationEntity>> = activeFarm.flatMapLatest { farm ->
        if (farm != null) farmRepository.getNotificationsForFarm(farm.id) else flowOf(emptyList())
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    val archivedFarms: StateFlow<List<FarmEntity>> = currentUser.flatMapLatest { user ->
        if (user == null) flowOf(emptyList()) else farmRepository.getArchivedFarmsForUser(user.id, user.role)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    val enterprises: StateFlow<List<EnterpriseEntity>> = activeFarm.flatMapLatest { farm ->
        if (farm != null) enterpriseRepository.getEnterprisesForFarm(farm.id) else flowOf(emptyList())
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _selectedEnterpriseId = MutableStateFlow<String?>(null)
    val selectedEnterpriseId: StateFlow<String?> = _selectedEnterpriseId.asStateFlow()

    val selectedEnterprise: StateFlow<EnterpriseEntity?> = combine(enterprises, _selectedEnterpriseId) { list, id ->
        if (id == null) null else list.find { it.id == id }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    @OptIn(ExperimentalCoroutinesApi::class)
    val livestockGroups: StateFlow<List<LivestockGroupEntity>> = activeFarm.flatMapLatest { farm ->
        if (farm != null) enterpriseRepository.getLivestockForFarm(farm.id) else flowOf(emptyList())
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    val cropCycles: StateFlow<List<CropCycleEntity>> = activeFarm.flatMapLatest { farm ->
        if (farm != null) enterpriseRepository.getCropsForFarm(farm.id) else flowOf(emptyList())
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allActiveEnterprises: StateFlow<List<EnterpriseEntity>> = enterpriseRepository.getAllActiveEnterprises()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allPlatformLivestock: StateFlow<List<LivestockGroupEntity>> = enterpriseRepository.getAllLivestock()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allPlatformCrops: StateFlow<List<CropCycleEntity>> = enterpriseRepository.getAllCrops()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _currentTab = MutableStateFlow(MainTab.OVERVIEW)
    val currentTab: StateFlow<MainTab> = _currentTab.asStateFlow()

    /** The Google-signed-in cloud account. Anonymous marketplace guests are deliberately excluded. */
    val firebaseUser: StateFlow<FirebaseUser?> = Firebase.auth.googleUserFlow()
        .stateIn(viewModelScope, SharingStarted.Eagerly, Firebase.auth.currentUser?.takeUnless { it.isAnonymous })

    /** Any Firebase session, including an anonymous guest; used only by the Marketplace. */
    val marketUser: StateFlow<FirebaseUser?> = Firebase.auth.authStateFlow()
        .stateIn(viewModelScope, SharingStarted.Eagerly, Firebase.auth.currentUser)

    /** Browse the Marketplace without a Google account (read-only; trading still needs Google sign-in). */
    fun continueAsMarketGuest(onError: (String) -> Unit) {
        viewModelScope.launch {
            runCatching { Firebase.auth.signInAnonymously().await() }
                .onFailure { onError(it.localizedMessage ?: "Could not start a guest session") }
        }
    }

    val syncQueueItems: StateFlow<List<SyncQueueEntity>> = syncRepository.observeQueueItems()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val syncConflicts: StateFlow<List<SyncConflictEntity>> = syncRepository.observeConflicts()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val syncCheckpoint: StateFlow<SyncCheckpointEntity?> = syncRepository.observeCheckpoint()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val unsyncedCount: StateFlow<Int> = syncRepository.observeUnsyncedCount()
        .stateIn(viewModelScope, SharingStarted.Eagerly, 0)

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    private val _syncMessage = MutableStateFlow<String?>(null)
    val syncMessage: StateFlow<String?> = _syncMessage.asStateFlow()

    val syncStatus: StateFlow<String> = combine(
        firebaseUser,
        unsyncedCount,
        _isSyncing
    ) { fbUser, pending, syncing ->
        when {
            syncing -> "Syncing..."
            fbUser == null && pending > 0 -> "Offline ($pending)"
            fbUser == null -> "Offline Ready"
            pending > 0 -> "$pending Pending"
            else -> "Cloud Synced"
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, "Offline Ready")

    var triggerAddBatchFromDashboard by mutableStateOf(false)
    var triggerMortalityFromDashboard by mutableStateOf(false)

    fun markAllNotificationsRead() {
        val farmId = activeFarm.value?.id ?: return
        viewModelScope.launch(Dispatchers.IO) { database.notificationDao().markAllRead(farmId) }
    }

    fun selectTab(tab: MainTab) {
        _currentTab.value = tab
    }

    fun selectEnterprise(enterpriseId: String?) {
        _selectedEnterpriseId.value = enterpriseId
    }

    fun startCreateNewFarm() {
        _isCreatingNewFarm.value = true
    }

    fun cancelCreateNewFarm() {
        _isCreatingNewFarm.value = false
    }

    fun finishOnboarding(farm: FarmEntity) {
        selectFarm(farm)
        _isCreatingNewFarm.value = false
        _currentTab.value = MainTab.OVERVIEW
    }

    fun selectFarm(farm: FarmEntity) {
        _selectedEnterpriseId.value = null
        viewModelScope.launch {
            farmRepository.setActiveFarm(farm)
            currentUser.value?.let { user -> authRepository.updateUserActiveFarm(user.id, farm.id) }
        }
    }

    fun updateFarmCurrency(currency: String) {
        viewModelScope.launch {
            val farm = activeFarm.value ?: return@launch
            farmRepository.updateFarm(farm.copy(currency = currency, updatedAt = System.currentTimeMillis()))
        }
    }

    fun editActiveFarm(name: String, district: String, location: String, farmSize: Double, sizeUnit: String, ownershipType: String, managerName: String, productionGoal: String, currency: String) {
        val farm = activeFarm.value ?: return
        viewModelScope.launch {
            farmRepository.editFarmDetails(farm, name, district, location, farmSize, sizeUnit, ownershipType, managerName, productionGoal, currency, currentUser.value?.fullName ?: "Owner")
        }
    }

    fun restoreFarm(farm: FarmEntity) {
        viewModelScope.launch { farmRepository.restoreFarm(farm.id, currentUser.value?.fullName ?: "Owner") }
    }

    fun createEnterprise(name: String, category: EnterpriseCategory, description: String, locationOrArea: String, managerName: String) {
        val farm = activeFarm.value ?: return
        viewModelScope.launch {
            val created = enterpriseRepository.createEnterprise(farm.id, name, category, description, locationOrArea, managerName, currentUser.value?.fullName ?: "Owner")
            _selectedEnterpriseId.value = created.id
        }
    }

    fun updateEnterprise(enterprise: EnterpriseEntity) {
        viewModelScope.launch { enterpriseRepository.updateEnterprise(enterprise, currentUser.value?.fullName ?: "Owner") }
    }

    fun archiveEnterprise(enterprise: EnterpriseEntity) {
        viewModelScope.launch {
            enterpriseRepository.archiveEnterprise(enterprise, currentUser.value?.fullName ?: "Owner")
            if (_selectedEnterpriseId.value == enterprise.id) _selectedEnterpriseId.value = null
        }
    }

    fun addLivestockGroup(enterpriseId: String, name: String, species: EnterpriseCategory, categoryLabel: String, count: Int, breedingCount: Int, housingArea: String, avgWeightKg: Double, notes: String) {
        val farm = activeFarm.value ?: return
        viewModelScope.launch {
            enterpriseRepository.addLivestockGroup(farm.id, enterpriseId, name, species, categoryLabel, count, breedingCount, housingArea, avgWeightKg, notes, currentUser.value?.fullName ?: "Owner")
        }
    }

    fun updateLivestockGroup(group: LivestockGroupEntity, addedOffspring: Int, soldOrLost: Int, addedFeedKg: Double, healthNote: String?) {
        viewModelScope.launch {
            enterpriseRepository.updateLivestockGroup(group, addedOffspring, soldOrLost, addedFeedKg, healthNote, currentUser.value?.fullName ?: "Owner")
        }
    }

    fun addCropCycle(enterpriseId: String, cropName: String, variety: String, fieldLocation: String, area: Double, areaUnit: String, fertilizer: String, irrigation: String, notes: String) {
        val farm = activeFarm.value ?: return
        viewModelScope.launch {
            enterpriseRepository.createCropCycle(farm.id, enterpriseId, cropName, variety, fieldLocation, area, areaUnit, fertilizer, irrigation, notes, currentUser.value?.fullName ?: "Owner")
        }
    }

    fun updateCropCycle(cycle: CropCycleEntity, fertilizer: String?, irrigation: String?, pestNote: String?, addedHarvestKg: Double, status: CropStatus?) {
        viewModelScope.launch {
            enterpriseRepository.updateCropCycle(cycle, fertilizer, irrigation, pestNote, addedHarvestKg, status, currentUser.value?.fullName ?: "Owner")
        }
    }

    fun verifyCurrentUserEmail() {
        val user = currentUser.value ?: return
        viewModelScope.launch { authRepository.verifyEmail(user.id) }
    }

    fun changePassword(currentPass: String, newPass: String, onResult: (Result<Unit>) -> Unit) {
        val user = currentUser.value ?: return
        viewModelScope.launch { onResult(authRepository.changePassword(user.id, currentPass, newPass)) }
    }

    fun updateWorkerPermission(member: FarmMemberEntity) {
        viewModelScope.launch { farmRepository.updateMemberPermissions(member, currentUser.value?.fullName ?: "Owner") }
    }

    fun inviteWorker(email: String, onResult: (Result<FarmMemberEntity>) -> Unit) {
        val farm = activeFarm.value ?: return
        viewModelScope.launch { onResult(farmRepository.inviteWorkerByEmail(farm.id, email, currentUser.value?.fullName ?: "Owner")) }
    }

    fun archiveFarm(farm: FarmEntity) {
        viewModelScope.launch { farmRepository.archiveFarm(farm.id, currentUser.value?.fullName ?: "Owner") }
    }

    fun toggleUserActive(user: UserEntity) {
        viewModelScope.launch { authRepository.toggleUserActive(user) }
    }

    fun addBatch(
        name: String,
        breedId: String,
        breedName: String,
        birdType: BirdType,
        quantity: Int,
        ageInWeeks: Int,
        housingLocation: String,
        costPerBird: Double,
        supplier: String,
        notes: String
    ) {
        val farm = activeFarm.value ?: return
        val targetEnterpriseId = selectedEnterprise.value
            ?.takeIf { it.category == EnterpriseCategory.POULTRY || it.category == EnterpriseCategory.MIXED_AGRICULTURE }
            ?.id ?: enterprises.value.firstOrNull { it.category == EnterpriseCategory.POULTRY }?.id
        viewModelScope.launch {
            poultryRepository.createBatch(
                farmId = farm.id,
                enterpriseId = targetEnterpriseId,
                batchName = name,
                breedId = breedId,
                breedName = breedName,
                birdType = birdType,
                quantity = quantity,
                acquisitionDate = System.currentTimeMillis(),
                ageInWeeks = ageInWeeks,
                housingLocation = housingLocation,
                costPerBird = costPerBird,
                supplier = supplier,
                notes = notes
            )
        }
    }

    fun recordMortality(
        batch: PoultryBatchEntity,
        count: Int,
        ageInWeeks: Int,
        suspectedCause: String,
        symptoms: String,
        notes: String
    ) {
        val user = currentUser.value
        viewModelScope.launch {
            poultryRepository.recordMortality(
                batch = batch,
                count = count,
                ageInWeeks = ageInWeeks,
                suspectedCause = suspectedCause,
                symptoms = symptoms,
                notes = notes,
                recordedBy = user?.fullName ?: "Farm Attendant"
            )
        }
    }

    fun addCustomBreed(breed: BreedEntity) {
        viewModelScope.launch {
            poultryRepository.addCustomBreed(breed)
        }
    }

    fun addOrRestockFeed(feedType: String, addedKg: Double, costPerKg: Double, existing: FeedInventoryEntity?) {
        val farm = activeFarm.value ?: return
        viewModelScope.launch {
            operationsRepository.addOrRestockFeed(farm.id, feedType, addedKg, costPerKg, existing)
        }
    }

    fun logFeedConsumption(item: FeedInventoryEntity, consumedKg: Double) {
        viewModelScope.launch {
            operationsRepository.logFeedConsumption(item, consumedKg)
        }
    }

    fun toggleVaccination(record: VaccinationRecordEntity) {
        viewModelScope.launch {
            operationsRepository.toggleVaccinationCompleted(record)
        }
    }

    fun addVaccination(timing: String, name: String, method: String) {
        val farm = activeFarm.value ?: return
        viewModelScope.launch {
            operationsRepository.addVaccination(farm.id, timing, name, method)
        }
    }

    fun recordEggCollection(batch: PoultryBatchEntity?, good: Int, broken: Int, spoiled: Int, notes: String) {
        val farm = activeFarm.value ?: return
        viewModelScope.launch {
            financeRepository.recordEggCollection(
                farmId = farm.id,
                batchId = batch?.id ?: "",
                batchName = batch?.batchName ?: "General Flock",
                goodEggs = good,
                brokenEggs = broken,
                spoiledEggs = spoiled,
                notes = notes
            )
        }
    }

    fun recordSale(
        isBirdSale: Boolean,
        batch: PoultryBatchEntity?,
        qty: Int,
        unitPriceMinor: Long,
        customer: String,
        paymentMethod: String,
        enterpriseId: String? = _selectedEnterpriseId.value
    ) {
        val farm = activeFarm.value ?: return
        val actualQty = if (isBirdSale && batch != null) {
            qty.coerceIn(1, batch.currentQuantity.coerceAtLeast(1))
        } else {
            qty.coerceAtLeast(1)
        }
        val totalMinor = MoneyMath.multiplyQuantity(actualQty, unitPriceMinor)
        val totalMajor = MoneyMath.toMajorDouble(totalMinor)
        val category = if (isBirdSale) "Bird Sales" else "Egg Sales"
        val description = if (isBirdSale) {
            "$actualQty birds (${batch?.batchName ?: "Flock"}) to $customer"
        } else {
            "$actualQty units to $customer"
        }

        viewModelScope.launch {
            financeRepository.recordTransaction(
                farmId = farm.id,
                type = TransactionType.INCOME,
                category = category,
                description = description,
                amount = totalMajor,
                enterpriseId = enterpriseId,
                amountMinor = totalMinor,
                paymentMethod = paymentMethod,
                counterpartyName = customer
            )
            if (isBirdSale && batch != null) {
                poultryRepository.recordBirdSale(batch, actualQty)
            }
        }
    }

    fun recordTransaction(
        type: TransactionType,
        category: String,
        description: String,
        amountMinor: Long,
        enterpriseId: String? = _selectedEnterpriseId.value,
        paymentMethod: String = "Cash",
        counterpartyName: String = "",
        referenceCode: String = ""
    ) {
        val farm = activeFarm.value ?: return
        viewModelScope.launch {
            financeRepository.recordTransaction(
                farmId = farm.id,
                type = type,
                category = category,
                description = description,
                amount = MoneyMath.toMajorDouble(amountMinor),
                enterpriseId = enterpriseId,
                amountMinor = amountMinor,
                paymentMethod = paymentMethod,
                counterpartyName = counterpartyName,
                referenceCode = referenceCode
            )
        }
    }

    fun isDeviceOnline(): Boolean = syncRepository.isNetworkOnline(getApplication())

    fun clearSyncMessage() {
        _syncMessage.value = null
    }

    fun queueAllLocalForSync() {
        viewModelScope.launch {
            syncRepository.queueLocalWorkspaceSnapshot()
            _syncMessage.value = "All local farm records queued for cloud backup."
        }
    }

    fun clearSyncedQueueHistory() {
        viewModelScope.launch {
            syncRepository.clearSyncedHistory()
            _syncMessage.value = "Cleared completed sync history."
        }
    }

    fun triggerCloudSync() {
        if (_isSyncing.value) return
        if (firebaseUser.value == null) {
            _syncMessage.value = "Sign in with Google to synchronize your offline queue to Cloud Firestore."
            return
        }
        if (!isDeviceOnline()) {
            _syncMessage.value = "Device is offline. Changes remain safely queued in Room."
            return
        }
        viewModelScope.launch {
            _isSyncing.value = true
            _syncMessage.value = null
            val user = currentUser.value
            val result = syncRepository.syncNow(
                userEmail = firebaseUser.value?.email ?: user?.email ?: "farmer@shambahub.ug",
                fullName = firebaseUser.value?.displayName ?: user?.fullName ?: "ShambaHub Farmer",
                role = user?.role ?: UserRole.FARMER,
                activeFarmId = activeFarm.value?.id ?: user?.activeFarmId
            )
            _isSyncing.value = false
            result.fold(
                onSuccess = { report -> _syncMessage.value = report.summary },
                onFailure = { e -> _syncMessage.value = e.localizedMessage ?: "Cloud sync interrupted; items queued for retry." }
            )
        }
    }

    fun onGoogleCloudConnectedInSession(fbUser: FirebaseUser) {
        viewModelScope.launch {
            if (currentUser.value == null) {
                authRepository.signInWithGoogleUser(
                    firebaseUid = fbUser.uid,
                    email = fbUser.email ?: "",
                    displayName = fbUser.displayName ?: ""
                )
            }
            triggerCloudSync()
        }
    }

    fun resolveConflictKeepLocal(conflict: SyncConflictEntity) {
        viewModelScope.launch {
            _isSyncing.value = true
            val res = syncRepository.resolveConflictKeepLocal(conflict)
            _isSyncing.value = false
            res.fold(
                onSuccess = { _syncMessage.value = "Kept local version and updated cloud." },
                onFailure = { e -> _syncMessage.value = e.localizedMessage ?: "Failed pushing local resolution." }
            )
        }
    }

    fun resolveConflictUseCloud(conflict: SyncConflictEntity) {
        viewModelScope.launch {
            val res = syncRepository.resolveConflictUseCloud(conflict)
            res.fold(
                onSuccess = { _syncMessage.value = "Applied cloud version to local farm records." },
                onFailure = { e -> _syncMessage.value = e.localizedMessage ?: "Failed applying cloud record." }
            )
        }
    }

    fun disconnectGoogleCloud(credentialManager: CredentialManager) {
        signOutGoogleCloud(credentialManager, viewModelScope) {
            _syncMessage.value = "Disconnected Google Cloud Sync. Offline Room database remains active."
        }
    }

    fun logout(credentialManager: CredentialManager? = null) {
        _isCreatingNewFarm.value = false
        _selectedEnterpriseId.value = null
        _currentTab.value = MainTab.OVERVIEW
        if (credentialManager != null && marketUser.value != null) {
            signOutGoogleCloud(credentialManager, viewModelScope) {
                authRepository.logout()
            }
        } else {
            authRepository.logout()
        }
    }
}
