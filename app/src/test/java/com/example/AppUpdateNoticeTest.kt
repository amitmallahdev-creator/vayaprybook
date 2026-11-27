package com.example

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.example.core.config.BusinessType
import com.example.core.config.ModuleRegistry
import com.example.data.datastore.GymPreferencesDataStore
import com.example.data.remote.AppConfigDoc
import com.example.data.remote.AppUpdateEvaluator
import com.example.data.remote.AppUpdateNotice
import com.example.data.remote.ManualUpdateCheckStatus
import com.example.ui.screens.AboutSettingsScreen
import com.example.ui.screens.InAppUpdateNoticeDialog
import com.example.ui.theme.GymBookTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp")
class AppUpdateNoticeTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val httpsUrl = "https://play.google.com/store/apps/details?id=com.amitmallah.gymbook"

    @Test
    fun optionalUpdate_evaluatesCorrectly_andSelectsLanguageChangelog() {
        val now = 1_750_000_000_000L
        val config = AppConfigDoc(
            latestVersionCode = 10L,
            minVersionCode = 8L,
            latestVersionName = "3.6",
            changelog_en = "Faster reports & bug fixes",
            changelog_hi = "तेज़ रिपोर्ट और बग सुधार",
            updateUrl = httpsUrl
        )

        val enNotice = AppUpdateEvaluator.evaluate(
            config = config,
            installedVersionCode = 9,
            isHindi = false,
            lastDismissedAtMillis = 0L,
            nowMillis = now
        )
        assertTrue(enNotice is AppUpdateNotice.Optional)
        enNotice as AppUpdateNotice.Optional
        assertEquals(10, enNotice.versionCode)
        assertEquals("3.6", enNotice.versionName)
        assertEquals("Faster reports & bug fixes", enNotice.changelog)
        assertEquals(httpsUrl, enNotice.updateUrl)

        val hiNotice = AppUpdateEvaluator.evaluate(
            config = config,
            installedVersionCode = 9,
            isHindi = true,
            lastDismissedAtMillis = 0L,
            nowMillis = now
        ) as AppUpdateNotice.Optional
        assertEquals("तेज़ रिपोर्ट और बग सुधार", hiNotice.changelog)

        // Up-to-date installed version produces null
        val upToDate = AppUpdateEvaluator.evaluate(
            config = config,
            installedVersionCode = 10,
            isHindi = false,
            lastDismissedAtMillis = 0L,
            nowMillis = now
        )
        assertNull(upToDate)
    }

    @Test
    fun forcedUpdate_triggersWhenInstalledBelowMinVersion_andIgnoresSnooze() {
        val now = 1_750_000_000_000L
        val config = AppConfigDoc(
            latestVersionCode = 12L,
            minVersionCode = 10L,
            latestVersionName = "4.0",
            changelog_en = "Critical security update",
            changelog_hi = "जरूरी सुरक्षा अपडेट",
            updateUrl = httpsUrl
        )

        val notice = AppUpdateEvaluator.evaluate(
            config = config,
            installedVersionCode = 9,
            isHindi = false,
            lastDismissedAtMillis = now - 60_000L, // snoozed 1 minute ago
            nowMillis = now
        )
        assertTrue(notice is AppUpdateNotice.Force)
        notice as AppUpdateNotice.Force
        assertEquals(10, notice.versionCode)
        assertEquals("4.0", notice.versionName)
        assertEquals("Critical security update", notice.changelog)
    }

    @Test
    fun twentyFourHourLimit_governsBackgroundInterval_andLaterSnooze() = runBlocking {
        val t0 = 1_750_000_000_000L
        val day = AppUpdateEvaluator.ONE_DAY_MS

        // Background check cadence (once every 24h)
        assertTrue(AppUpdateEvaluator.shouldRunBackgroundCheck(0L, t0))
        assertFalse(AppUpdateEvaluator.shouldRunBackgroundCheck(t0, t0 + day - 1_000L))
        assertTrue(AppUpdateEvaluator.shouldRunBackgroundCheck(t0, t0 + day))

        // "Baad me" snooze (24h suppression for optional updates)
        val config = AppConfigDoc(
            latestVersionCode = 11L,
            minVersionCode = 1L,
            latestVersionName = "3.7",
            changelog_en = "Improvements",
            updateUrl = httpsUrl
        )
        assertNull(
            AppUpdateEvaluator.evaluate(
                config = config,
                installedVersionCode = 9,
                isHindi = false,
                lastDismissedAtMillis = t0,
                nowMillis = t0 + day - 5_000L,
                bypassSnooze = false
            )
        )
        assertTrue(
            AppUpdateEvaluator.evaluate(
                config = config,
                installedVersionCode = 9,
                isHindi = false,
                lastDismissedAtMillis = t0,
                nowMillis = t0 + day,
                bypassSnooze = false
            ) is AppUpdateNotice.Optional
        )
        // Manual "Check for updates" bypasses 24h snooze
        assertTrue(
            AppUpdateEvaluator.evaluate(
                config = config,
                installedVersionCode = 9,
                isHindi = false,
                lastDismissedAtMillis = t0,
                nowMillis = t0 + 1_000L,
                bypassSnooze = true
            ) is AppUpdateNotice.Optional
        )

        // Verify DataStore persistence & preservation across gym switch
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = GymPreferencesDataStore(context)
        prefs.setLastUpdateCheckMillis(t0)
        prefs.setUpdateDismissedAtMillis(t0 + 123L)
        assertEquals(t0, prefs.getLastUpdateCheckMillis())
        assertEquals(t0 + 123L, prefs.getUpdateDismissedAtMillis())

        prefs.resetLocalDataOnlyForGymSwitch("gym_new", BusinessType.GYM.key)
        assertEquals(t0, prefs.getLastUpdateCheckMillis())
        assertEquals(t0 + 123L, prefs.getUpdateDismissedAtMillis())
    }

    @Test
    fun malformedValuesAndUnsafeUrls_neverCrash_andBlockUnsafeIntents() {
        val malformed = mapOf<String, Any?>(
            "latestVersionCode" to "999", // wrong type (string instead of int/long)
            "minVersionCode" to true,     // wrong type (boolean)
            "latestVersionName" to 12345, // wrong type
            "changelog_en" to listOf("a", "b"),
            "changelog_hi" to null,
            "updateUrl" to "http://insecure.example.com/app.apk",
            "autoApprove" to "yes"
        )
        val parsed = AppUpdateEvaluator.parseAppConfigMap("app", malformed)
        assertEquals(0L, parsed.latestVersionCode)
        assertEquals(0L, parsed.minVersionCode)
        assertEquals("", parsed.latestVersionName)
        assertEquals("", parsed.changelog_en)
        assertEquals("", parsed.updateUrl)
        assertTrue(parsed.autoApprove)

        // Negative or non-positive numbers are ignored safely
        val negativeParsed = AppUpdateEvaluator.parseAppConfigMap(
            "app",
            mapOf("latestVersionCode" to -5L, "minVersionCode" to 0L, "updateUrl" to httpsUrl)
        )
        assertEquals(0L, negativeParsed.latestVersionCode)
        assertEquals(0L, negativeParsed.minVersionCode)
        assertNull(
            AppUpdateEvaluator.evaluate(
                config = negativeParsed,
                installedVersionCode = 9,
                isHindi = false,
                lastDismissedAtMillis = 0L,
                nowMillis = 1_750_000_000_000L
            )
        )

        // Unsafe URL schemes rejected even if minVersionCode > installedVersionCode
        val badUrls = listOf(
            "",
            "http://example.com/update.apk",
            "javascript:alert(1)",
            "file:///sdcard/app.apk",
            "intent://scan/#Intent;end",
            "https://example.com/with space"
        )
        badUrls.forEach { bad ->
            assertNull("Expected null for unsafe URL: $bad", AppUpdateEvaluator.sanitizeHttpsUrl(bad))
            assertNull(AppUpdateEvaluator.buildUpdateViewIntent(bad))
            val unsafeForce = AppConfigDoc(minVersionCode = 99L, updateUrl = bad)
            assertNull(
                AppUpdateEvaluator.evaluate(
                    config = unsafeForce,
                    installedVersionCode = 9,
                    isHindi = false,
                    lastDismissedAtMillis = 0L,
                    nowMillis = 1_750_000_000_000L
                )
            )
        }

        // Valid HTTPS URL builds ACTION_VIEW Intent cleanly
        val intent = AppUpdateEvaluator.buildUpdateViewIntent("HTTPS://play.google.com/store/apps/details?id=com.example")
        assertNotNull(intent)
        assertEquals(Intent.ACTION_VIEW, intent!!.action)
        assertEquals("https", intent.data?.scheme)
    }

    @Test
    fun optionalUpdateDialogUi_rendersBackupReminderAndAllActions() {
        var openedUrl = ""
        var laterClicked = false
        var backupClicked = false

        composeRule.setContent {
            GymBookTheme {
                InAppUpdateNoticeDialog(
                    notice = AppUpdateNotice.Optional(
                        versionCode = 10,
                        versionName = "3.6",
                        changelog = "New GST invoice improvements",
                        updateUrl = httpsUrl
                    ),
                    onUpdateClick = { openedUrl = it },
                    onLaterClick = { laterClicked = true },
                    onOpenBackupClick = { backupClicked = true }
                )
            }
        }

        composeRule.onNodeWithText("Naya version aaya hai").assertIsDisplayed()
        composeRule.onNodeWithText("Version 3.6").assertIsDisplayed()
        composeRule.onNodeWithText("New GST invoice improvements").assertIsDisplayed()
        composeRule.onNodeWithText("Update se pehle Backup le lein").assertIsDisplayed()

        composeRule.onNodeWithTag("in_app_update_backup_button").performClick()
        assertTrue(backupClicked)

        composeRule.onNodeWithTag("in_app_update_later_button").performClick()
        assertTrue(laterClicked)

        composeRule.onNodeWithTag("in_app_update_now_button").performClick()
        assertEquals(httpsUrl, openedUrl)
    }

    @Test
    fun forceUpdateDialogUi_showsOnlyUpdateButton_withoutLaterOrBackup() {
        var openedUrl = ""

        composeRule.setContent {
            GymBookTheme {
                InAppUpdateNoticeDialog(
                    notice = AppUpdateNotice.Force(
                        versionCode = 12,
                        versionName = "4.0",
                        changelog = "Required compatibility upgrade",
                        updateUrl = httpsUrl
                    ),
                    onUpdateClick = { openedUrl = it },
                    onLaterClick = {},
                    onOpenBackupClick = {}
                )
            }
        }

        composeRule.onNodeWithText("Update zaroori hai").assertIsDisplayed()
        composeRule.onNodeWithText("Required compatibility upgrade").assertIsDisplayed()
        composeRule.onNodeWithTag("in_app_update_now_button").assertIsDisplayed().performClick()
        assertEquals(httpsUrl, openedUrl)

        composeRule.onNodeWithTag("in_app_update_later_button").assertDoesNotExist()
        composeRule.onNodeWithTag("in_app_update_backup_button").assertDoesNotExist()
    }

    @Test
    fun aboutSettingsScreenUi_showsVersionCheckButton_upToDateAndOfflineStates() {
        var checkClicks = 0
        val statusState = androidx.compose.runtime.mutableStateOf<ManualUpdateCheckStatus>(ManualUpdateCheckStatus.Idle)

        composeRule.setContent {
            GymBookTheme {
                AboutSettingsScreen(
                    updateCheckStatus = statusState.value,
                    onCheckForUpdates = { checkClicks++ },
                    onBack = {}
                )
            }
        }

        composeRule.onNodeWithText("Version: ${BuildConfig.VERSION_NAME}", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("Version Code: ${BuildConfig.VERSION_CODE}", substring = true).assertIsDisplayed()
        composeRule.onNodeWithTag("about_check_updates_button").performClick()
        assertEquals(1, checkClicks)

        // Up-to-date message
        composeRule.runOnUiThread {
            statusState.value = ManualUpdateCheckStatus.UpToDate
        }
        composeRule.onNodeWithTag("about_update_status").assertIsDisplayed()
        composeRule.onNodeWithText("Aap latest version use kar rahe hain").assertIsDisplayed()

        // Offline / error friendly message
        composeRule.runOnUiThread {
            statusState.value = ManualUpdateCheckStatus.OfflineOrError
        }
        composeRule.onNodeWithTag("about_update_status").assertIsDisplayed()
        composeRule.onNodeWithText("Abhi internet ya server se connect nahi ho paya", substring = true).assertIsDisplayed()
    }

    @Test
    fun manifestPermissionsAndModuleRegistry_matchRequirements() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        @Suppress("DEPRECATION")
        val pkgInfo = context.packageManager.getPackageInfo(
            context.packageName,
            PackageManager.GET_PERMISSIONS
        )
        val permissions = pkgInfo.requestedPermissions?.toSet().orEmpty()
        assertTrue(Manifest.permission.INTERNET in permissions)
        assertFalse("com.example must never request REQUEST_INSTALL_PACKAGES", Manifest.permission.REQUEST_INSTALL_PACKAGES in permissions)

        BusinessType.entries.forEach { type ->
            assertTrue("ABOUT must be enabled in Settings for $type", "ABOUT" in ModuleRegistry.allowedSettingsSections(type))
        }
    }
}
