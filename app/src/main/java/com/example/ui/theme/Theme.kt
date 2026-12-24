package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class CivicSemanticColors(
    val verifiedInk: Color,
    val verifiedSurface: Color,
    val databaseInk: Color,
    val databaseSurface: Color,
    val communityInk: Color,
    val communitySurface: Color,
    val alertInk: Color,
    val alertSurface: Color,
    val docketCobalt: Color,
    val docketCobaltSurface: Color,
    val hairline: Color,
    val bannerBackground: Color,
    val bannerInk: Color,
)

private val LightSemanticColors = CivicSemanticColors(
    verifiedInk = VerifiedEmerald,
    verifiedSurface = VerifiedEmeraldSoft,
    databaseInk = DatabaseIndigo,
    databaseSurface = DatabaseIndigoSoft,
    communityInk = CommunityAmber,
    communitySurface = CommunityAmberSoft,
    alertInk = AlertCrimson,
    alertSurface = AlertCrimsonSoft,
    docketCobalt = DocketCobalt,
    docketCobaltSurface = DocketCobaltSoft,
    hairline = HairlineBorder,
    bannerBackground = InkNavy,
    bannerInk = Color(0xFFF7F5F0),
)

private val DarkSemanticColors = CivicSemanticColors(
    verifiedInk = DarkVerified,
    verifiedSurface = DarkVerifiedSoft,
    databaseInk = DarkIndigo,
    databaseSurface = DarkIndigoSoft,
    communityInk = DarkAmber,
    communitySurface = DarkAmberSoft,
    alertInk = DarkCrimson,
    alertSurface = DarkCrimsonSoft,
    docketCobalt = DarkPrimary,
    docketCobaltSurface = DarkPrimaryContainer,
    hairline = DarkBorder,
    bannerBackground = InkNavyDeep,
    bannerInk = Color(0xFFF7F5F0),
)

val LocalCivicColors = staticCompositionLocalOf { LightSemanticColors }

private val CivicLightColorScheme = lightColorScheme(
    primary = InkNavy,
    onPrimary = Color.White,
    primaryContainer = DocketCobaltSoft,
    onPrimaryContainer = InkNavy,
    secondary = DocketCobalt,
    onSecondary = Color.White,
    secondaryContainer = ArchivalPaperMuted,
    onSecondaryContainer = InkNavy,
    tertiary = CommunityAmber,
    onTertiary = Color.White,
    tertiaryContainer = CommunityAmberSoft,
    onTertiaryContainer = Color(0xFF451A03),
    error = AlertCrimson,
    onError = Color.White,
    errorContainer = AlertCrimsonSoft,
    onErrorContainer = Color(0xFF7F1D1D),
    background = ArchivalPaper,
    onBackground = SlateInk,
    surface = CrispSurface,
    onSurface = SlateInk,
    surfaceVariant = ArchivalPaperMuted,
    onSurfaceVariant = SlateMuted,
    outline = HairlineBorder,
    outlineVariant = Color(0xFFE5E7EB),
)

private val CivicDarkColorScheme = darkColorScheme(
    primary = DarkPrimary,
    onPrimary = InkNavyDeep,
    primaryContainer = DarkPrimaryContainer,
    onPrimaryContainer = DarkBoneText,
    secondary = DarkIndigo,
    onSecondary = InkNavyDeep,
    secondaryContainer = DarkSurfaceElevated,
    onSecondaryContainer = DarkBoneText,
    tertiary = DarkAmber,
    onTertiary = InkNavyDeep,
    tertiaryContainer = DarkAmberSoft,
    onTertiaryContainer = DarkAmber,
    error = DarkCrimson,
    onError = InkNavyDeep,
    errorContainer = DarkCrimsonSoft,
    onErrorContainer = DarkCrimson,
    background = DarkCanvas,
    onBackground = DarkBoneText,
    surface = DarkSurface,
    onSurface = DarkBoneText,
    surfaceVariant = DarkSurfaceElevated,
    onSurfaceVariant = DarkMutedText,
    outline = DarkBorder,
    outlineVariant = Color(0xFF213044),
)

@Composable
fun CivicDocketTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) CivicDarkColorScheme else CivicLightColorScheme
    val semanticColors = if (darkTheme) DarkSemanticColors else LightSemanticColors

    CompositionLocalProvider(LocalCivicColors provides semanticColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            content = content,
        )
    }
}
