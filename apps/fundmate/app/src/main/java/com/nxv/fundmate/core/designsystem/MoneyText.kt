package com.nxv.fundmate.core.designsystem

import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle

/** Shows a signed VND amount: positive in primary, negative in error colour, zero neutral. */
@Composable
fun MoneyText(amount: Long, modifier: Modifier = Modifier, style: TextStyle = LocalTextStyle.current) {
    val color = when {
        amount > 0 -> MaterialTheme.colorScheme.primary
        amount < 0 -> MaterialTheme.colorScheme.error
        else -> Color.Unspecified
    }
    Text(text = VndFormatter.format(amount), modifier = modifier, color = color, style = style)
}
