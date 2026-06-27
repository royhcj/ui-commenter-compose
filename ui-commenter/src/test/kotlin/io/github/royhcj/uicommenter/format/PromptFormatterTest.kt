package io.github.royhcj.uicommenter.format

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import io.github.royhcj.uicommenter.UiCommenterConfig
import io.github.royhcj.uicommenter.model.SelectedWidget
import io.github.royhcj.uicommenter.model.WidgetComment

class PromptFormatterTest {

    private fun comment(
        file: String? = "HomeSummaryCard.kt",
        line: Int? = 128,
        name: String = "Button",
        testTag: String? = "refresh",
        ancestry: List<String> = listOf("HomeScreen", "HomeSummaryCard", "Card", "Button"),
        text: String = "Make this button full-width and use the primary color.",
    ) = WidgetComment(
        SelectedWidget(file = file, line = line, name = name, testTag = testTag, ancestry = ancestry),
        text,
    )

    @Test
    fun `single comment golden`() {
        val formatter = PromptFormatter(UiCommenterConfig(appName = "UI Commenter Sample app"))
        val expected = """
            You are editing the UI Commenter Sample app. The developer selected a composable in the
            running app and left a comment about it.

            Selected composable:
            - File: HomeSummaryCard.kt:128
            - Name: Button
            - Tag:  refresh
            - Path: HomeScreen › HomeSummaryCard › Card › Button

            Comment:
            Make this button full-width and use the primary color.
        """.trimIndent()
        assertThat(formatter.buildAll(listOf(comment()))).isEqualTo(expected)
    }

    @Test
    fun `multiple comments golden`() {
        val formatter = PromptFormatter(UiCommenterConfig(appName = "UI Commenter Sample app"))
        val comments = listOf(
            comment(),
            comment(
                file = "HomeScreen.kt",
                line = 236,
                name = "Text",
                testTag = null,
                ancestry = listOf("HomeScreen", "Column", "Text"),
                text = "Increase the font size and bold it.",
            ),
        )
        val expected = """
            You are editing the UI Commenter Sample app. The developer selected 2 composables in the
            running app and left a comment about each.

            Composable 1:
            - File: HomeSummaryCard.kt:128
            - Name: Button
            - Tag:  refresh
            - Path: HomeScreen › HomeSummaryCard › Card › Button
            - Comment: Make this button full-width and use the primary color.

            Composable 2:
            - File: HomeScreen.kt:236
            - Name: Text
            - Path: HomeScreen › Column › Text
            - Comment: Increase the font size and bold it.
        """.trimIndent()
        assertThat(formatter.buildAll(comments)).isEqualTo(expected)
    }

    @Test
    fun `default app name when none configured`() {
        val formatter = PromptFormatter(UiCommenterConfig())
        assertThat(formatter.buildAll(listOf(comment())))
            .startsWith("You are editing the Android app.")
    }

    @Test
    fun `omits tag line when no test tag`() {
        val formatter = PromptFormatter(UiCommenterConfig())
        val out = formatter.buildAll(listOf(comment(testTag = null)))
        assertThat(out).doesNotContain("- Tag:")
    }

    @Test
    fun `degraded note when no source location`() {
        val formatter = PromptFormatter(UiCommenterConfig())
        val out = formatter.buildAll(listOf(comment(file = null, line = null)))
        assertThat(out).contains("- File: (source location unavailable)")
        assertThat(out).doesNotContain(".kt:")
    }

    @Test
    fun `omits path line when ancestry empty`() {
        val formatter = PromptFormatter(UiCommenterConfig())
        val out = formatter.buildAll(listOf(comment(ancestry = emptyList())))
        assertThat(out).doesNotContain("- Path:")
    }

    @Test
    fun `custom promptBuilder fully overrides`() {
        val config = UiCommenterConfig(
            promptBuilder = { comments -> "CUSTOM ${comments.size}" },
        )
        val formatter = PromptFormatter(config)
        assertThat(formatter.buildAll(listOf(comment(), comment()))).isEqualTo("CUSTOM 2")
    }
}
