package com.example.qodex.data

import android.content.Context
import android.net.Uri
import com.example.qodex.model.ProjectInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

class ZipProjectManager(
    private val context: Context,
    private val fileRepository: ProjectFileRepository
) {

    suspend fun exportProjectAsZip(projectRootPath: String, destinationUri: Uri): Result<Int> =
        withContext(Dispatchers.IO) {
            runCatching {
                val rootDir = File(projectRootPath)
                require(rootDir.exists() && rootDir.isDirectory) { "Project directory not found" }
                var fileCount = 0
                context.contentResolver.openOutputStream(destinationUri)?.use { out ->
                    ZipOutputStream(out).use { zipOut ->
                        rootDir.walkTopDown().forEach { file ->
                            val relPath = file.relativeTo(rootDir).path.replace('\\', '/')
                            if (relPath.isEmpty()) return@forEach
                            if (file.isDirectory) {
                                zipOut.putNextEntry(ZipEntry("$relPath/"))
                                zipOut.closeEntry()
                            } else {
                                zipOut.putNextEntry(ZipEntry(relPath))
                                FileInputStream(file).use { input ->
                                    input.copyTo(zipOut)
                                }
                                zipOut.closeEntry()
                                fileCount++
                            }
                        }
                    }
                } ?: error("Cannot open output stream for selected URI")
                fileCount
            }
        }

    suspend fun exportSingleFile(filePath: String, destinationUri: Uri): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val source = File(filePath)
                require(source.exists() && source.isFile) { "Source file not found" }
                context.contentResolver.openOutputStream(destinationUri)?.use { out ->
                    FileInputStream(source).use { input ->
                        input.copyTo(out)
                    }
                } ?: error("Cannot open output stream")
                Unit
            }
        }

    suspend fun importZipAsProject(sourceUri: Uri, rawProjectName: String): Result<ProjectInfo> =
        withContext(Dispatchers.IO) {
            runCatching {
                val baseName = rawProjectName.trim()
                    .replace("/", "")
                    .replace("\\", "")
                    .ifEmpty { "ImportedProject_${System.currentTimeMillis() % 10000}" }
                var targetDir = File(fileRepository.projectsRootDir, baseName)
                if (targetDir.exists()) {
                    targetDir = File(fileRepository.projectsRootDir, "${baseName}_${System.currentTimeMillis() % 1000}")
                }
                targetDir.mkdirs()

                val canonicalRoot = targetDir.canonicalPath
                var importedCount = 0

                context.contentResolver.openInputStream(sourceUri)?.use { input ->
                    ZipInputStream(input).use { zipIn ->
                        var entry = zipIn.nextEntry
                        while (entry != null) {
                            val outFile = File(targetDir, entry.name)
                            // Guard against Zip Slip path traversal
                            val canonicalOut = outFile.canonicalPath
                            require(canonicalOut.startsWith(canonicalRoot + File.separator) || canonicalOut == canonicalRoot) {
                                "Unsafe ZIP entry path: ${entry.name}"
                            }
                            if (entry.isDirectory) {
                                outFile.mkdirs()
                            } else {
                                outFile.parentFile?.mkdirs()
                                FileOutputStream(outFile).use { fos ->
                                    zipIn.copyTo(fos)
                                }
                                importedCount++
                            }
                            zipIn.closeEntry()
                            entry = zipIn.nextEntry
                        }
                    }
                } ?: error("Cannot open selected ZIP archive")

                require(importedCount > 0) { "ZIP archive contains no files" }

                ProjectInfo(
                    id = targetDir.name,
                    name = targetDir.name,
                    rootPath = targetDir.absolutePath,
                    lastModifiedMillis = targetDir.lastModified()
                )
            }
        }
}
