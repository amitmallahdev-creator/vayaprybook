package com.example.core.util

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import java.net.URLEncoder

object PhoneUtils {
    /**
     * Cleans spaces, dashes, brackets, leading zeros, and prepends default country code (e.g. +91)
     * when the number is a local 10-digit Indian mobile number.
     */
    fun normalizePhoneForWhatsApp(rawPhone: String, defaultCountryCode: String = "+91"): String? {
        val trimmed = rawPhone.trim()
        if (trimmed.isEmpty()) return null
        val digitsOnly = trimmed.filter { it.isDigit() }.trimStart('0')
        if (digitsOnly.length < 7) return null

        val cleanCountry = defaultCountryCode.filter { it.isDigit() }.ifEmpty { "91" }
        return when {
            trimmed.startsWith("+") && digitsOnly.length >= 10 -> digitsOnly
            digitsOnly.length == 10 -> "$cleanCountry$digitsOnly"
            digitsOnly.length > 10 -> digitsOnly
            else -> "$cleanCountry$digitsOnly"
        }
    }

    fun cleanDisplayPhone(rawPhone: String): String {
        val digits = rawPhone.filter { it.isDigit() || it == '+' }
        return digits.trim()
    }

    fun isValidPhone(rawPhone: String): Boolean {
        val digits = rawPhone.filter { it.isDigit() }.trimStart('0')
        return digits.length in 10..13
    }

    fun buildWhatsAppUrl(normalizedNumber: String, message: String): String {
        val encoded = URLEncoder.encode(message, "UTF-8").replace("+", "%20")
        return "https://wa.me/$normalizedNumber?text=$encoded"
    }

    fun isAnyWhatsAppInstalled(context: Context): Boolean {
        val pm = context.packageManager
        return isPackageInstalled(pm, "com.whatsapp") || isPackageInstalled(pm, "com.whatsapp.w4b")
    }

    fun availableWhatsAppPackage(context: Context): String? {
        val pm = context.packageManager
        return when {
            isPackageInstalled(pm, "com.whatsapp") -> "com.whatsapp"
            isPackageInstalled(pm, "com.whatsapp.w4b") -> "com.whatsapp.w4b"
            else -> null
        }
    }

    private fun isPackageInstalled(pm: PackageManager, pkg: String): Boolean {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(pkg, 0)
            }
            true
        } catch (_: Exception) {
            false
        }
    }

    fun createWhatsAppIntent(
        context: Context,
        rawPhone: String,
        message: String,
        defaultCountryCode: String = "+91",
        preferredPackage: String? = null
    ): Intent? {
        val normalized = normalizePhoneForWhatsApp(rawPhone, defaultCountryCode) ?: return null
        val url = buildWhatsAppUrl(normalized, message)
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
        val targetPkg = preferredPackage ?: availableWhatsAppPackage(context)
        if (targetPkg != null) {
            intent.setPackage(targetPkg)
        }
        return intent
    }

    fun createSmsIntent(rawPhone: String, message: String, defaultCountryCode: String = "+91"): Intent? {
        val normalized = normalizePhoneForWhatsApp(rawPhone, defaultCountryCode) ?: return null
        return Intent(Intent.ACTION_SENDTO).apply {
            data = Uri.parse("smsto:+$normalized")
            putExtra("sms_body", message)
        }
    }
}
