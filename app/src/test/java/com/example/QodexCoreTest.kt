package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.qodex.data.ProjectFileRepository
import com.example.qodex.engine.CodeCompletionEngine
import com.example.qodex.engine.CodeFormatter
import com.example.qodex.engine.RuntimeEngineRegistry
import com.example.qodex.engine.StaticCodeAnalyzer
import com.example.qodex.engine.runtime.RuntimeExecutionResult
import com.example.qodex.model.CodeLanguage
import com.example.qodex.model.DefaultIdePresets
import com.example.qodex.model.IdeSettings
import com.example.qodex.model.IdeThemeId
import com.example.qodex.model.IssueSeverity
import com.example.qodex.model.PremiumPricingCatalog
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class QodexCoreTest {

    @Test
    fun jsonFormatterAndAnalyzerDetectAndFormatValidly() {
        val raw = "{\"app\":\"QODEX\",\"offline\":true}"
        val formatted = CodeFormatter.format(raw, CodeLanguage.JSON, 2).getOrThrow()
        assertTrue(formatted.contains("\n"))

        val validIssues = StaticCodeAnalyzer.analyze("config.json", "config.json", formatted, CodeLanguage.JSON)
        assertTrue(validIssues.none { it.severity == IssueSeverity.ERROR })

        val invalidIssues = StaticCodeAnalyzer.analyze("config.json", "config.json", "{\"broken\": ", CodeLanguage.JSON)
        assertTrue(invalidIssues.any { it.severity == IssueSeverity.ERROR })
    }

    @Test
    fun demoProjectSeedsRequiredFiles() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = ProjectFileRepository(context)
        val project = repo.ensureDemoProjectExists()
        val files = repo.getAllProjectFiles(project.rootPath).map { it.name }
        assertTrue("main.py missing", "main.py" in files)
        assertTrue("test.py missing", "test.py" in files)
        assertTrue("config.json missing", "config.json" in files)
        assertTrue("metadata.json missing", "metadata.json" in files)
        assertTrue("index.html missing", "index.html" in files)
        assertEquals(listOf("main.py", "test.py", "config.json"), DefaultIdePresets.defaultOpenFiles)
        assertEquals(15, DefaultIdePresets.MAX_EXTRA_DEFAULT_FILES)
    }

    @Test
    fun completionSuggestsPythonKeywords() {
        val suggestions = CodeCompletionEngine.suggest("de", 2, CodeLanguage.PYTHON)
        assertTrue(suggestions.any { it.label == "def" })
    }

    @Test
    fun runtimeRegistryHonestExecutionBehavior() {
        val webResult = RuntimeEngineRegistry.evaluateRunRequest(
            fileName = "index.html",
            relativePath = "web/index.html",
            absolutePath = "/tmp/web/index.html",
            language = CodeLanguage.HTML,
            settings = IdeSettings()
        )
        assertTrue(webResult is RuntimeExecutionResult.OpenWebPreview)

        val pyResult = RuntimeEngineRegistry.evaluateRunRequest(
            fileName = "main.py",
            relativePath = "main.py",
            absolutePath = "/tmp/main.py",
            language = CodeLanguage.PYTHON,
            settings = IdeSettings()
        )
        assertTrue(pyResult is RuntimeExecutionResult.NativeSetupRequired)
    }

    @Test
    fun themesAndPricingMatchSpecification() {
        assertFalse(IdeThemeId.FREE_LIGHT.isPremium)
        assertFalse(IdeThemeId.FREE_DARK.isPremium)
        assertTrue(IdeThemeId.PREMIUM_BLUE.isPremium)
        assertTrue(IdeThemeId.PREMIUM_RED.isPremium)
        assertTrue(IdeThemeId.PREMIUM_YELLOW.isPremium)
        assertTrue(IdeThemeId.PREMIUM_NEON.isPremium)
        assertEquals("Premium Neon", IdeThemeId.PREMIUM_NEON.displayName)
        assertEquals(12, RuntimeEngineRegistry.catalog.size)
        assertEquals("15,99 RON", PremiumPricingCatalog.MONTHLY_PRICE)
        assertEquals("124,99 RON", PremiumPricingCatalog.ANNUAL_PRICE)
        assertEquals("649,99 RON", PremiumPricingCatalog.LIFETIME_PRICE)
        val monthly = PremiumPricingCatalog.plans.first { it.id == "monthly" }
        val annual = PremiumPricingCatalog.plans.first { it.id == "annual" }
        val lifetime = PremiumPricingCatalog.plans.first { it.id == "lifetime" }
        assertTrue(monthly.isHighlighted)
        assertFalse(annual.isHighlighted)
        assertEquals("", lifetime.billingCycleRo)
        assertEquals("", lifetime.billingCycleEn)
    }
}
