package io.github.royhcj.uicommenter.ui

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import io.github.royhcj.uicommenter.model.InspectorData
import io.github.royhcj.uicommenter.model.PropertyRow
import io.github.royhcj.uicommenter.model.SelectedWidget

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class WidgetInspectorSheetTest {

    @get:Rule
    val rule = createComposeRule()

    private val widget = SelectedWidget(
        file = "Home.kt", line = 9, name = "MyButton",
        testTag = "cta", ancestry = listOf("Home", "MyButton"),
        bounds = Rect(10f, 20f, 110f, 70f),
    )

    private val data = InspectorData(
        parentBounds = Rect(0f, 0f, 200f, 200f),
        parentName = "Column",
        selectedBounds = Rect(10f, 20f, 110f, 70f),
        parameters = listOf(
            PropertyRow("text", "Tap me", isDefault = false),
            PropertyRow("enabled", "true", isDefault = true),
        ),
        modifiers = listOf(PropertyRow("padding", "all=8.dp")),
    )

    @Test
    fun `renders header name diagram and sections`() {
        rule.setContent { WidgetInspectorSheet(widget, data, onClose = {}) }

        rule.onNodeWithText("Widget Inspector").assertIsDisplayed()
        // Name shows in both the header and the Identity row.
        assertThat(rule.onAllNodesWithText("MyButton").fetchSemanticsNodes()).isNotEmpty()
        rule.onNodeWithTag(TAG_DIAGRAM).assertIsDisplayed()
        rule.onNodeWithText("Identity").assertExists()
        rule.onNodeWithText("Geometry").assertExists()
        rule.onNodeWithText("Modifiers").assertExists()
        rule.onNodeWithText("Parameters").assertExists()
        rule.onNodeWithText("padding").assertExists()
    }

    @Test
    fun `default parameter is badged`() {
        rule.setContent { WidgetInspectorSheet(widget, data, onClose = {}) }
        // The one default param (enabled) yields exactly one badge.
        assertThat(rule.onAllNodesWithTag(TAG_INSPECTOR_DEFAULT_BADGE).fetchSemanticsNodes()).hasSize(1)
    }

    @Test
    fun `constraints note always present`() {
        rule.setContent { WidgetInspectorSheet(widget, data, onClose = {}) }
        rule.onNodeWithText("Constraints: not available in Compose tooling.").assertExists()
    }

    @Test
    fun `close button fires onClose`() {
        var closed = 0
        rule.setContent { WidgetInspectorSheet(widget, data, onClose = { closed++ }) }
        rule.onNodeWithTag(TAG_INSPECTOR_CLOSE).performClick()
        rule.waitForIdle()
        assertThat(closed).isEqualTo(1)
    }

    @Test
    fun `null inspector data degrades to notes`() {
        rule.setContent { WidgetInspectorSheet(widget.copy(bounds = Rect.Zero), data = null, onClose = {}) }
        rule.onNodeWithText("No parameters captured.").assertExists()
        rule.onNodeWithText("No modifiers captured.").assertExists()
    }

    @Test
    fun `no parent shows the no-local-parent note`() {
        val noParent = data.copy(parentBounds = null, parentName = null)
        rule.setContent { WidgetInspectorSheet(widget, noParent, onClose = {}) }
        rule.onNodeWithText("No local parent (outermost local composable).").assertExists()
    }
}
