package io.github.royhcj.uicommenter.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.royhcj.uicommenter.model.InspectorData
import io.github.royhcj.uicommenter.model.PropertyRow
import io.github.royhcj.uicommenter.model.SelectedWidget

/**
 * The read-only Widget Inspector sheet (spec §5, §7.2). Stateless: renders the
 * selected composable's [widget] identity + geometry and the [data] snapshot's
 * diagram and property tables, surfacing dismissal/copy through callbacks. Renders
 * inside the overlay's tool [MaterialTheme]; handles every §9 fallback (no parent,
 * empty bounds, empty parameters/modifiers).
 */
@Composable
internal fun WidgetInspectorSheet(
    widget: SelectedWidget,
    data: InspectorData?,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    onCopy: (() -> Unit)? = null,
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag(TAG_INSPECTOR_SHEET),
        tonalElevation = 4.dp,
        shadowElevation = 12.dp,
        color = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Header(widget.name, onClose)

            if (data != null && data.selectedBounds != Rect.Zero) {
                LayoutBoxDiagram(data)
            } else {
                Note("Geometry unavailable for this composable.")
            }

            Section("Identity") { IdentityRows(widget) }

            Section("Geometry") { GeometryRows(widget, data) }

            Section("Modifiers") {
                PropertyTable(data?.modifiers.orEmpty(), emptyNote = "No modifiers captured.")
            }

            Section("Parameters") {
                PropertyTable(data?.parameters.orEmpty(), emptyNote = "No parameters captured.")
            }

            if (onCopy != null) {
                TextButton(
                    onClick = onCopy,
                    modifier = Modifier.testTag(TAG_INSPECTOR_COPY),
                ) { Text("Copy details") }
            }
        }
    }
}

@Composable
private fun Header(name: String, onClose: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            Icons.Default.Straighten,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(end = 8.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text("Widget Inspector", style = MaterialTheme.typography.labelMedium)
            Text(
                text = name,
                style = MaterialTheme.typography.titleLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        IconButton(onClick = onClose, modifier = Modifier.testTag(TAG_INSPECTOR_CLOSE)) {
            Icon(Icons.Default.Close, contentDescription = "Close inspector")
        }
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
        )
        content()
    }
}

@Composable
private fun IdentityRows(widget: SelectedWidget) {
    KeyValueRow("Name", widget.name)
    widget.testTag?.takeIf { it.isNotBlank() }?.let { KeyValueRow("Tag", it) }
    if (widget.ancestry.isNotEmpty()) {
        KeyValueRow("Path", widget.ancestry.joinToString(" › "))
    }
    KeyValueRow("File", widget.relativeLocation ?: "(source location unavailable)")
}

@Composable
private fun GeometryRows(widget: SelectedWidget, data: InspectorData?) {
    val b = widget.bounds
    if (b == Rect.Zero) {
        Note("Geometry unavailable for this composable.")
    } else {
        KeyValueRow("Size", "${fmt(b.width)} × ${fmt(b.height)}")
        KeyValueRow("Global offset", "(${fmt(b.left)}, ${fmt(b.top)})")
    }
    val parent = data?.parentBounds
    if (parent != null) {
        KeyValueRow("Parent box", "${fmt(parent.width)} × ${fmt(parent.height)} @ (${fmt(parent.left)}, ${fmt(parent.top)})")
        data.gaps?.let { g ->
            KeyValueRow(
                "Gaps (t/b/l/r)",
                "${gap(g.top.value, g.top.approximate)} / ${gap(g.bottom.value, g.bottom.approximate)} / " +
                    "${gap(g.left.value, g.left.approximate)} / ${gap(g.right.value, g.right.approximate)}",
            )
        }
    } else {
        Note("No local parent (outermost local composable).")
    }
    Note("Constraints: not available in Compose tooling.")
}

@Composable
private fun PropertyTable(rows: List<PropertyRow>, emptyNote: String) {
    if (rows.isEmpty()) {
        Note(emptyNote)
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        rows.forEach { PropertyRowView(it) }
    }
}

@Composable
private fun PropertyRowView(row: PropertyRow) {
    val deemphasis = if (row.isDefault) {
        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    Row(modifier = Modifier.fillMaxWidth().testTag(TAG_INSPECTOR_PROPERTY_ROW)) {
        Text(
            text = row.name,
            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
            color = deemphasis,
            modifier = Modifier.padding(end = 8.dp),
        )
        Text(
            text = row.value,
            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
            color = deemphasis,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (row.isDefault) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.testTag(TAG_INSPECTOR_DEFAULT_BADGE),
            ) {
                Text(
                    text = "default",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                )
            }
        }
    }
}

@Composable
private fun KeyValueRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = "$label:",
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(end = 8.dp),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun Note(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

private fun fmt(v: Float): String = ((v * 10).toLong() / 10.0).toString()
private fun gap(v: Float, approximate: Boolean): String = (if (approximate) "~" else "") + fmt(v)

internal const val TAG_INSPECTOR_SHEET = "uicommenter_inspector_sheet"
internal const val TAG_INSPECTOR_CLOSE = "uicommenter_inspector_close"
internal const val TAG_INSPECTOR_COPY = "uicommenter_inspector_copy"
internal const val TAG_INSPECTOR_PROPERTY_ROW = "uicommenter_inspector_property_row"
internal const val TAG_INSPECTOR_DEFAULT_BADGE = "uicommenter_inspector_default_badge"
