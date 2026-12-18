package com.example.qodex.engine.runtime.modules

import android.content.Context
import com.example.qodex.engine.runtime.ExecutionRequest
import com.example.qodex.engine.runtime.ExecutionSandboxConfig
import com.example.qodex.engine.runtime.LanguageToolchainModule
import com.example.qodex.engine.runtime.QodexNativeBridge
import com.example.qodex.engine.runtime.RuntimeAvailabilityProbe
import com.example.qodex.engine.runtime.RuntimeExecutionResult
import com.example.qodex.engine.runtime.ToolchainCapability
import com.example.qodex.model.CodeLanguage
import com.example.qodex.model.LanguageRuntimeSpec
import com.example.qodex.model.RuntimeInstallStatus
import java.io.File

object PhpRuntimeModule : LanguageToolchainModule {

    private const val PHP_CLI_SO = "libqodex_php8.so"

    override val spec = LanguageRuntimeSpec(
        id = "php",
        name = "PHP",
        shortDescriptionRo = "Scriptare server-side, procesare CLI și prototipare rapidă de aplicații web.",
        shortDescriptionEn = "Server-side scripting, CLI processing, and rapid web prototyping.",
        runtimeVersion = "8.3 CLI (țintă offline)",
        status = RuntimeInstallStatus.NOT_INSTALLED,
        plannedEngineName = "PHP 8.3 CLI / Embed SAPI ARM64 (JNI)",
        supportsDebugInFuture = true,
        androidStrategyRo = "Execuție locală prin binar ARM64 PHP 8 CLI/Embed SAPI împachetat în jniLibs/<abi> (nativeLibraryDir), izolat pe directorul proiectului.",
        androidStrategyEn = "Local execution via ARM64 PHP 8 CLI/Embed SAPI packaged in jniLibs/<abi> (nativeLibraryDir), scoped to project directory.",
        pendingNativeStepsRo = listOf(
            "Cross-compilează PHP 8.3 CLI pentru arm64-v8a cu Android NDK și plasează libqodex_php8.so în app/src/main/jniLibs/arm64-v8a/.",
            "Furnizează un php.ini restrictiv (open_basedir, disable_functions pentru rețea când sandboxRestrictNetwork=true)."
        ),
        pendingNativeStepsEn = listOf(
            "Cross-compile PHP 8.3 CLI for arm64-v8a with Android NDK and bundle libqodex_php8.so under app/src/main/jniLibs/arm64-v8a/.",
            "Generate restrictive php.ini (open_basedir & network limits when sandboxRestrictNetwork=true)."
        )
    )

    override val supportedLanguages = setOf(CodeLanguage.PHP)
    override val capabilities = setOf(ToolchainCapability.DIRECT_INTERPRET)

    override fun probeAvailability(context: Context): RuntimeAvailabilityProbe {
        val binary = QodexNativeBridge.findBundledBinary(context, PHP_CLI_SO)
        val ok = binary != null
        return RuntimeAvailabilityProbe(
            languageId = spec.id,
            isAvailable = ok,
            status = if (ok) RuntimeInstallStatus.ACTIVE else RuntimeInstallStatus.NOT_INSTALLED,
            detailRo = if (ok) "PHP 8 CLI ARM64 activ." else "Neinstalat: necesită libqodex_php8.so compilat cu NDK.",
            detailEn = if (ok) "PHP 8 CLI ARM64 active." else "Not installed: requires NDK-compiled libqodex_php8.so.",
            missingComponents = if (ok) emptyList() else listOf(PHP_CLI_SO)
        )
    }

    override fun buildCommandPreview(request: ExecutionRequest): String {
        val argsSuffix = if (request.cliArgs.isEmpty()) "" else " ${request.cliArgs.joinToString(" ")}"
        return "php ${request.relativePath}$argsSuffix"
    }

    override suspend fun prepareAndExecute(
        context: Context,
        request: ExecutionRequest,
        sandbox: ExecutionSandboxConfig
    ): RuntimeExecutionResult {
        val cmd = buildCommandPreview(request)
        val binary = QodexNativeBridge.findBundledBinary(context, PHP_CLI_SO)
        if (binary != null) {
            return QodexNativeBridge.executePackagedBinary(
                executable = binary,
                arguments = listOf("-d", "open_basedir=${sandbox.projectRootPath}:${sandbox.buildWorkspacePath}", request.absolutePath) + request.cliArgs,
                workingDir = File(sandbox.projectRootPath),
                sandbox = sandbox,
                stdinText = request.stdinText
            )
        }
        return RuntimeExecutionResult.NativeSetupRequired(
            languageName = spec.name,
            commandText = cmd,
            buildWorkspacePath = sandbox.buildWorkspacePath,
            engineSummaryRo = "Modulul PHP CLI este pregătit (inclusiv restricționare open_basedir în sandbox), dar binarul ARM64 libqodex_php8.so lipsește.",
            engineSummaryEn = "PHP CLI module is prepared (including open_basedir sandbox scoping), awaiting ARM64 libqodex_php8.so.",
            requiredStepsRo = spec.pendingNativeStepsRo,
            requiredStepsEn = spec.pendingNativeStepsEn
        )
    }
}
