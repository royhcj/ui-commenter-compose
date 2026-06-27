package io.github.royhcj.uicommenter.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.royhcj.uicommenter.model.WidgetComment

/**
 * The controlled comment sheet (spec §8.4–8.5). Stateless: it renders the current
 * comment's read-only identity plus an editable text field, and surfaces every
 * action through callbacks. No capture, clipboard, or list ownership here — the
 * overlay/controller holds all state.
 */
@Composable
internal fun CommentPanel(
    comment: WidgetComment,
    index: Int,
    total: Int,
    onTextChange: (String) -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onTrash: () -> Unit,
    onClearAll: () -> Unit,
    onCopy: () -> Unit,
    onInspect: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val sheetShape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp)
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .shadow(elevation = 16.dp, shape = sheetShape, clip = false)
            .testTag(TAG_PANEL),
        shape = sheetShape,
        tonalElevation = 3.dp,
        shadowElevation = 8.dp,
        color = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            TopRow(index, total, onPrev, onNext, onTrash)
            IdentityBlock(comment, onInspect)
            OutlinedTextField(
                value = comment.text,
                onValueChange = onTextChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(TAG_FIELD),
                label = { Text("Comment") },
                keyboardOptions = KeyboardOptions.Default,
                minLines = 2,
            )
            BottomRow(onClearAll, onCopy)
        }
    }
}

@Composable
private fun TopRow(
    index: Int,
    total: Int,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onTrash: () -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = "UI Commenter",
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.weight(1f),
        )
        IconButton(
            onClick = onPrev,
            enabled = index > 0,
            modifier = Modifier.testTag(TAG_PREV),
        ) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Previous comment")
        }
        Text(
            text = "${index + 1}/$total",
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.testTag(TAG_INDICATOR),
        )
        IconButton(
            onClick = onNext,
            enabled = index < total - 1,
            modifier = Modifier.testTag(TAG_NEXT),
        ) {
            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Next comment")
        }
        IconButton(
            onClick = onTrash,
            modifier = Modifier.testTag(TAG_TRASH),
        ) {
            Icon(Icons.Default.Delete, contentDescription = "Delete this comment")
        }
    }
}

@Composable
private fun IdentityBlock(comment: WidgetComment, onInspect: () -> Unit) {
    val widget = comment.widget
    Row(verticalAlignment = Alignment.Top) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            IdentityLine("Name", widget.name)
            widget.testTag?.takeIf { it.isNotBlank() }?.let { IdentityLine("Tag", it) }
            if (widget.ancestry.isNotEmpty()) {
                IdentityLine("Path", widget.ancestry.joinToString(" › "))
            }
            IdentityLine("File", widget.relativeLocation ?: "(source location unavailable)")
        }
        FilledTonalIconButton(
            onClick = onInspect,
            modifier = Modifier.testTag(TAG_INSPECT),
        ) {
            Icon(Icons.Default.Straighten, contentDescription = "Inspect widget")
        }
    }
}

@Composable
private fun IdentityLine(label: String, value: String) {
    Row {
        Text(
            text = "$label:",
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(end = 8.dp),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun BottomRow(onClearAll: () -> Unit, onCopy: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TextButton(onClick = onClearAll, modifier = Modifier.testTag(TAG_CLEAR)) {
            Text("Clear All")
        }
        Button(onClick = onCopy, modifier = Modifier.testTag(TAG_COPY)) {
            Text("Copy Prompt")
        }
    }
}

internal const val TAG_PANEL = "uicommenter_panel"
internal const val TAG_FIELD = "uicommenter_field"
internal const val TAG_PREV = "uicommenter_prev"
internal const val TAG_NEXT = "uicommenter_next"
internal const val TAG_INDICATOR = "uicommenter_indicator"
internal const val TAG_TRASH = "uicommenter_trash"
internal const val TAG_CLEAR = "uicommenter_clear"
internal const val TAG_COPY = "uicommenter_copy"
internal const val TAG_INSPECT = "uicommenter_inspect"
