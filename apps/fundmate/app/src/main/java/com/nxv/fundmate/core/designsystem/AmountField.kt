package com.nxv.fundmate.core.designsystem

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import com.nxv.fundmate.R

/**
 * Amount box showing "1.234.567" for raw [digits]. It never opens the system keyboard: tapping it opens the
 * calculator keypad in a bottom sheet, and "Xong" writes the result back through [onDigitsChange].
 */
@Composable
fun AmountField(
    digits: String,
    onDigitsChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    errorText: String? = null,
    textStyle: TextStyle = LocalTextStyle.current
) {
    var open by rememberSaveable { mutableStateOf(false) }
    val openLabel = stringResource(R.string.keypad_open)
    Box(modifier) {
        OutlinedTextField(
            value = if (digits.isEmpty()) "" else VndFormatter.groupThousands(digits),
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            singleLine = true,
            textStyle = textStyle,
            isError = errorText != null,
            supportingText = errorText?.let { { Text(it) } },
            trailingIcon = { Icon(Icons.Outlined.Calculate, contentDescription = null) },
            modifier = Modifier.fillMaxWidth()
        )
        // Covers the field so a tap opens the keypad instead of focusing the read-only text.
        Box(
            Modifier
                .matchParentSize()
                .clickable(onClickLabel = openLabel) { open = true }
                .testTag(AmountFieldTestTags.FIELD)
        )
    }
    if (open) {
        AmountCalculatorSheet(
            title = label,
            initial = digits,
            onDismiss = { open = false },
            onConfirm = {
                onDigitsChange(it)
                open = false
            }
        )
    }
}

/** Bottom sheet with the sum, its result and the calculator keypad; [onConfirm] gets the result's digits. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AmountCalculatorSheet(title: String, initial: String, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var expression by rememberSaveable { mutableStateOf(initial) }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.background
    ) {
        Column(
            Modifier.navigationBarsPadding().padding(horizontal = 16.dp).padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            ExpressionDisplay(expression, MaterialTheme.colorScheme.primary, Modifier.fillMaxWidth())
            CalculatorKeypad(
                expression = expression,
                onExpressionChange = { expression = it },
                actionLabel = stringResource(R.string.add_done),
                onAction = { onConfirm(AmountExpression.resultDigits(expression)) },
                actionEnabled = expression.isEmpty() || AmountExpression.evaluate(expression) != null
            )
        }
    }
}

object AmountFieldTestTags {
    const val FIELD = "amount_field"
}
