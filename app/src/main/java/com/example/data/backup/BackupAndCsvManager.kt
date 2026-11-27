package com.example.data.backup

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import com.example.core.config.BackupSection
import com.example.core.config.BusinessType
import com.example.core.config.ModuleRegistry
import com.example.core.util.DateUtils
import com.example.core.util.SecurityUtils
import com.example.data.datastore.AppSettings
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

@Serializable
data class GymBookBackupPayload(
    val schemaVersion: Int = 6,
    val exportedAt: Long = System.currentTimeMillis(),
    val businessType: String? = null,
    val businessId: String = "",
    val settings: AppSettings,
    val plans: List<PlanEntity> = emptyList(),
    val members: List<MemberEntity> = emptyList(),
    val payments: List<PaymentEntity> = emptyList(),
    val reminderLogs: List<ReminderLogEntity> = emptyList(),
    val attendance: List<AttendanceEntity> = emptyList(),
    val freezes: List<MemberFreezeEntity> = emptyList(),
    val renewals: List<RenewalHistoryEntity> = emptyList(),
    val expenses: List<ExpenseEntity> = emptyList(),
    val trainers: List<TrainerEntity> = emptyList(),
    val batches: List<BatchEntity> = emptyList(),
    val enquiries: List<EnquiryEntity> = emptyList(),
    val measurements: List<MeasurementEntity> = emptyList(),
    val products: List<ProductEntity> = emptyList(),
    val productSales: List<ProductSaleEntity> = emptyList(),
    val extraCharges: List<ExtraChargeEntity> = emptyList(),
    val shopItems: List<ShopItemEntity> = emptyList(),
    val shopStockMovements: List<ShopStockMovementEntity> = emptyList(),
    val shopCustomers: List<ShopCustomerEntity> = emptyList(),
    val shopBills: List<ShopBillEntity> = emptyList(),
    val shopLedgerEntries: List<ShopLedgerEntryEntity> = emptyList(),
    val shopSuppliers: List<ShopSupplierEntity> = emptyList()
)

data class BackupPreview(
    val exportedAt: Long,
    val businessType: String?,
    val memberCount: Int,
    val paymentCount: Int,
    val planCount: Int,
    val shopItemCount: Int,
    val shopCustomerCount: Int,
    val schemaVersion: Int,
    val payload: GymBookBackupPayload,
    val imageBytesMap: Map<String, ByteArray>
)

data class CsvImportPreview(
    val validMembers: List<MemberEntity>,
    val skippedDuplicatePhones: Int,
    val skippedInvalidRows: Int
)

class BackupAndCsvManager(
    private val context: Context,
    private val db: GymBookDatabase,
    private val prefs: GymPreferencesDataStore
) {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private fun matchesBusiness(rowBusinessId: String, activeBusinessId: String): Boolean {
        return if (activeBusinessId.isBlank()) {
            rowBusinessId.isBlank()
        } else {
            rowBusinessId == activeBusinessId || rowBusinessId.isBlank()
        }
    }

    suspend fun createBackupBytes(password: String? = null): ByteArray = withContext(Dispatchers.IO) {
        val settings = prefs.getSnapshot()
        val bizId = prefs.getActiveBusinessId()
        val bizType = BusinessType.fromKeyOrNull(settings.businessType)
        val sections = bizType?.let { ModuleRegistry.allowedBackupSections(it) } ?: emptySet()

        val includeCore = BackupSection.GYM_TUITION_CORE in sections
        val includeGymModules = BackupSection.GYM_MODULES in sections
        val includeTuitionModules = BackupSection.TUITION_MODULES in sections
        val includeSharedModules = includeGymModules || includeTuitionModules
        val includeShop = BackupSection.SHOP_DATA in sections

        val payload = GymBookBackupPayload(
            schemaVersion = 6,
            exportedAt = System.currentTimeMillis(),
            businessType = bizType?.key,
            businessId = bizId,
            settings = settings,
            plans = if (includeCore) db.planDao().getAllPlansRaw().filter { matchesBusiness(it.businessId, bizId) } else emptyList(),
            members = if (includeCore) db.memberDao().getAllMembersRaw().filter { matchesBusiness(it.businessId, bizId) } else emptyList(),
            payments = if (includeCore) db.paymentDao().getAllPaymentsRaw().filter { matchesBusiness(it.businessId, bizId) } else emptyList(),
            reminderLogs = if (includeCore) db.reminderLogDao().getAllLogsRaw().filter { matchesBusiness(it.businessId, bizId) } else emptyList(),
            attendance = if (includeSharedModules) db.attendanceDao().getAllRaw().filter { matchesBusiness(it.businessId, bizId) } else emptyList(),
            freezes = if (includeGymModules) db.freezeDao().getAllRaw().filter { matchesBusiness(it.businessId, bizId) } else emptyList(),
            renewals = if (includeSharedModules) db.renewalDao().getAllRaw().filter { matchesBusiness(it.businessId, bizId) } else emptyList(),
            expenses = if (includeSharedModules) db.expenseDao().getAllRaw().filter { matchesBusiness(it.businessId, bizId) } else emptyList(),
            trainers = if (includeGymModules) db.trainerDao().getAllRaw().filter { matchesBusiness(it.businessId, bizId) } else emptyList(),
            batches = if (includeSharedModules) db.batchDao().getAllRaw().filter { matchesBusiness(it.businessId, bizId) } else emptyList(),
            enquiries = if (includeSharedModules) db.enquiryDao().getAllRaw().filter { matchesBusiness(it.businessId, bizId) } else emptyList(),
            measurements = if (includeGymModules) db.measurementDao().getAllRaw().filter { matchesBusiness(it.businessId, bizId) } else emptyList(),
            products = if (includeGymModules) db.productDao().getAllProductsRaw().filter { matchesBusiness(it.businessId, bizId) } else emptyList(),
            productSales = if (includeGymModules) db.productDao().getAllSalesRaw().filter { matchesBusiness(it.businessId, bizId) } else emptyList(),
            extraCharges = if (includeGymModules) db.extraChargeDao().getAllRaw().filter { matchesBusiness(it.businessId, bizId) } else emptyList(),
            shopItems = if (includeShop) db.shopItemDao().getAllRaw().filter { matchesBusiness(it.businessId, bizId) } else emptyList(),
            shopStockMovements = if (includeShop) db.shopStockMovementDao().getAllRaw().filter { matchesBusiness(it.businessId, bizId) } else emptyList(),
            shopCustomers = if (includeShop) db.shopCustomerDao().getAllRaw().filter { matchesBusiness(it.businessId, bizId) } else emptyList(),
            shopBills = if (includeShop) db.shopBillDao().getAllRaw().filter { matchesBusiness(it.businessId, bizId) } else emptyList(),
            shopLedgerEntries = if (includeShop) db.shopLedgerDao().getAllRaw().filter { matchesBusiness(it.businessId, bizId) } else emptyList(),
            shopSuppliers = if (includeShop) db.shopSupplierDao().getAllRaw().filter { matchesBusiness(it.businessId, bizId) } else emptyList()
        )
        val payloadJson = json.encodeToString(payload).toByteArray(Charsets.UTF_8)

        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zos ->
            zos.putNextEntry(ZipEntry("backup.json"))
            zos.write(payloadJson)
            zos.closeEntry()

            val imagePaths = buildSet {
                settings.profile.logoPath?.let { add(it) }
                settings.payment.qrImagePath?.let { add(it) }
                if (includeCore) {
                    payload.members.mapNotNull { it.photoPath }.forEach { add(it) }
                }
                if (includeGymModules) {
                    payload.trainers.mapNotNull { it.photoPath }.forEach { add(it) }
                    payload.measurements.mapNotNull { it.beforePhotoPath }.forEach { add(it) }
                    payload.measurements.mapNotNull { it.afterPhotoPath }.forEach { add(it) }
                }
            }
            imagePaths.forEach { path ->
                val f = File(path)
                if (f.exists() && f.isFile) {
                    zos.putNextEntry(ZipEntry("images/${f.name}"))
                    f.inputStream().use { it.copyTo(zos) }
                    zos.closeEntry()
                }
            }
        }
        val zipBytes = baos.toByteArray()
        if (!password.isNullOrBlank()) {
            SecurityUtils.encryptAes(zipBytes, password)
        } else {
            zipBytes
        }
    }

    suspend fun createBackupShareFile(password: String? = null): File = withContext(Dispatchers.IO) {
        val settings = prefs.getSnapshot()
        val bizSlug = settings.profile.name
            .replace(Regex("[^A-Za-z0-9]+"), "_")
            .trim('_')
            .ifBlank { "VyaparBook" }
        val dateStr = DateUtils.formatIsoDate(System.currentTimeMillis())
        val ext = if (password.isNullOrBlank()) "vyaparbook.zip" else "vyaparbook.enc"
        val dir = File(context.cacheDir, "backups").apply { mkdirs() }
        val outFile = File(dir, "VyaparBook_Backup_${bizSlug}_$dateStr.$ext")
        val bytes = createBackupBytes(password)
        FileOutputStream(outFile).use { it.write(bytes) }
        prefs.markBackupCompleted()
        outFile
    }

    suspend fun readUriBytes(uri: Uri): ByteArray = withContext(Dispatchers.IO) {
        context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: error("Unable to read selected file")
    }

    fun isEncrypted(bytes: ByteArray): Boolean = SecurityUtils.isEncryptedBackup(bytes)

    suspend fun parseBackupForPreview(rawBytes: ByteArray, password: String? = null): BackupPreview =
        withContext(Dispatchers.IO) {
            val zipBytes = if (SecurityUtils.isEncryptedBackup(rawBytes)) {
                require(!password.isNullOrBlank()) { "Password required" }
                SecurityUtils.decryptAes(rawBytes, password)
            } else {
                rawBytes
            }

            var jsonContent: String? = null
            val imageMap = mutableMapOf<String, ByteArray>()

            ZipInputStream(ByteArrayInputStream(zipBytes)).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    if (!entry.isDirectory) {
                        val entryBytes = zis.readBytes()
                        if (entry.name == "backup.json") {
                            jsonContent = entryBytes.toString(Charsets.UTF_8)
                        } else if (entry.name.startsWith("images/")) {
                            imageMap[entry.name.removePrefix("images/")] = entryBytes
                        }
                    }
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }

            val parsedJson = jsonContent ?: error("Invalid backup file")
            val payload = json.decodeFromString<GymBookBackupPayload>(parsedJson)
            val resolvedType = payload.businessType ?: payload.settings.businessType
            BackupPreview(
                exportedAt = payload.exportedAt,
                businessType = resolvedType,
                memberCount = payload.members.count { !it.deleted && it.archivedAt == null },
                paymentCount = payload.payments.count { !it.deleted },
                planCount = payload.plans.count { !it.deleted },
                shopItemCount = payload.shopItems.count { !it.deleted },
                shopCustomerCount = payload.shopCustomers.count { !it.deleted },
                schemaVersion = payload.schemaVersion,
                payload = payload,
                imageBytesMap = imageMap
            )
        }

    suspend fun restoreFromPreview(preview: BackupPreview) = withContext(Dispatchers.IO) {
        val currentSettings = prefs.getSnapshot()
        val currentType = BusinessType.fromKeyOrNull(currentSettings.businessType)
        val payloadType = BusinessType.fromKeyOrNull(preview.businessType)

        if (payloadType != null && currentType != null && payloadType != currentType) {
            throw IllegalArgumentException(
                "This backup belongs to ${payloadType.titleEn} and cannot be restored into ${currentType.titleEn}."
            )
        }
        if (payloadType == null) {
            if (preview.schemaVersion <= 4 && (currentType == null || currentType == BusinessType.GYM)) {
                // Legacy Part 1 backup compatible with Gym only
            } else {
                throw IllegalArgumentException(
                    "Backup business type is unknown or incompatible with ${currentType?.titleEn ?: "this business"}."
                )
            }
        }

        val targetType = currentType ?: payloadType ?: BusinessType.GYM
        val allowedSections = ModuleRegistry.allowedBackupSections(targetType)
        val targetBizId = prefs.getActiveBusinessId()

        runCatching {
            val safetyDir = File(context.filesDir, "safety_backups").apply { mkdirs() }
            val safetyFile = File(safetyDir, "safety_before_restore_${System.currentTimeMillis()}.zip")
            safetyFile.writeBytes(createBackupBytes(null))
        }

        val restoredImgDir = File(context.filesDir, "images_restored").apply { mkdirs() }
        val fileNameToPath = mutableMapOf<String, String>()
        preview.imageBytesMap.forEach { (name, bytes) ->
            val f = File(restoredImgDir, name)
            f.writeBytes(bytes)
            fileNameToPath[name] = f.absolutePath
        }

        fun remapPath(oldPath: String?): String? {
            if (oldPath.isNullOrBlank()) return null
            val name = File(oldPath).name
            return fileNameToPath[name] ?: oldPath
        }

        val includeCore = BackupSection.GYM_TUITION_CORE in allowedSections
        val includeGymModules = BackupSection.GYM_MODULES in allowedSections
        val includeTuitionModules = BackupSection.TUITION_MODULES in allowedSections
        val includeSharedModules = includeGymModules || includeTuitionModules
        val includeShop = BackupSection.SHOP_DATA in allowedSections

        val remappedPlans = if (includeCore) preview.payload.plans.map { it.copy(businessId = targetBizId) } else emptyList()
        val remappedMembers = if (includeCore) {
            preview.payload.members.map { it.copy(photoPath = remapPath(it.photoPath), businessId = targetBizId) }
        } else emptyList()
        val remappedPayments = if (includeCore) preview.payload.payments.map { it.copy(businessId = targetBizId) } else emptyList()
        val remappedLogs = if (includeCore) preview.payload.reminderLogs.map { it.copy(businessId = targetBizId) } else emptyList()

        val remappedAttendance = if (includeSharedModules) preview.payload.attendance.map { it.copy(businessId = targetBizId) } else emptyList()
        val remappedFreezes = if (includeGymModules) preview.payload.freezes.map { it.copy(businessId = targetBizId) } else emptyList()
        val remappedRenewals = if (includeSharedModules) preview.payload.renewals.map { it.copy(businessId = targetBizId) } else emptyList()
        val remappedExpenses = if (includeSharedModules) preview.payload.expenses.map { it.copy(businessId = targetBizId) } else emptyList()
        val remappedTrainers = if (includeGymModules) {
            preview.payload.trainers.map { it.copy(photoPath = remapPath(it.photoPath), businessId = targetBizId) }
        } else emptyList()
        val remappedBatches = if (includeSharedModules) preview.payload.batches.map { it.copy(businessId = targetBizId) } else emptyList()
        val remappedEnquiries = if (includeSharedModules) preview.payload.enquiries.map { it.copy(businessId = targetBizId) } else emptyList()
        val remappedMeas = if (includeGymModules) {
            preview.payload.measurements.map {
                it.copy(
                    beforePhotoPath = remapPath(it.beforePhotoPath),
                    afterPhotoPath = remapPath(it.afterPhotoPath),
                    businessId = targetBizId
                )
            }
        } else emptyList()
        val remappedProducts = if (includeGymModules) preview.payload.products.map { it.copy(businessId = targetBizId) } else emptyList()
        val remappedSales = if (includeGymModules) preview.payload.productSales.map { it.copy(businessId = targetBizId) } else emptyList()
        val remappedExtras = if (includeGymModules) preview.payload.extraCharges.map { it.copy(businessId = targetBizId) } else emptyList()

        val remappedShopItems = if (includeShop) preview.payload.shopItems.map { it.copy(businessId = targetBizId) } else emptyList()
        val remappedStockMovements = if (includeShop) preview.payload.shopStockMovements.map { it.copy(businessId = targetBizId) } else emptyList()
        val remappedShopCustomers = if (includeShop) preview.payload.shopCustomers.map { it.copy(businessId = targetBizId) } else emptyList()
        val remappedShopBills = if (includeShop) preview.payload.shopBills.map { it.copy(businessId = targetBizId) } else emptyList()
        val remappedShopLedger = if (includeShop) preview.payload.shopLedgerEntries.map { it.copy(businessId = targetBizId) } else emptyList()
        val remappedShopSuppliers = if (includeShop) preview.payload.shopSuppliers.map { it.copy(businessId = targetBizId) } else emptyList()

        val remappedSettings = preview.payload.settings.copy(
            businessType = targetType.key,
            profile = preview.payload.settings.profile.copy(logoPath = remapPath(preview.payload.settings.profile.logoPath)),
            payment = preview.payload.settings.payment.copy(qrImagePath = remapPath(preview.payload.settings.payment.qrImagePath))
        )

        db.withTransaction {
            db.extraChargeDao().hardDeleteForBusiness(targetBizId)
            db.productDao().hardDeleteSalesForBusiness(targetBizId)
            db.productDao().hardDeleteProductsForBusiness(targetBizId)
            db.measurementDao().hardDeleteForBusiness(targetBizId)
            db.enquiryDao().hardDeleteForBusiness(targetBizId)
            db.batchDao().hardDeleteForBusiness(targetBizId)
            db.trainerDao().hardDeleteForBusiness(targetBizId)
            db.expenseDao().hardDeleteForBusiness(targetBizId)
            db.renewalDao().hardDeleteForBusiness(targetBizId)
            db.freezeDao().hardDeleteForBusiness(targetBizId)
            db.attendanceDao().hardDeleteForBusiness(targetBizId)
            db.reminderLogDao().hardDeleteForBusiness(targetBizId)
            db.paymentDao().hardDeleteForBusiness(targetBizId)
            db.memberDao().hardDeleteForBusiness(targetBizId)
            db.planDao().hardDeleteForBusiness(targetBizId)
            db.shopSupplierDao().hardDeleteForBusiness(targetBizId)
            db.shopLedgerDao().hardDeleteForBusiness(targetBizId)
            db.shopBillDao().hardDeleteForBusiness(targetBizId)
            db.shopCustomerDao().hardDeleteForBusiness(targetBizId)
            db.shopStockMovementDao().hardDeleteForBusiness(targetBizId)
            db.shopItemDao().hardDeleteForBusiness(targetBizId)

            if (remappedPlans.isNotEmpty()) db.planDao().upsertAll(remappedPlans)
            if (remappedMembers.isNotEmpty()) db.memberDao().upsertAll(remappedMembers)
            if (remappedPayments.isNotEmpty()) db.paymentDao().insertAll(remappedPayments)
            if (remappedLogs.isNotEmpty()) db.reminderLogDao().insertAll(remappedLogs)
            if (remappedAttendance.isNotEmpty()) db.attendanceDao().insertAll(remappedAttendance)
            if (remappedFreezes.isNotEmpty()) db.freezeDao().insertAll(remappedFreezes)
            if (remappedRenewals.isNotEmpty()) db.renewalDao().insertAll(remappedRenewals)
            if (remappedExpenses.isNotEmpty()) db.expenseDao().insertAll(remappedExpenses)
            if (remappedTrainers.isNotEmpty()) db.trainerDao().insertAll(remappedTrainers)
            if (remappedBatches.isNotEmpty()) db.batchDao().insertAll(remappedBatches)
            if (remappedEnquiries.isNotEmpty()) db.enquiryDao().insertAll(remappedEnquiries)
            if (remappedMeas.isNotEmpty()) db.measurementDao().insertAll(remappedMeas)
            if (remappedProducts.isNotEmpty()) db.productDao().insertProducts(remappedProducts)
            if (remappedSales.isNotEmpty()) db.productDao().insertSales(remappedSales)
            if (remappedExtras.isNotEmpty()) db.extraChargeDao().insertAll(remappedExtras)
            if (remappedShopItems.isNotEmpty()) db.shopItemDao().upsertAll(remappedShopItems)
            if (remappedStockMovements.isNotEmpty()) db.shopStockMovementDao().insertAll(remappedStockMovements)
            if (remappedShopCustomers.isNotEmpty()) db.shopCustomerDao().upsertAll(remappedShopCustomers)
            if (remappedShopBills.isNotEmpty()) db.shopBillDao().upsertAll(remappedShopBills)
            if (remappedShopLedger.isNotEmpty()) db.shopLedgerDao().insertAll(remappedShopLedger)
            if (remappedShopSuppliers.isNotEmpty()) db.shopSupplierDao().upsertAll(remappedShopSuppliers)
        }

        prefs.restoreFromSettings(remappedSettings)
    }

    suspend fun exportMembersCsvFile(): File = withContext(Dispatchers.IO) {
        val bt = BusinessType.fromKeyOrNull(prefs.getSnapshot().businessType)
        require(bt != null && ModuleRegistry.canUseMemberCsvImport(bt)) {
            "CSV export is not enabled for this business type."
        }
        val bizId = prefs.getActiveBusinessId()
        val members = db.memberDao().getAllActiveMembersOnceForBusiness(bizId)
        val sb = StringBuilder()
        sb.appendLine("Code,Name,Phone,JoinDate,Plan,NextDueDate,Status,Notes")
        members.forEach { m ->
            sb.appendLine(
                listOf(
                    m.memberCode,
                    csvEscape(m.name),
                    csvEscape(m.phone),
                    DateUtils.formatIsoDate(m.joinDate),
                    csvEscape(m.planNameSnapshot),
                    DateUtils.formatIsoDate(m.nextDueDate),
                    m.status,
                    csvEscape(m.notes)
                ).joinToString(",")
            )
        }
        val dir = File(context.cacheDir, "csv").apply { mkdirs() }
        val file = File(dir, "VyaparBook_${bt.key}_Members_${DateUtils.formatIsoDate(System.currentTimeMillis())}.csv")
        file.writeText(sb.toString(), Charsets.UTF_8)
        file
    }

    suspend fun exportPaymentsCsvFile(): File = withContext(Dispatchers.IO) {
        val bt = BusinessType.fromKeyOrNull(prefs.getSnapshot().businessType)
        require(bt != null && ModuleRegistry.canUseMemberCsvImport(bt)) {
            "Payments CSV export is not enabled for this business type."
        }
        val bizId = prefs.getActiveBusinessId()
        val payments = db.paymentDao().getAllPaymentsRaw()
            .filter { !it.deleted && matchesBusiness(it.businessId, bizId) }
        val sb = StringBuilder()
        sb.appendLine("ReceiptNo,Date,Code,Name,Plan,Amount,Discount,Mode,Type,Note")
        payments.forEach { p ->
            sb.appendLine(
                listOf(
                    p.receiptNo,
                    DateUtils.formatIsoDate(p.date),
                    p.memberCodeSnapshot,
                    csvEscape(p.memberNameSnapshot),
                    csvEscape(p.planNameSnapshot),
                    p.amount.toString(),
                    p.discount.toString(),
                    p.mode,
                    p.type,
                    csvEscape(p.note)
                ).joinToString(",")
            )
        }
        val dir = File(context.cacheDir, "csv").apply { mkdirs() }
        val file = File(dir, "VyaparBook_${bt.key}_Payments_${DateUtils.formatIsoDate(System.currentTimeMillis())}.csv")
        file.writeText(sb.toString(), Charsets.UTF_8)
        file
    }

    suspend fun createSampleCsvFile(): File = withContext(Dispatchers.IO) {
        val bt = BusinessType.fromKeyOrNull(prefs.getSnapshot().businessType)
        require(bt != null && ModuleRegistry.canUseMemberCsvImport(bt)) {
            "Sample CSV is only available for Gym and Tuition accounts."
        }
        val content = buildString {
            appendLine("Name,Phone,JoinDate(YYYY-MM-DD),PlanName,Notes")
            if (bt == BusinessType.TUITION) {
                appendLine("Arjun Verma,9876543211,2026-11-01,Monthly,Morning batch")
                appendLine("Kavita Sharma,9811223355,2026-10-15,Quarterly,Class 10 Maths")
            } else {
                appendLine("Arjun Verma,9876543211,2026-11-01,Monthly,Morning batch")
                appendLine("Kavita Sharma,9811223355,2026-10-15,Quarterly,Weight loss")
            }
        }
        val dir = File(context.cacheDir, "csv").apply { mkdirs() }
        val file = File(dir, "VyaparBook_Sample_Import.csv")
        file.writeText(content, Charsets.UTF_8)
        file
    }

    suspend fun parseMembersCsvForImport(uri: Uri): CsvImportPreview = withContext(Dispatchers.IO) {
        val bt = BusinessType.fromKeyOrNull(prefs.getSnapshot().businessType)
        require(bt != null && ModuleRegistry.canUseMemberCsvImport(bt)) {
            "CSV import is not enabled for this business type."
        }
        val bizId = prefs.getActiveBusinessId()
        val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.readText()
            ?: return@withContext CsvImportPreview(emptyList(), 0, 0)
        val lines = text.lines().map { it.trim() }.filter { it.isNotEmpty() }
        if (lines.size <= 1) return@withContext CsvImportPreview(emptyList(), 0, 0)

        val existingPhones = db.memberDao().getAllActiveMembersOnceForBusiness(bizId)
            .mapNotNull { it.phone.filter { c -> c.isDigit() }.takeLast(10).takeIf { p -> p.length == 10 } }
            .toMutableSet()
        val plans = db.planDao().getAllPlansOnceForBusiness(bizId)
        val defaultPlan = plans.firstOrNull()

        val valid = mutableListOf<MemberEntity>()
        var dupPhones = 0
        var invalidRows = 0
        val now = System.currentTimeMillis()

        lines.drop(1).forEach { line ->
            val cols = parseCsvRow(line)
            val name = cols.getOrNull(0)?.trim().orEmpty()
            val phone = cols.getOrNull(1)?.trim().orEmpty()
            val joinStr = cols.getOrNull(2)?.trim().orEmpty()
            val planName = cols.getOrNull(3)?.trim().orEmpty()
            val notes = cols.getOrNull(4)?.trim().orEmpty()

            if (name.isBlank()) {
                invalidRows++
                return@forEach
            }
            val cleanLast10 = phone.filter { it.isDigit() }.takeLast(10)
            if (cleanLast10.length == 10 && !existingPhones.add(cleanLast10)) {
                dupPhones++
                return@forEach
            }

            val joinDate = DateUtils.parseIsoDate(joinStr) ?: DateUtils.startOfDay(now)
            val matchedPlan = plans.firstOrNull { it.name.equals(planName, ignoreCase = true) } ?: defaultPlan
            val memberCode = prefs.consumeNextMemberCode()
            valid.add(
                MemberEntity(
                    id = UUID.randomUUID().toString(),
                    memberCode = memberCode,
                    name = name,
                    phone = phone,
                    joinDate = joinDate,
                    planId = matchedPlan?.id,
                    planNameSnapshot = matchedPlan?.name ?: "Monthly",
                    nextDueDate = joinDate,
                    billingAnchorDay = DateUtils.dayOfMonth(joinDate),
                    notes = notes,
                    createdAt = now,
                    updatedAt = now,
                    businessId = bizId
                )
            )
        }

        CsvImportPreview(valid, dupPhones, invalidRows)
    }

    var onLocalMutation: (() -> Unit)? = null

    suspend fun commitCsvImport(members: List<MemberEntity>, actorEmail: String = "") = withContext(Dispatchers.IO) {
        val normalizedActor = actorEmail.trim().lowercase()
        val bizId = prefs.getActiveBusinessId()
        val tagged = members.map {
            it.copy(
                updatedBy = normalizedActor,
                businessId = it.businessId.ifBlank { bizId }
            )
        }
        db.withTransaction {
            db.memberDao().upsertAll(tagged)
            tagged.forEach { member ->
                SyncOutboxHelper.enqueueMember(db, member)
            }
        }
        prefs.markDataSaved()
        onLocalMutation?.invoke()
    }

    suspend fun calculateStorageUsedBytes(): Long = withContext(Dispatchers.IO) {
        val dbFile = context.getDatabasePath(GymBookDatabase.DB_NAME)
        val dbSize = if (dbFile.exists()) dbFile.length() else 0L
        val filesSize = context.filesDir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
        dbSize + filesSize
    }

    suspend fun hasLocalUserData(): Boolean = withContext(Dispatchers.IO) {
        val settings = prefs.getSnapshot()
        val bizId = prefs.getActiveBusinessId()
        val hasMembers = db.memberDao().getAllMembersRaw().any {
            !it.isSample && !it.deleted && matchesBusiness(it.businessId, bizId)
        }
        val hasPayments = db.paymentDao().getAllPaymentsRaw().any {
            !it.isSample && !it.deleted && matchesBusiness(it.businessId, bizId)
        }
        val hasShopItems = db.shopItemDao().getAllRaw().any {
            !it.deleted && matchesBusiness(it.businessId, bizId)
        }
        val hasShopCustomers = db.shopCustomerDao().getAllRaw().any {
            !it.deleted && matchesBusiness(it.businessId, bizId)
        }
        hasMembers || hasPayments || hasShopItems || hasShopCustomers || settings.setupCompleted
    }

    suspend fun createSafetyZipFile(): File = withContext(Dispatchers.IO) {
        val safetyDir = File(context.filesDir, "safety_backups").apply { mkdirs() }
        val safetyFile = File(safetyDir, "safety_backup_${System.currentTimeMillis()}.vyaparbook.zip")
        safetyFile.writeBytes(createBackupBytes(null))
        safetyFile
    }

    suspend fun clearAllData() = withContext(Dispatchers.IO) {
        db.clearAllBusinessData()
        context.filesDir.listFiles()?.forEach { it.deleteRecursively() }
        prefs.resetAllForClearData()
    }

    suspend fun clearLocalDataForGymSwitch(newGymId: String, newBusinessType: String? = null) = withContext(Dispatchers.IO) {
        db.clearAllBusinessData()
        context.filesDir.listFiles()?.forEach { it.deleteRecursively() }
        prefs.resetLocalDataOnlyForGymSwitch(newGymId, newBusinessType)
    }

    private fun csvEscape(value: String): String {
        val escaped = value.replace("\"", "\"\"")
        return "\"$escaped\""
    }

    private fun parseCsvRow(line: String): List<String> {
        val result = mutableListOf<String>()
        val current = StringBuilder()
        var inQuotes = false
        for (ch in line) {
            when {
                ch == '"' -> inQuotes = !inQuotes
                ch == ',' && !inQuotes -> {
                    result.add(current.toString())
                    current.clear()
                }
                else -> current.append(ch)
            }
        }
        result.add(current.toString())
        return result
    }
}
