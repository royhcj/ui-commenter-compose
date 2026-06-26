package tw.larvata.uicommenter.capture

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.tooling.data.Group
import androidx.compose.ui.tooling.data.UiToolingDataApi
import androidx.compose.ui.unit.IntRect
import tw.larvata.uicommenter.model.SelectedWidget

/**
 * Geometric hit test over the composition `Group` tree (spec §6, plan Phase 3).
 *
 * Unlike a consumption-based pointer hit test, this walks the tree and collects
 * every group whose `box` contains the tap point, then accepts the **deepest
 * local** group (filtering out framework/self groups via [CompositionInspector]).
 * The pure traversal lives in [deepestLocalHit] so it is JVM-unit-testable on a
 * constructed tree without a running composition.
 */
@OptIn(UiToolingDataApi::class)
internal class WidgetLocator(private val inspector: CompositionInspector) {

    /** Resolve the composable at [point] (root/window pixels), or null if none local. */
    fun locate(roots: List<Group>, point: Offset): SelectedWidget? {
        val hit = deepestLocalHit(
            roots = roots,
            point = point,
            boxOf = { boxOrNull(it) },
            childrenOf = { it.children.toList() },
            isLocal = { inspector.isLocal(it) },
        ) ?: return null
        val localAncestors = hit.path.filter { inspector.isLocal(it) }
        return inspector.resolve(hit.group, localAncestors)
    }

    private fun boxOrNull(group: Group): IntRect? =
        try {
            group.box.takeIf { it.width > 0 && it.height > 0 }
        } catch (_: Throwable) {
            null
        }
}

/** A containing group together with its ancestor path (outermost first, excluding itself). */
internal data class HitResult<T>(val group: T, val path: List<T>)

/**
 * Pure geometric resolver: of every node whose box contains [point], return the
 * deepest **local** one (ties broken by smallest area — the most specific). Pure
 * and generic so it can be unit-tested against a fake tree.
 */
internal fun <T> deepestLocalHit(
    roots: List<T>,
    point: Offset,
    boxOf: (T) -> IntRect?,
    childrenOf: (T) -> List<T>,
    isLocal: (T) -> Boolean,
): HitResult<T>? {
    val hits = mutableListOf<HitResult<T>>()

    fun visit(node: T, path: List<T>) {
        val box = boxOf(node)
        if (box != null && box.containsPoint(point)) {
            hits.add(HitResult(node, path))
        }
        val childPath = path + node
        childrenOf(node).forEach { visit(it, childPath) }
    }
    roots.forEach { visit(it, emptyList()) }

    // Deepest local wins; ties broken by smallest area (most specific).
    var best: HitResult<T>? = null
    var bestDepth = -1
    var bestArea = Long.MAX_VALUE
    for (hit in hits) {
        if (!isLocal(hit.group)) continue
        val depth = hit.path.size
        val hitArea = area(boxOf(hit.group))
        if (depth > bestDepth || (depth == bestDepth && hitArea < bestArea)) {
            best = hit
            bestDepth = depth
            bestArea = hitArea
        }
    }
    return best
}

private fun IntRect.containsPoint(point: Offset): Boolean =
    point.x >= left && point.x < right && point.y >= top && point.y < bottom

private fun area(box: IntRect?): Long =
    if (box == null) Long.MAX_VALUE else box.width.toLong() * box.height.toLong()
