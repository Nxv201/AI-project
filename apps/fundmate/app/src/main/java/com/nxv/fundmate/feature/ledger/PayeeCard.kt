package com.nxv.fundmate.feature.ledger

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.nxv.fundmate.R
import com.nxv.fundmate.core.designsystem.FundMateTheme
import com.nxv.fundmate.core.model.PayeeAccount
import com.nxv.fundmate.core.payment.BankDirectory
import com.nxv.fundmate.core.payment.PaymentQr

private val CardCorner = 16.dp
private val AvatarSize = 40.dp
private val AvatarIconSize = 22.dp
private const val DIGITS_PER_GROUP = 4

/**
 * Who the QR code pays, tagged when they were paid before ([isKnown]). It takes the place of [TypeSwitch], since paying
 * is always an expense.
 */
@Composable
internal fun PayeeCard(payee: PaymentQr.Payable, isKnown: Boolean, modifier: Modifier = Modifier) {
    val (title, detail) = payeeLines(payee)
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.surface, RoundedCornerShape(CardCorner))
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(AvatarSize).background(colors.primaryContainer, CircleShape), Alignment.Center) {
            Icon(
                Icons.Rounded.Storefront,
                contentDescription = null,
                tint = colors.onPrimaryContainer,
                modifier = Modifier.size(AvatarIconSize)
            )
        }
        Column(Modifier.weight(1f)) {
            Text(
                title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            // Never cut short: this is the number to compare with the bank app.
            Text(detail, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        }
        if (isKnown) {
            Text(
                stringResource(R.string.payee_known),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = colors.onPrimaryContainer,
                modifier = Modifier
                    .background(colors.primaryContainer, CircleShape)
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            )
        }
    }
}

/** The payee's name over bank and account number, or the bank over the number when the code has no name. */
@Composable
private fun payeeLines(payee: PaymentQr.Payable): Pair<String, String> = when (payee) {
    is PaymentQr.Transfer -> {
        val (bank, number) = accountParts(payee.account)
        payee.name?.let { it to "$bank · $number" } ?: (bank to number)
    }

    is PaymentQr.Other ->
        (payee.name ?: stringResource(R.string.payee_other)) to stringResource(R.string.payee_no_account)
}

/** The bank as people know it, and the number in groups that are easy to compare. */
@Composable
internal fun accountParts(account: PayeeAccount): Pair<String, String> {
    val bank = BankDirectory.nameOf(account.bin) ?: stringResource(R.string.payee_unknown_bank, account.bin)
    return bank to inGroups(account.number)
}

/** "0011012345678" as "0011 0123 4567 8"; numbers with letters stay as they are. */
private fun inGroups(number: String): String =
    if (number.all(Char::isDigit)) number.chunked(DIGITS_PER_GROUP).joinToString(" ") else number

@Composable
private fun PayeeCardSamples() {
    val account = PayeeAccount("970436", "000000000000")
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        PayeeCard(PaymentQr.Transfer(account, name = null, amount = null, memo = null), isKnown = true)
        PayeeCard(PaymentQr.Transfer(account, name = "COM TAM CO BA", amount = null, memo = null), isKnown = true)
        PayeeCard(PaymentQr.Other(name = null, amount = null), isKnown = false)
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFF6F8F7)
@Composable
private fun PayeeCardLightPreview() = FundMateTheme(darkTheme = false) { PayeeCardSamples() }

@Preview(showBackground = true, backgroundColor = 0xFF0F1412)
@Composable
private fun PayeeCardDarkPreview() = FundMateTheme(darkTheme = true) { PayeeCardSamples() }
