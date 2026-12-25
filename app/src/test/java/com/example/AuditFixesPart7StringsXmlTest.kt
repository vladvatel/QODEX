package com.example

import android.app.Application
import android.content.res.Configuration
import androidx.test.core.app.ApplicationProvider
import com.example.qodex.model.AppLanguage
import com.example.qodex.model.stringsFor
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AuditFixesPart7StringsXmlTest {

    @Test
    fun stringsLoadFromXmlForBothRoAndEnRegardlessOfSystemLocale() {
        val baseApp = ApplicationProvider.getApplicationContext<Application>()
        val englishSysConfig = Configuration(baseApp.resources.configuration).apply {
            setLocale(Locale.ENGLISH)
        }
        val englishSysContext = baseApp.createConfigurationContext(englishSysConfig)

        val ro = stringsFor(englishSysContext, AppLanguage.RO)
        val en = stringsFor(englishSysContext, AppLanguage.EN)

        assertEquals("QODEX", ro.appName)
        assertEquals("QODEX", en.appName)
        assertEquals("Setări", ro.settings)
        assertEquals("Settings", en.settings)
        assertEquals("Salvat", ro.savedLabel)
        assertEquals("Saved", en.savedLabel)
        assertEquals("Nesalvat", ro.unsavedLabel)
        assertEquals("Modified", en.unsavedLabel)
        assertEquals("Ln 12, Col 5", ro.lineColFormat(12, 5))
        assertEquals("Ln 12, Col 5", en.lineColFormat(12, 5))
        assertEquals(
            "Sigur dorești să ștergi „main.py”? Această acțiune nu poate fi anulată.",
            ro.confirmDeleteMessage("main.py")
        )
        assertEquals(
            "Are you sure you want to delete \"main.py\"? This action cannot be undone.",
            en.confirmDeleteMessage("main.py")
        )
        // Verify translated EN entries match English cleanly
        assertEquals("Close", en.close)
        assertEquals("Monthly plan", en.planMonthlyTitle)
        assertEquals("Annual plan", en.planAnnualTitle)
        assertEquals("Lifetime access", en.planLifetimeTitle)
        assertEquals("Save up to 25%", en.annualSavingsBadge)
        assertEquals("Choose Monthly", en.chooseMonthly)
        assertEquals("Choose Annual", en.chooseAnnual)
        assertEquals("Buy Lifetime", en.buyLifetime)
        // Verify synced EN labels matching updated RO strings
        assertEquals("Limbă", ro.uiLanguageLabel)
        assertEquals("Language", en.uiLanguageLabel)
        assertEquals("Tema editorului", ro.themeSelectionLabel)
        assertEquals("Editor theme", en.themeSelectionLabel)
        assertEquals("Salvare automată", ro.autoSaveLabel)
        assertEquals("Auto save", en.autoSaveLabel)
        assertEquals("Import / export Proiecte", ro.importExportTitle)
        assertEquals("Import / Export Projects", en.importExportTitle)
        assertEquals("vladvatel.netlify.app", ro.netlifySubtitle)
        assertEquals("vladvatel.netlify.app", en.netlifySubtitle)
        // Verify XML-escaped ampersands render cleanly
        assertEquals("Problems & Debugger", en.problemsAndDebug)
        assertEquals("Appearance & Colors", en.categoryAppearance)
    }
}
