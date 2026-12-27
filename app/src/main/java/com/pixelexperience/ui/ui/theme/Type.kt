package com.pixelexperience.ui.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.pixelexperience.ui.R

/**
 * Google Sans Flex empacotada no app sob SIL Open Font License 1.1.
 * A fonte variável fornece os pesos sem depender de fontes instaladas no aparelho.
 */
private fun googleSansFlex(weight: FontWeight) = Font(
    resId = R.font.google_sans_flex,
    weight = weight,
)

val GoogleSansFamily = FontFamily(
    googleSansFlex(FontWeight.Normal),
    googleSansFlex(FontWeight.Medium),
    googleSansFlex(FontWeight.SemiBold),
    googleSansFlex(FontWeight.Bold),
)

private val base = Typography()

val PixelTypography = Typography(
    displayLarge = base.displayLarge.copy(fontFamily = GoogleSansFamily),
    displayMedium = base.displayMedium.copy(fontFamily = GoogleSansFamily),
    displaySmall = base.displaySmall.copy(fontFamily = GoogleSansFamily),
    headlineLarge = base.headlineLarge.copy(fontFamily = GoogleSansFamily),
    headlineMedium = base.headlineMedium.copy(fontFamily = GoogleSansFamily),
    headlineSmall = base.headlineSmall.copy(fontFamily = GoogleSansFamily),
    titleLarge = base.titleLarge.copy(fontFamily = GoogleSansFamily, fontWeight = FontWeight.Medium),
    titleMedium = base.titleMedium.copy(fontFamily = GoogleSansFamily, fontWeight = FontWeight.Medium),
    titleSmall = base.titleSmall.copy(fontFamily = GoogleSansFamily, fontWeight = FontWeight.Medium),
    bodyLarge = base.bodyLarge.copy(fontFamily = GoogleSansFamily),
    bodyMedium = base.bodyMedium.copy(fontFamily = GoogleSansFamily),
    bodySmall = base.bodySmall.copy(fontFamily = GoogleSansFamily),
    labelLarge = base.labelLarge.copy(fontFamily = GoogleSansFamily, fontWeight = FontWeight.Medium),
    labelMedium = base.labelMedium.copy(fontFamily = GoogleSansFamily, fontWeight = FontWeight.Medium),
    labelSmall = base.labelSmall.copy(fontFamily = GoogleSansFamily, fontWeight = FontWeight.Medium),
)
