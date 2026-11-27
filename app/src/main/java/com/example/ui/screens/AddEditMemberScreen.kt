package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.config.BusinessConfig
import com.example.core.config.BusinessType
import com.example.core.config.LocalBusinessProfile
import com.example.core.config.ModuleRegistry
import com.example.core.util.AppLanguage
import com.example.core.util.CurrencyUtils
import com.example.core.util.DateUtils
import com.example.data.datastore.AppSettings
import com.example.data.datastore.OptionalModule
import com.example.data.local.entity.BatchEntity
import com.example.data.local.entity.MemberEntity
import com.example.data.local.entity.PlanEntity
import com.example.data.local.entity.TrainerEntity
import com.example.ui.components.GymCard
import com.example.ui.components.GymPrimaryButton
import com.example.ui.components.GymSecondaryButton
import com.example.ui.components.GymTopBar
import com.example.ui.components.MemberAvatar
import com.example.ui.theme.LocalGymColors
import com.example.ui.viewmodel.MainViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun AddEditMemberScreen(
    existingMember: MemberEntity?,
    plans: List<PlanEntity>,
    allMembers: List<MemberEntity>,
    trainers: List<TrainerEntity> = emptyList(),
    batches: List<BatchEntity> = emptyList(),
    settings: AppSettings,
    viewModel: MainViewModel,
    prefillName: String = "",
    prefillPhone: String = "",
    onSaved: (String) -> Unit,
    onBack: () -> Unit
) {
    val gymColors = LocalGymColors.current
    val scope = rememberCoroutineScope()
    val bt = LocalBusinessProfile.current?.type ?: BusinessType.fromKeyOrNull(settings.businessType)
    val vocab = bt?.let { BusinessConfig.vocabulary(it) }
    val isHindi = settings.language == AppLanguage.HINDI
    val isTuition = bt == BusinessType.TUITION

    var name by remember { mutableStateOf(existingMember?.name ?: prefillName) }
    var phone by remember { mutableStateOf(existingMember?.phone ?: prefillPhone) }
    var joinDate by remember { mutableLongStateOf(existingMember?.joinDate ?: DateUtils.startOfDay()) }
    var selectedPlan by remember(plans) {
        mutableStateOf(
            plans.firstOrNull { it.id == existingMember?.planId } ?: plans.firstOrNull()
        )
    }
    var customFeeText by remember {
        mutableStateOf(
            existingMember?.customFee?.toInt()?.toString()
                ?: selectedPlan?.price?.toInt()?.toString()
                ?: ""
        )
    }
    var admissionFeeText by remember {
        mutableStateOf(
            existingMember?.admissionFeePending?.takeIf { it > 0 }?.toInt()?.toString()
                ?: selectedPlan?.admissionFee?.takeIf { it > 0 }?.toInt()?.toString()
                ?: ""
        )
    }
    var notes by remember { mutableStateOf(existingMember?.notes ?: "") }
    var address by remember { mutableStateOf(existingMember?.address ?: "") }
    var emergency by remember { mutableStateOf(existingMember?.emergencyContact ?: "") }
    var gender by remember { mutableStateOf(existingMember?.gender ?: "") }
    var dob by remember { mutableStateOf(existingMember?.dob) }
    var photoPath by remember { mutableStateOf(existingMember?.photoPath) }
    var referredBy by remember { mutableStateOf(existingMember?.referredBy) }
    var trainerId by remember { mutableStateOf(existingMember?.trainerId) }
    var batchId by remember { mutableStateOf(existingMember?.batchId) }
    var collectFirstNow by remember { mutableStateOf(existingMember == null) }

    var showJoinDatePicker by remember { mutableStateOf(false) }
    var showDobPicker by remember { mutableStateOf(false) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val saved = viewModel.saveCompressedImage(uri, "members")
                if (saved != null) photoPath = saved
            }
        }
    }

    Scaffold(
        containerColor = gymColors.screenBackground,
        topBar = {
            GymTopBar(
                title = if (isTuition) {
                    if (existingMember == null) {
                        if (isHindi) "छात्र जोड़ें" else "Add Student"
                    } else {
                        if (isHindi) "छात्र संपादित करें" else "Edit Student"
                    }
                } else {
                    stringResource(if (existingMember == null) R.string.members_add else R.string.members_edit)
                },
                showBack = true,
                onBack = onBack
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            GymCard {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    MemberAvatar(name = name.ifBlank { vocab?.personSingular(false)?.take(1) ?: "A" }, photoPath = photoPath, size = 60.dp)
                    GymSecondaryButton(
                        text = if (photoPath == null) "Add Photo" else "Change Photo",
                        onClick = {
                            photoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        }
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.member_name_label)) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("member_name_input")
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text(stringResource(R.string.member_phone_label)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("member_phone_input")
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = DateUtils.formatDate(joinDate),
                    onValueChange = {},
                    readOnly = true,
                    label = { Text(stringResource(R.string.member_join_date_label)) },
                    trailingIcon = {
                        IconButton(onClick = { showJoinDatePicker = true }) {
                            Icon(Icons.Filled.CalendarToday, contentDescription = null)
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showJoinDatePicker = true }
                )
            }

            GymCard {
                Text(
                    text = if (isTuition) (vocab?.planTerm(isHindi) ?: "Fee Plan") else stringResource(R.string.member_plan_label),
                    style = MaterialTheme.typography.titleSmall,
                    color = gymColors.navyHeading
                )
                Spacer(modifier = Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    plans.forEach { p ->
                        val isSelected = selectedPlan?.id == p.id
                        FilterChip(
                            selected = isSelected,
                            onClick = {
                                selectedPlan = p
                                customFeeText = p.price.toInt().toString()
                                if (existingMember == null) {
                                    admissionFeeText = p.admissionFee.takeIf { it > 0 }?.toInt()?.toString() ?: ""
                                }
                            },
                            label = {
                                Text("${p.name} (${CurrencyUtils.formatInr(p.price, settings.payment.currencySymbol)})")
                            }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = customFeeText,
                        onValueChange = { customFeeText = it.filter { c -> c.isDigit() || c == '.' } },
                        label = { Text(stringResource(R.string.member_fee_label)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = admissionFeeText,
                        onValueChange = { admissionFeeText = it.filter { c -> c.isDigit() || c == '.' } },
                        label = { Text(stringResource(R.string.collect_admission_label)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                if (existingMember == null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { collectFirstNow = !collectFirstNow }
                    ) {
                        Checkbox(
                            checked = collectFirstNow,
                            onCheckedChange = { collectFirstNow = it }
                        )
                        Text(
                            text = "Mark first cycle fee as paid now (${settings.payment.defaultMode})",
                            style = MaterialTheme.typography.bodyMedium,
                            color = gymColors.bodyText
                        )
                    }
                }
            }

            GymCard {
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text(stringResource(R.string.member_notes_label)) },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    label = { Text(stringResource(R.string.member_address_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = emergency,
                    onValueChange = { emergency = it },
                    label = { Text(stringResource(R.string.member_emergency_label)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (bt != null && ModuleRegistry.isModuleAllowed(bt, OptionalModule.BIRTHDAYS) && settings.features.birthdays) {
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = dob?.let { DateUtils.formatDate(it) } ?: "",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text(stringResource(R.string.member_dob_label)) },
                        trailingIcon = {
                            IconButton(onClick = { showDobPicker = true }) {
                                Icon(Icons.Filled.CalendarToday, contentDescription = null)
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showDobPicker = true }
                    )
                }
                if (bt != null && ModuleRegistry.isModuleAllowed(bt, OptionalModule.TRAINERS) && settings.features.trainers && trainers.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = stringResource(R.string.mod_trainers),
                        style = MaterialTheme.typography.labelMedium,
                        color = gymColors.secondaryText
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        trainers.forEach { t ->
                            FilterChip(
                                selected = trainerId == t.id,
                                onClick = { trainerId = if (trainerId == t.id) null else t.id },
                                label = { Text(t.name) }
                            )
                        }
                    }
                }
                if (bt != null && ModuleRegistry.isModuleAllowed(bt, OptionalModule.BATCHES) && settings.features.batches && batches.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = vocab?.batchTerm(isHindi) ?: stringResource(R.string.mod_batches),
                        style = MaterialTheme.typography.labelMedium,
                        color = gymColors.secondaryText
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        batches.forEach { b ->
                            FilterChip(
                                selected = batchId == b.id,
                                onClick = { batchId = if (batchId == b.id) null else b.id },
                                label = { Text(b.name) }
                            )
                        }
                    }
                }
                if (bt != null && ModuleRegistry.isModuleAllowed(bt, OptionalModule.REFERRAL) && settings.features.referral && existingMember == null && allMembers.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Referred by (optional)",
                        style = MaterialTheme.typography.labelMedium,
                        color = gymColors.secondaryText
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        allMembers.take(6).forEach { candidate ->
                            FilterChip(
                                selected = referredBy == candidate.id,
                                onClick = {
                                    referredBy = if (referredBy == candidate.id) null else candidate.id
                                },
                                label = { Text(candidate.name) }
                            )
                        }
                    }
                }
            }

            GymPrimaryButton(
                text = stringResource(R.string.action_save),
                enabled = name.isNotBlank(),
                onClick = {
                    scope.launch {
                        val feeOverride = customFeeText.toDoubleOrNull()?.takeIf {
                            selectedPlan == null || it != selectedPlan!!.price
                        }
                        val admissionPending = admissionFeeText.toDoubleOrNull() ?: 0.0
                        if (existingMember == null) {
                            val saved = viewModel.repo.saveNewMember(
                                name = name,
                                phone = phone,
                                joinDate = joinDate,
                                plan = selectedPlan,
                                customFee = feeOverride,
                                admissionFeePending = admissionPending,
                                notes = notes,
                                photoPath = photoPath,
                                address = address,
                                emergencyContact = emergency,
                                dob = dob,
                                gender = gender,
                                trainerId = trainerId,
                                batchId = batchId,
                                referredBy = referredBy,
                                collectFirstFeeNow = collectFirstNow,
                                firstPaymentMode = settings.payment.defaultMode
                            )
                            onSaved(saved.id)
                        } else {
                            viewModel.repo.updateMember(
                                existingMember.copy(
                                    name = name.trim(),
                                    phone = phone.trim(),
                                    joinDate = joinDate,
                                    planId = selectedPlan?.id ?: existingMember.planId,
                                    planNameSnapshot = selectedPlan?.name ?: existingMember.planNameSnapshot,
                                    customFee = feeOverride,
                                    admissionFeePending = admissionPending,
                                    notes = notes.trim(),
                                    address = address.trim(),
                                    emergencyContact = emergency.trim(),
                                    dob = dob,
                                    trainerId = trainerId,
                                    batchId = batchId,
                                    photoPath = photoPath
                                )
                            )
                            onSaved(existingMember.id)
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("save_member_button")
            )
            Spacer(modifier = Modifier.height(16.dp))
        }
    }

    if (showJoinDatePicker) {
        val state = rememberDatePickerState(initialSelectedDateMillis = joinDate)
        DatePickerDialog(
            onDismissRequest = { showJoinDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { joinDate = DateUtils.startOfDay(it) }
                    showJoinDatePicker = false
                }) { Text(stringResource(R.string.action_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { showJoinDatePicker = false }) { Text(stringResource(R.string.action_cancel)) }
            }
        ) {
            DatePicker(state = state)
        }
    }

    if (showDobPicker) {
        val state = rememberDatePickerState(initialSelectedDateMillis = dob ?: System.currentTimeMillis())
        DatePickerDialog(
            onDismissRequest = { showDobPicker = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { dob = DateUtils.startOfDay(it) }
                    showDobPicker = false
                }) { Text(stringResource(R.string.action_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { showDobPicker = false }) { Text(stringResource(R.string.action_cancel)) }
            }
        ) {
            DatePicker(state = state)
        }
    }
}
