package com.example.qodex.engine

import android.content.Context
import org.json.JSONObject
import java.io.InputStream

enum class DiagnosticCoverage(val raw: String, val labelRo: String, val labelEn: String) {
    ACTIVE_DETECTOR(
        raw = "active_detector",
        labelRo = "Detector activ offline",
        labelEn = "Active offline detector"
    ),
    PARSER_DIAGNOSTIC(
        raw = "parser_diagnostic",
        labelRo = "Diagnostic din parser real offline",
        labelEn = "Real offline parser diagnostic"
    ),
    LINT_DIAGNOSTIC(
        raw = "lint_diagnostic",
        labelRo = "Avertisment static / Lint offline",
        labelEn = "Static lint warning offline"
    ),
    RUNTIME_DIAGNOSTIC(
        raw = "runtime_diagnostic",
        labelRo = "Diagnostic capturat din runtime",
        labelEn = "Captured runtime diagnostic"
    ),
    COMPILER_DIAGNOSTIC(
        raw = "compiler_diagnostic",
        labelRo = "Diagnostic din compilator",
        labelEn = "Compiler diagnostic"
    ),
    CATALOG_ONLY(
        raw = "catalog_only",
        labelRo = "Numai catalog (necesită compilator/runtime extern)",
        labelEn = "Catalog only (requires external compiler/runtime)"
    );

    val isImplemented: Boolean
        get() = this != CATALOG_ONLY

    companion object {
        fun fromRaw(raw: String?): DiagnosticCoverage =
            entries.firstOrNull { it.raw == raw } ?: CATALOG_ONLY
    }
}

data class DiagnosticGuideEntry(
    val ruleId: String,
    val language: String,
    val originalIdentifier: String,
    val category: String,
    val stage: String,
    val severity: String,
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
    val guidanceEn: String,
    val verificationRo: String = "",
    val verificationEn: String = "",
    val supportsQuickFix: Boolean = false
)

/**
 * Offline fixed reference library holding all audited diagnostic entries from
 * `assets/diagnostics/qodex_diagnostics.json`, plus built-in editorial entries
 * for structural checks emitted by the offline QODEX analyzer.
 *
 * This is a deterministic local catalog — zero network requests, never generative AI.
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
            stage = "SYNTAX_ERROR",
            severity = "ERROR",
            coverage = DiagnosticCoverage.ACTIVE_DETECTOR,
            titleRo = "Paranteză de închidere fără pereche",
            titleEn = "Unmatched closing bracket",
            explanationRo = "Analizorul lexical a întâlnit ')', ']' sau '}' în afara șirurilor, regexurilor și comentariilor fără o paranteză de deschidere corespunzătoare.",
            explanationEn = "The lexer encountered ')', ']', or '}' outside strings, regexes, and comments without a matching opening delimiter.",
            causeRo = "Paranteză de închidere în plus sau tip diferit față de cea deschisă (ex: '{' închis cu ')').",
            causeEn = "Extra closing delimiter or mismatched pair (e.g., '{' closed by ')').",
            badExample = "function test() {\n  return (1 + 2;\n}",
            goodExample = "function test() {\n  return (1 + 2);\n}",
            guidanceRo = "Verifică perechea indicată la linia și coloana raportată și închide delimitatorii în ordine inversă deschiderii.",
            guidanceEn = "Check the bracket at the reported line and column and close delimiters in reverse opening order.",
            verificationRo = "Reanalizează fișierul în QODEX: eroarea dispare când fiecare '(', '[', '{' are perechea potrivită.",
            verificationEn = "Re-check the file in QODEX: the error clears once every '(', '[', '{' matches its closing pair."
        ),
        DiagnosticGuideEntry(
            ruleId = "syntax_unclosed_bracket",
            language = "GENERAL",
            originalIdentifier = "QODEX.syntax.unclosed-opening-bracket",
            category = "syntax",
            stage = "SYNTAX_ERROR",
            severity = "ERROR",
            coverage = DiagnosticCoverage.ACTIVE_DETECTOR,
            titleRo = "Paranteză deschisă rămasă neînchisă",
            titleEn = "Unclosed opening bracket",
            explanationRo = "O paranteză '(', '[' sau '{' deschisă în cod (în afara șirurilor și comentariilor) nu are perechea de închidere până la finalul fișierului.",
            explanationEn = "An opening '(', '[', or '{' outside strings and comments is never closed before the end of the file.",
            causeRo = "Ștergerea accidentală a caracterului ')', ']' sau '}' la finalul unui bloc, obiect sau apel.",
            causeEn = "Accidentally deleting ')', ']', or '}' at the end of a block, object, or call.",
            badExample = "const items = [1, 2, 3;",
            goodExample = "const items = [1, 2, 3];",
            guidanceRo = "Mergi la linia raportată și adaugă delimitatorul corespunzător de închidere la finalul blocului.",
            guidanceEn = "Jump to the reported line and insert the matching closing delimiter at the end of the block.",
            verificationRo = "După adăugarea parantezei lipsă, verifică dacă lista de Probleme nu mai raportează paranteze neînchise.",
            verificationEn = "After adding the missing delimiter, confirm Problems no longer reports unclosed brackets."
        ),
        DiagnosticGuideEntry(
            ruleId = "syntax_unterminated_string",
            language = "GENERAL",
            originalIdentifier = "QODEX.syntax.unterminated-string",
            category = "syntax",
            stage = "SYNTAX_ERROR",
            severity = "ERROR",
            coverage = DiagnosticCoverage.ACTIVE_DETECTOR,
            titleRo = "Șir de caractere sau template neînchis",
            titleEn = "Unterminated string or template literal",
            explanationRo = "Un literal delimitat prin ghilimele simple, duble, triple (Python) sau backtick (JS/TS) nu are delimitatorul de închidere corespunzător.",
            explanationEn = "A literal delimited by single, double, triple (Python), or backtick (JS/TS) quotes lacks its closing delimiter.",
            causeRo = "Ghilimea omisă la finalul liniei, backslash '\\' care escapează ghilimeaua finală sau docstring Python neînchis.",
            causeEn = "Missing closing quote, trailing backslash escaping the closing quote, or unclosed Python docstring.",
            badExample = "const title = \"QODEX;",
            goodExample = "const title = \"QODEX\";",
            guidanceRo = "Închide șirul cu același delimitator cu care a fost deschis și escapează ghilimelele interioare cu '\\'.",
            guidanceEn = "Close the string with the same quote that opened it and escape inner quotes with '\\'.",
            verificationRo = "Colorarea sintactică a liniilor următoare trebuie să revină la normal și eroarea să dispară.",
            verificationEn = "Syntax highlighting on subsequent lines should return to normal and the diagnostic should clear."
        ),
        DiagnosticGuideEntry(
            ruleId = "syntax_unterminated_comment",
            language = "GENERAL",
            originalIdentifier = "QODEX.syntax.unterminated-comment",
            category = "syntax",
            stage = "SYNTAX_ERROR",
            severity = "ERROR",
            coverage = DiagnosticCoverage.ACTIVE_DETECTOR,
            titleRo = "Comentariu bloc neînchis",
            titleEn = "Unterminated block comment",
            explanationRo = "Un comentariu deschis cu '/*' nu are secvența de închidere '*/' până la sfârșitul fișierului.",
            explanationEn = "A block comment opened with '/*' has no closing '*/' before end of file.",
            causeRo = "Omiterea '*/' după comentarea unei secțiuni de cod.",
            causeEn = "Forgetting '*/' after commenting out a block of code.",
            badExample = "/* nota temporara\nconst x = 1;",
            goodExample = "/* nota temporara */\nconst x = 1;",
            guidanceRo = "Adaugă '*/' exact unde dorești să se încheie comentariul.",
            guidanceEn = "Insert '*/' where the comment is intended to end.",
            verificationRo = "Verifică în editor că liniile de după comentariu nu mai sunt colorate ca text comentat.",
            verificationEn = "Verify in the editor that subsequent lines are no longer highlighted as a comment."
        ),
        DiagnosticGuideEntry(
            ruleId = "js_duplicate_block_declaration",
            language = "JAVASCRIPT",
            originalIdentifier = "QODEX.js.duplicate-block-declaration",
            category = "syntax",
            stage = "SYNTAX_ERROR",
            severity = "ERROR",
            coverage = DiagnosticCoverage.ACTIVE_DETECTOR,
            titleRo = "Declarare duplicată let/const în același bloc",
            titleEn = "Duplicate let/const declaration in same block",
            explanationRo = "Același identificator este declarat de mai multe ori cu 'let' sau 'const' în același domeniu de bloc (scope).",
            explanationEn = "The same identifier is declared multiple times with 'let' or 'const' in the same block scope.",
            causeRo = "Copierea accidentală a unei linii de declarare sau refolosirea aceluiași nume în aceeași funcție/bloc.",
            causeEn = "Copy-pasting a declaration or reusing the same variable name in the same function/block.",
            badExample = "const total = 10;\nconst total = 20;",
            goodExample = "let total = 10;\ntotal = 20;",
            guidanceRo = "Redenumește una dintre variabile sau declar-o cu 'let' o singură dată și reatribuie valoarea ulterior.",
            guidanceEn = "Rename one variable or declare it once with 'let' and reassign it later.",
            verificationRo = "Reanalizează și rulează scriptul în JavaScriptSandbox pentru a confirma absența erorii SyntaxError.",
            verificationEn = "Re-check and run the script in JavaScriptSandbox to confirm no SyntaxError occurs."
        ),
        DiagnosticGuideEntry(
            ruleId = "info_task_marker",
            language = "GENERAL",
            originalIdentifier = "QODEX.info.task-marker",
            category = "info",
            stage = "INFORMATIONAL",
            severity = "INFORMATION",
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
            guidanceEn = "Address the reminder when ready or remove it once resolved.",
            verificationRo = "Marcajul dispare automat când textul TODO/FIXME este eliminat din linie.",
            verificationEn = "The marker clears automatically once TODO/FIXME is removed from the line."
        ),
        DiagnosticGuideEntry(
            ruleId = "info_empty_file",
            language = "GENERAL",
            originalIdentifier = "QODEX.info.empty-file",
            category = "info",
            stage = "INFORMATIONAL",
            severity = "INFORMATION",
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
            guidanceEn = "Add content to the file or delete it if unused.",
            verificationRo = "Adaugă cel puțin o linie de conținut pentru a elimina notificarea informativă.",
            verificationEn = "Add at least one line of content to clear this informational notice."
        ),
        DiagnosticGuideEntry(
            ruleId = "file_too_large_for_scan",
            language = "GENERAL",
            originalIdentifier = "QODEX.info.file-too-large",
            category = "info",
            stage = "INFORMATIONAL",
            severity = "INFORMATION",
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
            guidanceEn = "Split large source files into smaller modules for automatic scanning.",
            verificationRo = "Fișierele sub 512 KB sunt scanate automat și intră în cache-ul bazat pe hash.",
            verificationEn = "Files under 512 KB are scanned automatically and cached by content hash."
        ),
        DiagnosticGuideEntry(
            ruleId = "python_pep8_tab_indentation",
            language = "PYTHON",
            originalIdentifier = "QODEX.python.pep8-tab-indentation",
            category = "warning",
            stage = "STATIC_WARNING",
            severity = "WARNING",
            coverage = DiagnosticCoverage.LINT_DIAGNOSTIC,
            titleRo = "Stil PEP 8: indentare cu TAB (validă în Python)",
            titleEn = "PEP 8 style: TAB indentation (valid Python)",
            explanationRo = "Indentarea consecventă cu caractere TAB este perfect validă în Python 3 și nu declanșează TabError. Acesta este doar un avertisment stilistic PEP 8 care recomandă spații pentru consecvență între editoare.",
            explanationEn = "Consistent TAB indentation is completely valid in Python 3 and does not raise TabError. This is only a stylistic PEP 8 warning recommending spaces for cross-editor consistency.",
            causeRo = "Linia de cod folosește caractere '\\t' la începutul indentării în loc de spații.",
            causeEn = "The code line uses leading '\\t' characters for indentation instead of spaces.",
            badExample = "def main():\n\tprint(\"hi\")",
            goodExample = "def main():\n    print(\"hi\")",
            guidanceRo = "Dacă dorești să urmezi ghidul PEP 8, poți converti taburile în spații folosind repararea rapidă (care respectă pozițiile reale ale tab stopurilor).",
            guidanceEn = "To follow PEP 8, convert leading tabs to spaces using the Quick Fix (which respects actual tab stop positions).",
            verificationRo = "După conversia la spații cu păstrarea alinierii pe tab stopuri, avertismentul stilistic dispare fără a modifica structura blocurilor.",
            verificationEn = "After converting to spaces while preserving tab-stop alignment, the stylistic warning clears without altering block structure.",
            supportsQuickFix = true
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
            val category = o.getString("category")
            val defaultStage = when (category) {
                "compile" -> "COMPILE_ERROR"
                "runtime" -> "RUNTIME_ERROR"
                "warning" -> "STATIC_WARNING"
                "info" -> "INFORMATIONAL"
                else -> "PARSE_ERROR"
            }
            val defaultSeverity = when (category) {
                "warning" -> "WARNING"
                "info" -> "INFORMATION"
                else -> "ERROR"
            }
            list.add(
                DiagnosticGuideEntry(
                    ruleId = o.getString("ruleId"),
                    language = o.getString("language"),
                    originalIdentifier = o.getString("originalIdentifier"),
                    category = category,
                    stage = o.optString("stage").ifBlank { defaultStage },
                    severity = o.optString("severity").ifBlank { defaultSeverity },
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
                    guidanceEn = o.optString("guidanceEn"),
                    verificationRo = o.optString("verificationRo"),
                    verificationEn = o.optString("verificationEn"),
                    supportsQuickFix = o.optBoolean("supportsQuickFix", false)
                )
            )
        }
        return list
    }

    internal fun resetAndLoadForTests(entries: List<DiagnosticGuideEntry>) {
        synchronized(this) {
            applyCache(entries)
        }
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
        cachedEntries?.count { it.coverage.isImplemented } ?: 0

    fun countByCoverage(): Map<DiagnosticCoverage, Int> {
        val entries = cachedEntries.orEmpty()
        return DiagnosticCoverage.entries.associateWith { cov -> entries.count { it.coverage == cov } }
    }
}
