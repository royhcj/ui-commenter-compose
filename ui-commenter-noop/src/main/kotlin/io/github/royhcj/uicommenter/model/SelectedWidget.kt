package io.github.royhcj.uicommenter.model

import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Rect

/** No-op twin of the real [SelectedWidget]; identical public shape (spec §9.1). */
@Immutable
data class SelectedWidget(
    val file: String? = null,
    val line: Int? = null,
    val name: String,
    val testTag: String? = null,
    val ancestry: List<String> = emptyList(),
    val bounds: Rect = Rect.Zero,
) {
    val hasLocation: Boolean
        get() = file != null && line != null

    val relativeLocation: String?
        get() = if (hasLocation) "$file:$line" else null
}
