package com.example.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Serializable
@Entity(
    tableName = "shop_items",
    indices = [
        Index("name"),
        Index("barcode"),
        Index("deleted")
    ]
)
data class ShopItemEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(index = true) val businessId: String = "",
    val name: String,
    val category: String = "",
    val unit: String = "pcs",
    val barcode: String = "",
    val batchNumber: String = "",
    val expiryMillis: Long? = null,
    val serialOrImei: String = "",
    val warrantyMonths: Int = 0,
    val purchasePrice: Double = 0.0,
    val salePrice: Double = 0.0,
    val mrp: Double = 0.0,
    val gstPercent: Double = 0.0,
    val currentStock: Double = 0.0,
    val minStockAlert: Double = 5.0,
    val isActive: Boolean = true,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val updatedBy: String = "",
    val deleted: Boolean = false
)

@Serializable
@Entity(
    tableName = "shop_stock_movements",
    indices = [
        Index("itemId"),
        Index("date"),
        Index("deleted")
    ]
)
data class ShopStockMovementEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(index = true) val businessId: String = "",
    val itemId: String,
    val deltaQty: Double,
    val reason: String = "", // PURCHASE, SALE, ADJUSTMENT, RETURN
    val note: String = "",
    val date: Long = System.currentTimeMillis(),
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val updatedBy: String = "",
    val deleted: Boolean = false
)

@Serializable
@Entity(
    tableName = "shop_customers",
    indices = [
        Index("phone"),
        Index("name"),
        Index("deleted")
    ]
)
data class ShopCustomerEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(index = true) val businessId: String = "",
    val name: String,
    val phone: String = "",
    val address: String = "",
    val gstin: String = "",
    val openingBalance: Double = 0.0,
    val currentBalance: Double = 0.0,
    val creditLimit: Double = 0.0,
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val updatedBy: String = "",
    val deleted: Boolean = false
)

@Serializable
@Entity(
    tableName = "shop_bills",
    indices = [
        Index("customerId"),
        Index("date"),
        Index("billNo"),
        Index("deleted")
    ]
)
data class ShopBillEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(index = true) val businessId: String = "",
    val billNo: String,
    val customerId: String? = null,
    val customerNameSnapshot: String = "Walk-in",
    val itemsJson: String = "[]",
    val subtotal: Double = 0.0,
    val discount: Double = 0.0,
    val gstAmount: Double = 0.0,
    val totalAmount: Double = 0.0,
    val paidAmount: Double = 0.0,
    val paymentMode: String = "Cash",
    val note: String = "",
    val date: Long = System.currentTimeMillis(),
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val updatedBy: String = "",
    val deleted: Boolean = false
)

@Serializable
@Entity(
    tableName = "shop_ledger_entries",
    indices = [
        Index("customerId"),
        Index("date"),
        Index("deleted")
    ]
)
data class ShopLedgerEntryEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(index = true) val businessId: String = "",
    val customerId: String,
    val entryType: String, // DEBIT, CREDIT
    val amount: Double,
    val mode: String = "Cash",
    val referenceId: String = "",
    val note: String = "",
    val date: Long = System.currentTimeMillis(),
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val updatedBy: String = "",
    val deleted: Boolean = false
)

@Serializable
@Entity(
    tableName = "shop_suppliers",
    indices = [
        Index("name"),
        Index("deleted")
    ]
)
data class ShopSupplierEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(index = true) val businessId: String = "",
    val name: String,
    val phone: String = "",
    val gstin: String = "",
    val address: String = "",
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val updatedBy: String = "",
    val deleted: Boolean = false
)
