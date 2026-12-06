package app.mimo.browser.ui.components

import android.graphics.Bitmap
import app.mimo.browser.data.FaviconRepository
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf

interface SiteIconResolver {
    fun peek(url: String): Bitmap?
    suspend fun resolve(url: String): Bitmap?
}

val LocalSiteIconResolver = staticCompositionLocalOf<SiteIconResolver?> { null }

class RepositorySiteIconResolver(
    private val repository: FaviconRepository,
) : SiteIconResolver {
    override fun peek(url: String): Bitmap? = repository.peek(url)
    override suspend fun resolve(url: String): Bitmap? = repository.resolve(url)
}

/**
 * Shows a cached icon immediately when it is already in memory and quietly
 * upgrades the badge once the disk lookup finishes.
 */
@Composable
fun rememberSiteIcon(url: String): Bitmap? {
    val resolver = LocalSiteIconResolver.current ?: return null
    var icon by remember(url) { mutableStateOf(resolver.peek(url)) }
    LaunchedEffect(url) {
        if (icon == null) {
            icon = resolver.resolve(url)
        }
    }
    return icon
}
