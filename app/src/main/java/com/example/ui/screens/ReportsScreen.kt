package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.config.BusinessConfig
import com.example.core.config.BusinessType
import com.example.core.config.LocalBusinessProfile
import com.example.core.config.ModuleRegistry
import com.example.core.config.ReportType
import com.example.core.util.AppLanguage
import com.example.core.util.CurrencyUtils
import com.example.core.util.DateUtils
import com.example.core.util.ReceiptGenerator
import com.example.data.datastore.AppSettings
import com.example.data.datastore.OptionalModule
import com.example.data.local.entity.AttendanceEntity
import com.example.data.local.entity.ExpenseEntity
import com.example.data.local.entity.MemberEntity
import com.example.data.local.entity.PaymentEntity
import com.example.data.local.entity.PlanEntity
import com.example.data.local.entity.ProductSaleEntity
import com.example.data.local.entity.TrainerEntity
import com.example.domain.logic.MemberFinancialSummary
import com.example.domain.logic.MemberStatus
import com.example.ui.components.GymCard
import com.example.ui.components.GymPrimaryButton
import com.example.ui.components.GymSecondaryButton
import com.example.ui.components.GymTopBar
import com.example.ui.theme.LocalGymColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private enum class ReportPeriod(val label: String) {
    TODAY("Today"),
    WEEK("This Week"),
    MONTH("This Month"),
    CUSTOM("Custom")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportsScreen(
    summaries: List<MemberFinancialSummary>,
    archivedMembers: List<MemberEntity>,
    payments: List<PaymentEntity>,
    plans: List<PlanEntity>,
    expenses: List<ExpenseEntity>,
    attendance: List<AttendanceEntity>,
    trainers: List<TrainerEntity>,
    productSales: List<ProductSaleEntity>,
    settings: AppSettings,
    isStaffMode: Boolean,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val gymColors = LocalGymColors.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val businessType = LocalBusinessProfile.current?.type
        ?: BusinessType.fromKeyOrNull(settings.businessType)
        ?: return
    val isHindi = settings.language == AppLanguage.HINDI
    val vocab = BusinessConfig.vocabulary(businessType)
    val allowedReports = remember(businessType) { ModuleRegistry.allowedReportTypes(businessType) }
    val appName = stringResource(R.string.app_name)
    val personSingular = vocab.personSingular(isHindi)
    val personPlural = vocab.personPlural(isHindi)
    val personPluralLower = personPlural.lowercase()
    val planTerm = vocab.planTerm(isHindi)

    val now = System.currentTimeMillis()
    var period by remember { mutableStateOf(ReportPeriod.MONTH) }
    var customStart by remember { mutableLongStateOf(DateUtils.startOfMonth(now)) }
    var customEnd by remember { mutableLongStateOf(DateUtils.endOfDay(now)) }
    var pickingStart by remember { mutableStateOf(false) }
    var pickingEnd by remember { mutableStateOf(false) }
    var selectedStatementMemberId by remember { mutableStateOf(summaries.firstOrNull()?.member?.id ?: "") }

    val (rangeStart, rangeEnd) = remember(period, customStart, customEnd, now) {
        when (period) {
            ReportPeriod.TODAY -> DateUtils.startOfDay(now) to DateUtils.endOfDay(now)
            ReportPeriod.WEEK -> DateUtils.addDays(DateUtils.startOfDay(now), -6) to DateUtils.endOfDay(now)
            ReportPeriod.MONTH -> DateUtils.startOfMonth(now) to DateUtils.endOfDay(now)
            ReportPeriod.CUSTOM -> DateUtils.startOfDay(customStart) to DateUtils.endOfDay(customEnd)
        }
    }

    val sym = settings.payment.currencySymbol
    val hide = settings.security.hideAmounts || isStaffMode
    val productsEnabled = ModuleRegistry.isModuleAllowed(businessType, OptionalModule.PRODUCTS) && settings.features.products
    val expensesEnabled = ReportType.EXPENSES in allowedReports &&
        ModuleRegistry.isModuleAllowed(businessType, OptionalModule.EXPENSES) &&
        settings.features.expenses
    val attendanceEnabled = ReportType.ATTENDANCE in allowedReports &&
        ModuleRegistry.isModuleAllowed(businessType, OptionalModule.ATTENDANCE) &&
        settings.features.attendance
    val trainersEnabled = ReportType.TRAINERS in allowedReports &&
        ModuleRegistry.isModuleAllowed(businessType, OptionalModule.TRAINERS) &&
        settings.features.trainers

    val periodPayments = remember(payments, rangeStart, rangeEnd) {
        payments.filter { it.date in rangeStart..rangeEnd }
    }
    val periodSales = remember(productSales, rangeStart, rangeEnd, productsEnabled) {
        if (productsEnabled) productSales.filter { it.date in rangeStart..rangeEnd } else emptyList()
    }
    val periodExpenses = remember(expenses, rangeStart, rangeEnd, expensesEnabled) {
        if (expensesEnabled) expenses.filter { it.date in rangeStart..rangeEnd } else emptyList()
    }
    val periodAttendance = remember(attendance, rangeStart, rangeEnd, attendanceEnabled) {
        if (attendanceEnabled) attendance.filter { it.dateDayMillis in rangeStart..rangeEnd } else emptyList()
    }

    val feeTotal = periodPayments.sumOf { it.amount }
    val salesTotal = periodSales.sumOf { it.totalAmount }
    val grandCollection = feeTotal + salesTotal
    val cashTotal = periodPayments.filter { it.mode.equals("Cash", true) }.sumOf { it.amount } +
        periodSales.filter { it.mode.equals("Cash", true) }.sumOf { it.totalAmount }
    val upiTotal = periodPayments.filter { it.mode.equals("UPI", true) }.sumOf { it.amount } +
        periodSales.filter { it.mode.equals("UPI", true) }.sumOf { it.totalAmount }
    val cardOtherTotal = grandCollection - cashTotal - upiTotal
    val expenseTotal = periodExpenses.sumOf { it.amount }
    val netProfit = grandCollection - expenseTotal

    val pendingDuesTotal = summaries.filter { it.isDueOrOverdueNow }.sumOf { it.remainingBalanceForCycle }
    val overdueCount = summaries.count { it.status == MemberStatus.OVERDUE && it.remainingBalanceForCycle > 0.0 }
    val newJoinsInRange = summaries.count { it.member.joinDate in rangeStart..rangeEnd }
    val leftInRange = archivedMembers.count { it.updatedAt in rangeStart..rangeEnd }
    val periodTitle = "${DateUtils.formatDate(rangeStart)} – ${DateUtils.formatDate(rangeEnd)}"

    fun buildSummaryLines(): List<Pair<String, String>> = buildList {
        add("Period" to periodTitle)
        add("Total Collection" to CurrencyUtils.formatInr(grandCollection, sym, hide))
        add("UPI Collection" to CurrencyUtils.formatInr(upiTotal, sym, hide))
        add("Cash Collection" to CurrencyUtils.formatInr(cashTotal, sym, hide))
        add("Card / Other" to CurrencyUtils.formatInr(cardOtherTotal, sym, hide))
        if (productsEnabled) {
            add("Product Sales" to CurrencyUtils.formatInr(salesTotal, sym, hide))
        }
        add("Pending Dues" to "${CurrencyUtils.formatInr(pendingDuesTotal, sym, hide)} ($overdueCount overdue)")
        add("New Joins / Archived" to "$newJoinsInRange joined / $leftInRange archived")
        if (expensesEnabled) {
            add("Expenses" to CurrencyUtils.formatInr(expenseTotal, sym, hide))
            add("Net Profit" to CurrencyUtils.formatInr(netProfit, sym, hide))
        }
        if (attendanceEnabled) {
            add("Attendance Check-ins" to "${periodAttendance.size} (${periodAttendance.map { it.memberId }.distinct().size} $personPluralLower)")
        }
    }

    Scaffold(
        containerColor = gymColors.screenBackground,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            GymTopBar(
                title = stringResource(R.string.reports_title),
                showBack = true,
                onBack = onBack
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Period Chips
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ReportPeriod.entries.forEach { p ->
                        FilterChip(
                            selected = period == p,
                            onClick = {
                                period = p
                                if (p == ReportPeriod.CUSTOM) pickingStart = true
                            },
                            label = { Text(p.label) },
                            modifier = Modifier.testTag("report_period_${p.name.lowercase()}")
                        )
                    }
                }
                Text(
                    text = periodTitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = gymColors.secondaryText,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            // Collection Breakdown Card
            if (ReportType.COLLECTION in allowedReports) {
                item {
                    GymCard {
                        Text("Collection Summary", style = MaterialTheme.typography.titleMedium, color = gymColors.navyHeading)
                        Spacer(Modifier.height(8.dp))
                        ReportKeyValueRow("Total Collection", CurrencyUtils.formatInr(grandCollection, sym, hide), gymColors.success, true)
                        ReportKeyValueRow("UPI", CurrencyUtils.formatInr(upiTotal, sym, hide))
                        ReportKeyValueRow("Cash", CurrencyUtils.formatInr(cashTotal, sym, hide))
                        ReportKeyValueRow("Card / Other", CurrencyUtils.formatInr(cardOtherTotal, sym, hide))
                        if (productsEnabled) {
                            ReportKeyValueRow("Supplements & Products", CurrencyUtils.formatInr(salesTotal, sym, hide))
                        }
                        ReportKeyValueRow("Transactions", periodPayments.size.toString())
                    }
                }
            }

            // Pending Dues & Member/Student Movement Card
            if (ReportType.DUES_MOVEMENT in allowedReports) {
                item {
                    GymCard {
                        Text("Dues & $personSingular Movement", style = MaterialTheme.typography.titleMedium, color = gymColors.navyHeading)
                        Spacer(Modifier.height(8.dp))
                        ReportKeyValueRow("Total Pending Dues", CurrencyUtils.formatInr(pendingDuesTotal, sym, hide), gymColors.error, true)
                        ReportKeyValueRow("Overdue $personPlural", overdueCount.toString())
                        ReportKeyValueRow("Active Total", summaries.size.toString())
                        ReportKeyValueRow("New Joins (Period)", newJoinsInRange.toString())
                        ReportKeyValueRow("Archived / Left (Period)", leftInRange.toString())
                    }
                }
            }

            // Plan-wise Count
            if (ReportType.PLANS in allowedReports) {
                item {
                    GymCard {
                        Text("$planTerm-wise $personPlural", style = MaterialTheme.typography.titleMedium, color = gymColors.navyHeading)
                        Spacer(Modifier.height(8.dp))
                        if (plans.isEmpty()) {
                            Text("No plans configured.", style = MaterialTheme.typography.bodySmall, color = gymColors.secondaryText)
                        } else {
                            plans.forEach { plan ->
                                val count = summaries.count { it.member.planId == plan.id }
                                ReportKeyValueRow(plan.name, "$count $personPluralLower")
                            }
                        }
                    }
                }
            }

            // Optional Module Reports (Expenses / Attendance / Trainers)
            if (expensesEnabled && !isStaffMode) {
                item {
                    GymCard {
                        Text("Expenses & Profit", style = MaterialTheme.typography.titleMedium, color = gymColors.navyHeading)
                        Spacer(Modifier.height(8.dp))
                        ReportKeyValueRow("Expenses (${periodExpenses.size})", CurrencyUtils.formatInr(expenseTotal, sym, hide), gymColors.error)
                        ReportKeyValueRow(
                            "Net Profit",
                            CurrencyUtils.formatInr(netProfit, sym, hide),
                            if (netProfit >= 0) gymColors.success else gymColors.error,
                            bold = true
                        )
                    }
                }
            }

            if (attendanceEnabled) {
                item {
                    val uniqueVisitors = periodAttendance.map { it.memberId }.distinct().size
                    GymCard {
                        Text("Attendance Summary", style = MaterialTheme.typography.titleMedium, color = gymColors.navyHeading)
                        Spacer(Modifier.height(8.dp))
                        ReportKeyValueRow("Total Check-ins", periodAttendance.size.toString())
                        ReportKeyValueRow("Unique $personPlural", uniqueVisitors.toString())
                    }
                }
            }

            if (trainersEnabled && trainers.isNotEmpty()) {
                item {
                    GymCard {
                        Text("Trainer-wise $personPlural", style = MaterialTheme.typography.titleMedium, color = gymColors.navyHeading)
                        Spacer(Modifier.height(8.dp))
                        trainers.forEach { t ->
                            val cnt = summaries.count { it.member.trainerId == t.id }
                            ReportKeyValueRow(t.name, "$cnt $personPluralLower")
                        }
                    }
                }
            }

            // Export & WhatsApp Share Actions
            if (!isStaffMode) {
                item {
                    GymCard {
                        Text("Export & Share Report", style = MaterialTheme.typography.titleMedium, color = gymColors.navyHeading)
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            GymPrimaryButton(
                                text = "Export PDF",
                                onClick = {
                                    scope.launch {
                                        val file = ReceiptGenerator.createCollectionReportPdf(
                                            context = context,
                                            periodTitle = periodTitle,
                                            summaryLines = buildSummaryLines(),
                                            payments = periodPayments,
                                            settings = settings
                                        )
                                        ReceiptGenerator.shareFile(context, file, "application/pdf", "Share Collection Report")
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("export_report_pdf_btn")
                            )
                            GymSecondaryButton(
                                text = "Export CSV",
                                onClick = {
                                    scope.launch {
                                        val csvFile = withContext(Dispatchers.IO) {
                                            val dir = File(context.cacheDir, "reports").apply { mkdirs() }
                                            val out = File(dir, "${appName.replace(" ", "_")}_Collection_${System.currentTimeMillis()}.csv")
                                            out.bufferedWriter().use { w ->
                                                w.write("ReceiptNo,Date,Code,Name,Plan,Mode,Amount,Discount,Note\n")
                                                periodPayments.forEach { p ->
                                                    w.write("\"${p.receiptNo}\",\"${DateUtils.formatDate(p.date)}\",\"${p.memberCodeSnapshot}\",\"${p.memberNameSnapshot.replace("\"", "\"\"")}\",\"${p.planNameSnapshot}\",\"${p.mode}\",${p.amount},${p.discount},\"${p.note.replace("\"", "\"\"")}\"\n")
                                                }
                                            }
                                            out
                                        }
                                        ReceiptGenerator.shareFile(context, csvFile, "text/csv", "Share Collection CSV")
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("export_report_csv_btn")
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        GymSecondaryButton(
                            text = "Share Summary on WhatsApp",
                            onClick = {
                                val textSummary = buildString {
                                    append("*${settings.profile.name.ifBlank { appName }} Report*\n")
                                    buildSummaryLines().forEach { (k, v) ->
                                        append("$k: $v\n")
                                    }
                                }
                                val intent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, textSummary)
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                }
                                context.startActivity(Intent.createChooser(intent, "Share Report").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            // Individual Statement PDF
            if (ReportType.STATEMENTS in allowedReports && summaries.isNotEmpty()) {
                item {
                    GymCard {
                        Text("$personSingular Statement PDF", style = MaterialTheme.typography.titleMedium, color = gymColors.navyHeading)
                        Spacer(Modifier.height(8.dp))
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            summaries.forEach { s ->
                                FilterChip(
                                    selected = selectedStatementMemberId == s.member.id,
                                    onClick = { selectedStatementMemberId = s.member.id },
                                    label = { Text(s.member.name) }
                                )
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        GymSecondaryButton(
                            text = "Generate & Share Statement PDF",
                            enabled = selectedStatementMemberId.isNotBlank(),
                            onClick = {
                                val target = summaries.firstOrNull { it.member.id == selectedStatementMemberId }
                                if (target != null) {
                                    val mPayments = payments.filter { it.memberId == target.member.id }
                                    scope.launch {
                                        val file = ReceiptGenerator.createMemberStatementPdf(
                                            context = context,
                                            memberName = target.member.name,
                                            memberCode = target.member.memberCode,
                                            phone = target.member.phone,
                                            planName = target.plan?.name ?: target.member.planNameSnapshot,
                                            joinDate = target.member.joinDate,
                                            nextDueDate = target.member.nextDueDate,
                                            balanceDue = target.remainingBalanceForCycle,
                                            payments = mPayments,
                                            settings = settings
                                        )
                                        ReceiptGenerator.shareFile(context, file, "application/pdf", "Share $personSingular Statement")
                                    }
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("member_statement_pdf_btn")
                        )
                    }
                }
            }
        }
    }

    if (pickingStart) {
        val state = rememberDatePickerState(initialSelectedDateMillis = customStart)
        DatePickerDialog(
            onDismissRequest = { pickingStart = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { customStart = DateUtils.startOfDay(it) }
                    pickingStart = false
                    pickingEnd = true
                }) { Text("Next: End Date") }
            },
            dismissButton = {
                TextButton(onClick = { pickingStart = false }) { Text(stringResource(R.string.action_cancel)) }
            }
        ) { DatePicker(state = state) }
    }

    if (pickingEnd) {
        val state = rememberDatePickerState(initialSelectedDateMillis = customEnd)
        DatePickerDialog(
            onDismissRequest = { pickingEnd = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let {
                        customEnd = DateUtils.endOfDay(it).coerceAtLeast(customStart)
                    }
                    pickingEnd = false
                }) { Text(stringResource(R.string.action_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { pickingEnd = false }) { Text(stringResource(R.string.action_cancel)) }
            }
        ) { DatePicker(state = state) }
    }
}

@Composable
private fun ReportKeyValueRow(
    label: String,
    value: String,
    valueColor: androidx.compose.ui.graphics.Color? = null,
    bold: Boolean = false
) {
    val gymColors = LocalGymColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = gymColors.secondaryText)
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.SemiBold,
            color = valueColor ?: gymColors.navyHeading
        )
    }
}
