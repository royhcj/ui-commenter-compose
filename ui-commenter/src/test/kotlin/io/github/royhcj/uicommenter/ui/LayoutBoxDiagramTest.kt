package io.github.royhcj.uicommenter.ui

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class LayoutBoxDiagramTest {

    private val canvas = Size(200f, 200f)
    private val pad = 20f // avail = 160 x 160

    @Test
    fun `null for empty selected bounds`() {
        assertThat(computeDiagramGeometry(Rect.Zero, null, canvas, pad)).isNull()
    }

    @Test
    fun `null when canvas smaller than padding`() {
        assertThat(
            computeDiagramGeometry(Rect(0f, 0f, 10f, 10f), null, Size(10f, 10f), pad),
        ).isNull()
    }

    @Test
    fun `no parent letterboxes the selected box centered`() {
        // Square selected → scaled to fill the 160x160 avail area, centered.
        val geo = computeDiagramGeometry(Rect(0f, 0f, 100f, 100f), null, canvas, pad)!!
        assertThat(geo.parent).isNull()
        assertThat(geo.selected.left).isWithin(0.01f).of(20f)
        assertThat(geo.selected.top).isWithin(0.01f).of(20f)
        assertThat(geo.selected.width).isWithin(0.01f).of(160f)
        assertThat(geo.selected.height).isWithin(0.01f).of(160f)
    }

    @Test
    fun `selected sits proportionally inside the parent frame`() {
        val parent = Rect(0f, 0f, 100f, 100f)
        val selected = Rect(25f, 25f, 75f, 75f) // centered, half-size
        val geo = computeDiagramGeometry(selected, parent, canvas, pad)!!

        assertThat(geo.parent).isNotNull()
        // Parent fills the avail area.
        assertThat(geo.parent!!.width).isWithin(0.01f).of(160f)
        // Selected is half the parent, centered → 80x80 centered in the parent.
        assertThat(geo.selected.width).isWithin(0.01f).of(80f)
        assertThat(geo.selected.height).isWithin(0.01f).of(80f)
        assertThat(geo.selected.center.x).isWithin(0.01f).of(geo.parent.center.x)
        assertThat(geo.selected.center.y).isWithin(0.01f).of(geo.parent.center.y)
    }

    @Test
    fun `wide parent letterboxes preserving aspect ratio`() {
        val parent = Rect(0f, 0f, 200f, 50f) // 4:1
        val geo = computeDiagramGeometry(Rect(0f, 0f, 100f, 50f), parent, canvas, pad)!!
        // scale = min(160/200, 160/50) = 0.8 → parent 160 x 40.
        assertThat(geo.parent!!.width).isWithin(0.01f).of(160f)
        assertThat(geo.parent.height).isWithin(0.01f).of(40f)
        // Centered vertically within the avail area.
        assertThat(geo.parent.center.y).isWithin(0.01f).of(100f)
    }

    @Test
    fun `tiny selected box keeps a minimum drawable size`() {
        val parent = Rect(0f, 0f, 1000f, 1000f)
        val selected = Rect(0f, 0f, 1f, 1f)
        val geo = computeDiagramGeometry(selected, parent, canvas, pad)!!
        assertThat(geo.selected.width).isAtLeast(2f)
        assertThat(geo.selected.height).isAtLeast(2f)
    }
}
