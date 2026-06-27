package io.github.royhcj.uicommenter.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.royhcj.uicommenter.model.InspectorData
import kotlin.math.max

/**
 * Canvas box diagram (spec §5.2, §7.3): the selected composable drawn nested in its
 * nearest local parent, with a hatched gap region, the selected `w`/`h`, and the
 * four per-side gap labels. The pure [computeDiagramGeometry] maps the real
 * root-pixel rects into letterboxed diagram space and is unit-tested separately; the
 * Canvas only paints. Degrades to a lone selected box (no parent) and shows nothing
 * usable for empty bounds (the caller renders the "geometry unavailable" note).
 */
@Composable
internal fun LayoutBoxDiagram(
    data: InspectorData,
    modifier: Modifier = Modifier,
    accent: Color = MaterialTheme.colorScheme.primary,
) {
    val parentColor = MaterialTheme.colorScheme.outline
    val hatchColor = MaterialTheme.colorScheme.outlineVariant
    val labelColor = MaterialTheme.colorScheme.onSurface
    val measurer = rememberTextMeasurer()
    val labelStyle = TextStyle(
        color = labelColor,
        fontSize = 11.sp,
        fontFamily = FontFamily.Monospace,
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(DIAGRAM_HEIGHT.dp)
            .testTag(TAG_DIAGRAM),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxWidth().height(DIAGRAM_HEIGHT.dp)) {
            val geo = computeDiagramGeometry(
                selected = data.selectedBounds,
                parent = data.parentBounds,
                canvas = size,
                padding = PADDING_PX,
            ) ?: return@Canvas

            val parentRect = geo.parent
            if (parentRect != null) {
                // Hatch the whole parent interior; the opaque selected box drawn on
                // top leaves the hatch visible only in the surrounding gap.
                drawHatch(parentRect, hatchColor)
                drawRect(
                    color = parentColor,
                    topLeft = parentRect.topLeft,
                    size = parentRect.size,
                    style = Stroke(width = 2f),
                )
                drawLabel(measurer, data.parentName ?: "parent", parentRect.topLeft + Offset(4f, 4f), labelStyle)
                drawGapLabels(measurer, geo, data, labelStyle)
            }

            // Selected box: surface fill (covers hatch) + accent border.
            drawRect(color = accent.copy(alpha = 0.12f), topLeft = geo.selected.topLeft, size = geo.selected.size)
            drawRect(
                color = accent,
                topLeft = geo.selected.topLeft,
                size = geo.selected.size,
                style = Stroke(width = 3f),
            )

            // w/h inside the selected box (when it is large enough to read).
            val dims = "${fmt(data.selectedBounds.width)}×${fmt(data.selectedBounds.height)}"
            if (geo.selected.width > 40f && geo.selected.height > 18f) {
                val laid = measurer.measure(dims, labelStyle.copy(color = accent))
                drawText(
                    laid,
                    topLeft = geo.selected.center - Offset(laid.size.width / 2f, laid.size.height / 2f),
                )
            }
        }
    }
}

/** Diagonal hatch lines across [area] (the gap region after the selected box covers its part). */
private fun DrawScope.drawHatch(area: Rect, color: Color) {
    val step = 10f
    var x = area.left - area.height
    while (x < area.right) {
        drawLine(
            color = color.copy(alpha = 0.5f),
            start = Offset(x.coerceIn(area.left, area.right), clampY(area, x, area.left)),
            end = Offset((x + area.height).coerceIn(area.left, area.right), clampY(area, x + area.height, area.left)),
            strokeWidth = 1f,
        )
        x += step
    }
}

// Map an x on the 45° line back to a y within [area] (line: y = top + (x - lineStartX)).
private fun clampY(area: Rect, x: Float, lineStartX: Float): Float =
    (area.top + (x - lineStartX)).coerceIn(area.top, area.bottom)

private fun DrawScope.drawLabel(
    measurer: TextMeasurer,
    text: String,
    topLeft: Offset,
    style: TextStyle,
) {
    if (text.isBlank()) return
    drawText(measurer.measure(text, style), topLeft = topLeft)
}

/** Place the four per-side gap labels in the gutters between selected and parent. */
private fun DrawScope.drawGapLabels(
    measurer: TextMeasurer,
    geo: DiagramGeometry,
    data: InspectorData,
    style: TextStyle,
) {
    val gaps = data.gaps ?: return
    val s = geo.selected
    label(measurer, gapText(gaps.top.value, gaps.top.approximate), Offset(s.center.x, (geo.parent!!.top + s.top) / 2f), style, centerX = true)
    label(measurer, gapText(gaps.bottom.value, gaps.bottom.approximate), Offset(s.center.x, (s.bottom + geo.parent.bottom) / 2f), style, centerX = true)
    label(measurer, gapText(gaps.left.value, gaps.left.approximate), Offset((geo.parent.left + s.left) / 2f, s.center.y), style, centerXY = true)
    label(measurer, gapText(gaps.right.value, gaps.right.approximate), Offset((s.right + geo.parent.right) / 2f, s.center.y), style, centerXY = true)
}

private fun DrawScope.label(
    measurer: TextMeasurer,
    text: String,
    at: Offset,
    style: TextStyle,
    centerX: Boolean = false,
    centerXY: Boolean = false,
) {
    val laid = measurer.measure(text, style)
    val dx = if (centerX || centerXY) laid.size.width / 2f else 0f
    val dy = if (centerXY) laid.size.height / 2f else 0f
    drawText(laid, topLeft = at - Offset(dx, dy))
}

private fun gapText(value: Float, approximate: Boolean): String =
    (if (approximate) "~" else "") + fmt(value)

private fun fmt(v: Float): String = ((v * 10).toLong() / 10.0).toString()

/** Diagram-space rects (canvas pixels) for the parent (optional) and selected box. */
internal data class DiagramGeometry(
    val parent: Rect?,
    val selected: Rect,
)

/**
 * Pure mapping of the real root-pixel [selected]/[parent] rects into the diagram's
 * [canvas] space, letterboxed to preserve aspect ratio and centered, with [padding]
 * reserved on every side for labels. The reference frame is the parent when present
 * (so the selected box sits proportionally inside it), else the selected box itself.
 * Returns null when there is no usable geometry (empty selected bounds, or a canvas
 * too small to draw into).
 */
internal fun computeDiagramGeometry(
    selected: Rect,
    parent: Rect?,
    canvas: Size,
    padding: Float,
): DiagramGeometry? {
    if (selected.width <= 0f || selected.height <= 0f) return null
    val availW = canvas.width - 2 * padding
    val availH = canvas.height - 2 * padding
    if (availW <= 0f || availH <= 0f) return null

    val reference = parent?.takeIf { it.width > 0f && it.height > 0f } ?: selected
    val scale = minOf(availW / reference.width, availH / reference.height)
    val scaledW = reference.width * scale
    val scaledH = reference.height * scale
    val originX = padding + (availW - scaledW) / 2f
    val originY = padding + (availH - scaledH) / 2f

    fun mapRect(r: Rect) = Rect(
        left = originX + (r.left - reference.left) * scale,
        top = originY + (r.top - reference.top) * scale,
        right = originX + (r.right - reference.left) * scale,
        bottom = originY + (r.bottom - reference.top) * scale,
    )

    val parentCanvas = if (parent != null && parent.width > 0f && parent.height > 0f) mapRect(parent) else null
    // Keep a minimum visible size so a tiny selected box is still strokable.
    val sel = mapRect(selected).let {
        Rect(it.left, it.top, max(it.right, it.left + 2f), max(it.bottom, it.top + 2f))
    }
    return DiagramGeometry(parent = parentCanvas, selected = sel)
}

private const val DIAGRAM_HEIGHT = 200
private const val PADDING_PX = 28f
internal const val TAG_DIAGRAM = "uicommenter_inspector_diagram"
