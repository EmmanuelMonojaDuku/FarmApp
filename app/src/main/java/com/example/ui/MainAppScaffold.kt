package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.model.EnterpriseStatus
import com.example.data.model.UserRole
import com.example.ui.admin.AdminScreen
import com.example.ui.assistant.AssistantScreen
import com.example.ui.assistant.AssistantViewModel
import com.example.ui.components.EmptyStateView
import com.example.ui.components.ShambaTopAppBar
import com.example.ui.dashboard.DashboardScreen
import com.example.ui.enterprise.EnterpriseManagementScreen
import com.example.ui.finance.FinanceManagementViewModel
import com.example.ui.finance.FinanceScreen
import com.example.data.model.HealthRecordStatus
import com.example.ui.navigation.MainTab
import com.example.ui.modules.CropsScreen
import com.example.ui.platform.AttendanceScreen
import com.example.ui.platform.BreedingScreen
import com.example.ui.platform.EquipmentScreen
import com.example.ui.platform.LoansAssetsScreen
import com.example.ui.platform.PlatformViewModel
import com.example.ui.platform.SubNav
import com.example.ui.modules.NotYetAvailableScreen
import com.example.ui.modules.NotificationsScreen
import com.example.ui.modules.PeopleScreen
import com.example.ui.modules.PlanningScreen
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.draw.clip
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import com.example.ui.operations.OperationsModuleViewModel
import com.example.ui.operations.OperationsScreen
import com.example.ui.poultry.PoultryScreen
import com.example.ui.settings.SettingsScreen
import com.example.ui.sync.SyncQueueModal
import com.example.ui.theme.ShambaGreen800

@Composable
fun MainAppScaffold(
    viewModel: MainAppViewModel,
    onAddNewFarm: () -> Unit,
    modifier: Modifier = Modifier
) {
    val currentUser by viewModel.effectiveUser.collectAsStateWithLifecycle()
    val currentFarm by viewModel.activeFarm.collectAsStateWithLifecycle()
    val allFarms by viewModel.userFarms.collectAsStateWithLifecycle()
    val currentTab by viewModel.currentTab.collectAsStateWithLifecycle()
    val syncStatus by viewModel.syncStatus.collectAsStateWithLifecycle()

    val workerPermissions by viewModel.currentWorkerPermissions.collectAsStateWithLifecycle()
    val farmMembers by viewModel.farmMembers.collectAsStateWithLifecycle()
    val allUsers by viewModel.allUsers.collectAsStateWithLifecycle()
    val allPlatformFarms by viewModel.allFarms.collectAsStateWithLifecycle()
    val auditLogs by viewModel.auditLogs.collectAsStateWithLifecycle()
    val totalPlatformBirds by viewModel.totalPlatformBirds.collectAsStateWithLifecycle()

    val batches by viewModel.batches.collectAsStateWithLifecycle()
    val breeds by viewModel.breeds.collectAsStateWithLifecycle()
    val mortalityRecords by viewModel.mortalityRecords.collectAsStateWithLifecycle()
    val totalBirds by viewModel.totalActiveBirds.collectAsStateWithLifecycle()
    val activeBatchesCount by viewModel.activeBatchesCount.collectAsStateWithLifecycle()
    val totalMortality by viewModel.totalMortalityCount.collectAsStateWithLifecycle()
    val feedItems by viewModel.feedItems.collectAsStateWithLifecycle()
    val vaccinations by viewModel.vaccinations.collectAsStateWithLifecycle()
    val eggCollections by viewModel.eggCollections.collectAsStateWithLifecycle()
    val transactions by viewModel.transactions.collectAsStateWithLifecycle()
    val notifications by viewModel.notifications.collectAsStateWithLifecycle()

    val archivedFarms by viewModel.archivedFarms.collectAsStateWithLifecycle()
    val enterprises by viewModel.enterprises.collectAsStateWithLifecycle()
    val selectedEnterprise by viewModel.selectedEnterprise.collectAsStateWithLifecycle()
    val livestockGroups by viewModel.livestockGroups.collectAsStateWithLifecycle()
    val cropCycles by viewModel.cropCycles.collectAsStateWithLifecycle()
    val allActiveEnterprises by viewModel.allActiveEnterprises.collectAsStateWithLifecycle()
    val allPlatformLivestock by viewModel.allPlatformLivestock.collectAsStateWithLifecycle()
    val allPlatformCrops by viewModel.allPlatformCrops.collectAsStateWithLifecycle()

    val firebaseUser by viewModel.firebaseUser.collectAsStateWithLifecycle()
    val syncQueueItems by viewModel.syncQueueItems.collectAsStateWithLifecycle()
    val syncConflicts by viewModel.syncConflicts.collectAsStateWithLifecycle()
    val syncCheckpoint by viewModel.syncCheckpoint.collectAsStateWithLifecycle()
    val unsyncedCount by viewModel.unsyncedCount.collectAsStateWithLifecycle()
    val isSyncing by viewModel.isSyncing.collectAsStateWithLifecycle()
    val syncMessage by viewModel.syncMessage.collectAsStateWithLifecycle()

    val userVmKey = "${currentUser?.id ?: "anon"}_${firebaseUser?.uid ?: "offline"}"
    val assistantViewModel: AssistantViewModel = viewModel(key = "assistant_$userVmKey")
    val financeViewModel: FinanceManagementViewModel = viewModel(key = "finance_$userVmKey")
    val opsModuleViewModel: OperationsModuleViewModel = viewModel(key = "ops_$userVmKey")
    val forecastState by assistantViewModel.forecastState.collectAsStateWithLifecycle()

    LaunchedEffect(currentFarm?.id) {
        financeViewModel.setFarmId(currentFarm?.id)
        opsModuleViewModel.setFarmId(currentFarm?.id)
    }

    val budgets by financeViewModel.budgets.collectAsStateWithLifecycle()
    val invoices by financeViewModel.invoices.collectAsStateWithLifecycle()
    val platformVm: PlatformViewModel = viewModel(key = "platform_$userVmKey")
    androidx.compose.runtime.LaunchedEffect(currentFarm?.id) { platformVm.setFarmId(currentFarm?.id) }
    val attendance by platformVm.attendance.collectAsStateWithLifecycle()
    val loans by platformVm.loans.collectAsStateWithLifecycle()
    val assets by platformVm.assets.collectAsStateWithLifecycle()
    val equipment by platformVm.equipment.collectAsStateWithLifecycle()
    val maintenance by platformVm.maintenance.collectAsStateWithLifecycle()
    val breeding by platformVm.breeding.collectAsStateWithLifecycle()
    val auditHistory by platformVm.audit.collectAsStateWithLifecycle()
    val notificationPrefs by platformVm.prefs.collectAsStateWithLifecycle()
    val platformActor = currentUser?.fullName ?: "Farm Owner"

    // Marketplace: shared across farms, so it is tied to the Google-signed-in Firebase user.
    val marketVm: com.example.market.MarketplaceViewModel = viewModel(key = "market_$userVmKey")
    val marketUser by viewModel.marketUser.collectAsStateWithLifecycle()
    val marketIdentity = remember(marketUser?.uid, marketUser?.isAnonymous, currentUser, currentFarm) {
        val mu = marketUser
        val farm = currentFarm
        if (mu == null || farm == null) null
        else com.example.market.MarketIdentity(
            uid = mu.uid,
            displayName = currentUser?.fullName ?: mu.displayName ?: "ShambaHub Farmer",
            farmId = farm.id, district = farm.district, location = farm.location, currency = farm.currency,
            contact = currentUser?.phoneNumber.orEmpty(),
            isGuest = mu.isAnonymous
        )
    }
    val marketContext = androidx.compose.ui.platform.LocalContext.current
    val marketRates = remember(marketContext) { com.example.market.PrefsRateStore(marketContext) }
    androidx.compose.runtime.LaunchedEffect(marketIdentity) { marketVm.setIdentity(marketIdentity) }
    val marketOrders by marketVm.orders.collectAsStateWithLifecycle()
    val marketEnquiries by marketVm.enquiries.collectAsStateWithLifecycle()
    val healthRecords by opsModuleViewModel.healthRecords.collectAsStateWithLifecycle()
    val farmTasks by opsModuleViewModel.farmTasks.collectAsStateWithLifecycle()
    val supplyItems by opsModuleViewModel.supplyItems.collectAsStateWithLifecycle()
    val customerAccounts by opsModuleViewModel.customerAccounts.collectAsStateWithLifecycle()

    val scopedTransactions = remember(transactions, selectedEnterprise) {
        val activeEnt = selectedEnterprise
        if (activeEnt == null) transactions
        else transactions.filter { it.enterpriseId == activeEnt.id }
    }

    val farmContext = remember(
        currentFarm,
        batches,
        feedItems,
        vaccinations,
        eggCollections,
        transactions,
        mortalityRecords,
        allFarms,
        enterprises,
        selectedEnterprise,
        livestockGroups,
        cropCycles,
        budgets,
        invoices,
        healthRecords,
        farmTasks,
        supplyItems
    ) {
        assistantViewModel.buildFarmContext(
            farm = currentFarm,
            batches = batches,
            feedItems = feedItems,
            vaccinations = vaccinations,
            eggCollections = eggCollections,
            transactions = scopedTransactions,
            mortalityRecords = mortalityRecords,
            allFarms = allFarms,
            enterprises = enterprises,
            selectedEnterprise = selectedEnterprise,
            livestockGroups = livestockGroups,
            cropCycles = cropCycles,
            budgets = budgets,
            invoices = invoices,
            healthRecords = healthRecords,
            farmTasks = farmTasks,
            supplyItems = supplyItems
        )
    }

    val canEditPlatform = currentUser?.role != UserRole.FARM_WORKER || (workerPermissions?.canManageSettings == true)
    val isOwnerLike = currentUser?.role == UserRole.FARMER || currentUser?.role == UserRole.ADMIN

    // Turn current records into notifications (deduplicated per condition per day), honouring preferences.
    androidx.compose.runtime.LaunchedEffect(currentFarm?.id, farmTasks, supplyItems, feedItems, vaccinations, healthRecords, invoices, loans, equipment, breeding, notificationPrefs) {
        val farmId = currentFarm?.id ?: return@LaunchedEffect
        platformVm.postAlerts(
            com.example.ui.notifications.AlertEngine.evaluate(
                farmId, notificationPrefs, System.currentTimeMillis(),
                farmTasks, supplyItems, feedItems, vaccinations, healthRecords, invoices, loans, equipment, breeding
            )
        )
    }

    // Marketplace orders and enquiries become in-app notifications (deduplicated by id).
    androidx.compose.runtime.LaunchedEffect(marketIdentity, marketOrders, marketEnquiries) {
        val me = marketIdentity ?: return@LaunchedEffect
        platformVm.postAlerts(com.example.market.MarketAlerts.build(me.farmId, me.uid, marketOrders, marketEnquiries, System.currentTimeMillis()))
    }

    var showNotificationsDialog by remember { mutableStateOf(false) }
    var showSyncQueueModal by remember { mutableStateOf(false) }

    val allModules = remember(currentUser?.role, workerPermissions) {
        com.example.ui.navigation.visibleModules(currentUser?.role, workerPermissions)
    }
    // Bottom bar shows quick-access modules; the drawer lists all 12.
    val quickTabs = remember(allModules) {
        listOf(MainTab.OVERVIEW, MainTab.LIVESTOCK, MainTab.OPERATIONS, MainTab.FINANCE, MainTab.INTELLIGENCE, MainTab.ADMIN)
            .filter { it in allModules }
    }
    val drawerState = androidx.compose.material3.rememberDrawerState(androidx.compose.material3.DrawerValue.Closed)
    val drawerScope = androidx.compose.runtime.rememberCoroutineScope()

    val isWorker = currentUser?.role == UserRole.FARM_WORKER
    val canAccessPoultry = !isWorker || (workerPermissions?.canManagePoultry ?: true)
    val canAccessOperations = !isWorker || (workerPermissions?.canRecordFeed ?: true)
    val canAccessFinance = !isWorker || (workerPermissions?.canViewFinance ?: false)

    BackHandler(enabled = currentTab != MainTab.OVERVIEW) {
        viewModel.selectTab(MainTab.OVERVIEW)
    }

    androidx.compose.material3.ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            androidx.compose.material3.ModalDrawerSheet {
                androidx.compose.foundation.Image(
                    painter = androidx.compose.ui.res.painterResource(id = com.example.R.drawable.shambahub_logo),
                    contentDescription = "ShambaHub",
                    contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                    modifier = Modifier
                        .padding(16.dp)
                        .size(96.dp)
                        .clip(androidx.compose.foundation.shape.CircleShape)
                )
                androidx.compose.foundation.rememberScrollState().let { sc ->
                    Column(Modifier.verticalScroll(sc)) {
                        allModules.forEach { tab ->
                            NavigationDrawerItem(
                                icon = { Icon(moduleIcon(tab, currentTab == tab), contentDescription = null) },
                                label = { Text(tab.title) },
                                selected = currentTab == tab,
                                onClick = {
                                    viewModel.selectTab(tab)
                                    drawerScope.launch { drawerState.close() }
                                },
                                modifier = Modifier
                                    .padding(NavigationDrawerItemDefaults.ItemPadding)
                                    .testTag("drawer_${tab.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        }
    ) {
    Scaffold(
        topBar = {
            ShambaTopAppBar(
                currentFarm = currentFarm,
                allFarms = allFarms,
                currentUser = currentUser,
                syncStatus = syncStatus,
                unreadNotificationsCount = notifications.count { !it.isRead } +
                    healthRecords.count { it.status == HealthRecordStatus.ACTIVE_TREATMENT } +
                    supplyItems.count { it.isLowStock },
                onSelectFarm = { farm -> viewModel.selectFarm(farm) },
                onAddNewFarm = onAddNewFarm,
                onOpenNotifications = { showNotificationsDialog = true },
                onOpenSettings = { viewModel.selectTab(MainTab.SETTINGS) },
                onOpenEnterprises = { viewModel.selectTab(MainTab.ENTERPRISES) },
                onOpenSyncQueue = { showSyncQueueModal = true },
                onOpenMenu = { drawerScope.launch { drawerState.open() } }
            )
        },
        bottomBar = {
            NavigationBar(
                containerColor = MaterialTheme.colorScheme.surface,
                tonalElevation = 4.dp,
                modifier = Modifier
                    .navigationBarsPadding()
                    .testTag("bottom_nav_bar")
            ) {
                quickTabs.forEach { tab ->
                    val isSelected = currentTab == tab
                    val icon: ImageVector = moduleIcon(tab, isSelected)

                    NavigationBarItem(
                        selected = isSelected,
                        onClick = { viewModel.selectTab(tab) },
                        icon = { Icon(icon, contentDescription = tab.title) },
                        label = { Text(tab.title) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = ShambaGreen800,
                            indicatorColor = MaterialTheme.colorScheme.primaryContainer
                        ),
                        modifier = Modifier.testTag("nav_tab_${legacyTag(tab)}")
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (currentTab) {
                MainTab.OVERVIEW -> DashboardScreen(
                    currentFarm = currentFarm,
                    currentUser = currentUser,
                    batches = batches,
                    totalBirds = totalBirds,
                    activeBatchesCount = activeBatchesCount,
                    totalMortality = totalMortality,
                    pendingVaccinesCount = vaccinations.count { !it.isCompleted },
                    todayEggsCount = eggCollections.sumOf { it.goodEggs },
                    onNavigateToPoultry = { viewModel.selectTab(MainTab.LIVESTOCK) },
                    onNavigateToOperations = { viewModel.selectTab(MainTab.OPERATIONS) },
                    onNavigateToFinance = { viewModel.selectTab(MainTab.FINANCE) },
                    onOpenAddBatchDialog = {
                        viewModel.triggerAddBatchFromDashboard = true
                        viewModel.selectTab(MainTab.LIVESTOCK)
                    },
                    onOpenRecordMortalityDialog = {
                        viewModel.triggerMortalityFromDashboard = true
                        viewModel.selectTab(MainTab.LIVESTOCK)
                    },
                    onNavigateToAssistant = { viewModel.selectTab(MainTab.INTELLIGENCE) },
                    enterprises = enterprises,
                    selectedEnterprise = selectedEnterprise,
                    livestockGroups = livestockGroups,
                    cropCycles = cropCycles,
                    transactions = transactions,
                    onSelectEnterprise = { id -> viewModel.selectEnterprise(id) },
                    onNavigateToEnterprises = { viewModel.selectTab(MainTab.ENTERPRISES) }
                )

                MainTab.ENTERPRISES -> EnterpriseManagementScreen(
                    currentFarm = currentFarm,
                    allAuthorizedFarms = allFarms,
                    archivedFarms = archivedFarms,
                    enterprises = enterprises,
                    allEnterprises = allActiveEnterprises,
                    selectedEnterprise = selectedEnterprise,
                    livestockGroups = livestockGroups,
                    cropCycles = cropCycles,
                    allPlatformLivestock = allPlatformLivestock,
                    allPlatformCrops = allPlatformCrops,
                    totalActiveBirds = totalBirds,
                    onSelectEnterprise = { id -> viewModel.selectEnterprise(id) },
                    onOpenEnterpriseDashboard = { id ->
                        viewModel.selectEnterprise(id)
                        viewModel.selectTab(MainTab.OVERVIEW)
                    },
                    onCreateEnterprise = { name, cat, desc, loc, mgr ->
                        viewModel.createEnterprise(name, cat, desc, loc, mgr)
                    },
                    onToggleEnterpriseStatus = { ent ->
                        val next = if (ent.status == EnterpriseStatus.ACTIVE) EnterpriseStatus.PAUSED else EnterpriseStatus.ACTIVE
                        viewModel.updateEnterprise(ent.copy(status = next))
                    },
                    onArchiveEnterprise = { ent -> viewModel.archiveEnterprise(ent) },
                    onEditFarm = { n, d, l, s, u, o, m, g, c ->
                        viewModel.editActiveFarm(n, d, l, s, u, o, m, g, c)
                    },
                    onSelectFarm = { farm -> viewModel.selectFarm(farm) },
                    onAddNewFarm = onAddNewFarm,
                    onRestoreFarm = { farm -> viewModel.restoreFarm(farm) },
                    onAddLivestockGroup = { entId, name, species, cat, count, breeding, house, weight, notes ->
                        viewModel.addLivestockGroup(entId, name, species, cat, count, breeding, house, weight, notes)
                    },
                    onLogLivestockUpdate = { group, offspring, lost, feedKg, note ->
                        viewModel.updateLivestockGroup(group, offspring, lost, feedKg, note)
                    },
                    onAddCropCycle = { entId, crop, variety, field, area, unit, fert, irr, notes ->
                        viewModel.addCropCycle(entId, crop, variety, field, area, unit, fert, irr, notes)
                    },
                    onUpdateCropCycle = { cycle, fert, irr, pest, harvest, status ->
                        viewModel.updateCropCycle(cycle, fert, irr, pest, harvest, status)
                    }
                )

                MainTab.LIVESTOCK -> if (!canAccessPoultry) {
                    Box(modifier = Modifier.padding(16.dp)) {
                        EmptyStateView(
                            title = "Poultry Access Restricted",
                            description = "Your farm owner has disabled Flock Management permissions for this worker account.",
                            icon = Icons.Default.Lock
                        )
                    }
                } else {
                    SubNav(listOf("Poultry", "Breeding & births")) { _, label ->
                        if (label == "Poultry") {
PoultryScreen(
                        currentFarm = currentFarm,
                        batches = batches,
                        breeds = breeds,
                        mortalityRecords = mortalityRecords,
                        onAddBatch = { name, breedId, breedName, type, qty, age, house, cost, supplier, notes ->
                            viewModel.addBatch(name, breedId, breedName, type, qty, age, house, cost, supplier, notes)
                        },
                        onRecordMortality = { batch, count, age, cause, symptoms, notes ->
                            viewModel.recordMortality(batch, count, age, cause, symptoms, notes)
                        },
                        onAddCustomBreed = { breed -> viewModel.addCustomBreed(breed) },
                        isAddBatchOpenInitially = viewModel.triggerAddBatchFromDashboard,
                        isRecordMortalityOpenInitially = viewModel.triggerMortalityFromDashboard,
                        onDialogDismissed = {
                            viewModel.triggerAddBatchFromDashboard = false
                            viewModel.triggerMortalityFromDashboard = false
                        }
                    )
                        } else {
                            BreedingScreen(breeding, canEditPlatform, platformActor, platformVm)
                        }
                    }
                }

                MainTab.OPERATIONS -> if (!canAccessOperations) {
                    Box(modifier = Modifier.padding(16.dp)) {
                        EmptyStateView(
                            title = "Operations Access Restricted",
                            description = "Your farm owner has disabled Feed & Health recording permissions for this worker account.",
                            icon = Icons.Default.Lock
                        )
                    }
                } else {
                    val opsActorName = currentUser?.fullName ?: "Farm Operator"
                    SubNav(listOf("Operations", "Equipment")) { _, label ->
                        if (label == "Operations") {
OperationsScreen(
                        currentFarm = currentFarm,
                        feedItems = feedItems,
                        vaccinations = vaccinations,
                        onAddOrRestockFeed = { type, kg, cost, existing ->
                            viewModel.addOrRestockFeed(type, kg, cost, existing)
                        },
                        onLogFeedConsumption = { item, kg ->
                            viewModel.logFeedConsumption(item, kg)
                        },
                        onToggleVaccination = { record ->
                            viewModel.toggleVaccination(record)
                        },
                        onAddVaccination = { timing, name, method ->
                            viewModel.addVaccination(timing, name, method)
                        },
                        enterprises = enterprises,
                        selectedEnterprise = selectedEnterprise,
                        healthRecords = healthRecords,
                        farmTasks = farmTasks,
                        supplyItems = supplyItems,
                        customerAccounts = customerAccounts,
                        invoices = invoices,
                        transactions = transactions,
                        onRecordHealthEvent = { entId, subject, type, condition, symptoms, med, dosage, vet, wd, costMinor, notes ->
                            currentFarm?.let { f ->
                                opsModuleViewModel.recordHealthEvent(
                                    f.id, entId, subject, type, condition, symptoms, med, dosage, vet, wd, costMinor, notes, opsActorName
                                )
                            }
                        },
                        onCycleHealthStatus = { record ->
                            opsModuleViewModel.cycleHealthStatus(record, opsActorName)
                        },
                        onCreateTask = { entId, title, desc, cat, prio, assignee, hours, daily ->
                            currentFarm?.let { f ->
                                opsModuleViewModel.createTask(
                                    f.id, entId, title, desc, cat, prio, assignee, hours, daily, opsActorName
                                )
                            }
                        },
                        onToggleTaskCompleted = { task ->
                            opsModuleViewModel.toggleTaskCompleted(task, opsActorName)
                        },
                        onDeleteTask = { task ->
                            opsModuleViewModel.deleteTask(task, opsActorName)
                        },
                        onAddOrRestockSupply = { entId, name, cat, qty, unit, reorder, costMinor, supplier, notes, existing ->
                            currentFarm?.let { f ->
                                opsModuleViewModel.addOrRestockSupply(
                                    f.id, entId, name, cat, qty, unit, reorder, costMinor, supplier, notes, existing, opsActorName
                                )
                            }
                        },
                        onLogSupplyUsage = { item, qty ->
                            opsModuleViewModel.logSupplyUsage(item, qty, opsActorName)
                        },
                        onSaveCustomerAccount = { existing, name, phone, type, location, notes ->
                            currentFarm?.let { f ->
                                opsModuleViewModel.saveCustomerAccount(
                                    f.id, existing, name, phone, type, location, notes, opsActorName
                                )
                            }
                        },
                        onDeleteCustomerAccount = { account ->
                            opsModuleViewModel.deleteCustomerAccount(account, opsActorName)
                        }
                    )
                        } else {
                            EquipmentScreen(equipment, maintenance, currentFarm?.currency ?: "UGX", canEditPlatform, platformActor, platformVm)
                        }
                    }
                }

                MainTab.FINANCE -> if (!canAccessFinance) {
                    Box(modifier = Modifier.padding(16.dp)) {
                        EmptyStateView(
                            title = "Finance Access Restricted",
                            description = "Financial records are restricted to the Farm Owner. Ask the farm owner to grant finance access in Settings.",
                            icon = Icons.Default.Lock
                        )
                    }
                } else {
                    val actorName = currentUser?.fullName ?: "Farm Owner"
                    SubNav(listOf("Finance", "Loans & assets")) { _, label ->
                        if (label == "Finance") {
FinanceScreen(
                        currentFarm = currentFarm,
                        enterprises = enterprises,
                        selectedEnterprise = selectedEnterprise,
                        batches = batches,
                        feedItems = feedItems,
                        mortalityRecords = mortalityRecords,
                        eggCollections = eggCollections,
                        transactions = scopedTransactions,
                        allFarmTransactions = transactions,
                        budgets = budgets,
                        invoices = invoices,
                        accounts = customerAccounts,
                        forecastState = forecastState,
                        onRequestAiForecast = {
                            assistantViewModel.generateForecast(
                                farmContext = farmContext,
                                currency = currentFarm?.currency ?: "UGX"
                            )
                        },
                        onRecordEggCollection = { batch, good, broken, spoiled, notes ->
                            viewModel.recordEggCollection(batch, good, broken, spoiled, notes)
                        },
                        onRecordSale = { isBirdSale, batch, qty, unitPriceMinor, customer, method, entId ->
                            viewModel.recordSale(isBirdSale, batch, qty, unitPriceMinor, customer, method, entId)
                        },
                        onRecordTransaction = { type, cat, desc, amtMinor, entId, method, counterparty ->
                            viewModel.recordTransaction(type, cat, desc, amtMinor, entId, method, counterparty)
                        },
                        onCreateBudget = { entId, cat, period, allocatedMinor, threshold, notes ->
                            currentFarm?.let { f ->
                                financeViewModel.createBudget(f.id, entId, cat, period, allocatedMinor, threshold, notes, actorName)
                            }
                        },
                        onDeleteBudget = { budget ->
                            financeViewModel.deleteBudget(budget, actorName)
                        },
                        onCreateInvoice = { entId, type, counterparty, phone, desc, totalMinor, dueDays, notes ->
                            currentFarm?.let { f ->
                                financeViewModel.createInvoice(f.id, entId, type, counterparty, phone, desc, totalMinor, dueDays, notes, actorName)
                            }
                        },
                        onRecordInvoicePayment = { invoice, paymentMinor, method ->
                            financeViewModel.recordInvoicePayment(invoice, paymentMinor, method, actorName)
                        }
                    )
                        } else {
                            LoansAssetsScreen(loans, assets, currentFarm?.currency ?: "UGX", canEditPlatform, actorName, platformVm)
                        }
                    }
                }

                MainTab.INTELLIGENCE -> AssistantScreen(
                    currentFarm = currentFarm,
                    farmContext = farmContext,
                    assistantViewModel = assistantViewModel
                )

                MainTab.ADMIN -> AdminScreen(
                    allUsers = allUsers,
                    allFarms = allPlatformFarms,
                    allBreeds = breeds,
                    totalPlatformBirds = totalPlatformBirds,
                    auditLogs = auditLogs,
                    currentAdminId = currentUser?.id,
                    onToggleUserActive = { user -> viewModel.toggleUserActive(user) }
                )

                MainTab.CROPS -> CropsScreen(
                    cropCycles = cropCycles,
                    onManageCrops = { viewModel.selectTab(MainTab.ENTERPRISES) }
                )

                MainTab.PLANNING -> PlanningScreen(
                    tasks = farmTasks,
                    onToggleTask = { t -> opsModuleViewModel.toggleTaskCompleted(t, currentUser?.fullName ?: "Farm Team") }
                )

                MainTab.PEOPLE -> SubNav(listOf("Staff & contacts", "Attendance")) { _, label ->
                    if (label == "Attendance") {
                        AttendanceScreen(farmMembers, attendance, platformVm.today(), canEditPlatform, platformActor, platformVm)
                    } else {
                        PeopleScreen(
                            members = farmMembers,
                            accounts = customerAccounts,
                            canSeeStaff = currentUser?.role != UserRole.FARM_WORKER
                        )
                    }
                }

                MainTab.NOTIFICATIONS -> SubNav(listOf("Inbox", "Preferences")) { _, label ->
                    if (label == "Inbox") {
                        NotificationsScreen(
                            notifications = notifications,
                            onMarkAllRead = { viewModel.markAllNotificationsRead() }
                        )
                    } else {
                        com.example.ui.notifications.NotificationPreferencesScreen(
                            farmId = currentFarm?.id ?: "",
                            prefs = notificationPrefs,
                            canEdit = isOwnerLike,
                            onSave = { platformVm.savePrefs(it, platformActor) }
                        )
                    }
                }

                MainTab.MARKETPLACE -> com.example.market.MarketplaceScreen(
                    vm = marketVm,
                    identity = marketIdentity,
                    recordedRefs = transactions.map { it.referenceCode }.filter { it.startsWith("MKT") }.toSet(),
                    farmCurrency = currentFarm?.currency ?: "UGX",
                    rateStore = marketRates,
                    onRecordInFinance = { o, amountMinor, note, asSale ->
                        val what = "${o.quantity} ${o.unit} ${o.listingTitle}"
                        viewModel.recordTransaction(
                            type = if (asSale) com.example.data.model.TransactionType.INCOME else com.example.data.model.TransactionType.EXPENSE,
                            category = if (asSale) "Marketplace sale" else "Marketplace purchase",
                            description = if (note.isBlank()) what else "$what ($note)",
                            amountMinor = amountMinor,
                            paymentMethod = o.paymentMethod.label,
                            counterpartyName = if (asSale) o.buyerName else o.sellerName,
                            referenceCode = if (asSale) com.example.market.saleReference(o.id) else com.example.market.purchaseReference(o.id)
                        )
                    },
                    onContinueAsGuest = { viewModel.continueAsMarketGuest { marketVm.notify(it) } },
                    onGoogleSignedIn = { fbUser -> viewModel.onGoogleCloudConnectedInSession(fbUser) }
                )

                MainTab.REPORTS -> com.example.ui.reports.ReportsScreen(
                    com.example.ui.reports.ReportData(
                        farm = currentFarm, enterprises = enterprises, transactions = scopedTransactions,
                        invoices = invoices, accounts = customerAccounts, batches = batches, mortality = mortalityRecords,
                        eggs = eggCollections, feed = feedItems, supplies = supplyItems, livestock = livestockGroups,
                        crops = cropCycles, attendance = attendance, loans = loans, assets = assets, equipment = equipment
                    )
                )

                MainTab.SETTINGS -> SubNav(if (isOwnerLike) listOf("Settings", "Team & sharing", "Roles & permissions", "Audit history") else listOf("Settings", "Team & sharing")) { _, label ->
                    when (label) {
                        "Roles & permissions" -> com.example.ui.settings.PermissionEditorScreen(farmMembers, isOwnerLike) { platformVm.updateMember(it, platformActor) }
                        "Team & sharing" -> com.example.ui.team.TeamScreen(currentFarm, firebaseUser, currentUser?.id)
                        "Audit history" -> com.example.ui.settings.AuditHistoryScreen(auditHistory)
                        else -> SettingsScreen(
                    currentFarm = currentFarm,
                    currentUser = currentUser,
                    farmMembers = farmMembers,
                    onUpdateFarmCurrency = { curr -> viewModel.updateFarmCurrency(curr) },
                    onVerifyEmail = { viewModel.verifyCurrentUserEmail() },
                    onChangePassword = { curr, next, cb -> viewModel.changePassword(curr, next, cb) },
                    onUpdateWorkerPermission = { member -> viewModel.updateWorkerPermission(member) },
                    onInviteWorker = { email, cb -> viewModel.inviteWorker(email, cb) },
                    onArchiveFarm = { farm -> viewModel.archiveFarm(farm) },
                    onLogout = { viewModel.logout() },
                    firebaseUser = firebaseUser,
                    unsyncedCount = unsyncedCount,
                    syncStatus = syncStatus,
                    onOpenSyncQueue = { showSyncQueueModal = true },
                    onGoogleCloudConnected = { fbUser -> viewModel.onGoogleCloudConnectedInSession(fbUser) },
                    onTriggerSyncNow = { viewModel.triggerCloudSync() },
                    onLogoutWithCredentialManager = { cm -> viewModel.logout(cm) }
                )
                    }
                }
            }
        }
    }

    } // ModalNavigationDrawer

    if (showSyncQueueModal) {
        SyncQueueModal(
            firebaseUser = firebaseUser,
            isOnline = viewModel.isDeviceOnline(),
            isSyncing = isSyncing,
            syncStatus = syncStatus,
            syncMessage = syncMessage,
            queueItems = syncQueueItems,
            conflicts = syncConflicts,
            checkpoint = syncCheckpoint,
            onDismiss = {
                viewModel.clearSyncMessage()
                showSyncQueueModal = false
            },
            onGoogleSignInSuccess = { fbUser -> viewModel.onGoogleCloudConnectedInSession(fbUser) },
            onSyncNow = { viewModel.triggerCloudSync() },
            onQueueAllLocal = { viewModel.queueAllLocalForSync() },
            onClearSynced = { viewModel.clearSyncedQueueHistory() },
            onResolveKeepLocal = { conflict -> viewModel.resolveConflictKeepLocal(conflict) },
            onResolveUseCloud = { conflict -> viewModel.resolveConflictUseCloud(conflict) },
            onDisconnectCloud = { cm -> viewModel.disconnectGoogleCloud(cm) }
        )
    }

    if (showNotificationsDialog) {
        val pendingVaccines = vaccinations.filter { !it.isCompleted }
        val lowFeed = feedItems.filter { it.currentStockKg < 100.0 }
        val activeHealthAlerts = healthRecords.filter { it.status == HealthRecordStatus.ACTIVE_TREATMENT }
        val pendingTaskAlerts = farmTasks.filter { !it.isCompleted }
        val lowSupplyAlerts = supplyItems.filter { it.isLowStock }
        AlertDialog(
            onDismissRequest = { showNotificationsDialog = false },
            title = { Text("Farm Alerts & Updates", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (activeHealthAlerts.isNotEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.errorContainer
                        ) {
                            Text(
                                text = "${activeHealthAlerts.size} active veterinary treatment(s): ${activeHealthAlerts.first().subjectLabel} (${activeHealthAlerts.first().conditionOrTreatment}).",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                    if (pendingTaskAlerts.isNotEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = "${pendingTaskAlerts.size} open farm task(s): Next is \"${pendingTaskAlerts.first().title}\" (${pendingTaskAlerts.first().assigneeName}).",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                    if (pendingVaccines.isNotEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = "${pendingVaccines.size} upcoming vaccination task(s): Next is ${pendingVaccines.first().vaccineName} (${pendingVaccines.first().timingLabel}).",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                    if (lowFeed.isNotEmpty() || lowSupplyAlerts.isNotEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer
                        ) {
                            val parts = buildList {
                                if (lowFeed.isNotEmpty()) add("Feed: ${lowFeed.joinToString { it.feedType }}")
                                if (lowSupplyAlerts.isNotEmpty()) add("Supplies: ${lowSupplyAlerts.joinToString { it.name }}")
                            }.joinToString(" • ")
                            Text(
                                text = "Low stock alert — $parts",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                    notifications.take(3).forEach { note ->
                        Column {
                            Text(note.title, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                            Text(note.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    if (activeHealthAlerts.isEmpty() && pendingTaskAlerts.isEmpty() && pendingVaccines.isEmpty() && lowFeed.isEmpty() && lowSupplyAlerts.isEmpty() && notifications.isEmpty()) {
                        Text("All farm tasks and stock levels look healthy!", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showNotificationsDialog = false }) { Text("Close") }
            }
        )
    }
}

private fun moduleIcon(tab: MainTab, selected: Boolean): ImageVector = when (tab) {
    MainTab.OVERVIEW -> if (selected) Icons.Filled.Dashboard else Icons.Outlined.Dashboard
    MainTab.CROPS -> if (selected) Icons.Filled.Grass else Icons.Outlined.Grass
    MainTab.LIVESTOCK -> if (selected) Icons.Filled.Pets else Icons.Outlined.Pets
    MainTab.OPERATIONS -> if (selected) Icons.Filled.Agriculture else Icons.Outlined.Agriculture
    MainTab.FINANCE -> if (selected) Icons.Filled.MonetizationOn else Icons.Outlined.MonetizationOn
    MainTab.PEOPLE -> if (selected) Icons.Filled.People else Icons.Outlined.People
    MainTab.MARKETPLACE -> if (selected) Icons.Filled.Storefront else Icons.Outlined.Storefront
    MainTab.PLANNING -> if (selected) Icons.Filled.EventNote else Icons.Outlined.EventNote
    MainTab.INTELLIGENCE -> if (selected) Icons.Filled.AutoAwesome else Icons.Outlined.AutoAwesome
    MainTab.REPORTS -> if (selected) Icons.Filled.BarChart else Icons.Outlined.BarChart
    MainTab.NOTIFICATIONS -> if (selected) Icons.Filled.Notifications else Icons.Outlined.Notifications
    MainTab.SETTINGS -> if (selected) Icons.Filled.Settings else Icons.Outlined.Settings
    MainTab.ENTERPRISES -> if (selected) Icons.Filled.Category else Icons.Outlined.Category
    MainTab.ADMIN -> if (selected) Icons.Filled.AdminPanelSettings else Icons.Outlined.AdminPanelSettings
}

/** Stable test/automation tags that predate the 12-module rename. */
private fun legacyTag(tab: MainTab): String = when (tab) {
    MainTab.OVERVIEW -> "dashboard"
    MainTab.LIVESTOCK -> "poultry"
    MainTab.INTELLIGENCE -> "assistant"
    else -> tab.name.lowercase()
}
