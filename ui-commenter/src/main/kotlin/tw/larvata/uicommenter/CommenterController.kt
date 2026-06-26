package tw.larvata.uicommenter

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.geometry.Rect
import tw.larvata.uicommenter.model.SelectedWidget
import tw.larvata.uicommenter.model.WidgetComment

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

    private val _comments: SnapshotStateList<WidgetComment> = emptyList<WidgetComment>().toMutableStateList()
    val comments: List<WidgetComment> get() = _comments

    val current: WidgetComment? get() = _comments.getOrNull(currentIndex)

    /** A new tap: append a comment for [widget], select it, show the sheet, disarm. */
    fun addSelection(widget: SelectedWidget) {
        _comments.add(WidgetComment(widget))
        currentIndex = _comments.lastIndex
        highlight = widget.bounds
        panelVisible = true
        selectMode = false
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
            highlight = null
        }
    }

    private fun closeAndReset() {
        panelVisible = false
        highlight = null
        currentIndex = 0
    }
}
