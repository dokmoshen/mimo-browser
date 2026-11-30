package app.mimo.browser.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFontFamilyResolver
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import app.mimo.browser.preferences.DesignLanguage
import app.mimo.browser.ui.LocalMimoHaptics
import app.mimo.browser.ui.MimoHaptics
import app.mimo.browser.ui.components.LocalBrowserIcons
import app.mimo.browser.ui.components.LocalMimoIcons
import app.mimo.browser.ui.components.SoftBrowserIcons
import app.mimo.browser.ui.components.SoftMimoIcons
import app.mimo.browser.ui.components.TechnicalBrowserIcons
import app.mimo.browser.ui.components.TechnicalMimoIcons

val LocalMimoDark = staticCompositionLocalOf { false }
val LocalMimoDarkProgress = staticCompositionLocalOf { 0f }
val LocalDesignLanguage = staticCompositionLocalOf { DesignLanguage.EXPRESSIVE }
val LocalDesignProgress = staticCompositionLocalOf { 0f }
val LocalMimoTextAlpha = staticCompositionLocalOf { 1f }
val LocalInterfaceBlur = staticCompositionLocalOf { true }

/** The dominant tint of the visible content, used for ambient background light. */
val LocalAmbientTint = staticCompositionLocalOf<Color?> { null }

/** Shared radii: 16 dp for small controls, 24 dp for cards, 32 dp for large panels. */
object MimoRadii {
    val small = 16.dp
    val medium = 24.dp
    val large = 32.dp
}

val MimoShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(MimoRadii.small),
    medium = RoundedCornerShape(MimoRadii.medium),
    large = RoundedCornerShape(MimoRadii.large),
    extraLarge = RoundedCornerShape(36.dp),
)

val NothingShapes = Shapes(
    extraSmall = RoundedCornerShape(2.dp),
    small = RoundedCornerShape(4.dp),
    medium = RoundedCornerShape(6.dp),
    large = RoundedCornerShape(8.dp),
    extraLarge = RoundedCornerShape(12.dp),
)

private fun androidx.compose.material3.ColorScheme.glassSurfaces(): androidx.compose.material3.ColorScheme = copy(
    surface = surface.copy(alpha = 0.72f),
    surfaceContainerLowest = surfaceContainerLowest.copy(alpha = 0.62f),
    surfaceContainerLow = surfaceContainerLow.copy(alpha = 0.70f),
    surfaceContainer = surfaceContainer.copy(alpha = 0.74f),
    surfaceContainerHigh = surfaceContainerHigh.copy(alpha = 0.78f),
    surfaceContainerHighest = surfaceContainerHighest.copy(alpha = 0.82f),
    surfaceVariant = surfaceVariant.copy(alpha = 0.68f),
)

private const val ThemeAnimationMillis = 300

@Composable
private fun animatedColor(target: Color, label: String): Color =
    animateColorAsState(
        targetValue = target,
        animationSpec = tween(ThemeAnimationMillis, easing = FastOutSlowInEasing),
        label = label,
    ).value

@Composable
private fun animatedColorScheme(target: ColorScheme): ColorScheme = target.copy(
    primary = animatedColor(target.primary, "primary"),
    onPrimary = animatedColor(target.onPrimary, "onPrimary"),
    primaryContainer = animatedColor(target.primaryContainer, "primaryContainer"),
    onPrimaryContainer = animatedColor(target.onPrimaryContainer, "onPrimaryContainer"),
    inversePrimary = animatedColor(target.inversePrimary, "inversePrimary"),
    secondary = animatedColor(target.secondary, "secondary"),
    onSecondary = animatedColor(target.onSecondary, "onSecondary"),
    secondaryContainer = animatedColor(target.secondaryContainer, "secondaryContainer"),
    onSecondaryContainer = animatedColor(target.onSecondaryContainer, "onSecondaryContainer"),
    tertiary = animatedColor(target.tertiary, "tertiary"),
    onTertiary = animatedColor(target.onTertiary, "onTertiary"),
    tertiaryContainer = animatedColor(target.tertiaryContainer, "tertiaryContainer"),
    onTertiaryContainer = animatedColor(target.onTertiaryContainer, "onTertiaryContainer"),
    background = animatedColor(target.background, "background"),
    onBackground = animatedColor(target.onBackground, "onBackground"),
    surface = animatedColor(target.surface, "surface"),
    onSurface = animatedColor(target.onSurface, "onSurface"),
    surfaceVariant = animatedColor(target.surfaceVariant, "surfaceVariant"),
    onSurfaceVariant = animatedColor(target.onSurfaceVariant, "onSurfaceVariant"),
    surfaceTint = animatedColor(target.surfaceTint, "surfaceTint"),
    inverseSurface = animatedColor(target.inverseSurface, "inverseSurface"),
    inverseOnSurface = animatedColor(target.inverseOnSurface, "inverseOnSurface"),
    error = animatedColor(target.error, "error"),
    onError = animatedColor(target.onError, "onError"),
    errorContainer = animatedColor(target.errorContainer, "errorContainer"),
    onErrorContainer = animatedColor(target.onErrorContainer, "onErrorContainer"),
    outline = animatedColor(target.outline, "outline"),
    outlineVariant = animatedColor(target.outlineVariant, "outlineVariant"),
    scrim = animatedColor(target.scrim, "scrim"),
    surfaceBright = animatedColor(target.surfaceBright, "surfaceBright"),
    surfaceDim = animatedColor(target.surfaceDim, "surfaceDim"),
    surfaceContainer = animatedColor(target.surfaceContainer, "surfaceContainer"),
    surfaceContainerHigh = animatedColor(target.surfaceContainerHigh, "surfaceContainerHigh"),
    surfaceContainerHighest = animatedColor(target.surfaceContainerHighest, "surfaceContainerHighest"),
    surfaceContainerLow = animatedColor(target.surfaceContainerLow, "surfaceContainerLow"),
    surfaceContainerLowest = animatedColor(target.surfaceContainerLowest, "surfaceContainerLowest"),
    primaryFixed = animatedColor(target.primaryFixed, "primaryFixed"),
    primaryFixedDim = animatedColor(target.primaryFixedDim, "primaryFixedDim"),
    onPrimaryFixed = animatedColor(target.onPrimaryFixed, "onPrimaryFixed"),
    onPrimaryFixedVariant = animatedColor(target.onPrimaryFixedVariant, "onPrimaryFixedVariant"),
    secondaryFixed = animatedColor(target.secondaryFixed, "secondaryFixed"),
    secondaryFixedDim = animatedColor(target.secondaryFixedDim, "secondaryFixedDim"),
    onSecondaryFixed = animatedColor(target.onSecondaryFixed, "onSecondaryFixed"),
    onSecondaryFixedVariant = animatedColor(target.onSecondaryFixedVariant, "onSecondaryFixedVariant"),
    tertiaryFixed = animatedColor(target.tertiaryFixed, "tertiaryFixed"),
    tertiaryFixedDim = animatedColor(target.tertiaryFixedDim, "tertiaryFixedDim"),
    onTertiaryFixed = animatedColor(target.onTertiaryFixed, "onTertiaryFixed"),
    onTertiaryFixedVariant = animatedColor(target.onTertiaryFixedVariant, "onTertiaryFixedVariant"),
)

@Composable
fun MimoTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    hapticsEnabled: Boolean = true,
    designLanguage: DesignLanguage = DesignLanguage.EXPRESSIVE,
    interfaceBlur: Boolean = true,
    animateChanges: Boolean = true,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val hapticFeedback = LocalHapticFeedback.current
    val haptics = remember(hapticFeedback, hapticsEnabled) {
        MimoHaptics(hapticFeedback, hapticsEnabled)
    }

    val view = LocalView.current
    val fontResolver = LocalFontFamilyResolver.current
    LaunchedEffect(fontResolver) {
        listOf(Manrope, Unbounded, Handjet).forEach { family ->
            try {
                fontResolver.preload(family)
            } catch (_: Exception) {
            }
        }
    }
    var appliedDesign by remember { mutableStateOf(designLanguage) }
    val textFade = remember { Animatable(1f) }

    val designProgress = if (animateChanges) {
        val animated by animateFloatAsState(
            targetValue = if (designLanguage == DesignLanguage.NOTHING) 1f else 0f,
            animationSpec = tween(ThemeAnimationMillis, easing = FastOutSlowInEasing),
            label = "designProgress",
        )
        animated
    } else {
        if (designLanguage == DesignLanguage.NOTHING) 1f else 0f
    }

    LaunchedEffect(designLanguage, animateChanges) {
        if (!animateChanges) {
            appliedDesign = designLanguage
            textFade.snapTo(1f)
            return@LaunchedEffect
        }
        if (designLanguage == appliedDesign && textFade.value >= 1f) {
            return@LaunchedEffect
        }
        textFade.animateTo(
            targetValue = 0f,
            animationSpec = tween(100, easing = FastOutSlowInEasing),
        )
        appliedDesign = designLanguage
        textFade.animateTo(
            targetValue = 1f,
            animationSpec = tween(180, easing = FastOutSlowInEasing),
        )
    }

    val darkProgress = if (animateChanges) {
        val animated by animateFloatAsState(
            targetValue = if (darkTheme) 1f else 0f,
            animationSpec = tween(ThemeAnimationMillis, easing = FastOutSlowInEasing),
            label = "darkProgress",
        )
        animated
    } else {
        if (darkTheme) 1f else 0f
    }
    val targetScheme = when {
        designLanguage == DesignLanguage.NOTHING ->
            if (darkTheme) NothingDarkColorScheme else NothingLightColorScheme
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        darkTheme -> MimoDarkColorScheme
        else -> MimoLightColorScheme
    }
    val baseScheme = if (interfaceBlur) targetScheme.glassSurfaces() else targetScheme
    val animatedScheme = if (animateChanges) animatedColorScheme(baseScheme) else baseScheme
    val foregroundAlpha = textFade.value
    fun foreground(color: Color): Color =
        color.copy(alpha = color.alpha * foregroundAlpha)
    val colorScheme = animatedScheme.copy(
        onPrimary = foreground(animatedScheme.onPrimary),
        onPrimaryContainer = foreground(animatedScheme.onPrimaryContainer),
        onSecondary = foreground(animatedScheme.onSecondary),
        onSecondaryContainer = foreground(animatedScheme.onSecondaryContainer),
        onTertiary = foreground(animatedScheme.onTertiary),
        onTertiaryContainer = foreground(animatedScheme.onTertiaryContainer),
        onBackground = foreground(animatedScheme.onBackground),
        onSurface = foreground(animatedScheme.onSurface),
        onSurfaceVariant = foreground(animatedScheme.onSurfaceVariant),
        inverseOnSurface = foreground(animatedScheme.inverseOnSurface),
        onError = foreground(animatedScheme.onError),
        onErrorContainer = foreground(animatedScheme.onErrorContainer),
        onPrimaryFixed = foreground(animatedScheme.onPrimaryFixed),
        onPrimaryFixedVariant = foreground(animatedScheme.onPrimaryFixedVariant),
        onSecondaryFixed = foreground(animatedScheme.onSecondaryFixed),
        onSecondaryFixedVariant = foreground(animatedScheme.onSecondaryFixedVariant),
        onTertiaryFixed = foreground(animatedScheme.onTertiaryFixed),
        onTertiaryFixedVariant = foreground(animatedScheme.onTertiaryFixedVariant),
    )
    val typography = if (appliedDesign == DesignLanguage.NOTHING) NothingTypography else MimoTypography
    val shapes = if (appliedDesign == DesignLanguage.NOTHING) NothingShapes else MimoShapes
    val motion = if (appliedDesign == DesignLanguage.NOTHING) {
        MotionScheme.standard()
    } else {
        MotionScheme.expressive()
    }
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).apply {
                val lightSystemBars = colorScheme.background.luminance() > 0.5f
                isAppearanceLightStatusBars = lightSystemBars
                isAppearanceLightNavigationBars = lightSystemBars
            }
        }
    }
    CompositionLocalProvider(
        LocalMimoDark provides darkTheme,
        LocalMimoDarkProgress provides darkProgress,
        LocalDesignProgress provides designProgress,
        LocalMimoTextAlpha provides textFade.value,
        LocalMimoHaptics provides haptics,
        LocalDesignLanguage provides designLanguage,
        LocalInterfaceBlur provides interfaceBlur,
        LocalMimoIcons provides if (appliedDesign == DesignLanguage.NOTHING) {
            TechnicalMimoIcons
        } else {
            SoftMimoIcons
        },
        LocalBrowserIcons provides if (appliedDesign == DesignLanguage.NOTHING) {
            TechnicalBrowserIcons
        } else {
            SoftBrowserIcons
        },
    ) {
        MaterialExpressiveTheme(
            colorScheme = colorScheme,
            motionScheme = motion,
            shapes = shapes,
            typography = typography,
        ) {
            CompositionLocalProvider(
                LocalContentColor provides colorScheme.onBackground,
                LocalTextStyle provides typography.bodyLarge,
                content = content,
            )
        }
    }
}
