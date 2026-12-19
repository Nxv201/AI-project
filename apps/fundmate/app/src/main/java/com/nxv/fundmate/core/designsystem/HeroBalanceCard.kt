package com.nxv.fundmate.core.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nxv.fundmate.R

private val HeroShape = RoundedCornerShape(HeroCardCorner)
private val HeroPadding = 20.dp
private val LabelSize = 16.sp
private val PillShape = RoundedCornerShape(16.dp)
private const val PILL_ALPHA = 0.16f
private const val SAMPLE_BALANCE = 12_500_000L
private const val SAMPLE_INCOME = 15_000_000L
private const val SAMPLE_EXPENSE = 2_500_000L

/**
 * Balance card on the brand gradient: [label], the big [balance], then this month's [income] and [expense].
 * The eye button asks the caller to flip [balanceHidden]; when hidden every amount is shown as dots.
 * [action] is an optional slot in the top row, before the eye button, e.g. a "Ví" button.
 */
@Composable
fun HeroBalanceCard(
    label: String,
    balance: Long,
    income: Long,
    expense: Long,
    balanceHidden: Boolean,
    onToggleHidden: () -> Unit,
    modifier: Modifier = Modifier,
    action: (@Composable RowScope.() -> Unit)? = null
) {
    val colors = FundMateTheme.colors
    val gradient = Brush.linearGradient(listOf(colors.heroGradientStart, colors.heroGradientEnd))
    CompositionLocalProvider(LocalContentColor provides colors.onHero) {
        Column(
            modifier = modifier.fillMaxWidth().clip(HeroShape).background(gradient).padding(HeroPadding),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    label,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontSize = LabelSize,
                        fontWeight = FontWeight.Medium
                    ),
                    modifier = Modifier.weight(1f)
                )
                if (action != null) Row(verticalAlignment = Alignment.CenterVertically, content = action)
                IconButton(onClick = onToggleHidden) {
                    Icon(
                        imageVector = if (balanceHidden) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                        contentDescription = stringResource(
                            if (balanceHidden) R.string.hero_show else R.string.hero_hide
                        )
                    )
                }
            }
            HeroAmount(balance, balanceHidden, MaterialTheme.typography.displaySmall)
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) {
                HeroFlow("\u2191 " + stringResource(R.string.hero_income_month), income, balanceHidden)
                HeroFlow("\u2193 " + stringResource(R.string.hero_expense_month), -expense, balanceHidden)
            }
        }
    }
}

/** One of the two translucent pills under the balance: "↑ Thu tháng này / +15.000.000đ". */
@Composable
private fun RowScope.HeroFlow(label: String, amount: Long, hidden: Boolean) {
    Column(
        Modifier
            .weight(1f)
            .clip(PillShape)
            .background(LocalContentColor.current.copy(alpha = PILL_ALPHA))
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Text(label, style = MaterialTheme.typography.labelMedium)
        HeroAmount(
            amount,
            hidden,
            MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            showSign = true
        )
    }
}

@Composable
private fun HeroAmount(amount: Long, hidden: Boolean, style: TextStyle, showSign: Boolean = false) {
    if (hidden) {
        Text(stringResource(R.string.hero_hidden), style = style)
    } else {
        MoneyText(amount, style = style, showSign = showSign, color = FundMateTheme.colors.onHero)
    }
}

@Composable
private fun HeroBalanceCardSamples() {
    Surface(color = MaterialTheme.colorScheme.background) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            HeroBalanceCard(
                label = stringResource(R.string.wallets_total),
                balance = SAMPLE_BALANCE,
                income = SAMPLE_INCOME,
                expense = SAMPLE_EXPENSE,
                balanceHidden = false,
                onToggleHidden = {},
                action = { Text(stringResource(R.string.wallets_title), style = MaterialTheme.typography.labelLarge) }
            )
            HeroBalanceCard(
                label = stringResource(R.string.wallets_total),
                balance = SAMPLE_BALANCE,
                income = SAMPLE_INCOME,
                expense = SAMPLE_EXPENSE,
                balanceHidden = true,
                onToggleHidden = {}
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun HeroBalanceCardLightPreview() = FundMateTheme(darkTheme = false) { HeroBalanceCardSamples() }

@Preview(showBackground = true, backgroundColor = 0xFF0F1412)
@Composable
private fun HeroBalanceCardDarkPreview() = FundMateTheme(darkTheme = true) { HeroBalanceCardSamples() }
