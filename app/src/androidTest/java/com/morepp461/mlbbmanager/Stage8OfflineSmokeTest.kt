package com.morepp461.mlbbmanager

import android.content.pm.ActivityInfo
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class Stage8OfflineSmokeTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun createsLocalCareerAndOpensCoreModulesOffline() {
        assertTrue("Rust simulation library must load on the installed ABI", NativeBridge.isAvailable)
        assertEquals(
            "The game is landscape-only",
            ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE,
            composeRule.activity.requestedOrientation
        )

        val editableFields = composeRule.onAllNodes(hasSetTextAction())
        editableFields.get(0).performTextInput("Stage 8 QA")
        editableFields.get(1).performTextInput("2000-01-01")
        composeRule.waitUntil(timeoutMillis = 20_000) {
            runCatching {
                composeRule.onAllNodesWithText("CREATE CAREER").get(0).assertIsEnabled()
            }.isSuccess
        }
        composeRule.onAllNodesWithText("CREATE CAREER").get(0)
            .performScrollTo()
            .performClick()

        composeRule.waitUntil(timeoutMillis = 20_000) {
            composeRule.onAllNodesWithText("CAREER STATUS").fetchSemanticsNodes().isNotEmpty()
        }

        val modules = listOf(
            "SAVES",
            "ORGANIZATION",
            "BOARD",
            "JOBS",
            "PLAYERS",
            "COMPETITIONS",
            "MATCHES",
            "WORLD & FINANCE",
            "DATABASE EDITOR"
        )
        modules.forEach { module ->
            // Selected navigation labels are prefixed with a marker and unselected
            // labels are indented. Substring matching keeps the test independent
            // of those presentation-only prefixes.
            composeRule.onAllNodesWithText(module, substring = true)
                .get(0)
                .performScrollTo()
                .performClick()
            composeRule.waitUntil(timeoutMillis = 10_000) {
                composeRule.onAllNodesWithText(module, substring = true)
                    .fetchSemanticsNodes().size >= 2
            }
            if (module == "SAVES") {
                composeRule.onAllNodesWithText("CAREER SAVE SLOTS", substring = true)
                    .get(0)
                    .assertIsDisplayed()
            }
        }

        assertTrue(
            "The Database Editor screen must remain visible after navigation",
            composeRule.onAllNodesWithText("DATABASE EDITOR", substring = true)
                .fetchSemanticsNodes().size >= 2
        )
    }
}
