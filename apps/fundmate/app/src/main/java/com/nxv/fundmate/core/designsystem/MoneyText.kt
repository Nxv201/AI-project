@file:Suppress("MatchingDeclarationName")

package com.nxv.fundmate.core.designsystem

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import com.nxv.fundmate.R

/** A formatted amount split into the digits part and the currency unit. */
data class MoneyParts(val number: String, val unit: String)

private const val SAMPLE_INCOME = 1_250_000L
private const val SAMPLE_EXPENSE = -50_000L
private const val SAMPLE_ZERO = 0L
private const val UNIT = "đ"
private const val UNIT_SIZE_EM = 0.75f
private const val UNIT_ALPHA = 0.7f
private val ArrowSize = 16.dp
private val ArrowGap = 4.dp

/** Splits [VndFormatter.format] into number and unit; [showSign] prefixes "+" to positive amounts. */
fun moneyParts(amount: Long, showSign: Boolean = false): MoneyParts {
    val formatted = VndFormatter.format(amount)
    val number = formatted.removeSuffix(UNIT)
    return MoneyParts(if (showSign && amount > 0) "+$number" else number, UNIT)
}

/**
 * Shows a signed VND amount: positive as income, negative as expense, zero neutral. The text is a single node
 * ("−50.000đ"); the unit is drawn smaller and lighter. [showArrow] adds an up/down arrow for income/expense.
 * [color] overrides the income/expense colour (e.g. white on the hero gradient). [short] writes millions and
 * billions as "30 tr" / "1,5 tỷ" ([VndFormatter.short]) for narrow spots.
 */
@Composable
fun MoneyText(
    amount: Long,
    modifier: Modifier = Modifier,
    style: TextStyle = LocalTextStyle.current,
    showSign: Boolean = false,
    showArrow: Boolean = false,
    color: Color = Color.Unspecified,
    short: Boolean = false
) {
    val colors = FundMateTheme.colors
    val signColor = when {
        amount > 0 -> colors.income
        amount < 0 -> colors.expense
        else -> Color.Unspecified
    }
    val textColor = if (color.isSpecified) color else signColor
    val parts = moneyParts(amount, showSign)
    val unitColor = if (textColor.isSpecified) textColor.copy(alpha = UNIT_ALPHA) else Color.Unspecified
    val text = if (short) {
        AnnotatedString((if (showSign && amount > 0) "+" else "") + VndFormatter.short(amount))
    } else {
        buildAnnotatedString {
            append(parts.number)
            withStyle(SpanStyle(fontSize = UNIT_SIZE_EM.em, color = unitColor)) {
                append(parts.unit)
            }
        }
    }
    val textStyle = style.copy(fontFeatureSettings = TABULAR_NUMBERS)
    if (showArrow && amount != 0L) {
        Row(modifier, verticalAlignment = Alignment.CenterVertically) {
            val income = amount > 0
            Icon(
                imageVector = if (income) Icons.Rounded.ArrowUpward else Icons.Rounded.ArrowDownward,
                contentDescription = stringResource(
                    if (income) R.string.money_income_cd else R.string.money_expense_cd
                ),
                tint = textColor,
                modifier = Modifier.size(ArrowSize)
            )
            Text(text = text, modifier = Modifier.padding(start = ArrowGap), color = textColor, style = textStyle)
        }
    } else {
        Text(text = text, modifier = modifier, color = textColor, style = textStyle)
    }
}

@Composable
private fun MoneyTextSamples() {
    Surface {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            MoneyText(SAMPLE_INCOME)
            MoneyText(SAMPLE_EXPENSE)
            MoneyText(SAMPLE_ZERO)
            MoneyText(SAMPLE_INCOME, showSign = true)
            MoneyText(SAMPLE_INCOME, showArrow = true)
            MoneyText(SAMPLE_EXPENSE, showArrow = true)
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun MoneyTextLightPreview() = FundMateTheme(darkTheme = false) { MoneyTextSamples() }

@Preview(showBackground = true, backgroundColor = 0xFF0F1412)
@Composable
private fun MoneyTextDarkPreview() = FundMateTheme(darkTheme = true) { MoneyTextSamples() }
