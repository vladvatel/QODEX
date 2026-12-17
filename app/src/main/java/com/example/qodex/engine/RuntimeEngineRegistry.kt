package com.example.qodex.engine

import com.example.qodex.model.AppLanguage
import com.example.qodex.model.CodeLanguage
import com.example.qodex.model.IdeSettings
import com.example.qodex.model.LanguageRuntimeSpec
import com.example.qodex.model.RuntimeInstallStatus

/**
 * Architectural contract for future offline local language interpreters/compilers.
 * Designed to execute inside a resource-bounded, file-restricted sandbox.
 */
data class ExecutionSandboxConfig(
    val isolated: Boolean,
    val maxMemoryMb: Int,
    val controlledFileAccess: Boolean,
    val restrictNetwork: Boolean,
    val projectRootPath: String
)

sealed class RuntimeExecutionResult {
    data class OpenWebPreview(val entryFilePath: String) : RuntimeExecutionResult()
    data class RuntimeUnavailable(
        val languageName: String,
        val commandText: String,
        val messageRo: String,
        val messageEn: String,
        val exitCode: Int = 127
    ) : RuntimeExecutionResult()

    data class Executed(
        val stdout: String,
        val stderr: String,
        val exitCode: Int
    ) : RuntimeExecutionResult()
}

interface LanguageRuntimeEngine {
    val languageId: String
    fun isInstalled(): Boolean
    suspend fun execute(
        entryFilePath: String,
        sandbox: ExecutionSandboxConfig
    ): RuntimeExecutionResult
}

object RuntimeEngineRegistry {

    val catalog: List<LanguageRuntimeSpec> = listOf(
        LanguageRuntimeSpec(
            id = "python",
            name = "Python",
            shortDescriptionRo = "Limbaj versatil pentru scripturi, automatizări, analiză de date și educație.",
            shortDescriptionEn = "Versatile language for scripting, automation, data analysis, and learning.",
            runtimeVersion = "3.12 (țintă offline)",
            status = RuntimeInstallStatus.INTEGRATION_READY,
            plannedEngineName = "Embedded CPython / Chaquopy-style offline bridge"
        ),
        LanguageRuntimeSpec(
            id = "kotlin",
            name = "Kotlin",
            shortDescriptionRo = "Limbajul modern principal pentru Android și JVM.",
            shortDescriptionEn = "Modern primary language for Android and JVM development.",
            runtimeVersion = "2.x (țintă offline)",
            status = RuntimeInstallStatus.NOT_INSTALLED,
            plannedEngineName = "Kotlin Compiler + ART/DEX sandbox"
        ),
        LanguageRuntimeSpec(
            id = "java",
            name = "Java",
            shortDescriptionRo = "Limbaj orientat pe obiecte cu ecosistem matur pe JVM și Android.",
            shortDescriptionEn = "Object-oriented language with mature JVM and Android tooling.",
            runtimeVersion = "JDK 17 (țintă offline)",
            status = RuntimeInstallStatus.NOT_INSTALLED,
            plannedEngineName = "ECJ / OpenJDK mobile toolchain"
        ),
        LanguageRuntimeSpec(
            id = "javascript",
            name = "JavaScript",
            shortDescriptionRo = "Limbaj pentru web interactiv, logică front-end și Canvas 2D.",
            shortDescriptionEn = "Language for interactive web apps, front-end logic, and Canvas 2D.",
            runtimeVersion = "ES2023 (WebView / QuickJS țintă)",
            status = RuntimeInstallStatus.INTEGRATION_READY,
            plannedEngineName = "WebView JS Engine (activ pentru preview) + QuickJS CLI"
        ),
        LanguageRuntimeSpec(
            id = "c",
            name = "C",
            shortDescriptionRo = "Limbaj de sistem de nivel jos, rapid și eficient în memorie.",
            shortDescriptionEn = "Low-level systems language with direct memory efficiency.",
            runtimeVersion = "C17 / Clang (țintă offline)",
            status = RuntimeInstallStatus.NOT_INSTALLED,
            plannedEngineName = "Clang / LLVM NDK sysroot"
        ),
        LanguageRuntimeSpec(
            id = "cpp",
            name = "C++",
            shortDescriptionRo = "Limbaj performant pentru motoare grafice, jocuri și aplicații native.",
            shortDescriptionEn = "High-performance language for engines, games, and native apps.",
            runtimeVersion = "C++20 / Clang (țintă offline)",
            status = RuntimeInstallStatus.NOT_INSTALLED,
            plannedEngineName = "Clang++ / NDK native runner"
        ),
        LanguageRuntimeSpec(
            id = "rust",
            name = "Rust",
            shortDescriptionRo = "Siguranță a memoriei fără garbage collector și performanță nativă.",
            shortDescriptionEn = "Memory-safe systems language with zero-cost abstractions.",
            runtimeVersion = "1.8x (țintă offline)",
            status = RuntimeInstallStatus.NOT_INSTALLED,
            plannedEngineName = "Rustc ARM64 cross-toolchain"
        ),
        LanguageRuntimeSpec(
            id = "perl",
            name = "Perl",
            shortDescriptionRo = "Procesare rapidă de text, expresii regulate și scripturi CLI.",
            shortDescriptionEn = "Fast text processing, regular expressions, and CLI scripting.",
            runtimeVersion = "5.38 (țintă offline)",
            status = RuntimeInstallStatus.NOT_INSTALLED,
            plannedEngineName = "Perl 5 ARM64 runtime"
        ),
        LanguageRuntimeSpec(
            id = "php",
            name = "PHP",
            shortDescriptionRo = "Scriptare server-side și prototipare rapidă de aplicații web.",
            shortDescriptionEn = "Server-side scripting and rapid web application prototyping.",
            runtimeVersion = "8.3 CLI (țintă offline)",
            status = RuntimeInstallStatus.NOT_INSTALLED,
            plannedEngineName = "PHP CLI embedded runtime"
        ),
        LanguageRuntimeSpec(
            id = "ruby",
            name = "Ruby",
            shortDescriptionRo = "Limbaj expresiv orientat pe productivitate și scripturi curate.",
            shortDescriptionEn = "Expressive language focused on clean syntax and productivity.",
            runtimeVersion = "3.3 (țintă offline)",
            status = RuntimeInstallStatus.NOT_INSTALLED,
            plannedEngineName = "mruby / CRuby ARM64 runtime"
        )
    )

    fun evaluateRunRequest(
        fileName: String,
        relativePath: String,
        absolutePath: String,
        language: CodeLanguage,
        settings: IdeSettings
    ): RuntimeExecutionResult {
        val sandbox = ExecutionSandboxConfig(
            isolated = settings.sandboxIsolationEnabled,
            maxMemoryMb = settings.sandboxMaxMemoryMb,
            controlledFileAccess = settings.sandboxControlledFileAccess,
            restrictNetwork = settings.sandboxRestrictNetwork,
            projectRootPath = absolutePath.substringBeforeLast('/')
        )

        if (language.supportsWebPreview) {
            return RuntimeExecutionResult.OpenWebPreview(absolutePath)
        }

        val cmd = when (language) {
            CodeLanguage.PYTHON -> "python3 $relativePath"
            CodeLanguage.KOTLIN -> "kotlinc $relativePath -include-runtime"
            CodeLanguage.JAVA -> "javac $relativePath && java ..."
            CodeLanguage.C -> "clang $relativePath -o main"
            CodeLanguage.CPP -> "clang++ $relativePath -o main"
            CodeLanguage.RUST -> "rustc $relativePath"
            CodeLanguage.PERL -> "perl $relativePath"
            CodeLanguage.PHP -> "php $relativePath"
            CodeLanguage.RUBY -> "ruby $relativePath"
            CodeLanguage.JSON -> "json-lint $relativePath"
            else -> "run $relativePath"
        }

        if (language == CodeLanguage.JSON) {
            // Real local JSON syntax validation via StaticCodeAnalyzer
            return RuntimeExecutionResult.RuntimeUnavailable(
                languageName = language.displayName,
                commandText = cmd,
                messageRo = "Fișierul JSON este validat static în timp real în panoul Probleme. Execuția directă nu este aplicabilă fișierelor de configurare.",
                messageEn = "JSON files are validated statically in real time in the Problems panel. Direct execution is not applicable to configuration files.",
                exitCode = 0
            )
        }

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

        return RuntimeExecutionResult.RuntimeUnavailable(
            languageName = language.displayName,
            commandText = cmd,
            messageRo = "Motorul de execuție offline pentru ${language.displayName} nu este încă disponibil în QODEX v1.\n$sandboxInfoRo\nIntegrarea interpretoarelor/compilatoarelor locale este pregătită în secțiunea Limbaje.",
            messageEn = "The offline execution engine for ${language.displayName} is not yet available in QODEX v1.\n$sandboxInfoEn\nLocal interpreter/compiler integration is prepared in the Languages section.",
            exitCode = 127
        )
    }

    fun formatLocalTimeMessage(lang: AppLanguage, ro: String, en: String): String =
        if (lang == AppLanguage.RO) ro else en
}
