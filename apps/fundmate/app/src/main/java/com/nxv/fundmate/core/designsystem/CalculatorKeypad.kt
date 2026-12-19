package com.nxv.fundmate.core.designsystem

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Backspace
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.nxv.fundmate.R

val KeyHeight = 52.dp
val KeyGap = 8.dp
private const val DELETE_KEY = "del"
private const val COLUMNS = 4
private const val EQUALS_WEIGHT = 1f
private const val ACTION_WEIGHT = 3f

private val Keys = listOf(
    "7", "8", "9", AmountExpression.DIVIDE.toString(),
    "4", "5", "6", AmountExpression.TIMES.toString(),
    "1", "2", "3", AmountExpression.MINUS.toString(),
    AmountExpression.TRIPLE_ZERO, "0", DELETE_KEY, AmountExpression.PLUS.toString()
)

/**
 * Calculator keys for amounts: digits, "000", + − × ÷ and delete (hold to clear), then "=" beside the [actionLabel]
 * button. [expression] is the raw sum (see [AmountExpression]); "=" folds it into its result.
 */
@Composable
fun CalculatorKeypad(
    expression: String,
    onExpressionChange: (String) -> Unit,
    actionLabel: String,
    onAction: () -> Unit,
    modifier: Modifier = Modifier,
    actionEnabled: Boolean = true
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(KeyGap)) {
        Keys.chunked(COLUMNS).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(KeyGap)) {
                row.forEach { key ->
                    CalculatorKey(key, onPress = {
                        onExpressionChange(
                            if (key ==
                                DELETE_KEY
                            ) {
                                AmountExpression.delete(expression)
                            } else {
                                AmountExpression.input(expression, key)
                            }
                        )
                    }, onClear = { onExpressionChange("") })
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(KeyGap)) {
            FilledTonalButton(
                onClick = { onExpressionChange(AmountExpression.resultDigits(expression)) },
                enabled = AmountExpression.hasOperator(expression),
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.weight(EQUALS_WEIGHT).height(KeyHeight).testTag(KeypadTestTags.EQUALS)
            ) { Text("=", style = MaterialTheme.typography.headlineSmall) }
            Button(
                onClick = onAction,
                enabled = actionEnabled,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.weight(ACTION_WEIGHT).height(KeyHeight)
            ) { Text(actionLabel, style = MaterialTheme.typography.titleSmall) }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun RowScope.CalculatorKey(key: String, onPress: () -> Unit, onClear: () -> Unit) {
    val isDelete = key == DELETE_KEY
    val isOperator = key.length == 1 && AmountExpression.isOperator(key[0])
    val deleteLabel = stringResource(R.string.keypad_delete)
    val background = if (isOperator) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface
    val content = if (isOperator) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
    Box(
        modifier = Modifier
            .weight(1f)
            .height(KeyHeight)
            .clip(MaterialTheme.shapes.medium)
            .background(background)
            .combinedClickable(
                onClickLabel = if (isDelete) deleteLabel else null,
                onLongClick = if (isDelete) onClear else null,
                onClick = onPress
            )
            .testTag(KeypadTestTags.key(key)),
        contentAlignment = Alignment.Center
    ) {
        if (isDelete) {
            Icon(Icons.AutoMirrored.Outlined.Backspace, contentDescription = deleteLabel, tint = content)
        } else {
            Text(
                key,
                color = content,
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Medium)
            )
        }
    }
}

/**
 * The sum and its result: "120.000 + 35.000 × 2" small over "= 190.000 đ" large; just the amount when there is no
 * operator. [accent] colours the result.
 */
@Composable
fun ExpressionDisplay(expression: String, accent: Color, modifier: Modifier = Modifier) {
    val result = AmountExpression.evaluate(expression)
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        if (AmountExpression.hasOperator(expression)) {
            Text(
                AmountExpression.pretty(expression),
                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = TABULAR_NUMBERS),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2
            )
        }
        val shown = when {
            expression.isEmpty() -> "0"
            result == null -> stringResource(R.string.keypad_invalid)
            else -> VndFormatter.groupThousands(result.toString())
        }
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                shown,
                style = MaterialTheme.typography.displaySmall.copy(
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = TABULAR_NUMBERS
                ),
                color = if (result == null && expression.isNotEmpty()) MaterialTheme.colorScheme.error else accent,
                maxLines = 1,
                modifier = Modifier.testTag(KeypadTestTags.RESULT)
            )
            if (result != null || expression.isEmpty()) {
                Text(
                    " đ",
                    style = MaterialTheme.typography.titleLarge,
                    color = accent.copy(alpha = UNIT_ALPHA),
                    modifier = Modifier.padding(bottom = 4.dp)
                )
            }
        }
    }
}

private const val UNIT_ALPHA = 0.7f

object KeypadTestTags {
    const val RESULT = "keypad_result"
    const val EQUALS = "keypad_equals"

    fun key(key: String) = "key_$key"
}

@Composable
private fun CalculatorKeypadSamples() {
    var expression by remember { mutableStateOf("120000+35000×2") }
    Surface(color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            ExpressionDisplay(expression, MaterialTheme.colorScheme.primary, Modifier.fillMaxWidth())
            CalculatorKeypad(expression, { expression = it }, actionLabel = "Lưu", onAction = {})
        }
    }
}

@Preview
@Composable
private fun CalculatorKeypadLightPreview() = FundMateTheme(darkTheme = false) { CalculatorKeypadSamples() }

@Preview
@Composable
private fun CalculatorKeypadDarkPreview() = FundMateTheme(darkTheme = true) { CalculatorKeypadSamples() }
