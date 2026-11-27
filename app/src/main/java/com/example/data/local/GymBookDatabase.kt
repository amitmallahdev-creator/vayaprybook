package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.room.withTransaction
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.local.dao.AttendanceDao
import com.example.data.local.dao.BatchDao
import com.example.data.local.dao.EnquiryDao
import com.example.data.local.dao.ExpenseDao
import com.example.data.local.dao.ExtraChargeDao
import com.example.data.local.dao.FreezeDao
import com.example.data.local.dao.MeasurementDao
import com.example.data.local.dao.MemberDao
import com.example.data.local.dao.PaymentDao
import com.example.data.local.dao.PlanDao
import com.example.data.local.dao.ProductDao
import com.example.data.local.dao.ReminderLogDao
import com.example.data.local.dao.RenewalDao
import com.example.data.local.dao.ShopBillDao
import com.example.data.local.dao.ShopCustomerDao
import com.example.data.local.dao.ShopItemDao
import com.example.data.local.dao.ShopLedgerDao
import com.example.data.local.dao.ShopStockMovementDao
import com.example.data.local.dao.ShopSupplierDao
import com.example.data.local.dao.SyncOutboxDao
import com.example.data.local.dao.SyncStateDao
import com.example.data.local.dao.TrainerDao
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
import com.example.data.local.entity.SyncCollectionStateEntity
import com.example.data.local.entity.SyncOutboxEntity
import com.example.data.local.entity.TrainerEntity

@Database(
    entities = [
        PlanEntity::class,
        MemberEntity::class,
        PaymentEntity::class,
        ReminderLogEntity::class,
        AttendanceEntity::class,
        MemberFreezeEntity::class,
        RenewalHistoryEntity::class,
        ExpenseEntity::class,
        TrainerEntity::class,
        BatchEntity::class,
        EnquiryEntity::class,
        MeasurementEntity::class,
        ProductEntity::class,
        ProductSaleEntity::class,
        ExtraChargeEntity::class,
        ShopItemEntity::class,
        ShopStockMovementEntity::class,
        ShopCustomerEntity::class,
        ShopBillEntity::class,
        ShopLedgerEntryEntity::class,
        ShopSupplierEntity::class,
        SyncOutboxEntity::class,
        SyncCollectionStateEntity::class
    ],
    version = 7,
    exportSchema = false
)
abstract class GymBookDatabase : RoomDatabase() {
    abstract fun planDao(): PlanDao
    abstract fun memberDao(): MemberDao
    abstract fun paymentDao(): PaymentDao
    abstract fun reminderLogDao(): ReminderLogDao
    abstract fun attendanceDao(): AttendanceDao
    abstract fun freezeDao(): FreezeDao
    abstract fun renewalDao(): RenewalDao
    abstract fun expenseDao(): ExpenseDao
    abstract fun trainerDao(): TrainerDao
    abstract fun batchDao(): BatchDao
    abstract fun enquiryDao(): EnquiryDao
    abstract fun measurementDao(): MeasurementDao
    abstract fun productDao(): ProductDao
    abstract fun extraChargeDao(): ExtraChargeDao
    abstract fun shopItemDao(): ShopItemDao
    abstract fun shopStockMovementDao(): ShopStockMovementDao
    abstract fun shopCustomerDao(): ShopCustomerDao
    abstract fun shopBillDao(): ShopBillDao
    abstract fun shopLedgerDao(): ShopLedgerDao
    abstract fun shopSupplierDao(): ShopSupplierDao
    abstract fun syncOutboxDao(): SyncOutboxDao
    abstract fun syncStateDao(): SyncStateDao

    suspend fun retagLegacyRows(businessId: String) {
        val cleanId = businessId.trim()
        if (cleanId.isEmpty()) return
        withTransaction {
            planDao().retagLegacyBusinessId(cleanId)
            memberDao().retagLegacyBusinessId(cleanId)
            paymentDao().retagLegacyBusinessId(cleanId)
            reminderLogDao().retagLegacyBusinessId(cleanId)
            attendanceDao().retagLegacyBusinessId(cleanId)
            freezeDao().retagLegacyBusinessId(cleanId)
            renewalDao().retagLegacyBusinessId(cleanId)
            expenseDao().retagLegacyBusinessId(cleanId)
            trainerDao().retagLegacyBusinessId(cleanId)
            batchDao().retagLegacyBusinessId(cleanId)
            enquiryDao().retagLegacyBusinessId(cleanId)
            measurementDao().retagLegacyBusinessId(cleanId)
            productDao().retagLegacyProductsBusinessId(cleanId)
            productDao().retagLegacySalesBusinessId(cleanId)
            extraChargeDao().retagLegacyBusinessId(cleanId)
            shopItemDao().retagLegacyBusinessId(cleanId)
            shopStockMovementDao().retagLegacyBusinessId(cleanId)
            shopCustomerDao().retagLegacyBusinessId(cleanId)
            shopBillDao().retagLegacyBusinessId(cleanId)
            shopLedgerDao().retagLegacyBusinessId(cleanId)
            shopSupplierDao().retagLegacyBusinessId(cleanId)
            syncOutboxDao().retagLegacyBusinessId(cleanId)
            syncStateDao().retagLegacyBusinessId(cleanId)
        }
    }

    suspend fun clearAllBusinessData() {
        withTransaction {
            planDao().hardDeleteAll()
            memberDao().hardDeleteAll()
            paymentDao().hardDeleteAll()
            reminderLogDao().hardDeleteAll()
            attendanceDao().hardDeleteAll()
            freezeDao().hardDeleteAll()
            renewalDao().hardDeleteAll()
            expenseDao().hardDeleteAll()
            trainerDao().hardDeleteAll()
            batchDao().hardDeleteAll()
            enquiryDao().hardDeleteAll()
            measurementDao().hardDeleteAll()
            productDao().hardDeleteAllProducts()
            productDao().hardDeleteAllSales()
            extraChargeDao().hardDeleteAll()
            shopItemDao().hardDeleteAll()
            shopStockMovementDao().hardDeleteAll()
            shopCustomerDao().hardDeleteAll()
            shopBillDao().hardDeleteAll()
            shopLedgerDao().hardDeleteAll()
            shopSupplierDao().hardDeleteAll()
            syncOutboxDao().clearAll()
            syncStateDao().clearAll()
        }
    }

    companion object {
        const val DB_NAME = "gymbook.db"

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `attendance` (
                        `id` TEXT NOT NULL,
                        `memberId` TEXT NOT NULL,
                        `memberNameSnapshot` TEXT NOT NULL,
                        `memberCodeSnapshot` TEXT NOT NULL,
                        `dateDayMillis` INTEGER NOT NULL,
                        `checkedInAt` INTEGER NOT NULL,
                        `method` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        `deleted` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_attendance_memberId` ON `attendance` (`memberId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_attendance_dateDayMillis` ON `attendance` (`dateDayMillis`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_attendance_deleted` ON `attendance` (`deleted`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `member_freezes` (
                        `id` TEXT NOT NULL,
                        `memberId` TEXT NOT NULL,
                        `fromDate` INTEGER NOT NULL,
                        `toDate` INTEGER NOT NULL,
                        `daysAdded` INTEGER NOT NULL,
                        `reason` TEXT NOT NULL,
                        `isActive` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        `deleted` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_member_freezes_memberId` ON `member_freezes` (`memberId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_member_freezes_deleted` ON `member_freezes` (`deleted`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `renewal_history` (
                        `id` TEXT NOT NULL,
                        `memberId` TEXT NOT NULL,
                        `oldPlanName` TEXT NOT NULL,
                        `newPlanName` TEXT NOT NULL,
                        `oldDueDate` INTEGER NOT NULL,
                        `newDueDate` INTEGER NOT NULL,
                        `adjustmentAmount` REAL NOT NULL,
                        `note` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        `deleted` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_renewal_history_memberId` ON `renewal_history` (`memberId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_renewal_history_deleted` ON `renewal_history` (`deleted`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `expenses` (
                        `id` TEXT NOT NULL,
                        `category` TEXT NOT NULL,
                        `amount` REAL NOT NULL,
                        `date` INTEGER NOT NULL,
                        `note` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        `deleted` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_expenses_date` ON `expenses` (`date`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_expenses_category` ON `expenses` (`category`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_expenses_deleted` ON `expenses` (`deleted`)")
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `trainers` (
                        `id` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `phone` TEXT NOT NULL,
                        `photoPath` TEXT,
                        `speciality` TEXT NOT NULL,
                        `joiningDate` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        `deleted` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_trainers_deleted` ON `trainers` (`deleted`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `batches` (
                        `id` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `timingLabel` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        `deleted` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_batches_deleted` ON `batches` (`deleted`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `enquiries` (
                        `id` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `phone` TEXT NOT NULL,
                        `interest` TEXT NOT NULL,
                        `source` TEXT NOT NULL,
                        `followUpDate` INTEGER,
                        `status` TEXT NOT NULL,
                        `note` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        `deleted` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_enquiries_status` ON `enquiries` (`status`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_enquiries_followUpDate` ON `enquiries` (`followUpDate`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_enquiries_deleted` ON `enquiries` (`deleted`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `measurements` (
                        `id` TEXT NOT NULL,
                        `memberId` TEXT NOT NULL,
                        `date` INTEGER NOT NULL,
                        `weightKg` REAL,
                        `heightCm` REAL,
                        `chestIn` REAL,
                        `waistIn` REAL,
                        `armsIn` REAL,
                        `beforePhotoPath` TEXT,
                        `afterPhotoPath` TEXT,
                        `notes` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        `deleted` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_measurements_memberId` ON `measurements` (`memberId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_measurements_date` ON `measurements` (`date`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_measurements_deleted` ON `measurements` (`deleted`)")
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `products` (
                        `id` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `price` REAL NOT NULL,
                        `note` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        `deleted` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_products_deleted` ON `products` (`deleted`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `product_sales` (
                        `id` TEXT NOT NULL,
                        `productId` TEXT NOT NULL,
                        `productNameSnapshot` TEXT NOT NULL,
                        `quantity` INTEGER NOT NULL,
                        `totalAmount` REAL NOT NULL,
                        `memberId` TEXT,
                        `buyerName` TEXT NOT NULL,
                        `mode` TEXT NOT NULL,
                        `date` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        `deleted` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_product_sales_date` ON `product_sales` (`date`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_product_sales_memberId` ON `product_sales` (`memberId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_product_sales_deleted` ON `product_sales` (`deleted`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `extra_charges` (
                        `id` TEXT NOT NULL,
                        `memberId` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `amount` REAL NOT NULL,
                        `settled` INTEGER NOT NULL,
                        `date` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        `deleted` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_extra_charges_memberId` ON `extra_charges` (`memberId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_extra_charges_settled` ON `extra_charges` (`settled`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_extra_charges_deleted` ON `extra_charges` (`deleted`)")
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                val syncedTables = listOf(
                    "plans", "members", "payments", "reminder_logs",
                    "attendance", "member_freezes", "renewal_history",
                    "expenses", "trainers", "batches", "enquiries",
                    "measurements", "products", "product_sales", "extra_charges"
                )
                syncedTables.forEach { table ->
                    db.execSQL("ALTER TABLE `$table` ADD COLUMN `updatedBy` TEXT NOT NULL DEFAULT ''")
                }
                db.execSQL("ALTER TABLE `members` ADD COLUMN `photoThumbnailBase64` TEXT")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `sync_outbox` (
                        `id` TEXT NOT NULL,
                        `collection` TEXT NOT NULL,
                        `docId` TEXT NOT NULL,
                        `operation` TEXT NOT NULL,
                        `payload` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `attempts` INTEGER NOT NULL,
                        `lastError` TEXT,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_sync_outbox_attempts` ON `sync_outbox` (`attempts`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_sync_outbox_createdAt` ON `sync_outbox` (`createdAt`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `sync_collection_state` (
                        `collection` TEXT NOT NULL,
                        `lastSyncedAt` INTEGER NOT NULL,
                        `resumeAfterDocId` TEXT,
                        `initialPullCompleted` INTEGER NOT NULL,
                        PRIMARY KEY(`collection`)
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                val existingTables = listOf(
                    "plans", "members", "payments", "reminder_logs",
                    "attendance", "member_freezes", "renewal_history",
                    "expenses", "trainers", "batches", "enquiries",
                    "measurements", "products", "product_sales", "extra_charges",
                    "sync_outbox", "sync_collection_state"
                )
                existingTables.forEach { table ->
                    db.execSQL("ALTER TABLE `$table` ADD COLUMN `businessId` TEXT NOT NULL DEFAULT ''")
                    db.execSQL("CREATE INDEX IF NOT EXISTS `index_${table}_businessId` ON `$table` (`businessId`)")
                }

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `shop_items` (
                        `id` TEXT NOT NULL,
                        `businessId` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `category` TEXT NOT NULL,
                        `unit` TEXT NOT NULL,
                        `barcode` TEXT NOT NULL,
                        `batchNumber` TEXT NOT NULL,
                        `expiryMillis` INTEGER,
                        `serialOrImei` TEXT NOT NULL,
                        `warrantyMonths` INTEGER NOT NULL,
                        `purchasePrice` REAL NOT NULL,
                        `salePrice` REAL NOT NULL,
                        `mrp` REAL NOT NULL,
                        `gstPercent` REAL NOT NULL,
                        `currentStock` REAL NOT NULL,
                        `minStockAlert` REAL NOT NULL,
                        `isActive` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        `updatedBy` TEXT NOT NULL,
                        `deleted` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_shop_items_businessId` ON `shop_items` (`businessId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_shop_items_name` ON `shop_items` (`name`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_shop_items_barcode` ON `shop_items` (`barcode`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_shop_items_deleted` ON `shop_items` (`deleted`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `shop_stock_movements` (
                        `id` TEXT NOT NULL,
                        `businessId` TEXT NOT NULL,
                        `itemId` TEXT NOT NULL,
                        `deltaQty` REAL NOT NULL,
                        `reason` TEXT NOT NULL,
                        `note` TEXT NOT NULL,
                        `date` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        `updatedBy` TEXT NOT NULL,
                        `deleted` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_shop_stock_movements_businessId` ON `shop_stock_movements` (`businessId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_shop_stock_movements_itemId` ON `shop_stock_movements` (`itemId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_shop_stock_movements_date` ON `shop_stock_movements` (`date`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_shop_stock_movements_deleted` ON `shop_stock_movements` (`deleted`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `shop_customers` (
                        `id` TEXT NOT NULL,
                        `businessId` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `phone` TEXT NOT NULL,
                        `address` TEXT NOT NULL,
                        `gstin` TEXT NOT NULL,
                        `openingBalance` REAL NOT NULL,
                        `currentBalance` REAL NOT NULL,
                        `creditLimit` REAL NOT NULL,
                        `notes` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        `updatedBy` TEXT NOT NULL,
                        `deleted` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_shop_customers_businessId` ON `shop_customers` (`businessId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_shop_customers_phone` ON `shop_customers` (`phone`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_shop_customers_name` ON `shop_customers` (`name`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_shop_customers_deleted` ON `shop_customers` (`deleted`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `shop_bills` (
                        `id` TEXT NOT NULL,
                        `businessId` TEXT NOT NULL,
                        `billNo` TEXT NOT NULL,
                        `customerId` TEXT,
                        `customerNameSnapshot` TEXT NOT NULL,
                        `itemsJson` TEXT NOT NULL,
                        `subtotal` REAL NOT NULL,
                        `discount` REAL NOT NULL,
                        `gstAmount` REAL NOT NULL,
                        `totalAmount` REAL NOT NULL,
                        `paidAmount` REAL NOT NULL,
                        `paymentMode` TEXT NOT NULL,
                        `note` TEXT NOT NULL,
                        `date` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        `updatedBy` TEXT NOT NULL,
                        `deleted` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_shop_bills_businessId` ON `shop_bills` (`businessId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_shop_bills_customerId` ON `shop_bills` (`customerId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_shop_bills_date` ON `shop_bills` (`date`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_shop_bills_billNo` ON `shop_bills` (`billNo`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_shop_bills_deleted` ON `shop_bills` (`deleted`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `shop_ledger_entries` (
                        `id` TEXT NOT NULL,
                        `businessId` TEXT NOT NULL,
                        `customerId` TEXT NOT NULL,
                        `entryType` TEXT NOT NULL,
                        `amount` REAL NOT NULL,
                        `mode` TEXT NOT NULL,
                        `referenceId` TEXT NOT NULL,
                        `note` TEXT NOT NULL,
                        `date` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        `updatedBy` TEXT NOT NULL,
                        `deleted` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_shop_ledger_entries_businessId` ON `shop_ledger_entries` (`businessId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_shop_ledger_entries_customerId` ON `shop_ledger_entries` (`customerId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_shop_ledger_entries_date` ON `shop_ledger_entries` (`date`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_shop_ledger_entries_deleted` ON `shop_ledger_entries` (`deleted`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `shop_suppliers` (
                        `id` TEXT NOT NULL,
                        `businessId` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `phone` TEXT NOT NULL,
                        `gstin` TEXT NOT NULL,
                        `address` TEXT NOT NULL,
                        `notes` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        `updatedBy` TEXT NOT NULL,
                        `deleted` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_shop_suppliers_businessId` ON `shop_suppliers` (`businessId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_shop_suppliers_name` ON `shop_suppliers` (`name`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_shop_suppliers_deleted` ON `shop_suppliers` (`deleted`)")
            }
        }

        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `sync_outbox` ADD COLUMN `changedAt` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("UPDATE `sync_outbox` SET `changedAt` = `createdAt` WHERE `changedAt` = 0")
                db.execSQL("ALTER TABLE `sync_outbox` ADD COLUMN `permanentFailure` INTEGER NOT NULL DEFAULT 0")
            }
        }

        fun create(context: Context): GymBookDatabase {
            return Room.databaseBuilder(
                context.applicationContext,
                GymBookDatabase::class.java,
                DB_NAME
            )
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7)
                .setJournalMode(JournalMode.WRITE_AHEAD_LOGGING)
                .build()
        }
    }
}
