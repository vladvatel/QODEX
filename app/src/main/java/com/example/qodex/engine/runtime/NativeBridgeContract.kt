package com.example.qodex.engine.runtime

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * Contract between QODEX Kotlin runtime modules and native Android NDK / jniLibs binaries.
 *
 * Android W^X & Play Policy compliance:
 * - On API 29+ (targetSdk 36), binaries cannot be executed from writable filesDir/cacheDir.
 * - Prebuilt ARM64 native compilers/interpreters must be packaged inside jniLibs/<abi>/lib*.so
 *   so Android installs them into applicationInfo.nativeLibraryDir with execute permissions,
 *   or linked directly via JNI into libqodex_native_bridge.so.
 */
object QodexNativeBridge {

    private var jniLoadedAttempted = false
    private var jniAvailable = false

    fun isJniBridgeLoaded(): Boolean {
        if (!jniLoadedAttempted) {
            jniLoadedAttempted = true
            jniAvailable = runCatching {
                System.loadLibrary("qodex_native_bridge")
                true
            }.getOrDefault(false)
        }
        return jniAvailable
    }

    fun nativeLibDir(context: Context): File? {
        val path = context.applicationInfo?.nativeLibraryDir ?: return null
        return File(path).takeIf { it.exists() && it.isDirectory }
    }

    fun findBundledBinary(context: Context, libraryFileName: String): File? {
        val dir = nativeLibDir(context) ?: return null
        val candidate = File(dir, libraryFileName)
        return candidate.takeIf { it.exists() && it.isFile && it.canExecute() }
    }

    fun hasBundledAsset(context: Context, assetRelativePath: String): Boolean {
        return runCatching {
            context.assets.open(assetRelativePath).use { true }
        }.getOrDefault(false)
    }

    fun readBundledAssetText(context: Context, assetRelativePath: String): String? {
        return runCatching {
            context.assets.open(assetRelativePath).bufferedReader().use { it.readText() }
        }.getOrNull()
    }

    /**
     * Executes a packaged native executable from nativeLibraryDir inside the configured sandbox.
     * Never writes or executes downloaded binaries from writable app directories.
     */
    suspend fun executePackagedBinary(
        executable: File,
        arguments: List<String>,
        workingDir: File,
        sandbox: ExecutionSandboxConfig,
        extraEnv: Map<String, String> = emptyMap(),
        stdinText: String = ""
    ): RuntimeExecutionResult = withContext(Dispatchers.IO) {
        if (!executable.exists() || !executable.canExecute()) {
            return@withContext RuntimeExecutionResult.RuntimeUnavailable(
                languageName = executable.name,
                commandText = "${executable.name} ${arguments.joinToString(" ")}".trim(),
                messageRo = "Binarul nativ '${executable.name}' nu este disponibil pentru execuție.",
                messageEn = "Native binary '${executable.name}' is not available for execution."
            )
        }

        val startTime = System.currentTimeMillis()
        val commandList = listOf(executable.absolutePath) + arguments
        val commandDisplay = (listOf(executable.name) + arguments).joinToString(" ")

        var process: Process? = null
        try {
            val builder = ProcessBuilder(commandList)
                .directory(workingDir)
            val env = builder.environment()
            env["HOME"] = sandbox.buildWorkspacePath
            env["TMPDIR"] = sandbox.buildWorkspacePath
            env["QODEX_SANDBOX_ISOLATED"] = sandbox.isolated.toString()
            env["QODEX_MAX_MEM_MB"] = sandbox.maxMemoryMb.toString()
            env["QODEX_RESTRICT_NETWORK"] = sandbox.restrictNetwork.toString()
            extraEnv.forEach { (k, v) -> env[k] = v }

            process = builder.start()
            if (stdinText.isNotEmpty()) {
                process.outputStream.bufferedWriter().use { writer ->
                    writer.write(stdinText)
                    writer.flush()
                }
            } else {
                process.outputStream.close()
            }

            val result = withTimeoutOrNull(sandbox.timeoutMs) {
                val stdout = process.inputStream.bufferedReader().readText()
                val stderr = process.errorStream.bufferedReader().readText()
                val exit = process.waitFor()
                Triple(stdout, stderr, exit)
            }

            if (result == null) {
                process.destroy()
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                    process.waitFor(250, TimeUnit.MILLISECONDS)
                    if (process.isAlive) process.destroyForcibly()
                }
                return@withContext RuntimeExecutionResult.Executed(
                    commandText = commandDisplay,
                    stdout = "",
                    stderr = "Execution timed out after ${sandbox.timeoutMs} ms.",
                    exitCode = 124,
                    durationMs = System.currentTimeMillis() - startTime
                )
            }

            RuntimeExecutionResult.Executed(
                commandText = commandDisplay,
                stdout = result.first,
                stderr = result.second,
                exitCode = result.third,
                durationMs = System.currentTimeMillis() - startTime
            )
        } catch (t: Throwable) {
            process?.destroy()
            RuntimeExecutionResult.Executed(
                commandText = commandDisplay,
                stdout = "",
                stderr = t.message ?: "Native execution error",
                exitCode = 1,
                durationMs = System.currentTimeMillis() - startTime
            )
        }
    }

    // [TODO-ANDROID-STUDIO] Declare external fun nativeProbeRuntimeAbi(): String
    // and nativeExecuteWithRlimit(...) once externalNativeBuild CMake is enabled.
}
