package com.kazim.hesabketab.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.font.*
import androidx.compose.ui.unit.sp
import com.kazim.hesabketab.R

@OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)
private val vazir = FontFamily(listOf(400, 500, 600, 700).map { weight ->
    Font(R.font.vazirmatn, weight = FontWeight(weight),
        variationSettings = FontVariation.Settings(FontVariation.weight(weight)))
})

private val base = Typography()
val Typography = Typography(
    displayLarge = base.displayLarge.copy(fontFamily = vazir, letterSpacing = 0.sp),
    displayMedium = base.displayMedium.copy(fontFamily = vazir, letterSpacing = 0.sp),
    displaySmall = base.displaySmall.copy(fontFamily = vazir, letterSpacing = 0.sp),
    headlineLarge = base.headlineLarge.copy(fontFamily = vazir, letterSpacing = 0.sp),
    headlineMedium = base.headlineMedium.copy(fontFamily = vazir, letterSpacing = 0.sp),
    headlineSmall = base.headlineSmall.copy(fontFamily = vazir, letterSpacing = 0.sp),
    titleLarge = base.titleLarge.copy(fontFamily = vazir, letterSpacing = 0.sp),
    titleMedium = base.titleMedium.copy(fontFamily = vazir, letterSpacing = 0.sp),
    titleSmall = base.titleSmall.copy(fontFamily = vazir, letterSpacing = 0.sp),
    bodyLarge = base.bodyLarge.copy(fontFamily = vazir, letterSpacing = 0.sp),
    bodyMedium = base.bodyMedium.copy(fontFamily = vazir, letterSpacing = 0.sp),
    bodySmall = base.bodySmall.copy(fontFamily = vazir, letterSpacing = 0.sp),
    labelLarge = base.labelLarge.copy(fontFamily = vazir, letterSpacing = 0.sp),
    labelMedium = base.labelMedium.copy(fontFamily = vazir, letterSpacing = 0.sp),
    labelSmall = base.labelSmall.copy(fontFamily = vazir, letterSpacing = 0.sp),
)
