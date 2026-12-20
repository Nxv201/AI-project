package com.nxv.fundmate.feature.budget

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nxv.fundmate.R
import com.nxv.fundmate.core.designsystem.TABULAR_NUMBERS
import com.nxv.fundmate.core.model.BudgetPeriod

private const val DAYS_PER_ROW = 7
private val Weeks: List<List<Int>> = List(BudgetPeriod.MAX_START_DAY) { it + 1 }.chunked(DAYS_PER_ROW)

/**
 * Budget settings: the day budget months start on (1..28, laid out like a calendar month) and whether to
 * notify when spending goes over a limit.
 */
@Composable
fun BudgetSettingsDialog(
    startDay: Int,
    alertsEnabled: Boolean,
    onConfirm: (startDay: Int, alertsEnabled: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    var picked by rememberSaveable { mutableIntStateOf(startDay) }
    var alerts by rememberSaveable { mutableStateOf(alertsEnabled) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.budget_start_day_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.budget_start_day_message), style = MaterialTheme.typography.bodyMedium)
                Column(
                    Modifier.testTag(BudgetTestTags.START_DAY),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Weeks.forEach { week ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            week.forEach { day ->
                                DayCell(day, selected = day == picked, onClick = { picked = day })
                            }
                        }
                    }
                }
                AlertsSwitch(alerts, onChange = { alerts = it })
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(picked, alerts) }) { Text(stringResource(R.string.add_save)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.add_cancel)) }
        }
    )
}

@Composable
private fun AlertsSwitch(checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .toggleable(value = checked, role = Role.Switch, onValueChange = onChange)
            .testTag(BudgetTestTags.ALERTS),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.budget_alerts_setting), style = MaterialTheme.typography.bodyLarge)
            Text(
                stringResource(R.string.budget_alerts_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(checked = checked, onCheckedChange = null)
    }
}

@Composable
private fun RowScope.DayCell(day: Int, selected: Boolean, onClick: () -> Unit) {
    val description = stringResource(R.string.budget_start_day_cd, day)
    Box(
        Modifier
            .weight(1f)
            .aspectRatio(1f)
            .clip(CircleShape)
            .background(if (selected) MaterialTheme.colorScheme.primary else Color.Transparent)
            .clickable(role = Role.RadioButton, onClick = onClick)
            .semantics {
                this.selected = selected
                contentDescription = description
            }
            .testTag(BudgetTestTags.startDay(day)),
        contentAlignment = Alignment.Center
    ) {
        Text(
            day.toString(),
            style = MaterialTheme.typography.bodyMedium.copy(
                fontFeatureSettings = TABULAR_NUMBERS,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
            ),
            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
        )
    }
}
