package io.github.royhcj.uicommenter

import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import io.github.royhcj.uicommenter.model.SourceContext
import io.github.royhcj.uicommenter.model.WidgetComment

/**
 * Configuration for [UiCommenter]. Every field has a sensible default, so
 * `UiCommenterConfig()` works out of the box. Lets the tool be reused across
 * projects without forking (spec §4.2).
 */
@Immutable
data class UiCommenterConfig(
    /**
     * App name woven into the default prompt header, e.g. "Acme Android app".
     * Ignored when [promptBuilder] is supplied. Defaults to a generic phrasing.
     */
    val appName: String? = null,

    /**
     * Full override of the clipboard prompt. Receives every captured comment and
     * returns the exact text to copy. When null, the built-in formatter is used.
     */
    val promptBuilder: ((List<WidgetComment>) -> String)? = null,

    /** Color of the selection highlight box and select-mode tint. */
    val highlightColor: Color = Color(0xFF2196F3),

    /**
     * Optional override for "is this source part of my project?" classification.
     * Receives the resolved [SourceContext]. When null, the built-in heuristic is
     * used (spec §6.3).
     */
    val localSourcePredicate: ((SourceContext) -> Boolean)? = null,

    /** Cap on the ancestor chain length in the prompt (readability). */
    val maxAncestors: Int = 4,

    /**
     * Forces the [ColorScheme] of the tool's own chrome, independent of the host
     * app. When null (default), the tool derives a scheme from
     * `isSystemInDarkTheme()` (spec §8.9). Only the tool overlay is affected; the
     * host content keeps its own theme.
     */
    val colorScheme: ColorScheme? = null,
)
