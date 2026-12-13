package com.example.core.design

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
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

enum class AppThemeMode(val displayName: String, val subtitle: String) {
    AI_BRAIN("AI Brain Mode", "Obsidian neural command center with violet, cyan & gold circuits"),
    CYBER_COMMAND("Cyber Command Mode", "Deep navy tactical terminal with neon green & cyan highlights"),
    CLEAN_LIGHT("Clean Light Mode", "Crisp silver-white studio with soft violet & cyan accents")
}

enum class AnimationIntensity(val label: String) {
    FULL("Full Holographic"),
    BALANCED("Balanced"),
    REDUCED("Reduced Motion")
}

enum class FontSizePreference(val label: String, val scale: Float) {
    COMPACT("Compact", 0.92f),
    STANDARD("Standard", 1.0f),
    LARGE("Large", 1.14f)
}

@Immutable
data class AiInfinityExtendedColors(
    val primaryBg: Color,
    val secondaryBg: Color,
    val cardBg: Color,
    val cardBgElevated: Color,
    val deepPurple: Color,
    val electricViolet: Color,
    val cyberCyan: Color,
    val neuralBlue: Color,
    val goldenCircuit: Color,
    val softWhite: Color,
    val mutedText: Color,
    val borderGlow: Color,
    val borderSubtle: Color,
    val success: Color,
    val warning: Color,
    val error: Color,
    val isDark: Boolean
)

val AiBrainExtendedColors = AiInfinityExtendedColors(
    primaryBg = Color(0xFF03050A),
    secondaryBg = Color(0xFF080D18),
    cardBg = Color(0xFF101827),
    cardBgElevated = Color(0xFF162033),
    deepPurple = Color(0xFF8B5CF6),
    electricViolet = Color(0xFFB66CFF),
    cyberCyan = Color(0xFF00D9FF),
    neuralBlue = Color(0xFF287BFF),
    goldenCircuit = Color(0xFFFFB84D),
    softWhite = Color(0xFFEAF4FF),
    mutedText = Color(0xFF94A8C7),
    borderGlow = Color(0x6600D9FF),
    borderSubtle = Color(0x338B5CF6),
    success = Color(0xFF00E5A8),
    warning = Color(0xFFFFB84D),
    error = Color(0xFFFF526B),
    isDark = true
)

val CyberCommandExtendedColors = AiInfinityExtendedColors(
    primaryBg = Color(0xFF040B14),
    secondaryBg = Color(0xFF091524),
    cardBg = Color(0xFF0E1D30),
    cardBgElevated = Color(0xFF142840),
    deepPurple = Color(0xFF00E5A8),
    electricViolet = Color(0xFF34F5C5),
    cyberCyan = Color(0xFF00E5FF),
    neuralBlue = Color(0xFF1E90FF),
    goldenCircuit = Color(0xFFFFC857),
    softWhite = Color(0xFFE6FFF8),
    mutedText = Color(0xFF8AB4B0),
    borderGlow = Color(0x6600E5A8),
    borderSubtle = Color(0x3300E5FF),
    success = Color(0xFF00F59B),
    warning = Color(0xFFFFC857),
    error = Color(0xFFFF526B),
    isDark = true
)

val CleanLightExtendedColors = AiInfinityExtendedColors(
    primaryBg = Color(0xFFF4F6FB),
    secondaryBg = Color(0xFFFFFFFF),
    cardBg = Color(0xFFFFFFFF),
    cardBgElevated = Color(0xFFEDF2FA),
    deepPurple = Color(0xFF6D28D9),
    electricViolet = Color(0xFF8B5CF6),
    cyberCyan = Color(0xFF0284C7),
    neuralBlue = Color(0xFF2563EB),
    goldenCircuit = Color(0xFFD97706),
    softWhite = Color(0xFF0F172A),
    mutedText = Color(0xFF475569),
    borderGlow = Color(0x550284C7),
    borderSubtle = Color(0x336D28D9),
    success = Color(0xFF059669),
    warning = Color(0xFFD97706),
    error = Color(0xFFDC2626),
    isDark = false
)

val LocalAiInfinityColors = staticCompositionLocalOf { AiBrainExtendedColors }

val OrbitronFontFamily = FontFamily(
    Font(R.font.orbitron, FontWeight.Normal),
    Font(R.font.orbitron, FontWeight.Medium),
    Font(R.font.orbitron, FontWeight.SemiBold),
    Font(R.font.orbitron, FontWeight.Bold)
)

val PlusJakartaSansFontFamily = FontFamily(
    Font(R.font.plus_jakarta_sans, FontWeight.Normal),
    Font(R.font.plus_jakarta_sans, FontWeight.Medium),
    Font(R.font.plus_jakarta_sans, FontWeight.SemiBold),
    Font(R.font.plus_jakarta_sans, FontWeight.Bold)
)

val JetBrainsMonoFontFamily = FontFamily(
    Font(R.font.jetbrains_mono, FontWeight.Normal),
    Font(R.font.jetbrains_mono, FontWeight.Medium),
    Font(R.font.jetbrains_mono, FontWeight.Bold)
)

private fun buildColorScheme(ext: AiInfinityExtendedColors): ColorScheme {
    return if (ext.isDark) {
        darkColorScheme(
            primary = ext.cyberCyan,
            onPrimary = ext.primaryBg,
            primaryContainer = ext.deepPurple.copy(alpha = 0.25f),
            onPrimaryContainer = ext.softWhite,
            secondary = ext.electricViolet,
            onSecondary = ext.primaryBg,
            secondaryContainer = ext.neuralBlue.copy(alpha = 0.22f),
            onSecondaryContainer = ext.softWhite,
            tertiary = ext.goldenCircuit,
            onTertiary = ext.primaryBg,
            background = ext.primaryBg,
            onBackground = ext.softWhite,
            surface = ext.secondaryBg,
            onSurface = ext.softWhite,
            surfaceVariant = ext.cardBg,
            onSurfaceVariant = ext.mutedText,
            outline = ext.borderSubtle,
            error = ext.error,
            onError = Color.White
        )
    } else {
        lightColorScheme(
            primary = ext.deepPurple,
            onPrimary = Color.White,
            primaryContainer = ext.deepPurple.copy(alpha = 0.12f),
            onPrimaryContainer = ext.deepPurple,
            secondary = ext.cyberCyan,
            onSecondary = Color.White,
            secondaryContainer = ext.cyberCyan.copy(alpha = 0.12f),
            onSecondaryContainer = ext.cyberCyan,
            tertiary = ext.goldenCircuit,
            onTertiary = Color.White,
            background = ext.primaryBg,
            onBackground = ext.softWhite,
            surface = ext.secondaryBg,
            onSurface = ext.softWhite,
            surfaceVariant = ext.cardBgElevated,
            onSurfaceVariant = ext.mutedText,
            outline = ext.borderSubtle,
            error = ext.error,
            onError = Color.White
        )
    }
}

private fun buildTypography(scale: Float): Typography {
    return Typography(
        displaySmall = TextStyle(
            fontFamily = OrbitronFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = (28f * scale).sp,
            lineHeight = (34f * scale).sp,
            letterSpacing = 1.2.sp
        ),
        headlineMedium = TextStyle(
            fontFamily = OrbitronFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = (22f * scale).sp,
            lineHeight = (28f * scale).sp,
            letterSpacing = 0.8.sp
        ),
        headlineSmall = TextStyle(
            fontFamily = OrbitronFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = (18f * scale).sp,
            lineHeight = (24f * scale).sp,
            letterSpacing = 0.5.sp
        ),
        titleLarge = TextStyle(
            fontFamily = PlusJakartaSansFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = (18f * scale).sp,
            lineHeight = (24f * scale).sp
        ),
        titleMedium = TextStyle(
            fontFamily = PlusJakartaSansFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = (15f * scale).sp,
            lineHeight = (20f * scale).sp
        ),
        titleSmall = TextStyle(
            fontFamily = PlusJakartaSansFontFamily,
            fontWeight = FontWeight.Medium,
            fontSize = (13f * scale).sp,
            lineHeight = (18f * scale).sp
        ),
        bodyLarge = TextStyle(
            fontFamily = PlusJakartaSansFontFamily,
            fontWeight = FontWeight.Normal,
            fontSize = (15f * scale).sp,
            lineHeight = (22f * scale).sp
        ),
        bodyMedium = TextStyle(
            fontFamily = PlusJakartaSansFontFamily,
            fontWeight = FontWeight.Normal,
            fontSize = (13.5f * scale).sp,
            lineHeight = (20f * scale).sp
        ),
        bodySmall = TextStyle(
            fontFamily = PlusJakartaSansFontFamily,
            fontWeight = FontWeight.Normal,
            fontSize = (12f * scale).sp,
            lineHeight = (16f * scale).sp
        ),
        labelLarge = TextStyle(
            fontFamily = JetBrainsMonoFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = (13f * scale).sp,
            lineHeight = (18f * scale).sp,
            letterSpacing = 0.4.sp
        ),
        labelMedium = TextStyle(
            fontFamily = JetBrainsMonoFontFamily,
            fontWeight = FontWeight.Medium,
            fontSize = (11.5f * scale).sp,
            lineHeight = (15f * scale).sp,
            letterSpacing = 0.5.sp
        ),
        labelSmall = TextStyle(
            fontFamily = JetBrainsMonoFontFamily,
            fontWeight = FontWeight.Normal,
            fontSize = (10.5f * scale).sp,
            lineHeight = (14f * scale).sp,
            letterSpacing = 0.4.sp
        )
    )
}

val AiInfinityShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun AiInfinityTheme(
    themeMode: AppThemeMode = AppThemeMode.AI_BRAIN,
    fontSizePreference: FontSizePreference = FontSizePreference.STANDARD,
    content: @Composable () -> Unit
) {
    val extendedColors = when (themeMode) {
        AppThemeMode.AI_BRAIN -> AiBrainExtendedColors
        AppThemeMode.CYBER_COMMAND -> CyberCommandExtendedColors
        AppThemeMode.CLEAN_LIGHT -> CleanLightExtendedColors
    }

    CompositionLocalProvider(LocalAiInfinityColors provides extendedColors) {
        MaterialTheme(
            colorScheme = buildColorScheme(extendedColors),
            typography = buildTypography(fontSizePreference.scale),
            shapes = AiInfinityShapes,
            content = content
        )
    }
}
