package app.mimo.browser.ui.browser

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.mimo.browser.ui.LocalMimoHaptics
import app.mimo.browser.ui.components.MimoIcons
import app.mimo.browser.ui.components.paperRim
import app.mimo.browser.ui.theme.MimoRadii
import app.mimo.browser.ui.util.findCounterLabel
import app.mimo.browser.web.FindState

@Composable
fun BrowserFindBar(
    query: String,
    state: FindState,
    onQueryChange: (String) -> Unit,
    onNext: (Boolean) -> Unit,
    onClose: () -> Unit,
) {
    val haptics = LocalMimoHaptics.current
    val keyboard = LocalSoftwareKeyboardController.current
    val focusRequester = remember { FocusRequester() }
    val scheme = MaterialTheme.colorScheme
    val navigationEnabled = state.total > 0 && !state.searching
    val counter = when {
        state.searching -> null
        state.total <= 0 -> "Нет совпадений"
        else -> findCounterLabel(state.total, state.ordinal)
    }

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
        keyboard?.show()
    }
    DisposableEffect(Unit) {
        onDispose { keyboard?.hide() }
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp),
        shape = RoundedCornerShape(MimoRadii.small),
        color = scheme.surfaceContainerHigh,
        contentColor = scheme.onSurface,
        border = BorderStroke(1.dp, scheme.outlineVariant.copy(alpha = 0.5f)),
        shadowElevation = 8.dp,
    ) {
        Row(
            modifier = Modifier
                .paperRim()
                .fillMaxSize()
                .padding(start = 12.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                MimoIcons.Search,
                contentDescription = null,
                tint = scheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(8.dp))
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                modifier = Modifier
                    .weight(1f)
                    .focusRequester(focusRequester)
                    .onPreviewKeyEvent { event ->
                        if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                        when {
                            event.key == Key.Enter && event.isShiftPressed -> {
                                onNext(false)
                                true
                            }
                            event.key == Key.Enter -> {
                                onNext(true)
                                true
                            }
                            event.key == Key.DirectionUp -> {
                                onNext(false)
                                true
                            }
                            event.key == Key.DirectionDown -> {
                                onNext(true)
                                true
                            }
                            else -> false
                        }
                    },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(
                    color = scheme.onSurface,
                ),
                cursorBrush = SolidColor(scheme.primary),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onNext(true) }),
                decorationBox = { inner ->
                    Box(contentAlignment = Alignment.CenterStart) {
                        if (query.isEmpty()) {
                            Text(
                                "Найти на странице",
                                style = MaterialTheme.typography.bodyLarge,
                                color = scheme.onSurfaceVariant.copy(alpha = 0.8f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        inner()
                    }
                },
            )
            Spacer(Modifier.width(8.dp))
            if (query.isBlank() && !state.searching) {
                Spacer(Modifier.width(4.dp))
            } else {
                Box(
                    modifier = Modifier.widthIn(min = 52.dp),
                    contentAlignment = Alignment.CenterEnd,
                ) {
                    AnimatedContent(
                        targetState = counter,
                        transitionSpec = {
                            fadeIn(tween(120)) togetherWith fadeOut(tween(90))
                        },
                        label = "findCounter",
                    ) { label ->
                        if (label == null) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(14.dp),
                                strokeWidth = 1.8.dp,
                                color = scheme.primary,
                            )
                        } else {
                            Text(
                                label,
                                style = MaterialTheme.typography.labelSmall,
                                color = scheme.onSurfaceVariant,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
            IconButton(
                onClick = {
                    haptics.tap()
                    onNext(false)
                },
                enabled = navigationEnabled,
                modifier = Modifier.size(32.dp),
            ) {
                Icon(
                    MimoIcons.ArrowUpward,
                    contentDescription = "Предыдущее совпадение",
                    modifier = Modifier.size(17.dp),
                )
            }
            IconButton(
                onClick = {
                    haptics.tap()
                    onNext(true)
                },
                enabled = navigationEnabled,
                modifier = Modifier.size(32.dp),
            ) {
                Icon(
                    MimoIcons.ArrowDownward,
                    contentDescription = "Следующее совпадение",
                    modifier = Modifier.size(17.dp),
                )
            }
            IconButton(
                onClick = {
                    haptics.tap()
                    keyboard?.hide()
                    onClose()
                },
                modifier = Modifier.size(32.dp),
            ) {
                Icon(
                    MimoIcons.Close,
                    contentDescription = "Закрыть поиск",
                    tint = scheme.onSurfaceVariant,
                    modifier = Modifier.size(17.dp),
                )
            }
        }
    }
}
