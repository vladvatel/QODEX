package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.qodex.engine.runtime.BuildWorkspaceManager
import com.example.qodex.engine.runtime.ExecutionCoordinator
import com.example.qodex.engine.runtime.ExecutionRequest
import com.example.qodex.engine.runtime.ExecutionSandboxConfig
import com.example.qodex.engine.runtime.QodexNativeBridge
import com.example.qodex.engine.runtime.RuntimeExecutionResult
import com.example.qodex.model.CodeLanguage
import com.example.qodex.model.IdeSettings
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.nio.file.Files

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AuditFixesPart1Test {

    @Test
    fun a1_executePackagedBinaryEnforcesRealTimeoutOnSleepingProcess() = runBlocking {
        val sh = File("/bin/sh")
        assertTrue("/bin/sh must exist on Linux test runner", sh.exists() && sh.canExecute())

        val tempDir = Files.createTempDirectory("qodex_timeout_test").toFile()
        try {
            val sandbox = ExecutionSandboxConfig(
                isolated = true,
                maxMemoryMb = 128,
                controlledFileAccess = true,
                restrictNetwork = true,
                projectRootPath = tempDir.absolutePath,
                buildWorkspacePath = tempDir.absolutePath,
                timeoutMs = 300L
            )

            val start = System.currentTimeMillis()
            val result = QodexNativeBridge.executePackagedBinary(
                executable = sh,
                arguments = listOf("-c", "sleep 4"),
                workingDir = tempDir,
                sandbox = sandbox
            )
            val elapsed = System.currentTimeMillis() - start

            assertTrue("Expected Executed result, got $result", result is RuntimeExecutionResult.Executed)
            val executed = result as RuntimeExecutionResult.Executed
            assertEquals("Expected timeout exit code 124", 124, executed.exitCode)
            assertTrue("Expected timeout to trigger quickly (~300ms), but took ${elapsed}ms", elapsed < 2000L)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun a1_executePackagedBinaryHandlesHeavyStderrWithoutDeadlockAndCapsOutput() = runBlocking {
        val sh = File("/bin/sh")
        val tempDir = Files.createTempDirectory("qodex_stderr_test").toFile()
        try {
            val sandbox = ExecutionSandboxConfig(
                isolated = true,
                maxMemoryMb = 128,
                controlledFileAccess = true,
                restrictNetwork = true,
                projectRootPath = tempDir.absolutePath,
                buildWorkspacePath = tempDir.absolutePath,
                timeoutMs = 5_000L
            )

            // Write >256KB to stderr (larger than typical 64KB OS pipe buffer) and also write stdout.
            val script = "i=0; while [ \$i -lt 5000 ]; do echo '0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef' >&2; i=\$((i+1)); done; echo 'DONE_OK'"
            val result = QodexNativeBridge.executePackagedBinary(
                executable = sh,
                arguments = listOf("-c", script),
                workingDir = tempDir,
                sandbox = sandbox,
                maxOutputBytes = 4096
            )

            assertTrue(result is RuntimeExecutionResult.Executed)
            val executed = result as RuntimeExecutionResult.Executed
            assertEquals(0, executed.exitCode)
            assertTrue("Expected stdout DONE_OK, got: ${executed.stdout}", executed.stdout.contains("DONE_OK"))
            assertTrue("Expected truncated marker in stderr", executed.stderr.contains("truncated"))
            assertTrue("Expected capped stderr length, got ${executed.stderr.length}", executed.stderr.length < 4300)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun m3_buildWorkspaceManagerRejectsDotDotSegmentsAndStaysInRoot() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val manager = BuildWorkspaceManager(context)
        val root = manager.rootBuildDir()

        val result = runCatching { manager.workspaceFor("..", "x") }
        if (result.isSuccess) {
            val dir = result.getOrThrow()
            assertTrue("Workspace must remain strictly inside qodex_builds, got ${dir.canonicalPath}", manager.isWithinDirectory(dir, root))
            assertFalse("Workspace must not equal rootBuildDir", dir.canonicalPath == root.canonicalPath)
            assertFalse("Workspace must not contain '..' segment", dir.path.split(File.separatorChar).contains(".."))
        }
    }

    @Test
    fun m4_executionCoordinatorDoesNotCreateWorkspaceForJsonFiles() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val coordinator = ExecutionCoordinator(context)
        val projectId = "m4_no_workspace_json"
        coordinator.workspaceManager.clearWorkspace(projectId)

        val result = coordinator.execute(
            ExecutionRequest(
                projectId = projectId,
                fileName = "config.json",
                relativePath = "config.json",
                absolutePath = "/tmp/config.json",
                sourceCode = "{}",
                language = CodeLanguage.JSON,
                settings = IdeSettings()
            )
        )
        assertTrue(result is RuntimeExecutionResult.RuntimeUnavailable)
        val projectBuildDir = File(coordinator.workspaceManager.rootBuildDir(), projectId)
        assertFalse("Workspace must not be created for JSON files", projectBuildDir.exists())
    }

    @Test
    fun a2_executionCoordinatorUsesExplicitProjectRootPathForSubfolderFiles() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        var capturedSandbox: ExecutionSandboxConfig? = null
        val fakeModule = object : com.example.qodex.engine.runtime.LanguageToolchainModule {
            override val spec = com.example.qodex.engine.RuntimeEngineRegistry.modules.first().spec
            override val supportedLanguages = setOf(CodeLanguage.PYTHON)
            override val capabilities = setOf(com.example.qodex.engine.runtime.ToolchainCapability.DIRECT_INTERPRET)
            override fun probeAvailability(context: Context) = throw UnsupportedOperationException()
            override fun buildCommandPreview(request: ExecutionRequest) = "fake ${request.relativePath}"
            override suspend fun prepareAndExecute(
                context: Context,
                request: ExecutionRequest,
                sandbox: ExecutionSandboxConfig
            ): RuntimeExecutionResult {
                capturedSandbox = sandbox
                return RuntimeExecutionResult.Executed("fake", "ok", "", 0)
            }
        }

        val coordinator = ExecutionCoordinator(context, moduleProvider = { fakeModule })
        val projectRoot = "/data/user/0/com.vladvatel.qodex/files/projects/my_proj"
        val filePath = "$projectRoot/src/utils/helper.py"

        coordinator.execute(
            ExecutionRequest(
                projectId = "a2_proj",
                fileName = "helper.py",
                relativePath = "src/utils/helper.py",
                absolutePath = filePath,
                sourceCode = "print(1)",
                language = CodeLanguage.PYTHON,
                settings = IdeSettings(),
                projectRootPath = projectRoot
            )
        )

        assertEquals(projectRoot, capturedSandbox?.projectRootPath)
        coordinator.workspaceManager.clearWorkspace("a2_proj")
    }

    @Test
    fun a3_executionCoordinatorPropagatesCancellationAndPreservesNewRunState() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val startedFirst = kotlinx.coroutines.CompletableDeferred<Unit>()
        val startedSecond = kotlinx.coroutines.CompletableDeferred<Unit>()
        val releaseSecond = kotlinx.coroutines.CompletableDeferred<Unit>()
        var runCounter = 0

        val fakeModule = object : com.example.qodex.engine.runtime.LanguageToolchainModule {
            override val spec = com.example.qodex.engine.RuntimeEngineRegistry.modules.first().spec
            override val supportedLanguages = setOf(CodeLanguage.PYTHON)
            override val capabilities = setOf(com.example.qodex.engine.runtime.ToolchainCapability.DIRECT_INTERPRET)
            override fun probeAvailability(context: Context) = throw UnsupportedOperationException()
            override fun buildCommandPreview(request: ExecutionRequest) = "fake"
            override suspend fun prepareAndExecute(
                context: Context,
                request: ExecutionRequest,
                sandbox: ExecutionSandboxConfig
            ): RuntimeExecutionResult {
                val id = ++runCounter
                if (id == 1) {
                    startedFirst.complete(Unit)
                    kotlinx.coroutines.delay(10_000L)
                } else {
                    startedSecond.complete(Unit)
                    releaseSecond.await()
                }
                return RuntimeExecutionResult.Executed("fake", "done-$id", "", 0)
            }
        }

        val coordinator = ExecutionCoordinator(context, moduleProvider = { fakeModule })
        val req = ExecutionRequest(
            projectId = "a3_proj",
            fileName = "main.py",
            relativePath = "main.py",
            absolutePath = "/tmp/main.py",
            sourceCode = "",
            language = CodeLanguage.PYTHON,
            settings = IdeSettings()
        )

        var caughtCancellation = false
        val firstJob = launch {
            try {
                coordinator.execute(req)
            } catch (_: kotlinx.coroutines.CancellationException) {
                caughtCancellation = true
            }
        }
        startedFirst.await()
        assertTrue(coordinator.isExecuting.value)

        // Start a second run, then cancel the first run.
        val secondJob = launch {
            coordinator.execute(req)
        }
        startedSecond.await()
        firstJob.cancel()
        firstJob.join()

        assertTrue("CancellationException must propagate from ExecutionCoordinator.execute", caughtCancellation)
        assertTrue("isExecuting must remain true while the second run is still active", coordinator.isExecuting.value)

        releaseSecond.complete(Unit)
        secondJob.join()
        assertFalse("isExecuting must be false once the active run finishes", coordinator.isExecuting.value)
        coordinator.workspaceManager.clearWorkspace("a3_proj")
    }
}
