package app.mimo.browser.ui.browser

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.mimo.browser.ui.LocalMimoHaptics
import app.mimo.browser.ui.components.MimoBackdrop
import app.mimo.browser.ui.components.MimoIcons
import app.mimo.browser.ui.components.MimoLogo
import app.mimo.browser.ui.components.MimoScreenHeader
import app.mimo.browser.ui.components.paperRim
import app.mimo.browser.ui.components.pressScale
import app.mimo.browser.ui.components.staggeredReveal
import app.mimo.browser.ui.theme.MimoRadii
import app.mimo.browser.web.TabState
import app.mimo.browser.web.UrlKit

@Composable
fun BrowserTabsScreen(
    tabs: List<TabState>,
    activeId: Long?,
    onSelect: (Long) -> Unit,
    onClose: (Long) -> Unit,
    onNewTab: () -> Unit,
    onNewPrivateTab: () -> Unit,
    onCloseAll: () -> Unit,
    onDismiss: () -> Unit,
) {
    var confirmCloseAll by remember { mutableStateOf(false) }
    var listMode by remember { mutableStateOf(false) }
    MimoBackdrop {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
        ) {
            MimoScreenHeader(
                title = "Вкладки",
                subtitle = pluralTabs(tabs.size),
                onBack = onDismiss,
                backContentDescription = "Закрыть",
            ) {
                IconButton(
                    onClick = { listMode = !listMode },
                    modifier = Modifier.size(36.dp),
                ) {
                    Icon(
                        if (listMode) MimoIcons.GridView else MimoIcons.ViewAgenda,
                        contentDescription = if (listMode) {
                            "Показать сеткой"
                        } else {
                            "Показать списком"
                        },
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(19.dp),
                    )
                }
                IconButton(onClick = onNewPrivateTab, modifier = Modifier.size(36.dp)) {
                    Icon(
                        MimoIcons.VisibilityOff,
                        contentDescription = "Новая вкладка инкогнито",
                        tint = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.size(19.dp),
                    )
                }
                IconButton(onClick = onNewTab, modifier = Modifier.size(36.dp)) {
                    Icon(
                        MimoIcons.Add,
                        contentDescription = "Новая вкладка",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp),
                    )
                }
                if (tabs.size > 1) {
                    IconButton(
                        onClick = { confirmCloseAll = true },
                        modifier = Modifier.size(36.dp),
                    ) {
                        Icon(
                            MimoIcons.DeleteSweep,
                            contentDescription = "Закрыть все",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
            if (listMode) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 8.dp,
                        bottom = 32.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    item(key = "new-tab") {
                        NewTabRow(onClick = onNewTab)
                    }
                    items(tabs, key = { it.id }) { tab ->
                        TabListRow(
                            tab = tab,
                            active = tab.id == activeId,
                            modifier = Modifier.animateItem(),
                            onClick = { onSelect(tab.id) },
                            onClose = { onClose(tab.id) },
                        )
                    }
                    item(key = "tip") {
                        TabsTip()
                    }
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 8.dp,
                        bottom = 32.dp,
                    ),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item(key = "new-tab") {
                        NewTabCard(onClick = onNewTab)
                    }
                    itemsIndexed(
                        items = tabs,
                        key = { _, tab -> tab.id },
                    ) { index, tab ->
                        TabCard(
                            tab = tab,
                            active = tab.id == activeId,
                            revealIndex = index + 1,
                            modifier = Modifier.animateItem(),
                            onClick = { onSelect(tab.id) },
                            onClose = { onClose(tab.id) },
                        )
                    }
                    item(
                        key = "tip",
                        span = { GridItemSpan(maxLineSpan) },
                    ) {
                        TabsTip()
                    }
                }
            }
        }
    }

    if (confirmCloseAll) {
        AlertDialog(
            onDismissRequest = { confirmCloseAll = false },
            title = { Text("Закрыть все вкладки?") },
            text = { Text("Останется одна пустая вкладка. Историю это не затронет.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmCloseAll = false
                    onCloseAll()
                }) { Text("Закрыть") }
            },
            dismissButton = {
                TextButton(onClick = { confirmCloseAll = false }) { Text("Отмена") }
            },
        )
    }
}

private fun pluralTabs(count: Int): String = when {
    count % 10 == 1 && count % 100 != 11 -> "$count вкладка"
    count % 10 in 2..4 && count % 100 !in 12..14 -> "$count вкладки"
    else -> "$count вкладок"
}

@Composable
private fun TabCard(
    tab: TabState,
    active: Boolean,
    revealIndex: Int,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onClose: () -> Unit,
) {
    val haptics = LocalMimoHaptics.current
    val interaction = remember { MutableInteractionSource() }
    val accent = if (tab.isPrivate) {
        MaterialTheme.colorScheme.tertiary
    } else {
        MaterialTheme.colorScheme.primary
    }
    Surface(
        onClick = {
            haptics.tap()
            onClick()
        },
        interactionSource = interaction,
        modifier = modifier
            .staggeredReveal(
                index = revealIndex,
                baseDelayMs = 30,
                stepMs = 26,
                offsetY = 16.dp,
            )
            .fillMaxWidth()
            .height(150.dp)
            .pressScale(interaction, 0.97f),
        shape = RoundedCornerShape(MimoRadii.medium),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = if (active) {
            BorderStroke(2.dp, accent)
        } else {
            BorderStroke(
                1.dp,
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.18f),
            )
        },
    ) {
        Column(
            modifier = Modifier
                .paperRim()
                .fillMaxSize()
                .padding(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(78.dp),
            ) {
                TabPreview(
                    tab = tab,
                    active = active,
                    modifier = Modifier.fillMaxSize(),
                )
                Surface(
                    onClick = {
                        haptics.tap()
                        onClose()
                    },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .size(26.dp),
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.9f),
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            MimoIcons.Close,
                            contentDescription = "Закрыть вкладку",
                            modifier = Modifier.size(13.dp),
                        )
                    }
                }
                if (active) {
                    MimoLogo(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(8.dp)
                            .size(14.dp),
                        color = accent,
                        accent = MaterialTheme.colorScheme.secondary,
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = if (tab.isHome) "Главная" else tab.displayTitle,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = if (active) FontWeight.Bold else FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = if (tab.isHome) {
                    if (tab.isPrivate) "инкогнито · адресная строка" else "адресная строка ждёт"
                } else {
                    buildString {
                        if (tab.isPrivate) append("инкогнито · ")
                        append(UrlKit.host(tab.url))
                    }
                },
                style = MaterialTheme.typography.labelSmall,
                color = if (tab.isPrivate) {
                    MaterialTheme.colorScheme.tertiary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun TabListRow(
    tab: TabState,
    active: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onClose: () -> Unit,
) {
    val haptics = LocalMimoHaptics.current
    val interaction = remember { MutableInteractionSource() }
    val accent = if (tab.isPrivate) {
        MaterialTheme.colorScheme.tertiary
    } else {
        MaterialTheme.colorScheme.primary
    }
    Surface(
        onClick = {
            haptics.tap()
            onClick()
        },
        interactionSource = interaction,
        modifier = modifier
            .fillMaxWidth()
            .height(64.dp)
            .pressScale(interaction, 0.98f),
        shape = RoundedCornerShape(MimoRadii.medium),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = if (active) {
            BorderStroke(2.dp, accent)
        } else {
            BorderStroke(
                1.dp,
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.18f),
            )
        },
    ) {
        Row(
            modifier = Modifier
                .paperRim()
                .fillMaxSize()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TabPreview(
                tab = tab,
                active = active,
                compact = true,
                modifier = Modifier
                    .width(58.dp)
                    .height(44.dp),
            )
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    if (tab.isHome) "Главная" else tab.displayTitle,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = if (active) FontWeight.Bold else FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(1.dp))
                Text(
                    if (tab.isHome) {
                        if (tab.isPrivate) "инкогнито" else "адресная строка"
                    } else {
                        UrlKit.host(tab.url)
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (tab.isPrivate) {
                        MaterialTheme.colorScheme.tertiary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (tab.isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(14.dp),
                    strokeWidth = 1.8.dp,
                    color = accent,
                )
            } else if (active) {
                MimoLogo(
                    modifier = Modifier.size(12.dp),
                    color = accent,
                    accent = MaterialTheme.colorScheme.secondary,
                )
            }
            IconButton(
                onClick = {
                    haptics.tap()
                    onClose()
                },
                modifier = Modifier.size(32.dp),
            ) {
                Icon(
                    MimoIcons.Close,
                    contentDescription = "Закрыть вкладку",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(15.dp),
                )
            }
        }
    }
}

@Composable
private fun TabPreview(
    tab: TabState,
    active: Boolean,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    val private = tab.isPrivate
    val container = if (private) {
        MaterialTheme.colorScheme.tertiaryContainer
    } else {
        MaterialTheme.colorScheme.primaryContainer
    }
    val content = if (private) {
        MaterialTheme.colorScheme.onTertiaryContainer
    } else {
        MaterialTheme.colorScheme.onPrimaryContainer
    }
    val accent = if (private) {
        MaterialTheme.colorScheme.tertiary
    } else {
        MaterialTheme.colorScheme.primary
    }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(if (compact) 12.dp else MimoRadii.small))
            .background(
                Brush.linearGradient(
                    listOf(
                        container.copy(alpha = if (active) 0.95f else 0.8f),
                        MaterialTheme.colorScheme.surfaceContainerHigh,
                    ),
                ),
            ),
    ) {
        if (tab.isHome) {
            MimoLogo(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(if (compact) 22.dp else 34.dp),
                color = content,
                accent = MaterialTheme.colorScheme.secondary,
            )
        } else if (tab.favicon != null) {
            Image(
                bitmap = tab.favicon.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(if (compact) 22.dp else 34.dp),
            )
        } else {
            Text(
                text = UrlKit.monogram(tab.url),
                style = MaterialTheme.typography.titleLarge.copy(
                    fontSize = if (compact) 18.sp else 34.sp,
                    fontWeight = FontWeight.Bold,
                ),
                color = content.copy(alpha = 0.35f),
                modifier = Modifier.align(Alignment.Center),
            )
        }
        if (!compact) {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(10.dp)
                    .fillMaxWidth(0.56f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(content.copy(alpha = 0.10f)),
                )
                Box(
                    Modifier
                        .fillMaxWidth(0.7f)
                        .height(3.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(content.copy(alpha = 0.08f)),
                )
            }
        }
        if (private) {
            Surface(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(6.dp)
                    .size(if (compact) 20.dp else 24.dp),
                shape = CircleShape,
                color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.95f),
                contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        MimoIcons.VisibilityOff,
                        contentDescription = "Инкогнито",
                        modifier = Modifier.size(if (compact) 12.dp else 14.dp),
                    )
                }
            }
        }
        if (tab.isLoading) {
            LinearProgressIndicator(
                progress = { (tab.progress / 100f).coerceIn(0f, 1f) },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(2.dp),
                color = accent,
                trackColor = Color.Transparent,
            )
        }
    }
}

@Composable
private fun NewTabCard(onClick: () -> Unit) {
    val haptics = LocalMimoHaptics.current
    val interaction = remember { MutableInteractionSource() }
    Surface(
        onClick = {
            haptics.press()
            onClick()
        },
        interactionSource = interaction,
        modifier = Modifier
            .fillMaxWidth()
            .height(150.dp)
            .pressScale(interaction, 0.95f),
        shape = RoundedCornerShape(MimoRadii.medium),
        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.06f),
        border = BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.primary.copy(alpha = 0.18f),
        ),
    ) {
        Column(
            modifier = Modifier
                .paperRim()
                .fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Surface(
                modifier = Modifier.size(50.dp),
                shape = RoundedCornerShape(MimoRadii.small),
                color = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        MimoIcons.Add,
                        contentDescription = null,
                        modifier = Modifier.size(24.dp),
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                "Новая вкладка",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

@Composable
private fun NewTabRow(onClick: () -> Unit) {
    val haptics = LocalMimoHaptics.current
    val interaction = remember { MutableInteractionSource() }
    Surface(
        onClick = {
            haptics.press()
            onClick()
        },
        interactionSource = interaction,
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .pressScale(interaction, 0.98f),
        shape = RoundedCornerShape(MimoRadii.medium),
        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.06f),
    ) {
        Row(
            modifier = Modifier
                .paperRim()
                .fillMaxSize()
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                modifier = Modifier.size(32.dp),
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        MimoIcons.Add,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Text(
                "Новая вкладка",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

@Composable
private fun TabsTip() {
    Text(
        text = "Закрытые страницы остаются в истории — их можно открыть в библиотеке.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
        textAlign = TextAlign.Center,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 18.dp),
    )
}
