package com.example.qodex.engine.diagnostics

import com.example.qodex.model.DiagnosticQuickFix

/**
 * Pure, deterministic Quick Fix applier that never overwrites concurrent edits.
 */
object QuickFixApplier {

    sealed class ApplyResult {
        data class Applied(
            val newContent: String,
            val cursorOffset: Int
        ) : ApplyResult()

        data class RejectedStaleContent(
            val reasonRo: String,
            val reasonEn: String
        ) : ApplyResult()

        data class RejectedInvalidRange(
            val reasonRo: String,
            val reasonEn: String
        ) : ApplyResult()
    }

    fun apply(currentContent: String, fix: DiagnosticQuickFix): ApplyResult {
        val currentHash = DiagnosticUtils.contentHash(currentContent)
        if (currentHash != fix.expectedContentHash) {
            return ApplyResult.RejectedStaleContent(
                reasonRo = "Fișierul a fost modificat între timp. Reanalizează problema înainte de a aplica repararea.",
                reasonEn = "The file changed since this diagnostic was generated. Re-scan before applying the fix."
            )
        }
        if (fix.startOffset < 0 || fix.endOffset < fix.startOffset || fix.endOffset > currentContent.length) {
            return ApplyResult.RejectedInvalidRange(
                reasonRo = "Intervalul reparării nu mai este valid pentru conținutul actual.",
                reasonEn = "The quick-fix range is invalid for the current file content."
            )
        }
        val updated = currentContent.substring(0, fix.startOffset) +
            fix.replacement +
            currentContent.substring(fix.endOffset)
        return ApplyResult.Applied(
            newContent = updated,
            cursorOffset = (fix.startOffset + fix.replacement.length).coerceIn(0, updated.length)
        )
    }
}
