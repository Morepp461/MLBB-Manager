package com.morepp461.mlbbmanager

import android.content.pm.ActivityInfo
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.semantics.SemanticsProperties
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
        val createCareerLabels = listOf("CREATE CAREER", "BUAT KARIER")
        composeRule.waitUntil(timeoutMillis = 20_000, conditionDescription = "Create Career becomes enabled after the GM profile is completed") {
            createCareerLabels.any { label ->
                runCatching {
                    composeRule.onAllNodesWithText(label).get(0).assertIsEnabled()
                }.isSuccess
            }
        }
        val createCareerLabel = createCareerLabels.first {
            composeRule.onAllNodesWithText(it).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onAllNodesWithText(createCareerLabel).get(0)
            .performScrollTo()
            .performClick()

        composeRule.waitUntil(timeoutMillis = 30_000, conditionDescription = "Career overview appears after local career creation") {
            composeRule.onAllNodesWithText("CAREER STATUS").fetchSemanticsNodes().isNotEmpty() ||
                composeRule.onNodeWithTag("career-overview").fetchSemanticsNodeOrNull() != null
        }
        composeRule.onNodeWithTag("career-overview").assertIsDisplayed()

        val modules = listOf(
            "SAVES" to "SAVE",
            "ORGANIZATION" to "ORGANISASI",
            "BOARD" to "DIREKSI",
            "JOBS" to "PEKERJAAN",
            "PLAYERS" to "PEMAIN",
            "COMPETITIONS" to "KOMPETISI",
            "MATCHES" to "PERTANDINGAN",
            "WORLD & FINANCE" to "DUNIA & KEUANGAN",
            "DATABASE EDITOR" to "EDITOR DATABASE"
        )
        modules.forEach { (english, indonesian) ->
            // The navigation item may include a selection marker or indentation.
            // Match the localized label so this smoke test works in either UI language.
            val module = listOf(english, indonesian).firstOrNull {
                composeRule.onAllNodesWithText(it, substring = true)
                    .fetchSemanticsNodes().isNotEmpty()
            } ?: error("Navigation item is missing in both languages: $english")
            composeRule.onAllNodesWithText(module, substring = true)
                .get(0)
                .performScrollTo()
                .performClick()
            composeRule.waitUntil(
                timeoutMillis = 10_000,
                conditionDescription = "The $english module page heading should open"
            ) {
                composeRule.onNodeWithTag("page-heading")
                    .fetchSemanticsNode().config[SemanticsProperties.Text]
                    .any { it.text == module }
            }
            if (english == "SAVES") {
                val saveHeading = listOf("CAREER SAVE SLOTS", "SLOT SAVE KARIER").first {
                    composeRule.onAllNodesWithText(it, substring = true)
                        .fetchSemanticsNodes().isNotEmpty()
                }
                composeRule.onAllNodesWithText(saveHeading, substring = true)
                    .get(0)
                    .assertIsDisplayed()
            }
        }

        val editorLabels = listOf("DATABASE EDITOR", "EDITOR DATABASE")
        assertTrue(
            "The Database Editor screen must remain visible after navigation",
            editorLabels.any {
                composeRule.onAllNodesWithText(it, substring = true)
                    .fetchSemanticsNodes().size >= 2
            }
        )
    }
}
