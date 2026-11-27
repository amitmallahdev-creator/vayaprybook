package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.local.entity.MemberEntity
import com.example.data.local.entity.PaymentEntity
import com.example.data.local.entity.PlanEntity
import com.example.data.local.entity.ReminderLogEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface PlanDao {
    @Query("SELECT * FROM plans WHERE deleted = 0 ORDER BY price ASC")
    fun observeActivePlans(): Flow<List<PlanEntity>>

    @Query("SELECT * FROM plans WHERE businessId = :businessId AND deleted = 0 ORDER BY price ASC")
    fun observeActivePlansForBusiness(businessId: String): Flow<List<PlanEntity>>

    @Query("SELECT * FROM plans WHERE deleted = 0 ORDER BY price ASC")
    suspend fun getAllPlansOnce(): List<PlanEntity>

    @Query("SELECT * FROM plans WHERE businessId = :businessId AND deleted = 0 ORDER BY price ASC")
    suspend fun getAllPlansOnceForBusiness(businessId: String): List<PlanEntity>

    @Query("SELECT * FROM plans")
    suspend fun getAllPlansRaw(): List<PlanEntity>

    @Query("SELECT * FROM plans WHERE id = :id AND deleted = 0 LIMIT 1")
    suspend fun getById(id: String): PlanEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(plan: PlanEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(plans: List<PlanEntity>)

    @Query("UPDATE plans SET deleted = 1, updatedAt = :now WHERE id = :id")
    suspend fun softDelete(id: String, now: Long = System.currentTimeMillis())

    @Query("UPDATE plans SET businessId = :businessId WHERE businessId = ''")
    suspend fun retagLegacyBusinessId(businessId: String)

    @Query("DELETE FROM plans WHERE isSample = 1")
    suspend fun deleteSamplePlans()

    @Query("DELETE FROM plans WHERE isSample = 1 AND businessId = :businessId")
    suspend fun deleteSamplePlansForBusiness(businessId: String)

    @Query("DELETE FROM plans WHERE businessId = :businessId")
    suspend fun hardDeleteForBusiness(businessId: String)

    @Query("DELETE FROM plans")
    suspend fun hardDeleteAll()
}

@Dao
interface MemberDao {
    @Query("SELECT * FROM members WHERE deleted = 0 AND archivedAt IS NULL ORDER BY name ASC")
    fun observeActiveMembers(): Flow<List<MemberEntity>>

    @Query("SELECT * FROM members WHERE businessId = :businessId AND deleted = 0 AND archivedAt IS NULL ORDER BY name ASC")
    fun observeActiveMembersForBusiness(businessId: String): Flow<List<MemberEntity>>

    @Query("SELECT * FROM members WHERE deleted = 0 AND archivedAt IS NOT NULL ORDER BY archivedAt DESC")
    fun observeArchivedMembers(): Flow<List<MemberEntity>>

    @Query("SELECT * FROM members WHERE businessId = :businessId AND deleted = 0 AND archivedAt IS NOT NULL ORDER BY archivedAt DESC")
    fun observeArchivedMembersForBusiness(businessId: String): Flow<List<MemberEntity>>

    @Query("SELECT * FROM members WHERE id = :id AND deleted = 0 LIMIT 1")
    fun observeMemberById(id: String): Flow<MemberEntity?>

    @Query("SELECT * FROM members WHERE id = :id AND deleted = 0 LIMIT 1")
    suspend fun getById(id: String): MemberEntity?

    @Query("SELECT * FROM members WHERE deleted = 0 AND archivedAt IS NULL")
    suspend fun getAllActiveMembersOnce(): List<MemberEntity>

    @Query("SELECT * FROM members WHERE businessId = :businessId AND deleted = 0 AND archivedAt IS NULL")
    suspend fun getAllActiveMembersOnceForBusiness(businessId: String): List<MemberEntity>

    @Query("SELECT * FROM members")
    suspend fun getAllMembersRaw(): List<MemberEntity>

    @Query("SELECT * FROM members WHERE deleted = 0 AND phone = :phone LIMIT 1")
    suspend fun findByPhone(phone: String): MemberEntity?

    @Query("SELECT * FROM members WHERE businessId = :businessId AND deleted = 0 AND phone = :phone LIMIT 1")
    suspend fun findByPhoneForBusiness(businessId: String, phone: String): MemberEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(member: MemberEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(members: List<MemberEntity>)

    @Update
    suspend fun update(member: MemberEntity)

    @Query("UPDATE members SET archivedAt = :now, updatedAt = :now WHERE id = :id")
    suspend fun archive(id: String, now: Long = System.currentTimeMillis())

    @Query("UPDATE members SET archivedAt = NULL, updatedAt = :now WHERE id = :id")
    suspend fun restore(id: String, now: Long = System.currentTimeMillis())

    @Query("UPDATE members SET businessId = :businessId WHERE businessId = ''")
    suspend fun retagLegacyBusinessId(businessId: String)

    @Query("DELETE FROM members WHERE isSample = 1")
    suspend fun deleteSampleMembers()

    @Query("DELETE FROM members WHERE isSample = 1 AND businessId = :businessId")
    suspend fun deleteSampleMembersForBusiness(businessId: String)

    @Query("DELETE FROM members WHERE businessId = :businessId")
    suspend fun hardDeleteForBusiness(businessId: String)

    @Query("DELETE FROM members")
    suspend fun hardDeleteAll()
}

@Dao
interface PaymentDao {
    @Query("SELECT * FROM payments WHERE deleted = 0 ORDER BY date DESC")
    fun observeAllPayments(): Flow<List<PaymentEntity>>

    @Query("SELECT * FROM payments WHERE businessId = :businessId AND deleted = 0 ORDER BY date DESC")
    fun observeAllPaymentsForBusiness(businessId: String): Flow<List<PaymentEntity>>

    @Query("SELECT * FROM payments WHERE memberId = :memberId AND deleted = 0 ORDER BY date DESC")
    fun observePaymentsForMember(memberId: String): Flow<List<PaymentEntity>>

    @Query("SELECT * FROM payments WHERE id = :id AND deleted = 0 LIMIT 1")
    suspend fun getById(id: String): PaymentEntity?

    @Query("SELECT * FROM payments")
    suspend fun getAllPaymentsRaw(): List<PaymentEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(payment: PaymentEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(payments: List<PaymentEntity>)

    @Query("UPDATE payments SET businessId = :businessId WHERE businessId = ''")
    suspend fun retagLegacyBusinessId(businessId: String)

    @Query("DELETE FROM payments WHERE isSample = 1")
    suspend fun deleteSamplePayments()

    @Query("DELETE FROM payments WHERE isSample = 1 AND businessId = :businessId")
    suspend fun deleteSamplePaymentsForBusiness(businessId: String)

    @Query("DELETE FROM payments WHERE businessId = :businessId")
    suspend fun hardDeleteForBusiness(businessId: String)

    @Query("DELETE FROM payments")
    suspend fun hardDeleteAll()
}

@Dao
interface ReminderLogDao {
    @Query("SELECT * FROM reminder_logs WHERE memberId = :memberId AND deleted = 0 ORDER BY sentAt DESC")
    fun observeLogsForMember(memberId: String): Flow<List<ReminderLogEntity>>

    @Query("SELECT * FROM reminder_logs WHERE deleted = 0 ORDER BY sentAt DESC")
    fun observeAllLogs(): Flow<List<ReminderLogEntity>>

    @Query("SELECT * FROM reminder_logs WHERE businessId = :businessId AND deleted = 0 ORDER BY sentAt DESC")
    fun observeAllLogsForBusiness(businessId: String): Flow<List<ReminderLogEntity>>

    @Query("SELECT * FROM reminder_logs")
    suspend fun getAllLogsRaw(): List<ReminderLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(log: ReminderLogEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(logs: List<ReminderLogEntity>)

    @Query("UPDATE reminder_logs SET businessId = :businessId WHERE businessId = ''")
    suspend fun retagLegacyBusinessId(businessId: String)

    @Query("DELETE FROM reminder_logs WHERE businessId = :businessId")
    suspend fun hardDeleteForBusiness(businessId: String)

    @Query("DELETE FROM reminder_logs")
    suspend fun hardDeleteAll()
}
