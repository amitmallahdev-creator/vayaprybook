package com.example.data.remote

import com.example.core.config.AccentColorPreset
import com.example.data.datastore.AppSettings
import com.example.data.datastore.FeatureToggles
import com.example.data.datastore.GymProfile
import com.example.data.datastore.MessageTemplates
import com.example.data.datastore.ModuleConfigSettings
import com.example.data.datastore.PaymentSettings
import com.example.data.local.SyncCollections
import com.example.data.local.SyncOutboxHelper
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
import com.example.data.local.entity.TrainerEntity
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import kotlinx.serialization.encodeToString
import java.util.Date

object CloudSyncMapper {
    private val json = SyncOutboxHelper.json

    private fun rupeesToPaise(rupees: Double): Long =
        kotlin.math.round(rupees * 100.0).toLong().coerceIn(-100_000_000_000L, 100_000_000_000L)

    private fun rupeesToNonNegPaise(rupees: Double): Long =
        kotlin.math.round(rupees.coerceAtLeast(0.0) * 100.0).toLong().coerceIn(0L, 100_000_000_000L)

    private fun DocumentSnapshot.paiseOrLegacyRupeesVal(field: String, default: Double = 0.0): Double {
        val raw = get(field) ?: return default
        return when (raw) {
            is Long -> raw.toDouble() / 100.0
            is Int -> raw.toDouble() / 100.0
            is Double -> raw
            is Float -> raw.toDouble()
            is Number -> raw.toDouble() / 100.0
            else -> default
        }
    }

    private fun DocumentSnapshot.tsMillis(field: String, fallback: Long = 0L): Long {
        val ts = getTimestamp(field)
        if (ts != null) return ts.toDate().time
        val num = get(field) as? Number
        return num?.toLong() ?: fallback
    }

    private fun DocumentSnapshot.doubleVal(field: String, default: Double = 0.0): Double =
        (get(field) as? Number)?.toDouble() ?: default

    private fun DocumentSnapshot.doubleOrNull(field: String): Double? =
        (get(field) as? Number)?.toDouble()

    private fun DocumentSnapshot.longVal(field: String, default: Long = 0L): Long =
        (get(field) as? Number)?.toLong() ?: default

    private fun DocumentSnapshot.longOrNull(field: String): Long? =
        (get(field) as? Number)?.toLong()

    private fun DocumentSnapshot.intVal(field: String, default: Int = 0): Int =
        (get(field) as? Number)?.toInt() ?: default

    private fun DocumentSnapshot.boolVal(field: String, default: Boolean = false): Boolean =
        getBoolean(field) ?: default

    private fun DocumentSnapshot.strVal(field: String, default: String = ""): String =
        getString(field) ?: default

    fun outboxPayloadToFirestoreMap(
        collection: String,
        payloadJson: String,
        actorEmail: String,
        includeMemberPhotos: Boolean,
        createdAtOverride: Timestamp? = null,
        includeCreatedAt: Boolean = true
    ): Map<String, Any> {
        val updatedTs: Any = FieldValue.serverTimestamp()
        val normActor = actorEmail.trim().lowercase().take(160)

        fun MutableMap<String, Any>.putAuditTimestamps() {
            if (includeCreatedAt) {
                put("createdAt", createdAtOverride ?: FieldValue.serverTimestamp())
            }
            put("updatedAt", updatedTs)
        }

        return when (collection) {
            SyncCollections.PLANS -> {
                val e = json.decodeFromString<PlanEntity>(payloadJson)
                buildMap {
                    put("name", e.name.trim().ifBlank { "Plan" }.take(100))
                    put("durationValue", e.durationValue.coerceIn(1, 3650))
                    put("durationUnit", e.durationUnit.ifBlank { "months" })
                    put("price", e.price.coerceIn(0.0, 1_000_000_000.0))
                    put("admissionFee", e.admissionFee.coerceIn(0.0, 1_000_000_000.0))
                    put("isDefault", e.isDefault)
                    put("isSample", e.isSample)
                    put("deleted", e.deleted)
                    put("updatedBy", e.updatedBy.ifBlank { normActor }.take(160))
                    putAuditTimestamps()
                }
            }
            SyncCollections.MEMBERS -> {
                val e = json.decodeFromString<MemberEntity>(payloadJson)
                buildMap {
                    put("memberCode", e.memberCode.trim().ifBlank { "ID-${e.id.take(6)}" }.take(40))
                    put("name", e.name.trim().ifBlank { "Member" }.take(120))
                    put("phone", e.phone.take(24))
                    e.dob?.takeIf { it >= 0L }?.let { put("dob", it) }
                    put("gender", e.gender.take(24))
                    put("emergencyContact", e.emergencyContact.take(120))
                    put("address", e.address.take(300))
                    put("joinDate", e.joinDate.coerceAtLeast(0L))
                    e.planId?.takeIf { it.isNotBlank() }?.let { put("planId", it) }
                    put("planNameSnapshot", e.planNameSnapshot.take(100))
                    e.customFee?.let { put("customFee", it.coerceIn(0.0, 1_000_000_000.0)) }
                    put("nextDueDate", e.nextDueDate.coerceAtLeast(0L))
                    put("billingAnchorDay", e.billingAnchorDay.coerceIn(1, 31))
                    put("partialPaidForCurrentCycle", e.partialPaidForCurrentCycle.coerceIn(0.0, 1_000_000_000.0))
                    put("admissionFeePending", e.admissionFeePending.coerceIn(0.0, 1_000_000_000.0))
                    put("referralDiscountPending", e.referralDiscountPending.coerceIn(0.0, 1_000_000_000.0))
                    e.trainerId?.takeIf { it.isNotBlank() }?.let { put("trainerId", it) }
                    e.batchId?.takeIf { it.isNotBlank() }?.let { put("batchId", it) }
                    e.referredBy?.takeIf { it.isNotBlank() }?.let { put("referredBy", it.take(128)) }
                    if (includeMemberPhotos && !e.photoThumbnailBase64.isNullOrBlank()) {
                        put("photoThumbnailBase64", e.photoThumbnailBase64.take(60_000))
                    }
                    put("status", e.status.ifBlank { "ACTIVE" })
                    put("manualInactive", e.manualInactive)
                    e.frozenFrom?.takeIf { it >= 0L }?.let { put("frozenFrom", it) }
                    e.frozenTo?.takeIf { it >= 0L }?.let { put("frozenTo", it) }
                    e.archivedAt?.takeIf { it >= 0L }?.let { put("archivedAt", it) }
                    put("notes", e.notes.take(1000))
                    put("isSample", e.isSample)
                    put("deleted", e.deleted)
                    put("updatedBy", e.updatedBy.ifBlank { normActor }.take(160))
                    putAuditTimestamps()
                }
            }
            SyncCollections.PAYMENTS -> {
                val e = json.decodeFromString<PaymentEntity>(payloadJson)
                val normType = e.type.ifBlank { "payment" }
                val amountPaise = if (normType == "adjustment" || normType == "refund") {
                    rupeesToPaise(e.amount)
                } else {
                    rupeesToNonNegPaise(e.amount)
                }
                buildMap {
                    put("memberId", e.memberId)
                    put("memberNameSnapshot", e.memberNameSnapshot.take(120))
                    put("memberCodeSnapshot", e.memberCodeSnapshot.take(40))
                    put("planNameSnapshot", e.planNameSnapshot.take(100))
                    put("amount", amountPaise)
                    put("discount", rupeesToNonNegPaise(e.discount))
                    put("admissionFee", rupeesToNonNegPaise(e.admissionFee))
                    put("lateFeePaid", rupeesToNonNegPaise(e.lateFeePaid))
                    put("extrasPaid", rupeesToNonNegPaise(e.extrasPaid))
                    put("gstAmount", rupeesToNonNegPaise(e.gstAmount))
                    put("mode", e.mode.ifBlank { "UPI" }.take(40))
                    put("receiptNo", e.receiptNo.ifBlank { "GB-${e.id.take(6)}" }.take(64))
                    put("note", e.note.take(500))
                    put("type", normType)
                    put("date", e.date.coerceAtLeast(0L))
                    put("balanceAfterPayment", rupeesToNonNegPaise(e.balanceAfterPayment))
                    put("nextDueDateAfterPayment", e.nextDueDateAfterPayment.coerceAtLeast(0L))
                    put("isSample", e.isSample)
                    put("deleted", e.deleted)
                    put("updatedBy", e.updatedBy.ifBlank { normActor }.take(160))
                    putAuditTimestamps()
                }
            }
            SyncCollections.REMINDER_LOGS -> {
                val e = json.decodeFromString<ReminderLogEntity>(payloadJson)
                buildMap {
                    put("memberId", e.memberId)
                    put("channel", e.channel.ifBlank { "WHATSAPP" }.take(32))
                    put("amount", e.amount.coerceIn(0.0, 1_000_000_000.0))
                    put("messagePreview", e.messagePreview.take(1000))
                    put("sentAt", e.sentAt.coerceAtLeast(0L))
                    put("deleted", e.deleted)
                    put("updatedBy", e.updatedBy.ifBlank { normActor }.take(160))
                    putAuditTimestamps()
                }
            }
            SyncCollections.ATTENDANCE -> {
                val e = json.decodeFromString<AttendanceEntity>(payloadJson)
                buildMap {
                    put("memberId", e.memberId)
                    put("memberNameSnapshot", e.memberNameSnapshot.take(120))
                    put("memberCodeSnapshot", e.memberCodeSnapshot.take(40))
                    put("dateDayMillis", e.dateDayMillis.coerceAtLeast(0L))
                    put("checkedInAt", e.checkedInAt.coerceAtLeast(0L))
                    put("method", e.method.ifBlank { "MANUAL" }.take(32))
                    put("deleted", e.deleted)
                    put("updatedBy", e.updatedBy.ifBlank { normActor }.take(160))
                    putAuditTimestamps()
                }
            }
            SyncCollections.FREEZES -> {
                val e = json.decodeFromString<MemberFreezeEntity>(payloadJson)
                buildMap {
                    put("memberId", e.memberId)
                    put("fromDate", e.fromDate.coerceAtLeast(0L))
                    put("toDate", e.toDate.coerceAtLeast(0L))
                    put("daysAdded", e.daysAdded.coerceIn(0, 3650))
                    put("reason", e.reason.take(300))
                    put("isActive", e.isActive)
                    put("deleted", e.deleted)
                    put("updatedBy", e.updatedBy.ifBlank { normActor }.take(160))
                    putAuditTimestamps()
                }
            }
            SyncCollections.RENEWALS -> {
                val e = json.decodeFromString<RenewalHistoryEntity>(payloadJson)
                buildMap {
                    put("memberId", e.memberId)
                    put("oldPlanName", e.oldPlanName.take(100))
                    put("newPlanName", e.newPlanName.ifBlank { "Plan" }.take(100))
                    put("oldDueDate", e.oldDueDate.coerceAtLeast(0L))
                    put("newDueDate", e.newDueDate.coerceAtLeast(0L))
                    put("adjustmentAmount", e.adjustmentAmount.coerceIn(-1_000_000_000.0, 1_000_000_000.0))
                    put("note", e.note.take(500))
                    put("deleted", e.deleted)
                    put("updatedBy", e.updatedBy.ifBlank { normActor }.take(160))
                    putAuditTimestamps()
                }
            }
            SyncCollections.EXPENSES -> {
                val e = json.decodeFromString<ExpenseEntity>(payloadJson)
                buildMap {
                    put("category", e.category.ifBlank { "Other" }.take(64))
                    put("amount", e.amount.coerceIn(0.0, 1_000_000_000.0))
                    put("date", e.date.coerceAtLeast(0L))
                    put("note", e.note.take(500))
                    put("deleted", e.deleted)
                    put("updatedBy", e.updatedBy.ifBlank { normActor }.take(160))
                    putAuditTimestamps()
                }
            }
            SyncCollections.TRAINERS -> {
                val e = json.decodeFromString<TrainerEntity>(payloadJson)
                buildMap {
                    put("name", e.name.trim().ifBlank { "Trainer" }.take(100))
                    put("phone", e.phone.take(24))
                    put("speciality", e.speciality.take(120))
                    put("joiningDate", e.joiningDate.coerceAtLeast(0L))
                    put("deleted", e.deleted)
                    put("updatedBy", e.updatedBy.ifBlank { normActor }.take(160))
                    putAuditTimestamps()
                }
            }
            SyncCollections.BATCHES -> {
                val e = json.decodeFromString<BatchEntity>(payloadJson)
                buildMap {
                    put("name", e.name.trim().ifBlank { "Batch" }.take(100))
                    put("timingLabel", e.timingLabel.take(80))
                    put("deleted", e.deleted)
                    put("updatedBy", e.updatedBy.ifBlank { normActor }.take(160))
                    putAuditTimestamps()
                }
            }
            SyncCollections.ENQUIRIES -> {
                val e = json.decodeFromString<EnquiryEntity>(payloadJson)
                buildMap {
                    put("name", e.name.trim().ifBlank { "Enquiry" }.take(120))
                    put("phone", e.phone.take(24))
                    put("interest", e.interest.take(120))
                    put("source", e.source.take(64))
                    e.followUpDate?.takeIf { it >= 0L }?.let { put("followUpDate", it) }
                    put("status", e.status.ifBlank { "NEW" })
                    put("note", e.note.take(500))
                    put("deleted", e.deleted)
                    put("updatedBy", e.updatedBy.ifBlank { normActor }.take(160))
                    putAuditTimestamps()
                }
            }
            SyncCollections.MEASUREMENTS -> {
                val e = json.decodeFromString<MeasurementEntity>(payloadJson)
                buildMap {
                    put("memberId", e.memberId)
                    put("date", e.date.coerceAtLeast(0L))
                    e.weightKg?.let { put("weightKg", it.coerceIn(0.0, 500.0)) }
                    e.heightCm?.let { put("heightCm", it.coerceIn(0.0, 300.0)) }
                    e.chestIn?.let { put("chestIn", it.coerceIn(0.0, 200.0)) }
                    e.waistIn?.let { put("waistIn", it.coerceIn(0.0, 200.0)) }
                    e.armsIn?.let { put("armsIn", it.coerceIn(0.0, 100.0)) }
                    put("notes", e.notes.take(500))
                    put("deleted", e.deleted)
                    put("updatedBy", e.updatedBy.ifBlank { normActor }.take(160))
                    putAuditTimestamps()
                }
            }
            SyncCollections.PRODUCTS -> {
                val e = json.decodeFromString<ProductEntity>(payloadJson)
                buildMap {
                    put("name", e.name.trim().ifBlank { "Product" }.take(120))
                    put("price", e.price.coerceIn(0.0, 1_000_000_000.0))
                    put("note", e.note.take(500))
                    put("deleted", e.deleted)
                    put("updatedBy", e.updatedBy.ifBlank { normActor }.take(160))
                    putAuditTimestamps()
                }
            }
            SyncCollections.SALES -> {
                val e = json.decodeFromString<ProductSaleEntity>(payloadJson)
                buildMap {
                    put("productId", e.productId)
                    put("productNameSnapshot", e.productNameSnapshot.take(120))
                    put("quantity", e.quantity.coerceIn(1, 100_000))
                    put("totalAmount", e.totalAmount.coerceIn(0.0, 1_000_000_000.0))
                    e.memberId?.takeIf { it.isNotBlank() }?.let { put("memberId", it) }
                    put("buyerName", e.buyerName.take(120))
                    put("mode", e.mode.take(40))
                    put("date", e.date.coerceAtLeast(0L))
                    put("deleted", e.deleted)
                    put("updatedBy", e.updatedBy.ifBlank { normActor }.take(160))
                    putAuditTimestamps()
                }
            }
            SyncCollections.EXTRAS -> {
                val e = json.decodeFromString<ExtraChargeEntity>(payloadJson)
                buildMap {
                    put("memberId", e.memberId)
                    put("title", e.title.trim().ifBlank { "Extra" }.take(120))
                    put("amount", e.amount.coerceIn(0.0, 1_000_000_000.0))
                    put("settled", e.settled)
                    put("date", e.date.coerceAtLeast(0L))
                    put("deleted", e.deleted)
                    put("updatedBy", e.updatedBy.ifBlank { normActor }.take(160))
                    putAuditTimestamps()
                }
            }
            SyncCollections.SHOP_ITEMS -> {
                val e = json.decodeFromString<ShopItemEntity>(payloadJson)
                buildMap {
                    put("name", e.name.trim().ifBlank { "Item" }.take(140))
                    put("category", e.category.take(80))
                    put("unit", e.unit.take(32))
                    put("barcode", e.barcode.take(80))
                    put("batchNumber", e.batchNumber.take(80))
                    e.expiryMillis?.takeIf { it >= 0L }?.let { put("expiryMillis", it) }
                    put("serialOrImei", e.serialOrImei.take(120))
                    put("warrantyMonths", e.warrantyMonths.coerceIn(0, 600))
                    put("purchasePrice", rupeesToNonNegPaise(e.purchasePrice))
                    put("salePrice", rupeesToNonNegPaise(e.salePrice))
                    put("mrp", rupeesToNonNegPaise(e.mrp))
                    put("gstPercent", e.gstPercent.coerceIn(0.0, 100.0))
                    put("currentStock", e.currentStock.coerceIn(-1_000_000.0, 10_000_000.0))
                    put("minStockAlert", e.minStockAlert.coerceIn(0.0, 10_000_000.0))
                    put("isActive", e.isActive)
                    put("deleted", e.deleted)
                    put("updatedBy", e.updatedBy.ifBlank { normActor }.take(160))
                    putAuditTimestamps()
                }
            }
            SyncCollections.SHOP_STOCK_MOVEMENTS -> {
                val e = json.decodeFromString<ShopStockMovementEntity>(payloadJson)
                buildMap {
                    put("itemId", e.itemId)
                    put("deltaQty", e.deltaQty.coerceIn(-1_000_000.0, 10_000_000.0))
                    put("reason", e.reason.take(64))
                    put("note", e.note.take(500))
                    put("date", e.date.coerceAtLeast(0L))
                    put("deleted", e.deleted)
                    put("updatedBy", e.updatedBy.ifBlank { normActor }.take(160))
                    putAuditTimestamps()
                }
            }
            SyncCollections.SHOP_CUSTOMERS -> {
                val e = json.decodeFromString<ShopCustomerEntity>(payloadJson)
                buildMap {
                    put("name", e.name.trim().ifBlank { "Customer" }.take(120))
                    put("phone", e.phone.take(24))
                    put("address", e.address.take(300))
                    put("gstin", e.gstin.take(32))
                    put("openingBalance", e.openingBalance.coerceIn(-1_000_000_000.0, 1_000_000_000.0))
                    put("currentBalance", e.currentBalance.coerceIn(-1_000_000_000.0, 1_000_000_000.0))
                    put("creditLimit", e.creditLimit.coerceIn(0.0, 1_000_000_000.0))
                    put("notes", e.notes.take(1000))
                    put("deleted", e.deleted)
                    put("updatedBy", e.updatedBy.ifBlank { normActor }.take(160))
                    putAuditTimestamps()
                }
            }
            SyncCollections.SHOP_BILLS -> {
                val e = json.decodeFromString<ShopBillEntity>(payloadJson)
                buildMap {
                    put("billNo", e.billNo.ifBlank { "BILL-${e.id.take(6)}" }.take(64))
                    e.customerId?.takeIf { it.isNotBlank() }?.let { put("customerId", it) }
                    put("customerNameSnapshot", e.customerNameSnapshot.take(120))
                    put("itemsJson", e.itemsJson.ifBlank { "[]" }.take(200_000))
                    put("subtotal", rupeesToNonNegPaise(e.subtotal))
                    put("discount", rupeesToNonNegPaise(e.discount))
                    put("gstAmount", rupeesToNonNegPaise(e.gstAmount))
                    put("totalAmount", rupeesToNonNegPaise(e.totalAmount))
                    put("paidAmount", rupeesToNonNegPaise(e.paidAmount))
                    put("paymentMode", e.paymentMode.ifBlank { "Cash" }.take(40))
                    put("note", e.note.take(500))
                    put("date", e.date.coerceAtLeast(0L))
                    put("deleted", e.deleted)
                    put("updatedBy", e.updatedBy.ifBlank { normActor }.take(160))
                    putAuditTimestamps()
                }
            }
            SyncCollections.SHOP_LEDGER_ENTRIES -> {
                val e = json.decodeFromString<ShopLedgerEntryEntity>(payloadJson)
                val normEntryType = e.entryType.ifBlank { "DEBIT" }
                val amtPaise = if (normEntryType == "ADJUSTMENT") {
                    rupeesToPaise(e.amount)
                } else {
                    rupeesToNonNegPaise(e.amount)
                }
                buildMap {
                    put("customerId", e.customerId)
                    put("entryType", normEntryType)
                    put("amount", amtPaise)
                    put("mode", e.mode.take(40))
                    put("referenceId", e.referenceId.take(128))
                    put("note", e.note.take(500))
                    put("date", e.date.coerceAtLeast(0L))
                    put("deleted", e.deleted)
                    put("updatedBy", e.updatedBy.ifBlank { normActor }.take(160))
                    putAuditTimestamps()
                }
            }
            SyncCollections.SHOP_SUPPLIERS -> {
                val e = json.decodeFromString<ShopSupplierEntity>(payloadJson)
                buildMap {
                    put("name", e.name.trim().ifBlank { "Supplier" }.take(120))
                    put("phone", e.phone.take(24))
                    put("gstin", e.gstin.take(32))
                    put("address", e.address.take(300))
                    put("notes", e.notes.take(1000))
                    put("deleted", e.deleted)
                    put("updatedBy", e.updatedBy.ifBlank { normActor }.take(160))
                    putAuditTimestamps()
                }
            }
            else -> emptyMap()
        }
    }

    fun snapshotToPlan(doc: DocumentSnapshot, businessId: String = ""): PlanEntity = PlanEntity(
        id = doc.id,
        name = doc.strVal("name", "Plan"),
        durationValue = doc.intVal("durationValue", 1),
        durationUnit = doc.strVal("durationUnit", "months"),
        price = doc.doubleVal("price", 0.0),
        admissionFee = doc.doubleVal("admissionFee", 0.0),
        isDefault = doc.boolVal("isDefault", false),
        isSample = doc.boolVal("isSample", false),
        createdAt = doc.tsMillis("createdAt", System.currentTimeMillis()),
        updatedAt = doc.tsMillis("updatedAt", System.currentTimeMillis()),
        updatedBy = doc.strVal("updatedBy"),
        deleted = doc.boolVal("deleted", false),
        businessId = businessId
    )

    fun snapshotToMember(
        doc: DocumentSnapshot,
        existingLocal: MemberEntity? = null,
        businessId: String = ""
    ): MemberEntity = MemberEntity(
        id = doc.id,
        memberCode = doc.strVal("memberCode", existingLocal?.memberCode ?: "ID-${doc.id.take(4)}"),
        name = doc.strVal("name", existingLocal?.name ?: "Record"),
        phone = doc.strVal("phone"),
        dob = doc.longOrNull("dob"),
        gender = doc.strVal("gender"),
        emergencyContact = doc.strVal("emergencyContact"),
        address = doc.strVal("address"),
        joinDate = doc.longVal("joinDate", System.currentTimeMillis()),
        planId = doc.getString("planId"),
        planNameSnapshot = doc.strVal("planNameSnapshot", "Monthly"),
        customFee = doc.doubleOrNull("customFee"),
        nextDueDate = doc.longVal("nextDueDate", System.currentTimeMillis()),
        billingAnchorDay = doc.intVal("billingAnchorDay", 1),
        partialPaidForCurrentCycle = doc.doubleVal("partialPaidForCurrentCycle", 0.0),
        admissionFeePending = doc.doubleVal("admissionFeePending", 0.0),
        referralDiscountPending = doc.doubleVal("referralDiscountPending", 0.0),
        trainerId = doc.getString("trainerId"),
        batchId = doc.getString("batchId"),
        referredBy = doc.getString("referredBy"),
        photoPath = existingLocal?.photoPath,
        photoThumbnailBase64 = doc.getString("photoThumbnailBase64") ?: existingLocal?.photoThumbnailBase64,
        status = doc.strVal("status", "ACTIVE"),
        manualInactive = doc.boolVal("manualInactive", false),
        frozenFrom = doc.longOrNull("frozenFrom"),
        frozenTo = doc.longOrNull("frozenTo"),
        archivedAt = doc.longOrNull("archivedAt"),
        notes = doc.strVal("notes"),
        isSample = doc.boolVal("isSample", false),
        createdAt = doc.tsMillis("createdAt", System.currentTimeMillis()),
        updatedAt = doc.tsMillis("updatedAt", System.currentTimeMillis()),
        updatedBy = doc.strVal("updatedBy"),
        deleted = doc.boolVal("deleted", false),
        businessId = businessId
    )

    fun snapshotToPayment(doc: DocumentSnapshot, businessId: String = ""): PaymentEntity = PaymentEntity(
        id = doc.id,
        memberId = doc.strVal("memberId"),
        memberNameSnapshot = doc.strVal("memberNameSnapshot"),
        memberCodeSnapshot = doc.strVal("memberCodeSnapshot"),
        planNameSnapshot = doc.strVal("planNameSnapshot"),
        amount = doc.paiseOrLegacyRupeesVal("amount", 0.0),
        discount = doc.paiseOrLegacyRupeesVal("discount", 0.0),
        admissionFee = doc.paiseOrLegacyRupeesVal("admissionFee", 0.0),
        lateFeePaid = doc.paiseOrLegacyRupeesVal("lateFeePaid", 0.0),
        extrasPaid = doc.paiseOrLegacyRupeesVal("extrasPaid", 0.0),
        gstAmount = doc.paiseOrLegacyRupeesVal("gstAmount", 0.0),
        mode = doc.strVal("mode", "UPI"),
        receiptNo = doc.strVal("receiptNo"),
        note = doc.strVal("note"),
        type = doc.strVal("type", "payment"),
        date = doc.longVal("date", doc.tsMillis("createdAt", System.currentTimeMillis())),
        balanceAfterPayment = doc.paiseOrLegacyRupeesVal("balanceAfterPayment", 0.0),
        nextDueDateAfterPayment = doc.longVal("nextDueDateAfterPayment", 0L),
        isSample = doc.boolVal("isSample", false),
        createdAt = doc.tsMillis("createdAt", System.currentTimeMillis()),
        updatedAt = doc.tsMillis("updatedAt", System.currentTimeMillis()),
        updatedBy = doc.strVal("updatedBy"),
        deleted = doc.boolVal("deleted", false),
        businessId = businessId
    )

    fun snapshotToReminderLog(doc: DocumentSnapshot, businessId: String = ""): ReminderLogEntity = ReminderLogEntity(
        id = doc.id,
        memberId = doc.strVal("memberId"),
        channel = doc.strVal("channel", "WHATSAPP"),
        amount = doc.doubleVal("amount", 0.0),
        messagePreview = doc.strVal("messagePreview"),
        sentAt = doc.longVal("sentAt", System.currentTimeMillis()),
        createdAt = doc.tsMillis("createdAt", System.currentTimeMillis()),
        updatedAt = doc.tsMillis("updatedAt", System.currentTimeMillis()),
        updatedBy = doc.strVal("updatedBy"),
        deleted = doc.boolVal("deleted", false),
        businessId = businessId
    )

    fun snapshotToAttendance(doc: DocumentSnapshot, businessId: String = ""): AttendanceEntity = AttendanceEntity(
        id = doc.id,
        memberId = doc.strVal("memberId"),
        memberNameSnapshot = doc.strVal("memberNameSnapshot"),
        memberCodeSnapshot = doc.strVal("memberCodeSnapshot"),
        dateDayMillis = doc.longVal("dateDayMillis", 0L),
        checkedInAt = doc.longVal("checkedInAt", System.currentTimeMillis()),
        method = doc.strVal("method", "MANUAL"),
        createdAt = doc.tsMillis("createdAt", System.currentTimeMillis()),
        updatedAt = doc.tsMillis("updatedAt", System.currentTimeMillis()),
        updatedBy = doc.strVal("updatedBy"),
        deleted = doc.boolVal("deleted", false),
        businessId = businessId
    )

    fun snapshotToFreeze(doc: DocumentSnapshot, businessId: String = ""): MemberFreezeEntity = MemberFreezeEntity(
        id = doc.id,
        memberId = doc.strVal("memberId"),
        fromDate = doc.longVal("fromDate", 0L),
        toDate = doc.longVal("toDate", 0L),
        daysAdded = doc.intVal("daysAdded", 1),
        reason = doc.strVal("reason"),
        isActive = doc.boolVal("isActive", true),
        createdAt = doc.tsMillis("createdAt", System.currentTimeMillis()),
        updatedAt = doc.tsMillis("updatedAt", System.currentTimeMillis()),
        updatedBy = doc.strVal("updatedBy"),
        deleted = doc.boolVal("deleted", false),
        businessId = businessId
    )

    fun snapshotToRenewal(doc: DocumentSnapshot, businessId: String = ""): RenewalHistoryEntity = RenewalHistoryEntity(
        id = doc.id,
        memberId = doc.strVal("memberId"),
        oldPlanName = doc.strVal("oldPlanName"),
        newPlanName = doc.strVal("newPlanName"),
        oldDueDate = doc.longVal("oldDueDate", 0L),
        newDueDate = doc.longVal("newDueDate", 0L),
        adjustmentAmount = doc.doubleVal("adjustmentAmount", 0.0),
        note = doc.strVal("note"),
        createdAt = doc.tsMillis("createdAt", System.currentTimeMillis()),
        updatedAt = doc.tsMillis("updatedAt", System.currentTimeMillis()),
        updatedBy = doc.strVal("updatedBy"),
        deleted = doc.boolVal("deleted", false),
        businessId = businessId
    )

    fun snapshotToExpense(doc: DocumentSnapshot, businessId: String = ""): ExpenseEntity = ExpenseEntity(
        id = doc.id,
        category = doc.strVal("category", "Other"),
        amount = doc.doubleVal("amount", 0.0),
        date = doc.longVal("date", System.currentTimeMillis()),
        note = doc.strVal("note"),
        createdAt = doc.tsMillis("createdAt", System.currentTimeMillis()),
        updatedAt = doc.tsMillis("updatedAt", System.currentTimeMillis()),
        updatedBy = doc.strVal("updatedBy"),
        deleted = doc.boolVal("deleted", false),
        businessId = businessId
    )

    fun snapshotToTrainer(
        doc: DocumentSnapshot,
        existingLocal: TrainerEntity? = null,
        businessId: String = ""
    ): TrainerEntity = TrainerEntity(
        id = doc.id,
        name = doc.strVal("name"),
        phone = doc.strVal("phone"),
        photoPath = existingLocal?.photoPath,
        speciality = doc.strVal("speciality"),
        joiningDate = doc.longVal("joiningDate", System.currentTimeMillis()),
        createdAt = doc.tsMillis("createdAt", System.currentTimeMillis()),
        updatedAt = doc.tsMillis("updatedAt", System.currentTimeMillis()),
        updatedBy = doc.strVal("updatedBy"),
        deleted = doc.boolVal("deleted", false),
        businessId = businessId
    )

    fun snapshotToBatch(doc: DocumentSnapshot, businessId: String = ""): BatchEntity = BatchEntity(
        id = doc.id,
        name = doc.strVal("name"),
        timingLabel = doc.strVal("timingLabel"),
        createdAt = doc.tsMillis("createdAt", System.currentTimeMillis()),
        updatedAt = doc.tsMillis("updatedAt", System.currentTimeMillis()),
        updatedBy = doc.strVal("updatedBy"),
        deleted = doc.boolVal("deleted", false),
        businessId = businessId
    )

    fun snapshotToEnquiry(doc: DocumentSnapshot, businessId: String = ""): EnquiryEntity = EnquiryEntity(
        id = doc.id,
        name = doc.strVal("name"),
        phone = doc.strVal("phone"),
        interest = doc.strVal("interest"),
        source = doc.strVal("source", "Walk-in"),
        followUpDate = doc.longOrNull("followUpDate"),
        status = doc.strVal("status", "NEW"),
        note = doc.strVal("note"),
        createdAt = doc.tsMillis("createdAt", System.currentTimeMillis()),
        updatedAt = doc.tsMillis("updatedAt", System.currentTimeMillis()),
        updatedBy = doc.strVal("updatedBy"),
        deleted = doc.boolVal("deleted", false),
        businessId = businessId
    )

    fun snapshotToMeasurement(
        doc: DocumentSnapshot,
        existingLocal: MeasurementEntity? = null,
        businessId: String = ""
    ): MeasurementEntity = MeasurementEntity(
        id = doc.id,
        memberId = doc.strVal("memberId"),
        date = doc.longVal("date", System.currentTimeMillis()),
        weightKg = doc.doubleOrNull("weightKg"),
        heightCm = doc.doubleOrNull("heightCm"),
        chestIn = doc.doubleOrNull("chestIn"),
        waistIn = doc.doubleOrNull("waistIn"),
        armsIn = doc.doubleOrNull("armsIn"),
        beforePhotoPath = existingLocal?.beforePhotoPath,
        afterPhotoPath = existingLocal?.afterPhotoPath,
        notes = doc.strVal("notes"),
        createdAt = doc.tsMillis("createdAt", System.currentTimeMillis()),
        updatedAt = doc.tsMillis("updatedAt", System.currentTimeMillis()),
        updatedBy = doc.strVal("updatedBy"),
        deleted = doc.boolVal("deleted", false),
        businessId = businessId
    )

    fun snapshotToProduct(doc: DocumentSnapshot, businessId: String = ""): ProductEntity = ProductEntity(
        id = doc.id,
        name = doc.strVal("name"),
        price = doc.doubleVal("price", 0.0),
        note = doc.strVal("note"),
        createdAt = doc.tsMillis("createdAt", System.currentTimeMillis()),
        updatedAt = doc.tsMillis("updatedAt", System.currentTimeMillis()),
        updatedBy = doc.strVal("updatedBy"),
        deleted = doc.boolVal("deleted", false),
        businessId = businessId
    )

    fun snapshotToSale(doc: DocumentSnapshot, businessId: String = ""): ProductSaleEntity = ProductSaleEntity(
        id = doc.id,
        productId = doc.strVal("productId"),
        productNameSnapshot = doc.strVal("productNameSnapshot"),
        quantity = doc.intVal("quantity", 1),
        totalAmount = doc.doubleVal("totalAmount", 0.0),
        memberId = doc.getString("memberId"),
        buyerName = doc.strVal("buyerName", "Walk-in"),
        mode = doc.strVal("mode", "Cash"),
        date = doc.longVal("date", System.currentTimeMillis()),
        createdAt = doc.tsMillis("createdAt", System.currentTimeMillis()),
        updatedAt = doc.tsMillis("updatedAt", System.currentTimeMillis()),
        updatedBy = doc.strVal("updatedBy"),
        deleted = doc.boolVal("deleted", false),
        businessId = businessId
    )

    fun snapshotToExtraCharge(doc: DocumentSnapshot, businessId: String = ""): ExtraChargeEntity = ExtraChargeEntity(
        id = doc.id,
        memberId = doc.strVal("memberId"),
        title = doc.strVal("title"),
        amount = doc.doubleVal("amount", 0.0),
        settled = doc.boolVal("settled", false),
        date = doc.longVal("date", System.currentTimeMillis()),
        createdAt = doc.tsMillis("createdAt", System.currentTimeMillis()),
        updatedAt = doc.tsMillis("updatedAt", System.currentTimeMillis()),
        updatedBy = doc.strVal("updatedBy"),
        deleted = doc.boolVal("deleted", false),
        businessId = businessId
    )

    fun snapshotToShopItem(doc: DocumentSnapshot, businessId: String = ""): ShopItemEntity = ShopItemEntity(
        id = doc.id,
        businessId = businessId,
        name = doc.strVal("name"),
        category = doc.strVal("category"),
        unit = doc.strVal("unit", "pcs"),
        barcode = doc.strVal("barcode"),
        batchNumber = doc.strVal("batchNumber"),
        expiryMillis = doc.longOrNull("expiryMillis"),
        serialOrImei = doc.strVal("serialOrImei"),
        warrantyMonths = doc.intVal("warrantyMonths", 0),
        purchasePrice = doc.paiseOrLegacyRupeesVal("purchasePrice", 0.0),
        salePrice = doc.paiseOrLegacyRupeesVal("salePrice", 0.0),
        mrp = doc.paiseOrLegacyRupeesVal("mrp", 0.0),
        gstPercent = doc.doubleVal("gstPercent", 0.0),
        currentStock = doc.doubleVal("currentStock", 0.0),
        minStockAlert = doc.doubleVal("minStockAlert", 5.0),
        isActive = doc.boolVal("isActive", true),
        createdAt = doc.tsMillis("createdAt", System.currentTimeMillis()),
        updatedAt = doc.tsMillis("updatedAt", System.currentTimeMillis()),
        updatedBy = doc.strVal("updatedBy"),
        deleted = doc.boolVal("deleted", false)
    )

    fun snapshotToShopStockMovement(doc: DocumentSnapshot, businessId: String = ""): ShopStockMovementEntity =
        ShopStockMovementEntity(
            id = doc.id,
            businessId = businessId,
            itemId = doc.strVal("itemId"),
            deltaQty = doc.doubleVal("deltaQty", 0.0),
            reason = doc.strVal("reason"),
            note = doc.strVal("note"),
            date = doc.longVal("date", System.currentTimeMillis()),
            createdAt = doc.tsMillis("createdAt", System.currentTimeMillis()),
            updatedAt = doc.tsMillis("updatedAt", System.currentTimeMillis()),
            updatedBy = doc.strVal("updatedBy"),
            deleted = doc.boolVal("deleted", false)
        )

    fun snapshotToShopCustomer(doc: DocumentSnapshot, businessId: String = ""): ShopCustomerEntity =
        ShopCustomerEntity(
            id = doc.id,
            businessId = businessId,
            name = doc.strVal("name"),
            phone = doc.strVal("phone"),
            address = doc.strVal("address"),
            gstin = doc.strVal("gstin"),
            openingBalance = doc.doubleVal("openingBalance", 0.0),
            currentBalance = doc.doubleVal("currentBalance", 0.0),
            creditLimit = doc.doubleVal("creditLimit", 0.0),
            notes = doc.strVal("notes"),
            createdAt = doc.tsMillis("createdAt", System.currentTimeMillis()),
            updatedAt = doc.tsMillis("updatedAt", System.currentTimeMillis()),
            updatedBy = doc.strVal("updatedBy"),
            deleted = doc.boolVal("deleted", false)
        )

    fun snapshotToShopBill(doc: DocumentSnapshot, businessId: String = ""): ShopBillEntity =
        ShopBillEntity(
            id = doc.id,
            businessId = businessId,
            billNo = doc.strVal("billNo"),
            customerId = doc.getString("customerId"),
            customerNameSnapshot = doc.strVal("customerNameSnapshot", "Walk-in"),
            itemsJson = doc.strVal("itemsJson", "[]"),
            subtotal = doc.paiseOrLegacyRupeesVal("subtotal", 0.0),
            discount = doc.paiseOrLegacyRupeesVal("discount", 0.0),
            gstAmount = doc.paiseOrLegacyRupeesVal("gstAmount", 0.0),
            totalAmount = doc.paiseOrLegacyRupeesVal("totalAmount", 0.0),
            paidAmount = doc.paiseOrLegacyRupeesVal("paidAmount", 0.0),
            paymentMode = doc.strVal("paymentMode", "Cash"),
            note = doc.strVal("note"),
            date = doc.longVal("date", System.currentTimeMillis()),
            createdAt = doc.tsMillis("createdAt", System.currentTimeMillis()),
            updatedAt = doc.tsMillis("updatedAt", System.currentTimeMillis()),
            updatedBy = doc.strVal("updatedBy"),
            deleted = doc.boolVal("deleted", false)
        )

    fun snapshotToShopLedgerEntry(doc: DocumentSnapshot, businessId: String = ""): ShopLedgerEntryEntity =
        ShopLedgerEntryEntity(
            id = doc.id,
            businessId = businessId,
            customerId = doc.strVal("customerId"),
            entryType = doc.strVal("entryType", "DEBIT"),
            amount = doc.paiseOrLegacyRupeesVal("amount", 0.0),
            mode = doc.strVal("mode", "Cash"),
            referenceId = doc.strVal("referenceId"),
            note = doc.strVal("note"),
            date = doc.longVal("date", System.currentTimeMillis()),
            createdAt = doc.tsMillis("createdAt", System.currentTimeMillis()),
            updatedAt = doc.tsMillis("updatedAt", System.currentTimeMillis()),
            updatedBy = doc.strVal("updatedBy"),
            deleted = doc.boolVal("deleted", false)
        )

    fun snapshotToShopSupplier(doc: DocumentSnapshot, businessId: String = ""): ShopSupplierEntity =
        ShopSupplierEntity(
            id = doc.id,
            businessId = businessId,
            name = doc.strVal("name"),
            phone = doc.strVal("phone"),
            gstin = doc.strVal("gstin"),
            address = doc.strVal("address"),
            notes = doc.strVal("notes"),
            createdAt = doc.tsMillis("createdAt", System.currentTimeMillis()),
            updatedAt = doc.tsMillis("updatedAt", System.currentTimeMillis()),
            updatedBy = doc.strVal("updatedBy"),
            deleted = doc.boolVal("deleted", false)
        )

    fun settingsToFirestoreMap(settings: AppSettings, actorEmail: String): Map<String, Any> {
        return mapOf(
            "setupCompleted" to settings.setupCompleted,
            "accentKey" to settings.accentPreset.key,
            "businessType" to (settings.businessType ?: ""),
            "profileJson" to json.encodeToString(settings.profile.copy(logoPath = null)),
            "paymentJson" to json.encodeToString(settings.payment.copy(qrImagePath = null)),
            "featuresJson" to json.encodeToString(settings.features),
            "moduleConfigJson" to json.encodeToString(settings.moduleConfig),
            "templatesJson" to json.encodeToString(settings.templates),
            "updatedBy" to actorEmail.trim().lowercase(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
    }

    data class SyncedSettingsBundle(
        val setupCompleted: Boolean,
        val accentPreset: AccentColorPreset,
        val profile: GymProfile,
        val payment: PaymentSettings,
        val features: FeatureToggles,
        val moduleConfig: ModuleConfigSettings,
        val templates: MessageTemplates,
        val updatedAt: Long,
        val updatedBy: String
    )

    fun snapshotToSyncedSettings(doc: DocumentSnapshot, currentLocal: AppSettings): SyncedSettingsBundle? {
        if (!doc.exists()) return null
        val profile = doc.getString("profileJson")?.let {
            runCatching { json.decodeFromString<GymProfile>(it) }.getOrNull()
        }?.copy(logoPath = currentLocal.profile.logoPath) ?: currentLocal.profile
        val payment = doc.getString("paymentJson")?.let {
            runCatching { json.decodeFromString<PaymentSettings>(it) }.getOrNull()
        }?.copy(
            qrImagePath = currentLocal.payment.qrImagePath,
            nextReceiptSeq = currentLocal.payment.nextReceiptSeq,
            nextMemberSeq = currentLocal.payment.nextMemberSeq
        ) ?: currentLocal.payment
        val features = doc.getString("featuresJson")?.let {
            runCatching { json.decodeFromString<FeatureToggles>(it) }.getOrNull()
        } ?: currentLocal.features
        val moduleConfig = doc.getString("moduleConfigJson")?.let {
            runCatching { json.decodeFromString<ModuleConfigSettings>(it) }.getOrNull()
        } ?: currentLocal.moduleConfig
        val templates = doc.getString("templatesJson")?.let {
            runCatching { json.decodeFromString<MessageTemplates>(it) }.getOrNull()
        } ?: currentLocal.templates

        return SyncedSettingsBundle(
            setupCompleted = doc.getBoolean("setupCompleted") ?: currentLocal.setupCompleted,
            accentPreset = AccentColorPreset.fromKey(doc.getString("accentKey")),
            profile = profile,
            payment = payment,
            features = features,
            moduleConfig = moduleConfig,
            templates = templates,
            updatedAt = doc.tsMillis("updatedAt", 0L),
            updatedBy = doc.strVal("updatedBy")
        )
    }
}
