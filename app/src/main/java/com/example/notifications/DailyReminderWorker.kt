package com.example.notifications

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.GymBookApp
import com.example.R
import com.example.core.config.BusinessType
import com.example.core.config.ModuleRegistry
import com.example.core.util.CurrencyUtils
import com.example.core.util.DateUtils
import com.example.core.util.LocaleHelper
import com.example.data.datastore.OptionalModule
import com.example.domain.logic.MemberStatus
import com.example.domain.logic.MemberStatusCalculator
import java.util.concurrent.TimeUnit

class DailyReminderWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? GymBookApp ?: return Result.success()
        val prefs = app.container.preferences
        val db = app.container.database

        val settings = prefs.getSnapshot()
        val businessType = BusinessType.fromKeyOrNull(settings.businessType) ?: return Result.success()
        val bizId = prefs.getActiveBusinessId()

        if (!settings.reminder.notificationsEnabled) return Result.success()
        if (!NotificationHelper.hasNotificationPermission(applicationContext)) return Result.success()
        if (NotificationHelper.isInQuietHours(settings)) return Result.success()

        NotificationHelper.ensureChannels(applicationContext, settings)

        val locCtx = LocaleHelper.localizedContext(applicationContext, settings.language)
        val now = System.currentTimeMillis()

        if (businessType.isShopBusiness) {
            val hasShopData = db.shopItemDao().getAllForBusinessOnce(bizId).isNotEmpty() ||
                db.shopCustomerDao().getAllForBusinessOnce(bizId).isNotEmpty()
            if (settings.reminder.weeklyBackupReminderEnabled && hasShopData) {
                val daysSinceBackup = if (settings.lastBackupTimestamp == 0L) 999
                else DateUtils.daysBetween(settings.lastBackupTimestamp, now)
                val backupDedup = "weekly_backup_${businessType.key}"
                if (daysSinceBackup >= 7 && !NotificationHelper.wasSentToday(applicationContext, backupDedup)) {
                    NotificationHelper.showNotification(
                        context = applicationContext,
                        settings = settings,
                        channelId = ModuleRegistry.backupNotificationChannel(businessType),
                        notificationId = 7002,
                        title = locCtx.getString(R.string.notif_backup_title),
                        body = locCtx.getString(R.string.notif_backup_body),
                        navTarget = "home"
                    )
                    NotificationHelper.markSentToday(applicationContext, backupDedup)
                }
            }
            return Result.success()
        }

        val members = db.memberDao().getAllActiveMembersOnceForBusiness(bizId)
        val plans = db.planDao().getAllPlansOnceForBusiness(bizId).associateBy { it.id }
        val todayStart = DateUtils.startOfDay(now)
        val sym = settings.payment.currencySymbol
        val dueChannel = ModuleRegistry.dueNotificationChannel(businessType)
        val overdueChannel = ModuleRegistry.overdueNotificationChannel(businessType)
        val birthdayChannel = ModuleRegistry.birthdayNotificationChannel(businessType)
        val birthdaysAllowed = ModuleRegistry.isModuleAllowed(businessType, OptionalModule.BIRTHDAYS)

        var dueTodayCount = 0
        var overdueCount = 0

        members.forEach { m ->
            val summary = MemberStatusCalculator.calculate(m, m.planId?.let { plans[it] }, settings, nowMillis = now)
            if (summary.status == MemberStatus.FROZEN || summary.status == MemberStatus.INACTIVE) return@forEach

            val isDueToday = DateUtils.startOfDay(m.nextDueDate) == todayStart && summary.remainingBalanceForCycle > 0.0
            val isOverdue = summary.status == MemberStatus.OVERDUE && summary.remainingBalanceForCycle > 0.0

            if (isDueToday) {
                dueTodayCount++
                val dedupKey = "due_${businessType.key}_${m.id}"
                if (!NotificationHelper.wasSentToday(applicationContext, dedupKey)) {
                    NotificationHelper.showNotification(
                        context = applicationContext,
                        settings = settings,
                        channelId = dueChannel,
                        notificationId = ("due_${m.id}").hashCode(),
                        title = locCtx.getString(R.string.notif_due_title, m.name),
                        body = locCtx.getString(
                            R.string.notif_due_body,
                            m.name,
                            CurrencyUtils.formatInr(summary.remainingBalanceForCycle, sym)
                        ),
                        navTarget = "due_list"
                    )
                    NotificationHelper.markSentToday(applicationContext, dedupKey)
                }
            } else if (isOverdue) {
                overdueCount++
                val repeatDays = settings.reminder.repeatOverdueEveryDays.coerceAtLeast(1)
                if (summary.daysOverdue % repeatDays == 0 || summary.daysOverdue == 1) {
                    val dedupKey = "overdue_${businessType.key}_${m.id}"
                    if (!NotificationHelper.wasSentToday(applicationContext, dedupKey)) {
                        NotificationHelper.showNotification(
                            context = applicationContext,
                            settings = settings,
                            channelId = overdueChannel,
                            notificationId = ("overdue_${m.id}").hashCode(),
                            title = locCtx.getString(R.string.notif_overdue_title, m.name),
                            body = locCtx.getString(R.string.notif_overdue_body, m.name, summary.daysOverdue),
                            navTarget = "due_list"
                        )
                        NotificationHelper.markSentToday(applicationContext, dedupKey)
                    }
                }
            }

            if (birthdaysAllowed && settings.features.birthdays && settings.reminder.birthdayNotifEnabled && m.dob != null) {
                if (DateUtils.monthDayPair(m.dob) == DateUtils.monthDayPair(now)) {
                    val bKey = "bday_${businessType.key}_${m.id}"
                    if (!NotificationHelper.wasSentToday(applicationContext, bKey)) {
                        NotificationHelper.showNotification(
                            context = applicationContext,
                            settings = settings,
                            channelId = birthdayChannel,
                            notificationId = ("bday_${m.id}").hashCode(),
                            title = locCtx.getString(R.string.notif_birthday_title),
                            body = locCtx.getString(R.string.notif_birthday_body, m.name),
                            navTarget = "birthdays"
                        )
                        NotificationHelper.markSentToday(applicationContext, bKey)
                    }
                }
            }
        }

        val summaryKey = "daily_summary_${businessType.key}"
        if ((dueTodayCount > 0 || overdueCount > 0) && !NotificationHelper.wasSentToday(applicationContext, summaryKey)) {
            NotificationHelper.showNotification(
                context = applicationContext,
                settings = settings,
                channelId = dueChannel,
                notificationId = 7001,
                title = locCtx.getString(R.string.notif_summary_title),
                body = locCtx.getString(R.string.notif_summary_body, dueTodayCount, overdueCount),
                navTarget = "due_list"
            )
            NotificationHelper.markSentToday(applicationContext, summaryKey)
        }

        if (settings.reminder.weeklyBackupReminderEnabled && members.isNotEmpty()) {
            val daysSinceBackup = if (settings.lastBackupTimestamp == 0L) 999
            else DateUtils.daysBetween(settings.lastBackupTimestamp, now)
            val backupKey = "weekly_backup_${businessType.key}"
            if (daysSinceBackup >= 7 && !NotificationHelper.wasSentToday(applicationContext, backupKey)) {
                NotificationHelper.showNotification(
                    context = applicationContext,
                    settings = settings,
                    channelId = ModuleRegistry.backupNotificationChannel(businessType),
                    notificationId = 7002,
                    title = locCtx.getString(R.string.notif_backup_title),
                    body = locCtx.getString(R.string.notif_backup_body),
                    navTarget = "backup"
                )
                NotificationHelper.markSentToday(applicationContext, backupKey)
            }
        }

        return Result.success()
    }

    companion object {
        private const val PERIODIC_WORK_NAME = "gymbook_daily_check"

        fun schedulePeriodic(context: Context) {
            runCatching {
                val request = PeriodicWorkRequestBuilder<DailyReminderWorker>(12, TimeUnit.HOURS)
                    .build()
                WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                    PERIODIC_WORK_NAME,
                    ExistingPeriodicWorkPolicy.KEEP,
                    request
                )
            }
        }

        fun enqueueImmediate(context: Context) {
            runCatching {
                WorkManager.getInstance(context).enqueue(OneTimeWorkRequestBuilder<DailyReminderWorker>().build())
            }
        }
    }
}
