package com.nxv.fundmate.feature.budget

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nxv.fundmate.R
import com.nxv.fundmate.core.designsystem.CategoryAvatar
import com.nxv.fundmate.core.designsystem.GroupedCard
import com.nxv.fundmate.core.designsystem.MoneyText
import com.nxv.fundmate.core.model.Budget
import com.nxv.fundmate.core.model.Transaction
import com.nxv.fundmate.feature.ledger.categoryLabel
import java.time.format.DateTimeFormatter

private val itemDate = DateTimeFormatter.ofPattern("dd/MM")

/** The expenses that count against the limit, newest first; tap one to edit it. */
@Composable
internal fun BudgetItemsCard(
    items: List<Transaction>,
    categoryId: String,
    onClick: (Transaction) -> Unit,
    modifier: Modifier
) {
    GroupedCard(modifier.testTag(BudgetDetailTestTags.ITEMS)) {
        if (items.isEmpty()) {
            Text(
                stringResource(R.string.budget_detail_no_items, thisPeriodInSentence(LocalBudgetKind.current)),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(16.dp)
            )
        }
        items.forEachIndexed { index, item ->
            if (index > 0) {
                HorizontalDivider(Modifier.padding(start = 68.dp), color = MaterialTheme.colorScheme.surfaceVariant)
            }
            ItemRow(item, showCategory = categoryId == Budget.ALL_EXPENSES_ID, onClick = { onClick(item) })
        }
    }
}

@Composable
private fun ItemRow(item: Transaction, showCategory: Boolean, onClick: () -> Unit) {
    val title = item.note.takeIf { it.isNotBlank() && !showCategory } ?: categoryLabel(item.category)
    val subtitle = listOfNotNull(
        item.date.format(itemDate),
        item.note.takeIf { showCategory && it.isNotBlank() }
    ).joinToString(" · ")
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(enabled = item.isEditable, onClickLabel = stringResource(R.string.edit_title), onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        CategoryAvatar(item.category)
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, maxLines = 1)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        MoneyText(
            -item.amount,
            showSign = true,
            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold)
        )
    }
}
