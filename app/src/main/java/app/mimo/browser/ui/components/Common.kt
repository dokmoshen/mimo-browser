package app.mimo.browser.ui.components

import android.animation.ValueAnimator
import android.graphics.Bitmap
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import app.mimo.browser.preferences.DesignLanguage
import app.mimo.browser.ui.LocalMimoHaptics
import app.mimo.browser.ui.theme.LocalAmbientTint
import app.mimo.browser.ui.theme.LocalDesignLanguage
import app.mimo.browser.ui.theme.LocalDesignProgress
import app.mimo.browser.ui.theme.LocalInterfaceBlur
import app.mimo.browser.ui.theme.LocalMimoDark
import app.mimo.browser.ui.theme.LocalMimoDarkProgress
import app.mimo.browser.ui.theme.LocalMimoTextAlpha
import app.mimo.browser.ui.theme.Unbounded
import app.mimo.browser.web.UrlKit

@Composable
fun backdropTopColor(): Color = animateColorAsState(
    targetValue = if (LocalMimoDark.current) Color(0xFF1B1712) else Color(0xFFFDF8F0),
    animationSpec = tween(420, easing = FastOutSlowInEasing),
    label = "backdropTop",
).value

@Composable
fun backdropBottomColor(): Color = animateColorAsState(
    targetValue = if (LocalMimoDark.current) Color(0xFF100D0A) else Color(0xFFF4EEE3),
    animationSpec = tween(420, easing = FastOutSlowInEasing),
    label = "backdropBottom",
).value

@Composable
fun MimoBackdrop(
    modifier: Modifier = Modifier,
    parallax: () -> Offset = { Offset.Zero },
    content: @Composable BoxScope.() -> Unit,
) {
    val darkProgress = LocalMimoDarkProgress.current
    val designProgress = LocalDesignProgress.current
    val isDarkBackdrop = LocalMimoDark.current
    val scheme = MaterialTheme.colorScheme
    val blur = LocalInterfaceBlur.current
    val ambient = LocalAmbientTint.current
    val ambientLight = ambient?.luminance() ?: 0.5f
    fun mix(light: Float, dark: Float) = light + (dark - light) * darkProgress
    val top = lerp(backdropTopColor(), scheme.background, designProgress)
    val bottom = lerp(backdropBottomColor(), scheme.background, designProgress)
    val glowPrimary = scheme.primary.copy(alpha = mix(0.10f, 0.16f))
    val glowSecondary = scheme.secondary.copy(alpha = mix(0.08f, 0.12f))
    val glowTertiary = scheme.tertiary.copy(alpha = mix(0.07f, 0.12f))
    val dotColor = (if (LocalMimoDark.current) Color.White else Color.Black).copy(
        alpha = mix(
            0.055f + 0.040f * (1f - ambientLight),
            0.085f + 0.035f * ambientLight,
        ),
    )
    Box(modifier = modifier.fillMaxSize()) {
        Canvas(Modifier.fillMaxSize()) {
            drawRect(Brush.verticalGradient(listOf(top, bottom)))
        }
        Canvas(
            Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = designProgress },
        ) {
            val shift = parallax()
            val step = 26.dp.toPx()
            var x = step / 2f
            while (x < size.width) {
                var y = step / 2f
                while (y < size.height) {
                    drawCircle(
                        dotColor,
                        radius = 1.1.dp.toPx(),
                        center = Offset(x + shift.x, y + shift.y),
                    )
                    y += step
                }
                x += step
            }
        }
        Canvas(
            Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = 1f - designProgress },
        ) {
            val shift = parallax()
            val primaryCenter = Offset(size.width * 0.08f, size.height * 0.04f) + shift
            val secondaryCenter = Offset(size.width * 0.96f, size.height * 0.18f) + shift
            val tertiaryCenter = Offset(size.width * 0.16f, size.height * 0.92f) + shift
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(glowPrimary, Color.Transparent),
                    center = primaryCenter,
                    radius = size.width * 0.95f,
                ),
                radius = size.width * 0.95f,
                center = primaryCenter,
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(glowSecondary, Color.Transparent),
                    center = secondaryCenter,
                    radius = size.width * 0.75f,
                ),
                radius = size.width * 0.75f,
                center = secondaryCenter,
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(glowTertiary, Color.Transparent),
                    center = tertiaryCenter,
                    radius = size.width * 0.85f,
                ),
                radius = size.width * 0.85f,
                center = tertiaryCenter,
            )
        }
        if (blur) {
            Canvas(
                Modifier
                    .fillMaxSize()
                    .blur(42.dp),
            ) {
                val radius = size.width * 0.9f
                val shift = parallax()
                val primaryGlow = Offset(size.width * 0.12f, size.height * 0.12f) + shift
                val secondaryGlow = Offset(size.width * 0.92f, size.height * 0.78f) + shift
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            scheme.primary.copy(alpha = mix(0.14f, 0.22f)),
                            Color.Transparent,
                        ),
                        center = primaryGlow,
                        radius = radius,
                    ),
                    radius = radius,
                    center = primaryGlow,
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            scheme.secondary.copy(alpha = mix(0.10f, 0.16f)),
                            Color.Transparent,
                        ),
                        center = secondaryGlow,
                        radius = radius,
                    ),
                    radius = radius,
                    center = secondaryGlow,
                )
            }
        }
        PaperGrain(
            Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = 1f - designProgress },
        )
        Canvas(Modifier.fillMaxSize()) {
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = if (isDarkBackdrop) 0.035f else 0.10f),
                        Color.Transparent,
                    ),
                    endY = size.height * 0.30f,
                ),
            )
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.Transparent,
                        Color.Black.copy(alpha = if (isDarkBackdrop) 0.18f else 0.05f),
                    ),
                    center = Offset(size.width / 2f, size.height * 0.45f),
                    radius = size.maxDimension * 0.82f,
                ),
            )
        }
        content()
    }
}

@Composable
fun MimoLogo(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.onPrimaryContainer,
    accent: Color = MaterialTheme.colorScheme.secondary,
) {
    Canvas(modifier) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val stroke = size.minDimension * 0.09f
        val long = size.minDimension * 0.34f
        val diagonal = size.minDimension * 0.24f
        drawLine(color, Offset(center.x, center.y - long), Offset(center.x, center.y + long), stroke, StrokeCap.Round)
        drawLine(color, Offset(center.x - long, center.y), Offset(center.x + long, center.y), stroke, StrokeCap.Round)
        drawLine(
            color,
            Offset(center.x - diagonal, center.y - diagonal),
            Offset(center.x + diagonal, center.y + diagonal),
            stroke,
            StrokeCap.Round,
        )
        drawLine(
            color,
            Offset(center.x + diagonal, center.y - diagonal),
            Offset(center.x - diagonal, center.y + diagonal),
            stroke,
            StrokeCap.Round,
        )
        drawCircle(accent, radius = size.minDimension * 0.105f, center = center)
    }
}

@Composable
fun AnimatedMimoMark(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    accent: Color = MaterialTheme.colorScheme.secondary,
    animate: Boolean = true,
    breatheEnabled: Boolean = true,
) {
    val draw = remember { Animatable(if (animate) 0f else 1f) }
    LaunchedEffect(animate) {
        if (animate) {
            draw.snapTo(0f)
            draw.animateTo(1f, tween(760, easing = FastOutSlowInEasing))
        } else {
            draw.snapTo(1f)
        }
    }
    val breathe = if (breatheEnabled) {
        val transition = rememberInfiniteTransition(label = "mimoBreathe")
        val value by transition.animateFloat(
            initialValue = 1f,
            targetValue = 1.035f,
            animationSpec = infiniteRepeatable(
                animation = tween(2600, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "mimoBreatheScale",
        )
        value
    } else {
        1f
    }
    Canvas(
        modifier.graphicsLayer {
            scaleX = breathe
            scaleY = breathe
        },
    ) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val stroke = size.minDimension * 0.09f
        val long = size.minDimension * 0.34f
        val diagonal = size.minDimension * 0.24f
        val progress = draw.value

        fun strokeLine(from: Offset, to: Offset, start: Float) {
            val local = ((progress - start) / 0.55f).coerceIn(0f, 1f)
            if (local <= 0f) return
            drawLine(
                color = color,
                start = from,
                end = from + (to - from) * local,
                strokeWidth = stroke,
                cap = StrokeCap.Round,
            )
        }

        strokeLine(Offset(center.x, center.y - long), Offset(center.x, center.y + long), 0f)
        strokeLine(Offset(center.x - long, center.y), Offset(center.x + long, center.y), 0.12f)
        strokeLine(
            Offset(center.x - diagonal, center.y - diagonal),
            Offset(center.x + diagonal, center.y + diagonal),
            0.24f,
        )
        strokeLine(
            Offset(center.x + diagonal, center.y - diagonal),
            Offset(center.x - diagonal, center.y + diagonal),
            0.36f,
        )
        val dotProgress = ((progress - 0.62f) / 0.38f).coerceIn(0f, 1f)
        if (dotProgress > 0f) {
            drawCircle(
                accent,
                radius = size.minDimension * 0.105f * dotProgress,
                center = center,
            )
        }
    }
}

@Composable
fun Modifier.paperRim(
    color: Color = if (LocalMimoDark.current) {
        Color.White.copy(alpha = 0.10f)
    } else {
        Color.White.copy(alpha = 0.5f)
    },
): Modifier = drawWithContent {
    drawContent()
    val inset = 14.dp.toPx()
    drawLine(
        brush = Brush.horizontalGradient(
            colors = listOf(Color.Transparent, color, color, Color.Transparent),
            startX = inset,
            endX = size.width - inset,
        ),
        start = Offset(inset, 0.6.dp.toPx()),
        end = Offset(size.width - inset, 0.6.dp.toPx()),
        strokeWidth = 1.dp.toPx(),
    )
}

@Composable
fun MimoSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val haptics = LocalMimoHaptics.current
    val thumb by animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = spring(
            dampingRatio = 0.5f,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "mimoSwitchThumb",
    )
    val track by animateColorAsState(
        targetValue = if (checked) MaterialTheme.colorScheme.primary
        else MaterialTheme.colorScheme.surfaceContainerHighest,
        animationSpec = tween(220, easing = FastOutSlowInEasing),
        label = "mimoSwitchTrack",
    )
    val border by animateColorAsState(
        targetValue = if (checked) MaterialTheme.colorScheme.primary
        else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
        animationSpec = tween(220, easing = FastOutSlowInEasing),
        label = "mimoSwitchBorder",
    )
    val thumbColor = if (checked) {
        MaterialTheme.colorScheme.onPrimary
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    Surface(
        modifier = modifier
            .size(width = 46.dp, height = 28.dp)
            .alpha(if (enabled) 1f else 0.45f)
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Switch,
                onValueChange = {
                    haptics.toggle(checked)
                    onCheckedChange(it)
                },
            ),
        shape = CircleShape,
        color = track,
        border = BorderStroke(1.dp, border),
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val inset = 3.dp.toPx()
            val radius = (size.height - inset * 2f) / 2f
            val travel = size.width - inset * 2f - radius * 2f
            drawCircle(
                color = thumbColor,
                radius = radius,
                center = Offset(
                    x = inset + radius + travel * thumb,
                    y = size.height / 2f,
                ),
            )
        }
    }
}

@Composable
fun Modifier.pressScale(
    interactionSource: InteractionSource,
    pressedScale: Float = 0.97f,
): Modifier {
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "pressScale",
    )
    return graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/**
 * A one-shot entrance used for staggered paper-like reveals. It only changes
 * graphics (alpha, offset, scale, tilt), so lists never reflow while it runs.
 */
@Composable
fun Modifier.staggeredReveal(
    index: Int,
    baseDelayMs: Int = 0,
    stepMs: Int = 35,
    offsetY: Dp = 16.dp,
    initialScale: Float = 0.985f,
    startRotation: Float = 0f,
    maxStaggerIndex: Int = 8,
): Modifier {
    val progress = remember { Animatable(0f) }
    val animatorsEnabled = remember { ValueAnimator.areAnimatorsEnabled() }
    LaunchedEffect(Unit) {
        if (!animatorsEnabled) {
            progress.snapTo(1f)
            return@LaunchedEffect
        }
        delay((baseDelayMs + index.coerceAtMost(maxStaggerIndex) * stepMs).toLong())
        progress.animateTo(
            targetValue = 1f,
            animationSpec = spring(
                dampingRatio = 0.78f,
                stiffness = Spring.StiffnessMediumLow,
            ),
        )
    }
    return graphicsLayer {
        val value = progress.value
        alpha = value.coerceIn(0f, 1f)
        translationY = (1f - value) * offsetY.toPx()
        val scale = initialScale + (1f - initialScale) * value
        scaleX = scale
        scaleY = scale
        rotationZ = startRotation * (1f - value)
    }
}

@Composable
fun CircleActionButton(
    icon: ImageVector,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    size: Int = 48,
) {
    val haptics = LocalMimoHaptics.current
    Surface(
        onClick = {
            haptics.tap()
            onClick()
        },
        modifier = modifier.size(size.dp),
        shape = CircleShape,
        color = containerColor,
        contentColor = contentColor,
        shadowElevation = 1.dp,
        border = BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
        ),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = contentDescription, modifier = Modifier.size((size * 0.46f).dp))
        }
    }
}

/**
 * Shared page header: 48 dp back target, headline title and a single-line
 * caption on the same optical grid on every full-screen page.
 */
@Composable
fun MimoScreenHeader(
    title: String,
    subtitle: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    backContentDescription: String = "Назад",
    actions: @Composable RowScope.() -> Unit = {},
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
            Icon(
                MimoIcons.ArrowBack,
                contentDescription = backContentDescription,
                tint = MaterialTheme.colorScheme.onSurface,
            )
        }
        Column(Modifier.weight(1f)) {
            Text(
                title,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        actions()
    }
}

@Composable
fun MimoSectionLabel(
    text: String,
    modifier: Modifier = Modifier,
    uppercase: Boolean = true,
) {
    Text(
        text = if (uppercase) text.uppercase() else text,
        style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 1.2.sp),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier,
    )
}

@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    trailing: @Composable (() -> Unit)? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(
                icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(8.dp))
        }
        MimoSectionLabel(title)
        Spacer(Modifier.weight(1f))
        trailing?.invoke()
    }
}

@Composable
fun MimoChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
) {
    val haptics = LocalMimoHaptics.current
    val textAlpha = LocalMimoTextAlpha.current
    val container by animateColorAsState(
        if (selected) MaterialTheme.colorScheme.primary
        else MaterialTheme.colorScheme.surfaceContainerHigh,
        label = "chipContainer",
    )
    val content by animateColorAsState(
        if (selected) MaterialTheme.colorScheme.onPrimary
        else MaterialTheme.colorScheme.onSurfaceVariant,
        label = "chipContent",
    )
    val chipContent = content.copy(alpha = content.alpha * textAlpha)
    val borderAlpha by animateFloatAsState(
        targetValue = if (selected) 0f else 1f,
        animationSpec = tween(240),
        label = "chipBorder",
    )
    val selectionScale by animateFloatAsState(
        targetValue = if (selected) 1.025f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "chipScale",
    )
    Surface(
        onClick = {
            haptics.toggle(!selected)
            onClick()
        },
        modifier = modifier.graphicsLayer {
            scaleX = selectionScale
            scaleY = selectionScale
        },
        shape = CircleShape,
        color = container,
        border = BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f * borderAlpha),
        ),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (leadingIcon != null) {
                Icon(leadingIcon, contentDescription = null, tint = chipContent, modifier = Modifier.size(16.dp))
            }
            Text(label, style = MaterialTheme.typography.labelLarge, color = chipContent, maxLines = 1)
        }
    }
}

@Composable
fun BrowserEmptyState(
    title: String,
    body: String,
    kind: BrowserIllustration,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 28.dp, vertical = 24.dp)
            .staggeredReveal(index = 0, offsetY = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        BrowserArt(kind = kind, modifier = Modifier.width(210.dp))
        Spacer(Modifier.height(6.dp))
        Text(
            title,
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            body,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 8.dp),
            textAlign = TextAlign.Center,
        )
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(18.dp))
            val haptics = LocalMimoHaptics.current
            Surface(
                onClick = {
                    haptics.press()
                    onAction()
                },
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            ) {
                Text(
                    actionLabel,
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
                )
            }
        }
    }
}

@Composable
fun SiteBadge(
    url: String,
    modifier: Modifier = Modifier,
    favicon: Bitmap? = null,
    size: Dp = 40.dp,
    shape: Shape? = null,
) {
    val design = LocalDesignLanguage.current
    val designProgress = LocalDesignProgress.current
    val textAlpha = LocalMimoTextAlpha.current
    val dark = LocalMimoDark.current
    val scheme = MaterialTheme.colorScheme
    val resolved = rememberSiteIcon(url)
    val icon = favicon ?: resolved
    val badgeBackground by animateColorAsState(
        targetValue = scheme.surfaceContainerHigh,
        animationSpec = tween(360, easing = FastOutSlowInEasing),
        label = "badgeBackground",
    )
    val paperBackground by animateColorAsState(
        targetValue = if (dark) scheme.inverseSurface else scheme.surfaceContainerLowest,
        animationSpec = tween(360, easing = FastOutSlowInEasing),
        label = "badgePaper",
    )
    val badgeContent by animateColorAsState(
        targetValue = if (design == DesignLanguage.NOTHING) {
            scheme.onSurface
        } else {
            scheme.primary
        },
        animationSpec = tween(360, easing = FastOutSlowInEasing),
        label = "badgeContent",
    )
    val corner by animateDpAsState(
        targetValue = if (design == DesignLanguage.NOTHING) 6.dp else size * 0.34f,
        animationSpec = tween(360, easing = FastOutSlowInEasing),
        label = "badgeCorner",
    )
    val monogram = UrlKit.monogram(url)
    val family = if (designProgress < 0.5f) Unbounded else FontFamily.Monospace
    Surface(
        modifier = modifier.size(size),
        shape = shape ?: RoundedCornerShape(corner),
        color = if (icon != null) paperBackground else badgeBackground,
        border = if (icon != null) {
            BorderStroke(1.dp, scheme.outlineVariant.copy(alpha = 0.35f))
        } else {
            null
        },
    ) {
        Box(contentAlignment = Alignment.Center) {
            if (icon != null) {
                Image(
                    bitmap = icon.asImageBitmap(),
                    contentDescription = null,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(if (size > 34.dp) 8.dp else 6.dp),
                    contentScale = ContentScale.Fit,
                )
            } else {
                if (design != DesignLanguage.NOTHING) {
                    Text(
                        text = monogram,
                        fontFamily = family,
                        fontWeight = FontWeight.Bold,
                        fontSize = (size.value * 0.38f).sp,
                        color = scheme.onSurface.copy(alpha = 0.25f * textAlpha),
                        modifier = Modifier.offset(y = 0.75.dp),
                    )
                }
                Text(
                    text = monogram,
                    fontFamily = family,
                    fontWeight = FontWeight.Bold,
                    fontSize = (size.value * 0.38f).sp,
                    color = badgeContent.copy(alpha = badgeContent.alpha * textAlpha),
                )
            }
        }
    }
}

@Composable
fun GlassPanelScrim(onDismiss: () -> Unit, visible: Boolean) {
    if (!visible) return
    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.28f))
            .padding(0.dp),
    )
}
