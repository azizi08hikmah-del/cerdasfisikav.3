package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

// Editorial Study Studio Palette - Light (10% reduced brightness for comfortable viewing)
val DeepTealPrimary = Color(0xFF13455E)
val DeepTealContainer = Color(0xFFBDD1DC)
val OnDeepTealContainer = Color(0xFF072536)

val TerracottaSecondary = Color(0xFFC9603B)
val TerracottaContainer = Color(0xFFE6C5BB)
val OnTerracottaContainer = Color(0xFF4A1806)

val EmeraldSageTertiary = Color(0xFF1C7E66)
val EmeraldContainer = Color(0xFFBADAD0)
val OnEmeraldContainer = Color(0xFF04382B)

val WarmIvoryBackground = Color(0xFFE1DED7)
val CrispPaperSurface = Color(0xFFE8E6E1)
val WarmSandSurfaceVariant = Color(0xFFD7D1C6)
val SoftOutline = Color(0xFFC4BBB0)
val InkDark = Color(0xFF1A2229)
val InkMuted = Color(0xFF525D68)

// Semantic Study Status Colors (Light - 10% dimmed)
val MarigoldAmber = Color(0xFFE09F3E)
val MarigoldSoft = Color(0xFFE6D9C1)
val OnMarigoldSoft = Color(0xFF4A2E00)

val SuccessGreen = Color(0xFF197D52)
val SuccessGreenContainer = Color(0xFFC2DDCF)
val OnSuccessGreenContainer = Color(0xFF073A23)

val ErrorCrimson = Color(0xFFB5121E)
val ErrorCrimsonContainer = Color(0xFFE6C4C3)
val OnErrorCrimsonContainer = Color(0xFF4D050B)

// Editorial Study Studio Palette - Dark
val DarkSlateBackground = Color(0xFF0F1A22)
val DarkNavySurface = Color(0xFF172631)
val DarkSurfaceVariant = Color(0xFF223442)
val DarkTealPrimary = Color(0xFF7EC4CF)
val DarkTealContainer = Color(0xFF174559)
val DarkTerracotta = Color(0xFFF49774)
val DarkTerracottaContainer = Color(0xFF5C2612)
val DarkEmerald = Color(0xFF66D1B5)
val DarkEmeraldContainer = Color(0xFF0E493A)
val InkLight = Color(0xFFF2EFE9)
val InkLightMuted = Color(0xFFAEB9C4)
val DarkOutline = Color(0xFF334756)

// Semantic Study Status Colors (Dark)
val DarkMarigoldContainer = Color(0xFF4E370A)
val OnDarkMarigoldContainer = Color(0xFFFFE1A6)

val DarkSuccessAccent = Color(0xFF5EE0A4)
val DarkSuccessContainer = Color(0xFF11442D)
val OnDarkSuccessContainer = Color(0xFFC2F7DE)

val DarkErrorAccent = Color(0xFFFF8A92)
val DarkErrorContainer = Color(0xFF5C171E)
val OnDarkErrorContainer = Color(0xFFFFD8DB)

@Immutable
data class StudySemanticColors(
    val marigoldContainer: Color,
    val onMarigoldContainer: Color,
    val marigoldAccent: Color,
    val successContainer: Color,
    val onSuccessContainer: Color,
    val successAccent: Color,
    val errorContainer: Color,
    val onErrorContainer: Color,
    val errorAccent: Color,
    val heroStart: Color,
    val heroEnd: Color,
    val onHero: Color,
)

val LightStudySemanticColors = StudySemanticColors(
    marigoldContainer = MarigoldSoft,
    onMarigoldContainer = OnMarigoldSoft,
    marigoldAccent = Color(0xFFB37414),
    successContainer = SuccessGreenContainer,
    onSuccessContainer = OnSuccessGreenContainer,
    successAccent = SuccessGreen,
    errorContainer = ErrorCrimsonContainer,
    onErrorContainer = OnErrorCrimsonContainer,
    errorAccent = ErrorCrimson,
    heroStart = DeepTealPrimary,
    heroEnd = EmeraldSageTertiary,
    onHero = Color.White,
)

val DarkStudySemanticColors = StudySemanticColors(
    marigoldContainer = DarkMarigoldContainer,
    onMarigoldContainer = OnDarkMarigoldContainer,
    marigoldAccent = MarigoldAmber,
    successContainer = DarkSuccessContainer,
    onSuccessContainer = OnDarkSuccessContainer,
    successAccent = DarkSuccessAccent,
    errorContainer = DarkErrorContainer,
    onErrorContainer = OnDarkErrorContainer,
    errorAccent = DarkErrorAccent,
    heroStart = Color(0xFF0E3B52),
    heroEnd = Color(0xFF13604E),
    onHero = Color(0xFFF5FAFC),
)
