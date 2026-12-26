package com.example.qodex.engine.diagnostics

import android.content.Context
import java.io.File
import java.io.InputStream

/**
 * Offline loader for the complete official WHATWG HTML5 named character references catalog
 * (2,231 entries: 2,125 semicolon-terminated + 106 legacy semicolon-less forms),
 * exported verbatim from Python 3's standard library `html.entities.html5`.
 *
 * Matching is strictly case-sensitive and supports WHATWG longest-prefix matching for
 * legacy semicolon-less references.
 */
object HtmlEntityCatalog {
    private const val ASSET_PATH = "diagnostics/html5_entities.txt"

    data class CatalogData(
        val allEntities: Set<String>,
        val semicolonEntities: Set<String>,
        val legacyEntities: Set<String>,
        val maxLegacyLength: Int
    )

    @Volatile
    private var cached: CatalogData? = null

    fun ensureLoaded(context: Context): CatalogData {
        cached?.let { return it }
        return synchronized(this) {
            cached?.let { return it }
            val loaded = runCatching {
                context.applicationContext.assets.open(ASSET_PATH).use(::parseStream)
            }.getOrNull() ?: loadFallback()
            cached = loaded
            loaded
        }
    }

    fun get(): CatalogData {
        cached?.let { return it }
        return synchronized(this) {
            cached?.let { return it }
            val loaded = loadFallback()
            cached = loaded
            loaded
        }
    }

    fun isKnownSemicolonEntity(nameWithoutAmpOrSemi: String): Boolean =
        "$nameWithoutAmpOrSemi;" in get().semicolonEntities

    fun isKnownLegacyEntity(nameWithoutAmp: String): Boolean =
        nameWithoutAmp in get().legacyEntities

    /**
     * Finds the longest valid legacy semicolon-less HTML5 named character reference
     * starting at [startOffset] (first character immediately after '&').
     * Returns the matched name (without '&' or ';'), or null if none matches.
     */
    fun findLongestLegacyMatch(content: String, startOffset: Int): String? {
        val data = get()
        val maxLen = minOf(data.maxLegacyLength, content.length - startOffset)
        if (maxLen <= 0) return null
        // Pre-scan contiguous ASCII alphanumeric characters up to maxLen
        var avail = 0
        while (avail < maxLen) {
            val c = content[startOffset + avail]
            if (c in 'a'..'z' || c in 'A'..'Z' || c in '0'..'9') avail++
            else break
        }
        for (len in avail downTo 2) {
            val candidate = content.substring(startOffset, startOffset + len)
            if (candidate in data.legacyEntities) return candidate
        }
        return null
    }

    /**
     * Checks whether the full sequence starting at [startOffset] (immediately after '&')
     * matches a semicolon-terminated HTML5 named reference, returning its name (without '&' or ';').
     */
    fun matchSemicolonEntity(content: String, startOffset: Int): String? {
        val n = content.length
        var p = startOffset
        while (p < n && (content[p] in 'a'..'z' || content[p] in 'A'..'Z' || content[p] in '0'..'9')) {
            p++
        }
        if (p == startOffset || p >= n || content[p] != ';') return null
        val name = content.substring(startOffset, p)
        return if (isKnownSemicolonEntity(name)) name else null
    }

    fun parseStream(input: InputStream): CatalogData {
        val all = HashSet<String>(3072)
        val semi = HashSet<String>(3072)
        val legacy = HashSet<String>(256)
        var maxLegacy = 0
        input.bufferedReader(Charsets.UTF_8).useLines { lines ->
            for (raw in lines) {
                val entry = raw.trim()
                if (entry.isEmpty()) continue
                all.add(entry)
                if (entry.endsWith(';')) {
                    semi.add(entry)
                } else {
                    legacy.add(entry)
                    if (entry.length > maxLegacy) maxLegacy = entry.length
                }
            }
        }
        return CatalogData(
            allEntities = all,
            semicolonEntities = semi,
            legacyEntities = legacy,
            maxLegacyLength = maxLegacy
        )
    }

    internal fun resetForTests() {
        synchronized(this) {
            cached = null
        }
    }

    private fun loadFallback(): CatalogData {
        // 1. Try classpath resource (e.g. Robolectric / packaged assets)
        HtmlEntityCatalog::class.java.classLoader?.getResourceAsStream(ASSET_PATH)?.use {
            return parseStream(it)
        }
        // 2. Try standard project paths for pure JVM tests
        val candidates = listOf(
            File("src/main/assets/$ASSET_PATH"),
            File("app/src/main/assets/$ASSET_PATH")
        )
        for (file in candidates) {
            if (file.isFile) {
                return file.inputStream().use(::parseStream)
            }
        }
        // Empty safe fallback — never crashes even if asset file is unexpectedly absent
        return CatalogData(emptySet(), emptySet(), emptySet(), 0)
    }
}
