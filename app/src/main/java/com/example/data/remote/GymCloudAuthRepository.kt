package com.example.data.remote

import android.content.Context
import com.example.R
import com.example.core.config.BusinessType
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot.ServerTimestampBehavior
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.Date
import java.util.UUID

sealed interface AccountResolution {
    data class SuperAdmin(
        val email: String,
        val config: AppConfigDoc?
    ) : AccountResolution

    data class GymAuthorized(
        val email: String,
        val gymUser: GymUserDoc,
        val gym: GymDoc,
        val config: AppConfigDoc?
    ) : AccountResolution

    data class Unauthorized(
        val uid: String,
        val email: String,
        val existingRequest: AccessRequestDoc?,
        val config: AppConfigDoc?
    ) : AccountResolution
}

enum class LicenseStatus {
    VALID,
    GRACE_PERIOD,
    EXPIRED,
    SUSPENDED,
    OFFLINE_VERIFY_REQUIRED
}

data class LicenseEvaluation(
    val status: LicenseStatus,
    val graceDaysRemaining: Int = 0
)

class DuplicateGymUserException(val conflictingEmail: String) :
    IllegalStateException("User already assigned to a gym: $conflictingEmail")

class RequestNotPendingException(val currentStatus: String) :
    IllegalStateException("Request is no longer pending (status=$currentStatus)")

class GymCloudAuthRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        ),
        Firebase.auth
    )

    private fun requireSignedInEmail(): Pair<String, String> {
        val user = auth.currentUser
            ?: throw IllegalStateException("User must be signed in with Google before accessing cloud.")
        val email = normalizeEmail(user.email)
        require(email.isNotBlank()) { "Authenticated user has no email." }
        return user.uid to email
    }

    suspend fun resolveCurrentAccount(): AccountResolution {
        val (uid, email) = requireSignedInEmail()
        val config = fetchAppConfigOrNull()

        val superAdminPath = "superAdmins/$email"
        val isSuper = try {
            db.collection("superAdmins").document(email).get().await().exists()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, superAdminPath)
            false
        }
        if (isSuper) {
            return AccountResolution.SuperAdmin(email = email, config = config)
        }

        val gymUserPath = "gymUsers/$email"
        val gymUserSnap = try {
            db.collection("gymUsers").document(email).get().await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, gymUserPath)
            throw e
        }

        if (gymUserSnap.exists()) {
            val gymUser = gymUserSnap.toObject(GymUserDoc::class.java, ServerTimestampBehavior.ESTIMATE)
                ?: GymUserDoc(email = email)
            val gymPath = "gyms/${gymUser.gymId}"
            val gymSnap = try {
                db.collection("gyms").document(gymUser.gymId).get().await()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.GET, gymPath)
                throw e
            }
            val gymDoc = gymSnap.toObject(GymDoc::class.java, ServerTimestampBehavior.ESTIMATE)
                ?: throw IllegalStateException("Gym record not found for ${gymUser.gymId}")
            return AccountResolution.GymAuthorized(
                email = email,
                gymUser = gymUser,
                gym = gymDoc,
                config = config
            )
        }

        val reqPath = "accessRequests/$uid"
        val reqDoc = try {
            db.collection("accessRequests").document(uid).get().await()
                .toObject(AccessRequestDoc::class.java, ServerTimestampBehavior.ESTIMATE)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, reqPath)
            null
        }
        return AccountResolution.Unauthorized(
            uid = uid,
            email = email,
            existingRequest = reqDoc,
            config = config
        )
    }

    suspend fun fetchGym(gymId: String): GymDoc? {
        requireSignedInEmail()
        val path = "gyms/$gymId"
        return try {
            db.collection("gyms").document(gymId).get().await()
                .toObject(GymDoc::class.java, ServerTimestampBehavior.ESTIMATE)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            throw e
        }
    }

    suspend fun fetchAppConfigOrNull(): AppConfigDoc? {
        if (auth.currentUser == null) return null
        val path = "config/app"
        return try {
            val snap = db.collection("config").document("app").get().await()
            AppUpdateEvaluator.parseAppConfigSnapshot(snap)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            null
        }
    }

    suspend fun fetchAppConfigForUpdateCheck(): AppConfigFetchOutcome {
        if (auth.currentUser == null) {
            return AppConfigFetchOutcome.Failure(IllegalStateException("Not signed in"))
        }
        val path = "config/app"
        return try {
            val snap = db.collection("config").document("app").get(Source.SERVER).await()
            AppConfigFetchOutcome.Success(AppUpdateEvaluator.parseAppConfigSnapshot(snap))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            AppConfigFetchOutcome.Failure(e)
        }
    }

    suspend fun submitOrUpdateAccessRequest(
        name: String,
        gymName: String,
        phone: String,
        city: String,
        referralCode: String,
        businessType: String
    ): AccessRequestDoc {
        val (uid, email) = requireSignedInEmail()
        val path = "accessRequests/$uid"
        val ref = db.collection("accessRequests").document(uid)
        val normCode = normalizeReferralCode(referralCode)
        val cleanName = name.trim().take(100)
        val cleanGym = gymName.trim().take(120)
        val cleanPhone = phone.trim().take(24)
        val cleanCity = city.trim().take(80)
        val cleanType = BusinessType.fromKeyOrNull(businessType)?.key
            ?: throw IllegalArgumentException("Valid businessType is required.")

        return try {
            val existing = ref.get().await()
            if (existing.exists() && existing.getString("status") == "pending") {
                val updateMap = mapOf(
                    "name" to cleanName,
                    "gymName" to cleanGym,
                    "phone" to cleanPhone,
                    "city" to cleanCity,
                    "businessType" to cleanType,
                    "referralCode" to normCode,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                ref.update(updateMap).await()
            } else {
                val createMap = mapOf(
                    "uid" to uid,
                    "name" to cleanName,
                    "gymName" to cleanGym,
                    "phone" to cleanPhone,
                    "city" to cleanCity,
                    "email" to email,
                    "businessType" to cleanType,
                    "referralCode" to normCode,
                    "status" to "pending",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                ref.set(createMap).await()
            }
            ref.get().await().toObject(AccessRequestDoc::class.java, ServerTimestampBehavior.ESTIMATE)
                ?: AccessRequestDoc(
                    id = uid,
                    uid = uid,
                    name = cleanName,
                    gymName = cleanGym,
                    phone = cleanPhone,
                    city = cleanCity,
                    email = email,
                    businessType = cleanType,
                    referralCode = normCode,
                    status = "pending"
                )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            throw e
        }
    }

    suspend fun selfSignUpCreateBusiness(
        businessType: BusinessType,
        defaultBusinessName: String,
        trialDays: Long = 14L
    ): GymDoc {
        val (_, email) = requireSignedInEmail()
        val cleanName = defaultBusinessName.trim().ifBlank { businessType.titleEn }.take(100)
        val safeTrialDays = trialDays.coerceIn(1L, 14L)
        val paidUntilMs = System.currentTimeMillis() + safeTrialDays * DAY_MS - 60_000L
        val paidUntilTs = Timestamp(Date(paidUntilMs))
        val gymId = "gym_${UUID.randomUUID().toString().replace("-", "").take(12)}"
        val referralCode = generateUniqueReferralCode(cleanName)

        val gymMap = mapOf(
            "name" to cleanName,
            "ownerEmail" to email,
            "staffEmails" to emptyList<String>(),
            "status" to "trial",
            "businessType" to businessType.key,
            "paidUntil" to paidUntilTs,
            "plan" to "trial",
            "brandColor" to "blue",
            "referralCode" to referralCode,
            "referredBy" to "",
            "notes" to "",
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )

        val path = "gyms/$gymId"
        return try {
            val batch = db.batch()
            batch.set(db.collection("gyms").document(gymId), gymMap)
            batch.set(
                db.collection("gymUsers").document(email),
                mapOf(
                    "gymId" to gymId,
                    "role" to "owner",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                db.collection("referralCodes").document(referralCode),
                mapOf(
                    "gymId" to gymId,
                    "gymName" to cleanName,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            db.collection("gyms").document(gymId).get().await()
                .toObject(GymDoc::class.java, ServerTimestampBehavior.ESTIMATE)
                ?: GymDoc(
                    id = gymId,
                    name = cleanName,
                    ownerEmail = email,
                    staffEmails = emptyList(),
                    status = "trial",
                    businessType = businessType.key,
                    paidUntil = paidUntilTs,
                    plan = "trial",
                    brandColor = "blue",
                    referralCode = referralCode,
                    referredBy = ""
                )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            throw e
        }
    }

    suspend fun updateOwnerBusinessProfileOnCloud(
        gymId: String,
        name: String,
        address: String,
        phone: String,
        gstNumber: String,
        drugLicenceNo: String,
        gstEnabled: Boolean
    ) {
        if (auth.currentUser == null || gymId.isBlank()) return
        val path = "gyms/$gymId"
        val cleanName = name.trim().take(100)
        if (cleanName.isBlank()) return
        try {
            db.collection("gyms").document(gymId)
                .update(
                    mapOf(
                        "name" to cleanName,
                        "address" to address.trim().take(300),
                        "phone" to phone.trim().take(24),
                        "gstNumber" to gstNumber.trim().take(32),
                        "drugLicenceNo" to drugLicenceNo.trim().take(64),
                        "gstEnabled" to gstEnabled,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
        }
    }

    // --- SUPER ADMIN OPERATIONS ---

    fun observeAllGyms(): Flow<List<GymDoc>> {
        val path = "gyms"
        return db.collection(path)
            .limit(QUERY_LIST_LIMIT)
            .snapshots(MetadataChanges.EXCLUDE)
            .map { snapshot ->
                snapshot.toObjects(GymDoc::class.java, ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.name.lowercase() }
            }
            .catch { error ->
                val fsErr = generateSequence(error) { it.cause }
                    .filterIsInstance<com.google.firebase.firestore.FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                if (auth.currentUser != null) {
                    handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                }
                throw error
            }
    }

    suspend fun getPendingAccessRequestsCount(): Int {
        requireSignedInEmail()
        val path = "accessRequests"
        return try {
            db.collection(path)
                .whereEqualTo("status", "pending")
                .limit(QUERY_LIST_LIMIT)
                .get()
                .await()
                .size()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            0
        }
    }

    fun observeAccessRequests(): Flow<List<AccessRequestDoc>> {
        val path = "accessRequests"
        return db.collection(path)
            .limit(QUERY_LIST_LIMIT)
            .snapshots(MetadataChanges.EXCLUDE)
            .map { snapshot ->
                snapshot.toObjects(AccessRequestDoc::class.java, ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { req ->
                        req.createdAt?.toDate()?.time ?: req.updatedAt?.toDate()?.time ?: 0L
                    }
            }
            .catch { error ->
                val fsErr = generateSequence(error) { it.cause }
                    .filterIsInstance<com.google.firebase.firestore.FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                if (auth.currentUser != null) {
                    handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                }
                throw error
            }
    }

    suspend fun fetchAllAccessRequests(): List<AccessRequestDoc> {
        requireSignedInEmail()
        val path = "accessRequests"
        return try {
            db.collection(path)
                .limit(QUERY_LIST_LIMIT)
                .get()
                .await()
                .toObjects(AccessRequestDoc::class.java, ServerTimestampBehavior.ESTIMATE)
                .sortedByDescending { req ->
                    req.createdAt?.toDate()?.time ?: req.updatedAt?.toDate()?.time ?: 0L
                }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            throw e
        }
    }

    suspend fun lookupReferralCodes(codes: Set<String>): Map<String, String> {
        if (auth.currentUser == null) return emptyMap()
        val normalized = codes.map { normalizeReferralCode(it) }.filter { it.length >= 3 }.distinct()
        if (normalized.isEmpty()) return emptyMap()
        val result = LinkedHashMap<String, String>()
        for (code in normalized) {
            val path = "referralCodes/$code"
            try {
                val snap = db.collection("referralCodes").document(code).get().await()
                if (snap.exists()) {
                    val gymName = snap.getString("gymName").orEmpty()
                    if (gymName.isNotBlank()) {
                        result[code] = gymName
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.GET, path)
            }
        }
        return result
    }

    private suspend fun generateUniqueReferralCode(gymName: String): String {
        val alphaNum = gymName.uppercase(java.util.Locale.US).filter { it in 'A'..'Z' || it in '0'..'9' }
        val prefix = (alphaNum.take(4)).padEnd(4, 'G')
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        repeat(6) {
            val suffix = buildString {
                repeat(4) { append(chars.random()) }
            }
            val candidate = "$prefix$suffix"
            val exists = db.collection("referralCodes").document(candidate).get().await().exists()
            if (!exists) return candidate
        }
        return "GB${UUID.randomUUID().toString().replace("-", "").take(6).uppercase(java.util.Locale.US)}"
    }

    suspend fun approveAccessRequestAndCreateGym(
        request: AccessRequestDoc,
        gymName: String,
        ownerEmailRaw: String,
        staffEmailsRaw: List<String>,
        plan: String,
        paidUntilMillis: Long,
        brandColor: String,
        businessType: String = request.businessType
    ): GymDoc {
        requireSignedInEmail()
        val reqUid = request.uid.ifBlank { request.id }
        require(reqUid.isNotBlank()) { "Access request UID is missing." }
        val cleanGymName = gymName.trim().take(100)
        require(cleanGymName.isNotBlank()) { "Business name is required." }

        val ownerEmail = normalizeEmail(ownerEmailRaw)
        require(ownerEmail.contains("@") && ownerEmail.length >= 5) { "Valid owner email is required." }

        val staffEmails = staffEmailsRaw
            .map { normalizeEmail(it) }
            .filter { it.isNotBlank() && it != ownerEmail }
            .distinct()
            .take(20)

        val reqRef = db.collection("accessRequests").document(reqUid)
        val reqSnap = try {
            reqRef.get().await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, reqRef.path)
            throw e
        }
        val currentStatus = reqSnap.getString("status") ?: "missing"
        if (!reqSnap.exists() || currentStatus != "pending") {
            throw RequestNotPendingException(currentStatus)
        }

        // Prevent duplicate gym user assignments
        val ownerUserRef = db.collection("gymUsers").document(ownerEmail)
        val ownerExists = try {
            ownerUserRef.get().await().exists()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, ownerUserRef.path)
            throw e
        }
        if (ownerExists) {
            throw DuplicateGymUserException(ownerEmail)
        }
        for (staff in staffEmails) {
            val staffRef = db.collection("gymUsers").document(staff)
            val staffExists = try {
                staffRef.get().await().exists()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.GET, staffRef.path)
                throw e
            }
            if (staffExists) {
                throw DuplicateGymUserException(staff)
            }
        }

        val gymId = "gym_${UUID.randomUUID().toString().replace("-", "").take(12)}"
        val generatedReferralCode = generateUniqueReferralCode(cleanGymName)

        val reqCode = normalizeReferralCode(request.referralCode)
        val referredByGymId = if (reqCode.length >= 3) {
            try {
                val refSnap = db.collection("referralCodes").document(reqCode).get().await()
                val refGymId = if (refSnap.exists()) refSnap.getString("gymId").orEmpty() else ""
                if (refGymId.isNotBlank() && refGymId != gymId) refGymId else ""
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                ""
            }
        } else {
            ""
        }

        val paidUntilTs = Timestamp(Date(paidUntilMillis))
        val cleanPlan = plan.trim().ifBlank { "trial" }.take(40)
        val cleanBrandColor = brandColor.trim().ifBlank { "blue" }.take(20)
        val cleanType = BusinessType.fromKeyOrNull(businessType)?.key
            ?: throw IllegalArgumentException("Valid businessType is required.")
        val initialStatus = if (cleanPlan == "trial") "trial" else "active"

        val gymMap = mapOf(
            "name" to cleanGymName,
            "ownerEmail" to ownerEmail,
            "staffEmails" to staffEmails,
            "status" to initialStatus,
            "businessType" to cleanType,
            "paidUntil" to paidUntilTs,
            "plan" to cleanPlan,
            "brandColor" to cleanBrandColor,
            "referralCode" to generatedReferralCode,
            "referredBy" to referredByGymId,
            "notes" to "",
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )

        val path = "gyms/$gymId"
        return try {
            val batch = db.batch()
            batch.set(db.collection("gyms").document(gymId), gymMap)
            batch.set(
                db.collection("referralCodes").document(generatedReferralCode),
                mapOf(
                    "gymId" to gymId,
                    "gymName" to cleanGymName,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                ownerUserRef,
                mapOf(
                    "gymId" to gymId,
                    "role" to "owner",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            staffEmails.forEach { staff ->
                batch.set(
                    db.collection("gymUsers").document(staff),
                    mapOf(
                        "gymId" to gymId,
                        "role" to "staff",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.update(
                reqRef,
                mapOf(
                    "status" to "approved",
                    "approvedAt" to FieldValue.serverTimestamp(),
                    "gymId" to gymId,
                    "businessType" to cleanType,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            db.collection("gyms").document(gymId).get().await()
                .toObject(GymDoc::class.java, ServerTimestampBehavior.ESTIMATE)
                ?: GymDoc(
                    id = gymId,
                    name = cleanGymName,
                    ownerEmail = ownerEmail,
                    staffEmails = staffEmails,
                    status = initialStatus,
                    businessType = cleanType,
                    paidUntil = paidUntilTs,
                    plan = cleanPlan,
                    brandColor = cleanBrandColor,
                    referralCode = generatedReferralCode,
                    referredBy = referredByGymId
                )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            throw e
        }
    }

    suspend fun rejectAccessRequest(uid: String, reason: String) {
        requireSignedInEmail()
        require(uid.isNotBlank())
        val reqRef = db.collection("accessRequests").document(uid)
        try {
            val snap = reqRef.get().await()
            val status = snap.getString("status") ?: "missing"
            if (!snap.exists() || status != "pending") {
                throw RequestNotPendingException(status)
            }
            reqRef.update(
                mapOf(
                    "status" to "rejected",
                    "rejectionReason" to reason.trim().take(300),
                    "rejectedAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, reqRef.path)
            throw e
        }
    }

    suspend fun reopenAccessRequest(uid: String) {
        requireSignedInEmail()
        require(uid.isNotBlank())
        val reqRef = db.collection("accessRequests").document(uid)
        try {
            val snap = reqRef.get().await()
            val status = snap.getString("status") ?: "missing"
            if (!snap.exists() || status != "rejected") {
                throw RequestNotPendingException(status)
            }
            reqRef.update(
                mapOf(
                    "status" to "pending",
                    "rejectionReason" to "",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, reqRef.path)
            throw e
        }
    }

    suspend fun createGym(
        name: String,
        ownerEmailRaw: String,
        staffEmailsRaw: List<String>,
        plan: String,
        paidUntilMillis: Long,
        brandColor: String,
        referralCodeRaw: String,
        referredBy: String,
        notes: String,
        businessType: String
    ): GymDoc {
        requireSignedInEmail()
        val gymId = "gym_${UUID.randomUUID().toString().replace("-", "").take(12)}"
        val ownerEmail = normalizeEmail(ownerEmailRaw)
        val staffEmails = staffEmailsRaw
            .map { normalizeEmail(it) }
            .filter { it.isNotBlank() && it != ownerEmail }
            .distinct()
            .take(20)
        val referralCode = normalizeReferralCode(referralCodeRaw)
        val paidUntilTs = Timestamp(Date(paidUntilMillis))
        val cleanPlan = plan.trim().ifBlank { "monthly" }.take(40)
        val cleanType = BusinessType.fromKeyOrNull(businessType)?.key
            ?: throw IllegalArgumentException("Valid businessType is required.")

        val gymMap = mapOf(
            "name" to name.trim().take(100),
            "ownerEmail" to ownerEmail,
            "staffEmails" to staffEmails,
            "status" to if (cleanPlan == "trial") "trial" else "active",
            "businessType" to cleanType,
            "paidUntil" to paidUntilTs,
            "plan" to cleanPlan,
            "brandColor" to brandColor.trim().ifBlank { "blue" }.take(20),
            "referralCode" to referralCode,
            "referredBy" to referredBy.trim().take(128),
            "notes" to notes.trim().take(1000),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )

        val ownerExists = db.collection("gymUsers").document(ownerEmail).get().await().exists()
        val staffExistsMap = staffEmails.associateWith { email ->
            db.collection("gymUsers").document(email).get().await().exists()
        }
        val refCodeExists = if (referralCode.isNotBlank()) {
            db.collection("referralCodes").document(referralCode).get().await().exists()
        } else false

        val path = "gyms/$gymId"
        return try {
            val batch = db.batch()
            batch.set(db.collection("gyms").document(gymId), gymMap)

            val ownerRef = db.collection("gymUsers").document(ownerEmail)
            if (ownerExists) {
                batch.update(
                    ownerRef,
                    mapOf("gymId" to gymId, "role" to "owner", "updatedAt" to FieldValue.serverTimestamp())
                )
            } else {
                batch.set(
                    ownerRef,
                    mapOf(
                        "gymId" to gymId,
                        "role" to "owner",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            staffEmails.forEach { staff ->
                val staffRef = db.collection("gymUsers").document(staff)
                if (staffExistsMap[staff] == true) {
                    batch.update(
                        staffRef,
                        mapOf("gymId" to gymId, "role" to "staff", "updatedAt" to FieldValue.serverTimestamp())
                    )
                } else {
                    batch.set(
                        staffRef,
                        mapOf(
                            "gymId" to gymId,
                            "role" to "staff",
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }

            if (referralCode.isNotBlank()) {
                val codeRef = db.collection("referralCodes").document(referralCode)
                if (refCodeExists) {
                    batch.update(
                        codeRef,
                        mapOf("gymId" to gymId, "gymName" to name.trim().take(100), "updatedAt" to FieldValue.serverTimestamp())
                    )
                } else {
                    batch.set(
                        codeRef,
                        mapOf(
                            "gymId" to gymId,
                            "gymName" to name.trim().take(100),
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }

            batch.commit().await()
            db.collection("gyms").document(gymId).get().await()
                .toObject(GymDoc::class.java, ServerTimestampBehavior.ESTIMATE)
                ?: GymDoc(id = gymId, name = name.trim(), ownerEmail = ownerEmail, staffEmails = staffEmails)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            throw e
        }
    }

    suspend fun updateGymAdmin(
        existingGym: GymDoc,
        newName: String,
        newOwnerEmailRaw: String,
        newStaffEmailsRaw: List<String>,
        newStatus: String,
        newPaidUntilMillis: Long,
        newPlan: String,
        newBrandColor: String,
        newReferralCodeRaw: String,
        newReferredBy: String,
        newNotes: String,
        newBusinessType: String = existingGym.businessType
    ) {
        requireSignedInEmail()
        val gymId = existingGym.id
        require(gymId.isNotBlank())
        val path = "gyms/$gymId"

        val oldOwner = normalizeEmail(existingGym.ownerEmail)
        val newOwner = normalizeEmail(newOwnerEmailRaw)
        val oldStaff = existingGym.staffEmails.map { normalizeEmail(it) }.filter { it.isNotBlank() }.toSet()
        val newStaff = newStaffEmailsRaw
            .map { normalizeEmail(it) }
            .filter { it.isNotBlank() && it != newOwner }
            .distinct()
            .take(20)
        val newStaffSet = newStaff.toSet()

        val oldCode = normalizeReferralCode(existingGym.referralCode)
        val newCode = normalizeReferralCode(newReferralCodeRaw)

        val ownerDocExists = db.collection("gymUsers").document(newOwner).get().await().exists()
        val addedStaff = newStaffSet - oldStaff
        val addedStaffExists = addedStaff.associateWith { email ->
            db.collection("gymUsers").document(email).get().await().exists()
        }
        val newCodeExists = if (newCode.isNotBlank()) {
            db.collection("referralCodes").document(newCode).get().await().exists()
        } else false

        val safeStatus = when (newStatus) {
            "suspended" -> "suspended"
            "trial" -> "trial"
            else -> "active"
        }

        try {
            val batch = db.batch()
            val gymUpdates = mapOf(
                "name" to newName.trim().take(100),
                "ownerEmail" to newOwner,
                "staffEmails" to newStaff,
                "status" to safeStatus,
                "businessType" to (BusinessType.fromKeyOrNull(newBusinessType)?.key
                    ?: throw IllegalArgumentException("Valid businessType is required.")),
                "paidUntil" to Timestamp(Date(newPaidUntilMillis)),
                "plan" to newPlan.trim().ifBlank { "monthly" }.take(40),
                "brandColor" to newBrandColor.trim().ifBlank { "blue" }.take(20),
                "referralCode" to newCode,
                "referredBy" to newReferredBy.trim().take(128),
                "notes" to newNotes.trim().take(1000),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            batch.update(db.collection("gyms").document(gymId), gymUpdates)

            if (oldOwner.isNotBlank() && oldOwner != newOwner && oldOwner !in newStaffSet) {
                batch.delete(db.collection("gymUsers").document(oldOwner))
            }
            val removedStaff = oldStaff - newStaffSet - setOf(newOwner)
            removedStaff.forEach { removed ->
                batch.delete(db.collection("gymUsers").document(removed))
            }

            val newOwnerRef = db.collection("gymUsers").document(newOwner)
            if (ownerDocExists) {
                batch.update(
                    newOwnerRef,
                    mapOf("gymId" to gymId, "role" to "owner", "updatedAt" to FieldValue.serverTimestamp())
                )
            } else {
                batch.set(
                    newOwnerRef,
                    mapOf(
                        "gymId" to gymId,
                        "role" to "owner",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            addedStaff.forEach { staff ->
                val staffRef = db.collection("gymUsers").document(staff)
                if (addedStaffExists[staff] == true) {
                    batch.update(
                        staffRef,
                        mapOf("gymId" to gymId, "role" to "staff", "updatedAt" to FieldValue.serverTimestamp())
                    )
                } else {
                    batch.set(
                        staffRef,
                        mapOf(
                            "gymId" to gymId,
                            "role" to "staff",
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }

            if (oldCode.isNotBlank() && oldCode != newCode) {
                batch.delete(db.collection("referralCodes").document(oldCode))
            }
            if (newCode.isNotBlank()) {
                val codeRef = db.collection("referralCodes").document(newCode)
                if (newCodeExists) {
                    batch.update(
                        codeRef,
                        mapOf(
                            "gymId" to gymId,
                            "gymName" to newName.trim().take(100),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                } else {
                    batch.set(
                        codeRef,
                        mapOf(
                            "gymId" to gymId,
                            "gymName" to newName.trim().take(100),
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }

            batch.commit().await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            throw e
        }
    }

    suspend fun updateGymStatus(gymId: String, status: String) {
        requireSignedInEmail()
        val path = "gyms/$gymId"
        try {
            db.collection("gyms").document(gymId)
                .update(
                    mapOf(
                        "status" to if (status == "suspended") "suspended" else "active",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            throw e
        }
    }

    suspend fun extendGymPaidUntil(gymId: String, newPaidUntilMillis: Long) {
        requireSignedInEmail()
        val path = "gyms/$gymId"
        try {
            db.collection("gyms").document(gymId)
                .update(
                    mapOf(
                        "paidUntil" to Timestamp(Date(newPaidUntilMillis)),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            throw e
        }
    }

    suspend fun saveAppConfigAdmin(supportWhatsApp: String, autoApprove: Boolean) {
        requireSignedInEmail()
        val path = "config/app"
        val docRef = db.collection("config").document("app")
        val cleanPhone = supportWhatsApp.filter { it.isDigit() || it == '+' }.take(24)
        try {
            val exists = docRef.get().await().exists()
            if (exists) {
                docRef.update(
                    mapOf(
                        "supportWhatsApp" to cleanPhone,
                        "autoApprove" to autoApprove,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "supportWhatsApp" to cleanPhone,
                        "autoApprove" to autoApprove,
                        "trialDays" to 14L,
                        "rewardMonths" to 1L,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            throw e
        }
    }

    suspend fun saveSupportWhatsApp(supportWhatsApp: String) {
        val currentAuto = fetchAppConfigOrNull()?.autoApprove ?: true
        saveAppConfigAdmin(supportWhatsApp, currentAuto)
    }

    companion object {
        const val GRACE_PERIOD_DAYS = 5L
        const val OFFLINE_VERIFY_LIMIT_DAYS = 7L
        const val QUERY_LIST_LIMIT = 500L
        private const val DAY_MS = 86_400_000L

        fun evaluateLicense(
            status: String,
            paidUntilMillis: Long,
            lastLicenseCheckMillis: Long,
            nowMillis: Long = System.currentTimeMillis()
        ): LicenseEvaluation {
            if (status == "suspended") {
                return LicenseEvaluation(LicenseStatus.SUSPENDED, 0)
            }
            if (lastLicenseCheckMillis > 0L && nowMillis - lastLicenseCheckMillis > OFFLINE_VERIFY_LIMIT_DAYS * DAY_MS) {
                return LicenseEvaluation(LicenseStatus.OFFLINE_VERIFY_REQUIRED, 0)
            }
            if (paidUntilMillis > 0L) {
                if (nowMillis <= paidUntilMillis) {
                    return LicenseEvaluation(LicenseStatus.VALID, 0)
                }
                val graceDeadline = paidUntilMillis + GRACE_PERIOD_DAYS * DAY_MS
                if (nowMillis <= graceDeadline) {
                    val remainingDays = (((graceDeadline - nowMillis) + DAY_MS - 1L) / DAY_MS).toInt().coerceIn(1, 5)
                    return LicenseEvaluation(LicenseStatus.GRACE_PERIOD, remainingDays)
                }
                return LicenseEvaluation(LicenseStatus.EXPIRED, 0)
            }
            return LicenseEvaluation(LicenseStatus.VALID, 0)
        }
    }
}
