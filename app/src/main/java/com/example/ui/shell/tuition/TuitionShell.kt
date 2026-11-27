package com.example.ui.shell.tuition

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import com.example.core.util.AppLanguage
import com.example.core.util.CurrencyUtils
import com.example.data.datastore.AppSettings
import com.example.data.datastore.OptionalModule
import com.example.data.local.entity.PaymentEntity
import com.example.data.remote.SyncUiState
import com.example.data.repository.ModuleRepository
import com.example.domain.logic.MemberFinancialSummary
import com.example.domain.logic.MemberStatus
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import com.example.notifications.NotificationHelper
import com.example.ui.components.GymTopBar
import com.example.ui.components.QuickStartChecklistCard
import com.example.ui.components.SyncDetailsModalDialog
import com.example.ui.components.SyncStatusBadgeChip
import com.example.ui.design.BoxTokens
import com.example.ui.design.MenuListRow
import com.example.ui.design.SectionCard
import com.example.ui.design.StatListRow
import com.example.ui.screens.AddEditMemberScreen
import com.example.ui.screens.ArchivedMembersScreen
import com.example.ui.screens.AttendanceModuleScreen
import com.example.ui.screens.BatchesModuleScreen
import com.example.ui.screens.BirthdaysBroadcastModuleScreen
import com.example.ui.screens.CollectFeeScreen
import com.example.ui.screens.DueListScreen
import com.example.ui.screens.EnquiriesModuleScreen
import com.example.ui.screens.ExpensesModuleScreen
import com.example.ui.screens.HelpScreen
import com.example.ui.screens.LateFeeModuleScreen
import com.example.ui.screens.MemberDetailScreen
import com.example.ui.screens.MembersScreen
import com.example.ui.screens.MoreScreen
import com.example.ui.screens.OverdueReminderQueueDialog
import com.example.ui.screens.PaymentsScreen
import com.example.ui.screens.PlansScreen
import com.example.ui.screens.ReceiptDialog
import com.example.ui.screens.RemindBottomSheet
import com.example.ui.screens.RenewalModuleScreen
import com.example.ui.screens.ReportsScreen
import com.example.ui.screens.SettingsRootScreen
import com.example.ui.screens.SettingsSection
import com.example.ui.theme.LocalGymColors
import com.example.ui.viewmodel.CloudAuthViewModel
import com.example.ui.viewmodel.CloudUiState
import com.example.ui.viewmodel.DashboardMetrics
import com.example.ui.viewmodel.MainViewModel
import kotlinx.coroutines.launch

sealed class TuitionRoute(val key: String) {
    data object Home : TuitionRoute("home")
    data object Students : TuitionRoute("members")
    data class Collect(val studentId: String? = null) : TuitionRoute("collect")
    data object Payments : TuitionRoute("payments")
    data object More : TuitionRoute("more")
    data class StudentDetail(val studentId: String) : TuitionRoute("member_detail")
    data class AddEditStudent(
        val studentId: String? = null,
        val prefillName: String = "",
        val prefillPhone: String = ""
    ) : TuitionRoute("add_edit_member")
    data object ArchivedStudents : TuitionRoute("archived_members")
    data object DueList : TuitionRoute("due_list")
    data object Plans : TuitionRoute("plans")
    data class Settings(val section: SettingsSection = SettingsSection.HUB) : TuitionRoute("settings")
    data object Help : TuitionRoute("help")
    data object Reports : TuitionRoute("reports")
    data class ModuleScreen(val module: OptionalModule, val studentId: String? = null) :
        TuitionRoute("module:${module.key}")
}

@Composable
fun TuitionShellScaffold(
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
    val archivedStudents by viewModel.archivedMembers.collectAsStateWithLifecycle()
    val payments by viewModel.payments.collectAsStateWithLifecycle()
    val reminderLogs by viewModel.reminderLogs.collectAsStateWithLifecycle()
    val metrics by viewModel.dashboardMetrics.collectAsStateWithLifecycle()
    val isStaffMode by viewModel.isStaffMode.collectAsStateWithLifecycle()
    val syncState by cloudViewModel.syncState.collectAsStateWithLifecycle()
    val manualUpdateCheckStatus by cloudViewModel.manualUpdateCheckStatus.collectAsStateWithLifecycle()
    val openBackupEventId by cloudViewModel.openBackupEventId.collectAsStateWithLifecycle()
    val quickStartCollapsed by viewModel.quickStartCollapsed.collectAsStateWithLifecycle()

    val attendance by viewModel.attendance.collectAsStateWithLifecycle()
    val renewals by viewModel.renewals.collectAsStateWithLifecycle()
    val expenses by viewModel.expenses.collectAsStateWithLifecycle()
    val batches by viewModel.batches.collectAsStateWithLifecycle()
    val enquiries by viewModel.enquiries.collectAsStateWithLifecycle()

    val backupManager = app.container.backupManager
    val isHindi = settings.language == AppLanguage.HINDI

    var currentRoute by remember {
        mutableStateOf<TuitionRoute>(
            when (initialNavTarget) {
                "due_list" -> TuitionRoute.DueList
                "backup" -> TuitionRoute.Settings(SettingsSection.DATA)
                else -> TuitionRoute.Home
            }
        )
    }

    fun navigateGuarded(target: TuitionRoute) {
        val guardedKey = ModuleRegistry.guardRouteKey(target.key, BusinessType.TUITION, isStaffMode)
        currentRoute = if (guardedKey == target.key) target else TuitionRoute.Home
    }

    var studentFilter by remember { mutableStateOf<MemberStatus?>(null) }
    var receiptToShow by remember { mutableStateOf<PaymentEntity?>(null) }
    var remindTarget by remember { mutableStateOf<MemberFinancialSummary?>(null) }
    var overdueQueueList by remember { mutableStateOf<List<MemberFinancialSummary>?>(null) }
    var showSyncDetails by remember { mutableStateOf(false) }

    LaunchedEffect(openBackupEventId) {
        if (openBackupEventId > 0L) {
            navigateGuarded(TuitionRoute.Settings(SettingsSection.DATA))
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
            "settings_profile" -> navigateGuarded(TuitionRoute.Settings(SettingsSection.PROFILE))
            "settings_payment" -> navigateGuarded(TuitionRoute.Settings(SettingsSection.PAYMENTS))
            "plans" -> navigateGuarded(TuitionRoute.Plans)
            "batches" -> navigateGuarded(TuitionRoute.ModuleScreen(OptionalModule.BATCHES))
            "add_member", "add_student" -> navigateGuarded(TuitionRoute.AddEditStudent(null))
            "collect" -> navigateGuarded(TuitionRoute.Collect(null))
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

    BackHandler(enabled = currentRoute != TuitionRoute.Home) {
        currentRoute = when (currentRoute) {
            is TuitionRoute.StudentDetail,
            is TuitionRoute.AddEditStudent,
            TuitionRoute.ArchivedStudents -> TuitionRoute.Students
            is TuitionRoute.Collect,
            TuitionRoute.DueList -> TuitionRoute.Home
            TuitionRoute.Plans -> TuitionRoute.Settings(SettingsSection.HUB)
            is TuitionRoute.Settings,
            TuitionRoute.Help,
            TuitionRoute.Reports,
            is TuitionRoute.ModuleScreen -> TuitionRoute.More
            else -> TuitionRoute.Home
        }
    }

    val showBottomBar = currentRoute in listOf(
        TuitionRoute.Home,
        TuitionRoute.Students,
        TuitionRoute.Payments,
        TuitionRoute.More
    ) || (currentRoute is TuitionRoute.Collect && (currentRoute as TuitionRoute.Collect).studentId == null)

    val gymColors = LocalGymColors.current
    val studentsLabel = if (isHindi) "छात्र" else "Students"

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
                        selected = currentRoute == TuitionRoute.Home,
                        onClick = { navigateGuarded(TuitionRoute.Home) },
                        icon = {
                            Icon(
                                if (currentRoute == TuitionRoute.Home) Icons.Filled.Home else Icons.Outlined.Home,
                                contentDescription = stringResource(R.string.nav_home)
                            )
                        },
                        label = { Text(stringResource(R.string.nav_home), maxLines = 1) },
                        modifier = Modifier.testTag("tuition_nav_home"),
                        colors = navColors
                    )
                    NavigationBarItem(
                        selected = currentRoute == TuitionRoute.Students,
                        onClick = { studentFilter = null; navigateGuarded(TuitionRoute.Students) },
                        icon = {
                            Icon(
                                if (currentRoute == TuitionRoute.Students) Icons.Filled.People else Icons.Outlined.People,
                                contentDescription = studentsLabel
                            )
                        },
                        label = { Text(studentsLabel, maxLines = 1) },
                        modifier = Modifier.testTag("tuition_nav_students"),
                        colors = navColors
                    )
                    NavigationBarItem(
                        selected = currentRoute is TuitionRoute.Collect,
                        onClick = { navigateGuarded(TuitionRoute.Collect(null)) },
                        icon = {
                            Icon(
                                if (currentRoute is TuitionRoute.Collect) Icons.Filled.AccountBalanceWallet else Icons.Outlined.AccountBalanceWallet,
                                contentDescription = stringResource(R.string.nav_collect)
                            )
                        },
                        label = { Text(stringResource(R.string.nav_collect), maxLines = 1) },
                        modifier = Modifier.testTag("tuition_nav_collect"),
                        colors = navColors
                    )
                    NavigationBarItem(
                        selected = currentRoute == TuitionRoute.Payments,
                        onClick = { navigateGuarded(TuitionRoute.Payments) },
                        icon = {
                            Icon(
                                if (currentRoute == TuitionRoute.Payments) Icons.Filled.ReceiptLong else Icons.Outlined.ReceiptLong,
                                contentDescription = stringResource(R.string.nav_payments)
                            )
                        },
                        label = { Text(stringResource(R.string.nav_payments), maxLines = 1) },
                        modifier = Modifier.testTag("tuition_nav_payments"),
                        colors = navColors
                    )
                    NavigationBarItem(
                        selected = currentRoute == GymMoreRouteEquivalent,
                        onClick = { navigateGuarded(TuitionRoute.More) },
                        icon = {
                            Icon(
                                if (currentRoute == TuitionRoute.More) Icons.Filled.GridView else Icons.Outlined.GridView,
                                contentDescription = stringResource(R.string.nav_more)
                            )
                        },
                        label = { Text(stringResource(R.string.nav_more), maxLines = 1) },
                        modifier = Modifier.testTag("tuition_nav_more"),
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
                TuitionRoute.Home -> TuitionHomeScreen(
                    metrics = metrics,
                    settings = settings,
                    syncState = syncState,
                    quickStartCollapsed = quickStartCollapsed,
                    onOpenSyncDetails = { showSyncDetails = true },
                    onToggleHideAmounts = { viewModel.toggleHideAmounts() },
                    onToggleQuickStartCollapsed = { viewModel.setQuickStartCollapsed(!quickStartCollapsed) },
                    onToggleQuickStartItem = { id, done -> viewModel.toggleQuickStartItem(id, done) },
                    onQuickStartDestination = ::handleQuickStartDestination,
                    onOpenStudents = { navigateGuarded(TuitionRoute.Students) },
                    onOpenDueList = { navigateGuarded(TuitionRoute.DueList) },
                    onOpenCollect = { navigateGuarded(TuitionRoute.Collect(null)) },
                    onOpenPayments = { navigateGuarded(TuitionRoute.Payments) }
                )

                TuitionRoute.Students -> MembersScreen(
                    summaries = summaries,
                    settings = settings,
                    trainers = emptyList(),
                    batches = batches,
                    initialFilter = studentFilter,
                    onAddMember = { navigateGuarded(TuitionRoute.AddEditStudent(null)) },
                    onOpenMember = { id -> navigateGuarded(TuitionRoute.StudentDetail(id)) },
                    onOpenArchived = { navigateGuarded(TuitionRoute.ArchivedStudents) },
                    onLoadSampleData = {},
                    onRemoveSampleData = {}
                )

                is TuitionRoute.Collect -> CollectFeeScreen(
                    preselectedMemberId = route.studentId,
                    summaries = summaries,
                    settings = settings,
                    viewModel = viewModel,
                    onOpenReceipt = {
                        viewModel.refreshRemindersSchedule()
                        receiptToShow = it
                    },
                    onBack = { currentRoute = TuitionRoute.Home }
                )

                TuitionRoute.Payments -> PaymentsScreen(
                    payments = payments,
                    summaries = summaries,
                    settings = settings,
                    isStaffMode = isStaffMode,
                    viewModel = viewModel,
                    onOpenReceipt = { receiptToShow = it },
                    onOpenReports = { navigateGuarded(TuitionRoute.Reports) }
                )

                TuitionRoute.More -> MoreScreen(
                    settings = settings,
                    isStaffMode = isStaffMode,
                    onOpenSettings = { navigateGuarded(TuitionRoute.Settings(SettingsSection.HUB)) },
                    onOpenFeatureSettings = { navigateGuarded(TuitionRoute.Settings(SettingsSection.FEATURES)) },
                    onOpenReports = { navigateGuarded(TuitionRoute.Reports) },
                    onOpenDueList = { navigateGuarded(TuitionRoute.DueList) },
                    onOpenHelp = { navigateGuarded(TuitionRoute.Help) },
                    onOpenModule = { mod -> navigateGuarded(TuitionRoute.ModuleScreen(mod)) },
                    onExitStaffMode = { viewModel.lockNow() }
                )

                is TuitionRoute.StudentDetail -> {
                    val summary = summaries.firstOrNull { it.member.id == route.studentId }
                    MemberDetailScreen(
                        memberId = route.studentId,
                        summary = summary,
                        settings = settings,
                        isStaffMode = isStaffMode,
                        viewModel = viewModel,
                        onCollectFee = { navigateGuarded(TuitionRoute.Collect(it)) },
                        onRemind = { remindTarget = it },
                        onEdit = { navigateGuarded(TuitionRoute.AddEditStudent(it)) },
                        onArchive = { id ->
                            val name = summary?.member?.name ?: ""
                            viewModel.archiveMember(id)
                            viewModel.refreshRemindersSchedule()
                            currentRoute = TuitionRoute.Students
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
                        onOpenMemberQr = { id -> navigateGuarded(TuitionRoute.ModuleScreen(OptionalModule.ATTENDANCE, id)) },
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
                                    is ModuleRepository.CheckInResult.BlockedOverdue -> "Blocked: ${res.memberName} fee is overdue"
                                    is ModuleRepository.CheckInResult.WarnOverdueCheckedIn -> "Checked in (Warning: ${res.memberName} fee overdue)"
                                    ModuleRepository.CheckInResult.MemberNotFound -> "Student not found"
                                }
                                snackbarHostState.showSnackbar(msg)
                            }
                        },
                        onOpenFreeze = {},
                        onOpenRenew = { id -> navigateGuarded(TuitionRoute.ModuleScreen(OptionalModule.RENEWAL, id)) },
                        onOpenMeasurements = {},
                        onOpenExtras = {},
                        onBack = { currentRoute = TuitionRoute.Students }
                    )
                }

                is TuitionRoute.AddEditStudent -> {
                    val existing = route.studentId?.let { id -> summaries.firstOrNull { it.member.id == id }?.member }
                    AddEditMemberScreen(
                        existingMember = existing,
                        plans = plans,
                        allMembers = summaries.map { it.member },
                        trainers = emptyList(),
                        batches = batches,
                        settings = settings,
                        viewModel = viewModel,
                        prefillName = route.prefillName,
                        prefillPhone = route.prefillPhone,
                        onSaved = { savedId ->
                            viewModel.refreshRemindersSchedule()
                            currentRoute = TuitionRoute.StudentDetail(savedId)
                        },
                        onBack = { currentRoute = TuitionRoute.Students }
                    )
                }

                TuitionRoute.ArchivedStudents -> ArchivedMembersScreen(
                    archived = archivedStudents,
                    onRestore = { id ->
                        viewModel.restoreMember(id)
                        viewModel.refreshRemindersSchedule()
                    },
                    onBack = { currentRoute = TuitionRoute.Students }
                )

                TuitionRoute.DueList -> DueListScreen(
                    summaries = summaries,
                    reminderLogs = reminderLogs,
                    settings = settings,
                    onOpenMember = { navigateGuarded(TuitionRoute.StudentDetail(it)) },
                    onCollectFee = { navigateGuarded(TuitionRoute.Collect(it)) },
                    onRemindMember = { remindTarget = it },
                    onOpenOverdueQueue = { overdueQueueList = it },
                    onBack = { currentRoute = TuitionRoute.Home }
                )

                TuitionRoute.Plans -> PlansScreen(
                    plans = plans,
                    settings = settings,
                    onSavePlan = { viewModel.upsertPlan(it) },
                    onDeletePlan = { viewModel.deletePlan(it) },
                    onBack = { currentRoute = TuitionRoute.Settings(SettingsSection.HUB) }
                )

                is TuitionRoute.Settings -> SettingsRootScreen(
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
                    onOpenPlans = { navigateGuarded(TuitionRoute.Plans) },
                    onOpenModule = { mod -> navigateGuarded(TuitionRoute.ModuleScreen(mod)) },
                    onOpenHelp = { navigateGuarded(TuitionRoute.Help) },
                    onBack = { currentRoute = TuitionRoute.More }
                )

                TuitionRoute.Help -> HelpScreen(
                    businessType = BusinessType.TUITION,
                    onBack = { currentRoute = TuitionRoute.More }
                )

                TuitionRoute.Reports -> ReportsScreen(
                    summaries = summaries,
                    archivedMembers = archivedStudents,
                    payments = payments,
                    plans = plans,
                    expenses = expenses,
                    attendance = attendance,
                    trainers = emptyList(),
                    productSales = emptyList(),
                    settings = settings,
                    isStaffMode = isStaffMode,
                    onBack = { currentRoute = TuitionRoute.More }
                )

                is TuitionRoute.ModuleScreen -> {
                    when (route.module) {
                        OptionalModule.ATTENDANCE -> AttendanceModuleScreen(
                            preselectedMemberId = route.studentId,
                            summaries = summaries,
                            attendanceList = attendance,
                            settings = settings,
                            viewModel = viewModel,
                            onRemindMember = { remindTarget = it },
                            onBack = { currentRoute = TuitionRoute.More }
                        )
                        OptionalModule.RENEWAL -> RenewalModuleScreen(
                            preselectedMemberId = route.studentId,
                            summaries = summaries,
                            plans = plans,
                            renewals = renewals,
                            settings = settings,
                            viewModel = viewModel,
                            onBack = { currentRoute = TuitionRoute.More }
                        )
                        OptionalModule.EXPENSES -> ExpensesModuleScreen(
                            expenses = expenses,
                            monthCollection = metrics.monthCollection,
                            settings = settings,
                            viewModel = viewModel,
                            onBack = { currentRoute = TuitionRoute.More }
                        )
                        OptionalModule.BATCHES -> BatchesModuleScreen(
                            batches = batches,
                            summaries = summaries,
                            viewModel = viewModel,
                            onOpenMember = { id -> navigateGuarded(TuitionRoute.StudentDetail(id)) },
                            onBack = { currentRoute = TuitionRoute.More }
                        )
                        OptionalModule.ENQUIRIES -> EnquiriesModuleScreen(
                            enquiries = enquiries,
                            settings = settings,
                            viewModel = viewModel,
                            onConvertToMember = { name, phone ->
                                navigateGuarded(TuitionRoute.AddEditStudent(null, name, phone))
                            },
                            onBack = { currentRoute = TuitionRoute.More }
                        )
                        OptionalModule.BIRTHDAYS -> BirthdaysBroadcastModuleScreen(
                            summaries = summaries,
                            settings = settings,
                            onBack = { currentRoute = TuitionRoute.More }
                        )
                        OptionalModule.LATE_FEE -> LateFeeModuleScreen(
                            summaries = summaries,
                            settings = settings,
                            viewModel = viewModel,
                            onBack = { currentRoute = TuitionRoute.More }
                        )
                        else -> {
                            LaunchedEffect(route.module) {
                                currentRoute = TuitionRoute.Home
                            }
                        }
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

private val GymMoreRouteEquivalent = TuitionRoute.More

@Composable
fun TuitionHomeScreen(
    metrics: DashboardMetrics,
    settings: AppSettings,
    syncState: SyncUiState,
    quickStartCollapsed: Boolean,
    onOpenSyncDetails: () -> Unit,
    onToggleHideAmounts: () -> Unit,
    onToggleQuickStartCollapsed: () -> Unit,
    onToggleQuickStartItem: (String, Boolean) -> Unit,
    onQuickStartDestination: (String) -> Unit,
    onOpenStudents: () -> Unit,
    onOpenDueList: () -> Unit,
    onOpenCollect: () -> Unit,
    onOpenPayments: () -> Unit
) {
    val gymColors = LocalGymColors.current
    val isHindi = settings.language == AppLanguage.HINDI
    val sym = settings.payment.currencySymbol
    val hide = settings.security.hideAmounts

    Scaffold(
        containerColor = gymColors.screenBackground,
        topBar = {
            GymTopBar(
                title = settings.profile.name.ifBlank { BusinessType.TUITION.titleEn },
                profile = settings.profile,
                actions = {
                    SyncStatusBadgeChip(syncState = syncState, onClick = onOpenSyncDetails)
                    IconButton(onClick = onToggleHideAmounts) {
                        Icon(
                            imageVector = if (hide) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                            contentDescription = stringResource(
                                if (hide) R.string.dash_show_amounts else R.string.dash_hide_amounts
                            )
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        val quickActions = listOf(
                Triple(
                    if (isHindi) "छात्र जोड़ें" else "Add Student",
                    if (isHindi) "नया छात्र और बैच जोड़ें" else "Enroll a new student & assign batch",
                    Icons.Filled.PersonAdd to { onQuickStartDestination("add_student") }
                ),
                Triple(
                    stringResource(R.string.nav_collect),
                    stringResource(R.string.dash_collect_fee_sub),
                    Icons.Filled.AccountBalanceWallet to onOpenCollect
                ),
                Triple(
                    stringResource(R.string.due_list_title),
                    stringResource(R.string.dash_due_list_sub),
                    Icons.Filled.Schedule to onOpenDueList
                ),
                Triple(
                    stringResource(R.string.nav_payments),
                    stringResource(R.string.dash_payments_sub),
                    Icons.Filled.ReceiptLong to onOpenPayments
                )
            )
            data class TuitionStat(
                val id: String,
                val label: String,
                val value: String,
                val icon: ImageVector,
                val accent: Color,
                val onClick: () -> Unit
            )
            val stats = listOf(
                TuitionStat(
                    "today",
                    stringResource(R.string.dash_today_collection),
                    CurrencyUtils.formatInr(metrics.todayCollection, sym, hide),
                    Icons.Filled.AccountBalanceWallet,
                    gymColors.success,
                    onOpenPayments
                ),
                TuitionStat(
                    "month",
                    stringResource(R.string.dash_month_collection),
                    CurrencyUtils.formatInr(metrics.monthCollection, sym, hide),
                    Icons.Filled.TrendingUp,
                    gymColors.accent,
                    onOpenPayments
                ),
                TuitionStat(
                    "dues",
                    stringResource(R.string.dash_pending_dues),
                    CurrencyUtils.formatInr(metrics.totalPendingDues, sym, hide),
                    Icons.Filled.WarningAmber,
                    gymColors.error,
                    onOpenDueList
                ),
                TuitionStat(
                    "students",
                    if (isHindi) "सक्रिय छात्र" else "Active Students",
                    metrics.activeMembersCount.toString(),
                    Icons.Filled.Group,
                    gymColors.accent,
                    onOpenStudents
                )
            )

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentPadding = PaddingValues(BoxTokens.ScreenPadding),
                verticalArrangement = Arrangement.spacedBy(BoxTokens.ListGap)
            ) {
                item(key = "tuition_quick_start") {
                    QuickStartChecklistCard(
                        businessType = BusinessType.TUITION,
                        isHindi = isHindi,
                        completedIds = settings.quickStartCompletedIds,
                        collapsed = quickStartCollapsed,
                        onToggleCollapsed = onToggleQuickStartCollapsed,
                        onToggleItem = onToggleQuickStartItem,
                        onOpenDestination = onQuickStartDestination
                    )
                }
                item(key = "tuition_qa_header") {
                    Text(
                        text = stringResource(R.string.home_quick_actions),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = gymColors.secondaryText
                    )
                }
                item(key = "tuition_qa_list") {
                    SectionCard(contentPadding = 0.dp) {
                        quickActions.forEachIndexed { index, (title, subtitle, iconAndClick) ->
                            MenuListRow(
                                icon = iconAndClick.first,
                                title = title,
                                subtitle = subtitle,
                                onClick = iconAndClick.second
                            )
                            if (index < quickActions.lastIndex) {
                                HorizontalDivider(color = gymColors.cardBorder)
                            }
                        }
                    }
                }
                item(key = "tuition_stats_header") {
                    Text(
                        text = stringResource(R.string.home_overview_stats),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = gymColors.secondaryText
                    )
                }
                item(key = "tuition_stat_list") {
                    SectionCard(contentPadding = 0.dp) {
                        stats.forEachIndexed { index, stat ->
                            StatListRow(
                                label = stat.label,
                                value = stat.value,
                                icon = stat.icon,
                                accentColor = stat.accent,
                                onClick = stat.onClick
                            )
                            if (index < stats.lastIndex) {
                                HorizontalDivider(color = gymColors.cardBorder)
                            }
                        }
                    }
                }
            }
    }
}
