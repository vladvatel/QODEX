package com.example.qodex.engine

import com.example.qodex.engine.diagnostics.DiagnosticCacheStats
import com.example.qodex.engine.diagnostics.DiagnosticEngine
import com.example.qodex.engine.diagnostics.JsonDiagnosticDetector
import com.example.qodex.model.CodeLanguage
import com.example.qodex.model.DiagnosticIssue

internal data class StrictJsonError(
    val ruleId: String,
    val originalIdentifier: String,
    val line: Int,
    val column: Int,
    val offset: Int,
    val messageRo: String,
    val messageEn: String
)

/**
 * Compatibility facade over the modular offline [DiagnosticEngine].
 */
object StaticCodeAnalyzer {

    const val MAX_ANALYZE_BYTES = DiagnosticEngine.MAX_ANALYZE_BYTES

    fun analyze(
        fileName: String,
        relativePath: String,
        content: String,
        language: CodeLanguage,
        tabSize: Int = 4,
        useCache: Boolean = true
    ): List<DiagnosticIssue> = DiagnosticEngine.analyze(
        fileName = fileName,
        relativePath = relativePath,
        content = content,
        language = language,
        tabSize = tabSize,
        useCache = useCache
    )

    fun clearCache() = DiagnosticEngine.clearCache()

    fun cacheStats(): DiagnosticCacheStats = DiagnosticEngine.cacheStats()

    internal fun findStrictJsonErrorLine(content: String): Int? =
        JsonDiagnosticDetector.parseLegacy(content)?.line

    internal fun findStrictJsonError(content: String): StrictJsonError? =
        JsonDiagnosticDetector.parseLegacy(content)
}
