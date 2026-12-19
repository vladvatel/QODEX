package com.example.qodex.engine.runtime

import android.content.Context
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.nio.charset.StandardCharsets
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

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

    const val DEFAULT_MAX_OUTPUT_BYTES: Int = 256 * 1024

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
        stdinText: String = "",
        maxOutputBytes: Int = DEFAULT_MAX_OUTPUT_BYTES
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
            executeProcessWithTimeout(
                process = process,
                commandDisplay = commandDisplay,
                timeoutMs = sandbox.timeoutMs,
                stdinText = stdinText,
                startTimeMs = startTime,
                maxOutputBytes = maxOutputBytes
            )
        } catch (ce: CancellationException) {
            terminateAndCloseStreams(process)
            throw ce
        } catch (t: Throwable) {
            terminateAndCloseStreams(process)
            RuntimeExecutionResult.Executed(
                commandText = commandDisplay,
                stdout = "",
                stderr = t.message ?: "Native execution error",
                exitCode = 1,
                durationMs = System.currentTimeMillis() - startTime
            )
        }
    }

    /**
     * Reads stdout and stderr concurrently with a bounded buffer and enforces timeoutMs
     * by terminating the process and closing its streams.
     */
    internal suspend fun executeProcessWithTimeout(
        process: Process,
        commandDisplay: String,
        timeoutMs: Long,
        stdinText: String = "",
        startTimeMs: Long = System.currentTimeMillis(),
        maxOutputBytes: Int = DEFAULT_MAX_OUTPUT_BYTES
    ): RuntimeExecutionResult.Executed = withContext(Dispatchers.IO) {
        val stdoutRef = AtomicReference("")
        val stderrRef = AtomicReference("")

        val stdinThread = if (stdinText.isNotEmpty()) {
            Thread({
                runCatching {
                    process.outputStream.bufferedWriter(StandardCharsets.UTF_8).use { writer ->
                        writer.write(stdinText)
                        writer.flush()
                    }
                }
            }, "qodex-proc-stdin").apply {
                isDaemon = true
                start()
            }
        } else {
            runCatching { process.outputStream.close() }
            null
        }

        val stdoutThread = Thread({
            stdoutRef.set(readStreamBounded(process.inputStream, maxOutputBytes))
        }, "qodex-proc-stdout").apply {
            isDaemon = true
            start()
        }

        val stderrThread = Thread({
            stderrRef.set(readStreamBounded(process.errorStream, maxOutputBytes))
        }, "qodex-proc-stderr").apply {
            isDaemon = true
            start()
        }

        try {
            val exitCode = awaitProcessExit(process, timeoutMs)
            if (exitCode == null) {
                terminateAndCloseStreams(process)
                return@withContext RuntimeExecutionResult.Executed(
                    commandText = commandDisplay,
                    stdout = "",
                    stderr = "Execution timed out after $timeoutMs ms.",
                    exitCode = 124,
                    durationMs = System.currentTimeMillis() - startTimeMs
                )
            }

            // Process exited in time; give reader threads a brief moment to flush remaining pipe bytes.
            runCatching { stdinThread?.join(250L) }
            runCatching { stdoutThread.join(500L) }
            runCatching { stderrThread.join(500L) }

            RuntimeExecutionResult.Executed(
                commandText = commandDisplay,
                stdout = stdoutRef.get(),
                stderr = stderrRef.get(),
                exitCode = exitCode,
                durationMs = System.currentTimeMillis() - startTimeMs
            )
        } catch (ce: CancellationException) {
            terminateAndCloseStreams(process)
            throw ce
        } finally {
            closeStreamsQuietly(process)
        }
    }

    private suspend fun awaitProcessExit(process: Process, timeoutMs: Long): Int? {
        return withTimeoutOrNull(timeoutMs) {
            while (true) {
                try {
                    return@withTimeoutOrNull process.exitValue()
                } catch (_: IllegalThreadStateException) {
                    delay(15L)
                }
            }
            @Suppress("UNREACHABLE_CODE")
            null
        }
    }

    private fun readStreamBounded(stream: InputStream, maxBytes: Int): String {
        val buffer = ByteArray(4096)
        val captured = ByteArrayOutputStream()
        var truncated = false
        try {
            while (true) {
                val count = stream.read(buffer)
                if (count < 0) break
                val remaining = maxBytes - captured.size()
                if (remaining > 0) {
                    val toWrite = minOf(count, remaining)
                    captured.write(buffer, 0, toWrite)
                    if (toWrite < count) truncated = true
                } else {
                    truncated = true
                }
            }
        } catch (_: IOException) {
            // Stream closed externally during timeout or cancellation.
        }
        val text = captured.toString(StandardCharsets.UTF_8.name())
        return if (truncated) "$text\n... [output truncated at $maxBytes bytes]" else text
    }

    private fun terminateAndCloseStreams(process: Process?) {
        if (process == null) return
        closeStreamsQuietly(process)
        runCatching { process.destroy() }
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            val exited = runCatching { process.waitFor(200, TimeUnit.MILLISECONDS) }.getOrDefault(false)
            if (!exited && runCatching { process.isAlive }.getOrDefault(false)) {
                runCatching { process.destroyForcibly() }
            }
        } else {
            runCatching { process.destroy() }
        }
    }

    private fun closeStreamsQuietly(process: Process?) {
        if (process == null) return
        runCatching { process.inputStream.close() }
        runCatching { process.errorStream.close() }
        runCatching { process.outputStream.close() }
    }

    // [TODO-ANDROID-STUDIO] Declare external fun nativeProbeRuntimeAbi(): String
    // and nativeExecuteWithRlimit(...) once externalNativeBuild CMake is enabled.
}
