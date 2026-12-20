package com.nxv.fundmate.feature.budget

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.nxv.fundmate.R
import com.nxv.fundmate.core.model.Wallet

/** "Tất cả ví" and one chip per wallet; each wallet has its own limits, counted on its own spending. */
@Composable
internal fun WalletPicker(wallets: List<Wallet>, selectedId: String?, onSelect: (String?) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .testTag(BudgetTestTags.WALLETS),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        FilterChip(
            selected = selectedId == null,
            onClick = { onSelect(null) },
            label = { Text(stringResource(R.string.budget_all_wallets)) },
            modifier = Modifier.testTag(BudgetTestTags.wallet(null))
        )
        wallets.forEach { wallet ->
            FilterChip(
                selected = wallet.id == selectedId,
                onClick = { onSelect(wallet.id) },
                label = { Text(wallet.name, maxLines = 1) },
                modifier = Modifier.testTag(BudgetTestTags.wallet(wallet.id))
            )
        }
    }
}
