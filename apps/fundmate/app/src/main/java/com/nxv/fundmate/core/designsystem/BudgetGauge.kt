package com.nxv.fundmate.core.designsystem

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import kotlin.math.cos
import kotlin.math.sin

private val GaugeStroke = 14.dp
private val KnobRadius = 9.dp
private val KnobRing = 4.dp
private val GaugeMaxWidth = 280.dp
private const val START_ANGLE = 180f
private const val SWEEP = 180f
private const val TRACK_ALPHA = 0.25f
private const val ASPECT = 1.85f
private const val SAMPLE_PROGRESS = 0.71f

/** Light red for an overspent gauge: readable on the brand gradient. */
val GaugeOverColor = Color(0xFFFFD7D9)

/**
 * Half-circle gauge for the hero card: a faint track and an arc filled to [progress] (0..1), with a knob at its
 * end. [over] paints the arc light red. [content] sits in the middle of the arc. [description] is read out.
 */
@Composable
fun BudgetGauge(
    progress: Float,
    over: Boolean,
    description: String,
    modifier: Modifier = Modifier,
    color: Color = FundMateTheme.colors.onHero,
    content: @Composable ColumnScope.() -> Unit
) {
    val fill = progress.coerceIn(0f, 1f)
    val arcColor = if (over) GaugeOverColor else color
    val knobColor = if (over) FundMateTheme.colors.expense else FundMateTheme.colors.heroGradientStart
    Box(
        modifier = modifier
            .widthIn(max = GaugeMaxWidth)
            .fillMaxWidth()
            .aspectRatio(ASPECT)
            .semantics {
                contentDescription = description
                progressBarRangeInfo = ProgressBarRangeInfo(fill, 0f..1f)
            },
        contentAlignment = Alignment.BottomCenter
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = GaugeStroke.toPx()
            val radius = (size.width - stroke) / 2
            val topLeft = Offset(stroke / 2, stroke / 2)
            val arcSize = Size(radius * 2, radius * 2)
            drawArc(
                color = color.copy(alpha = TRACK_ALPHA),
                startAngle = START_ANGLE,
                sweepAngle = SWEEP,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(stroke, cap = StrokeCap.Round)
            )
            if (fill > 0f) {
                drawArc(
                    color = arcColor,
                    startAngle = START_ANGLE,
                    sweepAngle = SWEEP * fill,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(stroke, cap = StrokeCap.Round)
                )
            }
            val angle = Math.toRadians((START_ANGLE + SWEEP * fill).toDouble())
            val center = Offset(size.width / 2, stroke / 2 + radius)
            val knob = Offset(center.x + radius * cos(angle).toFloat(), center.y + radius * sin(angle).toFloat())
            drawCircle(color, KnobRadius.toPx(), knob)
            drawCircle(knobColor, KnobRadius.toPx() - KnobRing.toPx(), knob)
        }
        Column(
            Modifier.fillMaxWidth().padding(bottom = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            content = content
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF0B6E4F)
@Composable
private fun BudgetGaugePreview() = FundMateTheme(darkTheme = false) {
    BudgetGauge(SAMPLE_PROGRESS, over = false, description = "") { Text("3.430.000đ", color = Color.White) }
}
