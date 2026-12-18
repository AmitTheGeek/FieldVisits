package dev.fieldvisits

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class VisitFlowTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()

    @Test fun saveVisitAndReturnToList() {
        ui.onNodeWithText("Log visit", substring = true).performClick()
        ui.onNodeWithText("Save visit").assertIsNotEnabled()
        ui.onNodeWithText("Shop name").performTextInput("Corner Market")
        ui.onNodeWithText("Order placed").performClick()
        ui.onNodeWithText("Note (optional)").performTextInput("Collect on Friday")
        ui.onNodeWithText("Save visit").performClick()
        ui.waitUntil(10_000) {
            ui.onAllNodesWithText("Today’s visits").fetchSemanticsNodes().isNotEmpty() &&
                ui.onAllNodesWithText("1 logged").fetchSemanticsNodes().isNotEmpty()
        }
        ui.onNodeWithText("Corner Market").assertExists()
        ui.onNodeWithText("Collect on Friday").assertExists()
    }
}
