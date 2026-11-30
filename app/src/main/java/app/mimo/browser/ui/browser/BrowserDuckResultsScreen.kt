package app.mimo.browser.ui.browser

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.mimo.browser.ui.theme.MimoRadii
import app.mimo.browser.search.DuckResult
import app.mimo.browser.search.DuckSearchState
import app.mimo.browser.ui.LocalMimoHaptics
import app.mimo.browser.ui.components.BrowserIcons
import app.mimo.browser.ui.components.MimoBackdrop
import app.mimo.browser.ui.components.MimoIcons
import app.mimo.browser.ui.components.SiteBadge
import app.mimo.browser.ui.components.paperRim
import app.mimo.browser.ui.components.pressScale
import app.mimo.browser.ui.components.staggeredReveal
import app.mimo.browser.web.UrlKit

@Composable
fun BrowserDuckResultsScreen(
    state: DuckSearchState,
    tabCount: Int,
    onBack: () -> Unit,
    onTabs: () -> Unit,
    onEditQuery: (String) -> Unit,
    onOpenResult: (String) -> Unit,
    onRetry: () -> Unit,
    onLoadMore: () -> Unit,
    onOpenFallback: () -> Unit,
) {
    MimoBackdrop {
        Column(Modifier.fillMaxSize()) {
            ResultsHeader(
                state = state,
                tabCount = tabCount,
                onBack = onBack,
                onTabs = onTabs,
                onEditQuery = { onEditQuery(state.query) },
                onRetry = onRetry,
            )
            Box(
                Modifier
                    .fillMaxWidth()
                    .weight(1f),
            ) {
                when (state) {
                    is DuckSearchState.Loading -> LoadingBody()
                    is DuckSearchState.Failed -> ErrorBody(
                        onRetry = onRetry,
                        onOpenFallback = onOpenFallback,
                    )
                    is DuckSearchState.Ready -> {
                        if (state.results.isEmpty()) {
                            EmptyBody(
                                query = state.query,
                                onEditQuery = { onEditQuery(state.query) },
                                onOpenFallback = onOpenFallback,
                            )
                        } else {
                            ResultsList(
                                results = state.results,
                                hasMore = state.nextPage != null,
                                loadingMore = state.loadingMore,
                                moreFailed = state.moreFailed,
                                onLoadMore = onLoadMore,
                                onOpenResult = onOpenResult,
                                onEditQuery = { onEditQuery(state.query) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ResultsHeader(
    state: DuckSearchState,
    tabCount: Int,
    onBack: () -> Unit,
    onTabs: () -> Unit,
    onEditQuery: () -> Unit,
    onRetry: () -> Unit,
) {
    val haptics = LocalMimoHaptics.current
    val loading = state is DuckSearchState.Loading
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .height(64.dp),
        shape = RoundedCornerShape(MimoRadii.medium),
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.96f),
        shadowElevation = 4.dp,
    ) {
        Row(
            modifier = Modifier
                .paperRim()
                .fillMaxSize()
                .padding(start = 2.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = {
                    haptics.tap()
                    onBack()
                },
                modifier = Modifier.size(40.dp),
            ) {
                Icon(
                    MimoIcons.ArrowBack,
                    contentDescription = "Назад",
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(20.dp),
                )
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(MimoRadii.small))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) {
                        haptics.tap()
                        onEditQuery()
                    }
                    .padding(horizontal = 4.dp, vertical = 6.dp),
            ) {
                Text(
                    state.query,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(1.dp))
                Text(
                    summaryLabel(state),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(
                onClick = {
                    haptics.tap()
                    onEditQuery()
                },
                modifier = Modifier.size(36.dp),
            ) {
                Icon(
                    MimoIcons.Edit,
                    contentDescription = "Изменить запрос",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(17.dp),
                )
            }
            TabCountBadge(count = tabCount, onClick = onTabs)
            IconButton(
                onClick = {
                    if (!loading) {
                        haptics.tap()
                        onRetry()
                    }
                },
                enabled = !loading,
                modifier = Modifier.size(40.dp),
            ) {
                if (loading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.primary,
                    )
                } else {
                    Icon(
                        BrowserIcons.Refresh,
                        contentDescription = "Обновить выдачу",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(19.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun LoadingBody() {
    val transition = rememberInfiniteTransition(label = "searchShimmer")
    val shift by transition.animateFloat(
        initialValue = -0.35f,
        targetValue = 1.35f,
        animationSpec = infiniteRepeatable(
            animation = tween(1300, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "searchShimmerShift",
    )
    val base = MaterialTheme.colorScheme.surfaceContainerHigh
    val highlight = MaterialTheme.colorScheme.surfaceBright
    val brush = Brush.linearGradient(
        colors = listOf(base, highlight, base),
        start = Offset(shift * 900f, 0f),
        end = Offset(shift * 900f + 320f, 320f),
    )
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(top = 10.dp),
    ) {
        repeat(4) { index ->
            SkeletonResultRow(
                brush = brush,
                showDivider = index < 3,
            )
        }
    }
}

@Composable
private fun SkeletonResultRow(
    brush: Brush,
    showDivider: Boolean,
) {
    Column(Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(brush),
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Box(
                    Modifier
                        .fillMaxWidth(0.58f)
                        .height(14.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .background(brush),
                )
                Spacer(Modifier.height(6.dp))
                Box(
                    Modifier
                        .fillMaxWidth(0.32f)
                        .height(10.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(brush),
                )
                Spacer(Modifier.height(10.dp))
                Box(
                    Modifier
                        .fillMaxWidth(0.94f)
                        .height(10.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(brush),
                )
                Spacer(Modifier.height(5.dp))
                Box(
                    Modifier
                        .fillMaxWidth(0.72f)
                        .height(10.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(brush),
                )
            }
        }
        if (showDivider) {
            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.22f),
                modifier = Modifier.padding(start = 60.dp, end = 16.dp),
            )
        }
    }
}

@Composable
private fun ErrorBody(
    onRetry: () -> Unit,
    onOpenFallback: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 28.dp, vertical = 40.dp)
            .staggeredReveal(index = 0, offsetY = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            "Не удалось получить выдачу",
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            "DuckDuckGo не ответил. Можно повторить или открыть его страницу.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(18.dp))
        Surface(
            onClick = onRetry,
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
        ) {
            Text(
                "Повторить",
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
            )
        }
        Spacer(Modifier.height(8.dp))
        Surface(
            onClick = onOpenFallback,
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            contentColor = MaterialTheme.colorScheme.onSurface,
            border = BorderStroke(
                1.dp,
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
            ),
        ) {
            Text(
                "Открыть DuckDuckGo",
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
            )
        }
    }
}

@Composable
private fun EmptyBody(
    query: String,
    onEditQuery: () -> Unit,
    onOpenFallback: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 28.dp, vertical = 40.dp)
            .staggeredReveal(index = 0, offsetY = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            "Ничего не найдено",
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            "По запросу «$query» DuckDuckGo ничего не вернул.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(18.dp))
        Surface(
            onClick = onEditQuery,
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
        ) {
            Text(
                "Изменить запрос",
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
            )
        }
        Spacer(Modifier.height(8.dp))
        Surface(
            onClick = onOpenFallback,
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            contentColor = MaterialTheme.colorScheme.onSurface,
            border = BorderStroke(
                1.dp,
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
            ),
        ) {
            Text(
                "Открыть DuckDuckGo",
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
            )
        }
    }
}

@Composable
private fun ResultsList(
    results: List<DuckResult>,
    hasMore: Boolean,
    loadingMore: Boolean,
    moreFailed: Boolean,
    onLoadMore: () -> Unit,
    onOpenResult: (String) -> Unit,
    onEditQuery: () -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 4.dp, bottom = 118.dp),
    ) {
        itemsIndexed(results, key = { _, result -> result.url }) { index, result ->
            DuckResultRow(
                result = result,
                index = index,
                showDivider = index < results.lastIndex,
                onClick = { onOpenResult(result.url) },
            )
        }
        item(key = "footer") {
            ResultsFooter(
                count = results.size,
                hasMore = hasMore,
                loadingMore = loadingMore,
                moreFailed = moreFailed,
                onLoadMore = onLoadMore,
                onEditQuery = onEditQuery,
            )
        }
    }
}

@Composable
private fun DuckResultRow(
    result: DuckResult,
    index: Int,
    showDivider: Boolean,
    onClick: () -> Unit,
) {
    val haptics = LocalMimoHaptics.current
    val host = result.displayUrl.ifBlank { UrlKit.host(result.url) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .staggeredReveal(
                index = index,
                baseDelayMs = 30,
                stepMs = 20,
                offsetY = 10.dp,
                maxStaggerIndex = 8,
            )
            .clickable {
                haptics.tap()
                onClick()
            },
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
        ) {
            SiteBadge(url = result.url, size = 32.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    result.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    host,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (result.snippet.isNotBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        result.snippet,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        if (showDivider) {
            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.22f),
                modifier = Modifier.padding(start = 60.dp, end = 16.dp),
            )
        }
    }
}

@Composable
private fun ResultsFooter(
    count: Int,
    hasMore: Boolean,
    loadingMore: Boolean,
    moreFailed: Boolean,
    onLoadMore: () -> Unit,
    onEditQuery: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        when {
            loadingMore -> Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    "Загружаем ещё…",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            moreFailed -> {
                Text(
                    "Не удалось загрузить ещё",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "Проверьте соединение и попробуйте снова.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = onLoadMore) {
                        Text("Повторить", style = MaterialTheme.typography.labelLarge)
                    }
                    TextButton(onClick = onEditQuery) {
                        Text("Новый запрос", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
            hasMore -> {
                Text(
                    "Показаны ${resultsLabel(count)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(4.dp))
                TextButton(onClick = onLoadMore) {
                    Icon(
                        MimoIcons.ArrowDownward,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("Показать ещё", style = MaterialTheme.typography.labelLarge)
                }
            }
            else -> {
                Text(
                    "Это все результаты",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                TextButton(onClick = onEditQuery) {
                    Text("Новый запрос", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

private fun summaryLabel(state: DuckSearchState): String = when (state) {
    is DuckSearchState.Loading -> "DuckDuckGo · ищем…"
    is DuckSearchState.Failed -> "DuckDuckGo · ошибка"
    is DuckSearchState.Ready -> if (state.results.isEmpty()) {
        "DuckDuckGo · ничего не найдено"
    } else {
        "DuckDuckGo · ${resultsLabel(state.results.size)}"
    }
}

private fun resultsLabel(count: Int): String = when {
    count % 10 == 1 && count % 100 != 11 -> "$count результат"
    count % 10 in 2..4 && count % 100 !in 12..14 -> "$count результата"
    else -> "$count результатов"
}
