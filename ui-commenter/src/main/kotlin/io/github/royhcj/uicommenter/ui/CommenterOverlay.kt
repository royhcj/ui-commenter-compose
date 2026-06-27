package io.github.royhcj.uicommenter.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import io.github.royhcj.uicommenter.CommenterController
import io.github.royhcj.uicommenter.UiCommenterConfig
import io.github.royhcj.uicommenter.capture.CaptureResult
import io.github.royhcj.uicommenter.format.PromptFormatter
import io.github.royhcj.uicommenter.model.InspectorData
import io.github.royhcj.uicommenter.model.SelectedWidget
import kotlin.math.roundToInt

/**
 * The stateful overlay (spec §8, §9). Draws over [content]: arms a tap interceptor
 * in select mode, highlights the selection, hosts the FAB cluster and the
 * [CommentPanel], and runs the copy/clear/snackbar flow. The tool chrome is
 * re-themed in its own [MaterialTheme] (§8.9); [content] keeps the host theme.
 *
 * Capture and clipboard are injected ([selectAt], [copyToClipboard]) so the overlay
 * is testable without a real composition.
 */
@Composable
internal fun CommenterOverlay(
    config: UiCommenterConfig,
    controller: CommenterController,
    selectAt: (Offset) -> CaptureResult?,
    copyToClipboard: (String) -> Unit,
    content: @Composable () -> Unit,
) {
    val formatter = remember(config) { PromptFormatter(config) }
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val toolScheme = config.colorScheme
        ?: if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme()

    Box(modifier = Modifier.fillMaxSize()) {
        content()

        MaterialTheme(colorScheme = toolScheme) {
            // Selection highlight (drawn in root pixels).
            controller.highlight?.let { rect ->
                // No pointerInput here → the highlight never intercepts touches.
                Box(modifier = Modifier.fillMaxSize().testTag(TAG_HIGHLIGHT)) {
                    androidx.compose.foundation.Canvas(modifier = Modifier.fillMaxSize()) {
                        drawRect(
                            color = config.highlightColor,
                            topLeft = Offset(rect.left, rect.top),
                            size = Size(rect.width, rect.height),
                            style = Stroke(width = 4f),
                        )
                        drawRect(
                            color = config.highlightColor.copy(alpha = 0.12f),
                            topLeft = Offset(rect.left, rect.top),
                            size = Size(rect.width, rect.height),
                        )
                    }
                }
            }

            // Tap interceptor — present (and intercepting) ONLY while armed.
            if (controller.selectMode) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(config.highlightColor.copy(alpha = 0.06f))
                        .testTag(TAG_INTERCEPTOR)
                        .pointerInput(Unit) {
                            detectTapGestures { offset ->
                                selectAt(offset)?.let { controller.addSelection(it.widget, it.inspector) }
                            }
                        },
                )
                HintChip()
            }

            // FAB cluster — hidden while the sheet is open.
            if (!controller.panelVisible) {
                FabCluster(
                    selectMode = controller.selectMode,
                    commentCount = controller.comments.size,
                    dragOffset = controller.fabOffset,
                    onDrag = { controller.fabOffset += it },
                    onToggleSelect = controller::toggleSelectMode,
                    onReopen = controller::reopen,
                )
            }

            // The comment sheet + outside-tap scrim.
            if (controller.panelVisible) {
                val current = controller.current
                if (current != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(Unit) {
                                detectTapGestures { controller.hidePanel() }
                            }
                            .testTag(TAG_SCRIM),
                    )
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
                        CommentPanel(
                            comment = current,
                            index = controller.currentIndex,
                            total = controller.comments.size,
                            onTextChange = controller::setCurrentText,
                            onPrev = controller::prev,
                            onNext = controller::next,
                            onTrash = controller::trashCurrent,
                            onClearAll = controller::clearAll,
                            onCopy = {
                                val text = formatter.buildAll(controller.comments)
                                copyToClipboard(text)
                                controller.clearAll()
                                scope.launch { snackbarHostState.showSnackbar("Copied prompt to clipboard") }
                            },
                            onInspect = controller::openInspector,
                        )
                    }

                    // Inspector sheet, layered above the panel with its own
                    // outside-tap barrier. Closing reveals the panel unchanged.
                    if (controller.inspectorVisible) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .pointerInput(Unit) {
                                    detectTapGestures { controller.closeInspector() }
                                }
                                .testTag(TAG_INSPECTOR_SCRIM),
                        )
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
                            WidgetInspectorSheet(
                                widget = current.widget,
                                data = current.inspector,
                                onClose = controller::closeInspector,
                                onCopy = {
                                    copyToClipboard(inspectorDetails(current.widget, current.inspector))
                                    scope.launch { snackbarHostState.showSnackbar("Copied inspector details") }
                                },
                            )
                        }
                    }
                }
            }

            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
                SnackbarHost(hostState = snackbarHostState) { data ->
                    Snackbar(modifier = Modifier.padding(16.dp)) { Text(data.visuals.message) }
                }
            }
        }
    }
}

@Composable
private fun HintChip() {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Surface(
            modifier = Modifier.padding(top = 24.dp).testTag(TAG_HINT),
            tonalElevation = 3.dp,
            shadowElevation = 4.dp,
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.inverseSurface,
        ) {
            Text(
                text = "Tap a composable to comment on it",
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.inverseOnSurface,
            )
        }
    }
}

@Composable
private fun FabCluster(
    selectMode: Boolean,
    commentCount: Int,
    dragOffset: Offset,
    onDrag: (Offset) -> Unit,
    onToggleSelect: () -> Unit,
    onReopen: () -> Unit,
) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.BottomEnd) {
        Column(
            modifier = Modifier
                .offset { IntOffset(dragOffset.x.roundToInt(), dragOffset.y.roundToInt()) }
                .padding(16.dp)
                .pointerInput(Unit) {
                    detectDragGestures { _, drag -> onDrag(drag) }
                },
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.End,
        ) {
            // Pick-widget button on top.
            FloatingActionButton(
                onClick = onToggleSelect,
                modifier = Modifier.testTag(TAG_TOGGLE),
            ) {
                Icon(
                    imageVector = if (selectMode) Icons.Default.Close else Icons.Default.TouchApp,
                    contentDescription = if (selectMode) "Exit select mode" else "Select a composable",
                )
            }
            // Edit-comment button underneath (rides the comment-count badge), only
            // when there are comments and we are not selecting.
            if (commentCount > 0 && !selectMode) {
                BadgedBox(
                    badge = { Badge { Text("$commentCount") } },
                    modifier = Modifier.testTag(TAG_REOPEN),
                ) {
                    FloatingActionButton(onClick = onReopen) {
                        Icon(Icons.Default.Edit, contentDescription = "Reopen comments")
                    }
                }
            }
        }
    }
}

internal const val TAG_HIGHLIGHT = "uicommenter_highlight"
internal const val TAG_INTERCEPTOR = "uicommenter_interceptor"
internal const val TAG_HINT = "uicommenter_hint"
internal const val TAG_SCRIM = "uicommenter_scrim"
internal const val TAG_TOGGLE = "uicommenter_toggle"
internal const val TAG_REOPEN = "uicommenter_reopen"
internal const val TAG_INSPECTOR_SCRIM = "uicommenter_inspector_scrim"

/** Plain-text dump of the inspector's identity + geometry + properties for the clipboard (spec §5.6). */
internal fun inspectorDetails(widget: SelectedWidget, data: InspectorData?): String = buildString {
    appendLine("Widget Inspector — ${widget.name}")
    widget.testTag?.takeIf { it.isNotBlank() }?.let { appendLine("Tag: $it") }
    if (widget.ancestry.isNotEmpty()) appendLine("Path: ${widget.ancestry.joinToString(" › ")}")
    appendLine("File: ${widget.relativeLocation ?: "(source location unavailable)"}")
    val b = widget.bounds
    appendLine("Size: ${b.width} × ${b.height}")
    appendLine("Global offset: (${b.left}, ${b.top})")
    data?.parentBounds?.let { p ->
        appendLine("Parent box: ${p.width} × ${p.height} @ (${p.left}, ${p.top})")
    }
    data?.gaps?.let { g ->
        appendLine("Gaps t/b/l/r: ${g.top.value} / ${g.bottom.value} / ${g.left.value} / ${g.right.value}")
    }
    appendLine("Constraints: not available in Compose tooling.")
    data?.modifiers?.takeIf { it.isNotEmpty() }?.let { mods ->
        appendLine("Modifiers:")
        mods.forEach { appendLine("  ${it.name}${if (it.value.isBlank()) "" else " [${it.value}]"}") }
    }
    data?.parameters?.takeIf { it.isNotEmpty() }?.let { params ->
        appendLine("Parameters:")
        params.forEach { appendLine("  ${it.name} = ${it.value}${if (it.isDefault) " (default)" else ""}") }
    }
}
