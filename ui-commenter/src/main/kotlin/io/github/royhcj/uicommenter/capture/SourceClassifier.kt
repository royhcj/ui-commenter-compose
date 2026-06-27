package io.github.royhcj.uicommenter.capture

import io.github.royhcj.uicommenter.model.SourceContext

/**
 * Pure "is this source part of my project?" decision (spec §6.3).
 *
 * Kept free of any `ui-tooling-data` types so it is JVM-unit-testable against
 * [SourceContext] fixtures. The built-in heuristic classifies a group as **local**
 * when it carries a source file that is neither the Compose/AndroidX runtime, a
 * well-known library, nor `ui-commenter`'s own chrome. Hosts can fully override
 * via `config.localSourcePredicate`.
 */
internal object SourceClassifier {

    /** Resolve locality, honoring [predicate] when supplied, else the heuristic. */
    fun isLocal(
        context: SourceContext,
        predicate: ((SourceContext) -> Boolean)?,
    ): Boolean {
        predicate?.let { return it(context) }
        return builtInIsLocal(context)
    }

    /** The built-in heuristic, exposed for direct testing. */
    fun builtInIsLocal(context: SourceContext): Boolean {
        val file = context.fileName?.takeIf { it.isNotBlank() }
        if (file != null) {
            if (file in OWN_FILES) return false
            if (file in FRAMEWORK_FILES) return false
            // A real source file that isn't ours or framework → treat as app code.
            return true
        }
        // No source file: we cannot positively confirm app ownership.
        return false
    }

    /** `ui-commenter`'s own chrome — never selectable (spec §6.3 self-exclusion). */
    private val OWN_FILES = setOf(
        "UiCommenter.kt",
        "CommenterOverlay.kt",
        "CommentPanel.kt",
        "CommenterController.kt",
        "WidgetLocator.kt",
        "CompositionInspector.kt",
        "PromptFormatter.kt",
        "SourceClassifier.kt",
    )

    /**
     * Common Compose/AndroidX framework source files whose call sites we never
     * want to anchor on. Heuristic and intentionally non-exhaustive — the
     * `localSourcePredicate` override exists for the long tail.
     */
    private val FRAMEWORK_FILES = setOf(
        // foundation-layout
        "Box.kt", "Row.kt", "Column.kt", "Spacer.kt", "Arrangement.kt",
        "Padding.kt", "Size.kt", "Flow.kt",
        // foundation
        "BasicText.kt", "BasicTextField.kt", "Clickable.kt", "Image.kt",
        "Background.kt", "Border.kt", "Scroll.kt", "LazyDsl.kt", "LazyList.kt",
        "LazyLayout.kt",
        // ui / layout
        "Layout.kt", "ComposeView.kt", "SubcomposeLayout.kt", "Wrapper.kt",
        "AndroidView.kt", "SelectionContainer.kt",
        // material3
        "Text.kt", "Button.kt", "Surface.kt", "Card.kt", "Scaffold.kt",
        "AppBar.kt", "Icon.kt", "IconButton.kt", "Divider.kt", "Checkbox.kt",
        "Switch.kt", "Chip.kt", "FloatingActionButton.kt", "ListItem.kt",
        "Snackbar.kt", "MaterialTheme.kt", "Ripple.kt", "TextField.kt",
        "OutlinedTextField.kt", "ProgressIndicator.kt",
    )
}
