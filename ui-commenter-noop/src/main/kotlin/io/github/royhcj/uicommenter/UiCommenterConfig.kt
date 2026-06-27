package io.github.royhcj.uicommenter

import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import io.github.royhcj.uicommenter.model.SourceContext
import io.github.royhcj.uicommenter.model.WidgetComment

/** No-op twin of the real [UiCommenterConfig]; identical public shape (spec §9.1). */
@Immutable
data class UiCommenterConfig(
    val appName: String? = null,
    val promptBuilder: ((List<WidgetComment>) -> String)? = null,
    val highlightColor: Color = Color(0xFF2196F3),
    val localSourcePredicate: ((SourceContext) -> Boolean)? = null,
    val maxAncestors: Int = 4,
    val colorScheme: ColorScheme? = null,
)
