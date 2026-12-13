package com.kexora.soniclet.ui.theme

import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.core.graphics.ColorUtils

private object NoIndicationNodeFactory : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode {
        return object : Modifier.Node() {}
    }
    override fun hashCode(): Int = -1
    override fun equals(other: Any?): Boolean = other === this
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SonicletTheme(
    darkTheme: Boolean = true,
    dynamicColor: Boolean = false,
    accentColor: Long = 0xFF00E676,
    backgroundMode: String = "DYNAMIC",
    solidBgColor: Long = 0xFF060807L,
    solidBgOpacity: Float = 1.0f,
    fontStyle: String = "STANDARD",
    cornerRadiusScale: Float = 0.5f,
    backgroundMetrics: BackgroundMetrics? = null,
    content: @Composable () -> Unit,
) {
    val rawAccent = Color(accentColor)

    val isEffectiveDark = when (backgroundMode) {
        "WHITE" -> false
        "AMOLED" -> true
        else -> darkTheme
    }

    val effectiveMetrics = backgroundMetrics ?: if (isEffectiveDark) {
        BackgroundMetrics.DEFAULT_DARK
    } else {
        BackgroundMetrics.DEFAULT_LIGHT
    }

    // Perceptual Luminance Accent Safety Guard (ColorUtils.calculateLuminance):
    // - Dark Mode: lifts dark/monochrome accents (lum < 0.40) to HSL lightness >= 0.64f (or #E8ECEA on monochrome).
    // - Light Mode: darkens bright/pale accents (lum > 0.34) to HSL lightness <= 0.42f for >= 4.5:1 text/pill contrast.
    val resolvedPrimary = ensureThemeAccentContrast(rawAccent, isDark = isEffectiveDark)
    val resolvedPrimaryLum = ColorUtils.calculateLuminance(resolvedPrimary.toArgb())
    val onPrimaryColor = if (isEffectiveDark) {
        if (resolvedPrimaryLum > 0.45) ContrastDarkInk else Color.White
    } else {
        if (resolvedPrimaryLum > 0.48) ContrastLightModeInk else Color.White
    }

    val colorScheme = if (isEffectiveDark) {
        darkColorScheme(
            primary = resolvedPrimary,
            onPrimary = onPrimaryColor,
            primaryContainer = resolvedPrimary.copy(alpha = 0.20f),
            onPrimaryContainer = DarkOnSurface,
            secondary = resolvedPrimary,
            onSecondary = onPrimaryColor,
            secondaryContainer = DarkSurfaceContainerHigh,
            onSecondaryContainer = DarkOnSurface,
            background = DarkBackground,
            onBackground = DarkOnBackground,
            surface = DarkSurface,
            onSurface = DarkOnSurface,
            surfaceVariant = DarkSurfaceContainerHigh,
            onSurfaceVariant = DarkOnSurfaceVariant,
            surfaceContainerLowest = DarkSurfaceContainerLowest,
            surfaceContainerLow = DarkSurfaceContainerLow,
            surfaceContainer = DarkSurfaceContainer,
            surfaceContainerHigh = DarkSurfaceContainerHigh,
            surfaceContainerHighest = DarkSurfaceContainerHighest,
            outline = DarkOutline,
            outlineVariant = DarkOutlineVariant
        )
    } else {
        lightColorScheme(
            primary = resolvedPrimary,
            onPrimary = onPrimaryColor,
            primaryContainer = resolvedPrimary.copy(alpha = 0.14f),
            onPrimaryContainer = LightOnSurface,
            secondary = resolvedPrimary,
            onSecondary = onPrimaryColor,
            secondaryContainer = LightSurfaceContainerHigh,
            onSecondaryContainer = LightOnSurface,
            background = LightBackground,
            onBackground = LightOnBackground,
            surface = LightSurface,
            onSurface = LightOnSurface,
            surfaceVariant = LightSurfaceContainerHigh,
            onSurfaceVariant = LightOnSurfaceVariant,
            surfaceContainerLowest = LightSurfaceContainerLowest,
            surfaceContainerLow = LightSurfaceContainerLow,
            surfaceContainer = LightSurfaceContainer,
            surfaceContainerHigh = LightSurfaceContainerHigh,
            surfaceContainerHighest = LightSurfaceContainerHighest,
            outline = LightOutline,
            outlineVariant = LightOutlineVariant
        )
    }

    val currentDensity = LocalDensity.current
    val clampedFontScale = currentDensity.fontScale.coerceIn(0.90f, 1.10f)
    val customDensity = Density(
        density = currentDensity.density,
        fontScale = clampedFontScale
    )

    CompositionLocalProvider(
        LocalDensity provides customDensity,
        LocalIndication provides NoIndicationNodeFactory,
        LocalRippleConfiguration provides null,
        LocalContentColor provides colorScheme.onSurface,
        LocalBackgroundMetrics provides effectiveMetrics
    ) {
        val cornerSizeSmall = (8 + (cornerRadiusScale * 8)).dp
        val cornerSizeMedium = (12 + (cornerRadiusScale * 12)).dp
        val cornerSizeLarge = (16 + (cornerRadiusScale * 16)).dp
        val dynamicShapes = Shapes(
            small = RoundedCornerShape(cornerSizeSmall),
            medium = RoundedCornerShape(cornerSizeMedium),
            large = RoundedCornerShape(cornerSizeLarge)
        )
        MaterialTheme(
            colorScheme = colorScheme,
            typography = getDynamicTypography(fontStyle),
            shapes = dynamicShapes,
            content = content
        )
    }
}

/**
 * Perceptual Luminance Accent Safety Guard across both OLED Dark Mode and Crisp Light Mode.
 * - Dark Mode: whenever luminance < 0.40 (dark maroon, brown, navy, grey, monochrome), lifts HSL
 *   lightness >= 0.64f (boosting saturation slightly if chromatic, or #E8ECEA on monochrome covers)
 *   so active icons, titles, sliders, and pills ALWAYS pop crisply on #060807.
 * - Light Mode: whenever luminance > 0.34 (Yellow, Cyan, Pastel Pink, Light Green, White),
 *   darkens HSL lightness <= 0.42f so primary text on #F7F8FA and white onPrimary labels stay sharp.
 */
fun ensureThemeAccentContrast(
    color: Color,
    isDark: Boolean,
    fallbackAccent: Color = DarkMonochromeAccentFallback
): Color {
    val rawArgb = color.toArgb()
    val lum = ColorUtils.calculateLuminance(rawArgb)
    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(rawArgb, hsl)
    val saturation = hsl[1]

    return if (isDark) {
        if (lum < 0.40) {
            if (saturation < 0.14f) {
                // Monochrome / grey / near-black cover -> crisp #E8ECEA
                fallbackAccent
            } else {
                hsl[1] = (saturation * 1.12f).coerceIn(0.56f, 0.96f)
                hsl[2] = hsl[2].coerceAtLeast(0.64f).coerceAtMost(0.80f)
                var candidate = ColorUtils.HSLToColor(hsl)
                var blend = 0.16f
                while (blend <= 0.72f && ColorUtils.calculateLuminance(candidate) < 0.40) {
                    candidate = ColorUtils.blendARGB(candidate, android.graphics.Color.WHITE, blend)
                    blend += 0.14f
                }
                Color(candidate)
            }
        } else {
            color
        }
    } else {
        if (lum > 0.34) {
            if (saturation < 0.10f) {
                // Pure white / pale grey accent in Light Mode -> crisp ink slate
                Color(0xFF1E242B)
            } else {
                hsl[1] = saturation.coerceIn(0.70f, 1.0f)
                hsl[2] = minOf(hsl[2], 0.42f).coerceAtLeast(0.28f)
                var candidate = ColorUtils.HSLToColor(hsl)
                while (hsl[2] > 0.24f && ColorUtils.calculateLuminance(candidate) > 0.34) {
                    hsl[2] -= 0.03f
                    candidate = ColorUtils.HSLToColor(hsl)
                }
                Color(candidate)
            }
        } else {
            color
        }
    }
}

/**
 * Guaranteed High-Contrast Palette Guard for immersive dark players (Now Playing & Drive Mode).
 * Guarantees perceptual luminance >= 0.48 (or crisp Color.White on dark/monochrome covers) so
 * active highlights, seekbars, and primary Play/Pause buttons with #0A0C0B icons NEVER dim out.
 */
fun computeSafeNowPlayingAccent(
    rawColor: Color,
    fallbackAccent: Color = Color.White
): Color {
    val rawArgb = rawColor.toArgb()
    val rawLum = ColorUtils.calculateLuminance(rawArgb)
    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(rawArgb, hsl)
    val saturation = hsl[1]

    // Pure monochrome / grey / pitch-black artwork -> crisp pure white
    if (saturation < 0.14f) {
        return if (rawLum >= 0.80) rawColor else fallbackAccent
    }

    if (rawLum >= 0.48) {
        return rawColor
    }

    // Lift chromatic HSL lightness while keeping hue vibrant
    val liftedHsl = floatArrayOf(
        hsl[0],
        (saturation * 1.10f).coerceIn(0.50f, 0.94f),
        hsl[2].coerceAtLeast(0.70f)
    )
    var candidateArgb = ColorUtils.HSLToColor(liftedHsl)
    if (ColorUtils.calculateLuminance(candidateArgb) >= 0.48) {
        return Color(candidateArgb)
    }

    // For naturally lower-luminance hues (deep blue, indigo, red), blend smoothly toward white
    var blendRatio = 0.18f
    while (blendRatio <= 0.88f && ColorUtils.calculateLuminance(candidateArgb) < 0.48) {
        candidateArgb = ColorUtils.blendARGB(candidateArgb, android.graphics.Color.WHITE, blendRatio)
        blendRatio += 0.14f
    }

    return if (ColorUtils.calculateLuminance(candidateArgb) >= 0.48) {
        Color(candidateArgb)
    } else {
        fallbackAccent
    }
}

fun getDynamicTypography(fontStyle: String): androidx.compose.material3.Typography {
    val default = Typography
    val fontFamily = when (fontStyle) {
        "ROUNDED" -> androidx.compose.ui.text.font.FontFamily.SansSerif
        "MONOSPACE" -> androidx.compose.ui.text.font.FontFamily.Monospace
        else -> androidx.compose.ui.text.font.FontFamily.Default
    }
    return androidx.compose.material3.Typography(
        displayLarge = default.displayLarge.copy(fontFamily = fontFamily),
        displayMedium = default.displayMedium.copy(fontFamily = fontFamily),
        displaySmall = default.displaySmall.copy(fontFamily = fontFamily),
        headlineLarge = default.headlineLarge.copy(fontFamily = fontFamily),
        headlineMedium = default.headlineMedium.copy(fontFamily = fontFamily),
        headlineSmall = default.headlineSmall.copy(fontFamily = fontFamily),
        titleLarge = default.titleLarge.copy(fontFamily = fontFamily),
        titleMedium = default.titleMedium.copy(fontFamily = fontFamily),
        titleSmall = default.titleSmall.copy(fontFamily = fontFamily),
        bodyLarge = default.bodyLarge.copy(fontFamily = fontFamily),
        bodyMedium = default.bodyMedium.copy(fontFamily = fontFamily),
        bodySmall = default.bodySmall.copy(fontFamily = fontFamily),
        labelLarge = default.labelLarge.copy(fontFamily = fontFamily),
        labelMedium = default.labelMedium.copy(fontFamily = fontFamily),
        labelSmall = default.labelSmall.copy(fontFamily = fontFamily)
    )
}
