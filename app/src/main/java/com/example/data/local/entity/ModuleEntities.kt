package com.example.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Serializable
@Entity(
    tableName = "attendance",
    indices = [
        Index("memberId"),
        Index("dateDayMillis"),
        Index("deleted")
    ]
)
data class AttendanceEntity(
    @PrimaryKey val id: String,
    val memberId: String,
    val memberNameSnapshot: String,
    val memberCodeSnapshot: String,
    val dateDayMillis: Long,
    val checkedInAt: Long = System.currentTimeMillis(),
    val method: String = "MANUAL", // MANUAL, QR
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val updatedBy: String = "",
    val deleted: Boolean = false,
    @ColumnInfo(index = true) val businessId: String = ""
)

@Serializable
@Entity(
    tableName = "member_freezes",
    indices = [Index("memberId"), Index("deleted")]
)
data class MemberFreezeEntity(
    @PrimaryKey val id: String,
    val memberId: String,
    val fromDate: Long,
    val toDate: Long,
    val daysAdded: Int,
    val reason: String = "",
    val isActive: Boolean = true,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val updatedBy: String = "",
    val deleted: Boolean = false,
    @ColumnInfo(index = true) val businessId: String = ""
)

@Serializable
@Entity(
    tableName = "renewal_history",
    indices = [Index("memberId"), Index("deleted")]
)
data class RenewalHistoryEntity(
    @PrimaryKey val id: String,
    val memberId: String,
    val oldPlanName: String,
    val newPlanName: String,
    val oldDueDate: Long,
    val newDueDate: Long,
    val adjustmentAmount: Double = 0.0,
    val note: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val updatedBy: String = "",
    val deleted: Boolean = false,
    @ColumnInfo(index = true) val businessId: String = ""
)

@Serializable
@Entity(
    tableName = "expenses",
    indices = [Index("date"), Index("category"), Index("deleted")]
)
data class ExpenseEntity(
    @PrimaryKey val id: String,
    val category: String, // Rent, Electricity, Salary, Equipment, Maintenance, Supplements, Other
    val amount: Double,
    val date: Long,
    val note: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val updatedBy: String = "",
    val deleted: Boolean = false,
    @ColumnInfo(index = true) val businessId: String = ""
)

@Serializable
@Entity(
    tableName = "trainers",
    indices = [Index("deleted")]
)
data class TrainerEntity(
    @PrimaryKey val id: String,
    val name: String,
    val phone: String = "",
    val photoPath: String? = null,
    val speciality: String = "",
    val joiningDate: Long = System.currentTimeMillis(),
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val updatedBy: String = "",
    val deleted: Boolean = false,
    @ColumnInfo(index = true) val businessId: String = ""
)

@Serializable
@Entity(
    tableName = "batches",
    indices = [Index("deleted")]
)
data class BatchEntity(
    @PrimaryKey val id: String,
    val name: String,
    val timingLabel: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val updatedBy: String = "",
    val deleted: Boolean = false,
    @ColumnInfo(index = true) val businessId: String = ""
)

@Serializable
@Entity(
    tableName = "enquiries",
    indices = [Index("status"), Index("followUpDate"), Index("deleted")]
)
data class EnquiryEntity(
    @PrimaryKey val id: String,
    val name: String,
    val phone: String = "",
    val interest: String = "",
    val source: String = "Walk-in",
    val followUpDate: Long? = null,
    val status: String = "NEW", // NEW, FOLLOW_UP, JOINED, LOST
    val note: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val updatedBy: String = "",
    val deleted: Boolean = false,
    @ColumnInfo(index = true) val businessId: String = ""
)

@Serializable
@Entity(
    tableName = "measurements",
    indices = [Index("memberId"), Index("date"), Index("deleted")]
)
data class MeasurementEntity(
    @PrimaryKey val id: String,
    val memberId: String,
    val date: Long,
    val weightKg: Double? = null,
    val heightCm: Double? = null,
    val chestIn: Double? = null,
    val waistIn: Double? = null,
    val armsIn: Double? = null,
    val beforePhotoPath: String? = null,
    val afterPhotoPath: String? = null,
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val updatedBy: String = "",
    val deleted: Boolean = false,
    @ColumnInfo(index = true) val businessId: String = ""
)

@Serializable
@Entity(
    tableName = "products",
    indices = [Index("deleted")]
)
data class ProductEntity(
    @PrimaryKey val id: String,
    val name: String,
    val price: Double,
    val note: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val updatedBy: String = "",
    val deleted: Boolean = false,
    @ColumnInfo(index = true) val businessId: String = ""
)

@Serializable
@Entity(
    tableName = "product_sales",
    indices = [Index("date"), Index("memberId"), Index("deleted")]
)
data class ProductSaleEntity(
    @PrimaryKey val id: String,
    val productId: String,
    val productNameSnapshot: String,
    val quantity: Int = 1,
    val totalAmount: Double,
    val memberId: String? = null,
    val buyerName: String = "Walk-in",
    val mode: String = "Cash",
    val date: Long = System.currentTimeMillis(),
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val updatedBy: String = "",
    val deleted: Boolean = false,
    @ColumnInfo(index = true) val businessId: String = ""
)

@Serializable
@Entity(
    tableName = "extra_charges",
    indices = [Index("memberId"), Index("settled"), Index("deleted")]
)
data class ExtraChargeEntity(
    @PrimaryKey val id: String,
    val memberId: String,
    val title: String,
    val amount: Double,
    val settled: Boolean = false,
    val date: Long = System.currentTimeMillis(),
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val updatedBy: String = "",
    val deleted: Boolean = false,
    @ColumnInfo(index = true) val businessId: String = ""
)
