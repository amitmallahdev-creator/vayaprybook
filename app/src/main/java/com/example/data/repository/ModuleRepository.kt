package com.example.data.repository

import androidx.room.withTransaction
import com.example.core.config.BusinessType
import com.example.core.util.DateUtils
import com.example.core.util.DurationUnit
import com.example.data.datastore.GymPreferencesDataStore
import com.example.data.local.GymBookDatabase
import com.example.data.local.SyncOutboxHelper
import com.example.data.local.entity.AttendanceEntity
import com.example.data.local.entity.BatchEntity
import com.example.data.local.entity.EnquiryEntity
import com.example.data.local.entity.ExpenseEntity
import com.example.data.local.entity.ExtraChargeEntity
import com.example.data.local.entity.MeasurementEntity
import com.example.data.local.entity.MemberEntity
import com.example.data.local.entity.MemberFreezeEntity
import com.example.data.local.entity.PlanEntity
import com.example.data.local.entity.ProductEntity
import com.example.data.local.entity.ProductSaleEntity
import com.example.data.local.entity.RenewalHistoryEntity
import com.example.data.local.entity.TrainerEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.withContext
import java.util.UUID

@OptIn(ExperimentalCoroutinesApi::class)
class ModuleRepository(
    private val db: GymBookDatabase,
    private val prefs: GymPreferencesDataStore,
    private val currentUserEmailProvider: () -> String = { "" },
    var onLocalMutation: (() -> Unit)? = null
) {
    val attendanceFlow: Flow<List<AttendanceEntity>> = prefs.activeBusinessIdFlow.flatMapLatest { bizId ->
        db.attendanceDao().observeAllForBusiness(bizId)
    }
    val freezesFlow: Flow<List<MemberFreezeEntity>> = prefs.activeBusinessIdFlow.flatMapLatest { bizId ->
        db.freezeDao().observeAllForBusiness(bizId)
    }
    val renewalsFlow: Flow<List<RenewalHistoryEntity>> = prefs.activeBusinessIdFlow.flatMapLatest { bizId ->
        db.renewalDao().observeAllForBusiness(bizId)
    }
    val expensesFlow: Flow<List<ExpenseEntity>> = prefs.activeBusinessIdFlow.flatMapLatest { bizId ->
        db.expenseDao().observeAllForBusiness(bizId)
    }
    val trainersFlow: Flow<List<TrainerEntity>> = prefs.activeBusinessIdFlow.flatMapLatest { bizId ->
        db.trainerDao().observeAllForBusiness(bizId)
    }
    val batchesFlow: Flow<List<BatchEntity>> = prefs.activeBusinessIdFlow.flatMapLatest { bizId ->
        db.batchDao().observeAllForBusiness(bizId)
    }
    val enquiriesFlow: Flow<List<EnquiryEntity>> = prefs.activeBusinessIdFlow.flatMapLatest { bizId ->
        db.enquiryDao().observeAllForBusiness(bizId)
    }
    val productsFlow: Flow<List<ProductEntity>> = prefs.activeBusinessIdFlow.flatMapLatest { bizId ->
        db.productDao().observeProductsForBusiness(bizId)
    }
    val productSalesFlow: Flow<List<ProductSaleEntity>> = prefs.activeBusinessIdFlow.flatMapLatest { bizId ->
        db.productDao().observeSalesForBusiness(bizId)
    }
    val extraChargesFlow: Flow<List<ExtraChargeEntity>> = prefs.activeBusinessIdFlow.flatMapLatest { bizId ->
        db.extraChargeDao().observeAllForBusiness(bizId)
    }

    fun observeMemberAttendance(memberId: String): Flow<List<AttendanceEntity>> =
        db.attendanceDao().observeForMember(memberId)

    fun observeMemberMeasurements(memberId: String): Flow<List<MeasurementEntity>> =
        db.measurementDao().observeForMember(memberId)

    private fun actorEmail(): String = currentUserEmailProvider().trim().lowercase()

    sealed class CheckInResult {
        data object Success : CheckInResult()
        data object AlreadyCheckedInToday : CheckInResult()
        data class BlockedOverdue(val memberName: String) : CheckInResult()
        data class WarnOverdueCheckedIn(val memberName: String) : CheckInResult()
        data object MemberNotFound : CheckInResult()
    }

    suspend fun checkInMember(
        memberId: String,
        method: String = "MANUAL",
        isExpiredOrOverdue: Boolean = false
    ): CheckInResult = withContext(Dispatchers.IO) {
        val member = db.memberDao().getById(memberId) ?: return@withContext CheckInResult.MemberNotFound
        val settings = prefs.getSnapshot()
        if (isExpiredOrOverdue && settings.moduleConfig.blockExpiredCheckIn) {
            return@withContext CheckInResult.BlockedOverdue(member.name)
        }
        val today = DateUtils.startOfDay()
        val existing = db.attendanceDao().getForMemberOnDay(memberId, today)
        if (existing != null) return@withContext CheckInResult.AlreadyCheckedInToday

        val now = System.currentTimeMillis()
        val bizId = member.businessId.ifBlank { prefs.getActiveBusinessId() }
        val entry = AttendanceEntity(
            id = UUID.randomUUID().toString(),
            memberId = member.id,
            memberNameSnapshot = member.name,
            memberCodeSnapshot = member.memberCode,
            dateDayMillis = today,
            checkedInAt = now,
            method = method,
            createdAt = now,
            updatedAt = now,
            updatedBy = actorEmail(),
            businessId = bizId
        )
        db.withTransaction {
            db.attendanceDao().insert(entry)
            SyncOutboxHelper.enqueueAttendance(db, entry)
        }
        prefs.markDataSaved()
        onLocalMutation?.invoke()
        if (isExpiredOrOverdue) CheckInResult.WarnOverdueCheckedIn(member.name) else CheckInResult.Success
    }

    suspend fun freezeMember(member: MemberEntity, fromDate: Long, toDate: Long, reason: String) =
        withContext(Dispatchers.IO) {
            val from = DateUtils.startOfDay(fromDate)
            val to = DateUtils.startOfDay(toDate).coerceAtLeast(from)
            val daysAdded = (DateUtils.daysBetween(from, to) + 1).coerceAtLeast(1)
            val now = System.currentTimeMillis()
            val actor = actorEmail()
            val shiftedDue = DateUtils.addDays(member.nextDueDate, daysAdded)

            val bizId = member.businessId.ifBlank { prefs.getActiveBusinessId() }
            val freeze = MemberFreezeEntity(
                id = UUID.randomUUID().toString(),
                memberId = member.id,
                fromDate = from,
                toDate = to,
                daysAdded = daysAdded,
                reason = reason.trim(),
                isActive = true,
                createdAt = now,
                updatedAt = now,
                updatedBy = actor,
                businessId = bizId
            )
            val updatedMember = member.copy(
                frozenFrom = from,
                frozenTo = to,
                nextDueDate = shiftedDue,
                status = "FROZEN",
                updatedAt = now,
                updatedBy = actor
            )

            db.withTransaction {
                db.freezeDao().upsert(freeze)
                SyncOutboxHelper.enqueueFreeze(db, freeze)
                db.memberDao().upsert(updatedMember)
                SyncOutboxHelper.enqueueMember(db, updatedMember)
            }
            prefs.markDataSaved()
            onLocalMutation?.invoke()
        }

    suspend fun unfreezeMember(member: MemberEntity) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val actor = actorEmail()
        val today = DateUtils.startOfDay(now)
        val frozenTo = member.frozenTo
        val unusedDays = if (frozenTo != null && frozenTo > today) {
            DateUtils.daysBetween(today, frozenTo).coerceAtLeast(0)
        } else 0
        val adjustedDue = DateUtils.addDays(member.nextDueDate, -unusedDays)

        db.withTransaction {
            val bizId = member.businessId.ifBlank { prefs.getActiveBusinessId() }
            val activeFreeze = db.freezeDao().getAllRaw().firstOrNull { it.memberId == member.id && it.isActive && !it.deleted }
            if (activeFreeze != null) {
                val closedFreeze = activeFreeze.copy(isActive = false, updatedAt = now, updatedBy = actor)
                db.freezeDao().upsert(closedFreeze)
                // freezes is append-only in cloud: enqueue a new unfreeze audit entry rather than updating existing freeze doc
                val unfreezeAudit = MemberFreezeEntity(
                    id = UUID.randomUUID().toString(),
                    memberId = member.id,
                    fromDate = activeFreeze.fromDate,
                    toDate = today,
                    daysAdded = unusedDays,
                    reason = "UNFREEZE:${activeFreeze.id.take(8)}",
                    isActive = false,
                    createdAt = now,
                    updatedAt = now,
                    updatedBy = actor,
                    businessId = bizId
                )
                db.freezeDao().upsert(unfreezeAudit)
                SyncOutboxHelper.enqueueFreeze(db, unfreezeAudit)
            }
            val updatedMember = member.copy(
                frozenFrom = null,
                frozenTo = null,
                nextDueDate = adjustedDue,
                status = "ACTIVE",
                updatedAt = now,
                updatedBy = actor
            )
            db.memberDao().upsert(updatedMember)
            SyncOutboxHelper.enqueueMember(db, updatedMember)
        }
        prefs.markDataSaved()
        onLocalMutation?.invoke()
    }

    suspend fun renewOrChangePlan(
        member: MemberEntity,
        newPlan: PlanEntity,
        adjustmentAmount: Double,
        note: String
    ) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val actor = actorEmail()
        val oldDue = member.nextDueDate
        val newDue = DateUtils.addPlanDuration(
            startMillis = maxOf(oldDue, DateUtils.startOfDay(now)),
            durationValue = newPlan.durationValue,
            unit = DurationUnit.fromKey(newPlan.durationUnit),
            anchorDayOfMonth = member.billingAnchorDay
        )
        val bizId = member.businessId.ifBlank { prefs.getActiveBusinessId() }
        val renewal = RenewalHistoryEntity(
            id = UUID.randomUUID().toString(),
            memberId = member.id,
            oldPlanName = member.planNameSnapshot,
            newPlanName = newPlan.name,
            oldDueDate = oldDue,
            newDueDate = newDue,
            adjustmentAmount = adjustmentAmount,
            note = note.trim(),
            createdAt = now,
            updatedAt = now,
            updatedBy = actor,
            businessId = bizId
        )
        val updatedMember = member.copy(
            planId = newPlan.id,
            planNameSnapshot = newPlan.name,
            customFee = null,
            nextDueDate = newDue,
            partialPaidForCurrentCycle = 0.0,
            status = "ACTIVE",
            updatedAt = now,
            updatedBy = actor
        )
        db.withTransaction {
            db.renewalDao().insert(renewal)
            SyncOutboxHelper.enqueueRenewal(db, renewal)
            db.memberDao().upsert(updatedMember)
            SyncOutboxHelper.enqueueMember(db, updatedMember)
        }
        prefs.markDataSaved()
        onLocalMutation?.invoke()
    }

    suspend fun upsertExpense(expense: ExpenseEntity) = withContext(Dispatchers.IO) {
        val bizId = expense.businessId.ifBlank { prefs.getActiveBusinessId() }
        val entry = expense.copy(updatedAt = System.currentTimeMillis(), updatedBy = actorEmail(), businessId = bizId)
        db.withTransaction {
            db.expenseDao().upsert(entry)
            SyncOutboxHelper.enqueueExpense(db, entry)
        }
        prefs.markDataSaved()
        onLocalMutation?.invoke()
    }

    suspend fun deleteExpense(id: String) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val actor = actorEmail()
        db.withTransaction {
            val existing = db.expenseDao().getAllRaw().firstOrNull { it.id == id }
            db.expenseDao().softDelete(id, now)
            if (existing != null) {
                SyncOutboxHelper.enqueueExpense(db, existing.copy(deleted = true, updatedAt = now, updatedBy = actor))
            }
        }
        prefs.markDataSaved()
        onLocalMutation?.invoke()
    }

    suspend fun upsertTrainer(trainer: TrainerEntity) = withContext(Dispatchers.IO) {
        val bizId = trainer.businessId.ifBlank { prefs.getActiveBusinessId() }
        val entry = trainer.copy(updatedAt = System.currentTimeMillis(), updatedBy = actorEmail(), businessId = bizId)
        db.withTransaction {
            db.trainerDao().upsert(entry)
            SyncOutboxHelper.enqueueTrainer(db, entry)
        }
        prefs.markDataSaved()
        onLocalMutation?.invoke()
    }

    suspend fun deleteTrainer(id: String) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val actor = actorEmail()
        db.withTransaction {
            val existing = db.trainerDao().getAllRaw().firstOrNull { it.id == id }
            db.trainerDao().softDelete(id, now)
            if (existing != null) {
                SyncOutboxHelper.enqueueTrainer(db, existing.copy(deleted = true, updatedAt = now, updatedBy = actor))
            }
        }
        prefs.markDataSaved()
        onLocalMutation?.invoke()
    }

    suspend fun assignTrainerToMember(member: MemberEntity, trainerId: String?) = withContext(Dispatchers.IO) {
        val entry = member.copy(trainerId = trainerId, updatedAt = System.currentTimeMillis(), updatedBy = actorEmail())
        db.withTransaction {
            db.memberDao().upsert(entry)
            SyncOutboxHelper.enqueueMember(db, entry)
        }
        prefs.markDataSaved()
        onLocalMutation?.invoke()
    }

    suspend fun ensureDefaultBatchesSeeded(
        businessId: String? = null,
        businessType: BusinessType? = null
    ) = withContext(Dispatchers.IO) {
        val targetBizId = businessId ?: prefs.getActiveBusinessId()
        val resolvedType = businessType ?: BusinessType.fromKeyOrNull(prefs.getSnapshot().businessType)
        if (resolvedType == null || resolvedType.isShopBusiness) return@withContext

        val existing = db.batchDao().getAllOnceForBusiness(targetBizId)
        if (existing.isEmpty()) {
            val now = System.currentTimeMillis()
            val actor = actorEmail()
            db.batchDao().insertAll(
                listOf(
                    BatchEntity("batch_morning", "Morning", "6:00 AM - 10:00 AM", now, now, actor, false, targetBizId),
                    BatchEntity("batch_evening", "Evening", "5:00 PM - 9:30 PM", now, now, actor, false, targetBizId)
                )
            )
        }
    }

    suspend fun upsertBatch(batch: BatchEntity) = withContext(Dispatchers.IO) {
        val bizId = batch.businessId.ifBlank { prefs.getActiveBusinessId() }
        val entry = batch.copy(updatedAt = System.currentTimeMillis(), updatedBy = actorEmail(), businessId = bizId)
        db.withTransaction {
            db.batchDao().upsert(entry)
            SyncOutboxHelper.enqueueBatch(db, entry)
        }
        prefs.markDataSaved()
        onLocalMutation?.invoke()
    }

    suspend fun deleteBatch(id: String) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val actor = actorEmail()
        db.withTransaction {
            val existing = db.batchDao().getAllRaw().firstOrNull { it.id == id }
            db.batchDao().softDelete(id, now)
            if (existing != null) {
                SyncOutboxHelper.enqueueBatch(db, existing.copy(deleted = true, updatedAt = now, updatedBy = actor))
            }
        }
        prefs.markDataSaved()
        onLocalMutation?.invoke()
    }

    suspend fun assignBatchToMember(member: MemberEntity, batchId: String?) = withContext(Dispatchers.IO) {
        val entry = member.copy(batchId = batchId, updatedAt = System.currentTimeMillis(), updatedBy = actorEmail())
        db.withTransaction {
            db.memberDao().upsert(entry)
            SyncOutboxHelper.enqueueMember(db, entry)
        }
        prefs.markDataSaved()
        onLocalMutation?.invoke()
    }

    suspend fun upsertEnquiry(enquiry: EnquiryEntity) = withContext(Dispatchers.IO) {
        val bizId = enquiry.businessId.ifBlank { prefs.getActiveBusinessId() }
        val entry = enquiry.copy(updatedAt = System.currentTimeMillis(), updatedBy = actorEmail(), businessId = bizId)
        db.withTransaction {
            db.enquiryDao().upsert(entry)
            SyncOutboxHelper.enqueueEnquiry(db, entry)
        }
        prefs.markDataSaved()
        onLocalMutation?.invoke()
    }

    suspend fun deleteEnquiry(id: String) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val actor = actorEmail()
        db.withTransaction {
            val existing = db.enquiryDao().getAllRaw().firstOrNull { it.id == id }
            db.enquiryDao().softDelete(id, now)
            if (existing != null) {
                SyncOutboxHelper.enqueueEnquiry(db, existing.copy(deleted = true, updatedAt = now, updatedBy = actor))
            }
        }
        prefs.markDataSaved()
        onLocalMutation?.invoke()
    }

    suspend fun upsertMeasurement(m: MeasurementEntity) = withContext(Dispatchers.IO) {
        val bizId = m.businessId.ifBlank { prefs.getActiveBusinessId() }
        val entry = m.copy(updatedAt = System.currentTimeMillis(), updatedBy = actorEmail(), businessId = bizId)
        db.withTransaction {
            db.measurementDao().upsert(entry)
            SyncOutboxHelper.enqueueMeasurement(db, entry)
        }
        prefs.markDataSaved()
        onLocalMutation?.invoke()
    }

    suspend fun upsertProduct(p: ProductEntity) = withContext(Dispatchers.IO) {
        val bizId = p.businessId.ifBlank { prefs.getActiveBusinessId() }
        val entry = p.copy(updatedAt = System.currentTimeMillis(), updatedBy = actorEmail(), businessId = bizId)
        db.withTransaction {
            db.productDao().upsertProduct(entry)
            SyncOutboxHelper.enqueueProduct(db, entry)
        }
        prefs.markDataSaved()
        onLocalMutation?.invoke()
    }

    suspend fun deleteProduct(id: String) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val actor = actorEmail()
        db.withTransaction {
            val existing = db.productDao().getAllProductsRaw().firstOrNull { it.id == id }
            db.productDao().softDeleteProduct(id, now)
            if (existing != null) {
                SyncOutboxHelper.enqueueProduct(db, existing.copy(deleted = true, updatedAt = now, updatedBy = actor))
            }
        }
        prefs.markDataSaved()
        onLocalMutation?.invoke()
    }

    suspend fun recordProductSale(
        product: ProductEntity,
        quantity: Int,
        memberId: String?,
        buyerName: String,
        mode: String
    ) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val bizId = product.businessId.ifBlank { prefs.getActiveBusinessId() }
        val entry = ProductSaleEntity(
            id = UUID.randomUUID().toString(),
            productId = product.id,
            productNameSnapshot = product.name,
            quantity = quantity.coerceAtLeast(1),
            totalAmount = product.price * quantity.coerceAtLeast(1),
            memberId = memberId,
            buyerName = buyerName.ifBlank { "Walk-in" },
            mode = mode,
            date = now,
            createdAt = now,
            updatedAt = now,
            updatedBy = actorEmail(),
            businessId = bizId
        )
        db.withTransaction {
            db.productDao().insertSale(entry)
            SyncOutboxHelper.enqueueSale(db, entry)
        }
        prefs.markDataSaved()
        onLocalMutation?.invoke()
    }

    suspend fun addExtraCharge(memberId: String, title: String, amount: Double) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val bizId = prefs.getActiveBusinessId()
        val entry = ExtraChargeEntity(
            id = UUID.randomUUID().toString(),
            memberId = memberId,
            title = title.trim(),
            amount = amount,
            settled = false,
            date = now,
            createdAt = now,
            updatedAt = now,
            updatedBy = actorEmail(),
            businessId = bizId
        )
        db.withTransaction {
            db.extraChargeDao().insert(entry)
            SyncOutboxHelper.enqueueExtraCharge(db, entry)
        }
        prefs.markDataSaved()
        onLocalMutation?.invoke()
    }

    suspend fun settleExtrasForMember(memberId: String) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val actor = actorEmail()
        db.withTransaction {
            val unsettled = db.extraChargeDao().getUnsettledForMember(memberId)
            db.extraChargeDao().settleForMember(memberId, now)
            unsettled.forEach { extra ->
                SyncOutboxHelper.enqueueExtraCharge(
                    db,
                    extra.copy(settled = true, updatedAt = now, updatedBy = actor)
                )
            }
        }
        prefs.markDataSaved()
        onLocalMutation?.invoke()
    }
}
