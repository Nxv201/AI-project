package com.nxv.fundmate.core.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nxv.fundmate.core.model.Category
import com.nxv.fundmate.core.model.TransactionType

private const val TINT_ALPHA = 0.15f
private const val ICON_SCALE = 0.55f
private val DefaultAvatarSize = 40.dp

/** Round, softly tinted badge with the category icon. Decorative: the category name is always shown beside it. */
@Composable
fun CategoryAvatar(category: Category, modifier: Modifier = Modifier, size: Dp = DefaultAvatarSize) {
    val visual = categoryVisual(category)
    Box(
        modifier = modifier.size(size).clip(CircleShape).background(visual.color.copy(alpha = TINT_ALPHA)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = visual.icon,
            contentDescription = null,
            tint = visual.color,
            modifier = Modifier.size(size * ICON_SCALE)
        )
    }
}

@Composable
@OptIn(ExperimentalLayoutApi::class)
private fun CategoryAvatarSamples() {
    val custom = Category("custom-1", TransactionType.EXPENSE, "Thú cưng")
    FlowRow(
        modifier = Modifier.padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        (Category.builtIn + custom).forEach { CategoryAvatar(it) }
    }
}

@Preview(showBackground = true)
@Composable
private fun CategoryAvatarLightPreview() = FundMateTheme(darkTheme = false) { CategoryAvatarSamples() }

@Preview(showBackground = true, backgroundColor = 0xFF0F1412)
@Composable
private fun CategoryAvatarDarkPreview() = FundMateTheme(darkTheme = true) { CategoryAvatarSamples() }
