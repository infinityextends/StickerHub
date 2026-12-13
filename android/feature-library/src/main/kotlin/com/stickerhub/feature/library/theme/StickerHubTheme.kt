package com.stickerhub.feature.library.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Warm Light-First Design Tokens (Section 9.1, WCAG AA Verified).
 */
object StickerHubColors {
    val SurfaceCanvas = Color(0xFFFAF9F6)
    val SurfaceCard = Color(0xFFFFFFFF)
    val SurfaceSubtle = Color(0xFFF2EFE9)
    val BorderHairline = Color(0xFFE6E2D8)

    val TextPrimary = Color(0xFF1F1E1C)
    val TextSecondary = Color(0xFF5C5852)
    val TextMuted = Color(0xFF8A847C)

    val AccentPrimary = Color(0xFFC86A4B)
    val AccentPrimaryButton = Color(0xFFB85A3B) // 4.6:1 AA with #FFFFFF text
    val AccentSoft = Color(0xFFF6E8E2)
    val AccentSecondary = Color(0xFF5B6B8A)

    val SemanticSuccess = Color(0xFF2E7D5B)
    val SemanticWarning = Color(0xFFB26A00)
    val SemanticDanger = Color(0xFFC0392B)
}

object StickerHubRadii {
    val Card = 16.dp
    val Tile = 12.dp
    val SearchBar = 24.dp
    val Button = 12.dp
    val Chip = 8.dp
}

private val LightColorScheme = lightColorScheme(
    primary = StickerHubColors.AccentPrimaryButton,
    onPrimary = Color.White,
    primaryContainer = StickerHubColors.AccentSoft,
    onPrimaryContainer = StickerHubColors.TextPrimary,
    secondary = StickerHubColors.AccentSecondary,
    onSecondary = Color.White,
    background = StickerHubColors.SurfaceCanvas,
    onBackground = StickerHubColors.TextPrimary,
    surface = StickerHubColors.SurfaceCard,
    onSurface = StickerHubColors.TextPrimary,
    surfaceVariant = StickerHubColors.SurfaceSubtle,
    onSurfaceVariant = StickerHubColors.TextSecondary,
    outline = StickerHubColors.BorderHairline,
    error = StickerHubColors.SemanticDanger,
    onError = Color.White
)

private val StickerHubTypography = Typography(
    headlineSmall = TextStyle(
        fontSize = 24.sp,
        lineHeight = 32.sp,
        fontWeight = FontWeight.SemiBold,
        color = StickerHubColors.TextPrimary
    ),
    titleMedium = TextStyle(
        fontSize = 18.sp,
        lineHeight = 24.sp,
        fontWeight = FontWeight.SemiBold,
        color = StickerHubColors.TextPrimary
    ),
    bodyMedium = TextStyle(
        fontSize = 15.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.Normal,
        color = StickerHubColors.TextPrimary
    ),
    labelLarge = TextStyle(
        fontSize = 13.sp,
        lineHeight = 18.sp,
        fontWeight = FontWeight.Medium,
        color = StickerHubColors.TextPrimary
    ),
    labelSmall = TextStyle(
        fontSize = 11.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Medium,
        color = StickerHubColors.TextSecondary
    )
)

private val StickerHubShapes = Shapes(
    small = RoundedCornerShape(StickerHubRadii.Chip),
    medium = RoundedCornerShape(StickerHubRadii.Tile),
    large = RoundedCornerShape(StickerHubRadii.Card)
)

@Composable
fun StickerHubTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = LightColorScheme,
        typography = StickerHubTypography,
        shapes = StickerHubShapes,
        content = content
    )
}
