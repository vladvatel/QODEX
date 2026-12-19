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
        val root = rootBuildDir()
        val safeProj = sanitizeSegmentStrict(projectId.ifBlank { "default" })
        val safeLang = sanitizeSegmentStrict(languageId.ifBlank { "generic" })
        val target = File(root, "$safeProj/$safeLang")
        require(isWithinDirectory(target, root) && target.canonicalPath != root.canonicalPath) {
            "Build workspace escapes isolated root directory."
        }
        target.mkdirs()
        return target
    }

    fun resolveOutputArtifact(
        projectId: String,
        languageId: String,
        artifactName: String
    ): File {
        val dir = workspaceFor(projectId, languageId)
        val cleanName = artifactName.replace('/', '_').replace('\\', '_').ifBlank { "out.bin" }
        require(cleanName != "." && cleanName != "..") { "Invalid artifact name: $artifactName" }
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
        val root = rootBuildDir()
        val safeProj = sanitizeSegmentStrict(projectId.ifBlank { "default" })
        val target = if (languageId == null) {
            File(root, safeProj)
        } else {
            File(root, "$safeProj/${sanitizeSegmentStrict(languageId)}")
        }
        if (isWithinDirectory(target, root) && target.canonicalPath != root.canonicalPath && target.exists()) {
            target.deleteRecursively()
        }
    }

    fun isWithinDirectory(candidate: File, rootDir: File): Boolean {
        val rootPath = runCatching { rootDir.canonicalPath }.getOrNull() ?: return false
        val targetPath = runCatching { candidate.canonicalPath }.getOrNull() ?: return false
        return targetPath == rootPath || targetPath.startsWith(rootPath + File.separator)
    }

    private fun sanitizeSegmentStrict(raw: String): String {
        val sanitized = raw.replace(Regex("[^A-Za-z0-9._-]"), "_")
        require(sanitized.isNotBlank() && sanitized != "." && sanitized != "..") {
            "Invalid workspace path segment: '$raw'"
        }
        return sanitized
    }
}
