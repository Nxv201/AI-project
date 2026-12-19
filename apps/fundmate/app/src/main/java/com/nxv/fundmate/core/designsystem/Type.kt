package com.nxv.fundmate.core.designsystem

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.nxv.fundmate.R

val BeVietnamPro = FontFamily(
    Font(R.font.be_vietnam_pro_regular, FontWeight.Normal),
    Font(R.font.be_vietnam_pro_medium, FontWeight.Medium),
    Font(R.font.be_vietnam_pro_semibold, FontWeight.SemiBold),
    Font(R.font.be_vietnam_pro_bold, FontWeight.Bold)
)

/** OpenType feature that makes digits equally wide so amounts line up. */
const val TABULAR_NUMBERS = "tnum"

private fun TextStyle.withBrandFont() = copy(fontFamily = BeVietnamPro)

private val Base = Typography()

val FundMateTypography = Typography(
    displayLarge = Base.displayLarge.withBrandFont(),
    displayMedium = Base.displayMedium.withBrandFont(),
    displaySmall = Base.displaySmall.withBrandFont().copy(fontSize = 34.sp, fontWeight = FontWeight.SemiBold),
    headlineLarge = Base.headlineLarge.withBrandFont(),
    headlineMedium = Base.headlineMedium.withBrandFont(),
    headlineSmall = Base.headlineSmall.withBrandFont().copy(fontSize = 22.sp),
    titleLarge = Base.titleLarge.withBrandFont(),
    titleMedium = Base.titleMedium.withBrandFont().copy(fontSize = 18.sp, fontWeight = FontWeight.SemiBold),
    titleSmall = Base.titleSmall.withBrandFont(),
    bodyLarge = Base.bodyLarge.withBrandFont().copy(fontSize = 15.sp),
    bodyMedium = Base.bodyMedium.withBrandFont(),
    bodySmall = Base.bodySmall.withBrandFont().copy(fontSize = 13.sp),
    labelLarge = Base.labelLarge.withBrandFont(),
    labelMedium = Base.labelMedium.withBrandFont(),
    labelSmall = Base.labelSmall.withBrandFont()
)
