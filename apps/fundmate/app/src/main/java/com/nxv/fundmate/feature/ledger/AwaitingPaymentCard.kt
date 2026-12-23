package com.nxv.fundmate.feature.ledger

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.nxv.fundmate.R
import com.nxv.fundmate.core.designsystem.ActionItem
import com.nxv.fundmate.core.designsystem.FundMateTheme
import com.nxv.fundmate.core.designsystem.VndFormatter
import com.nxv.fundmate.core.model.Category
import com.nxv.fundmate.core.model.Transaction
import com.nxv.fundmate.core.model.TransactionType
import com.nxv.fundmate.core.payment.BankApp
import com.nxv.fundmate.core.payment.PaymentQr
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.delay

/** Asks about the payment in [state] and offers what is left to do when it didn't go through. */
@Composable
internal fun AwaitingPaymentQuestion(
    state: AwaitingPaymentState,
    ledger: LedgerUiState.Success,
    rows: LedgerRowActions,
    modifier: Modifier = Modifier
) {
    val (transaction, bankApps) = state.payment ?: return
    var notPaid by rememberSaveable(transaction.id) { mutableStateOf(false) }
    if (transaction.askedAt == null) SeenEffect(transaction, state.onSeen)
    AwaitingPaymentCard(
        transaction = transaction,
        walletName = ledger.walletNames[transaction.walletId],
        today = ledger.today ?: LocalDate.now(),
        onPaid = { state.onPaid(transaction) },
        onNotPaid = { notPaid = true },
        modifier = modifier
    )
    if (notPaid) NotPaidSheet(transaction, bankApps, state, rows, onDismiss = { notPaid = false })
}

/** Reports [transaction] once it has been on screen for a moment: right after saving, the bank app covers it. */
@Composable
private fun SeenEffect(transaction: Transaction, onSeen: (Transaction) -> Unit) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(transaction.id, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            delay(SEEN_AFTER_MILLIS)
            onSeen(transaction)
        }
    }
}

@Composable
private fun AwaitingPaymentCard(
    transaction: Transaction,
    walletName: String?,
    today: LocalDate,
    onPaid: () -> Unit,
    onNotPaid: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = MaterialTheme.shapes.large,
        color = colors.primaryContainer,
        contentColor = colors.onPrimaryContainer,
        modifier = modifier.fillMaxWidth().testTag(LedgerTestTags.AWAITING)
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            Text(question(transaction), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
            Text(savedWhen(transaction, walletName, today), style = MaterialTheme.typography.bodySmall)
            Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onNotPaid,
                    shape = MaterialTheme.shapes.medium,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.surface.copy(alpha = NOT_YET_ALPHA),
                        contentColor = colors.onPrimaryContainer
                    ),
                    contentPadding = ButtonPadding,
                    modifier = Modifier.weight(1f).heightIn(min = ButtonHeight)
                ) { Text(stringResource(R.string.pay_not_yet)) }
                Button(
                    onClick = onPaid,
                    shape = MaterialTheme.shapes.medium,
                    contentPadding = ButtonPadding,
                    modifier = Modifier.weight(2f).heightIn(min = ButtonHeight)
                ) {
                    Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(CheckSize))
                    Text(stringResource(R.string.pay_done), Modifier.padding(start = 8.dp))
                }
            }
        }
    }
}

/** "Đã chuyển 45.000đ cho Cơm tấm Cô Ba chưa?": named by the note, or by the account when there is none. */
@Composable
private fun question(transaction: Transaction): String {
    val amount = VndFormatter.format(transaction.amount)
    val note = transaction.note
    val name = when {
        note.length > MAX_NAME_LENGTH -> note.take(MAX_NAME_LENGTH).trimEnd() + "…"
        note.isNotEmpty() -> note
        else -> transaction.payeeAccount?.let { accountParts(it) }?.let { (bank, number) -> "$bank $number" }
    }
    return if (name == null) {
        stringResource(R.string.pay_question_no_name, amount)
    } else {
        stringResource(R.string.pay_question, amount, name)
    }
}

/** "Khoản chi đã lưu lúc 12:05 · Ví: MB", with the day unless it was [today]. */
@Composable
private fun savedWhen(transaction: Transaction, walletName: String?, today: LocalDate): String {
    val savedAt = Instant.ofEpochMilli(transaction.createdAt).atZone(ZoneId.systemDefault())
    val time = savedAt.format(if (savedAt.toLocalDate() == today) timeFormatter else timeAndDayFormatter)
    return listOfNotNull(
        stringResource(R.string.pay_saved_at, time),
        walletName?.let { stringResource(R.string.add_wallet_chip, it) }
    ).joinToString(" · ")
}

/** What "Chưa" offers: pay after all, here or in another app, or put the entry right. */
@Composable
private fun NotPaidSheet(
    transaction: Transaction,
    bankApps: List<BankApp>,
    state: AwaitingPaymentState,
    rows: LedgerRowActions,
    onDismiss: () -> Unit
) {
    val account = transaction.payeeAccount
    TransactionSheet(transaction, onDismiss, Modifier.testTag(LedgerTestTags.NOT_PAID)) {
        bankApps.forEach { app ->
            ActionItem(
                Icons.AutoMirrored.Outlined.OpenInNew,
                stringResource(R.string.pay_open_again, app.label),
                { state.onOpenAgain(app, transaction) },
                onDismiss,
                detail = if (account == null) stringResource(R.string.pay_hint_rescan, app.label) else null
            )
        }
        if (account != null) {
            val (bank, number) = accountParts(account)
            ActionItem(
                Icons.Outlined.ContentCopy,
                stringResource(R.string.pay_copy_account),
                { state.onCopyAccount(account.number) },
                onDismiss,
                detail = "$bank · $number"
            )
        }
        ActionItem(
            Icons.Outlined.Edit,
            stringResource(R.string.pay_fix_amount),
            { rows.onEdit(transaction) },
            onDismiss
        )
        ActionItem(
            Icons.Outlined.Delete,
            stringResource(R.string.pay_delete),
            { rows.onDelete(transaction) },
            onDismiss,
            color = MaterialTheme.colorScheme.error
        )
    }
}

/** The account in the code the bank app was given; null for codes without one. */
private val Transaction.payeeAccount
    get() = (awaitingQr?.let { PaymentQr.parse(it) } as? PaymentQr.Transfer)?.account

private const val SEEN_AFTER_MILLIS = 1_000L
private const val MAX_NAME_LENGTH = 40
private const val NOT_YET_ALPHA = 0.65f
private val CheckSize = 20.dp
private val ButtonHeight = 44.dp

// Narrower than usual, so "Chưa" stays on one line with large text.
private val ButtonPadding = PaddingValues(8.dp)
private val timeFormatter = DateTimeFormatter.ofPattern("HH:mm")
private val timeAndDayFormatter = DateTimeFormatter.ofPattern("HH:mm, dd/MM")

private val SampleDate: LocalDate = LocalDate.of(2026, 12, 23)
private val SampleTransaction = Transaction(
    id = "1",
    type = TransactionType.EXPENSE,
    amount = 45_000,
    category = Category.FOOD,
    note = "Cơm tấm Cô Ba",
    date = SampleDate,
    createdAt = SampleDate.atTime(12, 5).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
)

@Composable
private fun AwaitingPaymentCardSample(darkTheme: Boolean) = FundMateTheme(darkTheme = darkTheme) {
    AwaitingPaymentCard(SampleTransaction, walletName = "MB", today = SampleDate, onPaid = {}, onNotPaid = {})
}

@Preview(showBackground = true, backgroundColor = 0xFFF6F8F7)
@Composable
private fun AwaitingPaymentCardLightPreview() = AwaitingPaymentCardSample(darkTheme = false)

@Preview(showBackground = true, backgroundColor = 0xFF0F1412)
@Composable
private fun AwaitingPaymentCardDarkPreview() = AwaitingPaymentCardSample(darkTheme = true)
