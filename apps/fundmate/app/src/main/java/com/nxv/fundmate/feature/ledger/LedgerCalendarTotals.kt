package com.nxv.fundmate.feature.ledger

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nxv.fundmate.R
import com.nxv.fundmate.core.designsystem.FundMateTheme
import com.nxv.fundmate.core.designsystem.VndFormatter

private val PillCorner = 14.dp

/** "↑ Thu", "↓ Chi" and "Chênh lệch" of the month, in short form, in place of the big balance card. */
@Composable
internal fun MonthTotalsRow(income: Long, expense: Long) {
    val colors = FundMateTheme.colors
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(bottom = SectionGap)) {
        TotalPill(stringResource(R.string.ledger_calendar_income), "+" + VndFormatter.compact(income), colors.income)
        TotalPill(
            stringResource(R.string.ledger_calendar_expense),
            "${VndFormatter.MINUS}" + VndFormatter.compact(expense),
            colors.expense
        )
        val net = income - expense
        TotalPill(
            stringResource(R.string.ledger_calendar_net),
            (if (net > 0) "+" else "") + VndFormatter.compact(net),
            MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun RowScope.TotalPill(label: String, value: String, color: Color) {
    Surface(
        shape = RoundedCornerShape(PillCorner),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.weight(1f)
    ) {
        Column(Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                value,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = color,
                maxLines = 1
            )
        }
    }
}
