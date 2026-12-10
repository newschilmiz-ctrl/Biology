package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R

// Brand & Semantic Palette
val RoyalBlue = Color(0xFF1D4ED8)
val HeroNavyStart = Color(0xFF1E3A8A)
val HeroBlueEnd = Color(0xFF2563EB)
val RoyalBlueSoft = Color(0xFFEFF6FF)
val AcademicViolet = Color(0xFF7C3AED)
val AcademicVioletSoft = Color(0xFFF5F3FF)
val EmeraldSuccess = Color(0xFF059669)
val EmeraldSoft = Color(0xFFECFDF5)
val CrimsonDanger = Color(0xFFDC2626)
val CrimsonSoft = Color(0xFFFEF2F2)
val AmberWarning = Color(0xFFD97706)
val AmberSoft = Color(0xFFFFFBEB)

// Light Neutrals
val LightBg = Color(0xFFF8FAFC)
val LightCard = Color(0xFFFFFFFF)
val LightBorder = Color(0xFFE2E8F0)
val LightTextPrimary = Color(0xFF0F172A)
val LightTextMuted = Color(0xFF64748B)

// Dark Neutrals
val DarkBg = Color(0xFF0B1120)
val DarkCard = Color(0xFF111827)
val DarkCardElevated = Color(0xFF1E293B)
val DarkBorder = Color(0xFF1F2937)
val DarkTextPrimary = Color(0xFFF8FAFC)
val DarkTextMuted = Color(0xFF94A3B8)

@Immutable
data class YouNexExtendedColors(
    val cardSurface: Color,
    val cardBorder: Color,
    val textPrimary: Color,
    val textMuted: Color,
    val primarySoft: Color,
    val secondaryAccent: Color,
    val secondarySoft: Color,
    val success: Color,
    val successSoft: Color,
    val danger: Color,
    val dangerSoft: Color,
    val warning: Color,
    val warningSoft: Color,
    val isDark: Boolean
)

val LightExtendedColors = YouNexExtendedColors(
    cardSurface = LightCard,
    cardBorder = LightBorder,
    textPrimary = LightTextPrimary,
    textMuted = LightTextMuted,
    primarySoft = RoyalBlueSoft,
    secondaryAccent = AcademicViolet,
    secondarySoft = AcademicVioletSoft,
    success = EmeraldSuccess,
    successSoft = EmeraldSoft,
    danger = CrimsonDanger,
    dangerSoft = CrimsonSoft,
    warning = AmberWarning,
    warningSoft = AmberSoft,
    isDark = false
)

val DarkExtendedColors = YouNexExtendedColors(
    cardSurface = DarkCard,
    cardBorder = DarkBorder,
    textPrimary = DarkTextPrimary,
    textMuted = DarkTextMuted,
    primarySoft = Color(0xFF172554),
    secondaryAccent = Color(0xFFA78BFA),
    secondarySoft = Color(0xFF2E1065),
    success = Color(0xFF10B981),
    successSoft = Color(0xFF064E3B),
    danger = Color(0xFFF87171),
    dangerSoft = Color(0xFF450A0A),
    warning = Color(0xFFFBBF24),
    warningSoft = Color(0xFF451A03),
    isDark = true
)

val LocalYouNexColors = staticCompositionLocalOf { LightExtendedColors }

private val LightColorScheme = lightColorScheme(
    primary = RoyalBlue,
    onPrimary = Color.White,
    primaryContainer = RoyalBlueSoft,
    onPrimaryContainer = HeroNavyStart,
    secondary = AcademicViolet,
    onSecondary = Color.White,
    secondaryContainer = AcademicVioletSoft,
    onSecondaryContainer = Color(0xFF4C1D95),
    tertiary = EmeraldSuccess,
    onTertiary = Color.White,
    background = LightBg,
    onBackground = LightTextPrimary,
    surface = LightCard,
    onSurface = LightTextPrimary,
    surfaceVariant = Color(0xFFF1F5F9),
    onSurfaceVariant = LightTextMuted,
    outline = LightBorder,
    error = CrimsonDanger,
    onError = Color.White,
    errorContainer = CrimsonSoft,
    onErrorContainer = CrimsonDanger
)

private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFF3B82F6),
    onPrimary = Color.White,
    primaryContainer = Color(0xFF172554),
    onPrimaryContainer = Color(0xFFDBEAFE),
    secondary = Color(0xFFA78BFA),
    onSecondary = Color(0xFF1E1B4B),
    secondaryContainer = Color(0xFF2E1065),
    onSecondaryContainer = Color(0xFFEDE9FE),
    tertiary = Color(0xFF10B981),
    onTertiary = Color(0xFF022C22),
    background = DarkBg,
    onBackground = DarkTextPrimary,
    surface = DarkCard,
    onSurface = DarkTextPrimary,
    surfaceVariant = DarkCardElevated,
    onSurfaceVariant = DarkTextMuted,
    outline = DarkBorder,
    error = Color(0xFFF87171),
    onError = Color(0xFF450A0A),
    errorContainer = Color(0xFF450A0A),
    onErrorContainer = Color(0xFFFECACA)
)

val PlusJakartaFontFamily = FontFamily(
    Font(R.font.plus_jakarta_sans, FontWeight.Normal),
    Font(R.font.plus_jakarta_sans, FontWeight.Medium),
    Font(R.font.plus_jakarta_sans, FontWeight.SemiBold),
    Font(R.font.plus_jakarta_sans, FontWeight.Bold),
    Font(R.font.plus_jakarta_sans, FontWeight.ExtraBold)
)

val InterFontFamily = FontFamily(
    Font(R.font.inter, FontWeight.Normal),
    Font(R.font.inter, FontWeight.Medium),
    Font(R.font.inter, FontWeight.SemiBold),
    Font(R.font.inter, FontWeight.Bold)
)

val YouNexTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = PlusJakartaFontFamily,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 30.sp,
        lineHeight = 36.sp,
        letterSpacing = (-0.5).sp
    ),
    headlineMedium = TextStyle(
        fontFamily = PlusJakartaFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 30.sp,
        letterSpacing = (-0.25).sp
    ),
    headlineSmall = TextStyle(
        fontFamily = PlusJakartaFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        lineHeight = 26.sp
    ),
    titleLarge = TextStyle(
        fontFamily = PlusJakartaFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 18.sp,
        lineHeight = 24.sp
    ),
    titleMedium = TextStyle(
        fontFamily = PlusJakartaFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp
    ),
    titleSmall = TextStyle(
        fontFamily = PlusJakartaFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    bodySmall = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 17.sp
    ),
    labelLarge = TextStyle(
        fontFamily = PlusJakartaFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 18.sp
    ),
    labelMedium = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp
    ),
    labelSmall = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 11.sp,
        lineHeight = 14.sp
    )
)

val YouNexShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(26.dp)
)

@Composable
fun YouNexStudentTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val extended = if (darkTheme) DarkExtendedColors else LightExtendedColors

    CompositionLocalProvider(LocalYouNexColors provides extended) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = YouNexTypography,
            shapes = YouNexShapes,
            content = content
        )
    }
}
