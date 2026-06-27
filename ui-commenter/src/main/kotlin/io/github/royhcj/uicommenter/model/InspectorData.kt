package io.github.royhcj.uicommenter.model

import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Rect

/**
 * Immutable snapshot of the richer inspector data for a selected composable
 * (spec §6.2, §10). Computed once at selection time from the hit `Group` plus its
 * nearest local ancestor, and carried alongside the [SelectedWidget]. Holds only
 * frozen values, so there is no defunct-element / rebuilt-since-selection concern.
 *
 * Internal: no public API change (spec §6.6). The base capture/prompt pipeline
 * never reads it.
 */
@Immutable
internal data class InspectorData(
    /** Box of the nearest local parent in root pixels, or null when none. */
    val parentBounds: Rect?,
    /** Name of the nearest local parent, for the diagram's outer-box label. */
    val parentName: String? = null,
    /** Box of the selected composable in root pixels (mirror of [SelectedWidget.bounds]). */
    val selectedBounds: Rect,
    /** Call parameters of the composable (`Group.parameters`), one row each. */
    val parameters: List<PropertyRow>,
    /** Applied `Modifier.*` chain (`Group.modifierInfo`), one row each. */
    val modifiers: List<PropertyRow>,
    /** Group kind label (e.g. `CallGroup` / `NodeGroup`) for layout debugging. */
    val groupKind: String? = null,
) {
    /**
     * Per-side inset of the selected box within the parent box (top/bottom/left/right),
     * clamped to 0, or null when there is no parent or no usable geometry. Each
     * value's `approximate` flag marks a side where the child overflowed the parent
     * (a negative raw gap, clamped to 0; spec §6.3, §9).
     */
    val gaps: SideGaps?
        get() {
            val parent = parentBounds ?: return null
            if (selectedBounds == Rect.Zero || parent == Rect.Zero) return null
            return SideGaps(
                top = Gap((selectedBounds.top - parent.top)),
                bottom = Gap((parent.bottom - selectedBounds.bottom)),
                left = Gap((selectedBounds.left - parent.left)),
                right = Gap((parent.right - selectedBounds.right)),
            )
        }
}

/** A single name → value row in the property table, with a default marker. */
@Immutable
internal data class PropertyRow(
    val name: String,
    val value: String,
    val isDefault: Boolean = false,
)

/** One side's gap: the clamped distance, and whether it was clamped from negative. */
@Immutable
internal data class Gap(private val raw: Float) {
    /** The displayable distance, never negative. */
    val value: Float get() = raw.coerceAtLeast(0f)

    /** True when the raw gap was negative (child overflows the parent on this side). */
    val approximate: Boolean get() = raw < 0f
}

/** Per-side gaps between the selected box and its parent box. */
@Immutable
internal data class SideGaps(
    val top: Gap,
    val bottom: Gap,
    val left: Gap,
    val right: Gap,
)
