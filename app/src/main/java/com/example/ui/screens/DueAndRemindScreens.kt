package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.config.BusinessConfig
import com.example.core.config.BusinessType
import com.example.core.config.LocalBusinessProfile
import com.example.core.util.AppLanguage
import com.example.core.util.CurrencyUtils
import com.example.core.util.DateUtils
import com.example.core.util.PhoneUtils
import com.example.data.datastore.AppSettings
import com.example.data.datastore.MessageTemplates
import com.example.data.datastore.TemplateType
import com.example.data.local.entity.ReminderLogEntity
import com.example.domain.logic.MemberFinancialSummary
import com.example.domain.logic.MemberStatus
import com.example.ui.components.EmptyStateView
import com.example.ui.components.GymCard
import com.example.ui.components.GymPrimaryButton
import com.example.ui.components.GymSecondaryButton
import com.example.ui.components.GymTopBar
import com.example.ui.components.MemberAvatar
import com.example.ui.components.StatusBadgeChip
import com.example.ui.design.BoxTokens
import com.example.ui.design.EntryCard
import com.example.ui.theme.LocalGymColors

@Composable
fun DueListScreen(
    summaries: List<MemberFinancialSummary>,
    reminderLogs: List<ReminderLogEntity>,
    settings: AppSettings,
    onOpenMember: (String) -> Unit,
    onCollectFee: (String) -> Unit,
    onRemindMember: (MemberFinancialSummary) -> Unit,
    onOpenOverdueQueue: (List<MemberFinancialSummary>) -> Unit,
    onBack: () -> Unit
) {
    val gymColors = LocalGymColors.current
    val bt = LocalBusinessProfile.current?.type ?: BusinessType.fromKeyOrNull(settings.businessType)
    val vocab = bt?.let { BusinessConfig.vocabulary(it) }
    val isHindi = settings.language == AppLanguage.HINDI
    val dueMembers = remember(summaries) {
        summaries.filter {
            (it.isDueOrOverdueNow || it.status == MemberStatus.DUE_SOON) &&
                it.remainingBalanceForCycle > 0.0
        }.sortedBy { it.member.nextDueDate }
    }
    val overdueMembers = remember(dueMembers) {
        dueMembers.filter { it.status == MemberStatus.OVERDUE }
    }

    Scaffold(
        containerColor = gymColors.screenBackground,
        topBar = {
            GymTopBar(
                title = stringResource(R.string.due_list_title),
                showBack = true,
                onBack = onBack,
                actions = {
                    if (overdueMembers.isNotEmpty()) {
                        TextButton(onClick = { onOpenOverdueQueue(overdueMembers) }) {
                            Text(stringResource(R.string.remind_all_overdue))
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        if (dueMembers.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                EmptyStateView(
                    title = stringResource(R.string.due_list_title),
                    description = "All active ${vocab?.personPlural(isHindi)?.lowercase() ?: "accounts"} are paid up!"
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentPadding = PaddingValues(BoxTokens.ScreenPadding),
                verticalArrangement = Arrangement.spacedBy(BoxTokens.ListGap)
            ) {
                items(dueMembers, key = { it.member.id }) { s ->
                    val lastLog = remember(reminderLogs, s.member.id) {
                        reminderLogs.firstOrNull { it.memberId == s.member.id }
                    }
                    EntryCard(
                        title = s.member.name,
                        subtitle = "Due: ${DateUtils.formatDate(s.member.nextDueDate)}" +
                            if (s.daysOverdue > 0) " (${s.daysOverdue}d overdue)" else "",
                        secondaryLine = lastLog?.let {
                            stringResource(R.string.member_last_reminded, DateUtils.formatDateTime(it.sentAt))
                        },
                        secondaryLineColor = gymColors.secondaryText,
                        leadingContent = {
                            MemberAvatar(
                                name = s.member.name,
                                photoPath = s.member.photoPath,
                                size = 44.dp,
                                photoThumbnailBase64 = s.member.photoThumbnailBase64
                            )
                        },
                        statusChip = { StatusBadgeChip(status = s.status) },
                        amountText = CurrencyUtils.formatInr(
                            s.remainingBalanceForCycle,
                            settings.payment.currencySymbol,
                            settings.security.hideAmounts
                        ),
                        amountColor = gymColors.error,
                        bottomContent = {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                GymSecondaryButton(
                                    text = stringResource(R.string.remind_btn),
                                    onClick = { onRemindMember(s) },
                                    modifier = Modifier.weight(1f)
                                )
                                GymPrimaryButton(
                                    text = stringResource(R.string.collect_title),
                                    onClick = { onCollectFee(s.member.id) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        },
                        onClick = { onOpenMember(s.member.id) }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RemindBottomSheet(
    summary: MemberFinancialSummary,
    reminderLogs: List<ReminderLogEntity>,
    settings: AppSettings,
    onDismiss: () -> Unit,
    onLogged: (channel: String, amount: Double, preview: String) -> Unit
) {
    val context = LocalContext.current
    val gymColors = LocalGymColors.current

    val defaultTone = when {
        summary.daysOverdue > 0 -> TemplateType.OVERDUE_NOTICE
        DateUtils.startOfDay(summary.member.nextDueDate) == DateUtils.startOfDay() -> TemplateType.DUE_DATE_REMINDER
        else -> TemplateType.POLITE_REMINDER
    }

    var selectedTone by remember { mutableStateOf(defaultTone) }
    var messageLang by remember { mutableStateOf(settings.language) }
    var countryCode by remember { mutableStateOf(settings.payment.defaultCountryCode) }
    var phoneInput by remember { mutableStateOf(summary.member.phone) }

    val appName = stringResource(R.string.app_name)
    fun renderCurrent(): String {
        val tmpl = settings.templates.getTemplate(selectedTone).get(messageLang)
        return MessageTemplates.render(
            template = tmpl,
            memberName = summary.member.name,
            gymName = settings.profile.name.ifBlank { appName },
            dueAmount = CurrencyUtils.formatPlainNumber(summary.remainingBalanceForCycle),
            dueDate = DateUtils.formatDate(summary.member.nextDueDate),
            daysJoined = summary.daysSinceJoining,
            daysOverdue = summary.daysOverdue,
            upiId = settings.payment.upiId,
            planName = summary.plan?.name ?: summary.member.planNameSnapshot
        )
    }

    var messageText by remember(selectedTone, messageLang) { mutableStateOf(renderCurrent()) }
    var pendingConfirmChannel by remember { mutableStateOf<String?>(null) }
    var showWhatsAppMissingDialog by remember { mutableStateOf(false) }

    val todayStart = DateUtils.startOfDay()
    val remindedTodayLog = remember(reminderLogs, summary.member.id) {
        reminderLogs.firstOrNull { it.memberId == summary.member.id && it.sentAt >= todayStart }
    }

    fun launchSms() {
        val intent = PhoneUtils.createSmsIntent(phoneInput, messageText, countryCode)
        if (intent != null) {
            runCatching {
                context.startActivity(intent)
                pendingConfirmChannel = "SMS"
            }
        }
    }

    fun launchWhatsApp() {
        if (!PhoneUtils.isAnyWhatsAppInstalled(context)) {
            showWhatsAppMissingDialog = true
            return
        }
        val intent = PhoneUtils.createWhatsAppIntent(context, phoneInput, messageText, countryCode)
        if (intent != null) {
            runCatching {
                context.startActivity(intent)
                pendingConfirmChannel = "WHATSAPP"
            }.onFailure {
                showWhatsAppMissingDialog = true
            }
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = stringResource(R.string.remind_sheet_title),
                style = MaterialTheme.typography.titleLarge,
                color = gymColors.navyHeading
            )
            Text(
                text = "${summary.member.name} • Due ${CurrencyUtils.formatInr(summary.remainingBalanceForCycle, settings.payment.currencySymbol)} (${DateUtils.formatDate(summary.member.nextDueDate)})",
                style = MaterialTheme.typography.bodyMedium,
                color = gymColors.secondaryText
            )

            if (remindedTodayLog != null) {
                Surface(shape = RoundedCornerShape(10.dp), color = gymColors.warningTint) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Filled.WarningAmber, contentDescription = null, tint = gymColors.warning)
                        Text(
                            text = stringResource(
                                R.string.remind_already_today,
                                DateUtils.formatDateTime(remindedTodayLog.sentAt)
                            ),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = countryCode,
                    onValueChange = { countryCode = it },
                    label = { Text("Code") },
                    singleLine = true,
                    modifier = Modifier.width(88.dp)
                )
                OutlinedTextField(
                    value = phoneInput,
                    onValueChange = { phoneInput = it },
                    label = { Text(stringResource(R.string.member_phone_label)) },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            if (!PhoneUtils.isValidPhone(phoneInput)) {
                Text(
                    text = if (phoneInput.isBlank()) stringResource(R.string.member_no_phone) else "Enter a valid 10-digit mobile number",
                    style = MaterialTheme.typography.bodySmall,
                    color = gymColors.error
                )
            }

            // Tone & Language toggles
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterChip(
                    selected = selectedTone == TemplateType.POLITE_REMINDER,
                    onClick = { selectedTone = TemplateType.POLITE_REMINDER },
                    label = { Text(stringResource(R.string.remind_tone_polite)) }
                )
                FilterChip(
                    selected = selectedTone == TemplateType.DUE_DATE_REMINDER,
                    onClick = { selectedTone = TemplateType.DUE_DATE_REMINDER },
                    label = { Text(stringResource(R.string.remind_tone_due)) }
                )
                FilterChip(
                    selected = selectedTone == TemplateType.OVERDUE_NOTICE,
                    onClick = { selectedTone = TemplateType.OVERDUE_NOTICE },
                    label = { Text(stringResource(R.string.remind_tone_overdue)) }
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AppLanguage.entries.forEach { lang ->
                    FilterChip(
                        selected = messageLang == lang,
                        onClick = { messageLang = lang },
                        label = { Text(lang.displayName) }
                    )
                }
            }

            OutlinedTextField(
                value = messageText,
                onValueChange = { messageText = it },
                label = { Text("Message Preview") },
                minLines = 3,
                maxLines = 5,
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                GymPrimaryButton(
                    text = stringResource(R.string.remind_whatsapp),
                    enabled = PhoneUtils.isValidPhone(phoneInput),
                    onClick = { launchWhatsApp() },
                    modifier = Modifier.weight(1f)
                )
                GymSecondaryButton(
                    text = stringResource(R.string.remind_sms),
                    enabled = PhoneUtils.isValidPhone(phoneInput),
                    onClick = { launchSms() },
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }

    if (pendingConfirmChannel != null) {
        AlertDialog(
            onDismissRequest = { pendingConfirmChannel = null },
            title = { Text(stringResource(R.string.remind_confirm_sent_title)) },
            text = { Text(stringResource(R.string.remind_confirm_sent_desc, summary.member.name)) },
            confirmButton = {
                TextButton(onClick = {
                    val ch = pendingConfirmChannel!!
                    pendingConfirmChannel = null
                    onLogged(ch, summary.remainingBalanceForCycle, messageText)
                    onDismiss()
                }) { Text(stringResource(R.string.action_yes)) }
            },
            dismissButton = {
                TextButton(onClick = { pendingConfirmChannel = null }) { Text(stringResource(R.string.action_no)) }
            }
        )
    }

    if (showWhatsAppMissingDialog) {
        AlertDialog(
            onDismissRequest = { showWhatsAppMissingDialog = false },
            title = { Text("WhatsApp") },
            text = { Text(stringResource(R.string.remind_whatsapp_missing)) },
            confirmButton = {
                TextButton(onClick = {
                    showWhatsAppMissingDialog = false
                    launchSms()
                }) { Text(stringResource(R.string.remind_sms)) }
            },
            dismissButton = {
                TextButton(onClick = { showWhatsAppMissingDialog = false }) { Text(stringResource(R.string.action_cancel)) }
            }
        )
    }
}

@Composable
fun OverdueReminderQueueDialog(
    overdueMembers: List<MemberFinancialSummary>,
    settings: AppSettings,
    onSendOne: (MemberFinancialSummary) -> Unit,
    onDismiss: () -> Unit
) {
    var index by remember { mutableIntStateOf(0) }
    val current = overdueMembers.getOrNull(index)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.remind_queue_title)) },
        text = {
            if (current == null) {
                Text("Queue complete!")
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.remind_queue_progress, index + 1, overdueMembers.size),
                        style = MaterialTheme.typography.labelLarge
                    )
                    Text(
                        text = "${current.member.name} (${current.member.memberCode})",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = "Due: ${CurrencyUtils.formatInr(current.remainingBalanceForCycle, settings.payment.currencySymbol)} • ${current.daysOverdue} days overdue",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        },
        confirmButton = {
            if (current != null) {
                TextButton(onClick = {
                    onSendOne(current)
                    if (index + 1 < overdueMembers.size) {
                        index += 1
                    } else {
                        onDismiss()
                    }
                }) { Text("Open & Send") }
            }
        },
        dismissButton = {
            Row {
                if (current != null && index + 1 < overdueMembers.size) {
                    TextButton(onClick = { index += 1 }) { Text(stringResource(R.string.action_skip)) }
                }
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_close)) }
            }
        }
    )
}
