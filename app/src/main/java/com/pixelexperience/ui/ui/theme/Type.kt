package com.pixelexperience.ui.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.font.DeviceFontFamilyName
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight

/**
 * A Google Sans não é redistribuível, então não vai no APK. Nos Pixels ela já existe no sistema;
 * pedimos as famílias do dispositivo em ordem de preferência e caímos em `sans-serif` (Roboto Flex)
 * em qualquer outro aparelho.
 */
private fun deviceFont(weight: FontWeight): List<Font> = listOf(
    Font(DeviceFontFamilyName("google-sans-flex"), weight),
    Font(DeviceFontFamilyName("google-sans"), weight),
    Font(DeviceFontFamilyName("google-sans-text"), weight),
    Font(DeviceFontFamilyName("sans-serif"), weight),
)

val GoogleSansFamily = FontFamily(
    deviceFont(FontWeight.Normal) +
        deviceFont(FontWeight.Medium) +
        deviceFont(FontWeight.SemiBold) +
        deviceFont(FontWeight.Bold)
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
