package com.kasho.app.ui

import android.view.WindowManager
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.kasho.app.BuildConfig
import com.kasho.app.KashoApp
import com.kasho.app.MainActivity
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import android.os.Looper

/** Ownership notice, in-app privacy policy and screen privacy (FLAG_SECURE). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w400dp-h860dp-xhdpi")
class ProtectionTest {
    @get:Rule val compose = createComposeRule()
    private val app get() = ApplicationProvider.getApplicationContext<KashoApp>()

    private fun launch() {
        UiFixtures.reset(app.container)
        UiFixtures.seed(app.container)
        compose.setContent {
            val data by app.container.data.collectAsStateWithLifecycle()
            KashoRoot(data, null) {}
        }
        compose.waitForIdle()
    }

    private fun settle() { compose.mainClock.advanceTimeBy(800); compose.waitForIdle() }
    private fun awaitTag(tag: String) = compose.waitUntil(20_000) { compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty() }

    @Test fun aboutShowsDeveloperAndCopyright_andPrivacyPolicyOpens() {
        launch()
        compose.onAllNodes(hasContentDescription("Settings"))[0].performClick(); settle()
        compose.onNodeWithText("About").performScrollTo().performClick(); settle()
        awaitTag("about_rights")
        compose.onNodeWithText("KOPTAN & YOUSSEF").assertExists()
        compose.onNodeWithTag("about_copyright").assertExists()
        compose.onNodeWithText("© 2026 KOPTAN & YOUSSEF. All rights reserved.").assertExists()
        compose.onNodeWithText("Privacy policy").performScrollTo().performClick(); settle()
        awaitTag("privacy_policy")
        compose.onNodeWithText("What KASHO collects").performScrollTo().assertExists()
        // The policy describes this exact build: the GitHub flavor mentions its update check.
        if (BuildConfig.SELF_UPDATE) compose.onNodeWithText("api.github.com", substring = true).performScrollTo().assertExists()
        else compose.onNodeWithText("does not use the internet", substring = true).performScrollTo().assertExists()
    }

    @Test fun screenPrivacySetsFlagSecureOnTheRealWindow() {
        UiFixtures.reset(app.container)
        UiFixtures.seed(app.container)
        runBlocking { app.container.settings.setScreenPrivacy(true) }
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            var secure = false
            repeat(50) {
                shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(100))
                scenario.onActivity { a -> secure = a.window.attributes.flags and WindowManager.LayoutParams.FLAG_SECURE != 0 }
                if (secure) return@repeat
                Thread.sleep(50)
            }
            assertTrue("FLAG_SECURE must be set when screen privacy is on", secure)

            runBlocking { app.container.settings.setScreenPrivacy(false) }
            var cleared = false
            repeat(50) {
                shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(100))
                scenario.onActivity { a -> cleared = a.window.attributes.flags and WindowManager.LayoutParams.FLAG_SECURE == 0 }
                if (cleared) return@repeat
                Thread.sleep(50)
            }
            assertTrue("FLAG_SECURE must be cleared when screen privacy is off; data=" + app.container.data.value?.settings?.screenPrivacy, cleared)
        }
        assertEquals(false, runBlocking { app.container.settings.current().screenPrivacy })
    }
}
