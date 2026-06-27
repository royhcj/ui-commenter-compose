package io.github.royhcj.uicommenter.ui

import androidx.compose.material3.Text
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import io.github.royhcj.uicommenter.CommenterController
import io.github.royhcj.uicommenter.UiCommenterConfig
import io.github.royhcj.uicommenter.capture.CaptureResult
import io.github.royhcj.uicommenter.model.SelectedWidget

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class CommenterOverlayTest {

    @get:Rule
    val rule = createComposeRule()

    private fun widget(name: String) = SelectedWidget(
        file = "Home.kt", line = 7, name = name, bounds = Rect(0f, 0f, 50f, 50f),
    )

    @Test
    fun `armed tap accumulates a comment and opens the sheet`() {
        val controller = CommenterController().apply { toggleSelectMode() }
        rule.setContent {
            CommenterOverlay(
                config = UiCommenterConfig(),
                controller = controller,
                selectAt = { CaptureResult(widget("Button"), null) },
                copyToClipboard = {},
            ) { Text("host") }
        }

        rule.onNodeWithTag(TAG_INTERCEPTOR).performClick()
        rule.waitForIdle()

        assertThat(controller.comments).hasSize(1)
        assertThat(controller.panelVisible).isTrue()
        rule.onNodeWithTag(TAG_PANEL).assertExists()
    }

    @Test
    fun `tap that resolves to nothing never selects own overlay`() {
        val controller = CommenterController().apply { toggleSelectMode() }
        rule.setContent {
            CommenterOverlay(
                config = UiCommenterConfig(),
                controller = controller,
                selectAt = { null }, // e.g. only the tool's own groups under the point
                copyToClipboard = {},
            ) { Text("host") }
        }

        rule.onNodeWithTag(TAG_INTERCEPTOR).performClick()
        rule.waitForIdle()

        assertThat(controller.comments).isEmpty()
        assertThat(controller.selectMode).isTrue()
    }

    @Test
    fun `outside tap drops the current comment when its field is empty`() {
        val controller = CommenterController().apply { addSelection(widget("Button")) }
        rule.setContent {
            CommenterOverlay(
                config = UiCommenterConfig(),
                controller = controller,
                selectAt = { null },
                copyToClipboard = {},
            ) { Text("host") }
        }

        // Click near the top so the tap lands on the scrim, not the (tall) panel.
        rule.onNodeWithTag(TAG_SCRIM).performTouchInput { click(Offset(5f, 5f)) }
        rule.waitForIdle()

        assertThat(controller.comments).isEmpty()
        assertThat(controller.panelVisible).isFalse()
    }

    @Test
    fun `copy writes the prompt then clears and closes`() {
        var copied: String? = null
        val controller = CommenterController().apply {
            addSelection(widget("Button"))
            setCurrentText("make it full-width")
        }
        rule.setContent {
            CommenterOverlay(
                config = UiCommenterConfig(appName = "Test app"),
                controller = controller,
                selectAt = { null },
                copyToClipboard = { copied = it },
            ) { Text("host") }
        }

        rule.onNodeWithTag(TAG_COPY).performClick()
        rule.waitForIdle()

        assertThat(copied).isNotNull()
        assertThat(copied).contains("make it full-width")
        assertThat(copied).contains("Test app")
        assertThat(controller.comments).isEmpty()
        assertThat(controller.panelVisible).isFalse()
    }

    @Test
    fun `inspect button opens the sheet and close returns to the panel intact`() {
        val controller = CommenterController().apply {
            addSelection(widget("Button"))
            setCurrentText("keep")
        }
        rule.setContent {
            CommenterOverlay(
                config = UiCommenterConfig(),
                controller = controller,
                selectAt = { null },
                copyToClipboard = {},
            ) { Text("host") }
        }

        rule.onNodeWithTag(TAG_INSPECTOR_SHEET).assertDoesNotExist()
        rule.onNodeWithTag(TAG_INSPECT).performClick()
        rule.waitForIdle()

        assertThat(controller.inspectorVisible).isTrue()
        rule.onNodeWithTag(TAG_INSPECTOR_SHEET).assertExists()

        rule.onNodeWithTag(TAG_INSPECTOR_CLOSE).performClick()
        rule.waitForIdle()

        assertThat(controller.inspectorVisible).isFalse()
        assertThat(controller.panelVisible).isTrue()
        assertThat(controller.comments).hasSize(1)
        assertThat(controller.current!!.text).isEqualTo("keep")
        rule.onNodeWithTag(TAG_PANEL).assertExists()
        rule.onNodeWithTag(TAG_INSPECTOR_SHEET).assertDoesNotExist()
    }

    @Test
    fun `prev navigates the accumulated list`() {
        val controller = CommenterController().apply {
            addSelection(widget("A"))
            addSelection(widget("B"))
        }
        rule.setContent {
            CommenterOverlay(
                config = UiCommenterConfig(),
                controller = controller,
                selectAt = { null },
                copyToClipboard = {},
            ) { Text("host") }
        }

        assertThat(controller.currentIndex).isEqualTo(1)
        rule.onNodeWithTag(TAG_PREV).performClick()
        rule.waitForIdle()
        assertThat(controller.currentIndex).isEqualTo(0)
    }
}
