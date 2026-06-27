package io.github.royhcj.uicommenter.capture

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.tooling.data.Group
import androidx.compose.ui.tooling.data.UiToolingDataApi
import androidx.compose.ui.unit.IntRect
import io.github.royhcj.uicommenter.model.InspectorData
import io.github.royhcj.uicommenter.model.SelectedWidget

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

    /**
     * Resolve the composable at [point] (root/window pixels) by reading the live
     * composition off [view]. Keeps all `ui-tooling-data` types inside this
     * package so callers (e.g. `UiCommenter`) need no opt-in.
     */
    fun locateAt(view: android.view.View, point: Offset): CaptureResult? =
        locate(readCompositionRoots(view), point)

    /** Resolve the composable at [point] (root/window pixels), or null if none local. */
    fun locate(roots: List<Group>, point: Offset): CaptureResult? {
        val hit = deepestLocalHit(
            roots = roots,
            point = point,
            boxOf = { boxOrNull(it) },
            childrenOf = { it.children.toList() },
            isLocal = { inspector.isLocal(it) },
        ) ?: return null
        val localAncestors = hit.path.filter { inspector.isLocal(it) }
        return CaptureResult(
            widget = inspector.resolve(hit.group, localAncestors),
            inspector = inspector.inspect(hit.group, localAncestors),
        )
    }

    private fun boxOrNull(group: Group): IntRect? =
        try {
            group.box.takeIf { it.width > 0 && it.height > 0 }
        } catch (_: Throwable) {
            null
        }
}

/**
 * The capture output for one tap: the public [SelectedWidget] plus the internal
 * [InspectorData] snapshot taken at the same moment (spec §6.2). Internal so the
 * inspector data never widens the exported API.
 */
internal data class CaptureResult(
    val widget: SelectedWidget,
    val inspector: InspectorData?,
)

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

    // Most specific local wins = smallest area containing the point. Area (not
    // path depth) is the right signal: composables nested inside a SubcomposeLayout
    // (e.g. Scaffold/Lazy*) live in a SEPARATE composition tree, so their path
    // depth is not comparable to the host tree's. Ties broken by deeper path.
    var best: HitResult<T>? = null
    var bestArea = Long.MAX_VALUE
    var bestDepth = -1
    for (hit in hits) {
        if (!isLocal(hit.group)) continue
        val hitArea = area(boxOf(hit.group))
        val depth = hit.path.size
        if (hitArea < bestArea || (hitArea == bestArea && depth > bestDepth)) {
            best = hit
            bestArea = hitArea
            bestDepth = depth
        }
    }
    return best
}

private fun IntRect.containsPoint(point: Offset): Boolean =
    point.x >= left && point.x < right && point.y >= top && point.y < bottom

private fun area(box: IntRect?): Long =
    if (box == null) Long.MAX_VALUE else box.width.toLong() * box.height.toLong()
