package com.example.qodex.engine.runtime.modules

import android.content.Context
import android.os.Build
import androidx.javascriptengine.JavaScriptSandbox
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
import org.json.JSONObject
import java.io.File

object TypeScriptRuntimeModule : LanguageToolchainModule {

    private const val BUNDLED_TSC_ASSET = "toolchains/typescript.js"

    override val spec = LanguageRuntimeSpec(
        id = "typescript",
        name = "TypeScript",
        shortDescriptionRo = "JavaScript cu tipizare statică, interfețe și verificări la compilare.",
        shortDescriptionEn = "Typed superset of JavaScript with interfaces and compile-time checks.",
        runtimeVersion = "5.x -> ES2022 (țintă offline)",
        status = RuntimeInstallStatus.INTEGRATION_READY,
        plannedEngineName = "Bundled typescript.js + JavaScriptSandbox / QuickJS transpiler",
        supportsDebugInFuture = true,
        androidStrategyRo = "Transpilare locală .ts -> .js în directorul de build izolat, urmată de execuție în JavaScriptSandbox.",
        androidStrategyEn = "Local .ts -> .js transpilation inside the isolated build directory, followed by execution in JavaScriptSandbox.",
        pendingNativeStepsRo = listOf(
            "Adaugă fișierul oficial typescript.js (UMD/browser bundle) în app/src/main/assets/toolchains/typescript.js.",
            "Opțional: pentru dispozitive fără JavaScriptSandbox, adaugă QuickJS JNI în app/src/main/cpp/."
        ),
        pendingNativeStepsEn = listOf(
            "Bundle official typescript.js into app/src/main/assets/toolchains/typescript.js.",
            "Optional: for devices without JavaScriptSandbox, link QuickJS JNI in app/src/main/cpp/."
        )
    )

    override val supportedLanguages = setOf(CodeLanguage.TYPESCRIPT)
    override val capabilities = setOf(ToolchainCapability.TRANSPILER, ToolchainCapability.COMPILE_AND_RUN)

    override fun probeAvailability(context: Context): RuntimeAvailabilityProbe {
        val hasTscAsset = QodexNativeBridge.hasBundledAsset(context, BUNDLED_TSC_ASSET)
        val hasJsSandbox = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            runCatching { JavaScriptSandbox.isSupported() }.getOrDefault(false)
        val ready = hasTscAsset && hasJsSandbox
        val missing = buildList {
            if (!hasTscAsset) add("assets/$BUNDLED_TSC_ASSET")
            if (!hasJsSandbox) add("JavaScriptSandbox (Android 8.1+)")
        }
        return RuntimeAvailabilityProbe(
            languageId = spec.id,
            isAvailable = ready,
            status = if (ready) RuntimeInstallStatus.ACTIVE else RuntimeInstallStatus.INTEGRATION_READY,
            detailRo = if (ready) "Activ: transpiler TypeScript + JavaScriptSandbox pregătite."
            else "Pregătit pentru integrare: necesită ${missing.joinToString(", ")}.",
            detailEn = if (ready) "Active: TypeScript transpiler + JavaScriptSandbox ready."
            else "Integration ready: requires ${missing.joinToString(", ")}.",
            missingComponents = missing
        )
    }

    override fun buildCommandPreview(request: ExecutionRequest): String {
        val outJs = request.fileName.substringBeforeLast('.') + ".js"
        return "tsc ${request.relativePath} --target ES2022 --out $outJs && js-sandbox $outJs"
    }

    override suspend fun prepareAndExecute(
        context: Context,
        request: ExecutionRequest,
        sandbox: ExecutionSandboxConfig
    ): RuntimeExecutionResult {
        val cmd = buildCommandPreview(request)
        val tscBundle = QodexNativeBridge.readBundledAssetText(context, BUNDLED_TSC_ASSET)
        val jsSupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            runCatching { JavaScriptSandbox.isSupported() }.getOrDefault(false)

        if (tscBundle == null || !jsSupported) {
            return RuntimeExecutionResult.NativeSetupRequired(
                languageName = spec.name,
                commandText = cmd,
                buildWorkspacePath = sandbox.buildWorkspacePath,
                engineSummaryRo = "Modulul TypeScript este configurat cu workspace izolat (${sandbox.buildWorkspacePath}), dar compilatorul offline typescript.js nu este împachetat în APK.",
                engineSummaryEn = "TypeScript module is configured with an isolated build workspace, but the offline typescript.js compiler bundle is not packaged in the APK yet.",
                requiredStepsRo = spec.pendingNativeStepsRo,
                requiredStepsEn = spec.pendingNativeStepsEn
            )
        }

        // Phase 1: Real offline transpile using bundled typescript.js inside JavaScriptSandbox
        val compileStart = System.currentTimeMillis()
        val transpileScript = buildString {
            append(tscBundle)
            append("\n")
            append(
                """
                const __out = ts.transpileModule(${JSONObject.quote(request.sourceCode)}, {
                  compilerOptions: { target: ts.ScriptTarget.ES2022, module: ts.ModuleKind.CommonJS, strict: true },
                  reportDiagnostics: true
                });
                console.log(JSON.stringify({
                  outputText: __out.outputText || '',
                  diagnostics: (__out.diagnostics || []).map(d => ts.flattenDiagnosticMessageText(d.messageText, '\n'))
                }));
                """.trimIndent()
            )
        }

        val transpileExec = JavaScriptRuntimeModule.executeJsSource(
            context = context,
            commandText = "tsc ${request.relativePath}",
            jsSource = transpileScript,
            cliArgs = emptyList(),
            sandbox = sandbox
        )

        if (transpileExec !is RuntimeExecutionResult.Executed || transpileExec.exitCode != 0) {
            return transpileExec
        }

        val parsed = runCatching { JSONObject(transpileExec.stdout.trim()) }.getOrNull()
        val outputJs = parsed?.optString("outputText", "") ?: ""
        val diagArray = parsed?.optJSONArray("diagnostics")
        val diagnostics = buildList {
            if (diagArray != null) {
                for (i in 0 until diagArray.length()) {
                    add(diagArray.optString(i))
                }
            }
        }
        val compileDuration = System.currentTimeMillis() - compileStart
        val artifactFile = File(sandbox.buildWorkspacePath, request.fileName.substringBeforeLast('.') + ".js")
        artifactFile.writeText(outputJs)

        val compileResult = CompilePhaseResult(
            succeeded = true,
            commandText = "tsc ${request.relativePath} --out ${artifactFile.name}",
            outputArtifactPath = artifactFile.absolutePath,
            warnings = diagnostics,
            durationMs = compileDuration
        )

        // Phase 2: Execute transpiled JS
        val runResult = JavaScriptRuntimeModule.executeJsSource(
            context = context,
            commandText = cmd,
            jsSource = outputJs,
            cliArgs = request.cliArgs,
            sandbox = sandbox
        )

        return if (runResult is RuntimeExecutionResult.Executed) {
            runResult.copy(compileResult = compileResult)
        } else {
            runResult
        }
    }
}
