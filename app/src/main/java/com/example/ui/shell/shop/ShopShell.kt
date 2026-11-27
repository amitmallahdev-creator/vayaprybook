package com.example.ui.shell.shop

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.People
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.GymBookApp
import com.example.R
import com.example.core.config.BusinessType
import com.example.core.config.ModuleRegistry
import com.example.core.util.AppLanguage
import com.example.core.util.CurrencyUtils
import com.example.core.util.DateUtils
import com.example.data.datastore.AppSettings
import com.example.data.local.entity.ShopCustomerEntity
import com.example.data.local.entity.ShopItemEntity
import com.example.data.remote.SyncUiState
import com.example.notifications.NotificationHelper
import androidx.compose.foundation.layout.widthIn
import com.example.ui.components.EmptyStateView
import com.example.ui.components.GymSecondaryButton
import com.example.ui.components.GymTopBar
import com.example.ui.components.QuickStartChecklistCard
import com.example.ui.components.SyncDetailsModalDialog
import com.example.ui.components.SyncStatusBadgeChip
import com.example.ui.design.BoxIconHolder
import com.example.ui.design.BoxTokens
import com.example.ui.design.EntryCard
import com.example.ui.design.InitialAvatarCircle
import com.example.ui.design.MenuListRow
import com.example.ui.design.SectionCard
import com.example.ui.design.StatListRow
import com.example.ui.screens.HelpScreen
import com.example.ui.screens.SettingsRootScreen
import com.example.ui.screens.SettingsSection
import com.example.ui.theme.LocalGymColors
import com.example.ui.viewmodel.CloudAuthViewModel
import com.example.ui.viewmodel.CloudUiState
import com.example.ui.viewmodel.MainViewModel

sealed class ShopRoute(val key: String) {
    data object Home : ShopRoute("home")
    data object Items : ShopRoute("shop_items")
    data object Customers : ShopRoute("shop_customers")
    data object More : ShopRoute("more")
    data class Settings(val section: SettingsSection = SettingsSection.HUB) : ShopRoute("settings")
    data object Help : ShopRoute("help")
}

@Composable
fun ShopShellScaffold(
    businessType: BusinessType,
    viewModel: MainViewModel,
    cloudViewModel: CloudAuthViewModel,
    cloudSession: CloudUiState.GymReady?,
    onRefreshSubscription: () -> Unit,
    onSignOut: () -> Unit,
    initialNavTarget: String?
) {
    val context = LocalContext.current
    val app = context.applicationContext as GymBookApp
    val snackbarHostState = remember { SnackbarHostState() }

    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val shopItems by viewModel.shopItems.collectAsStateWithLifecycle()
    val shopCustomers by viewModel.shopCustomers.collectAsStateWithLifecycle()
    val isStaffMode by viewModel.isStaffMode.collectAsStateWithLifecycle()
    val syncState by cloudViewModel.syncState.collectAsStateWithLifecycle()
    val manualUpdateCheckStatus by cloudViewModel.manualUpdateCheckStatus.collectAsStateWithLifecycle()
    val openBackupEventId by cloudViewModel.openBackupEventId.collectAsStateWithLifecycle()
    val quickStartCollapsed by viewModel.quickStartCollapsed.collectAsStateWithLifecycle()

    val backupManager = app.container.backupManager
    val isHindi = settings.language == AppLanguage.HINDI

    var currentRoute by remember {
        mutableStateOf<ShopRoute>(
            when (initialNavTarget) {
                "backup" -> ShopRoute.Settings(SettingsSection.DATA)
                else -> ShopRoute.Home
            }
        )
    }
    var lowStockOnlyFilter by remember { mutableStateOf(false) }
    var showSyncDetails by remember { mutableStateOf(false) }

    fun navigateGuarded(target: ShopRoute) {
        val guardedKey = ModuleRegistry.guardRouteKey(target.key, businessType, isStaffMode)
        currentRoute = if (guardedKey == target.key) target else ShopRoute.Home
    }

    LaunchedEffect(openBackupEventId) {
        if (openBackupEventId > 0L) {
            navigateGuarded(ShopRoute.Settings(SettingsSection.DATA))
            cloudViewModel.consumeOpenBackupEvent()
        }
    }

    LaunchedEffect(syncState.conflictNotice) {
        val msg = syncState.conflictNotice
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            cloudViewModel.clearSyncConflictNotice()
        }
    }
    LaunchedEffect(syncState.restoreCompletedMessage) {
        val msg = syncState.restoreCompletedMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            cloudViewModel.clearRestoreCompletedMessage()
        }
    }

    fun handleQuickStartDestination(dest: String) {
        when (dest) {
            "settings_profile" -> navigateGuarded(ShopRoute.Settings(SettingsSection.PROFILE))
            "settings_payment" -> navigateGuarded(ShopRoute.Settings(SettingsSection.PAYMENTS))
            "items" -> {
                lowStockOnlyFilter = false
                navigateGuarded(ShopRoute.Items)
            }
            "customers" -> navigateGuarded(ShopRoute.Customers)
        }
    }

    var showFirstLaunchNotifDialog by remember {
        mutableStateOf(
            settings.setupCompleted &&
                !settings.notificationPromptShown &&
                !NotificationHelper.hasNotificationPermission(context)
        )
    }

    val notifPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        viewModel.markNotificationPromptShown()
    }

    LaunchedEffect(settings.setupCompleted, settings.notificationPromptShown) {
        if (settings.setupCompleted &&
            !settings.notificationPromptShown &&
            !NotificationHelper.hasNotificationPermission(context)
        ) {
            showFirstLaunchNotifDialog = true
        }
    }

    BackHandler(enabled = currentRoute != ShopRoute.Home) {
        currentRoute = when (currentRoute) {
            is ShopRoute.Settings,
            ShopRoute.Help -> ShopRoute.More
            else -> ShopRoute.Home
        }
    }

    val showBottomBar = currentRoute in listOf(
        ShopRoute.Home,
        ShopRoute.Items,
        ShopRoute.Customers,
        ShopRoute.More
    )

    val gymColors = LocalGymColors.current
    val itemsLabel = if (isHindi) "सामान" else "Items"
    val customersLabel = if (isHindi) "ग्राहक" else "Customers"

    Scaffold(
        containerColor = gymColors.screenBackground,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            if (showBottomBar) {
                NavigationBar(
                    containerColor = gymColors.cardBackground,
                    tonalElevation = 2.dp
                ) {
                    val navColors = NavigationBarItemDefaults.colors(
                        selectedIconColor = gymColors.accent,
                        selectedTextColor = gymColors.accent,
                        indicatorColor = gymColors.accentPill,
                        unselectedIconColor = gymColors.secondaryText,
                        unselectedTextColor = gymColors.secondaryText
                    )
                    NavigationBarItem(
                        selected = currentRoute == ShopRoute.Home,
                        onClick = { navigateGuarded(ShopRoute.Home) },
                        icon = {
                            Icon(
                                if (currentRoute == ShopRoute.Home) Icons.Filled.Home else Icons.Outlined.Home,
                                contentDescription = stringResource(R.string.nav_home)
                            )
                        },
                        label = { Text(stringResource(R.string.nav_home), maxLines = 1) },
                        modifier = Modifier.testTag("shop_nav_home"),
                        colors = navColors
                    )
                    NavigationBarItem(
                        selected = currentRoute == ShopRoute.Items,
                        onClick = {
                            lowStockOnlyFilter = false
                            navigateGuarded(ShopRoute.Items)
                        },
                        icon = {
                            Icon(
                                if (currentRoute == ShopRoute.Items) Icons.Filled.Inventory2 else Icons.Outlined.Inventory2,
                                contentDescription = itemsLabel
                            )
                        },
                        label = { Text(itemsLabel, maxLines = 1) },
                        modifier = Modifier.testTag("shop_nav_items"),
                        colors = navColors
                    )
                    NavigationBarItem(
                        selected = currentRoute == ShopRoute.Customers,
                        onClick = { navigateGuarded(ShopRoute.Customers) },
                        icon = {
                            Icon(
                                if (currentRoute == ShopRoute.Customers) Icons.Filled.People else Icons.Outlined.People,
                                contentDescription = customersLabel
                            )
                        },
                        label = { Text(customersLabel, maxLines = 1) },
                        modifier = Modifier.testTag("shop_nav_customers"),
                        colors = navColors
                    )
                    NavigationBarItem(
                        selected = currentRoute == ShopRoute.More,
                        onClick = { navigateGuarded(ShopRoute.More) },
                        icon = {
                            Icon(
                                if (currentRoute == ShopRoute.More) Icons.Filled.GridView else Icons.Outlined.GridView,
                                contentDescription = stringResource(R.string.nav_more)
                            )
                        },
                        label = { Text(stringResource(R.string.nav_more), maxLines = 1) },
                        modifier = Modifier.testTag("shop_nav_more"),
                        colors = navColors
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (val route = currentRoute) {
                ShopRoute.Home -> ShopHomeScreen(
                    businessType = businessType,
                    items = shopItems,
                    customers = shopCustomers,
                    settings = settings,
                    syncState = syncState,
                    quickStartCollapsed = quickStartCollapsed,
                    onOpenSyncDetails = { showSyncDetails = true },
                    onToggleHideAmounts = { viewModel.toggleHideAmounts() },
                    onToggleQuickStartCollapsed = { viewModel.setQuickStartCollapsed(!quickStartCollapsed) },
                    onToggleQuickStartItem = { id, done -> viewModel.toggleQuickStartItem(id, done) },
                    onQuickStartDestination = ::handleQuickStartDestination,
                    onOpenItems = { lowStock ->
                        lowStockOnlyFilter = lowStock
                        navigateGuarded(ShopRoute.Items)
                    },
                    onOpenCustomers = { navigateGuarded(ShopRoute.Customers) },
                    onOpenProfileSettings = { navigateGuarded(ShopRoute.Settings(SettingsSection.PROFILE)) }
                )

                ShopRoute.Items -> ShopItemsScreen(
                    businessType = businessType,
                    items = shopItems,
                    settings = settings,
                    lowStockOnly = lowStockOnlyFilter,
                    onToggleLowStockFilter = { lowStockOnlyFilter = it },
                    onSaveItem = { viewModel.upsertShopItem(it) },
                    onDeleteItem = { viewModel.deleteShopItem(it) }
                )

                ShopRoute.Customers -> ShopCustomersScreen(
                    customers = shopCustomers,
                    settings = settings,
                    onSaveCustomer = { viewModel.upsertShopCustomer(it) },
                    onDeleteCustomer = { viewModel.deleteShopCustomer(it) }
                )

                ShopRoute.More -> ShopMoreScreen(
                    businessType = businessType,
                    settings = settings,
                    isStaffMode = isStaffMode,
                    onOpenSettings = { section -> navigateGuarded(ShopRoute.Settings(section)) },
                    onOpenSyncDetails = { showSyncDetails = true },
                    onOpenHelp = { navigateGuarded(ShopRoute.Help) },
                    onExitStaffMode = { viewModel.lockNow() }
                )

                is ShopRoute.Settings -> SettingsRootScreen(
                    initialSection = route.section,
                    settings = settings,
                    viewModel = viewModel,
                    backupManager = backupManager,
                    cloudSession = cloudSession,
                    syncState = syncState,
                    onSyncNow = { cloudViewModel.syncNow() },
                    onRetryFailed = { cloudViewModel.retryFailedSync() },
                    onReDownloadFromCloud = { cloudViewModel.reDownloadFromCloud() },
                    onLoadCloudUsage = { cloudViewModel.getCloudUsageSummary() },
                    onDeleteMyCloudData = { onComplete -> cloudViewModel.deleteMyCloudData(onComplete) },
                    onPushOwnerProfileToCloud = { name, address, phone, gstNumber, drugLicenceNo, gstEnabled ->
                        cloudViewModel.pushOwnerBusinessProfileToCloud(
                            name = name,
                            address = address,
                            phone = phone,
                            gstNumber = gstNumber,
                            drugLicenceNo = drugLicenceNo,
                            gstEnabled = gstEnabled
                        )
                    },
                    onRefreshSubscription = onRefreshSubscription,
                    onSignOut = onSignOut,
                    updateCheckStatus = manualUpdateCheckStatus,
                    onCheckForUpdates = { cloudViewModel.checkForUpdatesNow() },
                    onClearUpdateCheckStatus = { cloudViewModel.clearManualUpdateCheckStatus() },
                    onOpenHelp = { navigateGuarded(ShopRoute.Help) },
                    onBack = { currentRoute = ShopRoute.More }
                )

                ShopRoute.Help -> HelpScreen(
                    businessType = businessType,
                    onBack = { currentRoute = ShopRoute.More }
                )
            }
        }
    }

    if (showSyncDetails) {
        SyncDetailsModalDialog(
            syncState = syncState,
            onSyncNow = { cloudViewModel.syncNow() },
            onRetryFailed = { cloudViewModel.retryFailedSync() },
            onDismiss = { showSyncDetails = false }
        )
    }

    if (showFirstLaunchNotifDialog) {
        AlertDialog(
            onDismissRequest = {
                showFirstLaunchNotifDialog = false
                viewModel.markNotificationPromptShown()
            },
            title = { Text(stringResource(R.string.notif_backup_title)) },
            text = { Text(stringResource(R.string.notif_backup_body)) },
            confirmButton = {
                TextButton(onClick = {
                    showFirstLaunchNotifDialog = false
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        viewModel.markNotificationPromptShown()
                    }
                }) { Text(stringResource(R.string.action_enable)) }
            },
            dismissButton = {
                TextButton(onClick = {
                    showFirstLaunchNotifDialog = false
                    viewModel.markNotificationPromptShown()
                }) { Text(stringResource(R.string.action_skip)) }
            }
        )
    }
}

@Composable
fun ShopHomeScreen(
    businessType: BusinessType,
    items: List<ShopItemEntity>,
    customers: List<ShopCustomerEntity>,
    settings: AppSettings,
    syncState: SyncUiState,
    quickStartCollapsed: Boolean,
    onOpenSyncDetails: () -> Unit,
    onToggleHideAmounts: () -> Unit,
    onToggleQuickStartCollapsed: () -> Unit,
    onToggleQuickStartItem: (String, Boolean) -> Unit,
    onQuickStartDestination: (String) -> Unit,
    onOpenItems: (lowStockOnly: Boolean) -> Unit,
    onOpenCustomers: () -> Unit,
    onOpenProfileSettings: () -> Unit
) {
    val gymColors = LocalGymColors.current
    val isHindi = settings.language == AppLanguage.HINDI
    val sym = settings.payment.currencySymbol
    val hide = settings.security.hideAmounts

    val lowStockCount = remember(items) { items.count { it.currentStock <= it.minStockAlert } }
    val totalKhataDue = remember(customers) { customers.sumOf { it.currentBalance.coerceAtLeast(0.0) } }

    Scaffold(
        containerColor = gymColors.screenBackground,
        topBar = {
            GymTopBar(
                title = settings.profile.name.ifBlank {
                    if (isHindi) businessType.titleHi else businessType.titleEn
                },
                profile = settings.profile,
                actions = {
                    SyncStatusBadgeChip(syncState = syncState, onClick = onOpenSyncDetails)
                    IconButton(onClick = onToggleHideAmounts) {
                        Icon(
                            imageVector = if (hide) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                            contentDescription = stringResource(
                                if (hide) R.string.dash_show_amounts else R.string.dash_hide_amounts
                            )
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        val quickActions = listOf(
            Triple(
                if (isHindi) "सामान / स्टॉक" else "Manage Items",
                if (isHindi) "स्टॉक, कीमत और MRP अपडेट करें" else "Add products, pricing & stock levels",
                Icons.Filled.Inventory2 to { onOpenItems(false) }
            ),
            Triple(
                if (isHindi) "ग्राहक खाता" else "Customer Khata",
                if (isHindi) "बकाया और ग्राहक विवरण देखें" else "Track customer balances & dues",
                Icons.Filled.Group to onOpenCustomers
            ),
            Triple(
                if (isHindi) "कम स्टॉक" else "Low Stock",
                if (isHindi) "रीस्टॉक करने वाले आइटम देखें" else "Inspect items needing restock",
                Icons.Filled.WarningAmber to { onOpenItems(true) }
            ),
            Triple(
                stringResource(R.string.sync_cloud_card_title),
                if (isHindi) "सिंक स्थिति और अपलोड देखें" else "View cloud backup & sync status",
                Icons.Filled.CloudSync to onOpenSyncDetails
            )
        )
        data class ShopStat(
            val id: String,
            val label: String,
            val value: String,
            val icon: ImageVector,
            val accent: Color,
            val onClick: () -> Unit
        )
        val stats = listOf(
            ShopStat(
                "items",
                if (isHindi) "कुल आइटम" else "Total Items",
                items.size.toString(),
                Icons.Filled.Inventory2,
                gymColors.accent
            ) { onOpenItems(false) },
            ShopStat(
                "low_stock",
                if (isHindi) "कम स्टॉक" else "Low Stock",
                lowStockCount.toString(),
                Icons.Filled.WarningAmber,
                if (lowStockCount > 0) gymColors.warning else gymColors.success
            ) { onOpenItems(true) },
            ShopStat(
                "customers",
                if (isHindi) "कुल ग्राहक" else "Customers",
                customers.size.toString(),
                Icons.Filled.Group,
                gymColors.accent,
                onOpenCustomers
            ),
            ShopStat(
                "khata",
                if (isHindi) "ग्राहक बकाया" else "Khata Due",
                CurrencyUtils.formatInr(totalKhataDue, sym, hide),
                Icons.Filled.AccountBalanceWallet,
                gymColors.error,
                onOpenCustomers
            )
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(BoxTokens.ScreenPadding),
            verticalArrangement = Arrangement.spacedBy(BoxTokens.ListGap)
        ) {
            item(key = "shop_banner") {
                SectionCard(contentPadding = 12.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        BoxIconHolder(
                            icon = businessType.icon,
                            size = 36.dp,
                            iconSize = 18.dp
                        )
                        Text(
                            text = if (isHindi) businessType.titleHi else businessType.titleEn,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = gymColors.navyHeading,
                            modifier = Modifier.weight(1f)
                        )
                        if (settings.payment.gstEnabled && settings.profile.gstNumber.isNotBlank()) {
                            Surface(shape = RoundedCornerShape(8.dp), color = gymColors.successTint) {
                                Text(
                                    text = "GSTIN Ready",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = gymColors.success,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            }

            if (businessType.requiresDrugLicence) {
                item(key = "shop_drug_licence") {
                    EntryCard(
                        title = if (isHindi) "ड्रग लाइसेंस नंबर" else "Drug Licence Status",
                        subtitle = settings.profile.drugLicenceNo.ifBlank {
                            if (isHindi) "स्टोर प्रोफ़ाइल में ड्रग लाइसेंस जोड़ें" else "Add Drug Licence No in Store Profile"
                        },
                        leadingContent = {
                            BoxIconHolder(
                                icon = Icons.Filled.VerifiedUser,
                                tint = gymColors.success,
                                backgroundColor = gymColors.successTint
                            )
                        },
                        trailingActions = {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = gymColors.secondaryText)
                        },
                        onClick = onOpenProfileSettings
                    )
                }
            }

            item(key = "shop_quick_start") {
                QuickStartChecklistCard(
                    businessType = businessType,
                    isHindi = isHindi,
                    completedIds = settings.quickStartCompletedIds,
                    collapsed = quickStartCollapsed,
                    onToggleCollapsed = onToggleQuickStartCollapsed,
                    onToggleItem = onToggleQuickStartItem,
                    onOpenDestination = onQuickStartDestination
                )
            }

            item(key = "shop_qa_header") {
                Text(
                    text = stringResource(R.string.home_quick_actions),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = gymColors.secondaryText
                )
            }

            item(key = "shop_qa_list") {
                SectionCard(contentPadding = 0.dp) {
                    quickActions.forEachIndexed { idx, (title, subtitle, iconAndClick) ->
                        MenuListRow(
                            icon = iconAndClick.first,
                            title = title,
                            subtitle = subtitle,
                            onClick = iconAndClick.second
                        )
                        if (idx < quickActions.lastIndex) {
                            HorizontalDivider(color = gymColors.cardBorder)
                        }
                    }
                }
            }

            item(key = "shop_stats_header") {
                Text(
                    text = stringResource(R.string.home_overview_stats),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = gymColors.secondaryText
                )
            }

            item(key = "shop_stat_list") {
                SectionCard(contentPadding = 0.dp) {
                    stats.forEachIndexed { idx, stat ->
                        StatListRow(
                            label = stat.label,
                            value = stat.value,
                            icon = stat.icon,
                            accentColor = stat.accent,
                            onClick = stat.onClick
                        )
                        if (idx < stats.lastIndex) {
                            HorizontalDivider(color = gymColors.cardBorder)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShopItemsScreen(
    businessType: BusinessType,
    items: List<ShopItemEntity>,
    settings: AppSettings,
    lowStockOnly: Boolean,
    onToggleLowStockFilter: (Boolean) -> Unit,
    onSaveItem: (ShopItemEntity) -> Unit,
    onDeleteItem: (String) -> Unit
) {
    val gymColors = LocalGymColors.current
    val isHindi = settings.language == AppLanguage.HINDI
    val sym = settings.payment.currencySymbol
    val hide = settings.security.hideAmounts

    var query by remember { mutableStateOf("") }
    var editingItem by remember { mutableStateOf<ShopItemEntity?>(null) }
    var isAdding by remember { mutableStateOf(false) }
    var deletingItem by remember { mutableStateOf<ShopItemEntity?>(null) }

    val filtered = remember(items, query, lowStockOnly) {
        val q = query.trim().lowercase()
        items.filter { item ->
            val matchesStock = !lowStockOnly || item.currentStock <= item.minStockAlert
            val matchesQuery = q.isEmpty() ||
                item.name.lowercase().contains(q) ||
                item.category.lowercase().contains(q) ||
                item.barcode.lowercase().contains(q)
            matchesStock && matchesQuery
        }
    }
    val lowStockCount = remember(items) { items.count { it.currentStock <= it.minStockAlert } }

    val title = when (businessType) {
        BusinessType.PHARMACY -> if (isHindi) "दवाइयाँ और स्टॉक" else "Medicines & Stock"
        else -> if (isHindi) "सामान और स्टॉक" else "Items & Stock"
    }

    Scaffold(
        containerColor = gymColors.screenBackground,
        topBar = { GymTopBar(title = title, profile = settings.profile) },
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    isAdding = true
                    editingItem = ShopItemEntity(id = "", name = "")
                },
                containerColor = gymColors.accent,
                contentColor = Color.White,
                modifier = Modifier.testTag("shop_add_item_fab")
            ) {
                Icon(Icons.Filled.Add, contentDescription = if (isHindi) "आइटम जोड़ें" else "Add Item")
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = { Text(if (isHindi) "नाम, श्रेणी या बारकोड से खोजें" else "Search item name, category or barcode") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("shop_items_search")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = !lowStockOnly,
                        onClick = { onToggleLowStockFilter(false) },
                        label = { Text(if (isHindi) "सभी (${items.size})" else "All (${items.size})") }
                    )
                    FilterChip(
                        selected = lowStockOnly,
                        onClick = { onToggleLowStockFilter(!lowStockOnly) },
                        label = { Text(if (isHindi) "कम स्टॉक ($lowStockCount)" else "Low Stock ($lowStockCount)") },
                        modifier = Modifier.testTag("shop_items_low_stock_chip")
                    )
                }
            }

            if (filtered.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    EmptyStateView(
                        title = if (isHindi) "कोई आइटम नहीं मिला" else "No items yet",
                        description = if (isHindi) {
                            "अपना पहला आइटम, कीमत और स्टॉक जोड़ने के लिए + दबाएं।"
                        } else {
                            "Tap + to add your first item, sale price and stock quantity."
                        },
                        actionLabel = if (isHindi) "आइटम जोड़ें" else "Add Item",
                        onAction = {
                            isAdding = true
                            editingItem = ShopItemEntity(id = "", name = "")
                        }
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("shop_items_list"),
                    contentPadding = PaddingValues(start = BoxTokens.ScreenPadding, end = BoxTokens.ScreenPadding, bottom = 84.dp),
                    verticalArrangement = Arrangement.spacedBy(BoxTokens.ListGap)
                ) {
                    items(filtered, key = { it.id }) { item ->
                        val isOut = item.currentStock <= 0.0
                        val isLow = !isOut && item.currentStock <= item.minStockAlert
                        val subParts = buildList {
                            if (item.category.isNotBlank()) add(item.category)
                            add("Sale: ${CurrencyUtils.formatInr(item.salePrice, sym, hide)}")
                            if (item.mrp > 0) add("MRP: ${CurrencyUtils.formatInr(item.mrp, sym, hide)}")
                            if (item.gstPercent > 0) add("GST ${item.gstPercent.toInt()}%")
                        }
                        val secondary = when {
                            businessType == BusinessType.PHARMACY && (item.batchNumber.isNotBlank() || item.expiryMillis != null) -> {
                                val expText = item.expiryMillis?.let { DateUtils.formatDate(it) } ?: "—"
                                "Batch: ${item.batchNumber.ifBlank { "—" }} • Exp: $expText"
                            }
                            businessType == BusinessType.ELECTRONICS && (item.serialOrImei.isNotBlank() || item.warrantyMonths > 0) -> {
                                "Serial/IMEI: ${item.serialOrImei.ifBlank { "—" }} • Warranty: ${item.warrantyMonths}m"
                            }
                            else -> null
                        }
                        EntryCard(
                            title = item.name,
                            subtitle = subParts.joinToString(" • "),
                            secondaryLine = secondary,
                            secondaryLineColor = gymColors.accent,
                            statusChip = {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = when {
                                        isOut -> gymColors.errorTint
                                        isLow -> gymColors.warningTint
                                        else -> gymColors.successTint
                                    }
                                ) {
                                    Text(
                                        text = if (isOut) stringResource(R.string.shop_out_of_stock) else "${formatQty(item.currentStock)} ${item.unit}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = when {
                                            isOut -> gymColors.error
                                            isLow -> gymColors.warning
                                            else -> gymColors.success
                                        },
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            },
                            trailingActions = {
                                IconButton(onClick = {
                                    isAdding = false
                                    editingItem = item
                                }) {
                                    Icon(Icons.Filled.Edit, contentDescription = stringResource(R.string.action_edit), tint = gymColors.accent)
                                }
                                IconButton(onClick = { deletingItem = item }) {
                                    Icon(Icons.Filled.DeleteOutline, contentDescription = stringResource(R.string.action_delete), tint = gymColors.error)
                                }
                            },
                            onClick = {
                                isAdding = false
                                editingItem = item
                            },
                            modifier = Modifier
                                .graphicsLayer { alpha = if (isOut) 0.62f else 1f }
                                .testTag("shop_item_card_${item.name}")
                        )
                    }
                }
            }
        }
    }

    if (editingItem != null) {
        val target = editingItem!!
        var name by remember(target.id) { mutableStateOf(target.name) }
        var category by remember(target.id) { mutableStateOf(target.category) }
        var unit by remember(target.id) { mutableStateOf(target.unit.ifBlank { "pcs" }) }
        var barcode by remember(target.id) { mutableStateOf(target.barcode) }
        var purchasePrice by remember(target.id) { mutableStateOf(if (target.purchasePrice > 0) target.purchasePrice.toString() else "") }
        var salePrice by remember(target.id) { mutableStateOf(if (target.salePrice > 0) target.salePrice.toString() else "") }
        var mrp by remember(target.id) { mutableStateOf(if (target.mrp > 0) target.mrp.toString() else "") }
        var gstPercent by remember(target.id) { mutableStateOf(if (target.gstPercent > 0) target.gstPercent.toString() else "") }
        var currentStock by remember(target.id) { mutableStateOf(if (target.currentStock > 0) formatQty(target.currentStock) else "") }
        var minStockAlert by remember(target.id) { mutableStateOf(formatQty(target.minStockAlert)) }
        var batchNumber by remember(target.id) { mutableStateOf(target.batchNumber) }
        var expiryMillis by remember(target.id) { mutableStateOf(target.expiryMillis) }
        var serialOrImei by remember(target.id) { mutableStateOf(target.serialOrImei) }
        var warrantyMonths by remember(target.id) { mutableStateOf(if (target.warrantyMonths > 0) target.warrantyMonths.toString() else "") }
        var showExpiryPicker by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { editingItem = null },
            properties = DialogProperties(usePlatformDefaultWidth = false),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .widthIn(max = 480.dp),
            title = { Text(if (isAdding) (if (isHindi) "नया आइटम" else "Add Item") else (if (isHindi) "आइटम संपादित करें" else "Edit Item")) },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text(if (isHindi) "आइटम का नाम *" else "Item Name *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("shop_item_name_input")
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = category,
                            onValueChange = { category = it },
                            label = { Text(if (isHindi) "श्रेणी" else "Category") },
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("shop_item_category_input")
                        )
                        OutlinedTextField(
                            value = unit,
                            onValueChange = { unit = it },
                            label = { Text(if (isHindi) "यूनिट" else "Unit") },
                            singleLine = true,
                            modifier = Modifier.weight(0.7f)
                        )
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = salePrice,
                            onValueChange = { salePrice = it },
                            label = { Text(if (isHindi) "बिक्री मूल्य (₹)" else "Sale Price (₹)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("shop_item_sale_price_input")
                        )
                        OutlinedTextField(
                            value = mrp,
                            onValueChange = { mrp = it },
                            label = { Text("MRP (₹)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = purchasePrice,
                            onValueChange = { purchasePrice = it },
                            label = { Text(if (isHindi) "खरीद मूल्य" else "Purchase (₹)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = gstPercent,
                            onValueChange = { gstPercent = it },
                            label = { Text("GST %") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(0.8f)
                        )
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = currentStock,
                            onValueChange = { currentStock = it },
                            label = { Text(if (isHindi) "मौजूदा स्टॉक" else "Stock Qty") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("shop_item_stock_input")
                        )
                        OutlinedTextField(
                            value = minStockAlert,
                            onValueChange = { minStockAlert = it },
                            label = { Text(if (isHindi) "कम स्टॉक अलर्ट" else "Min Alert") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    OutlinedTextField(
                        value = barcode,
                        onValueChange = { barcode = it },
                        label = { Text(if (isHindi) "बारकोड / SKU" else "Barcode / SKU") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (businessType == BusinessType.PHARMACY) {
                        OutlinedTextField(
                            value = batchNumber,
                            onValueChange = { batchNumber = it.uppercase() },
                            label = { Text(if (isHindi) "बैच नंबर" else "Batch Number") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                            modifier = Modifier.fillMaxWidth().testTag("shop_item_batch_input")
                        )
                        GymSecondaryButton(
                            text = if (expiryMillis != null) {
                                "Expiry: ${DateUtils.formatDate(expiryMillis!!)}"
                            } else {
                                if (isHindi) "एक्सपायरी तारीख चुनें" else "Pick Expiry Date"
                            },
                            onClick = { showExpiryPicker = true },
                            modifier = Modifier.fillMaxWidth().testTag("shop_item_expiry_btn")
                        )
                    }

                    if (businessType == BusinessType.ELECTRONICS) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = serialOrImei,
                                onValueChange = { serialOrImei = it },
                                label = { Text("Serial / IMEI") },
                                singleLine = true,
                                modifier = Modifier.weight(1.3f).testTag("shop_item_serial_input")
                            )
                            OutlinedTextField(
                                value = warrantyMonths,
                                onValueChange = { warrantyMonths = it.filter { c -> c.isDigit() } },
                                label = { Text("Warranty (mo)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(0.9f).testTag("shop_item_warranty_input")
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = name.isNotBlank(),
                    onClick = {
                        onSaveItem(
                            target.copy(
                                name = name.trim(),
                                category = category.trim(),
                                unit = unit.trim().ifBlank { "pcs" },
                                barcode = barcode.trim(),
                                purchasePrice = purchasePrice.toDoubleOrNull() ?: 0.0,
                                salePrice = salePrice.toDoubleOrNull() ?: 0.0,
                                mrp = mrp.toDoubleOrNull() ?: 0.0,
                                gstPercent = gstPercent.toDoubleOrNull() ?: 0.0,
                                currentStock = currentStock.toDoubleOrNull() ?: 0.0,
                                minStockAlert = minStockAlert.toDoubleOrNull() ?: 5.0,
                                batchNumber = if (businessType == BusinessType.PHARMACY) batchNumber.trim() else "",
                                expiryMillis = if (businessType == BusinessType.PHARMACY) expiryMillis else null,
                                serialOrImei = if (businessType == BusinessType.ELECTRONICS) serialOrImei.trim() else "",
                                warrantyMonths = if (businessType == BusinessType.ELECTRONICS) warrantyMonths.toIntOrNull() ?: 0 else 0
                            )
                        )
                        editingItem = null
                    },
                    modifier = Modifier.testTag("shop_save_item_button")
                ) { Text(stringResource(R.string.action_save)) }
            },
            dismissButton = {
                TextButton(onClick = { editingItem = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )

        if (showExpiryPicker) {
            val pickerState = rememberDatePickerState(initialSelectedDateMillis = expiryMillis ?: System.currentTimeMillis())
            DatePickerDialog(
                onDismissRequest = { showExpiryPicker = false },
                confirmButton = {
                    TextButton(onClick = {
                        expiryMillis = pickerState.selectedDateMillis
                        showExpiryPicker = false
                    }) { Text(stringResource(R.string.action_confirm)) }
                },
                dismissButton = {
                    TextButton(onClick = { showExpiryPicker = false }) { Text(stringResource(R.string.action_cancel)) }
                }
            ) {
                DatePicker(state = pickerState)
            }
        }
    }

    if (deletingItem != null) {
        val target = deletingItem!!
        AlertDialog(
            onDismissRequest = { deletingItem = null },
            title = { Text(stringResource(R.string.action_delete)) },
            text = { Text(if (isHindi) "क्या आप ${target.name} को हटाना चाहते हैं?" else "Delete ${target.name} from inventory?") },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteItem(target.id)
                    deletingItem = null
                }) { Text(stringResource(R.string.action_delete), color = gymColors.error) }
            },
            dismissButton = {
                TextButton(onClick = { deletingItem = null }) { Text(stringResource(R.string.action_cancel)) }
            }
        )
    }
}

@Composable
fun ShopCustomersScreen(
    customers: List<ShopCustomerEntity>,
    settings: AppSettings,
    onSaveCustomer: (ShopCustomerEntity) -> Unit,
    onDeleteCustomer: (String) -> Unit
) {
    val gymColors = LocalGymColors.current
    val isHindi = settings.language == AppLanguage.HINDI
    val sym = settings.payment.currencySymbol
    val hide = settings.security.hideAmounts

    var query by remember { mutableStateOf("") }
    var editingCustomer by remember { mutableStateOf<ShopCustomerEntity?>(null) }
    var isAdding by remember { mutableStateOf(false) }
    var deletingCustomer by remember { mutableStateOf<ShopCustomerEntity?>(null) }

    val filtered = remember(customers, query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) customers
        else customers.filter {
            it.name.lowercase().contains(q) ||
                it.phone.lowercase().contains(q) ||
                it.address.lowercase().contains(q)
        }
    }

    Scaffold(
        containerColor = gymColors.screenBackground,
        topBar = {
            GymTopBar(
                title = if (isHindi) "ग्राहक (खाता)" else "Customers (Khata)",
                profile = settings.profile
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    isAdding = true
                    editingCustomer = ShopCustomerEntity(id = "", name = "")
                },
                containerColor = gymColors.accent,
                contentColor = Color.White,
                modifier = Modifier.testTag("shop_add_customer_fab")
            ) {
                Icon(Icons.Filled.Add, contentDescription = if (isHindi) "ग्राहक जोड़ें" else "Add Customer")
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                label = { Text(if (isHindi) "नाम या मोबाइल से खोजें" else "Search customer name or phone") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
                    .testTag("shop_customers_search")
            )

            if (filtered.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    EmptyStateView(
                        title = if (isHindi) "अभी कोई ग्राहक नहीं है" else "No customers added yet",
                        description = if (isHindi) {
                            "खाता ग्राहक जोड़ने के लिए नीचे + दबाएं।"
                        } else {
                            "Tap + to add your first khata customer."
                        },
                        actionLabel = if (isHindi) "ग्राहक जोड़ें" else "Add Customer",
                        onAction = {
                            isAdding = true
                            editingCustomer = ShopCustomerEntity(id = "", name = "")
                        }
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("shop_customers_list"),
                    contentPadding = PaddingValues(start = BoxTokens.ScreenPadding, end = BoxTokens.ScreenPadding, bottom = 84.dp),
                    verticalArrangement = Arrangement.spacedBy(BoxTokens.ListGap)
                ) {
                    items(filtered, key = { it.id }) { customer ->
                        val hasDue = customer.currentBalance > 0.0
                        val extraMeta = if (customer.gstin.isNotBlank() || customer.address.isNotBlank()) {
                            listOfNotNull(
                                customer.address.takeIf { it.isNotBlank() },
                                customer.gstin.takeIf { it.isNotBlank() }?.let { "GSTIN: $it" }
                            ).joinToString(" • ")
                        } else {
                            null
                        }
                        EntryCard(
                            title = customer.name,
                            subtitle = customer.phone.ifBlank { if (isHindi) "फोन नंबर नहीं जोड़ा" else "No phone saved" },
                            secondaryLine = extraMeta,
                            amountText = if (hasDue) {
                                "Due ${CurrencyUtils.formatInr(customer.currentBalance, sym, hide)}"
                            } else {
                                if (isHindi) "कोई बकाया नहीं" else "Settled"
                            },
                            amountColor = if (hasDue) gymColors.error else gymColors.success,
                            leadingContent = { InitialAvatarCircle(customer.name) },
                            trailingActions = {
                                IconButton(onClick = {
                                    isAdding = false
                                    editingCustomer = customer
                                }) {
                                    Icon(Icons.Filled.Edit, contentDescription = stringResource(R.string.action_edit), tint = gymColors.accent)
                                }
                                IconButton(onClick = { deletingCustomer = customer }) {
                                    Icon(Icons.Filled.DeleteOutline, contentDescription = stringResource(R.string.action_delete), tint = gymColors.error)
                                }
                            },
                            onClick = {
                                isAdding = false
                                editingCustomer = customer
                            },
                            modifier = Modifier.testTag("shop_customer_card_${customer.name}")
                        )
                    }
                }
            }
        }
    }

    if (editingCustomer != null) {
        val target = editingCustomer!!
        var name by remember(target.id) { mutableStateOf(target.name) }
        var phone by remember(target.id) { mutableStateOf(target.phone) }
        var address by remember(target.id) { mutableStateOf(target.address) }
        var gstin by remember(target.id) { mutableStateOf(target.gstin) }
        var balanceText by remember(target.id) {
            val initial = if (isAdding) target.openingBalance else target.currentBalance
            mutableStateOf(if (initial != 0.0) initial.toString() else "")
        }
        var creditLimit by remember(target.id) {
            mutableStateOf(if (target.creditLimit > 0) target.creditLimit.toString() else "")
        }
        var notes by remember(target.id) { mutableStateOf(target.notes) }

        AlertDialog(
            onDismissRequest = { editingCustomer = null },
            properties = DialogProperties(usePlatformDefaultWidth = false),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .widthIn(max = 480.dp),
            title = { Text(if (isAdding) (if (isHindi) "नया ग्राहक" else "Add Customer") else (if (isHindi) "ग्राहक संपादित करें" else "Edit Customer")) },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text(if (isHindi) "ग्राहक का नाम *" else "Customer Name *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("shop_customer_name_input")
                    )
                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it },
                        label = { Text(if (isHindi) "मोबाइल नंबर" else "Phone Number") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("shop_customer_phone_input")
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = balanceText,
                            onValueChange = { balanceText = it },
                            label = {
                                Text(
                                    if (isAdding) (if (isHindi) "शुरुआती बकाया (₹)" else "Opening Due (₹)")
                                    else (if (isHindi) "मौजूदा बकाया (₹)" else "Current Due (₹)")
                                )
                            },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("shop_customer_balance_input")
                        )
                        OutlinedTextField(
                            value = creditLimit,
                            onValueChange = { creditLimit = it },
                            label = { Text(if (isHindi) "क्रेडिट सीमा" else "Credit Limit") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    OutlinedTextField(
                        value = address,
                        onValueChange = { address = it },
                        label = { Text(if (isHindi) "पता" else "Address") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = gstin,
                        onValueChange = { gstin = it.uppercase() },
                        label = { Text("GSTIN (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text(if (isHindi) "नोट्स" else "Notes") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = name.isNotBlank(),
                    onClick = {
                        val bal = balanceText.toDoubleOrNull() ?: 0.0
                        onSaveCustomer(
                            target.copy(
                                name = name.trim(),
                                phone = phone.trim(),
                                address = address.trim(),
                                gstin = gstin.trim(),
                                openingBalance = if (isAdding) bal else target.openingBalance,
                                currentBalance = bal,
                                creditLimit = creditLimit.toDoubleOrNull() ?: 0.0,
                                notes = notes.trim()
                            )
                        )
                        editingCustomer = null
                    },
                    modifier = Modifier.testTag("shop_save_customer_button")
                ) { Text(stringResource(R.string.action_save)) }
            },
            dismissButton = {
                TextButton(onClick = { editingCustomer = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    if (deletingCustomer != null) {
        val target = deletingCustomer!!
        AlertDialog(
            onDismissRequest = { deletingCustomer = null },
            title = { Text(stringResource(R.string.action_delete)) },
            text = { Text(if (isHindi) "क्या आप ${target.name} को हटाना चाहते हैं?" else "Delete customer ${target.name}?") },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteCustomer(target.id)
                    deletingCustomer = null
                }) { Text(stringResource(R.string.action_delete), color = gymColors.error) }
            },
            dismissButton = {
                TextButton(onClick = { deletingCustomer = null }) { Text(stringResource(R.string.action_cancel)) }
            }
        )
    }
}

@Composable
fun ShopMoreScreen(
    businessType: BusinessType,
    settings: AppSettings,
    isStaffMode: Boolean,
    onOpenSettings: (SettingsSection) -> Unit,
    onOpenSyncDetails: () -> Unit,
    onOpenHelp: () -> Unit,
    onExitStaffMode: () -> Unit
) {
    val gymColors = LocalGymColors.current
    val isHindi = settings.language == AppLanguage.HINDI

    data class ShopMoreEntry(
        val title: String,
        val desc: String,
        val icon: ImageVector,
        val onClick: () -> Unit
    )

    val entries = buildList {
        if (!isStaffMode) {
            add(
                ShopMoreEntry(
                    title = if (isHindi) "दुकान प्रोफ़ाइल और GSTIN" else "Store Profile & GSTIN",
                    desc = if (isHindi) {
                        "${businessType.titleHi} विवरण, लोगो और लाइसेंस नंबर"
                    } else {
                        "${businessType.titleEn} details, logo & registration"
                    },
                    icon = Icons.Filled.Storefront
                ) { onOpenSettings(SettingsSection.PROFILE) }
            )
            add(
                ShopMoreEntry(
                    title = if (isHindi) "UPI QR और GST सेटिंग्स" else "UPI QR & GST Settings",
                    desc = if (isHindi) "UPI ID, QR और टैक्स प्रतिशत सेट करें" else "Configure UPI ID, QR code & tax percentage",
                    icon = Icons.Filled.Payments
                ) { onOpenSettings(SettingsSection.PAYMENTS) }
            )
            add(
                ShopMoreEntry(
                    title = stringResource(R.string.sync_cloud_card_title),
                    desc = if (isHindi) "क्लाउड सिंक, बैकअप और रीस्टोर" else "Cloud sync, encrypted backup & restore",
                    icon = Icons.Filled.Storage
                ) { onOpenSettings(SettingsSection.DATA) }
            )
            add(
                ShopMoreEntry(
                    title = stringResource(R.string.settings_title),
                    desc = if (isHindi) "भाषा, थीम, सुरक्षा पिन और खाता" else "Language, theme, security PIN & account",
                    icon = Icons.Filled.Settings
                ) { onOpenSettings(SettingsSection.HUB) }
            )
        } else {
            add(
                ShopMoreEntry(
                    title = stringResource(R.string.lock_exit_staff),
                    desc = "Enter Owner PIN to unlock store settings",
                    icon = Icons.Filled.LockOpen,
                    onClick = onExitStaffMode
                )
            )
        }
        add(
            ShopMoreEntry(
                title = stringResource(R.string.sync_details_title),
                desc = if (isHindi) "सिंक स्थिति और पेंडिंग बदलाव देखें" else "Inspect cloud sync status and pending uploads",
                icon = Icons.Filled.CalendarToday,
                onClick = onOpenSyncDetails
            )
        )
        add(
            ShopMoreEntry(
                title = stringResource(R.string.help_title),
                desc = if (isHindi) "गाइड, FAQ और सहायता" else "Quick store guide, FAQ & support",
                icon = Icons.Filled.HelpOutline,
                onClick = onOpenHelp
            )
        )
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
            item(key = "shop_more_list") {
                SectionCard(contentPadding = 0.dp) {
                    entries.forEachIndexed { idx, e ->
                        MenuListRow(
                            icon = e.icon,
                            title = e.title,
                            subtitle = e.desc,
                            onClick = e.onClick
                        )
                        if (idx < entries.lastIndex) {
                            HorizontalDivider(color = gymColors.cardBorder)
                        }
                    }
                }
            }
        }
    }
}

private fun formatQty(value: Double): String {
    return if (value % 1.0 == 0.0) value.toLong().toString() else "%.2f".format(value)
}
