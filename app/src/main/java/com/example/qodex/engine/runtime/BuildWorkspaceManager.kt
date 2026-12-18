package com.example.qodex.engine.runtime

import android.content.Context
import java.io.File

/**
 * Manages isolated per-project, per-language build & artifact workspaces inside app cacheDir.
 * Keeps compiled objects, transpiled JS outputs, and temporary files strictly separated from user sources.
 */
class BuildWorkspaceManager(private val context: Context) {

    fun rootBuildDir(): File = File(context.cacheDir, "qodex_builds").apply { mkdirs() }

    fun workspaceFor(projectId: String, languageId: String): File {
        val safeProj = sanitizeSegment(projectId.ifBlank { "default" })
        val safeLang = sanitizeSegment(languageId.ifBlank { "generic" })
        return File(rootBuildDir(), "$safeProj/$safeLang").apply { mkdirs() }
    }

    fun resolveOutputArtifact(
        projectId: String,
        languageId: String,
        artifactName: String
    ): File {
        val dir = workspaceFor(projectId, languageId)
        val cleanName = artifactName.replace('/', '_').replace('\\', '_').ifBlank { "out.bin" }
        val target = File(dir, cleanName)
        require(isWithinDirectory(target, dir)) { "Artifact escapes isolated build workspace." }
        return target
    }

    fun writeArtifactText(
        projectId: String,
        languageId: String,
        artifactName: String,
        content: String
    ): File {
        val target = resolveOutputArtifact(projectId, languageId, artifactName)
        target.writeText(content)
        return target
    }

    fun clearWorkspace(projectId: String, languageId: String? = null) {
        val safeProj = sanitizeSegment(projectId.ifBlank { "default" })
        val target = if (languageId == null) {
            File(rootBuildDir(), safeProj)
        } else {
            File(rootBuildDir(), "$safeProj/${sanitizeSegment(languageId)}")
        }
        if (target.exists()) {
            target.deleteRecursively()
        }
    }

    fun isWithinDirectory(candidate: File, rootDir: File): Boolean {
        val rootPath = runCatching { rootDir.canonicalPath }.getOrNull() ?: return false
        val targetPath = runCatching { candidate.canonicalPath }.getOrNull() ?: return false
        return targetPath == rootPath || targetPath.startsWith(rootPath + File.separator)
    }

    private fun sanitizeSegment(raw: String): String =
        raw.replace(Regex("[^A-Za-z0-9._-]"), "_")
}
