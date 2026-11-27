package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.core.config.AccentColorPreset
import com.example.core.config.BusinessConfig
import com.example.core.config.BusinessType
import com.example.core.config.LocalBusinessProfile
import com.example.core.util.AppLanguage
import com.example.core.util.CurrencyUtils
import com.example.core.util.SecurityUtils
import com.example.data.datastore.AppSettings
import com.example.data.local.entity.PlanEntity
import com.example.ui.components.GymCard
import com.example.ui.components.GymPrimaryButton
import com.example.ui.components.GymSecondaryButton
import com.example.ui.theme.LocalGymColors
import com.example.ui.viewmodel.MainViewModel
import kotlinx.coroutines.launch
import java.io.File

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SetupWizardScreen(
    settings: AppSettings,
    plans: List<PlanEntity>,
    viewModel: MainViewModel,
    onOwnerProfileSaved: (
        name: String,
        address: String,
        phone: String,
        gstNumber: String,
        drugLicenceNo: String,
        gstEnabled: Boolean
    ) -> Unit = { _, _, _, _, _, _ -> },
    onCompleted: () -> Unit
) {
    val gymColors = LocalGymColors.current
    val scope = rememberCoroutineScope()
    val businessType = LocalBusinessProfile.current?.type
        ?: remember(settings.businessType) { BusinessType.fromKeyOrNull(settings.businessType) }
        ?: return
    val vocab = BusinessConfig.vocabulary(businessType)
    val isHindi = settings.language == AppLanguage.HINDI
    val totalSteps = if (businessType.isShopBusiness) 3 else 4

    var step by remember { mutableIntStateOf(1) }
    var gymName by remember(settings.profile.name) { mutableStateOf(settings.profile.name) }
    var gymAddress by remember(settings.profile.address) { mutableStateOf(settings.profile.address) }
    var gymPhone by remember(settings.profile.phone) { mutableStateOf(settings.profile.phone) }
    var gstNumber by remember(settings.profile.gstNumber) { mutableStateOf(settings.profile.gstNumber) }
    var drugLicenceNo by remember(settings.profile.drugLicenceNo) { mutableStateOf(settings.profile.drugLicenceNo) }
    var gstEnabled by remember(settings.payment.gstEnabled) { mutableStateOf(settings.payment.gstEnabled) }
    var logoPath by remember(settings.profile.logoPath) { mutableStateOf(settings.profile.logoPath) }

    var upiId by remember(settings.payment.upiId) { mutableStateOf(settings.payment.upiId) }
    var qrPath by remember(settings.payment.qrImagePath) { mutableStateOf(settings.payment.qrImagePath) }

    var optionalPin by remember { mutableStateOf("") }
    var loadSample by remember { mutableStateOf(false) }

    val logoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val saved = viewModel.saveCompressedImage(uri, "logo")
                if (saved != null) logoPath = saved
            }
        }
    }

    val qrPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val saved = viewModel.saveCompressedImage(uri, "qr")
                if (saved != null) qrPath = saved
            }
        }
    }

    val notifLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        viewModel.markNotificationPromptShown()
    }

    fun saveStepAndFinish() {
        scope.launch {
            val cleanName = gymName.trim().ifBlank { businessType.titleEn }
            val cleanAddr = gymAddress.trim()
            val cleanPhone = gymPhone.trim()
            val cleanGst = gstNumber.trim().uppercase()
            val cleanDrug = drugLicenceNo.trim().uppercase()
            viewModel.updateProfile(
                settings.profile.copy(
                    name = cleanName,
                    address = cleanAddr,
                    phone = cleanPhone,
                    gstNumber = cleanGst,
                    drugLicenceNo = cleanDrug,
                    openingHours = settings.profile.openingHours.ifBlank { businessType.defaultOpeningHours },
                    logoPath = logoPath
                )
            )
            viewModel.updatePaymentSettings(
                settings.payment.copy(
                    upiId = upiId.trim(),
                    qrImagePath = qrPath,
                    gstEnabled = gstEnabled
                )
            )
            onOwnerProfileSaved(cleanName, cleanAddr, cleanPhone, cleanGst, cleanDrug, gstEnabled)
            if (optionalPin.length == 4 && optionalPin.all { it.isDigit() }) {
                viewModel.updateSecuritySettings(
                    settings.security.copy(
                        pinEnabled = true,
                        pinHash = SecurityUtils.hashPin(optionalPin)
                    )
                )
            }
            if (loadSample && businessType == BusinessType.GYM && !settings.sampleDataLoaded) {
                viewModel.loadSampleData()
            }
            viewModel.setSetupCompleted(true)
            onCompleted()
        }
    }

    Scaffold(
        containerColor = gymColors.screenBackground
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(16.dp)
        ) {
            // Header + Skip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.wizard_welcome_title),
                        style = MaterialTheme.typography.headlineSmall,
                        color = gymColors.navyHeading
                    )
                    Text(
                        text = "${if (isHindi) businessType.titleHi else businessType.titleEn} • ${stringResource(R.string.wizard_step_label, step, totalSteps)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = gymColors.secondaryText
                    )
                }
                TextButton(onClick = { saveStepAndFinish() }) {
                    Text(stringResource(R.string.action_skip))
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            LinearProgressIndicator(
                progress = { step / totalSteps.toFloat() },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp)),
                color = gymColors.accent,
                trackColor = gymColors.cardBorder
            )
            Spacer(modifier = Modifier.height(16.dp))

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when (step) {
                    1 -> {
                        Text(
                            text = stringResource(R.string.wizard_step1_title),
                            style = MaterialTheme.typography.titleLarge,
                            color = gymColors.navyHeading
                        )
                        GymCard {
                            Text(
                                text = stringResource(R.string.wizard_choose_language),
                                style = MaterialTheme.typography.titleSmall,
                                color = gymColors.navyHeading
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                AppLanguage.entries.forEach { lang ->
                                    val selected = settings.language == lang
                                    Surface(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .clickable { viewModel.setLanguage(lang) },
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (selected) gymColors.accentPill else gymColors.screenBackground,
                                        border = BorderStroke(
                                            1.dp,
                                            if (selected) gymColors.accent else gymColors.cardBorder
                                        )
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = lang.displayName,
                                                style = MaterialTheme.typography.labelLarge,
                                                color = if (selected) gymColors.accent else gymColors.bodyText
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        GymCard {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(64.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(gymColors.accentPill)
                                        .clickable {
                                            logoPicker.launch(
                                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                            )
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (!logoPath.isNullOrBlank() && File(logoPath!!).exists()) {
                                        AsyncImage(
                                            model = File(logoPath!!),
                                            contentDescription = "Logo",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.size(64.dp)
                                        )
                                    } else {
                                        Icon(
                                            imageVector = businessType.icon,
                                            contentDescription = null,
                                            tint = gymColors.accent,
                                            modifier = Modifier.size(28.dp)
                                        )
                                    }
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    GymSecondaryButton(
                                        text = stringResource(R.string.wizard_upload_logo),
                                        onClick = {
                                            logoPicker.launch(
                                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                            )
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                            OutlinedTextField(
                                value = gymName,
                                onValueChange = { gymName = it },
                                label = { Text(BusinessConfig.businessNameLabel(businessType, isHindi)) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            OutlinedTextField(
                                value = gymAddress,
                                onValueChange = { gymAddress = it },
                                label = { Text(stringResource(R.string.wizard_gym_address_hint)) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            OutlinedTextField(
                                value = gymPhone,
                                onValueChange = { gymPhone = it },
                                label = { Text(stringResource(R.string.wizard_gym_phone_hint)) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            if (businessType.isShopBusiness) {
                                Spacer(modifier = Modifier.height(10.dp))
                                OutlinedTextField(
                                    value = gstNumber,
                                    onValueChange = { gstNumber = it.uppercase() },
                                    label = { Text(if (isHindi) "GSTIN नंबर (वैकल्पिक)" else "GSTIN Number (optional)") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(if (isHindi) "बिल पर GST लागू करें" else "Include GST on bills")
                                    Switch(checked = gstEnabled, onCheckedChange = { gstEnabled = it })
                                }
                            }
                            if (businessType.requiresDrugLicence) {
                                Spacer(modifier = Modifier.height(10.dp))
                                OutlinedTextField(
                                    value = drugLicenceNo,
                                    onValueChange = { drugLicenceNo = it.uppercase() },
                                    label = { Text(if (isHindi) "ड्रग लाइसेंस नंबर (वैकल्पिक)" else "Drug Licence Number (optional)") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }

                        GymCard {
                            Text(
                                text = stringResource(R.string.wizard_accent_color),
                                style = MaterialTheme.typography.titleSmall,
                                color = gymColors.navyHeading
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                AccentColorPreset.entries.forEach { preset ->
                                    val selected = settings.accentPreset == preset
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(CircleShape)
                                            .background(preset.primary)
                                            .border(
                                                width = if (selected) 3.dp else 0.dp,
                                                color = if (selected) gymColors.navyHeading else Color.Transparent,
                                                shape = CircleShape
                                            )
                                            .clickable { viewModel.setAccentPreset(preset) },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (selected) {
                                            Icon(
                                                imageVector = Icons.Filled.Check,
                                                contentDescription = preset.labelEn,
                                                tint = Color.White,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    2 -> {
                        Text(
                            text = stringResource(R.string.wizard_step2_title),
                            style = MaterialTheme.typography.titleLarge,
                            color = gymColors.navyHeading
                        )
                        GymCard {
                            Text(
                                text = stringResource(R.string.wizard_upi_helper),
                                style = MaterialTheme.typography.bodyMedium,
                                color = gymColors.secondaryText
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            OutlinedTextField(
                                value = upiId,
                                onValueChange = { upiId = it },
                                label = { Text(stringResource(R.string.wizard_upi_hint)) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            GymSecondaryButton(
                                text = stringResource(R.string.wizard_upload_qr),
                                onClick = {
                                    qrPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                            if (!qrPath.isNullOrBlank() && File(qrPath!!).exists()) {
                                Spacer(modifier = Modifier.height(12.dp))
                                Box(
                                    modifier = Modifier.fillMaxWidth(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    AsyncImage(
                                        model = File(qrPath!!),
                                        contentDescription = "UPI QR",
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier
                                            .size(160.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .border(1.dp, gymColors.cardBorder, RoundedCornerShape(12.dp))
                                    )
                                }
                            }
                        }
                    }

                    3 -> {
                        if (!businessType.isShopBusiness) {
                            Text(
                                text = vocab.planTerm(isHindi),
                                style = MaterialTheme.typography.titleLarge,
                                color = gymColors.navyHeading
                            )
                            Text(
                                text = if (businessType == BusinessType.TUITION) {
                                    "Review your monthly fee plans. You can edit or add plans later from Settings."
                                } else {
                                    stringResource(R.string.wizard_plans_helper)
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = gymColors.secondaryText
                            )
                            plans.forEach { plan ->
                                GymCard {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column {
                                            Text(
                                                text = plan.name,
                                                style = MaterialTheme.typography.titleMedium,
                                                color = gymColors.navyHeading
                                            )
                                            Text(
                                                text = "${plan.durationValue} ${plan.durationUnit}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = gymColors.secondaryText
                                            )
                                        }
                                        Text(
                                            text = CurrencyUtils.formatInr(plan.price, settings.payment.currencySymbol),
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = gymColors.accent
                                        )
                                    }
                                }
                            }
                        } else {
                            WizardSecurityAndNotificationsStep(
                                settings = settings,
                                showSampleOption = false,
                                optionalPin = optionalPin,
                                onOptionalPinChange = { optionalPin = it },
                                loadSample = loadSample,
                                onLoadSampleChange = { loadSample = it },
                                onEnableNotifications = {
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                        notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    } else {
                                        viewModel.markNotificationPromptShown()
                                    }
                                }
                            )
                        }
                    }

                    4 -> {
                        WizardSecurityAndNotificationsStep(
                            settings = settings,
                            showSampleOption = businessType == BusinessType.GYM,
                            optionalPin = optionalPin,
                            onOptionalPinChange = { optionalPin = it },
                            loadSample = loadSample,
                            onLoadSampleChange = { loadSample = it },
                            onEnableNotifications = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    viewModel.markNotificationPromptShown()
                                }
                            }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (step > 1) {
                    GymSecondaryButton(
                        text = stringResource(R.string.action_back),
                        onClick = { step -= 1 },
                        modifier = Modifier.weight(1f)
                    )
                }
                GymPrimaryButton(
                    text = if (step < totalSteps) stringResource(R.string.action_next) else stringResource(R.string.wizard_finish),
                    onClick = {
                        if (step < totalSteps) {
                            step += 1
                        } else {
                            saveStepAndFinish()
                        }
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun WizardSecurityAndNotificationsStep(
    settings: AppSettings,
    showSampleOption: Boolean,
    optionalPin: String,
    onOptionalPinChange: (String) -> Unit,
    loadSample: Boolean,
    onLoadSampleChange: (Boolean) -> Unit,
    onEnableNotifications: () -> Unit
) {
    val gymColors = LocalGymColors.current
    Text(
        text = stringResource(R.string.wizard_step4_title),
        style = MaterialTheme.typography.titleLarge,
        color = gymColors.navyHeading
    )
    GymCard {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.NotificationsActive,
                contentDescription = null,
                tint = gymColors.accent
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.wizard_notif_prompt_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = gymColors.navyHeading
                )
                Text(
                    text = stringResource(R.string.wizard_notif_prompt_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = gymColors.secondaryText
                )
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        GymSecondaryButton(
            text = stringResource(R.string.action_enable),
            onClick = onEnableNotifications,
            modifier = Modifier.fillMaxWidth()
        )
    }

    GymCard {
        OutlinedTextField(
            value = optionalPin,
            onValueChange = { if (it.length <= 4 && it.all { c -> c.isDigit() }) onOptionalPinChange(it) },
            label = { Text(stringResource(R.string.wizard_pin_optional)) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
            visualTransformation = PasswordVisualTransformation(),
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
    }

    if (showSampleOption) {
        GymCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.wizard_sample_data_question),
                        style = MaterialTheme.typography.titleSmall,
                        color = gymColors.navyHeading
                    )
                    Text(
                        text = stringResource(R.string.wizard_sample_data_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = gymColors.secondaryText
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Switch(
                    checked = loadSample,
                    onCheckedChange = onLoadSampleChange
                )
            }
        }
    }
}
