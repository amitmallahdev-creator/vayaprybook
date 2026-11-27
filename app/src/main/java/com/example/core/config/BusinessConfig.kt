package com.example.core.config

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.LocalPharmacy
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.ShoppingBasket
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.vector.ImageVector

data class QuickStartItem(
    val id: String,
    val titleEn: String,
    val titleHi: String,
    val destinationKey: String
)

data class BusinessVocabulary(
    val personSingularEn: String,
    val personSingularHi: String,
    val personPluralEn: String,
    val personPluralHi: String,
    val feeTermEn: String,
    val feeTermHi: String,
    val collectActionEn: String,
    val collectActionHi: String,
    val planTermEn: String,
    val planTermHi: String,
    val batchTermEn: String,
    val batchTermHi: String,
    val businessNameLabelEn: String,
    val businessNameLabelHi: String,
    val placeWordEn: String,
    val placeWordHi: String
) {
    fun personSingular(isHindi: Boolean): String = if (isHindi) personSingularHi else personSingularEn
    fun personPlural(isHindi: Boolean): String = if (isHindi) personPluralHi else personPluralEn
    fun feeTerm(isHindi: Boolean): String = if (isHindi) feeTermHi else feeTermEn
    fun collectAction(isHindi: Boolean): String = if (isHindi) collectActionHi else collectActionEn
    fun planTerm(isHindi: Boolean): String = if (isHindi) planTermHi else planTermEn
    fun batchTerm(isHindi: Boolean): String = if (isHindi) batchTermHi else batchTermEn
    fun businessNameLabel(isHindi: Boolean): String = if (isHindi) businessNameLabelHi else businessNameLabelEn
    fun placeWord(isHindi: Boolean): String = if (isHindi) placeWordHi else placeWordEn
}

data class BusinessProfile(
    val type: BusinessType,
    val businessId: String,
    val name: String,
    val vocabulary: BusinessVocabulary,
    val enabledModules: Set<String>
)

val LocalBusinessProfile = staticCompositionLocalOf<BusinessProfile?> { null }

enum class BusinessType(
    val key: String,
    val titleEn: String,
    val titleHi: String,
    val descEn: String,
    val descHi: String,
    val icon: ImageVector,
    val defaultReceiptPrefix: String,
    val defaultOpeningHours: String
) {
    GYM(
        key = "gym",
        titleEn = "Gym & Fitness",
        titleHi = "जिम और फिटनेस",
        descEn = "Members, plans, attendance & fee reminders",
        descHi = "मेंबर्स, प्लान, हाजिरी और फीस रिमाइंडर",
        icon = Icons.Filled.FitnessCenter,
        defaultReceiptPrefix = "GB-",
        defaultOpeningHours = "6:00 AM - 10:00 PM"
    ),
    TUITION(
        key = "tuition",
        titleEn = "Tuition / Coaching",
        titleHi = "ट्यूशन / कोचिंग",
        descEn = "Students, batches, monthly fees & receipts",
        descHi = "छात्र, बैच, मासिक फीस और रसीद",
        icon = Icons.Filled.School,
        defaultReceiptPrefix = "TC-",
        defaultOpeningHours = "7:00 AM - 8:00 PM"
    ),
    PHARMACY(
        key = "pharmacy",
        titleEn = "Medical / Pharmacy",
        titleHi = "मेडिकल / फार्मेसी",
        descEn = "Medicines, batch & expiry, GST bills & khata",
        descHi = "दवाइयाँ, बैच व एक्सपायरी, GST बिल और खाता",
        icon = Icons.Filled.LocalPharmacy,
        defaultReceiptPrefix = "RX-",
        defaultOpeningHours = "8:00 AM - 10:00 PM"
    ),
    GROCERY(
        key = "grocery",
        titleEn = "Kirana / Grocery",
        titleHi = "किराना / ग्रोसरी",
        descEn = "Items, stock & customer khata",
        descHi = "सामान, स्टॉक और ग्राहक खाता",
        icon = Icons.Filled.ShoppingBasket,
        defaultReceiptPrefix = "KR-",
        defaultOpeningHours = "7:00 AM - 10:00 PM"
    ),
    ELECTRONICS(
        key = "electronics",
        titleEn = "Mobile / Electronics",
        titleHi = "मोबाइल / इलेक्ट्रॉनिक्स",
        descEn = "Items, serial/warranty & customer khata",
        descHi = "आइटम, सीरियल/वारंटी और ग्राहक खाता",
        icon = Icons.Filled.Devices,
        defaultReceiptPrefix = "EL-",
        defaultOpeningHours = "10:00 AM - 9:00 PM"
    );

    val isShopBusiness: Boolean
        get() = this == PHARMACY || this == GROCERY || this == ELECTRONICS

    val requiresDrugLicence: Boolean
        get() = this == PHARMACY

    companion object {
        fun fromKeyOrNull(key: String?): BusinessType? {
            val normalized = key?.trim()?.lowercase()?.takeIf { it.isNotEmpty() } ?: return null
            return entries.firstOrNull { it.key == normalized }
        }

        /**
         * Explicitly restricted to decoding legacy pre-multi-business cloud GymDoc records
         * created before the businessType field existed. Never use as a general fallback.
         */
        fun legacyCloudDocFallback(key: String?): BusinessType =
            fromKeyOrNull(key) ?: GYM
    }
}

object BusinessConfig {
    fun vocabulary(type: BusinessType): BusinessVocabulary = when (type) {
        BusinessType.GYM -> BusinessVocabulary(
            personSingularEn = "Member",
            personSingularHi = "मेंबर",
            personPluralEn = "Members",
            personPluralHi = "मेंबर्स",
            feeTermEn = "Membership Fee",
            feeTermHi = "जिम फीस",
            collectActionEn = "Collect Fee",
            collectActionHi = "फीस जमा करें",
            planTermEn = "Membership Plan",
            planTermHi = "मेंबरशिप प्लान",
            batchTermEn = "Batch",
            batchTermHi = "बैच",
            businessNameLabelEn = "Gym Name",
            businessNameLabelHi = "जिम का नाम",
            placeWordEn = "gym",
            placeWordHi = "जिम"
        )
        BusinessType.TUITION -> BusinessVocabulary(
            personSingularEn = "Student",
            personSingularHi = "छात्र",
            personPluralEn = "Students",
            personPluralHi = "छात्र",
            feeTermEn = "Tuition Fee",
            feeTermHi = "ट्यूशन फीस",
            collectActionEn = "Collect Fee",
            collectActionHi = "फीस जमा करें",
            planTermEn = "Fee Plan",
            planTermHi = "फीस प्लान",
            batchTermEn = "Batch",
            batchTermHi = "बैच",
            businessNameLabelEn = "Coaching / Class Name",
            businessNameLabelHi = "कोचिंग / क्लास का नाम",
            placeWordEn = "coaching",
            placeWordHi = "कोचिंग"
        )
        BusinessType.PHARMACY -> BusinessVocabulary(
            personSingularEn = "Customer",
            personSingularHi = "ग्राहक",
            personPluralEn = "Customers",
            personPluralHi = "ग्राहक (खाता)",
            feeTermEn = "Bill Amount",
            feeTermHi = "बिल राशि",
            collectActionEn = "Record Payment",
            collectActionHi = "भुगतान दर्ज करें",
            planTermEn = "Category",
            planTermHi = "श्रेणी",
            batchTermEn = "Batch / Expiry",
            batchTermHi = "बैच / एक्सपायरी",
            businessNameLabelEn = "Pharmacy / Store Name",
            businessNameLabelHi = "मेडिकल स्टोर का नाम",
            placeWordEn = "pharmacy",
            placeWordHi = "मेडिकल स्टोर"
        )
        BusinessType.GROCERY -> BusinessVocabulary(
            personSingularEn = "Customer",
            personSingularHi = "ग्राहक",
            personPluralEn = "Customers",
            personPluralHi = "ग्राहक (खाता)",
            feeTermEn = "Bill Amount",
            feeTermHi = "बिल राशि",
            collectActionEn = "Record Payment",
            collectActionHi = "भुगतान दर्ज करें",
            planTermEn = "Category",
            planTermHi = "श्रेणी",
            batchTermEn = "Stock Lot",
            batchTermHi = "स्टॉक लॉट",
            businessNameLabelEn = "Shop / Store Name",
            businessNameLabelHi = "दुकान का नाम",
            placeWordEn = "shop",
            placeWordHi = "दुकान"
        )
        BusinessType.ELECTRONICS -> BusinessVocabulary(
            personSingularEn = "Customer",
            personSingularHi = "ग्राहक",
            personPluralEn = "Customers",
            personPluralHi = "ग्राहक (खाता)",
            feeTermEn = "Bill Amount",
            feeTermHi = "बिल राशि",
            collectActionEn = "Record Payment",
            collectActionHi = "भुगतान दर्ज करें",
            planTermEn = "Brand / Model",
            planTermHi = "ब्रांड / मॉडल",
            batchTermEn = "Serial / Warranty",
            batchTermHi = "सीरियल / वारंटी",
            businessNameLabelEn = "Store / Showroom Name",
            businessNameLabelHi = "शोरूम / दुकान का नाम",
            placeWordEn = "showroom",
            placeWordHi = "शोरूम"
        )
    }

    fun buildProfile(
        type: BusinessType,
        businessId: String,
        name: String,
        enabledModules: Set<String>
    ): BusinessProfile = BusinessProfile(
        type = type,
        businessId = businessId,
        name = name,
        vocabulary = vocabulary(type),
        enabledModules = enabledModules
    )

    fun businessNameLabel(type: BusinessType, isHindi: Boolean): String =
        vocabulary(type).businessNameLabel(isHindi)

    fun personSingular(type: BusinessType, isHindi: Boolean): String =
        vocabulary(type).personSingular(isHindi)

    fun personPlural(type: BusinessType, isHindi: Boolean): String =
        vocabulary(type).personPlural(isHindi)

    fun defaultReceiptFooter(type: BusinessType): String = when (type) {
        BusinessType.GYM -> "Thank you for training with us!"
        BusinessType.TUITION -> "Keep learning and growing!"
        BusinessType.PHARMACY -> "Get well soon! Thank you for visiting."
        BusinessType.GROCERY -> "Thank you for shopping with us!"
        BusinessType.ELECTRONICS -> "Thank you for your purchase!"
    }

    fun quickStartItems(type: BusinessType): List<QuickStartItem> = when (type) {
        BusinessType.GYM -> listOf(
            QuickStartItem("profile", "Complete gym profile & UPI ID", "जिम प्रोफाइल और UPI ID सेट करें", "settings_profile"),
            QuickStartItem("plan", "Review membership plans", "मेंबरशिप प्लान जांचें", "plans"),
            QuickStartItem("member", "Add your first member", "पहला मेंबर जोड़ें", "add_member"),
            QuickStartItem("collect", "Record first fee payment", "पहली फीस रसीद बनाएं", "collect")
        )
        BusinessType.TUITION -> listOf(
            QuickStartItem("profile", "Set coaching profile & UPI ID", "कोचिंग प्रोफाइल और UPI ID सेट करें", "settings_profile"),
            QuickStartItem("batch", "Set up student batches", "छात्र बैच सेट करें", "batches"),
            QuickStartItem("student", "Add your first student", "पहला छात्र जोड़ें", "add_student"),
            QuickStartItem("collect", "Collect first monthly fee", "पहली मासिक फीस लें", "collect")
        )
        BusinessType.PHARMACY -> listOf(
            QuickStartItem("profile", "Add store profile & Drug Licence No", "स्टोर प्रोफाइल और ड्रग लाइसेंस जोड़ें", "settings_profile"),
            QuickStartItem("gst", "Configure GST & UPI details", "GST और UPI विवरण सेट करें", "settings_payment"),
            QuickStartItem("item", "Add your first medicine item", "पहली दवाई / आइटम जोड़ें", "items"),
            QuickStartItem("customers", "Add a customer to khata", "खाते में ग्राहक जोड़ें", "customers")
        )
        BusinessType.GROCERY -> listOf(
            QuickStartItem("profile", "Set kirana shop name & UPI ID", "दुकान का नाम और UPI ID सेट करें", "settings_profile"),
            QuickStartItem("gst", "Review GST & receipt footer", "GST और रसीद फुटर सेट करें", "settings_payment"),
            QuickStartItem("item", "Add top grocery items", "मुख्य किराना सामान जोड़ें", "items"),
            QuickStartItem("customers", "Add a customer to khata", "खाते में ग्राहक जोड़ें", "customers")
        )
        BusinessType.ELECTRONICS -> listOf(
            QuickStartItem("profile", "Set showroom name, address & UPI", "शोरूम का नाम, पता और UPI सेट करें", "settings_profile"),
            QuickStartItem("gst", "Enable GSTIN for tax invoices", "टैक्स बिल के लिए GSTIN चालू करें", "settings_payment"),
            QuickStartItem("item", "Add products & warranty items", "प्रोडक्ट और वारंटी आइटम जोड़ें", "items"),
            QuickStartItem("customers", "Add a customer account", "ग्राहक खाता जोड़ें", "customers")
        )
    }
}
