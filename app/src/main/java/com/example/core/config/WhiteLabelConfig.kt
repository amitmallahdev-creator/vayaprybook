package com.example.core.config

import androidx.compose.ui.graphics.Color

enum class AccentColorPreset(
    val key: String,
    val labelEn: String,
    val labelHi: String,
    val primary: Color,
    val primaryContainer: Color,
    val onPrimaryContainer: Color
) {
    BLUE(
        key = "blue",
        labelEn = "Royal Blue",
        labelHi = "रॉयल ब्लू",
        primary = Color(0xFF1E63D6),
        primaryContainer = Color(0xFFE8F0FE),
        onPrimaryContainer = Color(0xFF0B2A5B)
    ),
    GREEN(
        key = "green",
        labelEn = "Forest Green",
        labelHi = "हरा",
        primary = Color(0xFF167C4D),
        primaryContainer = Color(0xFFE6F4EC),
        onPrimaryContainer = Color(0xFF0B3D24)
    ),
    TEAL(
        key = "teal",
        labelEn = "Deep Teal",
        labelHi = "टील",
        primary = Color(0xFF0F766E),
        primaryContainer = Color(0xFFE6F5F3),
        onPrimaryContainer = Color(0xFF093B37)
    ),
    PURPLE(
        key = "purple",
        labelEn = "Indigo Purple",
        labelHi = "बैंगनी",
        primary = Color(0xFF5B3CC4),
        primaryContainer = Color(0xFFEEEAFC),
        onPrimaryContainer = Color(0xFF281766)
    ),
    ORANGE(
        key = "orange",
        labelEn = "Warm Amber",
        labelHi = "केसरिया",
        primary = Color(0xFFC25E00),
        primaryContainer = Color(0xFFFFF1E5),
        onPrimaryContainer = Color(0xFF5C2B00)
    ),
    MAROON(
        key = "maroon",
        labelEn = "Classic Maroon",
        labelHi = "मैरून",
        primary = Color(0xFF9F1D35),
        primaryContainer = Color(0xFFFBE9EC),
        onPrimaryContainer = Color(0xFF4D0A17)
    );

    companion object {
        fun fromKey(key: String?): AccentColorPreset =
            entries.firstOrNull { it.key == key } ?: BLUE
    }
}

object WhiteLabelConfig {
    const val DEFAULT_APP_NAME = "VyaparBook"
    const val DEFAULT_CURRENCY_SYMBOL = "₹"
    const val DEFAULT_COUNTRY_CODE = "+91"
    const val DEFAULT_RECEIPT_PREFIX = "GB-"
    const val DEFAULT_MEMBER_CODE_PREFIX = "GB-"
    val DEFAULT_ACCENT = AccentColorPreset.BLUE
    const val FEEDBACK_EMAIL = "support@gymbook.app"
    const val FEEDBACK_WHATSAPP = "919999999999"
}
