package com.nxv.fundmate.core.designsystem

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

val CardCorner = 20.dp
val HeroCardCorner = 28.dp
val FabCorner = 16.dp

val FundMateShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(CardCorner),
    extraLarge = RoundedCornerShape(HeroCardCorner)
)
