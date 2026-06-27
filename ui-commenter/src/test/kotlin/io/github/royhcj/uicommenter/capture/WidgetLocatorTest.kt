package io.github.royhcj.uicommenter.capture

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.IntRect
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class WidgetLocatorTest {

    private data class FakeNode(
        val name: String,
        val box: IntRect?,
        val local: Boolean,
        val children: List<FakeNode> = emptyList(),
    )

    private fun locate(roots: List<FakeNode>, point: Offset): HitResult<FakeNode>? =
        deepestLocalHit(
            roots = roots,
            point = point,
            boxOf = { it.box },
            childrenOf = { it.children },
            isLocal = { it.local },
        )

    private fun rect(l: Int, t: Int, r: Int, b: Int) = IntRect(l, t, r, b)

    @Test
    fun `nested leaf inside containing boxes returns the leaf`() {
        val leaf = FakeNode("Leaf", rect(40, 40, 60, 60), local = true)
        val mid = FakeNode("Mid", rect(20, 20, 80, 80), local = true, children = listOf(leaf))
        val root = FakeNode("Root", rect(0, 0, 100, 100), local = true, children = listOf(mid))

        val hit = locate(listOf(root), Offset(50f, 50f))

        assertThat(hit).isNotNull()
        assertThat(hit!!.group.name).isEqualTo("Leaf")
        assertThat(hit.path.map { it.name }).containsExactly("Root", "Mid").inOrder()
    }

    @Test
    fun `full-screen non-local wrapper is skipped for local content beneath`() {
        val local = FakeNode("AppCard", rect(10, 10, 90, 90), local = true)
        val wrapper = FakeNode("Overlay", rect(0, 0, 100, 100), local = false, children = listOf(local))

        val hit = locate(listOf(wrapper), Offset(50f, 50f))

        assertThat(hit!!.group.name).isEqualTo("AppCard")
    }

    @Test
    fun `deepest local is chosen even when a deeper framework group also contains the point`() {
        val frameworkLeaf = FakeNode("Surface", rect(45, 45, 55, 55), local = false)
        val appButton = FakeNode("Button", rect(40, 40, 60, 60), local = true, children = listOf(frameworkLeaf))
        val root = FakeNode("Screen", rect(0, 0, 100, 100), local = true, children = listOf(appButton))

        val hit = locate(listOf(root), Offset(50f, 50f))

        assertThat(hit!!.group.name).isEqualTo("Button")
    }

    @Test
    fun `ties at same depth pick the smallest area`() {
        val big = FakeNode("Big", rect(0, 0, 100, 100), local = true)
        val small = FakeNode("Small", rect(40, 40, 60, 60), local = true)
        val root = FakeNode("Root", rect(0, 0, 100, 100), local = false, children = listOf(big, small))

        val hit = locate(listOf(root), Offset(50f, 50f))

        assertThat(hit!!.group.name).isEqualTo("Small")
    }

    @Test
    fun `point outside all boxes returns null`() {
        val root = FakeNode("Root", rect(0, 0, 50, 50), local = true)
        assertThat(locate(listOf(root), Offset(80f, 80f))).isNull()
    }

    @Test
    fun `no local groups returns null`() {
        val leaf = FakeNode("Surface", rect(40, 40, 60, 60), local = false)
        val root = FakeNode("Framework", rect(0, 0, 100, 100), local = false, children = listOf(leaf))
        assertThat(locate(listOf(root), Offset(50f, 50f))).isNull()
    }

    @Test
    fun `zero-size or null boxes are ignored`() {
        val empty = FakeNode("Empty", null, local = true)
        val zero = FakeNode("Zero", rect(50, 50, 50, 50), local = true)
        val real = FakeNode("Real", rect(0, 0, 100, 100), local = true)
        val root = FakeNode("Root", rect(0, 0, 100, 100), local = false, children = listOf(empty, zero, real))

        val hit = locate(listOf(root), Offset(50f, 50f))
        assertThat(hit!!.group.name).isEqualTo("Real")
    }
}
