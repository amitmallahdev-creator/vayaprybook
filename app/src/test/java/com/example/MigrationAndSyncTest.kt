package com.example

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.datastore.GymPreferencesDataStore
import com.example.data.local.GymBookDatabase
import com.example.data.local.SyncCollections
import com.example.data.local.SyncOutboxHelper
import com.example.data.local.entity.MemberEntity
import com.example.data.local.entity.PaymentEntity
import com.example.data.local.entity.PlanEntity
import com.example.data.local.entity.SyncCollectionStateEntity
import com.example.data.remote.CloudSyncMapper
import com.example.data.remote.CloudSyncRepository
import com.google.firebase.firestore.FieldValue
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MigrationAndSyncTest {

    private lateinit var context: Context
    private lateinit var db: GymBookDatabase
    private var migratedDbFile: File? = null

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
        migratedDbFile?.let { file ->
            context.deleteDatabase(file.name)
            file.delete()
        }
    }

    @Test
    fun `room migration 4 to 5 preserves existing data and creates sync tables`() = runBlocking {
        val dbName = "migration_v4_test_${System.nanoTime()}.db"
        migratedDbFile = context.getDatabasePath(dbName)

        // Create authentic v4 schema database and populate rows
        val factory = FrameworkSQLiteOpenHelperFactory()
        val config = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(dbName)
            .callback(object : SupportSQLiteOpenHelper.Callback(4) {
                override fun onCreate(sqldb: SupportSQLiteDatabase) {
                    sqldb.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS `plans` (
                            `id` TEXT NOT NULL,
                            `name` TEXT NOT NULL,
                            `durationValue` INTEGER NOT NULL,
                            `durationUnit` TEXT NOT NULL,
                            `price` REAL NOT NULL,
                            `admissionFee` REAL NOT NULL,
                            `isDefault` INTEGER NOT NULL,
                            `isSample` INTEGER NOT NULL,
                            `createdAt` INTEGER NOT NULL,
                            `updatedAt` INTEGER NOT NULL,
                            `deleted` INTEGER NOT NULL,
                            PRIMARY KEY(`id`)
                        )
                        """.trimIndent()
                    )
                    sqldb.execSQL("CREATE INDEX IF NOT EXISTS `index_plans_deleted` ON `plans` (`deleted`)")

                    sqldb.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS `members` (
                            `id` TEXT NOT NULL,
                            `memberCode` TEXT NOT NULL,
                            `name` TEXT NOT NULL,
                            `phone` TEXT NOT NULL,
                            `dob` INTEGER,
                            `gender` TEXT NOT NULL,
                            `emergencyContact` TEXT NOT NULL,
                            `address` TEXT NOT NULL,
                            `joinDate` INTEGER NOT NULL,
                            `planId` TEXT,
                            `planNameSnapshot` TEXT NOT NULL,
                            `customFee` REAL,
                            `nextDueDate` INTEGER NOT NULL,
                            `billingAnchorDay` INTEGER NOT NULL,
                            `partialPaidForCurrentCycle` REAL NOT NULL,
                            `admissionFeePending` REAL NOT NULL,
                            `referralDiscountPending` REAL NOT NULL,
                            `trainerId` TEXT,
                            `batchId` TEXT,
                            `referredBy` TEXT,
                            `photoPath` TEXT,
                            `status` TEXT NOT NULL,
                            `manualInactive` INTEGER NOT NULL,
                            `frozenFrom` INTEGER,
                            `frozenTo` INTEGER,
                            `archivedAt` INTEGER,
                            `notes` TEXT NOT NULL,
                            `isSample` INTEGER NOT NULL,
                            `createdAt` INTEGER NOT NULL,
                            `updatedAt` INTEGER NOT NULL,
                            `deleted` INTEGER NOT NULL,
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
                            `id` TEXT NOT NULL,
                            `memberId` TEXT NOT NULL,
                            `memberNameSnapshot` TEXT NOT NULL,
                            `memberCodeSnapshot` TEXT NOT NULL,
                            `planNameSnapshot` TEXT NOT NULL,
                            `amount` REAL NOT NULL,
                            `discount` REAL NOT NULL,
                            `admissionFee` REAL NOT NULL,
                            `lateFeePaid` REAL NOT NULL,
                            `extrasPaid` REAL NOT NULL,
                            `gstAmount` REAL NOT NULL,
                            `mode` TEXT NOT NULL,
                            `receiptNo` TEXT NOT NULL,
                            `note` TEXT NOT NULL,
                            `type` TEXT NOT NULL,
                            `date` INTEGER NOT NULL,
                            `balanceAfterPayment` REAL NOT NULL,
                            `nextDueDateAfterPayment` INTEGER NOT NULL,
                            `isSample` INTEGER NOT NULL,
                            `createdAt` INTEGER NOT NULL,
                            `updatedAt` INTEGER NOT NULL,
                            `deleted` INTEGER NOT NULL,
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
                            `id` TEXT NOT NULL,
                            `memberId` TEXT NOT NULL,
                            `channel` TEXT NOT NULL,
                            `amount` REAL NOT NULL,
                            `messagePreview` TEXT NOT NULL,
                            `sentAt` INTEGER NOT NULL,
                            `createdAt` INTEGER NOT NULL,
                            `updatedAt` INTEGER NOT NULL,
                            `deleted` INTEGER NOT NULL,
                            PRIMARY KEY(`id`)
                        )
                        """.trimIndent()
                    )
                    sqldb.execSQL("CREATE INDEX IF NOT EXISTS `index_reminder_logs_memberId` ON `reminder_logs` (`memberId`)")
                    sqldb.execSQL("CREATE INDEX IF NOT EXISTS `index_reminder_logs_sentAt` ON `reminder_logs` (`sentAt`)")

                    GymBookDatabase.MIGRATION_1_2.migrate(sqldb)
                    GymBookDatabase.MIGRATION_2_3.migrate(sqldb)
                    GymBookDatabase.MIGRATION_3_4.migrate(sqldb)

                    sqldb.execSQL(
                        "INSERT INTO `plans` VALUES ('p1', 'Monthly', 1, 'months', 1200.0, 0.0, 1, 0, 1000, 1000, 0)"
                    )
                    sqldb.execSQL(
                        """
                        INSERT INTO `members` VALUES (
                            'm1', 'GB-0001', 'Vikram Rao', '9876543210', NULL, 'Male', '', 'Indore',
                            1000, 'p1', 'Monthly', NULL, 2000, 10, 0.0, 0.0, 0.0,
                            NULL, NULL, NULL, NULL, 'ACTIVE', 0, NULL, NULL, NULL, '', 0, 1000, 1000, 0
                        )
                        """.trimIndent()
                    )
                    sqldb.execSQL(
                        """
                        INSERT INTO `payments` VALUES (
                            'pay1', 'm1', 'Vikram Rao', 'GB-0001', 'Monthly', 1200.0, 0.0, 0.0, 0.0, 0.0, 0.0,
                            'UPI', 'GB-0001', '', 'payment', 1000, 0.0, 2000, 0, 1000, 1000, 0
                        )
                        """.trimIndent()
                    )
                }

                override fun onUpgrade(sqldb: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
            })
            .build()

        val v4Helper = factory.create(config)
        v4Helper.writableDatabase
        v4Helper.close()

        // Open with Room v7 + MIGRATION_4_5 + MIGRATION_5_6 + MIGRATION_6_7
        val migratedRoom = Room.databaseBuilder(context, GymBookDatabase::class.java, dbName)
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
            val plan = migratedRoom.planDao().getById("p1")
            assertNotNull(plan)
            assertEquals("Monthly", plan?.name)
            assertFalse(plan?.deleted ?: true)
            assertEquals("", plan?.updatedBy)

            val member = migratedRoom.memberDao().getById("m1")
            assertNotNull(member)
            assertEquals("Vikram Rao", member?.name)
            assertEquals("GB-0001", member?.memberCode)
            assertFalse(member?.deleted ?: true)
            assertEquals("", member?.updatedBy)

            val payment = migratedRoom.paymentDao().getById("pay1")
            assertNotNull(payment)
            assertEquals(1200.0, payment?.amount ?: 0.0, 0.01)

            // Verify new sync tables work immediately after migration
            SyncOutboxHelper.enqueueMember(migratedRoom, member!!)
            assertEquals(1, migratedRoom.syncOutboxDao().getPendingBatch(10).size)

            migratedRoom.syncStateDao().upsert(
                SyncCollectionStateEntity(
                    collection = SyncCollections.MEMBERS,
                    lastSyncedAt = 123456L,
                    initialPullCompleted = true
                )
            )
            assertTrue(migratedRoom.syncStateDao().get(SyncCollections.MEMBERS)?.initialPullCompleted == true)
        } finally {
            migratedRoom.close()
        }
    }

    @Test
    fun `outbox coalesces edits marks failures and deletes synced items`() = runBlocking {
        val m1 = MemberEntity(
            id = "mem_1",
            memberCode = "GB-AB-0001",
            name = "First Name",
            joinDate = 1000L,
            nextDueDate = 2000L,
            updatedAt = 1000L
        )
        SyncOutboxHelper.enqueueMember(db, m1)
        SyncOutboxHelper.enqueueMember(db, m1.copy(name = "Updated Name", updatedAt = 1500L))

        val pending = db.syncOutboxDao().getPendingBatch(400)
        assertEquals(1, pending.size)
        assertEquals("UPSERT", pending.first().operation)
        assertTrue(pending.first().payload.contains("Updated Name"))

        // Soft delete changes operation to DELETE
        SyncOutboxHelper.enqueueMember(db, m1.copy(deleted = true, updatedAt = 2000L))
        val afterDelete = db.syncOutboxDao().getPendingBatch(400)
        assertEquals(1, afterDelete.size)
        assertEquals("DELETE", afterDelete.first().operation)

        // Failure & permanent failure & reset
        db.syncOutboxDao().markFailed(afterDelete.first().id, 1, "Network timeout")
        val afterFail = db.syncOutboxDao().getAllRaw().first()
        assertEquals(1, afterFail.attempts)
        assertFalse(afterFail.permanentFailure)
        assertEquals("Network timeout", afterFail.lastError)

        db.syncOutboxDao().markPermanentFailed(afterDelete.first().id, 5, "Permission denied")
        val afterPermFail = db.syncOutboxDao().getAllRaw().first()
        assertTrue(afterPermFail.permanentFailure)
        assertTrue(db.syncOutboxDao().getPendingBatch(10).isEmpty())

        db.syncOutboxDao().resetAllFailures()
        assertEquals(0, db.syncOutboxDao().getAllRaw().first().attempts)
        assertFalse(db.syncOutboxDao().getAllRaw().first().permanentFailure)
        assertEquals(1, db.syncOutboxDao().getPendingBatch(10).size)

        db.syncOutboxDao().deleteByIds(listOf(afterDelete.first().id))
        assertTrue(db.syncOutboxDao().getAllRaw().isEmpty())
    }

    @Test
    fun `cloud mapper handles payment integer paise, serverTimestamp and batch chunking of 8`() {
        val payment = PaymentEntity(
            id = "pay_99",
            memberId = "m_1",
            memberNameSnapshot = "Anita",
            memberCodeSnapshot = "GB-X1-0001",
            amount = 1500.0,
            receiptNo = "GB-X1-0001",
            createdAt = 1_700_000_000_000L,
            updatedAt = 1_700_000_000_000L
        )
        val entry = SyncOutboxHelper.outboxEntry(
            collection = SyncCollections.PAYMENTS,
            docId = payment.id,
            operation = "UPSERT",
            entity = payment
        )
        val firestoreMap = CloudSyncMapper.outboxPayloadToFirestoreMap(
            collection = entry.collection,
            payloadJson = entry.payload,
            actorEmail = "  Staff@Gym.IN ",
            includeMemberPhotos = false
        )
        assertEquals("m_1", firestoreMap["memberId"])
        assertEquals(150_000L, firestoreMap["amount"])
        assertEquals("GB-X1-0001", firestoreMap["receiptNo"])
        assertEquals("staff@gym.in", firestoreMap["updatedBy"])
        assertEquals(false, firestoreMap["deleted"])
        assertEquals(FieldValue.serverTimestamp(), firestoreMap["createdAt"])
        assertEquals(FieldValue.serverTimestamp(), firestoreMap["updatedAt"])

        // Member update with includeCreatedAt=false preserves existing createdAt via SetOptions.merge()
        val memberWithPhoto = MemberEntity(
            id = "m_photo",
            memberCode = "GB-01",
            name = "Photo Member",
            joinDate = 1000L,
            nextDueDate = 2000L,
            photoThumbnailBase64 = "BASE64DATA"
        )
        val memEntry = SyncOutboxHelper.outboxEntry(SyncCollections.MEMBERS, memberWithPhoto.id, "UPSERT", memberWithPhoto)
        val withPhotoMap = CloudSyncMapper.outboxPayloadToFirestoreMap(SyncCollections.MEMBERS, memEntry.payload, "a@b.com", true)
        val withoutPhotoMap = CloudSyncMapper.outboxPayloadToFirestoreMap(
            collection = SyncCollections.MEMBERS,
            payloadJson = memEntry.payload,
            actorEmail = "a@b.com",
            includeMemberPhotos = false,
            includeCreatedAt = false
        )
        assertEquals("BASE64DATA", withPhotoMap["photoThumbnailBase64"])
        assertFalse(withoutPhotoMap.containsKey("photoThumbnailBase64"))
        assertFalse(withoutPhotoMap.containsKey("createdAt"))
        assertEquals(FieldValue.serverTimestamp(), withoutPhotoMap["updatedAt"])

        // Safe batch chunking size = 8 (to stay safely below Firestore's 20-lookup WriteBatch budget)
        assertEquals(8, CloudSyncRepository.BATCH_WRITE_LIMIT)
        val dummyItems = (1..20).toList()
        val chunks = dummyItems.chunked(CloudSyncRepository.BATCH_WRITE_LIMIT)
        assertEquals(3, chunks.size)
        assertEquals(8, chunks[0].size)
        assertEquals(8, chunks[1].size)
        assertEquals(4, chunks[2].size)
    }

    @Test
    fun `deviceTag generates unique device prefixed receipt numbers across consecutive payments`() = runBlocking {
        val prefs = GymPreferencesDataStore(context)
        val tag = prefs.ensureDeviceTag()
        assertEquals(2, tag.length)

        val r1 = prefs.consumeNextReceiptNumber()
        val r2 = prefs.consumeNextReceiptNumber()
        assertTrue(r1.contains("-$tag-") || r1.contains(tag))
        assertTrue(r2.contains("-$tag-") || r2.contains(tag))
        assertFalse(r1 == r2)
    }

    @Test
    fun `local room benchmark inserts and reads 300 members and 20 payments rapidly`() = runBlocking {
        val startMs = System.currentTimeMillis()
        val plan = PlanEntity("bench_p1", "Monthly", 1, "months", 1000.0)
        db.planDao().upsert(plan)

        val members = (1..300).map { i ->
            MemberEntity(
                id = "bench_m_$i",
                memberCode = "GB-${i.toString().padStart(4, '0')}",
                name = "Member $i",
                phone = "98765${i.toString().padStart(5, '0')}",
                joinDate = startMs,
                planId = plan.id,
                planNameSnapshot = plan.name,
                nextDueDate = startMs + 30L * 86_400_000L
            )
        }
        db.memberDao().upsertAll(members)

        (1..20).forEach { i ->
            db.paymentDao().insert(
                PaymentEntity(
                    id = "bench_pay_$i",
                    memberId = "bench_m_$i",
                    memberNameSnapshot = "Member $i",
                    memberCodeSnapshot = "GB-${i.toString().padStart(4, '0')}",
                    amount = 1000.0,
                    receiptNo = "GB-B1-${i.toString().padStart(4, '0')}"
                )
            )
        }

        val loadedMembers = db.memberDao().getAllMembersRaw()
        val loadedPayments = db.paymentDao().getAllPaymentsRaw()
        val elapsedMs = System.currentTimeMillis() - startMs

        assertEquals(300, loadedMembers.size)
        assertEquals(20, loadedPayments.size)
        assertTrue("300 members + 20 payments took too long: ${elapsedMs}ms", elapsedMs < 5_000L)
    }
}
