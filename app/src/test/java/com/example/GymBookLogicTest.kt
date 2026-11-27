package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.util.AppLanguage
import com.example.core.util.DateUtils
import com.example.core.util.DurationUnit
import com.example.core.util.LocaleHelper
import com.example.core.util.LocaleHelper.findFragmentActivity
import com.example.core.util.PhoneUtils
import com.example.core.util.SecurityUtils
import com.example.data.datastore.AppSettings
import com.example.data.datastore.FeatureToggles
import com.example.data.datastore.MessageTemplates
import com.example.data.datastore.ModuleConfigSettings
import com.example.data.local.GymBookDatabase
import com.example.data.local.entity.MemberEntity
import com.example.data.local.entity.PlanEntity
import com.example.domain.logic.MemberStatus
import com.example.domain.logic.MemberStatusCalculator
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Calendar

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class GymBookLogicTest {

    private lateinit var db: GymBookDatabase
    private lateinit var context: Context

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, GymBookDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        db.close()
    }

    private fun dateMillis(year: Int, monthZeroBased: Int, day: Int): Long {
        return Calendar.getInstance().apply {
            set(year, monthZeroBased, day, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    @Test
    fun `date utils preserves anchor day across leap year and non-leap february`() {
        // Leap year 2024: Jan 31 -> Feb 29 -> Mar 31
        val jan31Leap = dateMillis(2024, Calendar.JANUARY, 31)
        val febLeap = DateUtils.addPlanDuration(jan31Leap, 1, DurationUnit.MONTHS, anchorDayOfMonth = 31)
        assertEquals(dateMillis(2024, Calendar.FEBRUARY, 29), febLeap)
        val marLeap = DateUtils.addPlanDuration(febLeap, 1, DurationUnit.MONTHS, anchorDayOfMonth = 31)
        assertEquals(dateMillis(2024, Calendar.MARCH, 31), marLeap)

        // Non-leap year 2025: Jan 31 -> Feb 28 -> Mar 31
        val jan31 = dateMillis(2025, Calendar.JANUARY, 31)
        val feb = DateUtils.addPlanDuration(jan31, 1, DurationUnit.MONTHS, anchorDayOfMonth = 31)
        assertEquals(dateMillis(2025, Calendar.FEBRUARY, 28), feb)
        val mar = DateUtils.addPlanDuration(feb, 1, DurationUnit.MONTHS, anchorDayOfMonth = 31)
        assertEquals(dateMillis(2025, Calendar.MARCH, 31), mar)
    }

    @Test
    fun `member status and partial payment cycle math`() {
        val today = dateMillis(2026, Calendar.MAY, 15)
        val joinDate = dateMillis(2026, Calendar.APRIL, 10)
        val plan = PlanEntity("p1", "Monthly", 1, "months", price = 1000.0)
        val member = MemberEntity(
            id = "m1",
            memberCode = "GB-0001",
            name = "Rahul",
            phone = "9876543210",
            joinDate = joinDate,
            planId = "p1",
            planNameSnapshot = "Monthly",
            nextDueDate = dateMillis(2026, Calendar.MAY, 10),
            billingAnchorDay = 10
        )

        val settings = AppSettings()
        val summary = MemberStatusCalculator.calculate(member, plan, settings, nowMillis = today)
        assertEquals(MemberStatus.OVERDUE, summary.status)
        assertEquals(35, summary.daysSinceJoining)
        assertEquals(5, summary.daysOverdue)
        assertEquals(1000.0, summary.remainingBalanceForCycle, 0.01)

        // Partial payment of 400 keeps nextDueDate on May 10 and reduces balance to 600
        val partialResult = MemberStatusCalculator.applyPaymentToCycle(
            member = member,
            plan = plan,
            summary = summary,
            cashReceived = 400.0,
            discountGiven = 0.0,
            admissionFeePaidNow = 0.0
        )
        assertFalse(partialResult.cycleCompleted)
        assertEquals(member.nextDueDate, partialResult.newNextDueDate)
        assertEquals(400.0, partialResult.newPartialPaid, 0.01)
        assertEquals(600.0, partialResult.remainingCycleBalanceAfter, 0.01)

        // Completing remaining 600 + 100 overpayment advances to June 10 with 100 carry-over
        val updatedMember = member.copy(partialPaidForCurrentCycle = partialResult.newPartialPaid)
        val summary2 = MemberStatusCalculator.calculate(updatedMember, plan, settings, nowMillis = today)
        val finalResult = MemberStatusCalculator.applyPaymentToCycle(
            member = updatedMember,
            plan = plan,
            summary = summary2,
            cashReceived = 700.0,
            discountGiven = 0.0,
            admissionFeePaidNow = 0.0
        )
        assertTrue(finalResult.cycleCompleted)
        assertEquals(dateMillis(2026, Calendar.JUNE, 10), finalResult.newNextDueDate)
        assertEquals(100.0, finalResult.newPartialPaid, 0.01)
        assertEquals(0.0, finalResult.remainingCycleBalanceAfter, 0.01)
    }

    @Test
    fun `late fee extras and referral discount only apply when feature toggles are ON`() {
        val today = dateMillis(2026, Calendar.MAY, 15)
        val plan = PlanEntity("p1", "Monthly", 1, "months", price = 1000.0)
        val member = MemberEntity(
            id = "m2",
            memberCode = "GB-0002",
            name = "Priya",
            joinDate = dateMillis(2026, Calendar.APRIL, 1),
            nextDueDate = dateMillis(2026, Calendar.MAY, 12), // 3 days overdue
            referralDiscountPending = 150.0
        )

        val offSummary = MemberStatusCalculator.calculate(
            member = member,
            plan = plan,
            settings = AppSettings(),
            pendingExtrasAmount = 200.0,
            nowMillis = today
        )
        assertEquals(0.0, offSummary.lateFeeDue, 0.01)
        assertEquals(0.0, offSummary.extrasDue, 0.01)
        assertEquals(0.0, offSummary.referralDiscount, 0.01)
        assertEquals(1000.0, offSummary.totalCycleDue, 0.01)

        val onSettings = AppSettings(
            features = FeatureToggles(lateFee = true, extras = true, referral = true),
            moduleConfig = ModuleConfigSettings(lateFeePerDay = true, lateFeeAmount = 50.0)
        )
        val onSummary = MemberStatusCalculator.calculate(
            member = member,
            plan = plan,
            settings = onSettings,
            pendingExtrasAmount = 200.0,
            nowMillis = today
        )
        assertEquals(150.0, onSummary.lateFeeDue, 0.01) // 3 days * 50
        assertEquals(200.0, onSummary.extrasDue, 0.01)
        assertEquals(150.0, onSummary.referralDiscount, 0.01)
        assertEquals(1200.0, onSummary.totalCycleDue, 0.01) // 1000 + 200 + 150 - 150
    }

    @Test
    fun `phone normalization and blank upi template cleanup work for english and hindi`() {
        assertEquals("919876543210", PhoneUtils.normalizePhoneForWhatsApp("098765-43210", "+91"))
        assertEquals("919811223344", PhoneUtils.normalizePhoneForWhatsApp("+91 98112 23344", "+91"))
        assertNull(PhoneUtils.normalizePhoneForWhatsApp("123", "+91"))

        val url = PhoneUtils.buildWhatsAppUrl("919876543210", "नमस्ते राहुल")
        assertTrue(url.startsWith("https://wa.me/919876543210?text="))
        assertFalse(url.contains("+"))

        val templates = MessageTemplates.default()
        val renderedNoUpi = MessageTemplates.render(
            template = templates.politeReminder.hi,
            memberName = "राहुल",
            gymName = "आयरन जिम",
            dueAmount = "₹1,000",
            dueDate = "15 May 2026",
            daysJoined = 30,
            daysOverdue = 0,
            upiId = "",
            planName = "Monthly"
        )
        assertFalse(renderedNoUpi.contains("UPI:"))
        assertFalse(renderedNoUpi.contains("{upi_id}"))
        assertTrue(renderedNoUpi.contains("राहुल"))
    }

    @Test
    fun `pin hashing and aes backup encryption roundtrip succeed`() {
        val hash = SecurityUtils.hashPin("4826")
        assertTrue(SecurityUtils.verifyPin("4826", hash))
        assertFalse(SecurityUtils.verifyPin("0000", hash))

        val payload = "{\"members\":[{\"name\":\"Test\"}]}".toByteArray(Charsets.UTF_8)
        val encrypted = SecurityUtils.encryptAes(payload, "gymSecret#1")
        assertTrue(SecurityUtils.isEncryptedBackup(encrypted))
        val decrypted = SecurityUtils.decryptAes(encrypted, "gymSecret#1")
        assertEquals(String(payload, Charsets.UTF_8), String(decrypted, Charsets.UTF_8))
    }

    @Test
    fun `room database persists member and localized hindi resources resolve`() = runBlocking {
        val now = dateMillis(2026, Calendar.MAY, 15)
        val m = MemberEntity(
            id = "test_m1",
            memberCode = "GB-0001",
            name = "Amit Sharma",
            phone = "9876543210",
            joinDate = now,
            nextDueDate = now
        )
        db.memberDao().upsert(m)
        val loaded = db.memberDao().getById("test_m1")
        assertNotNull(loaded)
        assertEquals("GB-0001", loaded?.memberCode)

        val hiCtx = LocaleHelper.localizedContext(context, AppLanguage.HINDI)
        assertEquals("व्यापारबुक", hiCtx.getString(R.string.app_name))
    }

    @Test
    fun `main activity launches without ActivityResultRegistryOwner crash and localized context preserves activity`() {
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        val localized = LocaleHelper.localizedContext(activity, AppLanguage.HINDI)
        assertEquals(activity, localized.findFragmentActivity())
        assertEquals("व्यापारबुक", localized.getString(R.string.app_name))
        controller.pause().stop().destroy()
    }
}
