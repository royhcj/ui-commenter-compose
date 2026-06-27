package io.github.royhcj.uicommenter.model

import androidx.compose.runtime.Immutable

/**
 * The inputs to the "is this source part of my project?" decision.
 *
 * Passed to [io.github.royhcj.uicommenter.UiCommenterConfig.localSourcePredicate] when
 * a host overrides the built-in heuristic (spec §6.3).
 */
@Immutable
data class SourceContext(
    /** Source file name (e.g. `HomeScreen.kt`), or null when unavailable. */
    val fileName: String? = null,
    /** Compose `packageHash` for the group, or null when unavailable. */
    val packageHash: Int? = null,
    /** Composable function name where available. */
    val name: String? = null,
)
