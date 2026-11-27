package com.example.data.remote

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.base.FirestoreEmulatorTestBase
import com.example.core.config.BusinessType
import com.example.data.backup.BackupAndCsvManager
import com.example.data.datastore.CloudSessionCache
import com.example.data.datastore.GymPreferencesDataStore
import com.example.data.local.GymBookDatabase
import com.example.data.local.SyncCollections
import com.example.data.local.SyncOutboxHelper
import com.example.data.local.entity.MemberEntity
import com.example.data.local.entity.PlanEntity
import com.example.data.local.entity.SyncOutboxEntity
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.Date
import java.util.UUID

class CloudSyncHardeningEmulatorTest : FirestoreEmulatorTestBase() {

    private lateinit var context: Context
    private lateinit var db: GymBookDatabase
    private lateinit var prefs: GymPreferencesDataStore
    private lateinit var backupManager: BackupAndCsvManager
    private lateinit var authRepo: GymCloudAuthRepository
    private lateinit var syncRepo: CloudSyncRepository

    private val adminEmail = "superadmin_hard@gymbook.in"
    private val ownerEmail = "owner_hard@gymbook.in"
    private val staffEmail = "staff_hard@gymbook.in"
    private val otherOwnerEmail = "other_owner_hard@gymbook.in"

    @Before
    fun setUpHardeningEnv(): Unit = runBlocking {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, GymBookDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        prefs = GymPreferencesDataStore(context)
        prefs.resetAllForClearData()
        backupManager = BackupAndCsvManager(context, db, prefs)
        authRepo = GymCloudAuthRepository(firestore, auth)
        syncRepo = CloudSyncRepository(context, db, prefs, backupManager, firestore, auth)

        clearFirestoreViaEmulatorRest()
        seedFirestoreDocViaEmulatorRest(
            "superAdmins/$adminEmail",
            JSONObject().put("note", JSONObject().put("stringValue", "Hardening Admin"))
        )
    }

    @After
    fun tearDownHardeningEnv(): Unit = runBlocking {
        syncRepo.detachListeners()
        db.close()
        prefs.resetAllForClearData()
        Unit
    }

    private suspend fun createSeededGym(
        name: String = "Hardening Gym",
        owner: String = ownerEmail,
        staff: List<String> = listOf(staffEmail),
        businessType: String = "gym",
        paidUntilMillis: Long = System.currentTimeMillis() + 30L * 86_400_000L,
        status: String = "active"
    ): GymDoc {
        signInTestUser(adminEmail, markEmailVerified = true)
        val gym = withTimeout(TIMEOUT_MS) {
            authRepo.createGym(
                name = name,
                ownerEmailRaw = owner,
                staffEmailsRaw = staff,
                plan = "yearly",
                paidUntilMillis = paidUntilMillis,
                brandColor = "blue",
                referralCodeRaw = "HARD${UUID.randomUUID().toString().take(4).uppercase()}",
                referredBy = "",
                notes = "",
                businessType = businessType
            )
        }
        if (status == "suspended") {
            withTimeout(TIMEOUT_MS) { authRepo.updateGymStatus(gym.id, "suspended") }
        }
        return gym
    }

    private suspend fun saveSessionFor(email: String, gym: GymDoc, role: String, type: BusinessType) {
        val now = System.currentTimeMillis()
        prefs.setBusinessType(type.key)
        prefs.setAttachedGymId(gym.id)
        prefs.saveCloudSession(
            CloudSessionCache(
                attachedGymId = gym.id,
                cachedEmail = email,
                cachedRole = role,
                cachedGymId = gym.id,
                cachedGymName = gym.name,
                cachedGymStatus = gym.status,
                cachedBusinessType = type.key,
                cachedPaidUntilMillis = gym.paidUntil?.toDate()?.time ?: (now + 30L * 86_400_000L),
                cachedPlan = gym.plan,
                cachedReferralCode = gym.referralCode,
                lastLicenseCheckMillis = now
            )
        )
    }

    private suspend fun assertPermissionDenied(label: String, block: suspend () -> Unit) {
        var caught: Throwable? = null
        try {
            withTimeout(TIMEOUT_MS) { block() }
        } catch (t: Throwable) {
            caught = t
        }
        val fsEx = caught?.unwrapFirestoreException()
        assertNotNull("$label expected PERMISSION_DENIED but caught $caught", fsEx)
        assertEquals("$label expected PERMISSION_DENIED", FirebaseFirestoreException.Code.PERMISSION_DENIED, fsEx!!.code)
    }

    private fun subDoc(gymId: String, col: String, docId: String) =
        firestore.collection("gyms").document(gymId).collection(col).document(docId)

    @Test
    fun `append_only collections allow create but reject update and delete even for owner`(): Unit = runBlocking {
        val gym = createSeededGym(businessType = "pharmacy")
        signInTestUser(ownerEmail, markEmailVerified = true)
        val now = System.currentTimeMillis()

        val appendPayloads: Map<String, Map<String, Any>> = mapOf(
            "payments" to mapOf(
                "memberId" to "m1",
                "amount" to 150000L,
                "receiptNo" to "GB-1001",
                "type" to "payment",
                "deleted" to false,
                "updatedBy" to ownerEmail,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ),
            "shopBills" to mapOf(
                "billNo" to "BILL-1",
                "itemsJson" to "[{\"id\":\"1\"}]",
                "subtotal" to 10000L,
                "discount" to 0L,
                "gstAmount" to 500L,
                "totalAmount" to 10500L,
                "paidAmount" to 10500L,
                "paymentMode" to "Cash",
                "date" to now,
                "deleted" to false,
                "updatedBy" to ownerEmail,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ),
            "shopStockMovements" to mapOf(
                "itemId" to "item_1",
                "deltaQty" to 5.0,
                "unitCost" to 2500L,
                "date" to now,
                "deleted" to false,
                "updatedBy" to ownerEmail,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ),
            "shopLedgerEntries" to mapOf(
                "customerId" to "cust_1",
                "entryType" to "DEBIT",
                "amount" to 5000L,
                "date" to now,
                "deleted" to false,
                "updatedBy" to ownerEmail,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ),
            "reminderLogs" to mapOf(
                "memberId" to "m1",
                "channel" to "WHATSAPP",
                "amount" to 1500.0,
                "sentAt" to now,
                "deleted" to false,
                "updatedBy" to ownerEmail,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ),
            "freezes" to mapOf(
                "memberId" to "m1",
                "fromDate" to now,
                "toDate" to now + 86_400_000L,
                "daysAdded" to 1,
                "isActive" to true,
                "deleted" to false,
                "updatedBy" to ownerEmail,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ),
            "renewals" to mapOf(
                "memberId" to "m1",
                "oldPlanName" to "Monthly",
                "newPlanName" to "Quarterly",
                "oldDueDate" to now,
                "newDueDate" to now + 30L * 86_400_000L,
                "deleted" to false,
                "updatedBy" to ownerEmail,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ),
            "shopPurchases" to mapOf(
                "supplierId" to "sup_1",
                "billNo" to "PUR-1",
                "totalAmount" to 50000L,
                "paidAmount" to 50000L,
                "date" to now,
                "deleted" to false,
                "updatedBy" to ownerEmail,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ),
            "shopPrescriptions" to mapOf(
                "patientName" to "Ravi Verma",
                "date" to now,
                "deleted" to false,
                "updatedBy" to ownerEmail,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )

        for ((col, payload) in appendPayloads) {
            val ref = subDoc(gym.id, col, "doc_1")
            withTimeout(TIMEOUT_MS) { ref.set(payload).await() }

            // Update must fail even for owner
            assertPermissionDenied("$col update") {
                ref.update(mapOf("deleted" to true, "updatedAt" to FieldValue.serverTimestamp())).await()
            }
            // Delete must fail even for owner
            assertPermissionDenied("$col delete") {
                ref.delete().await()
            }
            // Create with deleted == true must also fail
            val deletedPayload = payload.toMutableMap().apply { put("deleted", true) }
            assertPermissionDenied("$col create deleted=true") {
                subDoc(gym.id, col, "doc_del").set(deletedPayload).await()
            }
        }
    }

    @Test
    fun `staff permissions allow staff mutable writes with deleted=false and block owner-only or deletes`(): Unit = runBlocking {
        val gym = createSeededGym(businessType = "electronics")
        val now = System.currentTimeMillis()

        // Staff signs in
        signInTestUser(staffEmail, markEmailVerified = true)

        // Staff CAN create & update allowed mutable docs (with deleted == false)
        val memberRef = subDoc(gym.id, "members", "mem_staff_1")
        withTimeout(TIMEOUT_MS) {
            memberRef.set(
                mapOf(
                    "memberCode" to "GB-1",
                    "name" to "Staff Member",
                    "joinDate" to now,
                    "nextDueDate" to now + 30L * 86_400_000L,
                    "status" to "ACTIVE",
                    "deleted" to false,
                    "updatedBy" to staffEmail,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
        withTimeout(TIMEOUT_MS) {
            memberRef.update(mapOf("name" to "Staff Member Updated", "updatedAt" to FieldValue.serverTimestamp())).await()
        }

        // Staff CANNOT soft-delete (deleted=true) or hard-delete members
        assertPermissionDenied("staff soft-delete member") {
            memberRef.update(mapOf("deleted" to true, "updatedAt" to FieldValue.serverTimestamp())).await()
        }
        assertPermissionDenied("staff hard-delete member") {
            memberRef.delete().await()
        }

        // Staff CAN create new electronics collections (shopRepairs, shopInstallments, shopSerialUnits, shopDayBook)
        withTimeout(TIMEOUT_MS) {
            subDoc(gym.id, "shopRepairs", "rep_1").set(
                mapOf(
                    "customerName" to "Amit",
                    "deviceModel" to "Pixel 8",
                    "status" to "RECEIVED",
                    "estimatedAmount" to 250000L,
                    "advancePaid" to 50000L,
                    "date" to now,
                    "deleted" to false,
                    "updatedBy" to staffEmail,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            subDoc(gym.id, "shopInstallments", "inst_1").set(
                mapOf(
                    "customerId" to "cust_1",
                    "totalAmount" to 1200000L,
                    "downPayment" to 200000L,
                    "installmentAmount" to 200000L,
                    "totalInstallments" to 5,
                    "paidInstallments" to 0,
                    "status" to "ACTIVE",
                    "nextDueDate" to now + 30L * 86_400_000L,
                    "deleted" to false,
                    "updatedBy" to staffEmail,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            subDoc(gym.id, "shopSerialUnits", "ser_1").set(
                mapOf(
                    "itemId" to "item_1",
                    "serialOrImei" to "IMEI1234567890",
                    "status" to "IN_STOCK",
                    "deleted" to false,
                    "updatedBy" to staffEmail,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            subDoc(gym.id, "shopDayBook", "day_1").set(
                mapOf(
                    "dateDayMillis" to now,
                    "openingCash" to 100000L,
                    "closingCash" to 250000L,
                    "deleted" to false,
                    "updatedBy" to staffEmail,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }

        // Staff CANNOT create owner-only collections (plans, shopItems, expenses, settings)
        assertPermissionDenied("staff create plan") {
            subDoc(gym.id, "plans", "plan_1").set(
                mapOf(
                    "name" to "Gold",
                    "durationValue" to 1,
                    "durationUnit" to "months",
                    "price" to 1000.0,
                    "deleted" to false,
                    "updatedBy" to staffEmail,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
        assertPermissionDenied("staff create shopItem") {
            subDoc(gym.id, "shopItems", "item_1").set(
                mapOf(
                    "name" to "Phone",
                    "purchasePrice" to 1000000L,
                    "salePrice" to 1200000L,
                    "mrp" to 1300000L,
                    "isActive" to true,
                    "deleted" to false,
                    "updatedBy" to staffEmail,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
        assertPermissionDenied("staff write settings") {
            subDoc(gym.id, "settings", "app").set(
                mapOf("accentKey" to "blue", "updatedBy" to staffEmail, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
        }

        // Owner CAN delete mutable docs & write owner-only docs
        signInTestUser(ownerEmail, markEmailVerified = true)
        val planRef = subDoc(gym.id, "plans", "plan_owner_1")
        withTimeout(TIMEOUT_MS) {
            planRef.set(
                mapOf(
                    "name" to "Monthly",
                    "durationValue" to 1,
                    "durationUnit" to "months",
                    "price" to 1500.0,
                    "deleted" to false,
                    "updatedBy" to ownerEmail,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            planRef.delete().await()
            memberRef.delete().await()
        }
    }

    @Test
    fun `tenant isolation, superAdmin subcollection denial, grace period, and email_verified enforcement`(): Unit = runBlocking {
        val graceGym = createSeededGym(
            name = "Grace Gym",
            paidUntilMillis = System.currentTimeMillis() - 3L * 86_400_000L // within 5-day grace!
        )
        val expiredGym = createSeededGym(
            name = "Expired Gym",
            owner = "expired_owner@gymbook.in",
            staff = emptyList(),
            paidUntilMillis = System.currentTimeMillis() - 7L * 86_400_000L // beyond 5-day grace!
        )
        val suspendedGym = createSeededGym(
            name = "Suspended Gym",
            owner = "susp_owner@gymbook.in",
            staff = emptyList(),
            status = "suspended"
        )
        val otherGym = createSeededGym(
            name = "Other Gym",
            owner = otherOwnerEmail,
            staff = emptyList()
        )

        // Grace period (3 days past expiry <= 5d): owner write succeeds!
        signInTestUser(ownerEmail, markEmailVerified = true)
        withTimeout(TIMEOUT_MS) {
            subDoc(graceGym.id, "plans", "p_grace").set(
                mapOf(
                    "name" to "Grace Plan",
                    "durationValue" to 1,
                    "durationUnit" to "months",
                    "price" to 1000.0,
                    "deleted" to false,
                    "updatedBy" to ownerEmail,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }

        // Cross-tenant access fails even for another valid gym owner
        assertPermissionDenied("cross-gym read") {
            firestore.collection("gyms").document(otherGym.id).collection("members").limit(10).get().await()
        }
        assertPermissionDenied("cross-gym write") {
            subDoc(otherGym.id, "plans", "hack_plan").set(
                mapOf(
                    "name" to "Hack",
                    "durationValue" to 1,
                    "durationUnit" to "months",
                    "price" to 1.0,
                    "deleted" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }

        // Unverified email user is rejected even when email matches ownerEmail
        val unverifiedEmail = "unverified_${UUID.randomUUID().toString().take(6)}@gymbook.in"
        val unverifiedGym = createSeededGym(name = "Unverified Gym", owner = unverifiedEmail, staff = emptyList())
        signInTestUser(unverifiedEmail, markEmailVerified = false)
        assertPermissionDenied("unverified email subcollection read") {
            firestore.collection("gyms").document(unverifiedGym.id).collection("plans").limit(10).get().await()
        }

        // Expired (>5d grace) owner rejected
        signInTestUser("expired_owner@gymbook.in", markEmailVerified = true)
        assertPermissionDenied("expired gym write") {
            subDoc(expiredGym.id, "plans", "p_exp").set(
                mapOf(
                    "name" to "Exp",
                    "durationValue" to 1,
                    "durationUnit" to "months",
                    "price" to 500.0,
                    "deleted" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }

        // Suspended gym owner rejected
        signInTestUser("susp_owner@gymbook.in", markEmailVerified = true)
        assertPermissionDenied("suspended gym write") {
            subDoc(suspendedGym.id, "plans", "p_susp").set(
                mapOf(
                    "name" to "Susp",
                    "durationValue" to 1,
                    "durationUnit" to "months",
                    "price" to 500.0,
                    "deleted" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }

        // Super Admin denied read/write on ALL subcollections including new ones
        signInTestUser(adminEmail, markEmailVerified = true)
        for (col in listOf("members", "payments", "shopBills", "shopPurchases", "shopPrescriptions", "shopRepairs", "shopInstallments", "shopSerialUnits", "shopDayBook")) {
            assertPermissionDenied("superAdmin list $col") {
                firestore.collection("gyms").document(graceGym.id).collection(col).limit(10).get().await()
            }
        }
    }

    @Test
    fun `money validation enforces integer paise and allows negative only on adjustment or refund`(): Unit = runBlocking {
        val gym = createSeededGym(businessType = "pharmacy")
        signInTestUser(ownerEmail, markEmailVerified = true)

        // Float amount in payment rejected
        assertPermissionDenied("float payment amount") {
            subDoc(gym.id, "payments", "pay_float").set(
                mapOf(
                    "memberId" to "m1",
                    "amount" to 1500.5,
                    "receiptNo" to "GB-1",
                    "type" to "payment",
                    "deleted" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }

        // Overflow (> 100_000_000_000 paise = 1B rupees) rejected
        assertPermissionDenied("overflow payment amount") {
            subDoc(gym.id, "payments", "pay_over").set(
                mapOf(
                    "memberId" to "m1",
                    "amount" to 100_000_000_001L,
                    "receiptNo" to "GB-2",
                    "type" to "payment",
                    "deleted" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }

        // Negative payment rejected for regular 'payment'
        assertPermissionDenied("negative regular payment") {
            subDoc(gym.id, "payments", "pay_neg").set(
                mapOf(
                    "memberId" to "m1",
                    "amount" to -5000L,
                    "receiptNo" to "GB-3",
                    "type" to "payment",
                    "deleted" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }

        // Negative payment ALLOWED for 'adjustment' and 'refund'
        withTimeout(TIMEOUT_MS) {
            subDoc(gym.id, "payments", "pay_adj").set(
                mapOf(
                    "memberId" to "m1",
                    "amount" to -5000L,
                    "receiptNo" to "GB-ADJ-1",
                    "type" to "adjustment",
                    "deleted" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            subDoc(gym.id, "payments", "pay_ref").set(
                mapOf(
                    "memberId" to "m1",
                    "amount" to -2500L,
                    "receiptNo" to "GB-REF-1",
                    "type" to "refund",
                    "deleted" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }

        // Negative shopItem price rejected
        assertPermissionDenied("negative shopItem salePrice") {
            subDoc(gym.id, "shopItems", "item_neg").set(
                mapOf(
                    "name" to "Bad Item",
                    "purchasePrice" to 1000L,
                    "salePrice" to -100L,
                    "mrp" to 1200L,
                    "isActive" to true,
                    "deleted" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
    }

    @Test
    fun `self_signup caps trial to 15 days, blocks status=active or autoApprove=false, and blocks duplicate signup`(): Unit = runBlocking {
        val selfEmail = "self_${UUID.randomUUID().toString().take(6)}@gymbook.in"
        signInTestUser(selfEmail, markEmailVerified = true)

        // > 15 days trial rejected in batch
        val gBadId = "gym_${UUID.randomUUID().toString().replace("-", "").take(10)}"
        val badCode = "SELF${UUID.randomUUID().toString().take(4).uppercase()}"
        assertPermissionDenied("16d trial self-signup") {
            val batch = firestore.batch()
            batch.set(
                firestore.collection("gyms").document(gBadId),
                mapOf(
                    "name" to "Long Trial",
                    "ownerEmail" to selfEmail,
                    "staffEmails" to emptyList<String>(),
                    "status" to "trial",
                    "businessType" to "gym",
                    "paidUntil" to Timestamp(Date(System.currentTimeMillis() + 16L * 86_400_000L)),
                    "plan" to "trial",
                    "referralCode" to badCode,
                    "referredBy" to "",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                firestore.collection("gymUsers").document(selfEmail),
                mapOf("gymId" to gBadId, "role" to "owner", "createdAt" to FieldValue.serverTimestamp(), "updatedAt" to FieldValue.serverTimestamp())
            )
            batch.set(
                firestore.collection("referralCodes").document(badCode),
                mapOf("gymId" to gBadId, "gymName" to "Long Trial", "createdAt" to FieldValue.serverTimestamp(), "updatedAt" to FieldValue.serverTimestamp())
            )
            batch.commit().await()
        }

        // Valid 14d self-signup succeeds
        val created = withTimeout(TIMEOUT_MS) {
            authRepo.selfSignUpCreateBusiness(
                businessType = BusinessType.GYM,
                defaultBusinessName = "Valid Self Gym",
                trialDays = 14L
            )
        }
        assertEquals("trial", created.status)

        // Second signup with same email rejected (hasGymUser)
        assertPermissionDenied("duplicate self-signup") {
            authRepo.selfSignUpCreateBusiness(
                businessType = BusinessType.TUITION,
                defaultBusinessName = "Duplicate Gym",
                trialDays = 7L
            )
        }

        // When config/app.autoApprove == false, new self-signup fails
        signInTestUser(adminEmail, markEmailVerified = true)
        withTimeout(TIMEOUT_MS) { authRepo.saveAppConfigAdmin("919999999999", autoApprove = false) }
        val blockedEmail = "blocked_${UUID.randomUUID().toString().take(6)}@gymbook.in"
        signInTestUser(blockedEmail, markEmailVerified = true)
        assertPermissionDenied("self-signup when autoApprove=false") {
            authRepo.selfSignUpCreateBusiness(
                businessType = BusinessType.GROCERY,
                defaultBusinessName = "Blocked Kirana",
                trialDays = 14L
            )
        }
    }

    @Test
    fun `query list rules reject missing limit or limit gt 500 and accept limit lte 500`(): Unit = runBlocking {
        val gym = createSeededGym(businessType = "gym")
        signInTestUser(ownerEmail, markEmailVerified = true)

        assertPermissionDenied("list without limit") {
            firestore.collection("gyms").document(gym.id).collection("members").get().await()
        }
        assertPermissionDenied("list with limit=501") {
            firestore.collection("gyms").document(gym.id).collection("members").limit(501).get().await()
        }
        val okSnap = withTimeout(TIMEOUT_MS) {
            firestore.collection("gyms").document(gym.id).collection("members").limit(500).get().await()
        }
        assertNotNull(okSnap)
    }

    @Test
    fun `emulator writeBatch sizes 5, 10, 25, 50 and lookup limits verification`(): Unit = runBlocking {
        val gym = createSeededGym(businessType = "gym")
        signInTestUser(ownerEmail, markEmailVerified = true)
        val now = System.currentTimeMillis()

        val results = linkedMapOf<Int, Boolean>()
        for (size in listOf(5, 10, 25, 50)) {
            val batch = firestore.batch()
            repeat(size) { i ->
                val ref = subDoc(gym.id, "members", "batch_${size}_$i")
                batch.set(
                    ref,
                    mapOf(
                        "memberCode" to "B-${size}-$i",
                        "name" to "Batch Member $i",
                        "joinDate" to now,
                        "nextDueDate" to now + 30L * 86_400_000L,
                        "status" to "ACTIVE",
                        "deleted" to false,
                        "updatedBy" to ownerEmail,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            val passed = try {
                withTimeout(TIMEOUT_MS) { batch.commit().await() }
                true
            } catch (_: Exception) {
                false
            }
            results[size] = passed
        }

        println("EMULATOR_BATCH_TEST_RESULTS: $results (BATCH_WRITE_LIMIT=${CloudSyncRepository.BATCH_WRITE_LIMIT})")
        // Local emulator caches identical get() paths across batch ops, so 5..50 pass;
        // production client stays safely at BATCH_WRITE_LIMIT=8 (8*2=16 <= 20 Cloud Firestore limit).
        assertTrue(results[5] == true)
        assertEquals(8, CloudSyncRepository.BATCH_WRITE_LIMIT)
    }

    @Test
    fun `cloudSyncRepository handles serverTimestamp, PERMISSION_DENIED permanent failure without retry, deleteMyCloudData, and +-2d clock skew`(): Unit = runBlocking {
        val gym = createSeededGym(businessType = "gym")
        saveSessionFor(ownerEmail, gym, "owner", BusinessType.GYM)

        // 1. Seed initial Plan via owner outbox -> sets server createdAt & updatedAt
        signInTestUser(ownerEmail, markEmailVerified = true)
        val p1 = PlanEntity(
            id = "p_sync_1",
            businessId = gym.id,
            name = "Initial Plan",
            durationValue = 1,
            durationUnit = "months",
            price = 1200.0,
            updatedAt = 1000L
        )
        db.planDao().upsert(p1)
        SyncOutboxHelper.enqueuePlan(db, p1)
        assertTrue(withTimeout(TIMEOUT_MS) { syncRepo.pushPendingOutbox() })
        assertTrue(db.syncOutboxDao().getAllRaw().isEmpty())

        val remoteFirst = withTimeout(TIMEOUT_MS) { subDoc(gym.id, "plans", "p_sync_1").get().await() }
        val firstCreatedTs = remoteFirst.getTimestamp("createdAt")
        assertNotNull("Server createdAt must be populated", firstCreatedTs)

        // 2. Subsequent local edit of SAME doc must preserve original server createdAt on update!
        val p1Updated = p1.copy(name = "Updated Plan", price = 1400.0, updatedAt = 2000L)
        db.planDao().upsert(p1Updated)
        SyncOutboxHelper.enqueuePlan(db, p1Updated)
        assertTrue(withTimeout(TIMEOUT_MS) { syncRepo.pushPendingOutbox() })

        val remoteSecond = withTimeout(TIMEOUT_MS) { subDoc(gym.id, "plans", "p_sync_1").get().await() }
        assertEquals("Updated Plan", remoteSecond.getString("name"))
        assertEquals(firstCreatedTs, remoteSecond.getTimestamp("createdAt"))

        // 3. Phone clock +2 days ahead & -2 days behind sync test:
        val twoDaysMs = 2L * 86_400_000L
        val futureClockMs = System.currentTimeMillis() + twoDaysMs
        val mSkewed = MemberEntity(
            id = "m_skew_1",
            businessId = gym.id,
            memberCode = "GB-SKEW",
            name = "Skewed Local Name",
            joinDate = futureClockMs,
            nextDueDate = futureClockMs + 30L * 86_400_000L,
            updatedAt = futureClockMs // +2 days ahead!
        )
        db.memberDao().upsert(mSkewed)
        SyncOutboxHelper.enqueueMember(db, mSkewed)
        assertTrue(withTimeout(TIMEOUT_MS) { syncRepo.pushPendingOutbox() })

        // Remote device updates the same member cleanly using real serverTimestamp()
        withTimeout(TIMEOUT_MS) {
            subDoc(gym.id, "members", "m_skew_1").update(
                mapOf(
                    "name" to "Updated From Normal Phone",
                    "updatedBy" to staffEmail,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
        // Pull on +2d skewed phone (with empty outbox) MUST apply remote server update!
        assertTrue(withTimeout(TIMEOUT_MS) { syncRepo.syncNow() })
        assertEquals("Updated From Normal Phone", db.memberDao().getById("m_skew_1")?.name)

        // -2 days behind local edit also pushes and syncs with server timestamps
        val pastClockMs = System.currentTimeMillis() - twoDaysMs
        val mPast = mSkewed.copy(name = "Past Clock Edit", updatedAt = pastClockMs)
        db.memberDao().upsert(mPast)
        SyncOutboxHelper.enqueueMember(db, mPast)
        assertTrue(withTimeout(TIMEOUT_MS) { syncRepo.pushPendingOutbox() })
        val remoteAfterPast = withTimeout(TIMEOUT_MS) { subDoc(gym.id, "members", "m_skew_1").get().await() }
        assertEquals("Past Clock Edit", remoteAfterPast.getString("name"))

        // 4. PERMISSION_DENIED on outbox item immediately sets permanentFailure=true and returns true (no exponential backoff!)
        // Simulate staff holding an owner-only plan mutation in outbox
        signInTestUser(staffEmail, markEmailVerified = true)
        saveSessionFor(staffEmail, gym, "staff", BusinessType.GYM)
        val forbiddenPlan = p1.copy(id = "p_forbidden", name = "Staff Blocked Plan", updatedAt = System.currentTimeMillis())
        SyncOutboxHelper.enqueuePlan(db, forbiddenPlan)

        val pushResultForPermDenied = withTimeout(TIMEOUT_MS) { syncRepo.pushPendingOutbox() }
        assertTrue(
            "PERMISSION_DENIED must return true so WorkManager does NOT exponential-backoff retry",
            pushResultForPermDenied
        )
        val failedRows = db.syncOutboxDao().getAllRaw()
        assertEquals(1, failedRows.size)
        assertTrue(failedRows.first().permanentFailure)
        assertFalse(failedRows.first().lastError.isNullOrBlank())
        assertTrue(db.syncOutboxDao().getPendingBatch(10).isEmpty())

        // Retry button action resets failure and succeeds once owner executes it
        signInTestUser(ownerEmail, markEmailVerified = true)
        saveSessionFor(ownerEmail, gym, "owner", BusinessType.GYM)
        withTimeout(TIMEOUT_MS) { syncRepo.retryFailedOutbox() }
        assertTrue(db.syncOutboxDao().getAllRaw().isEmpty())

        // 5. Owner deleteMyCloudData hard-deletes mutable docs in batches of 8 while leaving payments untouched
        withTimeout(TIMEOUT_MS) {
            subDoc(gym.id, "payments", "pay_keep").set(
                mapOf(
                    "memberId" to "m_skew_1",
                    "amount" to 100000L,
                    "receiptNo" to "GB-KEEP-1",
                    "type" to "payment",
                    "deleted" to false,
                    "updatedBy" to ownerEmail,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
        val deleteRes = withTimeout(TIMEOUT_MS) { syncRepo.deleteMyCloudData() }
        assertTrue("deleteMyCloudData should succeed: $deleteRes", deleteRes.isSuccess)
        assertTrue((deleteRes.getOrNull() ?: 0) >= 2)
        assertFalse(withTimeout(TIMEOUT_MS) { subDoc(gym.id, "plans", "p_sync_1").get().await() }.exists())
        assertTrue(withTimeout(TIMEOUT_MS) { subDoc(gym.id, "payments", "pay_keep").get().await() }.exists())
    }

    private companion object {
        const val TIMEOUT_MS = 10000L
    }
}
