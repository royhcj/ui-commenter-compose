package io.github.royhcj.uicommenter.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import io.github.royhcj.uicommenter.model.SelectedWidget
import io.github.royhcj.uicommenter.model.WidgetComment

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class CommentPanelTest {

    @get:Rule
    val rule = createComposeRule()

    private fun widget(name: String) = SelectedWidget(
        file = "HomeScreen.kt", line = 12, name = name,
        ancestry = listOf("HomeScreen", name),
    )

    /** Stateful host so nav actually advances the index (controller-like). */
    @Composable
    private fun Harness(
        comments: List<WidgetComment>,
        onCopy: () -> Unit = {},
        onClearAll: () -> Unit = {},
        onTrash: () -> Unit = {},
        onInspect: () -> Unit = {},
    ) {
        var index by remember { mutableStateOf(0) }
        CommentPanel(
            comment = comments[index],
            index = index,
            total = comments.size,
            onTextChange = { comments[index].text = it },
            onPrev = { if (index > 0) index-- },
            onNext = { if (index < comments.lastIndex) index++ },
            onTrash = onTrash,
            onClearAll = onClearAll,
            onCopy = onCopy,
            onInspect = onInspect,
        )
    }

    @Test
    fun `indicator and nav enablement reflect position`() {
        val comments = listOf(WidgetComment(widget("Button")), WidgetComment(widget("Text")))
        rule.setContent { Harness(comments) }

        rule.onNodeWithTag(TAG_INDICATOR).assertTextEquals("1/2")
        rule.onNodeWithTag(TAG_PREV).assertIsNotEnabled()
        rule.onNodeWithTag(TAG_NEXT).assertIsEnabled()

        rule.onNodeWithTag(TAG_NEXT).performClick()
        rule.onNodeWithTag(TAG_INDICATOR).assertTextEquals("2/2")
        rule.onNodeWithTag(TAG_NEXT).assertIsNotEnabled()
        rule.onNodeWithTag(TAG_PREV).assertIsEnabled()
    }

    @Test
    fun `edits persist across navigation`() {
        val comments = listOf(WidgetComment(widget("Button")), WidgetComment(widget("Text")))
        rule.setContent { Harness(comments) }

        rule.onNodeWithTag(TAG_FIELD).performTextInput("first")
        rule.onNodeWithTag(TAG_NEXT).performClick()
        rule.onNodeWithTag(TAG_FIELD).performTextInput("second")
        rule.onNodeWithTag(TAG_PREV).performClick()

        rule.waitForIdle()
        assert(comments[0].text == "first") { "expected 'first' got '${comments[0].text}'" }
        assert(comments[1].text == "second") { "expected 'second' got '${comments[1].text}'" }
    }

    @Test
    fun `identity block shows name path and file`() {
        val comments = listOf(WidgetComment(widget("Button")))
        rule.setContent { Harness(comments) }

        rule.onNodeWithText("Button").assertIsDisplayed()
        rule.onNodeWithText("HomeScreen › Button").assertIsDisplayed()
        rule.onNodeWithText("HomeScreen.kt:12").assertIsDisplayed()
    }

    @Test
    fun `trash clear and copy callbacks fire`() {
        var copied = 0
        var cleared = 0
        var trashed = 0
        val comments = listOf(WidgetComment(widget("Button")))
        rule.setContent {
            Harness(comments, onCopy = { copied++ }, onClearAll = { cleared++ }, onTrash = { trashed++ })
        }

        rule.onNodeWithTag(TAG_TRASH).performClick()
        rule.onNodeWithTag(TAG_CLEAR).performClick()
        rule.onNodeWithTag(TAG_COPY).performClick()
        rule.waitForIdle()

        assert(trashed == 1 && cleared == 1 && copied == 1) {
            "trashed=$trashed cleared=$cleared copied=$copied"
        }
    }

    @Test
    fun `inspect button fires onInspect`() {
        var inspected = 0
        val comments = listOf(WidgetComment(widget("Button")))
        rule.setContent { Harness(comments, onInspect = { inspected++ }) }

        rule.onNodeWithTag(TAG_INSPECT).performClick()
        rule.waitForIdle()

        assert(inspected == 1) { "inspected=$inspected" }
    }
}
