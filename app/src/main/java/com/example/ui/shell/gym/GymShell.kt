package com.example.ui.shell.gym

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.GymBookApp
import com.example.R
import com.example.core.config.BusinessType
import com.example.core.config.ModuleRegistry
import com.example.data.datastore.OptionalModule
import com.example.data.local.entity.PaymentEntity
import com.example.data.repository.ModuleRepository
import com.example.domain.logic.MemberFinancialSummary
import com.example.domain.logic.MemberStatus
import com.example.notifications.NotificationHelper
import com.example.ui.components.SyncDetailsModalDialog
import com.example.ui.screens.AddEditMemberScreen
import com.example.ui.screens.ArchivedMembersScreen
import com.example.ui.screens.AttendanceModuleScreen
import com.example.ui.screens.BatchesModuleScreen
import com.example.ui.screens.BirthdaysBroadcastModuleScreen
import com.example.ui.screens.CollectFeeScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.DueListScreen
import com.example.ui.screens.EnquiriesModuleScreen
import com.example.ui.screens.ExpensesModuleScreen
import com.example.ui.screens.ExtrasModuleScreen
import com.example.ui.screens.FreezeModuleScreen
import com.example.ui.screens.HelpScreen
import com.example.ui.screens.LateFeeModuleScreen
import com.example.ui.screens.MeasurementsModuleScreen
import com.example.ui.screens.MemberDetailScreen
import com.example.ui.screens.MembersScreen
import com.example.ui.screens.MoreScreen
import com.example.ui.screens.OverdueReminderQueueDialog
import com.example.ui.screens.PaymentsScreen
import com.example.ui.screens.PlansScreen
import com.example.ui.screens.ProductsSalesModuleScreen
import com.example.ui.screens.ReceiptDialog
import com.example.ui.screens.ReferralModuleScreen
import com.example.ui.screens.RemindBottomSheet
import com.example.ui.screens.RenewalModuleScreen
import com.example.ui.screens.ReportsScreen
import com.example.ui.screens.SettingsRootScreen
import com.example.ui.screens.SettingsSection
import com.example.ui.screens.TrainersModuleScreen
import com.example.ui.theme.LocalGymColors
import com.example.ui.viewmodel.CloudAuthViewModel
import com.example.ui.viewmodel.CloudUiState
import com.example.ui.viewmodel.MainViewModel
import kotlinx.coroutines.launch

sealed class GymRoute(val key: String) {
    data object Home : GymRoute("home")
    data object Members : GymRoute("members")
    data class Collect(val memberId: String? = null) : GymRoute("collect")
    data object Payments : GymRoute("payments")
    data object More : GymRoute("more")
    data class MemberDetail(val memberId: String) : GymRoute("member_detail")
    data class AddEditMember(
        val memberId: String? = null,
        val prefillName: String = "",
        val prefillPhone: String = ""
    ) : GymRoute("add_edit_member")
    data object ArchivedMembers : GymRoute("archived_members")
    data object DueList : GymRoute("due_list")
    data object Plans : GymRoute("plans")
    data class Settings(val section: SettingsSection = SettingsSection.HUB) : GymRoute("settings")
    data object Help : GymRoute("help")
    data object Reports : GymRoute("reports")
    data class ModuleScreen(val module: OptionalModule, val memberId: String? = null) :
        GymRoute("module:${module.key}")
}

@Composable
fun GymShellScaffold(
    viewModel: MainViewModel,
    cloudViewModel: CloudAuthViewModel,
    cloudSession: CloudUiState.GymReady?,
    onRefreshSubscription: () -> Unit,
    onSignOut: () -> Unit,
    initialNavTarget: String?
) {
    val context = LocalContext.current
    val app = context.applicationContext as GymBookApp
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val plans by viewModel.plans.collectAsStateWithLifecycle()
    val summaries by viewModel.memberSummaries.collectAsStateWithLifecycle()
    val archivedMembers by viewModel.archivedMembers.collectAsStateWithLifecycle()
    val payments by viewModel.payments.collectAsStateWithLifecycle()
    val reminderLogs by viewModel.reminderLogs.collectAsStateWithLifecycle()
    val metrics by viewModel.dashboardMetrics.collectAsStateWithLifecycle()
    val isStaffMode by viewModel.isStaffMode.collectAsStateWithLifecycle()
    val syncState by cloudViewModel.syncState.collectAsStateWithLifecycle()
    val manualUpdateCheckStatus by cloudViewModel.manualUpdateCheckStatus.collectAsStateWithLifecycle()
    val openBackupEventId by cloudViewModel.openBackupEventId.collectAsStateWithLifecycle()
    val quickStartCollapsed by viewModel.quickStartCollapsed.collectAsStateWithLifecycle()

    val attendance by viewModel.attendance.collectAsStateWithLifecycle()
    val freezes by viewModel.freezes.collectAsStateWithLifecycle()
    val renewals by viewModel.renewals.collectAsStateWithLifecycle()
    val expenses by viewModel.expenses.collectAsStateWithLifecycle()
    val trainers by viewModel.trainers.collectAsStateWithLifecycle()
    val batches by viewModel.batches.collectAsStateWithLifecycle()
    val enquiries by viewModel.enquiries.collectAsStateWithLifecycle()
    val products by viewModel.products.collectAsStateWithLifecycle()
    val productSales by viewModel.productSales.collectAsStateWithLifecycle()
    val extraCharges by viewModel.extraCharges.collectAsStateWithLifecycle()

    val backupManager = app.container.backupManager

    var currentRoute by remember {
        mutableStateOf<GymRoute>(
            when (initialNavTarget) {
                "due_list" -> GymRoute.DueList
                "backup" -> GymRoute.Settings(SettingsSection.DATA)
                else -> GymRoute.Home
            }
        )
    }

    fun navigateGuarded(target: GymRoute) {
        val guardedKey = ModuleRegistry.guardRouteKey(target.key, BusinessType.GYM, isStaffMode)
        currentRoute = if (guardedKey == target.key) target else GymRoute.Home
    }

    var memberFilter by remember { mutableStateOf<MemberStatus?>(null) }
    var receiptToShow by remember { mutableStateOf<PaymentEntity?>(null) }
    var remindTarget by remember { mutableStateOf<MemberFinancialSummary?>(null) }
    var overdueQueueList by remember { mutableStateOf<List<MemberFinancialSummary>?>(null) }
    var showSyncDetails by remember { mutableStateOf(false) }

    LaunchedEffect(openBackupEventId) {
        if (openBackupEventId > 0L) {
            navigateGuarded(GymRoute.Settings(SettingsSection.DATA))
            cloudViewModel.consumeOpenBackupEvent()
        }
    }

    LaunchedEffect(syncState.conflictNotice) {
        val msg = syncState.conflictNotice
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            cloudViewModel.clearSyncConflictNotice()
        }
    }
    LaunchedEffect(syncState.restoreCompletedMessage) {
        val msg = syncState.restoreCompletedMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            cloudViewModel.clearRestoreCompletedMessage()
        }
    }

    fun handleQuickStartDestination(dest: String) {
        when (dest) {
            "settings_profile" -> navigateGuarded(GymRoute.Settings(SettingsSection.PROFILE))
            "settings_payment" -> navigateGuarded(GymRoute.Settings(SettingsSection.PAYMENTS))
            "plans" -> navigateGuarded(GymRoute.Plans)
            "add_member" -> navigateGuarded(GymRoute.AddEditMember(null))
            "collect" -> navigateGuarded(GymRoute.Collect(null))
        }
    }

    var showFirstLaunchNotifDialog by remember {
        mutableStateOf(
            settings.setupCompleted &&
                !settings.notificationPromptShown &&
                !NotificationHelper.hasNotificationPermission(context)
        )
    }

    val notifPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        viewModel.markNotificationPromptShown()
    }

    LaunchedEffect(settings.setupCompleted, settings.notificationPromptShown) {
        if (settings.setupCompleted &&
            !settings.notificationPromptShown &&
            !NotificationHelper.hasNotificationPermission(context)
        ) {
            showFirstLaunchNotifDialog = true
        }
    }

    BackHandler(enabled = currentRoute != GymRoute.Home) {
        currentRoute = when (currentRoute) {
            is GymRoute.MemberDetail,
            is GymRoute.AddEditMember,
            GymRoute.ArchivedMembers -> GymRoute.Members
            is GymRoute.Collect,
            GymRoute.DueList -> GymRoute.Home
            GymRoute.Plans -> GymRoute.Settings(SettingsSection.HUB)
            is GymRoute.Settings,
            GymRoute.Help,
            GymRoute.Reports,
            is GymRoute.ModuleScreen -> GymRoute.More
            else -> GymRoute.Home
        }
    }

    val showBottomBar = currentRoute in listOf(
        GymRoute.Home,
        GymRoute.Members,
        GymRoute.Payments,
        GymRoute.More
    ) || (currentRoute is GymRoute.Collect && (currentRoute as GymRoute.Collect).memberId == null)

    val gymColors = LocalGymColors.current

    Scaffold(
        containerColor = gymColors.screenBackground,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            if (showBottomBar) {
                NavigationBar(
                    containerColor = gymColors.cardBackground,
                    tonalElevation = 2.dp
                ) {
                    val navColors = NavigationBarItemDefaults.colors(
                        selectedIconColor = gymColors.accent,
                        selectedTextColor = gymColors.accent,
                        indicatorColor = gymColors.accentPill,
                        unselectedIconColor = gymColors.secondaryText,
                        unselectedTextColor = gymColors.secondaryText
                    )
                    NavigationBarItem(
                        selected = currentRoute == GymRoute.Home,
                        onClick = { navigateGuarded(GymRoute.Home) },
                        icon = {
                            Icon(
                                if (currentRoute == GymRoute.Home) Icons.Filled.Home else Icons.Outlined.Home,
                                contentDescription = stringResource(R.string.nav_home)
                            )
                        },
                        label = { Text(stringResource(R.string.nav_home), maxLines = 1) },
                        modifier = Modifier.testTag("gym_nav_home"),
                        colors = navColors
                    )
                    NavigationBarItem(
                        selected = currentRoute == GymRoute.Members,
                        onClick = { memberFilter = null; navigateGuarded(GymRoute.Members) },
                        icon = {
                            Icon(
                                if (currentRoute == GymRoute.Members) Icons.Filled.People else Icons.Outlined.People,
                                contentDescription = stringResource(R.string.nav_members)
                            )
                        },
                        label = { Text(stringResource(R.string.nav_members), maxLines = 1) },
                        modifier = Modifier.testTag("gym_nav_members"),
                        colors = navColors
                    )
                    NavigationBarItem(
                        selected = currentRoute is GymRoute.Collect,
                        onClick = { navigateGuarded(GymRoute.Collect(null)) },
                        icon = {
                            Icon(
                                if (currentRoute is GymRoute.Collect) Icons.Filled.AccountBalanceWallet else Icons.Outlined.AccountBalanceWallet,
                                contentDescription = stringResource(R.string.nav_collect)
                            )
                        },
                        label = { Text(stringResource(R.string.nav_collect), maxLines = 1) },
                        modifier = Modifier.testTag("gym_nav_collect"),
                        colors = navColors
                    )
                    NavigationBarItem(
                        selected = currentRoute == GymRoute.Payments,
                        onClick = { navigateGuarded(GymRoute.Payments) },
                        icon = {
                            Icon(
                                if (currentRoute == GymRoute.Payments) Icons.Filled.ReceiptLong else Icons.Outlined.ReceiptLong,
                                contentDescription = stringResource(R.string.nav_payments)
                            )
                        },
                        label = { Text(stringResource(R.string.nav_payments), maxLines = 1) },
                        modifier = Modifier.testTag("gym_nav_payments"),
                        colors = navColors
                    )
                    NavigationBarItem(
                        selected = currentRoute == GymRoute.More,
                        onClick = { navigateGuarded(GymRoute.More) },
                        icon = {
                            Icon(
                                if (currentRoute == GymRoute.More) Icons.Filled.GridView else Icons.Outlined.GridView,
                                contentDescription = stringResource(R.string.nav_more)
                            )
                        },
                        label = { Text(stringResource(R.string.nav_more), maxLines = 1) },
                        modifier = Modifier.testTag("gym_nav_more"),
                        colors = navColors
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (val route = currentRoute) {
                GymRoute.Home -> DashboardScreen(
                    metrics = metrics,
                    settings = settings,
                    isStaffMode = isStaffMode,
                    hasNotificationPermission = NotificationHelper.hasNotificationPermission(context),
                    todayCheckInCount = metrics.todayCheckInCount,
                    monthlyProfit = metrics.monthlyProfit,
                    syncState = syncState,
                    quickStartCollapsed = quickStartCollapsed,
                    onOpenSyncDetails = { showSyncDetails = true },
                    onToggleQuickStartCollapsed = { viewModel.setQuickStartCollapsed(!quickStartCollapsed) },
                    onToggleQuickStartItem = { id, done -> viewModel.toggleQuickStartItem(id, done) },
                    onQuickStartDestination = ::handleQuickStartDestination,
                    onToggleHideAmounts = { viewModel.toggleHideAmounts() },
                    onOpenDueList = { navigateGuarded(GymRoute.DueList) },
                    onOpenMembersFilter = { st -> memberFilter = st; navigateGuarded(GymRoute.Members) },
                    onOpenPayments = { navigateGuarded(GymRoute.Payments) },
                    onOpenBackup = { navigateGuarded(GymRoute.Settings(SettingsSection.DATA)) },
                    onOpenNotifSettings = { navigateGuarded(GymRoute.Settings(SettingsSection.REMINDERS)) },
                    onOpenAttendance = { navigateGuarded(GymRoute.ModuleScreen(OptionalModule.ATTENDANCE)) },
                    onOpenExpenses = { navigateGuarded(GymRoute.ModuleScreen(OptionalModule.EXPENSES)) },
                    onCollectFee = { navigateGuarded(GymRoute.Collect(null)) },
                    onAddMember = { navigateGuarded(GymRoute.AddEditMember(null)) },
                    onLoadSampleData = { viewModel.loadSampleData() }
                )

                GymRoute.Members -> MembersScreen(
                    summaries = summaries,
                    settings = settings,
                    trainers = trainers,
                    batches = batches,
                    initialFilter = memberFilter,
                    onAddMember = { navigateGuarded(GymRoute.AddEditMember(null)) },
                    onOpenMember = { id -> navigateGuarded(GymRoute.MemberDetail(id)) },
                    onOpenArchived = { navigateGuarded(GymRoute.ArchivedMembers) },
                    onLoadSampleData = { viewModel.loadSampleData() },
                    onRemoveSampleData = { viewModel.removeSampleData() }
                )

                is GymRoute.Collect -> CollectFeeScreen(
                    preselectedMemberId = route.memberId,
                    summaries = summaries,
                    settings = settings,
                    viewModel = viewModel,
                    onOpenReceipt = {
                        viewModel.refreshRemindersSchedule()
                        receiptToShow = it
                    },
                    onBack = { currentRoute = GymRoute.Home }
                )

                GymRoute.Payments -> PaymentsScreen(
                    payments = payments,
                    summaries = summaries,
                    settings = settings,
                    isStaffMode = isStaffMode,
                    viewModel = viewModel,
                    onOpenReceipt = { receiptToShow = it },
                    onOpenReports = { navigateGuarded(GymRoute.Reports) }
                )

                GymRoute.More -> MoreScreen(
                    settings = settings,
                    isStaffMode = isStaffMode,
                    onOpenSettings = { navigateGuarded(GymRoute.Settings(SettingsSection.HUB)) },
                    onOpenFeatureSettings = { navigateGuarded(GymRoute.Settings(SettingsSection.FEATURES)) },
                    onOpenReports = { navigateGuarded(GymRoute.Reports) },
                    onOpenDueList = { navigateGuarded(GymRoute.DueList) },
                    onOpenHelp = { navigateGuarded(GymRoute.Help) },
                    onOpenModule = { mod -> navigateGuarded(GymRoute.ModuleScreen(mod)) },
                    onExitStaffMode = { viewModel.lockNow() }
                )

                is GymRoute.MemberDetail -> {
                    val summary = summaries.firstOrNull { it.member.id == route.memberId }
                    MemberDetailScreen(
                        memberId = route.memberId,
                        summary = summary,
                        settings = settings,
                        isStaffMode = isStaffMode,
                        viewModel = viewModel,
                        onCollectFee = { navigateGuarded(GymRoute.Collect(it)) },
                        onRemind = { remindTarget = it },
                        onEdit = { navigateGuarded(GymRoute.AddEditMember(it)) },
                        onArchive = { id ->
                            val name = summary?.member?.name ?: ""
                            viewModel.archiveMember(id)
                            viewModel.refreshRemindersSchedule()
                            currentRoute = GymRoute.Members
                            scope.launch {
                                val res = snackbarHostState.showSnackbar(
                                    message = context.getString(R.string.member_archived_msg, name),
                                    actionLabel = context.getString(R.string.action_undo)
                                )
                                if (res == SnackbarResult.ActionPerformed) {
                                    viewModel.restoreMember(id)
                                }
                            }
                        },
                        onOpenReceipt = { receiptToShow = it },
                        onOpenMemberQr = { id -> navigateGuarded(GymRoute.ModuleScreen(OptionalModule.ATTENDANCE, id)) },
                        onCheckIn = { id ->
                            scope.launch {
                                val res = viewModel.moduleRepo.checkInMember(
                                    memberId = id,
                                    method = "MANUAL",
                                    isExpiredOrOverdue = summary?.status == MemberStatus.OVERDUE
                                )
                                val msg = when (res) {
                                    ModuleRepository.CheckInResult.Success -> "Checked in: ${summary?.member?.name ?: ""}"
                                    ModuleRepository.CheckInResult.AlreadyCheckedInToday -> "Already checked in today"
                                    is ModuleRepository.CheckInResult.BlockedOverdue -> "Blocked: ${res.memberName} is overdue"
                                    is ModuleRepository.CheckInResult.WarnOverdueCheckedIn -> "Checked in (Warning: ${res.memberName} fee overdue)"
                                    ModuleRepository.CheckInResult.MemberNotFound -> "Member not found"
                                }
                                snackbarHostState.showSnackbar(msg)
                            }
                        },
                        onOpenFreeze = { id -> navigateGuarded(GymRoute.ModuleScreen(OptionalModule.FREEZE, id)) },
                        onOpenRenew = { id -> navigateGuarded(GymRoute.ModuleScreen(OptionalModule.RENEWAL, id)) },
                        onOpenMeasurements = { id -> navigateGuarded(GymRoute.ModuleScreen(OptionalModule.MEASUREMENTS, id)) },
                        onOpenExtras = { id -> navigateGuarded(GymRoute.ModuleScreen(OptionalModule.EXTRAS, id)) },
                        onBack = { currentRoute = GymRoute.Members }
                    )
                }

                is GymRoute.AddEditMember -> {
                    val existing = route.memberId?.let { id -> summaries.firstOrNull { it.member.id == id }?.member }
                    AddEditMemberScreen(
                        existingMember = existing,
                        plans = plans,
                        allMembers = summaries.map { it.member },
                        trainers = trainers,
                        batches = batches,
                        settings = settings,
                        viewModel = viewModel,
                        prefillName = route.prefillName,
                        prefillPhone = route.prefillPhone,
                        onSaved = { savedId ->
                            viewModel.refreshRemindersSchedule()
                            currentRoute = GymRoute.MemberDetail(savedId)
                        },
                        onBack = { currentRoute = GymRoute.Members }
                    )
                }

                GymRoute.ArchivedMembers -> ArchivedMembersScreen(
                    archived = archivedMembers,
                    onRestore = { id ->
                        viewModel.restoreMember(id)
                        viewModel.refreshRemindersSchedule()
                    },
                    onBack = { currentRoute = GymRoute.Members }
                )

                GymRoute.DueList -> DueListScreen(
                    summaries = summaries,
                    reminderLogs = reminderLogs,
                    settings = settings,
                    onOpenMember = { navigateGuarded(GymRoute.MemberDetail(it)) },
                    onCollectFee = { navigateGuarded(GymRoute.Collect(it)) },
                    onRemindMember = { remindTarget = it },
                    onOpenOverdueQueue = { overdueQueueList = it },
                    onBack = { currentRoute = GymRoute.Home }
                )

                GymRoute.Plans -> PlansScreen(
                    plans = plans,
                    settings = settings,
                    onSavePlan = { viewModel.upsertPlan(it) },
                    onDeletePlan = { viewModel.deletePlan(it) },
                    onBack = { currentRoute = GymRoute.Settings(SettingsSection.HUB) }
                )

                is GymRoute.Settings -> SettingsRootScreen(
                    initialSection = route.section,
                    settings = settings,
                    viewModel = viewModel,
                    backupManager = backupManager,
                    cloudSession = cloudSession,
                    syncState = syncState,
                    onSyncNow = { cloudViewModel.syncNow() },
                    onRetryFailed = { cloudViewModel.retryFailedSync() },
                    onReDownloadFromCloud = { cloudViewModel.reDownloadFromCloud() },
                    onLoadCloudUsage = { cloudViewModel.getCloudUsageSummary() },
                    onDeleteMyCloudData = { onComplete -> cloudViewModel.deleteMyCloudData(onComplete) },
                    onPushOwnerProfileToCloud = { name, address, phone, gstNumber, drugLicenceNo, gstEnabled ->
                        cloudViewModel.pushOwnerBusinessProfileToCloud(
                            name = name,
                            address = address,
                            phone = phone,
                            gstNumber = gstNumber,
                            drugLicenceNo = drugLicenceNo,
                            gstEnabled = gstEnabled
                        )
                    },
                    onRefreshSubscription = onRefreshSubscription,
                    onSignOut = onSignOut,
                    updateCheckStatus = manualUpdateCheckStatus,
                    onCheckForUpdates = { cloudViewModel.checkForUpdatesNow() },
                    onClearUpdateCheckStatus = { cloudViewModel.clearManualUpdateCheckStatus() },
                    onOpenPlans = { navigateGuarded(GymRoute.Plans) },
                    onOpenModule = { mod -> navigateGuarded(GymRoute.ModuleScreen(mod)) },
                    onOpenHelp = { navigateGuarded(GymRoute.Help) },
                    onBack = { currentRoute = GymRoute.More }
                )

                GymRoute.Help -> HelpScreen(
                    businessType = BusinessType.GYM,
                    onBack = { currentRoute = GymRoute.More }
                )

                GymRoute.Reports -> ReportsScreen(
                    summaries = summaries,
                    archivedMembers = archivedMembers,
                    payments = payments,
                    plans = plans,
                    expenses = expenses,
                    attendance = attendance,
                    trainers = trainers,
                    productSales = productSales,
                    settings = settings,
                    isStaffMode = isStaffMode,
                    onBack = { currentRoute = GymRoute.More }
                )

                is GymRoute.ModuleScreen -> {
                    when (route.module) {
                        OptionalModule.ATTENDANCE -> AttendanceModuleScreen(
                            preselectedMemberId = route.memberId,
                            summaries = summaries,
                            attendanceList = attendance,
                            settings = settings,
                            viewModel = viewModel,
                            onRemindMember = { remindTarget = it },
                            onBack = { currentRoute = GymRoute.More }
                        )
                        OptionalModule.FREEZE -> FreezeModuleScreen(
                            preselectedMemberId = route.memberId,
                            summaries = summaries,
                            freezes = freezes,
                            viewModel = viewModel,
                            onBack = { currentRoute = GymRoute.More }
                        )
                        OptionalModule.RENEWAL -> RenewalModuleScreen(
                            preselectedMemberId = route.memberId,
                            summaries = summaries,
                            plans = plans,
                            renewals = renewals,
                            settings = settings,
                            viewModel = viewModel,
                            onBack = { currentRoute = GymRoute.More }
                        )
                        OptionalModule.EXPENSES -> ExpensesModuleScreen(
                            expenses = expenses,
                            monthCollection = metrics.monthCollection,
                            settings = settings,
                            viewModel = viewModel,
                            onBack = { currentRoute = GymRoute.More }
                        )
                        OptionalModule.TRAINERS -> TrainersModuleScreen(
                            trainers = trainers,
                            summaries = summaries,
                            viewModel = viewModel,
                            onOpenMember = { id -> navigateGuarded(GymRoute.MemberDetail(id)) },
                            onBack = { currentRoute = GymRoute.More }
                        )
                        OptionalModule.BATCHES -> BatchesModuleScreen(
                            batches = batches,
                            summaries = summaries,
                            viewModel = viewModel,
                            onOpenMember = { id -> navigateGuarded(GymRoute.MemberDetail(id)) },
                            onBack = { currentRoute = GymRoute.More }
                        )
                        OptionalModule.ENQUIRIES -> EnquiriesModuleScreen(
                            enquiries = enquiries,
                            settings = settings,
                            viewModel = viewModel,
                            onConvertToMember = { name, phone ->
                                navigateGuarded(GymRoute.AddEditMember(null, name, phone))
                            },
                            onBack = { currentRoute = GymRoute.More }
                        )
                        OptionalModule.MEASUREMENTS -> MeasurementsModuleScreen(
                            preselectedMemberId = route.memberId,
                            summaries = summaries,
                            viewModel = viewModel,
                            onBack = { currentRoute = GymRoute.More }
                        )
                        OptionalModule.BIRTHDAYS -> BirthdaysBroadcastModuleScreen(
                            summaries = summaries,
                            settings = settings,
                            onBack = { currentRoute = GymRoute.More }
                        )
                        OptionalModule.PRODUCTS -> ProductsSalesModuleScreen(
                            products = products,
                            sales = productSales,
                            summaries = summaries,
                            settings = settings,
                            viewModel = viewModel,
                            onBack = { currentRoute = GymRoute.More }
                        )
                        OptionalModule.EXTRAS -> ExtrasModuleScreen(
                            preselectedMemberId = route.memberId,
                            summaries = summaries,
                            extras = extraCharges,
                            settings = settings,
                            viewModel = viewModel,
                            onBack = { currentRoute = GymRoute.More }
                        )
                        OptionalModule.REFERRAL -> ReferralModuleScreen(
                            summaries = summaries,
                            settings = settings,
                            viewModel = viewModel,
                            onBack = { currentRoute = GymRoute.More }
                        )
                        OptionalModule.LATE_FEE -> LateFeeModuleScreen(
                            summaries = summaries,
                            settings = settings,
                            viewModel = viewModel,
                            onBack = { currentRoute = GymRoute.More }
                        )
                    }
                }
            }
        }
    }

    if (receiptToShow != null) {
        ReceiptDialog(
            payment = receiptToShow!!,
            settings = settings,
            onDismiss = { receiptToShow = null }
        )
    }

    if (remindTarget != null) {
        RemindBottomSheet(
            summary = remindTarget!!,
            reminderLogs = reminderLogs,
            settings = settings,
            onDismiss = { remindTarget = null },
            onLogged = { channel, amount, preview ->
                viewModel.logReminder(remindTarget!!.member.id, channel, amount, preview)
            }
        )
    }

    if (overdueQueueList != null) {
        OverdueReminderQueueDialog(
            overdueMembers = overdueQueueList!!,
            settings = settings,
            onSendOne = { member -> remindTarget = member },
            onDismiss = { overdueQueueList = null }
        )
    }

    if (showSyncDetails) {
        SyncDetailsModalDialog(
            syncState = syncState,
            onSyncNow = { cloudViewModel.syncNow() },
            onRetryFailed = { cloudViewModel.retryFailedSync() },
            onDismiss = { showSyncDetails = false }
        )
    }

    if (showFirstLaunchNotifDialog) {
        AlertDialog(
            onDismissRequest = {
                showFirstLaunchNotifDialog = false
                viewModel.markNotificationPromptShown()
            },
            title = { Text(stringResource(R.string.notif_dialog_title)) },
            text = { Text(stringResource(R.string.notif_dialog_desc)) },
            confirmButton = {
                TextButton(onClick = {
                    showFirstLaunchNotifDialog = false
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        viewModel.markNotificationPromptShown()
                    }
                }) { Text(stringResource(R.string.action_enable)) }
            },
            dismissButton = {
                TextButton(onClick = {
                    showFirstLaunchNotifDialog = false
                    viewModel.markNotificationPromptShown()
                }) { Text(stringResource(R.string.action_skip)) }
            }
        )
    }
}
