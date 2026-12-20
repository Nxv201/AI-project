package com.nxv.fundmate.core.designsystem

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp

private val ChartHeight = 168.dp
private val LineWidth = 3.dp
private val GuideWidth = 1.5.dp
private val DotRadius = 5.dp
private const val HEADROOM = 1.1f
private const val AREA_ALPHA = 0.14f
private const val GUIDE_ALPHA = 0.55f
private const val DASH_ON = 10f
private const val DASH_OFF = 8f

/**
 * Where each line of [BudgetChart] goes, as fractions of the chart (x and y in 0..1, y up). Pure so the
 * geometry can be tested without drawing.
 */
data class BudgetChartGeometry(val actual: List<Offset>, val limitY: Float?, val projection: Offset?) {
    companion object {
        /**
         * [cumulative] has one total per day from day 1; the line starts at 0 before day 1. [projected] draws
         * a dashed line from the last day to the end of the period.
         */
        fun of(cumulative: List<Long>, days: Int, limit: Long?, projected: Long?): BudgetChartGeometry {
            val top = maxOf(limit ?: 0L, cumulative.lastOrNull() ?: 0L, projected ?: 0L).coerceAtLeast(1L) * HEADROOM
            val points = listOf(Offset(0f, 0f)) + cumulative.mapIndexed { index, total ->
                Offset((index + 1).toFloat() / days, total / top)
            }
            return BudgetChartGeometry(
                actual = points,
                limitY = limit?.let { it / top },
                projection = projected?.takeIf { cumulative.size in 1 until days }?.let { Offset(1f, it / top) }
            )
        }
    }
}

/**
 * Spending added up day by day ([cumulative]) against the limit: the solid line is real spending, the dashed
 * diagonal is spending evenly up to the limit, the dashed flat line is the limit and the dashed tail is where the
 * month ends at today's pace ([projected]). [over] paints the real line red.
 */
@Composable
fun BudgetChart(
    cumulative: List<Long>,
    days: Int,
    limit: Long?,
    projected: Long?,
    over: Boolean,
    description: String,
    modifier: Modifier = Modifier
) {
    val geometry = BudgetChartGeometry.of(cumulative, days, limit, projected)
    val lineColor = if (over) FundMateTheme.colors.expense else MaterialTheme.colorScheme.primary
    val guideColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = GUIDE_ALPHA)
    val axisColor = MaterialTheme.colorScheme.outlineVariant
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(ChartHeight)
            .semantics { contentDescription = description }
    ) {
        val dash = PathEffect.dashPathEffect(floatArrayOf(DASH_ON, DASH_OFF))
        val guide = GuideWidth.toPx()
        drawLine(axisColor, at(0f, 0f), at(1f, 0f), strokeWidth = guide)
        geometry.limitY?.let { y ->
            drawLine(guideColor, at(0f, y), at(1f, y), strokeWidth = guide, pathEffect = dash)
            drawLine(guideColor, at(0f, 0f), at(1f, y), strokeWidth = guide, pathEffect = dash)
        }
        drawActual(geometry.actual, lineColor)
        val last = geometry.actual.last()
        geometry.projection?.let { end ->
            drawLine(
                lineColor,
                at(last.x, last.y),
                at(end.x, end.y),
                strokeWidth = LineWidth.toPx(),
                cap = StrokeCap.Round,
                pathEffect = dash
            )
        }
        if (geometry.actual.size > 1) drawCircle(lineColor, DotRadius.toPx(), at(last.x, last.y))
    }
}

private fun DrawScope.at(x: Float, y: Float) = Offset(x * size.width, size.height - y * size.height)

private fun DrawScope.drawActual(points: List<Offset>, color: Color) {
    if (points.size < 2) return
    val line = Path().apply {
        points.forEachIndexed { index, p ->
            val o = at(p.x, p.y)
            if (index == 0) moveTo(o.x, o.y) else lineTo(o.x, o.y)
        }
    }
    val area = Path().apply {
        addPath(line)
        lineTo(at(points.last().x, 0f).x, size.height)
        lineTo(0f, size.height)
        close()
    }
    drawPath(area, color.copy(alpha = AREA_ALPHA))
    drawPath(line, color, style = Stroke(LineWidth.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
}

@Preview(showBackground = true)
@Composable
private fun BudgetChartPreview() = FundMateTheme(darkTheme = false) {
    val cumulative = listOf(0L, 120, 120, 300, 420, 420, 640, 700, 900, 1_050, 1_200, 1_200, 1_450, 1_600)
        .map { it * 1_000 }
    BudgetChart(cumulative, days = 31, limit = 3_000_000, projected = 3_540_000, over = false, description = "")
}
