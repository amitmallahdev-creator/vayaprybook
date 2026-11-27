package com.example

import android.os.Bundle
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.core.config.BusinessConfig
import com.example.core.config.BusinessType
import com.example.core.config.LocalBusinessProfile
import com.example.core.config.ModuleRegistry
import com.example.core.util.AppLanguage
import com.example.core.util.LocaleHelper
import com.example.core.util.ReceiptGenerator
import android.widget.Toast
import com.example.data.datastore.OptionalModule
import com.example.data.remote.AppUpdateEvaluator
import com.example.data.remote.AppUpdateNotice
import com.example.data.remote.LicenseStatus
import com.example.data.remote.OnboardingSyncAction
import com.example.notifications.NotificationHelper
import com.example.ui.components.BusinessTypeSelectionScreen
import com.example.ui.screens.AccessRequestScreen
import com.example.ui.screens.AttachLocalDataDialog
import com.example.ui.screens.CloudResolvingScreen
import com.example.ui.screens.CloudRestoreProgressDialog
import com.example.ui.screens.GracePeriodBanner
import com.example.ui.screens.InAppUpdateNoticeDialog
import com.example.ui.screens.LicenseBlockedScreen
import com.example.ui.screens.PinLockScreen
import com.example.ui.screens.SetupWizardScreen
import com.example.ui.screens.SignInScreen
import com.example.ui.screens.SuperAdminScreen
import com.example.ui.screens.SwitchGymDialog
import com.example.ui.screens.UploadLocalDataDialog
import com.example.ui.shell.gym.GymShellScaffold
import com.example.ui.shell.shop.ShopShellScaffold
import com.example.ui.shell.tuition.TuitionShellScaffold
import com.example.ui.theme.GymBookTheme
import com.example.ui.viewmodel.CloudAuthViewModel
import com.example.ui.viewmodel.CloudUiState
import com.example.ui.viewmodel.MainViewModel
import kotlinx.coroutines.launch

class MainActivity : FragmentActivity() {
    private var backgroundTimestamp: Long = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val initialNavTarget = intent?.getStringExtra(NotificationHelper.EXTRA_NAV_TARGET)

        setContent {
            val viewModel: MainViewModel = viewModel()
            val cloudViewModel: CloudAuthViewModel = viewModel()
            val settings by viewModel.settings.collectAsStateWithLifecycle()
            val isLocked by viewModel.isLocked.collectAsStateWithLifecycle()
            val cloudState by cloudViewModel.uiState.collectAsStateWithLifecycle()
            val cloudBusy by cloudViewModel.isBusy.collectAsStateWithLifecycle()
            val cloudMsg by cloudViewModel.statusMessage.collectAsStateWithLifecycle()
            val selectedBusinessType by cloudViewModel.selectedBusinessType.collectAsStateWithLifecycle()
            val updateNotice by cloudViewModel.updateNotice.collectAsStateWithLifecycle()

            val baseContext = LocalContext.current
            val localizedCtx = remember(settings.language, baseContext) {
                LocaleHelper.localizedContext(baseContext, settings.language)
            }

            // Lock on initial cold start if PIN is enabled & wire foreground sync listener hooks
            LaunchedEffect(Unit) {
                onAutoLockRequested = { viewModel.lockNow() }
                onStartSyncRequested = { cloudViewModel.attachSyncListenersIfReady() }
                onStopSyncRequested = { cloudViewModel.detachSyncListeners() }
            }
            LaunchedEffect(settings.security.pinEnabled, settings.security.staffPinEnabled) {
                if ((settings.security.pinEnabled || settings.security.staffPinEnabled) && backgroundTimestamp == 0L) {
                    backgroundTimestamp = -1L
                    viewModel.lockNow()
                }
            }

            CompositionLocalProvider(
                LocalContext provides localizedCtx,
                LocalConfiguration provides localizedCtx.resources.configuration,
                LocalActivityResultRegistryOwner provides this@MainActivity,
                LocalLifecycleOwner provides this@MainActivity
            ) {
                GymBookTheme(
                    themeMode = settings.themeMode,
                    accentPreset = settings.accentPreset,
                    textSize = settings.textSize
                ) {
                    val uiScope = rememberCoroutineScope()
                    when (val cs = cloudState) {
                        CloudUiState.Initializing -> {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator()
                            }
                        }

                        CloudUiState.SignedOut -> {
                            SignInScreen(
                                isBusy = cloudBusy,
                                errorMessage = cloudMsg,
                                selectedBusinessType = selectedBusinessType,
                                currentLanguage = settings.language,
                                onSelectLanguage = { viewModel.setLanguage(it) },
                                onSelectBusinessType = { cloudViewModel.setSelectedBusinessType(it) },
                                onGoogleSignIn = { cloudViewModel.signInWithGoogle(this@MainActivity) },
                                onDismissError = { cloudViewModel.clearStatusMessage() }
                            )
                        }

                        is CloudUiState.Resolving -> {
                            CloudResolvingScreen(
                                email = cs.email,
                                isBusy = cloudBusy,
                                errorMessage = null,
                                onRetry = {},
                                onSignOut = { cloudViewModel.signOut() }
                            )
                        }

                        is CloudUiState.ErrorRetry -> {
                            CloudResolvingScreen(
                                email = cs.email,
                                isBusy = cloudBusy,
                                errorMessage = cs.message,
                                onRetry = { cloudViewModel.refreshAccountOrLicense(forceUiSpinner = true) },
                                onSignOut = { cloudViewModel.signOut() }
                            )
                        }

                        is CloudUiState.Unauthorized -> {
                            val savedMsg = stringResource(R.string.access_request_saved)
                            AccessRequestScreen(
                                state = cs,
                                isBusy = cloudBusy,
                                statusMessage = cloudMsg,
                                onClearStatusMessage = { cloudViewModel.clearStatusMessage() },
                                onSelectBusinessType = { cloudViewModel.setSelectedBusinessType(it) },
                                onCompleteSelfSignUp = { cloudViewModel.completeSelfSignUpWithBusinessType(it) },
                                onSubmitRequest = { name, gymName, phone, city, refCode ->
                                    cloudViewModel.submitAccessRequest(
                                        name = name,
                                        gymName = gymName,
                                        phone = phone,
                                        city = city,
                                        referralCode = refCode,
                                        onSavedMessage = savedMsg
                                    )
                                },
                                onRefreshStatus = { cloudViewModel.refreshAccountOrLicense(forceUiSpinner = true) },
                                onSignOut = { cloudViewModel.signOut() }
                            )
                        }

                        is CloudUiState.SuperAdmin -> {
                            SuperAdminScreen(
                                state = cs,
                                isBusy = cloudBusy,
                                statusMessage = cloudMsg,
                                cloudViewModel = cloudViewModel
                            )
                        }

                        is CloudUiState.GymBlocked -> {
                            LicenseBlockedScreen(
                                state = cs,
                                isBusy = cloudBusy,
                                statusMessage = cloudMsg,
                                onExportBackup = { cloudViewModel.exportBackupFileForPrompt() },
                                onRetryCheck = { cloudViewModel.refreshAccountOrLicense(forceUiSpinner = true) },
                                onSignOut = { cloudViewModel.signOut() }
                            )
                        }

                        is CloudUiState.GymReady -> {
                            when {
                                cs.pendingSwitchGymName != null -> {
                                    SwitchGymDialog(
                                        gymName = cs.pendingSwitchGymName,
                                        onExportBackupFirst = {
                                            uiScope.launch {
                                                val file = cloudViewModel.exportBackupFileForPrompt()
                                                val appTitle = localizedCtx.getString(R.string.app_name)
                                                ReceiptGenerator.shareFile(localizedCtx, file, "application/octet-stream", "$appTitle Backup")
                                            }
                                        },
                                        onResetAndSwitch = { cloudViewModel.resetLocalDataAndAttachCurrentGym() },
                                        onSignOut = { cloudViewModel.signOut() }
                                    )
                                }

                                cs.pendingAttachGymName != null -> {
                                    AttachLocalDataDialog(
                                        gymName = cs.pendingAttachGymName,
                                        onConfirmAttach = { cloudViewModel.confirmAttachExistingLocalData() },
                                        onExportAndStartFresh = {
                                            uiScope.launch {
                                                val file = cloudViewModel.exportBackupFileForPrompt()
                                                val appTitle = localizedCtx.getString(R.string.app_name)
                                                ReceiptGenerator.shareFile(localizedCtx, file, "application/octet-stream", "$appTitle Backup")
                                                cloudViewModel.resetLocalDataAndAttachCurrentGym()
                                            }
                                        },
                                        onSignOut = { cloudViewModel.signOut() }
                                    )
                                }

                                isLocked -> {
                                    PinLockScreen(
                                        settings = settings,
                                        onVerifyPin = { pin -> viewModel.unlockWithPin(pin) },
                                        onBiometricSuccess = { viewModel.unlockViaBiometric() }
                                    )
                                }

                                else -> {
                                    LaunchedEffect(cs.gymId) {
                                        cloudViewModel.checkAppUpdateInBackgroundIfDue()
                                    }
                                    Column(modifier = Modifier.fillMaxSize()) {
                                        if (cs.license.status == LicenseStatus.GRACE_PERIOD) {
                                            GracePeriodBanner(graceDaysRemaining = cs.license.graceDaysRemaining)
                                        }
                                        GymBookRoot(
                                            viewModel = viewModel,
                                            cloudViewModel = cloudViewModel,
                                            cloudSession = cs,
                                            updateNotice = updateNotice,
                                            onOpenUpdateUrl = { url ->
                                                if (!AppUpdateEvaluator.openHttpsUpdateUrl(localizedCtx, url)) {
                                                    Toast.makeText(
                                                        localizedCtx,
                                                        localizedCtx.getString(R.string.update_browser_missing),
                                                        Toast.LENGTH_SHORT
                                                    ).show()
                                                }
                                            },
                                            onRefreshSubscription = { cloudViewModel.refreshAccountOrLicense(forceUiSpinner = true) },
                                            onSignOut = { cloudViewModel.signOut() },
                                            initialNavTarget = initialNavTarget
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onStop() {
        super.onStop()
        backgroundTimestamp = System.currentTimeMillis()
        onStopSyncRequested?.invoke()
    }

    override fun onStart() {
        super.onStart()
        val app = application as? GymBookApp ?: return
        onStartSyncRequested?.invoke()
        if (backgroundTimestamp > 0L) {
            val elapsedMs = System.currentTimeMillis() - backgroundTimestamp
            lifecycleScope.launch {
                val sec = app.container.preferences.getSnapshot().security
                if ((sec.pinEnabled || sec.staffPinEnabled) && sec.autoLockMinutes >= 0) {
                    val thresholdMs = sec.autoLockMinutes * 60_000L
                    if (elapsedMs >= thresholdMs) {
                        onAutoLockRequested?.invoke()
                    }
                }
            }
        }
    }

    private var onAutoLockRequested: (() -> Unit)? = null
    private var onStartSyncRequested: (() -> Unit)? = null
    private var onStopSyncRequested: (() -> Unit)? = null
}

@Composable
private fun GymBookRoot(
    viewModel: MainViewModel,
    cloudViewModel: CloudAuthViewModel,
    cloudSession: CloudUiState.GymReady?,
    updateNotice: AppUpdateNotice?,
    onOpenUpdateUrl: (String) -> Unit,
    onRefreshSubscription: () -> Unit,
    onSignOut: () -> Unit,
    initialNavTarget: String?
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val plans by viewModel.plans.collectAsStateWithLifecycle()
    val syncState by cloudViewModel.syncState.collectAsStateWithLifecycle()
    val onboardingSyncAction by cloudViewModel.onboardingSyncAction.collectAsStateWithLifecycle()

    if (onboardingSyncAction == OnboardingSyncAction.PROMPT_UPLOAD_LOCAL_TO_CLOUD) {
        UploadLocalDataDialog(
            syncState = syncState,
            onUploadNow = { cloudViewModel.startUploadLocalToCloud() },
            onNotNow = { cloudViewModel.dismissUploadPrompt() }
        )
    }

    if (onboardingSyncAction == OnboardingSyncAction.AUTO_RESTORE_FROM_CLOUD || syncState.isRestoringInitial) {
        CloudRestoreProgressDialog(syncState = syncState)
    }

    val businessType = remember(settings.businessType, cloudSession?.businessType) {
        BusinessType.fromKeyOrNull(settings.businessType) ?: cloudSession?.businessType
    }

    val shellReady = businessType != null && settings.setupCompleted
    if (updateNotice is AppUpdateNotice.Force || (updateNotice is AppUpdateNotice.Optional && shellReady)) {
        InAppUpdateNoticeDialog(
            notice = updateNotice,
            onUpdateClick = onOpenUpdateUrl,
            onLaterClick = { cloudViewModel.dismissOptionalUpdateNotice(snoozeFor24Hours = true) },
            onOpenBackupClick = { cloudViewModel.openBackupFromUpdateNotice() },
            showBackupShortcut = shellReady
        )
    }

    if (businessType == null) {
        BusinessTypeSelectionScreen(
            isHindi = settings.language == AppLanguage.HINDI,
            onSelectType = { type ->
                viewModel.setBusinessType(type)
                cloudViewModel.setSelectedBusinessType(type)
            },
            onSignOut = onSignOut
        )
        return
    }

    if (!settings.setupCompleted) {
        SetupWizardScreen(
            settings = settings,
            plans = plans,
            viewModel = viewModel,
            onOwnerProfileSaved = { name, address, phone, gstNumber, drugLicenceNo, gstEnabled ->
                cloudViewModel.pushOwnerBusinessProfileToCloud(
                    name = name,
                    address = address,
                    phone = phone,
                    gstNumber = gstNumber,
                    drugLicenceNo = drugLicenceNo,
                    gstEnabled = gstEnabled
                )
            },
            onCompleted = {}
        )
        return
    }

    val profile = remember(
        businessType,
        cloudSession?.gymId,
        cloudSession?.gymName,
        settings.profile.name,
        settings.features
    ) {
        val enabledSet = OptionalModule.entries
            .filter { ModuleRegistry.isModuleAllowed(businessType, it) && settings.features.isEnabled(it) }
            .map { it.key }
            .toSet()
        BusinessConfig.buildProfile(
            type = businessType,
            businessId = cloudSession?.gymId.orEmpty(),
            name = settings.profile.name.ifBlank { cloudSession?.gymName.orEmpty() },
            enabledModules = enabledSet
        )
    }

    CompositionLocalProvider(LocalBusinessProfile provides profile) {
        when (businessType) {
            BusinessType.GYM -> GymShellScaffold(
                viewModel = viewModel,
                cloudViewModel = cloudViewModel,
                cloudSession = cloudSession,
                onRefreshSubscription = onRefreshSubscription,
                onSignOut = onSignOut,
                initialNavTarget = initialNavTarget
            )

            BusinessType.TUITION -> TuitionShellScaffold(
                viewModel = viewModel,
                cloudViewModel = cloudViewModel,
                cloudSession = cloudSession,
                onRefreshSubscription = onRefreshSubscription,
                onSignOut = onSignOut,
                initialNavTarget = initialNavTarget
            )

            BusinessType.PHARMACY,
            BusinessType.GROCERY,
            BusinessType.ELECTRONICS -> ShopShellScaffold(
                businessType = businessType,
                viewModel = viewModel,
                cloudViewModel = cloudViewModel,
                cloudSession = cloudSession,
                onRefreshSubscription = onRefreshSubscription,
                onSignOut = onSignOut,
                initialNavTarget = initialNavTarget
            )
        }
    }
}
