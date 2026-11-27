package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// Paytm / PhonePe inspired calm, trustworthy palette
val GymPrimaryBlue = Color(0xFF1E63D6)
val GymNavyHeading = Color(0xFF0B2A5B)
val GymBackgroundLight = Color(0xFFF5F7FB)
val GymCardWhite = Color(0xFFFFFFFF)
val GymBorderLight = Color(0xFFE3E8F0)
val GymBodyTextLight = Color(0xFF1F2937)
val GymSecondaryTextLight = Color(0xFF6B7280)

val GymSuccess = Color(0xFF1E9E5A)
val GymSuccessTint = Color(0xFFE8F6EE)
val GymWarning = Color(0xFFE08A00)
val GymWarningTint = Color(0xFFFFF4DE)
val GymError = Color(0xFFD93A3A)
val GymErrorTint = Color(0xFFFDECEC)

// Soft dark gray palette (no pure black, no neon)
val GymBackgroundDark = Color(0xFF141820)
val GymCardDark = Color(0xFF1D232E)
val GymBorderDark = Color(0xFF2E3746)
val GymHeadingDark = Color(0xFFE5ECFA)
val GymBodyTextDark = Color(0xFFE5E7EB)
val GymSecondaryTextDark = Color(0xFF9CA3AF)
val GymSuccessTintDark = Color(0xFF163324)
val GymWarningTintDark = Color(0xFF382811)
val GymErrorTintDark = Color(0xFF3B1A1D)

@Immutable
data class GymSemanticColors(
    val navyHeading: Color,
    val cardBackground: Color,
    val cardBorder: Color,
    val screenBackground: Color,
    val bodyText: Color,
    val secondaryText: Color,
    val success: Color,
    val successTint: Color,
    val warning: Color,
    val warningTint: Color,
    val error: Color,
    val errorTint: Color,
    val accent: Color,
    val accentPill: Color,
    val onAccentPill: Color,
    val isDark: Boolean
)

val LocalGymColors = staticCompositionLocalOf {
    GymSemanticColors(
        navyHeading = GymNavyHeading,
        cardBackground = GymCardWhite,
        cardBorder = GymBorderLight,
        screenBackground = GymBackgroundLight,
        bodyText = GymBodyTextLight,
        secondaryText = GymSecondaryTextLight,
        success = GymSuccess,
        successTint = GymSuccessTint,
        warning = GymWarning,
        warningTint = GymWarningTint,
        error = GymError,
        errorTint = GymErrorTint,
        accent = GymPrimaryBlue,
        accentPill = Color(0xFFE8F0FE),
        onAccentPill = GymNavyHeading,
        isDark = false
    )
}
