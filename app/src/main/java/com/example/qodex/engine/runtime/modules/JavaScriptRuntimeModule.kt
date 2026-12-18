package com.example.qodex.engine.runtime.modules

import android.content.Context
import android.os.Build
import androidx.javascriptengine.IsolateStartupParameters
import androidx.javascriptengine.JavaScriptSandbox
import com.example.qodex.engine.runtime.ExecutionRequest
import com.example.qodex.engine.runtime.ExecutionSandboxConfig
import com.example.qodex.engine.runtime.LanguageToolchainModule
import com.example.qodex.engine.runtime.RuntimeAvailabilityProbe
import com.example.qodex.engine.runtime.RuntimeExecutionResult
import com.example.qodex.engine.runtime.ToolchainCapability
import com.example.qodex.model.CodeLanguage
import com.example.qodex.model.LanguageRuntimeSpec
import com.example.qodex.model.RuntimeInstallStatus
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import java.util.concurrent.Executor
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

object JavaScriptRuntimeModule : LanguageToolchainModule {

    private val sandboxMutex = Mutex()
    private val directExecutor = Executor { runnable -> runnable.run() }

    override val spec = LanguageRuntimeSpec(
        id = "javascript",
        name = "JavaScript",
        shortDescriptionRo = "Limbaj pentru web interactiv, logică front-end, Canvas 2D și scripturi CLI.",
        shortDescriptionEn = "Language for interactive web apps, front-end logic, Canvas 2D, and CLI scripts.",
        runtimeVersion = "ES2023 (AndroidX JavaScriptSandbox + WebView)",
        status = RuntimeInstallStatus.ACTIVE,
        plannedEngineName = "AndroidX JavaScriptSandbox (V8 izolat) + WebView JS Engine",
        supportsDebugInFuture = true,
        androidStrategyRo = "Execuție reală out-of-process prin AndroidX JavaScriptSandbox (V8) cu limită de memorie din Sandbox + WebView pentru DOM/Canvas.",
        androidStrategyEn = "Real out-of-process execution via AndroidX JavaScriptSandbox (V8) with configurable heap limits + WebView for DOM/Canvas.",
        pendingNativeStepsRo = listOf(
            "Opțional: QuickJS JNI pentru API-uri Node/FS extinse pe dispozitive mai vechi de Android 8.1 fără WebView compatibil."
        ),
        pendingNativeStepsEn = listOf(
            "Optional: QuickJS JNI for extended Node/FS APIs on devices older than Android 8.1 without compatible WebView."
        )
    )

    override val supportedLanguages = setOf(CodeLanguage.JAVASCRIPT)
    override val capabilities = setOf(ToolchainCapability.DIRECT_INTERPRET, ToolchainCapability.WEB_PREVIEW)

    override fun probeAvailability(context: Context): RuntimeAvailabilityProbe {
        val sandboxSupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            runCatching { JavaScriptSandbox.isSupported() }.getOrDefault(false)
        return if (sandboxSupported) {
            RuntimeAvailabilityProbe(
                languageId = spec.id,
                isAvailable = true,
                status = RuntimeInstallStatus.ACTIVE,
                detailRo = "Activ: AndroidX JavaScriptSandbox (V8 izolat) și WebView sunt disponibile offline.",
                detailEn = "Active: AndroidX JavaScriptSandbox (isolated V8) and WebView are available offline."
            )
        } else {
            RuntimeAvailabilityProbe(
                languageId = spec.id,
                isAvailable = false,
                status = RuntimeInstallStatus.INTEGRATION_READY,
                detailRo = "Previzualizarea WebView este activă; JavaScriptSandbox CLI necesită Android 8.1+ cu WebView compatibil.",
                detailEn = "WebView preview is active; standalone JavaScriptSandbox requires Android 8.1+ with compatible WebView.",
                missingComponents = listOf("Android System WebView >= 107 / JavaScriptSandbox")
            )
        }
    }

    override fun buildCommandPreview(request: ExecutionRequest): String {
        val argsSuffix = if (request.cliArgs.isEmpty()) "" else " ${request.cliArgs.joinToString(" ")}"
        return "js-sandbox ${request.relativePath}$argsSuffix"
    }

    override suspend fun prepareAndExecute(
        context: Context,
        request: ExecutionRequest,
        sandbox: ExecutionSandboxConfig
    ): RuntimeExecutionResult {
        val cmd = buildCommandPreview(request)
        return executeJsSource(
            context = context,
            commandText = cmd,
            jsSource = request.sourceCode,
            cliArgs = request.cliArgs,
            sandbox = sandbox
        )
    }

    suspend fun executeJsSource(
        context: Context,
        commandText: String,
        jsSource: String,
        cliArgs: List<String>,
        sandbox: ExecutionSandboxConfig
    ): RuntimeExecutionResult = withContext(Dispatchers.IO) {
        val isSupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            runCatching { JavaScriptSandbox.isSupported() }.getOrDefault(false)
        if (!isSupported) {
            return@withContext RuntimeExecutionResult.RuntimeUnavailable(
                languageName = "JavaScript",
                commandText = commandText,
                messageRo = "Motorul izolat AndroidX JavaScriptSandbox nu este suportat pe acest dispozitiv/WebView. Pentru cod DOM/Canvas folosește butonul Previzualizare.",
                messageEn = "Isolated AndroidX JavaScriptSandbox is not supported on this device/WebView. For DOM/Canvas code use the Preview button.",
                exitCode = 127
            )
        }

        sandboxMutex.withLock {
            val startTime = System.currentTimeMillis()
            var jsSandbox: JavaScriptSandbox? = null
            try {
                jsSandbox = JavaScriptSandbox.createConnectedInstanceAsync(context).awaitResult()
                val startupParams = IsolateStartupParameters()
                if (sandbox.isolated && jsSandbox.isFeatureSupported(JavaScriptSandbox.JS_FEATURE_ISOLATE_MAX_HEAP_SIZE)) {
                    val heapBytes = sandbox.maxMemoryMb.toLong().coerceIn(32L, 512L) * 1024L * 1024L
                    startupParams.setMaxHeapSizeBytes(heapBytes)
                }

                val isolate = jsSandbox.createIsolate(startupParams)
                try {
                    val wrappedScript = wrapForConsoleCapture(jsSource, cliArgs)
                    val rawJson = withTimeoutOrNull(sandbox.timeoutMs) {
                        isolate.evaluateJavaScriptAsync(wrappedScript).awaitResult()
                    }
                    val duration = System.currentTimeMillis() - startTime
                    if (rawJson == null) {
                        return@withContext RuntimeExecutionResult.Executed(
                            commandText = commandText,
                            stdout = "",
                            stderr = "JavaScript execution timed out after ${sandbox.timeoutMs} ms.",
                            exitCode = 124,
                            durationMs = duration
                        )
                    }
                    parseCapturedEnvelope(commandText, rawJson, duration)
                } finally {
                    runCatching { isolate.close() }
                }
            } catch (t: Throwable) {
                RuntimeExecutionResult.Executed(
                    commandText = commandText,
                    stdout = "",
                    stderr = t.message ?: "JavaScriptSandbox execution failure",
                    exitCode = 1,
                    durationMs = System.currentTimeMillis() - startTime
                )
            } finally {
                runCatching { jsSandbox?.close() }
            }
        }
    }

    private fun wrapForConsoleCapture(userCode: String, cliArgs: List<String>): String {
        val argsJson = org.json.JSONArray(cliArgs).toString()
        val codeLiteral = JSONObject.quote(userCode)
        return """
            (function() {
              const __logs = [];
              const __errs = [];
              const __fmt = (args) => args.map(a => {
                if (typeof a === 'string') return a;
                try { return JSON.stringify(a); } catch (e) { return String(a); }
              }).join(' ');
              const console = {
                log: (...a) => __logs.push(__fmt(a)),
                info: (...a) => __logs.push(__fmt(a)),
                warn: (...a) => __errs.push('[warn] ' + __fmt(a)),
                error: (...a) => __errs.push('[error] ' + __fmt(a))
              };
              const process = { argv: $argsJson };
              let __exit = 0;
              try {
                const __fn = new Function('console', 'process', $codeLiteral);
                const __res = __fn(console, process);
                if (__res !== undefined) {
                  __logs.push(typeof __res === 'string' ? __res : JSON.stringify(__res));
                }
              } catch (err) {
                __exit = 1;
                __errs.push(err && err.stack ? String(err.stack) : String(err));
              }
              return JSON.stringify({
                stdout: __logs.join('\n'),
                stderr: __errs.join('\n'),
                exitCode: __exit
              });
            })();
        """.trimIndent()
    }

    private fun parseCapturedEnvelope(
        commandText: String,
        rawJson: String,
        durationMs: Long
    ): RuntimeExecutionResult.Executed {
        return runCatching {
            val obj = JSONObject(rawJson)
            RuntimeExecutionResult.Executed(
                commandText = commandText,
                stdout = obj.optString("stdout", ""),
                stderr = obj.optString("stderr", ""),
                exitCode = obj.optInt("exitCode", 0),
                durationMs = durationMs
            )
        }.getOrElse {
            RuntimeExecutionResult.Executed(
                commandText = commandText,
                stdout = rawJson,
                stderr = "",
                exitCode = 0,
                durationMs = durationMs
            )
        }
    }

    private suspend fun <T> ListenableFuture<T>.awaitResult(): T =
        suspendCancellableCoroutine { cont ->
            addListener(
                {
                    try {
                        cont.resume(get())
                    } catch (t: Throwable) {
                        cont.resumeWithException(t.cause ?: t)
                    }
                },
                directExecutor
            )
            cont.invokeOnCancellation { cancel(true) }
        }
}
