package com.example.data.repository

import androidx.room.withTransaction
import com.example.core.config.BusinessType
import com.example.core.util.DateUtils
import com.example.core.util.DurationUnit
import com.example.core.util.ImageUtils
import com.example.data.datastore.AppSettings
import com.example.data.datastore.GymPreferencesDataStore
import com.example.data.local.GymBookDatabase
import com.example.data.local.SyncOutboxHelper
import com.example.data.local.entity.MemberEntity
import com.example.data.local.entity.PaymentEntity
import com.example.data.local.entity.PlanEntity
import com.example.data.local.entity.ReminderLogEntity
import com.example.domain.logic.MemberStatusCalculator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.withContext
import java.util.UUID

@OptIn(ExperimentalCoroutinesApi::class)
class GymRepository(
    private val db: GymBookDatabase,
    private val prefs: GymPreferencesDataStore,
    private val currentUserEmailProvider: () -> String = { "" },
    var onLocalMutation: (() -> Unit)? = null
) {
    private val planDao = db.planDao()
    private val memberDao = db.memberDao()
    private val paymentDao = db.paymentDao()
    private val reminderLogDao = db.reminderLogDao()

    val settingsFlow: Flow<AppSettings> = prefs.settingsFlow
    val activePlansFlow: Flow<List<PlanEntity>> = prefs.activeBusinessIdFlow.flatMapLatest { bizId ->
        planDao.observeActivePlansForBusiness(bizId)
    }
    val activeMembersFlow: Flow<List<MemberEntity>> = prefs.activeBusinessIdFlow.flatMapLatest { bizId ->
        memberDao.observeActiveMembersForBusiness(bizId)
    }
    val archivedMembersFlow: Flow<List<MemberEntity>> = prefs.activeBusinessIdFlow.flatMapLatest { bizId ->
        memberDao.observeArchivedMembersForBusiness(bizId)
    }
    val allPaymentsFlow: Flow<List<PaymentEntity>> = prefs.activeBusinessIdFlow.flatMapLatest { bizId ->
        paymentDao.observeAllPaymentsForBusiness(bizId)
    }
    val allReminderLogsFlow: Flow<List<ReminderLogEntity>> = prefs.activeBusinessIdFlow.flatMapLatest { bizId ->
        reminderLogDao.observeAllLogsForBusiness(bizId)
    }

    fun observeMember(id: String): Flow<MemberEntity?> = memberDao.observeMemberById(id)
    fun observeMemberPayments(memberId: String): Flow<List<PaymentEntity>> = paymentDao.observePaymentsForMember(memberId)
    fun observeMemberReminderLogs(memberId: String): Flow<List<ReminderLogEntity>> = reminderLogDao.observeLogsForMember(memberId)

    private fun actorEmail(): String = currentUserEmailProvider().trim().lowercase()

    suspend fun ensureDefaultPlansSeeded(
        businessId: String? = null,
        businessType: BusinessType? = null
    ) = withContext(Dispatchers.IO) {
        val targetBizId = businessId ?: prefs.getActiveBusinessId()
        val resolvedType = businessType ?: BusinessType.fromKeyOrNull(prefs.getSnapshot().businessType)
        if (resolvedType == null || resolvedType.isShopBusiness) return@withContext

        val existing = planDao.getAllPlansOnceForBusiness(targetBizId)
        if (existing.isEmpty()) {
            val now = System.currentTimeMillis()
            val actor = actorEmail()
            val defaults = listOf(
                PlanEntity(
                    id = "plan_monthly",
                    name = "Monthly",
                    durationValue = 1,
                    durationUnit = DurationUnit.MONTHS.key,
                    price = 1000.0,
                    admissionFee = 0.0,
                    isDefault = true,
                    createdAt = now,
                    updatedAt = now,
                    updatedBy = actor,
                    businessId = targetBizId
                ),
                PlanEntity(
                    id = "plan_quarterly",
                    name = "Quarterly",
                    durationValue = 3,
                    durationUnit = DurationUnit.MONTHS.key,
                    price = 2700.0,
                    admissionFee = 0.0,
                    isDefault = true,
                    createdAt = now,
                    updatedAt = now,
                    updatedBy = actor,
                    businessId = targetBizId
                ),
                PlanEntity(
                    id = "plan_half_yearly",
                    name = "Half-Yearly",
                    durationValue = 6,
                    durationUnit = DurationUnit.MONTHS.key,
                    price = 5000.0,
                    admissionFee = 0.0,
                    isDefault = true,
                    createdAt = now,
                    updatedAt = now,
                    updatedBy = actor,
                    businessId = targetBizId
                ),
                PlanEntity(
                    id = "plan_yearly",
                    name = "Yearly",
                    durationValue = 12,
                    durationUnit = DurationUnit.MONTHS.key,
                    price = 9000.0,
                    admissionFee = 0.0,
                    isDefault = true,
                    createdAt = now,
                    updatedAt = now,
                    updatedBy = actor,
                    businessId = targetBizId
                )
            )
            planDao.upsertAll(defaults)
        }
    }

    suspend fun upsertPlan(plan: PlanEntity) = withContext(Dispatchers.IO) {
        val bizId = plan.businessId.ifBlank { prefs.getActiveBusinessId() }
        val entity = plan.copy(
            updatedAt = System.currentTimeMillis(),
            updatedBy = actorEmail(),
            businessId = bizId
        )
        db.withTransaction {
            planDao.upsert(entity)
            SyncOutboxHelper.enqueuePlan(db, entity)
        }
        prefs.markDataSaved()
        onLocalMutation?.invoke()
    }

    suspend fun deletePlan(planId: String) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val actor = actorEmail()
        db.withTransaction {
            val existing = planDao.getById(planId)
            planDao.softDelete(planId, now)
            if (existing != null) {
                SyncOutboxHelper.enqueuePlan(
                    db,
                    existing.copy(deleted = true, updatedAt = now, updatedBy = actor)
                )
            }
        }
        prefs.markDataSaved()
        onLocalMutation?.invoke()
    }

    suspend fun saveNewMember(
        name: String,
        phone: String,
        joinDate: Long,
        plan: PlanEntity?,
        customFee: Double?,
        admissionFeePending: Double,
        notes: String,
        photoPath: String?,
        address: String = "",
        emergencyContact: String = "",
        dob: Long? = null,
        gender: String = "",
        trainerId: String? = null,
        batchId: String? = null,
        referredBy: String? = null,
        collectFirstFeeNow: Boolean = false,
        firstPaymentMode: String = "UPI"
    ): MemberEntity = withContext(Dispatchers.IO) {
        val settings = prefs.getSnapshot()
        val bizId = prefs.getActiveBusinessId()
        val now = System.currentTimeMillis()
        val actor = actorEmail()
        val memberCode = prefs.consumeNextMemberCode()
        val normalizedJoin = DateUtils.startOfDay(joinDate)
        val anchorDay = DateUtils.dayOfMonth(normalizedJoin)
        val thumbBase64 = if (settings.syncMemberPhotos && !photoPath.isNullOrBlank()) {
            ImageUtils.encodeThumbnailBase64(photoPath)
        } else null

        var member = MemberEntity(
            id = UUID.randomUUID().toString(),
            memberCode = memberCode,
            name = name.trim(),
            phone = phone.trim(),
            dob = dob,
            gender = gender,
            emergencyContact = emergencyContact.trim(),
            address = address.trim(),
            joinDate = normalizedJoin,
            planId = plan?.id,
            planNameSnapshot = plan?.name ?: "Monthly",
            customFee = customFee,
            nextDueDate = normalizedJoin,
            billingAnchorDay = anchorDay,
            partialPaidForCurrentCycle = 0.0,
            admissionFeePending = admissionFeePending,
            trainerId = trainerId,
            batchId = batchId,
            referredBy = referredBy,
            photoPath = photoPath,
            photoThumbnailBase64 = thumbBase64,
            notes = notes.trim(),
            createdAt = now,
            updatedAt = now,
            updatedBy = actor,
            businessId = bizId
        )

        db.withTransaction {
            memberDao.upsert(member)
            SyncOutboxHelper.enqueueMember(db, member)
            if (settings.features.referral && !referredBy.isNullOrBlank()) {
                val referrer = memberDao.getById(referredBy)
                if (referrer != null) {
                    val updatedReferrer = referrer.copy(
                        referralDiscountPending = referrer.referralDiscountPending + settings.moduleConfig.referralDiscountAmount,
                        updatedAt = now,
                        updatedBy = actor
                    )
                    memberDao.upsert(updatedReferrer)
                    SyncOutboxHelper.enqueueMember(db, updatedReferrer)
                }
            }
        }
        prefs.markDataSaved()
        onLocalMutation?.invoke()

        if (collectFirstFeeNow) {
            val summary = MemberStatusCalculator.calculate(member, plan, settings)
            val totalNow = summary.totalCycleDue
            if (totalNow > 0) {
                collectFee(
                    memberId = member.id,
                    amountReceived = totalNow,
                    discount = 0.0,
                    admissionFeePaid = admissionFeePending,
                    lateFeePaid = 0.0,
                    extrasPaid = 0.0,
                    mode = firstPaymentMode,
                    note = "Joining fee"
                )
                member = memberDao.getById(member.id) ?: member
            }
        }
        member
    }

    suspend fun updateMember(member: MemberEntity) = withContext(Dispatchers.IO) {
        val settings = prefs.getSnapshot()
        val bizId = member.businessId.ifBlank { prefs.getActiveBusinessId() }
        val thumbBase64 = if (settings.syncMemberPhotos && !member.photoPath.isNullOrBlank()) {
            ImageUtils.encodeThumbnailBase64(member.photoPath) ?: member.photoThumbnailBase64
        } else {
            member.photoThumbnailBase64
        }
        val entity = member.copy(
            photoThumbnailBase64 = thumbBase64,
            updatedAt = System.currentTimeMillis(),
            updatedBy = actorEmail(),
            businessId = bizId
        )
        db.withTransaction {
            memberDao.upsert(entity)
            SyncOutboxHelper.enqueueMember(db, entity)
        }
        prefs.markDataSaved()
        onLocalMutation?.invoke()
    }

    suspend fun archiveMember(memberId: String) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val actor = actorEmail()
        db.withTransaction {
            val existing = memberDao.getById(memberId)
            memberDao.archive(memberId, now)
            if (existing != null) {
                SyncOutboxHelper.enqueueMember(
                    db,
                    existing.copy(archivedAt = now, updatedAt = now, updatedBy = actor)
                )
            }
        }
        prefs.markDataSaved()
        onLocalMutation?.invoke()
    }

    suspend fun restoreMember(memberId: String) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val actor = actorEmail()
        db.withTransaction {
            val existing = memberDao.getById(memberId)
            memberDao.restore(memberId, now)
            if (existing != null) {
                SyncOutboxHelper.enqueueMember(
                    db,
                    existing.copy(archivedAt = null, updatedAt = now, updatedBy = actor)
                )
            }
        }
        prefs.markDataSaved()
        onLocalMutation?.invoke()
    }

    suspend fun collectFee(
        memberId: String,
        amountReceived: Double,
        discount: Double,
        admissionFeePaid: Double,
        lateFeePaid: Double,
        extrasPaid: Double,
        mode: String,
        note: String,
        pendingExtrasAmount: Double = 0.0
    ): PaymentEntity? = withContext(Dispatchers.IO) {
        val settings = prefs.getSnapshot()
        val member = memberDao.getById(memberId) ?: return@withContext null
        val plan = member.planId?.let { planDao.getById(it) }
        val summary = MemberStatusCalculator.calculate(member, plan, settings, pendingExtrasAmount)
        val result = MemberStatusCalculator.applyPaymentToCycle(
            member = member,
            plan = plan,
            summary = summary,
            cashReceived = amountReceived,
            discountGiven = discount,
            admissionFeePaidNow = admissionFeePaid
        )

        val gstAmount = if (settings.payment.gstEnabled && settings.payment.gstPercent > 0) {
            val divisor = 1.0 + (settings.payment.gstPercent / 100.0)
            amountReceived - (amountReceived / divisor)
        } else 0.0

        val receiptNo = prefs.consumeNextReceiptNumber()
        val now = System.currentTimeMillis()
        val actor = actorEmail()
        val bizId = member.businessId.ifBlank { prefs.getActiveBusinessId() }
        val payment = PaymentEntity(
            id = UUID.randomUUID().toString(),
            memberId = member.id,
            memberNameSnapshot = member.name,
            memberCodeSnapshot = member.memberCode,
            planNameSnapshot = plan?.name ?: member.planNameSnapshot,
            amount = amountReceived,
            discount = discount,
            admissionFee = admissionFeePaid,
            lateFeePaid = lateFeePaid,
            extrasPaid = extrasPaid,
            gstAmount = gstAmount,
            mode = mode,
            receiptNo = receiptNo,
            note = note.trim(),
            type = "payment",
            date = now,
            balanceAfterPayment = result.remainingCycleBalanceAfter,
            nextDueDateAfterPayment = result.newNextDueDate,
            createdAt = now,
            updatedAt = now,
            updatedBy = actor,
            businessId = bizId
        )

        val updatedMember = member.copy(
            nextDueDate = result.newNextDueDate,
            partialPaidForCurrentCycle = result.newPartialPaid,
            admissionFeePending = result.newAdmissionPending,
            referralDiscountPending = result.newReferralDiscountPending,
            status = if (result.cycleCompleted) "ACTIVE" else summary.status.code,
            updatedAt = now,
            updatedBy = actor
        )

        db.withTransaction {
            paymentDao.insert(payment)
            SyncOutboxHelper.enqueuePayment(db, payment)
            memberDao.upsert(updatedMember)
            SyncOutboxHelper.enqueueMember(db, updatedMember)
            if (result.cycleCompleted || extrasPaid > 0.0) {
                val unsettled = db.extraChargeDao().getUnsettledForMember(member.id)
                db.extraChargeDao().settleForMember(member.id, now)
                unsettled.forEach { extra ->
                    SyncOutboxHelper.enqueueExtraCharge(
                        db,
                        extra.copy(settled = true, updatedAt = now, updatedBy = actor)
                    )
                }
            }
        }
        prefs.markDataSaved()
        onLocalMutation?.invoke()
        payment
    }

    suspend fun recordAdjustmentOrRefund(
        memberId: String,
        amount: Double,
        isRefund: Boolean,
        mode: String,
        reason: String
    ): PaymentEntity? = withContext(Dispatchers.IO) {
        if (reason.isBlank()) return@withContext null
        val member = memberDao.getById(memberId) ?: return@withContext null
        val receiptNo = prefs.consumeNextReceiptNumber()
        val now = System.currentTimeMillis()
        val actor = actorEmail()
        val signedAmount = if (isRefund) -kotlin.math.abs(amount) else amount
        val bizId = member.businessId.ifBlank { prefs.getActiveBusinessId() }
        val entry = PaymentEntity(
            id = UUID.randomUUID().toString(),
            memberId = member.id,
            memberNameSnapshot = member.name,
            memberCodeSnapshot = member.memberCode,
            planNameSnapshot = member.planNameSnapshot,
            amount = signedAmount,
            mode = mode,
            receiptNo = receiptNo,
            note = reason.trim(),
            type = if (isRefund) "refund" else "adjustment",
            date = now,
            balanceAfterPayment = 0.0,
            nextDueDateAfterPayment = member.nextDueDate,
            createdAt = now,
            updatedAt = now,
            updatedBy = actor,
            businessId = bizId
        )
        db.withTransaction {
            paymentDao.insert(entry)
            SyncOutboxHelper.enqueuePayment(db, entry)
        }
        prefs.markDataSaved()
        onLocalMutation?.invoke()
        entry
    }

    suspend fun logReminderSent(
        memberId: String,
        channel: String,
        amount: Double,
        messagePreview: String
    ) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val bizId = prefs.getActiveBusinessId()
        val entry = ReminderLogEntity(
            id = UUID.randomUUID().toString(),
            memberId = memberId,
            channel = channel,
            amount = amount,
            messagePreview = messagePreview.take(200),
            sentAt = now,
            createdAt = now,
            updatedAt = now,
            updatedBy = actorEmail(),
            businessId = bizId
        )
        db.withTransaction {
            reminderLogDao.insert(entry)
            SyncOutboxHelper.enqueueReminderLog(db, entry)
        }
        prefs.markDataSaved()
        onLocalMutation?.invoke()
    }

    suspend fun getPaymentById(id: String): PaymentEntity? = withContext(Dispatchers.IO) {
        paymentDao.getById(id)
    }

    suspend fun loadSampleData() = withContext(Dispatchers.IO) {
        val bizId = prefs.getActiveBusinessId()
        val bt = BusinessType.fromKeyOrNull(prefs.getSnapshot().businessType) ?: return@withContext
        if (bt.isShopBusiness) return@withContext
        ensureDefaultPlansSeeded(bizId, bt)
        val plans = planDao.getAllPlansOnceForBusiness(bizId)
        val monthly = plans.firstOrNull { it.durationValue == 1 } ?: plans.first()
        val quarterly = plans.firstOrNull { it.durationValue == 3 } ?: monthly
        val now = System.currentTimeMillis()
        val today = DateUtils.startOfDay(now)

        val sampleMembers = listOf(
            Triple("Rahul Sharma", "9876543210", -5) to monthly,
            Triple("Priya Verma", "9811223344", -2) to monthly,
            Triple("Amit Patel", "9820112233", 0) to monthly,
            Triple("Sneha Gupta", "9765432109", 2) to quarterly,
            Triple("Vikram Singh", "9988776655", 18) to quarterly,
            Triple("Neha Joshi", "9898989898", 24) to monthly,
            Triple("Rohan Malhotra", "9123456789", -10) to monthly,
            Triple("Karan Mehta", "9900112233", 12) to monthly
        )

        db.withTransaction {
            sampleMembers.forEachIndexed { idx, (info, plan) ->
                val (name, phone, dueOffset) = info
                val joinDaysAgo = (idx + 1) * 28
                val joinDate = DateUtils.addDays(today, -joinDaysAgo)
                val nextDue = DateUtils.addDays(today, dueOffset)
                val code = "GB-S${(idx + 1).toString().padStart(3, '0')}"
                val memberId = "sample_member_${idx + 1}"
                val partial = if (idx == 6) 400.0 else 0.0
                val member = MemberEntity(
                    id = memberId,
                    memberCode = code,
                    name = name,
                    phone = phone,
                    joinDate = joinDate,
                    planId = plan.id,
                    planNameSnapshot = plan.name,
                    nextDueDate = nextDue,
                    billingAnchorDay = DateUtils.dayOfMonth(joinDate),
                    partialPaidForCurrentCycle = partial,
                    notes = "Sample",
                    isSample = true,
                    createdAt = now,
                    updatedAt = now,
                    businessId = bizId
                )
                memberDao.upsert(member)

                val paymentAmount = if (idx == 6) 400.0 else plan.price
                val payDate = DateUtils.addDays(today, -(idx % 5) * 18)
                paymentDao.insert(
                    PaymentEntity(
                        id = "sample_pay_${idx + 1}",
                        memberId = memberId,
                        memberNameSnapshot = name,
                        memberCodeSnapshot = code,
                        planNameSnapshot = plan.name,
                        amount = paymentAmount,
                        mode = if (idx % 2 == 0) "UPI" else "Cash",
                        receiptNo = "GB-S${(idx + 1).toString().padStart(3, '0')}",
                        note = if (idx == 6) "Partial fee" else "Cycle fee",
                        type = "payment",
                        date = payDate,
                        balanceAfterPayment = if (idx == 6) plan.price - 400.0 else 0.0,
                        nextDueDateAfterPayment = nextDue,
                        isSample = true,
                        createdAt = now,
                        updatedAt = now,
                        businessId = bizId
                    )
                )
            }
        }
        prefs.setSampleDataLoaded(true)
        prefs.markDataSaved()
    }

    suspend fun removeSampleData() = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val actor = actorEmail()
        db.withTransaction {
            val sampleMembers = memberDao.getAllMembersRaw().filter { it.isSample }
            paymentDao.deleteSamplePayments()
            memberDao.deleteSampleMembers()
            // Remove any sample entries if they had been queued in outbox
            sampleMembers.forEach { m ->
                SyncOutboxHelper.enqueueMember(db, m.copy(deleted = true, updatedAt = now, updatedBy = actor))
            }
        }
        prefs.setSampleDataLoaded(false)
        prefs.markDataSaved()
    }
}
