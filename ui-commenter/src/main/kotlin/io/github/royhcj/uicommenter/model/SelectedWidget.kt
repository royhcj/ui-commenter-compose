package io.github.royhcj.uicommenter.model

import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Rect

/**
 * Immutable capture of a single tapped composable.
 *
 * Produced by the capture pipeline (`WidgetLocator` + `CompositionInspector`) and
 * consumed by the prompt formatter. Exported so a custom
 * [io.github.royhcj.uicommenter.UiCommenterConfig.promptBuilder] can read it.
 */
@Immutable
data class SelectedWidget(
    /** Source file *name* (e.g. `HomeScreen.kt`), or null when source info is absent. */
    val file: String? = null,
    /** 1-based source line number, or null when source info is absent. */
    val line: Int? = null,
    /** Composable function name (e.g. `Button`, `HomeSummaryCard`). */
    val name: String,
    /** `Modifier.testTag(...)` value when present. */
    val testTag: String? = null,
    /** Nearest few local ancestor composable names, outermost first. */
    val ancestry: List<String> = emptyList(),
    /** Laid-out bounds of the composable, in root (window) pixel coordinates. */
    val bounds: Rect = Rect.Zero,
) {
    /** True when a usable source location ([file] + [line]) was captured. */
    val hasLocation: Boolean
        get() = file != null && line != null

    /** `FileName.kt:line` when [hasLocation], else null. */
    val relativeLocation: String?
        get() = if (hasLocation) "$file:$line" else null
}
