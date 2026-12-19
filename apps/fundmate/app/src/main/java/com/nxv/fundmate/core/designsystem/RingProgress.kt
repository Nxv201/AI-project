package com.nxv.fundmate.core.designsystem

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.nxv.fundmate.R

private val RingDefaultSize = 72.dp
private val RingStroke = 8.dp
private const val START_ANGLE = -90f
private const val FULL_SWEEP = 360f
private const val PERCENT_SCALE = 100f
private val SampleFractions = listOf(0f, 0.6f, 1f)

/** Circular progress with the percentage in the middle. [label] names what is measured, for screen readers. */
@Composable
fun RingProgress(
    fraction: Float,
    label: String,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary
) {
    val percent = ringPercent(fraction)
    val draw = rememberDrawProgress()
    val track = MaterialTheme.colorScheme.surfaceVariant
    val description = stringResource(R.string.ring_cd, label, percent)
    Box(
        modifier = modifier.size(RingDefaultSize).clearAndSetSemantics { contentDescription = description },
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = RingStroke.toPx()
            val inset = stroke / 2
            val arcSize = Size(size.width - stroke, size.height - stroke)
            val topLeft = Offset(inset, inset)
            drawArc(track, 0f, FULL_SWEEP, false, topLeft, arcSize, style = Stroke(stroke))
            drawArc(
                color = color,
                startAngle = START_ANGLE,
                sweepAngle = FULL_SWEEP * percent / PERCENT_SCALE * draw,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(stroke, cap = StrokeCap.Round)
            )
        }
        Text("$percent%", style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
private fun RingProgressSamples() {
    Surface {
        Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            SampleFractions.forEach { RingProgress(it, "Mua xe") }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun RingProgressLightPreview() = FundMateTheme(darkTheme = false) { RingProgressSamples() }

@Preview(showBackground = true, backgroundColor = 0xFF0F1412)
@Composable
private fun RingProgressDarkPreview() = FundMateTheme(darkTheme = true) { RingProgressSamples() }
