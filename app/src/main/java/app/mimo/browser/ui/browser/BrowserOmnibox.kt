package app.mimo.browser.ui.browser

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.mimo.browser.search.DuckDuckGo
import app.mimo.browser.ui.OmniboxNavigation
import app.mimo.browser.ui.OmniboxSuggestion
import app.mimo.browser.ui.SuggestionKind
import app.mimo.browser.ui.components.BrowserArt
import app.mimo.browser.ui.components.BrowserIcons
import app.mimo.browser.ui.components.BrowserIllustration
import app.mimo.browser.ui.components.MimoBackdrop
import app.mimo.browser.ui.components.MimoChip
import app.mimo.browser.ui.components.MimoIcons
import app.mimo.browser.ui.components.MimoSectionLabel
import app.mimo.browser.ui.components.SiteBadge
import app.mimo.browser.ui.components.pressScale
import app.mimo.browser.ui.components.staggeredReveal
import app.mimo.browser.web.UrlKit
import kotlinx.coroutines.launch

private data class QuickDestination(val label: String, val url: String)

private val quickDestinations = listOf(
    QuickDestination("Википедия", "https://ru.wikipedia.org"),
    QuickDestination("YouTube", "https://m.youtube.com"),
    QuickDestination("GitHub", "https://github.com"),
    QuickDestination("Хабр", "https://habr.com"),
)

private enum class OmniboxLeading { EDITING, SECURE, INSECURE }

private enum class OmniboxTrailing { NONE, CLEAR, SEARCH, PAGE }

@Composable
fun BrowserOmnibox(
    query: String,
    suggestions: List<OmniboxSuggestion>,
    navigation: OmniboxNavigation?,
    tabCount: Int,
    homeBounds: Rect?,
    onQueryChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onOpenSuggestion: (OmniboxSuggestion) -> Unit,
    onOpenUrl: (String) -> Unit,
    onClose: () -> Unit,
) {
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val density = LocalDensity.current
    val configuration = LocalConfiguration.current
    val scope = rememberCoroutineScope()
    val latestNavigation by rememberUpdatedState(navigation)
    var closing by remember { mutableStateOf(false) }

    val screenWidthPx = with(density) { configuration.screenWidthDp.dp.toPx() }
    val statusBarTopPx = WindowInsets.statusBars.getTop(density).toFloat()
    val barWidthPx = with(density) { (configuration.screenWidthDp.dp - 24.dp).toPx() }
    val barHeightPx = with(density) { 54.dp.toPx() }
    val barCenterX = screenWidthPx / 2f
    val barCenterY = statusBarTopPx + with(density) { 35.dp.toPx() }

    val morph = remember { Animatable(if (homeBounds == null) 1f else 0f) }
    val reveal = remember { Animatable(if (homeBounds == null) 1f else 0f) }
    val barContentAlpha = remember { Animatable(1f) }

    fun dismiss() {
        if (closing || navigation != null) return
        closing = true
        keyboard?.hide()
        if (homeBounds == null) {
            onClose()
            return
        }
        scope.launch {
            launch { reveal.animateTo(0f, tween(110, easing = FastOutSlowInEasing)) }
            launch {
                kotlinx.coroutines.delay(160)
                barContentAlpha.animateTo(0f, tween(140, easing = FastOutSlowInEasing))
            }
            morph.animateTo(0f, tween(300, easing = FastOutSlowInEasing))
            onClose()
        }
    }

    BackHandler {
        if (navigation == null) dismiss()
    }

    LaunchedEffect(Unit) {
        if (homeBounds != null) {
            morph.animateTo(1f, tween(360, easing = FastOutSlowInEasing))
        } else {
            morph.snapTo(1f)
        }
        if (!closing && latestNavigation == null) {
            focusRequester.requestFocus()
            keyboard?.show()
        }
        reveal.animateTo(1f, tween(200, easing = FastOutSlowInEasing))
    }

    LaunchedEffect(navigation) {
        if (navigation != null) keyboard?.hide()
    }

    Box(Modifier.fillMaxSize()) {
        MimoBackdrop(
            modifier = Modifier.graphicsLayer { alpha = morph.value },
        ) {}

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .imePadding(),
        ) {
            OmniboxBar(
                query = query,
                navigation = navigation,
                tabCount = tabCount,
                contentAlpha = barContentAlpha.value,
                focusRequester = focusRequester,
                onQueryChange = onQueryChange,
                onSubmit = onSubmit,
                onDismiss = ::dismiss,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp)
                    .height(54.dp)
                    .graphicsLayer {
                        val start = homeBounds
                        if (start != null && barWidthPx > 0f && barHeightPx > 0f) {
                            val progress = morph.value
                            translationX = (start.center.x - barCenterX) * (1f - progress)
                            translationY = (start.center.y - barCenterY) * (1f - progress)
                            val startScaleX = start.width / barWidthPx
                            val startScaleY = start.height / barHeightPx
                            scaleX = startScaleX + (1f - startScaleX) * progress
                            scaleY = startScaleY + (1f - startScaleY) * progress
                        }
                        transformOrigin = TransformOrigin(0.5f, 0.5f)
                    },
            )

            AnimatedVisibility(
                visible = navigation == null,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .graphicsLayer { alpha = reveal.value },
                enter = fadeIn(tween(180)),
                exit = fadeOut(tween(120)),
            ) {
                OmniboxSuggestions(
                    query = query,
                    suggestions = suggestions,
                    onOpenSuggestion = onOpenSuggestion,
                    onOpenUrl = onOpenUrl,
                )
            }
        }
    }
}

@Composable
private fun OmniboxBar(
    query: String,
    navigation: OmniboxNavigation?,
    tabCount: Int,
    contentAlpha: Float,
    focusRequester: FocusRequester,
    onQueryChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val keyboard = LocalSoftwareKeyboardController.current
    val navigating = navigation != null
    val targetUrl = navigation?.targetUrl.orEmpty()
    val isSearch = navigation != null && DuckDuckGo.queryOf(targetUrl) != null
    val secure = UrlKit.isSecure(targetUrl)
    val displayUrl = when {
        navigation == null -> ""
        isSearch -> "duckduckgo.com"
        else -> {
            val full = UrlKit.displayUrl(targetUrl)
            val host = UrlKit.host(targetUrl)
            val rest = full.removePrefix(host)
            buildString {
                append(host)
                append(rest.take(70))
            }.ifBlank { full }
        }
    }
    val leading = when {
        !navigating -> OmniboxLeading.EDITING
        secure -> OmniboxLeading.SECURE
        else -> OmniboxLeading.INSECURE
    }
    val trailing = when {
        !navigating && query.isNotEmpty() -> OmniboxTrailing.CLEAR
        !navigating -> OmniboxTrailing.NONE
        isSearch -> OmniboxTrailing.SEARCH
        else -> OmniboxTrailing.PAGE
    }
    val startPadding by androidx.compose.animation.core.animateDpAsState(
        targetValue = if (navigating && !isSearch) 16.dp else 2.dp,
        animationSpec = tween(200, easing = FastOutSlowInEasing),
        label = "omniboxStartPadding",
    )

    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 1f),
        shadowElevation = 0.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = contentAlpha }
                .padding(start = startPadding, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AnimatedVisibility(
                visible = !navigating || isSearch,
                enter = fadeIn(tween(140)) +
                    expandHorizontally(tween(200), expandFrom = Alignment.Start),
                exit = fadeOut(tween(100)) +
                    shrinkHorizontally(tween(160), shrinkTowards = Alignment.Start),
            ) {
                IconButton(
                    onClick = {
                        if (!navigating) onDismiss()
                    },
                    modifier = Modifier.size(40.dp),
                ) {
                    Icon(
                        MimoIcons.ArrowBack,
                        contentDescription = "Закрыть",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            Box(
                modifier = Modifier.size(20.dp),
                contentAlignment = Alignment.Center,
            ) {
                AnimatedContent(
                    targetState = leading,
                    transitionSpec = {
                        (fadeIn(tween(180)) + scaleIn(initialScale = 0.7f))
                            .togetherWith(fadeOut(tween(110)) + scaleOut(targetScale = 0.7f))
                    },
                    label = "omniboxLeading",
                ) { mode ->
                    when (mode) {
                        OmniboxLeading.EDITING -> Icon(
                            MimoIcons.Search,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                        OmniboxLeading.SECURE -> Icon(
                            MimoIcons.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(if (isSearch) 13.dp else 17.dp),
                        )
                        OmniboxLeading.INSECURE -> Icon(
                            BrowserIcons.Globe,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(17.dp),
                        )
                    }
                }
            }
            Spacer(Modifier.width(9.dp))

            AnimatedContent(
                targetState = navigating,
                transitionSpec = {
                    fadeIn(tween(180)).togetherWith(fadeOut(tween(120)))
                },
                modifier = Modifier.weight(1f),
                label = "omniboxText",
            ) { nav ->
                if (nav) {
                    Text(
                        displayUrl,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                } else {
                    Box(Modifier.fillMaxWidth()) {
                        if (query.isEmpty()) {
                            Text(
                                "Введите адрес или запрос",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        BasicTextField(
                            value = query,
                            onValueChange = onQueryChange,
                            singleLine = true,
                            textStyle = MaterialTheme.typography.titleMedium.copy(
                                color = MaterialTheme.colorScheme.onSurface,
                            ),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(
                                onSearch = {
                                    onSubmit()
                                    keyboard?.hide()
                                },
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(focusRequester),
                        )
                    }
                }
            }

            AnimatedContent(
                targetState = trailing,
                transitionSpec = {
                    fadeIn(tween(180)).togetherWith(fadeOut(tween(120)))
                },
                label = "omniboxTrailing",
            ) { mode ->
                when (mode) {
                    OmniboxTrailing.NONE -> Spacer(Modifier.width(4.dp))
                    OmniboxTrailing.CLEAR -> IconButton(
                        onClick = { onQueryChange("") },
                        modifier = Modifier.size(38.dp),
                    ) {
                        Icon(
                            MimoIcons.Close,
                            contentDescription = "Очистить",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    OmniboxTrailing.SEARCH -> Row(
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TabCountBadge(count = tabCount, onClick = {})
                        Spacer(Modifier.width(4.dp))
                        Box(
                            modifier = Modifier.size(40.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                    OmniboxTrailing.PAGE -> Row(
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier.size(38.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        Box(
                            modifier = Modifier.size(38.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                BrowserIcons.Star,
                                contentDescription = "Закладка",
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OmniboxSuggestions(
    query: String,
    suggestions: List<OmniboxSuggestion>,
    onOpenSuggestion: (OmniboxSuggestion) -> Unit,
    onOpenUrl: (String) -> Unit,
) {
    Column(Modifier.fillMaxSize()) {
        Spacer(Modifier.height(18.dp))
        if (query.isBlank()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
            ) {
                MimoSectionLabel(
                    text = "Быстрый старт",
                    uppercase = false,
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    quickDestinations.take(2).forEach { destination ->
                        MimoChip(
                            label = destination.label,
                            selected = false,
                            onClick = { onOpenUrl(destination.url) },
                            leadingIcon = BrowserIcons.Globe,
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    quickDestinations.drop(2).forEach { destination ->
                        MimoChip(
                            label = destination.label,
                            selected = false,
                            onClick = { onOpenUrl(destination.url) },
                            leadingIcon = BrowserIcons.Globe,
                        )
                    }
                }
                Spacer(Modifier.height(22.dp))
            }
        }
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (suggestions.isEmpty()) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 26.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        BrowserArt(
                            kind = BrowserIllustration.GLOBE,
                            modifier = Modifier.width(190.dp),
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            if (query.isBlank()) "Начните вводить адрес или запрос" else "Ничего не найдено",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            if (query.isBlank()) {
                                "Mimo подскажет страницы из истории и закладок."
                            } else {
                                "Можно всё равно нажать «Найти» — мы поищем в интернете."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 32.dp, vertical = 6.dp),
                        )
                    }
                }
            } else {
                if (query.isBlank()) {
                    item {
                        MimoSectionLabel(
                            text = "Недавнее и закладки",
                            uppercase = false,
                            modifier = Modifier.padding(start = 4.dp, top = 4.dp, bottom = 6.dp),
                        )
                    }
                }
                itemsIndexed(
                    suggestions,
                    key = { _, suggestion -> suggestion.kind.name + suggestion.url + suggestion.title },
                ) { index, suggestion ->
                    SuggestionRow(
                        suggestion = suggestion,
                        query = query,
                        index = index,
                        onClick = { onOpenSuggestion(suggestion) },
                    )
                }
            }
        }
    }
}

@Composable
private fun SuggestionRow(
    suggestion: OmniboxSuggestion,
    query: String,
    index: Int,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val iconScale = remember { Animatable(0.62f) }
    LaunchedEffect(Unit) {
        iconScale.animateTo(
            targetValue = 1f,
            animationSpec = spring(
                dampingRatio = 0.38f,
                stiffness = Spring.StiffnessMedium,
            ),
        )
    }
    Surface(
        onClick = onClick,
        interactionSource = interaction,
        modifier = Modifier
            .fillMaxWidth()
            .staggeredReveal(
                index = index,
                baseDelayMs = 18,
                stepMs = 26,
                offsetY = 10.dp,
                maxStaggerIndex = 7,
            )
            .pressScale(interaction, 0.985f),
        shape = RoundedCornerShape(20.dp),
        color = Color.Transparent,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .graphicsLayer {
                        scaleX = iconScale.value
                        scaleY = iconScale.value
                    },
            ) {
                when (suggestion.kind) {
                    SuggestionKind.SEARCH -> {
                        Surface(
                            modifier = Modifier.size(40.dp),
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(MimoIcons.Search, contentDescription = null, modifier = Modifier.size(19.dp))
                            }
                        }
                    }
                    SuggestionKind.URL -> {
                        Surface(
                            modifier = Modifier.size(40.dp),
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(BrowserIcons.Globe, contentDescription = null, modifier = Modifier.size(20.dp))
                            }
                        }
                    }
                    SuggestionKind.BOOKMARK, SuggestionKind.HISTORY -> {
                        SiteBadge(url = suggestion.url, size = 40.dp)
                    }
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                if (suggestion.kind == SuggestionKind.SEARCH) {
                    Text(
                        text = buildAnnotatedString {
                            append("Искать ")
                            withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                                append("«${suggestion.title}»")
                            }
                        },
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        "в ${suggestion.subtitle}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    Text(
                        text = highlightedMatch(
                            text = suggestion.title.ifBlank { suggestion.subtitle },
                            query = query,
                            color = MaterialTheme.colorScheme.primary,
                        ),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (suggestion.kind == SuggestionKind.BOOKMARK) {
                            Icon(
                                BrowserIcons.StarFilled,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(10.dp),
                            )
                            Spacer(Modifier.width(4.dp))
                        }
                        Text(
                            suggestion.subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            Icon(
                BrowserIcons.ArrowForward,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

private fun highlightedMatch(
    text: String,
    query: String,
    color: Color,
): AnnotatedString {
    val term = query.trim()
    if (term.isEmpty()) return AnnotatedString(text)
    val start = text.indexOf(term, ignoreCase = true)
    if (start < 0) return AnnotatedString(text)
    return buildAnnotatedString {
        append(text.substring(0, start))
        withStyle(
            SpanStyle(
                color = color,
                fontWeight = FontWeight.SemiBold,
            ),
        ) {
            append(text.substring(start, start + term.length))
        }
        append(text.substring(start + term.length))
    }
}
