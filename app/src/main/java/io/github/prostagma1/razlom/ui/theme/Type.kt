package io.github.prostagma1.razlom.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.DeviceFontFamilyName
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * Узкий жирный шрифт для заголовков, имён и чисел: длинные русские слова
 * помещаются крупно. Это системный шрифт, файл с собой не везём.
 */
val Display = FontFamily(
    Font(DeviceFontFamilyName("sans-serif-condensed"), weight = FontWeight.Bold),
    Font(DeviceFontFamilyName("sans-serif-condensed"), weight = FontWeight.Medium),
)

private fun display(size: Int, line: Int) = TextStyle(
    fontFamily = Display, fontWeight = FontWeight.Bold, fontSize = size.sp, lineHeight = line.sp,
)

private fun text(size: Int, line: Int, weight: FontWeight = FontWeight.Normal) = TextStyle(
    fontWeight = weight, fontSize = size.sp, lineHeight = line.sp,
)

val Typography = Typography(
    displaySmall = display(44, 48),
    headlineMedium = display(34, 38),
    headlineSmall = display(28, 32),
    titleLarge = display(24, 28),
    titleMedium = display(20, 24),
    titleSmall = display(17, 21),
    bodyLarge = text(16, 23),
    bodyMedium = text(15, 21),
    bodySmall = text(14, 19),
    labelLarge = text(14, 18, FontWeight.Medium),
    labelMedium = text(13, 17),
    labelSmall = text(12, 16),
)
