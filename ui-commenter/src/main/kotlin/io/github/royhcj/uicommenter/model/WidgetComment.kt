package io.github.royhcj.uicommenter.model

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * A [SelectedWidget] paired with the developer's free-form comment text.
 *
 * [text] is backed by Compose state so the panel's text field edits it in place
 * and navigation reflects the latest value.
 */
class WidgetComment internal constructor(
    val widget: SelectedWidget,
    text: String,
    /**
     * Frozen-at-selection snapshot powering the widget inspector (spec §6.2).
     * Internal — the public class stays API-stable; null when no richer data was
     * captured. Not part of the prompt output.
     */
    internal val inspector: InspectorData?,
) {
    /** Public constructor: unchanged API for host code (no inspector data). */
    constructor(widget: SelectedWidget, text: String = "") : this(widget, text, null)

    var text: String by mutableStateOf(text)
}
