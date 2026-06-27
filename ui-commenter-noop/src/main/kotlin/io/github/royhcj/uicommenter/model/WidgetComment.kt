package io.github.royhcj.uicommenter.model

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** No-op twin of the real [WidgetComment]; identical public shape (spec §9.1). */
class WidgetComment(
    val widget: SelectedWidget,
    text: String = "",
) {
    var text: String by mutableStateOf(text)
}
