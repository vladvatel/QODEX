package com.example.qodex.engine.runtime.modules

import android.content.Context
import com.example.qodex.engine.runtime.CompilePhaseResult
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

object CToolchainModule : LanguageToolchainModule {

    private const val CLANG_SO = "libqodex_clang.so"

    override val spec = LanguageRuntimeSpec(
        id = "c",
        name = "C",
        shortDescriptionRo = "Limbaj de sistem de nivel jos, rapid și eficient în memorie.",
        shortDescriptionEn = "Low-level systems language with direct memory efficiency.",
        runtimeVersion = "C17 / Clang (țintă offline)",
        status = RuntimeInstallStatus.NOT_INSTALLED,
        plannedEngineName = "Clang / LLVM NDK ARM64 sysroot + JNI runner",
        supportsDebugInFuture = true,
        androidStrategyRo = "Compilare în doi pași via Clang ARM64 din nativeLibraryDir către bibliotecă/binar în sandbox, executat cu limite POSIX.",
        androidStrategyEn = "Two-phase compile via ARM64 Clang from nativeLibraryDir, executed under POSIX resource limits.",
        pendingNativeStepsRo = listOf(
            "Adaugă binar precompilat ARM64 Clang + LLD (libqodex_clang.so) în app/src/main/jniLibs/arm64-v8a/.",
            "Include sysroot minimal Bionic/musl (libc headers) în assets/toolchains/c_sysroot/.",
            "Activează externalNativeBuild (CMake) în Android Studio pentru qodex_native_bridge."
        ),
        pendingNativeStepsEn = listOf(
            "Package prebuilt ARM64 Clang + LLD (libqodex_clang.so) under app/src/main/jniLibs/arm64-v8a/.",
            "Include minimal Bionic/musl C headers in assets/toolchains/c_sysroot/.",
            "Enable externalNativeBuild (CMake) in Android Studio for qodex_native_bridge."
        )
    )

    override val supportedLanguages = setOf(CodeLanguage.C)
    override val capabilities = setOf(ToolchainCapability.COMPILE_AND_RUN)

    override fun probeAvailability(context: Context): RuntimeAvailabilityProbe {
        val clang = QodexNativeBridge.findBundledBinary(context, CLANG_SO)
        val ok = clang != null
        return RuntimeAvailabilityProbe(
            languageId = spec.id,
            isAvailable = false,
            status = if (ok) RuntimeInstallStatus.INTEGRATION_READY else RuntimeInstallStatus.NOT_INSTALLED,
            detailRo = if (ok) "Compilator C detectat ($CLANG_SO), dar execuția necesită puntea JNI dlopen() activă."
            else "Neinstalat: necesită NDK + libqodex_clang.so + sysroot.",
            detailEn = if (ok) "C compiler detected ($CLANG_SO), but execution requires an active JNI dlopen() bridge."
            else "Not installed: requires NDK + libqodex_clang.so + sysroot.",
            missingComponents = if (ok) listOf("qodex_native_bridge JNI dlopen()") else listOf(CLANG_SO, "c_sysroot")
        )
    }

    override fun buildCommandPreview(request: ExecutionRequest): String =
        "clang -std=c17 ${request.relativePath} -o main"

    override suspend fun prepareAndExecute(
        context: Context,
        request: ExecutionRequest,
        sandbox: ExecutionSandboxConfig
    ): RuntimeExecutionResult = executeWithClang(
        context = context,
        spec = spec,
        compilerBinaryName = CLANG_SO,
        stdFlag = "-std=c17",
        request = request,
        sandbox = sandbox,
        cmd = buildCommandPreview(request)
    )
}

object CppToolchainModule : LanguageToolchainModule {

    private const val CLANGPP_SO = "libqodex_clangpp.so"

    override val spec = LanguageRuntimeSpec(
        id = "cpp",
        name = "C++",
        shortDescriptionRo = "Limbaj performant pentru motoare grafice, jocuri și aplicații native.",
        shortDescriptionEn = "High-performance language for engines, games, and native apps.",
        runtimeVersion = "C++20 / Clang (țintă offline)",
        status = RuntimeInstallStatus.NOT_INSTALLED,
        plannedEngineName = "Clang++ / LLVM NDK ARM64 + libc++_shared",
        supportsDebugInFuture = true,
        androidStrategyRo = "Compilare C++20 cu Clang++ ARM64 și libc++_shared din NDK, cu obiecte intermediare izolate în cache.",
        androidStrategyEn = "C++20 compilation with ARM64 Clang++ and NDK libc++_shared, keeping intermediate objects isolated in cache.",
        pendingNativeStepsRo = listOf(
            "Adaugă libqodex_clangpp.so și libc++_shared.so în app/src/main/jniLibs/arm64-v8a/.",
            "Include headerele STL (libcxx) în assets/toolchains/cpp_sysroot/.",
            "Activează externalNativeBuild (CMake) în app/build.gradle.kts din Android Studio."
        ),
        pendingNativeStepsEn = listOf(
            "Add libqodex_clangpp.so and libc++_shared.so to app/src/main/jniLibs/arm64-v8a/.",
            "Bundle C++ STL headers in assets/toolchains/cpp_sysroot/.",
            "Enable externalNativeBuild (CMake) in app/build.gradle.kts inside Android Studio."
        )
    )

    override val supportedLanguages = setOf(CodeLanguage.CPP)
    override val capabilities = setOf(ToolchainCapability.COMPILE_AND_RUN)

    override fun probeAvailability(context: Context): RuntimeAvailabilityProbe {
        val clangpp = QodexNativeBridge.findBundledBinary(context, CLANGPP_SO)
        val ok = clangpp != null
        return RuntimeAvailabilityProbe(
            languageId = spec.id,
            isAvailable = false,
            status = if (ok) RuntimeInstallStatus.INTEGRATION_READY else RuntimeInstallStatus.NOT_INSTALLED,
            detailRo = if (ok) "Compilator C++ detectat ($CLANGPP_SO), dar execuția necesită puntea JNI dlopen() activă."
            else "Neinstalat: necesită NDK + libqodex_clangpp.so + libc++.",
            detailEn = if (ok) "C++ compiler detected ($CLANGPP_SO), but execution requires an active JNI dlopen() bridge."
            else "Not installed: requires NDK + libqodex_clangpp.so + libc++.",
            missingComponents = if (ok) listOf("qodex_native_bridge JNI dlopen()") else listOf(CLANGPP_SO, "libc++_shared.so")
        )
    }

    override fun buildCommandPreview(request: ExecutionRequest): String =
        "clang++ -std=c++20 ${request.relativePath} -o main"

    override suspend fun prepareAndExecute(
        context: Context,
        request: ExecutionRequest,
        sandbox: ExecutionSandboxConfig
    ): RuntimeExecutionResult = executeWithClang(
        context = context,
        spec = spec,
        compilerBinaryName = CLANGPP_SO,
        stdFlag = "-std=c++20",
        request = request,
        sandbox = sandbox,
        cmd = buildCommandPreview(request)
    )
}

private suspend fun executeWithClang(
    context: Context,
    spec: LanguageRuntimeSpec,
    compilerBinaryName: String,
    stdFlag: String,
    request: ExecutionRequest,
    sandbox: ExecutionSandboxConfig,
    cmd: String
): RuntimeExecutionResult {
    val compiler = QodexNativeBridge.findBundledBinary(context, compilerBinaryName)
    if (compiler == null) {
        return RuntimeExecutionResult.NativeSetupRequired(
            languageName = spec.name,
            commandText = cmd,
            buildWorkspacePath = sandbox.buildWorkspacePath,
            engineSummaryRo = "Pipeline-ul ${spec.name} (compilare -> artefact în ${sandbox.buildWorkspacePath}) necesită binarele native Android NDK.",
            engineSummaryEn = "${spec.name} compile-and-run pipeline requires native Android NDK compiler binaries.",
            requiredStepsRo = spec.pendingNativeStepsRo,
            requiredStepsEn = spec.pendingNativeStepsEn
        )
    }

    // Notice Android W^X: compiled shared library (.so) is loaded via dlopen/JNI bridge,
    // not execve() from writable cacheDir on API 29+.
    val outSo = File(sandbox.buildWorkspacePath, "libuser_main.so")
    val compileResult = QodexNativeBridge.executePackagedBinary(
        executable = compiler,
        arguments = listOf(stdFlag, "-shared", "-fPIC", request.absolutePath, "-o", outSo.absolutePath),
        workingDir = File(sandbox.projectRootPath),
        sandbox = sandbox
    )
    if (compileResult is RuntimeExecutionResult.Executed && compileResult.exitCode != 0) {
        return compileResult.copy(
            compileResult = CompilePhaseResult(
                succeeded = false,
                commandText = cmd,
                stderr = compileResult.stderr,
                durationMs = compileResult.durationMs
            )
        )
    }
    return RuntimeExecutionResult.NativeSetupRequired(
        languageName = spec.name,
        commandText = cmd,
        buildWorkspacePath = sandbox.buildWorkspacePath,
        engineSummaryRo = "Compilarea ${spec.name} necesită puntea JNI dlopen() din NDK activă pentru rularea bibliotecii generate pe Android API 29+ (W^X).",
        engineSummaryEn = "${spec.name} execution requires active NDK JNI dlopen() runner for compiled libraries on Android API 29+ (W^X).",
        requiredStepsRo = spec.pendingNativeStepsRo,
        requiredStepsEn = spec.pendingNativeStepsEn
    )
}
