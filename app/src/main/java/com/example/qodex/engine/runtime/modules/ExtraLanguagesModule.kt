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

private class GenericNativeToolchainModule(
    override val spec: LanguageRuntimeSpec,
    private val targetLanguage: CodeLanguage,
    private val binarySoName: String,
    private val commandBuilder: (ExecutionRequest) -> String,
    override val capabilities: Set<ToolchainCapability>
) : LanguageToolchainModule {

    override val supportedLanguages = setOf(targetLanguage)

    override fun probeAvailability(context: Context): RuntimeAvailabilityProbe {
        val found = QodexNativeBridge.findBundledBinary(context, binarySoName) != null
        return RuntimeAvailabilityProbe(
            languageId = spec.id,
            isAvailable = false,
            status = if (found) RuntimeInstallStatus.INTEGRATION_READY else spec.status,
            detailRo = if (found) "Binar nativ detectat ($binarySoName), dar integrarea execuției nu este finalizată."
            else "Neinstalat: necesită $binarySoName în jniLibs.",
            detailEn = if (found) "Native binary detected ($binarySoName), but execution integration is not finished yet."
            else "Not installed: requires $binarySoName in jniLibs.",
            missingComponents = if (found) listOf("execution runner integration") else listOf(binarySoName)
        )
    }

    override fun buildCommandPreview(request: ExecutionRequest): String = commandBuilder(request)

    override suspend fun prepareAndExecute(
        context: Context,
        request: ExecutionRequest,
        sandbox: ExecutionSandboxConfig
    ): RuntimeExecutionResult = RuntimeExecutionResult.NativeSetupRequired(
        languageName = spec.name,
        commandText = buildCommandPreview(request),
        buildWorkspacePath = sandbox.buildWorkspacePath,
        engineSummaryRo = "Motorul offline pentru ${spec.name} necesită binarul nativ $binarySoName configurat în Android Studio.",
        engineSummaryEn = "Offline ${spec.name} engine requires native binary $binarySoName configured in Android Studio.",
        requiredStepsRo = spec.pendingNativeStepsRo,
        requiredStepsEn = spec.pendingNativeStepsEn
    )
}

object ExtraLanguagesModules {
    val rust: LanguageToolchainModule = GenericNativeToolchainModule(
        spec = LanguageRuntimeSpec(
            id = "rust",
            name = "Rust",
            shortDescriptionRo = "Siguranță a memoriei fără garbage collector și performanță nativă.",
            shortDescriptionEn = "Memory-safe systems language with zero-cost abstractions.",
            runtimeVersion = "1.8x (țintă offline)",
            status = RuntimeInstallStatus.NOT_INSTALLED,
            plannedEngineName = "Rustc ARM64 cross-toolchain",
            pendingNativeStepsRo = listOf("Adaugă toolchain-ul Rust ARM64 (libqodex_rustc.so) și target stdlib în Android Studio."),
            pendingNativeStepsEn = listOf("Bundle Rust ARM64 toolchain (libqodex_rustc.so) and stdlib target in Android Studio.")
        ),
        targetLanguage = CodeLanguage.RUST,
        binarySoName = "libqodex_rustc.so",
        commandBuilder = { "rustc ${it.relativePath}" },
        capabilities = setOf(ToolchainCapability.COMPILE_AND_RUN)
    )

    val perl: LanguageToolchainModule = GenericNativeToolchainModule(
        spec = LanguageRuntimeSpec(
            id = "perl",
            name = "Perl",
            shortDescriptionRo = "Procesare rapidă de text, expresii regulate și scripturi CLI.",
            shortDescriptionEn = "Fast text processing, regular expressions, and CLI scripting.",
            runtimeVersion = "5.38 (țintă offline)",
            status = RuntimeInstallStatus.NOT_INSTALLED,
            plannedEngineName = "Perl 5 ARM64 runtime",
            pendingNativeStepsRo = listOf("Compilează libqodex_perl.so pentru ARM64 cu NDK și include modulele core."),
            pendingNativeStepsEn = listOf("Build ARM64 libqodex_perl.so with NDK and bundle core modules.")
        ),
        targetLanguage = CodeLanguage.PERL,
        binarySoName = "libqodex_perl.so",
        commandBuilder = { "perl ${it.relativePath}" },
        capabilities = setOf(ToolchainCapability.DIRECT_INTERPRET)
    )

    val ruby: LanguageToolchainModule = GenericNativeToolchainModule(
        spec = LanguageRuntimeSpec(
            id = "ruby",
            name = "Ruby",
            shortDescriptionRo = "Limbaj expresiv orientat pe productivitate și scripturi curate.",
            shortDescriptionEn = "Expressive language focused on clean syntax and productivity.",
            runtimeVersion = "3.3 (țintă offline)",
            status = RuntimeInstallStatus.NOT_INSTALLED,
            plannedEngineName = "mruby / CRuby ARM64 runtime",
            pendingNativeStepsRo = listOf("Leagă mruby via CMake/JNI sau împachetează libqodex_ruby.so în jniLibs."),
            pendingNativeStepsEn = listOf("Link mruby via CMake/JNI or package libqodex_ruby.so in jniLibs.")
        ),
        targetLanguage = CodeLanguage.RUBY,
        binarySoName = "libqodex_ruby.so",
        commandBuilder = { "ruby ${it.relativePath}" },
        capabilities = setOf(ToolchainCapability.DIRECT_INTERPRET)
    )

    val all: List<LanguageToolchainModule> = listOf(rust, perl, ruby)
}
