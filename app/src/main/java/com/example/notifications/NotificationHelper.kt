package com.example.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.core.config.BusinessConfig
import com.example.core.config.BusinessType
import com.example.core.config.ModuleRegistry
import com.example.core.util.AppLanguage
import com.example.core.util.CurrencyUtils
import com.example.core.util.DateUtils
import com.example.core.util.LocaleHelper
import com.example.data.datastore.AppSettings
import java.util.Calendar

object NotificationHelper {
    const val EXTRA_NAV_TARGET = "gymbook_nav_target"

    private val legacyChannelIds = listOf(
        "gymbook_fee_due",
        "gymbook_overdue",
        "gymbook_birthday",
        "gymbook_backup"
    )

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            NotificationManagerCompat.from(context).areNotificationsEnabled()
        }
    }

    fun ensureChannels(context: Context, settings: AppSettings) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val businessType = BusinessType.fromKeyOrNull(settings.businessType) ?: return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val isHindi = settings.language == AppLanguage.HINDI
        val locCtx = LocaleHelper.localizedContext(context, settings.language)

        val allowedChannelIds = ModuleRegistry.notificationChannels(businessType).toSet()
        // Delete legacy channels and channels from other BusinessTypes so nothing leaks into Android OS channel settings.
        legacyChannelIds.forEach { manager.deleteNotificationChannel(it) }
        BusinessType.entries.filter { it != businessType }.forEach { other ->
            ModuleRegistry.notificationChannels(other).forEach { id ->
                manager.deleteNotificationChannel(id)
            }
        }

        val channels = allowedChannelIds.map { channelId ->
            when {
                channelId.startsWith("due_") -> NotificationChannel(
                    channelId,
                    locCtx.getString(R.string.notif_channel_due_name),
                    NotificationManager.IMPORTANCE_DEFAULT
                )
                channelId.startsWith("overdue_") -> NotificationChannel(
                    channelId,
                    locCtx.getString(R.string.notif_channel_overdue_name),
                    NotificationManager.IMPORTANCE_HIGH
                )
                channelId.startsWith("birthday_") -> {
                    val vocab = BusinessConfig.vocabulary(businessType)
                    val title = if (isHindi) "${vocab.personSingularHi} जन्मदिन" else "${vocab.personSingularEn} Birthdays"
                    NotificationChannel(channelId, title, NotificationManager.IMPORTANCE_DEFAULT)
                }
                else -> NotificationChannel(
                    channelId,
                    locCtx.getString(R.string.notif_channel_backup_name),
                    NotificationManager.IMPORTANCE_DEFAULT
                )
            }
        }
        if (channels.isNotEmpty()) {
            manager.createNotificationChannels(channels)
        }
    }

    fun cancelAllBusinessNotifications(context: Context) {
        runCatching {
            NotificationManagerCompat.from(context).cancelAll()
        }
    }

    fun isInQuietHours(settings: AppSettings): Boolean {
        if (!settings.reminder.quietHoursEnabled) return false
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        val start = settings.reminder.quietStartHour
        val end = settings.reminder.quietEndHour
        return if (start <= end) {
            hour in start until end
        } else {
            hour >= start || hour < end
        }
    }

    fun wasSentToday(context: Context, key: String): Boolean {
        val prefs = context.getSharedPreferences("gymbook_notif_dedup", Context.MODE_PRIVATE)
        val today = DateUtils.formatIsoDate(System.currentTimeMillis())
        return prefs.getString(key, null) == today
    }

    fun markSentToday(context: Context, key: String) {
        val prefs = context.getSharedPreferences("gymbook_notif_dedup", Context.MODE_PRIVATE)
        val today = DateUtils.formatIsoDate(System.currentTimeMillis())
        prefs.edit().putString(key, today).apply()
    }

    private fun contentIntent(context: Context, target: String): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_NAV_TARGET, target)
        }
        return PendingIntent.getActivity(
            context,
            target.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun showNotification(
        context: Context,
        settings: AppSettings,
        channelId: String,
        notificationId: Int,
        title: String,
        body: String,
        navTarget: String = "home"
    ) {
        val businessType = BusinessType.fromKeyOrNull(settings.businessType) ?: return
        if (channelId !in ModuleRegistry.notificationChannels(businessType)) return
        if (!hasNotificationPermission(context)) return
        ensureChannels(context, settings)

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(
                if (channelId.startsWith("overdue_")) NotificationCompat.PRIORITY_HIGH
                else NotificationCompat.PRIORITY_DEFAULT
            )
            .setAutoCancel(true)
            .setContentIntent(contentIntent(context, navTarget))

        runCatching {
            NotificationManagerCompat.from(context).notify(notificationId, builder.build())
        }
    }

    fun sendTestNotification(context: Context, settings: AppSettings) {
        val businessType = BusinessType.fromKeyOrNull(settings.businessType) ?: return
        val locCtx = LocaleHelper.localizedContext(context, settings.language)
        if (businessType.isShopBusiness) {
            showNotification(
                context = context,
                settings = settings,
                channelId = ModuleRegistry.backupNotificationChannel(businessType),
                notificationId = 9901,
                title = locCtx.getString(R.string.notif_backup_title),
                body = locCtx.getString(R.string.notif_backup_body),
                navTarget = "home"
            )
            return
        }

        val sym = settings.payment.currencySymbol
        val title = locCtx.getString(R.string.notif_summary_title)
        val body = locCtx.getString(R.string.notif_due_body, "Rahul Sharma", CurrencyUtils.formatInr(1000.0, sym))
        showNotification(
            context = context,
            settings = settings,
            channelId = ModuleRegistry.dueNotificationChannel(businessType),
            notificationId = 9901,
            title = title,
            body = body,
            navTarget = "due_list"
        )
    }
}
