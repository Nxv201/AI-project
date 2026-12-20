package com.nxv.fundmate.feature.budget

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.nxv.fundmate.R
import com.nxv.fundmate.core.model.BudgetPeriodKind
import com.nxv.fundmate.core.model.BudgetSpan
import java.util.Locale

private val Vietnamese = Locale.forLanguageTag("vi")

/** The kind of period a detail screen shows, for its labels ("Đến cuối tuần", "Chi tiêu trong quý"…). */
internal val LocalBudgetKind = staticCompositionLocalOf { BudgetPeriodKind.MONTH }

/** "tuần", "tháng", "quý" or "năm", to fill labels such as "Đến cuối %1$s". */
@Composable
internal fun periodUnit(kind: BudgetPeriodKind): String = stringArrayResource(R.array.budget_units)[kind.ordinal]

/** "Tuần này", "Tháng này", "Quý này" or "Năm nay". */
@Composable
internal fun thisPeriod(kind: BudgetPeriodKind): String = stringArrayResource(R.array.budget_this_periods)[kind.ordinal]

/** [thisPeriod] in lower case, for the middle of a sentence. */
@Composable
internal fun thisPeriodInSentence(kind: BudgetPeriodKind): String = thisPeriod(kind).lowercase(Vietnamese)

@Composable
internal fun nextPeriod(kind: BudgetPeriodKind): String = stringArrayResource(R.array.budget_next_periods)[kind.ordinal]

/** "Tuần 14/12 – 20/12", "Tháng 12/2026", "Quý 4/2026" or "Năm 2026". */
@Composable
internal fun periodTitle(span: BudgetSpan): String {
    val period = span.period()
    return when (span.kind) {
        BudgetPeriodKind.WEEK ->
            stringResource(
                R.string.budget_title_week,
                period.start.format(RangeFormatter),
                period.end.format(RangeFormatter)
            )

        BudgetPeriodKind.MONTH -> stringResource(R.string.ledger_title, span.yearMonth.monthValue, span.yearMonth.year)

        BudgetPeriodKind.QUARTER ->
            stringResource(R.string.budget_title_quarter, span.key % QUARTER_KEY, span.key / QUARTER_KEY)

        BudgetPeriodKind.YEAR -> stringResource(R.string.budget_title_year, span.key)
    }
}

/** Tuần / Tháng / Quý / Năm: each kind keeps its own limits. */
@Composable
internal fun PeriodKindPicker(
    selected: BudgetPeriodKind,
    onSelect: (BudgetPeriodKind) -> Unit,
    modifier: Modifier = Modifier
) {
    val labels = stringArrayResource(R.array.budget_kinds)
    val description = stringResource(R.string.budget_kind_cd)
    SingleChoiceSegmentedButtonRow(
        modifier
            .fillMaxWidth()
            .widthIn(max = 420.dp)
            .semantics { contentDescription = description }
            .testTag(BudgetTestTags.KINDS)
    ) {
        BudgetPeriodKind.entries.forEachIndexed { index, kind ->
            SegmentedButton(
                selected = kind == selected,
                onClick = { onSelect(kind) },
                shape = SegmentedButtonDefaults.itemShape(index, BudgetPeriodKind.entries.size),
                modifier = Modifier.testTag(BudgetTestTags.kind(kind))
            ) {
                Text(labels[index], maxLines = 1)
            }
        }
    }
}

private const val QUARTER_KEY = 10
