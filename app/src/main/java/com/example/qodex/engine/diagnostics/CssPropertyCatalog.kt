package com.example.qodex.engine.diagnostics

import android.content.Context
import java.io.File
import java.io.InputStream

enum class CssPropertyStatus(val raw: String) {
    STANDARD("standard"),
    NONSTANDARD("nonstandard"),
    EXPERIMENTAL("experimental"),
    OBSOLETE("obsolete");

    companion object {
        fun fromRaw(raw: String?): CssPropertyStatus? =
            entries.firstOrNull { it.raw.equals(raw, ignoreCase = true) }
    }
}

/**
 * Offline loader for the CSS property and at-rule descriptor catalog derived from:
 * - `mdn/data` (`css/properties.json`: 675 entries; `css/at-rules.json`: 36 official descriptors)
 * - `@mdn/browser-compat-data` v8.1.14 (263 additional vendor-prefixed properties & aliases)
 *
 * Total: 938 offline properties retaining separate status (`standard`, `nonstandard`,
 * `experimental`, `obsolete`) and provenance (`mdn/data` vs `mdn/bcd`).
 * Custom properties (`--*`) remain permitted separately in [CssDiagnosticDetector].
 */
object CssPropertyCatalog {
    private const val PROPERTIES_ASSET_PATH = "diagnostics/css_properties.txt"
    private const val DESCRIPTORS_ASSET_PATH = "diagnostics/css_descriptors.txt"

    data class CatalogData(
        val propertyStatuses: Map<String, String>,
        val propertySources: Map<String, String>,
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
                val (props, sources) = context.applicationContext.assets.open(PROPERTIES_ASSET_PATH)
                    .use(::parsePropertiesWithSourcesStream)
                val descs = runCatching {
                    context.applicationContext.assets.open(DESCRIPTORS_ASSET_PATH).use(::parseDescriptorsStream)
                }.getOrDefault(emptyMap())
                CatalogData(props, sources, descs)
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

    fun statusEnumOf(propertyNameLower: String): CssPropertyStatus? =
        CssPropertyStatus.fromRaw(statusOf(propertyNameLower))

    fun sourceOf(propertyNameLower: String): String? =
        get().propertySources[propertyNameLower]

    fun parsePropertiesStream(input: InputStream): Map<String, String> =
        parsePropertiesWithSourcesStream(input).first

    fun parsePropertiesWithSourcesStream(input: InputStream): Pair<Map<String, String>, Map<String, String>> {
        val statuses = LinkedHashMap<String, String>(1024)
        val sources = LinkedHashMap<String, String>(1024)
        input.bufferedReader(Charsets.UTF_8).useLines { lines ->
            for (raw in lines) {
                val line = raw.trim()
                if (line.isEmpty() || line.startsWith("#")) continue
                val parts = line.split('\t')
                val prop = parts[0].trim().lowercase()
                if (prop.isEmpty()) continue
                val status = parts.getOrNull(1)?.trim()?.lowercase()?.ifEmpty { "standard" } ?: "standard"
                val source = parts.getOrNull(2)?.trim()?.ifEmpty { "mdn/data" } ?: "mdn/data"
                statuses[prop] = status
                sources[prop] = source
            }
        }
        return statuses to sources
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
        val (props, sources) = loadStreamWithFallback(PROPERTIES_ASSET_PATH)
            ?.use(::parsePropertiesWithSourcesStream)
            ?: (emptyMap<String, String>() to emptyMap())
        val descs = loadStreamWithFallback(DESCRIPTORS_ASSET_PATH)?.use(::parseDescriptorsStream) ?: emptyMap()
        return CatalogData(props, sources, descs)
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
