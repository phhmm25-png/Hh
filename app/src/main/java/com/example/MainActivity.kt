package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.backup.BackupExportManager
import com.example.data.firebase.NetworkMonitor
import com.example.data.firebase.configureAppCheck
import com.example.data.local.SubscriberEntity
import com.example.data.repository.ReportType
import com.example.data.repository.SupraRepository
import com.example.ui.SupraViewModel
import com.example.ui.components.OperatorSwitcherDialog
import com.example.ui.components.PlansManagerDialog
import com.example.ui.components.StaffManagerDialog
import com.example.ui.components.StationLogoBadge
import com.example.ui.components.SubscriberFormDialog
import com.example.ui.screens.BackupAccountScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.FinanceScreen
import com.example.ui.screens.SmartAssistantScreen
import com.example.ui.screens.StationMaintenanceScreen
import com.example.ui.screens.StationSettingsScreen
import com.example.ui.screens.SubscribersScreen
import com.example.ui.theme.SupraTheme
import kotlinx.coroutines.launch

const val ROUTE_STATION_MAINTENANCE = "station_maintenance"
const val ROUTE_STATION_SETTINGS = "station_settings"
const val ROUTE_SMART_ASSISTANT = "smart_assistant"

enum class SupraRoute(
    val route: String,
    val title: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    Dashboard("dashboard", "الرئيسية", Icons.Rounded.Dashboard, Icons.Outlined.Dashboard),
    Subscribers("subscribers", "المشتركون", Icons.Rounded.People, Icons.Outlined.People),
    Finance("finance", "المالية", Icons.Rounded.AccountBalanceWallet, Icons.Outlined.AccountBalanceWallet),
    BackupAccount("backup_account", "النسخ والحساب", Icons.Rounded.Backup, Icons.Outlined.Backup)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                SupraTheme {
                    SupraApp()
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SupraApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val viewModel: SupraViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                SupraViewModel(
                    repository = SupraRepository(app),
                    networkMonitor = NetworkMonitor(app)
                )
            }
        }
    )

    val settings by viewModel.stationSettings.collectAsStateWithLifecycle()
    val metrics by viewModel.dashboardMetrics.collectAsStateWithLifecycle()
    val authUiState by viewModel.authUiState.collectAsStateWithLifecycle()
    val allPlans by viewModel.allPlans.collectAsStateWithLifecycle()
    val allStaff by viewModel.allStaff.collectAsStateWithLifecycle()
    val activeOperator by viewModel.activeOperator.collectAsStateWithLifecycle()

    val allSubscribers by viewModel.allSubscribers.collectAsStateWithLifecycle()
    val filteredSubscribers by viewModel.filteredSubscribers.collectAsStateWithLifecycle()
    val subscriberQuery by viewModel.subscriberQuery.collectAsStateWithLifecycle()
    val subscriberFilter by viewModel.subscriberFilter.collectAsStateWithLifecycle()
    val subscriberZoneFilter by viewModel.subscriberZoneFilter.collectAsStateWithLifecycle()
    val availableZones by viewModel.availableZones.collectAsStateWithLifecycle()
    val subscriberSort by viewModel.subscriberSort.collectAsStateWithLifecycle()

    val allStationOperations by viewModel.allStationOperations.collectAsStateWithLifecycle()
    val maintenanceSummary by viewModel.maintenanceSummary.collectAsStateWithLifecycle()
    val dailyBriefing by viewModel.dailyBriefing.collectAsStateWithLifecycle()
    val aiSummaryState by viewModel.aiSummaryState.collectAsStateWithLifecycle()
    val aiChatMessages by viewModel.aiChatMessages.collectAsStateWithLifecycle()
    val isAiChatBusy by viewModel.isAiChatBusy.collectAsStateWithLifecycle()
    val aiChatError by viewModel.aiChatError.collectAsStateWithLifecycle()

    val allFinanceEntries by viewModel.allFinanceEntries.collectAsStateWithLifecycle()
    val allPayments by viewModel.allPayments.collectAsStateWithLifecycle()
    val selectedFinanceMonth by viewModel.selectedFinanceMonth.collectAsStateWithLifecycle()
    val selectedFinanceYear by viewModel.selectedFinanceYear.collectAsStateWithLifecycle()

    val pendingRestore by viewModel.pendingBackupRestore.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: SupraRoute.Dashboard.route

    // Silent startup sign-in check (non-blocking; app works 100% offline regardless)
    LaunchedEffect(Unit) {
        viewModel.attemptSilentSignInOnStartup(context)
    }

    LaunchedEffect(Unit) {
        viewModel.snackbarMessages.collect { msg ->
            snackbarHostState.showSnackbar(
                message = msg,
                duration = SnackbarDuration.Short
            )
        }
    }

    // SAF Launchers for Device Backup & CSV Reports
    var pendingCsvReportType by remember { mutableStateOf(ReportType.SUBSCRIBERS) }

    val exportJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) viewModel.exportBackupToUri(context, uri)
    }

    val importJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.loadBackupForPreview(context, uri)
    }

    val exportCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) viewModel.exportCsvToUri(context, uri, pendingCsvReportType)
    }

    val exportPdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri != null) {
            viewModel.exportMonthlyFinancePdfToUri(context, uri, selectedFinanceMonth, selectedFinanceYear)
        }
    }

    // Shared Modal Dialog States
    var subscriberFormTarget by remember { mutableStateOf<Pair<Boolean, SubscriberEntity?>>(false to null) }
    var suggestedTankNum by remember { mutableStateOf(1) }
    var showPlansDialog by remember { mutableStateOf(false) }
    var showStaffDialog by remember { mutableStateOf(false) }
    var showOperatorSwitcher by remember { mutableStateOf(false) }

    fun navigateToTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        titleContentColor = MaterialTheme.colorScheme.onSurface
                    ),
                    navigationIcon = {
                        if (currentRoute == ROUTE_STATION_MAINTENANCE ||
                            currentRoute == ROUTE_STATION_SETTINGS ||
                            currentRoute == ROUTE_SMART_ASSISTANT
                        ) {
                            IconButton(
                                onClick = { navController.popBackStack() },
                                modifier = Modifier.testTag("topbar_back_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = "رجوع"
                                )
                            }
                        }
                    },
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Start
                        ) {
                            when (currentRoute) {
                                ROUTE_STATION_MAINTENANCE -> Icon(
                                    imageVector = Icons.Rounded.Build,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                ROUTE_STATION_SETTINGS -> Icon(
                                    imageVector = Icons.Rounded.Settings,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                ROUTE_SMART_ASSISTANT -> Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                else -> StationLogoBadge(
                                    logoPath = settings.stationLogoPath,
                                    fallbackHeroPath = settings.stationHeroPath,
                                    stationName = settings.stationName,
                                    size = 34.dp,
                                    cornerRadius = 9.dp,
                                    modifier = Modifier.testTag("topbar_station_logo")
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = when (currentRoute) {
                                    ROUTE_STATION_MAINTENANCE -> "صيانة المحطة والفلاتر"
                                    ROUTE_STATION_SETTINGS -> "إعدادات المحطة والباقات"
                                    ROUTE_SMART_ASSISTANT -> "المساعد والتنبيهات الذكية"
                                    else -> "سوبرا • ${settings.stationName}"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    },
                    actions = {
                        if (currentRoute != ROUTE_SMART_ASSISTANT) {
                            val totalAlerts = dailyBriefing.urgentCount + dailyBriefing.warningCount
                            IconButton(
                                onClick = {
                                    navController.navigate(ROUTE_SMART_ASSISTANT) {
                                        launchSingleTop = true
                                    }
                                },
                                modifier = Modifier.testTag("topbar_ai_assistant_button")
                            ) {
                                if (totalAlerts > 0) {
                                    BadgedBox(
                                        badge = {
                                            Badge {
                                                Text("$totalAlerts")
                                            }
                                        }
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.AutoAwesome,
                                            contentDescription = "المساعد والتنبيهات الذكية",
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.AutoAwesome,
                                        contentDescription = "المساعد والتنبيهات الذكية",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                        if (currentRoute != ROUTE_STATION_MAINTENANCE) {
                            IconButton(
                                onClick = {
                                    navController.navigate(ROUTE_STATION_MAINTENANCE) {
                                        launchSingleTop = true
                                    }
                                },
                                modifier = Modifier.testTag("topbar_maintenance_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Build,
                                    contentDescription = "صيانة المحطة والفلاتر والغسيل الكيميائي وفحص TDS",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        if (currentRoute != ROUTE_STATION_SETTINGS) {
                            IconButton(
                                onClick = {
                                    navController.navigate(ROUTE_STATION_SETTINGS) {
                                        launchSingleTop = true
                                    }
                                },
                                modifier = Modifier.testTag("topbar_settings_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Settings,
                                    contentDescription = "إعدادات المحطة والباقات",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        IconButton(
                            onClick = { showOperatorSwitcher = true },
                            modifier = Modifier.testTag("topbar_operator_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AdminPanelSettings,
                                contentDescription = "تبديل المشغل (${activeOperator.displayName})",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                )
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(windowInsets = WindowInsets.navigationBars) {
                        SupraRoute.entries.forEach { item ->
                            val selected = currentRoute == item.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateToTab(item.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = item.title
                                    )
                                },
                                label = {
                                    Text(
                                        text = item.title,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                modifier = Modifier.testTag("nav_${item.route}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail {
                        SupraRoute.entries.forEach { item ->
                            val selected = currentRoute == item.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateToTab(item.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = item.title
                                    )
                                },
                                label = { Text(item.title, maxLines = 1) },
                                modifier = Modifier.testTag("rail_${item.route}")
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f)) {
                    NavHost(
                        navController = navController,
                        startDestination = SupraRoute.Dashboard.route
                    ) {
                        composable(SupraRoute.Dashboard.route) {
                            DashboardScreen(
                                settings = settings,
                                metrics = metrics,
                                authUiState = authUiState,
                                activeOperator = activeOperator,
                                maintenanceSummary = maintenanceSummary,
                                dailyBriefing = dailyBriefing,
                                plansCount = allPlans.size,
                                staffCount = allStaff.size,
                                onAddSubscriberClick = {
                                    scope.launch {
                                        suggestedTankNum = viewModel.getNextSuggestedTankNumber()
                                        subscriberFormTarget = true to null
                                    }
                                },
                                onOpenSmartAssistantClick = {
                                    navController.navigate(ROUTE_SMART_ASSISTANT) {
                                        launchSingleTop = true
                                    }
                                },
                                onOpenMaintenanceClick = {
                                    navController.navigate(ROUTE_STATION_MAINTENANCE) {
                                        launchSingleTop = true
                                    }
                                },
                                onOpenPlansClick = { showPlansDialog = true },
                                onOpenStaffClick = { showStaffDialog = true },
                                onSwitchOperatorClick = { showOperatorSwitcher = true },
                                onNavigateToSubscribers = { navigateToTab(SupraRoute.Subscribers.route) },
                                onNavigateToBackupAccount = { navigateToTab(SupraRoute.BackupAccount.route) }
                            )
                        }

                        composable(SupraRoute.Subscribers.route) {
                            SubscribersScreen(
                                subscribers = filteredSubscribers,
                                totalCount = allSubscribers.size,
                                query = subscriberQuery,
                                selectedFilter = subscriberFilter,
                                selectedZone = subscriberZoneFilter,
                                availableZones = availableZones,
                                selectedSort = subscriberSort,
                                settings = settings,
                                activeOperator = activeOperator,
                                onQueryChange = viewModel::setSubscriberQuery,
                                onFilterChange = viewModel::setSubscriberFilter,
                                onZoneChange = viewModel::setSubscriberZoneFilter,
                                onSortChange = viewModel::setSubscriberSort,
                                onAddClick = {
                                    scope.launch {
                                        suggestedTankNum = viewModel.getNextSuggestedTankNumber()
                                        subscriberFormTarget = true to null
                                    }
                                },
                                onOpenPlansClick = { showPlansDialog = true },
                                onEditSubscriber = { sub ->
                                    subscriberFormTarget = true to sub
                                },
                                onDeleteSubscriber = viewModel::deleteSubscriber,
                                onUpdateSubscription = viewModel::renewOrUpdateSubscription,
                                onMessage = viewModel::emitMessage,
                                observeSupplyFor = viewModel::observeSupplyForSubscriber
                            )
                        }

                        composable(SupraRoute.Finance.route) {
                            FinanceScreen(
                                financeEntries = allFinanceEntries,
                                legacyPayments = allPayments,
                                subscribers = allSubscribers,
                                selectedMonth = selectedFinanceMonth,
                                selectedYear = selectedFinanceYear,
                                settings = settings,
                                activeOperator = activeOperator,
                                onSelectMonth = viewModel::setFinanceMonth,
                                onSelectYear = viewModel::setFinanceYear,
                                onSaveEntry = viewModel::saveFinanceEntry,
                                onToggleDebtSettled = viewModel::toggleDebtSettled,
                                onDeleteEntry = viewModel::deleteFinanceEntry,
                                onAddFirstSubscriberClick = {
                                    scope.launch {
                                        suggestedTankNum = viewModel.getNextSuggestedTankNumber()
                                        subscriberFormTarget = true to null
                                    }
                                },
                                onSavePdfClick = {
                                    val paddedMonth = selectedFinanceMonth.toString().padStart(2, '0')
                                    exportPdfLauncher.launch("supra_finance_${selectedFinanceYear}_${paddedMonth}.pdf")
                                },
                                onSharePdfClick = {
                                    viewModel.shareMonthlyFinancePdf(context, selectedFinanceMonth, selectedFinanceYear)
                                }
                            )
                        }

                        composable(SupraRoute.BackupAccount.route) {
                            BackupAccountScreen(
                                settings = settings,
                                metrics = metrics,
                                authUiState = authUiState,
                                activeOperator = activeOperator,
                                plansCount = allPlans.size,
                                staffCount = allStaff.size,
                                pendingRestore = pendingRestore,
                                onGoogleSignInClick = { activity -> viewModel.signInWithGoogle(activity) },
                                onSignOutClick = { viewModel.signOut(context) },
                                onToggleAutoSync = viewModel::setAutoSyncEnabled,
                                onSyncToCloudClick = viewModel::syncToCloud,
                                onRestoreFromCloudClick = viewModel::restoreFromCloud,
                                onOpenPlansClick = { showPlansDialog = true },
                                onOpenStaffClick = { showStaffDialog = true },
                                onSwitchOperatorClick = { showOperatorSwitcher = true },
                                onExportJsonBackupClick = {
                                    exportJsonLauncher.launch(
                                        BackupExportManager.buildTimestampedFilename("supra_backup", "json")
                                    )
                                },
                                onShareJsonBackupClick = { viewModel.shareFullBackup(context) },
                                onImportJsonBackupClick = {
                                    importJsonLauncher.launch(arrayOf("application/json", "*/*"))
                                },
                                onConfirmRestoreBackup = viewModel::confirmBackupRestore,
                                onDismissRestoreBackup = viewModel::dismissBackupRestorePreview,
                                onExportCsvClick = { reportType ->
                                    pendingCsvReportType = reportType
                                    exportCsvLauncher.launch(
                                        BackupExportManager.buildTimestampedFilename(reportType.filePrefix, "csv")
                                    )
                                },
                                onShareCsvClick = { reportType ->
                                    viewModel.shareCsvReport(context, reportType)
                                },
                                onOpenStationSettingsClick = {
                                    navController.navigate(ROUTE_STATION_SETTINGS) {
                                        launchSingleTop = true
                                    }
                                }
                            )
                        }

                        composable(ROUTE_STATION_MAINTENANCE) {
                            StationMaintenanceScreen(
                                operations = allStationOperations,
                                summary = maintenanceSummary,
                                activeOperator = activeOperator,
                                onRecordFilterChange = viewModel::recordFilterChange,
                                onRecordChemicalWash = viewModel::recordChemicalWash,
                                onRecordTdsCheck = viewModel::recordTdsCheck,
                                onRecordStationMaintenance = viewModel::recordStationMaintenance,
                                onDeleteOperation = viewModel::deleteStationOperation,
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable(ROUTE_STATION_SETTINGS) {
                            StationSettingsScreen(
                                settings = settings,
                                plans = allPlans,
                                staffCount = allStaff.size,
                                activeOperator = activeOperator,
                                onSaveStationSettings = viewModel::updateStationSettings,
                                onUpdateBranding = viewModel::updateStationBranding,
                                onSelectDefaultPlan = viewModel::selectDefaultPlan,
                                onSavePlan = viewModel::savePlan,
                                onDeletePlan = viewModel::deletePlan,
                                onOpenStaffManager = { showStaffDialog = true },
                                onOpenMaintenance = {
                                    navController.navigate(ROUTE_STATION_MAINTENANCE) {
                                        launchSingleTop = true
                                    }
                                },
                                onOpenBackupAndReports = {
                                    navigateToTab(SupraRoute.BackupAccount.route)
                                },
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable(ROUTE_SMART_ASSISTANT) {
                            SmartAssistantScreen(
                                briefing = dailyBriefing,
                                aiSummaryState = aiSummaryState,
                                chatMessages = aiChatMessages,
                                isChatBusy = isAiChatBusy,
                                chatError = aiChatError,
                                onGenerateAiSummary = viewModel::generateAiDailySummary,
                                onAskQuestion = viewModel::askSmartAssistant,
                                onClearChat = viewModel::clearAiChat,
                                onNavigateToSubscribers = { navigateToTab(SupraRoute.Subscribers.route) },
                                onNavigateToMaintenance = {
                                    navController.navigate(ROUTE_STATION_MAINTENANCE) {
                                        launchSingleTop = true
                                    }
                                },
                                onBack = { navController.popBackStack() }
                            )
                        }
                    }
                }
            }
        }
    }

    // Modals
    if (subscriberFormTarget.first) {
        SubscriberFormDialog(
            initial = subscriberFormTarget.second,
            suggestedTankNumber = suggestedTankNum,
            defaults = settings,
            plans = allPlans,
            onDismiss = { subscriberFormTarget = false to null },
            onSave = { existingId, tankNumber, fullName, phone, zone, capacity, isExternalTank, monthlyFee, balanceDue, intervalDays, active, notes, photoPath, locationAddress, latitude, longitude, planId, planName ->
                viewModel.saveSubscriber(
                    existingId = existingId,
                    tankNumber = tankNumber,
                    fullName = fullName,
                    phone = phone,
                    zone = zone,
                    tankCapacityLiters = capacity,
                    isExternalTank = isExternalTank,
                    monthlyFee = monthlyFee,
                    currentBalanceDue = balanceDue,
                    supplyIntervalDays = intervalDays,
                    nextSupplyEpochMillis = subscriberFormTarget.second?.nextSupplyEpochMillis,
                    active = active,
                    notes = notes,
                    photoPath = photoPath,
                    locationAddress = locationAddress,
                    latitude = latitude,
                    longitude = longitude,
                    planId = planId,
                    planNameSnapshot = planName
                )
                subscriberFormTarget = false to null
            }
        )
    }

    if (showPlansDialog) {
        PlansManagerDialog(
            plans = allPlans,
            settings = settings,
            canEdit = activeOperator.canManageSubscribers,
            canDelete = activeOperator.canDeleteRecords,
            onDismiss = { showPlansDialog = false },
            onSavePlan = viewModel::savePlan,
            onDeletePlan = viewModel::deletePlan
        )
    }

    if (showStaffDialog) {
        StaffManagerDialog(
            staffList = allStaff,
            activeOperator = activeOperator,
            onDismiss = { showStaffDialog = false },
            onSaveStaff = viewModel::saveStaffMember,
            onToggleActive = viewModel::toggleStaffActive,
            onDeleteStaff = viewModel::deleteStaffMember
        )
    }

    if (showOperatorSwitcher) {
        OperatorSwitcherDialog(
            staffList = allStaff,
            activeOperator = activeOperator,
            onDismiss = { showOperatorSwitcher = false },
            onSelectOperator = viewModel::switchActiveOperator
        )
    }
}
