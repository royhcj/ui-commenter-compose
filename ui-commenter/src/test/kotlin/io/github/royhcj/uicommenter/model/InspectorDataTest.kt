package io.github.royhcj.uicommenter.model

import androidx.compose.ui.geometry.Rect
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class InspectorDataTest {

    private fun data(parent: Rect?, selected: Rect) = InspectorData(
        parentBounds = parent,
        selectedBounds = selected,
        parameters = emptyList(),
        modifiers = emptyList(),
    )

    @Test
    fun `per-side gaps are the inset of the child within the parent`() {
        val gaps = data(
            parent = Rect(0f, 0f, 100f, 100f),
            selected = Rect(10f, 20f, 70f, 90f),
        ).gaps

        assertThat(gaps).isNotNull()
        assertThat(gaps!!.left.value).isEqualTo(10f)
        assertThat(gaps.top.value).isEqualTo(20f)
        assertThat(gaps.right.value).isEqualTo(30f) // 100 - 70
        assertThat(gaps.bottom.value).isEqualTo(10f) // 100 - 90
        listOf(gaps.left, gaps.top, gaps.right, gaps.bottom).forEach {
            assertThat(it.approximate).isFalse()
        }
    }

    @Test
    fun `negative gap clamps to zero and is flagged approximate`() {
        val gaps = data(
            parent = Rect(0f, 0f, 100f, 100f),
            selected = Rect(-5f, 10f, 110f, 90f), // overflows left and right
        ).gaps!!

        assertThat(gaps.left.value).isEqualTo(0f)
        assertThat(gaps.left.approximate).isTrue()
        assertThat(gaps.right.value).isEqualTo(0f)
        assertThat(gaps.right.approximate).isTrue()
        assertThat(gaps.top.approximate).isFalse()
    }

    @Test
    fun `no parent yields null gaps`() {
        assertThat(data(parent = null, selected = Rect(0f, 0f, 10f, 10f)).gaps).isNull()
    }

    @Test
    fun `empty bounds yield null gaps`() {
        assertThat(data(parent = Rect.Zero, selected = Rect(0f, 0f, 10f, 10f)).gaps).isNull()
        assertThat(data(parent = Rect(0f, 0f, 10f, 10f), selected = Rect.Zero).gaps).isNull()
    }
}
