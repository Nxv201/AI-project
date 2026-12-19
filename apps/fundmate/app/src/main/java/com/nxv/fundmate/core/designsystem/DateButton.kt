package com.nxv.fundmate.core.designsystem

import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.nxv.fundmate.R
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

private val ChipMinHeight = 36.dp
private val dateFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy")

/**
 * Button showing "Ngày: dd/MM/yyyy" that opens a date picker; dates after [maxDate] are disabled.
 * [asChip] shows it as a rounded chip with a calendar icon instead of an outlined button.
 */
@Composable
fun DateButton(
    date: LocalDate,
    maxDate: LocalDate,
    onDateChange: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
    asChip: Boolean = false
) {
    var showPicker by rememberSaveable { mutableStateOf(false) }
    val label = stringResource(R.string.add_date, date.format(dateFormatter))
    if (asChip) {
        AssistChip(
            onClick = { showPicker = true },
            label = { Text(label) },
            leadingIcon = { Icon(Icons.Rounded.CalendarToday, contentDescription = null) },
            shape = CircleShape,
            colors = AssistChipDefaults.assistChipColors(containerColor = MaterialTheme.colorScheme.surface),
            border = null,
            modifier = modifier.heightIn(min = ChipMinHeight)
        )
    } else {
        OutlinedButton(onClick = { showPicker = true }, modifier = modifier) { Text(label) }
    }
    if (showPicker) {
        PastDatePickerDialog(
            initial = date,
            maxDate = maxDate,
            onDismiss = { showPicker = false },
            onConfirm = {
                onDateChange(it)
                showPicker = false
            }
        )
    }
}

/** Date picker dialog where dates after [maxDate] are disabled; [title] replaces the default heading. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PastDatePickerDialog(
    initial: LocalDate,
    maxDate: LocalDate,
    onDismiss: () -> Unit,
    onConfirm: (LocalDate) -> Unit,
    title: String? = null
) {
    // DatePicker works in UTC millis.
    val maxMillis = maxDate.atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli()
    val state = rememberDatePickerState(
        initialSelectedDateMillis = initial.atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli(),
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis <= maxMillis
        }
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = {
                state.selectedDateMillis?.let {
                    onConfirm(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate())
                } ?: onDismiss()
            }) { Text(stringResource(R.string.add_ok)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.add_cancel)) } }
    ) {
        if (title == null) {
            DatePicker(state = state)
        } else {
            DatePicker(
                state = state,
                title = { Text(title, modifier = Modifier.padding(start = 24.dp, end = 12.dp, top = 16.dp)) }
            )
        }
    }
}
