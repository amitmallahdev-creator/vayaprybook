package com.example.data.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.core.config.AccentColorPreset
import com.example.core.config.BusinessType
import com.example.core.config.WhiteLabelConfig
import com.example.core.util.AppLanguage
import com.example.ui.theme.TextSizePreset
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.gymDataStore: DataStore<Preferences> by preferencesDataStore(name = "gymbook_prefs")

data class CloudSessionCache(
    val attachedGymId: String? = null,
    val cachedEmail: String = "",
    val cachedRole: String = "", // "super_admin", "owner", "staff"
    val cachedGymId: String = "",
    val cachedGymName: String = "",
    val cachedGymStatus: String = "",
    val cachedBusinessType: String = "",
    val cachedPaidUntilMillis: Long = 0L,
    val cachedPlan: String = "",
    val cachedReferralCode: String = "",
    val lastLicenseCheckMillis: Long = 0L,
    val supportWhatsApp: String = "",
    val cachedAutoApprove: Boolean = true
)

class GymPreferencesDataStore(private val context: Context) {

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    @Volatile
    var onGymSettingsMutated: (() -> Unit)? = null

    private object Keys {
        val SETUP_COMPLETED = booleanPreferencesKey("setup_completed")
        val NOTIF_PROMPT_SHOWN = booleanPreferencesKey("notif_prompt_shown")
        val LANGUAGE = stringPreferencesKey("language")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val ACCENT_PRESET = stringPreferencesKey("accent_preset")
        val TEXT_SIZE = stringPreferencesKey("text_size")
        val BUSINESS_TYPE = stringPreferencesKey("business_type")
        val SYNC_MEMBER_PHOTOS = booleanPreferencesKey("sync_member_photos")
        val DEVICE_TAG = stringPreferencesKey("device_tag")
        val QUICK_START_COMPLETED_IDS = stringSetPreferencesKey("quick_start_completed_ids")
        val QUICK_START_COLLAPSED = booleanPreferencesKey("quick_start_collapsed")
        val LAST_CLOUD_SYNC_AT = longPreferencesKey("last_cloud_sync_at")

        // Profile
        val GYM_NAME = stringPreferencesKey("gym_name")
        val GYM_ADDRESS = stringPreferencesKey("gym_address")
        val GYM_PHONE = stringPreferencesKey("gym_phone")
        val GYM_GST = stringPreferencesKey("gym_gst")
        val DRUG_LICENCE_NO = stringPreferencesKey("drug_licence_no")
        val GYM_HOURS = stringPreferencesKey("gym_hours")
        val GYM_LOGO_PATH = stringPreferencesKey("gym_logo_path")

        // Payment
        val UPI_ID = stringPreferencesKey("upi_id")
        val QR_IMAGE_PATH = stringPreferencesKey("qr_image_path")
        val DEFAULT_PAY_MODE = stringPreferencesKey("default_pay_mode")
        val CURRENCY_SYMBOL = stringPreferencesKey("currency_symbol")
        val COUNTRY_CODE = stringPreferencesKey("country_code")
        val RECEIPT_FOOTER = stringPreferencesKey("receipt_footer")
        val RECEIPT_PREFIX = stringPreferencesKey("receipt_prefix")
        val GST_ENABLED = booleanPreferencesKey("gst_enabled")
        val GST_PERCENT = doublePreferencesKey("gst_percent")
        val NEXT_RECEIPT_SEQ = intPreferencesKey("next_receipt_seq")
        val NEXT_MEMBER_SEQ = intPreferencesKey("next_member_seq")

        // Reminders (per-device)
        val NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
        val SUMMARY_HOUR = intPreferencesKey("summary_hour")
        val SUMMARY_MINUTE = intPreferencesKey("summary_minute")
        val REMINDER_DAYS_BEFORE = intPreferencesKey("reminder_days_before")
        val REPEAT_OVERDUE_DAYS = intPreferencesKey("repeat_overdue_days")
        val BIRTHDAY_NOTIF = booleanPreferencesKey("birthday_notif")
        val QUIET_HOURS_ENABLED = booleanPreferencesKey("quiet_hours_enabled")
        val QUIET_START_HOUR = intPreferencesKey("quiet_start_hour")
        val QUIET_END_HOUR = intPreferencesKey("quiet_end_hour")
        val WEEKLY_BACKUP_REMINDER = booleanPreferencesKey("weekly_backup_reminder")

        // Security (per-device)
        val PIN_ENABLED = booleanPreferencesKey("pin_enabled")
        val PIN_HASH = stringPreferencesKey("pin_hash")
        val STAFF_PIN_ENABLED = booleanPreferencesKey("staff_pin_enabled")
        val STAFF_PIN_HASH = stringPreferencesKey("staff_pin_hash")
        val BIOMETRIC_ENABLED = booleanPreferencesKey("biometric_enabled")
        val AUTO_LOCK_MINUTES = intPreferencesKey("auto_lock_minutes")
        val HIDE_AMOUNTS = booleanPreferencesKey("hide_amounts")

        // Feature toggles (ALL OFF BY DEFAULT)
        val FEAT_ATTENDANCE = booleanPreferencesKey("feat_attendance")
        val FEAT_FREEZE = booleanPreferencesKey("feat_freeze")
        val FEAT_RENEWAL = booleanPreferencesKey("feat_renewal")
        val FEAT_EXPENSES = booleanPreferencesKey("feat_expenses")
        val FEAT_TRAINERS = booleanPreferencesKey("feat_trainers")
        val FEAT_BATCHES = booleanPreferencesKey("feat_batches")
        val FEAT_ENQUIRIES = booleanPreferencesKey("feat_enquiries")
        val FEAT_MEASUREMENTS = booleanPreferencesKey("feat_measurements")
        val FEAT_BIRTHDAYS = booleanPreferencesKey("feat_birthdays")
        val FEAT_PRODUCTS = booleanPreferencesKey("feat_products")
        val FEAT_EXTRAS = booleanPreferencesKey("feat_extras")
        val FEAT_REFERRAL = booleanPreferencesKey("feat_referral")
        val FEAT_LATE_FEE = booleanPreferencesKey("feat_late_fee")

        // Module config
        val BLOCK_EXPIRED_CHECKIN = booleanPreferencesKey("block_expired_checkin")
        val LATE_FEE_PER_DAY = booleanPreferencesKey("late_fee_per_day")
        val LATE_FEE_AMOUNT = doublePreferencesKey("late_fee_amount")
        val REFERRAL_DISCOUNT = doublePreferencesKey("referral_discount")

        // Templates & Metadata
        val TEMPLATES_JSON = stringPreferencesKey("templates_json")
        val LAST_SAVED_TS = longPreferencesKey("last_saved_ts")
        val LAST_BACKUP_TS = longPreferencesKey("last_backup_ts")
        val SAMPLE_DATA_LOADED = booleanPreferencesKey("sample_data_loaded")

        // Cloud Auth & License Cache
        val ATTACHED_GYM_ID = stringPreferencesKey("attached_gym_id")
        val CACHED_EMAIL = stringPreferencesKey("cached_email")
        val CACHED_ROLE = stringPreferencesKey("cached_role")
        val CACHED_GYM_ID = stringPreferencesKey("cached_gym_id")
        val CACHED_GYM_NAME = stringPreferencesKey("cached_gym_name")
        val CACHED_GYM_STATUS = stringPreferencesKey("cached_gym_status")
        val CACHED_BUSINESS_TYPE = stringPreferencesKey("cached_business_type")
        val CACHED_PAID_UNTIL = longPreferencesKey("cached_paid_until")
        val CACHED_PLAN = stringPreferencesKey("cached_plan")
        val CACHED_REFERRAL_CODE = stringPreferencesKey("cached_referral_code")
        val LAST_LICENSE_CHECK_MS = longPreferencesKey("last_license_check_ms")
        val SUPPORT_WHATSAPP = stringPreferencesKey("support_whatsapp")
        val CACHED_AUTO_APPROVE = booleanPreferencesKey("cached_auto_approve")

        // In-app update notice tracking (per-device)
        val LAST_UPDATE_CHECK_MS = longPreferencesKey("last_update_check_ms")
        val UPDATE_DISMISSED_AT_MS = longPreferencesKey("update_dismissed_at_ms")
    }

    val settingsFlow: Flow<AppSettings> = context.gymDataStore.data.map { prefs ->
        val resolvedBusinessType = prefs[Keys.BUSINESS_TYPE]?.takeIf { it.isNotBlank() }
            ?: prefs[Keys.CACHED_BUSINESS_TYPE]?.takeIf { it.isNotBlank() }
        val templates = prefs[Keys.TEMPLATES_JSON]?.let { raw ->
            runCatching { json.decodeFromString<MessageTemplates>(raw) }.getOrNull()
        } ?: BusinessType.fromKeyOrNull(resolvedBusinessType)?.let { MessageTemplates.defaultFor(it) }
            ?: MessageTemplates.default()

        AppSettings(
            setupCompleted = prefs[Keys.SETUP_COMPLETED] ?: false,
            notificationPromptShown = prefs[Keys.NOTIF_PROMPT_SHOWN] ?: false,
            language = AppLanguage.fromCode(prefs[Keys.LANGUAGE]),
            themeMode = ThemeMode.fromKey(prefs[Keys.THEME_MODE]),
            accentPreset = AccentColorPreset.fromKey(prefs[Keys.ACCENT_PRESET]),
            textSize = TextSizePreset.fromKey(prefs[Keys.TEXT_SIZE]),
            businessType = resolvedBusinessType,
            syncMemberPhotos = prefs[Keys.SYNC_MEMBER_PHOTOS] ?: true,
            deviceTag = prefs[Keys.DEVICE_TAG].orEmpty(),
            quickStartCompletedIds = prefs[Keys.QUICK_START_COMPLETED_IDS] ?: emptySet(),
            profile = GymProfile(
                name = prefs[Keys.GYM_NAME] ?: WhiteLabelConfig.DEFAULT_APP_NAME,
                address = prefs[Keys.GYM_ADDRESS] ?: "",
                phone = prefs[Keys.GYM_PHONE] ?: "",
                gstNumber = prefs[Keys.GYM_GST] ?: "",
                drugLicenceNo = prefs[Keys.DRUG_LICENCE_NO] ?: "",
                openingHours = prefs[Keys.GYM_HOURS] ?: "",
                logoPath = prefs[Keys.GYM_LOGO_PATH]
            ),
            payment = PaymentSettings(
                upiId = prefs[Keys.UPI_ID] ?: "",
                qrImagePath = prefs[Keys.QR_IMAGE_PATH],
                defaultMode = prefs[Keys.DEFAULT_PAY_MODE] ?: "UPI",
                currencySymbol = prefs[Keys.CURRENCY_SYMBOL] ?: WhiteLabelConfig.DEFAULT_CURRENCY_SYMBOL,
                defaultCountryCode = prefs[Keys.COUNTRY_CODE] ?: WhiteLabelConfig.DEFAULT_COUNTRY_CODE,
                receiptFooter = prefs[Keys.RECEIPT_FOOTER] ?: "",
                receiptPrefix = prefs[Keys.RECEIPT_PREFIX] ?: WhiteLabelConfig.DEFAULT_RECEIPT_PREFIX,
                gstEnabled = prefs[Keys.GST_ENABLED] ?: false,
                gstPercent = prefs[Keys.GST_PERCENT] ?: 18.0,
                nextReceiptSeq = prefs[Keys.NEXT_RECEIPT_SEQ] ?: 1,
                nextMemberSeq = prefs[Keys.NEXT_MEMBER_SEQ] ?: 1
            ),
            reminder = ReminderSettings(
                notificationsEnabled = prefs[Keys.NOTIFICATIONS_ENABLED] ?: true,
                dailySummaryHour = prefs[Keys.SUMMARY_HOUR] ?: 9,
                dailySummaryMinute = prefs[Keys.SUMMARY_MINUTE] ?: 0,
                reminderDaysBeforeDue = prefs[Keys.REMINDER_DAYS_BEFORE] ?: 3,
                repeatOverdueEveryDays = prefs[Keys.REPEAT_OVERDUE_DAYS] ?: 2,
                birthdayNotifEnabled = prefs[Keys.BIRTHDAY_NOTIF] ?: true,
                quietHoursEnabled = prefs[Keys.QUIET_HOURS_ENABLED] ?: false,
                quietStartHour = prefs[Keys.QUIET_START_HOUR] ?: 22,
                quietEndHour = prefs[Keys.QUIET_END_HOUR] ?: 7,
                weeklyBackupReminderEnabled = prefs[Keys.WEEKLY_BACKUP_REMINDER] ?: true
            ),
            security = SecuritySettings(
                pinEnabled = prefs[Keys.PIN_ENABLED] ?: false,
                pinHash = prefs[Keys.PIN_HASH] ?: "",
                staffPinEnabled = prefs[Keys.STAFF_PIN_ENABLED] ?: false,
                staffPinHash = prefs[Keys.STAFF_PIN_HASH] ?: "",
                biometricEnabled = prefs[Keys.BIOMETRIC_ENABLED] ?: false,
                autoLockMinutes = prefs[Keys.AUTO_LOCK_MINUTES] ?: 1,
                hideAmounts = prefs[Keys.HIDE_AMOUNTS] ?: false
            ),
            features = FeatureToggles(
                attendance = prefs[Keys.FEAT_ATTENDANCE] ?: false,
                freeze = prefs[Keys.FEAT_FREEZE] ?: false,
                renewal = prefs[Keys.FEAT_RENEWAL] ?: false,
                expenses = prefs[Keys.FEAT_EXPENSES] ?: false,
                trainers = prefs[Keys.FEAT_TRAINERS] ?: false,
                batches = prefs[Keys.FEAT_BATCHES] ?: false,
                enquiries = prefs[Keys.FEAT_ENQUIRIES] ?: false,
                measurements = prefs[Keys.FEAT_MEASUREMENTS] ?: false,
                birthdays = prefs[Keys.FEAT_BIRTHDAYS] ?: false,
                products = prefs[Keys.FEAT_PRODUCTS] ?: false,
                extras = prefs[Keys.FEAT_EXTRAS] ?: false,
                referral = prefs[Keys.FEAT_REFERRAL] ?: false,
                lateFee = prefs[Keys.FEAT_LATE_FEE] ?: false
            ),
            moduleConfig = ModuleConfigSettings(
                blockExpiredCheckIn = prefs[Keys.BLOCK_EXPIRED_CHECKIN] ?: false,
                lateFeePerDay = prefs[Keys.LATE_FEE_PER_DAY] ?: false,
                lateFeeAmount = prefs[Keys.LATE_FEE_AMOUNT] ?: 50.0,
                referralDiscountAmount = prefs[Keys.REFERRAL_DISCOUNT] ?: 100.0
            ),
            templates = templates,
            lastSavedTimestamp = prefs[Keys.LAST_SAVED_TS] ?: 0L,
            lastBackupTimestamp = prefs[Keys.LAST_BACKUP_TS] ?: 0L,
            sampleDataLoaded = prefs[Keys.SAMPLE_DATA_LOADED] ?: false
        )
    }

    val quickStartCollapsedFlow: Flow<Boolean> = context.gymDataStore.data.map { prefs ->
        prefs[Keys.QUICK_START_COLLAPSED] ?: false
    }

    val lastCloudSyncAtFlow: Flow<Long> = context.gymDataStore.data.map { prefs ->
        prefs[Keys.LAST_CLOUD_SYNC_AT] ?: 0L
    }

    val cloudSessionFlow: Flow<CloudSessionCache> = context.gymDataStore.data.map { prefs ->
        CloudSessionCache(
            attachedGymId = prefs[Keys.ATTACHED_GYM_ID],
            cachedEmail = prefs[Keys.CACHED_EMAIL] ?: "",
            cachedRole = prefs[Keys.CACHED_ROLE] ?: "",
            cachedGymId = prefs[Keys.CACHED_GYM_ID] ?: "",
            cachedGymName = prefs[Keys.CACHED_GYM_NAME] ?: "",
            cachedGymStatus = prefs[Keys.CACHED_GYM_STATUS] ?: "",
            cachedBusinessType = prefs[Keys.CACHED_BUSINESS_TYPE] ?: "",
            cachedPaidUntilMillis = prefs[Keys.CACHED_PAID_UNTIL] ?: 0L,
            cachedPlan = prefs[Keys.CACHED_PLAN] ?: "",
            cachedReferralCode = prefs[Keys.CACHED_REFERRAL_CODE] ?: "",
            lastLicenseCheckMillis = prefs[Keys.LAST_LICENSE_CHECK_MS] ?: 0L,
            supportWhatsApp = prefs[Keys.SUPPORT_WHATSAPP] ?: "",
            cachedAutoApprove = prefs[Keys.CACHED_AUTO_APPROVE] ?: true
        )
    }

    val activeBusinessIdFlow: Flow<String> = context.gymDataStore.data.map { prefs ->
        prefs[Keys.ATTACHED_GYM_ID]?.takeIf { it.isNotBlank() }
            ?: prefs[Keys.CACHED_GYM_ID]?.takeIf { it.isNotBlank() }
            ?: ""
    }

    suspend fun getActiveBusinessId(): String = activeBusinessIdFlow.first()

    suspend fun getCloudSessionSnapshot(): CloudSessionCache = cloudSessionFlow.first()

    suspend fun saveCloudSession(session: CloudSessionCache) {
        context.gymDataStore.edit { prefs ->
            if (session.attachedGymId != null) {
                prefs[Keys.ATTACHED_GYM_ID] = session.attachedGymId
            } else {
                prefs.remove(Keys.ATTACHED_GYM_ID)
            }
            prefs[Keys.CACHED_EMAIL] = session.cachedEmail
            prefs[Keys.CACHED_ROLE] = session.cachedRole
            prefs[Keys.CACHED_GYM_ID] = session.cachedGymId
            prefs[Keys.CACHED_GYM_NAME] = session.cachedGymName
            prefs[Keys.CACHED_GYM_STATUS] = session.cachedGymStatus
            prefs[Keys.CACHED_BUSINESS_TYPE] = session.cachedBusinessType
            if (session.cachedBusinessType.isNotBlank()) {
                prefs[Keys.BUSINESS_TYPE] = session.cachedBusinessType
            }
            prefs[Keys.CACHED_PAID_UNTIL] = session.cachedPaidUntilMillis
            prefs[Keys.CACHED_PLAN] = session.cachedPlan
            prefs[Keys.CACHED_REFERRAL_CODE] = session.cachedReferralCode
            prefs[Keys.LAST_LICENSE_CHECK_MS] = session.lastLicenseCheckMillis
            prefs[Keys.SUPPORT_WHATSAPP] = session.supportWhatsApp
            prefs[Keys.CACHED_AUTO_APPROVE] = session.cachedAutoApprove
        }
    }

    suspend fun setAttachedGymId(gymId: String?) {
        context.gymDataStore.edit { prefs ->
            if (gymId.isNullOrBlank()) {
                prefs.remove(Keys.ATTACHED_GYM_ID)
            } else {
                prefs[Keys.ATTACHED_GYM_ID] = gymId
            }
        }
    }

    suspend fun updateSupportWhatsApp(phone: String) {
        context.gymDataStore.edit { prefs ->
            prefs[Keys.SUPPORT_WHATSAPP] = phone
        }
    }

    suspend fun setAutoApproveCache(enabled: Boolean) {
        context.gymDataStore.edit { prefs ->
            prefs[Keys.CACHED_AUTO_APPROVE] = enabled
        }
    }

    suspend fun getLastUpdateCheckMillis(): Long =
        context.gymDataStore.data.first()[Keys.LAST_UPDATE_CHECK_MS] ?: 0L

    suspend fun setLastUpdateCheckMillis(ts: Long) {
        context.gymDataStore.edit { prefs ->
            prefs[Keys.LAST_UPDATE_CHECK_MS] = ts
        }
    }

    suspend fun getUpdateDismissedAtMillis(): Long =
        context.gymDataStore.data.first()[Keys.UPDATE_DISMISSED_AT_MS] ?: 0L

    suspend fun setUpdateDismissedAtMillis(ts: Long) {
        context.gymDataStore.edit { prefs ->
            prefs[Keys.UPDATE_DISMISSED_AT_MS] = ts
        }
    }

    suspend fun clearAuthSessionOnlyKeepLocalData() {
        context.gymDataStore.edit { prefs ->
            prefs.remove(Keys.CACHED_EMAIL)
            prefs.remove(Keys.CACHED_ROLE)
            prefs.remove(Keys.CACHED_GYM_ID)
            prefs.remove(Keys.CACHED_GYM_NAME)
            prefs.remove(Keys.CACHED_GYM_STATUS)
            prefs.remove(Keys.CACHED_PAID_UNTIL)
            prefs.remove(Keys.CACHED_PLAN)
            prefs.remove(Keys.CACHED_REFERRAL_CODE)
            prefs.remove(Keys.LAST_LICENSE_CHECK_MS)
        }
    }

    suspend fun getSnapshot(): AppSettings = settingsFlow.first()

    suspend fun ensureDeviceTag(): String {
        var tag = ""
        context.gymDataStore.edit { prefs ->
            val existing = prefs[Keys.DEVICE_TAG].orEmpty()
            if (existing.length == 2) {
                tag = existing
            } else {
                tag = generateDeviceTag()
                prefs[Keys.DEVICE_TAG] = tag
            }
        }
        return tag
    }

    private fun generateDeviceTag(): String {
        val alphabet = "23456789ABCDEFGHJKLMNPQRSTUVWXYZ"
        return "${alphabet.random()}${alphabet.random()}"
    }

    suspend fun setSyncMemberPhotos(enabled: Boolean) {
        context.gymDataStore.edit { it[Keys.SYNC_MEMBER_PHOTOS] = enabled }
    }

    suspend fun setBusinessType(type: String?) {
        val clean = type?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }
        context.gymDataStore.edit {
            if (clean != null) {
                it[Keys.BUSINESS_TYPE] = clean
                it[Keys.CACHED_BUSINESS_TYPE] = clean
            } else {
                it.remove(Keys.BUSINESS_TYPE)
                it.remove(Keys.CACHED_BUSINESS_TYPE)
            }
        }
    }

    suspend fun markQuickStartCompleted(itemId: String, done: Boolean) {
        context.gymDataStore.edit { prefs ->
            val current = prefs[Keys.QUICK_START_COMPLETED_IDS] ?: emptySet()
            prefs[Keys.QUICK_START_COMPLETED_IDS] = if (done) current + itemId else current - itemId
        }
    }

    suspend fun setQuickStartCollapsed(collapsed: Boolean) {
        context.gymDataStore.edit { it[Keys.QUICK_START_COLLAPSED] = collapsed }
    }

    suspend fun markCloudSyncCompleted(ts: Long = System.currentTimeMillis()) {
        context.gymDataStore.edit { it[Keys.LAST_CLOUD_SYNC_AT] = ts }
    }

    suspend fun setSetupCompleted(completed: Boolean) {
        context.gymDataStore.edit { it[Keys.SETUP_COMPLETED] = completed }
        onGymSettingsMutated?.invoke()
    }

    suspend fun setNotificationPromptShown(shown: Boolean) {
        context.gymDataStore.edit { it[Keys.NOTIF_PROMPT_SHOWN] = shown }
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.gymDataStore.edit { it[Keys.LANGUAGE] = language.code }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.gymDataStore.edit { it[Keys.THEME_MODE] = mode.key }
    }

    suspend fun setAccentPreset(preset: AccentColorPreset) {
        context.gymDataStore.edit { it[Keys.ACCENT_PRESET] = preset.key }
    }

    suspend fun setTextSize(preset: TextSizePreset) {
        context.gymDataStore.edit { it[Keys.TEXT_SIZE] = preset.key }
    }

    suspend fun updateProfile(profile: GymProfile, notifyCloudSync: Boolean = true) {
        context.gymDataStore.edit { prefs ->
            prefs[Keys.GYM_NAME] = profile.name
            prefs[Keys.GYM_ADDRESS] = profile.address
            prefs[Keys.GYM_PHONE] = profile.phone
            prefs[Keys.GYM_GST] = profile.gstNumber
            prefs[Keys.DRUG_LICENCE_NO] = profile.drugLicenceNo
            prefs[Keys.GYM_HOURS] = profile.openingHours
            if (profile.logoPath != null) {
                prefs[Keys.GYM_LOGO_PATH] = profile.logoPath
            } else {
                prefs.remove(Keys.GYM_LOGO_PATH)
            }
            prefs[Keys.LAST_SAVED_TS] = System.currentTimeMillis()
        }
        if (notifyCloudSync) onGymSettingsMutated?.invoke()
    }

    suspend fun updatePaymentSettings(payment: PaymentSettings, notifyCloudSync: Boolean = true) {
        context.gymDataStore.edit { prefs ->
            prefs[Keys.UPI_ID] = payment.upiId
            if (payment.qrImagePath != null) {
                prefs[Keys.QR_IMAGE_PATH] = payment.qrImagePath
            } else {
                prefs.remove(Keys.QR_IMAGE_PATH)
            }
            prefs[Keys.DEFAULT_PAY_MODE] = payment.defaultMode
            prefs[Keys.CURRENCY_SYMBOL] = payment.currencySymbol
            prefs[Keys.COUNTRY_CODE] = payment.defaultCountryCode
            prefs[Keys.RECEIPT_FOOTER] = payment.receiptFooter
            prefs[Keys.RECEIPT_PREFIX] = payment.receiptPrefix
            prefs[Keys.GST_ENABLED] = payment.gstEnabled
            prefs[Keys.GST_PERCENT] = payment.gstPercent
            prefs[Keys.NEXT_RECEIPT_SEQ] = payment.nextReceiptSeq
            prefs[Keys.NEXT_MEMBER_SEQ] = payment.nextMemberSeq
            prefs[Keys.LAST_SAVED_TS] = System.currentTimeMillis()
        }
        if (notifyCloudSync) onGymSettingsMutated?.invoke()
    }

    suspend fun consumeNextReceiptNumber(): String {
        var formatted = ""
        context.gymDataStore.edit { prefs ->
            val seq = prefs[Keys.NEXT_RECEIPT_SEQ] ?: 1
            val prefix = prefs[Keys.RECEIPT_PREFIX] ?: WhiteLabelConfig.DEFAULT_RECEIPT_PREFIX
            val tag = prefs[Keys.DEVICE_TAG]?.takeIf { it.length == 2 } ?: generateDeviceTag().also {
                prefs[Keys.DEVICE_TAG] = it
            }
            formatted = "$prefix$tag-${seq.toString().padStart(4, '0')}"
            prefs[Keys.NEXT_RECEIPT_SEQ] = seq + 1
            prefs[Keys.LAST_SAVED_TS] = System.currentTimeMillis()
        }
        return formatted
    }

    suspend fun consumeNextMemberCode(): String {
        var formatted = ""
        context.gymDataStore.edit { prefs ->
            val seq = prefs[Keys.NEXT_MEMBER_SEQ] ?: 1
            val tag = prefs[Keys.DEVICE_TAG]?.takeIf { it.length == 2 } ?: generateDeviceTag().also {
                prefs[Keys.DEVICE_TAG] = it
            }
            formatted = "${WhiteLabelConfig.DEFAULT_MEMBER_CODE_PREFIX}$tag-${seq.toString().padStart(4, '0')}"
            prefs[Keys.NEXT_MEMBER_SEQ] = seq + 1
            prefs[Keys.LAST_SAVED_TS] = System.currentTimeMillis()
        }
        return formatted
    }

    suspend fun updateReminderSettings(reminder: ReminderSettings) {
        context.gymDataStore.edit { prefs ->
            prefs[Keys.NOTIFICATIONS_ENABLED] = reminder.notificationsEnabled
            prefs[Keys.SUMMARY_HOUR] = reminder.dailySummaryHour
            prefs[Keys.SUMMARY_MINUTE] = reminder.dailySummaryMinute
            prefs[Keys.REMINDER_DAYS_BEFORE] = reminder.reminderDaysBeforeDue
            prefs[Keys.REPEAT_OVERDUE_DAYS] = reminder.repeatOverdueEveryDays
            prefs[Keys.BIRTHDAY_NOTIF] = reminder.birthdayNotifEnabled
            prefs[Keys.QUIET_HOURS_ENABLED] = reminder.quietHoursEnabled
            prefs[Keys.QUIET_START_HOUR] = reminder.quietStartHour
            prefs[Keys.QUIET_END_HOUR] = reminder.quietEndHour
            prefs[Keys.WEEKLY_BACKUP_REMINDER] = reminder.weeklyBackupReminderEnabled
        }
    }

    suspend fun updateSecuritySettings(security: SecuritySettings) {
        context.gymDataStore.edit { prefs ->
            prefs[Keys.PIN_ENABLED] = security.pinEnabled
            prefs[Keys.PIN_HASH] = security.pinHash
            prefs[Keys.STAFF_PIN_ENABLED] = security.staffPinEnabled
            prefs[Keys.STAFF_PIN_HASH] = security.staffPinHash
            prefs[Keys.BIOMETRIC_ENABLED] = security.biometricEnabled
            prefs[Keys.AUTO_LOCK_MINUTES] = security.autoLockMinutes
            prefs[Keys.HIDE_AMOUNTS] = security.hideAmounts
        }
    }

    suspend fun toggleHideAmounts() {
        context.gymDataStore.edit { prefs ->
            val current = prefs[Keys.HIDE_AMOUNTS] ?: false
            prefs[Keys.HIDE_AMOUNTS] = !current
        }
    }

    suspend fun setFeatureToggle(module: OptionalModule, enabled: Boolean, notifyCloudSync: Boolean = true) {
        context.gymDataStore.edit { prefs ->
            when (module) {
                OptionalModule.ATTENDANCE -> prefs[Keys.FEAT_ATTENDANCE] = enabled
                OptionalModule.FREEZE -> prefs[Keys.FEAT_FREEZE] = enabled
                OptionalModule.RENEWAL -> prefs[Keys.FEAT_RENEWAL] = enabled
                OptionalModule.EXPENSES -> prefs[Keys.FEAT_EXPENSES] = enabled
                OptionalModule.TRAINERS -> prefs[Keys.FEAT_TRAINERS] = enabled
                OptionalModule.BATCHES -> prefs[Keys.FEAT_BATCHES] = enabled
                OptionalModule.ENQUIRIES -> prefs[Keys.FEAT_ENQUIRIES] = enabled
                OptionalModule.MEASUREMENTS -> prefs[Keys.FEAT_MEASUREMENTS] = enabled
                OptionalModule.BIRTHDAYS -> prefs[Keys.FEAT_BIRTHDAYS] = enabled
                OptionalModule.PRODUCTS -> prefs[Keys.FEAT_PRODUCTS] = enabled
                OptionalModule.EXTRAS -> prefs[Keys.FEAT_EXTRAS] = enabled
                OptionalModule.REFERRAL -> prefs[Keys.FEAT_REFERRAL] = enabled
                OptionalModule.LATE_FEE -> prefs[Keys.FEAT_LATE_FEE] = enabled
            }
        }
        if (notifyCloudSync) onGymSettingsMutated?.invoke()
    }

    suspend fun updateModuleConfig(config: ModuleConfigSettings, notifyCloudSync: Boolean = true) {
        context.gymDataStore.edit { prefs ->
            prefs[Keys.BLOCK_EXPIRED_CHECKIN] = config.blockExpiredCheckIn
            prefs[Keys.LATE_FEE_PER_DAY] = config.lateFeePerDay
            prefs[Keys.LATE_FEE_AMOUNT] = config.lateFeeAmount
            prefs[Keys.REFERRAL_DISCOUNT] = config.referralDiscountAmount
        }
        if (notifyCloudSync) onGymSettingsMutated?.invoke()
    }

    suspend fun updateTemplates(templates: MessageTemplates, notifyCloudSync: Boolean = true) {
        context.gymDataStore.edit { prefs ->
            prefs[Keys.TEMPLATES_JSON] = json.encodeToString(templates)
        }
        if (notifyCloudSync) onGymSettingsMutated?.invoke()
    }

    suspend fun applyRemoteSyncedSettings(
        profile: GymProfile,
        payment: PaymentSettings,
        features: FeatureToggles,
        moduleConfig: ModuleConfigSettings,
        templates: MessageTemplates,
        setupCompleted: Boolean
    ) {
        context.gymDataStore.edit { prefs ->
            prefs[Keys.SETUP_COMPLETED] = setupCompleted
            prefs[Keys.GYM_NAME] = profile.name
            prefs[Keys.GYM_ADDRESS] = profile.address
            prefs[Keys.GYM_PHONE] = profile.phone
            prefs[Keys.GYM_GST] = profile.gstNumber
            prefs[Keys.DRUG_LICENCE_NO] = profile.drugLicenceNo
            prefs[Keys.GYM_HOURS] = profile.openingHours
            prefs[Keys.UPI_ID] = payment.upiId
            prefs[Keys.DEFAULT_PAY_MODE] = payment.defaultMode
            prefs[Keys.CURRENCY_SYMBOL] = payment.currencySymbol
            prefs[Keys.COUNTRY_CODE] = payment.defaultCountryCode
            prefs[Keys.RECEIPT_FOOTER] = payment.receiptFooter
            prefs[Keys.RECEIPT_PREFIX] = payment.receiptPrefix
            prefs[Keys.GST_ENABLED] = payment.gstEnabled
            prefs[Keys.GST_PERCENT] = payment.gstPercent
            prefs[Keys.FEAT_ATTENDANCE] = features.attendance
            prefs[Keys.FEAT_FREEZE] = features.freeze
            prefs[Keys.FEAT_RENEWAL] = features.renewal
            prefs[Keys.FEAT_EXPENSES] = features.expenses
            prefs[Keys.FEAT_TRAINERS] = features.trainers
            prefs[Keys.FEAT_BATCHES] = features.batches
            prefs[Keys.FEAT_ENQUIRIES] = features.enquiries
            prefs[Keys.FEAT_MEASUREMENTS] = features.measurements
            prefs[Keys.FEAT_BIRTHDAYS] = features.birthdays
            prefs[Keys.FEAT_PRODUCTS] = features.products
            prefs[Keys.FEAT_EXTRAS] = features.extras
            prefs[Keys.FEAT_REFERRAL] = features.referral
            prefs[Keys.FEAT_LATE_FEE] = features.lateFee
            prefs[Keys.BLOCK_EXPIRED_CHECKIN] = moduleConfig.blockExpiredCheckIn
            prefs[Keys.LATE_FEE_PER_DAY] = moduleConfig.lateFeePerDay
            prefs[Keys.LATE_FEE_AMOUNT] = moduleConfig.lateFeeAmount
            prefs[Keys.REFERRAL_DISCOUNT] = moduleConfig.referralDiscountAmount
            prefs[Keys.TEMPLATES_JSON] = json.encodeToString(templates)
            prefs[Keys.LAST_SAVED_TS] = System.currentTimeMillis()
        }
    }

    suspend fun markDataSaved() {
        context.gymDataStore.edit { it[Keys.LAST_SAVED_TS] = System.currentTimeMillis() }
    }

    suspend fun markBackupCompleted() {
        context.gymDataStore.edit { it[Keys.LAST_BACKUP_TS] = System.currentTimeMillis() }
    }

    suspend fun setSampleDataLoaded(loaded: Boolean) {
        context.gymDataStore.edit { it[Keys.SAMPLE_DATA_LOADED] = loaded }
    }

    suspend fun restoreFromSettings(settings: AppSettings) {
        context.gymDataStore.edit { prefs ->
            prefs[Keys.SETUP_COMPLETED] = settings.setupCompleted
            prefs[Keys.LANGUAGE] = settings.language.code
            prefs[Keys.THEME_MODE] = settings.themeMode.key
            prefs[Keys.ACCENT_PRESET] = settings.accentPreset.key
            prefs[Keys.TEXT_SIZE] = settings.textSize.key
            val bt = settings.businessType?.trim()?.takeIf { it.isNotEmpty() }
            if (bt != null) {
                prefs[Keys.BUSINESS_TYPE] = bt
            }
            prefs[Keys.SYNC_MEMBER_PHOTOS] = settings.syncMemberPhotos
            prefs[Keys.QUICK_START_COMPLETED_IDS] = settings.quickStartCompletedIds
            prefs[Keys.GYM_NAME] = settings.profile.name
            prefs[Keys.GYM_ADDRESS] = settings.profile.address
            prefs[Keys.GYM_PHONE] = settings.profile.phone
            prefs[Keys.GYM_GST] = settings.profile.gstNumber
            prefs[Keys.DRUG_LICENCE_NO] = settings.profile.drugLicenceNo
            prefs[Keys.GYM_HOURS] = settings.profile.openingHours
            if (settings.profile.logoPath != null) prefs[Keys.GYM_LOGO_PATH] = settings.profile.logoPath else prefs.remove(Keys.GYM_LOGO_PATH)
            prefs[Keys.UPI_ID] = settings.payment.upiId
            if (settings.payment.qrImagePath != null) prefs[Keys.QR_IMAGE_PATH] = settings.payment.qrImagePath else prefs.remove(Keys.QR_IMAGE_PATH)
            prefs[Keys.DEFAULT_PAY_MODE] = settings.payment.defaultMode
            prefs[Keys.CURRENCY_SYMBOL] = settings.payment.currencySymbol
            prefs[Keys.COUNTRY_CODE] = settings.payment.defaultCountryCode
            prefs[Keys.RECEIPT_FOOTER] = settings.payment.receiptFooter
            prefs[Keys.RECEIPT_PREFIX] = settings.payment.receiptPrefix
            prefs[Keys.GST_ENABLED] = settings.payment.gstEnabled
            prefs[Keys.GST_PERCENT] = settings.payment.gstPercent
            prefs[Keys.NEXT_RECEIPT_SEQ] = settings.payment.nextReceiptSeq
            prefs[Keys.NEXT_MEMBER_SEQ] = settings.payment.nextMemberSeq
            prefs[Keys.NOTIFICATIONS_ENABLED] = settings.reminder.notificationsEnabled
            prefs[Keys.SUMMARY_HOUR] = settings.reminder.dailySummaryHour
            prefs[Keys.SUMMARY_MINUTE] = settings.reminder.dailySummaryMinute
            prefs[Keys.REMINDER_DAYS_BEFORE] = settings.reminder.reminderDaysBeforeDue
            prefs[Keys.REPEAT_OVERDUE_DAYS] = settings.reminder.repeatOverdueEveryDays
            prefs[Keys.BIRTHDAY_NOTIF] = settings.reminder.birthdayNotifEnabled
            prefs[Keys.QUIET_HOURS_ENABLED] = settings.reminder.quietHoursEnabled
            prefs[Keys.QUIET_START_HOUR] = settings.reminder.quietStartHour
            prefs[Keys.QUIET_END_HOUR] = settings.reminder.quietEndHour
            prefs[Keys.WEEKLY_BACKUP_REMINDER] = settings.reminder.weeklyBackupReminderEnabled
            prefs[Keys.FEAT_ATTENDANCE] = settings.features.attendance
            prefs[Keys.FEAT_FREEZE] = settings.features.freeze
            prefs[Keys.FEAT_RENEWAL] = settings.features.renewal
            prefs[Keys.FEAT_EXPENSES] = settings.features.expenses
            prefs[Keys.FEAT_TRAINERS] = settings.features.trainers
            prefs[Keys.FEAT_BATCHES] = settings.features.batches
            prefs[Keys.FEAT_ENQUIRIES] = settings.features.enquiries
            prefs[Keys.FEAT_MEASUREMENTS] = settings.features.measurements
            prefs[Keys.FEAT_BIRTHDAYS] = settings.features.birthdays
            prefs[Keys.FEAT_PRODUCTS] = settings.features.products
            prefs[Keys.FEAT_EXTRAS] = settings.features.extras
            prefs[Keys.FEAT_REFERRAL] = settings.features.referral
            prefs[Keys.FEAT_LATE_FEE] = settings.features.lateFee
            prefs[Keys.BLOCK_EXPIRED_CHECKIN] = settings.moduleConfig.blockExpiredCheckIn
            prefs[Keys.LATE_FEE_PER_DAY] = settings.moduleConfig.lateFeePerDay
            prefs[Keys.LATE_FEE_AMOUNT] = settings.moduleConfig.lateFeeAmount
            prefs[Keys.REFERRAL_DISCOUNT] = settings.moduleConfig.referralDiscountAmount
            prefs[Keys.TEMPLATES_JSON] = json.encodeToString(settings.templates)
            prefs[Keys.LAST_SAVED_TS] = System.currentTimeMillis()
        }
    }

    suspend fun resetAllForClearData() {
        context.gymDataStore.edit { it.clear() }
    }

    suspend fun resetLocalDataOnlyForGymSwitch(newAttachedGymId: String, newBusinessType: String? = null) {
        context.gymDataStore.edit { prefs ->
            val email = prefs[Keys.CACHED_EMAIL]
            val role = prefs[Keys.CACHED_ROLE]
            val gymId = prefs[Keys.CACHED_GYM_ID]
            val gymName = prefs[Keys.CACHED_GYM_NAME]
            val gymStatus = prefs[Keys.CACHED_GYM_STATUS]
            val bizType = newBusinessType ?: prefs[Keys.CACHED_BUSINESS_TYPE]
            val paidUntil = prefs[Keys.CACHED_PAID_UNTIL]
            val plan = prefs[Keys.CACHED_PLAN]
            val refCode = prefs[Keys.CACHED_REFERRAL_CODE]
            val lastCheck = prefs[Keys.LAST_LICENSE_CHECK_MS]
            val supportWa = prefs[Keys.SUPPORT_WHATSAPP]
            val autoApprove = prefs[Keys.CACHED_AUTO_APPROVE]
            val lang = prefs[Keys.LANGUAGE]
            val lastUpdateCheck = prefs[Keys.LAST_UPDATE_CHECK_MS]
            val updateDismissedAt = prefs[Keys.UPDATE_DISMISSED_AT_MS]
            prefs.clear()
            prefs[Keys.ATTACHED_GYM_ID] = newAttachedGymId
            prefs[Keys.DEVICE_TAG] = generateDeviceTag()
            if (lang != null) prefs[Keys.LANGUAGE] = lang
            if (email != null) prefs[Keys.CACHED_EMAIL] = email
            if (role != null) prefs[Keys.CACHED_ROLE] = role
            if (gymId != null) prefs[Keys.CACHED_GYM_ID] = gymId
            if (gymName != null) prefs[Keys.CACHED_GYM_NAME] = gymName
            if (gymStatus != null) prefs[Keys.CACHED_GYM_STATUS] = gymStatus
            if (bizType != null) {
                prefs[Keys.CACHED_BUSINESS_TYPE] = bizType
                prefs[Keys.BUSINESS_TYPE] = bizType
            }
            if (paidUntil != null) prefs[Keys.CACHED_PAID_UNTIL] = paidUntil
            if (plan != null) prefs[Keys.CACHED_PLAN] = plan
            if (refCode != null) prefs[Keys.CACHED_REFERRAL_CODE] = refCode
            if (lastCheck != null) prefs[Keys.LAST_LICENSE_CHECK_MS] = lastCheck
            if (supportWa != null) prefs[Keys.SUPPORT_WHATSAPP] = supportWa
            if (autoApprove != null) prefs[Keys.CACHED_AUTO_APPROVE] = autoApprove
            if (lastUpdateCheck != null) prefs[Keys.LAST_UPDATE_CHECK_MS] = lastUpdateCheck
            if (updateDismissedAt != null) prefs[Keys.UPDATE_DISMISSED_AT_MS] = updateDismissedAt
        }
    }
}
