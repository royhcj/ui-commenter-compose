package tw.larvata.uicommenter.model

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * A [SelectedWidget] paired with the developer's free-form comment text.
 *
 * [text] is backed by Compose state so the panel's text field edits it in place
 * and navigation reflects the latest value.
 */
class WidgetComment(
    val widget: SelectedWidget,
    text: String = "",
) {
    var text: String by mutableStateOf(text)
}
