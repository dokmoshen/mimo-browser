package app.mimo.browser.ui.components

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import app.mimo.browser.ui.LocalMimoHaptics
import app.mimo.browser.ui.theme.LocalInterfaceBlur
import app.mimo.browser.ui.theme.LocalMimoDarkProgress
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

enum class BrowserPanelMode { DOCK, MENU }

/**
 * One floating surface shared by the compact browser dock and the menu panel.
 * The container grows out of the dock, keeping the same bottom anchor and
 * expressive spring, rather than stacking a separate sheet on top.
 */
@Composable
fun BrowserSurfaceHost(
    mode: BrowserPanelMode,
    collapsedState: MutableState<Boolean>,
    orbOffsetState: MutableState<Offset?>,
    tabCount: Int,
    bookmarkCount: Int,
    downloadCount: Int,
    canGoBack: Boolean,
    canGoForward: Boolean,
    desktopMode: Boolean,
    hasPage: Boolean,
    canFindInPage: Boolean = false,
    pageLoading: Boolean = false,
    pageProgress: Float = 0f,
    privateMode: Boolean = false,
    backdrop: GlassBackdrop? = null,
    onDockBounds: (Rect?) -> Unit = {},
    pageBlurred: Boolean = false,
    pageGlass: Boolean = false,
    solidBackground: Boolean = false,
    onDismiss: () -> Unit,
    onMenuClick: () -> Unit,
    onBack: () -> Unit,
    onForward: () -> Unit,
    onNewTab: () -> Unit,
    onTabs: () -> Unit,
    onNewPrivateTab: () -> Unit,
    onBookmarks: () -> Unit,
    onDownloads: () -> Unit,
    onShare: () -> Unit,
    onCopyLink: () -> Unit,
    onFindInPage: () -> Unit,
    onToggleDesktop: () -> Unit,
    onOpenExternal: () -> Unit,
    onSettings: () -> Unit,
) {
    BackHandler(enabled = mode == BrowserPanelMode.MENU) { onDismiss() }
    val expanded = mode == BrowserPanelMode.MENU
    val haptics = LocalMimoHaptics.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    var collapsed by collapsedState
    val defaultOrbOffset = remember(density) {
        with(density) { Offset(120.dp.toPx(), 0f) }
    }
    val orbTranslation = remember {
        Animatable(
            initialValue = if (collapsed) {
                orbOffsetState.value ?: defaultOrbOffset
            } else {
                Offset.Zero
            },
            typeConverter = Offset.VectorConverter,
        )
    }
    val orbInteraction = remember { MutableInteractionSource() }
    val scrim = remember { MutableInteractionSource() }
    val windowView = LocalView.current
    val blurEnabled = LocalInterfaceBlur.current
    var panelScreen by remember { mutableStateOf<Rect?>(null) }
    val screen = panelScreen
    val panelProgress by animateFloatAsState(
        targetValue = if (expanded) 1f else 0f,
        animationSpec = tween(280, easing = FastOutSlowInEasing),
        label = "browserGlassProgress",
    )
    val menuGlass = blurEnabled && !solidBackground && panelProgress > 0.02f
    val dockGlass = !expanded && blurEnabled && pageGlass && !solidBackground
    val glassActive = menuGlass || dockGlass
    val showBackdrop = menuGlass && !pageBlurred && backdrop != null && screen != null
    val darkProgress = LocalMimoDarkProgress.current
    fun mix(light: Float, dark: Float) = light + (dark - light) * darkProgress
    val surfaceColor = MaterialTheme.colorScheme.surfaceContainerHigh
    val menuStartAlpha = if (pageBlurred) {
        mix(0.44f, 0.52f)
    } else {
        mix(0.78f, 0.84f)
    }
    val menuTint = Brush.verticalGradient(
        listOf(
            surfaceColor.copy(alpha = menuStartAlpha),
            surfaceColor.copy(alpha = menuStartAlpha + 0.12f),
        ),
    )
    val strongTint = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU
    val dockTint = Brush.verticalGradient(
        listOf(
            surfaceColor.copy(
                alpha = if (strongTint) mix(0.95f, 0.92f) else mix(0.52f, 0.48f),
            ),
            surfaceColor.copy(
                alpha = if (strongTint) mix(0.97f, 0.95f) else mix(0.62f, 0.58f),
            ),
        ),
    )

    Box(Modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = expanded,
            enter = fadeIn(tween(180)),
            exit = fadeOut(tween(150)),
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.26f))
                    .clickable(interactionSource = scrim, indication = null) {
                        haptics.tap()
                        onDismiss()
                    },
            )
        }

        BoxWithConstraints(Modifier.fillMaxSize()) {
            val panelWidth = when {
                expanded -> (maxWidth - 40.dp).coerceAtMost(360.dp)
                collapsed -> 56.dp
                else -> 302.dp
            }
            val panelHeight = when {
                expanded -> (maxHeight - 150.dp).coerceAtMost(if (hasPage) 480.dp else 320.dp)
                collapsed -> 56.dp
                else -> 68.dp
            }
            val width by animateDpAsState(
                targetValue = panelWidth,
                animationSpec = tween(300, easing = FastOutSlowInEasing),
                label = "browserPanelWidth",
            )
            val height by animateDpAsState(
                targetValue = panelHeight,
                animationSpec = tween(300, easing = FastOutSlowInEasing),
                label = "browserPanelHeight",
            )
            val corner by animateDpAsState(
                targetValue = when {
                    expanded -> 30.dp
                    collapsed -> 28.dp
                    else -> 34.dp
                },
                animationSpec = tween(260, easing = FastOutSlowInEasing),
                label = "browserPanelCorner",
            )
            val origin by animateFloatAsState(
                targetValue = if (expanded) 1f else 0f,
                animationSpec = spring(dampingRatio = 0.86f, stiffness = Spring.StiffnessMediumLow),
                label = "browserPanelOrigin",
            )
            val dockAlpha by animateFloatAsState(
                targetValue = if (expanded) 0f else 1f,
                animationSpec = if (expanded) {
                    tween(120, delayMillis = 220, easing = FastOutSlowInEasing)
                } else {
                    tween(0)
                },
                label = "browserDockAlpha",
            )
            val dockContentAlpha by animateFloatAsState(
                targetValue = if (collapsed) 0f else dockAlpha,
                animationSpec = if (collapsed) {
                    tween(120, easing = FastOutSlowInEasing)
                } else {
                    tween(180, delayMillis = 70, easing = FastOutSlowInEasing)
                },
                label = "browserDockContentAlpha",
            )

            val widthPx = with(density) { maxWidth.toPx() }
            val heightPx = with(density) { maxHeight.toPx() }
            val navBottom = WindowInsets.navigationBars.getBottom(density)
            val statusTop = WindowInsets.statusBars.getTop(density)
            val orbRadius = with(density) { 28.dp.toPx() }
            val orbEdge = with(density) { 12.dp.toPx() }
            val orbBaseCenter = Offset(
                x = widthPx / 2f,
                y = heightPx - navBottom - with(density) { 10.dp.toPx() } - orbRadius,
            )

            fun clampOrb(offset: Offset): Offset {
                val center = orbBaseCenter + offset
                val clamped = Offset(
                    x = center.x.coerceIn(
                        orbEdge + orbRadius,
                        widthPx - orbEdge - orbRadius,
                    ),
                    y = center.y.coerceIn(
                        statusTop + orbEdge + orbRadius,
                        heightPx - navBottom - orbEdge - orbRadius,
                    ),
                )
                return clamped - orbBaseCenter
            }

            fun snapOrbToEdge() {
                val center = orbBaseCenter + orbTranslation.value
                val targetX = if (center.x < widthPx / 2f) {
                    orbEdge + orbRadius
                } else {
                    widthPx - orbEdge - orbRadius
                }
                val target = clampOrb(Offset(targetX - orbBaseCenter.x, orbTranslation.value.y))
                haptics.tick()
                orbOffsetState.value = target
                scope.launch {
                    orbTranslation.animateTo(
                        targetValue = target,
                        animationSpec = spring(
                            dampingRatio = 0.7f,
                            stiffness = Spring.StiffnessMediumLow,
                        ),
                    )
                }
            }

            LaunchedEffect(collapsed) {
                if (collapsed) {
                    val target = clampOrb(orbOffsetState.value ?: defaultOrbOffset)
                    orbOffsetState.value = target
                    orbTranslation.animateTo(
                        targetValue = target,
                        animationSpec = spring(
                            dampingRatio = 0.82f,
                            stiffness = Spring.StiffnessMediumLow,
                        ),
                    )
                } else {
                    orbTranslation.animateTo(
                        targetValue = Offset.Zero,
                        animationSpec = spring(
                            dampingRatio = 0.82f,
                            stiffness = Spring.StiffnessMediumLow,
                        ),
                    )
                }
            }

            Surface(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 10.dp)
                    .width(width)
                    .height(height)
                    .offset {
                        IntOffset(
                            orbTranslation.value.x.roundToInt(),
                            orbTranslation.value.y.roundToInt(),
                        )
                    }
                    .onGloballyPositioned { coordinates ->
                        val location = IntArray(2)
                        windowView.rootView.getLocationOnScreen(location)
                        val position = coordinates.positionInRoot()
                        panelScreen = Rect(
                            left = location[0] + position.x,
                            top = location[1] + position.y,
                            right = location[0] + position.x + coordinates.size.width,
                            bottom = location[1] + position.y + coordinates.size.height,
                        )
                        onDockBounds(
                            if (expanded) {
                                null
                            } else {
                                Rect(
                                    left = position.x,
                                    top = position.y,
                                    right = position.x + coordinates.size.width,
                                    bottom = position.y + coordinates.size.height,
                                )
                            },
                        )
                    },
                shape = RoundedCornerShape(corner),
                color = when {
                    menuGlass || dockGlass -> Color.Transparent
                    else -> surfaceColor.copy(alpha = 1f)
                },
                shadowElevation = when {
                    glassActive -> 0.dp
                    expanded -> 24.dp
                    collapsed -> 8.dp
                    else -> 14.dp
                },
            ) {
                val glow = MaterialTheme.colorScheme.primary
                val panelShape = RoundedCornerShape(corner)
                Box(
                    Modifier
                        .fillMaxSize()
                        .clip(panelShape),
                ) {
                    when {
                        showBackdrop && backdrop != null && screen != null -> {
                            GlassBackdropLayer(
                                backdrop = backdrop,
                                panel = screen,
                                blurRadius = 42.dp,
                                tint = menuTint,
                                modifier = Modifier.matchParentSize(),
                            )
                        }
                        menuGlass -> {
                            Box(
                                Modifier
                                    .matchParentSize()
                                    .background(menuTint),
                            )
                        }
                        dockGlass -> {
                            Box(
                                Modifier
                                    .matchParentSize()
                                    .background(dockTint),
                            )
                        }
                        else -> {
                            Box(
                                Modifier
                                    .matchParentSize()
                                    .background(surfaceColor.copy(alpha = 1f)),
                            )
                        }
                    }
                    Canvas(Modifier.fillMaxSize()) {
                        val radius = size.maxDimension * (0.10f + 0.65f * origin)
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    glow.copy(alpha = 0.10f),
                                    Color.Transparent,
                                ),
                                center = Offset(size.width / 2f, size.height),
                                radius = radius,
                            ),
                            radius = radius,
                            center = Offset(size.width / 2f, size.height),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .alpha(dockContentAlpha),
                        contentAlignment = Alignment.BottomCenter,
                    ) {
                        DockContent(
                            canGoBack = canGoBack,
                            canGoForward = canGoForward,
                            onMenuClick = onMenuClick,
                            onBack = onBack,
                            onForward = onForward,
                            onNewTab = onNewTab,
                            onHide = {
                                haptics.tap()
                                collapsed = true
                            },
                        )
                    }
                    AnimatedVisibility(
                        visible = expanded,
                        enter = fadeIn(tween(150)),
                        exit = fadeOut(tween(60)),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        MenuContent(
                            tabCount = tabCount,
                            bookmarkCount = bookmarkCount,
                            downloadCount = downloadCount,
                            desktopMode = desktopMode,
                            hasPage = hasPage,
                            canFindInPage = canFindInPage,
                            onDismiss = onDismiss,
                            onTabs = onTabs,
                            onNewPrivateTab = onNewPrivateTab,
                            onBookmarks = onBookmarks,
                            onDownloads = onDownloads,
                            onShare = onShare,
                            onCopyLink = onCopyLink,
                            onFindInPage = onFindInPage,
                            onToggleDesktop = onToggleDesktop,
                            onOpenExternal = onOpenExternal,
                            onSettings = onSettings,
                        )
                    }
                    AnimatedVisibility(
                        visible = collapsed,
                        enter = fadeIn(tween(180, delayMillis = 90)) + scaleIn(
                            initialScale = 0.64f,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                stiffness = Spring.StiffnessMedium,
                            ),
                        ),
                        exit = fadeOut(tween(100)) + scaleOut(
                            targetScale = 0.8f,
                            animationSpec = tween(100),
                        ),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .pointerInput(Unit) {
                                    detectDragGestures(
                                        onDragStart = { haptics.press() },
                                        onDragEnd = { snapOrbToEdge() },
                                        onDragCancel = { snapOrbToEdge() },
                                        onDrag = { change, dragAmount ->
                                            change.consume()
                                            val next = clampOrb(
                                                orbTranslation.value + dragAmount,
                                            )
                                            orbOffsetState.value = next
                                            scope.launch { orbTranslation.snapTo(next) }
                                        },
                                    )
                                }
                                .clickable(
                                    interactionSource = orbInteraction,
                                    indication = null,
                                ) {
                                    haptics.tap()
                                    collapsed = false
                                }
                                .semantics {
                                    contentDescription = "Развернуть панель"
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                modifier = Modifier.size(44.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                AnimatedVisibility(
                                    visible = pageLoading,
                                    enter = fadeIn(tween(140)) + scaleIn(
                                        initialScale = 0.82f,
                                        animationSpec = spring(
                                            dampingRatio = 0.5f,
                                            stiffness = Spring.StiffnessMedium,
                                        ),
                                    ),
                                    exit = fadeOut(tween(220)),
                                ) {
                                    val progress by animateFloatAsState(
                                        targetValue = pageProgress.coerceIn(0f, 1f),
                                        animationSpec = tween(
                                            280,
                                            easing = FastOutSlowInEasing,
                                        ),
                                        label = "orbPageProgress",
                                    )
                                    val ringColor = if (privateMode) {
                                        MaterialTheme.colorScheme.tertiary
                                    } else {
                                        MaterialTheme.colorScheme.primary
                                    }
                                    Canvas(Modifier.fillMaxSize()) {
                                        val stroke = 2.dp.toPx()
                                        val inset = stroke / 2f + 1.dp.toPx()
                                        val arcSize = Size(
                                            width = size.width - inset * 2f,
                                            height = size.height - inset * 2f,
                                        )
                                        val topLeft = Offset(inset, inset)
                                        drawArc(
                                            color = ringColor.copy(alpha = 0.16f),
                                            startAngle = -90f,
                                            sweepAngle = 360f,
                                            useCenter = false,
                                            topLeft = topLeft,
                                            size = arcSize,
                                            style = Stroke(
                                                width = stroke,
                                                cap = StrokeCap.Round,
                                            ),
                                        )
                                        drawArc(
                                            color = ringColor,
                                            startAngle = -90f,
                                            sweepAngle = 360f * progress,
                                            useCenter = false,
                                            topLeft = topLeft,
                                            size = arcSize,
                                            style = Stroke(
                                                width = stroke,
                                                cap = StrokeCap.Round,
                                            ),
                                        )
                                    }
                                }
                                MimoLogo(
                                    Modifier.size(26.dp),
                                    color = if (privateMode) {
                                        MaterialTheme.colorScheme.tertiary
                                    } else {
                                        MaterialTheme.colorScheme.primary
                                    },
                                    accent = if (privateMode) {
                                        MaterialTheme.colorScheme.onTertiaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.secondary
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DockContent(
    canGoBack: Boolean,
    canGoForward: Boolean,
    onMenuClick: () -> Unit,
    onBack: () -> Unit,
    onForward: () -> Unit,
    onNewTab: () -> Unit,
    onHide: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(68.dp)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        DockButton(
            icon = MimoIcons.Menu,
            contentDescription = "Меню",
            onClick = onMenuClick,
        )
        DockButton(
            icon = MimoIcons.ArrowBack,
            contentDescription = "Назад",
            onClick = onBack,
            enabled = canGoBack,
        )
        NewTabButton(onClick = onNewTab)
        DockButton(
            icon = BrowserIcons.ArrowForward,
            contentDescription = "Вперёд",
            onClick = onForward,
            enabled = canGoForward,
        )
        DockButton(
            icon = MimoIcons.Circle,
            contentDescription = "Свернуть в кружок",
            onClick = onHide,
        )
    }
}

@Composable
private fun DockButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    badge: Int? = null,
) {
    val haptics = LocalMimoHaptics.current
    val scope = rememberCoroutineScope()
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val alpha by animateFloatAsState(if (enabled) 1f else 0.55f, label = "dockEnabled")
    val scale by animateFloatAsState(
        targetValue = if (pressed) 1.16f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "dockIconScale",
    )
    val wobble = remember { Animatable(0f) }
    Box(contentAlignment = Alignment.Center) {
        IconButton(
            onClick = {
                if (!enabled) {
                    haptics.reject()
                    scope.launch {
                        wobble.animateTo(
                            targetValue = 0f,
                            animationSpec = keyframes {
                                durationMillis = 320
                                -7f at 55
                                6f at 145
                                -3f at 230
                            },
                        )
                    }
                } else {
                    haptics.tap()
                    onClick()
                }
            },
            interactionSource = interaction,
            modifier = Modifier.size(46.dp),
        ) {
            Icon(
                icon,
                contentDescription = contentDescription,
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier
                    .size(22.dp)
                    .graphicsLayer {
                        this.alpha = alpha
                        scaleX = scale
                        scaleY = scale
                        rotationZ = wobble.value
                    },
            )
        }
        AnimatedVisibility(
            visible = badge != null,
            enter = scaleIn(
                initialScale = 0.45f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMedium,
                ),
            ) + fadeIn(tween(120)),
            exit = scaleOut(targetScale = 0.45f, animationSpec = tween(100)) +
                fadeOut(tween(100)),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset(x = (-3).dp, y = 3.dp),
        ) {
            AnimatedContent(
                targetState = badge ?: 1,
                transitionSpec = {
                    (scaleIn(
                        initialScale = 0.55f,
                        animationSpec = spring(
                            dampingRatio = 0.38f,
                            stiffness = Spring.StiffnessMedium,
                        ),
                    ) + fadeIn(tween(100))).togetherWith(
                        scaleOut(targetScale = 0.55f, animationSpec = tween(80)) +
                            fadeOut(tween(80)),
                    )
                },
                label = "tabBadgeCount",
            ) { value ->
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ) {
                    Text(
                        text = if (value > 99) "99" else value.toString(),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                        ),
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun NewTabButton(onClick: () -> Unit) {
    val haptics = LocalMimoHaptics.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val rotation by animateFloatAsState(
        targetValue = if (pressed) 90f else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "newTabRotation",
    )
    Surface(
        onClick = {
            haptics.press()
            onClick()
        },
        interactionSource = interaction,
        modifier = Modifier
            .pressScale(interaction, 0.90f)
            .size(54.dp),
        shape = RoundedCornerShape(19.dp),
        color = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
        shadowElevation = 6.dp,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                MimoIcons.Add,
                contentDescription = "Новая вкладка",
                modifier = Modifier
                    .size(26.dp)
                    .graphicsLayer { rotationZ = rotation },
            )
        }
    }
}

@Composable
private fun MenuContent(
    tabCount: Int,
    bookmarkCount: Int,
    downloadCount: Int,
    desktopMode: Boolean,
    hasPage: Boolean,
    canFindInPage: Boolean = false,
    backdrop: GlassBackdrop? = null,
    pageBlurred: Boolean = false,
    pageGlass: Boolean = false,
    solidBackground: Boolean = false,
    onDismiss: () -> Unit,
    onTabs: () -> Unit,
    onNewPrivateTab: () -> Unit,
    onBookmarks: () -> Unit,
    onDownloads: () -> Unit,
    onShare: () -> Unit,
    onCopyLink: () -> Unit,
    onFindInPage: () -> Unit,
    onToggleDesktop: () -> Unit,
    onOpenExternal: () -> Unit,
    onSettings: () -> Unit,
) {
    val haptics = LocalMimoHaptics.current
    Column(
        Modifier
            .fillMaxSize()
            .padding(8.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(38.dp)
                .padding(start = 10.dp, end = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "Меню",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            IconButton(
                onClick = {
                    haptics.tap()
                    onDismiss()
                },
                modifier = Modifier.size(32.dp),
            ) {
                Icon(
                    MimoIcons.Close,
                    contentDescription = "Закрыть",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
        HorizontalDivider(
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
        )
        Spacer(Modifier.height(2.dp))
        MenuRow(
            icon = BrowserIcons.Tabs,
            label = "Вкладки",
            count = tabCount,
            revealIndex = 0,
            onClick = {
                onDismiss()
                onTabs()
            },
        )
        MenuRow(
            icon = MimoIcons.VisibilityOff,
            label = "Новая вкладка инкогнито",
            revealIndex = 1,
            onClick = {
                onDismiss()
                onNewPrivateTab()
            },
        )
        MenuRow(
            icon = BrowserIcons.Bookmark,
            label = "Закладки",
            count = bookmarkCount,
            revealIndex = 2,
            onClick = onBookmarks,
        )
        MenuRow(
            icon = MimoIcons.FileDownload,
            label = "Загрузки",
            count = downloadCount,
            revealIndex = 3,
            onClick = onDownloads,
        )
        HorizontalDivider(
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        )
        if (hasPage) {
            MenuRow(
                icon = MimoIcons.Share,
                label = "Поделиться",
                revealIndex = 4,
                onClick = onShare,
            )
            MenuRow(
                icon = MimoIcons.ContentCopy,
                label = "Скопировать ссылку",
                revealIndex = 5,
                onClick = onCopyLink,
            )
            if (canFindInPage) {
                MenuRow(
                    icon = MimoIcons.Search,
                    label = "Найти на странице",
                    revealIndex = 6,
                    onClick = onFindInPage,
                )
            }
        }
        MenuRow(
            icon = BrowserIcons.Desktop,
            label = "Версия для компьютера",
            checked = desktopMode,
            revealIndex = 7,
            onClick = onToggleDesktop,
        )
        if (hasPage) {
            MenuRow(
                icon = BrowserIcons.ExternalLink,
                label = "Открыть в другом браузере",
                revealIndex = 8,
                onClick = onOpenExternal,
            )
        }
        HorizontalDivider(
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        )
        MenuRow(
            icon = MimoIcons.Settings,
            label = "Настройки",
            revealIndex = 9,
            onClick = onSettings,
        )
    }
}

@Composable
private fun MenuRow(
    icon: ImageVector,
    label: String,
    revealIndex: Int,
    count: Int? = null,
    checked: Boolean = false,
    onClick: () -> Unit,
) {
    val haptics = LocalMimoHaptics.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val iconScale by animateFloatAsState(
        targetValue = if (pressed) 0.82f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "menuIconScale",
    )
    Surface(
        onClick = {
            haptics.tap()
            onClick()
        },
        interactionSource = interaction,
        modifier = Modifier
            .staggeredReveal(
                index = revealIndex,
                baseDelayMs = 30,
                stepMs = 28,
                offsetY = 12.dp,
            )
            .pressScale(interaction, 0.98f)
            .fillMaxWidth()
            .height(38.dp),
        shape = RoundedCornerShape(15.dp),
        color = if (checked) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
        contentColor = if (checked) MaterialTheme.colorScheme.onPrimaryContainer
        else MaterialTheme.colorScheme.onSurface,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                icon,
                contentDescription = null,
                modifier = Modifier
                    .size(20.dp)
                    .graphicsLayer {
                        scaleX = iconScale
                        scaleY = iconScale
                    },
                tint = if (checked) MaterialTheme.colorScheme.onPrimaryContainer
                else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.width(12.dp))
            Text(
                label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (checked) FontWeight.Bold else FontWeight.Medium,
                modifier = Modifier.weight(1f),
                maxLines = 1,
            )
            if (count != null && count > 0) {
                Surface(
                    shape = CircleShape,
                    color = if (checked) MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.10f)
                    else MaterialTheme.colorScheme.surfaceContainerHighest,
                ) {
                    Text(
                        text = count.toString(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                    )
                }
            }
            if (checked) {
                Spacer(Modifier.width(6.dp))
                Icon(
                    MimoIcons.Check,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}
