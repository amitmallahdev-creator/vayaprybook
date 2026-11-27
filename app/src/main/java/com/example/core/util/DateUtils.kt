package com.example.core.util

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

enum class DurationUnit(val key: String) {
    DAYS("days"),
    MONTHS("months");

    companion object {
        fun fromKey(key: String?): DurationUnit = entries.firstOrNull { it.key == key } ?: MONTHS
    }
}

object DateUtils {
    private val dateFormatterEn = SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH)
    private val dateTimeFormatterEn = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.ENGLISH)
    private val monthYearFormatterEn = SimpleDateFormat("MMM yy", Locale.ENGLISH)
    private val isoDateFormatter = SimpleDateFormat("yyyy-MM-dd", Locale.US)

    fun startOfDay(millis: Long = System.currentTimeMillis()): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = millis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    fun endOfDay(millis: Long = System.currentTimeMillis()): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = millis
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
            set(Calendar.MILLISECOND, 999)
        }
        return cal.timeInMillis
    }

    fun startOfMonth(millis: Long = System.currentTimeMillis()): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = millis
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    fun daysBetween(startMillis: Long, endMillis: Long): Int {
        val s = startOfDay(startMillis)
        val e = startOfDay(endMillis)
        return TimeUnit.MILLISECONDS.toDays(e - s).toInt()
    }

    fun daysSinceJoining(joinDateMillis: Long, nowMillis: Long = System.currentTimeMillis()): Int {
        return daysBetween(joinDateMillis, nowMillis).coerceAtLeast(0)
    }

    fun addDays(millis: Long, days: Int): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = startOfDay(millis)
            add(Calendar.DAY_OF_YEAR, days)
        }
        return cal.timeInMillis
    }

    /**
     * Advances a due date cleanly across month-ends and leap years.
     * E.g. if anchorDayOfMonth = 31: Jan 31 + 1 month -> Feb 28 (or 29 in leap year),
     * then + 1 month -> Mar 31.
     */
    fun addPlanDuration(
        startMillis: Long,
        durationValue: Int,
        unit: DurationUnit,
        anchorDayOfMonth: Int? = null
    ): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = startOfDay(startMillis)
        }
        val safeValue = durationValue.coerceAtLeast(1)
        when (unit) {
            DurationUnit.DAYS -> cal.add(Calendar.DAY_OF_YEAR, safeValue)
            DurationUnit.MONTHS -> {
                val targetDay = anchorDayOfMonth ?: cal.get(Calendar.DAY_OF_MONTH)
                cal.set(Calendar.DAY_OF_MONTH, 1)
                cal.add(Calendar.MONTH, safeValue)
                val maxDay = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
                cal.set(Calendar.DAY_OF_MONTH, targetDay.coerceAtMost(maxDay))
            }
        }
        return cal.timeInMillis
    }

    fun dayOfMonth(millis: Long): Int {
        val cal = Calendar.getInstance().apply { timeInMillis = millis }
        return cal.get(Calendar.DAY_OF_MONTH)
    }

    fun monthDayPair(millis: Long): Pair<Int, Int> {
        val cal = Calendar.getInstance().apply { timeInMillis = millis }
        return cal.get(Calendar.MONTH) to cal.get(Calendar.DAY_OF_MONTH)
    }

    fun formatDate(millis: Long): String = synchronized(dateFormatterEn) {
        dateFormatterEn.format(Date(millis))
    }

    fun formatDateTime(millis: Long): String = synchronized(dateTimeFormatterEn) {
        dateTimeFormatterEn.format(Date(millis))
    }

    fun formatMonthYear(millis: Long): String = synchronized(monthYearFormatterEn) {
        monthYearFormatterEn.format(Date(millis))
    }

    fun formatIsoDate(millis: Long): String = synchronized(isoDateFormatter) {
        isoDateFormatter.format(Date(millis))
    }

    fun parseIsoDate(dateStr: String): Long? = synchronized(isoDateFormatter) {
        runCatching {
            isoDateFormatter.isLenient = false
            isoDateFormatter.parse(dateStr.trim())?.time?.let { startOfDay(it) }
        }.getOrNull()
    }
}
