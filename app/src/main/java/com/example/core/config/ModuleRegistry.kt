package com.example.core.config

import android.util.Log
import com.example.BuildConfig
import com.example.data.datastore.OptionalModule
import com.example.data.datastore.TemplateType

enum class BottomNavTab(val routeKey: String) {
    HOME("home"),
    MEMBERS("members"),
    COLLECT("collect"),
    PAYMENTS("payments"),
    ITEMS("shop_items"),
    CUSTOMERS("shop_customers"),
    MORE("more")
}

enum class ReportType {
    COLLECTION,
    DUES_MOVEMENT,
    PLANS,
    EXPENSES,
    ATTENDANCE,
    TRAINERS,
    STATEMENTS
}

enum class SearchScope {
    MEMBERS,
    PAYMENTS,
    SHOP_ITEMS,
    SHOP_CUSTOMERS
}

enum class BackupSection {
    GYM_TUITION_CORE,
    GYM_MODULES,
    TUITION_MODULES,
    SHOP_DATA
}

object ModuleRegistry {
    private const val TAG = "ModuleRegistry"

    private val GYM_MODULES = OptionalModule.entries.toSet()

    private val TUITION_MODULES = setOf(
        OptionalModule.ATTENDANCE,
        OptionalModule.BATCHES,
        OptionalModule.ENQUIRIES,
        OptionalModule.EXPENSES,
        OptionalModule.RENEWAL,
        OptionalModule.LATE_FEE,
        OptionalModule.BIRTHDAYS
    )

    private val GYM_TUITION_SETTINGS_SECTIONS = setOf(
        "HUB",
        "ACCOUNT",
        "PROFILE",
        "APPEARANCE",
        "PAYMENTS",
        "REMINDERS",
        "TEMPLATES",
        "FEATURES",
        "SECURITY",
        "DATA",
        "ABOUT"
    )

    private val SHOP_SETTINGS_SECTIONS = setOf(
        "HUB",
        "ACCOUNT",
        "PROFILE",
        "APPEARANCE",
        "PAYMENTS",
        "SECURITY",
        "DATA",
        "ABOUT"
    )

    fun homeRouteKey(type: BusinessType): String = "home"

    fun bottomNavTabs(type: BusinessType): List<BottomNavTab> = when (type) {
        BusinessType.GYM, BusinessType.TUITION -> listOf(
            BottomNavTab.HOME,
            BottomNavTab.MEMBERS,
            BottomNavTab.COLLECT,
            BottomNavTab.PAYMENTS,
            BottomNavTab.MORE
        )
        BusinessType.PHARMACY, BusinessType.GROCERY, BusinessType.ELECTRONICS -> listOf(
            BottomNavTab.HOME,
            BottomNavTab.ITEMS,
            BottomNavTab.CUSTOMERS,
            BottomNavTab.MORE
        )
    }

    fun allowedModules(type: BusinessType): Set<OptionalModule> = when (type) {
        BusinessType.GYM -> GYM_MODULES
        BusinessType.TUITION -> TUITION_MODULES
        BusinessType.PHARMACY, BusinessType.GROCERY, BusinessType.ELECTRONICS -> emptySet()
    }

    fun isModuleAllowed(type: BusinessType, module: OptionalModule): Boolean =
        module in allowedModules(type)

    fun allowedRoutes(type: BusinessType): Set<String> = when (type) {
        BusinessType.GYM, BusinessType.TUITION -> buildSet {
            add("home")
            add("members")
            add("collect")
            add("payments")
            add("more")
            add("member_detail")
            add("add_edit_member")
            add("archived_members")
            add("due_list")
            add("plans")
            add("settings")
            add("help")
            add("reports")
            allowedModules(type).forEach { mod -> add("module:${mod.key}") }
        }
        BusinessType.PHARMACY, BusinessType.GROCERY, BusinessType.ELECTRONICS -> setOf(
            "home",
            "shop_items",
            "shop_customers",
            "more",
            "settings",
            "help"
        )
    }

    fun isRouteAllowed(routeKey: String, type: BusinessType, isStaffMode: Boolean = false): Boolean {
        val allowed = allowedRoutes(type)
        if (routeKey !in allowed) return false
        if (isStaffMode && routeKey in setOf("plans", "reports")) return false
        return true
    }

    fun guardRouteKey(routeKey: String, type: BusinessType, isStaffMode: Boolean = false): String {
        return if (isRouteAllowed(routeKey, type, isStaffMode)) {
            routeKey
        } else {
            if (BuildConfig.DEBUG) {
                runCatching {
                    Log.w(TAG, "Blocked cross-business or unauthorized route '$routeKey' for businessType=${type.key} staff=$isStaffMode")
                }
            }
            homeRouteKey(type)
        }
    }

    fun allowedReportTypes(type: BusinessType): Set<ReportType> = when (type) {
        BusinessType.GYM -> ReportType.entries.toSet()
        BusinessType.TUITION -> setOf(
            ReportType.COLLECTION,
            ReportType.DUES_MOVEMENT,
            ReportType.PLANS,
            ReportType.EXPENSES,
            ReportType.ATTENDANCE,
            ReportType.STATEMENTS
        )
        BusinessType.PHARMACY, BusinessType.GROCERY, BusinessType.ELECTRONICS -> emptySet()
    }

    fun allowedSearchScopes(type: BusinessType): Set<SearchScope> = when (type) {
        BusinessType.GYM, BusinessType.TUITION -> setOf(SearchScope.MEMBERS, SearchScope.PAYMENTS)
        BusinessType.PHARMACY, BusinessType.GROCERY, BusinessType.ELECTRONICS ->
            setOf(SearchScope.SHOP_ITEMS, SearchScope.SHOP_CUSTOMERS)
    }

    fun notificationChannels(type: BusinessType): List<String> = when (type) {
        BusinessType.GYM, BusinessType.TUITION -> listOf(
            "due_${type.key}",
            "overdue_${type.key}",
            "birthday_${type.key}",
            "backup_${type.key}"
        )
        BusinessType.PHARMACY, BusinessType.GROCERY, BusinessType.ELECTRONICS -> listOf(
            "backup_${type.key}"
        )
    }

    fun dueNotificationChannel(type: BusinessType): String = "due_${type.key}"
    fun overdueNotificationChannel(type: BusinessType): String = "overdue_${type.key}"
    fun birthdayNotificationChannel(type: BusinessType): String = "birthday_${type.key}"
    fun backupNotificationChannel(type: BusinessType): String = "backup_${type.key}"

    fun allowedBackupSections(type: BusinessType): Set<BackupSection> = when (type) {
        BusinessType.GYM -> setOf(BackupSection.GYM_TUITION_CORE, BackupSection.GYM_MODULES)
        BusinessType.TUITION -> setOf(BackupSection.GYM_TUITION_CORE, BackupSection.TUITION_MODULES)
        BusinessType.PHARMACY, BusinessType.GROCERY, BusinessType.ELECTRONICS -> setOf(BackupSection.SHOP_DATA)
    }

    fun allowedTemplateTypes(type: BusinessType): List<TemplateType> = when (type) {
        BusinessType.GYM, BusinessType.TUITION -> TemplateType.entries.toList()
        BusinessType.PHARMACY, BusinessType.GROCERY, BusinessType.ELECTRONICS -> emptyList()
    }

    fun allowedSettingsSections(type: BusinessType): Set<String> = when (type) {
        BusinessType.GYM, BusinessType.TUITION -> GYM_TUITION_SETTINGS_SECTIONS
        BusinessType.PHARMACY, BusinessType.GROCERY, BusinessType.ELECTRONICS -> SHOP_SETTINGS_SECTIONS
    }

    fun canUseMemberCsvImport(type: BusinessType): Boolean =
        type == BusinessType.GYM || type == BusinessType.TUITION
}
