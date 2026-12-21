package com.nxv.fundmate.feature.ledger

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.List
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nxv.fundmate.R
import com.nxv.fundmate.core.designsystem.FundMateTheme
import com.nxv.fundmate.core.designsystem.VndFormatter
import com.nxv.fundmate.core.model.Transaction
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private val ScreenMargin = 16.dp
private val SwitchCorner = 14.dp
private val SwitchItemCorner = 11.dp
private val SwitchHeight = 42.dp
private val PillCorner = 14.dp
private val CellCorner = 12.dp
private val CellHeight = 58.dp
private val CellGap = 4.dp
private val CalendarCorner = 20.dp
private val TodaySize = 22.dp
private val SelectedBorder = 2.dp
private val CellAmountSize = 10.sp
private val CellAmountLineHeight = 13.sp
private val CellAmountSpacing = (-0.2).sp
private val ListBottomPadding = 88.dp
private val cellDateFormatter = DateTimeFormatter.ofPattern("dd/MM")

/** "Danh sách | Lịch" under the top bar: switches the ledger between the day list and the month calendar. */
@Composable
internal fun LedgerViewSwitch(mode: LedgerViewMode, onChange: (LedgerViewMode) -> Unit, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(SwitchCorner),
        color = MaterialTheme.colorScheme.surface,
        modifier = modifier.fillMaxWidth()
    ) {
        Row(Modifier.padding(4.dp).selectableGroup()) {
            SwitchItem(
                label = stringResource(R.string.ledger_view_list),
                icon = Icons.AutoMirrored.Rounded.List,
                selected = mode == LedgerViewMode.LIST,
                onClick = { onChange(LedgerViewMode.LIST) },
                modifier = Modifier.testTag(LedgerTestTags.VIEW_LIST)
            )
            SwitchItem(
                label = stringResource(R.string.ledger_view_calendar),
                icon = Icons.Rounded.CalendarMonth,
                selected = mode == LedgerViewMode.CALENDAR,
                onClick = { onChange(LedgerViewMode.CALENDAR) },
                modifier = Modifier.testTag(LedgerTestTags.VIEW_CALENDAR)
            )
        }
    }
}

@Composable
private fun RowScope.SwitchItem(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val content = if (selected) colors.onPrimaryContainer else colors.onSurfaceVariant
    Row(
        modifier = modifier
            .weight(1f)
            .height(SwitchHeight)
            .clip(RoundedCornerShape(SwitchItemCorner))
            .background(if (selected) colors.primaryContainer else Color.Transparent)
            .selectable(selected = selected, role = Role.Tab, onClick = onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = content, modifier = Modifier.size(20.dp))
        Text(
            label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = content,
            modifier = Modifier.padding(start = 6.dp)
        )
    }
}

/** The calendar mode of the ledger: month totals, the calendar, and the selected day's entries. */
@Composable
internal fun LedgerCalendarContent(
    state: LedgerUiState.Success,
    selectedDay: LocalDate,
    onSelectDay: (LocalDate) -> Unit,
    actions: LedgerRowActions,
    walletActions: LedgerWalletActions,
    modifier: Modifier = Modifier
) {
    val today = state.today ?: LocalDate.now()
    val weeks = remember(state.month, state.items) { calendarWeeks(state.month, state.items) }
    val dayItems = remember(state.items, selectedDay) { state.items.filter { it.date == selectedDay } }
    LazyColumn(
        modifier = modifier.fillMaxSize().testTag(LedgerTestTags.CALENDAR),
        contentPadding = PaddingValues(
            start = ScreenMargin,
            end = ScreenMargin,
            top = SectionGap,
            bottom = ListBottomPadding
        )
    ) {
        if (state.showBalanceHint) {
            item(key = "hint") { BalanceHintCard(walletActions.onAdjustCash, walletActions.onDismissHint) }
        }
        if (state.filterWallets.isNotEmpty()) {
            item(key = "filter") { WalletFilterRow(state.filterWallets, state.walletFilter, walletActions.onFilter) }
        }
        item(key = "totals") { MonthTotalsRow(state.summary.income, state.summary.expense) }
        item(key = "calendar") { CalendarCard(weeks, selectedDay, today, onSelectDay) }
        item(key = "day-header") {
            DayHeader(DayGroup(selectedDay, dayItems), Modifier.padding(top = SectionGap))
        }
        if (dayItems.isEmpty()) {
            item(key = "day-empty") { EmptyDay() }
        }
        itemsIndexed(dayItems, key = { _, entry -> entry.id }) { index, transaction ->
            TransactionRow(
                transaction = transaction,
                walletName = state.walletNames[transaction.walletId],
                shape = groupedRowShape(index, dayItems.size),
                onDelete = actions.onDelete,
                onEdit = actions.onEdit,
                onCopy = actions.onCopy,
                maxDate = today,
                modifier = Modifier.animateItem()
            )
        }
    }
}

/** What a row of the ledger does when tapped, long-pressed or swiped. */
internal data class LedgerRowActions(
    val onDelete: (Transaction) -> Unit,
    val onEdit: (Transaction) -> Unit,
    val onCopy: (Transaction, LocalDate) -> Unit
)

@Composable
private fun EmptyDay() {
    Text(
        stringResource(R.string.ledger_calendar_empty_day),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp).testTag(LedgerTestTags.CALENDAR_EMPTY_DAY)
    )
}

/** "↑ Thu", "↓ Chi" and "Chênh lệch" of the month, in short form, in place of the big balance card. */
@Composable
private fun MonthTotalsRow(income: Long, expense: Long) {
    val colors = FundMateTheme.colors
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(bottom = SectionGap)) {
        TotalPill(stringResource(R.string.ledger_calendar_income), "+" + VndFormatter.compact(income), colors.income)
        TotalPill(
            stringResource(R.string.ledger_calendar_expense),
            "${VndFormatter.MINUS}" + VndFormatter.compact(expense),
            colors.expense
        )
        val net = income - expense
        TotalPill(
            stringResource(R.string.ledger_calendar_net),
            (if (net > 0) "+" else "") + VndFormatter.compact(net),
            MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun RowScope.TotalPill(label: String, value: String, color: Color) {
    Surface(
        shape = RoundedCornerShape(PillCorner),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.weight(1f)
    ) {
        Column(Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                value,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = color,
                maxLines = 1
            )
        }
    }
}

/** The month as a Monday-first grid: each day shows its income and expense; today is circled, the selection framed. */
@Composable
private fun CalendarCard(
    weeks: List<List<CalendarDay>>,
    selected: LocalDate,
    today: LocalDate,
    onSelect: (LocalDate) -> Unit
) {
    val labels = stringArrayResource(R.array.weekday_short)
    Surface(shape = RoundedCornerShape(CalendarCorner), color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(CellGap)) {
            Row(horizontalArrangement = Arrangement.spacedBy(CellGap)) {
                labels.forEachIndexed { index, label ->
                    Text(
                        label,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                        color = if (index == DayOfWeek.SUNDAY.value - 1) {
                            FundMateTheme.colors.expense
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.weight(1f).padding(vertical = 4.dp)
                    )
                }
            }
            weeks.forEach { week ->
                Row(horizontalArrangement = Arrangement.spacedBy(CellGap)) {
                    week.forEach { day ->
                        DayCell(day, isToday = day.date == today, isSelected = day.date == selected, onSelect)
                    }
                }
            }
        }
    }
}

@Composable
private fun RowScope.DayCell(day: CalendarDay, isToday: Boolean, isSelected: Boolean, onSelect: (LocalDate) -> Unit) {
    val colors = MaterialTheme.colorScheme
    if (!day.inMonth) {
        Box(Modifier.weight(1f).height(CellHeight), contentAlignment = Alignment.TopCenter) {
            Text(
                day.date.dayOfMonth.toString(),
                style = MaterialTheme.typography.labelLarge,
                color = colors.outlineVariant,
                modifier = Modifier.padding(top = 4.dp)
            )
        }
        return
    }
    val description = dayDescription(day)
    val shape = RoundedCornerShape(CellCorner)
    Column(
        modifier = Modifier
            .weight(1f)
            .heightIn(min = CellHeight)
            .clip(shape)
            .background(colors.surfaceContainerHigh)
            .then(if (isSelected) Modifier.border(SelectedBorder, colors.primary, shape) else Modifier)
            .selectable(selected = isSelected, onClick = { onSelect(day.date) })
            .semantics { contentDescription = description }
            .testTag(LedgerTestTags.calendarDay(day.date))
            .padding(top = 4.dp, bottom = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        DayNumber(day.date.dayOfMonth, isToday)
        if (day.income > 0) CellAmount("+" + VndFormatter.compact(day.income), FundMateTheme.colors.income)
        if (day.expense > 0) {
            CellAmount("${VndFormatter.MINUS}" + VndFormatter.compact(day.expense), FundMateTheme.colors.expense)
        }
    }
}

@Composable
private fun DayNumber(day: Int, isToday: Boolean) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .size(TodaySize)
            .then(if (isToday) Modifier.background(colors.primary, CircleShape) else Modifier),
        contentAlignment = Alignment.Center
    ) {
        Text(
            day.toString(),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = if (isToday) colors.onPrimary else colors.onSurface
        )
    }
}

@Composable
private fun CellAmount(text: String, color: Color) {
    Text(
        text,
        fontSize = CellAmountSize,
        lineHeight = CellAmountLineHeight,
        letterSpacing = CellAmountSpacing,
        fontWeight = FontWeight.SemiBold,
        color = color,
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Clip
    )
}

/** "21/12, thu 7.000.000đ, chi 355.000đ" for TalkBack, which should not read "7,19tr". */
@Composable
private fun dayDescription(day: CalendarDay): String {
    val parts = mutableListOf(day.date.format(cellDateFormatter))
    if (day.income > 0) parts += stringResource(R.string.ledger_calendar_income_cd, VndFormatter.format(day.income))
    if (day.expense > 0) parts += stringResource(R.string.ledger_calendar_expense_cd, VndFormatter.format(day.expense))
    return parts.joinToString(", ")
}
