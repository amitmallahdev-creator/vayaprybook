package com.example

import com.example.core.config.BackupSection
import com.example.core.config.BottomNavTab
import com.example.core.config.BusinessType
import com.example.core.config.ModuleRegistry
import com.example.core.config.ReportType
import com.example.core.config.SearchScope
import com.example.data.datastore.OptionalModule
import com.example.data.datastore.TemplateType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ModuleRegistryAndGuardTest {

    @Test
    fun `businessType fromKeyOrNull returns null on unknown or blank and never silently defaults to gym`() {
        assertNull(BusinessType.fromKeyOrNull(null))
        assertNull(BusinessType.fromKeyOrNull(""))
        assertNull(BusinessType.fromKeyOrNull("   "))
        assertNull(BusinessType.fromKeyOrNull("salon"))
        assertNull(BusinessType.fromKeyOrNull("restaurant"))

        assertEquals(BusinessType.GYM, BusinessType.fromKeyOrNull("gym"))
        assertEquals(BusinessType.TUITION, BusinessType.fromKeyOrNull(" TUITION "))
        assertEquals(BusinessType.PHARMACY, BusinessType.fromKeyOrNull("pharmacy"))
        assertEquals(BusinessType.GROCERY, BusinessType.fromKeyOrNull("Grocery"))
        assertEquals(BusinessType.ELECTRONICS, BusinessType.fromKeyOrNull("electronics"))

        // Restricted legacy decoder only for pre-multi-business cloud GymDoc migration
        assertEquals(BusinessType.GYM, BusinessType.legacyCloudDocFallback(null))
        assertEquals(BusinessType.TUITION, BusinessType.legacyCloudDocFallback("tuition"))
    }

    @Test
    fun `bottomNavTabs strictly partition gym tuition and shop shells`() {
        assertEquals(
            listOf(
                BottomNavTab.HOME,
                BottomNavTab.MEMBERS,
                BottomNavTab.COLLECT,
                BottomNavTab.PAYMENTS,
                BottomNavTab.MORE
            ),
            ModuleRegistry.bottomNavTabs(BusinessType.GYM)
        )
        assertEquals(
            ModuleRegistry.bottomNavTabs(BusinessType.GYM),
            ModuleRegistry.bottomNavTabs(BusinessType.TUITION)
        )

        listOf(BusinessType.PHARMACY, BusinessType.GROCERY, BusinessType.ELECTRONICS).forEach { shop ->
            val tabs = ModuleRegistry.bottomNavTabs(shop)
            assertEquals(
                listOf(BottomNavTab.HOME, BottomNavTab.ITEMS, BottomNavTab.CUSTOMERS, BottomNavTab.MORE),
                tabs
            )
            assertFalse(BottomNavTab.MEMBERS in tabs)
            assertFalse(BottomNavTab.COLLECT in tabs)
            assertFalse(BottomNavTab.PAYMENTS in tabs)
        }
    }

    @Test
    fun `allowedModules enforces 13 for gym, 7 for tuition, and 0 for shop types`() {
        assertEquals(13, ModuleRegistry.allowedModules(BusinessType.GYM).size)
        assertEquals(OptionalModule.entries.toSet(), ModuleRegistry.allowedModules(BusinessType.GYM))

        val tuitionAllowed = ModuleRegistry.allowedModules(BusinessType.TUITION)
        assertEquals(
            setOf(
                OptionalModule.ATTENDANCE,
                OptionalModule.BATCHES,
                OptionalModule.ENQUIRIES,
                OptionalModule.EXPENSES,
                OptionalModule.RENEWAL,
                OptionalModule.LATE_FEE,
                OptionalModule.BIRTHDAYS
            ),
            tuitionAllowed
        )
        assertFalse(ModuleRegistry.isModuleAllowed(BusinessType.TUITION, OptionalModule.FREEZE))
        assertFalse(ModuleRegistry.isModuleAllowed(BusinessType.TUITION, OptionalModule.TRAINERS))
        assertFalse(ModuleRegistry.isModuleAllowed(BusinessType.TUITION, OptionalModule.MEASUREMENTS))
        assertFalse(ModuleRegistry.isModuleAllowed(BusinessType.TUITION, OptionalModule.PRODUCTS))
        assertFalse(ModuleRegistry.isModuleAllowed(BusinessType.TUITION, OptionalModule.EXTRAS))
        assertFalse(ModuleRegistry.isModuleAllowed(BusinessType.TUITION, OptionalModule.REFERRAL))

        listOf(BusinessType.PHARMACY, BusinessType.GROCERY, BusinessType.ELECTRONICS).forEach { shop ->
            assertTrue(ModuleRegistry.allowedModules(shop).isEmpty())
            OptionalModule.entries.forEach { mod ->
                assertFalse("Shop $shop must not allow $mod", ModuleRegistry.isModuleAllowed(shop, mod))
            }
        }
    }

    @Test
    fun `guardRouteKey blocks cross business routes and staff restricted routes to home`() {
        listOf(BusinessType.PHARMACY, BusinessType.GROCERY, BusinessType.ELECTRONICS).forEach { shop ->
            assertEquals("shop_items", ModuleRegistry.guardRouteKey("shop_items", shop))
            assertEquals("shop_customers", ModuleRegistry.guardRouteKey("shop_customers", shop))
            assertEquals("home", ModuleRegistry.guardRouteKey("members", shop))
            assertEquals("home", ModuleRegistry.guardRouteKey("collect", shop))
            assertEquals("home", ModuleRegistry.guardRouteKey("payments", shop))
            assertEquals("home", ModuleRegistry.guardRouteKey("plans", shop))
            assertEquals("home", ModuleRegistry.guardRouteKey("reports", shop))
            assertEquals("home", ModuleRegistry.guardRouteKey("due_list", shop))
            OptionalModule.entries.forEach { mod ->
                assertEquals("home", ModuleRegistry.guardRouteKey("module:${mod.key}", shop))
            }
        }

        // Tuition allows student/fee routes and 7 tuition modules, blocks shop & 6 gym-only modules
        assertEquals("home", ModuleRegistry.guardRouteKey("shop_items", BusinessType.TUITION))
        assertEquals("home", ModuleRegistry.guardRouteKey("shop_customers", BusinessType.TUITION))
        assertEquals("home", ModuleRegistry.guardRouteKey("module:freeze", BusinessType.TUITION))
        assertEquals("home", ModuleRegistry.guardRouteKey("module:trainers", BusinessType.TUITION))
        assertEquals("home", ModuleRegistry.guardRouteKey("module:measurements", BusinessType.TUITION))
        assertEquals("home", ModuleRegistry.guardRouteKey("module:products", BusinessType.TUITION))
        assertEquals("home", ModuleRegistry.guardRouteKey("module:extras", BusinessType.TUITION))
        assertEquals("home", ModuleRegistry.guardRouteKey("module:referral", BusinessType.TUITION))
        assertEquals("module:batches", ModuleRegistry.guardRouteKey("module:batches", BusinessType.TUITION))
        assertEquals("plans", ModuleRegistry.guardRouteKey("plans", BusinessType.TUITION, isStaffMode = false))
        assertEquals("home", ModuleRegistry.guardRouteKey("plans", BusinessType.TUITION, isStaffMode = true))
        assertEquals("home", ModuleRegistry.guardRouteKey("reports", BusinessType.TUITION, isStaffMode = true))

        // Gym blocks shop routes and enforces staff lock
        assertEquals("home", ModuleRegistry.guardRouteKey("shop_items", BusinessType.GYM))
        assertEquals("home", ModuleRegistry.guardRouteKey("shop_customers", BusinessType.GYM))
        assertEquals("module:trainers", ModuleRegistry.guardRouteKey("module:trainers", BusinessType.GYM))
        assertEquals("home", ModuleRegistry.guardRouteKey("plans", BusinessType.GYM, isStaffMode = true))
        assertEquals("home", ModuleRegistry.guardRouteKey("reports", BusinessType.GYM, isStaffMode = true))
    }

    @Test
    fun `reports, settings, backup, templates, csv and notifications are isolated per business type`() {
        assertEquals(ReportType.entries.toSet(), ModuleRegistry.allowedReportTypes(BusinessType.GYM))
        assertFalse(ReportType.TRAINERS in ModuleRegistry.allowedReportTypes(BusinessType.TUITION))
        assertEquals(6, ModuleRegistry.allowedReportTypes(BusinessType.TUITION).size)
        assertTrue(ModuleRegistry.allowedReportTypes(BusinessType.PHARMACY).isEmpty())

        assertEquals(setOf(SearchScope.MEMBERS, SearchScope.PAYMENTS), ModuleRegistry.allowedSearchScopes(BusinessType.GYM))
        assertEquals(setOf(SearchScope.SHOP_ITEMS, SearchScope.SHOP_CUSTOMERS), ModuleRegistry.allowedSearchScopes(BusinessType.GROCERY))

        assertEquals(setOf(BackupSection.GYM_TUITION_CORE, BackupSection.GYM_MODULES), ModuleRegistry.allowedBackupSections(BusinessType.GYM))
        assertEquals(setOf(BackupSection.GYM_TUITION_CORE, BackupSection.TUITION_MODULES), ModuleRegistry.allowedBackupSections(BusinessType.TUITION))
        assertEquals(setOf(BackupSection.SHOP_DATA), ModuleRegistry.allowedBackupSections(BusinessType.ELECTRONICS))

        assertTrue(ModuleRegistry.canUseMemberCsvImport(BusinessType.GYM))
        assertTrue(ModuleRegistry.canUseMemberCsvImport(BusinessType.TUITION))
        assertFalse(ModuleRegistry.canUseMemberCsvImport(BusinessType.PHARMACY))
        assertFalse(ModuleRegistry.canUseMemberCsvImport(BusinessType.GROCERY))
        assertFalse(ModuleRegistry.canUseMemberCsvImport(BusinessType.ELECTRONICS))

        assertEquals(TemplateType.entries.toList(), ModuleRegistry.allowedTemplateTypes(BusinessType.TUITION))
        assertTrue(ModuleRegistry.allowedTemplateTypes(BusinessType.PHARMACY).isEmpty())

        val shopSettings = ModuleRegistry.allowedSettingsSections(BusinessType.PHARMACY)
        assertFalse("FEATURES" in shopSettings)
        assertFalse("TEMPLATES" in shopSettings)
        assertFalse("REMINDERS" in shopSettings)
        assertTrue("PAYMENTS" in shopSettings)
        assertTrue("DATA" in shopSettings)

        assertEquals(listOf("backup_pharmacy"), ModuleRegistry.notificationChannels(BusinessType.PHARMACY))
        assertEquals(
            listOf("due_tuition", "overdue_tuition", "birthday_tuition", "backup_tuition"),
            ModuleRegistry.notificationChannels(BusinessType.TUITION)
        )
    }
}
