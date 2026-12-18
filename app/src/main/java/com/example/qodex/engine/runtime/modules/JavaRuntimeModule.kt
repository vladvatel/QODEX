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

object JavaRuntimeModule : LanguageToolchainModule {

    private const val ECJ_CLASS = "org.eclipse.jdt.internal.compiler.batch.Main"

    override val spec = LanguageRuntimeSpec(
        id = "java",
        name = "Java",
        shortDescriptionRo = "Limbaj orientat pe obiecte cu ecosistem matur pe JVM și Android.",
        shortDescriptionEn = "Object-oriented language with mature JVM and Android tooling.",
        runtimeVersion = "JDK 17 (țintă offline)",
        status = RuntimeInstallStatus.NOT_INSTALLED,
        plannedEngineName = "Eclipse JDT Compiler (ECJ) + D8 Dexer + ART Sandbox",
        supportsDebugInFuture = true,
        androidStrategyRo = "Compilare .java -> .class cu ECJ, conversie către DEX cu D8 și rulare izolată; distribuția pe Google Play trebuie să respecte politica DCL.",
        androidStrategyEn = "Compile .java -> .class via ECJ, convert to DEX via D8, and run isolated; Play Store distribution must respect DCL rules.",
        pendingNativeStepsRo = listOf(
            "Decomentează dependența 'libs.ecj' în app/build.gradle.kts și adaugă com.android.tools:r8 (D8) + core-lambda-stubs în Android Studio.",
            "Implementează runner-ul izolat (subproces app_process / dalvikvm) în directorul de build, verificând compatibilitatea Android W^X și Google Play."
        ),
        pendingNativeStepsEn = listOf(
            "Uncomment 'libs.ecj' in app/build.gradle.kts and add com.android.tools:r8 (D8) + core stubs in Android Studio.",
            "Wire an isolated runner process in the build workspace while verifying Android W^X and Google Play DCL policies."
        )
    )

    override val supportedLanguages = setOf(CodeLanguage.JAVA)
    override val capabilities = setOf(ToolchainCapability.COMPILE_AND_RUN)

    override fun probeAvailability(context: Context): RuntimeAvailabilityProbe {
        val hasEcj = runCatching { Class.forName(ECJ_CLASS); true }.getOrDefault(false)
        return RuntimeAvailabilityProbe(
            languageId = spec.id,
            isAvailable = false, // Requires both ECJ + D8 + isolated runner
            status = if (hasEcj) RuntimeInstallStatus.INTEGRATION_READY else RuntimeInstallStatus.NOT_INSTALLED,
            detailRo = if (hasEcj) "ECJ detectat; necesită D8 dexer și runner izolat."
            else "Neinstalat: necesită ECJ (Eclipse JDT) și D8 în Android Studio.",
            detailEn = if (hasEcj) "ECJ detected; requires D8 dexer and isolated runner."
            else "Not installed: requires ECJ (Eclipse JDT) and D8 in Android Studio.",
            missingComponents = if (hasEcj) listOf("D8 Dexer", "ART Runner") else listOf("org.eclipse.jdt:ecj", "D8 Dexer")
        )
    }

    override fun buildCommandPreview(request: ExecutionRequest): String =
        "ecj ${request.relativePath} && d8 --output ${request.fileName.substringBeforeLast('.')}.dex"

    override suspend fun prepareAndExecute(
        context: Context,
        request: ExecutionRequest,
        sandbox: ExecutionSandboxConfig
    ): RuntimeExecutionResult = RuntimeExecutionResult.NativeSetupRequired(
        languageName = spec.name,
        commandText = buildCommandPreview(request),
        buildWorkspacePath = sandbox.buildWorkspacePath,
        engineSummaryRo = "Compilatorul Java offline (ECJ + D8) nu este activat în această versiune; artefactele vor fi plasate în ${sandbox.buildWorkspacePath}.",
        engineSummaryEn = "Offline Java compiler (ECJ + D8) is not enabled in this build yet.",
        requiredStepsRo = spec.pendingNativeStepsRo,
        requiredStepsEn = spec.pendingNativeStepsEn
    )
}
