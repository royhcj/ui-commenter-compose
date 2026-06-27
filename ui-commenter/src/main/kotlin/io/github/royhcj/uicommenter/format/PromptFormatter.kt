package io.github.royhcj.uicommenter.format

import io.github.royhcj.uicommenter.UiCommenterConfig
import io.github.royhcj.uicommenter.model.SelectedWidget
import io.github.royhcj.uicommenter.model.WidgetComment

/**
 * Builds the clipboard prompt text from captured comments (spec §7).
 *
 * Pure — no Compose runtime — so it is JVM-unit-testable against golden strings.
 * Wording lives here alone so it can be tuned without touching capture logic,
 * and is fully replaceable via [UiCommenterConfig.promptBuilder].
 */
internal class PromptFormatter(private val config: UiCommenterConfig) {

    /** Single-composable prompt. Does not consult [UiCommenterConfig.promptBuilder]. */
    fun build(comment: WidgetComment): String = buildString {
        append("You are editing the ")
        append(appName)
        append(". The developer selected a composable in the\n")
        append("running app and left a comment about it.\n\n")
        append("Selected composable:\n")
        appendIdentity(comment.widget)
        append("\nComment:\n")
        append(comment.text)
    }

    /**
     * Combined prompt for all comments (the Copy path). Honors
     * [UiCommenterConfig.promptBuilder] as a full override; otherwise uses the
     * single form for one comment and the numbered form for many.
     */
    fun buildAll(comments: List<WidgetComment>): String {
        config.promptBuilder?.let { return it(comments) }
        if (comments.size == 1) return build(comments.first())
        return buildString {
            append("You are editing the ")
            append(appName)
            append(". The developer selected ")
            append(comments.size)
            append(" composables in the\n")
            append("running app and left a comment about each.\n")
            comments.forEachIndexed { index, comment ->
                append("\nComposable ")
                append(index + 1)
                append(":\n")
                appendIdentity(comment.widget)
                append("- Comment: ")
                append(comment.text)
                append("\n")
            }
        }.trimEnd('\n')
    }

    /** The `- File / - Name / - Tag / - Path` block shared by both forms. */
    private fun StringBuilder.appendIdentity(widget: SelectedWidget) {
        if (widget.hasLocation) {
            append("- File: ").append(widget.relativeLocation).append("\n")
        } else {
            append("- File: ").append(NO_LOCATION).append("\n")
        }
        append("- Name: ").append(widget.name).append("\n")
        if (!widget.testTag.isNullOrEmpty()) {
            // Two spaces after "Tag:" to align values with the 4-char labels.
            append("- Tag:  ").append(widget.testTag).append("\n")
        }
        if (widget.ancestry.isNotEmpty()) {
            append("- Path: ").append(widget.ancestry.joinToString(" › ")).append("\n")
        }
    }

    private val appName: String
        get() = config.appName ?: DEFAULT_APP_NAME

    private companion object {
        const val DEFAULT_APP_NAME = "Android app"
        const val NO_LOCATION = "(source location unavailable)"
    }
}
