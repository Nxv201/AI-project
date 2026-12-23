package com.nxv.fundmate.core.designsystem

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

private val RowPadding = 16.dp

/** A rounded card that holds a group of rows. No dividers: separate rows with spacing, not lines. */
@Composable
fun GroupedCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 0.dp
    ) {
        Column(content = content)
    }
}

/** Rounds only the outer corners of the first and last row, so a run of rows reads as one card. */
fun groupedRowShape(index: Int, count: Int, corner: Dp = CardCorner): Shape = RoundedCornerShape(
    topStart = if (index == 0) corner else 0.dp,
    topEnd = if (index == 0) corner else 0.dp,
    bottomStart = if (index == count - 1) corner else 0.dp,
    bottomEnd = if (index == count - 1) corner else 0.dp
)

@Composable
private fun GroupedCardSamples() {
    Surface(color = MaterialTheme.colorScheme.background) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            GroupedCard {
                Text("Ăn uống", Modifier.padding(RowPadding))
                Text("Đi lại", Modifier.padding(RowPadding))
            }
            GroupedCard { Text("Lương", Modifier.padding(RowPadding)) }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun GroupedCardLightPreview() = FundMateTheme(darkTheme = false) { GroupedCardSamples() }

@Preview(showBackground = true, backgroundColor = 0xFF0F1412)
@Composable
private fun GroupedCardDarkPreview() = FundMateTheme(darkTheme = true) { GroupedCardSamples() }
