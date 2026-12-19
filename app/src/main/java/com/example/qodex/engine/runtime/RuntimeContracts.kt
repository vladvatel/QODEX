package com.example.qodex.engine.runtime

import android.content.Context
import com.example.qodex.model.CodeLanguage
import com.example.qodex.model.IdeSettings
import com.example.qodex.model.LanguageRuntimeSpec
import com.example.qodex.model.RuntimeInstallStatus

enum class ToolchainCapability {
    WEB_PREVIEW,
    DIRECT_INTERPRET,
    TRANSPILER,
    COMPILE_AND_RUN
}

data class ExecutionSandboxConfig(
    val isolated: Boolean,
    val maxMemoryMb: Int,
    val controlledFileAccess: Boolean,
    val restrictNetwork: Boolean,
    val projectRootPath: String,
    val buildWorkspacePath: String,
    val timeoutMs: Long = 15_000L
)

data class ExecutionRequest(
    val projectId: String,
    val fileName: String,
    val relativePath: String,
    val absolutePath: String,
    val sourceCode: String,
    val language: CodeLanguage,
    val cliArgs: List<String> = emptyList(),
    val stdinText: String = "",
    val settings: IdeSettings,
    val projectRootPath: String = ""
)

data class CompilePhaseResult(
    val succeeded: Boolean,
    val commandText: String,
    val outputArtifactPath: String? = null,
    val stdout: String = "",
    val stderr: String = "",
    val warnings: List<String> = emptyList(),
    val durationMs: Long = 0L
)

data class RuntimeAvailabilityProbe(
    val languageId: String,
    val isAvailable: Boolean,
    val status: RuntimeInstallStatus,
    val detailRo: String,
    val detailEn: String,
    val missingComponents: List<String> = emptyList()
)

sealed class RuntimeExecutionResult {
    data class OpenWebPreview(val entryFilePath: String) : RuntimeExecutionResult()

    data class Executed(
        val commandText: String,
        val stdout: String,
        val stderr: String,
        val exitCode: Int,
        val durationMs: Long = 0L,
        val compileResult: CompilePhaseResult? = null
    ) : RuntimeExecutionResult()

    data class NativeSetupRequired(
        val languageName: String,
        val commandText: String,
        val buildWorkspacePath: String,
        val engineSummaryRo: String,
        val engineSummaryEn: String,
        val requiredStepsRo: List<String>,
        val requiredStepsEn: List<String>,
        val exitCode: Int = 127
    ) : RuntimeExecutionResult()

    data class RuntimeUnavailable(
        val languageName: String,
        val commandText: String,
        val messageRo: String,
        val messageEn: String,
        val exitCode: Int = 127
    ) : RuntimeExecutionResult()

    data class Cancelled(
        val languageName: String,
        val commandText: String
    ) : RuntimeExecutionResult()
}

interface LanguageToolchainModule {
    val spec: LanguageRuntimeSpec
    val supportedLanguages: Set<CodeLanguage>
    val capabilities: Set<ToolchainCapability>

    fun probeAvailability(context: Context): RuntimeAvailabilityProbe

    fun buildCommandPreview(request: ExecutionRequest): String

    suspend fun prepareAndExecute(
        context: Context,
        request: ExecutionRequest,
        sandbox: ExecutionSandboxConfig
    ): RuntimeExecutionResult
}
