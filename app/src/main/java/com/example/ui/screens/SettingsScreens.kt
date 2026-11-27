package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.provider.Settings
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.ListAlt
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.core.config.AccentColorPreset
import com.example.core.config.BusinessConfig
import com.example.core.config.BusinessType
import com.example.core.config.LocalBusinessProfile
import com.example.core.config.ModuleRegistry
import com.example.core.util.AppLanguage
import com.example.core.util.DateUtils
import com.example.core.util.ReceiptGenerator
import com.example.core.util.SecurityUtils
import com.example.data.backup.BackupAndCsvManager
import com.example.data.backup.BackupPreview
import com.example.data.backup.CsvImportPreview
import com.example.data.datastore.AppSettings
import com.example.data.datastore.MessageTemplates
import com.example.data.datastore.OptionalModule
import com.example.data.datastore.TemplateType
import com.example.data.remote.CloudUsageSummary
import com.example.data.remote.SyncUiState
import com.example.data.remote.SyncVisualStatus
import com.example.notifications.NotificationHelper
import com.example.notifications.ReminderScheduler
import com.example.ui.components.GymCard
import com.example.ui.components.GymPrimaryButton
import com.example.ui.components.GymSecondaryButton
import com.example.ui.components.GymTopBar
import com.example.ui.components.SyncDetailsModalDialog
import com.example.ui.components.SyncStatusBadgeChip
import androidx.compose.material.icons.filled.AttachMoney
import androidx.compose.material.icons.filled.Cake
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.GroupWork
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.MonitorWeight
import androidx.compose.material.icons.filled.PauseCircle
import androidx.compose.material.icons.filled.PersonSearch
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.SportsGymnastics
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Update
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.testTag
import com.example.data.remote.ManualUpdateCheckStatus
import com.example.ui.design.BoxIconHolder
import com.example.ui.design.BoxTokens
import com.example.ui.design.MenuListRow
import com.example.ui.design.SectionCard
import com.example.ui.design.SwitchListRow
import com.example.ui.theme.LocalGymColors
import com.example.ui.theme.TextSizePreset
import com.example.ui.theme.ThemeMode
import com.example.ui.viewmodel.CloudUiState
import com.example.ui.viewmodel.MainViewModel
import kotlinx.coroutines.launch

enum class SettingsSection {
    HUB, ACCOUNT, PROFILE, APPEARANCE, FEATURES, PAYMENTS, REMINDERS, TEMPLATES, SECURITY, DATA, ABOUT
}

@Composable
fun SettingsRootScreen(
    initialSection: SettingsSection = SettingsSection.HUB,
    settings: AppSettings,
    viewModel: MainViewModel,
    backupManager: BackupAndCsvManager,
    cloudSession: CloudUiState.GymReady? = null,
    syncState: SyncUiState = SyncUiState(),
    onSyncNow: () -> Unit = {},
    onRetryFailed: () -> Unit = {},
    onReDownloadFromCloud: () -> Unit = {},
    onLoadCloudUsage: suspend () -> CloudUsageSummary = { CloudUsageSummary() },
    onDeleteMyCloudData: ((Result<Int>) -> Unit) -> Unit = {},
    onPushOwnerProfileToCloud: (
        name: String,
        address: String,
        phone: String,
        gstNumber: String,
        drugLicenceNo: String,
        gstEnabled: Boolean
    ) -> Unit = { _, _, _, _, _, _ -> },
    onRefreshSubscription: () -> Unit = {},
    onSignOut: () -> Unit = {},
    updateCheckStatus: ManualUpdateCheckStatus = ManualUpdateCheckStatus.Idle,
    onCheckForUpdates: () -> Unit = {},
    onClearUpdateCheckStatus: () -> Unit = {},
    onOpenPlans: () -> Unit = {},
    onOpenModule: (OptionalModule) -> Unit = {},
    onOpenHelp: () -> Unit,
    onBack: () -> Unit
) {
    val businessType = LocalBusinessProfile.current?.type ?: BusinessType.fromKeyOrNull(settings.businessType)
    var currentSection by remember(initialSection) { mutableStateOf(initialSection) }
    val effectiveSection = remember(currentSection, businessType) {
        val allowed = businessType?.let { ModuleRegistry.allowedSettingsSections(it) }
            ?: setOf("HUB", "ACCOUNT", "APPEARANCE", "SECURITY", "DATA", "ABOUT")
        if (currentSection.name in allowed) currentSection else SettingsSection.HUB
    }
    val handleBack: () -> Unit = {
        if (effectiveSection != SettingsSection.HUB && initialSection == SettingsSection.HUB) {
            currentSection = SettingsSection.HUB
        } else {
            onBack()
        }
    }

    when (effectiveSection) {
        SettingsSection.HUB -> SettingsHubScreen(
            settings = settings,
            onSelectSection = { currentSection = it },
            onOpenPlans = onOpenPlans,
            onOpenHelp = onOpenHelp,
            onBack = handleBack
        )
        SettingsSection.ACCOUNT -> AccountAndSubscriptionSettingsScreen(
            cloudSession = cloudSession,
            onRefreshSubscription = onRefreshSubscription,
            onSignOut = onSignOut,
            onBack = handleBack
        )
        SettingsSection.PROFILE -> ProfileSettingsScreen(
            settings = settings,
            cloudSession = cloudSession,
            viewModel = viewModel,
            onPushOwnerProfileToCloud = onPushOwnerProfileToCloud,
            onBack = handleBack
        )
        SettingsSection.APPEARANCE -> AppearanceSettingsScreen(settings, viewModel, handleBack)
        SettingsSection.FEATURES -> FeaturesSettingsScreen(settings, viewModel, onOpenModule, handleBack)
        SettingsSection.PAYMENTS -> PaymentSettingsScreen(
            settings = settings,
            viewModel = viewModel,
            onPushGstFlag = { gstOn ->
                onPushOwnerProfileToCloud(
                    settings.profile.name,
                    settings.profile.address,
                    settings.profile.phone,
                    settings.profile.gstNumber,
                    settings.profile.drugLicenceNo,
                    gstOn
                )
            },
            onBack = handleBack
        )
        SettingsSection.REMINDERS -> RemindersSettingsScreen(settings, viewModel, handleBack)
        SettingsSection.TEMPLATES -> TemplatesSettingsScreen(settings, viewModel, handleBack)
        SettingsSection.SECURITY -> SecuritySettingsScreen(settings, viewModel, handleBack)
        SettingsSection.DATA -> DataAndBackupSettingsScreen(
            settings = settings,
            viewModel = viewModel,
            backupManager = backupManager,
            cloudSession = cloudSession,
            syncState = syncState,
            onSyncNow = onSyncNow,
            onRetryFailed = onRetryFailed,
            onReDownloadFromCloud = onReDownloadFromCloud,
            onLoadCloudUsage = onLoadCloudUsage,
            onDeleteMyCloudData = onDeleteMyCloudData,
            onBack = handleBack
        )
        SettingsSection.ABOUT -> AboutSettingsScreen(
            updateCheckStatus = updateCheckStatus,
            onCheckForUpdates = onCheckForUpdates,
            onClearStatus = onClearUpdateCheckStatus,
            onBack = handleBack
        )
    }
}

private data class SettingsHubItem(
    val titleRes: Int,
    val subtitle: String,
    val icon: ImageVector,
    val onClick: () -> Unit
)

@Composable
private fun SettingsHubScreen(
    settings: AppSettings,
    onSelectSection: (SettingsSection) -> Unit,
    onOpenPlans: () -> Unit,
    onOpenHelp: () -> Unit,
    onBack: () -> Unit
) {
    val gymColors = LocalGymColors.current
    var query by remember { mutableStateOf("") }
    val accountSubtitle = stringResource(R.string.settings_account_subtitle)
    val businessType = LocalBusinessProfile.current?.type
        ?: remember(settings.businessType) { BusinessType.fromKeyOrNull(settings.businessType) }
    val allowedSections = remember(businessType) {
        businessType?.let { ModuleRegistry.allowedSettingsSections(it) }
            ?: setOf("HUB", "ACCOUNT", "APPEARANCE", "SECURITY", "DATA")
    }
    val hasModules = businessType != null && ModuleRegistry.allowedModules(businessType).isNotEmpty()
    val vocab = businessType?.let { BusinessConfig.vocabulary(it) }

    val items = buildList {
        add(SettingsHubItem(R.string.settings_sec_account, accountSubtitle, Icons.Filled.AccountCircle) { onSelectSection(SettingsSection.ACCOUNT) })
        if ("PROFILE" in allowedSections) {
            add(SettingsHubItem(R.string.settings_sec_profile, "Business name, logo, address, phone, GST & hours", Icons.Filled.Storefront) { onSelectSection(SettingsSection.PROFILE) })
        }
        add(SettingsHubItem(R.string.settings_sec_appearance, "Theme (Light/Dark), accent color, text size, language", Icons.Filled.Palette) { onSelectSection(SettingsSection.APPEARANCE) })
        if ("FEATURES" in allowedSections && hasModules) {
            val featSub = if (businessType == BusinessType.TUITION) {
                "Turn optional modules ON/OFF (Attendance, Batches, Expenses, etc.)"
            } else {
                "Turn optional modules ON/OFF (Attendance, Expenses, Trainers, etc.)"
            }
            add(SettingsHubItem(R.string.settings_sec_features, featSub, Icons.Filled.Tune) { onSelectSection(SettingsSection.FEATURES) })
        }
        if (businessType != null && !businessType.isShopBusiness) {
            val planWord = vocab?.planTerm(false)?.lowercase() ?: "fee plan"
            add(SettingsHubItem(R.string.settings_sec_plans, "Create and edit ${planWord}s & prices", Icons.Filled.ListAlt, onOpenPlans))
        }
        if ("PAYMENTS" in allowedSections) {
            add(SettingsHubItem(R.string.settings_sec_payments, "UPI ID, QR upload, receipt prefix, footer & GST", Icons.Filled.CreditCard) { onSelectSection(SettingsSection.PAYMENTS) })
        }
        if ("REMINDERS" in allowedSections) {
            add(SettingsHubItem(R.string.settings_sec_reminders, "Daily summary time, alerts & quiet hours (this device)", Icons.Filled.Notifications) { onSelectSection(SettingsSection.REMINDERS) })
        }
        if ("TEMPLATES" in allowedSections) {
            add(SettingsHubItem(R.string.settings_sec_templates, "Customize English & Hindi WhatsApp/SMS messages", Icons.Filled.Chat) { onSelectSection(SettingsSection.TEMPLATES) })
        }
        add(SettingsHubItem(R.string.settings_sec_security, "4-digit Owner PIN, Staff mode PIN, biometric, auto-lock", Icons.Filled.Lock) { onSelectSection(SettingsSection.SECURITY) })
        val dataSub = if (businessType != null && ModuleRegistry.canUseMemberCsvImport(businessType)) {
            "Cloud sync, backup, restore, CSV import/export"
        } else {
            "Cloud sync, local backup & restore"
        }
        add(SettingsHubItem(R.string.settings_sec_data, dataSub, Icons.Filled.Backup) { onSelectSection(SettingsSection.DATA) })
        add(SettingsHubItem(R.string.settings_sec_about, stringResource(R.string.settings_about_subtitle, BuildConfig.VERSION_NAME), Icons.Filled.Info) { onSelectSection(SettingsSection.ABOUT) })
        add(SettingsHubItem(R.string.settings_sec_help, "Guides, FAQ, battery optimization & app info", Icons.Filled.HelpOutline, onOpenHelp))
    }

    val filtered = remember(query, items) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) items else items.filter { it.subtitle.lowercase().contains(q) }
    }

    Scaffold(
        containerColor = gymColors.screenBackground,
        topBar = { GymTopBar(title = stringResource(R.string.settings_title), showBack = true, onBack = onBack) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text(stringResource(R.string.settings_search_hint)) },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) {
                            Icon(Icons.Filled.Close, contentDescription = null)
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = BoxTokens.ScreenPadding, vertical = 10.dp)
            )
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = BoxTokens.ScreenPadding, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(BoxTokens.ListGap)
            ) {
                item(key = "settings_hub_list") {
                    SectionCard(contentPadding = 0.dp) {
                        filtered.forEachIndexed { idx, item ->
                            MenuListRow(
                                icon = item.icon,
                                title = stringResource(item.titleRes),
                                subtitle = item.subtitle,
                                onClick = item.onClick
                            )
                            if (idx < filtered.lastIndex) {
                                HorizontalDivider(color = gymColors.cardBorder)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfileSettingsScreen(
    settings: AppSettings,
    cloudSession: CloudUiState.GymReady?,
    viewModel: MainViewModel,
    onPushOwnerProfileToCloud: (
        name: String,
        address: String,
        phone: String,
        gstNumber: String,
        drugLicenceNo: String,
        gstEnabled: Boolean
    ) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val gymColors = LocalGymColors.current
    val scope = rememberCoroutineScope()
    val businessType = LocalBusinessProfile.current?.type
        ?: remember(settings.businessType) { BusinessType.fromKeyOrNull(settings.businessType) }
        ?: return
    val isHindi = settings.language == AppLanguage.HINDI

    var name by remember { mutableStateOf(settings.profile.name) }
    var address by remember { mutableStateOf(settings.profile.address) }
    var phone by remember { mutableStateOf(settings.profile.phone) }
    var gst by remember { mutableStateOf(settings.profile.gstNumber) }
    var drugLicence by remember { mutableStateOf(settings.profile.drugLicenceNo) }
    var hours by remember { mutableStateOf(settings.profile.openingHours) }
    var logoPath by remember { mutableStateOf(settings.profile.logoPath) }

    val logoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                viewModel.saveCompressedImage(uri, "logo")?.let { logoPath = it }
            }
        }
    }

    Scaffold(
        containerColor = gymColors.screenBackground,
        topBar = { GymTopBar(stringResource(R.string.settings_sec_profile), showBack = true, onBack = onBack) }
    ) { innerPadding ->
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
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(businessType.icon, contentDescription = null, tint = gymColors.accent)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${stringResource(R.string.profile_business_type_label)}: ${if (isHindi) businessType.titleHi else businessType.titleEn}",
                                style = MaterialTheme.typography.titleSmall,
                                color = gymColors.navyHeading
                            )
                            Text(
                                text = stringResource(R.string.profile_change_business_type_note),
                                style = MaterialTheme.typography.bodySmall,
                                color = gymColors.secondaryText
                            )
                        }
                    }
                    val supportWa = cloudSession?.supportWhatsApp.orEmpty()
                    if (supportWa.isNotBlank()) {
                        Spacer(Modifier.height(8.dp))
                        GymSecondaryButton(
                            text = stringResource(R.string.license_contact_support),
                            onClick = {
                                openSupportWhatsApp(
                                    context,
                                    supportWa,
                                    "Namaste, please update business type for ${cloudSession?.gymName ?: name} (${cloudSession?.email.orEmpty()})."
                                )
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
            item {
                GymCard {
                    GymSecondaryButton(
                        text = stringResource(R.string.wizard_upload_logo),
                        onClick = { logoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(name, { name = it }, label = { Text(BusinessConfig.businessNameLabel(businessType, isHindi)) }, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(address, { address = it }, label = { Text("Address") }, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(phone, { phone = it }, label = { Text("Phone") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(gst, { gst = it.uppercase() }, label = { Text("GST / Registration No (optional)") }, modifier = Modifier.fillMaxWidth())
                    if (businessType.requiresDrugLicence) {
                        Spacer(Modifier.height(10.dp))
                        OutlinedTextField(drugLicence, { drugLicence = it.uppercase() }, label = { Text("Drug Licence No (optional)") }, modifier = Modifier.fillMaxWidth())
                    }
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(hours, { hours = it }, label = { Text("Opening Hours") }, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(14.dp))
                    GymPrimaryButton(
                        text = stringResource(R.string.action_save),
                        onClick = {
                            val cleanName = name.trim().ifBlank { businessType.titleEn }
                            val cleanAddress = address.trim()
                            val cleanPhone = phone.trim()
                            val cleanGst = gst.trim().uppercase()
                            val cleanDrug = drugLicence.trim().uppercase()
                            viewModel.updateProfile(
                                settings.profile.copy(
                                    name = cleanName,
                                    address = cleanAddress,
                                    phone = cleanPhone,
                                    gstNumber = cleanGst,
                                    drugLicenceNo = cleanDrug,
                                    openingHours = hours.trim(),
                                    logoPath = logoPath
                                )
                            )
                            onPushOwnerProfileToCloud(
                                cleanName,
                                cleanAddress,
                                cleanPhone,
                                cleanGst,
                                cleanDrug,
                                settings.payment.gstEnabled
                            )
                            onBack()
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AppearanceSettingsScreen(settings: AppSettings, viewModel: MainViewModel, onBack: () -> Unit) {
    val gymColors = LocalGymColors.current
    Scaffold(
        containerColor = gymColors.screenBackground,
        topBar = { GymTopBar(stringResource(R.string.settings_sec_appearance), showBack = true, onBack = onBack) }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(BoxTokens.ScreenPadding),
            verticalArrangement = Arrangement.spacedBy(BoxTokens.ListGap)
        ) {
            item(key = "app_lang_card") {
                SectionCard(title = "Language / भाषा") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppLanguage.entries.forEach { lang ->
                            FilterChip(
                                selected = settings.language == lang,
                                onClick = { viewModel.setLanguage(lang) },
                                label = { Text(lang.displayName) }
                            )
                        }
                    }
                }
            }

            item(key = "app_theme_card") {
                SectionCard(title = "Theme") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ThemeMode.entries.forEach { mode ->
                            FilterChip(
                                selected = settings.themeMode == mode,
                                onClick = { viewModel.setThemeMode(mode) },
                                label = { Text(mode.key.replaceFirstChar { it.uppercase() }) }
                            )
                        }
                    }
                }
            }

            item(key = "app_text_accent_card") {
                SectionCard(title = "Text Size & Accent Color") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextSizePreset.entries.forEach { sz ->
                            FilterChip(
                                selected = settings.textSize == sz,
                                onClick = { viewModel.setTextSize(sz) },
                                label = { Text(sz.key.replaceFirstChar { it.uppercase() }) }
                            )
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Text("Accent Color", style = MaterialTheme.typography.titleSmall, color = gymColors.navyHeading)
                    Spacer(Modifier.height(8.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        AccentColorPreset.entries.forEach { preset ->
                            val selected = settings.accentPreset == preset
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(preset.primary)
                                    .border(if (selected) 3.dp else 0.dp, gymColors.navyHeading, CircleShape)
                                    .clickable { viewModel.setAccentPreset(preset) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FeaturesSettingsScreen(
    settings: AppSettings,
    viewModel: MainViewModel,
    onOpenModule: (OptionalModule) -> Unit,
    onBack: () -> Unit
) {
    val gymColors = LocalGymColors.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val businessType = LocalBusinessProfile.current?.type
        ?: remember(settings.businessType) { BusinessType.fromKeyOrNull(settings.businessType) }
        ?: return
    val isHindi = settings.language == AppLanguage.HINDI
    val vocab = BusinessConfig.vocabulary(businessType)
    val personSingularLower = vocab.personSingular(isHindi).lowercase()
    val personPluralLower = vocab.personPlural(isHindi).lowercase()

    data class ModuleRow(
        val mod: OptionalModule,
        val nameRes: Int,
        val desc: String,
        val icon: ImageVector,
        val enabled: Boolean
    )

    val allRows = listOf(
        ModuleRow(OptionalModule.ATTENDANCE, R.string.mod_attendance, "One-tap check-in, $personSingularLower QR card & camera scan", Icons.Filled.QrCodeScanner, settings.features.attendance),
        ModuleRow(OptionalModule.FREEZE, R.string.mod_freeze, "Pause ${vocab.planTerm(false).lowercase()} for date range & shift expiry", Icons.Filled.PauseCircle, settings.features.freeze),
        ModuleRow(OptionalModule.RENEWAL, R.string.mod_renewal, "Quick renew & plan upgrade with balance adjustment", Icons.Filled.Update, settings.features.renewal),
        ModuleRow(OptionalModule.EXPENSES, R.string.mod_expenses, "Track rent, salary, bills & monthly profit", Icons.Filled.AttachMoney, settings.features.expenses),
        ModuleRow(OptionalModule.TRAINERS, R.string.mod_trainers, "Manage trainers and assign $personPluralLower", Icons.Filled.SportsGymnastics, settings.features.trainers),
        ModuleRow(OptionalModule.BATCHES, R.string.mod_batches, "Morning/evening batches & timing filters", Icons.Filled.Schedule, settings.features.batches),
        ModuleRow(OptionalModule.ENQUIRIES, R.string.mod_enquiries, "Walk-in leads, follow-ups & convert to $personSingularLower", Icons.Filled.PersonSearch, settings.features.enquiries),
        ModuleRow(OptionalModule.MEASUREMENTS, R.string.mod_measurements, "Weight trend chart, measurements & progress photos", Icons.Filled.MonitorWeight, settings.features.measurements),
        ModuleRow(OptionalModule.BIRTHDAYS, R.string.mod_birthdays, "Birthday alerts, wishes & festival broadcast queue", Icons.Filled.Cake, settings.features.birthdays),
        ModuleRow(OptionalModule.PRODUCTS, R.string.mod_products, "Sell supplements/water/merchandise & track revenue", Icons.Filled.Inventory2, settings.features.products),
        ModuleRow(OptionalModule.EXTRAS, R.string.mod_extras, "Locker, PT or add-on charges added to cycle fee", Icons.Filled.Receipt, settings.features.extras),
        ModuleRow(OptionalModule.REFERRAL, R.string.mod_referral, "Track who referred whom & renewal discounts", Icons.Filled.CardGiftcard, settings.features.referral),
        ModuleRow(OptionalModule.LATE_FEE, R.string.mod_late_fee, "Optional visible fixed or per-day overdue fee", Icons.Filled.GroupWork, settings.features.lateFee)
    )
    val rows = remember(businessType, allRows) {
        allRows.filter { ModuleRegistry.isModuleAllowed(businessType, it.mod) }
    }

    fun handleToggle(mod: OptionalModule, modName: String, checked: Boolean) {
        viewModel.setFeatureToggle(mod, checked)
        if (checked) {
            scope.launch {
                val res = snackbarHostState.showSnackbar(
                    message = context.getString(R.string.feature_enabled_snackbar, modName),
                    actionLabel = context.getString(R.string.action_open),
                    duration = SnackbarDuration.Short
                )
                if (res == SnackbarResult.ActionPerformed) {
                    onOpenModule(mod)
                }
            }
        }
    }

    Scaffold(
        containerColor = gymColors.screenBackground,
        topBar = { GymTopBar(stringResource(R.string.settings_sec_features), showBack = true, onBack = onBack) },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(BoxTokens.ScreenPadding),
            verticalArrangement = Arrangement.spacedBy(BoxTokens.ListGap)
        ) {
            item(key = "features_list_card") {
                SectionCard(contentPadding = 0.dp) {
                    rows.forEachIndexed { idx, row ->
                        val modName = stringResource(row.nameRes)
                        SwitchListRow(
                            icon = row.icon,
                            title = modName,
                            subtitle = row.desc,
                            checked = row.enabled,
                            onCheckedChange = { checked -> handleToggle(row.mod, modName, checked) },
                            modifier = Modifier.testTag("feature_switch_${row.mod.key}")
                        )
                        if (idx < rows.lastIndex) {
                            HorizontalDivider(color = gymColors.cardBorder)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PaymentSettingsScreen(
    settings: AppSettings,
    viewModel: MainViewModel,
    onPushGstFlag: (Boolean) -> Unit,
    onBack: () -> Unit
) {
    val gymColors = LocalGymColors.current
    val scope = rememberCoroutineScope()
    val businessType = LocalBusinessProfile.current?.type
        ?: remember(settings.businessType) { BusinessType.fromKeyOrNull(settings.businessType) }
    var upiId by remember { mutableStateOf(settings.payment.upiId) }
    var qrPath by remember { mutableStateOf(settings.payment.qrImagePath) }
    var defaultMode by remember { mutableStateOf(settings.payment.defaultMode) }
    var currency by remember { mutableStateOf(settings.payment.currencySymbol) }
    var countryCode by remember { mutableStateOf(settings.payment.defaultCountryCode) }
    var footer by remember { mutableStateOf(settings.payment.receiptFooter) }
    var prefix by remember { mutableStateOf(settings.payment.receiptPrefix) }
    var gstEnabled by remember { mutableStateOf(settings.payment.gstEnabled) }
    var gstPercent by remember { mutableStateOf(settings.payment.gstPercent.toInt().toString()) }

    val qrPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                viewModel.saveCompressedImage(uri, "qr")?.let { qrPath = it }
            }
        }
    }

    Scaffold(
        containerColor = gymColors.screenBackground,
        topBar = { GymTopBar(stringResource(R.string.settings_sec_payments), showBack = true, onBack = onBack) }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                GymCard {
                    OutlinedTextField(upiId, { upiId = it }, label = { Text("UPI ID") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        GymSecondaryButton(
                            text = stringResource(R.string.wizard_upload_qr),
                            onClick = { qrPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                            modifier = Modifier.weight(1f)
                        )
                        if (qrPath != null) {
                            TextButton(onClick = { qrPath = null }) { Text("Remove QR") }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text("Default Mode", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("UPI", "Cash", "Card").forEach { m ->
                            FilterChip(selected = defaultMode == m, onClick = { defaultMode = m }, label = { Text(m) })
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(currency, { currency = it }, label = { Text("Currency") }, modifier = Modifier.weight(1f))
                        OutlinedTextField(countryCode, { countryCode = it }, label = { Text("Country Code") }, modifier = Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(prefix, { prefix = it }, label = { Text("Receipt Prefix") }, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(footer, { footer = it }, label = { Text("Receipt Footer") }, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Include GST on receipts")
                        Switch(checked = gstEnabled, onCheckedChange = { gstEnabled = it })
                    }
                    if (gstEnabled) {
                        OutlinedTextField(
                            value = gstPercent,
                            onValueChange = { gstPercent = it.filter { c -> c.isDigit() || c == '.' } },
                            label = { Text("GST %") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    GymPrimaryButton(
                        text = stringResource(R.string.action_save),
                        onClick = {
                            viewModel.updatePaymentSettings(
                                settings.payment.copy(
                                    upiId = upiId.trim(),
                                    qrImagePath = qrPath,
                                    defaultMode = defaultMode,
                                    currencySymbol = currency.ifBlank { "₹" },
                                    defaultCountryCode = countryCode.ifBlank { "+91" },
                                    receiptFooter = footer.trim(),
                                    receiptPrefix = prefix.ifBlank { businessType?.defaultReceiptPrefix ?: settings.payment.receiptPrefix },
                                    gstEnabled = gstEnabled,
                                    gstPercent = gstPercent.toDoubleOrNull() ?: 18.0
                                )
                            )
                            onPushGstFlag(gstEnabled)
                            onBack()
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
private fun RemindersSettingsScreen(settings: AppSettings, viewModel: MainViewModel, onBack: () -> Unit) {
    val context = LocalContext.current
    val gymColors = LocalGymColors.current
    var enabled by remember { mutableStateOf(settings.reminder.notificationsEnabled) }
    var summaryHour by remember { mutableStateOf(settings.reminder.dailySummaryHour.toString()) }
    var daysBefore by remember { mutableStateOf(settings.reminder.reminderDaysBeforeDue) }
    var repeatDays by remember { mutableStateOf(settings.reminder.repeatOverdueEveryDays.toString()) }
    var birthdayNotif by remember { mutableStateOf(settings.reminder.birthdayNotifEnabled) }
    var quietHours by remember { mutableStateOf(settings.reminder.quietHoursEnabled) }

    Scaffold(
        containerColor = gymColors.screenBackground,
        topBar = { GymTopBar(stringResource(R.string.settings_sec_reminders), showBack = true, onBack = onBack) }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Surface(shape = RoundedCornerShape(10.dp), color = gymColors.accentPill) {
                    Text(
                        text = stringResource(R.string.settings_per_device_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = gymColors.navyHeading,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp)
                    )
                }
            }
            item {
                GymCard {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Notifications Enabled", style = MaterialTheme.typography.titleSmall)
                        Switch(checked = enabled, onCheckedChange = { enabled = it })
                    }
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = summaryHour,
                        onValueChange = { if (it.length <= 2) summaryHour = it.filter { c -> c.isDigit() } },
                        label = { Text("Daily Summary Hour (0-23, default 9 AM)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(10.dp))
                    Text("Remind days before due", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(0, 1, 3, 7).forEach { d ->
                            FilterChip(selected = daysBefore == d, onClick = { daysBefore = d }, label = { Text("${d}d") })
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = repeatDays,
                        onValueChange = { repeatDays = it.filter { c -> c.isDigit() } },
                        label = { Text("Repeat overdue alert every N days") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Birthday Alerts")
                        Switch(checked = birthdayNotif, onCheckedChange = { birthdayNotif = it })
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Quiet Hours (10 PM - 7 AM)")
                        Switch(checked = quietHours, onCheckedChange = { quietHours = it })
                    }
                    Spacer(Modifier.height(12.dp))
                    GymPrimaryButton(
                        text = stringResource(R.string.action_save),
                        onClick = {
                            val updated = settings.reminder.copy(
                                notificationsEnabled = enabled,
                                dailySummaryHour = (summaryHour.toIntOrNull() ?: 9).coerceIn(0, 23),
                                reminderDaysBeforeDue = daysBefore,
                                repeatOverdueEveryDays = (repeatDays.toIntOrNull() ?: 2).coerceAtLeast(1),
                                birthdayNotifEnabled = birthdayNotif,
                                quietHoursEnabled = quietHours
                            )
                            viewModel.updateReminderSettings(updated)
                            ReminderScheduler.rescheduleAll(context, settings.copy(reminder = updated))
                            onBack()
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(10.dp))
                    GymSecondaryButton(
                        text = stringResource(R.string.notif_test_btn),
                        onClick = { NotificationHelper.sendTestNotification(context, settings) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    TextButton(
                        onClick = {
                            val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                            }
                            runCatching { context.startActivity(intent) }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Open System Notification Settings") }
                    TextButton(
                        onClick = {
                            val intent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                            runCatching { context.startActivity(intent) }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Battery Optimization Settings") }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TemplatesSettingsScreen(settings: AppSettings, viewModel: MainViewModel, onBack: () -> Unit) {
    val gymColors = LocalGymColors.current
    val businessType = LocalBusinessProfile.current?.type
        ?: remember(settings.businessType) { BusinessType.fromKeyOrNull(settings.businessType) }
    val allowedTemplateTypes = remember(businessType) {
        businessType?.let { ModuleRegistry.allowedTemplateTypes(it) } ?: TemplateType.entries
    }
    var selectedType by remember(allowedTemplateTypes) {
        mutableStateOf(allowedTemplateTypes.firstOrNull() ?: TemplateType.POLITE_REMINDER)
    }
    var editLang by remember { mutableStateOf(settings.language) }
    var templates by remember { mutableStateOf(settings.templates) }
    val currentText = templates.getTemplate(selectedType).get(editLang)

    Scaffold(
        containerColor = gymColors.screenBackground,
        topBar = { GymTopBar(stringResource(R.string.settings_sec_templates), showBack = true, onBack = onBack) }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                GymCard {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        allowedTemplateTypes.forEach { t ->
                            FilterChip(
                                selected = selectedType == t,
                                onClick = { selectedType = t },
                                label = { Text(t.name.lowercase().replace("_", " ").replaceFirstChar { it.uppercase() }) }
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppLanguage.entries.forEach { lang ->
                            FilterChip(selected = editLang == lang, onClick = { editLang = lang }, label = { Text(lang.displayName) })
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = currentText,
                        onValueChange = { updatedText ->
                            val cur = templates.getTemplate(selectedType)
                            val nextBi = if (editLang == AppLanguage.HINDI) cur.copy(hi = updatedText) else cur.copy(en = updatedText)
                            templates = templates.updateTemplate(selectedType, nextBi)
                        },
                        label = { Text("Template") },
                        minLines = 4,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Placeholders: {member_name} {gym_name} {due_amount} {due_date} {days_joined} {days_overdue} {upi_id} {plan_name} {receipt_no}",
                        style = MaterialTheme.typography.labelSmall,
                        color = gymColors.secondaryText
                    )
                    Spacer(Modifier.height(10.dp))
                    Text("Live Preview:", style = MaterialTheme.typography.labelMedium, color = gymColors.navyHeading)
                    Text(
                        text = MessageTemplates.render(
                            template = currentText,
                            memberName = "Rahul Sharma",
                            gymName = settings.profile.name,
                            dueAmount = "1000",
                            dueDate = "15 Nov 2026",
                            daysJoined = 45,
                            daysOverdue = 3,
                            upiId = settings.payment.upiId,
                            planName = if (businessType == BusinessType.TUITION) "Monthly Fee" else "Monthly",
                            receiptNo = "${businessType?.defaultReceiptPrefix ?: "REC-"}0012"
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = gymColors.bodyText
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        GymSecondaryButton(
                            text = stringResource(R.string.action_reset),
                            onClick = {
                                templates = businessType?.let { MessageTemplates.defaultFor(it) } ?: MessageTemplates.default()
                                viewModel.updateTemplates(templates)
                            },
                            modifier = Modifier.weight(1f)
                        )
                        GymPrimaryButton(
                            text = stringResource(R.string.action_save),
                            onClick = {
                                viewModel.updateTemplates(templates)
                                onBack()
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SecuritySettingsScreen(settings: AppSettings, viewModel: MainViewModel, onBack: () -> Unit) {
    val gymColors = LocalGymColors.current
    val businessType = LocalBusinessProfile.current?.type ?: BusinessType.fromKeyOrNull(settings.businessType)
    var ownerPinInput by remember { mutableStateOf("") }
    var staffPinInput by remember { mutableStateOf("") }

    Scaffold(
        containerColor = gymColors.screenBackground,
        topBar = { GymTopBar(stringResource(R.string.settings_sec_security), showBack = true, onBack = onBack) }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                GymCard {
                    Text("Owner PIN Lock", style = MaterialTheme.typography.titleMedium, color = gymColors.navyHeading)
                    Spacer(Modifier.height(8.dp))
                    if (settings.security.pinEnabled) {
                        Text("Owner PIN is ACTIVE", color = gymColors.success, style = MaterialTheme.typography.bodySmall)
                        Spacer(Modifier.height(8.dp))
                        GymSecondaryButton(
                            text = "Disable Owner PIN",
                            onClick = {
                                viewModel.updateSecuritySettings(settings.security.copy(pinEnabled = false, pinHash = ""))
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        OutlinedTextField(
                            value = ownerPinInput,
                            onValueChange = { if (it.length <= 4 && it.all { c -> c.isDigit() }) ownerPinInput = it },
                            label = { Text("Set 4-digit Owner PIN") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                            visualTransformation = PasswordVisualTransformation(),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(8.dp))
                        GymPrimaryButton(
                            text = "Enable Owner PIN",
                            enabled = ownerPinInput.length == 4,
                            onClick = {
                                viewModel.updateSecuritySettings(
                                    settings.security.copy(pinEnabled = true, pinHash = SecurityUtils.hashPin(ownerPinInput))
                                )
                                ownerPinInput = ""
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            item {
                GymCard {
                    Text("Staff Mode PIN", style = MaterialTheme.typography.titleMedium, color = gymColors.navyHeading)
                    val staffModeDesc = when {
                        businessType?.isShopBusiness == true ->
                            "Staff can manage items and customer khata entries, but cannot export, restore, clear data or open Settings."
                        businessType == BusinessType.TUITION ->
                            "Staff can add students, mark attendance & collect fees, but cannot view total revenue, export, edit plans, restore, delete or open Settings."
                        else ->
                            "Staff can add members, check in & collect fees, but cannot view total revenue, export, edit plans, restore, delete or open Settings."
                    }
                    Text(
                        text = staffModeDesc,
                        style = MaterialTheme.typography.bodySmall,
                        color = gymColors.secondaryText
                    )
                    Spacer(Modifier.height(8.dp))
                    if (settings.security.staffPinEnabled) {
                        Text("Staff PIN is ACTIVE", color = gymColors.success, style = MaterialTheme.typography.bodySmall)
                        Spacer(Modifier.height(8.dp))
                        GymSecondaryButton(
                            text = "Disable Staff PIN",
                            onClick = {
                                viewModel.updateSecuritySettings(settings.security.copy(staffPinEnabled = false, staffPinHash = ""))
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        OutlinedTextField(
                            value = staffPinInput,
                            onValueChange = { if (it.length <= 4 && it.all { c -> c.isDigit() }) staffPinInput = it },
                            label = { Text("Set 4-digit Staff PIN") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                            visualTransformation = PasswordVisualTransformation(),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(8.dp))
                        GymPrimaryButton(
                            text = "Enable Staff PIN",
                            enabled = staffPinInput.length == 4,
                            onClick = {
                                viewModel.updateSecuritySettings(
                                    settings.security.copy(staffPinEnabled = true, staffPinHash = SecurityUtils.hashPin(staffPinInput))
                                )
                                staffPinInput = ""
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            item {
                GymCard {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Biometric Unlock")
                        Switch(
                            checked = settings.security.biometricEnabled,
                            onCheckedChange = { viewModel.updateSecuritySettings(settings.security.copy(biometricEnabled = it)) }
                        )
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Hide Amounts on Dashboard")
                        Switch(
                            checked = settings.security.hideAmounts,
                            onCheckedChange = { viewModel.updateSecuritySettings(settings.security.copy(hideAmounts = it)) }
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("Auto-Lock Timeout", style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(0 to "Immediate", 1 to "1 min", 5 to "5 min", 30 to "30 min", -1 to "Never").forEach { (mins, label) ->
                            FilterChip(
                                selected = settings.security.autoLockMinutes == mins,
                                onClick = { viewModel.updateSecuritySettings(settings.security.copy(autoLockMinutes = mins)) },
                                label = { Text(label) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DataAndBackupSettingsScreen(
    settings: AppSettings,
    viewModel: MainViewModel,
    backupManager: BackupAndCsvManager,
    cloudSession: CloudUiState.GymReady?,
    syncState: SyncUiState,
    onSyncNow: () -> Unit,
    onRetryFailed: () -> Unit,
    onReDownloadFromCloud: () -> Unit,
    onLoadCloudUsage: suspend () -> CloudUsageSummary,
    onDeleteMyCloudData: ((Result<Int>) -> Unit) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val gymColors = LocalGymColors.current
    val scope = rememberCoroutineScope()
    val appName = stringResource(R.string.app_name)
    val businessType = LocalBusinessProfile.current?.type ?: BusinessType.fromKeyOrNull(settings.businessType)
    val csvSupported = businessType != null && ModuleRegistry.canUseMemberCsvImport(businessType)

    var storageBytes by remember { mutableLongStateOf(0L) }
    var usePassword by remember { mutableStateOf(false) }
    var backupPassword by remember { mutableStateOf("") }
    var statusMsg by remember { mutableStateOf<String?>(null) }

    var pendingEncryptedBytes by remember { mutableStateOf<ByteArray?>(null) }
    var decryptPasswordInput by remember { mutableStateOf("") }
    var backupPreview by remember { mutableStateOf<BackupPreview?>(null) }
    var csvPreview by remember { mutableStateOf<CsvImportPreview?>(null) }
    var showClearConfirm by remember { mutableStateOf(false) }
    var clearTypedText by remember { mutableStateOf("") }
    var showSyncDetailsDialog by remember { mutableStateOf(false) }
    var showReDownloadConfirm by remember { mutableStateOf(false) }
    var cloudUsage by remember { mutableStateOf<CloudUsageSummary?>(null) }
    var isLoadingUsage by remember { mutableStateOf(false) }
    var showDeleteCloudConfirm by remember { mutableStateOf(false) }
    var deleteCloudTyped by remember { mutableStateOf("") }
    var isDeletingCloud by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        storageBytes = backupManager.calculateStorageUsedBytes()
    }

    val restoreLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    val bytes = backupManager.readUriBytes(uri)
                    if (backupManager.isEncrypted(bytes)) {
                        pendingEncryptedBytes = bytes
                    } else {
                        backupPreview = backupManager.parseBackupForPreview(bytes, null)
                    }
                }.onFailure { statusMsg = "Restore failed: ${it.message}" }
            }
        }
    }

    val csvImportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    csvPreview = backupManager.parseMembersCsvForImport(uri)
                }.onFailure { statusMsg = "CSV import unavailable: ${it.message}" }
            }
        }
    }

    Scaffold(
        containerColor = gymColors.screenBackground,
        topBar = { GymTopBar(stringResource(R.string.settings_sec_data), showBack = true, onBack = onBack) }
    ) { innerPadding ->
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
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.sync_cloud_card_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = gymColors.navyHeading
                        )
                        SyncStatusBadgeChip(
                            syncState = syncState,
                            onClick = { showSyncDetailsDialog = true }
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "${stringResource(R.string.sync_last_synced)}: ${
                            if (syncState.lastSyncTimeMillis > 0L) {
                                DateUtils.formatDateTime(syncState.lastSyncTimeMillis)
                            } else {
                                stringResource(R.string.sync_never)
                            }
                        }",
                        style = MaterialTheme.typography.bodySmall,
                        color = gymColors.secondaryText
                    )
                    Text(
                        text = "${stringResource(R.string.sync_pending_changes)}: ${syncState.pendingCount} • ${stringResource(R.string.sync_failed_changes)}: ${syncState.failedCount}",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (syncState.failedCount > 0) gymColors.error else gymColors.secondaryText
                    )
                    if (settings.deviceTag.isNotBlank()) {
                        Text(
                            text = "Device tag: ${settings.deviceTag}",
                            style = MaterialTheme.typography.labelSmall,
                            color = gymColors.secondaryText
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        GymPrimaryButton(
                            text = stringResource(R.string.sync_now_btn),
                            enabled = syncState.status != SyncVisualStatus.SYNCING,
                            onClick = onSyncNow,
                            modifier = Modifier.weight(1f)
                        )
                        GymSecondaryButton(
                            text = stringResource(R.string.sync_details_title),
                            onClick = { showSyncDetailsDialog = true },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (csvSupported) {
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(stringResource(R.string.sync_photos_label), style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    text = stringResource(R.string.sync_photos_desc),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = gymColors.secondaryText
                                )
                            }
                            Switch(
                                checked = settings.syncMemberPhotos,
                                onCheckedChange = { viewModel.setSyncMemberPhotos(it) }
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        GymSecondaryButton(
                            text = stringResource(R.string.sync_redownload_btn),
                            enabled = !syncState.isRestoringInitial,
                            onClick = { showReDownloadConfirm = true },
                            modifier = Modifier.weight(1f)
                        )
                        GymSecondaryButton(
                            text = if (isLoadingUsage) "Loading…" else stringResource(R.string.sync_cloud_usage_btn),
                            enabled = !isLoadingUsage,
                            onClick = {
                                scope.launch {
                                    isLoadingUsage = true
                                    cloudUsage = runCatching { onLoadCloudUsage() }.getOrNull()
                                    isLoadingUsage = false
                                }
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            item {
                GymCard {
                    Text(
                        text = "Last saved: ${if (settings.lastSavedTimestamp > 0) DateUtils.formatDateTime(settings.lastSavedTimestamp) else "Never"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = gymColors.secondaryText
                    )
                    Text(
                        text = "Last backup: ${if (settings.lastBackupTimestamp > 0) DateUtils.formatDateTime(settings.lastBackupTimestamp) else "Never"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = gymColors.secondaryText
                    )
                    Text(
                        text = "Storage used: ${"%.2f".format(storageBytes / (1024.0 * 1024.0))} MB",
                        style = MaterialTheme.typography.bodySmall,
                        color = gymColors.secondaryText
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.backup_password_label), modifier = Modifier.weight(1f))
                        Switch(checked = usePassword, onCheckedChange = { usePassword = it })
                    }
                    if (usePassword) {
                        Text(stringResource(R.string.backup_password_warning), style = MaterialTheme.typography.bodySmall, color = gymColors.error)
                        Spacer(Modifier.height(6.dp))
                        OutlinedTextField(
                            value = backupPassword,
                            onValueChange = { backupPassword = it },
                            label = { Text("Backup Password") },
                            visualTransformation = PasswordVisualTransformation(),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    GymPrimaryButton(
                        text = stringResource(R.string.backup_now),
                        enabled = !usePassword || backupPassword.isNotBlank(),
                        onClick = {
                            scope.launch {
                                val file = backupManager.createBackupShareFile(if (usePassword) backupPassword else null)
                                ReceiptGenerator.shareFile(context, file, "application/octet-stream", "Share $appName Backup")
                                statusMsg = "Backup created: ${file.name}"
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    GymSecondaryButton(
                        text = stringResource(R.string.backup_restore),
                        onClick = { restoreLauncher.launch(arrayOf("*/*")) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Weekly backup notification")
                        Switch(
                            checked = settings.reminder.weeklyBackupReminderEnabled,
                            onCheckedChange = {
                                viewModel.updateReminderSettings(settings.reminder.copy(weeklyBackupReminderEnabled = it))
                            }
                        )
                    }
                }
            }

            if (csvSupported) {
                item {
                    GymCard {
                        Text("CSV Import & Export", style = MaterialTheme.typography.titleMedium, color = gymColors.navyHeading)
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            GymSecondaryButton(
                                text = "Export Accounts",
                                onClick = {
                                    scope.launch {
                                        val f = backupManager.exportMembersCsvFile()
                                        ReceiptGenerator.shareFile(context, f, "text/csv", "Export Accounts CSV")
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            )
                            GymSecondaryButton(
                                text = "Export Payments",
                                onClick = {
                                    scope.launch {
                                        val f = backupManager.exportPaymentsCsvFile()
                                        ReceiptGenerator.shareFile(context, f, "text/csv", "Export Payments CSV")
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            GymSecondaryButton(
                                text = "Sample CSV",
                                onClick = {
                                    scope.launch {
                                        val f = backupManager.createSampleCsvFile()
                                        ReceiptGenerator.shareFile(context, f, "text/csv", "Sample Import CSV")
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            )
                            GymPrimaryButton(
                                text = "Import CSV",
                                onClick = { csvImportLauncher.launch(arrayOf("text/*", "*/*")) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            if (BuildConfig.DEBUG) {
                item {
                    GymCard {
                        Text("Debug: Switch Business Type", style = MaterialTheme.typography.titleMedium, color = gymColors.navyHeading)
                        Spacer(Modifier.height(8.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            BusinessType.entries.forEach { t ->
                                FilterChip(
                                    selected = businessType == t,
                                    onClick = { viewModel.debugSwitchBusinessType(t) },
                                    label = { Text(t.titleEn) }
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        GymSecondaryButton(
                            text = "Debug: Reset Local Data",
                            onClick = { viewModel.debugResetLocalData() },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            item {
                GymCard {
                    Text("Danger Zone", style = MaterialTheme.typography.titleMedium, color = gymColors.error)
                    Spacer(Modifier.height(8.dp))
                    TextButton(onClick = { showClearConfirm = true }) {
                        Text("Clear All Local Data", color = gymColors.error)
                    }
                    if (cloudSession?.role == "owner") {
                        TextButton(onClick = { showDeleteCloudConfirm = true }) {
                            Text(stringResource(R.string.sync_delete_cloud_btn), color = gymColors.error)
                        }
                    }
                }
            }

            if (statusMsg != null) {
                item {
                    Text(statusMsg!!, style = MaterialTheme.typography.bodySmall, color = gymColors.accent)
                }
            }
        }
    }

    if (showSyncDetailsDialog) {
        SyncDetailsModalDialog(
            syncState = syncState,
            onSyncNow = onSyncNow,
            onRetryFailed = onRetryFailed,
            onDismiss = { showSyncDetailsDialog = false }
        )
    }

    if (showReDownloadConfirm) {
        AlertDialog(
            onDismissRequest = { showReDownloadConfirm = false },
            title = { Text(stringResource(R.string.sync_redownload_btn)) },
            text = { Text(stringResource(R.string.sync_redownload_confirm)) },
            confirmButton = {
                TextButton(onClick = {
                    showReDownloadConfirm = false
                    onReDownloadFromCloud()
                    statusMsg = "Downloading latest data from cloud…"
                }) { Text(stringResource(R.string.action_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { showReDownloadConfirm = false }) { Text(stringResource(R.string.action_cancel)) }
            }
        )
    }

    if (cloudUsage != null) {
        val usage = cloudUsage!!
        AlertDialog(
            onDismissRequest = { cloudUsage = null },
            title = { Text(stringResource(R.string.sync_cloud_usage_btn)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Total cloud records: ${usage.totalDocuments}", fontWeight = FontWeight.Bold)
                    Text("Estimated size: ${"%.1f".format(usage.estimatedCloudBytes / 1024.0)} KB")
                    Spacer(Modifier.height(4.dp))
                    usage.collectionCounts.forEach { (col, count) ->
                        Text("• $col: $count", style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { cloudUsage = null }) { Text(stringResource(R.string.action_close)) }
            }
        )
    }

    if (showDeleteCloudConfirm) {
        AlertDialog(
            onDismissRequest = { if (!isDeletingCloud) showDeleteCloudConfirm = false },
            title = { Text(stringResource(R.string.sync_delete_cloud_btn)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.sync_delete_cloud_desc))
                    OutlinedTextField(
                        value = deleteCloudTyped,
                        onValueChange = { deleteCloudTyped = it },
                        label = { Text("Type DELETE") },
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !isDeletingCloud && deleteCloudTyped.trim() == "DELETE",
                    onClick = {
                        isDeletingCloud = true
                        onDeleteMyCloudData { res ->
                            isDeletingCloud = false
                            showDeleteCloudConfirm = false
                            deleteCloudTyped = ""
                            statusMsg = if (res.isSuccess) {
                                "Cloud copies deleted (${res.getOrNull() ?: 0} docs)."
                            } else {
                                "Cloud delete failed: ${res.exceptionOrNull()?.localizedMessage}"
                            }
                        }
                    }
                ) { Text(stringResource(R.string.action_delete), color = gymColors.error) }
            },
            dismissButton = {
                TextButton(enabled = !isDeletingCloud, onClick = { showDeleteCloudConfirm = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    if (pendingEncryptedBytes != null) {
        AlertDialog(
            onDismissRequest = { pendingEncryptedBytes = null },
            title = { Text("Enter Backup Password") },
            text = {
                OutlinedTextField(
                    value = decryptPasswordInput,
                    onValueChange = { decryptPasswordInput = it },
                    label = { Text("Password") },
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val bytes = pendingEncryptedBytes!!
                    scope.launch {
                        runCatching {
                            backupPreview = backupManager.parseBackupForPreview(bytes, decryptPasswordInput)
                            pendingEncryptedBytes = null
                            decryptPasswordInput = ""
                        }.onFailure { statusMsg = "Wrong password or invalid file" }
                    }
                }) { Text(stringResource(R.string.action_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { pendingEncryptedBytes = null }) { Text(stringResource(R.string.action_cancel)) }
            }
        )
    }

    if (backupPreview != null) {
        val p = backupPreview!!
        val previewType = BusinessType.fromKeyOrNull(p.businessType)
        val previewCounts = if (previewType?.isShopBusiness == true) {
            "Items: ${p.shopItemCount}\nCustomers: ${p.shopCustomerCount}"
        } else {
            "Accounts: ${p.memberCount}\nPayments: ${p.paymentCount}\nPlans: ${p.planCount}"
        }
        AlertDialog(
            onDismissRequest = { backupPreview = null },
            title = { Text("Confirm Restore") },
            text = {
                Text(
                    "Backup date: ${DateUtils.formatDateTime(p.exportedAt)}\n" +
                        "Business type: ${previewType?.titleEn ?: p.businessType}\n" +
                        "$previewCounts\n\n" +
                        "A safety copy of your current data will be saved automatically first."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        runCatching {
                            backupManager.restoreFromPreview(p)
                            backupPreview = null
                            statusMsg = "Backup restored successfully!"
                        }.onFailure { err ->
                            backupPreview = null
                            statusMsg = err.message ?: "Restore rejected"
                        }
                    }
                }) { Text(stringResource(R.string.action_restore)) }
            },
            dismissButton = {
                TextButton(onClick = { backupPreview = null }) { Text(stringResource(R.string.action_cancel)) }
            }
        )
    }

    if (csvPreview != null) {
        val c = csvPreview!!
        AlertDialog(
            onDismissRequest = { csvPreview = null },
            title = { Text("CSV Import Preview") },
            text = {
                Text(
                    "Ready to import: ${c.validMembers.size} accounts\n" +
                        "Duplicate phones skipped: ${c.skippedDuplicatePhones}\n" +
                        "Invalid rows skipped: ${c.skippedInvalidRows}"
                )
            },
            confirmButton = {
                TextButton(
                    enabled = c.validMembers.isNotEmpty(),
                    onClick = {
                        scope.launch {
                            runCatching {
                                backupManager.commitCsvImport(c.validMembers)
                                csvPreview = null
                                statusMsg = "Imported ${c.validMembers.size} records!"
                            }.onFailure { err ->
                                csvPreview = null
                                statusMsg = err.message ?: "CSV import failed"
                            }
                        }
                    }
                ) { Text("Import") }
            },
            dismissButton = {
                TextButton(onClick = { csvPreview = null }) { Text(stringResource(R.string.action_cancel)) }
            }
        )
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text("Clear All Data?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("This permanently wipes all local accounts, payments, plans, and settings. Type DELETE to confirm.")
                    OutlinedTextField(
                        value = clearTypedText,
                        onValueChange = { clearTypedText = it },
                        label = { Text("Type DELETE") },
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = clearTypedText.trim() == "DELETE",
                    onClick = {
                        scope.launch {
                            backupManager.clearAllData()
                            showClearConfirm = false
                            clearTypedText = ""
                        }
                    }
                ) { Text(stringResource(R.string.action_delete), color = gymColors.error) }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) { Text(stringResource(R.string.action_cancel)) }
            }
        )
    }
}

@Composable
private fun AccountAndSubscriptionSettingsScreen(
    cloudSession: CloudUiState.GymReady?,
    onRefreshSubscription: () -> Unit,
    onSignOut: () -> Unit,
    onBack: () -> Unit
) {
    val gymColors = LocalGymColors.current
    val appName = stringResource(R.string.app_name)
    Scaffold(
        containerColor = gymColors.screenBackground,
        topBar = { GymTopBar(stringResource(R.string.settings_sec_account), showBack = true, onBack = onBack) }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (cloudSession != null) {
                item {
                    GymCard {
                        Text(
                            text = cloudSession.gymName.ifBlank { appName },
                            style = MaterialTheme.typography.titleLarge,
                            color = gymColors.navyHeading
                        )
                        Text(
                            text = cloudSession.businessType.titleEn,
                            style = MaterialTheme.typography.labelMedium,
                            color = gymColors.accent
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = stringResource(R.string.auth_logged_in_as, cloudSession.email),
                            style = MaterialTheme.typography.bodyMedium,
                            color = gymColors.bodyText
                        )
                        val roleLabel = if (cloudSession.role == "owner") {
                            stringResource(R.string.account_role_owner)
                        } else {
                            stringResource(R.string.account_role_staff)
                        }
                        Spacer(Modifier.height(4.dp))
                        Text("Role: $roleLabel", style = MaterialTheme.typography.bodySmall, color = gymColors.secondaryText)
                        Text(
                            text = "Plan: ${cloudSession.plan.replaceFirstChar { it.uppercase() }} (${cloudSession.gymStatus})",
                            style = MaterialTheme.typography.bodySmall,
                            color = gymColors.secondaryText
                        )
                        if (cloudSession.paidUntilMillis > 0L) {
                            Text(
                                text = "${stringResource(R.string.admin_paid_until)}: ${DateUtils.formatDate(cloudSession.paidUntilMillis)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = gymColors.accent,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        if (cloudSession.referralCode.isNotBlank()) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "${stringResource(R.string.admin_referral_code)}: ${cloudSession.referralCode}",
                                style = MaterialTheme.typography.bodySmall,
                                color = gymColors.navyHeading
                            )
                        }
                        Spacer(Modifier.height(12.dp))
                        GymSecondaryButton(
                            text = stringResource(R.string.access_refresh_status),
                            onClick = onRefreshSubscription,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            item {
                GymCard {
                    Text(
                        text = stringResource(R.string.account_logout_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = gymColors.secondaryText
                    )
                    Spacer(Modifier.height(12.dp))
                    GymPrimaryButton(
                        text = stringResource(R.string.auth_sign_out),
                        onClick = onSignOut,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
fun AboutSettingsScreen(
    updateCheckStatus: ManualUpdateCheckStatus,
    onCheckForUpdates: () -> Unit,
    onClearStatus: () -> Unit = {},
    onBack: () -> Unit
) {
    val gymColors = LocalGymColors.current
    val appName = stringResource(R.string.app_name)
    val isChecking = updateCheckStatus == ManualUpdateCheckStatus.Checking

    DisposableEffect(Unit) {
        onDispose { onClearStatus() }
    }

    Scaffold(
        containerColor = gymColors.screenBackground,
        topBar = { GymTopBar(stringResource(R.string.settings_sec_about), showBack = true, onBack = onBack) }
    ) { innerPadding ->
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
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        BoxIconHolder(
                            icon = Icons.Filled.Info,
                            contentDescription = null
                        )
                        Column {
                            Text(
                                text = appName,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = gymColors.navyHeading
                            )
                            Text(
                                text = "${stringResource(R.string.about_version_label)}: ${BuildConfig.VERSION_NAME}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = gymColors.bodyText,
                                modifier = Modifier.testTag("about_version_name")
                            )
                            Text(
                                text = "${stringResource(R.string.about_version_code_label)}: ${BuildConfig.VERSION_CODE}",
                                style = MaterialTheme.typography.bodySmall,
                                color = gymColors.secondaryText,
                                modifier = Modifier.testTag("about_version_code")
                            )
                        }
                    }

                    Spacer(Modifier.height(16.dp))

                    GymPrimaryButton(
                        text = stringResource(
                            if (isChecking) R.string.about_checking_updates else R.string.about_check_updates_btn
                        ),
                        enabled = !isChecking,
                        onClick = onCheckForUpdates,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("about_check_updates_button")
                    )

                    if (isChecking) {
                        Spacer(Modifier.height(12.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = gymColors.accent
                            )
                            Text(
                                text = stringResource(R.string.about_checking_updates),
                                style = MaterialTheme.typography.bodySmall,
                                color = gymColors.secondaryText
                            )
                        }
                    }

                    when (updateCheckStatus) {
                        ManualUpdateCheckStatus.UpToDate -> {
                            Spacer(Modifier.height(12.dp))
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = gymColors.successTint,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.CheckCircle,
                                        contentDescription = null,
                                        tint = gymColors.success,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = stringResource(R.string.update_up_to_date),
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                        color = gymColors.navyHeading,
                                        modifier = Modifier.testTag("about_update_status")
                                    )
                                }
                            }
                        }
                        is ManualUpdateCheckStatus.UpdateAvailable -> {
                            Spacer(Modifier.height(12.dp))
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = gymColors.accentPill,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.SystemUpdate,
                                        contentDescription = null,
                                        tint = gymColors.accent,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = stringResource(R.string.update_available_status, updateCheckStatus.versionName),
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                        color = gymColors.navyHeading,
                                        modifier = Modifier.testTag("about_update_status")
                                    )
                                }
                            }
                        }
                        ManualUpdateCheckStatus.OfflineOrError -> {
                            Spacer(Modifier.height(12.dp))
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = gymColors.warningTint,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.CloudOff,
                                        contentDescription = null,
                                        tint = gymColors.warning,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = stringResource(R.string.update_check_offline),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = gymColors.navyHeading,
                                        modifier = Modifier.testTag("about_update_status")
                                    )
                                }
                            }
                        }
                        ManualUpdateCheckStatus.Idle,
                        ManualUpdateCheckStatus.Checking -> Unit
                    }
                }
            }
        }
    }
}
