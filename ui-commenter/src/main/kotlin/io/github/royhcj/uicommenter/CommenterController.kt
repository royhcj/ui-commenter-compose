package io.github.royhcj.uicommenter

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import io.github.royhcj.uicommenter.model.InspectorData
import io.github.royhcj.uicommenter.model.SelectedWidget
import io.github.royhcj.uicommenter.model.WidgetComment

/**
 * Hoisted state holder for the overlay (spec §9): select-mode flag, the comment
 * list, the current index, the highlight rect, and panel visibility. Pure state +
 * transitions so it is unit-testable without a running composition.
 *
 * Comment text is backed by [WidgetComment.text] (Compose state), so in-progress
 * edits are persisted live; navigation and hide therefore need no explicit save.
 */
internal class CommenterController {

    var selectMode: Boolean by mutableStateOf(false)
        private set

    var panelVisible: Boolean by mutableStateOf(false)
        private set

    var currentIndex: Int by mutableIntStateOf(0)
        private set

    var highlight: Rect? by mutableStateOf(null)
        private set

    /** Whether the widget inspector sheet is open, layered above the comment panel. */
    var inspectorVisible: Boolean by mutableStateOf(false)
        private set

    /**
     * Accumulated drag offset of the FAB cluster, relative to its resting corner.
     * Held here (not as local [remember] in the cluster) so the dragged position
     * survives the cluster leaving the composition while the sheet is open — i.e.
     * the buttons remember where the user left them. In-memory only (spec).
     */
    var fabOffset: Offset by mutableStateOf(Offset.Zero)

    private val _comments: SnapshotStateList<WidgetComment> = emptyList<WidgetComment>().toMutableStateList()
    val comments: List<WidgetComment> get() = _comments

    val current: WidgetComment? get() = _comments.getOrNull(currentIndex)

    /** A new tap: append a comment for [widget], select it, show the sheet, disarm. */
    fun addSelection(widget: SelectedWidget, inspector: InspectorData? = null) {
        _comments.add(WidgetComment(widget, text = "", inspector = inspector))
        currentIndex = _comments.lastIndex
        highlight = widget.bounds
        panelVisible = true
        selectMode = false
    }

    /** Open the inspector sheet for the current selection (no-op when nothing selected). */
    fun openInspector() {
        if (current != null) inspectorVisible = true
    }

    /** Close the inspector sheet, leaving the comment list, index, and highlight intact. */
    fun closeInspector() {
        inspectorVisible = false
    }

    fun setCurrentText(text: String) {
        current?.text = text
    }

    fun prev() {
        if (currentIndex > 0) goTo(currentIndex - 1)
    }

    fun next() {
        if (currentIndex < _comments.lastIndex) goTo(currentIndex + 1)
    }

    private fun goTo(index: Int) {
        currentIndex = index.coerceIn(0, (_comments.size - 1).coerceAtLeast(0))
        highlight = current?.widget?.bounds
    }

    /** Remove only the current comment; show a neighbour, or close if now empty. */
    fun trashCurrent() {
        if (_comments.isEmpty()) return
        _comments.removeAt(currentIndex)
        inspectorVisible = false
        if (_comments.isEmpty()) {
            closeAndReset()
        } else {
            currentIndex = currentIndex.coerceAtMost(_comments.lastIndex)
            highlight = current?.widget?.bounds
        }
    }

    /** Remove every comment and close the sheet. */
    fun clearAll() {
        _comments.clear()
        closeAndReset()
    }

    /**
     * Hide the sheet (outside tap or reopen toggle). Preserves the list, **except**
     * the current comment is dropped when its text is empty (spec §8.6).
     */
    fun hidePanel() {
        val cur = current
        if (cur != null && cur.text.isBlank()) {
            _comments.removeAt(currentIndex)
            currentIndex = currentIndex.coerceAtMost((_comments.size - 1).coerceAtLeast(0))
        }
        panelVisible = false
        inspectorVisible = false
        highlight = null
    }

    /** Re-open the sheet with the full list without adding a new comment (spec §8.8). */
    fun reopen() {
        if (_comments.isEmpty()) return
        currentIndex = currentIndex.coerceIn(0, _comments.lastIndex)
        highlight = current?.widget?.bounds
        panelVisible = true
        selectMode = false
    }

    fun toggleSelectMode() {
        selectMode = !selectMode
        if (selectMode) {
            panelVisible = false
            inspectorVisible = false
            highlight = null
        }
    }

    private fun closeAndReset() {
        panelVisible = false
        inspectorVisible = false
        highlight = null
        currentIndex = 0
    }
}
