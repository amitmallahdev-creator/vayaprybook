package com.example.data.remote

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import java.net.URI

sealed interface AppUpdateNotice {
    val versionCode: Int
    val versionName: String
    val changelog: String
    val updateUrl: String

    data class Optional(
        override val versionCode: Int,
        override val versionName: String,
        override val changelog: String,
        override val updateUrl: String
    ) : AppUpdateNotice

    data class Force(
        override val versionCode: Int,
        override val versionName: String,
        override val changelog: String,
        override val updateUrl: String
    ) : AppUpdateNotice
}

sealed interface ManualUpdateCheckStatus {
    data object Idle : ManualUpdateCheckStatus
    data object Checking : ManualUpdateCheckStatus
    data object UpToDate : ManualUpdateCheckStatus
    data class UpdateAvailable(val versionName: String) : ManualUpdateCheckStatus
    data object OfflineOrError : ManualUpdateCheckStatus
}

sealed interface AppConfigFetchOutcome {
    data class Success(val config: AppConfigDoc?) : AppConfigFetchOutcome
    data class Failure(val error: Throwable) : AppConfigFetchOutcome
}

object AppUpdateEvaluator {
    const val ONE_DAY_MS: Long = 86_400_000L
    private const val MAX_URL_LENGTH = 500
    private const val MAX_VERSION_CODE = 1_000_000_000L

    fun sanitizeHttpsUrl(raw: String?): String? {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isEmpty() || trimmed.length > MAX_URL_LENGTH) return null
        if (trimmed.any { it.isWhitespace() || it.isISOControl() }) return null
        if (!trimmed.startsWith("https://", ignoreCase = true)) return null
        val normalized = "https://" + trimmed.substring(8)
        val parsed = runCatching { URI(normalized) }.getOrNull() ?: return null
        if (!parsed.scheme.equals("https", ignoreCase = true)) return null
        if (parsed.host.isNullOrBlank()) return null
        return normalized
    }

    fun parseAppConfigSnapshot(snapshot: DocumentSnapshot): AppConfigDoc? {
        if (!snapshot.exists()) return null
        val data = snapshot.data ?: return null
        return parseAppConfigMap(snapshot.id, data)
    }

    fun parseAppConfigMap(id: String, data: Map<String, Any?>): AppConfigDoc {
        fun str(key: String, default: String = "", maxLen: Int = 2000): String {
            val v = data[key] ?: return default
            return (v as? String)?.trim()?.take(maxLen) ?: default
        }

        fun bool(key: String, default: Boolean): Boolean {
            val v = data[key] ?: return default
            return v as? Boolean ?: default
        }

        fun strictIntOrLong(key: String, default: Long, min: Long, max: Long): Long {
            val v = data[key] ?: return default
            val num = when (v) {
                is Long -> v
                is Int -> v.toLong()
                else -> return default
            }
            return if (num in min..max) num else default
        }

        return AppConfigDoc(
            id = id,
            downloadUrl = str("downloadUrl", "", MAX_URL_LENGTH),
            supportWhatsApp = str("supportWhatsApp", "", 40),
            autoApprove = bool("autoApprove", true),
            trialDays = strictIntOrLong("trialDays", 14L, 1L, 365L),
            rewardMonths = strictIntOrLong("rewardMonths", 1L, 0L, 60L),
            latestVersionCode = strictIntOrLong("latestVersionCode", 0L, 1L, MAX_VERSION_CODE),
            minVersionCode = strictIntOrLong("minVersionCode", 0L, 1L, MAX_VERSION_CODE),
            latestVersionName = str("latestVersionName", "", 40),
            changelog_en = str("changelog_en", "", 2000),
            changelog_hi = str("changelog_hi", "", 2000),
            updateUrl = sanitizeHttpsUrl(str("updateUrl", "", MAX_URL_LENGTH)) ?: "",
            updatedAt = data["updatedAt"] as? Timestamp
        )
    }

    fun shouldRunBackgroundCheck(lastCheckMillis: Long, nowMillis: Long): Boolean {
        if (lastCheckMillis <= 0L) return true
        if (nowMillis < lastCheckMillis) return true
        return (nowMillis - lastCheckMillis) >= ONE_DAY_MS
    }

    fun isSnoozed(dismissedAtMillis: Long, nowMillis: Long): Boolean {
        if (dismissedAtMillis <= 0L) return false
        if (nowMillis < dismissedAtMillis) return false
        return (nowMillis - dismissedAtMillis) < ONE_DAY_MS
    }

    fun evaluate(
        config: AppConfigDoc?,
        installedVersionCode: Int,
        isHindi: Boolean,
        lastDismissedAtMillis: Long,
        nowMillis: Long,
        bypassSnooze: Boolean = false
    ): AppUpdateNotice? {
        if (config == null || installedVersionCode <= 0) return null
        val safeUrl = sanitizeHttpsUrl(config.updateUrl) ?: return null
        val installed = installedVersionCode.toLong()

        val changelog = if (isHindi) {
            config.changelog_hi.trim().ifBlank { config.changelog_en.trim() }
        } else {
            config.changelog_en.trim().ifBlank { config.changelog_hi.trim() }
        }

        val minCode = config.minVersionCode
        if (minCode in 1L..MAX_VERSION_CODE && installed < minCode) {
            val versionName = config.latestVersionName.trim().ifBlank { "v$minCode" }
            return AppUpdateNotice.Force(
                versionCode = minCode.toInt(),
                versionName = versionName,
                changelog = changelog,
                updateUrl = safeUrl
            )
        }

        val latestCode = config.latestVersionCode
        if (latestCode in 1L..MAX_VERSION_CODE && latestCode > installed) {
            if (!bypassSnooze && isSnoozed(lastDismissedAtMillis, nowMillis)) {
                return null
            }
            val versionName = config.latestVersionName.trim().ifBlank { "v$latestCode" }
            return AppUpdateNotice.Optional(
                versionCode = latestCode.toInt(),
                versionName = versionName,
                changelog = changelog,
                updateUrl = safeUrl
            )
        }

        return null
    }

    fun buildUpdateViewIntent(rawUrl: String): Intent? {
        val safeUrl = sanitizeHttpsUrl(rawUrl) ?: return null
        return Intent(Intent.ACTION_VIEW, Uri.parse(safeUrl))
    }

    fun openHttpsUpdateUrl(context: Context, rawUrl: String): Boolean {
        val intent = buildUpdateViewIntent(rawUrl) ?: return false
        if (context !is Activity) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
        }.isSuccess
    }
}
