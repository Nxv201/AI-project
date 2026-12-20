package com.nxv.fundmate.core.designsystem

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.nxv.fundmate.core.model.Category
import com.nxv.fundmate.core.model.CategoryIcon
import com.nxv.fundmate.core.model.DefaultCategory

/** The icon and accent colour a category is drawn with. The colour comes from the category id and is never stored. */
@Immutable
data class CategoryVisual(val icon: ImageVector, val color: Color)

/**
 * Visual for [category]. Built-in categories have a fixed icon and colour; user-made ones get the icon the user picked
 * (the label icon until they pick one) and a palette colour picked from the id, so it is the same on every launch.
 */
fun categoryVisual(category: Category): CategoryVisual {
    val default = category.default ?: return customVisual(category.id, category.icon ?: CategoryIcon.LABEL)
    return when (default) {
        DefaultCategory.FOOD -> CategoryVisual(Icons.Rounded.Restaurant, CategoryOrange)

        DefaultCategory.TRANSPORT -> CategoryVisual(Icons.Rounded.DirectionsCar, CategoryBlue)

        DefaultCategory.SHOPPING -> CategoryVisual(Icons.Rounded.ShoppingBag, CategoryPink)

        DefaultCategory.BILLS -> CategoryVisual(Icons.AutoMirrored.Rounded.ReceiptLong, CategoryPurple)

        DefaultCategory.ENTERTAINMENT -> CategoryVisual(Icons.Rounded.SportsEsports, CategoryYellow)

        DefaultCategory.HEALTH -> CategoryVisual(Icons.Rounded.Favorite, CategoryRed)

        DefaultCategory.GROUP_FUND -> CategoryVisual(Icons.Rounded.Groups, CategoryTeal)

        DefaultCategory.SALARY -> CategoryVisual(Icons.Rounded.Payments, CategoryGreen)

        DefaultCategory.BONUS -> CategoryVisual(Icons.Rounded.CardGiftcard, CategoryIndigo)

        DefaultCategory.OTHER_EXPENSE, DefaultCategory.OTHER_INCOME ->
            CategoryVisual(Icons.Rounded.MoreHoriz, CategorySlate)

        DefaultCategory.ADJUSTMENT_IN, DefaultCategory.ADJUSTMENT_OUT ->
            CategoryVisual(Icons.Rounded.Tune, CategorySlate)
    }
}

private fun customVisual(id: String, icon: CategoryIcon) = CategoryVisual(
    icon = icon.vector,
    color = CategoryPalette[Math.floorMod(id.hashCode(), CategoryPalette.size)]
)
