package com.example.qodex.engine.runtime.modules

import android.content.Context
import com.example.qodex.engine.runtime.ExecutionRequest
import com.example.qodex.engine.runtime.ExecutionSandboxConfig
import com.example.qodex.engine.runtime.LanguageToolchainModule
import com.example.qodex.engine.runtime.RuntimeAvailabilityProbe
import com.example.qodex.engine.runtime.RuntimeExecutionResult
import com.example.qodex.engine.runtime.ToolchainCapability
import com.example.qodex.model.CodeLanguage
import com.example.qodex.model.LanguageRuntimeSpec
import com.example.qodex.model.RuntimeInstallStatus

object KotlinRuntimeModule : LanguageToolchainModule {

    private const val KOTLIN_COMPILER_CLASS = "org.jetbrains.kotlin.cli.jvm.K2JVMCompiler"

    override val spec = LanguageRuntimeSpec(
        id = "kotlin",
        name = "Kotlin",
        shortDescriptionRo = "Limbajul modern principal pentru Android și JVM.",
        shortDescriptionEn = "Modern primary language for Android and JVM development.",
        runtimeVersion = "2.x (țintă offline)",
        status = RuntimeInstallStatus.NOT_INSTALLED,
        plannedEngineName = "kotlin-compiler-embeddable + D8 + ART Sandbox",
        supportsDebugInFuture = true,
        androidStrategyRo = "Compilare .kt -> .jar prin kotlin-compiler-embeddable, conversie DEX via D8 și execuție izolată (necesită profil RAM ridicat pe dispozitiv).",
        androidStrategyEn = "Compile .kt -> .jar via kotlin-compiler-embeddable, D8 DEX conversion, and isolated execution (requires high device heap).",
        pendingNativeStepsRo = listOf(
            "Adaugă org.jetbrains.kotlin:kotlin-compiler-embeddable și android.jar API stubs în build-ul Android Studio (~65 MB).",
            "Configurează R8/D8 dexer și android:largeHeap=\"true\" sau proces dedicat pentru compilare."
        ),
        pendingNativeStepsEn = listOf(
            "Add org.jetbrains.kotlin:kotlin-compiler-embeddable and Android API stubs in Android Studio (~65 MB).",
            "Wire D8 dexer and dedicated compiler process/heap budget."
        )
    )

    override val supportedLanguages = setOf(CodeLanguage.KOTLIN)
    override val capabilities = setOf(ToolchainCapability.COMPILE_AND_RUN)

    override fun probeAvailability(context: Context): RuntimeAvailabilityProbe {
        val hasKotlinc = runCatching { Class.forName(KOTLIN_COMPILER_CLASS); true }.getOrDefault(false)
        return RuntimeAvailabilityProbe(
            languageId = spec.id,
            isAvailable = false,
            status = if (hasKotlinc) RuntimeInstallStatus.INTEGRATION_READY else RuntimeInstallStatus.NOT_INSTALLED,
            detailRo = if (hasKotlinc) "Compilator Kotlin detectat; necesită D8 dexer și runner izolat."
            else "Neinstalat: necesită kotlin-compiler-embeddable și D8 în Android Studio.",
            detailEn = if (hasKotlinc) "Kotlin compiler detected; requires D8 dexer and isolated runner."
            else "Not installed: requires kotlin-compiler-embeddable and D8 in Android Studio.",
            missingComponents = if (hasKotlinc) listOf("D8 Dexer", "ART Runner")
            else listOf("kotlin-compiler-embeddable", "D8 Dexer", "kotlin-stdlib jar")
        )
    }

    override fun buildCommandPreview(request: ExecutionRequest): String =
        "kotlinc ${request.relativePath} -d ${request.fileName.substringBeforeLast('.')}.jar && d8 ..."

    override suspend fun prepareAndExecute(
        context: Context,
        request: ExecutionRequest,
        sandbox: ExecutionSandboxConfig
    ): RuntimeExecutionResult = RuntimeExecutionResult.NativeSetupRequired(
        languageName = spec.name,
        commandText = buildCommandPreview(request),
        buildWorkspacePath = sandbox.buildWorkspacePath,
        engineSummaryRo = "Compilatorul Kotlin offline necesită integrarea bibliotecii kotlin-compiler-embeddable și a dexer-ului D8 în Android Studio.",
        engineSummaryEn = "Offline Kotlin compilation requires kotlin-compiler-embeddable and D8 dexer in Android Studio.",
        requiredStepsRo = spec.pendingNativeStepsRo,
        requiredStepsEn = spec.pendingNativeStepsEn
    )
}
