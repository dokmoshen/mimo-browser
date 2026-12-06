package app.mimo.browser.web

import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.net.Uri
import android.os.Build
import android.view.View
import android.webkit.CookieManager
import android.webkit.DownloadListener
import android.webkit.GeolocationPermissions
import android.webkit.JsPromptResult
import android.webkit.JsResult
import android.webkit.PermissionRequest
import android.webkit.SslErrorHandler
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewDatabase
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import app.mimo.browser.preferences.BrowserSettings
import app.mimo.browser.preferences.BrowserPreferences
import app.mimo.browser.data.DownloadRepository
import app.mimo.browser.data.FaviconRepository
import app.mimo.browser.data.HistoryRepository
import app.mimo.browser.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PageFailure(
    val url: String,
    val code: Int,
    val description: String,
)

data class TabState(
    val id: Long,
    val url: String = "",
    val title: String = "",
    val favicon: Bitmap? = null,
    val isLoading: Boolean = false,
    val progress: Int = 0,
    val canGoBack: Boolean = false,
    val canGoForward: Boolean = false,
    val isSecure: Boolean = false,
    val isDesktop: Boolean = false,
    val isPrivate: Boolean = false,
    val error: PageFailure? = null,
) {
    val isHome: Boolean get() = UrlKit.isHome(url)
    val displayHost: String get() = UrlKit.host(url)
    val displayTitle: String get() = UrlKit.titleOr(url, title)
}

data class FindState(
    val total: Int = 0,
    val ordinal: Int = 0,
    val searching: Boolean = false,
) {
    fun advance(forward: Boolean): FindState {
        if (total <= 1) return copy(ordinal = 0)
        val step = if (forward) 1 else -1
        return copy(ordinal = (ordinal + step + total) % total)
    }
}

class BrowserTab internal constructor(
    val id: Long,
    val webView: WebView,
    private val onChanged: () -> Unit,
) {
    private val _state = MutableStateFlow(TabState(id))
    val state: StateFlow<TabState> = _state.asStateFlow()

    internal fun update(transform: (TabState) -> TabState) {
        _state.update(transform)
        onChanged()
    }

    val current: TabState get() = _state.value
}

data class FullscreenView(
    val view: View,
    val callback: WebChromeClient.CustomViewCallback,
)

data class FileChooserRequest(
    val params: WebChromeClient.FileChooserParams,
    val callback: ValueCallback<Array<Uri>>,
)

enum class PageTransitionKind {
    NAVIGATION,
    TAB_SWITCH,
    NEW_TAB,
    CLOSE,
}

/** A frozen frame of the page we are leaving, drawn while the next page settles. */
data class PageTransition(
    val token: Long,
    val snapshot: Bitmap,
    val direction: Int,
    val kind: PageTransitionKind,
    val committed: Boolean = false,
)

/**
 * Owns the live WebViews and translates their callbacks into small immutable
 * tab states. WebViews deliberately stay out of the composable tree's
 * lifecycle: a tab survives screen changes and is only destroyed when closed.
 */
class BrowserEngine(
    private val context: Context,
    private val history: HistoryRepository,
    private val favicons: FaviconRepository,
    private val downloads: DownloadRepository,
    private val preferences: BrowserPreferences,
    private val scope: CoroutineScope,
) {
    private val tabs = LinkedHashMap<Long, BrowserTab>()
    private var nextId = 1L
    private var settings = BrowserSettings()
    private val defaultUserAgent = WebSettings.getDefaultUserAgent(context)
    private var warmView: WebView? = null

    private val _tabList = MutableStateFlow<List<BrowserTab>>(emptyList())
    val tabList: StateFlow<List<BrowserTab>> = _tabList.asStateFlow()

    private val _snapshots = MutableStateFlow<List<TabState>>(emptyList())
    val snapshots: StateFlow<List<TabState>> = _snapshots.asStateFlow()

    private val _activeTab = MutableStateFlow<BrowserTab?>(null)
    val activeTab: StateFlow<BrowserTab?> = _activeTab.asStateFlow()

    private val _fullscreen = MutableStateFlow<FullscreenView?>(null)
    val fullscreen: StateFlow<FullscreenView?> = _fullscreen.asStateFlow()

    private val _fileChooser = MutableStateFlow<FileChooserRequest?>(null)
    val fileChooser: StateFlow<FileChooserRequest?> = _fileChooser.asStateFlow()

    private val _messages = MutableSharedFlow<EngineMessage>(extraBufferCapacity = 8)
    val messages = _messages.asSharedFlow()

    private val _jsDialog = MutableStateFlow<JsDialog?>(null)
    val jsDialog: StateFlow<JsDialog?> = _jsDialog.asStateFlow()

    private val _findState = MutableStateFlow(FindState())
    val findState: StateFlow<FindState> = _findState.asStateFlow()

    private var findRequestJob: Job? = null
    private var findWatchdog: Job? = null
    private var findGeneration = 0
    private var findCountPending = false

    private val _pageTransition = MutableStateFlow<PageTransition?>(null)
    val pageTransition: StateFlow<PageTransition?> = _pageTransition.asStateFlow()

    private var transitionToken = 0L
    private var pendingDirection = 0

    var pendingFileChooser: ValueCallback<Array<Uri>>? = null
        private set

    init {
        // The first tab is created by the ViewModel once saved tabs are known.
        // Warm the renderer now so the first real tab opens without the cold
        // WebView startup cost (and without a white first frame).
        warmUp()
    }

    fun warmUp() {
        if (warmView != null) return
        val view = MimoWebView(context)
        setupWebView(view)
        view.loadUrl("about:blank")
        warmView = view
    }

    fun applySettings(newSettings: BrowserSettings, reload: Boolean = false) {
        val desktopChanged = settings.desktopMode != newSettings.desktopMode
        settings = newSettings
        tabs.values.forEach { tab ->
            applySettingsTo(tab)
        }
        if (reload && desktopChanged && _activeTab.value?.current?.isHome == false) {
            _activeTab.value?.webView?.reload()
        }
    }

    fun newTab(url: String? = null, select: Boolean = true, private: Boolean = false): BrowserTab {
        if (select) clearFindInPage()
        val previous = if (select) _activeTab.value else null
        val previousSnapshot = previous
            ?.takeIf { !it.current.isHome }
            ?.let { capturePageSnapshot(it.webView) }
        val id = nextId++
        val webView = warmView.also { warmView = null } ?: MimoWebView(context)
        setupWebView(webView)
        val tab = BrowserTab(id, webView, ::publish)
        tab.update { it.copy(isDesktop = settings.desktopMode, isPrivate = private) }
        webView.webViewClient = MimoWebViewClient(tab)
        webView.webChromeClient = MimoChromeClient(tab)
        tabs[id] = tab
        if (select) {
            _activeTab.value = tab
        }
        publish()
        if (previousSnapshot != null) {
            _pageTransition.value = PageTransition(
                token = ++transitionToken,
                snapshot = previousSnapshot,
                direction = 1,
                kind = PageTransitionKind.NEW_TAB,
                committed = url.isNullOrBlank(),
            )
        }
        if (!url.isNullOrBlank()) {
            webView.loadUrl(url)
        } else {
            webView.loadUrl("about:blank")
        }
        return tab
    }

    fun restore(urls: List<String>, activeUrl: String? = null) {
        if (urls.isEmpty()) {
            if (tabs.isEmpty()) newTab()
            return
        }
        urls.take(8).forEachIndexed { index, url ->
            newTab(url, select = index == urls.lastIndex)
        }
        val activeIndex = activeUrl?.let { urls.take(8).indexOf(it) } ?: -1
        val active = tabs.values.elementAtOrNull(activeIndex)
        _activeTab.value = active ?: tabs.values.lastOrNull()
        publish()
    }

    fun selectTab(id: Long) {
        val target = tabs[id] ?: return
        val previous = _activeTab.value
        if (previous === target) return
        clearFindInPage()
        val previousIndex = previous?.let { tabs.keys.indexOf(it.id) } ?: -1
        val targetIndex = tabs.keys.indexOf(id)
        val direction = when {
            previousIndex < 0 -> 1
            targetIndex > previousIndex -> 1
            targetIndex < previousIndex -> -1
            else -> 0
        }
        val snapshot = previous
            ?.takeIf { !it.current.isHome }
            ?.let { capturePageSnapshot(it.webView) }
        _activeTab.value = target
        if (snapshot != null) {
            _pageTransition.value = PageTransition(
                token = ++transitionToken,
                snapshot = snapshot,
                direction = direction,
                kind = PageTransitionKind.TAB_SWITCH,
                committed = !target.current.isLoading,
            )
        }
        publish()
    }

    fun closeTab(id: Long) {
        val tab = tabs[id] ?: return
        val wasActive = _activeTab.value?.id == id
        if (wasActive) clearFindInPage()
        val closingSnapshot = if (wasActive && !tab.current.isHome) {
            capturePageSnapshot(tab.webView)
        } else {
            null
        }
        val ids = tabs.keys.toList()
        val index = ids.indexOf(id)
        tabs.remove(id)
        tab.webView.apply {
            stopLoading()
            loadUrl("about:blank")
            clearHistory()
            clearCache(true)
            destroy()
        }
        if (tabs.isEmpty()) {
            _activeTab.value = null
            newTab()
        } else if (wasActive) {
            val next = tabs.keys.elementAtOrNull(index.coerceAtMost(tabs.size - 1))
                ?: tabs.keys.last()
            _activeTab.value = tabs[next]
        }
        publish()
        if (closingSnapshot != null) {
            _pageTransition.value = PageTransition(
                token = ++transitionToken,
                snapshot = closingSnapshot,
                direction = 0,
                kind = PageTransitionKind.CLOSE,
                committed = _activeTab.value?.current?.isLoading != true,
            )
        }
    }

    fun closeAllTabs() {
        clearFindInPage()
        val closingSnapshot = _activeTab.value
            ?.takeIf { !it.current.isHome }
            ?.let { capturePageSnapshot(it.webView) }
        tabs.values.forEach { tab ->
            tab.webView.apply {
                stopLoading()
                loadUrl("about:blank")
                clearHistory()
                destroy()
            }
        }
        tabs.clear()
        _activeTab.value = null
        newTab()
        publish()
        if (closingSnapshot != null) {
            _pageTransition.value = PageTransition(
                token = ++transitionToken,
                snapshot = closingSnapshot,
                direction = 0,
                kind = PageTransitionKind.CLOSE,
                committed = true,
            )
        }
    }

    fun openUrl(url: String) {
        pendingDirection = 1
        val tab = _activeTab.value
        if (tab == null) {
            newTab(url)
        } else {
            startPageTransition(tab, 1, PageTransitionKind.NAVIGATION, url)
            pendingDirection = 0
            tab.webView.loadUrl(url)
        }
    }

    fun openFromIntent(url: String) {
        pendingDirection = 1
        val tab = _activeTab.value
        if (tab != null && tab.current.isHome) {
            tab.webView.loadUrl(url)
        } else {
            newTab(url, private = tab?.current?.isPrivate == true)
        }
    }

    fun goBack() {
        pendingDirection = -1
        val tab = _activeTab.value
        if (tab != null && tab.webView.canGoBack()) {
            startPageTransition(tab, -1, PageTransitionKind.NAVIGATION)
            pendingDirection = 0
            tab.webView.goBack()
        } else {
            pendingDirection = 0
        }
    }

    fun goForward() {
        pendingDirection = 1
        val tab = _activeTab.value
        if (tab != null && tab.webView.canGoForward()) {
            startPageTransition(tab, 1, PageTransitionKind.NAVIGATION)
            pendingDirection = 0
            tab.webView.goForward()
        } else {
            pendingDirection = 0
        }
    }

    fun reload() {
        pendingDirection = 0
        _activeTab.value?.webView?.let {
            if (it.url == null) it.loadUrl("about:blank") else it.reload()
        }
    }

    fun stop() {
        _activeTab.value?.let { tab ->
            tab.webView.stopLoading()
            tab.update { it.copy(isLoading = false) }
            commitPageTransition(tab.id)
        }
    }

    fun goHome() {
        pendingDirection = -1
        val tab = _activeTab.value
        if (tab != null) {
            startPageTransition(tab, -1, PageTransitionKind.NAVIGATION, "about:blank")
            pendingDirection = 0
            tab.webView.loadUrl("about:blank")
        }
    }

    fun clearPageTransition(token: Long) {
        val current = _pageTransition.value ?: return
        if (current.token == token) _pageTransition.value = null
    }

    fun setActivePrivate(private: Boolean) {
        val tab = _activeTab.value ?: return
        if (!tab.current.isHome || tab.current.isPrivate == private) return
        tab.webView.clearHistory()
        tab.update {
            it.copy(
                isPrivate = private,
                canGoBack = false,
                canGoForward = false,
            )
        }
    }

    fun currentWebView(): WebView? = _activeTab.value?.webView

    fun currentState(): TabState? = _activeTab.value?.current

    /**
     * Debounces typing, then runs a native WebView find. The ordinal is tracked
     * locally: WebView versions disagree about it, so only the match count is
     * taken from the callback.
     */
    fun findInPage(query: String) {
        findRequestJob?.cancel()
        findWatchdog?.cancel()
        val tab = _activeTab.value
        if (query.isBlank() || tab == null || tab.current.isHome) {
            clearFindInPage()
            return
        }
        val generation = ++findGeneration
        _findState.value = FindState(searching = true)
        findRequestJob = scope.launch {
            delay(FIND_DEBOUNCE_MS)
            if (generation != findGeneration || _activeTab.value !== tab) return@launch
            findCountPending = true
            tab.webView.setFindListener { activeOrdinal, numberOfMatches, done ->
                if (generation != findGeneration || _activeTab.value !== tab ||
                    !findCountPending || !done
                ) {
                    return@setFindListener
                }
                findCountPending = false
                findWatchdog?.cancel()
                val safeOrdinal = activeOrdinal.coerceIn(
                    0,
                    (numberOfMatches - 1).coerceAtLeast(0),
                )
                _findState.value = FindState(
                    total = numberOfMatches,
                    ordinal = safeOrdinal,
                )
            }
            findWatchdog = scope.launch {
                delay(FIND_TIMEOUT_MS)
                if (generation == findGeneration && _findState.value.searching) {
                    _findState.value = FindState()
                }
            }
            tab.webView.findAllAsync(query)
        }
    }

    fun findNextInPage(forward: Boolean) {
        val state = _findState.value
        if (state.total <= 0 || state.searching) return
        _findState.value = state.advance(forward)
        _activeTab.value?.webView?.findNext(forward)
    }

    fun clearFindInPage() {
        findGeneration++
        findRequestJob?.cancel()
        findWatchdog?.cancel()
        findRequestJob = null
        findWatchdog = null
        findCountPending = false
        _activeTab.value?.webView?.clearMatches()
        if (_findState.value != FindState()) _findState.value = FindState()
    }

    fun provideFileChooserResult(uris: Array<Uri>?) {
        pendingFileChooser?.onReceiveValue(uris ?: emptyArray())
        pendingFileChooser = null
        _fileChooser.value = null
    }

    fun cancelFileChooser() {
        provideFileChooserResult(null)
    }

    fun dismissJsDialog() {
        when (val dialog = _jsDialog.value) {
            is JsDialog.Alert -> dialog.result.confirm()
            is JsDialog.Confirm -> dialog.result.cancel()
            is JsDialog.Prompt -> dialog.result.cancel()
            null -> Unit
        }
        _jsDialog.value = null
    }

    fun confirmJsDialog(text: String? = null) {
        when (val dialog = _jsDialog.value) {
            is JsDialog.Alert -> dialog.result.confirm()
            is JsDialog.Confirm -> dialog.result.confirm()
            is JsDialog.Prompt -> dialog.result.confirm(text.orEmpty())
            null -> Unit
        }
        _jsDialog.value = null
    }

    fun exitFullscreen() {
        _fullscreen.value?.callback?.onCustomViewHidden()
        _fullscreen.value = null
    }

    fun clearBrowsingData() {
        CookieManager.getInstance().removeAllCookies(null)
        CookieManager.getInstance().flush()
        WebStorage.getInstance().deleteAllData()
        WebViewDatabase.getInstance(context).apply {
            clearHttpAuthUsernamePassword()
            clearFormData()
        }
        tabs.values.forEach { it.webView.clearCache(true) }
    }

    fun destroy() {
        _fullscreen.value?.let { runCatching { it.callback.onCustomViewHidden() } }
        _fullscreen.value = null
        tabs.values.forEach { runCatching { it.webView.destroy() } }
        tabs.clear()
        runCatching { warmView?.destroy() }
        warmView = null
        _tabList.value = emptyList()
        _snapshots.value = emptyList()
        _activeTab.value = null
        _pageTransition.value = null
    }

    private fun publish() {
        _tabList.value = tabs.values.toList()
        _snapshots.value = tabs.values.map { it.current }
    }

    private fun capturePageSnapshot(view: WebView): Bitmap? {
        if (view.width <= 0 || view.height <= 0) return null
        val scale = 0.34f
        val width = (view.width * scale).toInt().coerceAtLeast(1)
        val height = (view.height * scale).toInt().coerceAtLeast(1)
        return runCatching {
            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            canvas.scale(width.toFloat() / view.width, height.toFloat() / view.height)
            // A hardware WebView usually draws through a GL layer, which a plain
            // Canvas cannot copy. Switching to software for this one frame gives
            // us the visible page; the layer type is restored immediately after.
            val previousLayer = view.layerType
            if (previousLayer != View.LAYER_TYPE_SOFTWARE) {
                view.setLayerType(View.LAYER_TYPE_SOFTWARE, null)
            }
            try {
                view.draw(canvas)
            } finally {
                if (previousLayer != View.LAYER_TYPE_SOFTWARE) {
                    view.setLayerType(previousLayer, null)
                }
            }
            bitmap
        }.getOrNull()
    }

    private fun startPageTransition(
        tab: BrowserTab,
        direction: Int,
        kind: PageTransitionKind,
        targetUrl: String? = null,
    ): Boolean {
        val previousUrl = tab.current.url
        if (!UrlKit.isHttp(previousUrl)) return false
        if (targetUrl != null) {
            if (!UrlKit.isHttp(targetUrl) && !UrlKit.isHome(targetUrl)) return false
            if (previousUrl.substringBefore('#') == targetUrl.substringBefore('#')) return false
        }
        val active = _pageTransition.value
        if (active != null && !active.committed) return false
        val snapshot = capturePageSnapshot(tab.webView) ?: return false
        _pageTransition.value = PageTransition(
            token = ++transitionToken,
            snapshot = snapshot,
            direction = direction,
            kind = kind,
            committed = false,
        )
        return true
    }

    private fun commitPageTransition(tabId: Long) {
        if (_activeTab.value?.id != tabId) return
        val current = _pageTransition.value ?: return
        if (!current.committed) {
            _pageTransition.value = current.copy(committed = true)
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun setupWebView(webView: WebView) {
        webView.setBackgroundColor(android.graphics.Color.TRANSPARENT)
        webView.isVerticalScrollBarEnabled = false
        webView.isHorizontalScrollBarEnabled = false
        webView.overScrollMode = View.OVER_SCROLL_NEVER
        webView.webViewClient = WebViewClient()
        webView.settings.apply {
            javaScriptEnabled = settings.javascriptEnabled
            domStorageEnabled = true
            databaseEnabled = true
            loadsImagesAutomatically = true
            mediaPlaybackRequiresUserGesture = true
            javaScriptCanOpenWindowsAutomatically = true
            setSupportMultipleWindows(true)
            useWideViewPort = true
            loadWithOverviewMode = true
            builtInZoomControls = true
            displayZoomControls = false
            mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
            cacheMode = WebSettings.LOAD_DEFAULT
            userAgentString = if (settings.desktopMode) DESKTOP_USER_AGENT else defaultUserAgent
            setGeolocationEnabled(false)
            textZoom = 100
        }
        CookieManager.getInstance().apply {
            setAcceptCookie(true)
            setAcceptThirdPartyCookies(webView, true)
        }
        webView.setDownloadListener(
            DownloadListener { url, userAgent, contentDisposition, mimeType, contentLength ->
                scope.launch {
                    val id = downloads.enqueue(
                        url = url,
                        userAgent = userAgent,
                        contentDisposition = contentDisposition,
                        mimeType = mimeType,
                        contentLength = contentLength,
                    )
                    _messages.tryEmit(
                        if (id != null) EngineMessage.DownloadStarted else EngineMessage.DownloadFailed,
                    )
                }
            },
        )
    }

    private fun applySettingsTo(tab: BrowserTab) {
        tab.webView.settings.apply {
            javaScriptEnabled = settings.javascriptEnabled
            userAgentString = if (settings.desktopMode) DESKTOP_USER_AGENT else defaultUserAgent
        }
        tab.update { it.copy(isDesktop = settings.desktopMode) }
    }

    private fun launchExternal(url: String): Boolean {
        val uri = runCatching { Uri.parse(url) }.getOrNull() ?: return false
        val scheme = uri.scheme?.lowercase()
        if (scheme == null) return false
        val intent = when (scheme) {
            "http", "https" -> return false
            "intent" -> runCatching { Intent.parseUri(url, Intent.URI_INTENT_SCHEME) }.getOrNull()
            else -> Intent(Intent.ACTION_VIEW, uri)
        } ?: return false
        if (scheme != "intent") {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(intent)
            true
        } catch (_: ActivityNotFoundException) {
            false
        }
    }

    private inner class MimoWebViewClient(private val tab: BrowserTab) : WebViewClient() {
        override fun shouldOverrideUrlLoading(
            view: WebView,
            request: WebResourceRequest,
        ): Boolean {
            val url = request.url.toString()
            if (request.isForMainFrame) {
                val direction = if (pendingDirection != 0) pendingDirection else 1
                startPageTransition(tab, direction, PageTransitionKind.NAVIGATION, url)
                pendingDirection = 0
            }
            if (url.startsWith("http://") || url.startsWith("https://") || url.startsWith("about:")) {
                return false
            }
            return launchExternal(url)
        }

        override fun onPageStarted(view: WebView, url: String?, favicon: Bitmap?) {
            if (_activeTab.value === tab) clearFindInPage()
            pendingDirection = 0
            tab.update {
                it.copy(
                    url = url.orEmpty(),
                    title = "",
                    favicon = null,
                    isLoading = true,
                    progress = 0,
                    error = null,
                    isSecure = UrlKit.isSecure(url.orEmpty()),
                    canGoBack = view.canGoBack(),
                    canGoForward = view.canGoForward(),
                )
            }
        }

        override fun onPageCommitVisible(view: WebView, url: String?) {
            commitPageTransition(tab.id)
        }

        override fun onPageFinished(view: WebView, url: String?) {
            val current = url ?: view.url.orEmpty()
            tab.update {
                it.copy(
                    url = current,
                    title = view.title.orEmpty().ifBlank { it.title },
                    isLoading = false,
                    progress = 100,
                    canGoBack = view.canGoBack(),
                    canGoForward = view.canGoForward(),
                    isSecure = UrlKit.isSecure(current),
                )
            }
            commitPageTransition(tab.id)
            if (UrlKit.isHttp(current) && !tab.current.isPrivate) {
                val pageTitle = view.title.orEmpty()
                scope.launch(Dispatchers.IO) {
                    history.recordVisit(current, pageTitle)
                }
                if (settings.javascriptEnabled) {
                    view.evaluateJavascript(LINK_LONG_PRESS_JS, null)
                }
            }
        }

        override fun doUpdateVisitedHistory(view: WebView, url: String?, isReload: Boolean) {
            tab.update {
                it.copy(
                    url = url ?: view.url.orEmpty(),
                    canGoBack = view.canGoBack(),
                    canGoForward = view.canGoForward(),
                    isSecure = UrlKit.isSecure(url.orEmpty()),
                )
            }
        }

        override fun onReceivedError(
            view: WebView,
            request: WebResourceRequest,
            error: WebResourceError,
        ) {
            if (!request.isForMainFrame) return
            tab.update {
                it.copy(
                    isLoading = false,
                    error = PageFailure(
                        url = request.url.toString(),
                        code = error.errorCode,
                        description = error.description?.toString().orEmpty(),
                    ),
                )
            }
            commitPageTransition(tab.id)
        }

        override fun onReceivedSslError(
            view: WebView,
            handler: SslErrorHandler,
            error: android.net.http.SslError,
        ) {
            handler.cancel()
            tab.update {
                it.copy(
                    isLoading = false,
                    error = PageFailure(
                        url = error.url.orEmpty(),
                        code = -1,
                        description = "SSL",
                    ),
                )
            }
            commitPageTransition(tab.id)
        }
    }

    private inner class MimoChromeClient(private val tab: BrowserTab) : WebChromeClient() {
        override fun onProgressChanged(view: WebView, newProgress: Int) {
            tab.update {
                it.copy(
                    progress = newProgress,
                    isLoading = newProgress < 100,
                )
            }
        }

        override fun onReceivedTitle(view: WebView, title: String?) {
            tab.update { it.copy(title = title.orEmpty()) }
        }

        override fun onReceivedIcon(view: WebView, icon: Bitmap?) {
            if (icon == null) return
            tab.update { it.copy(favicon = icon) }
            if (!tab.current.isPrivate) {
                val url = view.url ?: tab.current.url
                scope.launch { favicons.capture(url, icon) }
            }
        }

        override fun onCreateWindow(
            view: WebView,
            isDialog: Boolean,
            isUserGesture: Boolean,
            resultMsg: android.os.Message,
        ): Boolean {
            val newTab = newTab(null, select = true)
            val transport = resultMsg.obj as? WebView.WebViewTransport ?: return false
            transport.webView = newTab.webView
            resultMsg.sendToTarget()
            return true
        }

        override fun onCloseWindow(window: WebView) {
            tabs.values.firstOrNull { it.webView === window }?.let { closeTab(it.id) }
        }

        override fun onShowCustomView(view: View, callback: CustomViewCallback) {
            _fullscreen.value = FullscreenView(view, callback)
        }

        override fun onHideCustomView() {
            _fullscreen.value = null
        }

        override fun onShowFileChooser(
            webView: WebView,
            filePathCallback: ValueCallback<Array<Uri>>,
            fileChooserParams: FileChooserParams,
        ): Boolean {
            pendingFileChooser?.onReceiveValue(null)
            pendingFileChooser = filePathCallback
            _fileChooser.value = FileChooserRequest(fileChooserParams, filePathCallback)
            return true
        }

        override fun onPermissionRequest(request: PermissionRequest) {
            request.deny()
        }

        override fun onGeolocationPermissionsShowPrompt(
            origin: String,
            callback: GeolocationPermissions.Callback,
        ) {
            callback.invoke(origin, false, false)
        }

        override fun onJsAlert(
            view: WebView,
            url: String,
            message: String,
            result: JsResult,
        ): Boolean {
            _jsDialog.value = JsDialog.Alert(message, result)
            return true
        }

        override fun onJsConfirm(
            view: WebView,
            url: String,
            message: String,
            result: JsResult,
        ): Boolean {
            _jsDialog.value = JsDialog.Confirm(message, result)
            return true
        }

        override fun onJsPrompt(
            view: WebView,
            url: String,
            message: String,
            defaultValue: String?,
            result: JsPromptResult,
        ): Boolean {
            _jsDialog.value = JsDialog.Prompt(message, defaultValue.orEmpty(), result)
            return true
        }
    }

    companion object {
        private const val FIND_DEBOUNCE_MS = 250L
        private const val FIND_TIMEOUT_MS = 1_500L

        private const val LINK_LONG_PRESS_JS = """
(function(){
  if (window.__mimoLinkLongPress) return;
  window.__mimoLinkLongPress = true;
  var timer = null;
  var startX = 0;
  var startY = 0;
  var url = null;
  function linkFrom(target) {
    var node = target;
    while (node && node !== document) {
      if (node.tagName && node.tagName.toLowerCase() === 'a' && node.href) return node.href;
      node = node.parentElement;
    }
    return null;
  }
  document.addEventListener('contextmenu', function(e){
    if (linkFrom(e.target)) e.preventDefault();
  }, true);
  document.addEventListener('touchstart', function(e){
    var link = linkFrom(e.target);
    if (!link || !e.touches || !e.touches.length) return;
    url = link;
    startX = e.touches[0].clientX;
    startY = e.touches[0].clientY;
    if (timer) clearTimeout(timer);
    timer = setTimeout(function(){
      timer = null;
      if (url && window.MimoLink) window.MimoLink.onLongPress(url);
    }, 520);
  }, {passive: true, capture: true});
  document.addEventListener('touchmove', function(e){
    if (!timer || !e.touches || !e.touches.length) return;
    var dx = e.touches[0].clientX - startX;
    var dy = e.touches[0].clientY - startY;
    if (Math.sqrt(dx * dx + dy * dy) > 12) {
      clearTimeout(timer);
      timer = null;
    }
  }, {passive: true, capture: true});
  document.addEventListener('touchend', function(){
    if (timer) { clearTimeout(timer); timer = null; }
  }, true);
  document.addEventListener('touchcancel', function(){
    if (timer) { clearTimeout(timer); timer = null; }
  }, true);
})();
"""
        private const val DESKTOP_USER_AGENT =
            "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 " +
                "(KHTML, like Gecko) Chrome/140.0.0.0 Safari/537.36"
    }
}

sealed interface EngineMessage {
    data object DownloadStarted : EngineMessage
    data object DownloadFailed : EngineMessage
}

sealed interface JsDialog {
    val message: String

    data class Alert(override val message: String, val result: JsResult) : JsDialog
    data class Confirm(override val message: String, val result: JsResult) : JsDialog
    data class Prompt(
        override val message: String,
        val defaultValue: String,
        val result: JsPromptResult,
    ) : JsDialog
}
