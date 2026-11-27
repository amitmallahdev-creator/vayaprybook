package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.EventBusy
import androidx.compose.material.icons.filled.PauseCircleOutline
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.core.config.BusinessConfig
import com.example.core.config.BusinessType
import com.example.core.config.LocalBusinessProfile
import com.example.core.util.CurrencyUtils
import com.example.core.util.DateUtils
import com.example.core.util.QrCodeGenerator
import com.example.core.util.ReceiptGenerator
import com.example.data.datastore.AppSettings
import com.example.data.local.entity.AttendanceEntity
import com.example.data.local.entity.ExpenseEntity
import com.example.data.local.entity.MemberFreezeEntity
import com.example.data.local.entity.PlanEntity
import com.example.data.local.entity.RenewalHistoryEntity
import com.example.data.repository.ModuleRepository
import com.example.domain.logic.MemberFinancialSummary
import com.example.domain.logic.MemberStatus
import com.example.ui.components.EmptyStateView
import com.example.ui.components.GymCard
import com.example.ui.components.GymPrimaryButton
import com.example.ui.components.GymSecondaryButton
import com.example.ui.components.GymTopBar
import com.example.ui.components.StatusBadgeChip
import com.example.ui.design.BoxIconHolder
import com.example.ui.design.EntryCard
import com.example.ui.design.InitialAvatarCircle
import com.example.ui.theme.LocalGymColors
import com.example.ui.viewmodel.MainViewModel
import com.google.zxing.BinaryBitmap
import com.google.zxing.MultiFormatReader
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.common.HybridBinarizer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import java.util.concurrent.Executors

@Composable
fun AttendanceModuleScreen(
    preselectedMemberId: String?,
    summaries: List<MemberFinancialSummary>,
    attendanceList: List<AttendanceEntity>,
    settings: AppSettings,
    viewModel: MainViewModel,
    onRemindMember: (MemberFinancialSummary) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val gymColors = LocalGymColors.current
    val scope = rememberCoroutineScope()
    val snackbarHost = remember { SnackbarHostState() }
    val bt = LocalBusinessProfile.current?.type ?: BusinessType.fromKeyOrNull(settings.businessType)
    val vocab = bt?.let { BusinessConfig.vocabulary(it) }
    val personLabel = vocab?.personSingular(false) ?: "Account"
    val peopleLabel = vocab?.personPlural(false) ?: "Accounts"
    val placeLabel = vocab?.placeWord(false) ?: "front"

    var tabIndex by remember { mutableIntStateOf(0) }
    var search by remember { mutableStateOf("") }
    var showQrScanner by remember { mutableStateOf(false) }
    var qrCardMember by remember { mutableStateOf<MemberFinancialSummary?>(summaries.firstOrNull { it.member.id == preselectedMemberId }) }

    var hasCameraPerm by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
    }
    val cameraPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasCameraPerm = granted
        if (granted) showQrScanner = true
    }

    val todayStart = DateUtils.startOfDay()
    val todayAttendance = remember(attendanceList, todayStart) {
        attendanceList.filter { it.dateDayMillis == todayStart }
    }
    val checkedInTodayIds = remember(todayAttendance) { todayAttendance.map { it.memberId }.toSet() }

    val sevenDaysAgo = DateUtils.addDays(todayStart, -7)
    val notVisited7Days = remember(summaries, attendanceList, sevenDaysAgo) {
        val lastVisitByMember = attendanceList.groupBy { it.memberId }
            .mapValues { (_, list) -> list.maxOfOrNull { it.dateDayMillis } ?: 0L }
        summaries.filter { s ->
            s.status != MemberStatus.FROZEN && s.status != MemberStatus.INACTIVE &&
                (lastVisitByMember[s.member.id] ?: s.member.joinDate) <= sevenDaysAgo
        }
    }

    fun performCheckIn(summary: MemberFinancialSummary, method: String = "MANUAL") {
        scope.launch {
            val res = viewModel.moduleRepo.checkInMember(
                memberId = summary.member.id,
                method = method,
                isExpiredOrOverdue = summary.status == MemberStatus.OVERDUE
            )
            val msg = when (res) {
                ModuleRepository.CheckInResult.Success -> "Checked in: ${summary.member.name}"
                ModuleRepository.CheckInResult.AlreadyCheckedInToday -> "${summary.member.name} already checked in today"
                is ModuleRepository.CheckInResult.BlockedOverdue -> "Check-in blocked: ${res.memberName} is overdue"
                is ModuleRepository.CheckInResult.WarnOverdueCheckedIn -> "Checked in (Warning: ${res.memberName} fee is overdue!)"
                ModuleRepository.CheckInResult.MemberNotFound -> "$personLabel not found"
            }
            snackbarHost.showSnackbar(msg)
        }
    }

    Scaffold(
        containerColor = gymColors.screenBackground,
        snackbarHost = { SnackbarHost(snackbarHost) },
        topBar = {
            GymTopBar(
                title = stringResource(R.string.mod_attendance),
                showBack = true,
                onBack = onBack,
                actions = {
                    IconButton(onClick = {
                        if (hasCameraPerm) showQrScanner = true
                        else cameraPermLauncher.launch(Manifest.permission.CAMERA)
                    }) {
                        Icon(Icons.Filled.QrCodeScanner, contentDescription = "Scan $personLabel QR")
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            TabRow(selectedTabIndex = tabIndex) {
                Tab(selected = tabIndex == 0, onClick = { tabIndex = 0 }, text = { Text("Check-in (${todayAttendance.size})") })
                Tab(selected = tabIndex == 1, onClick = { tabIndex = 1 }, text = { Text("Absent 7d (${notVisited7Days.size})") })
                Tab(selected = tabIndex == 2, onClick = { tabIndex = 2 }, text = { Text("Settings") })
            }

            when (tabIndex) {
                0 -> {
                    OutlinedTextField(
                        value = search,
                        onValueChange = { search = it },
                        placeholder = { Text("Search ${personLabel.lowercase()} to check in…") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp)
                    )
                    val filtered = remember(summaries, search) {
                        val q = search.trim().lowercase()
                        if (q.isEmpty()) summaries else summaries.filter {
                            it.member.name.lowercase().contains(q) || it.member.memberCode.lowercase().contains(q)
                        }
                    }
                    LazyColumn(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(filtered, key = { it.member.id }) { s ->
                            val isCheckedIn = s.member.id in checkedInTodayIds
                            EntryCard(
                                title = s.member.name,
                                subtitle = s.member.memberCode,
                                leadingContent = { InitialAvatarCircle(text = s.member.name) },
                                statusChip = { StatusBadgeChip(status = s.status) },
                                bottomContent = {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        IconButton(onClick = { qrCardMember = s }) {
                                            Icon(Icons.Filled.QrCode2, contentDescription = "QR Card", tint = gymColors.accent)
                                        }
                                        if (isCheckedIn) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Icon(Icons.Filled.CheckCircle, contentDescription = "Checked in", tint = gymColors.success)
                                                Text(
                                                    "Checked in",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = gymColors.success,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                            }
                                        } else {
                                            GymPrimaryButton(text = "Check In", onClick = { performCheckIn(s) })
                                        }
                                    }
                                }
                            )
                        }
                    }
                }

                1 -> {
                    if (notVisited7Days.isEmpty()) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            EmptyStateView("All active ${peopleLabel.lowercase()} visited recently", "No one has missed 7+ days.")
                        }
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(notVisited7Days, key = { it.member.id }) { s ->
                                EntryCard(
                                    title = s.member.name,
                                    subtitle = "Not visited in 7+ days • ${s.member.phone}",
                                    leadingContent = {
                                        BoxIconHolder(
                                            icon = Icons.Filled.EventBusy,
                                            tint = gymColors.warning,
                                            backgroundColor = gymColors.warningTint
                                        )
                                    },
                                    trailingActions = {
                                        GymSecondaryButton(text = "Remind", onClick = { onRemindMember(s) })
                                    }
                                )
                            }
                        }
                    }
                }

                2 -> {
                    Column(Modifier.padding(16.dp)) {
                        GymCard {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text("Block check-in for overdue ${peopleLabel.lowercase()}", style = MaterialTheme.typography.titleSmall, color = gymColors.navyHeading)
                                    Text("When OFF, shows a warning instead of blocking.", style = MaterialTheme.typography.bodySmall, color = gymColors.secondaryText)
                                }
                                Switch(
                                    checked = settings.moduleConfig.blockExpiredCheckIn,
                                    onCheckedChange = {
                                        viewModel.updateModuleConfig(settings.moduleConfig.copy(blockExpiredCheckIn = it))
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (qrCardMember != null) {
        val m = qrCardMember!!.member
        var qrBmp by remember(m.id) { mutableStateOf<Bitmap?>(null) }
        LaunchedEffect(m.id) {
            qrBmp = withContext(Dispatchers.Default) {
                QrCodeGenerator.generateQrBitmap(QrCodeGenerator.buildMemberQrContent(m.id), 440)
            }
        }
        AlertDialog(
            onDismissRequest = { qrCardMember = null },
            title = { Text("${m.name} (${m.memberCode})") },
            text = {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                    qrBmp?.let { bmp ->
                        Image(bitmap = bmp.asImageBitmap(), contentDescription = "$personLabel QR", modifier = Modifier.size(200.dp))
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("Scan at $placeLabel desk for instant check-in", style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val bmp = qrBmp ?: return@TextButton
                    scope.launch(Dispatchers.IO) {
                        val file = File(context.cacheDir, "QR_${m.memberCode}.png")
                        FileOutputStream(file).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
                        ReceiptGenerator.shareFile(context, file, "image/png", "Share $personLabel QR")
                    }
                }) { Text(stringResource(R.string.action_share)) }
            },
            dismissButton = {
                TextButton(onClick = { qrCardMember = null }) { Text(stringResource(R.string.action_close)) }
            }
        )
    }

    if (showQrScanner) {
        QrScannerDialog(
            title = "Scan $personLabel QR",
            onScannedMemberId = { memberId ->
                showQrScanner = false
                val target = summaries.firstOrNull { it.member.id == memberId }
                if (target != null) {
                    performCheckIn(target, method = "QR")
                } else {
                    scope.launch { snackbarHost.showSnackbar("Unknown ${personLabel.lowercase()} QR") }
                }
            },
            onDismiss = { showQrScanner = false }
        )
    }
}

@Composable
private fun QrScannerDialog(
    title: String,
    onScannedMemberId: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val executor = remember { Executors.newSingleThreadExecutor() }
    var handled by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        onDispose { executor.shutdown() }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(260.dp)
            ) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        val previewView = PreviewView(ctx)
                        val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
                        cameraProviderFuture.addListener({
                            val cameraProvider = cameraProviderFuture.get()
                            val preview = Preview.Builder().build().also {
                                it.setSurfaceProvider(previewView.surfaceProvider)
                            }
                            val analysis = ImageAnalysis.Builder()
                                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                                .build()
                            val reader = MultiFormatReader()
                            analysis.setAnalyzer(executor) { imageProxy ->
                                if (handled) {
                                    imageProxy.close()
                                    return@setAnalyzer
                                }
                                runCatching {
                                    val buffer = imageProxy.planes[0].buffer
                                    val bytes = ByteArray(buffer.remaining())
                                    buffer.get(bytes)
                                    val source = PlanarYUVLuminanceSource(
                                        bytes, imageProxy.width, imageProxy.height,
                                        0, 0, imageProxy.width, imageProxy.height, false
                                    )
                                    val result = reader.decodeWithState(BinaryBitmap(HybridBinarizer(source)))
                                    val parsed = QrCodeGenerator.parseMemberQrContent(result.text)
                                    if (parsed != null) {
                                        handled = true
                                        ContextCompat.getMainExecutor(ctx).execute {
                                            onScannedMemberId(parsed)
                                        }
                                    }
                                }.also {
                                    reader.reset()
                                    imageProxy.close()
                                }
                            }
                            runCatching {
                                cameraProvider.unbindAll()
                                cameraProvider.bindToLifecycle(
                                    lifecycleOwner,
                                    CameraSelector.DEFAULT_BACK_CAMERA,
                                    preview,
                                    analysis
                                )
                            }
                        }, ContextCompat.getMainExecutor(ctx))
                        previewView
                    }
                )
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        }
    )
}

@Composable
fun FreezeModuleScreen(
    preselectedMemberId: String?,
    summaries: List<MemberFinancialSummary>,
    freezes: List<MemberFreezeEntity>,
    viewModel: MainViewModel,
    onBack: () -> Unit
) {
    val gymColors = LocalGymColors.current
    val scope = rememberCoroutineScope()
    var selected by remember { mutableStateOf(summaries.firstOrNull { it.member.id == preselectedMemberId } ?: summaries.firstOrNull()) }
    var daysText by remember { mutableStateOf("7") }
    var reason by remember { mutableStateOf("") }

    Scaffold(
        containerColor = gymColors.screenBackground,
        topBar = { GymTopBar(stringResource(R.string.mod_freeze), showBack = true, onBack = onBack) }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (selected != null) {
                item {
                    GymCard {
                        Text("Freeze Member Plan", style = MaterialTheme.typography.titleMedium, color = gymColors.navyHeading)
                        Spacer(Modifier.height(8.dp))
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            summaries.forEach { s ->
                                FilterChip(
                                    selected = selected?.member?.id == s.member.id,
                                    onClick = { selected = s },
                                    label = { Text(s.member.name) }
                                )
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        OutlinedTextField(
                            value = daysText,
                            onValueChange = { daysText = it.filter { c -> c.isDigit() } },
                            label = { Text("Freeze duration (days)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = reason,
                            onValueChange = { reason = it },
                            label = { Text("Reason (e.g., Travel / Injury)") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(10.dp))
                        val isFrozen = selected!!.status == MemberStatus.FROZEN
                        if (isFrozen) {
                            GymSecondaryButton(
                                text = "Unfreeze Now",
                                onClick = { scope.launch { viewModel.moduleRepo.unfreezeMember(selected!!.member) } },
                                modifier = Modifier.fillMaxWidth()
                            )
                        } else {
                            GymPrimaryButton(
                                text = "Freeze & Shift Due Date",
                                enabled = (daysText.toIntOrNull() ?: 0) > 0,
                                onClick = {
                                    val days = (daysText.toIntOrNull() ?: 7).coerceAtLeast(1)
                                    val from = DateUtils.startOfDay()
                                    val to = DateUtils.addDays(from, days - 1)
                                    scope.launch {
                                        viewModel.moduleRepo.freezeMember(selected!!.member, from, to, reason)
                                        reason = ""
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }

            item { Text("Freeze History", style = MaterialTheme.typography.titleMedium, color = gymColors.navyHeading) }
            items(freezes, key = { it.id }) { f ->
                val memberName = summaries.firstOrNull { it.member.id == f.memberId }?.member?.name ?: "Member"
                EntryCard(
                    title = memberName,
                    subtitle = "${DateUtils.formatDate(f.fromDate)} → ${DateUtils.formatDate(f.toDate)} (+${f.daysAdded}d)",
                    secondaryLine = f.reason.takeIf { it.isNotBlank() },
                    leadingContent = {
                        BoxIconHolder(
                            icon = Icons.Filled.PauseCircleOutline,
                            tint = if (f.isActive) gymColors.accent else gymColors.secondaryText
                        )
                    },
                    amountText = if (f.isActive) "Active" else "Ended",
                    amountColor = if (f.isActive) gymColors.accent else gymColors.secondaryText
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RenewalModuleScreen(
    preselectedMemberId: String?,
    summaries: List<MemberFinancialSummary>,
    plans: List<PlanEntity>,
    renewals: List<RenewalHistoryEntity>,
    settings: AppSettings,
    viewModel: MainViewModel,
    onBack: () -> Unit
) {
    val gymColors = LocalGymColors.current
    val scope = rememberCoroutineScope()
    val bt = LocalBusinessProfile.current?.type ?: BusinessType.fromKeyOrNull(settings.businessType)
    val vocab = bt?.let { BusinessConfig.vocabulary(it) }
    var selected by remember { mutableStateOf(summaries.firstOrNull { it.member.id == preselectedMemberId } ?: summaries.firstOrNull()) }
    var targetPlan by remember(plans) { mutableStateOf(plans.firstOrNull()) }
    var adjustmentText by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }

    Scaffold(
        containerColor = gymColors.screenBackground,
        topBar = { GymTopBar(stringResource(R.string.mod_renewal), showBack = true, onBack = onBack) }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (selected != null && targetPlan != null) {
                item {
                    GymCard {
                        Text("One-Tap Renew or Upgrade ${vocab?.planTerm(false) ?: "Plan"}", style = MaterialTheme.typography.titleMedium, color = gymColors.navyHeading)
                        Spacer(Modifier.height(8.dp))
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            summaries.forEach { s ->
                                FilterChip(selected = selected?.member?.id == s.member.id, onClick = { selected = s }, label = { Text(s.member.name) })
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            plans.forEach { p ->
                                FilterChip(
                                    selected = targetPlan?.id == p.id,
                                    onClick = { targetPlan = p },
                                    label = { Text("${p.name} (${CurrencyUtils.formatInr(p.price, settings.payment.currencySymbol)})") }
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = adjustmentText,
                            onValueChange = { adjustmentText = it.filter { c -> c.isDigit() || c == '.' || c == '-' } },
                            label = { Text("Balance adjustment ₹ (optional)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("Note (optional)") }, modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(10.dp))
                        GymPrimaryButton(
                            text = "Renew / Apply Plan",
                            onClick = {
                                scope.launch {
                                    viewModel.moduleRepo.renewOrChangePlan(
                                        member = selected!!.member,
                                        newPlan = targetPlan!!,
                                        adjustmentAmount = adjustmentText.toDoubleOrNull() ?: 0.0,
                                        note = note
                                    )
                                    note = ""
                                    adjustmentText = ""
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            item { Text("Renewal History", style = MaterialTheme.typography.titleMedium, color = gymColors.navyHeading) }
            items(renewals, key = { it.id }) { r ->
                val memberName = summaries.firstOrNull { it.member.id == r.memberId }?.member?.name ?: vocab?.personSingular(false) ?: "Account"
                EntryCard(
                    title = "$memberName: ${r.oldPlanName} → ${r.newPlanName}",
                    subtitle = "Due: ${DateUtils.formatDate(r.oldDueDate)} → ${DateUtils.formatDate(r.newDueDate)}",
                    leadingContent = {
                        BoxIconHolder(icon = Icons.Filled.Sync)
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExpensesModuleScreen(
    expenses: List<ExpenseEntity>,
    monthCollection: Double,
    settings: AppSettings,
    viewModel: MainViewModel,
    onBack: () -> Unit
) {
    val gymColors = LocalGymColors.current
    val scope = rememberCoroutineScope()
    val sym = settings.payment.currencySymbol
    val monthStart = DateUtils.startOfMonth()
    val monthlyTotal = remember(expenses, monthStart) {
        expenses.filter { it.date >= monthStart }.sumOf { it.amount }
    }
    var showAdd by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = gymColors.screenBackground,
        topBar = { GymTopBar(stringResource(R.string.mod_expenses), showBack = true, onBack = onBack) },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAdd = true },
                containerColor = gymColors.accent,
                contentColor = Color.White
            ) { Icon(Icons.Filled.Add, contentDescription = "Add Expense") }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                GymCard {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column {
                            Text("This Month Expenses", style = MaterialTheme.typography.bodySmall, color = gymColors.secondaryText)
                            Text(CurrencyUtils.formatInr(monthlyTotal, sym), style = MaterialTheme.typography.headlineSmall, color = gymColors.error, fontWeight = FontWeight.Bold)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("Monthly Profit", style = MaterialTheme.typography.bodySmall, color = gymColors.secondaryText)
                            val profit = monthCollection - monthlyTotal
                            Text(
                                CurrencyUtils.formatInr(profit, sym),
                                style = MaterialTheme.typography.headlineSmall,
                                color = if (profit >= 0) gymColors.success else gymColors.error,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            items(expenses, key = { it.id }) { e ->
                EntryCard(
                    title = e.category,
                    subtitle = "${DateUtils.formatDate(e.date)}${if (e.note.isNotBlank()) " • ${e.note}" else ""}",
                    leadingContent = {
                        BoxIconHolder(
                            icon = Icons.Filled.ReceiptLong,
                            tint = gymColors.error,
                            backgroundColor = gymColors.errorTint
                        )
                    },
                    amountText = CurrencyUtils.formatInr(e.amount, sym),
                    amountColor = gymColors.error,
                    trailingActions = {
                        IconButton(onClick = { scope.launch { viewModel.moduleRepo.deleteExpense(e.id) } }) {
                            Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete", tint = gymColors.error)
                        }
                    }
                )
            }
        }
    }

    if (showAdd) {
        val bt = LocalBusinessProfile.current?.type ?: BusinessType.fromKeyOrNull(settings.businessType)
        val categories = if (bt == BusinessType.TUITION) {
            listOf("Rent", "Electricity", "Salary", "Study Material", "Maintenance", "Stationery", "Other")
        } else {
            listOf("Rent", "Electricity", "Salary", "Equipment", "Maintenance", "Supplements", "Other")
        }
        var cat by remember { mutableStateOf(categories.first()) }
        var amount by remember { mutableStateOf("") }
        var note by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAdd = false },
            title = { Text("Add Expense") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        categories.forEach { c ->
                            FilterChip(selected = cat == c, onClick = { cat = c }, label = { Text(c) })
                        }
                    }
                    OutlinedTextField(
                        value = amount,
                        onValueChange = { amount = it.filter { c -> c.isDigit() || c == '.' } },
                        label = { Text("Amount (₹)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("Note") }, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                TextButton(
                    enabled = (amount.toDoubleOrNull() ?: 0.0) > 0,
                    onClick = {
                        val now = System.currentTimeMillis()
                        scope.launch {
                            viewModel.moduleRepo.upsertExpense(
                                ExpenseEntity(
                                    id = UUID.randomUUID().toString(),
                                    category = cat,
                                    amount = amount.toDoubleOrNull() ?: 0.0,
                                    date = now,
                                    note = note,
                                    createdAt = now,
                                    updatedAt = now
                                )
                            )
                            showAdd = false
                        }
                    }
                ) { Text(stringResource(R.string.action_save)) }
            },
            dismissButton = { TextButton(onClick = { showAdd = false }) { Text(stringResource(R.string.action_cancel)) } }
        )
    }
}
