package app.mimo.browser.ui.browser

import android.animation.ValueAnimator
import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.mimo.browser.ui.LocalMimoHaptics
import app.mimo.browser.ui.components.BrowserIcons
import app.mimo.browser.ui.components.MimoBackdrop
import app.mimo.browser.ui.components.MimoIcons
import app.mimo.browser.ui.components.MimoSectionLabel
import app.mimo.browser.ui.components.paperRim
import app.mimo.browser.ui.components.pressScale
import app.mimo.browser.ui.components.staggeredReveal
import app.mimo.browser.ui.theme.MimoRadii
import app.mimo.browser.ui.theme.LocalMimoDarkProgress
import app.mimo.browser.ui.theme.Unbounded
import app.mimo.browser.web.UrlKit
import java.time.LocalTime
import kotlin.math.sin
import kotlinx.coroutines.delay

data class RecentSite(
    val title: String,
    val url: String,
)

@Composable
fun BrowserHomeScreen(
    onOpenOmnibox: () -> Unit,
    omniboxOpen: Boolean,
    onSearchBoundsChanged: (Rect?) -> Unit = {},
    tabCount: Int,
    isPrivate: Boolean,
    recentSites: List<RecentSite> = emptyList(),
    startAtTop: Boolean = false,
    onTabs: () -> Unit,
    onTogglePrivate: () -> Unit,
    onOpenRecent: (String) -> Unit = {},
    onOpenHistory: () -> Unit = {},
) {
    val density = LocalDensity.current
    val returning = remember { startAtTop }
    val flight = remember { Animatable(if (returning) 1f else 0f) }
    var searchBounds by remember { mutableStateOf<Rect?>(null) }
    val statusBarTop = WindowInsets.statusBars.getTop(density).toFloat()
    val searchAlpha = if (omniboxOpen) 0f else 1f
    val greeting = rememberGreeting()
    val haptics = LocalMimoHaptics.current
    val densityPx = LocalDensity.current
    val parallax = rememberTiltParallax(
        maxPx = with(densityPx) { 4.dp.toPx() },
    )

    LaunchedEffect(Unit) {
        if (!returning || flight.value == 0f) return@LaunchedEffect
        flight.animateTo(
            targetValue = 0f,
            animationSpec = tween(
                durationMillis = 420,
                easing = FastOutSlowInEasing,
            ),
        )
    }

    DisposableEffect(Unit) {
        onDispose { onSearchBoundsChanged(null) }
    }

    MimoBackdrop(parallax = parallax) {
        TimeOfDayTint(greeting = greeting)
        IncognitoWash(isPrivate = isPrivate, statusBarTop = statusBarTop)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(start = 24.dp, end = 24.dp, top = 32.dp, bottom = 92.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Top,
        ) {
            val brandFade = { (1f - flight.value).coerceIn(0f, 1f) }

            // 1. Brand
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(40.dp),
                    contentAlignment = Alignment.TopStart,
                ) {
                    androidx.compose.animation.AnimatedVisibility(
                        visible = isPrivate,
                        enter = fadeIn(tween(180)) + expandVertically(
                            animationSpec = tween(220, easing = FastOutSlowInEasing),
                        ),
                        exit = fadeOut(tween(120)) + shrinkVertically(
                            animationSpec = tween(180, easing = FastOutSlowInEasing),
                        ),
                        modifier = Modifier.graphicsLayer { alpha = brandFade() },
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.tertiaryContainer,
                            contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    MimoIcons.VisibilityOff,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(Modifier.width(7.dp))
                                Text(
                                    "Инкогнито · без истории",
                                    style = MaterialTheme.typography.labelMedium,
                                )
                            }
                        }
                    }
                }
                LivingMimoLogo(
                    modifier = Modifier
                        .size(68.dp)
                        .then(
                            if (returning) Modifier
                            else Modifier.staggeredReveal(
                                index = 0,
                                offsetY = 22.dp,
                                initialScale = 0.9f,
                            ),
                        )
                        .graphicsLayer { alpha = brandFade() },
                    color = MaterialTheme.colorScheme.primary,
                    accent = MaterialTheme.colorScheme.secondary,
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .then(
                            if (returning) Modifier
                            else Modifier.staggeredReveal(index = 1, offsetY = 16.dp),
                        )
                        .graphicsLayer { alpha = brandFade() },
                    verticalAlignment = Alignment.Bottom,
                ) {
                    Text(
                        "mimo",
                        fontFamily = Unbounded,
                        fontWeight = FontWeight.Bold,
                        fontSize = 28.sp,
                        letterSpacing = (-1).sp,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "browser",
                        style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 2.sp),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(bottom = 4.dp),
                    )
                }
            }
            Spacer(Modifier.weight(0.45f))

            // 2. Search
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    Modifier
                        .then(
                            if (returning) Modifier
                            else Modifier.staggeredReveal(index = 2, offsetY = 24.dp),
                        )
                        .onGloballyPositioned {
                            val bounds = it.boundsInRoot()
                            searchBounds = bounds
                            onSearchBoundsChanged(bounds)
                        }
                        .graphicsLayer {
                            val progress = flight.value
                            val bounds = searchBounds
                            alpha = searchAlpha * (if (bounds == null) 0f else 1f)
                            if (bounds != null && bounds.width > 0f && bounds.height > 0f) {
                                val targetWidth = bounds.width + 24.dp.toPx()
                                val targetCenterX = bounds.center.x
                                val targetCenterY = statusBarTop + 35.dp.toPx()
                                translationX = (targetCenterX - bounds.center.x) * progress
                                translationY = (targetCenterY - bounds.center.y) * progress
                                scaleX = 1f + (targetWidth / bounds.width - 1f) * progress
                                scaleY = 1f + (54.dp.toPx() / bounds.height - 1f) * progress
                            }
                            transformOrigin = TransformOrigin(0.5f, 0.5f)
                        },
                ) {
                    HomeSearchBar(onClick = onOpenOmnibox, isPrivate = isPrivate)
                }
                Spacer(Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(24.dp)
                        .graphicsLayer { alpha = brandFade() },
                    contentAlignment = Alignment.Center,
                ) {
                    androidx.compose.animation.AnimatedVisibility(
                        visible = !isPrivate,
                        enter = fadeIn(tween(220)) + scaleIn(
                            initialScale = 0.96f,
                            animationSpec = tween(240, easing = FastOutSlowInEasing),
                        ),
                        exit = fadeOut(tween(130)) + scaleOut(tween(150)),
                    ) {
                        Text(
                            greeting,
                            style = MaterialTheme.typography.labelLarge,
                            letterSpacing = 0.3.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.9f),
                        )
                    }
                }
            }
            Spacer(Modifier.weight(0.30f))

            // 3. Recent shelf
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(164.dp)
                    .graphicsLayer { alpha = brandFade() },
                contentAlignment = Alignment.TopStart,
            ) {
                when {
                    isPrivate -> Unit
                    recentSites.isEmpty() -> {
                        Column(Modifier.fillMaxWidth()) {
                            MimoSectionLabel(
                                text = "Недавнее",
                                modifier = Modifier.padding(start = 4.dp),
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                "Здесь появятся сайты, которые вы откроете.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                                modifier = Modifier.padding(start = 4.dp, top = 4.dp),
                            )
                        }
                    }
                    else -> RecentSitesRow(
                        sites = recentSites,
                        onOpen = onOpenRecent,
                        onOpenHistory = onOpenHistory,
                    )
                }
            }
            Spacer(Modifier.weight(0.25f))
        }

        Row(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .statusBarsPadding()
                .padding(top = 10.dp, end = 16.dp)
                .graphicsLayer {
                    alpha = (1f - flight.value * 3f).coerceIn(0f, 1f)
                },
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val incognitoContainer by animateColorAsState(
                targetValue = if (isPrivate) {
                    MaterialTheme.colorScheme.tertiaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.96f)
                },
                animationSpec = tween(260, easing = FastOutSlowInEasing),
                label = "incognitoContainer",
            )
            val incognitoContent by animateColorAsState(
                targetValue = if (isPrivate) {
                    MaterialTheme.colorScheme.onTertiaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                animationSpec = tween(260, easing = FastOutSlowInEasing),
                label = "incognitoContent",
            )
            Surface(
                onClick = {
                    haptics.toggle(isPrivate)
                    onTogglePrivate()
                },
                modifier = Modifier
                    .size(46.dp)
                    .semantics {
                        contentDescription = if (isPrivate) {
                            "Выключить инкогнито"
                        } else {
                            "Включить инкогнито"
                        }
                    },
                shape = CircleShape,
                color = incognitoContainer,
                contentColor = incognitoContent,
                border = if (isPrivate) {
                    BorderStroke(
                        1.dp,
                        MaterialTheme.colorScheme.tertiary.copy(alpha = 0.4f),
                    )
                } else {
                    null
                },
                shadowElevation = 3.dp,
            ) {
                Box(
                    modifier = Modifier.paperRim(),
                    contentAlignment = Alignment.Center,
                ) {
                    IncognitoEye(
                        incognito = isPrivate,
                        tint = incognitoContent,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
            Surface(
                onClick = {
                    haptics.tap()
                    onTabs()
                },
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.96f),
                contentColor = MaterialTheme.colorScheme.onSurface,
                shadowElevation = 3.dp,
            ) {
                Row(
                    modifier = Modifier
                        .paperRim()
                        .height(46.dp)
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        BrowserIcons.Tabs,
                        contentDescription = "Вкладки",
                        modifier = Modifier.size(21.dp),
                    )
                    Spacer(Modifier.width(7.dp))
                    AnimatedContent(
                        targetState = tabCount,
                        transitionSpec = {
                            (scaleIn(
                                initialScale = 0.55f,
                                animationSpec = spring(
                                    dampingRatio = 0.4f,
                                    stiffness = Spring.StiffnessMedium,
                                ),
                            ) + fadeIn(tween(120))).togetherWith(
                                scaleOut(targetScale = 0.6f, animationSpec = tween(90)) +
                                    fadeOut(tween(90)),
                            )
                        },
                        label = "homeTabCount",
                    ) { count ->
                        Text(
                            if (count > 99) "99" else count.toString(),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun IncognitoEye(
    incognito: Boolean,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    val slash by animateFloatAsState(
        targetValue = if (incognito) 1f else 0f,
        animationSpec = tween(260, easing = FastOutSlowInEasing),
        label = "incognitoSlash",
    )
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Icon(
            MimoIcons.Visibility,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.fillMaxSize(),
        )
        Canvas(Modifier.fillMaxSize()) {
            if (slash <= 0.001f) return@Canvas
            val start = Offset(size.width * 0.08f, size.height * 0.08f)
            val fullEnd = Offset(size.width * 0.92f, size.height * 0.92f)
            val end = Offset(
                x = start.x + (fullEnd.x - start.x) * slash,
                y = start.y + (fullEnd.y - start.y) * slash,
            )
            drawLine(
                color = tint,
                start = start,
                end = end,
                strokeWidth = 1.9.dp.toPx(),
                cap = StrokeCap.Round,
            )
        }
    }
}

@Composable
private fun HomeSearchBar(
    onClick: () -> Unit,
    isPrivate: Boolean,
) {
    val interaction = remember { MutableInteractionSource() }
    Surface(
        onClick = onClick,
        interactionSource = interaction,
        modifier = Modifier
            .fillMaxWidth()
            .height(60.dp)
            .pressScale(interaction, 0.965f),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = if (isPrivate) {
            BorderStroke(
                1.dp,
                MaterialTheme.colorScheme.tertiary.copy(alpha = 0.35f),
            )
        } else {
            null
        },
        shadowElevation = 4.dp,
    ) {
        Row(
            modifier = Modifier
                .paperRim()
                .fillMaxSize()
                .padding(start = 10.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                shape = CircleShape,
                color = if (isPrivate) {
                    MaterialTheme.colorScheme.tertiaryContainer
                } else {
                    MaterialTheme.colorScheme.primary
                },
                contentColor = if (isPrivate) {
                    MaterialTheme.colorScheme.onTertiaryContainer
                } else {
                    MaterialTheme.colorScheme.onPrimary
                },
                modifier = Modifier.size(40.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        MimoIcons.Search,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Text(
                "Поиск или адрес",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(34.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        BrowserIcons.ArrowForward,
                        contentDescription = null,
                        modifier = Modifier.size(17.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun LivingMimoLogo(
    modifier: Modifier = Modifier,
    color: Color,
    accent: Color,
) {
    val animatorsEnabled = remember { ValueAnimator.areAnimatorsEnabled() }
    var pressed by remember { mutableStateOf(false) }
    val press by animateFloatAsState(
        targetValue = if (pressed) 1f else 0f,
        animationSpec = spring(
            dampingRatio = 0.32f,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "homeLogoPress",
    )
    val breath = if (animatorsEnabled) {
        val transition = rememberInfiniteTransition(label = "homeLogoBreathe")
        val value by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(4200, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "homeLogoBreathValue",
        )
        value
    } else {
        0f
    }
    Canvas(
        modifier = modifier
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        pressed = true
                        tryAwaitRelease()
                        pressed = false
                    },
                )
            }
            .graphicsLayer {
                val scale = 1f + breath * 0.018f + press * 0.015f
                scaleX = scale
                scaleY = scale
            },
    ) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val reach = 1f + press * 0.13f
        val stroke = size.minDimension * 0.09f
        val long = size.minDimension * 0.34f * reach
        val diagonal = size.minDimension * 0.24f * reach
        drawLine(
            color,
            Offset(center.x, center.y - long),
            Offset(center.x, center.y + long),
            stroke,
            StrokeCap.Round,
        )
        drawLine(
            color,
            Offset(center.x - long, center.y),
            Offset(center.x + long, center.y),
            stroke,
            StrokeCap.Round,
        )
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
        drawCircle(
            accent,
            radius = size.minDimension * 0.105f * (1f + press * 0.22f),
            center = center,
        )
    }
}

@Composable
private fun TimeOfDayTint(greeting: String) {
    val color = when (greeting) {
        "Доброе утро" -> MaterialTheme.colorScheme.secondary
        "Добрый день" -> MaterialTheme.colorScheme.primary
        "Добрый вечер" -> MaterialTheme.colorScheme.tertiary
        else -> MaterialTheme.colorScheme.primary
    }
    Canvas(Modifier.fillMaxSize()) {
        drawRect(
            brush = Brush.verticalGradient(
                listOf(
                    color.copy(alpha = 0.035f),
                    Color.Transparent,
                ),
            ),
        )
    }
}

@Composable
private fun IncognitoWash(
    isPrivate: Boolean,
    statusBarTop: Float,
) {
    val animatorsEnabled = remember { ValueAnimator.areAnimatorsEnabled() }
    val wave = remember { Animatable(1f) }
    var lastPrivate by remember { mutableStateOf(isPrivate) }
    LaunchedEffect(isPrivate) {
        if (isPrivate == lastPrivate) return@LaunchedEffect
        lastPrivate = isPrivate
        if (!animatorsEnabled) {
            wave.snapTo(1f)
            return@LaunchedEffect
        }
        wave.snapTo(0f)
        wave.animateTo(1f, tween(950, easing = FastOutSlowInEasing))
    }
    val veil by animateFloatAsState(
        targetValue = if (isPrivate) 1f else 0f,
        animationSpec = tween(520, easing = FastOutSlowInEasing),
        label = "incognitoVeil",
    )
    val tertiary = MaterialTheme.colorScheme.tertiary
    val dark = LocalMimoDarkProgress.current
    Canvas(Modifier.fillMaxSize()) {
        if (veil > 0.001f) {
            drawRect(
                brush = Brush.verticalGradient(
                    listOf(
                        tertiary.copy(alpha = (0.065f - 0.025f * dark) * veil),
                        Color.Transparent,
                    ),
                ),
            )
            val inset = 6.dp.toPx()
            drawRoundRect(
                color = tertiary.copy(alpha = (0.24f + 0.06f * dark) * veil),
                topLeft = Offset(inset, inset),
                size = Size(size.width - inset * 2f, size.height - inset * 2f),
                cornerRadius = CornerRadius(28.dp.toPx()),
                style = Stroke(width = 1.2.dp.toPx()),
            )
        }
        val progress = wave.value
        if (progress >= 1f) return@Canvas
        val center = Offset(size.width - 30.dp.toPx(), statusBarTop + 40.dp.toPx())
        val radius = size.width * (0.12f + 1.05f * progress)
        val envelope = sin(progress * Math.PI).toFloat().coerceIn(0f, 1f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    tertiary.copy(alpha = (0.24f - 0.08f * dark) * envelope),
                    Color.Transparent,
                ),
                center = center,
                radius = radius,
            ),
            radius = radius,
            center = center,
        )
    }
}

@Composable
private fun RecentSitesRow(
    sites: List<RecentSite>,
    onOpen: (String) -> Unit,
    onOpenHistory: () -> Unit,
) {
    val haptics = LocalMimoHaptics.current
    Column(Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MimoSectionLabel(
                text = "Недавнее",
                modifier = Modifier.padding(start = 4.dp),
            )
            Spacer(Modifier.weight(1f))
            Surface(
                onClick = {
                    haptics.tap()
                    onOpenHistory()
                },
                shape = CircleShape,
                color = Color.Transparent,
                contentColor = MaterialTheme.colorScheme.primary,
            ) {
                Text(
                    "История",
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .height(108.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            itemsIndexed(sites.take(4), key = { _, site -> site.url }) { index, site ->
                RecentSiteCard(
                    site = site,
                    onOpen = onOpen,
                    modifier = Modifier
                        .width(156.dp)
                        .height(108.dp)
                        .staggeredReveal(index = 3 + index, offsetY = 16.dp),
                )
            }
        }
    }
}

@Composable
private fun RecentSiteCard(
    site: RecentSite,
    onOpen: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalMimoHaptics.current
    val interaction = remember { MutableInteractionSource() }
    val scheme = MaterialTheme.colorScheme
    val host = UrlKit.host(site.url).removePrefix("www.").ifBlank { site.url }
    val title = site.title.trim().ifBlank { host }
    val initial = host.firstOrNull()?.uppercase() ?: "•"
    Surface(
        onClick = {
            haptics.tap()
            onOpen(site.url)
        },
        interactionSource = interaction,
        modifier = modifier
            .pressScale(interaction, 0.96f),
        shape = RoundedCornerShape(MimoRadii.medium),
        color = scheme.surfaceContainer,
        contentColor = scheme.onSurface,
        border = BorderStroke(
            1.dp,
            scheme.outlineVariant.copy(alpha = 0.22f),
        ),
    ) {
        Column(
            modifier = Modifier
                .paperRim()
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
            Surface(
                shape = CircleShape,
                color = scheme.primaryContainer,
                contentColor = scheme.onPrimaryContainer,
                modifier = Modifier.size(28.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        initial,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                host,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(1.dp))
            Text(
                title,
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun rememberGreeting(): String {
    var greeting by remember { mutableStateOf(greetingFor(LocalTime.now())) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000)
            val next = greetingFor(LocalTime.now())
            if (next != greeting) greeting = next
        }
    }
    return greeting
}

private fun greetingFor(time: LocalTime): String = when (time.hour) {
    in 5..11 -> "Доброе утро"
    in 12..17 -> "Добрый день"
    in 18..22 -> "Добрый вечер"
    else -> "Доброй ночи"
}

@Composable
private fun rememberTiltParallax(maxPx: Float): () -> Offset {
    val context = LocalContext.current
    val animatorsEnabled = remember { ValueAnimator.areAnimatorsEnabled() }
    val offset = remember { mutableStateOf(Offset.Zero) }
    DisposableEffect(context, animatorsEnabled) {
        if (!animatorsEnabled) {
            offset.value = Offset.Zero
            return@DisposableEffect onDispose {}
        }
        val manager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val sensor = manager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        if (manager == null || sensor == null) {
            return@DisposableEffect onDispose {}
        }
        val gravity = FloatArray(3)
        var seeded = false
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                if (event.values.size < 3) return
                if (!seeded) {
                    gravity[0] = event.values[0]
                    gravity[1] = event.values[1]
                    gravity[2] = event.values[2]
                    seeded = true
                    return
                }
                for (index in 0..2) {
                    gravity[index] = gravity[index] * 0.86f + event.values[index] * 0.14f
                }
                val x = (gravity[0] / 9.81f).coerceIn(-1f, 1f)
                val z = (gravity[2] / 9.81f).coerceIn(-1f, 1f)
                offset.value = Offset(-x * maxPx, z * maxPx)
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        manager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
        onDispose { manager.unregisterListener(listener) }
    }
    return { offset.value }
}
