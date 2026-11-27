package com.example.data.remote

import android.content.Context
import android.util.Log
import androidx.room.withTransaction
import com.example.R
import com.example.core.config.BusinessType
import com.example.core.util.AppLanguage
import com.example.core.util.ImageUtils
import com.example.data.backup.BackupAndCsvManager
import com.example.data.datastore.GymPreferencesDataStore
import com.example.data.local.GymBookDatabase
import com.example.data.local.SyncCollections
import com.example.data.local.SyncOutboxHelper
import com.example.data.local.entity.SyncCollectionStateEntity
import com.example.data.local.entity.SyncOutboxEntity
import com.example.notifications.NotificationHelper
import com.example.notifications.ReminderScheduler
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Date

enum class SyncVisualStatus {
    IDLE,
    SYNCING,
    OFFLINE,
    ERROR,
    PAUSED
}

enum class OnboardingSyncAction {
    NONE,
    PROMPT_UPLOAD_LOCAL_TO_CLOUD,
    AUTO_RESTORE_FROM_CLOUD
}

enum class ItemPushOutcome {
    SUCCESS,
    PERMANENT_FAILURE,
    TRANSIENT_FAILURE
}

data class CloudUsageSummary(
    val totalDocuments: Int = 0,
    val collectionCounts: Map<String, Int> = emptyMap(),
    val estimatedCloudBytes: Long = 0L
)

data class SyncUiState(
    val status: SyncVisualStatus = SyncVisualStatus.IDLE,
    val pendingCount: Int = 0,
    val failedCount: Int = 0,
    val failedItems: List<SyncOutboxEntity> = emptyList(),
    val lastSyncTimeMillis: Long = 0L,
    val isUploadingInitial: Boolean = false,
    val isRestoringInitial: Boolean = false,
    val progressCurrent: Int = 0,
    val progressTotal: Int = 0,
    val progressLabel: String = "",
    val conflictNotice: String? = null,
    val restoreCompletedMessage: String? = null,
    val sessionReads: Int = 0,
    val sessionWrites: Int = 0,
    val lastErrorMessage: String? = null
)

class CloudSyncRepository(
    private val appContext: Context,
    private val db: GymBookDatabase,
    private val prefs: GymPreferencesDataStore,
    private val backupManager: BackupAndCsvManager,
    private val firestore: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(
        context: Context,
        db: GymBookDatabase,
        prefs: GymPreferencesDataStore,
        backupManager: BackupAndCsvManager
    ) : this(
        appContext = context.applicationContext,
        db = db,
        prefs = prefs,
        backupManager = backupManager,
        firestore = FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        ),
        auth = Firebase.auth
    )

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val syncMutex = Mutex()
    private val listenerLock = Any()
    private val activeListeners = mutableListOf<ListenerRegistration>()
    private var attachedListenerGymId: String? = null

    private val _uiState = MutableStateFlow(SyncUiState())
    val uiState: StateFlow<SyncUiState> = _uiState.asStateFlow()

    init {
        scope.launch {
            db.syncOutboxDao().observeAll().collectLatest { items ->
                val failed = items.filter {
                    it.permanentFailure || (it.attempts > 0 && !it.lastError.isNullOrBlank())
                }
                val cur = _uiState.value
                val newStatus = when {
                    cur.isUploadingInitial || cur.isRestoringInitial -> SyncVisualStatus.SYNCING
                    cur.status == SyncVisualStatus.PAUSED -> SyncVisualStatus.PAUSED
                    failed.isNotEmpty() -> SyncVisualStatus.ERROR
                    else -> cur.status
                }
                _uiState.value = cur.copy(
                    status = newStatus,
                    pendingCount = items.size,
                    failedCount = failed.size,
                    failedItems = failed
                )
            }
        }
        scope.launch {
            prefs.lastCloudSyncAtFlow.collectLatest { ts ->
                _uiState.value = _uiState.value.copy(lastSyncTimeMillis = ts)
            }
        }
    }

    fun clearConflictNotice() {
        _uiState.value = _uiState.value.copy(conflictNotice = null)
    }

    fun clearRestoreCompletedMessage() {
        _uiState.value = _uiState.value.copy(restoreCompletedMessage = null)
    }

    data class ActiveSyncContext(
        val gymId: String,
        val email: String,
        val role: String,
        val businessType: BusinessType
    )

    suspend fun activeSyncContextOrNull(): ActiveSyncContext? {
        val currentUser = auth.currentUser ?: return null
        val email = normalizeEmail(currentUser.email)
        if (email.isBlank()) return null

        val session = prefs.getCloudSessionSnapshot()
        if (session.cachedRole !in listOf("owner", "staff")) return null
        val gymId = session.attachedGymId?.takeIf { it.isNotBlank() }
            ?: session.cachedGymId.takeIf { it.isNotBlank() }
            ?: return null
        if (session.cachedGymId.isNotBlank() && session.attachedGymId != null &&
            session.attachedGymId != session.cachedGymId
        ) {
            return null
        }

        val resolvedType = BusinessType.fromKeyOrNull(session.cachedBusinessType)
            ?: BusinessType.fromKeyOrNull(prefs.getSnapshot().businessType)
            ?: return null

        val eval = GymCloudAuthRepository.evaluateLicense(
            status = session.cachedGymStatus,
            paidUntilMillis = session.cachedPaidUntilMillis,
            lastLicenseCheckMillis = session.lastLicenseCheckMillis
        )
        return if (eval.status == LicenseStatus.VALID || eval.status == LicenseStatus.GRACE_PERIOD) {
            ActiveSyncContext(
                gymId = gymId,
                email = email,
                role = session.cachedRole,
                businessType = resolvedType
            )
        } else {
            null
        }
    }

    private fun gymSubCol(gymId: String, collection: String) =
        firestore.collection("gyms").document(gymId).collection(collection)

    // --- Outbox Push (max 8 ops/batch, immediate permanent failure on rule rejection, backoff only for transient errors) ---

    suspend fun pushPendingOutbox(): Boolean = withContext(Dispatchers.IO) {
        val ctx = activeSyncContextOrNull()
        if (ctx == null) {
            _uiState.value = _uiState.value.copy(status = SyncVisualStatus.PAUSED)
            return@withContext false
        }

        syncMutex.withLock {
            val settings = prefs.getSnapshot()
            val allowedCollections = SyncCollections.forBusinessType(ctx.businessType).toSet()
            var anyTransientFailure = false
            _uiState.value = _uiState.value.copy(status = SyncVisualStatus.SYNCING, lastErrorMessage = null)

            try {
                while (true) {
                    val batchItems = db.syncOutboxDao().getPendingBatch(BATCH_WRITE_LIMIT)
                    if (batchItems.isEmpty()) break

                    val crossBizOrDisallowed = batchItems.filter { item ->
                        item.collection !in allowedCollections ||
                            (item.businessId.isNotBlank() && item.businessId != ctx.gymId)
                    }
                    if (crossBizOrDisallowed.isNotEmpty()) {
                        db.syncOutboxDao().deleteByIds(crossBizOrDisallowed.map { it.id })
                    }

                    val eligible = batchItems.filter { item ->
                        item.collection in allowedCollections &&
                            (item.businessId.isBlank() || item.businessId == ctx.gymId)
                    }
                    // Skip items permanently failed or past max transient attempts
                    val pushable = eligible.filter { !it.permanentFailure && it.attempts < MAX_AUTO_ATTEMPTS }
                    if (pushable.isEmpty()) {
                        if (crossBizOrDisallowed.isNotEmpty()) continue else break
                    }

                    val committed = try {
                        val batch = firestore.batch()
                        pushable.forEach { item ->
                            val docRef = gymSubCol(ctx.gymId, item.collection).document(item.docId)
                            val isAppendOnly = item.collection in SyncCollections.APPEND_ONLY
                            val includeCreatedAt = if (isAppendOnly) true else item.operation != "DELETE"
                            val payloadMap = CloudSyncMapper.outboxPayloadToFirestoreMap(
                                collection = item.collection,
                                payloadJson = item.payload,
                                actorEmail = ctx.email,
                                includeMemberPhotos = settings.syncMemberPhotos,
                                includeCreatedAt = includeCreatedAt
                            )
                            if (isAppendOnly) {
                                batch.set(docRef, payloadMap)
                            } else {
                                batch.set(docRef, payloadMap, SetOptions.merge())
                            }
                        }
                        batch.commit().await()
                        addMetrics(writes = pushable.size)
                        db.syncOutboxDao().deleteByIds(pushable.map { it.id })
                        true
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Log.w(TAG, "Batch push failed (${pushable.size} items), falling back per-item: ${e.message}")
                        handleFirestoreError(e, OperationType.WRITE, "gyms/${ctx.gymId}/batch")
                        false
                    }

                    if (!committed) {
                        // Commit individually so valid items proceed, existing docs preserve createdAt,
                        // and PERMISSION_DENIED items fail permanently without retrying.
                        for (item in pushable) {
                            when (
                                pushSingleOutboxItemIdempotent(
                                    gymId = ctx.gymId,
                                    actorEmail = ctx.email,
                                    includeMemberPhotos = settings.syncMemberPhotos,
                                    item = item
                                )
                            ) {
                                ItemPushOutcome.SUCCESS -> Unit
                                ItemPushOutcome.PERMANENT_FAILURE -> Unit
                                ItemPushOutcome.TRANSIENT_FAILURE -> {
                                    anyTransientFailure = true
                                }
                            }
                        }
                        if (anyTransientFailure) break
                    }
                }

                if (ctx.role == "owner") {
                    pushGymSettingsInternal(ctx.gymId, ctx.email)
                }

                val now = System.currentTimeMillis()
                prefs.markCloudSyncCompleted(now)
                val remaining = db.syncOutboxDao().getAllRaw()
                val failed = remaining.filter {
                    it.permanentFailure || (it.attempts > 0 && !it.lastError.isNullOrBlank())
                }
                _uiState.value = _uiState.value.copy(
                    status = when {
                        anyTransientFailure -> SyncVisualStatus.OFFLINE
                        failed.isNotEmpty() -> SyncVisualStatus.ERROR
                        else -> SyncVisualStatus.IDLE
                    },
                    lastSyncTimeMillis = now
                )
                !anyTransientFailure
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "pushPendingOutbox failed", e)
                _uiState.value = _uiState.value.copy(
                    status = SyncVisualStatus.ERROR,
                    lastErrorMessage = e.localizedMessage
                )
                false
            }
        }
    }

    private fun extractFirestoreException(e: Throwable): FirebaseFirestoreException? =
        generateSequence(e) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()

    private fun isPermanentRuleFailure(e: Throwable): Boolean {
        val code = extractFirestoreException(e)?.code ?: return false
        return code == FirebaseFirestoreException.Code.PERMISSION_DENIED ||
            code == FirebaseFirestoreException.Code.INVALID_ARGUMENT
    }

    private fun friendlyRuleError(e: Throwable): String {
        val fsEx = extractFirestoreException(e)
        return when (fsEx?.code) {
            FirebaseFirestoreException.Code.PERMISSION_DENIED ->
                "Permission denied by cloud security rules"
            FirebaseFirestoreException.Code.INVALID_ARGUMENT ->
                "Invalid data rejected by cloud rules"
            else -> e.localizedMessage ?: "Sync error"
        }
    }

    private suspend fun pushSingleOutboxItemIdempotent(
        gymId: String,
        actorEmail: String,
        includeMemberPhotos: Boolean,
        item: SyncOutboxEntity
    ): ItemPushOutcome {
        val docRef = gymSubCol(gymId, item.collection).document(item.docId)
        val docPath = docRef.path
        val isAppendOnly = item.collection in SyncCollections.APPEND_ONLY
        return try {
            val snap = docRef.get().await().also { addMetrics(reads = 1) }
            if (isAppendOnly) {
                // Append-only: if already exists in Firestore, treat as synced and clear outbox
                if (snap.exists()) {
                    db.syncOutboxDao().deleteByIds(listOf(item.id))
                    return ItemPushOutcome.SUCCESS
                }
                val map = CloudSyncMapper.outboxPayloadToFirestoreMap(
                    collection = item.collection,
                    payloadJson = item.payload,
                    actorEmail = actorEmail,
                    includeMemberPhotos = includeMemberPhotos,
                    includeCreatedAt = true
                )
                docRef.set(map).await()
                addMetrics(writes = 1)
                db.syncOutboxDao().deleteByIds(listOf(item.id))
                ItemPushOutcome.SUCCESS
            } else {
                val existingCreated = snap.takeIf { it.exists() }?.getTimestamp("createdAt")
                val includeCreatedAt = !snap.exists() || existingCreated == null
                val map = CloudSyncMapper.outboxPayloadToFirestoreMap(
                    collection = item.collection,
                    payloadJson = item.payload,
                    actorEmail = actorEmail,
                    includeMemberPhotos = includeMemberPhotos,
                    createdAtOverride = existingCreated,
                    includeCreatedAt = includeCreatedAt
                )
                docRef.set(map, SetOptions.merge()).await()
                addMetrics(writes = 1)
                db.syncOutboxDao().deleteByIds(listOf(item.id))
                ItemPushOutcome.SUCCESS
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            if (isPermanentRuleFailure(e)) {
                db.syncOutboxDao().markPermanentFailed(
                    id = item.id,
                    attempts = MAX_AUTO_ATTEMPTS,
                    error = friendlyRuleError(e)
                )
                ItemPushOutcome.PERMANENT_FAILURE
            } else {
                db.syncOutboxDao().markFailed(
                    id = item.id,
                    attempts = item.attempts + 1,
                    error = e.localizedMessage ?: "Sync error"
                )
                ItemPushOutcome.TRANSIENT_FAILURE
            }
        }
    }

    suspend fun pushGymSettingsIfOwner() = withContext(Dispatchers.IO) {
        val ctx = activeSyncContextOrNull() ?: return@withContext
        if (ctx.role != "owner") return@withContext
        pushGymSettingsInternal(ctx.gymId, ctx.email)
    }

    private suspend fun pushGymSettingsInternal(gymId: String, actorEmail: String) {
        val settings = prefs.getSnapshot()
        val docRef = gymSubCol(gymId, SyncCollections.SETTINGS).document("app")
        try {
            val map = CloudSyncMapper.settingsToFirestoreMap(settings, actorEmail)
            docRef.set(map, SetOptions.merge()).await()
            addMetrics(writes = 1)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
        }
    }

    // --- Onboarding Detection & Flows ---

    suspend fun evaluateOnboardingSyncAction(): OnboardingSyncAction = withContext(Dispatchers.IO) {
        val ctx = activeSyncContextOrNull() ?: return@withContext OnboardingSyncAction.NONE
        val allowedCollections = SyncCollections.forBusinessType(ctx.businessType).toSet()
        val states = db.syncStateDao().getAll()
        val anyInitialDone = states.any {
            it.initialPullCompleted &&
                it.collection in allowedCollections &&
                (it.businessId.isBlank() || it.businessId == ctx.gymId)
        }
        if (anyInitialDone) {
            return@withContext OnboardingSyncAction.NONE
        }

        val probeCollections = if (ctx.businessType.isShopBusiness) {
            listOf(
                SyncCollections.SHOP_ITEMS,
                SyncCollections.SHOP_CUSTOMERS,
                SyncCollections.SHOP_BILLS
            )
        } else {
            listOf(
                SyncCollections.MEMBERS,
                SyncCollections.PLANS,
                SyncCollections.PAYMENTS
            )
        }

        val cloudHasData = try {
            probeCollections.any { col ->
                !gymSubCol(ctx.gymId, col).limit(1).get().await().also { addMetrics(reads = 1) }.isEmpty
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            false
        }

        val hasLocalData = backupManager.hasLocalUserData()
        when {
            !cloudHasData && hasLocalData && ctx.role == "owner" -> OnboardingSyncAction.PROMPT_UPLOAD_LOCAL_TO_CLOUD
            cloudHasData -> OnboardingSyncAction.AUTO_RESTORE_FROM_CLOUD
            else -> {
                if (ctx.role == "owner") {
                    if (!ctx.businessType.isShopBusiness) {
                        enqueueSeededPlansAndBatchesIfEmpty(ctx.gymId, ctx.email)
                    }
                    pushPendingOutbox()
                }
                markAllCollectionsInitiallyCompleted(ctx.businessType, ctx.gymId)
                OnboardingSyncAction.NONE
            }
        }
    }

    private suspend fun enqueueSeededPlansAndBatchesIfEmpty(businessId: String, actorEmail: String) {
        val now = System.currentTimeMillis()
        val plans = db.planDao().getAllPlansOnceForBusiness(businessId).filter { !it.isSample }
        val batches = db.batchDao().getAllOnceForBusiness(businessId)
        db.withTransaction {
            plans.forEach { p ->
                val tagged = p.copy(updatedBy = actorEmail, updatedAt = now, businessId = businessId)
                db.planDao().upsert(tagged)
                SyncOutboxHelper.enqueuePlan(db, tagged)
            }
            batches.forEach { b ->
                val tagged = b.copy(updatedBy = actorEmail, updatedAt = now, businessId = businessId)
                db.batchDao().upsert(tagged)
                SyncOutboxHelper.enqueueBatch(db, tagged)
            }
        }
    }

    private suspend fun markAllCollectionsInitiallyCompleted(
        businessType: BusinessType,
        businessId: String
    ) {
        db.syncStateDao().upsertAll(
            SyncCollections.forBusinessType(businessType).map { col ->
                SyncCollectionStateEntity(
                    collection = col,
                    lastSyncedAt = 0L,
                    resumeAfterDocId = null,
                    initialPullCompleted = true,
                    businessId = businessId
                )
            }
        )
    }

    suspend fun uploadLocalDataToCloud(): Result<File?> = withContext(Dispatchers.IO) {
        val ctx = activeSyncContextOrNull()
            ?: return@withContext Result.failure(IllegalStateException("Cloud session not active."))

        syncMutex.withLock {
            try {
                _uiState.value = _uiState.value.copy(
                    status = SyncVisualStatus.SYNCING,
                    isUploadingInitial = true,
                    progressCurrent = 0,
                    progressTotal = 1,
                    progressLabel = "Creating safety backup...",
                    lastErrorMessage = null
                )

                val safetyFile = backupManager.createSafetyZipFile()
                val settings = prefs.getSnapshot()
                val actor = ctx.email
                val bizId = ctx.gymId
                val allowedCols = SyncCollections.forBusinessType(ctx.businessType).toSet()
                val now = System.currentTimeMillis()

                fun matchesBiz(rowBizId: String): Boolean = rowBizId == bizId || rowBizId.isBlank()

                var totalItems = 0
                if (ctx.businessType.isShopBusiness) {
                    val items = db.shopItemDao().getAllRaw().filter { matchesBiz(it.businessId) }.map { it.copy(businessId = bizId, updatedBy = actor) }
                    val movements = db.shopStockMovementDao().getAllRaw().filter { matchesBiz(it.businessId) }.map { it.copy(businessId = bizId, updatedBy = actor) }
                    val customers = db.shopCustomerDao().getAllRaw().filter { matchesBiz(it.businessId) }.map { it.copy(businessId = bizId, updatedBy = actor) }
                    val bills = db.shopBillDao().getAllRaw().filter { matchesBiz(it.businessId) }.map { it.copy(businessId = bizId, updatedBy = actor) }
                    val ledger = db.shopLedgerDao().getAllRaw().filter { matchesBiz(it.businessId) }.map { it.copy(businessId = bizId, updatedBy = actor) }
                    val suppliers = db.shopSupplierDao().getAllRaw().filter { matchesBiz(it.businessId) }.map { it.copy(businessId = bizId, updatedBy = actor) }
                    totalItems = items.size + movements.size + customers.size + bills.size + ledger.size + suppliers.size

                    _uiState.value = _uiState.value.copy(
                        progressCurrent = 0,
                        progressTotal = totalItems.coerceAtLeast(1),
                        progressLabel = "Preparing $totalItems records..."
                    )

                    db.withTransaction {
                        items.forEach { SyncOutboxHelper.enqueueShopItem(db, it) }
                        movements.forEach { SyncOutboxHelper.enqueueShopStockMovement(db, it) }
                        customers.forEach { SyncOutboxHelper.enqueueShopCustomer(db, it) }
                        bills.forEach { SyncOutboxHelper.enqueueShopBill(db, it) }
                        ledger.forEach { SyncOutboxHelper.enqueueShopLedgerEntry(db, it) }
                        suppliers.forEach { SyncOutboxHelper.enqueueShopSupplier(db, it) }
                    }
                } else {
                    val allPlans = db.planDao().getAllPlansRaw().filter { !it.isSample && matchesBiz(it.businessId) }
                    val rawMembers = db.memberDao().getAllMembersRaw().filter { !it.isSample && matchesBiz(it.businessId) }
                    val allMembers = if (settings.syncMemberPhotos) {
                        rawMembers.map { m ->
                            if (m.photoThumbnailBase64.isNullOrBlank() && !m.photoPath.isNullOrBlank()) {
                                m.copy(photoThumbnailBase64 = ImageUtils.encodeThumbnailBase64(m.photoPath), businessId = bizId)
                            } else m.copy(businessId = bizId)
                        }
                    } else rawMembers.map { it.copy(businessId = bizId) }
                    val allPayments = db.paymentDao().getAllPaymentsRaw().filter { !it.isSample && matchesBiz(it.businessId) }
                    val allLogs = db.reminderLogDao().getAllLogsRaw().filter { matchesBiz(it.businessId) }
                    val allAttendance = db.attendanceDao().getAllRaw().filter { matchesBiz(it.businessId) }
                    val allFreezes = if (SyncCollections.FREEZES in allowedCols) db.freezeDao().getAllRaw().filter { matchesBiz(it.businessId) } else emptyList()
                    val allRenewals = if (SyncCollections.RENEWALS in allowedCols) db.renewalDao().getAllRaw().filter { matchesBiz(it.businessId) } else emptyList()
                    val allExpenses = if (SyncCollections.EXPENSES in allowedCols) db.expenseDao().getAllRaw().filter { matchesBiz(it.businessId) } else emptyList()
                    val allTrainers = if (SyncCollections.TRAINERS in allowedCols) db.trainerDao().getAllRaw().filter { matchesBiz(it.businessId) } else emptyList()
                    val allBatches = if (SyncCollections.BATCHES in allowedCols) db.batchDao().getAllRaw().filter { matchesBiz(it.businessId) } else emptyList()
                    val allEnquiries = if (SyncCollections.ENQUIRIES in allowedCols) db.enquiryDao().getAllRaw().filter { matchesBiz(it.businessId) } else emptyList()
                    val allMeasurements = if (SyncCollections.MEASUREMENTS in allowedCols) db.measurementDao().getAllRaw().filter { matchesBiz(it.businessId) } else emptyList()
                    val allProducts = if (SyncCollections.PRODUCTS in allowedCols) db.productDao().getAllProductsRaw().filter { matchesBiz(it.businessId) } else emptyList()
                    val allSales = if (SyncCollections.SALES in allowedCols) db.productDao().getAllSalesRaw().filter { matchesBiz(it.businessId) } else emptyList()
                    val allExtras = if (SyncCollections.EXTRAS in allowedCols) db.extraChargeDao().getAllRaw().filter { matchesBiz(it.businessId) } else emptyList()

                    totalItems = allPlans.size + allMembers.size + allPayments.size + allLogs.size +
                        allAttendance.size + allFreezes.size + allRenewals.size + allExpenses.size +
                        allTrainers.size + allBatches.size + allEnquiries.size + allMeasurements.size +
                        allProducts.size + allSales.size + allExtras.size

                    _uiState.value = _uiState.value.copy(
                        progressCurrent = 0,
                        progressTotal = totalItems.coerceAtLeast(1),
                        progressLabel = "Preparing $totalItems records..."
                    )

                    db.withTransaction {
                        allPlans.forEach { SyncOutboxHelper.enqueuePlan(db, it.copy(businessId = bizId, updatedBy = actor, updatedAt = maxOf(it.updatedAt, now - 1000L))) }
                        if (allMembers.isNotEmpty()) db.memberDao().upsertAll(allMembers)
                        allMembers.forEach { SyncOutboxHelper.enqueueMember(db, it.copy(updatedBy = actor)) }
                        allPayments.forEach { SyncOutboxHelper.enqueuePayment(db, it.copy(businessId = bizId, updatedBy = actor)) }
                        allLogs.forEach { SyncOutboxHelper.enqueueReminderLog(db, it.copy(businessId = bizId, updatedBy = actor)) }
                        allAttendance.forEach { SyncOutboxHelper.enqueueAttendance(db, it.copy(businessId = bizId, updatedBy = actor)) }
                        allFreezes.forEach { SyncOutboxHelper.enqueueFreeze(db, it.copy(businessId = bizId, updatedBy = actor)) }
                        allRenewals.forEach { SyncOutboxHelper.enqueueRenewal(db, it.copy(businessId = bizId, updatedBy = actor)) }
                        allExpenses.forEach { SyncOutboxHelper.enqueueExpense(db, it.copy(businessId = bizId, updatedBy = actor)) }
                        allTrainers.forEach { SyncOutboxHelper.enqueueTrainer(db, it.copy(businessId = bizId, updatedBy = actor)) }
                        allBatches.forEach { SyncOutboxHelper.enqueueBatch(db, it.copy(businessId = bizId, updatedBy = actor)) }
                        allEnquiries.forEach { SyncOutboxHelper.enqueueEnquiry(db, it.copy(businessId = bizId, updatedBy = actor)) }
                        allMeasurements.forEach { SyncOutboxHelper.enqueueMeasurement(db, it.copy(businessId = bizId, updatedBy = actor)) }
                        allProducts.forEach { SyncOutboxHelper.enqueueProduct(db, it.copy(businessId = bizId, updatedBy = actor)) }
                        allSales.forEach { SyncOutboxHelper.enqueueSale(db, it.copy(businessId = bizId, updatedBy = actor)) }
                        allExtras.forEach { SyncOutboxHelper.enqueueExtraCharge(db, it.copy(businessId = bizId, updatedBy = actor)) }
                    }
                }

                // Upload sequentially in safe rule-lookup chunks (BATCH_WRITE_LIMIT = 8) with progress updates
                var uploaded = 0
                while (true) {
                    val batchItems = db.syncOutboxDao().getPendingBatch(BATCH_WRITE_LIMIT)
                    if (batchItems.isEmpty()) break

                    val validBatch = batchItems.filter {
                        !it.permanentFailure &&
                            it.collection in allowedCols &&
                            (it.businessId.isBlank() || it.businessId == bizId)
                    }
                    val skipped = batchItems - validBatch.toSet()
                    if (skipped.isNotEmpty()) {
                        db.syncOutboxDao().deleteByIds(skipped.map { it.id })
                    }
                    if (validBatch.isEmpty()) continue

                    val batch = firestore.batch()
                    validBatch.forEach { item ->
                        val docRef = gymSubCol(ctx.gymId, item.collection).document(item.docId)
                        val isAppendOnly = item.collection in SyncCollections.APPEND_ONLY
                        val includeCreatedAt = if (isAppendOnly) true else item.operation != "DELETE"
                        val payloadMap = CloudSyncMapper.outboxPayloadToFirestoreMap(
                            collection = item.collection,
                            payloadJson = item.payload,
                            actorEmail = actor,
                            includeMemberPhotos = settings.syncMemberPhotos,
                            includeCreatedAt = includeCreatedAt
                        )
                        if (isAppendOnly) {
                            batch.set(docRef, payloadMap)
                        } else {
                            batch.set(docRef, payloadMap, SetOptions.merge())
                        }
                    }

                    val batchOk = try {
                        batch.commit().await()
                        addMetrics(writes = validBatch.size)
                        db.syncOutboxDao().deleteByIds(validBatch.map { it.id })
                        uploaded += validBatch.size
                        true
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        false
                    }

                    if (!batchOk) {
                        for (item in validBatch) {
                            when (
                                pushSingleOutboxItemIdempotent(
                                    gymId = ctx.gymId,
                                    actorEmail = actor,
                                    includeMemberPhotos = settings.syncMemberPhotos,
                                    item = item
                                )
                            ) {
                                ItemPushOutcome.SUCCESS -> uploaded++
                                ItemPushOutcome.PERMANENT_FAILURE -> Unit
                                ItemPushOutcome.TRANSIENT_FAILURE ->
                                    error("Upload interrupted; remaining records queued in outbox.")
                            }
                        }
                    }
                    _uiState.value = _uiState.value.copy(
                        progressCurrent = uploaded.coerceAtMost(totalItems.coerceAtLeast(1)),
                        progressTotal = totalItems.coerceAtLeast(1),
                        progressLabel = "Uploading ($uploaded/$totalItems)..."
                    )
                }

                if (ctx.role == "owner") {
                    pushGymSettingsInternal(ctx.gymId, actor)
                }
                markAllCollectionsInitiallyCompleted(ctx.businessType, ctx.gymId)
                prefs.markCloudSyncCompleted(System.currentTimeMillis())
                _uiState.value = _uiState.value.copy(
                    status = SyncVisualStatus.IDLE,
                    isUploadingInitial = false,
                    progressCurrent = totalItems,
                    progressTotal = totalItems
                )
                Result.success(safetyFile)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "uploadLocalDataToCloud failed", e)
                _uiState.value = _uiState.value.copy(
                    status = SyncVisualStatus.ERROR,
                    isUploadingInitial = false,
                    lastErrorMessage = e.localizedMessage
                )
                Result.failure(e)
            }
        }
    }

    suspend fun restoreFromCloudPaginated(resetCursorsFirst: Boolean = false): Result<Pair<Int, Int>> =
        withContext(Dispatchers.IO) {
            val ctx = activeSyncContextOrNull()
                ?: return@withContext Result.failure(IllegalStateException("Cloud session not active."))

            syncMutex.withLock {
                try {
                    val targetCollections = SyncCollections.forBusinessType(ctx.businessType)
                    _uiState.value = _uiState.value.copy(
                        status = SyncVisualStatus.SYNCING,
                        isRestoringInitial = true,
                        progressCurrent = 0,
                        progressTotal = targetCollections.size + 1,
                        progressLabel = "Restoring cloud data...",
                        lastErrorMessage = null
                    )

                    if (resetCursorsFirst) {
                        if (backupManager.hasLocalUserData()) {
                            runCatching { backupManager.createSafetyZipFile() }
                        }
                        db.syncStateDao().clearAll()
                    }

                    // Pull settings first
                    pullAndApplyCloudSettings(ctx.gymId)

                    // Pull only collections for this BusinessType in pages of 200
                    targetCollections.forEachIndexed { colIndex, colName ->
                        var state = db.syncStateDao().get(colName)
                            ?: SyncCollectionStateEntity(collection = colName, businessId = ctx.gymId)
                        var resumeId = state.resumeAfterDocId
                        var colMaxTs = state.lastSyncedAt

                        while (!state.initialPullCompleted) {
                            var query = gymSubCol(ctx.gymId, colName)
                                .orderBy(FieldPath.documentId())
                                .limit(PULL_PAGE_SIZE.toLong())
                            if (!resumeId.isNullOrBlank()) {
                                query = query.startAfter(resumeId)
                            }
                            val snap = query.get().await()
                            addMetrics(reads = snap.size().coerceAtLeast(1))
                            val docs = snap.documents
                            if (docs.isNotEmpty()) {
                                val (latestTs, _) = applyRemoteDocuments(colName, docs, ctx.email, ctx.gymId)
                                colMaxTs = maxOf(colMaxTs, latestTs)
                                resumeId = docs.last().id
                            }

                            val finished = docs.size < PULL_PAGE_SIZE
                            state = state.copy(
                                lastSyncedAt = colMaxTs,
                                resumeAfterDocId = if (finished) null else resumeId,
                                initialPullCompleted = finished,
                                businessId = ctx.gymId
                            )
                            db.syncStateDao().upsert(state)
                            if (finished) break
                        }

                        _uiState.value = _uiState.value.copy(
                            progressCurrent = colIndex + 1,
                            progressTotal = targetCollections.size + 1,
                            progressLabel = "Synced $colName (${colIndex + 1}/${targetCollections.size})"
                        )
                    }

                    // Ensure deviceTag exists cleanly on restored device
                    prefs.ensureDeviceTag()
                    prefs.setSetupCompleted(true)
                    prefs.markCloudSyncCompleted(System.currentTimeMillis())

                    val updatedSettings = prefs.getSnapshot()
                    val isHindi = updatedSettings.language == AppLanguage.HINDI
                    val (primaryCount, secondaryCount, restoredMsg) = if (ctx.businessType.isShopBusiness) {
                        val itemCount = db.shopItemDao().getAllForBusinessOnce(ctx.gymId).size
                        val custCount = db.shopCustomerDao().getAllForBusinessOnce(ctx.gymId).size
                        val msg = if (isHindi) {
                            "डेटा वापस आ गया ($itemCount आइटम, $custCount ग्राहक)"
                        } else {
                            "Data restored ($itemCount items, $custCount customers)"
                        }
                        Triple(itemCount, custCount, msg)
                    } else {
                        val memberCount = db.memberDao().getAllActiveMembersOnceForBusiness(ctx.gymId)
                            .count { !it.isSample }
                        val paymentCount = db.paymentDao().getAllPaymentsRaw()
                            .count { it.businessId == ctx.gymId && !it.deleted && !it.isSample }
                        val msg = if (ctx.businessType == BusinessType.TUITION) {
                            if (isHindi) "डेटा वापस आ गया ($memberCount छात्र, $paymentCount फीस रिकॉर्ड)"
                            else "Data restored ($memberCount students, $paymentCount fee records)"
                        } else {
                            if (isHindi) "डेटा वापस आ गया ($memberCount मेंबर्स, $paymentCount पेमेंट)"
                            else "Data restored ($memberCount members, $paymentCount payments)"
                        }
                        Triple(memberCount, paymentCount, msg)
                    }

                    ReminderScheduler.rescheduleAll(appContext, updatedSettings)

                    _uiState.value = _uiState.value.copy(
                        status = SyncVisualStatus.IDLE,
                        isRestoringInitial = false,
                        progressCurrent = targetCollections.size + 1,
                        progressTotal = targetCollections.size + 1,
                        restoreCompletedMessage = restoredMsg
                    )
                    Result.success(primaryCount to secondaryCount)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.e(TAG, "restoreFromCloudPaginated failed", e)
                    _uiState.value = _uiState.value.copy(
                        status = SyncVisualStatus.ERROR,
                        isRestoringInitial = false,
                        lastErrorMessage = e.localizedMessage
                    )
                    Result.failure(e)
                }
            }
        }

    // --- Incremental Pull & Sync Now ---

    suspend fun syncNow(): Boolean = withContext(Dispatchers.IO) {
        val ctx = activeSyncContextOrNull()
        if (ctx == null) {
            _uiState.value = _uiState.value.copy(status = SyncVisualStatus.PAUSED)
            return@withContext false
        }

        val pushed = pushPendingOutbox()
        val pulled = pullIncrementalChanges(ctx)
        pushed && pulled
    }

    private suspend fun pullIncrementalChanges(ctx: ActiveSyncContext): Boolean = syncMutex.withLock {
        return try {
            _uiState.value = _uiState.value.copy(status = SyncVisualStatus.SYNCING)
            var anyRemoteApplied = false

            pullAndApplyCloudSettings(ctx.gymId)

            for (colName in SyncCollections.forBusinessType(ctx.businessType)) {
                val state = db.syncStateDao().get(colName)
                    ?: SyncCollectionStateEntity(collection = colName, businessId = ctx.gymId)
                if (!state.initialPullCompleted) {
                    var resumeId = state.resumeAfterDocId
                    var colMaxTs = state.lastSyncedAt
                    while (true) {
                        var q = gymSubCol(ctx.gymId, colName)
                            .orderBy(FieldPath.documentId())
                            .limit(PULL_PAGE_SIZE.toLong())
                        if (!resumeId.isNullOrBlank()) q = q.startAfter(resumeId)
                        val snap = q.get().await()
                        addMetrics(reads = snap.size().coerceAtLeast(1))
                        val docs = snap.documents
                        if (docs.isNotEmpty()) {
                            val (maxTs, conflict) = applyRemoteDocuments(colName, docs, ctx.email, ctx.gymId)
                            colMaxTs = maxOf(colMaxTs, maxTs)
                            anyRemoteApplied = true
                            resumeId = docs.last().id
                            if (conflict != null) emitConflict(conflict)
                        }
                        val done = docs.size < PULL_PAGE_SIZE
                        db.syncStateDao().upsert(
                            SyncCollectionStateEntity(
                                collection = colName,
                                lastSyncedAt = colMaxTs,
                                resumeAfterDocId = if (done) null else resumeId,
                                initialPullCompleted = done,
                                businessId = ctx.gymId
                            )
                        )
                        if (done) break
                    }
                } else {
                    var sinceTs = Timestamp(Date((state.lastSyncedAt - 1000L).coerceAtLeast(0L)))
                    var colMaxTs = state.lastSyncedAt
                    while (true) {
                        val snap = gymSubCol(ctx.gymId, colName)
                            .whereGreaterThan("updatedAt", sinceTs)
                            .orderBy("updatedAt")
                            .limit(PULL_PAGE_SIZE.toLong())
                            .get()
                            .await()
                        addMetrics(reads = snap.size())
                        val docs = snap.documents
                        if (docs.isEmpty()) break
                        val (maxTs, conflict) = applyRemoteDocuments(colName, docs, ctx.email, ctx.gymId)
                        if (conflict != null) emitConflict(conflict)
                        colMaxTs = maxOf(colMaxTs, maxTs)
                        db.syncStateDao().upsert(
                            state.copy(lastSyncedAt = colMaxTs, businessId = ctx.gymId)
                        )
                        anyRemoteApplied = true
                        if (docs.size < PULL_PAGE_SIZE || maxTs <= sinceTs.toDate().time) break
                        sinceTs = Timestamp(Date(maxTs))
                    }
                }
            }

            if (anyRemoteApplied) {
                onRemoteDataApplied()
            }

            val now = System.currentTimeMillis()
            prefs.markCloudSyncCompleted(now)
            _uiState.value = _uiState.value.copy(
                status = if (_uiState.value.failedCount > 0) SyncVisualStatus.ERROR else SyncVisualStatus.IDLE,
                lastSyncTimeMillis = now
            )
            true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "pullIncrementalChanges error: ${e.message}")
            handleFirestoreError(e, OperationType.LIST, "gyms/${ctx.gymId}/sync")
            _uiState.value = _uiState.value.copy(status = SyncVisualStatus.OFFLINE, lastErrorMessage = e.localizedMessage)
            false
        }
    }

    private suspend fun pullAndApplyCloudSettings(gymId: String) {
        val docRef = gymSubCol(gymId, SyncCollections.SETTINGS).document("app")
        val snap = runCatching { docRef.get().await().also { addMetrics(reads = 1) } }.getOrNull() ?: return
        val local = prefs.getSnapshot()
        val bundle = CloudSyncMapper.snapshotToSyncedSettings(snap, local) ?: return
        prefs.applyRemoteSyncedSettings(
            profile = bundle.profile,
            payment = bundle.payment,
            features = bundle.features,
            moduleConfig = bundle.moduleConfig,
            templates = bundle.templates,
            setupCompleted = bundle.setupCompleted
        )
    }

    // --- Foreground-Only Realtime Listeners ---

    fun attachForegroundListeners() {
        scope.launch {
            val ctx = activeSyncContextOrNull()
            if (ctx == null) {
                detachListeners()
                _uiState.value = _uiState.value.copy(status = SyncVisualStatus.PAUSED)
                return@launch
            }
            synchronized(listenerLock) {
                if (attachedListenerGymId == ctx.gymId && activeListeners.isNotEmpty()) {
                    return@launch
                }
            }
            detachListeners()

            // Attach listeners filtering by updatedAt > lastSyncedAt (server time) with limit <= 500
            val registrations = mutableListOf<ListenerRegistration>()
            for (colName in SyncCollections.forBusinessType(ctx.businessType)) {
                val state = db.syncStateDao().get(colName)
                val sinceMillis = (state?.lastSyncedAt ?: 0L).let { maxOf(0L, it - 1000L) }
                val reg = gymSubCol(ctx.gymId, colName)
                    .whereGreaterThan("updatedAt", Timestamp(Date(sinceMillis)))
                    .orderBy("updatedAt")
                    .limit(LISTENER_PAGE_LIMIT)
                    .addSnapshotListener(MetadataChanges.EXCLUDE) { snapshot, error ->
                        if (error != null || snapshot == null || snapshot.isEmpty) return@addSnapshotListener
                        val changedDocs = snapshot.documents
                        scope.launch {
                            syncMutex.withLock {
                                val (maxTs, conflict) = applyRemoteDocuments(colName, changedDocs, ctx.email, ctx.gymId)
                                addMetrics(reads = changedDocs.size)
                                if (conflict != null) emitConflict(conflict)
                                val curState = db.syncStateDao().get(colName)
                                    ?: SyncCollectionStateEntity(
                                        collection = colName,
                                        initialPullCompleted = true,
                                        businessId = ctx.gymId
                                    )
                                db.syncStateDao().upsert(
                                    curState.copy(
                                        lastSyncedAt = maxOf(curState.lastSyncedAt, maxTs),
                                        businessId = ctx.gymId
                                    )
                                )
                                prefs.markCloudSyncCompleted(System.currentTimeMillis())
                                onRemoteDataApplied()
                            }
                        }
                    }
                registrations.add(reg)
            }

            val settingsReg = gymSubCol(ctx.gymId, SyncCollections.SETTINGS).document("app")
                .addSnapshotListener(MetadataChanges.EXCLUDE) { snap, error ->
                    if (error != null || snap == null || !snap.exists()) return@addSnapshotListener
                    scope.launch {
                        val local = prefs.getSnapshot()
                        val bundle = CloudSyncMapper.snapshotToSyncedSettings(snap, local) ?: return@launch
                        addMetrics(reads = 1)
                        if (bundle.updatedBy != ctx.email) {
                            prefs.applyRemoteSyncedSettings(
                                profile = bundle.profile,
                                payment = bundle.payment,
                                features = bundle.features,
                                moduleConfig = bundle.moduleConfig,
                                templates = bundle.templates,
                                setupCompleted = bundle.setupCompleted
                            )
                            onRemoteDataApplied()
                        }
                    }
                }
            registrations.add(settingsReg)

            synchronized(listenerLock) {
                activeListeners.addAll(registrations)
                attachedListenerGymId = ctx.gymId
            }
        }
    }

    fun detachListeners() {
        synchronized(listenerLock) {
            activeListeners.forEach { runCatching { it.remove() } }
            activeListeners.clear()
            attachedListenerGymId = null
        }
    }

    // --- LWW Conflict Resolution & Application ---

    suspend fun applyRemoteDocuments(
        collection: String,
        docs: List<DocumentSnapshot>,
        myEmail: String,
        businessId: String = ""
    ): Pair<Long, String?> {
        var maxTs = 0L
        var conflictNotice: String? = null
        val supersededOutboxIds = mutableListOf<String>()

        db.withTransaction {
            for (doc in docs) {
                val remoteUpdated = doc.getTimestamp("updatedAt")?.toDate()?.time
                    ?: (doc.get("updatedAt") as? Number)?.toLong()
                    ?: 0L
                maxTs = maxOf(maxTs, remoteUpdated)
                val remoteActor = (doc.getString("updatedBy") ?: "").trim().lowercase()
                val hadPendingOutbox = db.syncOutboxDao().countForDoc(collection, doc.id) > 0

                if (collection in SyncCollections.APPEND_ONLY) {
                    // Append-only logs: insert only if not already present locally
                    if (!existsLocally(collection, doc.id)) {
                        upsertRemoteDocIntoRoom(collection, doc, businessId)
                    }
                    continue
                }

                val localUpdated = existingLocalUpdatedAt(collection, doc.id)
                // If local clock is skewed ahead (+2d) and no pending outbox edit exists for this doc,
                // trust the cloud server snapshot instead of letting local skewed timestamps block updates.
                if (!hadPendingOutbox || remoteUpdated >= localUpdated) {
                    upsertRemoteDocIntoRoom(collection, doc, businessId)
                    if (hadPendingOutbox && remoteActor.isNotBlank() && remoteActor != myEmail) {
                        supersededOutboxIds.add("$collection:${doc.id}")
                        conflictNotice = "Updated from another device ($remoteActor)"
                    }
                }
            }
            if (supersededOutboxIds.isNotEmpty()) {
                db.syncOutboxDao().deleteByIds(supersededOutboxIds)
            }
        }
        return maxTs to conflictNotice
    }

    private suspend fun existsLocally(collection: String, docId: String): Boolean = when (collection) {
        SyncCollections.PAYMENTS -> db.paymentDao().getById(docId) != null
        SyncCollections.REMINDER_LOGS -> db.reminderLogDao().getAllLogsRaw().any { it.id == docId }
        SyncCollections.FREEZES -> db.freezeDao().getAllRaw().any { it.id == docId }
        SyncCollections.RENEWALS -> db.renewalDao().getAllRaw().any { it.id == docId }
        SyncCollections.SHOP_BILLS -> db.shopBillDao().getAllRaw().any { it.id == docId }
        SyncCollections.SHOP_STOCK_MOVEMENTS -> db.shopStockMovementDao().getAllRaw().any { it.id == docId }
        SyncCollections.SHOP_LEDGER_ENTRIES -> db.shopLedgerDao().getAllRaw().any { it.id == docId }
        else -> existingLocalUpdatedAt(collection, docId) > 0L
    }

    private suspend fun existingLocalUpdatedAt(collection: String, docId: String): Long = when (collection) {
        SyncCollections.PLANS -> db.planDao().getAllPlansRaw().firstOrNull { it.id == docId }?.updatedAt ?: 0L
        SyncCollections.MEMBERS -> db.memberDao().getAllMembersRaw().firstOrNull { it.id == docId }?.updatedAt ?: 0L
        SyncCollections.PAYMENTS -> db.paymentDao().getAllPaymentsRaw().firstOrNull { it.id == docId }?.updatedAt ?: 0L
        SyncCollections.REMINDER_LOGS -> db.reminderLogDao().getAllLogsRaw().firstOrNull { it.id == docId }?.updatedAt ?: 0L
        SyncCollections.ATTENDANCE -> db.attendanceDao().getAllRaw().firstOrNull { it.id == docId }?.updatedAt ?: 0L
        SyncCollections.FREEZES -> db.freezeDao().getAllRaw().firstOrNull { it.id == docId }?.updatedAt ?: 0L
        SyncCollections.RENEWALS -> db.renewalDao().getAllRaw().firstOrNull { it.id == docId }?.updatedAt ?: 0L
        SyncCollections.EXPENSES -> db.expenseDao().getAllRaw().firstOrNull { it.id == docId }?.updatedAt ?: 0L
        SyncCollections.TRAINERS -> db.trainerDao().getAllRaw().firstOrNull { it.id == docId }?.updatedAt ?: 0L
        SyncCollections.BATCHES -> db.batchDao().getAllRaw().firstOrNull { it.id == docId }?.updatedAt ?: 0L
        SyncCollections.ENQUIRIES -> db.enquiryDao().getAllRaw().firstOrNull { it.id == docId }?.updatedAt ?: 0L
        SyncCollections.MEASUREMENTS -> db.measurementDao().getAllRaw().firstOrNull { it.id == docId }?.updatedAt ?: 0L
        SyncCollections.PRODUCTS -> db.productDao().getAllProductsRaw().firstOrNull { it.id == docId }?.updatedAt ?: 0L
        SyncCollections.SALES -> db.productDao().getAllSalesRaw().firstOrNull { it.id == docId }?.updatedAt ?: 0L
        SyncCollections.EXTRAS -> db.extraChargeDao().getAllRaw().firstOrNull { it.id == docId }?.updatedAt ?: 0L
        SyncCollections.SHOP_ITEMS -> db.shopItemDao().getAllRaw().firstOrNull { it.id == docId }?.updatedAt ?: 0L
        SyncCollections.SHOP_STOCK_MOVEMENTS -> db.shopStockMovementDao().getAllRaw().firstOrNull { it.id == docId }?.updatedAt ?: 0L
        SyncCollections.SHOP_CUSTOMERS -> db.shopCustomerDao().getAllRaw().firstOrNull { it.id == docId }?.updatedAt ?: 0L
        SyncCollections.SHOP_BILLS -> db.shopBillDao().getAllRaw().firstOrNull { it.id == docId }?.updatedAt ?: 0L
        SyncCollections.SHOP_LEDGER_ENTRIES -> db.shopLedgerDao().getAllRaw().firstOrNull { it.id == docId }?.updatedAt ?: 0L
        SyncCollections.SHOP_SUPPLIERS -> db.shopSupplierDao().getAllRaw().firstOrNull { it.id == docId }?.updatedAt ?: 0L
        else -> 0L
    }

    private suspend fun upsertRemoteDocIntoRoom(collection: String, doc: DocumentSnapshot, businessId: String) {
        when (collection) {
            SyncCollections.PLANS -> db.planDao().upsert(CloudSyncMapper.snapshotToPlan(doc, businessId))
            SyncCollections.MEMBERS -> {
                val existing = db.memberDao().getAllMembersRaw().firstOrNull { it.id == doc.id }
                db.memberDao().upsert(CloudSyncMapper.snapshotToMember(doc, existing, businessId))
            }
            SyncCollections.PAYMENTS -> db.paymentDao().insert(CloudSyncMapper.snapshotToPayment(doc, businessId))
            SyncCollections.REMINDER_LOGS -> db.reminderLogDao().insert(CloudSyncMapper.snapshotToReminderLog(doc, businessId))
            SyncCollections.ATTENDANCE -> db.attendanceDao().insert(CloudSyncMapper.snapshotToAttendance(doc, businessId))
            SyncCollections.FREEZES -> db.freezeDao().upsert(CloudSyncMapper.snapshotToFreeze(doc, businessId))
            SyncCollections.RENEWALS -> db.renewalDao().insert(CloudSyncMapper.snapshotToRenewal(doc, businessId))
            SyncCollections.EXPENSES -> db.expenseDao().upsert(CloudSyncMapper.snapshotToExpense(doc, businessId))
            SyncCollections.TRAINERS -> {
                val existing = db.trainerDao().getAllRaw().firstOrNull { it.id == doc.id }
                db.trainerDao().upsert(CloudSyncMapper.snapshotToTrainer(doc, existing, businessId))
            }
            SyncCollections.BATCHES -> db.batchDao().upsert(CloudSyncMapper.snapshotToBatch(doc, businessId))
            SyncCollections.ENQUIRIES -> db.enquiryDao().upsert(CloudSyncMapper.snapshotToEnquiry(doc, businessId))
            SyncCollections.MEASUREMENTS -> {
                val existing = db.measurementDao().getAllRaw().firstOrNull { it.id == doc.id }
                db.measurementDao().upsert(CloudSyncMapper.snapshotToMeasurement(doc, existing, businessId))
            }
            SyncCollections.PRODUCTS -> db.productDao().upsertProduct(CloudSyncMapper.snapshotToProduct(doc, businessId))
            SyncCollections.SALES -> db.productDao().insertSale(CloudSyncMapper.snapshotToSale(doc, businessId))
            SyncCollections.EXTRAS -> db.extraChargeDao().insert(CloudSyncMapper.snapshotToExtraCharge(doc, businessId))
            SyncCollections.SHOP_ITEMS -> db.shopItemDao().upsert(CloudSyncMapper.snapshotToShopItem(doc, businessId))
            SyncCollections.SHOP_STOCK_MOVEMENTS -> db.shopStockMovementDao().insert(CloudSyncMapper.snapshotToShopStockMovement(doc, businessId))
            SyncCollections.SHOP_CUSTOMERS -> db.shopCustomerDao().upsert(CloudSyncMapper.snapshotToShopCustomer(doc, businessId))
            SyncCollections.SHOP_BILLS -> db.shopBillDao().upsert(CloudSyncMapper.snapshotToShopBill(doc, businessId))
            SyncCollections.SHOP_LEDGER_ENTRIES -> db.shopLedgerDao().insert(CloudSyncMapper.snapshotToShopLedgerEntry(doc, businessId))
            SyncCollections.SHOP_SUPPLIERS -> db.shopSupplierDao().upsert(CloudSyncMapper.snapshotToShopSupplier(doc, businessId))
        }
    }

    private suspend fun onRemoteDataApplied() {
        val settings = prefs.getSnapshot()
        ReminderScheduler.rescheduleAll(appContext, settings)
        // Ensure notification channels are up-to-date while preventing duplicate same-day alerts via NotificationHelper dedup
        NotificationHelper.ensureChannels(appContext, settings)
    }

    private fun emitConflict(message: String) {
        _uiState.value = _uiState.value.copy(conflictNotice = message)
    }

    suspend fun retryFailedOutbox() {
        db.syncOutboxDao().resetAllFailures()
        syncNow()
    }

    suspend fun getCloudUsageSummary(): CloudUsageSummary = withContext(Dispatchers.IO) {
        val ctx = activeSyncContextOrNull()
        val bizId = ctx?.gymId ?: prefs.getActiveBusinessId()
        val type = ctx?.businessType ?: BusinessType.fromKeyOrNull(prefs.getSnapshot().businessType)
        if (type == null) return@withContext CloudUsageSummary()

        val allowed = SyncCollections.forBusinessType(type).toSet()
        val counts = linkedMapOf<String, Int>()
        var thumbBytes = 0L

        if (type.isShopBusiness) {
            if (SyncCollections.SHOP_ITEMS in allowed) counts[SyncCollections.SHOP_ITEMS] = db.shopItemDao().getAllForBusinessOnce(bizId).size
            if (SyncCollections.SHOP_CUSTOMERS in allowed) counts[SyncCollections.SHOP_CUSTOMERS] = db.shopCustomerDao().getAllForBusinessOnce(bizId).size
            if (SyncCollections.SHOP_STOCK_MOVEMENTS in allowed) counts[SyncCollections.SHOP_STOCK_MOVEMENTS] = db.shopStockMovementDao().getAllRaw().count { !it.deleted && it.businessId == bizId }
            if (SyncCollections.SHOP_BILLS in allowed) counts[SyncCollections.SHOP_BILLS] = db.shopBillDao().getAllRaw().count { !it.deleted && it.businessId == bizId }
            if (SyncCollections.SHOP_LEDGER_ENTRIES in allowed) counts[SyncCollections.SHOP_LEDGER_ENTRIES] = db.shopLedgerDao().getAllRaw().count { !it.deleted && it.businessId == bizId }
            if (SyncCollections.SHOP_SUPPLIERS in allowed) counts[SyncCollections.SHOP_SUPPLIERS] = db.shopSupplierDao().getAllRaw().count { !it.deleted && it.businessId == bizId }
        } else {
            val activeMembers = db.memberDao().getAllMembersRaw().filter { !it.deleted && !it.isSample && it.businessId == bizId }
            if (SyncCollections.MEMBERS in allowed) counts[SyncCollections.MEMBERS] = activeMembers.size
            if (SyncCollections.PAYMENTS in allowed) counts[SyncCollections.PAYMENTS] = db.paymentDao().getAllPaymentsRaw().count { !it.deleted && !it.isSample && it.businessId == bizId }
            if (SyncCollections.PLANS in allowed) counts[SyncCollections.PLANS] = db.planDao().getAllPlansRaw().count { !it.deleted && it.businessId == bizId }
            if (SyncCollections.ATTENDANCE in allowed) counts[SyncCollections.ATTENDANCE] = db.attendanceDao().getAllRaw().count { !it.deleted && it.businessId == bizId }
            if (SyncCollections.EXPENSES in allowed) counts[SyncCollections.EXPENSES] = db.expenseDao().getAllRaw().count { !it.deleted && it.businessId == bizId }
            if (SyncCollections.TRAINERS in allowed) counts[SyncCollections.TRAINERS] = db.trainerDao().getAllRaw().count { !it.deleted && it.businessId == bizId }
            if (SyncCollections.BATCHES in allowed) counts[SyncCollections.BATCHES] = db.batchDao().getAllRaw().count { !it.deleted && it.businessId == bizId }
            if (SyncCollections.ENQUIRIES in allowed) counts[SyncCollections.ENQUIRIES] = db.enquiryDao().getAllRaw().count { !it.deleted && it.businessId == bizId }
            if (SyncCollections.MEASUREMENTS in allowed) counts[SyncCollections.MEASUREMENTS] = db.measurementDao().getAllRaw().count { !it.deleted && it.businessId == bizId }
            if (SyncCollections.PRODUCTS in allowed) counts[SyncCollections.PRODUCTS] = db.productDao().getAllProductsRaw().count { !it.deleted && it.businessId == bizId }
            if (SyncCollections.SALES in allowed) counts[SyncCollections.SALES] = db.productDao().getAllSalesRaw().count { !it.deleted && it.businessId == bizId }
            if (SyncCollections.EXTRAS in allowed) counts[SyncCollections.EXTRAS] = db.extraChargeDao().getAllRaw().count { !it.deleted && it.businessId == bizId }
            thumbBytes = activeMembers.sumOf { (it.photoThumbnailBase64?.length ?: 0).toLong() }
        }
        val total = counts.values.sum()
        CloudUsageSummary(
            totalDocuments = total,
            collectionCounts = counts.filterValues { it > 0 },
            estimatedCloudBytes = total * 700L + thumbBytes
        )
    }

    /**
     * Owner-only hard-delete of all mutable cloud records under gyms/{gymId}/...
     * Chunked to BATCH_WRITE_LIMIT (8) to respect Firestore rule-lookup budget.
     * Note: append-only collections (payments, shopBills, shopStockMovements, shopLedgerEntries,
     * reminderLogs, renewals, freezes, etc.) have `allow update, delete: if false` in
     * firestore.rules and remain immutable audit logs.
     */
    suspend fun deleteMyCloudData(): Result<Int> = withContext(Dispatchers.IO) {
        val ctx = activeSyncContextOrNull()
            ?: return@withContext Result.failure(IllegalStateException("Cloud session not active."))
        if (ctx.role != "owner") {
            return@withContext Result.failure(IllegalStateException("Only the business owner can delete cloud data."))
        }
        syncMutex.withLock {
            return@withLock try {
                _uiState.value = _uiState.value.copy(status = SyncVisualStatus.SYNCING)
                var deletedCount = 0
                for (colName in SyncCollections.mutableForBusinessType(ctx.businessType)) {
                    var lastDoc: DocumentSnapshot? = null
                    while (true) {
                        var query = gymSubCol(ctx.gymId, colName)
                            .orderBy(FieldPath.documentId())
                            .limit(PULL_PAGE_SIZE.toLong())
                        if (lastDoc != null) query = query.startAfter(lastDoc)
                        val snap = query.get().await()
                        addMetrics(reads = snap.size().coerceAtLeast(1))
                        val docs = snap.documents
                        if (docs.isEmpty()) break
                        docs.chunked(BATCH_WRITE_LIMIT).forEach { chunk ->
                            val batch = firestore.batch()
                            chunk.forEach { d -> batch.delete(d.reference) }
                            batch.commit().await()
                            addMetrics(writes = chunk.size)
                            deletedCount += chunk.size
                        }
                        lastDoc = docs.last()
                        if (docs.size < PULL_PAGE_SIZE) break
                    }
                }
                val settingsRef = gymSubCol(ctx.gymId, SyncCollections.SETTINGS).document("app")
                val settingsSnap = settingsRef.get().await().also { addMetrics(reads = 1) }
                if (settingsSnap.exists()) {
                    settingsRef.delete().await()
                    addMetrics(writes = 1)
                    deletedCount++
                }
                db.withTransaction {
                    db.syncOutboxDao().clearAll()
                    db.syncStateDao().clearAll()
                }
                _uiState.value = _uiState.value.copy(status = SyncVisualStatus.IDLE)
                Result.success(deletedCount)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.WRITE, "gyms/${ctx.gymId}/deleteCloud")
                _uiState.value = _uiState.value.copy(status = SyncVisualStatus.ERROR, lastErrorMessage = e.localizedMessage)
                Result.failure(e)
            }
        }
    }

    private fun addMetrics(reads: Int = 0, writes: Int = 0) {
        val cur = _uiState.value
        _uiState.value = cur.copy(
            sessionReads = cur.sessionReads + reads,
            sessionWrites = cur.sessionWrites + writes
        )
    }

    companion object {
        private const val TAG = "CloudSyncRepository"
        const val BATCH_WRITE_LIMIT = 8
        const val PULL_PAGE_SIZE = 200
        const val LISTENER_PAGE_LIMIT = 500L
        const val MAX_AUTO_ATTEMPTS = 5
    }
}
