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
class ExecutionCoordinator(private val context: Context) {

    val workspaceManager = BuildWorkspaceManager(context)

    private val _isExecuting = MutableStateFlow(false)
    val isExecuting: StateFlow<Boolean> = _isExecuting.asStateFlow()

    private var activeJob: Job? = null

    suspend fun execute(request: ExecutionRequest): RuntimeExecutionResult {
        val projectRoot = File(request.absolutePath).parentFile?.absolutePath ?: context.filesDir.absolutePath
        val module = RuntimeEngineRegistry.moduleFor(request.language)
        val langId = module?.spec?.id ?: request.language.name.lowercase()
        val buildWorkspace = workspaceManager.workspaceFor(request.projectId, langId)

        val sandbox = ExecutionSandboxConfig(
            isolated = request.settings.sandboxIsolationEnabled,
            maxMemoryMb = request.settings.sandboxMaxMemoryMb,
            controlledFileAccess = request.settings.sandboxControlledFileAccess,
            restrictNetwork = request.settings.sandboxRestrictNetwork,
            projectRootPath = projectRoot,
            buildWorkspacePath = buildWorkspace.absolutePath
        )

        if (request.language == CodeLanguage.JSON) {
            return RuntimeExecutionResult.RuntimeUnavailable(
                languageName = request.language.displayName,
                commandText = "json-lint ${request.relativePath}",
                messageRo = "Fișierul JSON este validat static în timp real în panoul Probleme. Execuția directă nu este aplicabilă fișierelor de configurare.",
                messageEn = "JSON files are validated statically in real time in the Problems panel. Direct execution is not applicable to configuration files.",
                exitCode = 0
            )
        }

        if (module == null) {
            return RuntimeExecutionResult.RuntimeUnavailable(
                languageName = request.language.displayName,
                commandText = "run ${request.relativePath}",
                messageRo = "Nu există un modul de execuție configurat pentru ${request.language.displayName}.",
                messageEn = "No runtime module configured for ${request.language.displayName}.",
                exitCode = 127
            )
        }

        activeJob = currentCoroutineContext()[Job]
        _isExecuting.value = true
        return try {
            module.prepareAndExecute(context, request, sandbox)
        } catch (_: CancellationException) {
            RuntimeExecutionResult.Cancelled(
                languageName = request.language.displayName,
                commandText = module.buildCommandPreview(request)
            )
        } finally {
            activeJob = null
            _isExecuting.value = false
        }
    }

    fun stopActiveExecution() {
        activeJob?.cancel()
        activeJob = null
        _isExecuting.value = false
    }
}
