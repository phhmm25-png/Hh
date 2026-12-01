package com.example.ui

import android.app.Activity
import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.backup.MonthlyFinancePdfPayload
import com.example.data.backup.ParsedBackupPayload
import com.example.data.firebase.AiAssistantMessage
import com.example.data.firebase.CloudSyncSummary
import com.example.data.firebase.GoogleAuthHelper
import com.example.data.firebase.NetworkMonitor
import com.example.data.firebase.StationAiAssistantRepository
import com.example.data.local.CachedGoogleSession
import com.example.data.local.DebtDirection
import com.example.data.local.FinanceEntryEntity
import com.example.data.local.FinanceEntryType
import com.example.data.local.PaymentEntity
import com.example.data.local.StaffMemberEntity
import com.example.data.local.StationOperationEntity
import com.example.data.local.StationOperationType
import com.example.data.local.StationSettings
import com.example.data.local.SubscriberEntity
import com.example.data.local.SubscriptionPlanEntity
import com.example.data.local.SupplyRecordEntity
import com.example.data.local.SupplyStatus
import com.example.data.repository.ReportType
import com.example.data.repository.SupraRepository
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import java.util.Calendar

enum class SubscriberFilter(val label: String) {
    ALL("الكل"),
    ACTIVE("النشطون"),
    INACTIVE("متوقف")
}

enum class SubscriberSort(val label: String) {
    TANK_ASC("رقم الخزان"),
    NAME_ASC("الاسم"),
    SUPPLY_ASC("الأقرب للانتهاء")
}

enum class ScheduleTab(val label: String) {
    DUE_NOW("مستحق اليوم والمتأخر"),
    UPCOMING("مجدول قريباً"),
    COMPLETED("السجل المكتمل")
}

data class DashboardMetrics(
    val totalSubscribers: Int = 0,
    val activeSubscribers: Int = 0,
    val dueTodayOrOverdueCount: Int = 0,
    val totalDebtDue: Double = 0.0,
    val collectedThisMonth: Double = 0.0,
    val collectedToday: Double = 0.0,
    val completedSuppliesToday: Int = 0
)

data class AuthUiState(
    val firebaseUser: FirebaseUser? = Firebase.auth.currentUser,
    val cachedSession: CachedGoogleSession = CachedGoogleSession(),
    val isSigningIn: Boolean = false,
    val isCloudBusy: Boolean = false,
    val isOnline: Boolean = false,
    val cloudMeta: CloudSyncSummary? = null,
    val lastSyncError: String? = null
)

data class ActiveOperatorState(
    val activeStaff: StaffMemberEntity? = null,
    val displayName: String = "المدير (صلاحيات كاملة)",
    val roleTitle: String = "إدارة عامة",
    val isFullManager: Boolean = true,
    val canManageSubscribers: Boolean = true,
    val canRecordPayments: Boolean = true,
    val canExecuteSupply: Boolean = true,
    val canViewReportsBackup: Boolean = true,
    val canDeleteRecords: Boolean = true,
    val canEditSettingsAndStaff: Boolean = true
)

data class StationMaintenanceSummary(
    val latestFilterChange: StationOperationEntity? = null,
    val latestChemicalWash: StationOperationEntity? = null,
    val latestTdsCheck: StationOperationEntity? = null,
    val latestMaintenance: StationOperationEntity? = null
)

sealed interface AiSummaryUiState {
    data object Idle : AiSummaryUiState
    data object Loading : AiSummaryUiState
    data class Streaming(val text: String) : AiSummaryUiState
    data class Success(val text: String) : AiSummaryUiState
    data class Error(val message: String) : AiSummaryUiState
}

class SupraViewModel(
    private val repository: SupraRepository,
    private val networkMonitor: NetworkMonitor? = null,
    private val aiAssistantRepository: StationAiAssistantRepository = StationAiAssistantRepository()
) : ViewModel() {

    private val _snackbarMessages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val snackbarMessages = _snackbarMessages.asSharedFlow()

    val stationSettings: StateFlow<StationSettings> = repository.stationSettings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), StationSettings())

    val allSubscribers: StateFlow<List<SubscriberEntity>> = repository.allSubscribers
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allPayments: StateFlow<List<PaymentEntity>> = repository.allPayments
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allSupplyRecords: StateFlow<List<SupplyRecordEntity>> = repository.allSupplyRecords
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allPlans: StateFlow<List<SubscriptionPlanEntity>> = repository.allPlans
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allStaff: StateFlow<List<StaffMemberEntity>> = repository.allStaff
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allStationOperations: StateFlow<List<StationOperationEntity>> = repository.allStationOperations
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allFinanceEntries: StateFlow<List<FinanceEntryEntity>> = repository.allFinanceEntries
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _selectedFinanceMonth = MutableStateFlow(Calendar.getInstance().get(Calendar.MONTH) + 1)
    val selectedFinanceMonth: StateFlow<Int> = _selectedFinanceMonth.asStateFlow()

    private val _selectedFinanceYear = MutableStateFlow(Calendar.getInstance().get(Calendar.YEAR))
    val selectedFinanceYear: StateFlow<Int> = _selectedFinanceYear.asStateFlow()

    val maintenanceSummary: StateFlow<StationMaintenanceSummary> = allStationOperations
        .map { list ->
            StationMaintenanceSummary(
                latestFilterChange = list.firstOrNull { it.operationType == StationOperationType.FILTER_CHANGE.name },
                latestChemicalWash = list.firstOrNull { it.operationType == StationOperationType.CHEMICAL_WASH.name },
                latestTdsCheck = list.firstOrNull { it.operationType == StationOperationType.TDS_CHECK.name },
                latestMaintenance = list.firstOrNull { it.operationType == StationOperationType.STATION_MAINTENANCE.name }
            )
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), StationMaintenanceSummary())

    val dailyBriefing: StateFlow<OfflineDailyBriefing> = combine(
        allSubscribers,
        allStationOperations,
        allSupplyRecords,
        maintenanceSummary,
        stationSettings
    ) { subs, ops, records, maintSummary, settings ->
        SmartStationAdvisor.analyze(
            subscribers = subs,
            operations = ops,
            supplyRecords = records,
            maintenanceSummary = maintSummary,
            settings = settings
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        SmartStationAdvisor.analyze(
            subscribers = emptyList(),
            operations = emptyList(),
            supplyRecords = emptyList(),
            maintenanceSummary = StationMaintenanceSummary(),
            settings = StationSettings()
        )
    )

    private val _aiSummaryState = MutableStateFlow<AiSummaryUiState>(AiSummaryUiState.Idle)
    val aiSummaryState: StateFlow<AiSummaryUiState> = _aiSummaryState.asStateFlow()

    private val _aiChatMessages = MutableStateFlow<List<AiAssistantMessage>>(emptyList())
    val aiChatMessages: StateFlow<List<AiAssistantMessage>> = _aiChatMessages.asStateFlow()

    private val _isAiChatBusy = MutableStateFlow(false)
    val isAiChatBusy: StateFlow<Boolean> = _isAiChatBusy.asStateFlow()

    private val _aiChatError = MutableStateFlow<String?>(null)
    val aiChatError: StateFlow<String?> = _aiChatError.asStateFlow()

    val activeOperator: StateFlow<ActiveOperatorState> = combine(
        stationSettings,
        allStaff
    ) { settings, staffList ->
        val selected = if (settings.activeStaffId == 0L) null
        else staffList.firstOrNull { it.id == settings.activeStaffId && it.active }

        if (selected == null || selected.isManager) {
            ActiveOperatorState(
                activeStaff = selected,
                displayName = selected?.fullName ?: "المدير (صلاحيات كاملة)",
                roleTitle = selected?.roleTitle ?: "إدارة عامة",
                isFullManager = true,
                canManageSubscribers = true,
                canRecordPayments = true,
                canExecuteSupply = true,
                canViewReportsBackup = true,
                canDeleteRecords = true,
                canEditSettingsAndStaff = true
            )
        } else {
            ActiveOperatorState(
                activeStaff = selected,
                displayName = selected.fullName,
                roleTitle = selected.roleTitle,
                isFullManager = false,
                canManageSubscribers = selected.canManageSubscribers,
                canRecordPayments = selected.canRecordPayments,
                canExecuteSupply = selected.canExecuteSupply,
                canViewReportsBackup = selected.canViewReportsBackup,
                canDeleteRecords = selected.canDeleteRecords,
                canEditSettingsAndStaff = selected.canEditSettingsAndStaff
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ActiveOperatorState())

    // Search & Filter states
    private val _subscriberQuery = MutableStateFlow("")
    val subscriberQuery = _subscriberQuery.asStateFlow()

    private val _subscriberFilter = MutableStateFlow(SubscriberFilter.ALL)
    val subscriberFilter = _subscriberFilter.asStateFlow()

    private val _subscriberZoneFilter = MutableStateFlow("الكل")
    val subscriberZoneFilter = _subscriberZoneFilter.asStateFlow()

    private val _subscriberSort = MutableStateFlow(SubscriberSort.TANK_ASC)
    val subscriberSort = _subscriberSort.asStateFlow()

    private val _scheduleTab = MutableStateFlow(ScheduleTab.DUE_NOW)
    val scheduleTab = _scheduleTab.asStateFlow()

    private val _scheduleZoneFilter = MutableStateFlow("الكل")
    val scheduleZoneFilter = _scheduleZoneFilter.asStateFlow()

    private val _paymentQuery = MutableStateFlow("")
    val paymentQuery = _paymentQuery.asStateFlow()

    // Backup preview state before confirming restore
    private val _pendingBackupRestore = MutableStateFlow<ParsedBackupPayload?>(null)
    val pendingBackupRestore = _pendingBackupRestore.asStateFlow()

    // Auth & Cloud State
    private val _isSigningIn = MutableStateFlow(false)
    private val _isCloudBusy = MutableStateFlow(false)
    private val _cloudMeta = MutableStateFlow<CloudSyncSummary?>(null)
    private val _lastSyncError = MutableStateFlow<String?>(null)
    private var debouncedSyncJob: Job? = null
    private val syncMutex = Mutex()
    private var lastAutoCheckedUid: String? = null

    val isOnline: StateFlow<Boolean> = (networkMonitor?.isOnlineFlow ?: flowOf(false))
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            networkMonitor?.isCurrentlyOnline() ?: false
        )

    val authUiState: StateFlow<AuthUiState> = combine(
        combine(
            GoogleAuthHelper.authStateFlow(),
            repository.cachedGoogleSession,
            _isSigningIn,
            _isCloudBusy,
            isOnline
        ) { user, cached, signingIn, cloudBusy, online ->
            AuthUiState(
                firebaseUser = user,
                cachedSession = cached,
                isSigningIn = signingIn,
                isCloudBusy = cloudBusy,
                isOnline = online
            )
        },
        _cloudMeta,
        _lastSyncError
    ) { base, meta, syncErr ->
        base.copy(
            cloudMeta = meta,
            lastSyncError = syncErr
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        AuthUiState(isOnline = networkMonitor?.isCurrentlyOnline() ?: false)
    )

    val availableZones: StateFlow<List<String>> = combine(allSubscribers, stationSettings) { subs, _ ->
        val zones = subs.mapNotNull {
            it.zone.trim().takeIf { z -> z.isNotEmpty() && z != "القطاع الأول" }
        }
            .distinct()
            .sorted()
        listOf("الكل") + zones
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), listOf("الكل"))

    val filteredSubscribers: StateFlow<List<SubscriberEntity>> = combine(
        allSubscribers,
        _subscriberQuery,
        _subscriberFilter,
        _subscriberZoneFilter,
        _subscriberSort
    ) { list, query, filter, zone, sort ->
        val q = query.trim()
        val filtered = list.filter { s ->
            val matchesQuery = q.isEmpty() ||
                s.fullName.contains(q, ignoreCase = true) ||
                s.tankNumber.toString().contains(q) ||
                s.phone.contains(q) ||
                s.zone.contains(q, ignoreCase = true) ||
                s.locationAddress.contains(q, ignoreCase = true) ||
                s.planNameSnapshot.contains(q, ignoreCase = true)
            val matchesZone = zone == "الكل" || s.zone == zone
            val matchesFilter = when (filter) {
                SubscriberFilter.ALL -> true
                SubscriberFilter.ACTIVE -> s.active
                SubscriberFilter.INACTIVE -> !s.active
            }
            matchesQuery && matchesZone && matchesFilter
        }
        when (sort) {
            SubscriberSort.TANK_ASC -> filtered.sortedBy { it.tankNumber }
            SubscriberSort.NAME_ASC -> filtered.sortedBy { it.fullName }
            SubscriberSort.SUPPLY_ASC -> filtered.sortedBy { it.nextSupplyEpochMillis ?: Long.MAX_VALUE }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val filteredPayments: StateFlow<List<PaymentEntity>> = combine(
        allPayments,
        _paymentQuery
    ) { list, query ->
        val q = query.trim()
        if (q.isEmpty()) list
        else list.filter { p ->
            p.subscriberNameSnapshot.contains(q, ignoreCase = true) ||
                p.tankNumberSnapshot.toString().contains(q) ||
                p.receiptNumber.contains(q, ignoreCase = true) ||
                p.paymentMethod.contains(q, ignoreCase = true)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val filteredScheduleRecords: StateFlow<List<SupplyRecordEntity>> = combine(
        allSupplyRecords,
        _scheduleTab,
        _scheduleZoneFilter
    ) { records, tab, zone ->
        val endOfToday = endOfTodayMillis()
        records.filter { r ->
            val matchesZone = zone == "الكل" || r.zoneSnapshot == zone
            val status = SupplyStatus.fromRaw(r.status)
            val matchesTab = when (tab) {
                ScheduleTab.DUE_NOW -> status == SupplyStatus.PENDING && r.scheduledDateEpochMillis <= endOfToday
                ScheduleTab.UPCOMING -> status == SupplyStatus.PENDING && r.scheduledDateEpochMillis > endOfToday
                ScheduleTab.COMPLETED -> status == SupplyStatus.COMPLETED || status == SupplyStatus.SKIPPED
            }
            matchesZone && matchesTab
        }.let { list ->
            if (tab == ScheduleTab.COMPLETED) list.sortedByDescending { it.completedDateEpochMillis ?: it.scheduledDateEpochMillis }
            else list.sortedBy { it.scheduledDateEpochMillis }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val dashboardMetrics: StateFlow<DashboardMetrics> = combine(
        allSubscribers,
        allPayments,
        allSupplyRecords
    ) { subs, pays, records ->
        val startToday = startOfTodayMillis()
        val endToday = endOfTodayMillis()
        val startMonth = startOfMonthMillis()
        DashboardMetrics(
            totalSubscribers = subs.size,
            activeSubscribers = subs.count { it.active },
            dueTodayOrOverdueCount = records.count {
                SupplyStatus.fromRaw(it.status) == SupplyStatus.PENDING && it.scheduledDateEpochMillis <= endToday
            },
            totalDebtDue = subs.sumOf { it.currentBalanceDue },
            collectedThisMonth = pays.filter { it.paymentDateEpochMillis >= startMonth }.sumOf { it.amount },
            collectedToday = pays.filter { it.paymentDateEpochMillis >= startToday }.sumOf { it.amount },
            completedSuppliesToday = records.count {
                SupplyStatus.fromRaw(it.status) == SupplyStatus.COMPLETED &&
                    (it.completedDateEpochMillis ?: 0L) >= startToday
            }
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DashboardMetrics())

    val dueTodayQueuePreview: StateFlow<List<SupplyRecordEntity>> = allSupplyRecords
        .combine(_scheduleZoneFilter) { records, _ ->
            val endToday = endOfTodayMillis()
            records.filter {
                SupplyStatus.fromRaw(it.status) == SupplyStatus.PENDING && it.scheduledDateEpochMillis <= endToday
            }.sortedBy { it.scheduledDateEpochMillis }.take(8)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        viewModelScope.launch {
            repository.purgeAutoGeneratedDummySubscribers()
        }
        viewModelScope.launch {
            GoogleAuthHelper.authStateFlow().collect { user ->
                if (user != null) {
                    repository.saveCachedSession(
                        uid = user.uid,
                        displayName = user.displayName ?: user.email ?: "مستخدم Google",
                        email = user.email ?: ""
                    )
                    if (lastAutoCheckedUid != user.uid) {
                        lastAutoCheckedUid = user.uid
                        handleSignedInCrossDeviceSync(user, interactiveSignIn = false)
                    } else {
                        refreshCloudMetaQuietly()
                    }
                } else {
                    lastAutoCheckedUid = null
                }
            }
        }
        // Offline-first auto-sync: automatically upload pending changes when internet is restored
        viewModelScope.launch {
            combine(
                isOnline,
                GoogleAuthHelper.authStateFlow(),
                stationSettings
            ) { online, user, settings ->
                Triple(online, user, settings)
            }.collect { (online, user, settings) ->
                if (online && user != null && settings.autoSyncEnabled && settings.pendingCloudSync && !_isCloudBusy.value) {
                    delay(1200L)
                    if (isOnline.value && Firebase.auth.currentUser != null &&
                        stationSettings.value.autoSyncEnabled && stationSettings.value.pendingCloudSync
                    ) {
                        performQuietAutoSync()
                    }
                }
            }
        }
    }

    fun emitMessage(message: String) {
        viewModelScope.launch { _snackbarMessages.emit(message) }
    }

    fun observePaymentsForSubscriber(subscriberId: Long) =
        repository.observePaymentsForSubscriber(subscriberId)

    fun observeSupplyForSubscriber(subscriberId: Long) =
        repository.observeSupplyForSubscriber(subscriberId)

    fun setSubscriberQuery(q: String) { _subscriberQuery.value = q }
    fun setSubscriberFilter(f: SubscriberFilter) { _subscriberFilter.value = f }
    fun setSubscriberZoneFilter(z: String) { _subscriberZoneFilter.value = z }
    fun setSubscriberSort(s: SubscriberSort) { _subscriberSort.value = s }
    fun setScheduleTab(t: ScheduleTab) { _scheduleTab.value = t }
    fun setScheduleZoneFilter(z: String) { _scheduleZoneFilter.value = z }
    fun setPaymentQuery(q: String) { _paymentQuery.value = q }
    fun setFinanceMonth(month: Int) { _selectedFinanceMonth.value = month.coerceIn(1, 12) }
    fun setFinanceYear(year: Int) { _selectedFinanceYear.value = year.coerceIn(2000, 2100) }

    suspend fun getNextSuggestedTankNumber(): Int = repository.getNextSuggestedTankNumber()

    // --- Plans ---
    fun savePlan(
        existingId: Long?,
        name: String,
        capacityLiters: Int,
        isExternalTank: Boolean,
        tankTypeLabel: String,
        price: Double,
        supplyIntervalDays: Int,
        description: String,
        active: Boolean,
        applyToLinkedSubscribers: Boolean
    ) {
        viewModelScope.launch {
            if (!activeOperator.value.canManageSubscribers && !activeOperator.value.canEditSettingsAndStaff) {
                _snackbarMessages.emit("ليست لديك صلاحية إدارة الباقات وأنواع الخزانات")
                return@launch
            }
            repository.savePlan(
                existingId, name, capacityLiters, isExternalTank, tankTypeLabel, price,
                supplyIntervalDays, description, active, applyToLinkedSubscribers
            ).onSuccess {
                triggerLocalChangeSync()
                _snackbarMessages.emit(if (existingId == null || existingId == 0L) "تمت إضافة باقة / نوع الخزان بنجاح" else "تم تحديث الباقة بنجاح")
            }.onFailure {
                _snackbarMessages.emit(it.message ?: "تعذر حفظ الباقة")
            }
        }
    }

    fun deletePlan(plan: SubscriptionPlanEntity) {
        viewModelScope.launch {
            if (!activeOperator.value.canDeleteRecords) {
                _snackbarMessages.emit("ليست لديك صلاحية الحذف")
                return@launch
            }
            repository.deletePlan(plan.id)
                .onSuccess {
                    triggerLocalChangeSync()
                    _snackbarMessages.emit("تم حذف الباقة (${plan.name})")
                }
                .onFailure { _snackbarMessages.emit(it.message ?: "تعذر حذف الباقة") }
        }
    }

    // --- Staff & Permissions ---
    fun saveStaffMember(
        existingId: Long?,
        fullName: String,
        phone: String,
        roleTitle: String,
        pinCode: String,
        isManager: Boolean,
        active: Boolean,
        canManageSubscribers: Boolean,
        canRecordPayments: Boolean,
        canExecuteSupply: Boolean,
        canViewReportsBackup: Boolean,
        canDeleteRecords: Boolean,
        canEditSettingsAndStaff: Boolean
    ) {
        viewModelScope.launch {
            if (!activeOperator.value.canEditSettingsAndStaff) {
                _snackbarMessages.emit("ليست لديك صلاحية إدارة الموظفين")
                return@launch
            }
            repository.saveStaffMember(
                existingId, fullName, phone, roleTitle, pinCode, isManager, active,
                canManageSubscribers, canRecordPayments, canExecuteSupply,
                canViewReportsBackup, canDeleteRecords, canEditSettingsAndStaff
            ).onSuccess {
                triggerLocalChangeSync()
                _snackbarMessages.emit("تم حفظ ملف الموظف وصلاحياته بنجاح")
            }.onFailure {
                _snackbarMessages.emit(it.message ?: "تعذر حفظ الموظف")
            }
        }
    }

    fun toggleStaffActive(staff: StaffMemberEntity) {
        viewModelScope.launch {
            if (!activeOperator.value.canEditSettingsAndStaff) {
                _snackbarMessages.emit("ليست لديك صلاحية تعديل حالة الموظفين")
                return@launch
            }
            repository.toggleStaffActive(staff)
                .onSuccess {
                    triggerLocalChangeSync()
                    _snackbarMessages.emit(if (staff.active) "تم تعطيل حساب ${staff.fullName}" else "تم تفعيل حساب ${staff.fullName}")
                }
                .onFailure { _snackbarMessages.emit(it.message ?: "تعذر تغيير حالة الموظف") }
        }
    }

    fun deleteStaffMember(staff: StaffMemberEntity) {
        viewModelScope.launch {
            if (!activeOperator.value.canEditSettingsAndStaff || !activeOperator.value.canDeleteRecords) {
                _snackbarMessages.emit("ليست لديك صلاحية حذف ملفات الموظفين")
                return@launch
            }
            repository.deleteStaffMember(staff.id)
                .onSuccess {
                    triggerLocalChangeSync()
                    _snackbarMessages.emit("تم حذف ملف الموظف ${staff.fullName}")
                }
                .onFailure { _snackbarMessages.emit(it.message ?: "تعذر حذف الموظف") }
        }
    }

    fun switchActiveOperator(staffId: Long, label: String) {
        viewModelScope.launch {
            repository.setActiveStaffId(staffId)
            _snackbarMessages.emit("تم التبديل إلى: $label")
        }
    }

    // --- Station Maintenance, Filters, Chemical Wash & TDS ---
    private fun canOperateMaintenance(): Boolean {
        val op = activeOperator.value
        return op.isFullManager || op.canExecuteSupply || op.canEditSettingsAndStaff || op.canManageSubscribers
    }

    fun recordFilterChange(reminderIntervalDays: Int?, notes: String) {
        viewModelScope.launch {
            if (!canOperateMaintenance()) {
                _snackbarMessages.emit("ليست لديك صلاحية تسجيل عمليات صيانة المحطة")
                return@launch
            }
            repository.recordFilterChange(
                reminderIntervalDays = reminderIntervalDays,
                operatorName = activeOperator.value.displayName,
                notes = notes
            ).onSuccess {
                triggerLocalChangeSync()
                _snackbarMessages.emit("تم تسجيل تبديل الفلاتر بنجاح")
            }.onFailure {
                _snackbarMessages.emit(it.message ?: "تعذر تسجيل تبديل الفلاتر")
            }
        }
    }

    fun recordChemicalWash(reminderIntervalDays: Int?, notes: String) {
        viewModelScope.launch {
            if (!canOperateMaintenance()) {
                _snackbarMessages.emit("ليست لديك صلاحية تسجيل الغسيل الكيميائي")
                return@launch
            }
            repository.recordChemicalWash(
                reminderIntervalDays = reminderIntervalDays,
                operatorName = activeOperator.value.displayName,
                notes = notes
            ).onSuccess {
                triggerLocalChangeSync()
                _snackbarMessages.emit("تم تسجيل الغسيل الكيميائي بنجاح")
            }.onFailure {
                _snackbarMessages.emit(it.message ?: "تعذر تسجيل الغسيل الكيميائي")
            }
        }
    }

    fun recordTdsCheck(tdsPpm: Double, notes: String) {
        viewModelScope.launch {
            if (!canOperateMaintenance()) {
                _snackbarMessages.emit("ليست لديك صلاحية تسجيل فحص TDS")
                return@launch
            }
            val quality = evaluateTdsQualityLabel(tdsPpm)
            repository.recordTdsCheck(
                tdsPpm = tdsPpm,
                qualityLabel = quality,
                operatorName = activeOperator.value.displayName,
                notes = notes
            ).onSuccess {
                triggerLocalChangeSync()
                _snackbarMessages.emit("تم حفظ فحص TDS (${tdsPpm.toInt()} ppm — $quality)")
            }.onFailure {
                _snackbarMessages.emit(it.message ?: "تعذر حفظ فحص TDS")
            }
        }
    }

    fun recordStationMaintenance(maintenanceKind: String, notes: String) {
        viewModelScope.launch {
            if (!canOperateMaintenance()) {
                _snackbarMessages.emit("ليست لديك صلاحية تسجيل صيانة المحطة")
                return@launch
            }
            repository.recordStationMaintenance(
                maintenanceKind = maintenanceKind,
                operatorName = activeOperator.value.displayName,
                notes = notes
            ).onSuccess {
                triggerLocalChangeSync()
                _snackbarMessages.emit("تم تسجيل عملية صيانة المحطة بنجاح")
            }.onFailure {
                _snackbarMessages.emit(it.message ?: "تعذر تسجيل الصيانة")
            }
        }
    }

    fun deleteStationOperation(operation: StationOperationEntity) {
        viewModelScope.launch {
            if (!activeOperator.value.canDeleteRecords) {
                _snackbarMessages.emit("ليست لديك صلاحية حذف السجلات")
                return@launch
            }
            repository.deleteStationOperation(operation.id)
                .onSuccess {
                    triggerLocalChangeSync()
                    _snackbarMessages.emit("تم حذف السجل")
                }
                .onFailure { _snackbarMessages.emit(it.message ?: "تعذر حذف السجل") }
        }
    }

    // --- Finance (Revenues, Expenses, Debts & Monthly PDF) ---
    fun saveFinanceEntry(
        existingId: Long?,
        entryType: FinanceEntryType,
        category: String,
        title: String,
        amount: Double,
        entryDateMillis: Long,
        subscriberId: Long?,
        subscriberNameSnapshot: String,
        debtDirection: DebtDirection,
        isSettled: Boolean,
        notes: String
    ) {
        viewModelScope.launch {
            val op = activeOperator.value
            if (!op.isFullManager && !op.canRecordPayments && !op.canManageSubscribers) {
                _snackbarMessages.emit("ليست لديك صلاحية تسجيل القيود المالية")
                return@launch
            }
            repository.saveFinanceEntry(
                existingId = existingId,
                entryType = entryType,
                category = category,
                title = title,
                amount = amount,
                entryDateMillis = entryDateMillis,
                subscriberId = subscriberId,
                subscriberNameSnapshot = subscriberNameSnapshot,
                debtDirection = debtDirection,
                isSettled = isSettled,
                notes = notes
            ).onSuccess {
                triggerLocalChangeSync()
                _snackbarMessages.emit(
                    if (existingId == null || existingId == 0L) "تمت إضافة القيد المالي بنجاح"
                    else "تم تحديث القيد المالي بنجاح"
                )
            }.onFailure {
                _snackbarMessages.emit(it.message ?: "تعذر حفظ القيد المالي")
            }
        }
    }

    fun toggleDebtSettled(entry: FinanceEntryEntity) {
        viewModelScope.launch {
            val op = activeOperator.value
            if (!op.isFullManager && !op.canRecordPayments) {
                _snackbarMessages.emit("ليست لديك صلاحية تعديل حالة التسديد")
                return@launch
            }
            repository.toggleDebtSettled(entry)
                .onSuccess {
                    triggerLocalChangeSync()
                    _snackbarMessages.emit(
                        if (!entry.isSettled) "تم تأكيد تسديد الدين"
                        else "تم إرجاع الدين إلى غير مسدّد"
                    )
                }
                .onFailure { _snackbarMessages.emit(it.message ?: "تعذر تحديث حالة الدين") }
        }
    }

    fun deleteFinanceEntry(entry: FinanceEntryEntity) {
        viewModelScope.launch {
            if (!activeOperator.value.canDeleteRecords) {
                _snackbarMessages.emit("ليست لديك صلاحية حذف القيود المالية")
                return@launch
            }
            repository.deleteFinanceEntry(entry.id)
                .onSuccess {
                    triggerLocalChangeSync()
                    _snackbarMessages.emit("تم حذف القيد المالي")
                }
                .onFailure { _snackbarMessages.emit(it.message ?: "تعذر حذف القيد المالي") }
        }
    }

    private fun matchesCalendarMonthYear(millis: Long, month: Int, year: Int): Boolean {
        val cal = Calendar.getInstance().apply { timeInMillis = millis }
        return (cal.get(Calendar.MONTH) + 1) == month && cal.get(Calendar.YEAR) == year
    }

    fun buildMonthlyFinancePdfPayload(month: Int, year: Int): MonthlyFinancePdfPayload {
        val entriesInMonth = allFinanceEntries.value.filter {
            matchesCalendarMonthYear(it.entryDateMillis, month, year)
        }
        val legacyPaymentsInMonth = allPayments.value.filter {
            matchesCalendarMonthYear(it.paymentDateEpochMillis, month, year)
        }
        val settings = stationSettings.value
        return MonthlyFinancePdfPayload(
            stationName = settings.stationName,
            currencyLabel = settings.currencyLabel,
            month = month,
            year = year,
            revenues = entriesInMonth.filter { FinanceEntryType.fromRaw(it.entryType) == FinanceEntryType.REVENUE },
            legacyPayments = legacyPaymentsInMonth,
            expenses = entriesInMonth.filter { FinanceEntryType.fromRaw(it.entryType) == FinanceEntryType.EXPENSE },
            debts = entriesInMonth.filter { FinanceEntryType.fromRaw(it.entryType) == FinanceEntryType.DEBT },
            subscribers = allSubscribers.value
        )
    }

    fun exportMonthlyFinancePdfToUri(context: Context, uri: Uri, month: Int, year: Int) {
        viewModelScope.launch {
            val payload = buildMonthlyFinancePdfPayload(month, year)
            repository.exportMonthlyFinancePdfToUri(context, uri, payload)
                .onSuccess {
                    _snackbarMessages.emit("تم حفظ التقرير المالي لشهر $month ($year) بصيغة PDF")
                }
                .onFailure {
                    _snackbarMessages.emit("فشل حفظ ملف PDF: ${it.message ?: ""}")
                }
        }
    }

    fun shareMonthlyFinancePdf(context: Context, month: Int, year: Int) {
        viewModelScope.launch {
            val payload = buildMonthlyFinancePdfPayload(month, year)
            repository.shareMonthlyFinancePdf(context, payload)
                .onSuccess {
                    _snackbarMessages.emit("تم تجهيز التقرير المالي (PDF) للمشاركة")
                }
                .onFailure {
                    _snackbarMessages.emit("تعذر مشاركة ملف PDF: ${it.message ?: ""}")
                }
        }
    }

    companion object {
        fun evaluateTdsQualityLabel(ppm: Double): String = when {
            ppm <= 50.0 -> "ممتازة (نقي جداً)"
            ppm <= 150.0 -> "جيدة جداً (مثالي للشرب)"
            ppm <= 300.0 -> "مقبولة (يُنصح بالمتابعة)"
            else -> "مرتفعة (يحتاج فحص وتبديل فلاتر)"
        }
    }

    // --- Subscribers ---
    fun saveSubscriber(
        existingId: Long?,
        tankNumber: Int,
        fullName: String,
        phone: String,
        zone: String,
        tankCapacityLiters: Int,
        isExternalTank: Boolean = false,
        monthlyFee: Double,
        currentBalanceDue: Double,
        supplyIntervalDays: Int,
        nextSupplyEpochMillis: Long?,
        active: Boolean,
        notes: String,
        photoPath: String,
        locationAddress: String,
        latitude: Double?,
        longitude: Double?,
        planId: Long?,
        planNameSnapshot: String
    ) {
        viewModelScope.launch {
            if (!activeOperator.value.canManageSubscribers) {
                _snackbarMessages.emit("ليست لديك صلاحية إضافة أو تعديل المشتركين")
                return@launch
            }
            val res = repository.saveSubscriber(
                existingId, tankNumber, fullName, phone, zone,
                tankCapacityLiters, isExternalTank, monthlyFee, currentBalanceDue,
                supplyIntervalDays, nextSupplyEpochMillis, active, notes,
                photoPath, locationAddress, latitude, longitude, planId, planNameSnapshot
            )
            res.onSuccess {
                triggerLocalChangeSync()
                _snackbarMessages.emit(if (existingId == null || existingId == 0L) "تمت إضافة المشترك خزان #$tankNumber بنجاح" else "تم تحديث بيانات الخزان #$tankNumber")
            }.onFailure {
                _snackbarMessages.emit(it.message ?: "تعذر حفظ بيانات المشترك")
            }
        }
    }

    fun deleteSubscriber(subscriber: SubscriberEntity) {
        viewModelScope.launch {
            if (!activeOperator.value.canDeleteRecords) {
                _snackbarMessages.emit("ليست لديك صلاحية حذف المشتركين")
                return@launch
            }
            repository.deleteSubscriber(subscriber.id)
                .onSuccess {
                    triggerLocalChangeSync()
                    _snackbarMessages.emit("تم حذف المشترك #${subscriber.tankNumber}")
                }
                .onFailure { _snackbarMessages.emit(it.message ?: "تعذر حذف المشترك") }
        }
    }

    // --- Smart AI Assistant (Firebase AI Logic + Offline Briefing) ---
    fun generateAiDailySummary() {
        viewModelScope.launch {
            _aiSummaryState.value = AiSummaryUiState.Loading
            try {
                val contextPrompt = dailyBriefing.value.stationContextPrompt
                var lastText = ""
                aiAssistantRepository.generateDailyBriefingStream(contextPrompt).collect { partial ->
                    lastText = partial
                    _aiSummaryState.value = AiSummaryUiState.Streaming(partial)
                }
                _aiSummaryState.value = AiSummaryUiState.Success(lastText)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _aiSummaryState.value = AiSummaryUiState.Error(
                    StationAiAssistantRepository.formatAiErrorMessage(e)
                )
            }
        }
    }

    fun askSmartAssistant(question: String) {
        val cleanQuestion = question.trim()
        if (cleanQuestion.isBlank() || _isAiChatBusy.value) return

        val historyBefore = _aiChatMessages.value
        val userMsg = AiAssistantMessage(
            id = "u_${System.currentTimeMillis()}",
            isUser = true,
            text = cleanQuestion
        )
        val assistantMsgId = "a_${System.currentTimeMillis() + 1}"
        _aiChatMessages.value = historyBefore + userMsg + AiAssistantMessage(
            id = assistantMsgId,
            isUser = false,
            text = "..."
        )
        _aiChatError.value = null
        _isAiChatBusy.value = true

        viewModelScope.launch {
            try {
                val contextPrompt = dailyBriefing.value.stationContextPrompt
                aiAssistantRepository.askQuestionStream(
                    stationContext = contextPrompt,
                    question = cleanQuestion,
                    recentHistory = historyBefore
                ).collect { partial ->
                    _aiChatMessages.value = _aiChatMessages.value.map { msg ->
                        if (msg.id == assistantMsgId) msg.copy(text = partial) else msg
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val errText = StationAiAssistantRepository.formatAiErrorMessage(e)
                _aiChatError.value = errText
                _aiChatMessages.value = _aiChatMessages.value.filterNot { it.id == assistantMsgId }
            } finally {
                _isAiChatBusy.value = false
            }
        }
    }

    fun clearAiChat() {
        _aiChatMessages.value = emptyList()
        _aiChatError.value = null
    }

    fun recordPayment(
        subscriberId: Long,
        amount: Double,
        method: String,
        receiptNumber: String,
        notes: String
    ) {
        viewModelScope.launch {
            if (!activeOperator.value.canRecordPayments) {
                _snackbarMessages.emit("ليست لديك صلاحية تسجيل الدفعات")
                return@launch
            }
            repository.recordPayment(
                subscriberId = subscriberId,
                amount = amount,
                paymentDateMillis = System.currentTimeMillis(),
                method = method,
                receiptNumber = receiptNumber,
                notes = notes
            ).onSuccess {
                _snackbarMessages.emit("تم تسجيل الدفعة وتحديث الرصيد بنجاح")
            }.onFailure {
                _snackbarMessages.emit(it.message ?: "تعذر تسجيل الدفعة")
            }
        }
    }

    fun deletePayment(paymentId: Long) {
        viewModelScope.launch {
            if (!activeOperator.value.canDeleteRecords) {
                _snackbarMessages.emit("ليست لديك صلاحية حذف الدفعات")
                return@launch
            }
            repository.deletePayment(paymentId)
                .onSuccess { _snackbarMessages.emit("تم إلغاء الدفعة وإرجاع الرصيد") }
                .onFailure { _snackbarMessages.emit(it.message ?: "تعذر إلغاء الدفعة") }
        }
    }

    fun addChargeToSubscriber(subscriberId: Long, amount: Double) {
        viewModelScope.launch {
            if (!activeOperator.value.canRecordPayments) {
                _snackbarMessages.emit("ليست لديك صلاحية تعديل المستحقات")
                return@launch
            }
            repository.addChargeToSubscriber(subscriberId, amount)
                .onSuccess { _snackbarMessages.emit("تمت إضافة المستحق إلى رصيد المشترك") }
                .onFailure { _snackbarMessages.emit(it.message ?: "تعذر إضافة المستحق") }
        }
    }

    fun applyMonthlyFeeToAllActive() {
        viewModelScope.launch {
            if (!activeOperator.value.canRecordPayments) {
                _snackbarMessages.emit("ليست لديك صلاحية ترحيل الاشتراكات")
                return@launch
            }
            repository.applyMonthlyFeeToAllActive()
                .onSuccess { count ->
                    _snackbarMessages.emit("تم ترحيل الاشتراك الشهري لـ $count مشترك نشط")
                }
                .onFailure {
                    _snackbarMessages.emit(it.message ?: "تعذر ترحيل الاشتراك الشهري")
                }
        }
    }

    fun completeSupply(
        supplyRecordId: Long?,
        subscriberId: Long,
        quantityLiters: Int,
        chargeAmount: Double,
        driverOrOperator: String,
        notes: String
    ) {
        viewModelScope.launch {
            if (!activeOperator.value.canExecuteSupply) {
                _snackbarMessages.emit("ليست لديك صلاحية تنفيذ التجهيز")
                return@launch
            }
            val effectiveOperator = driverOrOperator.ifBlank {
                activeOperator.value.activeStaff?.fullName ?: ""
            }
            repository.completeSupply(
                supplyRecordId = supplyRecordId,
                subscriberId = subscriberId,
                quantityLiters = quantityLiters,
                chargeAmount = chargeAmount,
                driverOrOperator = effectiveOperator,
                notes = notes
            ).onSuccess {
                _snackbarMessages.emit("تم تأكيد التجهيز وجدولة الموعد القادم تلقائياً")
            }.onFailure {
                _snackbarMessages.emit(it.message ?: "تعذر تسجيل التجهيز")
            }
        }
    }

    fun skipSupplyRecord(recordId: Long) {
        viewModelScope.launch {
            if (!activeOperator.value.canExecuteSupply) {
                _snackbarMessages.emit("ليست لديك صلاحية تعديل جدولة التجهيز")
                return@launch
            }
            repository.skipSupplyRecord(recordId)
                .onSuccess { _snackbarMessages.emit("تم تأجيل موعد التجهيز") }
                .onFailure { _snackbarMessages.emit(it.message ?: "تعذر تأجيل الموعد") }
        }
    }

    fun rescheduleSubscriber(subscriberId: Long, daysFromNow: Int, notes: String) {
        viewModelScope.launch {
            if (!activeOperator.value.canExecuteSupply) {
                _snackbarMessages.emit("ليست لديك صلاحية إعادة جدولة التجهيز")
                return@launch
            }
            val targetMillis = System.currentTimeMillis() + (daysFromNow.coerceAtLeast(0) * 86_400_000L)
            repository.rescheduleSubscriber(subscriberId, targetMillis, notes)
                .onSuccess { _snackbarMessages.emit("تمت إعادة جدولة التجهيز بنجاح") }
                .onFailure { _snackbarMessages.emit(it.message ?: "تعذر إعادة الجدولة") }
        }
    }

    fun renewOrUpdateSubscription(subscriberId: Long, intervalDays: Int, renewFromToday: Boolean) {
        viewModelScope.launch {
            if (!activeOperator.value.canManageSubscribers && !activeOperator.value.canExecuteSupply) {
                _snackbarMessages.emit("ليست لديك صلاحية تحديث اشتراك المشترك")
                return@launch
            }
            repository.renewOrUpdateSubscription(subscriberId, intervalDays, renewFromToday)
                .onSuccess {
                    triggerLocalChangeSync()
                    _snackbarMessages.emit(
                        if (renewFromToday) "تم تجديد الاشتراك وحساب المدة تلقائياً ($intervalDays يوم)"
                        else "تم تحديث مدة الاشتراك إلى $intervalDays يوم"
                    )
                }
                .onFailure { _snackbarMessages.emit(it.message ?: "تعذر تحديث الاشتراك") }
        }
    }

    // --- Local Backup, Restore & CSV Exports ---
    fun exportBackupToUri(context: Context, uri: Uri) {
        viewModelScope.launch {
            if (!activeOperator.value.canViewReportsBackup) {
                _snackbarMessages.emit("ليست لديك صلاحية التصدير والنسخ الاحتياطي")
                return@launch
            }
            repository.exportFullBackupToUri(context, uri)
                .onSuccess { (subs, pays, schs) ->
                    _snackbarMessages.emit("تم حفظ النسخة الاحتياطية بنجاح ($subs مشترك، $pays دفعة، $schs سجل تجهيز)")
                }
                .onFailure {
                    _snackbarMessages.emit("فشل تصدير النسخة الاحتياطية: ${it.message ?: ""}")
                }
        }
    }

    fun shareFullBackup(context: Context) {
        viewModelScope.launch {
            if (!activeOperator.value.canViewReportsBackup) {
                _snackbarMessages.emit("ليست لديك صلاحية مشاركة النسخ الاحتياطية")
                return@launch
            }
            repository.shareFullBackup(context)
                .onSuccess { _snackbarMessages.emit("تم تجهيز ملف النسخة الاحتياطية للمشاركة") }
                .onFailure { _snackbarMessages.emit("تعذر مشاركة النسخة الاحتياطية: ${it.message ?: ""}") }
        }
    }

    fun loadBackupForPreview(context: Context, uri: Uri) {
        viewModelScope.launch {
            if (!activeOperator.value.canViewReportsBackup) {
                _snackbarMessages.emit("ليست لديك صلاحية استيراد النسخ الاحتياطية")
                return@launch
            }
            repository.readAndParseBackupUri(context, uri)
                .onSuccess { parsed -> _pendingBackupRestore.value = parsed }
                .onFailure { _snackbarMessages.emit("ملف النسخة الاحتياطية غير صالح: ${it.message ?: ""}") }
        }
    }

    fun dismissBackupRestorePreview() {
        _pendingBackupRestore.value = null
    }

    fun confirmBackupRestore() {
        val payload = _pendingBackupRestore.value ?: return
        viewModelScope.launch {
            if (!activeOperator.value.canViewReportsBackup) {
                _pendingBackupRestore.value = null
                _snackbarMessages.emit("ليست لديك صلاحية استعادة النسخ الاحتياطية")
                return@launch
            }
            repository.restoreFromParsedBackup(payload)
                .onSuccess {
                    _pendingBackupRestore.value = null
                    triggerLocalChangeSync()
                    _snackbarMessages.emit("تمت استعادة ${payload.subscribers.size} مشترك و ${payload.schedules.size} سجل بنجاح")
                }
                .onFailure {
                    _pendingBackupRestore.value = null
                    _snackbarMessages.emit("فشل استيراد النسخة الاحتياطية: ${it.message ?: ""}")
                }
        }
    }

    fun exportCsvToUri(context: Context, uri: Uri, reportType: ReportType) {
        viewModelScope.launch {
            if (!activeOperator.value.canViewReportsBackup) {
                _snackbarMessages.emit("ليست لديك صلاحية تصدير التقارير")
                return@launch
            }
            repository.exportCsvToUri(context, uri, reportType)
                .onSuccess { count ->
                    _snackbarMessages.emit("تم تصدير ${reportType.arabicTitle} ($count سجل) بنجاح")
                }
                .onFailure {
                    _snackbarMessages.emit("فشل تصدير التقرير: ${it.message ?: ""}")
                }
        }
    }

    fun shareCsvReport(context: Context, reportType: ReportType) {
        viewModelScope.launch {
            if (!activeOperator.value.canViewReportsBackup) {
                _snackbarMessages.emit("ليست لديك صلاحية مشاركة التقارير")
                return@launch
            }
            repository.shareCsvReport(context, reportType)
                .onSuccess { _snackbarMessages.emit("تم تجهيز التقرير للمشاركة") }
                .onFailure { _snackbarMessages.emit("تعذر مشاركة التقرير: ${it.message ?: ""}") }
        }
    }

    fun updateStationSettings(
        stationName: String,
        currencyLabel: String,
        defaultMonthlyFee: Double,
        defaultCapacityLiters: Int,
        defaultIsExternalTank: Boolean,
        defaultIntervalDays: Int,
        defaultLandmark: String,
        defaultAreaAddress: String,
        defaultPlanId: Long,
        stationLogoPath: String? = null,
        stationHeroPath: String? = null
    ) {
        viewModelScope.launch {
            if (!activeOperator.value.canEditSettingsAndStaff) {
                _snackbarMessages.emit("ليست لديك صلاحية تعديل إعدادات المحطة")
                return@launch
            }
            repository.updateStationSettings(
                stationName = stationName,
                currencyLabel = currencyLabel,
                defaultMonthlyFee = defaultMonthlyFee,
                defaultCapacityLiters = defaultCapacityLiters,
                defaultIsExternalTank = defaultIsExternalTank,
                defaultIntervalDays = defaultIntervalDays,
                defaultLandmark = defaultLandmark,
                defaultAreaAddress = defaultAreaAddress,
                defaultPlanId = defaultPlanId,
                stationLogoPath = stationLogoPath,
                stationHeroPath = stationHeroPath
            )
            triggerLocalChangeSync()
            _snackbarMessages.emit("تم حفظ إعدادات المحطة بنجاح")
        }
    }

    fun updateStationBranding(
        stationName: String? = null,
        stationLogoPath: String? = null,
        stationHeroPath: String? = null,
        feedbackMessage: String = "تم تحديث هوية المحطة بنجاح"
    ) {
        viewModelScope.launch {
            if (!activeOperator.value.canEditSettingsAndStaff) {
                _snackbarMessages.emit("ليست لديك صلاحية تعديل إعدادات المحطة")
                return@launch
            }
            repository.updateStationBranding(
                stationName = stationName,
                stationLogoPath = stationLogoPath,
                stationHeroPath = stationHeroPath
            )
            if (stationName != null) {
                triggerLocalChangeSync()
            }
            if (feedbackMessage.isNotBlank()) {
                _snackbarMessages.emit(feedbackMessage)
            }
        }
    }

    fun selectDefaultPlan(plan: SubscriptionPlanEntity?) {
        viewModelScope.launch {
            if (!activeOperator.value.canEditSettingsAndStaff) {
                _snackbarMessages.emit("ليست لديك صلاحية تغيير الباقة الافتراضية")
                return@launch
            }
            repository.selectDefaultPlanInSettings(plan)
            triggerLocalChangeSync()
            _snackbarMessages.emit(
                if (plan == null) "تم اختيار الوضع المخصص بدون تقييد بباقة محددة"
                else "تم اختيار باقة «${plan.name}» كافتراضية"
            )
        }
    }

    // --- Offline-First Email & Cloud Sync ---
    private fun triggerLocalChangeSync() {
        viewModelScope.launch {
            repository.markPendingCloudSync(true)
        }
        debouncedSyncJob?.cancel()
        debouncedSyncJob = viewModelScope.launch {
            delay(2500L)
            val user = Firebase.auth.currentUser
            val settings = stationSettings.value
            if (user != null && settings.autoSyncEnabled && isOnline.value) {
                performQuietAutoSync()
            }
        }
    }

    private suspend fun performQuietAutoSync() {
        if (!syncMutex.tryLock()) return
        try {
            if (Firebase.auth.currentUser == null || !isOnline.value) return
            _isCloudBusy.value = true
            repository.syncToCloud()
                .onSuccess { summary ->
                    _cloudMeta.value = summary
                    _lastSyncError.value = null
                }
                .onFailure { err ->
                    _lastSyncError.value = err.message ?: "تعذر المزامنة التلقائية"
                }
        } finally {
            _isCloudBusy.value = false
            syncMutex.unlock()
        }
    }

    private suspend fun handleSignedInCrossDeviceSync(user: FirebaseUser, interactiveSignIn: Boolean) {
        if (!isOnline.value) {
            refreshCloudMetaQuietly()
            return
        }
        if (!syncMutex.tryLock()) return
        try {
            _isCloudBusy.value = true
            val meta = repository.fetchCloudMeta().getOrNull()
            _cloudMeta.value = meta
            val hasLocal = repository.hasAnyLocalStationData()
            val cloudHasData = meta != null &&
                (meta.subscriberCount + meta.operationCount + meta.planCount + meta.scheduleCount + meta.financeCount > 0)
            val settings = stationSettings.value

            when {
                !hasLocal && cloudHasData -> {
                    repository.restoreFromCloud()
                        .onSuccess { summary ->
                            _cloudMeta.value = summary
                            _lastSyncError.value = null
                            _snackbarMessages.emit(
                                "تم استرجاع بيانات محطتك المرتبطة بالإيميل تلقائياً (${summary.subscriberCount} مشترك)"
                            )
                        }
                        .onFailure { err ->
                            _lastSyncError.value = err.message
                        }
                }
                meta == null && hasLocal && settings.autoSyncEnabled -> {
                    repository.syncToCloud()
                        .onSuccess { summary ->
                            _cloudMeta.value = summary
                            _lastSyncError.value = null
                            if (interactiveSignIn) {
                                _snackbarMessages.emit(
                                    "تم ربط الإيميل ومزامنة بيانات المحطة تلقائياً (${summary.subscriberCount} مشترك)"
                                )
                            }
                        }
                        .onFailure { err ->
                            repository.markPendingCloudSync(true)
                            _lastSyncError.value = err.message
                        }
                }
                hasLocal && settings.autoSyncEnabled && settings.pendingCloudSync &&
                    (settings.lastSyncedEmail.isBlank() || settings.lastSyncedEmail.equals(user.email ?: "", ignoreCase = true)) -> {
                    repository.syncToCloud()
                        .onSuccess { summary ->
                            _cloudMeta.value = summary
                            _lastSyncError.value = null
                        }
                        .onFailure { err ->
                            _lastSyncError.value = err.message
                        }
                }
            }
        } finally {
            _isCloudBusy.value = false
            syncMutex.unlock()
        }
    }

    fun setAutoSyncEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.setAutoSyncEnabled(enabled)
            if (enabled && Firebase.auth.currentUser != null && isOnline.value && stationSettings.value.pendingCloudSync) {
                performQuietAutoSync()
            }
        }
    }

    fun attemptSilentSignInOnStartup(context: Context) {
        viewModelScope.launch {
            val user = GoogleAuthHelper.attemptSilentAutoSignIn(context)
            if (user != null) {
                repository.saveCachedSession(
                    uid = user.uid,
                    displayName = user.displayName ?: user.email ?: "مستخدم Google",
                    email = user.email ?: ""
                )
            }
        }
    }

    fun signInWithGoogle(activity: Activity) {
        viewModelScope.launch {
            _isSigningIn.value = true
            when (val outcome = GoogleAuthHelper.signInInteractive(activity)) {
                is GoogleAuthHelper.SignInOutcome.Success -> {
                    val u = outcome.user
                    if (u != null) {
                        lastAutoCheckedUid = u.uid
                        repository.saveCachedSession(
                            uid = u.uid,
                            displayName = u.displayName ?: u.email ?: "مستخدم Google",
                            email = u.email ?: ""
                        )
                        _snackbarMessages.emit("تم ربط الإيميل: ${u.email ?: u.displayName ?: "Google"}")
                        handleSignedInCrossDeviceSync(u, interactiveSignIn = true)
                    }
                }
                GoogleAuthHelper.SignInOutcome.Cancelled -> {
                    _snackbarMessages.emit("تم إلغاء الربط بالإيميل — التطبيق يعمل أوفلاين بالكامل")
                }
                is GoogleAuthHelper.SignInOutcome.Error -> {
                    _snackbarMessages.emit(outcome.message)
                }
            }
            _isSigningIn.value = false
        }
    }

    fun signOut(context: Context) {
        viewModelScope.launch {
            GoogleAuthHelper.signOut(context)
            repository.clearCachedSession()
            lastAutoCheckedUid = null
            _cloudMeta.value = null
            _lastSyncError.value = null
            _snackbarMessages.emit("تم تسجيل الخروج مع بقاء جميع بياناتك محفوظة محلياً")
        }
    }

    private fun refreshCloudMetaQuietly() {
        viewModelScope.launch {
            if (!isOnline.value) return@launch
            repository.fetchCloudMeta().onSuccess { meta ->
                _cloudMeta.value = meta
            }
        }
    }

    fun syncToCloud() {
        viewModelScope.launch {
            if (!isOnline.value) {
                repository.markPendingCloudSync(true)
                _snackbarMessages.emit("لا يوجد اتصال بالإنترنت حالياً — سيتم الرفع تلقائياً عند توفر الشبكة")
                return@launch
            }
            if (!syncMutex.tryLock()) return@launch
            try {
                _isCloudBusy.value = true
                repository.syncToCloud()
                    .onSuccess { summary ->
                        _cloudMeta.value = summary
                        _lastSyncError.value = null
                        _snackbarMessages.emit(
                            "تمت مزامنة كافة البيانات مع الإيميل (${summary.subscriberCount} مشترك، ${summary.scheduleCount} سجل، ${summary.operationCount} صيانة وTDS)"
                        )
                    }
                    .onFailure {
                        repository.markPendingCloudSync(true)
                        _lastSyncError.value = it.message ?: "تعذر المزامنة السحابية"
                        _snackbarMessages.emit("تعذر المزامنة السحابية: ${it.message ?: "تحقق من الإنترنت"}")
                    }
            } finally {
                _isCloudBusy.value = false
                syncMutex.unlock()
            }
        }
    }

    fun restoreFromCloud() {
        viewModelScope.launch {
            if (!isOnline.value) {
                _snackbarMessages.emit("يرجى الاتصال بالإنترنت لاسترجاع البيانات من الإيميل")
                return@launch
            }
            if (!syncMutex.tryLock()) return@launch
            try {
                _isCloudBusy.value = true
                repository.restoreFromCloud()
                    .onSuccess { summary ->
                        _cloudMeta.value = summary
                        _lastSyncError.value = null
                        _snackbarMessages.emit(
                            "تم استرجاع جميع بيانات المحطة من الإيميل (${summary.subscriberCount} مشترك، ${summary.scheduleCount} سجل، ${summary.operationCount} صيانة وTDS)"
                        )
                    }
                    .onFailure {
                        _lastSyncError.value = it.message ?: "تعذر الاستعادة من السحابة"
                        _snackbarMessages.emit("تعذر الاستعادة من الإيميل: ${it.message ?: "تحقق من الإنترنت"}")
                    }
            } finally {
                _isCloudBusy.value = false
                syncMutex.unlock()
            }
        }
    }

    private fun startOfTodayMillis(): Long = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    private fun endOfTodayMillis(): Long = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 23)
        set(Calendar.MINUTE, 59)
        set(Calendar.SECOND, 59)
        set(Calendar.MILLISECOND, 999)
    }.timeInMillis

    private fun startOfMonthMillis(): Long = Calendar.getInstance().apply {
        set(Calendar.DAY_OF_MONTH, 1)
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis
}
