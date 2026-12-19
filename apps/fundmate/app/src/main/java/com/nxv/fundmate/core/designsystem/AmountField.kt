package com.nxv.fundmate.core.designsystem

import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation

/** Digit-only amount input that shows thousands separators ("1.234.567") while keeping raw digits. */
@Composable
fun AmountField(
    digits: String,
    onDigitsChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    errorText: String? = null,
    textStyle: TextStyle = LocalTextStyle.current
) {
    OutlinedTextField(
        value = digits,
        onValueChange = onDigitsChange,
        label = { Text(label) },
        singleLine = true,
        textStyle = textStyle,
        isError = errorText != null,
        supportingText = errorText?.let { { Text(it) } },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        visualTransformation = ThousandsTransformation,
        modifier = modifier
    )
}

private const val GROUP_SIZE = 3

private object ThousandsTransformation : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val raw = text.text
        val formatted = VndFormatter.groupThousands(raw)
        val mapping = object : OffsetMapping {
            // Number of separators before original offset i = dots among the first (len - i) digits from the right.
            override fun originalToTransformed(offset: Int): Int {
                val digitsAfter = raw.length - offset
                val totalDots = if (raw.isEmpty()) 0 else (raw.length - 1) / GROUP_SIZE
                val dotsAfter = if (digitsAfter == 0) 0 else (digitsAfter - 1) / GROUP_SIZE
                return offset + (totalDots - dotsAfter)
            }

            override fun transformedToOriginal(offset: Int): Int = formatted.take(offset).count { it != '.' }
        }
        return TransformedText(AnnotatedString(formatted), mapping)
    }
}
