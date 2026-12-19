package com.example.qodex.engine

import android.util.Base64
import com.example.qodex.model.CodeLanguage
import com.example.qodex.model.EditorTab
import java.io.File

/**
 * Bundles local HTML preview resources (stylesheets, scripts, and small images < 1 MB)
 * inline so the preview WebView never needs file:// access or external file URL permissions.
 */
object HtmlPreviewBundler {

    const val NEUTRAL_BASE_URL = "about:blank"
    const val MAX_INLINE_IMAGE_BYTES = 1_048_576L // 1 MB

    private val LINK_TAG_REGEX = Regex(
        pattern = """<link\b([^>]*)>""",
        option = RegexOption.IGNORE_CASE
    )
    private val SCRIPT_SRC_TAG_REGEX = Regex(
        pattern = """<script\b([^>]*\bsrc\s*=\s*["']([^"']+)["'][^>]*)>\s*</script\s*>""",
        option = RegexOption.IGNORE_CASE
    )
    private val IMG_TAG_REGEX = Regex(
        pattern = """<img\b([^>]*)>""",
        option = RegexOption.IGNORE_CASE
    )
    private val ATTR_HREF_REGEX = Regex("""\bhref\s*=\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE)
    private val ATTR_REL_REGEX = Regex("""\brel\s*=\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE)
    private val ATTR_SRC_REGEX = Regex("""\bsrc\s*=\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE)
    private val CLOSING_SCRIPT_REGEX = Regex("""</script""", RegexOption.IGNORE_CASE)

    fun bundle(
        projectRootPath: String,
        entryHtmlFile: File?,
        openTabs: List<EditorTab>,
        allProjectFiles: List<File>
    ): Pair<String, String> {
        val projectRoot = File(projectRootPath)
        val openByCanonical = openTabs.mapNotNull { tab ->
            runCatching { File(tab.filePath).canonicalPath to tab }.getOrNull()
        }.toMap()
        val activeTab = openTabs.firstOrNull {
            entryHtmlFile != null && runCatching {
                File(it.filePath).canonicalPath == entryHtmlFile.canonicalPath
            }.getOrDefault(false)
        }

        val htmlSource: String
        val title: String
        val baseDir: File

        if (entryHtmlFile != null) {
            htmlSource = activeTab?.content ?: runCatching { entryHtmlFile.readText() }.getOrDefault("")
            title = entryHtmlFile.name
            baseDir = entryHtmlFile.parentFile ?: projectRoot
            val inlined = inlineRelativeResources(
                html = htmlSource,
                baseDir = baseDir,
                projectRoot = projectRoot,
                openByCanonical = openByCanonical
            )
            return title to inlined
        }

        // Fallback page only when the project contains zero HTML files.
        val firstCss = allProjectFiles.firstOrNull { CodeLanguage.fromFileName(it.name) == CodeLanguage.CSS }
            ?.let { file ->
                val canon = runCatching { file.canonicalPath }.getOrNull()
                canon?.let { openByCanonical[it]?.content } ?: runCatching { file.readText() }.getOrDefault("")
            }.orEmpty()
        val firstJs = allProjectFiles.firstOrNull { CodeLanguage.fromFileName(it.name) == CodeLanguage.JAVASCRIPT }
            ?.let { file ->
                val canon = runCatching { file.canonicalPath }.getOrNull()
                canon?.let { openByCanonical[it]?.content } ?: runCatching { file.readText() }.getOrDefault("")
            }.orEmpty()

        val safeJs = escapeScriptEndTag(firstJs)
        val fallbackHtml = """
            <!DOCTYPE html>
            <html><head><meta charset="utf-8"><style>$firstCss</style></head>
            <body style="background:#0b1220;color:#e2e8f0;font-family:sans-serif;padding:20px;">
              <h2>QODEX Preview</h2>
              <div id="output"></div>
              <script>$safeJs</script>
            </body></html>
        """.trimIndent()
        return "index.html" to fallbackHtml
    }

    internal fun escapeScriptEndTag(js: String): String =
        CLOSING_SCRIPT_REGEX.replace(js, Regex.escapeReplacement("""<\/script"""))

    private fun inlineRelativeResources(
        html: String,
        baseDir: File,
        projectRoot: File,
        openByCanonical: Map<String, EditorTab>
    ): String {
        val withCss = LINK_TAG_REGEX.replace(html) { match ->
            val attrs = match.groupValues[1]
            val rel = ATTR_REL_REGEX.find(attrs)?.groupValues?.get(1).orEmpty()
            val href = ATTR_HREF_REGEX.find(attrs)?.groupValues?.get(1).orEmpty()
            if (!rel.contains("stylesheet", ignoreCase = true) || href.isBlank() || isExternalOrSpecialUri(href)) {
                match.value
            } else {
                val resolved = resolveWithinProject(baseDir, projectRoot, href) ?: return@replace match.value
                val cssText = readTextWithOpenTabs(resolved, openByCanonical) ?: return@replace match.value
                "<style>/* ${resolved.name} */\n$cssText\n</style>"
            }
        }

        val withJs = SCRIPT_SRC_TAG_REGEX.replace(withCss) { match ->
            val src = match.groupValues[2]
            if (src.isBlank() || isExternalOrSpecialUri(src)) {
                match.value
            } else {
                val resolved = resolveWithinProject(baseDir, projectRoot, src) ?: return@replace match.value
                val jsText = readTextWithOpenTabs(resolved, openByCanonical) ?: return@replace match.value
                "<script>/* ${resolved.name} */\n${escapeScriptEndTag(jsText)}\n</script>"
            }
        }

        return IMG_TAG_REGEX.replace(withJs) { match ->
            val attrs = match.groupValues[1]
            val srcMatch = ATTR_SRC_REGEX.find(attrs) ?: return@replace match.value
            val src = srcMatch.groupValues[1]
            if (src.isBlank() || isExternalOrSpecialUri(src)) {
                match.value
            } else {
                val resolved = resolveWithinProject(baseDir, projectRoot, src) ?: return@replace match.value
                val dataUri = encodeSmallImageAsDataUri(resolved) ?: return@replace match.value
                val replacedAttrs = attrs.replaceRange(srcMatch.range, "src=\"$dataUri\"")
                "<img$replacedAttrs>"
            }
        }
    }

    private fun isExternalOrSpecialUri(uri: String): Boolean {
        val trimmed = uri.trim().lowercase()
        return trimmed.startsWith("http://") ||
            trimmed.startsWith("https://") ||
            trimmed.startsWith("//") ||
            trimmed.startsWith("data:") ||
            trimmed.startsWith("javascript:") ||
            trimmed.startsWith("mailto:") ||
            trimmed.startsWith("tel:")
    }

    private fun resolveWithinProject(baseDir: File, projectRoot: File, relativeRef: String): File? {
        val cleanPath = relativeRef.substringBefore('#').substringBefore('?').trim()
        if (cleanPath.isEmpty()) return null
        val rootCanon = runCatching { projectRoot.canonicalPath }.getOrNull() ?: return null
        val candidate = if (cleanPath.startsWith("/")) {
            File(projectRoot, cleanPath.removePrefix("/"))
        } else {
            File(baseDir, cleanPath)
        }
        val candCanon = runCatching { candidate.canonicalPath }.getOrNull() ?: return null
        val inside = candCanon == rootCanon || candCanon.startsWith(rootCanon + File.separator)
        return candidate.takeIf { inside && it.exists() && it.isFile }
    }

    private fun readTextWithOpenTabs(file: File, openByCanonical: Map<String, EditorTab>): String? {
        val canon = runCatching { file.canonicalPath }.getOrNull() ?: return null
        openByCanonical[canon]?.let { return it.content }
        return runCatching { file.readText() }.getOrNull()
    }

    private fun encodeSmallImageAsDataUri(file: File): String? {
        if (file.length() <= 0L || file.length() >= MAX_INLINE_IMAGE_BYTES) return null
        val mime = when (file.extension.lowercase()) {
            "png" -> "image/png"
            "jpg", "jpeg" -> "image/jpeg"
            "gif" -> "image/gif"
            "webp" -> "image/webp"
            "svg" -> "image/svg+xml"
            "ico" -> "image/x-icon"
            else -> return null
        }
        return runCatching {
            val bytes = file.readBytes()
            val encoded = Base64.encodeToString(bytes, Base64.NO_WRAP)
            "data:$mime;base64,$encoded"
        }.getOrNull()
    }
}
