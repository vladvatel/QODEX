package com.example.qodex.engine

import android.content.Context
import org.json.JSONObject
import java.io.InputStream

enum class DiagnosticCoverage(val raw: String) {
    ACTIVE_DETECTOR("active_detector"),
    CATALOG_ONLY("catalog_only");

    companion object {
        fun fromRaw(raw: String?): DiagnosticCoverage =
            if (raw == ACTIVE_DETECTOR.raw) ACTIVE_DETECTOR else CATALOG_ONLY
    }
}

data class DiagnosticGuideEntry(
    val ruleId: String,
    val language: String,
    val originalIdentifier: String,
    val category: String,
    val coverage: DiagnosticCoverage,
    val titleRo: String,
    val titleEn: String,
    val explanationRo: String,
    val explanationEn: String,
    val causeRo: String,
    val causeEn: String,
    val badExample: String,
    val goodExample: String,
    val guidanceRo: String,
    val guidanceEn: String
)

/**
 * Offline fixed reference library holding all 1,074 diagnostic entries from
 * `assets/diagnostics/qodex_diagnostics.json`, plus built-in editorial entries
 * for generic syntax checks emitted by StaticCodeAnalyzer.
 *
 * This is a deterministic local catalog — never generative AI.
 */
object DiagnosticLibrary {
    private const val ASSET_PATH = "diagnostics/qodex_diagnostics.json"

    @Volatile
    private var cachedEntries: List<DiagnosticGuideEntry>? = null

    @Volatile
    private var byRuleId: Map<String, DiagnosticGuideEntry> = emptyMap()

    @Volatile
    private var byOriginalId: Map<String, DiagnosticGuideEntry> = emptyMap()

    val builtInAnalyzerGuides: Map<String, DiagnosticGuideEntry> = listOf(
        DiagnosticGuideEntry(
            ruleId = "syntax_unmatched_bracket",
            language = "GENERAL",
            originalIdentifier = "QODEX.syntax.unmatched-closing-bracket",
            category = "syntax",
            coverage = DiagnosticCoverage.ACTIVE_DETECTOR,
            titleRo = "Paranteză de închidere fără pereche",
            titleEn = "Unmatched closing bracket",
            explanationRo = "Analizorul lexical a întâlnit ')', ']' sau '}' în afara șirurilor și comentariilor fără o paranteză de deschidere corespunzătoare.",
            explanationEn = "The lexer encountered ')', ']', or '}' outside strings and comments without a matching opening delimiter.",
            causeRo = "Paranteză de închidere în plus sau tip diferit față de cea deschisă (ex: '{' închis cu ')').",
            causeEn = "Extra closing delimiter or mismatched pair (e.g., '{' closed by ')').",
            badExample = "function test() {\n  return (1 + 2;\n}",
            goodExample = "function test() {\n  return (1 + 2);\n}",
            guidanceRo = "Verifică perechea indicată în mesaj și asigură-te că ordinea de închidere este inversă față de deschidere.",
            guidanceEn = "Check the bracket highlighted on the reported line and close delimiters in reverse opening order."
        ),
        DiagnosticGuideEntry(
            ruleId = "syntax_unclosed_bracket",
            language = "GENERAL",
            originalIdentifier = "QODEX.syntax.unclosed-opening-bracket",
            category = "syntax",
            coverage = DiagnosticCoverage.ACTIVE_DETECTOR,
            titleRo = "Paranteză deschisă rămasă neînchisă",
            titleEn = "Unclosed opening bracket",
            explanationRo = "O paranteză '(', '[' sau '{' deschisă în cod (în afara șirurilor și comentariilor) nu are perechea de închidere până la finalul fișierului.",
            explanationEn = "An opening '(', '[', or '{' outside strings and comments is never closed before the end of the file.",
            causeRo = "Ștergerea accidentală a caracterului ')', ']' sau '}' la finalul unui bloc sau apel.",
            causeEn = "Accidentally deleting ')', ']', or '}' at the end of a block or call.",
            badExample = "const items = [1, 2, 3;",
            goodExample = "const items = [1, 2, 3];",
            guidanceRo = "Mergi la linia raportată și adaugă delimitatorul corespunzător de închidere.",
            guidanceEn = "Jump to the reported line and insert the matching closing delimiter."
        ),
        DiagnosticGuideEntry(
            ruleId = "info_task_marker",
            language = "GENERAL",
            originalIdentifier = "QODEX.info.task-marker",
            category = "info",
            coverage = DiagnosticCoverage.ACTIVE_DETECTOR,
            titleRo = "Marcaj TODO / FIXME în cod",
            titleEn = "TODO / FIXME task marker",
            explanationRo = "Linia conține un marcaj de lucru (TODO sau FIXME). Nu reprezintă o eroare de compilare sau execuție.",
            explanationEn = "This line contains a TODO or FIXME note. It is informational only and not an error.",
            causeRo = "Notă lăsată de dezvoltator pentru o îmbunătățire viitoare.",
            causeEn = "A developer reminder left in the file for future work.",
            badExample = "",
            goodExample = "",
            guidanceRo = "Rezolvă nota atunci când este momentul sau elimin-o după finalizare.",
            guidanceEn = "Address the reminder when ready or remove it once resolved."
        ),
        DiagnosticGuideEntry(
            ruleId = "info_empty_file",
            language = "GENERAL",
            originalIdentifier = "QODEX.info.empty-file",
            category = "info",
            coverage = DiagnosticCoverage.ACTIVE_DETECTOR,
            titleRo = "Fișier gol",
            titleEn = "Empty file",
            explanationRo = "Fișierul selectat nu conține cod sau text.",
            explanationEn = "The selected file contains no code or text.",
            causeRo = "Fișier nou creat sau golit intenționat.",
            causeEn = "A newly created or cleared file.",
            badExample = "",
            goodExample = "",
            guidanceRo = "Adaugă cod în fișier sau șterge-l dacă nu mai este necesar.",
            guidanceEn = "Add content to the file or delete it if unused."
        ),
        DiagnosticGuideEntry(
            ruleId = "file_too_large_for_scan",
            language = "GENERAL",
            originalIdentifier = "QODEX.info.file-too-large",
            category = "info",
            coverage = DiagnosticCoverage.ACTIVE_DETECTOR,
            titleRo = "Fișier exclus din scanarea rapidă (dimensiune mare)",
            titleEn = "File skipped due to safe size cap",
            explanationRo = "Pentru a păstra interfața fluentă și a evita consumul excesiv de memorie, fișierele peste limita de siguranță (512 KB) nu sunt analizate lexical automat.",
            explanationEn = "To keep the editor responsive and avoid excessive memory usage, files larger than 512 KB are skipped from automatic static scanning.",
            causeRo = "Fișier generat, minificat sau de date de mari dimensiuni.",
            causeEn = "A large generated, minified, or data file.",
            badExample = "",
            goodExample = "",
            guidanceRo = "Împarte fișierul în module mai mici dacă dorești analiză statică completă.",
            guidanceEn = "Split large source files into smaller modules for automatic scanning."
        )
    ).associateBy { it.ruleId }

    fun ensureLoaded(context: Context): List<DiagnosticGuideEntry> {
        cachedEntries?.let { return it }
        return synchronized(this) {
            cachedEntries?.let { return it }
            val loaded = runCatching {
                context.applicationContext.assets.open(ASSET_PATH).use(::parseFromStream)
            }.getOrDefault(emptyList())
            applyCache(loaded)
            loaded
        }
    }

    fun parseFromStream(input: InputStream): List<DiagnosticGuideEntry> {
        val raw = input.bufferedReader(Charsets.UTF_8).use { it.readText() }
        val root = JSONObject(raw)
        val arr = root.getJSONArray("entries")
        val list = ArrayList<DiagnosticGuideEntry>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            list.add(
                DiagnosticGuideEntry(
                    ruleId = o.getString("ruleId"),
                    language = o.getString("language"),
                    originalIdentifier = o.getString("originalIdentifier"),
                    category = o.getString("category"),
                    coverage = DiagnosticCoverage.fromRaw(o.optString("coverage")),
                    titleRo = o.getString("titleRo"),
                    titleEn = o.getString("titleEn"),
                    explanationRo = o.getString("explanationRo"),
                    explanationEn = o.getString("explanationEn"),
                    causeRo = o.optString("causeRo"),
                    causeEn = o.optString("causeEn"),
                    badExample = o.optString("badExample"),
                    goodExample = o.optString("goodExample"),
                    guidanceRo = o.optString("guidanceRo"),
                    guidanceEn = o.optString("guidanceEn")
                )
            )
        }
        return list
    }

    private fun applyCache(entries: List<DiagnosticGuideEntry>) {
        cachedEntries = entries
        byRuleId = entries.associateBy { it.ruleId }
        byOriginalId = entries.associateBy { it.originalIdentifier }
    }

    fun findByRuleId(ruleId: String?): DiagnosticGuideEntry? {
        if (ruleId.isNullOrBlank()) return null
        return byRuleId[ruleId] ?: builtInAnalyzerGuides[ruleId]
    }

    fun findByOriginalIdentifier(identifier: String?): DiagnosticGuideEntry? {
        if (identifier.isNullOrBlank()) return null
        return byOriginalId[identifier]
            ?: builtInAnalyzerGuides.values.firstOrNull { it.originalIdentifier == identifier }
    }

    fun totalLoadedCount(): Int = cachedEntries?.size ?: 0

    fun activeCatalogCount(): Int =
        cachedEntries?.count { it.coverage == DiagnosticCoverage.ACTIVE_DETECTOR } ?: 0
}
