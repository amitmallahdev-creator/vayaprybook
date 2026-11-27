package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.config.BusinessType
import com.example.core.util.AppLanguage
import com.example.core.util.CurrencyUtils
import com.example.data.datastore.AppSettings
import com.example.data.remote.SyncUiState
import com.example.domain.logic.MemberStatus
import com.example.ui.components.GymSecondaryButton
import com.example.ui.components.GymTopBar
import com.example.ui.components.QuickStartChecklistCard
import com.example.ui.components.SyncStatusBadgeChip
import com.example.ui.design.BoxTokens
import com.example.ui.design.MenuListRow
import com.example.ui.design.SectionCard
import com.example.ui.design.StatListRow
import com.example.ui.theme.LocalGymColors
import com.example.ui.viewmodel.DashboardMetrics

@Composable
fun DashboardScreen(
    metrics: DashboardMetrics,
    settings: AppSettings,
    isStaffMode: Boolean,
    hasNotificationPermission: Boolean,
    todayCheckInCount: Int = 0,
    monthlyProfit: Double = 0.0,
    syncState: SyncUiState = SyncUiState(),
    quickStartCollapsed: Boolean = false,
    onOpenSyncDetails: () -> Unit = {},
    onToggleQuickStartCollapsed: () -> Unit = {},
    onToggleQuickStartItem: (String, Boolean) -> Unit = { _, _ -> },
    onQuickStartDestination: (String) -> Unit = {},
    onToggleHideAmounts: () -> Unit,
    onOpenDueList: () -> Unit,
    onOpenMembersFilter: (MemberStatus?) -> Unit,
    onOpenPayments: () -> Unit,
    onOpenBackup: () -> Unit,
    onOpenNotifSettings: () -> Unit,
    onOpenAttendance: () -> Unit,
    onOpenExpenses: () -> Unit,
    onLoadSampleData: () -> Unit,
    onCollectFee: () -> Unit = onOpenPayments,
    onAddMember: () -> Unit = { onOpenMembersFilter(null) }
) {
    val gymColors = LocalGymColors.current
    val sym = settings.payment.currencySymbol
    val hideRevenue = settings.security.hideAmounts || isStaffMode
    val now = System.currentTimeMillis()
    val backupOverdue = !isStaffMode &&
        (settings.lastBackupTimestamp == 0L || (now - settings.lastBackupTimestamp) > 7L * 24 * 60 * 60 * 1000L) &&
        metrics.activeMembersCount > 0

    Scaffold(
        containerColor = gymColors.screenBackground,
        topBar = {
            GymTopBar(
                title = settings.profile.name.ifBlank { stringResource(R.string.app_name) },
                profile = settings.profile,
                actions = {
                    SyncStatusBadgeChip(
                        syncState = syncState,
                        onClick = onOpenSyncDetails
                    )
                    if (isStaffMode) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = gymColors.warningTint,
                            modifier = Modifier.padding(start = 6.dp, end = 4.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.lock_staff_badge),
                                style = MaterialTheme.typography.labelSmall,
                                color = gymColors.warning,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                    IconButton(onClick = onToggleHideAmounts) {
                        Icon(
                            imageVector = if (settings.security.hideAmounts) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                            contentDescription = stringResource(
                                if (settings.security.hideAmounts) R.string.dash_show_amounts else R.string.dash_hide_amounts
                            )
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        val dueListLabel = stringResource(R.string.due_list_title)
        val quickActions = listOf(
            Triple(
                stringResource(R.string.nav_collect),
                stringResource(R.string.dash_collect_fee_sub),
                Icons.Filled.AccountBalanceWallet to onCollectFee
            ),
            Triple(
                stringResource(R.string.members_add),
                stringResource(R.string.dash_add_member_sub),
                Icons.Filled.PersonAdd to onAddMember
            ),
            Triple(
                dueListLabel,
                stringResource(R.string.dash_due_list_sub),
                Icons.Filled.Schedule to onOpenDueList
            ),
            Triple(
                stringResource(R.string.nav_payments),
                stringResource(R.string.dash_payments_sub),
                Icons.Filled.ReceiptLong to onOpenPayments
            )
        )

            data class StatEntry(
                val id: String,
                val label: String,
                val value: String,
                val icon: ImageVector,
                val accent: Color,
                val onClick: () -> Unit
            )

            val stats = buildList {
                add(
                    StatEntry(
                        "today",
                        stringResource(R.string.dash_today_collection),
                        CurrencyUtils.formatInr(metrics.todayCollection, sym, hideRevenue),
                        Icons.Filled.AccountBalanceWallet,
                        gymColors.success,
                        onOpenPayments
                    )
                )
                add(
                    StatEntry(
                        "month",
                        stringResource(R.string.dash_month_collection),
                        CurrencyUtils.formatInr(metrics.monthCollection, sym, hideRevenue),
                        Icons.Filled.TrendingUp,
                        gymColors.accent,
                        onOpenPayments
                    )
                )
                add(
                    StatEntry(
                        "dues",
                        stringResource(R.string.dash_pending_dues),
                        CurrencyUtils.formatInr(metrics.totalPendingDues, sym, hideRevenue),
                        Icons.Filled.WarningAmber,
                        gymColors.error,
                        onOpenDueList
                    )
                )
                add(
                    StatEntry(
                        "overdue",
                        stringResource(R.string.dash_overdue),
                        metrics.overdueCount.toString(),
                        Icons.Filled.Schedule,
                        gymColors.error
                    ) { onOpenMembersFilter(MemberStatus.OVERDUE) }
                )
                add(
                    StatEntry(
                        "due_today",
                        stringResource(R.string.dash_due_today),
                        metrics.dueTodayCount.toString(),
                        Icons.Filled.Schedule,
                        gymColors.warning,
                        onOpenDueList
                    )
                )
                add(
                    StatEntry(
                        "exp_7d",
                        stringResource(R.string.dash_expiring_7d),
                        metrics.expiring7DaysCount.toString(),
                        Icons.Filled.Schedule,
                        gymColors.warning
                    ) { onOpenMembersFilter(MemberStatus.DUE_SOON) }
                )
                add(
                    StatEntry(
                        "new_joins",
                        stringResource(R.string.dash_new_joins),
                        metrics.newJoinsMonthCount.toString(),
                        Icons.Filled.PersonAdd,
                        gymColors.accent
                    ) { onOpenMembersFilter(null) }
                )
                add(
                    StatEntry(
                        "active",
                        stringResource(R.string.dash_active_members),
                        metrics.activeMembersCount.toString(),
                        Icons.Filled.Group,
                        gymColors.success
                    ) { onOpenMembersFilter(MemberStatus.ACTIVE) }
                )
                if (settings.features.attendance) {
                    add(
                        StatEntry(
                            "attendance",
                            stringResource(R.string.dash_today_attendance),
                            todayCheckInCount.toString(),
                            Icons.Filled.QrCodeScanner,
                            gymColors.accent,
                            onOpenAttendance
                        )
                    )
                }
                if (settings.features.expenses && !isStaffMode) {
                    add(
                        StatEntry(
                            "profit",
                            stringResource(R.string.dash_profit_card),
                            CurrencyUtils.formatInr(monthlyProfit, sym, hideRevenue),
                            Icons.Filled.TrendingUp,
                            if (monthlyProfit >= 0) gymColors.success else gymColors.error,
                            onOpenExpenses
                        )
                    )
                }
            }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(BoxTokens.ScreenPadding),
            verticalArrangement = Arrangement.spacedBy(BoxTokens.ListGap)
        ) {
                if (!hasNotificationPermission) {
                    item(key = "notif_banner") {
                        Surface(
                            shape = RoundedCornerShape(BoxTokens.CardCornerRadius),
                            color = gymColors.warningTint,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(onClick = onOpenNotifSettings)
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(Icons.Filled.NotificationsOff, contentDescription = null, tint = gymColors.warning)
                                Text(
                                    text = stringResource(R.string.dash_notif_banner),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = gymColors.bodyText,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(stringResource(R.string.action_open), color = gymColors.accent, style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }

                if (backupOverdue) {
                    item(key = "backup_banner") {
                        Surface(
                            shape = RoundedCornerShape(BoxTokens.CardCornerRadius),
                            color = gymColors.accentPill,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(onClick = onOpenBackup)
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(Icons.Filled.Backup, contentDescription = null, tint = gymColors.accent)
                                Text(
                                    text = stringResource(R.string.dash_backup_warning),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = gymColors.navyHeading,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                if (!isStaffMode) {
                    item(key = "quick_start") {
                        QuickStartChecklistCard(
                            businessType = BusinessType.GYM,
                            isHindi = settings.language == AppLanguage.HINDI,
                            completedIds = settings.quickStartCompletedIds,
                            collapsed = quickStartCollapsed,
                            onToggleCollapsed = onToggleQuickStartCollapsed,
                            onToggleItem = onToggleQuickStartItem,
                            onOpenDestination = onQuickStartDestination
                        )
                    }
                }

                item(key = "quick_actions_header") {
                    Text(
                        text = stringResource(R.string.home_quick_actions),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = gymColors.secondaryText
                    )
                }

                item(key = "gym_qa_list") {
                    SectionCard(contentPadding = 0.dp) {
                        quickActions.forEachIndexed { index, (title, subtitle, iconAndClick) ->
                            MenuListRow(
                                icon = iconAndClick.first,
                                title = title,
                                subtitle = subtitle,
                                onClick = iconAndClick.second,
                                modifier = if (title == dueListLabel) {
                                    Modifier.testTag("open_due_list_button")
                                } else {
                                    Modifier
                                }
                            )
                            if (index < quickActions.lastIndex) {
                                HorizontalDivider(color = gymColors.cardBorder)
                            }
                        }
                    }
                }

                item(key = "overview_header") {
                    Text(
                        text = stringResource(R.string.home_overview_stats),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = gymColors.secondaryText
                    )
                }

                item(key = "gym_stat_list") {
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

                if (!isStaffMode) {
                    item(key = "chart_card") {
                        SectionCard(title = stringResource(R.string.dash_chart_title)) {
                            SixMonthBarChart(
                                series = metrics.sixMonthSeries,
                                barColor = gymColors.accent,
                                currencySymbol = sym,
                                hideAmounts = hideRevenue
                            )
                        }
                    }
                }

                if (metrics.activeMembersCount == 0 && metrics.overdueCount == 0) {
                    item(key = "sample_prompt") {
                        SectionCard(title = stringResource(R.string.wizard_sample_data_question)) {
                            Text(
                                text = stringResource(R.string.wizard_sample_data_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = gymColors.secondaryText
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            GymSecondaryButton(
                                text = stringResource(R.string.members_load_sample),
                                onClick = onLoadSampleData,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }
    }
}

@Composable
private fun SixMonthBarChart(
    series: List<Pair<String, Double>>,
    barColor: Color,
    currencySymbol: String,
    hideAmounts: Boolean
) {
    val gymColors = LocalGymColors.current
    val maxVal = (series.maxOfOrNull { it.second } ?: 0.0).coerceAtLeast(1.0)

    Column(modifier = Modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(130.dp)
        ) {
            val count = series.size.coerceAtLeast(1)
            val slotWidth = size.width / count
            val barWidth = (slotWidth * 0.52f).coerceAtMost(36.dp.toPx())
            series.forEachIndexed { index, (_, value) ->
                val ratio = (value / maxVal).toFloat().coerceIn(0f, 1f)
                val barHeight = (size.height * 0.9f) * ratio
                val left = index * slotWidth + (slotWidth - barWidth) / 2f
                val top = size.height - barHeight
                drawRoundRect(
                    color = barColor.copy(alpha = if (value > 0) 1f else 0.18f),
                    topLeft = Offset(left, top.coerceAtMost(size.height - 6.dp.toPx())),
                    size = Size(barWidth, barHeight.coerceAtLeast(6.dp.toPx())),
                    cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            series.forEach { (label, value) ->
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = label.substringBefore(" "),
                        style = MaterialTheme.typography.labelSmall,
                        color = gymColors.secondaryText
                    )
                    Text(
                        text = if (hideAmounts) "••" else "$currencySymbol${(value / 1000.0).let { if (it >= 1) "${it.toInt()}k" else value.toInt().toString() }}",
                        style = MaterialTheme.typography.labelSmall,
                        color = gymColors.navyHeading
                    )
                }
            }
        }
    }
}
