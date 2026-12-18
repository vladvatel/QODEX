package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.qodex.engine.CodeCompletionEngine
import com.example.qodex.engine.CodeFormatter
import com.example.qodex.engine.RuntimeEngineRegistry
import com.example.qodex.engine.runtime.BuildWorkspaceManager
import com.example.qodex.engine.runtime.ExecutionCoordinator
import com.example.qodex.engine.runtime.ExecutionRequest
import com.example.qodex.engine.runtime.RuntimeExecutionResult
import com.example.qodex.model.CodeLanguage
import com.example.qodex.model.IdeSettings
import com.example.qodex.model.RuntimeInstallStatus
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RuntimeInfrastructureTest {

    @Test
    fun allNinePrimaryLanguagesHaveDedicatedModularEngines() {
        val requiredLanguages = listOf(
            CodeLanguage.PYTHON,
            CodeLanguage.JAVASCRIPT,
            CodeLanguage.TYPESCRIPT,
            CodeLanguage.C,
            CodeLanguage.CPP,
            CodeLanguage.JAVA,
            CodeLanguage.KOTLIN,
            CodeLanguage.PHP,
            CodeLanguage.HTML,
            CodeLanguage.CSS
        )
        requiredLanguages.forEach { lang ->
            val module = RuntimeEngineRegistry.moduleFor(lang)
            assertNotNull("Missing modular runtime for $lang", module)
        }
    }

    @Test
    fun typeScriptLanguageSupportWorksAcrossEditorEngines() {
        assertEquals(CodeLanguage.TYPESCRIPT, CodeLanguage.fromFileName("index.ts"))
        assertEquals(CodeLanguage.TYPESCRIPT, CodeLanguage.fromFileName("App.tsx"))

        val formatted = CodeFormatter.format("interface User{id:string;}", CodeLanguage.TYPESCRIPT, 2).getOrThrow()
        assertTrue(formatted.contains("interface User"))

        val suggestions = CodeCompletionEngine.suggest("inter", 5, CodeLanguage.TYPESCRIPT)
        assertTrue(suggestions.any { it.label == "interface" })
    }

    @Test
    fun buildWorkspaceManagerIsolatesArtifactsAndPreventsTraversal() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val manager = BuildWorkspaceManager(context)
        val workspace = manager.workspaceFor("proj_1", "typescript")
        val artifact = manager.writeArtifactText("proj_1", "typescript", "main.js", "console.log(1);")
        assertTrue(artifact.exists())
        assertTrue(manager.isWithinDirectory(artifact, workspace))

        val escaped = File(workspace, "../../etc/passwd")
        assertFalse(manager.isWithinDirectory(escaped, workspace))

        manager.clearWorkspace("proj_1")
        assertFalse(artifact.exists())
    }

    @Test
    fun executionCoordinatorReportsHonestSetupRequirementsWithoutSimulation() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val coordinator = ExecutionCoordinator(context)
        val settings = IdeSettings()

        val nativeLangs = listOf(
            CodeLanguage.PYTHON to "main.py",
            CodeLanguage.TYPESCRIPT to "app.ts",
            CodeLanguage.C to "main.c",
            CodeLanguage.CPP to "main.cpp",
            CodeLanguage.JAVA to "Main.java",
            CodeLanguage.KOTLIN to "Main.kt",
            CodeLanguage.PHP to "index.php"
        )

        nativeLangs.forEach { (lang, fileName) ->
            val result = coordinator.execute(
                ExecutionRequest(
                    projectId = "test_proj",
                    fileName = fileName,
                    relativePath = fileName,
                    absolutePath = "/tmp/$fileName",
                    sourceCode = "",
                    language = lang,
                    settings = settings
                )
            )
            assertTrue("Expected NativeSetupRequired for $lang, got $result", result is RuntimeExecutionResult.NativeSetupRequired)
            val setup = result as RuntimeExecutionResult.NativeSetupRequired
            assertTrue("Missing Android Studio steps for $lang", setup.requiredStepsRo.isNotEmpty())
            assertTrue("Missing English steps for $lang", setup.requiredStepsEn.isNotEmpty())
        }

        val htmlResult = coordinator.execute(
            ExecutionRequest(
                projectId = "test_proj",
                fileName = "index.html",
                relativePath = "index.html",
                absolutePath = "/tmp/index.html",
                sourceCode = "<h1>QODEX</h1>",
                language = CodeLanguage.HTML,
                settings = settings
            )
        )
        assertTrue(htmlResult is RuntimeExecutionResult.OpenWebPreview)

        val probes = RuntimeEngineRegistry.probeCatalog(context).toMap().mapKeys { it.key.id }
        assertEquals(RuntimeInstallStatus.ACTIVE, probes["html_css"]?.status)
    }
}
