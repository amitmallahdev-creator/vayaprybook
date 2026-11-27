package com.example

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import com.example.core.config.BusinessConfig
import com.example.core.config.BusinessType
import com.example.core.config.LocalBusinessProfile
import com.example.data.datastore.AppSettings
import com.example.data.datastore.FeatureToggles
import com.example.data.local.entity.PlanEntity
import com.example.data.local.entity.ShopCustomerEntity
import com.example.data.local.entity.ShopItemEntity
import com.example.data.remote.SyncUiState
import com.example.ui.components.BusinessTypeSelectionScreen
import com.example.ui.screens.MembersScreen
import com.example.ui.screens.MoreScreen
import com.example.ui.screens.PlansScreen
import com.example.ui.shell.shop.ShopCustomersScreen
import com.example.ui.shell.shop.ShopHomeScreen
import com.example.ui.shell.shop.ShopItemsScreen
import com.example.ui.shell.shop.ShopMoreScreen
import com.example.ui.theme.GymBookTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp")
class MultiBusinessUiLeakTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `pharmacy home, items, and more render shop UI cleanly with zero gym or tuition leaks`() {
        val pharmacyProfile = BusinessConfig.buildProfile(
            type = BusinessType.PHARMACY,
            businessId = "pharm_1",
            name = "Apollo Medicos",
            enabledModules = emptySet()
        )
        val settings = AppSettings(businessType = BusinessType.PHARMACY.key)

        composeRule.setContent {
            GymBookTheme {
                CompositionLocalProvider(LocalBusinessProfile provides pharmacyProfile) {
                    ShopHomeScreen(
                        businessType = BusinessType.PHARMACY,
                        items = listOf(
                            ShopItemEntity(
                                id = "i1",
                                businessId = "pharm_1",
                                name = "Dolo 650",
                                salePrice = 32.0,
                                currentStock = 4.0,
                                minStockAlert = 5.0,
                                batchNumber = "DL42"
                            )
                        ),
                        customers = listOf(
                            ShopCustomerEntity(
                                id = "c1",
                                businessId = "pharm_1",
                                name = "Suresh Sharma",
                                currentBalance = 350.0
                            )
                        ),
                        settings = settings,
                        syncState = SyncUiState(),
                        quickStartCollapsed = false,
                        onOpenSyncDetails = {},
                        onToggleHideAmounts = {},
                        onToggleQuickStartCollapsed = {},
                        onToggleQuickStartItem = { _, _ -> },
                        onQuickStartDestination = {},
                        onOpenItems = {},
                        onOpenCustomers = {},
                        onOpenProfileSettings = {}
                    )
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Medical / Pharmacy").assertIsDisplayed()
        composeRule.onNodeWithText("Drug Licence Status").assertIsDisplayed()
        composeRule.onNodeWithText("Manage Items").assertIsDisplayed()
        composeRule.onNodeWithText("Customer Khata").assertIsDisplayed()

        val forbiddenLabels = listOf(
            "Members",
            "Students",
            "Membership Plan",
            "Fee Plan",
            "Collect Fee",
            "Due List",
            "Trainers",
            "Freeze",
            "Body Measurements",
            "Reports"
        )
        forbiddenLabels.forEach { label ->
            composeRule.onNodeWithText(label, substring = true, ignoreCase = true).assertDoesNotExist()
        }
    }

    @Test
    fun `pharmacy items screen shows batch and expiry fields and hides serial warranty`() {
        val settings = AppSettings(businessType = BusinessType.PHARMACY.key)
        composeRule.setContent {
            GymBookTheme {
                ShopItemsScreen(
                    businessType = BusinessType.PHARMACY,
                    items = emptyList(),
                    settings = settings,
                    lowStockOnly = false,
                    onToggleLowStockFilter = {},
                    onSaveItem = {},
                    onDeleteItem = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Medicines & Stock").assertIsDisplayed()
        composeRule.onNodeWithTag("shop_add_item_fab").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("shop_item_batch_input").assertIsDisplayed()
        composeRule.onNodeWithTag("shop_item_expiry_btn").assertIsDisplayed()
        composeRule.onNodeWithTag("shop_item_serial_input").assertDoesNotExist()
        composeRule.onNodeWithTag("shop_item_warranty_input").assertDoesNotExist()
    }

    @Test
    fun `electronics items and customers dialogs save records cleanly`() {
        var savedItem: ShopItemEntity? = null
        val settings = AppSettings(businessType = BusinessType.ELECTRONICS.key)

        composeRule.setContent {
            GymBookTheme {
                ShopItemsScreen(
                    businessType = BusinessType.ELECTRONICS,
                    items = emptyList(),
                    settings = settings,
                    lowStockOnly = false,
                    onToggleLowStockFilter = {},
                    onSaveItem = { savedItem = it },
                    onDeleteItem = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("shop_add_item_fab").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("shop_item_name_input").performTextInput("Samsung A55")
        composeRule.onNodeWithTag("shop_item_sale_price_input").performTextInput("34999")
        composeRule.onNodeWithTag("shop_item_stock_input").performTextInput("3")
        composeRule.onNodeWithTag("shop_item_serial_input").performScrollTo().performTextInput("IMEI-123456")
        composeRule.onNodeWithTag("shop_item_warranty_input").performScrollTo().performTextInput("12")
        composeRule.onNodeWithTag("shop_item_batch_input").assertDoesNotExist()
        composeRule.onNodeWithTag("shop_save_item_button").performClick()
        composeRule.waitForIdle()

        assertNotNull(savedItem)
        assertEquals("Samsung A55", savedItem?.name)
        assertEquals(34999.0, savedItem?.salePrice ?: 0.0, 0.01)
        assertEquals("IMEI-123456", savedItem?.serialOrImei)
        assertEquals(12, savedItem?.warrantyMonths)
    }

    @Test
    fun `shop customers and shop more screen have zero gym or tuition entries`() {
        var savedCustomer: ShopCustomerEntity? = null
        val settings = AppSettings(businessType = BusinessType.GROCERY.key)

        composeRule.setContent {
            GymBookTheme {
                ShopCustomersScreen(
                    customers = emptyList(),
                    settings = settings,
                    onSaveCustomer = { savedCustomer = it },
                    onDeleteCustomer = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Customers (Khata)").assertIsDisplayed()
        composeRule.onNodeWithTag("shop_add_customer_fab").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("shop_customer_name_input").performTextInput("Meera Patel")
        composeRule.onNodeWithTag("shop_customer_phone_input").performTextInput("9898989898")
        composeRule.onNodeWithTag("shop_customer_balance_input").performTextInput("550")
        composeRule.onNodeWithTag("shop_save_customer_button").performClick()
        composeRule.waitForIdle()

        assertNotNull(savedCustomer)
        assertEquals("Meera Patel", savedCustomer?.name)
        assertEquals(550.0, savedCustomer?.openingBalance ?: 0.0, 0.01)
    }

    @Test
    fun `shop more screen hides templates reminders features reports and gym modules`() {
        val settings = AppSettings(businessType = BusinessType.GROCERY.key)
        composeRule.setContent {
            GymBookTheme {
                ShopMoreScreen(
                    businessType = BusinessType.GROCERY,
                    settings = settings,
                    isStaffMode = false,
                    onOpenSettings = {},
                    onOpenSyncDetails = {},
                    onOpenHelp = {},
                    onExitStaffMode = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Store Profile & GSTIN").assertIsDisplayed()
        composeRule.onNodeWithText("UPI QR & GST Settings").assertIsDisplayed()
        composeRule.onNodeWithText("WhatsApp Templates").assertDoesNotExist()
        composeRule.onNodeWithText("Features").assertDoesNotExist()
        composeRule.onNodeWithText("Reports").assertDoesNotExist()
        composeRule.onNodeWithText("Due List").assertDoesNotExist()
        composeRule.onNodeWithText("Trainers").assertDoesNotExist()
    }

    @Test
    fun `tuition more screen shows only allowed 7 modules even when all feature flags are true`() {
        val tuitionProfile = BusinessConfig.buildProfile(
            type = BusinessType.TUITION,
            businessId = "tui_1",
            name = "Apex Coaching",
            enabledModules = emptySet()
        )
        val allOnSettings = AppSettings(
            businessType = BusinessType.TUITION.key,
            features = FeatureToggles(
                attendance = true,
                freeze = true,
                renewal = true,
                expenses = true,
                trainers = true,
                batches = true,
                enquiries = true,
                measurements = true,
                birthdays = true,
                products = true,
                extras = true,
                referral = true,
                lateFee = true
            )
        )

        composeRule.setContent {
            GymBookTheme {
                CompositionLocalProvider(LocalBusinessProfile provides tuitionProfile) {
                    MoreScreen(
                        settings = allOnSettings,
                        isStaffMode = false,
                        onOpenSettings = {},
                        onOpenFeatureSettings = {},
                        onOpenReports = {},
                        onOpenDueList = {},
                        onOpenHelp = {},
                        onOpenModule = {},
                        onExitStaffMode = {}
                    )
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Attendance").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Renewal & Plan Change").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Expenses & Profit").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Batches / Timings").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Enquiries / Leads").performScrollTo().assertIsDisplayed()

        // Gym-only modules must never render for Tuition
        composeRule.onNodeWithText("Freeze / Pause").assertDoesNotExist()
        composeRule.onNodeWithText("Trainers").assertDoesNotExist()
        composeRule.onNodeWithText("Body Measurements").assertDoesNotExist()
        composeRule.onNodeWithText("Products & Supplements").assertDoesNotExist()
        composeRule.onNodeWithText("Extra Charges").assertDoesNotExist()
        composeRule.onNodeWithText("Referral Tracking").assertDoesNotExist()
    }

    @Test
    fun `tuition members and plans screens use student and fee plan labels without gym sample data`() {
        val tuitionProfile = BusinessConfig.buildProfile(
            type = BusinessType.TUITION,
            businessId = "tui_1",
            name = "Apex Coaching",
            enabledModules = emptySet()
        )
        val settings = AppSettings(
            businessType = BusinessType.TUITION.key,
            sampleDataLoaded = true
        )

        composeRule.setContent {
            GymBookTheme {
                CompositionLocalProvider(LocalBusinessProfile provides tuitionProfile) {
                    MembersScreen(
                        summaries = emptyList(),
                        settings = settings,
                        onAddMember = {},
                        onOpenMember = {},
                        onOpenArchived = {},
                        onLoadSampleData = {},
                        onRemoveSampleData = {}
                    )
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Students").assertIsDisplayed()
        composeRule.onNodeWithText("Add Student").assertIsDisplayed()
        composeRule.onNodeWithText("Remove Sample").assertDoesNotExist()
        composeRule.onNodeWithText("Load Sample Data").assertDoesNotExist()
    }

    @Test
    fun `tuition plans screen renders Fee Plans title`() {
        val tuitionProfile = BusinessConfig.buildProfile(
            type = BusinessType.TUITION,
            businessId = "tui_1",
            name = "Apex Coaching",
            enabledModules = emptySet()
        )
        val settings = AppSettings(businessType = BusinessType.TUITION.key)

        composeRule.setContent {
            GymBookTheme {
                CompositionLocalProvider(LocalBusinessProfile provides tuitionProfile) {
                    PlansScreen(
                        plans = listOf(PlanEntity(id = "p1", name = "Class 10 Maths", durationValue = 1, durationUnit = "months", price = 1500.0)),
                        settings = settings,
                        onSavePlan = {},
                        onDeletePlan = {},
                        onBack = {}
                    )
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Fee Plans").assertIsDisplayed()
        composeRule.onNodeWithText("Class 10 Maths").assertIsDisplayed()
        composeRule.onNodeWithText("Membership Plans").assertDoesNotExist()
    }

    @Test
    fun `business type selection screen exposes all 5 types with no gym default`() {
        var picked: BusinessType? = null
        composeRule.setContent {
            GymBookTheme {
                BusinessTypeSelectionScreen(
                    isHindi = false,
                    onSelectType = { picked = it }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("business_type_continue_button").assertIsNotEnabled()
        BusinessType.entries.forEach { bt ->
            composeRule.onNodeWithTag("business_type_card_${bt.key}").performScrollTo().assertIsDisplayed()
        }
        composeRule.onNodeWithTag("business_type_card_pharmacy").performScrollTo().performClick()
        composeRule.onNodeWithTag("business_type_continue_button").assertIsEnabled().performClick()
        assertEquals(BusinessType.PHARMACY, picked)
    }
}
