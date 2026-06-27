package io.github.royhcj.uicommenter.capture

import android.view.View
import androidx.compose.runtime.tooling.CompositionData
import androidx.compose.ui.tooling.data.Group
import androidx.compose.ui.tooling.data.UiToolingDataApi
import androidx.compose.ui.tooling.data.asTree

/**
 * Reads the live composition `Group` roots from the `AndroidComposeView`.
 *
 * The Compose runtime stores the set of [CompositionData] it collects as a view
 * tag (`inspection_slot_table_set`) — the same surface Layout Inspector consumes —
 * but only once `isDebugInspectorInfoEnabled` was set before composition (handled
 * by [io.github.royhcj.uicommenter.InspectorInitializer]). Tolerant: returns empty when
 * the tag is absent or parsing fails, so the tool degrades rather than crashes.
 */
@OptIn(UiToolingDataApi::class)
internal fun readCompositionRoots(view: View): List<Group> {
    val tagged = try {
        view.getTag(androidx.compose.ui.R.id.inspection_slot_table_set)
    } catch (_: Throwable) {
        null
    }
    val set = tagged as? Set<*> ?: return emptyList()
    return set.filterIsInstance<CompositionData>().mapNotNull { data ->
        try {
            data.asTree()
        } catch (_: Throwable) {
            null
        }
    }
}
