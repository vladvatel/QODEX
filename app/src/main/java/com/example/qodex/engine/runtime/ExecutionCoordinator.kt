package com.example.qodex.engine.runtime

import android.content.Context
import com.example.qodex.engine.RuntimeEngineRegistry
import com.example.qodex.model.CodeLanguage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File

/**
 * Coordinates isolated build workspaces, timeout guards, and active execution cancellation.
 */
class ExecutionCoordinator(
    private val context: Context,
    private val moduleProvider: (CodeLanguage) -> LanguageToolchainModule? = { RuntimeEngineRegistry.moduleFor(it) }
) {

    val workspaceManager = BuildWorkspaceManager(context)

    private val _isExecuting = MutableStateFlow(false)
    val isExecuting: StateFlow<Boolean> = _isExecuting.asStateFlow()

    @Volatile
    private var activeJob: Job? = null

    suspend fun execute(request: ExecutionRequest): RuntimeExecutionResult {
        if (request.language == CodeLanguage.JSON) {
            return RuntimeExecutionResult.RuntimeUnavailable(
                languageName = request.language.displayName,
                commandText = "json-lint ${request.relativePath}",
                messageRo = "Fișierul JSON este validat static în timp real în panoul Probleme. Execuția directă nu este aplicabilă fișierelor de configurare.",
                messageEn = "JSON files are validated statically in real time in the Problems panel. Direct execution is not applicable to configuration files.",
                exitCode = 0
            )
        }

        val module = moduleProvider(request.language)
        if (module == null) {
            return RuntimeExecutionResult.RuntimeUnavailable(
                languageName = request.language.displayName,
                commandText = "run ${request.relativePath}",
                messageRo = "Nu există un modul de execuție configurat pentru ${request.language.displayName}.",
                messageEn = "No runtime module configured for ${request.language.displayName}.",
                exitCode = 127
            )
        }

        val projectRoot = request.projectRootPath
            .takeIf { it.isNotBlank() }
            ?: File(request.absolutePath).parentFile?.absolutePath
            ?: context.filesDir.absolutePath
        val buildWorkspace = workspaceManager.workspaceFor(request.projectId, module.spec.id)

        val sandbox = ExecutionSandboxConfig(
            isolated = request.settings.sandboxIsolationEnabled,
            maxMemoryMb = request.settings.sandboxMaxMemoryMb,
            controlledFileAccess = request.settings.sandboxControlledFileAccess,
            restrictNetwork = request.settings.sandboxRestrictNetwork,
            projectRootPath = projectRoot,
            buildWorkspacePath = buildWorkspace.absolutePath
        )

        val myJob = currentCoroutineContext()[Job]
        activeJob = myJob
        _isExecuting.value = true
        return try {
            module.prepareAndExecute(context, request, sandbox)
        } catch (ce: CancellationException) {
            throw ce
        } finally {
            if (activeJob === myJob) {
                activeJob = null
                _isExecuting.value = false
            }
        }
    }

    fun stopActiveExecution() {
        val jobToStop = activeJob
        activeJob = null
        _isExecuting.value = false
        jobToStop?.cancel()
    }
}
