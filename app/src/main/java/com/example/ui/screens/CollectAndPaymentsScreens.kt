package com.example.ui.screens

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.core.config.BusinessConfig
import com.example.core.config.BusinessType
import com.example.core.config.LocalBusinessProfile
import com.example.core.config.ModuleRegistry
import com.example.core.util.AppLanguage
import com.example.core.util.CurrencyUtils
import com.example.core.util.DateUtils
import com.example.core.util.QrCodeGenerator
import com.example.core.util.ReceiptGenerator
import com.example.data.datastore.AppSettings
import com.example.data.local.entity.PaymentEntity
import androidx.compose.material.icons.filled.ReceiptLong
import com.example.domain.logic.MemberFinancialSummary
import com.example.ui.components.AnimatedSuccessTick
import com.example.ui.components.EmptyStateView
import com.example.ui.components.GymCard
import com.example.ui.components.GymPrimaryButton
import com.example.ui.components.GymSecondaryButton
import com.example.ui.components.GymTopBar
import com.example.ui.design.BoxIconHolder
import com.example.ui.design.BoxTokens
import com.example.ui.design.EntryCard
import com.example.ui.theme.LocalGymColors
import com.example.ui.viewmodel.MainViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CollectFeeScreen(
    preselectedMemberId: String?,
    summaries: List<MemberFinancialSummary>,
    settings: AppSettings,
    viewModel: MainViewModel,
    onOpenReceipt: (PaymentEntity) -> Unit,
    onBack: () -> Unit
) {
    val gymColors = LocalGymColors.current
    val scope = rememberCoroutineScope()
    val bt = LocalBusinessProfile.current?.type ?: BusinessType.fromKeyOrNull(settings.businessType)
    val vocab = bt?.let { BusinessConfig.vocabulary(it) }
    val isHindi = settings.language == AppLanguage.HINDI
    val isTuition = bt == BusinessType.TUITION

    var selectedMemberId by remember(preselectedMemberId, summaries) {
        mutableStateOf(
            preselectedMemberId ?: summaries.firstOrNull { it.isDueOrOverdueNow }?.member?.id
                ?: summaries.firstOrNull()?.member?.id
        )
    }
    var showMemberPicker by remember { mutableStateOf(false) }

    val selectedSummary = remember(selectedMemberId, summaries) {
        summaries.firstOrNull { it.member.id == selectedMemberId }
    }

    var amountText by remember(selectedMemberId, selectedSummary?.remainingBalanceForCycle) {
        mutableStateOf(
            (selectedSummary?.remainingBalanceForCycle?.takeIf { it > 0 }
                ?: selectedSummary?.totalCycleDue ?: 0.0).toInt().toString()
        )
    }
    var discountText by remember { mutableStateOf("") }
    var discountIsPercent by remember { mutableStateOf(false) }
    var admissionText by remember(selectedMemberId) {
        mutableStateOf(
            selectedSummary?.admissionDue?.takeIf { it > 0 }?.toInt()?.toString() ?: ""
        )
    }
    var mode by remember { mutableStateOf(settings.payment.defaultMode) }
    var note by remember { mutableStateOf("") }

    var showConfirmDialog by remember { mutableStateOf(false) }
    var savedPayment by remember { mutableStateOf<PaymentEntity?>(null) }

    val enteredAmount = amountText.toDoubleOrNull() ?: 0.0
    val rawDiscount = discountText.toDoubleOrNull() ?: 0.0
    val effectiveDiscount = if (discountIsPercent) {
        ((selectedSummary?.remainingBalanceForCycle ?: 0.0) * rawDiscount / 100.0)
    } else {
        rawDiscount
    }
    val remainingAfter = ((selectedSummary?.remainingBalanceForCycle ?: 0.0) - enteredAmount - effectiveDiscount)
        .coerceAtLeast(0.0)

    // Generate live UPI QR bitmap if UPI ID is set and no custom uploaded QR image is overriding
    var generatedQrBitmap by remember { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(settings.payment.upiId, enteredAmount, selectedSummary?.member?.name) {
        if (settings.payment.upiId.isNotBlank()) {
            generatedQrBitmap = withContext(Dispatchers.Default) {
                val uri = QrCodeGenerator.buildUpiPayUri(
                    upiId = settings.payment.upiId,
                    payeeName = settings.profile.name,
                    amount = enteredAmount.takeIf { it > 0 },
                    note = selectedSummary?.member?.let { "${vocab?.feeTerm(false) ?: "Fee"} ${it.memberCode}" }
                )
                QrCodeGenerator.generateQrBitmap(uri, 420)
            }
        } else {
            generatedQrBitmap = null
        }
    }

    Scaffold(
        containerColor = gymColors.screenBackground,
        topBar = {
            GymTopBar(
                title = stringResource(R.string.collect_title),
                profile = settings.profile,
                showBack = preselectedMemberId != null,
                onBack = onBack
            )
        }
    ) { innerPadding ->
        if (savedPayment != null) {
            // Success screen
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                AnimatedSuccessTick()
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = stringResource(R.string.collect_success_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = gymColors.navyHeading
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "${savedPayment!!.memberNameSnapshot} • ${CurrencyUtils.formatInr(savedPayment!!.amount, settings.payment.currencySymbol)}",
                    style = MaterialTheme.typography.titleMedium,
                    color = gymColors.success
                )
                Text(
                    text = "${stringResource(R.string.receipt_no_label)}: ${savedPayment!!.receiptNo}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = gymColors.secondaryText
                )
                Spacer(modifier = Modifier.height(24.dp))
                GymPrimaryButton(
                    text = stringResource(R.string.collect_view_receipt),
                    onClick = { onOpenReceipt(savedPayment!!) },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(10.dp))
                GymSecondaryButton(
                    text = stringResource(R.string.action_done),
                    onClick = {
                        savedPayment = null
                        if (preselectedMemberId != null) onBack()
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
            return@Scaffold
        }

        if (summaries.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                EmptyStateView(
                    title = if (isTuition) {
                        if (isHindi) "अभी कोई छात्र नहीं है" else "No students yet"
                    } else {
                        stringResource(R.string.members_empty_title)
                    },
                    description = if (isTuition) {
                        if (isHindi) "फीस लेने के लिए पहले छात्र जोड़ें।" else "Add a student first to collect fees."
                    } else {
                        stringResource(R.string.members_empty_desc)
                    }
                )
            }
            return@Scaffold
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Person Selector
            GymCard(onClick = { showMemberPicker = true }) {
                Text(
                    text = if (isTuition) "Select ${vocab!!.personSingular(isHindi)}" else stringResource(R.string.collect_select_member),
                    style = MaterialTheme.typography.labelSmall,
                    color = gymColors.secondaryText
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = selectedSummary?.member?.name ?: "-",
                            style = MaterialTheme.typography.titleMedium,
                            color = gymColors.navyHeading
                        )
                        if (selectedSummary != null) {
                            Text(
                                text = "${selectedSummary.member.memberCode} • Due: ${DateUtils.formatDate(selectedSummary.member.nextDueDate)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = gymColors.secondaryText
                            )
                        }
                    }
                    Text("Change", color = gymColors.accent, style = MaterialTheme.typography.labelLarge)
                }
                DropdownMenu(
                    expanded = showMemberPicker,
                    onDismissRequest = { showMemberPicker = false }
                ) {
                    summaries.forEach { s ->
                        DropdownMenuItem(
                            text = {
                                Text("${s.member.name} (${s.member.memberCode}) - ${CurrencyUtils.formatInr(s.remainingBalanceForCycle, settings.payment.currencySymbol)}")
                            },
                            onClick = {
                                selectedMemberId = s.member.id
                                showMemberPicker = false
                            }
                        )
                    }
                }
            }

            // Duplicate period warning if already paid ahead
            if (selectedSummary != null && DateUtils.startOfDay(selectedSummary.member.nextDueDate) > DateUtils.startOfDay()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = gymColors.warningTint
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Filled.WarningAmber, contentDescription = null, tint = gymColors.warning)
                        Text(
                            text = stringResource(
                                R.string.collect_duplicate_warning,
                                selectedSummary.member.name,
                                DateUtils.formatDate(selectedSummary.member.nextDueDate)
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = gymColors.bodyText
                        )
                    }
                }
            }

            // White QR Card (Paytm / PhonePe style)
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = Color.White,
                border = androidx.compose.foundation.BorderStroke(1.dp, gymColors.cardBorder)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = stringResource(R.string.collect_qr_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = Color(0xFF0B2A5B)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    val customQr = settings.payment.qrImagePath
                    when {
                        !customQr.isNullOrBlank() && File(customQr).exists() -> {
                            AsyncImage(
                                model = File(customQr),
                                contentDescription = "UPI QR",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.size(180.dp)
                            )
                        }
                        generatedQrBitmap != null -> {
                            Image(
                                bitmap = generatedQrBitmap!!.asImageBitmap(),
                                contentDescription = "UPI QR",
                                modifier = Modifier.size(180.dp)
                            )
                        }
                        else -> {
                            Icon(
                                imageVector = Icons.Filled.QrCode2,
                                contentDescription = null,
                                tint = Color(0xFF6B7280),
                                modifier = Modifier.size(64.dp)
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = stringResource(R.string.collect_qr_missing),
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF6B7280)
                            )
                        }
                    }
                    if (settings.payment.upiId.isNotBlank()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "UPI ID: ${settings.payment.upiId}",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color(0xFF1F2937)
                        )
                    }
                }
            }

            // Amount, Discount, Mode, Note
            GymCard {
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it.filter { c -> c.isDigit() || c == '.' } },
                    label = { Text(stringResource(R.string.collect_amount_label)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("collect_amount_input")
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = discountText,
                        onValueChange = { discountText = it.filter { c -> c.isDigit() || c == '.' } },
                        label = { Text(stringResource(R.string.collect_discount_label)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    FilterChip(
                        selected = !discountIsPercent,
                        onClick = { discountIsPercent = false },
                        label = { Text(settings.payment.currencySymbol) }
                    )
                    FilterChip(
                        selected = discountIsPercent,
                        onClick = { discountIsPercent = true },
                        label = { Text("%") }
                    )
                }
                if ((selectedSummary?.admissionDue ?: 0.0) > 0) {
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = admissionText,
                        onValueChange = { admissionText = it.filter { c -> c.isDigit() || c == '.' } },
                        label = { Text(stringResource(R.string.collect_admission_label)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                if (remainingAfter > 0.0 && enteredAmount > 0.0) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = stringResource(
                            R.string.collect_partial_info,
                            CurrencyUtils.formatInr(remainingAfter, settings.payment.currencySymbol)
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = gymColors.warning,
                        fontWeight = FontWeight.Medium
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = stringResource(R.string.collect_mode_label),
                    style = MaterialTheme.typography.labelMedium,
                    color = gymColors.secondaryText
                )
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("UPI", "Cash", "Card", "Other").forEach { m ->
                        FilterChip(
                            selected = mode == m,
                            onClick = { mode = m },
                            label = { Text(m) }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text(stringResource(R.string.collect_note_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            GymPrimaryButton(
                text = stringResource(R.string.collect_btn_received),
                enabled = selectedSummary != null && enteredAmount > 0.0,
                onClick = { showConfirmDialog = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("payment_received_button")
            )
            Spacer(modifier = Modifier.height(16.dp))
        }
    }

    if (showConfirmDialog && selectedSummary != null) {
        AlertDialog(
            onDismissRequest = { showConfirmDialog = false },
            title = { Text(stringResource(R.string.collect_confirm_title)) },
            text = {
                Text(
                    stringResource(
                        R.string.collect_confirm_msg,
                        selectedSummary.member.name,
                        CurrencyUtils.formatInr(enteredAmount, settings.payment.currencySymbol),
                        mode
                    )
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showConfirmDialog = false
                    scope.launch {
                        val payment = viewModel.repo.collectFee(
                            memberId = selectedSummary.member.id,
                            amountReceived = enteredAmount,
                            discount = effectiveDiscount,
                            admissionFeePaid = admissionText.toDoubleOrNull() ?: 0.0,
                            lateFeePaid = selectedSummary.lateFeeDue,
                            extrasPaid = selectedSummary.extrasDue,
                            mode = mode,
                            note = note
                        )
                        savedPayment = payment
                    }
                }) { Text(stringResource(R.string.action_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmDialog = false }) { Text(stringResource(R.string.action_cancel)) }
            }
        )
    }
}

@Composable
fun ReceiptDialog(
    payment: PaymentEntity,
    settings: AppSettings,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val gymColors = LocalGymColors.current
    val sym = settings.payment.currencySymbol
    val bt = LocalBusinessProfile.current?.type ?: BusinessType.fromKeyOrNull(settings.businessType)
    val vocab = bt?.let { BusinessConfig.vocabulary(it) }
    val isHindi = settings.language == AppLanguage.HINDI
    val appName = stringResource(R.string.app_name)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(stringResource(R.string.receipt_title))
                Text(
                    text = "#${payment.receiptNo}",
                    style = MaterialTheme.typography.labelLarge,
                    color = gymColors.accent
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = settings.profile.name.ifBlank { appName },
                    style = MaterialTheme.typography.titleMedium,
                    color = gymColors.navyHeading
                )
                if (settings.profile.address.isNotBlank()) {
                    Text(settings.profile.address, style = MaterialTheme.typography.bodySmall, color = gymColors.secondaryText)
                }
                if (settings.profile.gstNumber.isNotBlank()) {
                    Text("GSTIN: ${settings.profile.gstNumber}", style = MaterialTheme.typography.bodySmall, color = gymColors.secondaryText)
                }
                HorizontalDivider()
                ReceiptLine(vocab?.personSingular(isHindi) ?: "Account", "${payment.memberNameSnapshot} (${payment.memberCodeSnapshot})")
                ReceiptLine(vocab?.planTerm(isHindi) ?: "Plan", payment.planNameSnapshot.ifBlank { "-" })
                ReceiptLine("Date", DateUtils.formatDateTime(payment.date))
                ReceiptLine("Mode", payment.mode)
                ReceiptLine("Amount Paid", CurrencyUtils.formatInr(payment.amount, sym))
                if (payment.discount > 0) ReceiptLine("Discount", CurrencyUtils.formatInr(payment.discount, sym))
                if (payment.gstAmount > 0) ReceiptLine("GST incl.", CurrencyUtils.formatInr(payment.gstAmount, sym))
                ReceiptLine("Balance Due", CurrencyUtils.formatInr(payment.balanceAfterPayment, sym))
                if (payment.nextDueDateAfterPayment > 0) {
                    ReceiptLine("Next Due", DateUtils.formatDate(payment.nextDueDateAfterPayment))
                }
                HorizontalDivider()
                Text(
                    text = settings.payment.receiptFooter,
                    style = MaterialTheme.typography.bodySmall,
                    color = gymColors.secondaryText
                )
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TextButton(onClick = {
                    scope.launch {
                        val file = ReceiptGenerator.createReceiptPdf(context, payment, settings)
                        ReceiptGenerator.shareFile(context, file, "application/pdf", "Share Receipt", "com.whatsapp")
                    }
                }) {
                    Text("WhatsApp")
                }
                TextButton(onClick = {
                    scope.launch {
                        val file = ReceiptGenerator.createReceiptPdf(context, payment, settings)
                        ReceiptGenerator.shareFile(context, file, "application/pdf", "Share Receipt PDF")
                    }
                }) {
                    Text("PDF")
                }
                TextButton(onClick = {
                    scope.launch {
                        val file = ReceiptGenerator.createReceiptPdf(context, payment, settings)
                        ReceiptGenerator.printPdfFile(context, file, "$appName Receipt ${payment.receiptNo}")
                    }
                }) {
                    Text(stringResource(R.string.action_print))
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_close)) }
        }
    )
}

@Composable
private fun ReceiptLine(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = LocalGymColors.current.secondaryText)
        Text(value, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PaymentsScreen(
    payments: List<PaymentEntity>,
    summaries: List<MemberFinancialSummary>,
    settings: AppSettings,
    isStaffMode: Boolean,
    viewModel: MainViewModel,
    onOpenReceipt: (PaymentEntity) -> Unit,
    onOpenReports: () -> Unit
) {
    val gymColors = LocalGymColors.current
    val scope = rememberCoroutineScope()
    val bt = LocalBusinessProfile.current?.type ?: BusinessType.fromKeyOrNull(settings.businessType)
    var showAdjustDialog by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = gymColors.screenBackground,
        topBar = {
            GymTopBar(
                title = stringResource(R.string.payments_title),
                profile = settings.profile,
                actions = {
                    if (!isStaffMode && (bt == null || ModuleRegistry.allowedReportTypes(bt).isNotEmpty())) {
                        TextButton(onClick = onOpenReports) {
                            Text(stringResource(R.string.reports_title).substringBefore(" "))
                        }
                    }
                }
            )
        },
        floatingActionButton = {
            if (!isStaffMode && summaries.isNotEmpty()) {
                FloatingActionButton(
                    onClick = { showAdjustDialog = true },
                    containerColor = gymColors.accent,
                    contentColor = Color.White
                ) {
                    Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.payments_adjustment))
                }
            }
        }
    ) { innerPadding ->
        if (payments.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                EmptyStateView(
                    title = stringResource(R.string.payments_title),
                    description = "Collected fees and receipts appear here permanently."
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
                items(payments, key = { it.id }) { p ->
                    EntryCard(
                        title = "${p.memberNameSnapshot} (${p.memberCodeSnapshot})",
                        subtitle = "${p.receiptNo} • ${p.mode} • ${p.type.uppercase()}",
                        secondaryLine = DateUtils.formatDateTime(p.date),
                        amountText = CurrencyUtils.formatInr(
                            p.amount,
                            settings.payment.currencySymbol,
                            settings.security.hideAmounts && isStaffMode
                        ),
                        amountColor = if (p.amount < 0) gymColors.error else gymColors.success,
                        leadingContent = {
                            BoxIconHolder(
                                icon = Icons.Filled.ReceiptLong,
                                tint = if (p.amount < 0) gymColors.error else gymColors.accent,
                                backgroundColor = if (p.amount < 0) gymColors.errorTint else null
                            )
                        },
                        onClick = { onOpenReceipt(p) }
                    )
                }
            }
        }
    }

    if (showAdjustDialog && summaries.isNotEmpty()) {
        var selectedMember by remember { mutableStateOf(summaries.first().member) }
        var amountText by remember { mutableStateOf("") }
        var isRefund by remember { mutableStateOf(true) }
        var mode by remember { mutableStateOf("UPI") }
        var reason by remember { mutableStateOf("") }
        var showPicker by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { showAdjustDialog = false },
            title = { Text(stringResource(R.string.payments_adjustment)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showPicker = true },
                        shape = RoundedCornerShape(10.dp),
                        color = gymColors.screenBackground
                    ) {
                        Text(
                            text = "${selectedMember.name} (${selectedMember.memberCode})",
                            modifier = Modifier.padding(12.dp),
                            style = MaterialTheme.typography.bodyMedium
                        )
                        DropdownMenu(expanded = showPicker, onDismissRequest = { showPicker = false }) {
                            summaries.forEach { s ->
                                DropdownMenuItem(
                                    text = { Text(s.member.name) },
                                    onClick = { selectedMember = s.member; showPicker = false }
                                )
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = isRefund, onClick = { isRefund = true }, label = { Text("Refund (-)") })
                        FilterChip(selected = !isRefund, onClick = { isRefund = false }, label = { Text("Adjustment (+)") })
                    }
                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { amountText = it.filter { c -> c.isDigit() || c == '.' } },
                        label = { Text("Amount (₹)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = reason,
                        onValueChange = { reason = it },
                        label = { Text(stringResource(R.string.payments_reason_required)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = reason.isNotBlank() && (amountText.toDoubleOrNull() ?: 0.0) > 0.0,
                    onClick = {
                        scope.launch {
                            viewModel.repo.recordAdjustmentOrRefund(
                                memberId = selectedMember.id,
                                amount = amountText.toDoubleOrNull() ?: 0.0,
                                isRefund = isRefund,
                                mode = mode,
                                reason = reason
                            )
                            showAdjustDialog = false
                        }
                    }
                ) { Text(stringResource(R.string.action_save)) }
            },
            dismissButton = {
                TextButton(onClick = { showAdjustDialog = false }) { Text(stringResource(R.string.action_cancel)) }
            }
        )
    }
}
