package com.example.qodex.engine

import android.content.Context
import com.example.qodex.engine.runtime.ExecutionRequest
import com.example.qodex.engine.runtime.ExecutionSandboxConfig
import com.example.qodex.engine.runtime.LanguageToolchainModule
import com.example.qodex.engine.runtime.RuntimeAvailabilityProbe
import com.example.qodex.engine.runtime.RuntimeExecutionResult
import com.example.qodex.engine.runtime.modules.CToolchainModule
import com.example.qodex.engine.runtime.modules.CppToolchainModule
import com.example.qodex.engine.runtime.modules.ExtraLanguagesModules
import com.example.qodex.engine.runtime.modules.HtmlCssRuntimeModule
import com.example.qodex.engine.runtime.modules.JavaRuntimeModule
import com.example.qodex.engine.runtime.modules.JavaScriptRuntimeModule
import com.example.qodex.engine.runtime.modules.KotlinRuntimeModule
import com.example.qodex.engine.runtime.modules.PhpRuntimeModule
import com.example.qodex.engine.runtime.modules.PythonRuntimeModule
import com.example.qodex.engine.runtime.modules.TypeScriptRuntimeModule
import com.example.qodex.model.AppLanguage
import com.example.qodex.model.CodeLanguage
import com.example.qodex.model.IdeSettings
import com.example.qodex.model.LanguageRuntimeSpec

object RuntimeEngineRegistry {

    val modules: List<LanguageToolchainModule> = listOf(
        PythonRuntimeModule,
        JavaScriptRuntimeModule,
        TypeScriptRuntimeModule,
        CToolchainModule,
        CppToolchainModule,
        JavaRuntimeModule,
        KotlinRuntimeModule,
        PhpRuntimeModule,
        HtmlCssRuntimeModule
    ) + ExtraLanguagesModules.all

    val catalog: List<LanguageRuntimeSpec> = modules.map { it.spec }

    fun moduleFor(language: CodeLanguage): LanguageToolchainModule? =
        modules.firstOrNull { language in it.supportedLanguages }

    fun probeCatalog(context: Context): List<Pair<LanguageRuntimeSpec, RuntimeAvailabilityProbe>> =
        modules.map { module ->
            val probe = module.probeAvailability(context)
            module.spec.copy(status = probe.status) to probe
        }

    /**
     * Synchronous evaluation contract used for fast inspection and unit validation.
     * Asynchronous runtime execution dispatches through ExecutionCoordinator.
     */
    fun evaluateRunRequest(
        fileName: String,
        relativePath: String,
        absolutePath: String,
        language: CodeLanguage,
        settings: IdeSettings
    ): RuntimeExecutionResult {
        if (language.supportsWebPreview) {
            return RuntimeExecutionResult.OpenWebPreview(absolutePath)
        }

        val module = moduleFor(language)
        val request = ExecutionRequest(
            projectId = "sync",
            fileName = fileName,
            relativePath = relativePath,
            absolutePath = absolutePath,
            sourceCode = "",
            language = language,
            settings = settings
        )
        val cmd = module?.buildCommandPreview(request) ?: "run $relativePath"

        if (language == CodeLanguage.JSON) {
            return RuntimeExecutionResult.RuntimeUnavailable(
                languageName = language.displayName,
                commandText = "json-lint $relativePath",
                messageRo = "Fișierul JSON este validat static în timp real în panoul Probleme. Execuția directă nu este aplicabilă fișierelor de configurare.",
                messageEn = "JSON files are validated statically in real time in the Problems panel. Direct execution is not applicable to configuration files.",
                exitCode = 0
            )
        }

        val sandbox = ExecutionSandboxConfig(
            isolated = settings.sandboxIsolationEnabled,
            maxMemoryMb = settings.sandboxMaxMemoryMb,
            controlledFileAccess = settings.sandboxControlledFileAccess,
            restrictNetwork = settings.sandboxRestrictNetwork,
            projectRootPath = absolutePath.substringBeforeLast('/'),
            buildWorkspacePath = ""
        )

        val sandboxInfoRo = if (sandbox.isolated) {
            "Sandbox pregătit (limită ${sandbox.maxMemoryMb} MB, rețea restricționată=${sandbox.restrictNetwork})."
        } else {
            "Izolare sandbox dezactivată în Setări."
        }
        val sandboxInfoEn = if (sandbox.isolated) {
            "Sandbox prepared (${sandbox.maxMemoryMb} MB limit, restrictNetwork=${sandbox.restrictNetwork})."
        } else {
            "Sandbox isolation disabled in Settings."
        }

        if (module != null && module.spec.pendingNativeStepsRo.isNotEmpty()) {
            return RuntimeExecutionResult.NativeSetupRequired(
                languageName = language.displayName,
                commandText = cmd,
                buildWorkspacePath = sandbox.projectRootPath,
                engineSummaryRo = "Motorul offline pentru ${language.displayName} (${module.spec.plannedEngineName}) nu este încă activat.\n$sandboxInfoRo",
                engineSummaryEn = "Offline execution engine for ${language.displayName} (${module.spec.plannedEngineName}) is not enabled yet.\n$sandboxInfoEn",
                requiredStepsRo = module.spec.pendingNativeStepsRo,
                requiredStepsEn = module.spec.pendingNativeStepsEn
            )
        }

        return RuntimeExecutionResult.RuntimeUnavailable(
            languageName = language.displayName,
            commandText = cmd,
            messageRo = "Motorul de execuție offline pentru ${language.displayName} nu este încă disponibil.\n$sandboxInfoRo",
            messageEn = "The offline execution engine for ${language.displayName} is not yet available.\n$sandboxInfoEn",
            exitCode = 127
        )
    }

    fun formatLocalTimeMessage(lang: AppLanguage, ro: String, en: String): String =
        if (lang == AppLanguage.RO) ro else en
}
