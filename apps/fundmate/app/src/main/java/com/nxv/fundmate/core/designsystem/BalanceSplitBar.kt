package com.nxv.fundmate.core.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp

private val BarHeight = 10.dp
private val CenterLineHeight = 18.dp
private val CenterLineWidth = 2.dp
private val BarShape = RoundedCornerShape(BarHeight / 2)
private const val SAMPLE_MAX = 300_000L
private val SampleBalances = listOf(200_000L, 50_000L, 0L, -150_000L, -300_000L)

/**
 * Two-sided bar: a shortfall ([SplitBar.shortfall], expense colour) grows left of the centre line and a surplus
 * ([SplitBar.surplus], income colour) right. [description] is what screen readers say; the amount is shown beside it.
 */
@Composable
fun BalanceSplitBar(bar: SplitBar, description: String, modifier: Modifier = Modifier) {
    val colors = FundMateTheme.colors
    Row(
        modifier = modifier.fillMaxWidth().semantics { contentDescription = description },
        verticalAlignment = Alignment.CenterVertically
    ) {
        Half(bar.shortfall, colors.expense, Arrangement.End, Modifier.weight(1f))
        Box(
            Modifier.width(CenterLineWidth).height(CenterLineHeight)
                .background(MaterialTheme.colorScheme.outlineVariant)
        )
        Half(bar.surplus, colors.income, Arrangement.Start, Modifier.weight(1f))
    }
}

@Composable
private fun Half(fraction: Float, color: Color, side: Arrangement.Horizontal, modifier: Modifier) {
    Row(modifier, horizontalArrangement = side) {
        if (fraction > 0f) {
            Box(Modifier.fillMaxWidth(fraction).height(BarHeight).background(color, BarShape))
        } else {
            Box(Modifier.fillMaxHeight())
        }
    }
}

@Composable
private fun BalanceSplitBarSamples() {
    Surface {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SampleBalances.forEach { BalanceSplitBar(splitBar(it, SAMPLE_MAX), "") }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun BalanceSplitBarLightPreview() = FundMateTheme(darkTheme = false) { BalanceSplitBarSamples() }

@Preview(showBackground = true, backgroundColor = 0xFF0F1412)
@Composable
private fun BalanceSplitBarDarkPreview() = FundMateTheme(darkTheme = true) { BalanceSplitBarSamples() }
