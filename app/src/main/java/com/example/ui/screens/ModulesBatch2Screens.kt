package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.MonitorWeight
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.core.config.BusinessConfig
import com.example.core.config.BusinessType
import com.example.core.config.LocalBusinessProfile
import com.example.core.util.DateUtils
import com.example.core.util.PhoneUtils
import com.example.data.datastore.AppSettings
import com.example.data.local.entity.BatchEntity
import com.example.data.local.entity.EnquiryEntity
import com.example.data.local.entity.MeasurementEntity
import com.example.data.local.entity.TrainerEntity
import com.example.domain.logic.MemberFinancialSummary
import com.example.ui.components.EmptyStateView
import com.example.ui.components.GymCard
import com.example.ui.components.GymPrimaryButton
import com.example.ui.components.GymSecondaryButton
import com.example.ui.components.GymTopBar
import com.example.ui.components.MemberAvatar
import com.example.ui.design.BoxIconHolder
import com.example.ui.design.EntryCard
import com.example.ui.design.InitialAvatarCircle
import com.example.ui.theme.LocalGymColors
import com.example.ui.viewmodel.MainViewModel
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID

@Composable
fun TrainersModuleScreen(
    trainers: List<TrainerEntity>,
    summaries: List<MemberFinancialSummary>,
    viewModel: MainViewModel,
    onOpenMember: (String) -> Unit,
    onBack: () -> Unit
) {
    val gymColors = LocalGymColors.current
    val scope = rememberCoroutineScope()
    var selectedTrainerId by remember { mutableStateOf<String?>(null) }
    var showAdd by remember { mutableStateOf(false) }
    var assignMemberTrainer by remember { mutableStateOf<TrainerEntity?>(null) }

    val filteredMembers = remember(summaries, selectedTrainerId) {
        if (selectedTrainerId == null) emptyList()
        else summaries.filter { it.member.trainerId == selectedTrainerId }
    }

    Scaffold(
        containerColor = gymColors.screenBackground,
        topBar = { GymTopBar(stringResource(R.string.mod_trainers), showBack = true, onBack = onBack) },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAdd = true },
                containerColor = gymColors.accent,
                contentColor = Color.White
            ) { Icon(Icons.Filled.Add, contentDescription = "Add Trainer") }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (trainers.isEmpty()) {
                item { EmptyStateView("No trainers added", "Tap + to add your gym trainers and assign members.") }
            }
            items(trainers, key = { it.id }) { t ->
                val count = summaries.count { it.member.trainerId == t.id }
                EntryCard(
                    title = t.name,
                    subtitle = "${t.speciality.ifBlank { "General Trainer" }} • $count members",
                    leadingContent = { MemberAvatar(name = t.name, photoPath = t.photoPath, size = 44.dp) },
                    trailingActions = {
                        TextButton(onClick = { assignMemberTrainer = t }) { Text("Assign") }
                        IconButton(onClick = { scope.launch { viewModel.moduleRepo.deleteTrainer(t.id) } }) {
                            Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete", tint = gymColors.error)
                        }
                    },
                    onClick = { selectedTrainerId = if (selectedTrainerId == t.id) null else t.id }
                )
            }
            if (selectedTrainerId != null) {
                item { Text("Assigned Members", style = MaterialTheme.typography.titleSmall, color = gymColors.navyHeading) }
                items(filteredMembers, key = { it.member.id }) { s ->
                    EntryCard(
                        title = s.member.name,
                        subtitle = s.member.memberCode,
                        leadingContent = { InitialAvatarCircle(text = s.member.name) },
                        onClick = { onOpenMember(s.member.id) }
                    )
                }
            }
        }
    }

    if (showAdd) {
        var name by remember { mutableStateOf("") }
        var phone by remember { mutableStateOf("") }
        var spec by remember { mutableStateOf("") }
        var photo by remember { mutableStateOf<String?>(null) }
        val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            if (uri != null) scope.launch { photo = viewModel.saveCompressedImage(uri, "trainers") }
        }
        AlertDialog(
            onDismissRequest = { showAdd = false },
            title = { Text("Add Trainer") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    GymSecondaryButton(text = if (photo == null) "Pick Photo" else "Photo Selected", onClick = {
                        photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(name, { name = it }, label = { Text("Name *") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(phone, { phone = it }, label = { Text("Phone") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(spec, { spec = it }, label = { Text("Speciality (e.g., Strength, Cardio)") }, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                TextButton(enabled = name.isNotBlank(), onClick = {
                    val now = System.currentTimeMillis()
                    scope.launch {
                        viewModel.moduleRepo.upsertTrainer(
                            TrainerEntity(UUID.randomUUID().toString(), name.trim(), phone.trim(), photo, spec.trim(), now, now, now)
                        )
                        showAdd = false
                    }
                }) { Text(stringResource(R.string.action_save)) }
            },
            dismissButton = { TextButton(onClick = { showAdd = false }) { Text(stringResource(R.string.action_cancel)) } }
        )
    }

    if (assignMemberTrainer != null) {
        val tr = assignMemberTrainer!!
        AlertDialog(
            onDismissRequest = { assignMemberTrainer = null },
            title = { Text("Assign to ${tr.name}") },
            text = {
                LazyColumn(Modifier.height(260.dp)) {
                    items(summaries, key = { it.member.id }) { s ->
                        val assigned = s.member.trainerId == tr.id
                        TextButton(
                            onClick = {
                                scope.launch {
                                    viewModel.moduleRepo.assignTrainerToMember(
                                        s.member,
                                        if (assigned) null else tr.id
                                    )
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("${if (assigned) "✓ " else ""}${s.member.name} (${s.member.memberCode})")
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { assignMemberTrainer = null }) { Text(stringResource(R.string.action_done)) } }
        )
    }
}

@Composable
fun BatchesModuleScreen(
    batches: List<BatchEntity>,
    summaries: List<MemberFinancialSummary>,
    viewModel: MainViewModel,
    onOpenMember: (String) -> Unit,
    onBack: () -> Unit
) {
    val gymColors = LocalGymColors.current
    val scope = rememberCoroutineScope()
    val bt = LocalBusinessProfile.current?.type
    val vocab = bt?.let { BusinessConfig.vocabulary(it) }
    val peopleLower = vocab?.personPlural(false)?.lowercase() ?: "accounts"
    val peopleTitle = vocab?.personPlural(false) ?: "Accounts"
    var selectedBatchId by remember { mutableStateOf<String?>(null) }
    var showAdd by remember { mutableStateOf(false) }
    var assignBatch by remember { mutableStateOf<BatchEntity?>(null) }

    Scaffold(
        containerColor = gymColors.screenBackground,
        topBar = { GymTopBar(stringResource(R.string.mod_batches), showBack = true, onBack = onBack) },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAdd = true },
                containerColor = gymColors.accent,
                contentColor = Color.White
            ) { Icon(Icons.Filled.Add, contentDescription = "Add Batch") }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(batches, key = { it.id }) { b ->
                val count = summaries.count { it.member.batchId == b.id }
                EntryCard(
                    title = b.name,
                    subtitle = "${b.timingLabel} • $count $peopleLower",
                    leadingContent = { BoxIconHolder(icon = Icons.Filled.Schedule) },
                    trailingActions = {
                        TextButton(onClick = { assignBatch = b }) { Text("Assign") }
                        IconButton(onClick = { scope.launch { viewModel.moduleRepo.deleteBatch(b.id) } }) {
                            Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete", tint = gymColors.error)
                        }
                    },
                    onClick = { selectedBatchId = if (selectedBatchId == b.id) null else b.id }
                )
            }
            if (selectedBatchId != null) {
                val filtered = summaries.filter { it.member.batchId == selectedBatchId }
                item { Text("Batch $peopleTitle (${filtered.size})", style = MaterialTheme.typography.titleSmall, color = gymColors.navyHeading) }
                items(filtered, key = { it.member.id }) { s ->
                    EntryCard(
                        title = s.member.name,
                        subtitle = s.member.memberCode,
                        leadingContent = { InitialAvatarCircle(text = s.member.name) },
                        onClick = { onOpenMember(s.member.id) }
                    )
                }
            }
        }
    }

    if (showAdd) {
        var name by remember { mutableStateOf("") }
        var timing by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAdd = false },
            title = { Text("Add Batch") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(name, { name = it }, label = { Text("Batch Name *") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(timing, { timing = it }, label = { Text("Timing (e.g., 7:00 AM - 9:00 AM)") }, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                TextButton(enabled = name.isNotBlank(), onClick = {
                    val now = System.currentTimeMillis()
                    scope.launch {
                        viewModel.moduleRepo.upsertBatch(BatchEntity(UUID.randomUUID().toString(), name.trim(), timing.trim(), now, now))
                        showAdd = false
                    }
                }) { Text(stringResource(R.string.action_save)) }
            },
            dismissButton = { TextButton(onClick = { showAdd = false }) { Text(stringResource(R.string.action_cancel)) } }
        )
    }

    if (assignBatch != null) {
        val batch = assignBatch!!
        AlertDialog(
            onDismissRequest = { assignBatch = null },
            title = { Text("Assign to ${batch.name}") },
            text = {
                LazyColumn(Modifier.height(260.dp)) {
                    items(summaries, key = { it.member.id }) { s ->
                        val assigned = s.member.batchId == batch.id
                        TextButton(
                            onClick = {
                                scope.launch {
                                    viewModel.moduleRepo.assignBatchToMember(s.member, if (assigned) null else batch.id)
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("${if (assigned) "✓ " else ""}${s.member.name} (${s.member.memberCode})") }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { assignBatch = null }) { Text(stringResource(R.string.action_done)) } }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EnquiriesModuleScreen(
    enquiries: List<EnquiryEntity>,
    settings: AppSettings,
    viewModel: MainViewModel,
    onConvertToMember: (name: String, phone: String) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val gymColors = LocalGymColors.current
    val scope = rememberCoroutineScope()
    val bt = LocalBusinessProfile.current?.type ?: BusinessType.fromKeyOrNull(settings.businessType)
    val vocab = bt?.let { BusinessConfig.vocabulary(it) }
    val personSingular = vocab?.personSingular(false) ?: "Account"
    val peopleLower = vocab?.personPlural(false)?.lowercase() ?: "accounts"
    val isTuition = bt == BusinessType.TUITION
    var showAdd by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = gymColors.screenBackground,
        topBar = { GymTopBar(stringResource(R.string.mod_enquiries), showBack = true, onBack = onBack) },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAdd = true },
                containerColor = gymColors.accent,
                contentColor = Color.White
            ) { Icon(Icons.Filled.Add, contentDescription = "Add Enquiry") }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (enquiries.isEmpty()) {
                item { EmptyStateView("No enquiries yet", "Track walk-in visitors and convert them to $peopleLower in one tap.") }
            }
            items(enquiries, key = { it.id }) { e ->
                EntryCard(
                    title = e.name,
                    subtitle = "${e.phone} • ${e.source} • ${e.interest}",
                    secondaryLine = e.note.takeIf { it.isNotBlank() },
                    leadingContent = { BoxIconHolder(icon = Icons.Filled.PersonAdd) },
                    amountText = e.status,
                    amountColor = gymColors.accent,
                    bottomContent = {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("NEW", "FOLLOW_UP", "JOINED", "LOST").forEach { st ->
                                FilterChip(
                                    selected = e.status == st,
                                    onClick = { scope.launch { viewModel.moduleRepo.upsertEnquiry(e.copy(status = st)) } },
                                    label = { Text(st) }
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (PhoneUtils.isValidPhone(e.phone)) {
                                GymSecondaryButton(
                                    text = "WhatsApp",
                                    onClick = {
                                        val msg = if (isTuition) {
                                            "Hello ${e.name}, thank you for visiting ${settings.profile.name}! Let us know when you'd like to join a demo class or batch."
                                        } else {
                                            "Hello ${e.name}, thank you for visiting ${settings.profile.name}! Let us know when you'd like to start your trial or membership."
                                        }
                                        PhoneUtils.createWhatsAppIntent(context, e.phone, msg, settings.payment.defaultCountryCode)?.let {
                                            runCatching { context.startActivity(it) }
                                        }
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (e.status != "JOINED") {
                                GymPrimaryButton(
                                    text = "Convert to $personSingular",
                                    onClick = {
                                        scope.launch { viewModel.moduleRepo.upsertEnquiry(e.copy(status = "JOINED")) }
                                        onConvertToMember(e.name, e.phone)
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                )
            }
        }
    }

    if (showAdd) {
        var name by remember { mutableStateOf("") }
        var phone by remember { mutableStateOf("") }
        var interest by remember { mutableStateOf(if (isTuition) "Class / Course Enquiry" else "Fat Loss / Fitness") }
        var source by remember { mutableStateOf("Walk-in") }
        var note by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAdd = false },
            title = { Text("New Walk-in Enquiry") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(name, { name = it }, label = { Text("Name *") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(phone, { phone = it }, label = { Text("Phone") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(interest, { interest = it }, label = { Text("Interest / Goal") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(source, { source = it }, label = { Text("Source (Walk-in / Instagram / Friend)") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(note, { note = it }, label = { Text("Note") }, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                TextButton(enabled = name.isNotBlank(), onClick = {
                    val now = System.currentTimeMillis()
                    scope.launch {
                        viewModel.moduleRepo.upsertEnquiry(
                            EnquiryEntity(UUID.randomUUID().toString(), name.trim(), phone.trim(), interest.trim(), source.trim(), DateUtils.addDays(now, 2), "NEW", note.trim(), now, now)
                        )
                        showAdd = false
                    }
                }) { Text(stringResource(R.string.action_save)) }
            },
            dismissButton = { TextButton(onClick = { showAdd = false }) { Text(stringResource(R.string.action_cancel)) } }
        )
    }
}

@Composable
fun MeasurementsModuleScreen(
    preselectedMemberId: String?,
    summaries: List<MemberFinancialSummary>,
    viewModel: MainViewModel,
    onBack: () -> Unit
) {
    val gymColors = LocalGymColors.current
    val scope = rememberCoroutineScope()
    var selectedId by remember { mutableStateOf(preselectedMemberId ?: summaries.firstOrNull()?.member?.id ?: "") }
    val logs by viewModel.moduleRepo.observeMemberMeasurements(selectedId)
        .collectAsStateWithLifecycle(initialValue = emptyList())
    var showAdd by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = gymColors.screenBackground,
        topBar = { GymTopBar(stringResource(R.string.mod_measurements), showBack = true, onBack = onBack) },
        floatingActionButton = {
            if (selectedId.isNotBlank()) {
                FloatingActionButton(
                    onClick = { showAdd = true },
                    containerColor = gymColors.accent,
                    contentColor = Color.White
                ) { Icon(Icons.Filled.Add, contentDescription = "Log Measurement") }
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    summaries.forEach { s ->
                        FilterChip(selected = selectedId == s.member.id, onClick = { selectedId = s.member.id }, label = { Text(s.member.name) })
                    }
                }
            }

            val weights = logs.mapNotNull { m -> m.weightKg?.let { DateUtils.formatDate(m.date) to it } }
            if (weights.size >= 2) {
                item {
                    GymCard {
                        Text("Weight Trend (kg)", style = MaterialTheme.typography.titleMedium, color = gymColors.navyHeading)
                        Spacer(Modifier.height(10.dp))
                        WeightLineChart(weights, gymColors.accent)
                    }
                }
            }

            if (logs.isEmpty()) {
                item { EmptyStateView("No measurements logged", "Tap + to record weight, chest, waist, arms & progress photos.") }
            }

            items(logs.reversed(), key = { it.id }) { m ->
                val summaryLine = listOfNotNull(
                    m.weightKg?.let { "Weight: ${it}kg" },
                    m.heightCm?.let { "Height: ${it}cm" },
                    m.chestIn?.let { "Chest: ${it}\"" },
                    m.waistIn?.let { "Waist: ${it}\"" },
                    m.armsIn?.let { "Arms: ${it}\"" }
                ).joinToString(" • ")
                EntryCard(
                    title = DateUtils.formatDate(m.date),
                    subtitle = summaryLine,
                    secondaryLine = m.notes.takeIf { it.isNotBlank() },
                    leadingContent = { BoxIconHolder(icon = Icons.Filled.MonitorWeight) },
                    bottomContent = if (!m.beforePhotoPath.isNullOrBlank() || !m.afterPhotoPath.isNullOrBlank()) {
                        {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                m.beforePhotoPath?.takeIf { File(it).exists() }?.let { path ->
                                    AsyncImage(
                                        model = File(path),
                                        contentDescription = "Before",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.size(90.dp).clip(RoundedCornerShape(10.dp))
                                    )
                                }
                                m.afterPhotoPath?.takeIf { File(it).exists() }?.let { path ->
                                    AsyncImage(
                                        model = File(path),
                                        contentDescription = "After",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.size(90.dp).clip(RoundedCornerShape(10.dp))
                                    )
                                }
                            }
                        }
                    } else {
                        null
                    }
                )
            }
        }
    }

    if (showAdd) {
        var weight by remember { mutableStateOf("") }
        var height by remember { mutableStateOf("") }
        var chest by remember { mutableStateOf("") }
        var waist by remember { mutableStateOf("") }
        var arms by remember { mutableStateOf("") }
        var notes by remember { mutableStateOf("") }
        var beforePhoto by remember { mutableStateOf<String?>(null) }
        var afterPhoto by remember { mutableStateOf<String?>(null) }

        val beforePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            if (uri != null) scope.launch { beforePhoto = viewModel.saveCompressedImage(uri, "progress") }
        }
        val afterPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            if (uri != null) scope.launch { afterPhoto = viewModel.saveCompressedImage(uri, "progress") }
        }

        AlertDialog(
            onDismissRequest = { showAdd = false },
            title = { Text("Log Measurements") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(weight, { weight = it }, label = { Text("Weight kg") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                        OutlinedTextField(height, { height = it }, label = { Text("Height cm") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(chest, { chest = it }, label = { Text("Chest in") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                        OutlinedTextField(waist, { waist = it }, label = { Text("Waist in") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                        OutlinedTextField(arms, { arms = it }, label = { Text("Arms in") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                    }
                    OutlinedTextField(notes, { notes = it }, label = { Text("Notes") }, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        GymSecondaryButton(text = if (beforePhoto == null) "Before Photo" else "Before ✓", onClick = {
                            beforePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        }, modifier = Modifier.weight(1f))
                        GymSecondaryButton(text = if (afterPhoto == null) "After Photo" else "After ✓", onClick = {
                            afterPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        }, modifier = Modifier.weight(1f))
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val now = System.currentTimeMillis()
                    scope.launch {
                        viewModel.moduleRepo.upsertMeasurement(
                            MeasurementEntity(
                                id = UUID.randomUUID().toString(),
                                memberId = selectedId,
                                date = now,
                                weightKg = weight.toDoubleOrNull(),
                                heightCm = height.toDoubleOrNull(),
                                chestIn = chest.toDoubleOrNull(),
                                waistIn = waist.toDoubleOrNull(),
                                armsIn = arms.toDoubleOrNull(),
                                beforePhotoPath = beforePhoto,
                                afterPhotoPath = afterPhoto,
                                notes = notes.trim(),
                                createdAt = now,
                                updatedAt = now
                            )
                        )
                        showAdd = false
                    }
                }) { Text(stringResource(R.string.action_save)) }
            },
            dismissButton = { TextButton(onClick = { showAdd = false }) { Text(stringResource(R.string.action_cancel)) } }
        )
    }
}

@Composable
private fun WeightLineChart(points: List<Pair<String, Double>>, lineColor: Color) {
    val minW = (points.minOf { it.second } - 2.0).coerceAtLeast(0.0)
    val maxW = (points.maxOf { it.second } + 2.0).coerceAtLeast(minW + 1.0)
    Canvas(modifier = Modifier.fillMaxWidth().height(120.dp)) {
        val path = Path()
        val coords = points.mapIndexed { idx, (_, w) ->
            val x = if (points.size == 1) size.width / 2f else (idx.toFloat() / (points.size - 1)) * size.width
            val y = size.height - (((w - minW) / (maxW - minW)).toFloat() * size.height * 0.85f + size.height * 0.08f)
            Offset(x, y)
        }
        coords.forEachIndexed { idx, pt ->
            if (idx == 0) path.moveTo(pt.x, pt.y) else path.lineTo(pt.x, pt.y)
        }
        drawPath(path, color = lineColor, style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round))
        coords.forEach { pt -> drawCircle(color = lineColor, radius = 5.dp.toPx(), center = pt) }
    }
}
