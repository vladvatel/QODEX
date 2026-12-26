package com.example.qodex.engine.diagnostics

import com.example.qodex.engine.DiagnosticCoverage
import com.example.qodex.engine.DiagnosticLibrary
import com.example.qodex.model.CodeLanguage
import com.example.qodex.model.DiagnosticIssue
import com.example.qodex.model.DiagnosticStage
import com.example.qodex.model.IssueSeverity
import java.util.Collections

data class DiagnosticInput(
    val fileName: String,
    val relativePath: String,
    val content: String,
    val language: CodeLanguage,
    val contentHash: String = DiagnosticUtils.contentHash(content),
    val tabSize: Int = 4
)

interface LanguageDiagnosticDetector {
    val id: String
    val supportedLanguages: Set<CodeLanguage>
    fun detect(input: DiagnosticInput): List<DiagnosticIssue>
}

data class DiagnosticCacheKey(
    val relativePath: String,
    val language: CodeLanguage,
    val contentHash: String,
    val tabSize: Int
)

data class DiagnosticCacheStats(
    val hits: Long,
    val misses: Long,
    val entries: Int
)

/**
 * Modular, offline diagnostic engine with content-hash caching.
 * Each language routes to its real parser/lexer detector without regex fakes.
 */
object DiagnosticEngine {

    const val MAX_ANALYZE_BYTES = 512_000
    private const val MAX_CACHE_ENTRIES = 256

    private val detectors: List<LanguageDiagnosticDetector> = listOf(
        JsonDiagnosticDetector,
        HtmlDiagnosticDetector,
        CssDiagnosticDetector,
        JavaScriptStaticDetector,
        PythonStaticDetector,
        GenericBracketDetector
    )

    private val cache: MutableMap<DiagnosticCacheKey, List<DiagnosticIssue>> =
        Collections.synchronizedMap(
            object : LinkedHashMap<DiagnosticCacheKey, List<DiagnosticIssue>>(64, 0.75f, true) {
                override fun removeEldestEntry(
                    eldest: MutableMap.MutableEntry<DiagnosticCacheKey, List<DiagnosticIssue>>?
                ): Boolean = size > MAX_CACHE_ENTRIES
            }
        )

    @Volatile
    private var cacheHits: Long = 0L

    @Volatile
    private var cacheMisses: Long = 0L

    fun analyze(
        fileName: String,
        relativePath: String,
        content: String,
        language: CodeLanguage,
        tabSize: Int = 4,
        useCache: Boolean = true
    ): List<DiagnosticIssue> {
        val hash = DiagnosticUtils.contentHash(content)
        val key = DiagnosticCacheKey(relativePath, language, hash, tabSize)
        if (useCache) {
            cache[key]?.let { cached ->
                cacheHits++
                return cached
            }
            cacheMisses++
        }

        val results = computeDiagnostics(
            DiagnosticInput(
                fileName = fileName,
                relativePath = relativePath,
                content = content,
                language = language,
                contentHash = hash,
                tabSize = tabSize
            )
        )
        if (useCache) {
            cache[key] = results
        }
        return results
    }

    private fun computeDiagnostics(input: DiagnosticInput): List<DiagnosticIssue> {
        if (input.content.isBlank()) {
            val guide = DiagnosticLibrary.findByRuleId("info_empty_file")
            return listOf(
                DiagnosticIssue(
                    severity = IssueSeverity.INFORMATION,
                    fileName = input.fileName,
                    relativePath = input.relativePath,
                    line = null,
                    language = input.language,
                    stage = DiagnosticStage.INFORMATIONAL,
                    ruleId = "info_empty_file",
                    guideId = "info_empty_file",
                    coverageTag = DiagnosticCoverage.ACTIVE_DETECTOR.raw,
                    titleRo = guide?.titleRo ?: "Fișier gol",
                    titleEn = guide?.titleEn ?: "Empty file",
                    originalMessage = "QODEX.info.empty-file",
                    messageRo = "Fișierul este gol.",
                    messageEn = "File is empty.",
                    explanationRo = guide?.explanationRo,
                    explanationEn = guide?.explanationEn
                )
            )
        }

        val issues = mutableListOf<DiagnosticIssue>()
        val detector = detectors.firstOrNull { input.language in it.supportedLanguages }
            ?: GenericBracketDetector
        issues.addAll(detector.detect(input))

        // Informational TODO / FIXME markers (never classified as errors or warnings)
        scanTaskMarkers(input, issues)
        return issues
    }

    private fun scanTaskMarkers(input: DiagnosticInput, out: MutableList<DiagnosticIssue>) {
        val guide = DiagnosticLibrary.findByRuleId("info_task_marker")
        val lines = input.content.split("\n")
        lines.forEachIndexed { index, line ->
            if (line.contains("TODO", ignoreCase = true) || line.contains("FIXME", ignoreCase = true)) {
                out.add(
                    DiagnosticIssue(
                        severity = IssueSeverity.INFORMATION,
                        fileName = input.fileName,
                        relativePath = input.relativePath,
                        line = index + 1,
                        language = input.language,
                        stage = DiagnosticStage.INFORMATIONAL,
                        ruleId = "info_task_marker",
                        guideId = "info_task_marker",
                        coverageTag = DiagnosticCoverage.ACTIVE_DETECTOR.raw,
                        titleRo = guide?.titleRo ?: "Marcaj TODO / FIXME",
                        titleEn = guide?.titleEn ?: "TODO / FIXME marker",
                        originalMessage = "QODEX.info.task-marker",
                        messageRo = "Marcaj de lucru detectat: ${line.trim().take(72)}",
                        messageEn = "Task marker found: ${line.trim().take(72)}",
                        explanationRo = guide?.explanationRo,
                        explanationEn = guide?.explanationEn
                    )
                )
            }
        }
    }

    fun clearCache() {
        cache.clear()
        cacheHits = 0L
        cacheMisses = 0L
    }

    fun cacheStats(): DiagnosticCacheStats = DiagnosticCacheStats(
        hits = cacheHits,
        misses = cacheMisses,
        entries = cache.size
    )
}
