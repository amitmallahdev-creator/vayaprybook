package com.example.ui.viewmodel

import android.app.Application
import android.content.Context
import androidx.credentials.CredentialManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.GymBookApp
import com.example.core.config.BusinessType
import com.example.core.util.AppLanguage
import com.example.data.datastore.CloudSessionCache
import com.example.data.remote.AccessRequestDoc
import com.example.data.remote.AccountResolution
import com.example.data.remote.AppConfigDoc
import com.example.data.remote.AppConfigFetchOutcome
import com.example.data.remote.AppUpdateEvaluator
import com.example.data.remote.AppUpdateNotice
import com.example.data.remote.CloudSyncRepository
import com.example.data.remote.CloudUsageSummary
import com.example.data.remote.FirebaseAuthHelper
import com.example.data.remote.FirebaseAuthHelper.authStateFlow
import com.example.data.remote.GymCloudAuthRepository
import com.example.data.remote.GymDoc
import com.example.data.remote.LicenseEvaluation
import com.example.data.remote.LicenseStatus
import com.example.data.remote.ManualUpdateCheckStatus
import com.example.data.remote.OnboardingSyncAction
import com.example.data.remote.SyncUiState
import com.example.data.remote.friendlyCloudErrorMessage
import com.example.data.remote.normalizeEmail
import com.example.data.remote.normalizeReferralCode
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File

sealed interface CloudUiState {
    data object Initializing : CloudUiState
    data object SignedOut : CloudUiState
    data class Resolving(val email: String) : CloudUiState
    data class SuperAdmin(
        val email: String,
        val config: AppConfigDoc?,
        val gyms: List<GymDoc>,
        val pendingRequestsCount: Int,
        val accessRequests: List<AccessRequestDoc> = emptyList(),
        val referralCodeGymNames: Map<String, String> = emptyMap(),
        val isRefreshingRequests: Boolean = false
    ) : CloudUiState
    data class Unauthorized(
        val uid: String,
        val email: String,
        val existingRequest: AccessRequestDoc?,
        val config: AppConfigDoc?,
        val selectedBusinessType: BusinessType? = null
    ) : CloudUiState
    data class GymBlocked(
        val email: String,
        val role: String,
        val gymId: String,
        val gymName: String,
        val businessType: BusinessType,
        val paidUntilMillis: Long,
        val licenseStatus: LicenseStatus,
        val supportWhatsApp: String
    ) : CloudUiState
    data class GymReady(
        val email: String,
        val role: String,
        val gymId: String,
        val gymName: String,
        val gymStatus: String,
        val businessType: BusinessType,
        val paidUntilMillis: Long,
        val plan: String,
        val referralCode: String,
        val license: LicenseEvaluation,
        val supportWhatsApp: String,
        val pendingAttachGymName: String? = null,
        val pendingSwitchGymName: String? = null
    ) : CloudUiState
    data class ErrorRetry(
        val email: String,
        val message: String
    ) : CloudUiState
}

data class ApprovedGymNotification(
    val gymName: String,
    val ownerName: String,
    val phone: String,
    val ownerEmail: String,
    val gymId: String
)

class CloudAuthViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as GymBookApp
    private val prefs = app.container.preferences
    private val backupManager = app.container.backupManager
    private val repo = app.container.repository

    private val auth: FirebaseAuth? by lazy {
        runCatching {
            if (FirebaseApp.getApps(app).isEmpty()) {
                FirebaseApp.initializeApp(app)
            }
            Firebase.auth
        }.getOrNull()
    }

    private val cloudRepo: GymCloudAuthRepository by lazy { app.container.cloudAuthRepo }
    val cloudSyncRepo: CloudSyncRepository by lazy { app.container.cloudSyncRepository }
    private val credentialManager: CredentialManager by lazy { CredentialManager.create(app) }

    private val _uiState = MutableStateFlow<CloudUiState>(CloudUiState.Initializing)
    val uiState: StateFlow<CloudUiState> = _uiState.asStateFlow()

    val syncState: StateFlow<SyncUiState> = cloudSyncRepo.uiState

    private val _selectedBusinessType = MutableStateFlow<BusinessType?>(null)
    val selectedBusinessType: StateFlow<BusinessType?> = _selectedBusinessType.asStateFlow()

    private val _onboardingSyncAction = MutableStateFlow(OnboardingSyncAction.NONE)
    val onboardingSyncAction: StateFlow<OnboardingSyncAction> = _onboardingSyncAction.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _approvedNotification = MutableStateFlow<ApprovedGymNotification?>(null)
    val approvedNotification: StateFlow<ApprovedGymNotification?> = _approvedNotification.asStateFlow()

    private val _updateNotice = MutableStateFlow<AppUpdateNotice?>(null)
    val updateNotice: StateFlow<AppUpdateNotice?> = _updateNotice.asStateFlow()

    private val _manualUpdateCheckStatus = MutableStateFlow<ManualUpdateCheckStatus>(ManualUpdateCheckStatus.Idle)
    val manualUpdateCheckStatus: StateFlow<ManualUpdateCheckStatus> = _manualUpdateCheckStatus.asStateFlow()

    private val _openBackupEventId = MutableStateFlow(0L)
    val openBackupEventId: StateFlow<Long> = _openBackupEventId.asStateFlow()

    private var autoSignInAttempted = false
    private var manuallySignedOut = false
    private var gymsObserverJob: Job? = null
    private var requestsObserverJob: Job? = null
    private var resolveJob: Job? = null
    private var updateCheckJob: Job? = null
    private var lastInSessionUpdateAttemptMs: Long = 0L
    private var onboardingSyncEvaluatedForGymId: String? = null

    init {
        val firebaseAuth = auth
        if (firebaseAuth == null) {
            _uiState.value = CloudUiState.SignedOut
        } else {
            viewModelScope.launch {
                firebaseAuth.authStateFlow().collect { user ->
                    gymsObserverJob?.cancel()
                    requestsObserverJob?.cancel()
                    resolveJob?.cancel()
                    updateCheckJob?.cancel()
                    if (user == null) {
                        _updateNotice.value = null
                        _manualUpdateCheckStatus.value = ManualUpdateCheckStatus.Idle
                        _uiState.value = CloudUiState.SignedOut
                        if (!autoSignInAttempted && !manuallySignedOut) {
                            autoSignInAttempted = true
                            launch {
                                runCatching { FirebaseAuthHelper.attemptAutoSignIn(app, credentialManager) }
                            }
                        }
                    } else {
                        val email = normalizeEmail(user.email)
                        resolveJob = launch { handleSignedInUser(email) }
                    }
                }
            }
        }
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    fun clearApprovedNotification() {
        _approvedNotification.value = null
    }

    fun setSelectedBusinessType(type: BusinessType) {
        _selectedBusinessType.value = type
        val current = _uiState.value
        if (current is CloudUiState.Unauthorized) {
            _uiState.value = current.copy(selectedBusinessType = type)
        }
        viewModelScope.launch { prefs.setBusinessType(type.key) }
    }

    private suspend fun isHindiLang(): Boolean =
        runCatching { prefs.getSnapshot().language == AppLanguage.HINDI }.getOrDefault(false)

    fun signInWithGoogle(activityContext: Context) {
        if (_isBusy.value) return
        manuallySignedOut = false
        viewModelScope.launch {
            _isBusy.value = true
            _statusMessage.value = null
            try {
                when (val result = FirebaseAuthHelper.signInInteractive(activityContext, credentialManager)) {
                    FirebaseAuthHelper.GoogleSignInResult.Success -> Unit // authStateFlow triggers handleSignedInUser
                    FirebaseAuthHelper.GoogleSignInResult.Cancelled -> Unit
                    is FirebaseAuthHelper.GoogleSignInResult.Error -> {
                        _statusMessage.value = result.message
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _statusMessage.value = e.localizedMessage ?: "Sign-in failed"
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun signOut() {
        viewModelScope.launch {
            _isBusy.value = true
            manuallySignedOut = true
            gymsObserverJob?.cancel()
            requestsObserverJob?.cancel()
            resolveJob?.cancel()
            updateCheckJob?.cancel()
            onboardingSyncEvaluatedForGymId = null
            _onboardingSyncAction.value = OnboardingSyncAction.NONE
            _updateNotice.value = null
            _manualUpdateCheckStatus.value = ManualUpdateCheckStatus.Idle
            cloudSyncRepo.detachListeners()
            try {
                // Logout never deletes local Room data or attachedGymId
                prefs.clearAuthSessionOnlyKeepLocalData()
                FirebaseAuthHelper.signOut(credentialManager)
                _uiState.value = CloudUiState.SignedOut
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun refreshAccountOrLicense(forceUiSpinner: Boolean = true) {
        val user = auth?.currentUser ?: return
        val email = normalizeEmail(user.email)
        resolveJob?.cancel()
        resolveJob = viewModelScope.launch {
            if (forceUiSpinner) _isBusy.value = true
            try {
                val resolved = withTimeoutOrNull(CLOUD_TIMEOUT_MS) {
                    cloudRepo.resolveCurrentAccount()
                }
                if (resolved != null) {
                    applyOnlineResolution(resolved)
                } else {
                    val cache = prefs.getCloudSessionSnapshot()
                    if (cache.cachedEmail == email && cache.cachedRole in listOf("owner", "staff")) {
                        emitFromCache(cache)
                        _statusMessage.value = "Could not reach server. Using offline cache."
                    } else if (_uiState.value is CloudUiState.Resolving || _uiState.value is CloudUiState.ErrorRetry) {
                        _uiState.value = CloudUiState.ErrorRetry(
                            email = email,
                            message = "Connection timed out. Please check your internet and try again."
                        )
                    } else {
                        _statusMessage.value = "Connection timed out. Please try again."
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val friendly = friendlyCloudErrorMessage(e, isHindiLang())
                if (_uiState.value is CloudUiState.Resolving || _uiState.value is CloudUiState.ErrorRetry) {
                    _uiState.value = CloudUiState.ErrorRetry(email = email, message = friendly)
                } else {
                    _statusMessage.value = friendly
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    private suspend fun handleSignedInUser(email: String) {
        val cache = prefs.getCloudSessionSnapshot()
        if (cache.cachedEmail == email && cache.cachedRole == "super_admin") {
            _uiState.value = CloudUiState.SuperAdmin(
                email = email,
                config = AppConfigDoc(supportWhatsApp = cache.supportWhatsApp),
                gyms = emptyList(),
                pendingRequestsCount = 0
            )
            startSuperAdminObservers(email)
            backgroundVerifyAccount(cache)
            return
        }

        if (cache.cachedEmail == email &&
            (cache.cachedRole == "owner" || cache.cachedRole == "staff") &&
            cache.cachedGymId.isNotBlank()
        ) {
            emitFromCache(cache)
            val ageMs = System.currentTimeMillis() - cache.lastLicenseCheckMillis
            val cachedEval = GymCloudAuthRepository.evaluateLicense(
                status = cache.cachedGymStatus,
                paidUntilMillis = cache.cachedPaidUntilMillis,
                lastLicenseCheckMillis = cache.lastLicenseCheckMillis
            )
            if (cache.lastLicenseCheckMillis == 0L || ageMs >= ONE_DAY_MS || cachedEval.status != LicenseStatus.VALID) {
                backgroundVerifyAccount(cache)
            }
            return
        }

        // Fresh login or switched account -> resolve online with timeout
        _uiState.value = CloudUiState.Resolving(email)
        try {
            val resolved = withTimeoutOrNull(CLOUD_TIMEOUT_MS) {
                cloudRepo.resolveCurrentAccount()
            }
            if (resolved != null) {
                applyOnlineResolution(resolved)
            } else {
                _uiState.value = CloudUiState.ErrorRetry(
                    email = email,
                    message = "Unable to connect right now. Check your internet and tap Retry."
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _uiState.value = CloudUiState.ErrorRetry(
                email = email,
                message = friendlyCloudErrorMessage(e, isHindiLang())
            )
        }
    }

    private suspend fun backgroundVerifyAccount(previousCache: CloudSessionCache) {
        try {
            val resolved = withTimeoutOrNull(BACKGROUND_TIMEOUT_MS) {
                cloudRepo.resolveCurrentAccount()
            } ?: return
            // Only update if same signed-in user
            if (normalizeEmail(auth?.currentUser?.email) == previousCache.cachedEmail) {
                applyOnlineResolution(resolved)
            }
        } catch (_: CancellationException) {
        } catch (_: Exception) {
            // Keep offline cache silently on transient network failures
        }
    }

    private suspend fun applyOnlineResolution(resolved: AccountResolution) {
        when (resolved) {
            is AccountResolution.SuperAdmin -> {
                val existingCache = prefs.getCloudSessionSnapshot()
                prefs.saveCloudSession(
                    existingCache.copy(
                        cachedEmail = resolved.email,
                        cachedRole = "super_admin",
                        cachedGymId = "",
                        cachedGymName = "",
                        cachedGymStatus = "active",
                        cachedPaidUntilMillis = 0L,
                        cachedPlan = "",
                        cachedReferralCode = "",
                        lastLicenseCheckMillis = System.currentTimeMillis(),
                        supportWhatsApp = resolved.config?.supportWhatsApp ?: existingCache.supportWhatsApp
                    )
                )
                val prevAdmin = _uiState.value as? CloudUiState.SuperAdmin
                val pendingCount = runCatching {
                    withTimeoutOrNull(BACKGROUND_TIMEOUT_MS) { cloudRepo.getPendingAccessRequestsCount() }
                }.getOrNull() ?: prevAdmin?.pendingRequestsCount ?: 0
                _uiState.value = CloudUiState.SuperAdmin(
                    email = resolved.email,
                    config = resolved.config,
                    gyms = prevAdmin?.gyms ?: emptyList(),
                    pendingRequestsCount = pendingCount,
                    accessRequests = prevAdmin?.accessRequests ?: emptyList(),
                    referralCodeGymNames = prevAdmin?.referralCodeGymNames ?: emptyMap()
                )
                startSuperAdminObservers(resolved.email)
            }

            is AccountResolution.GymAuthorized -> {
                gymsObserverJob?.cancel()
                requestsObserverJob?.cancel()
                val existingCache = prefs.getCloudSessionSnapshot()
                val now = System.currentTimeMillis()
                val paidUntilMillis = resolved.gym.paidUntil?.toDate()?.time ?: 0L
                val supportWa = resolved.config?.supportWhatsApp?.takeIf { it.isNotBlank() }
                    ?: existingCache.supportWhatsApp
                val resolvedType = BusinessType.legacyCloudDocFallback(resolved.gym.businessType)
                val autoApprove = resolved.config?.autoApprove ?: existingCache.cachedAutoApprove

                val updatedCache = CloudSessionCache(
                    attachedGymId = existingCache.attachedGymId,
                    cachedEmail = resolved.email,
                    cachedRole = resolved.gymUser.role,
                    cachedGymId = resolved.gym.id,
                    cachedGymName = resolved.gym.name,
                    cachedGymStatus = resolved.gym.status,
                    cachedBusinessType = resolvedType.key,
                    cachedPaidUntilMillis = paidUntilMillis,
                    cachedPlan = resolved.gym.plan,
                    cachedReferralCode = resolved.gym.referralCode,
                    lastLicenseCheckMillis = now,
                    supportWhatsApp = supportWa,
                    cachedAutoApprove = autoApprove
                )
                prefs.saveCloudSession(updatedCache)
                prefs.setBusinessType(resolvedType.key)
                _selectedBusinessType.value = resolvedType
                syncGymProfileFromCloudDocIfLocalBlank(resolved.gym, resolvedType)
                emitFromCache(updatedCache)
            }

            is AccountResolution.Unauthorized -> {
                gymsObserverJob?.cancel()
                requestsObserverJob?.cancel()
                cloudSyncRepo.detachListeners()
                val existingCache = prefs.getCloudSessionSnapshot()
                val supportWa = resolved.config?.supportWhatsApp?.takeIf { it.isNotBlank() }
                    ?: existingCache.supportWhatsApp
                val autoApprove = resolved.config?.autoApprove ?: existingCache.cachedAutoApprove
                if (supportWa.isNotBlank()) {
                    prefs.updateSupportWhatsApp(supportWa)
                }
                prefs.setAutoApproveCache(autoApprove)

                val chosenType = _selectedBusinessType.value
                    ?: BusinessType.fromKeyOrNull(prefs.getSnapshot().businessType)
                if (resolved.existingRequest == null && autoApprove && chosenType != null) {
                    val trialDays = (resolved.config?.trialDays ?: 14L).coerceIn(1L, 14L)
                    val selfCreated = runCatching {
                        withTimeoutOrNull(CLOUD_TIMEOUT_MS) {
                            cloudRepo.selfSignUpCreateBusiness(
                                businessType = chosenType,
                                defaultBusinessName = chosenType.titleEn,
                                trialDays = trialDays
                            )
                        }
                    }.getOrNull()

                    if (selfCreated != null) {
                        applyBusinessTypeDefaultsIfNew(chosenType, selfCreated.name)
                        val authorized = AccountResolution.GymAuthorized(
                            email = resolved.email,
                            gymUser = com.example.data.remote.GymUserDoc(
                                email = resolved.email,
                                gymId = selfCreated.id,
                                role = "owner"
                            ),
                            gym = selfCreated,
                            config = resolved.config
                        )
                        applyOnlineResolution(authorized)
                        return
                    }
                }

                _updateNotice.value = null
                _uiState.value = CloudUiState.Unauthorized(
                    uid = resolved.uid,
                    email = resolved.email,
                    existingRequest = resolved.existingRequest,
                    config = resolved.config ?: AppConfigDoc(supportWhatsApp = supportWa, autoApprove = autoApprove),
                    selectedBusinessType = chosenType
                )
            }
        }
    }

    fun completeSelfSignUpWithBusinessType(businessType: BusinessType) {
        val current = _uiState.value as? CloudUiState.Unauthorized ?: return
        if (_isBusy.value) return
        setSelectedBusinessType(businessType)
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val trialDays = (current.config?.trialDays ?: 14L).coerceIn(1L, 14L)
                val selfCreated = withTimeoutOrNull(CLOUD_TIMEOUT_MS) {
                    cloudRepo.selfSignUpCreateBusiness(
                        businessType = businessType,
                        defaultBusinessName = businessType.titleEn,
                        trialDays = trialDays
                    )
                } ?: error("Timed out creating account")

                applyBusinessTypeDefaultsIfNew(businessType, selfCreated.name)
                val authorized = AccountResolution.GymAuthorized(
                    email = current.email,
                    gymUser = com.example.data.remote.GymUserDoc(
                        email = current.email,
                        gymId = selfCreated.id,
                        role = "owner"
                    ),
                    gym = selfCreated,
                    config = current.config
                )
                applyOnlineResolution(authorized)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _statusMessage.value = friendlyCloudErrorMessage(e, isHindiLang())
            } finally {
                _isBusy.value = false
            }
        }
    }

    private suspend fun syncGymProfileFromCloudDocIfLocalBlank(gym: GymDoc, businessType: BusinessType) {
        val local = prefs.getSnapshot()
        if (!local.setupCompleted && (gym.address.isNotBlank() || gym.phone.isNotBlank() || gym.gstNumber.isNotBlank())) {
            prefs.updateProfile(
                local.profile.copy(
                    name = gym.name.ifBlank { local.profile.name },
                    address = gym.address.ifBlank { local.profile.address },
                    phone = gym.phone.ifBlank { local.profile.phone },
                    gstNumber = gym.gstNumber.ifBlank { local.profile.gstNumber },
                    drugLicenceNo = gym.drugLicenceNo.ifBlank { local.profile.drugLicenceNo },
                    openingHours = local.profile.openingHours.ifBlank { businessType.defaultOpeningHours }
                ),
                notifyCloudSync = false
            )
            if (gym.gstEnabled) {
                prefs.updatePaymentSettings(
                    local.payment.copy(
                        gstEnabled = true,
                        receiptPrefix = businessType.defaultReceiptPrefix
                    ),
                    notifyCloudSync = false
                )
            }
        }
    }

    private suspend fun applyBusinessTypeDefaultsIfNew(businessType: BusinessType, defaultName: String) {
        val local = prefs.getSnapshot()
        if (!local.setupCompleted) {
            prefs.setBusinessType(businessType.key)
            prefs.updateProfile(
                local.profile.copy(
                    name = defaultName,
                    openingHours = businessType.defaultOpeningHours
                ),
                notifyCloudSync = false
            )
            prefs.updatePaymentSettings(
                local.payment.copy(
                    receiptPrefix = businessType.defaultReceiptPrefix
                ),
                notifyCloudSync = false
            )
        }
    }

    private suspend fun emitFromCache(cache: CloudSessionCache) {
        val eval = GymCloudAuthRepository.evaluateLicense(
            status = cache.cachedGymStatus,
            paidUntilMillis = cache.cachedPaidUntilMillis,
            lastLicenseCheckMillis = cache.lastLicenseCheckMillis
        )
        val hasLocal = backupManager.hasLocalUserData()
        val businessType = BusinessType.fromKeyOrNull(cache.cachedBusinessType)
        if (businessType == null) {
            _uiState.value = CloudUiState.Resolving(cache.cachedEmail)
            backgroundVerifyAccount(cache)
            return
        }

        var attachPromptGym: String? = null
        var switchPromptGym: String? = null

        when {
            cache.attachedGymId == null && cache.cachedRole == "owner" && hasLocal -> {
                attachPromptGym = cache.cachedGymName
            }
            cache.attachedGymId == null -> {
                prefs.setAttachedGymId(cache.cachedGymId)
            }
            cache.attachedGymId != cache.cachedGymId -> {
                if (hasLocal) {
                    switchPromptGym = cache.cachedGymName
                } else {
                    prefs.setAttachedGymId(cache.cachedGymId)
                }
            }
        }

        val blocked = eval.status == LicenseStatus.SUSPENDED ||
            eval.status == LicenseStatus.EXPIRED ||
            eval.status == LicenseStatus.OFFLINE_VERIFY_REQUIRED

        if (blocked && switchPromptGym == null && attachPromptGym == null) {
            cloudSyncRepo.detachListeners()
            _updateNotice.value = null
            _uiState.value = CloudUiState.GymBlocked(
                email = cache.cachedEmail,
                role = cache.cachedRole,
                gymId = cache.cachedGymId,
                gymName = cache.cachedGymName,
                businessType = businessType,
                paidUntilMillis = cache.cachedPaidUntilMillis,
                licenseStatus = eval.status,
                supportWhatsApp = cache.supportWhatsApp
            )
        } else {
            _uiState.value = CloudUiState.GymReady(
                email = cache.cachedEmail,
                role = cache.cachedRole,
                gymId = cache.cachedGymId,
                gymName = cache.cachedGymName,
                gymStatus = cache.cachedGymStatus,
                businessType = businessType,
                paidUntilMillis = cache.cachedPaidUntilMillis,
                plan = cache.cachedPlan,
                referralCode = cache.cachedReferralCode,
                license = eval,
                supportWhatsApp = cache.supportWhatsApp,
                pendingAttachGymName = attachPromptGym,
                pendingSwitchGymName = switchPromptGym
            )
            if (attachPromptGym == null && switchPromptGym == null) {
                triggerOnboardingSyncIfNeeded(cache.cachedGymId)
            }
        }
    }

    private fun triggerOnboardingSyncIfNeeded(gymId: String) {
        if (onboardingSyncEvaluatedForGymId == gymId) return
        onboardingSyncEvaluatedForGymId = gymId
        viewModelScope.launch {
            val action = cloudSyncRepo.evaluateOnboardingSyncAction()
            when (action) {
                OnboardingSyncAction.PROMPT_UPLOAD_LOCAL_TO_CLOUD -> {
                    _onboardingSyncAction.value = OnboardingSyncAction.PROMPT_UPLOAD_LOCAL_TO_CLOUD
                }
                OnboardingSyncAction.AUTO_RESTORE_FROM_CLOUD -> {
                    _onboardingSyncAction.value = OnboardingSyncAction.AUTO_RESTORE_FROM_CLOUD
                    cloudSyncRepo.restoreFromCloudPaginated(resetCursorsFirst = false)
                    _onboardingSyncAction.value = OnboardingSyncAction.NONE
                    cloudSyncRepo.attachForegroundListeners()
                }
                OnboardingSyncAction.NONE -> {
                    _onboardingSyncAction.value = OnboardingSyncAction.NONE
                    cloudSyncRepo.syncNow()
                    cloudSyncRepo.attachForegroundListeners()
                }
            }
        }
    }

    fun startUploadLocalToCloud() {
        viewModelScope.launch {
            _onboardingSyncAction.value = OnboardingSyncAction.NONE
            val res = cloudSyncRepo.uploadLocalDataToCloud()
            if (res.isSuccess) {
                cloudSyncRepo.attachForegroundListeners()
            } else {
                _statusMessage.value = res.exceptionOrNull()?.localizedMessage ?: "Upload failed; will retry in background."
            }
        }
    }

    fun dismissUploadPrompt() {
        _onboardingSyncAction.value = OnboardingSyncAction.NONE
        viewModelScope.launch {
            cloudSyncRepo.attachForegroundListeners()
        }
    }

    fun attachSyncListenersIfReady() {
        if (_uiState.value is CloudUiState.GymReady) {
            val ready = _uiState.value as CloudUiState.GymReady
            if (ready.pendingAttachGymName == null && ready.pendingSwitchGymName == null) {
                cloudSyncRepo.attachForegroundListeners()
                viewModelScope.launch { cloudSyncRepo.syncNow() }
                checkAppUpdateInBackgroundIfDue()
            }
        }
    }

    fun checkAppUpdateInBackgroundIfDue() {
        val ready = _uiState.value as? CloudUiState.GymReady ?: return
        if (ready.pendingAttachGymName != null || ready.pendingSwitchGymName != null) return
        if (updateCheckJob?.isActive == true) return
        val now = System.currentTimeMillis()
        if (now - lastInSessionUpdateAttemptMs in 0L until UPDATE_IN_SESSION_COOLDOWN_MS) return

        updateCheckJob = viewModelScope.launch {
            try {
                val lastCheck = prefs.getLastUpdateCheckMillis()
                if (!AppUpdateEvaluator.shouldRunBackgroundCheck(lastCheck, now)) return@launch
                lastInSessionUpdateAttemptMs = now

                val outcome = withTimeoutOrNull(UPDATE_BACKGROUND_TIMEOUT_MS) {
                    cloudRepo.fetchAppConfigForUpdateCheck()
                }
                if (outcome is AppConfigFetchOutcome.Success) {
                    prefs.setLastUpdateCheckMillis(now)
                    if (_uiState.value !is CloudUiState.GymReady) return@launch
                    val dismissedAt = prefs.getUpdateDismissedAtMillis()
                    val notice = AppUpdateEvaluator.evaluate(
                        config = outcome.config,
                        installedVersionCode = BuildConfig.VERSION_CODE,
                        isHindi = isHindiLang(),
                        lastDismissedAtMillis = dismissedAt,
                        nowMillis = now,
                        bypassSnooze = false
                    )
                    if (notice != null) {
                        _updateNotice.value = notice
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Never block UI or surface errors on background update checks
            }
        }
    }

    fun checkForUpdatesNow() {
        if (_manualUpdateCheckStatus.value == ManualUpdateCheckStatus.Checking) return
        updateCheckJob?.cancel()
        updateCheckJob = viewModelScope.launch {
            _manualUpdateCheckStatus.value = ManualUpdateCheckStatus.Checking
            try {
                val now = System.currentTimeMillis()
                val outcome = withTimeoutOrNull(UPDATE_MANUAL_TIMEOUT_MS) {
                    cloudRepo.fetchAppConfigForUpdateCheck()
                }
                when (outcome) {
                    is AppConfigFetchOutcome.Success -> {
                        prefs.setLastUpdateCheckMillis(now)
                        val dismissedAt = prefs.getUpdateDismissedAtMillis()
                        val notice = AppUpdateEvaluator.evaluate(
                            config = outcome.config,
                            installedVersionCode = BuildConfig.VERSION_CODE,
                            isHindi = isHindiLang(),
                            lastDismissedAtMillis = dismissedAt,
                            nowMillis = now,
                            bypassSnooze = true
                        )
                        if (notice != null) {
                            _updateNotice.value = notice
                            _manualUpdateCheckStatus.value = ManualUpdateCheckStatus.UpdateAvailable(notice.versionName)
                        } else {
                            _updateNotice.value = null
                            _manualUpdateCheckStatus.value = ManualUpdateCheckStatus.UpToDate
                        }
                    }
                    is AppConfigFetchOutcome.Failure, null -> {
                        _manualUpdateCheckStatus.value = ManualUpdateCheckStatus.OfflineOrError
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _manualUpdateCheckStatus.value = ManualUpdateCheckStatus.OfflineOrError
            }
        }
    }

    fun dismissOptionalUpdateNotice(snoozeFor24Hours: Boolean = true) {
        if (_updateNotice.value is AppUpdateNotice.Force) return
        _updateNotice.value = null
        if (snoozeFor24Hours) {
            viewModelScope.launch {
                prefs.setUpdateDismissedAtMillis(System.currentTimeMillis())
            }
        }
    }

    fun openBackupFromUpdateNotice() {
        if (_updateNotice.value is AppUpdateNotice.Force) return
        _updateNotice.value = null
        _openBackupEventId.value = _openBackupEventId.value + 1L
    }

    fun consumeOpenBackupEvent() {
        _openBackupEventId.value = 0L
    }

    fun clearManualUpdateCheckStatus() {
        _manualUpdateCheckStatus.value = ManualUpdateCheckStatus.Idle
    }

    fun detachSyncListeners() {
        cloudSyncRepo.detachListeners()
    }

    fun syncNow() {
        viewModelScope.launch { cloudSyncRepo.syncNow() }
    }

    fun retryFailedSync() {
        viewModelScope.launch { cloudSyncRepo.retryFailedOutbox() }
    }

    fun reDownloadFromCloud() {
        viewModelScope.launch {
            cloudSyncRepo.restoreFromCloudPaginated(resetCursorsFirst = true)
        }
    }

    suspend fun getCloudUsageSummary(): CloudUsageSummary = cloudSyncRepo.getCloudUsageSummary()

    fun deleteMyCloudData(onComplete: (Result<Int>) -> Unit) {
        viewModelScope.launch {
            val result = cloudSyncRepo.deleteMyCloudData()
            onComplete(result)
        }
    }

    fun clearSyncConflictNotice() = cloudSyncRepo.clearConflictNotice()
    fun clearRestoreCompletedMessage() = cloudSyncRepo.clearRestoreCompletedMessage()

    fun pushOwnerBusinessProfileToCloud(
        name: String,
        address: String,
        phone: String,
        gstNumber: String,
        drugLicenceNo: String,
        gstEnabled: Boolean
    ) {
        val ready = _uiState.value as? CloudUiState.GymReady ?: return
        if (ready.role != "owner") return
        viewModelScope.launch {
            cloudRepo.updateOwnerBusinessProfileOnCloud(
                gymId = ready.gymId,
                name = name,
                address = address,
                phone = phone,
                gstNumber = gstNumber,
                drugLicenceNo = drugLicenceNo,
                gstEnabled = gstEnabled
            )
            cloudSyncRepo.pushGymSettingsIfOwner()
        }
    }

    fun confirmAttachExistingLocalData() {
        val current = _uiState.value as? CloudUiState.GymReady ?: return
        viewModelScope.launch {
            app.container.database.retagLegacyRows(current.gymId)
            prefs.setAttachedGymId(current.gymId)
            if (!current.businessType.isShopBusiness) {
                repo.ensureDefaultPlansSeeded(current.gymId, current.businessType)
            }
            onboardingSyncEvaluatedForGymId = null
            emitFromCache(prefs.getCloudSessionSnapshot().copy(attachedGymId = current.gymId))
        }
    }

    suspend fun exportBackupFileForPrompt(): File {
        return backupManager.createBackupShareFile(password = null)
    }

    fun resetLocalDataAndAttachCurrentGym() {
        val current = _uiState.value as? CloudUiState.GymReady ?: return
        viewModelScope.launch {
            _isBusy.value = true
            try {
                backupManager.clearLocalDataForGymSwitch(current.gymId, current.businessType.key)
                com.example.notifications.NotificationHelper.cancelAllBusinessNotifications(app)
                if (!current.businessType.isShopBusiness) {
                    repo.ensureDefaultPlansSeeded(current.gymId, current.businessType)
                }
                onboardingSyncEvaluatedForGymId = null
                emitFromCache(prefs.getCloudSessionSnapshot().copy(attachedGymId = current.gymId))
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun submitAccessRequest(
        name: String,
        gymName: String,
        phone: String,
        city: String,
        referralCode: String,
        onSavedMessage: String,
        businessType: String = _selectedBusinessType.value?.key.orEmpty()
    ) {
        val current = _uiState.value as? CloudUiState.Unauthorized ?: return
        val resolvedType = BusinessType.fromKeyOrNull(businessType)
        if (resolvedType == null) {
            _statusMessage.value = "Please select a business type first."
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val updated = withTimeoutOrNull(CLOUD_TIMEOUT_MS) {
                    cloudRepo.submitOrUpdateAccessRequest(name, gymName, phone, city, referralCode, resolvedType.key)
                }
                if (updated != null) {
                    _uiState.value = current.copy(existingRequest = updated)
                    _statusMessage.value = onSavedMessage
                } else {
                    _statusMessage.value = "Request timed out. Please try again."
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _statusMessage.value = friendlyCloudErrorMessage(e, isHindiLang())
            } finally {
                _isBusy.value = false
            }
        }
    }

    // --- Super Admin Actions ---

    private fun startSuperAdminObservers(email: String) {
        gymsObserverJob?.cancel()
        gymsObserverJob = viewModelScope.launch {
            try {
                cloudRepo.observeAllGyms().collect { gyms ->
                    val cur = _uiState.value
                    if (cur is CloudUiState.SuperAdmin && cur.email == email) {
                        _uiState.value = cur.copy(gyms = gyms)
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _statusMessage.value = friendlyCloudErrorMessage(e, isHindiLang())
            }
        }

        requestsObserverJob?.cancel()
        requestsObserverJob = viewModelScope.launch {
            try {
                cloudRepo.observeAccessRequests().collect { requests ->
                    val cur = _uiState.value
                    if (cur is CloudUiState.SuperAdmin && cur.email == email) {
                        val pendingCount = requests.count { it.status == "pending" }
                        _uiState.value = cur.copy(
                            accessRequests = requests,
                            pendingRequestsCount = pendingCount
                        )
                        val codesToResolve = requests
                            .map { normalizeReferralCode(it.referralCode) }
                            .filter { it.length >= 3 && !cur.referralCodeGymNames.containsKey(it) }
                            .toSet()
                        if (codesToResolve.isNotEmpty()) {
                            launch {
                                val resolved = runCatching {
                                    withTimeoutOrNull(BACKGROUND_TIMEOUT_MS) {
                                        cloudRepo.lookupReferralCodes(codesToResolve)
                                    }
                                }.getOrNull().orEmpty()
                                if (resolved.isNotEmpty()) {
                                    val latest = _uiState.value
                                    if (latest is CloudUiState.SuperAdmin && latest.email == email) {
                                        _uiState.value = latest.copy(
                                            referralCodeGymNames = latest.referralCodeGymNames + resolved
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _statusMessage.value = friendlyCloudErrorMessage(e, isHindiLang())
            }
        }
    }

    fun refreshSuperAdminMeta() {
        val cur = _uiState.value as? CloudUiState.SuperAdmin ?: return
        viewModelScope.launch {
            val cfg = runCatching { withTimeoutOrNull(BACKGROUND_TIMEOUT_MS) { cloudRepo.fetchAppConfigOrNull() } }.getOrNull()
            val pending = runCatching { withTimeoutOrNull(BACKGROUND_TIMEOUT_MS) { cloudRepo.getPendingAccessRequestsCount() } }.getOrNull()
                ?: cur.pendingRequestsCount
            val latest = _uiState.value
            if (latest is CloudUiState.SuperAdmin) {
                _uiState.value = latest.copy(
                    config = cfg ?: latest.config,
                    pendingRequestsCount = pending
                )
            }
        }
    }

    fun refreshAccessRequests() {
        val cur = _uiState.value as? CloudUiState.SuperAdmin ?: return
        if (cur.isRefreshingRequests) return
        _uiState.value = cur.copy(isRefreshingRequests = true)
        viewModelScope.launch {
            try {
                val requests = withTimeoutOrNull(CLOUD_TIMEOUT_MS) {
                    cloudRepo.fetchAllAccessRequests()
                }
                if (requests == null) {
                    _statusMessage.value = friendlyCloudErrorMessage(
                        IllegalStateException("Request refresh timed out."),
                        isHindiLang()
                    )
                    return@launch
                }
                val allCodes = requests
                    .map { normalizeReferralCode(it.referralCode) }
                    .filter { it.length >= 3 }
                    .toSet()
                val resolvedCodes = if (allCodes.isNotEmpty()) {
                    runCatching {
                        withTimeoutOrNull(BACKGROUND_TIMEOUT_MS) {
                            cloudRepo.lookupReferralCodes(allCodes)
                        }
                    }.getOrNull().orEmpty()
                } else emptyMap()

                val latest = _uiState.value
                if (latest is CloudUiState.SuperAdmin) {
                    _uiState.value = latest.copy(
                        accessRequests = requests,
                        pendingRequestsCount = requests.count { it.status == "pending" },
                        referralCodeGymNames = latest.referralCodeGymNames + resolvedCodes,
                        isRefreshingRequests = false
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _statusMessage.value = friendlyCloudErrorMessage(e, isHindiLang())
            } finally {
                val latest = _uiState.value
                if (latest is CloudUiState.SuperAdmin && latest.isRefreshingRequests) {
                    _uiState.value = latest.copy(isRefreshingRequests = false)
                }
            }
        }
    }

    fun approveRequest(
        request: AccessRequestDoc,
        gymName: String,
        ownerEmail: String,
        staffEmails: List<String>,
        plan: String,
        paidUntilMillis: Long,
        brandColor: String,
        businessType: String = request.businessType,
        onDone: () -> Unit
    ) {
        if (_isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val created = withTimeoutOrNull(CLOUD_TIMEOUT_MS) {
                    cloudRepo.approveAccessRequestAndCreateGym(
                        request = request,
                        gymName = gymName,
                        ownerEmailRaw = ownerEmail,
                        staffEmailsRaw = staffEmails,
                        plan = plan,
                        paidUntilMillis = paidUntilMillis,
                        brandColor = brandColor,
                        businessType = businessType
                    )
                } ?: error("Timed out creating business")
                onDone()
                _approvedNotification.value = ApprovedGymNotification(
                    gymName = created.name,
                    ownerName = request.name,
                    phone = request.phone,
                    ownerEmail = created.ownerEmail,
                    gymId = created.id
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _statusMessage.value = friendlyCloudErrorMessage(e, isHindiLang())
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun rejectRequest(
        uid: String,
        reason: String,
        successMessage: String,
        onDone: () -> Unit
    ) {
        if (_isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            try {
                withTimeoutOrNull(CLOUD_TIMEOUT_MS) {
                    cloudRepo.rejectAccessRequest(uid, reason)
                } ?: error("Timed out rejecting request")
                _statusMessage.value = successMessage
                onDone()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _statusMessage.value = friendlyCloudErrorMessage(e, isHindiLang())
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun reopenRequest(uid: String, successMessage: String) {
        if (_isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            try {
                withTimeoutOrNull(CLOUD_TIMEOUT_MS) {
                    cloudRepo.reopenAccessRequest(uid)
                } ?: error("Timed out reopening request")
                _statusMessage.value = successMessage
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _statusMessage.value = friendlyCloudErrorMessage(e, isHindiLang())
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun createGymAdmin(
        name: String,
        ownerEmail: String,
        staffEmails: List<String>,
        plan: String,
        paidUntilMillis: Long,
        brandColor: String,
        referralCode: String,
        referredBy: String,
        notes: String,
        businessType: String,
        onDone: () -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                withTimeoutOrNull(CLOUD_TIMEOUT_MS) {
                    cloudRepo.createGym(
                        name = name,
                        ownerEmailRaw = ownerEmail,
                        staffEmailsRaw = staffEmails,
                        plan = plan,
                        paidUntilMillis = paidUntilMillis,
                        brandColor = brandColor,
                        referralCodeRaw = referralCode,
                        referredBy = referredBy,
                        notes = notes,
                        businessType = businessType
                    )
                } ?: error("Timed out creating business")
                _statusMessage.value = "Business added successfully"
                onDone()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _statusMessage.value = friendlyCloudErrorMessage(e, isHindiLang())
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun updateGymAdmin(
        existingGym: GymDoc,
        newName: String,
        newOwnerEmail: String,
        newStaffEmails: List<String>,
        newStatus: String,
        newPaidUntilMillis: Long,
        newPlan: String,
        newBrandColor: String,
        newReferralCode: String,
        newReferredBy: String,
        newNotes: String,
        newBusinessType: String = existingGym.businessType,
        onDone: () -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                withTimeoutOrNull(CLOUD_TIMEOUT_MS) {
                    cloudRepo.updateGymAdmin(
                        existingGym = existingGym,
                        newName = newName,
                        newOwnerEmailRaw = newOwnerEmail,
                        newStaffEmailsRaw = newStaffEmails,
                        newStatus = newStatus,
                        newPaidUntilMillis = newPaidUntilMillis,
                        newPlan = newPlan,
                        newBrandColor = newBrandColor,
                        newReferralCodeRaw = newReferralCode,
                        newReferredBy = newReferredBy,
                        newNotes = newNotes,
                        newBusinessType = newBusinessType
                    )
                } ?: error("Timed out updating business")
                _statusMessage.value = "Business updated"
                onDone()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _statusMessage.value = friendlyCloudErrorMessage(e, isHindiLang())
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun setGymStatusAdmin(gymId: String, status: String) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                withTimeoutOrNull(CLOUD_TIMEOUT_MS) {
                    cloudRepo.updateGymStatus(gymId, status)
                } ?: error("Timed out updating status")
                _statusMessage.value = if (status == "suspended") "Account suspended" else "Account activated"
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _statusMessage.value = friendlyCloudErrorMessage(e, isHindiLang())
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun extendGymPaidUntilAdmin(gymId: String, newPaidUntilMillis: Long) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                withTimeoutOrNull(CLOUD_TIMEOUT_MS) {
                    cloudRepo.extendGymPaidUntil(gymId, newPaidUntilMillis)
                } ?: error("Timed out extending subscription")
                _statusMessage.value = "Subscription extended"
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _statusMessage.value = friendlyCloudErrorMessage(e, isHindiLang())
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun saveAppConfigAdmin(phone: String, autoApprove: Boolean, onDone: () -> Unit) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                withTimeoutOrNull(CLOUD_TIMEOUT_MS) {
                    cloudRepo.saveAppConfigAdmin(phone, autoApprove)
                } ?: error("Timed out saving app config")
                prefs.updateSupportWhatsApp(phone.filter { it.isDigit() || it == '+' }.take(24))
                prefs.setAutoApproveCache(autoApprove)
                refreshSuperAdminMeta()
                _statusMessage.value = "App settings saved"
                onDone()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _statusMessage.value = friendlyCloudErrorMessage(e, isHindiLang())
            } finally {
                _isBusy.value = false
            }
        }
    }

    companion object {
        private const val CLOUD_TIMEOUT_MS = 8000L
        private const val BACKGROUND_TIMEOUT_MS = 5000L
        private const val UPDATE_BACKGROUND_TIMEOUT_MS = 3500L
        private const val UPDATE_MANUAL_TIMEOUT_MS = 5000L
        private const val UPDATE_IN_SESSION_COOLDOWN_MS = 60_000L
        private const val ONE_DAY_MS = 86_400_000L
    }
}
