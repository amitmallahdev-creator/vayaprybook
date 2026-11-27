package com.example.ui.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.GymBookApp
import com.example.core.config.AccentColorPreset
import com.example.core.config.BusinessType
import com.example.core.config.ModuleRegistry
import com.example.core.util.AppLanguage
import com.example.core.util.DateUtils
import com.example.core.util.ImageUtils
import com.example.core.util.SecurityUtils
import com.example.data.datastore.AppSettings
import com.example.data.datastore.GymProfile
import com.example.data.datastore.MessageTemplates
import com.example.data.datastore.ModuleConfigSettings
import com.example.data.datastore.OptionalModule
import com.example.data.datastore.PaymentSettings
import com.example.data.datastore.ReminderSettings
import com.example.data.datastore.SecuritySettings
import com.example.data.local.entity.AttendanceEntity
import com.example.data.local.entity.BatchEntity
import com.example.data.local.entity.EnquiryEntity
import com.example.data.local.entity.ExpenseEntity
import com.example.data.local.entity.ExtraChargeEntity
import com.example.data.local.entity.MemberEntity
import com.example.data.local.entity.MemberFreezeEntity
import com.example.data.local.entity.PaymentEntity
import com.example.data.local.entity.PlanEntity
import com.example.data.local.entity.ProductEntity
import com.example.data.local.entity.ProductSaleEntity
import com.example.data.local.entity.ReminderLogEntity
import com.example.data.local.entity.RenewalHistoryEntity
import com.example.data.local.entity.ShopCustomerEntity
import com.example.data.local.entity.ShopItemEntity
import com.example.data.local.entity.TrainerEntity
import com.example.domain.logic.MemberFinancialSummary
import com.example.domain.logic.MemberStatus
import com.example.domain.logic.MemberStatusCalculator
import com.example.ui.theme.TextSizePreset
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class MemberSortOption { NAME, JOIN_DATE, DUE_DATE, BALANCE }

data class DashboardMetrics(
    val todayCollection: Double = 0.0,
    val monthCollection: Double = 0.0,
    val totalPendingDues: Double = 0.0,
    val dueTodayCount: Int = 0,
    val overdueCount: Int = 0,
    val expiring7DaysCount: Int = 0,
    val newJoinsMonthCount: Int = 0,
    val activeMembersCount: Int = 0,
    val todayCheckInCount: Int = 0,
    val monthlyProfit: Double = 0.0,
    val sixMonthSeries: List<Pair<String, Double>> = emptyList()
)

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as GymBookApp
    val prefs = app.container.preferences
    val repo = app.container.repository
    val moduleRepo = app.container.moduleRepository
    val shopRepo = app.container.shopRepository

    val settings: StateFlow<AppSettings> = repo.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppSettings())

    val activeBusinessId: StateFlow<String> = prefs.activeBusinessIdFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "")

    val plans: StateFlow<List<PlanEntity>> = repo.activePlansFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val rawMembers: StateFlow<List<MemberEntity>> = repo.activeMembersFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val archivedMembers: StateFlow<List<MemberEntity>> = repo.archivedMembersFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val payments: StateFlow<List<PaymentEntity>> = repo.allPaymentsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val reminderLogs: StateFlow<List<ReminderLogEntity>> = repo.allReminderLogsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Optional module flows
    val attendance: StateFlow<List<AttendanceEntity>> = moduleRepo.attendanceFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val freezes: StateFlow<List<MemberFreezeEntity>> = moduleRepo.freezesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val renewals: StateFlow<List<RenewalHistoryEntity>> = moduleRepo.renewalsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val expenses: StateFlow<List<ExpenseEntity>> = moduleRepo.expensesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val trainers: StateFlow<List<TrainerEntity>> = moduleRepo.trainersFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val batches: StateFlow<List<BatchEntity>> = moduleRepo.batchesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val enquiries: StateFlow<List<EnquiryEntity>> = moduleRepo.enquiriesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val products: StateFlow<List<ProductEntity>> = moduleRepo.productsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val productSales: StateFlow<List<ProductSaleEntity>> = moduleRepo.productSalesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val extraCharges: StateFlow<List<ExtraChargeEntity>> = moduleRepo.extraChargesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Shop-specific flows (isolated from Gym/Tuition entities)
    val shopItems: StateFlow<List<ShopItemEntity>> = combine(prefs.activeBusinessIdFlow, settings) { bizId, st ->
        bizId to BusinessType.fromKeyOrNull(st.businessType)
    }.flatMapLatest { (bizId, bt) ->
        if (bt?.isShopBusiness == true) shopRepo.observeItems(bizId) else flowOf(emptyList())
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val shopCustomers: StateFlow<List<ShopCustomerEntity>> = combine(prefs.activeBusinessIdFlow, settings) { bizId, st ->
        bizId to BusinessType.fromKeyOrNull(st.businessType)
    }.flatMapLatest { (bizId, bt) ->
        if (bt?.isShopBusiness == true) shopRepo.observeCustomers(bizId) else flowOf(emptyList())
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val memberSummaries: StateFlow<List<MemberFinancialSummary>> = combine(
        rawMembers,
        plans,
        settings,
        extraCharges
    ) { members, planList, currentSettings, extras ->
        val bt = BusinessType.fromKeyOrNull(currentSettings.businessType)
        if (bt == null || bt.isShopBusiness) return@combine emptyList()
        val planMap = planList.associateBy { it.id }
        val extrasByMember = extras.filter { !it.settled }.groupBy { it.memberId }
        members.map { member ->
            val pendingExtras = extrasByMember[member.id]?.sumOf { it.amount } ?: 0.0
            MemberStatusCalculator.calculate(
                member = member,
                plan = member.planId?.let { planMap[it] },
                settings = currentSettings,
                pendingExtrasAmount = pendingExtras
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val dashboardMetrics: StateFlow<DashboardMetrics> = combine(
        memberSummaries,
        payments,
        attendance,
        expenses,
        combine(productSales, settings) { sales, st -> sales to st }
    ) { summaries, allPayments, allAttendance, allExpenses, (sales, st) ->
        val bt = BusinessType.fromKeyOrNull(st.businessType)
        if (bt == null || bt.isShopBusiness) return@combine DashboardMetrics()

        val now = System.currentTimeMillis()
        val todayStart = DateUtils.startOfDay(now)
        val todayEnd = DateUtils.endOfDay(now)
        val monthStart = DateUtils.startOfMonth(now)
        val sevenDaysLater = DateUtils.addDays(todayStart, 7)

        val productsAllowed = ModuleRegistry.isModuleAllowed(bt, OptionalModule.PRODUCTS) && st.features.products
        val expensesAllowed = ModuleRegistry.isModuleAllowed(bt, OptionalModule.EXPENSES) && st.features.expenses

        val todaySales = if (productsAllowed) {
            sales.filter { it.date in todayStart..todayEnd }.sumOf { it.totalAmount }
        } else 0.0
        val monthSales = if (productsAllowed) {
            sales.filter { it.date >= monthStart }.sumOf { it.totalAmount }
        } else 0.0

        val todayColl = allPayments.filter { it.date in todayStart..todayEnd }.sumOf { it.amount } + todaySales
        val monthColl = allPayments.filter { it.date >= monthStart }.sumOf { it.amount } + monthSales
        val monthExp = if (expensesAllowed) {
            allExpenses.filter { it.date >= monthStart }.sumOf { it.amount }
        } else 0.0

        val pendingDues = summaries.filter { it.isDueOrOverdueNow }.sumOf { it.remainingBalanceForCycle }
        val dueToday = summaries.count {
            it.status != MemberStatus.FROZEN &&
                it.status != MemberStatus.INACTIVE &&
                DateUtils.startOfDay(it.member.nextDueDate) == todayStart &&
                it.remainingBalanceForCycle > 0.0
        }
        val overdue = summaries.count { it.status == MemberStatus.OVERDUE && it.remainingBalanceForCycle > 0.0 }
        val expiring7 = summaries.count {
            val d = DateUtils.startOfDay(it.member.nextDueDate)
            it.status != MemberStatus.FROZEN &&
                it.status != MemberStatus.INACTIVE &&
                d in todayStart..sevenDaysLater
        }
        val newJoins = summaries.count { it.member.joinDate >= monthStart }
        val activeCount = summaries.count {
            it.status == MemberStatus.ACTIVE || it.status == MemberStatus.DUE_SOON
        }
        val todayCheckIns = allAttendance.count { it.dateDayMillis == todayStart }

        val cal = java.util.Calendar.getInstance()
        val series = (5 downTo 0).map { monthsAgo ->
            val mCal = (cal.clone() as java.util.Calendar).apply {
                set(java.util.Calendar.DAY_OF_MONTH, 1)
                set(java.util.Calendar.HOUR_OF_DAY, 0)
                set(java.util.Calendar.MINUTE, 0)
                set(java.util.Calendar.SECOND, 0)
                set(java.util.Calendar.MILLISECOND, 0)
                add(java.util.Calendar.MONTH, -monthsAgo)
            }
            val start = mCal.timeInMillis
            val endCal = (mCal.clone() as java.util.Calendar).apply { add(java.util.Calendar.MONTH, 1) }
            val end = endCal.timeInMillis
            val sum = allPayments.filter { it.date in start until end }.sumOf { it.amount }.coerceAtLeast(0.0)
            DateUtils.formatMonthYear(start) to sum
        }

        DashboardMetrics(
            todayCollection = todayColl,
            monthCollection = monthColl,
            totalPendingDues = pendingDues,
            dueTodayCount = dueToday,
            overdueCount = overdue,
            expiring7DaysCount = expiring7,
            newJoinsMonthCount = newJoins,
            activeMembersCount = activeCount,
            todayCheckInCount = todayCheckIns,
            monthlyProfit = monthColl - monthExp,
            sixMonthSeries = series
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DashboardMetrics())

    val quickStartCollapsed: StateFlow<Boolean> = prefs.quickStartCollapsedFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    private val _isLocked = MutableStateFlow(false)
    val isLocked: StateFlow<Boolean> = _isLocked.asStateFlow()

    private val _isStaffMode = MutableStateFlow(false)
    val isStaffMode: StateFlow<Boolean> = _isStaffMode.asStateFlow()

    fun setLanguage(lang: AppLanguage) = viewModelScope.launch { prefs.setLanguage(lang) }
    fun setThemeMode(mode: ThemeMode) = viewModelScope.launch { prefs.setThemeMode(mode) }
    fun setAccentPreset(preset: AccentColorPreset) = viewModelScope.launch { prefs.setAccentPreset(preset) }
    fun setTextSize(preset: TextSizePreset) = viewModelScope.launch { prefs.setTextSize(preset) }
    fun toggleHideAmounts() = viewModelScope.launch { prefs.toggleHideAmounts() }
    fun setSetupCompleted(completed: Boolean) = viewModelScope.launch { prefs.setSetupCompleted(completed) }
    fun markNotificationPromptShown() = viewModelScope.launch { prefs.setNotificationPromptShown(true) }
    fun setSyncMemberPhotos(enabled: Boolean) = viewModelScope.launch { prefs.setSyncMemberPhotos(enabled) }

    fun setBusinessType(type: BusinessType) = viewModelScope.launch {
        prefs.setBusinessType(type.key)
        if (!type.isShopBusiness) {
            repo.ensureDefaultPlansSeeded(prefs.getActiveBusinessId(), type)
        }
    }

    fun toggleQuickStartItem(itemId: String, done: Boolean) = viewModelScope.launch {
        prefs.markQuickStartCompleted(itemId, done)
    }
    fun setQuickStartCollapsed(collapsed: Boolean) = viewModelScope.launch {
        prefs.setQuickStartCollapsed(collapsed)
    }

    fun updateProfile(profile: GymProfile) = viewModelScope.launch { prefs.updateProfile(profile) }
    fun updatePaymentSettings(payment: PaymentSettings) = viewModelScope.launch { prefs.updatePaymentSettings(payment) }
    fun updateReminderSettings(reminder: ReminderSettings) = viewModelScope.launch { prefs.updateReminderSettings(reminder) }
    fun updateSecuritySettings(security: SecuritySettings) = viewModelScope.launch { prefs.updateSecuritySettings(security) }
    fun updateModuleConfig(config: ModuleConfigSettings) = viewModelScope.launch { prefs.updateModuleConfig(config) }
    fun updateTemplates(templates: MessageTemplates) = viewModelScope.launch { prefs.updateTemplates(templates) }

    fun setFeatureToggle(module: OptionalModule, enabled: Boolean) = viewModelScope.launch {
        val bt = BusinessType.fromKeyOrNull(settings.value.businessType) ?: return@launch
        if (!ModuleRegistry.isModuleAllowed(bt, module)) return@launch
        prefs.setFeatureToggle(module, enabled)
        if (module == OptionalModule.BATCHES && enabled) {
            moduleRepo.ensureDefaultBatchesSeeded()
        }
    }

    fun refreshRemindersSchedule() {
        com.example.notifications.ReminderScheduler.rescheduleAll(app, settings.value)
    }

    suspend fun saveCompressedImage(uri: Uri, subDir: String): String? {
        return ImageUtils.saveCompressedImageFromUri(app, uri, subDir)
    }

    fun upsertPlan(plan: PlanEntity) = viewModelScope.launch { repo.upsertPlan(plan) }
    fun deletePlan(planId: String) = viewModelScope.launch { repo.deletePlan(planId) }

    fun archiveMember(memberId: String) = viewModelScope.launch { repo.archiveMember(memberId) }
    fun restoreMember(memberId: String) = viewModelScope.launch { repo.restoreMember(memberId) }

    fun loadSampleData() = viewModelScope.launch { repo.loadSampleData() }
    fun removeSampleData() = viewModelScope.launch { repo.removeSampleData() }

    fun logReminder(memberId: String, channel: String, amount: Double, preview: String) = viewModelScope.launch {
        repo.logReminderSent(memberId, channel, amount, preview)
    }

    // Shop CRUD actions
    fun upsertShopItem(item: ShopItemEntity) = viewModelScope.launch { shopRepo.upsertItem(item) }
    fun deleteShopItem(id: String) = viewModelScope.launch { shopRepo.deleteItem(id) }
    fun upsertShopCustomer(customer: ShopCustomerEntity) = viewModelScope.launch { shopRepo.upsertCustomer(customer) }
    fun deleteShopCustomer(id: String) = viewModelScope.launch { shopRepo.deleteCustomer(id) }

    // Debug-only verification helpers
    fun debugSwitchBusinessType(type: BusinessType) = viewModelScope.launch {
        if (!com.example.BuildConfig.DEBUG) return@launch
        prefs.setBusinessType(type.key)
        if (!type.isShopBusiness) {
            repo.ensureDefaultPlansSeeded(prefs.getActiveBusinessId(), type)
        }
        com.example.notifications.NotificationHelper.cancelAllBusinessNotifications(app)
    }

    fun debugResetLocalData() = viewModelScope.launch {
        if (!com.example.BuildConfig.DEBUG) return@launch
        app.container.backupManager.clearAllData()
        com.example.notifications.NotificationHelper.cancelAllBusinessNotifications(app)
    }

    fun unlockWithPin(pin: String): Boolean {
        val sec = settings.value.security
        if (sec.pinEnabled && SecurityUtils.verifyPin(pin, sec.pinHash)) {
            _isLocked.value = false
            _isStaffMode.value = false
            return true
        }
        if (sec.staffPinEnabled && SecurityUtils.verifyPin(pin, sec.staffPinHash)) {
            _isLocked.value = false
            _isStaffMode.value = true
            return true
        }
        return false
    }

    fun unlockViaBiometric() {
        _isLocked.value = false
        _isStaffMode.value = false
    }

    fun lockNow() {
        if (settings.value.security.pinEnabled || settings.value.security.staffPinEnabled) {
            _isLocked.value = true
        }
    }
}
