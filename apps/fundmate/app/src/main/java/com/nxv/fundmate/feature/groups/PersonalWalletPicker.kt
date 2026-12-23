package com.nxv.fundmate.feature.groups

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.nxv.fundmate.R
import com.nxv.fundmate.core.model.PersonalEntry
import com.nxv.fundmate.core.model.Wallet

/** Asks which of my wallets group money goes through, or whether my personal ledger should leave it out. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PersonalWalletPicker(
    question: String,
    wallets: List<Wallet>,
    selected: PersonalEntry,
    onSelect: (PersonalEntry) -> Unit
) {
    Column {
        Text(question, style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            wallets.forEach { wallet ->
                val choice = PersonalEntry.InWallet(wallet.id)
                FilterChip(selected == choice, onClick = { onSelect(choice) }, label = { Text(wallet.name) })
            }
            FilterChip(
                selected = selected == PersonalEntry.None,
                onClick = { onSelect(PersonalEntry.None) },
                label = { Text(stringResource(R.string.personal_no_entry)) }
            )
        }
    }
}
