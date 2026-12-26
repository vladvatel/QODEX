package com.example.qodex.engine.diagnostics

import com.example.qodex.model.DiagnosticQuickFix
import java.security.MessageDigest

object DiagnosticUtils {

    fun contentHash(content: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(content.toByteArray(Charsets.UTF_8))
        val hex = CharArray(digest.size * 2)
        val digits = "0123456789abcdef"
        for (i in digest.indices) {
            val v = digest[i].toInt() and 0xFF
            hex[i * 2] = digits[v ushr 4]
            hex[i * 2 + 1] = digits[v and 0x0F]
        }
        return String(hex)
    }

    fun buildQuickFix(
        content: String,
        contentHash: String,
        id: String,
        labelRo: String,
        labelEn: String,
        descriptionRo: String,
        descriptionEn: String,
        startOffset: Int,
        endOffset: Int,
        replacement: String
    ): DiagnosticQuickFix? {
        if (startOffset < 0 || endOffset < startOffset || endOffset > content.length) return null
        val updated = content.substring(0, startOffset) + replacement + content.substring(endOffset)
        if (updated == content) return null

        val contextRadius = 24
        val origStart = (startOffset - contextRadius).coerceAtLeast(0)
        val origEnd = (endOffset + contextRadius).coerceAtMost(content.length)
        val fixedEnd = (origEnd + (replacement.length - (endOffset - startOffset))).coerceIn(origStart, updated.length)

        val origPrefix = if (origStart > 0) "…" else ""
        val origSuffix = if (origEnd < content.length) "…" else ""
        val fixedSuffix = if (fixedEnd < updated.length) "…" else ""

        return DiagnosticQuickFix(
            id = id,
            labelRo = labelRo,
            labelEn = labelEn,
            descriptionRo = descriptionRo,
            descriptionEn = descriptionEn,
            startOffset = startOffset,
            endOffset = endOffset,
            replacement = replacement,
            originalSnippet = (origPrefix + content.substring(origStart, origEnd) + origSuffix).replace("\t", "⇥"),
            fixedSnippet = (origPrefix + updated.substring(origStart, fixedEnd) + fixedSuffix).replace("\t", "⇥"),
            expectedContentHash = contentHash
        )
    }
}

class LineIndex(content: String) {
    private val lineStarts: IntArray

    init {
        val starts = ArrayList<Int>(maxOf(16, content.length / 40))
        starts.add(0)
        for (i in content.indices) {
            if (content[i] == '\n') {
                starts.add(i + 1)
            }
        }
        lineStarts = starts.toIntArray()
    }

    fun lineAndColumn(offset: Int): Pair<Int, Int> {
        val safe = offset.coerceAtLeast(0)
        var lo = 0
        var hi = lineStarts.lastIndex
        while (lo <= hi) {
            val mid = (lo + hi) ushr 1
            if (lineStarts[mid] <= safe) lo = mid + 1 else hi = mid - 1
        }
        val lineIdx = hi.coerceAtLeast(0)
        return (lineIdx + 1) to (safe - lineStarts[lineIdx] + 1)
    }

    fun lineOf(offset: Int): Int = lineAndColumn(offset).first
    fun columnOf(offset: Int): Int = lineAndColumn(offset).second
}
