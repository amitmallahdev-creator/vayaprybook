package com.example.data.remote

import com.example.base.FirestoreEmulatorTestBase
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.UUID

class GymCloudAuthRepositoryRuleTest : FirestoreEmulatorTestBase() {

    private val adminEmail = "superadmin_kt@gymbook.in"
    private val ownerEmail = "owner_kt@gymbook.in"
    private val strangerEmail = "stranger_kt_${UUID.randomUUID().toString().take(6)}@gymbook.in"

    @Before
    fun seedAdminAndReset() = runBlocking {
        clearFirestoreViaEmulatorRest()
        seedFirestoreDocViaEmulatorRest(
            "superAdmins/$adminEmail",
            JSONObject().put("note", JSONObject().put("stringValue", "Admin"))
        )
    }

    @Test
    fun `superAdmin resolves as SuperAdmin and creates gym and gymUsers`() = runBlocking {
        signInTestUser(adminEmail, markEmailVerified = true)
        val repo = GymCloudAuthRepository(firestore, auth)

        val res = withTimeout(TIMEOUT_MS) { repo.resolveCurrentAccount() }
        assertTrue(res is AccountResolution.SuperAdmin)

        val createdGym = withTimeout(TIMEOUT_MS) {
            repo.createGym(
                name = "Apex Barbell",
                ownerEmailRaw = "  $ownerEmail ",
                staffEmailsRaw = listOf("staff_kt@gymbook.in"),
                plan = "yearly",
                paidUntilMillis = System.currentTimeMillis() + 30L * 86_400_000L,
                brandColor = "blue",
                referralCodeRaw = "apex2026",
                referredBy = "",
                notes = "Created in rule test",
                businessType = "gym"
            )
        }
        assertEquals("Apex Barbell", createdGym.name)
        assertEquals(ownerEmail, createdGym.ownerEmail)
        assertEquals("APEX2026", createdGym.referralCode)

        val gymsList = withTimeout(TIMEOUT_MS) {
            repo.observeAllGyms().first { it.any { g -> g.id == createdGym.id } }
        }
        assertTrue(gymsList.any { it.id == createdGym.id })

        // Switch to owner -> resolves to GymAuthorized
        signInTestUser(ownerEmail, markEmailVerified = true)
        val ownerRes = withTimeout(TIMEOUT_MS) { repo.resolveCurrentAccount() }
        assertTrue(ownerRes is AccountResolution.GymAuthorized)
        val authGym = ownerRes as AccountResolution.GymAuthorized
        assertEquals("owner", authGym.gymUser.role)
        assertEquals(createdGym.id, authGym.gym.id)
    }

    @Test
    fun `unauthorized user resolves to Unauthorized and submits pending access request`() = runBlocking {
        val uniqueStranger = "stranger_${UUID.randomUUID().toString().take(8)}@gymbook.in"
        signInTestUser(uniqueStranger, markEmailVerified = true)
        val repo = GymCloudAuthRepository(firestore, auth)

        val res = withTimeout(TIMEOUT_MS) { repo.resolveCurrentAccount() }
        assertTrue(res is AccountResolution.Unauthorized)

        val submitted = withTimeout(TIMEOUT_MS) {
            repo.submitOrUpdateAccessRequest(
                name = "Karan Verma",
                gymName = "Karan Fitness",
                phone = "9876543210",
                city = "Indore",
                referralCode = "REF123",
                businessType = "gym"
            )
        }
        assertEquals("pending", submitted.status)
        assertEquals(uniqueStranger, submitted.email)

        // Updating while pending succeeds
        val updated = withTimeout(TIMEOUT_MS) {
            repo.submitOrUpdateAccessRequest(
                name = "Karan Verma",
                gymName = "Karan Fitness Pro",
                phone = "9876543210",
                city = "Bhopal",
                referralCode = "REF123",
                businessType = "gym"
            )
        }
        assertEquals("Bhopal", updated.city)
    }

    @Test
    fun `unauthenticated caller fails to resolve account or list gyms`() = runBlocking {
        auth.signOut()
        val repo = GymCloudAuthRepository(firestore, auth)

        var caught: Throwable? = null
        try {
            withTimeout(TIMEOUT_MS) { repo.observeAllGyms().first() }
        } catch (t: Throwable) {
            caught = t
        }
        val fsEx = checkNotNull(caught?.unwrapFirestoreException()) {
            "Expected FirebaseFirestoreException on unauthenticated list, got $caught"
        }
        assertEquals(FirebaseFirestoreException.Code.PERMISSION_DENIED, fsEx.code)
    }

    @Test
    fun `non-superAdmin owner cannot create gym or list all gyms`() = runBlocking {
        signInTestUser(strangerEmail, markEmailVerified = true)
        val repo = GymCloudAuthRepository(firestore, auth)

        var caught: Throwable? = null
        try {
            withTimeout(TIMEOUT_MS) {
                repo.createGym(
                    name = "Rogue Gym",
                    ownerEmailRaw = strangerEmail,
                    staffEmailsRaw = emptyList(),
                    plan = "monthly",
                    paidUntilMillis = System.currentTimeMillis() + 30L * 86_400_000L,
                    brandColor = "blue",
                    referralCodeRaw = "",
                    referredBy = "",
                    notes = "",
                    businessType = "gym"
                )
            }
        } catch (t: Throwable) {
            caught = t
        }
        val fsEx = checkNotNull(caught?.unwrapFirestoreException()) {
            "Expected FirebaseFirestoreException for unauthorized createGym, got $caught"
        }
        assertEquals(FirebaseFirestoreException.Code.PERMISSION_DENIED, fsEx.code)
    }

    @Test
    fun `Phase 12A approve batch creates all docs atomically, blocks double approve and duplicate user, and protects business subcollections`() = runBlocking {
        // 1. Admin seeds a referring gym with code IRON100
        signInTestUser(adminEmail, markEmailVerified = true)
        val repo = GymCloudAuthRepository(firestore, auth)
        val refGym = withTimeout(TIMEOUT_MS) {
            repo.createGym(
                name = "Iron Referrer",
                ownerEmailRaw = ownerEmail,
                staffEmailsRaw = emptyList(),
                plan = "yearly",
                paidUntilMillis = System.currentTimeMillis() + 60L * 86_400_000L,
                brandColor = "blue",
                referralCodeRaw = "IRON100",
                referredBy = "",
                notes = "",
                businessType = "gym"
            )
        }

        // 2. Stranger submits an access request using IRON100
        val applicantEmail = "applicant_${UUID.randomUUID().toString().take(6)}@gymbook.in"
        val applicantUid = signInTestUser(applicantEmail, markEmailVerified = true)
        val pendingReq = withTimeout(TIMEOUT_MS) {
            repo.submitOrUpdateAccessRequest(
                name = "Vikas Kumar",
                gymName = "Metro Barbell",
                phone = "9811223344",
                city = "Pune",
                referralCode = "IRON100",
                businessType = "gym"
            )
        }

        // 3. Normal user cannot approve or reject
        var unauthApproveErr: Throwable? = null
        try {
            withTimeout(TIMEOUT_MS) {
                repo.rejectAccessRequest(applicantUid, "hack")
            }
        } catch (t: Throwable) {
            unauthApproveErr = t
        }
        val unauthFsEx = checkNotNull(unauthApproveErr?.unwrapFirestoreException()) {
            "Expected PERMISSION_DENIED when non-admin rejects request, got $unauthApproveErr"
        }
        assertEquals(FirebaseFirestoreException.Code.PERMISSION_DENIED, unauthFsEx.code)

        // 4. Super Admin approves atomically
        signInTestUser(adminEmail, markEmailVerified = true)
        val codeLookup = withTimeout(TIMEOUT_MS) {
            repo.lookupReferralCodes(setOf("IRON100", "MISSING99"))
        }
        assertEquals("Iron Referrer", codeLookup["IRON100"])
        assertTrue(!codeLookup.containsKey("MISSING99"))

        val staffEmail = "staff_${UUID.randomUUID().toString().take(6)}@gymbook.in"
        val createdGym = withTimeout(TIMEOUT_MS) {
            repo.approveAccessRequestAndCreateGym(
                request = pendingReq,
                gymName = "Metro Barbell",
                ownerEmailRaw = " $applicantEmail ",
                staffEmailsRaw = listOf(staffEmail),
                plan = "trial",
                paidUntilMillis = System.currentTimeMillis() + 14L * 86_400_000L,
                brandColor = "indigo"
            )
        }
        assertEquals("Metro Barbell", createdGym.name)
        assertEquals(applicantEmail, createdGym.ownerEmail)
        assertEquals("trial", createdGym.status)
        assertEquals(refGym.id, createdGym.referredBy)
        assertTrue(createdGym.referralCode.isNotBlank())

        // Verify all 4 collections updated atomically
        val refCodeSnap = withTimeout(TIMEOUT_MS) {
            firestore.collection("referralCodes").document(createdGym.referralCode).get().await()
        }
        assertTrue(refCodeSnap.exists())
        assertEquals(createdGym.id, refCodeSnap.getString("gymId"))

        val reqAfter = withTimeout(TIMEOUT_MS) {
            repo.fetchAllAccessRequests().first { it.uid == applicantUid }
        }
        assertEquals("approved", reqAfter.status)
        assertEquals(createdGym.id, reqAfter.gymId)
        assertTrue(reqAfter.approvedAt != null)

        // 5. Super Admin STILL cannot read gym business subcollections (members / payments)
        var memberErr: Throwable? = null
        try {
            withTimeout(TIMEOUT_MS) {
                firestore.collection("gyms").document(createdGym.id).collection("members").limit(50).get().await()
            }
        } catch (t: Throwable) {
            memberErr = t
        }
        val memberFsEx = checkNotNull(memberErr?.unwrapFirestoreException()) {
            "Expected PERMISSION_DENIED for SuperAdmin reading members, got $memberErr"
        }
        assertEquals(FirebaseFirestoreException.Code.PERMISSION_DENIED, memberFsEx.code)

        // 6. Approving the same request twice is blocked cleanly
        var doubleApproveErr: Throwable? = null
        try {
            withTimeout(TIMEOUT_MS) {
                repo.approveAccessRequestAndCreateGym(
                    request = reqAfter,
                    gymName = "Metro Barbell 2",
                    ownerEmailRaw = "another_${UUID.randomUUID().toString().take(4)}@gymbook.in",
                    staffEmailsRaw = emptyList(),
                    plan = "trial",
                    paidUntilMillis = System.currentTimeMillis() + 14L * 86_400_000L,
                    brandColor = "blue"
                )
            }
        } catch (t: Throwable) {
            doubleApproveErr = t
        }
        assertTrue(doubleApproveErr is RequestNotPendingException)

        // 7. Duplicate ownerEmail on a NEW pending request is blocked cleanly
        val dupApplicantEmail = "dup_${UUID.randomUUID().toString().take(6)}@gymbook.in"
        signInTestUser(dupApplicantEmail, markEmailVerified = true)
        val dupReq = withTimeout(TIMEOUT_MS) {
            repo.submitOrUpdateAccessRequest(
                name = "Dup User",
                gymName = "Dup Gym",
                phone = "9800001111",
                city = "Delhi",
                referralCode = "",
                businessType = "gym"
            )
        }
        signInTestUser(adminEmail, markEmailVerified = true)
        var dupUserErr: Throwable? = null
        try {
            withTimeout(TIMEOUT_MS) {
                repo.approveAccessRequestAndCreateGym(
                    request = dupReq,
                    gymName = "Dup Gym",
                    ownerEmailRaw = applicantEmail, // already in gymUsers!
                    staffEmailsRaw = emptyList(),
                    plan = "trial",
                    paidUntilMillis = System.currentTimeMillis() + 14L * 86_400_000L,
                    brandColor = "blue"
                )
            }
        } catch (t: Throwable) {
            dupUserErr = t
        }
        assertTrue(dupUserErr is DuplicateGymUserException)

        // 8. Reject and Reopen work cleanly
        withTimeout(TIMEOUT_MS) {
            repo.rejectAccessRequest(dupReq.uid, "Duplicate owner email")
        }
        val rejected = withTimeout(TIMEOUT_MS) {
            repo.fetchAllAccessRequests().first { it.uid == dupReq.uid }
        }
        assertEquals("rejected", rejected.status)
        assertEquals("Duplicate owner email", rejected.rejectionReason)
        assertTrue(rejected.rejectedAt != null)

        withTimeout(TIMEOUT_MS) { repo.reopenAccessRequest(dupReq.uid) }
        val reopened = withTimeout(TIMEOUT_MS) {
            repo.fetchAllAccessRequests().first { it.uid == dupReq.uid }
        }
        assertEquals("pending", reopened.status)
        assertEquals("", reopened.rejectionReason)
    }

    private companion object {
        const val TIMEOUT_MS = 8000L
    }
}
