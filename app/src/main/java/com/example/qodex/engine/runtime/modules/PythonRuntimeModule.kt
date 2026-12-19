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

object PythonRuntimeModule : LanguageToolchainModule {

    private const val PYTHON_EXEC_SO = "libqodex_python3.so"

    override val spec = LanguageRuntimeSpec(
        id = "python",
        name = "Python",
        shortDescriptionRo = "Limbaj versatil pentru scripturi, automatizări, analiză de date și educație.",
        shortDescriptionEn = "Versatile language for scripting, automation, data analysis, and learning.",
        runtimeVersion = "3.12 (țintă offline)",
        status = RuntimeInstallStatus.INTEGRATION_READY,
        plannedEngineName = "Embedded CPython / Chaquopy offline bridge (JNI)",
        supportsDebugInFuture = true,
        androidStrategyRo = "Execuție locală prin binar CPython ARM64 împachetat în jniLibs (nativeLibraryDir) sau plugin Gradle Chaquopy cu PYTHONPATH izolat pe proiect.",
        androidStrategyEn = "Local execution via ARM64 CPython packaged in jniLibs (nativeLibraryDir) or Chaquopy Gradle plugin with project-scoped PYTHONPATH.",
        pendingNativeStepsRo = listOf(
            "În Android Studio: integrează pluginul com.chaquo.python în app/build.gradle.kts SAU compilează libqodex_python3.so (ARM64) în jniLibs/arm64-v8a/.",
            "Activează externalNativeBuild (CMake) pentru puntea JNI qodex_native_bridge și redirecționarea sys.stdout/stderr."
        ),
        pendingNativeStepsEn = listOf(
            "In Android Studio: enable com.chaquo.python in app/build.gradle.kts OR bundle ARM64 libqodex_python3.so inside jniLibs/arm64-v8a/.",
            "Enable externalNativeBuild (CMake) for qodex_native_bridge JNI and sys.stdout/stderr capture."
        )
    )

    override val supportedLanguages = setOf(CodeLanguage.PYTHON)
    override val capabilities = setOf(ToolchainCapability.DIRECT_INTERPRET)

    override fun probeAvailability(context: Context): RuntimeAvailabilityProbe {
        val binary = QodexNativeBridge.findBundledBinary(context, PYTHON_EXEC_SO)
        val hasChaquopy = runCatching { Class.forName("com.chaquo.python.Python"); true }.getOrDefault(false)
        val runnable = binary != null
        return RuntimeAvailabilityProbe(
            languageId = spec.id,
            isAvailable = runnable,
            status = if (runnable) RuntimeInstallStatus.ACTIVE else RuntimeInstallStatus.INTEGRATION_READY,
            detailRo = when {
                runnable -> "Runtime Python local detectat și pregătit."
                hasChaquopy -> "Chaquopy detectat, dar integrarea execuției nu este încă legată."
                else -> "Pregătit pentru integrare (necesită Chaquopy sau libqodex_python3.so în Android Studio)."
            },
            detailEn = when {
                runnable -> "Local Python runtime detected and ready."
                hasChaquopy -> "Chaquopy detected, but execution integration is not wired yet."
                else -> "Integration ready (requires Chaquopy or libqodex_python3.so in Android Studio)."
            },
            missingComponents = when {
                runnable -> emptyList()
                hasChaquopy -> listOf("Chaquopy execution bridge")
                else -> listOf(PYTHON_EXEC_SO, "CPython stdlib zip")
            }
        )
    }

    override fun buildCommandPreview(request: ExecutionRequest): String {
        val argsSuffix = if (request.cliArgs.isEmpty()) "" else " ${request.cliArgs.joinToString(" ")}"
        return "python3 ${request.relativePath}$argsSuffix"
    }

    override suspend fun prepareAndExecute(
        context: Context,
        request: ExecutionRequest,
        sandbox: ExecutionSandboxConfig
    ): RuntimeExecutionResult {
        val cmd = buildCommandPreview(request)
        val binary = QodexNativeBridge.findBundledBinary(context, PYTHON_EXEC_SO)
        if (binary != null) {
            val env = mapOf(
                "PYTHONPATH" to sandbox.projectRootPath,
                "PYTHONDONTWRITEBYTECODE" to "1",
                "PYTHONIOENCODING" to "utf-8"
            )
            return QodexNativeBridge.executePackagedBinary(
                executable = binary,
                arguments = listOf(request.absolutePath) + request.cliArgs,
                workingDir = File(sandbox.projectRootPath),
                sandbox = sandbox,
                extraEnv = env,
                stdinText = request.stdinText
            )
        }

        return RuntimeExecutionResult.NativeSetupRequired(
            languageName = spec.name,
            commandText = cmd,
            buildWorkspacePath = sandbox.buildWorkspacePath,
            engineSummaryRo = "Modulul Python și sandbox-ul izolat (${sandbox.maxMemoryMb} MB) sunt pregătite, dar interpretorul nativ CPython nu este încă legat în acest APK.",
            engineSummaryEn = "Python module and isolated sandbox (${sandbox.maxMemoryMb} MB) are prepared, but the native CPython interpreter is not linked in this APK yet.",
            requiredStepsRo = spec.pendingNativeStepsRo,
            requiredStepsEn = spec.pendingNativeStepsEn
        )
    }
}
