package com.example.data.datastore

import com.example.core.config.AccentColorPreset
import com.example.core.config.WhiteLabelConfig
import com.example.core.util.AppLanguage
import com.example.ui.theme.TextSizePreset
import com.example.ui.theme.ThemeMode
import kotlinx.serialization.Serializable

@Serializable
data class FeatureToggles(
    val attendance: Boolean = false,
    val freeze: Boolean = false,
    val renewal: Boolean = false,
    val expenses: Boolean = false,
    val trainers: Boolean = false,
    val batches: Boolean = false,
    val enquiries: Boolean = false,
    val measurements: Boolean = false,
    val birthdays: Boolean = false,
    val products: Boolean = false,
    val extras: Boolean = false,
    val referral: Boolean = false,
    val lateFee: Boolean = false
) {
    fun isEnabled(module: OptionalModule): Boolean = when (module) {
        OptionalModule.ATTENDANCE -> attendance
        OptionalModule.FREEZE -> freeze
        OptionalModule.RENEWAL -> renewal
        OptionalModule.EXPENSES -> expenses
        OptionalModule.TRAINERS -> trainers
        OptionalModule.BATCHES -> batches
        OptionalModule.ENQUIRIES -> enquiries
        OptionalModule.MEASUREMENTS -> measurements
        OptionalModule.BIRTHDAYS -> birthdays
        OptionalModule.PRODUCTS -> products
        OptionalModule.EXTRAS -> extras
        OptionalModule.REFERRAL -> referral
        OptionalModule.LATE_FEE -> lateFee
    }
}

enum class OptionalModule(
    val key: String
) {
    ATTENDANCE("attendance"),
    FREEZE("freeze"),
    RENEWAL("renewal"),
    EXPENSES("expenses"),
    TRAINERS("trainers"),
    BATCHES("batches"),
    ENQUIRIES("enquiries"),
    MEASUREMENTS("measurements"),
    BIRTHDAYS("birthdays"),
    PRODUCTS("products"),
    EXTRAS("extras"),
    REFERRAL("referral"),
    LATE_FEE("late_fee")
}

@Serializable
data class GymProfile(
    val name: String = WhiteLabelConfig.DEFAULT_APP_NAME,
    val address: String = "",
    val phone: String = "",
    val gstNumber: String = "",
    val drugLicenceNo: String = "",
    val openingHours: String = "",
    val logoPath: String? = null
)

@Serializable
data class PaymentSettings(
    val upiId: String = "",
    val qrImagePath: String? = null,
    val defaultMode: String = "UPI",
    val currencySymbol: String = WhiteLabelConfig.DEFAULT_CURRENCY_SYMBOL,
    val defaultCountryCode: String = WhiteLabelConfig.DEFAULT_COUNTRY_CODE,
    val receiptFooter: String = "",
    val receiptPrefix: String = WhiteLabelConfig.DEFAULT_RECEIPT_PREFIX,
    val gstEnabled: Boolean = false,
    val gstPercent: Double = 18.0,
    val nextReceiptSeq: Int = 1,
    val nextMemberSeq: Int = 1
)

@Serializable
data class ReminderSettings(
    val notificationsEnabled: Boolean = true,
    val dailySummaryHour: Int = 9,
    val dailySummaryMinute: Int = 0,
    val reminderDaysBeforeDue: Int = 3,
    val repeatOverdueEveryDays: Int = 2,
    val birthdayNotifEnabled: Boolean = true,
    val quietHoursEnabled: Boolean = false,
    val quietStartHour: Int = 22,
    val quietEndHour: Int = 7,
    val weeklyBackupReminderEnabled: Boolean = true
)

@Serializable
data class SecuritySettings(
    val pinEnabled: Boolean = false,
    val pinHash: String = "",
    val staffPinEnabled: Boolean = false,
    val staffPinHash: String = "",
    val biometricEnabled: Boolean = false,
    val autoLockMinutes: Int = 1, // 0 = immediate, -1 = never
    val hideAmounts: Boolean = false
)

@Serializable
data class ModuleConfigSettings(
    val blockExpiredCheckIn: Boolean = false,
    val lateFeePerDay: Boolean = false,
    val lateFeeAmount: Double = 50.0,
    val referralDiscountAmount: Double = 100.0
)

@Serializable
data class AppSettings(
    val setupCompleted: Boolean = false,
    val notificationPromptShown: Boolean = false,
    val language: AppLanguage = AppLanguage.ENGLISH,
    val themeMode: ThemeMode = ThemeMode.LIGHT,
    val accentPreset: AccentColorPreset = AccentColorPreset.BLUE,
    val textSize: TextSizePreset = TextSizePreset.NORMAL,
    val businessType: String? = null,
    val syncMemberPhotos: Boolean = true,
    val deviceTag: String = "",
    val quickStartCompletedIds: Set<String> = emptySet(),
    val profile: GymProfile = GymProfile(),
    val payment: PaymentSettings = PaymentSettings(),
    val reminder: ReminderSettings = ReminderSettings(),
    val security: SecuritySettings = SecuritySettings(),
    val features: FeatureToggles = FeatureToggles(),
    val moduleConfig: ModuleConfigSettings = ModuleConfigSettings(),
    val templates: MessageTemplates = MessageTemplates.default(),
    val lastSavedTimestamp: Long = 0L,
    val lastBackupTimestamp: Long = 0L,
    val sampleDataLoaded: Boolean = false
)
