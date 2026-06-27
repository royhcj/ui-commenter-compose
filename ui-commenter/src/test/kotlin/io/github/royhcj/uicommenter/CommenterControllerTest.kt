package io.github.royhcj.uicommenter

import androidx.compose.ui.geometry.Rect
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import io.github.royhcj.uicommenter.model.InspectorData
import io.github.royhcj.uicommenter.model.SelectedWidget

class CommenterControllerTest {

    private fun widget(name: String, bounds: Rect = Rect(0f, 0f, 10f, 10f)) =
        SelectedWidget(file = "S.kt", line = 1, name = name, bounds = bounds)

    @Test
    fun `addSelection appends selects shows sheet and disarms`() {
        val c = CommenterController()
        c.toggleSelectMode()
        assertThat(c.selectMode).isTrue()

        c.addSelection(widget("Button", Rect(1f, 2f, 3f, 4f)))

        assertThat(c.comments).hasSize(1)
        assertThat(c.currentIndex).isEqualTo(0)
        assertThat(c.panelVisible).isTrue()
        assertThat(c.selectMode).isFalse()
        assertThat(c.highlight).isEqualTo(Rect(1f, 2f, 3f, 4f))
    }

    @Test
    fun `accumulates one comment per selection with last current`() {
        val c = CommenterController()
        c.addSelection(widget("A"))
        c.addSelection(widget("B"))
        c.addSelection(widget("C"))

        assertThat(c.comments.map { it.widget.name }).containsExactly("A", "B", "C").inOrder()
        assertThat(c.currentIndex).isEqualTo(2)
        assertThat(c.current!!.widget.name).isEqualTo("C")
    }

    @Test
    fun `prev and next navigate and update highlight`() {
        val c = CommenterController()
        c.addSelection(widget("A", Rect(0f, 0f, 1f, 1f)))
        c.addSelection(widget("B", Rect(5f, 5f, 6f, 6f)))

        c.prev()
        assertThat(c.currentIndex).isEqualTo(0)
        assertThat(c.highlight).isEqualTo(Rect(0f, 0f, 1f, 1f))

        c.prev() // clamped
        assertThat(c.currentIndex).isEqualTo(0)

        c.next()
        assertThat(c.currentIndex).isEqualTo(1)
        c.next() // clamped
        assertThat(c.currentIndex).isEqualTo(1)
    }

    @Test
    fun `trashCurrent removes only current and shows neighbour`() {
        val c = CommenterController()
        c.addSelection(widget("A"))
        c.addSelection(widget("B"))
        c.addSelection(widget("C"))
        c.prev() // index 1 -> B

        c.trashCurrent()

        assertThat(c.comments.map { it.widget.name }).containsExactly("A", "C").inOrder()
        assertThat(c.current!!.widget.name).isEqualTo("C")
        assertThat(c.panelVisible).isTrue()
    }

    @Test
    fun `trashCurrent on last remaining closes`() {
        val c = CommenterController()
        c.addSelection(widget("A"))
        c.trashCurrent()

        assertThat(c.comments).isEmpty()
        assertThat(c.panelVisible).isFalse()
        assertThat(c.highlight).isNull()
    }

    @Test
    fun `clearAll empties and closes`() {
        val c = CommenterController()
        c.addSelection(widget("A"))
        c.addSelection(widget("B"))

        c.clearAll()

        assertThat(c.comments).isEmpty()
        assertThat(c.panelVisible).isFalse()
        assertThat(c.highlight).isNull()
    }

    @Test
    fun `hidePanel drops current only when its text is empty`() {
        val c = CommenterController()
        c.addSelection(widget("A"))
        c.setCurrentText("keep me")
        c.addSelection(widget("B")) // B has empty text, is current

        c.hidePanel()

        assertThat(c.comments.map { it.widget.name }).containsExactly("A")
        assertThat(c.panelVisible).isFalse()
    }

    @Test
    fun `hidePanel preserves current when text non-empty`() {
        val c = CommenterController()
        c.addSelection(widget("A"))
        c.setCurrentText("note")

        c.hidePanel()

        assertThat(c.comments).hasSize(1)
        assertThat(c.panelVisible).isFalse()
    }

    @Test
    fun `reopen shows the list without adding`() {
        val c = CommenterController()
        c.addSelection(widget("A"))
        c.setCurrentText("x")
        c.hidePanel()
        assertThat(c.panelVisible).isFalse()

        c.reopen()

        assertThat(c.panelVisible).isTrue()
        assertThat(c.comments).hasSize(1)
    }

    @Test
    fun `reopen on empty list does nothing`() {
        val c = CommenterController()
        c.reopen()
        assertThat(c.panelVisible).isFalse()
    }

    @Test
    fun `openInspector requires a selection`() {
        val c = CommenterController()
        c.openInspector()
        assertThat(c.inspectorVisible).isFalse()

        c.addSelection(widget("A"))
        c.openInspector()
        assertThat(c.inspectorVisible).isTrue()
    }

    @Test
    fun `closeInspector leaves list index and highlight intact`() {
        val c = CommenterController()
        c.addSelection(widget("A", Rect(0f, 0f, 1f, 1f)))
        c.addSelection(widget("B", Rect(5f, 5f, 6f, 6f)))
        c.openInspector()
        assertThat(c.inspectorVisible).isTrue()

        c.closeInspector()

        assertThat(c.inspectorVisible).isFalse()
        assertThat(c.panelVisible).isTrue()
        assertThat(c.comments).hasSize(2)
        assertThat(c.currentIndex).isEqualTo(1)
        assertThat(c.highlight).isEqualTo(Rect(5f, 5f, 6f, 6f))
    }

    @Test
    fun `hidePanel and clearAll also close the inspector`() {
        val c = CommenterController()
        c.addSelection(widget("A"))
        c.setCurrentText("note")
        c.openInspector()

        c.hidePanel()
        assertThat(c.inspectorVisible).isFalse()

        c.reopen()
        c.openInspector()
        c.clearAll()
        assertThat(c.inspectorVisible).isFalse()
    }

    @Test
    fun `trashCurrent closes the inspector`() {
        val c = CommenterController()
        c.addSelection(widget("A"))
        c.addSelection(widget("B"))
        c.openInspector()

        c.trashCurrent()

        assertThat(c.inspectorVisible).isFalse()
        assertThat(c.comments).hasSize(1)
    }

    @Test
    fun `addSelection carries the inspector snapshot onto the comment`() {
        val c = CommenterController()
        val data = InspectorData(
            parentBounds = null,
            selectedBounds = Rect(0f, 0f, 10f, 10f),
            parameters = emptyList(),
            modifiers = emptyList(),
        )
        c.addSelection(widget("A"), data)
        assertThat(c.current!!.inspector).isSameInstanceAs(data)
    }
}
