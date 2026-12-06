package app.mimo.browser.data

import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Pure-Kotlin rules for the favicon cache. Kept away from android.net.Uri so
 * the key normalisation and resize maths stay testable on a plain JVM.
 */
object FaviconKey {

    fun of(url: String): String? {
        val trimmed = url.trim().lowercase()
        val schemeEnd = trimmed.indexOf("://")
        if (schemeEnd <= 0) return null
        val scheme = trimmed.substring(0, schemeEnd)
        if (scheme != "http" && scheme != "https") return null

        var authority = trimmed.substring(schemeEnd + 3)
        val pathStart = authority.indexOfFirst { it == '/' || it == '?' || it == '#' }
        if (pathStart >= 0) authority = authority.substring(0, pathStart)

        val credentialsEnd = authority.lastIndexOf('@')
        if (credentialsEnd >= 0) authority = authority.substring(credentialsEnd + 1)

        val bracketed = authority.startsWith("[")
        if (bracketed) {
            val close = authority.indexOf(']')
            if (close <= 1) return null
            authority = authority.substring(0, close + 1)
        } else {
            val portStart = authority.indexOf(':')
            if (portStart >= 0) authority = authority.substring(0, portStart)
        }

        authority = authority.trimEnd('.')
        if (authority.startsWith("www.")) authority = authority.removePrefix("www.")
        if (authority.isEmpty() || authority == "www") return null
        if (authority.any { it.isWhitespace() || it == '/' || it == '@' }) return null
        if (!bracketed && authority.contains(':')) return null
        return authority
    }
}

object FaviconCodecRules {

    const val MAX_DIMENSION = 4096
    const val MAX_STORED_BYTES = 64_000

    /** Returns null for impossible dimensions, and never upscales. */
    fun targetSize(width: Int, height: Int, maxDim: Int = 96): Pair<Int, Int>? {
        if (width <= 0 || height <= 0) return null
        if (width > MAX_DIMENSION || height > MAX_DIMENSION) return null
        val scale = min(1f, maxDim.toFloat() / max(width, height).toFloat())
        if (scale >= 1f) return width to height
        return max(1, (width * scale).roundToInt()) to
            max(1, (height * scale).roundToInt())
    }

    fun shouldStore(bytes: ByteArray, maxBytes: Int = MAX_STORED_BYTES): Boolean =
        bytes.isNotEmpty() && bytes.size <= maxBytes
}

/** Thread-safe LRU with access order, used as the decoded-bitmap mirror. */
class FaviconMemoryCache<V>(private val maxEntries: Int = 96) {

    private val entries = object : LinkedHashMap<String, V>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, V>?): Boolean =
            size > maxEntries
    }

    fun peek(key: String): V? = synchronized(entries) { entries[key] }

    fun put(key: String, value: V) {
        synchronized(entries) { entries[key] = value }
    }

    fun evictAll() {
        synchronized(entries) { entries.clear() }
    }

    fun size(): Int = synchronized(entries) { entries.size }
}
