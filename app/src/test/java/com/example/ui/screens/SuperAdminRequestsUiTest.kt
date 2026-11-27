package com.example.ui.screens

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTextInput
import com.example.data.remote.AccessRequestDoc
import com.example.data.remote.AppConfigDoc
import com.example.data.remote.GymDoc
import com.example.ui.theme.GymBookTheme
import com.example.ui.viewmodel.CloudUiState
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Date

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp")
class SuperAdminRequestsUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun sampleSuperAdminState(): CloudUiState.SuperAdmin {
        val now = System.currentTimeMillis()
        val gyms = listOf(
            GymDoc(
                id = "gym_1",
                name = "Alpha Gym",
                ownerEmail = "alpha@gym.in",
                status = "active",
                paidUntil = Timestamp(Date(now + 20L * 86_400_000L)),
                plan = "monthly"
            ),
            GymDoc(
                id = "gym_2",
                name = "Beta Expiring Gym",
                ownerEmail = "beta@gym.in",
                status = "active",
                paidUntil = Timestamp(Date(now + 3L * 86_400_000L)),
                plan = "trial"
            ),
            GymDoc(
                id = "gym_3",
                name = "Gamma Suspended",
                ownerEmail = "gamma@gym.in",
                status = "suspended",
                paidUntil = Timestamp(Date(now + 10L * 86_400_000L)),
                plan = "yearly"
            )
        )
        val requests = listOf(
            AccessRequestDoc(
                id = "req_1",
                uid = "req_1",
                name = "Rohan Mehta",
                gymName = "Power Zone",
                phone = "9876543210",
                city = "Indore",
                email = "rohan@gym.in",
                referralCode = "IRON100",
                status = "pending",
                createdAt = Timestamp(Date(now - 3600_000L))
            ),
            AccessRequestDoc(
                id = "req_2",
                uid = "req_2",
                name = "Sameer Khan",
                gymName = "Fit Life",
                phone = "9811122233",
                city = "Jaipur",
                email = "sameer@gym.in",
                referralCode = "BADCODE",
                status = "pending",
                createdAt = Timestamp(Date(now - 7200_000L))
            )
        )
        return CloudUiState.SuperAdmin(
            email = "admin@gymbook.in",
            config = AppConfigDoc(trialDays = 14L),
            gyms = gyms,
            pendingRequestsCount = 2,
            accessRequests = requests,
            referralCodeGymNames = mapOf("IRON100" to "Alpha Gym")
        )
    }

    @Test
    fun summaryCards_filterGymsAndOpenRequestsTab() {
        composeRule.setContent {
            GymBookTheme {
                SuperAdminDashboardContent(
                    state = sampleSuperAdminState(),
                    isBusy = false,
                    statusMessage = null
                )
            }
        }
        composeRule.waitForIdle()

        // Tap Suspended summary card -> filters to Gamma Suspended and shows Clear filter chip
        composeRule.onNodeWithTag("summary_card_suspended").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("clear_gym_filter_chip").assertIsDisplayed()
        composeRule.onNodeWithText("Gamma Suspended").assertIsDisplayed()
        composeRule.onNodeWithText("Alpha Gym").assertDoesNotExist()

        // Tap Clear chip -> restores all gyms
        composeRule.onNodeWithTag("clear_gym_filter_chip").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("clear_gym_filter_chip").assertDoesNotExist()
        composeRule.onNodeWithText("Alpha Gym").assertIsDisplayed()

        // Tap Expiring 7d card -> shows Beta Expiring Gym
        composeRule.onNodeWithTag("summary_card_expiring").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Beta Expiring Gym").assertIsDisplayed()
        composeRule.onNodeWithText("Alpha Gym").assertDoesNotExist()

        // Tap Pending Requests summary card -> switches to Requests tab
        composeRule.onNodeWithTag("summary_card_pending_requests").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Power Zone").assertIsDisplayed()
        composeRule.onNodeWithText("Referring gym: Alpha Gym").assertIsDisplayed()
        composeRule.onNodeWithTag("requests_lazy_column").performScrollToIndex(2)
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Code not found").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun pendingRequestButtons_approveAndRejectRespondReliablyToTaps() {
        var approvedUid: String? = null
        var approvedGymName: String? = null
        var rejectedUid: String? = null
        var rejectedReason: String? = null

        composeRule.setContent {
            GymBookTheme {
                SuperAdminDashboardContent(
                    state = sampleSuperAdminState(),
                    isBusy = false,
                    statusMessage = null,
                    onApproveRequest = { req, gymName, _, _, _, _, _, onDone ->
                        approvedUid = req.uid
                        approvedGymName = gymName
                        onDone()
                    },
                    onRejectRequest = { req, reason, onDone ->
                        rejectedUid = req.uid
                        rejectedReason = reason
                        onDone()
                    }
                )
            }
        }
        composeRule.waitForIdle()

        // Open Requests tab via summary card
        composeRule.onNodeWithTag("summary_card_pending_requests").performClick()
        composeRule.waitForIdle()

        // Assert Approve & Reject buttons exist, are enabled, and respond to taps
        val approveBtn = composeRule.onNodeWithTag("approve_request_button_req_1")
        val rejectBtn = composeRule.onNodeWithTag("reject_request_button_req_1")
        approveBtn.assertIsDisplayed().assertIsEnabled()
        rejectBtn.assertIsDisplayed().assertIsEnabled()

        // Tap Approve -> prefilled dialog opens -> tap Create gym
        approveBtn.performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("create_gym_confirm_button").assertIsDisplayed().assertIsEnabled()
        composeRule.onNodeWithTag("create_gym_confirm_button").performClick()
        composeRule.waitForIdle()
        assertEquals("req_1", approvedUid)
        assertEquals("Power Zone", approvedGymName)

        // Tap Reject on second request -> dialog opens -> enter optional reason -> confirm reject
        composeRule.onNodeWithTag("requests_lazy_column").performScrollToIndex(2)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("reject_request_button_req_2").performScrollTo().assertIsEnabled().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("reject_reason_input").performTextInput("Wrong phone")
        composeRule.onNodeWithTag("confirm_reject_button").assertIsEnabled().performClick()
        composeRule.waitForIdle()
        assertEquals("req_2", rejectedUid)
        assertTrue(rejectedReason == "Wrong phone")
    }

    @Test
    fun businessTypeFilterChips_filterBusinessesByType() {
        val now = System.currentTimeMillis()
        val mixedGyms = listOf(
            GymDoc(
                id = "gym_a",
                name = "Iron Club",
                ownerEmail = "iron@biz.in",
                status = "active",
                businessType = "gym",
                paidUntil = Timestamp(Date(now + 15L * 86_400_000L)),
                plan = "monthly"
            ),
            GymDoc(
                id = "gym_b",
                name = "Bright Tuition",
                ownerEmail = "bright@biz.in",
                status = "trial",
                businessType = "tuition",
                paidUntil = Timestamp(Date(now + 10L * 86_400_000L)),
                plan = "trial"
            )
        )
        val state = sampleSuperAdminState().copy(gyms = mixedGyms)
        composeRule.setContent {
            GymBookTheme {
                SuperAdminDashboardContent(
                    state = state,
                    isBusy = false,
                    statusMessage = null
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Iron Club").assertIsDisplayed()
        composeRule.onNodeWithText("Bright Tuition").assertIsDisplayed()

        composeRule.onNodeWithTag("btype_filter_tuition").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Bright Tuition").assertIsDisplayed()
        composeRule.onNodeWithText("Iron Club").assertDoesNotExist()

        composeRule.onNodeWithTag("btype_filter_all").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Iron Club").assertIsDisplayed()
    }
}
