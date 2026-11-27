package com.example

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.core.config.BusinessType
import com.example.data.backup.BackupAndCsvManager
import com.example.data.datastore.GymPreferencesDataStore
import com.example.data.local.GymBookDatabase
import com.example.data.local.entity.MemberEntity
import com.example.data.local.entity.PlanEntity
import com.example.data.local.entity.ShopCustomerEntity
import com.example.data.local.entity.ShopItemEntity
import kotlinx.coroutines.flow.first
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
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class BusinessDataIsolationAndMigrationTest {

    private lateinit var context: Context
    private lateinit var db: GymBookDatabase
    private lateinit var prefs: GymPreferencesDataStore
    private var migratedDbFile: File? = null

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, GymBookDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        prefs = GymPreferencesDataStore(context)
    }

    @After
    fun tearDown() {
        db.close()
        runBlocking {
            prefs.resetAllForClearData()
        }
        migratedDbFile?.let { file ->
            context.deleteDatabase(file.name)
            file.delete()
        }
    }

    @Test
    fun `room migration 5 to 6 preserves existing gym records adds businessId and creates shop tables`() = runBlocking {
        val dbName = "migration_v5_v6_test_${System.nanoTime()}.db"
        migratedDbFile = context.getDatabasePath(dbName)

        val factory = FrameworkSQLiteOpenHelperFactory()
        val config = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(dbName)
            .callback(object : SupportSQLiteOpenHelper.Callback(5) {
                override fun onCreate(sqldb: SupportSQLiteDatabase) {
                    sqldb.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS `plans` (
                            `id` TEXT NOT NULL, `name` TEXT NOT NULL, `durationValue` INTEGER NOT NULL,
                            `durationUnit` TEXT NOT NULL, `price` REAL NOT NULL, `admissionFee` REAL NOT NULL,
                            `isDefault` INTEGER NOT NULL, `isSample` INTEGER NOT NULL,
                            `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `deleted` INTEGER NOT NULL,
                            PRIMARY KEY(`id`)
                        )
                        """.trimIndent()
                    )
                    sqldb.execSQL("CREATE INDEX IF NOT EXISTS `index_plans_deleted` ON `plans` (`deleted`)")

                    sqldb.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS `members` (
                            `id` TEXT NOT NULL, `memberCode` TEXT NOT NULL, `name` TEXT NOT NULL,
                            `phone` TEXT NOT NULL, `dob` INTEGER, `gender` TEXT NOT NULL,
                            `emergencyContact` TEXT NOT NULL, `address` TEXT NOT NULL,
                            `joinDate` INTEGER NOT NULL, `planId` TEXT, `planNameSnapshot` TEXT NOT NULL,
                            `customFee` REAL, `nextDueDate` INTEGER NOT NULL, `billingAnchorDay` INTEGER NOT NULL,
                            `partialPaidForCurrentCycle` REAL NOT NULL, `admissionFeePending` REAL NOT NULL,
                            `referralDiscountPending` REAL NOT NULL, `trainerId` TEXT, `batchId` TEXT,
                            `referredBy` TEXT, `photoPath` TEXT, `status` TEXT NOT NULL,
                            `manualInactive` INTEGER NOT NULL, `frozenFrom` INTEGER, `frozenTo` INTEGER,
                            `archivedAt` INTEGER, `notes` TEXT NOT NULL, `isSample` INTEGER NOT NULL,
                            `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `deleted` INTEGER NOT NULL,
                            PRIMARY KEY(`id`)
                        )
                        """.trimIndent()
                    )
                    sqldb.execSQL("CREATE INDEX IF NOT EXISTS `index_members_status` ON `members` (`status`)")
                    sqldb.execSQL("CREATE INDEX IF NOT EXISTS `index_members_nextDueDate` ON `members` (`nextDueDate`)")
                    sqldb.execSQL("CREATE INDEX IF NOT EXISTS `index_members_memberCode` ON `members` (`memberCode`)")
                    sqldb.execSQL("CREATE INDEX IF NOT EXISTS `index_members_phone` ON `members` (`phone`)")
                    sqldb.execSQL("CREATE INDEX IF NOT EXISTS `index_members_archivedAt` ON `members` (`archivedAt`)")
                    sqldb.execSQL("CREATE INDEX IF NOT EXISTS `index_members_deleted` ON `members` (`deleted`)")

                    sqldb.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS `payments` (
                            `id` TEXT NOT NULL, `memberId` TEXT NOT NULL, `memberNameSnapshot` TEXT NOT NULL,
                            `memberCodeSnapshot` TEXT NOT NULL, `planNameSnapshot` TEXT NOT NULL,
                            `amount` REAL NOT NULL, `discount` REAL NOT NULL, `admissionFee` REAL NOT NULL,
                            `lateFeePaid` REAL NOT NULL, `extrasPaid` REAL NOT NULL, `gstAmount` REAL NOT NULL,
                            `mode` TEXT NOT NULL, `receiptNo` TEXT NOT NULL, `note` TEXT NOT NULL,
                            `type` TEXT NOT NULL, `date` INTEGER NOT NULL,
                            `balanceAfterPayment` REAL NOT NULL, `nextDueDateAfterPayment` INTEGER NOT NULL,
                            `isSample` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL,
                            `updatedAt` INTEGER NOT NULL, `deleted` INTEGER NOT NULL,
                            PRIMARY KEY(`id`)
                        )
                        """.trimIndent()
                    )
                    sqldb.execSQL("CREATE INDEX IF NOT EXISTS `index_payments_memberId` ON `payments` (`memberId`)")
                    sqldb.execSQL("CREATE INDEX IF NOT EXISTS `index_payments_date` ON `payments` (`date`)")
                    sqldb.execSQL("CREATE INDEX IF NOT EXISTS `index_payments_receiptNo` ON `payments` (`receiptNo`)")
                    sqldb.execSQL("CREATE INDEX IF NOT EXISTS `index_payments_deleted` ON `payments` (`deleted`)")

                    sqldb.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS `reminder_logs` (
                            `id` TEXT NOT NULL, `memberId` TEXT NOT NULL, `channel` TEXT NOT NULL,
                            `amount` REAL NOT NULL, `messagePreview` TEXT NOT NULL, `sentAt` INTEGER NOT NULL,
                            `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `deleted` INTEGER NOT NULL,
                            PRIMARY KEY(`id`)
                        )
                        """.trimIndent()
                    )
                    sqldb.execSQL("CREATE INDEX IF NOT EXISTS `index_reminder_logs_memberId` ON `reminder_logs` (`memberId`)")
                    sqldb.execSQL("CREATE INDEX IF NOT EXISTS `index_reminder_logs_sentAt` ON `reminder_logs` (`sentAt`)")

                    GymBookDatabase.MIGRATION_1_2.migrate(sqldb)
                    GymBookDatabase.MIGRATION_2_3.migrate(sqldb)
                    GymBookDatabase.MIGRATION_3_4.migrate(sqldb)
                    GymBookDatabase.MIGRATION_4_5.migrate(sqldb)

                    sqldb.execSQL(
                        "INSERT INTO `plans` VALUES ('legacy_p1', 'Quarterly', 3, 'months', 3000.0, 200.0, 1, 0, 1000, 1000, 0, 'owner@gym.in')"
                    )
                    sqldb.execSQL(
                        """
                        INSERT INTO `members` VALUES (
                            'legacy_m1', 'GB-0099', 'Suresh Kumar', '9988776655', NULL, 'Male', '', 'Pune',
                            1000, 'legacy_p1', 'Quarterly', NULL, 2000, 5, 0.0, 0.0, 0.0,
                            NULL, NULL, NULL, NULL, 'ACTIVE', 0, NULL, NULL, NULL, '', 0, 1000, 1000, 0, 'owner@gym.in', NULL
                        )
                        """.trimIndent()
                    )
                }

                override fun onUpgrade(sqldb: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
            })
            .build()

        val v5Helper = factory.create(config)
        v5Helper.writableDatabase
        v5Helper.close()

        val migrated = Room.databaseBuilder(context, GymBookDatabase::class.java, dbName)
            .addMigrations(
                GymBookDatabase.MIGRATION_1_2,
                GymBookDatabase.MIGRATION_2_3,
                GymBookDatabase.MIGRATION_3_4,
                GymBookDatabase.MIGRATION_4_5,
                GymBookDatabase.MIGRATION_5_6,
                GymBookDatabase.MIGRATION_6_7
            )
            .allowMainThreadQueries()
            .build()

        try {
            val legacyPlan = migrated.planDao().getById("legacy_p1")
            assertNotNull(legacyPlan)
            assertEquals("Quarterly", legacyPlan?.name)
            assertEquals("", legacyPlan?.businessId)

            val legacyMember = migrated.memberDao().getById("legacy_m1")
            assertNotNull(legacyMember)
            assertEquals("Suresh Kumar", legacyMember?.name)
            assertEquals("", legacyMember?.businessId)

            // Legacy retagging claims blank businessId rows for active businessId
            migrated.retagLegacyRows("gym_owner_1")
            assertEquals("gym_owner_1", migrated.planDao().getById("legacy_p1")?.businessId)
            assertEquals("gym_owner_1", migrated.memberDao().getById("legacy_m1")?.businessId)

            // Shop tables created by MIGRATION_5_6 work immediately
            val item = ShopItemEntity(
                id = "shop_it_1",
                businessId = "pharm_1",
                name = "Dolo 650",
                salePrice = 30.0,
                currentStock = 50.0,
                batchNumber = "B102"
            )
            migrated.shopItemDao().upsert(item)
            assertEquals("Dolo 650", migrated.shopItemDao().getById("shop_it_1")?.name)
        } finally {
            migrated.close()
        }
    }

    @Test
    fun `daos strictly isolate data by businessId and shop item and customer crud works`() = runBlocking {
        db.planDao().upsert(PlanEntity(id = "p_a", businessId = "biz_a", name = "Gym Plan", durationValue = 1, durationUnit = "months", price = 900.0))
        db.planDao().upsert(PlanEntity(id = "p_b", businessId = "biz_b", name = "Tuition Plan", durationValue = 1, durationUnit = "months", price = 1500.0))

        db.memberDao().upsert(MemberEntity(id = "m_a", businessId = "biz_a", memberCode = "A-1", name = "Gym Member", joinDate = 1000L, nextDueDate = 2000L))
        db.memberDao().upsert(MemberEntity(id = "m_b", businessId = "biz_b", memberCode = "B-1", name = "Tuition Student", joinDate = 1000L, nextDueDate = 2000L))

        assertEquals(listOf("Gym Plan"), db.planDao().getAllPlansOnceForBusiness("biz_a").map { it.name })
        assertEquals(listOf("Tuition Plan"), db.planDao().getAllPlansOnceForBusiness("biz_b").map { it.name })
        assertEquals(listOf("Gym Member"), db.memberDao().getAllActiveMembersOnceForBusiness("biz_a").map { it.name })
        assertEquals(listOf("Tuition Student"), db.memberDao().getAllActiveMembersOnceForBusiness("biz_b").map { it.name })

        // ShopItem CRUD + businessId isolation
        val itemA = ShopItemEntity(id = "i1", businessId = "shop_a", name = "Paracetamol", salePrice = 25.0, currentStock = 20.0)
        val itemB = ShopItemEntity(id = "i2", businessId = "shop_b", name = "USB-C Cable", salePrice = 299.0, currentStock = 12.0)
        db.shopItemDao().upsert(itemA)
        db.shopItemDao().upsert(itemB)

        assertEquals(listOf("Paracetamol"), db.shopItemDao().observeForBusiness("shop_a").first().map { it.name })
        assertEquals(listOf("USB-C Cable"), db.shopItemDao().observeForBusiness("shop_b").first().map { it.name })

        db.shopItemDao().upsert(itemA.copy(salePrice = 28.0, currentStock = 18.0))
        assertEquals(28.0, db.shopItemDao().getById("i1")?.salePrice ?: 0.0, 0.01)
        db.shopItemDao().softDelete("i1")
        assertNull(db.shopItemDao().getById("i1"))
        assertTrue(db.shopItemDao().getAllForBusinessOnce("shop_a").isEmpty())

        // ShopCustomer CRUD + businessId isolation
        val custA = ShopCustomerEntity(id = "c1", businessId = "shop_a", name = "Asha Devi", phone = "9811111111", currentBalance = 450.0)
        val custB = ShopCustomerEntity(id = "c2", businessId = "shop_b", name = "Kiran Store", phone = "9822222222", currentBalance = 1200.0)
        db.shopCustomerDao().upsert(custA)
        db.shopCustomerDao().upsert(custB)

        assertEquals(listOf("Asha Devi"), db.shopCustomerDao().observeForBusiness("shop_a").first().map { it.name })
        db.shopCustomerDao().upsert(custA.copy(currentBalance = 200.0))
        assertEquals(200.0, db.shopCustomerDao().getById("c1")?.currentBalance ?: 0.0, 0.01)
        db.shopCustomerDao().softDelete("c1")
        assertNull(db.shopCustomerDao().getById("c1"))
    }

    @Test
    fun `backup restore rejects cross business payloads and csv exports block shop types`() = runBlocking {
        val manager = BackupAndCsvManager(context, db, prefs)

        // 1. Create a GYM backup
        prefs.setBusinessType(BusinessType.GYM.key)
        prefs.setAttachedGymId("gym_1")
        db.memberDao().upsert(MemberEntity(id = "gm1", businessId = "gym_1", memberCode = "GB-1", name = "Rohan", joinDate = 1000L, nextDueDate = 2000L))
        val gymBackupBytes = manager.createBackupBytes()
        val gymPreview = manager.parseBackupForPreview(gymBackupBytes)
        assertEquals("gym", gymPreview.businessType)
        assertEquals(1, gymPreview.memberCount)

        // Attempt restore into PHARMACY -> must fail with IllegalArgumentException
        prefs.setBusinessType(BusinessType.PHARMACY.key)
        prefs.setAttachedGymId("pharm_1")
        var crossTypeBlocked = false
        try {
            manager.restoreFromPreview(gymPreview)
        } catch (e: IllegalArgumentException) {
            crossTypeBlocked = e.message?.contains("cannot be restored", ignoreCase = true) == true
        }
        assertTrue("Cross-business backup restore must throw IllegalArgumentException", crossTypeBlocked)

        // Shop business must block member/payment CSV exports & sample CSV
        var membersCsvBlocked = false
        try {
            manager.exportMembersCsvFile()
        } catch (_: IllegalArgumentException) {
            membersCsvBlocked = true
        }
        assertTrue("Shop exportMembersCsvFile must be blocked", membersCsvBlocked)

        var paymentsCsvBlocked = false
        try {
            manager.exportPaymentsCsvFile()
        } catch (_: IllegalArgumentException) {
            paymentsCsvBlocked = true
        }
        assertTrue("Shop exportPaymentsCsvFile must be blocked", paymentsCsvBlocked)

        var sampleCsvBlocked = false
        try {
            manager.createSampleCsvFile()
        } catch (_: IllegalArgumentException) {
            sampleCsvBlocked = true
        }
        assertTrue("Shop createSampleCsvFile must be blocked", sampleCsvBlocked)

        // 2. Create a GROCERY backup and try restoring into TUITION -> must fail cleanly
        prefs.setBusinessType(BusinessType.GROCERY.key)
        prefs.setAttachedGymId("groc_1")
        db.shopItemDao().upsert(ShopItemEntity(id = "si1", businessId = "groc_1", name = "Atta 5kg", salePrice = 240.0, currentStock = 10.0))
        val shopBackupBytes = manager.createBackupBytes()
        val shopPreview = manager.parseBackupForPreview(shopBackupBytes)
        assertEquals("grocery", shopPreview.businessType)
        assertEquals(1, shopPreview.shopItemCount)

        prefs.setBusinessType(BusinessType.TUITION.key)
        prefs.setAttachedGymId("tui_1")
        var shopIntoTuitionBlocked = false
        try {
            manager.restoreFromPreview(shopPreview)
        } catch (_: IllegalArgumentException) {
            shopIntoTuitionBlocked = true
        }
        assertTrue("Shop backup into Tuition must throw IllegalArgumentException", shopIntoTuitionBlocked)

        // Tuition CAN generate sample CSV with coaching content
        val sampleFile = manager.createSampleCsvFile()
        assertFalse(sampleFile.readText().contains("Weight loss"))
        assertTrue(sampleFile.readText().contains("Class 10 Maths"))
    }
}
