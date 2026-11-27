package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.core.config.BusinessConfig
import com.example.core.config.BusinessType
import com.example.core.config.LocalBusinessProfile
import com.example.core.config.ModuleRegistry
import com.example.core.util.AppLanguage
import com.example.core.util.CurrencyUtils
import com.example.core.util.DateUtils
import com.example.core.util.ReceiptGenerator
import kotlinx.coroutines.launch
import com.example.data.datastore.AppSettings
import com.example.data.datastore.OptionalModule
import com.example.data.local.entity.PaymentEntity
import com.example.domain.logic.MemberFinancialSummary
import com.example.ui.components.GymCard
import com.example.ui.design.BoxIconHolder
import com.example.ui.design.EntryCard
import com.example.ui.components.GymPrimaryButton
import com.example.ui.components.GymSecondaryButton
import com.example.ui.components.GymTopBar
import com.example.ui.components.MemberAvatar
import com.example.ui.components.StatusBadgeChip
import com.example.ui.theme.LocalGymColors
import com.example.ui.viewmodel.MainViewModel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MemberDetailScreen(
    memberId: String,
    summary: MemberFinancialSummary?,
    settings: AppSettings,
    isStaffMode: Boolean,
    viewModel: MainViewModel,
    onCollectFee: (String) -> Unit,
    onRemind: (MemberFinancialSummary) -> Unit,
    onEdit: (String) -> Unit,
    onArchive: (String) -> Unit,
    onOpenReceipt: (PaymentEntity) -> Unit,
    onOpenMemberQr: ((String) -> Unit)? = null,
    onCheckIn: ((String) -> Unit)? = null,
    onOpenFreeze: ((String) -> Unit)? = null,
    onOpenRenew: ((String) -> Unit)? = null,
    onOpenMeasurements: ((String) -> Unit)? = null,
    onOpenExtras: ((String) -> Unit)? = null,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val gymColors = LocalGymColors.current
    val bt = LocalBusinessProfile.current?.type ?: BusinessType.fromKeyOrNull(settings.businessType)
    val vocab = bt?.let { BusinessConfig.vocabulary(it) }
    val isHindi = settings.language == AppLanguage.HINDI
    val isTuition = bt == BusinessType.TUITION
    val memberPayments by viewModel.repo.observeMemberPayments(memberId)
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val reminderLogs by viewModel.repo.observeMemberReminderLogs(memberId)
        .collectAsStateWithLifecycle(initialValue = emptyList())
    var showArchiveConfirm by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = gymColors.screenBackground,
        topBar = {
            GymTopBar(
                title = if (isTuition) {
                    if (isHindi) "छात्र विवरण" else "Student Details"
                } else {
                    stringResource(R.string.member_detail_title)
                },
                showBack = true,
                onBack = onBack,
                actions = {
                    if (summary != null) {
                        if (!isStaffMode) {
                            IconButton(onClick = {
                                scope.launch {
                                    val file = ReceiptGenerator.createMemberStatementPdf(
                                        context = context,
                                        memberName = summary.member.name,
                                        memberCode = summary.member.memberCode,
                                        phone = summary.member.phone,
                                        planName = summary.plan?.name ?: summary.member.planNameSnapshot,
                                        joinDate = summary.member.joinDate,
                                        nextDueDate = summary.member.nextDueDate,
                                        balanceDue = summary.remainingBalanceForCycle,
                                        payments = memberPayments,
                                        settings = settings
                                    )
                                    ReceiptGenerator.shareFile(context, file, "application/pdf", "Share Statement")
                                }
                            }) {
                                Icon(Icons.Filled.PictureAsPdf, contentDescription = "Statement PDF")
                            }
                        }
                        IconButton(onClick = { onEdit(memberId) }) {
                            Icon(Icons.Filled.Edit, contentDescription = stringResource(R.string.action_edit))
                        }
                        if (!isStaffMode) {
                            IconButton(onClick = { showArchiveConfirm = true }) {
                                Icon(
                                    Icons.Filled.Archive,
                                    contentDescription = stringResource(R.string.action_archive),
                                    tint = gymColors.error
                                )
                            }
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        if (summary == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (vocab != null) "${vocab.personSingular(isHindi)} not found" else "Record not found",
                    color = gymColors.secondaryText
                )
            }
            return@Scaffold
        }

        val member = summary.member
        val sym = settings.payment.currencySymbol
        val hide = settings.security.hideAmounts
        val lastReminder = reminderLogs.firstOrNull()

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                GymCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        MemberAvatar(
                            name = member.name,
                            photoPath = member.photoPath,
                            size = 58.dp,
                            photoThumbnailBase64 = member.photoThumbnailBase64
                        )
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = member.name,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = gymColors.navyHeading
                                )
                                StatusBadgeChip(status = summary.status)
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "${member.memberCode} • ${member.phone.ifBlank { stringResource(R.string.member_no_phone) }}",
                                style = MaterialTheme.typography.bodySmall,
                                color = gymColors.secondaryText
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "${stringResource(R.string.member_joined_on, DateUtils.formatDate(member.joinDate))} (${stringResource(R.string.member_days_joined, summary.daysSinceJoining)})",
                                style = MaterialTheme.typography.bodySmall,
                                color = gymColors.accent,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = vocab?.planTerm(isHindi) ?: "Plan",
                                style = MaterialTheme.typography.labelSmall,
                                color = gymColors.secondaryText
                            )
                            Text(
                                text = "${summary.plan?.name ?: member.planNameSnapshot} (${CurrencyUtils.formatInr(summary.baseCycleFee, sym, hide)})",
                                style = MaterialTheme.typography.titleSmall,
                                color = gymColors.navyHeading
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "Next Due",
                                style = MaterialTheme.typography.labelSmall,
                                color = gymColors.secondaryText
                            )
                            Text(
                                text = DateUtils.formatDate(member.nextDueDate),
                                style = MaterialTheme.typography.titleSmall,
                                color = if (summary.daysOverdue > 0) gymColors.error else gymColors.navyHeading
                            )
                        }
                    }
                    if (summary.remainingBalanceForCycle > 0) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = stringResource(
                                R.string.member_balance_due,
                                CurrencyUtils.formatInr(summary.remainingBalanceForCycle, sym, hide)
                            ),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = gymColors.error
                        )
                    }
                    if (lastReminder != null) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = stringResource(
                                R.string.member_last_reminded,
                                "${DateUtils.formatDateTime(lastReminder.sentAt)} (${lastReminder.channel})"
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = gymColors.secondaryText
                        )
                    }
                    if (member.notes.isNotBlank()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Note: ${member.notes}",
                            style = MaterialTheme.typography.bodySmall,
                            color = gymColors.secondaryText
                        )
                    }
                }
            }

            // Primary actions: Collect Fee + Remind
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    GymPrimaryButton(
                        text = stringResource(R.string.collect_title),
                        onClick = { onCollectFee(memberId) },
                        modifier = Modifier.weight(1f)
                    )
                    if (summary.remainingBalanceForCycle > 0 || summary.isDueOrOverdueNow) {
                        GymSecondaryButton(
                            text = stringResource(R.string.remind_btn),
                            onClick = { onRemind(summary) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Optional Modules Actions (ONLY shown when allowed by business type and enabled!)
            val allowAttendance = bt != null && ModuleRegistry.isModuleAllowed(bt, OptionalModule.ATTENDANCE) && settings.features.attendance
            val allowFreeze = bt != null && ModuleRegistry.isModuleAllowed(bt, OptionalModule.FREEZE) && settings.features.freeze && onOpenFreeze != null
            val allowRenewal = bt != null && ModuleRegistry.isModuleAllowed(bt, OptionalModule.RENEWAL) && settings.features.renewal && onOpenRenew != null
            val allowMeasurements = bt != null && ModuleRegistry.isModuleAllowed(bt, OptionalModule.MEASUREMENTS) && settings.features.measurements && onOpenMeasurements != null
            val allowExtras = bt != null && ModuleRegistry.isModuleAllowed(bt, OptionalModule.EXTRAS) && settings.features.extras && onOpenExtras != null
            val hasAnyOptional = allowAttendance || allowFreeze || allowRenewal || allowMeasurements || allowExtras

            if (hasAnyOptional) {
                item {
                    GymCard {
                        Text(
                            text = "Quick Module Actions",
                            style = MaterialTheme.typography.titleSmall,
                            color = gymColors.navyHeading
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (allowAttendance) {
                                onCheckIn?.let { fn ->
                                    GymSecondaryButton(text = "Check-in Today", onClick = { fn(memberId) })
                                }
                                onOpenMemberQr?.let { fn ->
                                    GymSecondaryButton(
                                        text = "${vocab?.personSingular(isHindi) ?: "ID"} QR Card",
                                        onClick = { fn(memberId) }
                                    )
                                }
                            }
                            if (allowFreeze && onOpenFreeze != null) {
                                GymSecondaryButton(text = stringResource(R.string.mod_freeze), onClick = { onOpenFreeze(memberId) })
                            }
                            if (allowRenewal && onOpenRenew != null) {
                                GymSecondaryButton(text = stringResource(R.string.mod_renewal), onClick = { onOpenRenew(memberId) })
                            }
                            if (allowMeasurements && onOpenMeasurements != null) {
                                GymSecondaryButton(text = stringResource(R.string.mod_measurements), onClick = { onOpenMeasurements(memberId) })
                            }
                            if (allowExtras && onOpenExtras != null) {
                                GymSecondaryButton(text = stringResource(R.string.mod_extras), onClick = { onOpenExtras(memberId) })
                            }
                        }
                    }
                }
            }

            // Payment History
            item {
                Text(
                    text = stringResource(R.string.member_payment_history),
                    style = MaterialTheme.typography.titleMedium,
                    color = gymColors.navyHeading
                )
            }
            if (memberPayments.isEmpty()) {
                item {
                    GymCard {
                        Text(
                            text = "No payments recorded yet.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = gymColors.secondaryText
                        )
                    }
                }
            } else {
                items(memberPayments, key = { it.id }) { p ->
                    EntryCard(
                        title = "${p.receiptNo} • ${p.mode}",
                        subtitle = DateUtils.formatDateTime(p.date),
                        secondaryLine = p.note.takeIf { it.isNotBlank() },
                        amountText = CurrencyUtils.formatInr(p.amount, sym, hide),
                        amountColor = if (p.amount < 0) gymColors.error else gymColors.success,
                        leadingContent = {
                            BoxIconHolder(
                                icon = Icons.Filled.ReceiptLong,
                                size = 40.dp,
                                iconSize = 20.dp
                            )
                        },
                        onClick = { onOpenReceipt(p) }
                    )
                }
            }

            if (reminderLogs.isNotEmpty()) {
                item {
                    Text(
                        text = stringResource(R.string.member_reminder_history),
                        style = MaterialTheme.typography.titleMedium,
                        color = gymColors.navyHeading
                    )
                }
                items(reminderLogs.take(5), key = { it.id }) { log ->
                    EntryCard(
                        title = "${log.channel} • ${CurrencyUtils.formatInr(log.amount, sym, hide)}",
                        subtitle = DateUtils.formatDateTime(log.sentAt),
                        leadingContent = {
                            BoxIconHolder(
                                icon = Icons.Filled.Notifications,
                                size = 38.dp,
                                iconSize = 18.dp
                            )
                        }
                    )
                }
            }
        }
    }

    if (showArchiveConfirm) {
        AlertDialog(
            onDismissRequest = { showArchiveConfirm = false },
            title = { Text(stringResource(R.string.action_archive)) },
            text = {
                val targetName = summary?.member?.name ?: vocab?.personSingular(isHindi)?.lowercase() ?: "record"
                val archiveBucket = if (isTuition) "Archived Students" else stringResource(R.string.members_archived)
                Text("Archive $targetName? You can restore anytime from $archiveBucket.")
            },
            confirmButton = {
                TextButton(onClick = {
                    showArchiveConfirm = false
                    onArchive(memberId)
                }) { Text(stringResource(R.string.action_archive), color = gymColors.error) }
            },
            dismissButton = {
                TextButton(onClick = { showArchiveConfirm = false }) { Text(stringResource(R.string.action_cancel)) }
            }
        )
    }
}
