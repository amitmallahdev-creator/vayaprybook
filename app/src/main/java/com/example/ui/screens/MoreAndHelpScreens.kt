package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.AttachMoney
import androidx.compose.material.icons.filled.Cake
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.GroupWork
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.MonitorWeight
import androidx.compose.material.icons.filled.PauseCircle
import androidx.compose.material.icons.filled.PersonSearch
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SportsGymnastics
import androidx.compose.material.icons.filled.Update
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.core.config.BusinessConfig
import com.example.core.config.BusinessType
import com.example.core.config.LocalBusinessProfile
import com.example.core.config.ModuleRegistry
import com.example.core.config.WhiteLabelConfig
import com.example.core.util.AppLanguage
import com.example.data.datastore.AppSettings
import com.example.data.datastore.OptionalModule
import androidx.compose.material3.HorizontalDivider
import androidx.compose.ui.text.font.FontWeight
import com.example.ui.components.GymCard
import com.example.ui.components.GymSecondaryButton
import com.example.ui.components.GymTopBar
import com.example.ui.design.BoxTokens
import com.example.ui.design.MenuListRow
import com.example.ui.design.SectionCard
import com.example.ui.theme.LocalGymColors

@Composable
fun MoreScreen(
    settings: AppSettings,
    isStaffMode: Boolean,
    onOpenSettings: () -> Unit,
    onOpenFeatureSettings: () -> Unit,
    onOpenReports: () -> Unit,
    onOpenDueList: () -> Unit,
    onOpenHelp: () -> Unit,
    onOpenModule: (OptionalModule) -> Unit,
    onExitStaffMode: () -> Unit
) {
    val gymColors = LocalGymColors.current
    val businessType = LocalBusinessProfile.current?.type
        ?: BusinessType.fromKeyOrNull(settings.businessType)
        ?: return
    val isHindi = settings.language == AppLanguage.HINDI
    val vocab = BusinessConfig.vocabulary(businessType)
    val personPluralLower = vocab.personPlural(isHindi).lowercase()

    data class Entry(val title: String, val desc: String, val icon: ImageVector, val onClick: () -> Unit)

    val enabledModules = buildList {
        val f = settings.features
        fun allowed(mod: OptionalModule): Boolean = ModuleRegistry.isModuleAllowed(businessType, mod)
        if (allowed(OptionalModule.ATTENDANCE) && f.attendance) {
            add(Entry(stringResource(R.string.mod_attendance), "Daily check-ins, QR scanner & 7-day absent list", Icons.Filled.QrCodeScanner) { onOpenModule(OptionalModule.ATTENDANCE) })
        }
        if (allowed(OptionalModule.FREEZE) && f.freeze && !isStaffMode) {
            add(Entry(stringResource(R.string.mod_freeze), "Pause & unfreeze $personPluralLower plans", Icons.Filled.PauseCircle) { onOpenModule(OptionalModule.FREEZE) })
        }
        if (allowed(OptionalModule.RENEWAL) && f.renewal) {
            add(Entry(stringResource(R.string.mod_renewal), "One-tap renew & plan upgrade", Icons.Filled.Update) { onOpenModule(OptionalModule.RENEWAL) })
        }
        if (allowed(OptionalModule.EXPENSES) && f.expenses && !isStaffMode) {
            add(Entry(stringResource(R.string.mod_expenses), "Track rent, bills, salary & monthly profit", Icons.Filled.AttachMoney) { onOpenModule(OptionalModule.EXPENSES) })
        }
        if (allowed(OptionalModule.TRAINERS) && f.trainers) {
            add(Entry(stringResource(R.string.mod_trainers), "Manage trainers & $personPluralLower assignments", Icons.Filled.SportsGymnastics) { onOpenModule(OptionalModule.TRAINERS) })
        }
        if (allowed(OptionalModule.BATCHES) && f.batches) {
            add(Entry(stringResource(R.string.mod_batches), "Morning, evening & custom batches", Icons.Filled.Schedule) { onOpenModule(OptionalModule.BATCHES) })
        }
        if (allowed(OptionalModule.ENQUIRIES) && f.enquiries) {
            add(Entry(stringResource(R.string.mod_enquiries), "Walk-in leads, follow-ups & conversion", Icons.Filled.PersonSearch) { onOpenModule(OptionalModule.ENQUIRIES) })
        }
        if (allowed(OptionalModule.MEASUREMENTS) && f.measurements) {
            add(Entry(stringResource(R.string.mod_measurements), "Body measurements, weight chart & photos", Icons.Filled.MonitorWeight) { onOpenModule(OptionalModule.MEASUREMENTS) })
        }
        if (allowed(OptionalModule.BIRTHDAYS) && f.birthdays) {
            add(Entry(stringResource(R.string.mod_birthdays), "Today's birthdays & festival broadcast queue", Icons.Filled.Cake) { onOpenModule(OptionalModule.BIRTHDAYS) })
        }
        if (allowed(OptionalModule.PRODUCTS) && f.products) {
            add(Entry(stringResource(R.string.mod_products), "Supplements & merchandise sales", Icons.Filled.Inventory2) { onOpenModule(OptionalModule.PRODUCTS) })
        }
        if (allowed(OptionalModule.EXTRAS) && f.extras) {
            add(Entry(stringResource(R.string.mod_extras), "Locker, PT & custom add-on charges", Icons.Filled.Receipt) { onOpenModule(OptionalModule.EXTRAS) })
        }
        if (allowed(OptionalModule.REFERRAL) && f.referral) {
            add(Entry(stringResource(R.string.mod_referral), "Top referrers & renewal discounts", Icons.Filled.CardGiftcard) { onOpenModule(OptionalModule.REFERRAL) })
        }
        if (allowed(OptionalModule.LATE_FEE) && f.lateFee) {
            add(Entry(stringResource(R.string.mod_late_fee), "Configure fixed or per-day late fees", Icons.Filled.GroupWork) { onOpenModule(OptionalModule.LATE_FEE) })
        }
    }

    val allowedRoutes = ModuleRegistry.allowedRoutes(businessType)
    val reportsAllowed = !isStaffMode && ModuleRegistry.allowedReportTypes(businessType).isNotEmpty()
    val featuresAllowed = ModuleRegistry.allowedModules(businessType).isNotEmpty()

    val coreEntries = buildList {
        if ("due_list" in allowedRoutes) {
            add(
                Entry(
                    title = stringResource(R.string.due_list_title),
                    desc = "View due & overdue ${vocab.personPlural(isHindi).lowercase()} and send reminders",
                    icon = Icons.Filled.Receipt,
                    onClick = onOpenDueList
                )
            )
        }
        if (reportsAllowed) {
            add(
                Entry(
                    title = stringResource(R.string.reports_title),
                    desc = "Collection, pending dues, CSV & PDF reports",
                    icon = Icons.Filled.Assessment,
                    onClick = onOpenReports
                )
            )
        }
    }

    val appEntries = buildList {
        if (!isStaffMode) {
            if (featuresAllowed) {
                val featureDesc = if (businessType == BusinessType.TUITION) {
                    "Enable Attendance, Batches, Enquiries & Expenses"
                } else {
                    "Enable Attendance, Expenses, Trainers & more"
                }
                add(Entry(stringResource(R.string.settings_sec_features), featureDesc, Icons.Filled.Update, onOpenFeatureSettings))
            }
            add(
                Entry(
                    title = stringResource(R.string.settings_title),
                    desc = if (businessType.isShopBusiness) {
                        "Store profile, UPI, GST, security & cloud sync"
                    } else {
                        "Profile, UPI, templates, security & cloud sync"
                    },
                    icon = Icons.Filled.Settings,
                    onClick = onOpenSettings
                )
            )
        } else {
            add(Entry(stringResource(R.string.lock_exit_staff), "Enter Owner PIN to unlock full access", Icons.Filled.LockOpen, onExitStaffMode))
        }
        add(Entry(stringResource(R.string.help_title), "Quick guides, FAQ & battery optimization", Icons.Filled.HelpOutline, onOpenHelp))
    }

    Scaffold(
        containerColor = gymColors.screenBackground,
        topBar = {
            GymTopBar(
                title = stringResource(R.string.more_title),
                profile = settings.profile
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(BoxTokens.ScreenPadding),
            verticalArrangement = Arrangement.spacedBy(BoxTokens.ListGap)
        ) {
            if (coreEntries.isNotEmpty()) {
                item(key = "more_core_list") {
                    SectionCard(contentPadding = 0.dp) {
                        coreEntries.forEachIndexed { i, e ->
                            MenuListRow(
                                icon = e.icon,
                                title = e.title,
                                subtitle = e.desc,
                                onClick = e.onClick
                            )
                            if (i < coreEntries.lastIndex) {
                                HorizontalDivider(color = gymColors.cardBorder)
                            }
                        }
                    }
                }
            }

            if (enabledModules.isNotEmpty()) {
                item(key = "more_modules_hdr") {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Enabled Modules",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = gymColors.secondaryText
                    )
                }
                item(key = "more_mod_list") {
                    SectionCard(contentPadding = 0.dp) {
                        enabledModules.forEachIndexed { i, e ->
                            MenuListRow(
                                icon = e.icon,
                                title = e.title,
                                subtitle = e.desc,
                                onClick = e.onClick
                            )
                            if (i < enabledModules.lastIndex) {
                                HorizontalDivider(color = gymColors.cardBorder)
                            }
                        }
                    }
                }
            }

            item(key = "more_app_hdr") {
                Spacer(Modifier.height(4.dp))
                Text(
                    "App",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = gymColors.secondaryText
                )
            }

            item(key = "more_app_list") {
                SectionCard(contentPadding = 0.dp) {
                    appEntries.forEachIndexed { i, e ->
                        MenuListRow(
                            icon = e.icon,
                            title = e.title,
                            subtitle = e.desc,
                            onClick = e.onClick
                        )
                        if (i < appEntries.lastIndex) {
                            HorizontalDivider(color = gymColors.cardBorder)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun HelpScreen(
    businessType: BusinessType? = LocalBusinessProfile.current?.type,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val gymColors = LocalGymColors.current
    val appName = stringResource(R.string.app_name)
    val guides = when {
        businessType?.isShopBusiness == true -> listOf(
            "1. Managing Inventory & Stock" to "Open the Items tab and tap + to add products, prices, MRP, GST %, and low-stock alert thresholds.",
            "2. Customer Khata Directory" to "Open Customers to track customer phone numbers, GSTIN, addresses, and khata balances.",
            "3. Store Profile & Licence Details" to "Configure your store name, GSTIN, opening hours, and UPI QR in Settings > Store Profile & Payment Settings.",
            "4. Cloud Sync & Backup Safety" to "Your items and customer khata sync automatically with Google Sign-In. Export encrypted local backups anytime in Settings > Data.",
            "5. Security & PIN Lock" to "Protect your store data using an Owner PIN or biometric unlock under Settings > Security."
        )
        businessType == BusinessType.TUITION -> listOf(
            "1. Adding Students & Batches" to "Use the Students tab + button to enroll students with auto-assigned codes, batches, and fee plans.",
            "2. Collecting Tuition Fees via UPI QR" to "Add your UPI ID or QR image in Settings > Payment Settings. Parents or students scan and you tap Collect Fee after confirming.",
            "3. Partial Payments & Balance" to "If a student pays part of their fee, the remaining balance stays tracked automatically for the current cycle.",
            "4. Attendance, Fee Reminders & Receipts" to "Send WhatsApp/SMS fee reminders from Due List or share clean PDF/text receipts from Payments.",
            "5. Cloud Sync & Backup Safety" to "Your coaching data syncs automatically across authorized devices. Export backups anytime in Settings > Data.",
            "6. Battery Optimization" to "Some phones pause background reminders. Open Battery Optimization Settings below and set $appName to Unrestricted."
        )
        else -> listOf(
            "1. Adding Members & Auto Codes" to "Use the Members tab + button to add members. $appName assigns unique IDs and tracks due dates automatically.",
            "2. Collecting Fees via UPI QR" to "Add your UPI ID or upload a QR image in Settings > Payments. Members scan your QR and you tap Collect Fee after confirming.",
            "3. Partial Payments & Balance" to "If someone pays less than the full due, the remaining balance stays tracked automatically.",
            "4. Reminders & Receipts" to "Open Due List or Payment History to share clean PDF/text receipts or send reminders via WhatsApp or SMS.",
            "5. Cloud Sync & Backup Safety" to "Your business data syncs automatically with Google Sign-In. You can also export encrypted local backups anytime in Settings > Data.",
            "6. Battery Optimization" to "Some phones pause background reminders. Open Battery Optimization Settings below and set $appName to Unrestricted."
        )
    }

    Scaffold(
        containerColor = gymColors.screenBackground,
        topBar = { GymTopBar(stringResource(R.string.help_title), showBack = true, onBack = onBack) }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(guides.size) { i ->
                val (title, body) = guides[i]
                GymCard {
                    Text(title, style = MaterialTheme.typography.titleSmall, color = gymColors.navyHeading)
                    Spacer(Modifier.height(4.dp))
                    Text(body, style = MaterialTheme.typography.bodySmall, color = gymColors.bodyText)
                }
            }
            item {
                GymCard {
                    Text("$appName v${BuildConfig.VERSION_NAME} (Cloud-Synced)", style = MaterialTheme.typography.titleSmall, color = gymColors.navyHeading)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        stringResource(R.string.backup_warning_local),
                        style = MaterialTheme.typography.bodySmall,
                        color = gymColors.secondaryText
                    )
                    Spacer(Modifier.height(10.dp))
                    GymSecondaryButton(
                        text = "Battery Optimization Settings",
                        onClick = {
                            runCatching { context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    GymSecondaryButton(
                        text = "Send Feedback via Email",
                        onClick = {
                            val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:${WhiteLabelConfig.FEEDBACK_EMAIL}")).apply {
                                putExtra(Intent.EXTRA_SUBJECT, "$appName App Feedback")
                            }
                            runCatching { context.startActivity(intent) }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}
