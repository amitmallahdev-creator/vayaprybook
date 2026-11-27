package com.example

import com.example.core.config.BusinessType
import com.example.data.remote.GymCloudAuthRepository
import com.example.data.remote.LicenseStatus
import com.example.data.remote.normalizeEmail
import com.example.data.remote.normalizeReferralCode
import org.junit.Assert.assertEquals
import org.junit.Test

class CloudLicenseLogicTest {

    private val dayMs = 86_400_000L

    @Test
    fun `normalizeEmail trims and lowercases email consistently`() {
        assertEquals("owner@gymbook.in", normalizeEmail("  Owner@GymBook.IN "))
        assertEquals("", normalizeEmail(null))
        assertEquals("GYM2026", normalizeReferralCode(" gym-2026 ".replace("-", "")))
        assertEquals("GYM-2026", normalizeReferralCode("  gym-2026! "))
    }

    @Test
    fun `evaluateLicense handles active, 5-day grace, expired, suspended, and 7-day offline cap`() {
        val now = 1_750_000_000_000L

        // Active with future paidUntil and recent check
        val active = GymCloudAuthRepository.evaluateLicense(
            status = "active",
            paidUntilMillis = now + 10 * dayMs,
            lastLicenseCheckMillis = now - 2 * dayMs,
            nowMillis = now
        )
        assertEquals(LicenseStatus.VALID, active.status)

        // 2 days past expiry -> within 5-day grace (3 days left)
        val grace = GymCloudAuthRepository.evaluateLicense(
            status = "active",
            paidUntilMillis = now - 2 * dayMs,
            lastLicenseCheckMillis = now - 1 * dayMs,
            nowMillis = now
        )
        assertEquals(LicenseStatus.GRACE_PERIOD, grace.status)
        assertEquals(3, grace.graceDaysRemaining)

        // 6 days past expiry -> EXPIRED
        val expired = GymCloudAuthRepository.evaluateLicense(
            status = "active",
            paidUntilMillis = now - 6 * dayMs,
            lastLicenseCheckMillis = now - 1 * dayMs,
            nowMillis = now
        )
        assertEquals(LicenseStatus.EXPIRED, expired.status)

        // Suspended -> SUSPENDED regardless of paidUntil
        val suspended = GymCloudAuthRepository.evaluateLicense(
            status = "suspended",
            paidUntilMillis = now + 30 * dayMs,
            lastLicenseCheckMillis = now,
            nowMillis = now
        )
        assertEquals(LicenseStatus.SUSPENDED, suspended.status)

        // 8 days offline -> OFFLINE_VERIFY_REQUIRED
        val offlineTooLong = GymCloudAuthRepository.evaluateLicense(
            status = "active",
            paidUntilMillis = now + 30 * dayMs,
            lastLicenseCheckMillis = now - 8 * dayMs,
            nowMillis = now
        )
        assertEquals(LicenseStatus.OFFLINE_VERIFY_REQUIRED, offlineTooLong.status)
    }

    @Test
    fun `evaluateLicense supports trial status transitions cleanly`() {
        val now = 1_750_000_000_000L

        val trialValid = GymCloudAuthRepository.evaluateLicense(
            status = "trial",
            paidUntilMillis = now + 14 * dayMs,
            lastLicenseCheckMillis = now - 1 * dayMs,
            nowMillis = now
        )
        assertEquals(LicenseStatus.VALID, trialValid.status)

        val trialGrace = GymCloudAuthRepository.evaluateLicense(
            status = "trial",
            paidUntilMillis = now - 1 * dayMs,
            lastLicenseCheckMillis = now,
            nowMillis = now
        )
        assertEquals(LicenseStatus.GRACE_PERIOD, trialGrace.status)
        assertEquals(4, trialGrace.graceDaysRemaining)

        val trialExpired = GymCloudAuthRepository.evaluateLicense(
            status = "trial",
            paidUntilMillis = now - 6 * dayMs,
            lastLicenseCheckMillis = now,
            nowMillis = now
        )
        assertEquals(LicenseStatus.EXPIRED, trialExpired.status)
    }

    @Test
    fun `businessType resolves all five supported types and returns null for unknown or blank`() {
        assertEquals(null, BusinessType.fromKeyOrNull(null))
        assertEquals(null, BusinessType.fromKeyOrNull(""))
        assertEquals(null, BusinessType.fromKeyOrNull("unknown_type"))
        assertEquals(BusinessType.GYM, BusinessType.fromKeyOrNull("gym"))
        assertEquals(BusinessType.TUITION, BusinessType.fromKeyOrNull(" TUITION "))
        assertEquals(BusinessType.PHARMACY, BusinessType.fromKeyOrNull("pharmacy"))
        assertEquals(BusinessType.GROCERY, BusinessType.fromKeyOrNull("grocery"))
        assertEquals(BusinessType.ELECTRONICS, BusinessType.fromKeyOrNull("electronics"))

        // Legacy cloud GymDoc fallback is restricted exclusively to pre-multi-business cloud decoding
        assertEquals(BusinessType.GYM, BusinessType.legacyCloudDocFallback(null))
        assertEquals(BusinessType.GYM, BusinessType.legacyCloudDocFallback(""))
        assertEquals(BusinessType.PHARMACY, BusinessType.legacyCloudDocFallback("pharmacy"))
    }
}
