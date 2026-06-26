package tw.larvata.uicommenter.capture

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.InspectableValue
import androidx.compose.ui.semantics.SemanticsModifier
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.tooling.data.Group
import androidx.compose.ui.tooling.data.SourceLocation
import androidx.compose.ui.tooling.data.UiToolingDataApi
import androidx.compose.ui.unit.IntRect
import tw.larvata.uicommenter.UiCommenterConfig
import tw.larvata.uicommenter.model.SelectedWidget
import tw.larvata.uicommenter.model.SourceContext

/**
 * The single point of contact with `androidx.compose.ui.tooling.data` (spec §10).
 *
 * Reads a [Group] from the composition tree into a [SelectedWidget] — source
 * location, name, test tag, bounds, ancestry — tolerantly (missing fields → null,
 * never throws) and behind one scoped `@OptIn(UiToolingDataApi::class)`. Source
 * classification is delegated to the pure [SourceClassifier].
 */
@OptIn(UiToolingDataApi::class)
internal class CompositionInspector(private val config: UiCommenterConfig) {

    /**
     * Resolve [group] (the selected leaf) into a [SelectedWidget]. [ancestors] is
     * the chain of enclosing **local** groups, outermost first, used to build the
     * readable path.
     */
    fun resolve(group: Group, ancestors: List<Group>): SelectedWidget {
        val (file, line) = locationOf(group)
        val name = nameOf(group)
        val path = buildAncestry(ancestors, name)
        return SelectedWidget(
            file = file,
            line = line,
            name = name,
            testTag = testTagOf(group),
            ancestry = path,
            bounds = boundsOf(group),
        )
    }

    /** Whether [group] belongs to the host app's own source (spec §6.3). */
    fun isLocal(group: Group): Boolean =
        SourceClassifier.isLocal(sourceContextOf(group), config.localSourcePredicate)

    /** Pull the classifier inputs out of a group, tolerant of missing data. */
    fun sourceContextOf(group: Group): SourceContext {
        val location = locationOrNull(group)
        return SourceContext(
            fileName = location?.sourceFile?.takeIf { it.isNotBlank() },
            packageHash = location?.packageHash,
            name = group.name,
        )
    }

    /** `(fileName?, line?)` from the group's [SourceLocation]; never throws. */
    private fun locationOf(group: Group): Pair<String?, Int?> {
        val location = locationOrNull(group) ?: return null to null
        val file = location.sourceFile?.takeIf { it.isNotBlank() }
        val line = location.lineNumber.takeIf { it > 0 }
        return if (file != null) file to line else null to null
    }

    private fun locationOrNull(group: Group): SourceLocation? =
        try {
            group.location
        } catch (_: Throwable) {
            null
        }

    private fun nameOf(group: Group): String =
        group.name?.takeIf { it.isNotBlank() } ?: UNKNOWN_NAME

    /**
     * Recover `Modifier.testTag(...)`. In current Compose this is a dedicated
     * `TestTagElement` (exposed via [InspectableValue] as `testTag`/`tag`); we
     * also handle the semantics-based form and fall back to reflection for
     * version drift. All paths are best-effort and never throw.
     */
    private fun testTagOf(group: Group): String? {
        val modifiers = try {
            group.modifierInfo
        } catch (_: Throwable) {
            return null
        }
        for (info in modifiers) {
            val modifier = info.modifier
            (tagFromInspectableValue(modifier)
                ?: tagFromSemantics(modifier)
                ?: tagFromReflection(modifier))
                ?.takeIf { it.isNotBlank() }
                ?.let { return it }
        }
        return null
    }

    /** `TestTagElement` surfaces as an InspectableValue named "testTag". */
    private fun tagFromInspectableValue(modifier: Any): String? {
        return try {
            val inspectable = modifier as? InspectableValue ?: return null
            if (inspectable.nameFallback != "testTag") return null
            inspectable.inspectableElements
                .firstOrNull { it.name == "tag" }
                ?.value as? String
        } catch (_: Throwable) {
            null
        }
    }

    /** Explicit `semantics { testTag = ... }` lands on a SemanticsModifier. */
    private fun tagFromSemantics(modifier: Any): String? {
        return try {
            if (modifier !is SemanticsModifier) return null
            modifier.semanticsConfiguration
                .getOrElseNullable(SemanticsProperties.TestTag) { null }
        } catch (_: Throwable) {
            null
        }
    }

    /** Last resort across Compose versions: a `tag` field on a *TestTag* element. */
    private fun tagFromReflection(modifier: Any): String? {
        return try {
            if (!modifier.javaClass.simpleName.contains("TestTag")) return null
            val field = modifier.javaClass.getDeclaredField("tag").apply { isAccessible = true }
            field.get(modifier) as? String
        } catch (_: Throwable) {
            null
        }
    }

    private fun boundsOf(group: Group): Rect =
        try {
            group.box.toRect()
        } catch (_: Throwable) {
            Rect.Zero
        }

    /**
     * Outermost-first local ancestor names plus the selected [leafName], capped at
     * [UiCommenterConfig.maxAncestors] keeping the nearest entries (spec §6 item 4).
     */
    private fun buildAncestry(ancestors: List<Group>, leafName: String): List<String> {
        val names = ancestors.mapNotNull { it.name?.takeIf { n -> n.isNotBlank() } } + leafName
        val cap = config.maxAncestors.coerceAtLeast(1)
        return if (names.size > cap) names.takeLast(cap) else names
    }

    private fun IntRect.toRect(): Rect =
        Rect(left.toFloat(), top.toFloat(), right.toFloat(), bottom.toFloat())

    private companion object {
        const val UNKNOWN_NAME = "Composable"
    }
}
