package com.example.qodex.engine.diagnostics

import android.content.Context
import java.io.File
import java.io.InputStream

/**
 * Offline loader for the CSS property and at-rule descriptor catalog derived from
 * `mdn/data` (`css/properties.json`: 675 entries covering standard, experimental,
 * nonstandard, and obsolete properties; `css/at-rules.json`: 36 official descriptors).
 *
 * Custom properties (`--*`) and vendor-prefixed properties (`-webkit-*`, `-moz-*`, etc.)
 * are handled separately by [CssDiagnosticDetector].
 */
object CssPropertyCatalog {
    private const val PROPERTIES_ASSET_PATH = "diagnostics/css_properties.txt"
    private const val DESCRIPTORS_ASSET_PATH = "diagnostics/css_descriptors.txt"

    data class CatalogData(
        val propertyStatuses: Map<String, String>,
        val descriptorsByAtRule: Map<String, Set<String>>
    ) {
        val allProperties: Set<String> get() = propertyStatuses.keys
    }

    @Volatile
    private var cached: CatalogData? = null

    fun ensureLoaded(context: Context): CatalogData {
        cached?.let { return it }
        return synchronized(this) {
            cached?.let { return it }
            val loaded = runCatching {
                val props = context.applicationContext.assets.open(PROPERTIES_ASSET_PATH).use(::parsePropertiesStream)
                val descs = runCatching {
                    context.applicationContext.assets.open(DESCRIPTORS_ASSET_PATH).use(::parseDescriptorsStream)
                }.getOrDefault(emptyMap())
                CatalogData(props, descs)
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

    fun isKnownProperty(propertyNameLower: String): Boolean =
        propertyNameLower in get().propertyStatuses

    fun isKnownDescriptorForAtRule(atRuleLower: String, descriptorLower: String): Boolean =
        descriptorLower in (get().descriptorsByAtRule[atRuleLower] ?: emptySet())

    fun statusOf(propertyNameLower: String): String? =
        get().propertyStatuses[propertyNameLower]

    fun parsePropertiesStream(input: InputStream): Map<String, String> {
        val map = LinkedHashMap<String, String>(1024)
        input.bufferedReader(Charsets.UTF_8).useLines { lines ->
            for (raw in lines) {
                val line = raw.trim()
                if (line.isEmpty() || line.startsWith("#")) continue
                val tab = line.indexOf('\t')
                if (tab > 0) {
                    val prop = line.substring(0, tab).trim().lowercase()
                    val status = line.substring(tab + 1).trim().lowercase()
                    if (prop.isNotEmpty()) map[prop] = status
                } else {
                    map[line.lowercase()] = "standard"
                }
            }
        }
        return map
    }

    fun parseDescriptorsStream(input: InputStream): Map<String, Set<String>> {
        val map = HashMap<String, MutableSet<String>>()
        input.bufferedReader(Charsets.UTF_8).useLines { lines ->
            for (raw in lines) {
                val line = raw.trim()
                if (line.isEmpty() || line.startsWith("#")) continue
                val tab = line.indexOf('\t')
                if (tab > 0) {
                    val atRule = line.substring(0, tab).trim().lowercase()
                    val descriptor = line.substring(tab + 1).trim().lowercase()
                    if (atRule.isNotEmpty() && descriptor.isNotEmpty()) {
                        map.getOrPut(atRule) { HashSet() }.add(descriptor)
                    }
                }
            }
        }
        return map
    }

    internal fun resetForTests() {
        synchronized(this) {
            cached = null
        }
    }

    private fun loadFallback(): CatalogData {
        val props = loadStreamWithFallback(PROPERTIES_ASSET_PATH)?.use(::parsePropertiesStream) ?: emptyMap()
        val descs = loadStreamWithFallback(DESCRIPTORS_ASSET_PATH)?.use(::parseDescriptorsStream) ?: emptyMap()
        return CatalogData(props, descs)
    }

    private fun loadStreamWithFallback(assetPath: String): InputStream? {
        CssPropertyCatalog::class.java.classLoader?.getResourceAsStream(assetPath)?.let { return it }
        val candidates = listOf(
            File("src/main/assets/$assetPath"),
            File("app/src/main/assets/$assetPath")
        )
        return candidates.firstOrNull { it.isFile }?.inputStream()
    }
}
