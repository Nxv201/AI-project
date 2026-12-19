package com.nxv.fundmate.feature.wallets

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.nxv.fundmate.R
import com.nxv.fundmate.core.designsystem.AmountField
import com.nxv.fundmate.core.designsystem.VndFormatter
import com.nxv.fundmate.core.model.WalletBalance
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/** Debt, what is left of the limit, and when the next payment is due. */
@Composable
internal fun CardSummary(
    item: WalletBalance,
    today: LocalDate,
    modifier: Modifier = Modifier,
    overLimitColor: Color = MaterialTheme.colorScheme.error
) {
    val card = item.wallet.creditCard ?: return
    val available = item.availableCredit ?: return
    Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(stringResource(R.string.card_debt, VndFormatter.format(item.cardDebt)))
        if (item.isOverLimit) {
            Text(
                stringResource(R.string.card_over_limit, VndFormatter.format(-available)),
                color = overLimitColor,
                fontWeight = FontWeight.SemiBold
            )
        } else {
            Text(
                stringResource(
                    R.string.card_available,
                    VndFormatter.format(available),
                    VndFormatter.format(card.creditLimit)
                )
            )
        }
        if (!item.wallet.archived) {
            val cycle = card.upcoming(today)
            Text(
                stringResource(
                    R.string.card_due,
                    cycle.dueDate.format(DAY_MONTH),
                    cycle.statementDate.format(DAY_MONTH)
                )
            )
        }
    }
}

private val DAY_MONTH: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy")

/** The label of the balance field: money held, or for a credit card what is owed. */
internal fun balanceLabel(editor: WalletEditor): Int = when {
    editor.isCard && editor.isNew -> R.string.card_debt_now
    editor.isCard -> R.string.card_debt_initial
    editor.isNew -> R.string.wallets_balance_now
    else -> R.string.wallets_initial
}

/** Limit, statement day and due day of a credit card. */
@Composable
internal fun CardFields(editor: WalletEditor, viewModel: WalletsViewModel) {
    AmountField(
        digits = editor.limitDigits,
        onDigitsChange = viewModel::onLimitChange,
        label = stringResource(R.string.card_limit),
        errorText = if (editor.limitError) stringResource(R.string.card_limit_error) else null,
        modifier = Modifier.fillMaxWidth().testTag(WalletsTestTags.LIMIT)
    )
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        DayField(
            editor.statementDayText,
            viewModel::onStatementDayChange,
            R.string.card_statement_day,
            editor.statementDayError,
            Modifier.weight(1f)
        )
        DayField(
            editor.dueDayText,
            viewModel::onDueDayChange,
            R.string.card_due_day,
            editor.dueDayError,
            Modifier.weight(1f)
        )
    }
}

@Composable
private fun DayField(value: String, onChange: (String) -> Unit, label: Int, error: Boolean, modifier: Modifier) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(stringResource(label)) },
        isError = error,
        supportingText = { Text(stringResource(if (error) R.string.card_day_error else R.string.card_day_hint)) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        singleLine = true,
        modifier = modifier
    )
}
