package com.example.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.core.config.BusinessType
import com.example.core.util.DateUtils
import com.example.data.remote.AccessRequestDoc
import com.example.data.remote.normalizeEmail
import com.example.data.remote.normalizeReferralCode
import com.example.ui.components.GymCard
import com.example.ui.theme.LocalGymColors
import com.example.ui.viewmodel.ApprovedGymNotification
import java.util.Calendar

enum class RequestFilterStatus(val statusKey: String) {
    PENDING("pending"),
    APPROVED("approved"),
    REJECTED("rejected")
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SuperAdminRequestsTabContent(
    requests: List<AccessRequestDoc>,
    selectedFilter: RequestFilterStatus,
    onSelectFilter: (RequestFilterStatus) -> Unit,
    referralCodeGymNames: Map<String, String>,
    isRefreshing: Boolean,
    isBusy: Boolean,
    onRefresh: () -> Unit,
    onApproveClick: (AccessRequestDoc) -> Unit,
    onRejectClick: (AccessRequestDoc) -> Unit,
    onReopenClick: (AccessRequestDoc) -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val gymColors = LocalGymColors.current
    val filteredRequests = remember(requests, selectedFilter) {
        requests.filter { it.status == selectedFilter.statusKey }
    }

    val pendingCount = remember(requests) { requests.count { it.status == "pending" } }
    val approvedCount = remember(requests) { requests.count { it.status == "approved" } }
    val rejectedCount = remember(requests) { requests.count { it.status == "rejected" } }

    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = onRefresh,
        modifier = modifier.fillMaxSize()
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("requests_lazy_column"),
            contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    FilterChip(
                        selected = selectedFilter == RequestFilterStatus.PENDING,
                        onClick = { onSelectFilter(RequestFilterStatus.PENDING) },
                        label = { Text("${stringResource(R.string.admin_req_filter_pending)} ($pendingCount)") },
                        modifier = Modifier.testTag("req_filter_pending")
                    )
                    FilterChip(
                        selected = selectedFilter == RequestFilterStatus.APPROVED,
                        onClick = { onSelectFilter(RequestFilterStatus.APPROVED) },
                        label = { Text("${stringResource(R.string.admin_req_filter_approved)} ($approvedCount)") },
                        modifier = Modifier.testTag("req_filter_approved")
                    )
                    FilterChip(
                        selected = selectedFilter == RequestFilterStatus.REJECTED,
                        onClick = { onSelectFilter(RequestFilterStatus.REJECTED) },
                        label = { Text("${stringResource(R.string.admin_req_filter_rejected)} ($rejectedCount)") },
                        modifier = Modifier.testTag("req_filter_rejected")
                    )
                }
            }

            if (filteredRequests.isEmpty()) {
                item {
                    val filterName = when (selectedFilter) {
                        RequestFilterStatus.PENDING -> stringResource(R.string.admin_req_filter_pending)
                        RequestFilterStatus.APPROVED -> stringResource(R.string.admin_req_filter_approved)
                        RequestFilterStatus.REJECTED -> stringResource(R.string.admin_req_filter_rejected)
                    }
                    GymCard {
                        Text(
                            text = stringResource(R.string.admin_req_empty, filterName.lowercase()),
                            style = MaterialTheme.typography.bodyMedium,
                            color = gymColors.secondaryText
                        )
                    }
                }
            } else {
                items(
                    count = filteredRequests.size,
                    key = { idx -> filteredRequests[idx].uid.ifBlank { filteredRequests[idx].id }.ifBlank { "req_$idx" } }
                ) { index ->
                    val req = filteredRequests[index]
                    AccessRequestCard(
                        request = req,
                        referralCodeGymNames = referralCodeGymNames,
                        isBusy = isBusy,
                        onApproveClick = { onApproveClick(req) },
                        onRejectClick = { onRejectClick(req) },
                        onReopenClick = { onReopenClick(req) },
                        onShowMessage = onShowMessage
                    )
                }
            }
        }
    }
}

@Composable
fun AccessRequestCard(
    request: AccessRequestDoc,
    referralCodeGymNames: Map<String, String>,
    isBusy: Boolean,
    onApproveClick: () -> Unit,
    onRejectClick: () -> Unit,
    onReopenClick: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val gymColors = LocalGymColors.current
    val reqKey = request.uid.ifBlank { request.id }
    val waMissingMsg = stringResource(R.string.admin_whatsapp_missing)
    val callMissingMsg = stringResource(R.string.admin_call_missing)
    val appName = stringResource(R.string.app_name)
    val bType = BusinessType.fromKeyOrNull(request.businessType)

    val (badgeBg, badgeFg, badgeLabel) = when (request.status) {
        "approved" -> Triple(gymColors.successTint, gymColors.success, stringResource(R.string.admin_req_filter_approved))
        "rejected" -> Triple(gymColors.errorTint, gymColors.error, stringResource(R.string.admin_req_filter_rejected))
        else -> Triple(gymColors.warningTint, gymColors.warning, stringResource(R.string.admin_req_filter_pending))
    }

    GymCard(
        modifier = Modifier.testTag("access_request_card_$reqKey"),
        contentPadding = 12.dp
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = request.gymName.ifBlank { "-" },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = gymColors.navyHeading
                    )
                    Text(
                        text = "${bType?.titleEn ?: "Type Unspecified"} • ${request.name} • ${request.city}",
                        style = MaterialTheme.typography.bodySmall,
                        color = gymColors.bodyText
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Surface(shape = RoundedCornerShape(8.dp), color = badgeBg) {
                    Text(
                        text = badgeLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = badgeFg,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Text(
                text = request.email,
                style = MaterialTheme.typography.bodySmall,
                color = gymColors.secondaryText
            )

            Text(
                text = request.phone,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium,
                color = gymColors.navyHeading
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        if (!openPhoneDialerSafe(context, request.phone)) {
                            onShowMessage(callMissingMsg)
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("call_request_button_$reqKey"),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, gymColors.accent)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Call,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = gymColors.accent
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.admin_req_call),
                        color = gymColors.accent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                OutlinedButton(
                    onClick = {
                        val msg = "Namaste ${request.name}, regarding your $appName access request for ${request.gymName}."
                        if (!openWhatsAppSafe(context, request.phone, msg)) {
                            onShowMessage(waMissingMsg)
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("whatsapp_request_button_$reqKey"),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, gymColors.success)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Chat,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = gymColors.success
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.admin_req_whatsapp),
                        color = gymColors.success,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            val normRefCode = normalizeReferralCode(request.referralCode)
            if (normRefCode.isNotBlank()) {
                val referringGymName = referralCodeGymNames[normRefCode]
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = gymColors.accentPill,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                        Text(
                            text = stringResource(R.string.admin_req_referral_label, normRefCode),
                            style = MaterialTheme.typography.labelMedium,
                            color = gymColors.navyHeading,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = if (!referringGymName.isNullOrBlank()) {
                                stringResource(R.string.admin_req_referred_by_gym, referringGymName)
                            } else {
                                stringResource(R.string.admin_req_code_not_found)
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (!referringGymName.isNullOrBlank()) gymColors.success else gymColors.warning
                        )
                    }
                }
            }

            val createdMs = request.createdAt?.toDate()?.time ?: request.updatedAt?.toDate()?.time
            if (createdMs != null && createdMs > 0L) {
                Text(
                    text = stringResource(R.string.admin_req_requested_at, DateUtils.formatDateTime(createdMs)),
                    style = MaterialTheme.typography.labelSmall,
                    color = gymColors.secondaryText
                )
            }

            if (request.status == "approved" && request.gymId.isNotBlank()) {
                Text(
                    text = stringResource(R.string.admin_req_approved_gym, request.gymId),
                    style = MaterialTheme.typography.labelSmall,
                    color = gymColors.success
                )
            }

            if (request.status == "rejected" && request.rejectionReason.isNotBlank()) {
                Text(
                    text = stringResource(R.string.access_rejection_reason, request.rejectionReason),
                    style = MaterialTheme.typography.bodySmall,
                    color = gymColors.error
                )
            }

            when (request.status) {
                "pending" -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = onApproveClick,
                            enabled = !isBusy,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("approve_request_button_$reqKey"),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = gymColors.accent,
                                contentColor = Color.White
                            )
                        ) {
                            Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.admin_req_approve),
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        OutlinedButton(
                            onClick = onRejectClick,
                            enabled = !isBusy,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("reject_request_button_$reqKey"),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, gymColors.error),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = gymColors.cardBackground,
                                contentColor = gymColors.error
                            )
                        ) {
                            Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.admin_req_reject),
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                "rejected" -> {
                    OutlinedButton(
                        onClick = onReopenClick,
                        enabled = !isBusy,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("reopen_request_button_$reqKey"),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, gymColors.accent)
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp), tint = gymColors.accent)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.admin_req_reopen),
                            color = gymColors.accent
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun ApproveAccessRequestDialog(
    request: AccessRequestDoc,
    defaultTrialDays: Int,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onConfirmCreateGym: (
        gymName: String,
        ownerEmail: String,
        staffEmails: List<String>,
        plan: String,
        paidUntilMillis: Long,
        brandColor: String,
        businessType: String
    ) -> Unit
) {
    val initialDays = defaultTrialDays.takeIf { it > 0 } ?: 14
    var gymName by remember(request.uid) { mutableStateOf(request.gymName) }
    var ownerEmail by remember(request.uid) { mutableStateOf(normalizeEmail(request.email)) }
    var businessType by remember(request.uid) { mutableStateOf(BusinessType.legacyCloudDocFallback(request.businessType).key) }
    var plan by remember(request.uid) { mutableStateOf("trial") }
    var trialDaysText by remember(request.uid) { mutableStateOf(initialDays.toString()) }
    var paidUntilMillis by remember(request.uid) {
        mutableLongStateOf(daysFromTodayMillis(initialDays))
    }
    var brandColor by remember(request.uid) { mutableStateOf("blue") }
    var staffText by remember(request.uid) { mutableStateOf("") }
    var showDatePicker by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = { if (!isBusy) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
            .widthIn(max = 440.dp),
        title = { Text(stringResource(R.string.admin_approve_title)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = gymName,
                    onValueChange = { gymName = it },
                    label = { Text(stringResource(R.string.admin_gym_name)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = ownerEmail,
                    onValueChange = { ownerEmail = it.lowercase().trim() },
                    label = { Text(stringResource(R.string.admin_owner_email)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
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

                OutlinedTextField(
                    value = trialDaysText,
                    onValueChange = { raw ->
                        val digits = raw.filter { it.isDigit() }.take(3)
                        trialDaysText = digits
                        digits.toIntOrNull()?.takeIf { it > 0 }?.let { d ->
                            paidUntilMillis = daysFromTodayMillis(d)
                        }
                    },
                    label = { Text(stringResource(R.string.admin_trial_days_label)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )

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
                    value = staffText,
                    onValueChange = { staffText = it },
                    label = { Text(stringResource(R.string.admin_staff_emails)) },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                enabled = !isBusy && gymName.isNotBlank() && ownerEmail.trim().contains("@"),
                onClick = {
                    val staffList = staffText.split(",", "\n", ";")
                        .map { normalizeEmail(it) }
                        .filter { it.isNotBlank() }
                    onConfirmCreateGym(gymName, ownerEmail, staffList, plan, paidUntilMillis, brandColor, businessType)
                },
                modifier = Modifier.testTag("create_gym_confirm_button")
            ) {
                if (isBusy) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        color = Color.White,
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                }
                Text(stringResource(R.string.admin_create_gym_btn))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isBusy) {
                Text(stringResource(R.string.action_cancel))
            }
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

@Composable
fun ApproveSuccessWhatsAppDialog(
    notification: ApprovedGymNotification,
    onDismiss: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val waMissingMsg = stringResource(R.string.admin_whatsapp_missing)
    val appName = stringResource(R.string.app_name)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.admin_approve_success_title)) },
        text = {
            Text(
                stringResource(
                    R.string.admin_approve_success_desc,
                    notification.gymName,
                    notification.ownerName.ifBlank { notification.ownerEmail }
                )
            )
        },
        confirmButton = {
            Button(
                onClick = {
                    val message = "Aapka $appName access activate ho gaya hai. App me Google se login karein."
                    if (!openWhatsAppSafe(context, notification.phone, message)) {
                        onShowMessage(waMissingMsg)
                    }
                    onDismiss()
                },
                modifier = Modifier.testTag("approve_whatsapp_send_button")
            ) {
                Text(stringResource(R.string.admin_approve_send_whatsapp))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_close))
            }
        }
    )
}

@Composable
fun RejectAccessRequestDialog(
    request: AccessRequestDoc,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onConfirmReject: (String) -> Unit
) {
    var reason by remember(request.uid) { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = { if (!isBusy) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
            .widthIn(max = 440.dp),
        title = { Text(stringResource(R.string.admin_reject_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.admin_reject_desc, request.name, request.gymName),
                    style = MaterialTheme.typography.bodyMedium
                )
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text(stringResource(R.string.admin_reject_reason_hint)) },
                    maxLines = 3,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("reject_reason_input")
                )
            }
        },
        confirmButton = {
            Button(
                enabled = !isBusy,
                onClick = { onConfirmReject(reason) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = LocalGymColors.current.error,
                    contentColor = Color.White
                ),
                modifier = Modifier.testTag("confirm_reject_button")
            ) {
                Text(stringResource(R.string.admin_reject_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isBusy) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}

fun openPhoneDialerSafe(context: Context, phoneRaw: String): Boolean {
    val clean = phoneRaw.filter { it.isDigit() || it == '+' }
    if (clean.isBlank()) return false
    return runCatching {
        context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$clean")))
        true
    }.getOrDefault(false)
}

fun openWhatsAppSafe(context: Context, phoneRaw: String, message: String): Boolean {
    val digits = phoneRaw.filter { it.isDigit() }
    if (digits.isBlank()) return false
    val normalized = if (digits.length == 10) "91$digits" else digits
    val url = "https://wa.me/$normalized?text=${Uri.encode(message)}"
    return runCatching {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        true
    }.getOrDefault(false)
}

private fun daysFromTodayMillis(days: Int): Long {
    val cal = Calendar.getInstance().apply {
        add(Calendar.DAY_OF_YEAR, days.coerceAtLeast(1))
    }
    return cal.timeInMillis
}
