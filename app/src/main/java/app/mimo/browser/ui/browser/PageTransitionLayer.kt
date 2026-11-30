package app.mimo.browser.ui.browser

import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import app.mimo.browser.web.PageTransition
import app.mimo.browser.web.PageTransitionKind
import kotlinx.coroutines.delay

/**
 * Draws the frozen frame of the page we just left while the new page settles.
 * It is deliberately non-interactive: touches go straight to the page below.
 */
@Composable
fun PageTransitionLayer(
    transition: PageTransition?,
    loading: Boolean,
    onConsumed: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val current = transition ?: return
    val latestTransition = rememberUpdatedState(transition)
    val latestLoading = rememberUpdatedState(loading)
    val latestOnConsumed = rememberUpdatedState(onConsumed)
    val progress = remember(current.token) { Animatable(0f) }
    var consumed by remember(current.token) { mutableStateOf(false) }

    LaunchedEffect(current.token) {
        val started = SystemClock.uptimeMillis()
        while (SystemClock.uptimeMillis() - started < 900L) {
            val live = latestTransition.value ?: break
            if (live.token != current.token || live.committed) break
            if (!latestLoading.value && SystemClock.uptimeMillis() - started > 140L) break
            delay(24L)
        }
        delay(
            when (current.kind) {
                PageTransitionKind.TAB_SWITCH -> 220L
                PageTransitionKind.NAVIGATION -> 120L
                PageTransitionKind.NEW_TAB -> 160L
                PageTransitionKind.CLOSE -> 200L
            },
        )
        progress.animateTo(1f, tween(260, easing = FastOutSlowInEasing))
        consumed = true
        latestOnConsumed.value(current.token)
    }

    if (consumed) return

    Image(
        bitmap = current.snapshot.asImageBitmap(),
        contentDescription = null,
        contentScale = ContentScale.Crop,
        filterQuality = FilterQuality.Medium,
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer {
                val value = progress.value
                alpha = 1f - value
                translationX = -current.direction * 20.dp.toPx() * value
                translationY = if (current.direction == 0) 0f else -6.dp.toPx() * value
                val scale = 1f + 0.014f * value
                scaleX = scale
                scaleY = scale
            },
    )
}
