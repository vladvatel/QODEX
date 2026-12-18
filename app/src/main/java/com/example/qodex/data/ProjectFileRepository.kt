package com.example.qodex.data

import android.content.Context
import com.example.qodex.model.CodeLanguage
import com.example.qodex.model.FileNode
import com.example.qodex.model.ProjectInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

data class ProjectSearchMatch(
    val relativePath: String,
    val absolutePath: String,
    val fileName: String,
    val lineNumber: Int,
    val linePreview: String
)

class ProjectFileRepository(private val context: Context) {

    val projectsRootDir: File
        get() = File(context.filesDir, "qodex_projects").apply { mkdirs() }

    suspend fun ensureDemoProjectExists(): ProjectInfo = withContext(Dispatchers.IO) {
        val existing = listProjects()
        if (existing.isNotEmpty()) {
            val starter = existing.firstOrNull { it.id == "QodexStarter" }
            if (starter != null) {
                val metaFile = File(starter.rootPath, "metadata.json")
                if (!metaFile.exists()) {
                    metaFile.writeText(DEMO_METADATA_JSON)
                }
            }
            return@withContext starter ?: existing.first()
        }
        val demoDir = File(projectsRootDir, "QodexStarter").apply { mkdirs() }
        File(demoDir, "main.py").writeText(DEMO_MAIN_PY)
        File(demoDir, "test.py").writeText(DEMO_TEST_PY)
        File(demoDir, "config.json").writeText(DEMO_CONFIG_JSON)
        File(demoDir, "metadata.json").writeText(DEMO_METADATA_JSON)

        val webDir = File(demoDir, "web").apply { mkdirs() }
        File(webDir, "index.html").writeText(DEMO_INDEX_HTML)
        File(webDir, "style.css").writeText(DEMO_STYLE_CSS)
        File(webDir, "app.js").writeText(DEMO_APP_JS)

        ProjectInfo(
            id = demoDir.name,
            name = demoDir.name,
            rootPath = demoDir.absolutePath,
            lastModifiedMillis = demoDir.lastModified()
        )
    }

    suspend fun listProjects(): List<ProjectInfo> = withContext(Dispatchers.IO) {
        projectsRootDir.listFiles()
            ?.filter { it.isDirectory }
            ?.sortedBy { it.name.lowercase() }
            ?.map { dir ->
                ProjectInfo(
                    id = dir.name,
                    name = dir.name,
                    rootPath = dir.absolutePath,
                    lastModifiedMillis = dir.lastModified()
                )
            }
            ?: emptyList()
    }

    suspend fun createProject(rawName: String): Result<ProjectInfo> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanName = sanitizeName(rawName)
            require(cleanName.isNotEmpty()) { "Invalid project name" }
            val dir = File(projectsRootDir, cleanName)
            require(!dir.exists()) { "Project already exists" }
            dir.mkdirs()
            File(dir, "main.py").writeText(
                """
                # $cleanName - QODEX Offline Project
                def main():
                    print("Hello from $cleanName")

                if __name__ == "__main__":
                    main()
                """.trimIndent() + "\n"
            )
            File(dir, "config.json").writeText(
                """
                {
                  "project": "$cleanName",
                  "offline": true,
                  "version": "1.0.0"
                }
                """.trimIndent() + "\n"
            )
            ProjectInfo(
                id = dir.name,
                name = dir.name,
                rootPath = dir.absolutePath,
                lastModifiedMillis = dir.lastModified()
            )
        }
    }

    suspend fun loadFileTree(projectRootPath: String): List<FileNode> = withContext(Dispatchers.IO) {
        val root = File(projectRootPath)
        if (!root.exists() || !root.isDirectory) return@withContext emptyList()
        buildTreeChildren(root, root)
    }

    private fun buildTreeChildren(rootDir: File, currentDir: File): List<FileNode> {
        val children = currentDir.listFiles() ?: return emptyList()
        return children
            .sortedWith(compareBy<File> { !it.isDirectory }.thenBy { it.name.lowercase() })
            .map { file ->
                val relPath = file.relativeTo(rootDir).path.replace('\\', '/')
                FileNode(
                    name = file.name,
                    relativePath = relPath,
                    absolutePath = file.absolutePath,
                    isDirectory = file.isDirectory,
                    sizeBytes = if (file.isFile) file.length() else 0L,
                    language = CodeLanguage.fromFileName(file.name),
                    children = if (file.isDirectory) buildTreeChildren(rootDir, file) else emptyList()
                )
            }
    }

    suspend fun readFile(absolutePath: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val file = File(absolutePath)
            require(file.exists() && file.isFile) { "File not found" }
            file.readText()
        }
    }

    suspend fun writeFile(absolutePath: String, content: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val file = File(absolutePath)
            file.parentFile?.mkdirs()
            file.writeText(content)
        }
    }

    suspend fun createEntry(
        parentDirPath: String,
        rawName: String,
        isDirectory: Boolean
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val clean = sanitizeName(rawName)
            require(clean.isNotEmpty()) { "Invalid name" }
            val target = File(parentDirPath, clean)
            require(!target.exists()) { "Entry already exists" }
            if (isDirectory) {
                require(target.mkdirs()) { "Could not create directory" }
            } else {
                target.parentFile?.mkdirs()
                require(target.createNewFile()) { "Could not create file" }
                target.writeText(defaultTemplateFor(clean))
            }
            target
        }
    }

    suspend fun renameEntry(absolutePath: String, newRawName: String): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val clean = sanitizeName(newRawName)
            require(clean.isNotEmpty()) { "Invalid name" }
            val source = File(absolutePath)
            require(source.exists()) { "Source does not exist" }
            val target = File(source.parentFile, clean)
            require(!target.exists()) { "Target name already exists" }
            require(source.renameTo(target)) { "Rename failed" }
            target
        }
    }

    suspend fun deleteEntry(absolutePath: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val target = File(absolutePath)
            require(target.exists()) { "Target does not exist" }
            val deleted = if (target.isDirectory) target.deleteRecursively() else target.delete()
            require(deleted) { "Delete failed" }
        }
    }

    suspend fun searchInProject(projectRootPath: String, query: String): List<ProjectSearchMatch> =
        withContext(Dispatchers.IO) {
            if (query.isBlank()) return@withContext emptyList()
            val root = File(projectRootPath)
            if (!root.exists()) return@withContext emptyList()
            val results = mutableListOf<ProjectSearchMatch>()
            root.walkTopDown()
                .filter { it.isFile && it.length() < 512_000 }
                .forEach { file ->
                    val rel = file.relativeTo(root).path.replace('\\', '/')
                    file.readLines().forEachIndexed { idx, line ->
                        if (line.contains(query, ignoreCase = true)) {
                            results.add(
                                ProjectSearchMatch(
                                    relativePath = rel,
                                    absolutePath = file.absolutePath,
                                    fileName = file.name,
                                    lineNumber = idx + 1,
                                    linePreview = line.trim().take(120)
                                )
                            )
                        }
                    }
                }
            results.take(150)
        }

    fun getAllProjectFiles(projectRootPath: String): List<File> {
        val root = File(projectRootPath)
        if (!root.exists()) return emptyList()
        return root.walkTopDown().filter { it.isFile }.toList()
    }

    private fun sanitizeName(raw: String): String =
        raw.trim().replace("/", "").replace("\\", "").replace("..", "")

    private fun defaultTemplateFor(fileName: String): String {
        return when (CodeLanguage.fromFileName(fileName)) {
            CodeLanguage.PYTHON -> "# $fileName\n\ndef run():\n    print(\"Ready\")\n"
            CodeLanguage.KOTLIN -> "fun main() {\n    println(\"QODEX Kotlin\")\n}\n"
            CodeLanguage.HTML -> "<!DOCTYPE html>\n<html>\n<head>\n  <meta charset=\"UTF-8\">\n  <title>QODEX</title>\n</head>\n<body>\n  <h1>QODEX Preview</h1>\n</body>\n</html>\n"
            CodeLanguage.CSS -> "body {\n  font-family: sans-serif;\n  margin: 16px;\n}\n"
            CodeLanguage.JAVASCRIPT -> "console.log(\"QODEX JS Ready\");\n"
            CodeLanguage.JSON -> "{\n  \"name\": \"$fileName\",\n  \"enabled\": true\n}\n"
            else -> ""
        }
    }

    companion object {
        private val DEMO_MAIN_PY = """
            # QODEX — Offline Android IDE Demo
            import json
            from test import run_diagnostics

            def greet(developer: str) -> str:
                return f"Salut, {developer}! Workspace-ul QODEX este pregătit."

            def main():
                message = greet("Vlad Vațel")
                print(message)
                status = run_diagnostics()
                print("Diagnostic:", json.dumps(status))

            if __name__ == "__main__":
                main()
        """.trimIndent() + "\n"

        private val DEMO_TEST_PY = """
            # Unit & diagnostic checks for QodexStarter
            def run_diagnostics():
                checks = {
                    "offline_mode": True,
                    "editor_ready": True,
                    "modules": ["editor", "explorer", "preview"]
                }
                assert checks["offline_mode"] is True
                return checks

            # TODO: Extinde suita după instalarea runtime-ului Python offline
        """.trimIndent() + "\n"

        private val DEMO_CONFIG_JSON = """
            {
              "app": "QODEX",
              "packageId": "com.vladvatel.qodex",
              "offline": true,
              "activeProject": "QodexStarter",
              "entryPoint": "main.py",
              "webPreviewEntry": "web/index.html",
              "sandbox": {
                "isolated": true,
                "maxMemoryMb": 256,
                "networkAllowed": false
              }
            }
        """.trimIndent() + "\n"

        private val DEMO_METADATA_JSON = """
            {
              "name": "QodexStarter",
              "packageId": "com.vladvatel.qodex",
              "version": "1.0.0",
              "author": "Vlad Vațel",
              "offline": true,
              "languages": ["python", "json", "html", "css", "javascript"]
            }
        """.trimIndent() + "\n"

        private val DEMO_INDEX_HTML = """
            <!DOCTYPE html>
            <html lang="ro">
            <head>
              <meta charset="UTF-8" />
              <meta name="viewport" content="width=device-width, initial-scale=1.0" />
              <title>QODEX Web & 2D Preview</title>
              <link rel="stylesheet" href="style.css" />
            </head>
            <body>
              <main class="card">
                <span class="badge">OFFLINE PREVIEW</span>
                <h1>QODEX HTML / CSS / JS</h1>
                <p>Previzualizare grafică izolată cu suport pentru Canvas 2D.</p>
                <canvas id="stage" width="280" height="140"></canvas>
                <button id="pulseBtn">Animează Canvas 2D</button>
              </main>
              <script src="app.js"></script>
            </body>
            </html>
        """.trimIndent() + "\n"

        private val DEMO_STYLE_CSS = """
            body {
              margin: 0;
              padding: 20px;
              font-family: system-ui, -apple-system, sans-serif;
              background: #0b1220;
              color: #e2e8f0;
              display: flex;
              justify-content: center;
            }
            .card {
              width: 100%;
              max-width: 340px;
              background: #111a2e;
              border: 1px solid #1e2d4a;
              border-radius: 16px;
              padding: 18px;
              box-sizing: border-box;
            }
            .badge {
              display: inline-block;
              font-size: 11px;
              letter-spacing: 0.08em;
              padding: 4px 8px;
              border-radius: 999px;
              background: #163229;
              color: #34d399;
              font-weight: 700;
            }
            canvas {
              width: 100%;
              height: 140px;
              border-radius: 10px;
              background: #070d18;
              border: 1px solid #1e293b;
              margin: 12px 0;
            }
            button {
              width: 100%;
              padding: 12px;
              border: none;
              border-radius: 10px;
              background: #38bdf8;
              color: #082f49;
              font-weight: 700;
              font-size: 14px;
            }
        """.trimIndent() + "\n"

        private val DEMO_APP_JS = """
            const canvas = document.getElementById("stage");
            const ctx = canvas.getContext("2d");
            let phase = 0;
            let running = true;

            function drawFrame() {
              ctx.fillStyle = "#070d18";
              ctx.fillRect(0, 0, canvas.width, canvas.height);

              for (let i = 0; i < 6; i++) {
                const x = 35 + i * 42;
                const y = 70 + Math.sin(phase + i * 0.7) * 32;
                ctx.beginPath();
                ctx.arc(x, y, 10, 0, Math.PI * 2);
                ctx.fillStyle = i % 2 === 0 ? "#38bdf8" : "#34d399";
                ctx.fill();
              }
              phase += 0.08;
              if (running) requestAnimationFrame(drawFrame);
            }

            document.getElementById("pulseBtn").addEventListener("click", () => {
              running = !running;
              console.log("QODEX Canvas 2D running:", running);
              if (running) requestAnimationFrame(drawFrame);
            });

            console.log("QODEX Web Preview initialized");
            requestAnimationFrame(drawFrame);
        """.trimIndent() + "\n"
    }
}
