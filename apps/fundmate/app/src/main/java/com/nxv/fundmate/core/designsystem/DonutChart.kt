package com.nxv.fundmate.core.designsystem

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nxv.fundmate.R
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.min

private val DonutDefaultSize = 200.dp
private val DonutPadding = 16.dp
private val CompactPadding = 4.dp
private val CompactBelow = 160.dp
private val CenterPadding = 40.dp
private val CompactCenterPadding = 20.dp
private const val RING_WIDTH_RATIO = 0.16f
private const val SELECTED_EXTRA = 1.35f
private const val SLICE_GAP_DEG = 2f
private const val MIN_SWEEP_DEG = 0.5f
private const val START_ANGLE = -90f
private const val QUARTER_TURN = 90f
private const val HALF_TURN = 180f
private const val HIT_INNER = 0.5f
private const val HIT_OUTER = 1.15f

/**
 * Ring chart of [slices] (more than 5 are folded into "Khác"). Tap a slice to show its name and amount in the middle;
 * tap again or in the centre to go back to [centerLabel] and the total.
 */
@Composable
fun DonutChart(
    slices: List<DonutSlice>,
    centerLabel: String,
    modifier: Modifier = Modifier,
    diameter: Dp = DonutDefaultSize
) {
    val compact = diameter < CompactBelow
    val otherLabel = stringResource(R.string.chart_other)
    val resources = LocalResources.current
    val merged = remember(slices, otherLabel) { mergeSmallSlices(slices, otherLabel, CategorySlate) }
    val amounts = merged.map { it.amount }
    val sweeps = remember(merged) { sweepAngles(amounts) }
    val total = amounts.sum()
    var selected by remember(merged) { mutableStateOf<Int?>(null) }
    val description = remember(merged, resources) {
        val percents = percentages(amounts)
        merged.mapIndexed { i, slice ->
            resources.getString(
                R.string.chart_slice_cd,
                slice.label,
                percents[i],
                VndFormatter.groupThousands(slice.amount.toString())
            )
        }.joinToString("; ")
    }
    val track = MaterialTheme.colorScheme.surfaceVariant
    val draw = rememberDrawProgress()
    Box(
        modifier = modifier.size(diameter).aspectRatio(1f).clearAndSetSemantics {
            contentDescription = description
        },
        contentAlignment = Alignment.Center
    ) {
        Canvas(
            Modifier
                .fillMaxSize()
                .padding(if (compact) CompactPadding else DonutPadding)
                .pointerInput(sweeps) {
                    detectTapGestures { tap ->
                        selected = hitSlice(tap, Size(size.width.toFloat(), size.height.toFloat()), sweeps)
                            ?.takeIf { it != selected }
                    }
                }
        ) {
            val ring = min(size.width, size.height) * RING_WIDTH_RATIO
            val maxRing = ring * SELECTED_EXTRA
            val arcSize = Size(size.width - maxRing, size.height - maxRing)
            val topLeft = Offset(maxRing / 2, maxRing / 2)
            if (total <= 0) {
                drawArc(track, 0f, HALF_TURN * 2, false, topLeft, arcSize, style = Stroke(ring))
            }
            var start = START_ANGLE
            merged.forEachIndexed { i, slice ->
                val gap = if (merged.size > 1) SLICE_GAP_DEG else 0f
                val width = if (i == selected) ring * SELECTED_EXTRA else ring
                drawArc(
                    color = slice.color,
                    startAngle = start + gap / 2,
                    sweepAngle = (sweeps[i] - gap).coerceAtLeast(MIN_SWEEP_DEG) * draw,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width)
                )
                start += sweeps[i]
            }
        }
        DonutCenter(merged.getOrNull(selected ?: -1), centerLabel, total, compact)
    }
}

/** The slice under [tap] on a ring that fills [size], or null when the tap is off the ring. */
private fun hitSlice(tap: Offset, size: Size, sweeps: List<Float>): Int? {
    val dx = tap.x - size.width / 2
    val dy = tap.y - size.height / 2
    val radius = min(size.width, size.height) / 2
    val distance = hypot(dx, dy)
    if (distance < radius * HIT_INNER || distance > radius * HIT_OUTER) return null
    val angleFromTop = Math.toDegrees(atan2(dy, dx).toDouble()).toFloat() + QUARTER_TURN
    return sliceIndexAt(angleFromTop, sweeps)
}

@Composable
private fun DonutCenter(slice: DonutSlice?, centerLabel: String, total: Long, compact: Boolean) {
    val amount = slice?.amount ?: total
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.padding(horizontal = if (compact) CompactCenterPadding else CenterPadding)
    ) {
        Text(
            text = slice?.label ?: centerLabel,
            style = if (compact) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            maxLines = 1
        )
        Text(
            text = if (compact) VndFormatter.short(amount) else VndFormatter.format(amount),
            style = (if (compact) MaterialTheme.typography.titleSmall else MaterialTheme.typography.titleMedium)
                .copy(fontWeight = FontWeight.Bold, fontFeatureSettings = TABULAR_NUMBERS),
            textAlign = TextAlign.Center,
            maxLines = 1
        )
    }
}

private val SampleSlices = listOf(
    DonutSlice("food", "Ăn uống", 1_200_000, CategoryOrange),
    DonutSlice("transport", "Đi lại", 600_000, CategoryBlue),
    DonutSlice("shopping", "Mua sắm", 450_000, CategoryPink),
    DonutSlice("bills", "Hoá đơn", 300_000, CategoryPurple),
    DonutSlice("fun", "Giải trí", 200_000, CategoryYellow),
    DonutSlice("health", "Sức khoẻ", 100_000, CategoryRed)
)

@Composable
private fun DonutChartSamples() {
    Surface { DonutChart(SampleSlices, stringResource(R.string.chart_total), Modifier.padding(16.dp)) }
}

@Preview(showBackground = true)
@Composable
private fun DonutChartLightPreview() = FundMateTheme(darkTheme = false) { DonutChartSamples() }

@Preview(showBackground = true, backgroundColor = 0xFF0F1412)
@Composable
private fun DonutChartDarkPreview() = FundMateTheme(darkTheme = true) { DonutChartSamples() }
