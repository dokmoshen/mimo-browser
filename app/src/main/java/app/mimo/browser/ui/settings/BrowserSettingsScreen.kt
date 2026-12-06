package app.mimo.browser.ui.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import app.mimo.browser.BuildConfig
import app.mimo.browser.preferences.BrowserSettings
import app.mimo.browser.preferences.DesignLanguage
import app.mimo.browser.preferences.SearchEngine
import app.mimo.browser.preferences.ThemeMode
import app.mimo.browser.ui.LocalMimoHaptics
import app.mimo.browser.ui.components.AnimatedMimoMark
import app.mimo.browser.ui.components.BrowserIcons
import app.mimo.browser.ui.components.MimoBackdrop
import app.mimo.browser.ui.components.MimoChip
import app.mimo.browser.ui.components.MimoIcons
import app.mimo.browser.ui.components.MimoLogo
import app.mimo.browser.ui.components.MimoScreenHeader
import app.mimo.browser.ui.components.MimoSwitch
import app.mimo.browser.ui.components.SectionHeader
import app.mimo.browser.ui.components.backdropBottomColor
import app.mimo.browser.ui.components.backdropTopColor
import app.mimo.browser.ui.components.paperRim
import app.mimo.browser.ui.components.pressScale
import app.mimo.browser.ui.displayName
import app.mimo.browser.ui.theme.MimoRadii
import app.mimo.browser.ui.theme.LocalDesignProgress
import app.mimo.browser.ui.theme.LocalMimoTextAlpha
import app.mimo.browser.ui.util.pluralRu
import app.mimo.browser.data.HistoryEntity
import app.mimo.browser.update.UpdateChecker
import app.mimo.browser.update.UpdateInfo
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class ClearTarget { BOOKMARKS, DOWNLOADS, WEB_DATA }

@Composable
fun BrowserSettingsScreen(
    settings: BrowserSettings,
    history: List<HistoryEntity>,
    historyCount: Int,
    bookmarkCount: Int,
    downloadCount: Int,
    onOpenHistory: (String) -> Unit,
    onDeleteHistory: (HistoryEntity) -> Unit,
    onBack: () -> Unit,
    onTheme: (ThemeMode) -> Unit,
    onDynamicColor: (Boolean) -> Unit,
    onDesignLanguage: (DesignLanguage) -> Unit,
    onSearchEngine: (SearchEngine) -> Unit,
    onJavascript: (Boolean) -> Unit,
    onDesktopMode: (Boolean) -> Unit,
    onInterfaceBlur: (Boolean) -> Unit,
    onClearHistory: () -> Unit,
    onClearBookmarks: () -> Unit,
    onClearDownloads: () -> Unit,
    onClearWebData: () -> Unit,
) {
    var clearTarget by remember { mutableStateOf<ClearTarget?>(null) }
    var showHistory by remember { mutableStateOf(false) }
    val haptics = LocalMimoHaptics.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var updateChecking by remember { mutableStateOf(false) }
    var updateInfo by remember { mutableStateOf<UpdateInfo?>(null) }
    var updateStatus by remember { mutableStateOf<String?>(null) }
    var updateDownloading by remember { mutableStateOf(false) }
    var updateProgress by remember { mutableFloatStateOf(0f) }
    var updateError by remember { mutableStateOf<String?>(null) }
    var updateReady by remember { mutableStateOf(false) }
    var updateFile by remember { mutableStateOf<File?>(null) }
    var updateInstallAllowed by remember { mutableStateOf(UpdateChecker.canInstall(context)) }
    var updateDownloadJob by remember { mutableStateOf<Job?>(null) }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        updateInstallAllowed = UpdateChecker.canInstall(context)
    }

    fun checkForUpdates() {
        if (updateChecking || updateDownloading) return
        updateChecking = true
        updateStatus = null
        updateError = null
        scope.launch {
            try {
                val info = UpdateChecker.check(BuildConfig.VERSION_NAME)
                if (info == null) {
                    updateStatus = "У вас последняя версия."
                } else {
                    updateInfo = info
                    updateFile = null
                    updateReady = false
                    updateProgress = 0f
                    updateError = null
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                updateStatus = "Не удалось проверить обновления."
                updateError = error.message
            } finally {
                updateChecking = false
            }
        }
    }

    fun downloadUpdate() {
        val info = updateInfo ?: return
        if (updateDownloading) return
        updateDownloading = true
        updateReady = false
        updateProgress = 0f
        updateError = null
        updateDownloadJob = scope.launch {
            try {
                val file = UpdateChecker.download(context, info) { downloaded, total ->
                    if (total > 0) {
                        withContext(Dispatchers.Main) {
                            updateProgress = (downloaded.toFloat() / total).coerceIn(0f, 1f)
                        }
                    }
                }
                updateFile = file
                updateReady = true
                updateStatus = "Обновление готово к установке."
                if (UpdateChecker.install(context, file)) {
                    updateInfo = null
                    updateFile = null
                    updateReady = false
                    updateStatus = null
                } else {
                    updateInstallAllowed = false
                    updateError = "Разрешите установку из этого источника и вернитесь в Mimo Browser."
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                updateError = when {
                    error.message?.contains("Checksum", ignoreCase = true) == true ->
                        "Файл обновления повреждён."
                    error.message?.contains("Signature", ignoreCase = true) == true ->
                        "Подпись обновления не совпадает."
                    error.message?.contains("package", ignoreCase = true) == true ->
                        "Это обновление для другой версии приложения."
                    else -> "Не удалось скачать обновление."
                }
                updateReady = false
            } finally {
                updateDownloading = false
                updateDownloadJob = null
            }
        }
    }

    fun installDownloaded() {
        val file = updateFile ?: return
        if (UpdateChecker.install(context, file)) {
            updateInfo = null
            updateFile = null
            updateReady = false
            updateStatus = null
        } else {
            updateInstallAllowed = false
            updateError = "Разрешите установку из этого источника и вернитесь в Mimo Browser."
        }
    }

    fun dismissUpdate() {
        updateDownloadJob?.cancel()
        updateDownloadJob = null
        updateDownloading = false
        updateInfo = null
        updateFile = null
        updateReady = false
        updateProgress = 0f
        updateError = null
    }

    if (showHistory) {
        HistorySettingsScreen(
            history = history,
            onBack = { showHistory = false },
            onOpen = onOpenHistory,
            onDelete = onDeleteHistory,
            onClear = onClearHistory,
        )
        return
    }

    MimoBackdrop {
        val density = LocalDensity.current
        val statusTop = with(density) {
            WindowInsets.statusBars.getTop(density).toDp()
        }
        val navBottom = with(density) {
            WindowInsets.navigationBars.getBottom(density).toDp()
        }
        val headerHeight = statusTop + 56.dp
        val designProgress = LocalDesignProgress.current
        val topBase = lerp(backdropTopColor(), MaterialTheme.colorScheme.background, designProgress)
        val bottomBase = lerp(backdropBottomColor(), MaterialTheme.colorScheme.background, designProgress)
        Box(Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(
                        start = 16.dp,
                        end = 16.dp,
                        top = headerHeight + 4.dp,
                        bottom = navBottom + 24.dp,
                    ),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SettingsChapter("01", "Оформление", "Тема, цвет и материал")
                SettingsCard {
                    Text(
                        "Тема",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ThemeChip("Системная", settings.themeMode == ThemeMode.SYSTEM) {
                            onTheme(ThemeMode.SYSTEM)
                        }
                        ThemeChip("Светлая", settings.themeMode == ThemeMode.LIGHT) {
                            onTheme(ThemeMode.LIGHT)
                        }
                        ThemeChip("Тёмная", settings.themeMode == ThemeMode.DARK) {
                            onTheme(ThemeMode.DARK)
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    AnimatedVisibility(
                        visible = settings.designLanguage == DesignLanguage.EXPRESSIVE,
                        enter = fadeIn(tween(180)) + expandVertically(
                            animationSpec = tween(240, easing = FastOutSlowInEasing),
                        ),
                        exit = fadeOut(tween(120)) + shrinkVertically(
                            animationSpec = tween(200, easing = FastOutSlowInEasing),
                        ),
                    ) {
                        SettingSwitchRow(
                            title = "Динамические цвета",
                            subtitle = "Подстраивать палитру под обои",
                            checked = settings.dynamicColor,
                            onCheckedChange = onDynamicColor,
                            icon = MimoIcons.Palette,
                        )
                    }
                    SettingSwitchRow(
                        title = "Стеклянные поверхности",
                        subtitle = "Мягкие полупрозрачные панели",
                        checked = settings.interfaceBlur,
                        onCheckedChange = onInterfaceBlur,
                        icon = MimoIcons.BlurOn,
                    )
                }
                SettingsChapter("02", "Язык дизайна", "Характер интерфейса")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    DesignCard(
                        title = "Expressive",
                        subtitle = "Тёплая бумага, мягкие формы, пружины.",
                        selected = settings.designLanguage == DesignLanguage.EXPRESSIVE,
                        onClick = { onDesignLanguage(DesignLanguage.EXPRESSIVE) },
                        modifier = Modifier.weight(1f),
                    )
                    DesignCard(
                        title = "Nothing",
                        subtitle = "Монохром, красный акцент, точка.",
                        selected = settings.designLanguage == DesignLanguage.NOTHING,
                        onClick = { onDesignLanguage(DesignLanguage.NOTHING) },
                        modifier = Modifier.weight(1f),
                    )
                }
                SettingsChapter("03", "Просмотр", "Поиск и поведение страниц")
                SettingsCard {
                    Text(
                        "Поиск по умолчанию",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(Modifier.height(10.dp))
                    SearchEngine.entries.toList().chunked(2).forEach { row ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            row.forEach { engine ->
                                SearchEngineChip(
                                    engine = engine,
                                    selected = settings.searchEngine == engine,
                                    onClick = { onSearchEngine(engine) },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            if (row.size == 1) Spacer(Modifier.weight(1f))
                        }
                        Spacer(Modifier.height(8.dp))
                    }
                    SettingSwitchRow(
                        title = "JavaScript",
                        subtitle = "Без него часть сайтов не работает",
                        checked = settings.javascriptEnabled,
                        onCheckedChange = onJavascript,
                        icon = BrowserIcons.Globe,
                    )
                    SettingSwitchRow(
                        title = "Версия для компьютера",
                        subtitle = "Открывать сайты в настольном виде",
                        checked = settings.desktopMode,
                        onCheckedChange = onDesktopMode,
                        icon = BrowserIcons.Desktop,
                    )
                }
                SettingsChapter("04", "Данные", "История, закладки и файлы")
                SettingsCard {
                    SettingActionRow(
                        title = "История",
                        subtitle = if (historyCount == 0) "Пусто" else "$historyCount ${pluralRu(historyCount, "запись", "записи", "записей")}",
                        icon = MimoIcons.History,
                        onClick = { showHistory = true },
                    )
                    SettingActionRow(
                        title = "Закладки",
                        subtitle = if (bookmarkCount == 0) "Пусто" else "$bookmarkCount ${pluralRu(bookmarkCount, "закладка", "закладки", "закладок")}",
                        icon = BrowserIcons.Bookmark,
                        onClick = { clearTarget = ClearTarget.BOOKMARKS },
                    )
                    SettingActionRow(
                        title = "Загрузки",
                        subtitle = if (downloadCount == 0) "Пусто" else "$downloadCount ${pluralRu(downloadCount, "файл", "файла", "файлов")}",
                        icon = MimoIcons.FileDownload,
                        onClick = { clearTarget = ClearTarget.DOWNLOADS },
                    )
                    SettingActionRow(
                        title = "Cookies и данные сайтов",
                        subtitle = "Выйти из аккаунтов и очистить кэш",
                        icon = MimoIcons.Storage,
                        onClick = { clearTarget = ClearTarget.WEB_DATA },
                    )
                }
                SettingsChapter("05", "О приложении", "Версия и обновления")
                AboutCard(
                    checking = updateChecking,
                    status = updateStatus,
                    onCheck = ::checkForUpdates,
                )
                Spacer(Modifier.height(24.dp))
            }
            Box(
                Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .height(headerHeight + 18.dp)
                    .background(
                        Brush.verticalGradient(
                            0f to topBase.copy(alpha = 0.96f),
                            0.55f to topBase.copy(alpha = 0.90f),
                            0.78f to topBase.copy(alpha = 0.82f),
                            1f to Color.Transparent,
                        ),
                    ),
            )
            MimoScreenHeader(
                title = "Настройки",
                subtitle = "тёплый браузер — ваши правила",
                onBack = onBack,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding(),
            )
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(navBottom + 28.dp)
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color.Transparent,
                                bottomBase.copy(alpha = 0.92f),
                            ),
                        ),
                    ),
            )
        }
    }

    clearTarget?.let { target ->
        val title: String
        val body: String
        when (target) {
            ClearTarget.BOOKMARKS -> {
                title = "Очистить закладки?"
                body = "Все сохранённые страницы исчезнут. Это действие нельзя отменить."
            }
            ClearTarget.DOWNLOADS -> {
                title = "Очистить загрузки?"
                body = "Список загрузок и скачанные файлы будут удалены."
            }
            ClearTarget.WEB_DATA -> {
                title = "Очистить данные сайтов?"
                body = "Cookies, кэш и формы будут удалены, сохранённые значки сайтов сбросятся. Возможно, придётся заново войти на сайты."
            }
        }
        AlertDialog(
            onDismissRequest = { clearTarget = null },
            title = { Text(title) },
            text = { Text(body) },
            confirmButton = {
                TextButton(onClick = {
                    clearTarget = null
                    haptics.confirm()
                    when (target) {
                        ClearTarget.BOOKMARKS -> onClearBookmarks()
                        ClearTarget.DOWNLOADS -> onClearDownloads()
                        ClearTarget.WEB_DATA -> onClearWebData()
                    }
                }) { Text("Очистить") }
            },
            dismissButton = {
                TextButton(onClick = { clearTarget = null }) { Text("Отмена") }
            },
        )
    }

    updateInfo?.let { info ->
        UpdateDialog(
            info = info,
            currentVersion = BuildConfig.VERSION_NAME,
            downloading = updateDownloading,
            progress = updateProgress,
            ready = updateReady,
            installAllowed = updateInstallAllowed,
            error = updateError,
            onDismiss = ::dismissUpdate,
            onDownload = ::downloadUpdate,
            onInstall = ::installDownloaded,
            onOpenInstallSettings = {
                updateInstallAllowed = false
                UpdateChecker.openInstallSettings(context)
            },
        )
    }
}

@Composable
private fun SettingsChapter(
    number: String,
    title: String,
    subtitle: String,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 4.dp, end = 4.dp, top = 22.dp, bottom = 4.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                number,
                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.sp),
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.width(10.dp))
            Text(
                title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.weight(1f))
            MimoLogo(
                modifier = Modifier
                    .size(14.dp)
                    .graphicsLayer { alpha = 0.32f },
                color = MaterialTheme.colorScheme.primary,
                accent = MaterialTheme.colorScheme.secondary,
            )
        }
        Spacer(Modifier.height(2.dp))
        Text(
            subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun SettingsCard(content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(MimoRadii.large)
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.18f),
        ),
    ) {
        Box(Modifier.fillMaxWidth().paperRim()) {
            Column(
                Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            ) {
                content()
            }
        }
    }
}

@Composable
private fun ThemeChip(label: String, selected: Boolean, onClick: () -> Unit) {
    MimoChip(label = label, selected = selected, onClick = onClick)
}

@Composable
private fun SearchEngineChip(
    engine: SearchEngine,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalMimoHaptics.current
    val textAlpha = LocalMimoTextAlpha.current
    val container by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary
        else MaterialTheme.colorScheme.surfaceContainerHigh,
        animationSpec = tween(320),
        label = "engineContainer",
    )
    val content by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.onPrimary
        else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = tween(320),
        label = "engineContent",
    )
    val borderAlpha by animateFloatAsState(
        targetValue = if (selected) 0f else 1f,
        animationSpec = tween(240),
        label = "engineBorder",
    )
    val selectionScale by animateFloatAsState(
        targetValue = if (selected) 1.02f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "engineScale",
    )
    Surface(
        onClick = {
            haptics.toggle(selected)
            onClick()
        },
        modifier = modifier
            .height(42.dp)
            .graphicsLayer {
                scaleX = selectionScale
                scaleY = selectionScale
            },
        shape = CircleShape,
        color = container,
        contentColor = content.copy(alpha = content.alpha * textAlpha),
        border = BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f * borderAlpha),
        ),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                engine.displayName,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    icon: ImageVector,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(54.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(19.dp),
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
        MimoSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange,
        )
    }
}

@Composable
private fun SettingActionRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    onClick: () -> Unit,
) {
    val interaction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val haptics = LocalMimoHaptics.current
    Surface(
        onClick = {
            haptics.tap()
            onClick()
        },
        interactionSource = interaction,
        modifier = Modifier
            .fillMaxWidth()
            .height(54.dp)
            .pressScale(interaction, 0.99f),
        shape = RoundedCornerShape(MimoRadii.small),
        color = androidx.compose.ui.graphics.Color.Transparent,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(19.dp),
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(
                MimoIcons.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
private fun DesignCard(
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalMimoHaptics.current
    val container by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primaryContainer
        else MaterialTheme.colorScheme.surfaceContainerLow,
        animationSpec = tween(320),
        label = "designContainer",
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary
        else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
        animationSpec = tween(320),
        label = "designBorder",
    )
    val borderWidth by animateDpAsState(
        targetValue = if (selected) 1.6.dp else 1.dp,
        animationSpec = tween(260),
        label = "designBorderWidth",
    )
    val selectionScale by animateFloatAsState(
        targetValue = if (selected) 1.015f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "designScale",
    )
    Surface(
        onClick = {
            haptics.toggle(selected)
            onClick()
        },
        modifier = modifier
            .height(112.dp)
            .graphicsLayer {
                scaleX = selectionScale
                scaleY = selectionScale
            },
        shape = RoundedCornerShape(MimoRadii.medium),
        color = container,
        border = BorderStroke(borderWidth, borderColor),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(24.dp)
                        .then(if (selected) Modifier else Modifier),
                ) {
                    if (title == "Nothing") {
                        Text(
                            "|",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    } else {
                        MimoLogo(
                            Modifier.size(22.dp),
                            color = MaterialTheme.colorScheme.primary,
                            accent = MaterialTheme.colorScheme.secondary,
                        )
                    }
                }
                Spacer(Modifier.weight(1f))
                AnimatedVisibility(
                    visible = selected,
                    enter = fadeIn(tween(180)) + scaleIn(
                        initialScale = 0.6f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessMedium,
                        ),
                    ),
                    exit = fadeOut(tween(120)) + scaleOut(
                        targetScale = 0.6f,
                        animationSpec = tween(120),
                    ),
                ) {
                    Icon(
                        MimoIcons.CheckCircle,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            Text(
                title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 3,
            )
        }
    }
}

@Composable
private fun AboutCard(
    checking: Boolean,
    status: String?,
    onCheck: () -> Unit,
) {
    val shape = RoundedCornerShape(MimoRadii.large)
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.18f),
        ),
    ) {
        Box(Modifier.fillMaxWidth().paperRim()) {
            Column(
                modifier = Modifier.padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
            AnimatedMimoMark(
                modifier = Modifier.size(58.dp),
                color = MaterialTheme.colorScheme.primary,
                accent = MaterialTheme.colorScheme.secondary,
            )
            Spacer(Modifier.height(10.dp))
            Text(
                "Mimo Browser",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                "Версия ${BuildConfig.VERSION_NAME}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(10.dp))
            Surface(
                onClick = {
                    if (!checking) onCheck()
                },
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                enabled = !checking,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    if (checking) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(15.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                    } else {
                        Icon(
                            MimoIcons.SystemUpdate,
                            contentDescription = null,
                            modifier = Modifier.size(17.dp),
                        )
                    }
                    Text(
                        if (checking) "Проверяем…" else "Проверить обновления",
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
            if (status != null) {
                Spacer(Modifier.height(8.dp))
                Text(
                    status,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
            Spacer(Modifier.height(10.dp))
            Text(
                "Тёплый браузер на Material 3 Expressive. Никаких аккаунтов и облака: история, закладки и настройки остаются на устройстве.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(10.dp))
            Text(
                "GPL-3.0 · основан на проекте Mimo",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
            )
            }
        }
    }
}
