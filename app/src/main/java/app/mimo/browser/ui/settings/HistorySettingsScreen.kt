package app.mimo.browser.ui.settings

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.mimo.browser.ui.theme.MimoRadii
import app.mimo.browser.data.HistoryEntity
import app.mimo.browser.ui.LocalMimoHaptics
import app.mimo.browser.ui.components.MimoBackdrop
import app.mimo.browser.ui.components.MimoIcons
import app.mimo.browser.ui.components.MimoScreenHeader
import app.mimo.browser.ui.components.MimoSectionLabel
import app.mimo.browser.ui.components.SiteBadge
import app.mimo.browser.ui.components.paperRim
import app.mimo.browser.ui.components.pressScale
import app.mimo.browser.ui.util.dateGroupLabel
import app.mimo.browser.ui.util.pluralRu
import app.mimo.browser.ui.util.formatShortDate
import app.mimo.browser.ui.util.formatTime
import app.mimo.browser.web.UrlKit

@Composable
fun HistorySettingsScreen(
    history: List<HistoryEntity>,
    onBack: () -> Unit,
    onOpen: (String) -> Unit,
    onDelete: (HistoryEntity) -> Unit,
    onClear: () -> Unit,
) {
    val haptics = LocalMimoHaptics.current
    var confirmClear by remember { mutableStateOf(false) }
    val groups = remember(history) {
        history.groupBy { dateGroupLabel(it.visitedAt) }.toList()
    }
    MimoBackdrop {
        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            MimoScreenHeader(
                title = "История",
                subtitle = if (history.isEmpty()) {
                    "пусто"
                } else {
                    "${history.size} ${pluralRu(history.size, "посещение", "посещения", "посещений")}"
                },
                onBack = onBack,
            ) {
                if (history.isNotEmpty()) {
                    IconButton(
                        onClick = {
                            haptics.tap()
                            confirmClear = true
                        },
                        modifier = Modifier.size(44.dp),
                    ) {
                        Icon(
                            MimoIcons.DeleteSweep,
                            contentDescription = "Очистить историю",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
            if (history.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            MimoIcons.History,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                            modifier = Modifier.size(42.dp),
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            "Здесь пока пусто",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            "Посещения страниц появятся здесь.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    groups.forEach { (label, entries) ->
                        item(key = "section-$label") {
                            MimoSectionLabel(
                                text = label,
                                uppercase = false,
                                modifier = Modifier.padding(start = 4.dp, top = 10.dp, bottom = 4.dp),
                            )
                        }
                        items(entries, key = { "h-${it.id}" }) { entry ->
                            HistoryEntryRow(
                                entry = entry,
                                onOpen = { onOpen(entry.url) },
                                onDelete = { onDelete(entry) },
                                modifier = Modifier.animateItem(),
                            )
                        }
                    }
                }
            }
        }
    }
    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("Очистить историю?") },
            text = { Text("Все посещения исчезнут. Это действие нельзя отменить.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmClear = false
                    onClear()
                }) { Text("Очистить") }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) { Text("Отмена") }
            },
        )
    }
}

@Composable
private fun HistoryEntryRow(
    entry: HistoryEntity,
    onOpen: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    Surface(
        onClick = onOpen,
        interactionSource = interaction,
        modifier = modifier
            .fillMaxWidth()
            .pressScale(interaction, 0.985f),
        shape = RoundedCornerShape(MimoRadii.medium),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.18f),
        ),
    ) {
        Row(
            modifier = Modifier
                .paperRim()
                .padding(start = 10.dp, top = 9.dp, bottom = 9.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SiteBadge(url = entry.url, size = 40.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    entry.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    buildString {
                        append(UrlKit.host(entry.url))
                        append(" · ")
                        append(formatTime(entry.visitedAt))
                        if (!dateGroupLabel(entry.visitedAt).equals("Сегодня", true)) {
                            append(", ")
                            append(formatShortDate(entry.visitedAt))
                        }
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(onClick = onDelete, modifier = Modifier.size(36.dp)) {
                Icon(
                    MimoIcons.Close,
                    contentDescription = "Удалить",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier.size(15.dp),
                )
            }
        }
    }
}
