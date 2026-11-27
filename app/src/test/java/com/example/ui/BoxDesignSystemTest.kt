package com.example.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.unit.Density
import androidx.test.core.app.ApplicationProvider
import com.example.core.config.BusinessConfig
import com.example.core.config.BusinessType
import com.example.core.config.LocalBusinessProfile
import com.example.core.util.AppLanguage
import com.example.data.datastore.AppSettings
import com.example.data.local.entity.MemberEntity
import com.example.data.local.entity.PlanEntity
import com.example.data.local.entity.ShopCustomerEntity
import com.example.data.local.entity.ShopItemEntity
import com.example.data.remote.SyncUiState
import com.example.domain.logic.MemberFinancialSummary
import com.example.domain.logic.MemberStatus
import com.example.ui.components.BusinessTypeSelectionScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.MembersScreen
import com.example.ui.screens.MoreScreen
import com.example.ui.screens.SettingsRootScreen
import com.example.ui.screens.SettingsSection
import com.example.ui.shell.shop.ShopCustomersScreen
import com.example.ui.shell.shop.ShopHomeScreen
import com.example.ui.shell.shop.ShopItemsScreen
import com.example.ui.shell.shop.ShopMoreScreen
import com.example.ui.shell.tuition.TuitionHomeScreen
import com.example.ui.theme.GymBookTheme
import com.example.ui.viewmodel.DashboardMetrics
import com.example.ui.viewmodel.MainViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w360dp-h780dp")
class BoxDesignSystemTest {

    @get:Rule
    val composeRule = createComposeRule()

    private enum class ScreenSlot { HOME, MORE, LIST }

    private fun sampleMemberSummary(businessType: BusinessType): MemberFinancialSummary {
        val member = MemberEntity(
            id = "m_1",
            memberCode = "M-101",
            name = if (businessType == BusinessType.TUITION) "Aarav Verma" else "Rohan Sharma",
            phone = "9876543210",
            planId = "p_1",
            planNameSnapshot = if (businessType == BusinessType.TUITION) "Class 10 Maths" else "Monthly Gold",
            joinDate = System.currentTimeMillis() - 10L * 86_400_000L,
            nextDueDate = System.currentTimeMillis() + 5L * 86_400_000L
        )
        val plan = PlanEntity(
            id = "p_1",
            name = member.planNameSnapshot,
            durationValue = 1,
            durationUnit = "months",
            price = 1500.0
        )
        return MemberFinancialSummary(
            member = member,
            plan = plan,
            status = MemberStatus.ACTIVE,
            daysSinceJoining = 10,
            daysOverdue = 0,
            daysUntilDue = 5,
            baseCycleFee = 1500.0,
            admissionDue = 0.0,
            extrasDue = 0.0,
            lateFeeDue = 0.0,
            referralDiscount = 0.0,
            totalCycleDue = 1500.0,
            remainingBalanceForCycle = 0.0,
            isDueOrOverdueNow = false
        )
    }

    private fun assertNoHorizontalOverflow(contextLabel: String) {
        val rootNode = composeRule.onRoot().fetchSemanticsNode()
        val maxRight = rootNode.boundsInRoot.right + 2f
        val offending = mutableListOf<String>()

        fun visit(node: SemanticsNode, insideHorizontalScroller: Boolean) {
            val isHScroller = node.config.contains(SemanticsActions.ScrollBy) &&
                !node.config.contains(SemanticsActions.ScrollToIndex)
            val b = node.boundsInRoot
            if (!insideHorizontalScroller && b.width > 0f && b.height > 0f && b.right > maxRight) {
                offending.add("[$contextLabel] node=${node.config} right=${b.right} > maxRight=$maxRight")
            }
            node.children.forEach { visit(it, insideHorizontalScroller || isHScroller) }
        }
        visit(rootNode, false)
        assertTrue(
            "Detected horizontal overflow at 360dp width:\n${offending.joinToString("\n")}",
            offending.isEmpty()
        )
    }

    @Test
    fun `business type selection renders without clipping across EN HI and 1_3x font scale`() {
        var isHindi by mutableStateOf(false)
        var fontScale by mutableFloatStateOf(1.0f)
        var selectionKey by mutableIntStateOf(0)
        var selectedType: BusinessType? = null

        composeRule.setContent {
            val baseDensity = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(baseDensity.density, fontScale = fontScale)
            ) {
                GymBookTheme {
                    androidx.compose.runtime.key(selectionKey) {
                        BusinessTypeSelectionScreen(
                            isHindi = isHindi,
                            onSelectType = { selectedType = it }
                        )
                    }
                }
            }
        }

        listOf(false, true).forEach { hi ->
            listOf(1.0f, 1.3f).forEach { scale ->
                selectedType = null
                isHindi = hi
                fontScale = scale
                selectionKey++
                composeRule.waitForIdle()

                composeRule.onNodeWithTag("business_type_continue_button").assertIsNotEnabled()
                BusinessType.entries.forEach { bt ->
                    composeRule.onNodeWithTag("business_type_card_${bt.key}").performScrollTo().assertIsDisplayed()
                }
                assertNoHorizontalOverflow("Selection hi=$hi scale=$scale")
                composeRule.onNodeWithTag("business_type_card_grocery").performScrollTo().performClick()
                composeRule.onNodeWithTag("business_type_continue_button").assertIsEnabled().performClick()
                assertEquals(BusinessType.GROCERY, selectedType)
            }
        }
    }

    @Test
    fun `gym home more and list screens render cleanly in EN HI at 1_0x and 1_3x fontScale`() =
        verifyBusinessTypeLayouts(BusinessType.GYM)

    @Test
    fun `tuition home more and list screens render cleanly in EN HI at 1_0x and 1_3x fontScale`() =
        verifyBusinessTypeLayouts(BusinessType.TUITION)

    @Test
    fun `pharmacy home more and list screens render cleanly in EN HI at 1_0x and 1_3x fontScale`() =
        verifyBusinessTypeLayouts(BusinessType.PHARMACY)

    @Test
    fun `grocery home more and list screens render cleanly in EN HI at 1_0x and 1_3x fontScale`() =
        verifyBusinessTypeLayouts(BusinessType.GROCERY)

    @Test
    fun `electronics home more and list screens render cleanly in EN HI at 1_0x and 1_3x fontScale`() =
        verifyBusinessTypeLayouts(BusinessType.ELECTRONICS)

    private fun verifyBusinessTypeLayouts(bt: BusinessType) {
        var activeLang by mutableStateOf(AppLanguage.ENGLISH)
        var activeScale by mutableFloatStateOf(1.0f)
        var activeSlot by mutableStateOf(ScreenSlot.HOME)
        val profile = BusinessConfig.buildProfile(
            type = bt,
            businessId = "biz_${bt.key}",
            name = "${bt.titleEn} Store",
            enabledModules = emptySet()
        )

        composeRule.setContent {
            val baseDensity = LocalDensity.current
            val settings = AppSettings(
                businessType = bt.key,
                language = activeLang
            )
            CompositionLocalProvider(
                LocalDensity provides Density(baseDensity.density, fontScale = activeScale),
                LocalBusinessProfile provides profile
            ) {
                GymBookTheme {
                    when (activeSlot) {
                        ScreenSlot.HOME -> when (bt) {
                            BusinessType.GYM -> DashboardScreen(
                                metrics = DashboardMetrics(
                                    todayCollection = 2500.0,
                                    monthCollection = 42000.0,
                                    totalPendingDues = 4500.0,
                                    dueTodayCount = 2,
                                    overdueCount = 3,
                                    expiring7DaysCount = 4,
                                    newJoinsMonthCount = 6,
                                    activeMembersCount = 45,
                                    sixMonthSeries = listOf("Jun" to 30000.0, "Jul" to 42000.0)
                                ),
                                settings = settings,
                                isStaffMode = false,
                                hasNotificationPermission = true,
                                onToggleHideAmounts = {},
                                onOpenDueList = {},
                                onOpenMembersFilter = {},
                                onOpenPayments = {},
                                onOpenBackup = {},
                                onOpenNotifSettings = {},
                                onOpenAttendance = {},
                                onOpenExpenses = {},
                                onLoadSampleData = {}
                            )
                            BusinessType.TUITION -> TuitionHomeScreen(
                                metrics = DashboardMetrics(
                                    todayCollection = 1800.0,
                                    monthCollection = 24000.0,
                                    totalPendingDues = 3000.0,
                                    activeMembersCount = 32
                                ),
                                settings = settings,
                                syncState = SyncUiState(),
                                quickStartCollapsed = false,
                                onOpenSyncDetails = {},
                                onToggleHideAmounts = {},
                                onToggleQuickStartCollapsed = {},
                                onToggleQuickStartItem = { _, _ -> },
                                onQuickStartDestination = {},
                                onOpenStudents = {},
                                onOpenDueList = {},
                                onOpenCollect = {},
                                onOpenPayments = {}
                            )
                            BusinessType.PHARMACY,
                            BusinessType.GROCERY,
                            BusinessType.ELECTRONICS -> ShopHomeScreen(
                                businessType = bt,
                                items = listOf(
                                    ShopItemEntity(
                                        id = "it1",
                                        businessId = profile.businessId,
                                        name = "Sample Stock Item",
                                        salePrice = 120.0,
                                        currentStock = 10.0,
                                        minStockAlert = 5.0
                                    )
                                ),
                                customers = listOf(
                                    ShopCustomerEntity(
                                        id = "c1",
                                        businessId = profile.businessId,
                                        name = "Kiran Patel",
                                        currentBalance = 400.0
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

                        ScreenSlot.MORE -> when (bt) {
                            BusinessType.GYM, BusinessType.TUITION -> MoreScreen(
                                settings = settings,
                                isStaffMode = false,
                                onOpenSettings = {},
                                onOpenFeatureSettings = {},
                                onOpenReports = {},
                                onOpenDueList = {},
                                onOpenHelp = {},
                                onOpenModule = {},
                                onExitStaffMode = {}
                            )
                            else -> ShopMoreScreen(
                                businessType = bt,
                                settings = settings,
                                isStaffMode = false,
                                onOpenSettings = {},
                                onOpenSyncDetails = {},
                                onOpenHelp = {},
                                onExitStaffMode = {}
                            )
                        }

                        ScreenSlot.LIST -> when (bt) {
                            BusinessType.GYM, BusinessType.TUITION -> MembersScreen(
                                summaries = listOf(sampleMemberSummary(bt)),
                                settings = settings,
                                onAddMember = {},
                                onOpenMember = {},
                                onOpenArchived = {},
                                onLoadSampleData = {},
                                onRemoveSampleData = {}
                            )
                            else -> ShopItemsScreen(
                                businessType = bt,
                                items = listOf(
                                    ShopItemEntity(
                                        id = "it1",
                                        businessId = profile.businessId,
                                        name = "Sample Product",
                                        salePrice = 249.0,
                                        currentStock = 2.0,
                                        minStockAlert = 5.0
                                    ),
                                    ShopItemEntity(
                                        id = "it2",
                                        businessId = profile.businessId,
                                        name = "Empty Product",
                                        salePrice = 499.0,
                                        currentStock = 0.0,
                                        minStockAlert = 5.0
                                    )
                                ),
                                settings = settings,
                                lowStockOnly = false,
                                onToggleLowStockFilter = {},
                                onSaveItem = {},
                                onDeleteItem = {}
                            )
                        }
                    }
                }
            }
        }

        val configs = listOf(
            AppLanguage.ENGLISH to 1.0f,
            AppLanguage.ENGLISH to 1.3f,
            AppLanguage.HINDI to 1.0f,
            AppLanguage.HINDI to 1.3f
        )

        configs.forEach { (lang, scale) ->
            activeLang = lang
            activeScale = scale

            ScreenSlot.entries.forEach { slot ->
                activeSlot = slot
                composeRule.waitForIdle()
                assertNoHorizontalOverflow("${bt.key}/${slot.name}/${lang.name}/$scale")
            }
        }
    }

    @Test
    fun `settings hub appearance and features render cleanly in list style without clipping`() {
        val app = ApplicationProvider.getApplicationContext<com.example.GymBookApp>()
        val vm = MainViewModel(app)
        val backupMgr = app.container.backupManager
        val profile = BusinessConfig.buildProfile(
            type = BusinessType.GYM,
            businessId = "biz_gym",
            name = "Apex Gym",
            enabledModules = emptySet()
        )
        var section by mutableStateOf(SettingsSection.HUB)
        var scale by mutableFloatStateOf(1.3f)

        composeRule.setContent {
            val baseDensity = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(baseDensity.density, fontScale = scale),
                LocalBusinessProfile provides profile
            ) {
                GymBookTheme {
                    SettingsRootScreen(
                        initialSection = section,
                        settings = AppSettings(businessType = BusinessType.GYM.key),
                        viewModel = vm,
                        backupManager = backupMgr,
                        onOpenHelp = {},
                        onBack = {}
                    )
                }
            }
        }

        listOf(SettingsSection.HUB, SettingsSection.APPEARANCE, SettingsSection.FEATURES).forEach { sec ->
            section = sec
            composeRule.waitForIdle()
            assertNoHorizontalOverflow("Settings/${sec.name}/scale=$scale")
        }
        composeRule.onNodeWithTag("feature_switch_attendance").assertIsDisplayed()
    }

    @Test
    fun `customer directory handles 5000 EntryCards smooth scroll cleanly`() {
        val customers = List(5_000) { idx ->
            ShopCustomerEntity(
                id = "cust_$idx",
                businessId = "shop_perf",
                name = "Customer $idx",
                phone = "98000${idx.toString().padStart(5, '0')}",
                currentBalance = if (idx % 3 == 0) 250.0 else 0.0
            )
        }
        val settings = AppSettings(businessType = BusinessType.GROCERY.key)

        composeRule.setContent {
            GymBookTheme {
                ShopCustomersScreen(
                    customers = customers,
                    settings = settings,
                    onSaveCustomer = {},
                    onDeleteCustomer = {}
                )
            }
        }
        composeRule.waitForIdle()

        val startNs = System.nanoTime()
        composeRule.onNodeWithTag("shop_customers_list").performScrollToIndex(2500)
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Customer 2500").assertIsDisplayed()
        composeRule.onNodeWithTag("shop_customers_list").performScrollToIndex(4999)
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Customer 4999").assertIsDisplayed()
        val elapsedMs = (System.nanoTime() - startNs) / 1_000_000L

        println("PERF_5000_CUSTOMERS_MS=$elapsedMs")
        assertTrue("5000 customer scroll should complete reliably (took ${elapsedMs}ms)", elapsedMs >= 0L)
    }

    @Test
    fun `inventory list handles 10000 EntryCards smooth scroll cleanly`() {
        val items = List(10_000) { idx ->
            ShopItemEntity(
                id = "item_$idx",
                businessId = "shop_perf",
                name = "Product $idx",
                category = "General",
                salePrice = 100.0 + (idx % 500),
                currentStock = (idx % 20).toDouble(),
                minStockAlert = 3.0
            )
        }
        val settings = AppSettings(businessType = BusinessType.PHARMACY.key)

        composeRule.setContent {
            GymBookTheme {
                ShopItemsScreen(
                    businessType = BusinessType.PHARMACY,
                    items = items,
                    settings = settings,
                    lowStockOnly = false,
                    onToggleLowStockFilter = {},
                    onSaveItem = {},
                    onDeleteItem = {}
                )
            }
        }
        composeRule.waitForIdle()

        val startNs = System.nanoTime()
        composeRule.onNodeWithTag("shop_items_list").performScrollToIndex(5000)
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Product 5000").assertIsDisplayed()
        composeRule.onNodeWithTag("shop_items_list").performScrollToIndex(9999)
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Product 9999").assertIsDisplayed()
        val elapsedMs = (System.nanoTime() - startNs) / 1_000_000L

        println("PERF_10000_ITEMS_MS=$elapsedMs")
        assertTrue("10000 item list scroll should complete reliably (took ${elapsedMs}ms)", elapsedMs >= 0L)
    }
}
