package com.nxv.fundmate.feature.wallets

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nxv.fundmate.R
import com.nxv.fundmate.core.designsystem.CardCorner
import com.nxv.fundmate.core.designsystem.FundMateTheme
import com.nxv.fundmate.core.designsystem.HeroCardCorner
import com.nxv.fundmate.core.designsystem.MoneyText
import com.nxv.fundmate.core.designsystem.SectionHeader
import com.nxv.fundmate.core.designsystem.walletGradient
import com.nxv.fundmate.core.model.Wallet
import com.nxv.fundmate.core.model.WalletBalance
import java.time.LocalDate

@Composable
internal fun WalletList(state: WalletsUiState, onSelect: (Wallet) -> Unit, modifier: Modifier = Modifier) {
    LazyColumn(
        modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 88.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { TotalCard(state.total) }
        items(state.active, key = { it.wallet.id }) { WalletCard(it, state.today, onSelect, Modifier.animateItem()) }
        if (state.archived.isNotEmpty()) {
            item { SectionHeader(stringResource(R.string.wallets_archived)) }
            items(state.archived, key = { it.wallet.id }) {
                WalletCard(it, state.today, onSelect, Modifier.animateItem())
            }
        }
    }
}

@Composable
private fun TotalCard(total: Long) {
    val colors = FundMateTheme.colors
    val gradient = Brush.linearGradient(listOf(colors.heroGradientStart, colors.heroGradientEnd))
    CompositionLocalProvider(LocalContentColor provides colors.onHero) {
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(HeroCardCorner)).background(gradient).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(stringResource(R.string.wallets_total), style = MaterialTheme.typography.labelLarge)
            MoneyText(total, style = MaterialTheme.typography.displaySmall, color = colors.onHero)
        }
    }
}

/** A wallet drawn like a bank card: gradient by type, icon, name and balance; credit cards add limit and debt. */
@Composable
private fun WalletCard(
    item: WalletBalance,
    today: LocalDate,
    onSelect: (Wallet) -> Unit,
    modifier: Modifier = Modifier
) {
    val wallet = item.wallet
    val onCard = FundMateTheme.colors.onHero
    val gradient = Brush.linearGradient(walletGradient(wallet.type))
    CompositionLocalProvider(LocalContentColor provides onCard) {
        Column(
            modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(CardCorner))
                .background(gradient)
                .clickable(onClickLabel = stringResource(R.string.wallets_edit)) { onSelect(wallet) }
                .testTag(WalletsTestTags.wallet(wallet.id))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(
                    Modifier.size(IconBadge).clip(CircleShape).background(onCard.copy(alpha = BADGE_ALPHA)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(wallet.type.icon, contentDescription = null, modifier = Modifier.size(IconSize))
                }
                Column(Modifier.weight(1f)) {
                    Text(wallet.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(stringResource(wallet.type.label), style = MaterialTheme.typography.bodySmall)
                }
            }
            MoneyText(item.balance, style = MaterialTheme.typography.headlineSmall, color = onCard)
            if (wallet.creditCard != null) CardSummary(item, today, overLimitColor = onCard)
            if (wallet.excludeFromTotal) {
                Text(stringResource(R.string.wallets_excluded), style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

private val IconBadge = 40.dp
private val IconSize = 22.dp
private const val BADGE_ALPHA = 0.2f
