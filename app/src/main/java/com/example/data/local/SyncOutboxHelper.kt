package com.example.data.local

import com.example.core.config.BusinessType
import com.example.data.local.entity.AttendanceEntity
import com.example.data.local.entity.BatchEntity
import com.example.data.local.entity.EnquiryEntity
import com.example.data.local.entity.ExpenseEntity
import com.example.data.local.entity.ExtraChargeEntity
import com.example.data.local.entity.MeasurementEntity
import com.example.data.local.entity.MemberEntity
import com.example.data.local.entity.MemberFreezeEntity
import com.example.data.local.entity.PaymentEntity
import com.example.data.local.entity.PlanEntity
import com.example.data.local.entity.ProductEntity
import com.example.data.local.entity.ProductSaleEntity
import com.example.data.local.entity.ReminderLogEntity
import com.example.data.local.entity.RenewalHistoryEntity
import com.example.data.local.entity.ShopBillEntity
import com.example.data.local.entity.ShopCustomerEntity
import com.example.data.local.entity.ShopItemEntity
import com.example.data.local.entity.ShopLedgerEntryEntity
import com.example.data.local.entity.ShopStockMovementEntity
import com.example.data.local.entity.ShopSupplierEntity
import com.example.data.local.entity.SyncOutboxEntity
import com.example.data.local.entity.TrainerEntity
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

object SyncCollections {
    const val PLANS = "plans"
    const val MEMBERS = "members"
    const val PAYMENTS = "payments"
    const val REMINDER_LOGS = "reminderLogs"
    const val ATTENDANCE = "attendance"
    const val FREEZES = "freezes"
    const val RENEWALS = "renewals"
    const val EXPENSES = "expenses"
    const val TRAINERS = "trainers"
    const val BATCHES = "batches"
    const val ENQUIRIES = "enquiries"
    const val MEASUREMENTS = "measurements"
    const val PRODUCTS = "products"
    const val SALES = "sales"
    const val EXTRAS = "extras"
    const val SHOP_ITEMS = "shopItems"
    const val SHOP_STOCK_MOVEMENTS = "shopStockMovements"
    const val SHOP_CUSTOMERS = "shopCustomers"
    const val SHOP_BILLS = "shopBills"
    const val SHOP_LEDGER_ENTRIES = "shopLedgerEntries"
    const val SHOP_SUPPLIERS = "shopSuppliers"
    const val SHOP_PURCHASES = "shopPurchases"
    const val SHOP_PRESCRIPTIONS = "shopPrescriptions"
    const val SHOP_REPAIRS = "shopRepairs"
    const val SHOP_INSTALLMENTS = "shopInstallments"
    const val SHOP_SERIAL_UNITS = "shopSerialUnits"
    const val SHOP_DAY_BOOK = "shopDayBook"
    const val SETTINGS = "settings"

    val APPEND_ONLY = setOf(
        PAYMENTS,
        REMINDER_LOGS,
        FREEZES,
        RENEWALS,
        SHOP_BILLS,
        SHOP_STOCK_MOVEMENTS,
        SHOP_LEDGER_ENTRIES,
        SHOP_PURCHASES,
        SHOP_PRESCRIPTIONS
    )

    val OWNER_ONLY_MUTABLE = setOf(
        PLANS,
        TRAINERS,
        BATCHES,
        PRODUCTS,
        SHOP_ITEMS,
        SHOP_SUPPLIERS,
        EXPENSES,
        EXTRAS,
        SETTINGS
    )

    val STAFF_WRITABLE_MUTABLE = setOf(
        MEMBERS,
        ATTENDANCE,
        ENQUIRIES,
        MEASUREMENTS,
        SHOP_CUSTOMERS,
        SALES,
        SHOP_REPAIRS,
        SHOP_INSTALLMENTS,
        SHOP_SERIAL_UNITS,
        SHOP_DAY_BOOK
    )

    val GYM_SYNCED = listOf(
        PLANS,
        MEMBERS,
        PAYMENTS,
        REMINDER_LOGS,
        ATTENDANCE,
        FREEZES,
        RENEWALS,
        EXPENSES,
        TRAINERS,
        BATCHES,
        ENQUIRIES,
        MEASUREMENTS,
        PRODUCTS,
        SALES,
        EXTRAS
    )

    val TUITION_SYNCED = listOf(
        PLANS,
        MEMBERS,
        PAYMENTS,
        REMINDER_LOGS,
        ATTENDANCE,
        RENEWALS,
        EXPENSES,
        BATCHES,
        ENQUIRIES
    )

    val SHOP_SYNCED = listOf(
        SHOP_ITEMS,
        SHOP_STOCK_MOVEMENTS,
        SHOP_CUSTOMERS,
        SHOP_BILLS,
        SHOP_LEDGER_ENTRIES,
        SHOP_SUPPLIERS
    )

    val ALL_SYNCED = GYM_SYNCED + SHOP_SYNCED

    val MUTABLE_SUBCOLLECTIONS = ALL_SYNCED.filterNot { it in APPEND_ONLY }

    fun forBusinessType(type: BusinessType): List<String> = when (type) {
        BusinessType.GYM -> GYM_SYNCED
        BusinessType.TUITION -> TUITION_SYNCED
        BusinessType.PHARMACY, BusinessType.GROCERY, BusinessType.ELECTRONICS -> SHOP_SYNCED
    }

    fun mutableForBusinessType(type: BusinessType): List<String> =
        forBusinessType(type).filterNot { it in APPEND_ONLY }
}

object SyncOutboxHelper {
    val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    inline fun <reified T> outboxEntry(
        collection: String,
        docId: String,
        operation: String,
        entity: T,
        createdAt: Long = System.currentTimeMillis(),
        businessId: String = ""
    ): SyncOutboxEntity {
        return SyncOutboxEntity(
            id = "$collection:$docId",
            collection = collection,
            docId = docId,
            operation = operation,
            payload = json.encodeToString(entity),
            createdAt = createdAt,
            changedAt = createdAt,
            attempts = 0,
            permanentFailure = false,
            lastError = null,
            businessId = businessId
        )
    }

    suspend fun enqueuePlan(db: GymBookDatabase, entity: PlanEntity) {
        db.syncOutboxDao().upsert(
            outboxEntry(
                collection = SyncCollections.PLANS,
                docId = entity.id,
                operation = if (entity.deleted) "DELETE" else "UPSERT",
                entity = entity,
                createdAt = entity.updatedAt,
                businessId = entity.businessId
            )
        )
    }

    suspend fun enqueueMember(db: GymBookDatabase, entity: MemberEntity) {
        db.syncOutboxDao().upsert(
            outboxEntry(
                collection = SyncCollections.MEMBERS,
                docId = entity.id,
                operation = if (entity.deleted) "DELETE" else "UPSERT",
                entity = entity,
                createdAt = entity.updatedAt,
                businessId = entity.businessId
            )
        )
    }

    suspend fun enqueuePayment(db: GymBookDatabase, entity: PaymentEntity) {
        db.syncOutboxDao().upsert(
            outboxEntry(
                collection = SyncCollections.PAYMENTS,
                docId = entity.id,
                operation = "UPSERT",
                entity = entity,
                createdAt = entity.updatedAt,
                businessId = entity.businessId
            )
        )
    }

    suspend fun enqueueReminderLog(db: GymBookDatabase, entity: ReminderLogEntity) {
        db.syncOutboxDao().upsert(
            outboxEntry(
                collection = SyncCollections.REMINDER_LOGS,
                docId = entity.id,
                operation = if (entity.deleted) "DELETE" else "UPSERT",
                entity = entity,
                createdAt = entity.updatedAt,
                businessId = entity.businessId
            )
        )
    }

    suspend fun enqueueAttendance(db: GymBookDatabase, entity: AttendanceEntity) {
        db.syncOutboxDao().upsert(
            outboxEntry(
                collection = SyncCollections.ATTENDANCE,
                docId = entity.id,
                operation = if (entity.deleted) "DELETE" else "UPSERT",
                entity = entity,
                createdAt = entity.updatedAt,
                businessId = entity.businessId
            )
        )
    }

    suspend fun enqueueFreeze(db: GymBookDatabase, entity: MemberFreezeEntity) {
        db.syncOutboxDao().upsert(
            outboxEntry(
                collection = SyncCollections.FREEZES,
                docId = entity.id,
                operation = if (entity.deleted) "DELETE" else "UPSERT",
                entity = entity,
                createdAt = entity.updatedAt,
                businessId = entity.businessId
            )
        )
    }

    suspend fun enqueueRenewal(db: GymBookDatabase, entity: RenewalHistoryEntity) {
        db.syncOutboxDao().upsert(
            outboxEntry(
                collection = SyncCollections.RENEWALS,
                docId = entity.id,
                operation = if (entity.deleted) "DELETE" else "UPSERT",
                entity = entity,
                createdAt = entity.updatedAt,
                businessId = entity.businessId
            )
        )
    }

    suspend fun enqueueExpense(db: GymBookDatabase, entity: ExpenseEntity) {
        db.syncOutboxDao().upsert(
            outboxEntry(
                collection = SyncCollections.EXPENSES,
                docId = entity.id,
                operation = if (entity.deleted) "DELETE" else "UPSERT",
                entity = entity,
                createdAt = entity.updatedAt,
                businessId = entity.businessId
            )
        )
    }

    suspend fun enqueueTrainer(db: GymBookDatabase, entity: TrainerEntity) {
        db.syncOutboxDao().upsert(
            outboxEntry(
                collection = SyncCollections.TRAINERS,
                docId = entity.id,
                operation = if (entity.deleted) "DELETE" else "UPSERT",
                entity = entity,
                createdAt = entity.updatedAt,
                businessId = entity.businessId
            )
        )
    }

    suspend fun enqueueBatch(db: GymBookDatabase, entity: BatchEntity) {
        db.syncOutboxDao().upsert(
            outboxEntry(
                collection = SyncCollections.BATCHES,
                docId = entity.id,
                operation = if (entity.deleted) "DELETE" else "UPSERT",
                entity = entity,
                createdAt = entity.updatedAt,
                businessId = entity.businessId
            )
        )
    }

    suspend fun enqueueEnquiry(db: GymBookDatabase, entity: EnquiryEntity) {
        db.syncOutboxDao().upsert(
            outboxEntry(
                collection = SyncCollections.ENQUIRIES,
                docId = entity.id,
                operation = if (entity.deleted) "DELETE" else "UPSERT",
                entity = entity,
                createdAt = entity.updatedAt,
                businessId = entity.businessId
            )
        )
    }

    suspend fun enqueueMeasurement(db: GymBookDatabase, entity: MeasurementEntity) {
        db.syncOutboxDao().upsert(
            outboxEntry(
                collection = SyncCollections.MEASUREMENTS,
                docId = entity.id,
                operation = if (entity.deleted) "DELETE" else "UPSERT",
                entity = entity,
                createdAt = entity.updatedAt,
                businessId = entity.businessId
            )
        )
    }

    suspend fun enqueueProduct(db: GymBookDatabase, entity: ProductEntity) {
        db.syncOutboxDao().upsert(
            outboxEntry(
                collection = SyncCollections.PRODUCTS,
                docId = entity.id,
                operation = if (entity.deleted) "DELETE" else "UPSERT",
                entity = entity,
                createdAt = entity.updatedAt,
                businessId = entity.businessId
            )
        )
    }

    suspend fun enqueueSale(db: GymBookDatabase, entity: ProductSaleEntity) {
        db.syncOutboxDao().upsert(
            outboxEntry(
                collection = SyncCollections.SALES,
                docId = entity.id,
                operation = if (entity.deleted) "DELETE" else "UPSERT",
                entity = entity,
                createdAt = entity.updatedAt,
                businessId = entity.businessId
            )
        )
    }

    suspend fun enqueueExtraCharge(db: GymBookDatabase, entity: ExtraChargeEntity) {
        db.syncOutboxDao().upsert(
            outboxEntry(
                collection = SyncCollections.EXTRAS,
                docId = entity.id,
                operation = if (entity.deleted) "DELETE" else "UPSERT",
                entity = entity,
                createdAt = entity.updatedAt,
                businessId = entity.businessId
            )
        )
    }

    suspend fun enqueueShopItem(db: GymBookDatabase, entity: ShopItemEntity) {
        db.syncOutboxDao().upsert(
            outboxEntry(
                collection = SyncCollections.SHOP_ITEMS,
                docId = entity.id,
                operation = if (entity.deleted) "DELETE" else "UPSERT",
                entity = entity,
                createdAt = entity.updatedAt,
                businessId = entity.businessId
            )
        )
    }

    suspend fun enqueueShopCustomer(db: GymBookDatabase, entity: ShopCustomerEntity) {
        db.syncOutboxDao().upsert(
            outboxEntry(
                collection = SyncCollections.SHOP_CUSTOMERS,
                docId = entity.id,
                operation = if (entity.deleted) "DELETE" else "UPSERT",
                entity = entity,
                createdAt = entity.updatedAt,
                businessId = entity.businessId
            )
        )
    }

    suspend fun enqueueShopStockMovement(db: GymBookDatabase, entity: ShopStockMovementEntity) {
        db.syncOutboxDao().upsert(
            outboxEntry(
                collection = SyncCollections.SHOP_STOCK_MOVEMENTS,
                docId = entity.id,
                operation = if (entity.deleted) "DELETE" else "UPSERT",
                entity = entity,
                createdAt = entity.updatedAt,
                businessId = entity.businessId
            )
        )
    }

    suspend fun enqueueShopBill(db: GymBookDatabase, entity: ShopBillEntity) {
        db.syncOutboxDao().upsert(
            outboxEntry(
                collection = SyncCollections.SHOP_BILLS,
                docId = entity.id,
                operation = if (entity.deleted) "DELETE" else "UPSERT",
                entity = entity,
                createdAt = entity.updatedAt,
                businessId = entity.businessId
            )
        )
    }

    suspend fun enqueueShopLedgerEntry(db: GymBookDatabase, entity: ShopLedgerEntryEntity) {
        db.syncOutboxDao().upsert(
            outboxEntry(
                collection = SyncCollections.SHOP_LEDGER_ENTRIES,
                docId = entity.id,
                operation = if (entity.deleted) "DELETE" else "UPSERT",
                entity = entity,
                createdAt = entity.updatedAt,
                businessId = entity.businessId
            )
        )
    }

    suspend fun enqueueShopSupplier(db: GymBookDatabase, entity: ShopSupplierEntity) {
        db.syncOutboxDao().upsert(
            outboxEntry(
                collection = SyncCollections.SHOP_SUPPLIERS,
                docId = entity.id,
                operation = if (entity.deleted) "DELETE" else "UPSERT",
                entity = entity,
                createdAt = entity.updatedAt,
                businessId = entity.businessId
            )
        )
    }
}
