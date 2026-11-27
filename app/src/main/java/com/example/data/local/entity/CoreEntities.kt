package com.example.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Serializable
@Entity(
    tableName = "plans",
    indices = [Index("deleted")]
)
data class PlanEntity(
    @PrimaryKey val id: String,
    val name: String,
    val durationValue: Int,
    val durationUnit: String, // "days" or "months"
    val price: Double,
    val admissionFee: Double = 0.0,
    val isDefault: Boolean = false,
    val isSample: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val updatedBy: String = "",
    val deleted: Boolean = false,
    @ColumnInfo(index = true) val businessId: String = ""
)

@Serializable
@Entity(
    tableName = "members",
    indices = [
        Index("status"),
        Index("nextDueDate"),
        Index("memberCode"),
        Index("phone"),
        Index("archivedAt"),
        Index("deleted")
    ]
)
data class MemberEntity(
    @PrimaryKey val id: String,
    val memberCode: String,
    val name: String,
    val phone: String = "",
    val dob: Long? = null,
    val gender: String = "",
    val emergencyContact: String = "",
    val address: String = "",
    val joinDate: Long,
    val planId: String? = null,
    val planNameSnapshot: String = "",
    val customFee: Double? = null,
    val nextDueDate: Long,
    val billingAnchorDay: Int = 1,
    val partialPaidForCurrentCycle: Double = 0.0,
    val admissionFeePending: Double = 0.0,
    val referralDiscountPending: Double = 0.0,
    val trainerId: String? = null,
    val batchId: String? = null,
    val referredBy: String? = null,
    val photoPath: String? = null,
    val photoThumbnailBase64: String? = null,
    val status: String = "ACTIVE", // ACTIVE, DUE_SOON, OVERDUE, FROZEN, INACTIVE
    val manualInactive: Boolean = false,
    val frozenFrom: Long? = null,
    val frozenTo: Long? = null,
    val archivedAt: Long? = null,
    val notes: String = "",
    val isSample: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val updatedBy: String = "",
    val deleted: Boolean = false,
    @ColumnInfo(index = true) val businessId: String = ""
)

@Serializable
@Entity(
    tableName = "payments",
    indices = [
        Index("memberId"),
        Index("date"),
        Index("receiptNo"),
        Index("deleted")
    ]
)
data class PaymentEntity(
    @PrimaryKey val id: String,
    val memberId: String,
    val memberNameSnapshot: String,
    val memberCodeSnapshot: String,
    val planNameSnapshot: String = "",
    val amount: Double, // Positive for payment, negative or tagged for refund/adjustment
    val discount: Double = 0.0,
    val admissionFee: Double = 0.0,
    val lateFeePaid: Double = 0.0,
    val extrasPaid: Double = 0.0,
    val gstAmount: Double = 0.0,
    val mode: String = "UPI", // UPI, Cash, Card, Other
    val receiptNo: String,
    val note: String = "",
    val type: String = "payment", // payment, adjustment, refund
    val date: Long = System.currentTimeMillis(),
    val balanceAfterPayment: Double = 0.0,
    val nextDueDateAfterPayment: Long = 0L,
    val isSample: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val updatedBy: String = "",
    val deleted: Boolean = false,
    @ColumnInfo(index = true) val businessId: String = ""
)

@Serializable
@Entity(
    tableName = "reminder_logs",
    indices = [
        Index("memberId"),
        Index("sentAt")
    ]
)
data class ReminderLogEntity(
    @PrimaryKey val id: String,
    val memberId: String,
    val channel: String, // WHATSAPP, SMS
    val amount: Double,
    val messagePreview: String = "",
    val sentAt: Long = System.currentTimeMillis(),
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val updatedBy: String = "",
    val deleted: Boolean = false,
    @ColumnInfo(index = true) val businessId: String = ""
)
