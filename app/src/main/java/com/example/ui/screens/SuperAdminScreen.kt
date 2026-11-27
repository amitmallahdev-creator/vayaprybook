package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.PauseCircle
import androidx.compose.material.icons.filled.PendingActions
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.core.config.BusinessType
import com.example.core.util.DateUtils
import com.example.data.remote.AccessRequestDoc
import com.example.data.remote.GymDoc
import com.example.ui.components.GymCard
import com.example.ui.components.GymPrimaryButton
import com.example.ui.components.GymSecondaryButton
import com.example.ui.components.GymTopBar
import com.example.ui.design.EntryCard
import com.example.ui.design.InitialAvatarCircle
import com.example.ui.design.SectionCard
import com.example.ui.design.StatListRow
import com.example.ui.theme.LocalGymColors
import com.example.ui.viewmodel.ApprovedGymNotification
import com.example.ui.viewmodel.CloudAuthViewModel
import com.example.ui.viewmodel.CloudUiState
import kotlinx.coroutines.launch
import java.util.Calendar

enum class SuperAdminTab {
    GYMS,
    REQUESTS
}

enum class GymAdminFilter {
    ALL,
    ACTIVE,
    SUSPENDED,
    EXPIRING_7D
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SuperAdminScreen(
    state: CloudUiState.SuperAdmin,
    isBusy: Boolean,
    statusMessage: String?,
    cloudViewModel: CloudAuthViewModel
) {
    val approvedNotification by cloudViewModel.approvedNotification.collectAsStateWithLifecycle()
    val rejectedMsg = stringResource(R.string.admin_req_rejected_msg)
    val reopenedMsg = stringResource(R.string.admin_req_reopened_msg)

    SuperAdminDashboardContent(
        state = state,
        isBusy = isBusy,
        statusMessage = statusMessage,
        approvedNotification = approvedNotification,
        onClearStatusMessage = { cloudViewModel.clearStatusMessage() },
        onClearApprovedNotification = { cloudViewModel.clearApprovedNotification() },
        onRefreshMeta = {
            cloudViewModel.refreshSuperAdminMeta()
            cloudViewModel.refreshAccessRequests()
        },
        onRefreshRequests = { cloudViewModel.refreshAccessRequests() },
        onSignOut = { cloudViewModel.signOut() },
        onCreateGym = { name, ownerEmail, staffList, plan, paidUntilMillis, brandColor, refCode, referredBy, notes, businessType, onDone ->
            cloudViewModel.createGymAdmin(
                name = name,
                ownerEmail = ownerEmail,
                staffEmails = staffList,
                plan = plan,
                paidUntilMillis = paidUntilMillis,
                brandColor = brandColor,
                referralCode = refCode,
                referredBy = referredBy,
                notes = notes,
                businessType = businessType,
                onDone = onDone
            )
        },
        onExtendGym = { gymId, millis -> cloudViewModel.extendGymPaidUntilAdmin(gymId, millis) },
        onChangeGymStatus = { gymId, newStatus -> cloudViewModel.setGymStatusAdmin(gymId, newStatus) },
        onUpdateGym = { existing, name, ownerEmail, staffList, plan, paidUntilMillis, brandColor, refCode, referredBy, notes, businessType, onDone ->
            cloudViewModel.updateGymAdmin(
                existingGym = existing,
                newName = name,
                newOwnerEmail = ownerEmail,
                newStaffEmails = staffList,
                newStatus = existing.status,
                newPaidUntilMillis = paidUntilMillis,
                newPlan = plan,
                newBrandColor = brandColor,
                newReferralCode = refCode,
                newReferredBy = referredBy,
                newNotes = notes,
                newBusinessType = businessType,
                onDone = onDone
            )
        },
        onSaveAppConfig = { phone, autoApprove, onDone ->
            cloudViewModel.saveAppConfigAdmin(phone, autoApprove, onDone)
        },
        onApproveRequestWithType = { req, gymName, ownerEmail, staffList, plan, paidUntilMillis, brandColor, businessType, onDone ->
            cloudViewModel.approveRequest(
                request = req,
                gymName = gymName,
                ownerEmail = ownerEmail,
                staffEmails = staffList,
                plan = plan,
                paidUntilMillis = paidUntilMillis,
                brandColor = brandColor,
                businessType = businessType,
                onDone = onDone
            )
        },
        onRejectRequest = { req, reason, onDone ->
            cloudViewModel.rejectRequest(
                uid = req.uid.ifBlank { req.id },
                reason = reason,
                successMessage = rejectedMsg,
                onDone = onDone
            )
        },
        onReopenRequest = { req ->
            cloudViewModel.reopenRequest(
                uid = req.uid.ifBlank { req.id },
                successMessage = reopenedMsg
            )
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SuperAdminDashboardContent(
    state: CloudUiState.SuperAdmin,
    isBusy: Boolean,
    statusMessage: String?,
    approvedNotification: ApprovedGymNotification? = null,
    onClearStatusMessage: () -> Unit = {},
    onClearApprovedNotification: () -> Unit = {},
    onRefreshMeta: () -> Unit = {},
    onRefreshRequests: () -> Unit = {},
    onSignOut: () -> Unit = {},
    onCreateGym: (
        name: String,
        ownerEmail: String,
        staffEmails: List<String>,
        plan: String,
        paidUntilMillis: Long,
        brandColor: String,
        referralCode: String,
        referredBy: String,
        notes: String,
        businessType: String,
        onDone: () -> Unit
    ) -> Unit = { _, _, _, _, _, _, _, _, _, _, _ -> },
    onExtendGym: (String, Long) -> Unit = { _, _ -> },
    onChangeGymStatus: (String, String) -> Unit = { _, _ -> },
    onUpdateGym: (
        existingGym: GymDoc,
        name: String,
        ownerEmail: String,
        staffList: List<String>,
        plan: String,
        paidUntilMillis: Long,
        brandColor: String,
        referralCode: String,
        referredBy: String,
        notes: String,
        businessType: String,
        onDone: () -> Unit
    ) -> Unit = { _, _, _, _, _, _, _, _, _, _, _, _ -> },
    onSaveAppConfig: (String, Boolean, () -> Unit) -> Unit = { _, _, _ -> },
    onApproveRequest: (
        request: AccessRequestDoc,
        gymName: String,
        ownerEmail: String,
        staffEmails: List<String>,
        plan: String,
        paidUntilMillis: Long,
        brandColor: String,
        onDone: () -> Unit
    ) -> Unit = { _, _, _, _, _, _, _, _ -> },
    onApproveRequestWithType: ((
        request: AccessRequestDoc,
        gymName: String,
        ownerEmail: String,
        staffEmails: List<String>,
        plan: String,
        paidUntilMillis: Long,
        brandColor: String,
        businessType: String,
        onDone: () -> Unit
    ) -> Unit)? = null,
    onRejectRequest: (AccessRequestDoc, String, () -> Unit) -> Unit = { _, _, _ -> },
    onReopenRequest: (AccessRequestDoc) -> Unit = {}
) {
    val gymColors = LocalGymColors.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var activeTab by remember { mutableStateOf(SuperAdminTab.GYMS) }
    var activeGymFilter by remember { mutableStateOf(GymAdminFilter.ALL) }
    var businessTypeFilter by remember { mutableStateOf<BusinessType?>(null) }
    var requestFilter by remember { mutableStateOf(RequestFilterStatus.PENDING) }
    var searchQuery by remember { mutableStateOf("") }
    var showAddDialog by remember { mutableStateOf(false) }
    var selectedGymId by remember { mutableStateOf<String?>(null) }
    var showSupportConfigDialog by remember { mutableStateOf(false) }
    var requestToApprove by remember { mutableStateOf<AccessRequestDoc?>(null) }
    var requestToReject by remember { mutableStateOf<AccessRequestDoc?>(null) }

    val selectedGym = remember(selectedGymId, state.gyms) {
        selectedGymId?.let { id -> state.gyms.firstOrNull { it.id == id } }
    }

    LaunchedEffect(statusMessage) {
        if (!statusMessage.isNullOrBlank()) {
            snackbarHostState.showSnackbar(statusMessage)
            onClearStatusMessage()
        }
    }

    val now = System.currentTimeMillis()
    val sevenDaysMs = 7L * 86_400_000L
    val totalGyms = state.gyms.size
    val activeGyms = state.gyms.count { it.status == "active" || it.status == "trial" }
    val suspendedGyms = state.gyms.count { it.status == "suspended" }
    val expiring7d = state.gyms.count { g ->
        val paidUntilMs = g.paidUntil?.toDate()?.time ?: 0L
        (g.status == "active" || g.status == "trial") && paidUntilMs in now..(now + sevenDaysMs)
    }

    val filteredGyms = remember(searchQuery, state.gyms, activeGymFilter, businessTypeFilter) {
        val curNow = System.currentTimeMillis()
        val byStatusFilter = when (activeGymFilter) {
            GymAdminFilter.ALL -> state.gyms
            GymAdminFilter.ACTIVE -> state.gyms.filter { it.status == "active" || it.status == "trial" }
            GymAdminFilter.SUSPENDED -> state.gyms.filter { it.status == "suspended" }
            GymAdminFilter.EXPIRING_7D -> state.gyms.filter { g ->
                val paidUntilMs = g.paidUntil?.toDate()?.time ?: 0L
                (g.status == "active" || g.status == "trial") && paidUntilMs in curNow..(curNow + sevenDaysMs)
            }
        }
        val byTypeFilter = if (businessTypeFilter == null) {
            byStatusFilter
        } else {
            byStatusFilter.filter { BusinessType.legacyCloudDocFallback(it.businessType) == businessTypeFilter }
        }
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) byTypeFilter
        else byTypeFilter.filter { g ->
            g.name.lowercase().contains(q) ||
                g.ownerEmail.lowercase().contains(q) ||
                g.referralCode.lowercase().contains(q) ||
                g.plan.lowercase().contains(q) ||
                g.businessType.lowercase().contains(q)
        }
    }

    Scaffold(
        containerColor = gymColors.screenBackground,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            GymTopBar(
                title = stringResource(R.string.admin_title),
                actions = {
                    IconButton(onClick = { showSupportConfigDialog = true }) {
                        Icon(Icons.Filled.Settings, contentDescription = stringResource(R.string.admin_support_config))
                    }
                    IconButton(onClick = onRefreshMeta, enabled = !isBusy) {
                        Icon(Icons.Filled.Refresh, contentDescription = stringResource(R.string.access_refresh_status))
                    }
                    IconButton(
                        onClick = onSignOut,
                        modifier = Modifier.testTag("admin_sign_out_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = stringResource(R.string.auth_sign_out))
                    }
                }
            )
        },
        floatingActionButton = {
            if (activeTab == SuperAdminTab.GYMS) {
                FloatingActionButton(
                    onClick = { showAddDialog = true },
                    containerColor = gymColors.accent,
                    contentColor = Color.White,
                    modifier = Modifier.testTag("admin_add_gym_fab")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.admin_add_gym))
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            SectionCard(
                contentPadding = 0.dp,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                StatListRow(
                    label = stringResource(R.string.admin_total_gyms),
                    value = totalGyms.toString(),
                    icon = Icons.Filled.Group,
                    accentColor = gymColors.navyHeading,
                    valueColor = gymColors.navyHeading,
                    selected = activeTab == SuperAdminTab.GYMS && activeGymFilter == GymAdminFilter.ALL,
                    onClick = {
                        activeTab = SuperAdminTab.GYMS
                        activeGymFilter = GymAdminFilter.ALL
                    },
                    modifier = Modifier.testTag("summary_card_total")
                )
                HorizontalDivider(color = gymColors.cardBorder)
                StatListRow(
                    label = stringResource(R.string.admin_active_gyms),
                    value = activeGyms.toString(),
                    icon = Icons.Filled.CheckCircle,
                    accentColor = gymColors.success,
                    valueColor = gymColors.success,
                    selected = activeTab == SuperAdminTab.GYMS && activeGymFilter == GymAdminFilter.ACTIVE,
                    onClick = {
                        activeTab = SuperAdminTab.GYMS
                        activeGymFilter = GymAdminFilter.ACTIVE
                    },
                    modifier = Modifier.testTag("summary_card_active")
                )
                HorizontalDivider(color = gymColors.cardBorder)
                StatListRow(
                    label = stringResource(R.string.admin_suspended_gyms),
                    value = suspendedGyms.toString(),
                    icon = Icons.Filled.PauseCircle,
                    accentColor = gymColors.error,
                    valueColor = gymColors.error,
                    selected = activeTab == SuperAdminTab.GYMS && activeGymFilter == GymAdminFilter.SUSPENDED,
                    onClick = {
                        activeTab = SuperAdminTab.GYMS
                        activeGymFilter = GymAdminFilter.SUSPENDED
                    },
                    modifier = Modifier.testTag("summary_card_suspended")
                )
                HorizontalDivider(color = gymColors.cardBorder)
                StatListRow(
                    label = stringResource(R.string.admin_expiring_7d),
                    value = expiring7d.toString(),
                    icon = Icons.Filled.Schedule,
                    accentColor = gymColors.warning,
                    valueColor = gymColors.warning,
                    selected = activeTab == SuperAdminTab.GYMS && activeGymFilter == GymAdminFilter.EXPIRING_7D,
                    onClick = {
                        activeTab = SuperAdminTab.GYMS
                        activeGymFilter = GymAdminFilter.EXPIRING_7D
                    },
                    modifier = Modifier.testTag("summary_card_expiring")
                )
                HorizontalDivider(color = gymColors.cardBorder)
                StatListRow(
                    label = stringResource(R.string.admin_pending_requests),
                    value = state.pendingRequestsCount.toString(),
                    icon = Icons.Filled.PendingActions,
                    accentColor = gymColors.accent,
                    valueColor = gymColors.accent,
                    selected = activeTab == SuperAdminTab.REQUESTS && requestFilter == RequestFilterStatus.PENDING,
                    onClick = {
                        activeTab = SuperAdminTab.REQUESTS
                        requestFilter = RequestFilterStatus.PENDING
                    },
                    modifier = Modifier.testTag("summary_card_pending_requests")
                )
            }

            PrimaryTabRow(
                selectedTabIndex = activeTab.ordinal,
                containerColor = gymColors.cardBackground,
                contentColor = gymColors.accent
            ) {
                Tab(
                    selected = activeTab == SuperAdminTab.GYMS,
                    onClick = { activeTab = SuperAdminTab.GYMS },
                    text = { Text("${stringResource(R.string.admin_tab_gyms)} ($totalGyms)") },
                    modifier = Modifier.testTag("admin_tab_gyms")
                )
                Tab(
                    selected = activeTab == SuperAdminTab.REQUESTS,
                    onClick = { activeTab = SuperAdminTab.REQUESTS },
                    text = {
                        val label = if (state.pendingRequestsCount > 0) {
                            stringResource(R.string.admin_tab_requests_count, state.pendingRequestsCount)
                        } else {
                            stringResource(R.string.admin_tab_requests)
                        }
                        Text(label)
                    },
                    modifier = Modifier.testTag("admin_tab_requests")
                )
            }

            if (activeTab == SuperAdminTab.GYMS) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (activeGymFilter != GymAdminFilter.ALL) {
                        item {
                            val filterText = when (activeGymFilter) {
                                GymAdminFilter.ALL -> stringResource(R.string.admin_filter_all)
                                GymAdminFilter.ACTIVE -> stringResource(R.string.admin_filter_active)
                                GymAdminFilter.SUSPENDED -> stringResource(R.string.admin_filter_suspended)
                                GymAdminFilter.EXPIRING_7D -> stringResource(R.string.admin_filter_expiring_7d)
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                InputChip(
                                    selected = true,
                                    onClick = { activeGymFilter = GymAdminFilter.ALL },
                                    label = {
                                        Text("${stringResource(R.string.admin_filter_label, filterText)} • ${stringResource(R.string.action_clear)}")
                                    },
                                    trailingIcon = {
                                        Icon(
                                            imageVector = Icons.Filled.Close,
                                            contentDescription = stringResource(R.string.action_clear),
                                            modifier = Modifier.size(18.dp)
                                        )
                                    },
                                    modifier = Modifier.testTag("clear_gym_filter_chip")
                                )
                            }
                        }
                    }

                    item {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text(stringResource(R.string.admin_search_hint)) },
                            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                            trailingIcon = {
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { searchQuery = "" }) {
                                        Icon(Icons.Filled.Close, contentDescription = null)
                                    }
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            FilterChip(
                                selected = businessTypeFilter == null,
                                onClick = { businessTypeFilter = null },
                                label = { Text("${stringResource(R.string.status_all)} (${state.gyms.size})") },
                                modifier = Modifier.testTag("btype_filter_all")
                            )
                            BusinessType.entries.forEach { btype ->
                                val count = state.gyms.count { BusinessType.legacyCloudDocFallback(it.businessType) == btype }
                                FilterChip(
                                    selected = businessTypeFilter == btype,
                                    onClick = { businessTypeFilter = btype },
                                    label = { Text("${btype.titleEn} ($count)") },
                                    modifier = Modifier.testTag("btype_filter_${btype.key}")
                                )
                            }
                        }
                    }

                    if (filteredGyms.isEmpty()) {
                        item {
                            GymCard {
                                Text(
                                    text = stringResource(R.string.admin_no_gyms),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = gymColors.secondaryText
                                )
                            }
                        }
                    } else {
                        items(filteredGyms.size) { index ->
                            val gym = filteredGyms[index]
                            AdminGymRowCard(
                                gym = gym,
                                onClick = { selectedGymId = gym.id }
                            )
                        }
                    }
                }
            } else {
                SuperAdminRequestsTabContent(
                    requests = state.accessRequests,
                    selectedFilter = requestFilter,
                    onSelectFilter = { requestFilter = it },
                    referralCodeGymNames = state.referralCodeGymNames,
                    isRefreshing = state.isRefreshingRequests,
                    isBusy = isBusy,
                    onRefresh = onRefreshRequests,
                    onApproveClick = { req -> requestToApprove = req },
                    onRejectClick = { req -> requestToReject = req },
                    onReopenClick = { req -> onReopenRequest(req) },
                    onShowMessage = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } }
                )
            }
        }
    }

    if (showAddDialog) {
        GymEditorDialog(
            existingGym = null,
            isBusy = isBusy,
            onDismiss = { showAddDialog = false },
            onSave = { name, ownerEmail, staffList, plan, paidUntilMillis, brandColor, refCode, referredBy, notes, bType ->
                onCreateGym(
                    name,
                    ownerEmail,
                    staffList,
                    plan,
                    paidUntilMillis,
                    brandColor,
                    refCode,
                    referredBy,
                    notes,
                    bType
                ) { showAddDialog = false }
            }
        )
    }

    if (selectedGym != null) {
        AdminGymDetailDialog(
            gym = selectedGym,
            isBusy = isBusy,
            onDismiss = { selectedGymId = null },
            onExtend = { newPaidUntilMillis ->
                onExtendGym(selectedGym.id, newPaidUntilMillis)
            },
            onChangeStatus = { newStatus ->
                onChangeGymStatus(selectedGym.id, newStatus)
            },
            onUpdate = { name, ownerEmail, staffList, plan, paidUntilMillis, brandColor, refCode, referredBy, notes, bType ->
                onUpdateGym(
                    selectedGym,
                    name,
                    ownerEmail,
                    staffList,
                    plan,
                    paidUntilMillis,
                    brandColor,
                    refCode,
                    referredBy,
                    notes,
                    bType
                ) { selectedGymId = null }
            }
        )
    }

    if (requestToApprove != null) {
        val req = requestToApprove!!
        val trialDays = (state.config?.trialDays?.toInt() ?: 14).takeIf { it > 0 } ?: 14
        ApproveAccessRequestDialog(
            request = req,
            defaultTrialDays = trialDays,
            isBusy = isBusy,
            onDismiss = { requestToApprove = null },
            onConfirmCreateGym = { gymName, ownerEmail, staffList, plan, paidUntilMillis, brandColor, businessType ->
                if (onApproveRequestWithType != null) {
                    onApproveRequestWithType(
                        req,
                        gymName,
                        ownerEmail,
                        staffList,
                        plan,
                        paidUntilMillis,
                        brandColor,
                        businessType
                    ) { requestToApprove = null }
                } else {
                    onApproveRequest(
                        req,
                        gymName,
                        ownerEmail,
                        staffList,
                        plan,
                        paidUntilMillis,
                        brandColor
                    ) { requestToApprove = null }
                }
            }
        )
    }

    if (approvedNotification != null) {
        ApproveSuccessWhatsAppDialog(
            notification = approvedNotification,
            onDismiss = onClearApprovedNotification,
            onShowMessage = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } }
        )
    }

    if (requestToReject != null) {
        val req = requestToReject!!
        RejectAccessRequestDialog(
            request = req,
            isBusy = isBusy,
            onDismiss = { requestToReject = null },
            onConfirmReject = { reason ->
                onRejectRequest(req, reason) {
                    requestToReject = null
                }
            }
        )
    }

    if (showSupportConfigDialog) {
        var supportPhone by remember(state.config?.supportWhatsApp) {
            mutableStateOf(state.config?.supportWhatsApp.orEmpty())
        }
        var autoApprove by remember(state.config?.autoApprove) {
            mutableStateOf(state.config?.autoApprove ?: true)
        }
        AlertDialog(
            onDismissRequest = { showSupportConfigDialog = false },
            title = { Text(stringResource(R.string.admin_support_config)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = supportPhone,
                        onValueChange = { supportPhone = it },
                        label = { Text(stringResource(R.string.admin_support_phone_hint)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = stringResource(R.string.admin_auto_approve_label),
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(
                            checked = autoApprove,
                            onCheckedChange = { autoApprove = it },
                            modifier = Modifier.testTag("admin_auto_approve_switch")
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !isBusy,
                    onClick = {
                        onSaveAppConfig(supportPhone, autoApprove) {
                            showSupportConfigDialog = false
                        }
                    }
                ) { Text(stringResource(R.string.action_save)) }
            },
            dismissButton = {
                TextButton(onClick = { showSupportConfigDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}


@Composable
private fun AdminGymRowCard(gym: GymDoc, onClick: () -> Unit) {
    val gymColors = LocalGymColors.current
    val paidUntilMs = gym.paidUntil?.toDate()?.time ?: 0L
    val bType = BusinessType.legacyCloudDocFallback(gym.businessType)
    val isSuspended = gym.status == "suspended"
    val (badgeBg, badgeFg, badgeText) = when {
        isSuspended -> Triple(gymColors.errorTint, gymColors.error, stringResource(R.string.admin_suspended_gyms))
        paidUntilMs > 0L && paidUntilMs < System.currentTimeMillis() -> Triple(gymColors.warningTint, gymColors.warning, "Expired")
        gym.status == "trial" -> Triple(gymColors.accentPill, gymColors.accent, "Trial")
        else -> Triple(gymColors.successTint, gymColors.success, stringResource(R.string.admin_active_gyms))
    }
    val paidStr = if (paidUntilMs > 0L) DateUtils.formatDate(paidUntilMs) else "-"
    val staffInfo = if (gym.staffEmails.isNotEmpty()) " • ${gym.staffEmails.size} staff" else ""

    EntryCard(
        title = gym.name.ifBlank { gym.id },
        subtitle = gym.ownerEmail,
        secondaryLine = "${bType.titleEn} • ${gym.plan} • $paidStr$staffInfo",
        leadingContent = { InitialAvatarCircle(gym.name.ifBlank { gym.id }) },
        statusChip = {
            Surface(shape = RoundedCornerShape(8.dp), color = badgeBg) {
                Text(
                    text = badgeText,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = badgeFg,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        },
        onClick = onClick
    )
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun AdminGymDetailDialog(
    gym: GymDoc,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onExtend: (Long) -> Unit,
    onChangeStatus: (String) -> Unit,
    onUpdate: (
        name: String,
        ownerEmail: String,
        staffList: List<String>,
        plan: String,
        paidUntilMillis: Long,
        brandColor: String,
        referralCode: String,
        referredBy: String,
        notes: String,
        businessType: String
    ) -> Unit
) {
    val gymColors = LocalGymColors.current
    var showEdit by remember { mutableStateOf(false) }
    var pendingStatusConfirm by remember { mutableStateOf<String?>(null) }
    var showDatePicker by remember { mutableStateOf(false) }

    val basePaidMs = maxOf(gym.paidUntil?.toDate()?.time ?: System.currentTimeMillis(), System.currentTimeMillis())

    if (showEdit) {
        GymEditorDialog(
            existingGym = gym,
            isBusy = isBusy,
            onDismiss = { showEdit = false },
            onSave = { n, o, s, p, pu, bc, rc, rb, nt, bt ->
                onUpdate(n, o, s, p, pu, bc, rc, rb, nt, bt)
                showEdit = false
            }
        )
        return
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(gym.name.ifBlank { gym.id }) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Type: ${BusinessType.legacyCloudDocFallback(gym.businessType).titleEn}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                Text("Owner: ${gym.ownerEmail}", style = MaterialTheme.typography.bodySmall)
                if (gym.staffEmails.isNotEmpty()) {
                    Text("Staff: ${gym.staffEmails.joinToString(", ")}", style = MaterialTheme.typography.bodySmall)
                }
                Text("Plan: ${gym.plan} | Status: ${gym.status}", style = MaterialTheme.typography.bodySmall)
                val paidStr = gym.paidUntil?.toDate()?.time?.let { DateUtils.formatDate(it) } ?: "-"
                Text("${stringResource(R.string.admin_paid_until)}: $paidStr", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                if (gym.referralCode.isNotBlank()) {
                    Text("Referral Code: ${gym.referralCode}", style = MaterialTheme.typography.bodySmall)
                }
                if (gym.referredBy.isNotBlank()) {
                    Text("Referred By: ${gym.referredBy}", style = MaterialTheme.typography.bodySmall)
                }
                if (gym.notes.isNotBlank()) {
                    Text("Notes: ${gym.notes}", style = MaterialTheme.typography.bodySmall, color = gymColors.secondaryText)
                }

                Text("Extend Subscription", style = MaterialTheme.typography.titleSmall, color = gymColors.navyHeading)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = false,
                        enabled = !isBusy,
                        onClick = { onExtend(addMonthsMillis(basePaidMs, 1)) },
                        label = { Text(stringResource(R.string.admin_extend_1m)) }
                    )
                    FilterChip(
                        selected = false,
                        enabled = !isBusy,
                        onClick = { onExtend(addMonthsMillis(basePaidMs, 3)) },
                        label = { Text(stringResource(R.string.admin_extend_3m)) }
                    )
                    FilterChip(
                        selected = false,
                        enabled = !isBusy,
                        onClick = { onExtend(addMonthsMillis(basePaidMs, 12)) },
                        label = { Text(stringResource(R.string.admin_extend_1y)) }
                    )
                    FilterChip(
                        selected = false,
                        enabled = !isBusy,
                        onClick = { showDatePicker = true },
                        label = { Text(stringResource(R.string.admin_pick_date)) }
                    )
                }

                GymSecondaryButton(
                    text = stringResource(R.string.admin_edit_gym),
                    enabled = !isBusy,
                    onClick = { showEdit = true },
                    modifier = Modifier.fillMaxWidth()
                )

                val targetStatus = if (gym.status == "suspended") "active" else "suspended"
                GymPrimaryButton(
                    text = if (targetStatus == "suspended") {
                        stringResource(R.string.admin_suspend_gym)
                    } else {
                        stringResource(R.string.admin_activate_gym)
                    },
                    enabled = !isBusy,
                    onClick = { pendingStatusConfirm = targetStatus },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_close)) }
        }
    )

    if (pendingStatusConfirm != null) {
        val target = pendingStatusConfirm!!
        AlertDialog(
            onDismissRequest = { pendingStatusConfirm = null },
            title = { Text(stringResource(R.string.admin_confirm_status_title)) },
            text = {
                Text(
                    if (target == "suspended") {
                        stringResource(R.string.admin_confirm_suspend_desc, gym.name)
                    } else {
                        stringResource(R.string.admin_confirm_activate_desc, gym.name)
                    }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    pendingStatusConfirm = null
                    onChangeStatus(target)
                }) { Text(stringResource(R.string.action_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { pendingStatusConfirm = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    if (showDatePicker) {
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = basePaidMs)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let { onExtend(it) }
                    showDatePicker = false
                }) { Text(stringResource(R.string.action_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text(stringResource(R.string.action_cancel)) }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun GymEditorDialog(
    existingGym: GymDoc?,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (
        name: String,
        ownerEmail: String,
        staffEmails: List<String>,
        plan: String,
        paidUntilMillis: Long,
        brandColor: String,
        referralCode: String,
        referredBy: String,
        notes: String,
        businessType: String
    ) -> Unit
) {
    var name by remember { mutableStateOf(existingGym?.name.orEmpty()) }
    var ownerEmail by remember { mutableStateOf(existingGym?.ownerEmail.orEmpty()) }
    var staffText by remember { mutableStateOf(existingGym?.staffEmails?.joinToString(", ").orEmpty()) }
    var plan by remember { mutableStateOf(existingGym?.plan ?: "monthly") }
    var businessType by remember { mutableStateOf(BusinessType.legacyCloudDocFallback(existingGym?.businessType).key) }
    var paidUntilMillis by remember {
        mutableLongStateOf(existingGym?.paidUntil?.toDate()?.time ?: addMonthsMillis(System.currentTimeMillis(), 1))
    }
    var brandColor by remember { mutableStateOf(existingGym?.brandColor ?: "blue") }
    var referralCode by remember { mutableStateOf(existingGym?.referralCode.orEmpty()) }
    var referredBy by remember { mutableStateOf(existingGym?.referredBy.orEmpty()) }
    var notes by remember { mutableStateOf(existingGym?.notes.orEmpty()) }
    var showDatePicker by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                stringResource(if (existingGym == null) R.string.admin_add_gym else R.string.admin_edit_gym)
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.admin_gym_name)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = ownerEmail,
                    onValueChange = { ownerEmail = it },
                    label = { Text(stringResource(R.string.admin_owner_email)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = staffText,
                    onValueChange = { staffText = it },
                    label = { Text(stringResource(R.string.admin_staff_emails)) },
                    modifier = Modifier.fillMaxWidth()
                )

                Text(stringResource(R.string.admin_business_type_label), style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    BusinessType.entries.forEach { btype ->
                        FilterChip(
                            selected = businessType == btype.key,
                            onClick = { businessType = btype.key },
                            label = { Text(btype.titleEn) }
                        )
                    }
                }

                Text(stringResource(R.string.admin_plan_label), style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("trial", "monthly", "quarterly", "yearly").forEach { p ->
                        FilterChip(
                            selected = plan == p,
                            onClick = { plan = p },
                            label = { Text(p.replaceFirstChar { it.uppercase() }) }
                        )
                    }
                }

                Text(
                    text = "${stringResource(R.string.admin_paid_until)}: ${DateUtils.formatDate(paidUntilMillis)}",
                    style = MaterialTheme.typography.labelMedium
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = false,
                        onClick = { paidUntilMillis = addMonthsMillis(System.currentTimeMillis(), 1) },
                        label = { Text(stringResource(R.string.admin_extend_1m)) }
                    )
                    FilterChip(
                        selected = false,
                        onClick = { paidUntilMillis = addMonthsMillis(System.currentTimeMillis(), 3) },
                        label = { Text(stringResource(R.string.admin_extend_3m)) }
                    )
                    FilterChip(
                        selected = false,
                        onClick = { paidUntilMillis = addMonthsMillis(System.currentTimeMillis(), 12) },
                        label = { Text(stringResource(R.string.admin_extend_1y)) }
                    )
                    FilterChip(
                        selected = false,
                        onClick = { showDatePicker = true },
                        label = { Text(stringResource(R.string.admin_pick_date)) }
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("blue", "indigo", "teal", "emerald").forEach { c ->
                        FilterChip(
                            selected = brandColor == c,
                            onClick = { brandColor = c },
                            label = { Text(c.replaceFirstChar { it.uppercase() }) }
                        )
                    }
                }

                OutlinedTextField(
                    value = referralCode,
                    onValueChange = { referralCode = it.uppercase() },
                    label = { Text(stringResource(R.string.admin_referral_code)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = referredBy,
                    onValueChange = { referredBy = it },
                    label = { Text(stringResource(R.string.admin_referred_by)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text(stringResource(R.string.admin_notes)) },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = !isBusy && name.isNotBlank() && ownerEmail.trim().contains("@"),
                onClick = {
                    val staffList = staffText.split(",", "\n", ";").map { it.trim() }.filter { it.isNotBlank() }
                    onSave(name, ownerEmail, staffList, plan, paidUntilMillis, brandColor, referralCode, referredBy, notes, businessType)
                }
            ) { Text(stringResource(R.string.action_save)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        }
    )

    if (showDatePicker) {
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = paidUntilMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let { paidUntilMillis = it }
                    showDatePicker = false
                }) { Text(stringResource(R.string.action_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text(stringResource(R.string.action_cancel)) }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }
}

private fun addMonthsMillis(baseMillis: Long, months: Int): Long {
    val cal = Calendar.getInstance().apply {
        timeInMillis = baseMillis
        add(Calendar.MONTH, months)
    }
    return cal.timeInMillis
}
