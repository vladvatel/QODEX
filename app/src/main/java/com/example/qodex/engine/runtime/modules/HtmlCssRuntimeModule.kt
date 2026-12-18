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

object HtmlCssRuntimeModule : LanguageToolchainModule {

    override val spec = LanguageRuntimeSpec(
        id = "html_css",
        name = "HTML / CSS",
        shortDescriptionRo = "Redare locală a paginilor web, interfețelor responsive și animațiilor Canvas 2D.",
        shortDescriptionEn = "Local rendering of web pages, responsive UIs, and Canvas 2D graphics.",
        runtimeVersion = "HTML5 / CSS3 (WebView local)",
        status = RuntimeInstallStatus.ACTIVE,
        plannedEngineName = "Android Isolated Local WebView",
        supportsDebugInFuture = true,
        androidStrategyRo = "Activ local offline prin WebView izolat (domStorage dezactivat, consolă JS capturată).",
        androidStrategyEn = "Active locally offline via isolated WebView (domStorage disabled, JS console captured).",
        pendingNativeStepsRo = emptyList(),
        pendingNativeStepsEn = emptyList()
    )

    override val supportedLanguages = setOf(CodeLanguage.HTML, CodeLanguage.CSS)
    override val capabilities = setOf(ToolchainCapability.WEB_PREVIEW)

    override fun probeAvailability(context: Context): RuntimeAvailabilityProbe =
        RuntimeAvailabilityProbe(
            languageId = spec.id,
            isAvailable = true,
            status = RuntimeInstallStatus.ACTIVE,
            detailRo = "Activ: previzualizarea HTML/CSS/JS funcționează complet offline în WebView izolat.",
            detailEn = "Active: HTML/CSS/JS preview runs completely offline inside isolated WebView."
        )

    override fun buildCommandPreview(request: ExecutionRequest): String =
        "preview ${request.relativePath}"

    override suspend fun prepareAndExecute(
        context: Context,
        request: ExecutionRequest,
        sandbox: ExecutionSandboxConfig
    ): RuntimeExecutionResult = RuntimeExecutionResult.OpenWebPreview(request.absolutePath)
}
