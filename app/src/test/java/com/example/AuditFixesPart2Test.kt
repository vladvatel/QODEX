package com.example

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.example.qodex.engine.HtmlPreviewBundler
import com.example.qodex.model.IssueSeverity
import com.example.qodex.model.ProjectInfo
import com.example.qodex.model.TerminalEntryType
import com.example.qodex.viewmodel.QodexViewModel
import com.example.qodex.viewmodel.lineStartOffset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.nio.file.Files

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AuditFixesPart2Test {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var app: Application
    private lateinit var tempRoot: File

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        app = ApplicationProvider.getApplicationContext()
        val projectsRoot = File(app.filesDir, "qodex_projects").apply { mkdirs() }
        tempRoot = Files.createTempDirectory(projectsRoot.toPath(), "qodex_vm_test").toFile()
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
        tempRoot.deleteRecursively()
    }

    private fun TestScope.awaitUntil(
        maxAttempts: Int = 250,
        message: () -> String = { "Condition not met" },
        predicate: () -> Boolean
    ) {
        repeat(maxAttempts) {
            advanceUntilIdle()
            if (predicate()) return
            Thread.sleep(15L)
        }
        advanceUntilIdle()
        assertTrue("${message()} after $maxAttempts attempts", predicate())
    }

    private fun TestScope.createReadyViewModel(): QodexViewModel {
        val vm = QodexViewModel(app)
        awaitUntil(message = { "VM bootstrap (isLoading=${vm.uiState.value.isLoading}, tabs=${vm.uiState.value.openTabs.size})" }) {
            !vm.uiState.value.isLoading && vm.uiState.value.openTabs.isNotEmpty()
        }
        return vm
    }

    @Test
    fun a4_autoSaveSavesBothFilesWhenSwitchingTabsWithin500ms() = runTest(testDispatcher) {
        val projDir = File(tempRoot, "proj_a4").apply { mkdirs() }
        val fileA = File(projDir, "a.py").apply { writeText("old A") }
        val fileB = File(projDir, "b.py").apply { writeText("old B") }

        val vm = createReadyViewModel()
        vm.selectProject(ProjectInfo(id = "a4", name = "A4", rootPath = projDir.absolutePath, lastModifiedMillis = 0L))
        awaitUntil(message = { "selectProject a4 (active=${vm.uiState.value.activeProject?.id})" }) {
            vm.uiState.value.activeProject?.id == "a4"
        }
        vm.openFileInTab(fileA.absolutePath)
        vm.openFileInTab(fileB.absolutePath)
        awaitUntil(message = { "openTabs a,b (size=${vm.uiState.value.openTabs.size})" }) {
            vm.uiState.value.openTabs.any { it.filePath == fileA.absolutePath } &&
                vm.uiState.value.openTabs.any { it.filePath == fileB.absolutePath }
        }

        val idxA = vm.uiState.value.openTabs.indexOfFirst { it.filePath == fileA.absolutePath }
        val idxB = vm.uiState.value.openTabs.indexOfFirst { it.filePath == fileB.absolutePath }
        vm.selectTab(idxA)
        vm.onEditorContentChanged("new A", 5)

        // Switch quickly before 500ms debounce expires
        advanceTimeBy(100L)
        vm.selectTab(idxB)
        vm.onEditorContentChanged("new B", 5)

        advanceTimeBy(800L)
        awaitUntil(message = { "files saved (A='${fileA.readText()}', B='${fileB.readText()}')" }) {
            fileA.readText() == "new A" && fileB.readText() == "new B"
        }

        assertEquals("File A must not lose edits on rapid tab switch", "new A", fileA.readText())
        assertEquals("File B must also be saved", "new B", fileB.readText())
    }

    @Test
    fun a5_diagnosticsDebouncesRapidEditsAndProducesFinalResult() = runTest(testDispatcher) {
        val projDir = File(tempRoot, "proj_a5").apply { mkdirs() }
        val file = File(projDir, "main.py").apply { writeText("x = 1") }

        val vm = createReadyViewModel()
        vm.selectProject(ProjectInfo(id = "a5", name = "A5", rootPath = projDir.absolutePath, lastModifiedMillis = 0L))
        awaitUntil(message = { "selectProject a5 (active=${vm.uiState.value.activeProject?.id})" }) {
            vm.uiState.value.activeProject?.id == "a5"
        }
        vm.openFileInTab(file.absolutePath)
        awaitUntil(message = { "open main.py" }) {
            vm.uiState.value.openTabs.any { it.filePath == file.absolutePath }
        }

        vm.onEditorContentChanged("foo(", 4)
        advanceTimeBy(100L)
        vm.onEditorContentChanged("foo()", 5)
        advanceTimeBy(100L)
        vm.onEditorContentChanged("bar((", 5)

        advanceTimeBy(500L)
        awaitUntil(message = { "diagnostics for bar(( populated (items=${vm.uiState.value.diagnostics.map { "${it.relativePath}:${it.severity}:${it.messageEn}" }})" }) {
            vm.uiState.value.diagnostics.count { it.relativePath == "main.py" && it.severity == IssueSeverity.ERROR } == 2
        }
        assertEquals(
            2,
            vm.uiState.value.diagnostics.count { it.relativePath == "main.py" && it.severity == IssueSeverity.ERROR }
        )
    }

    @Test
    fun a6_debuggerContinueClampsLineAndDoesNotResetSession() = runTest(testDispatcher) {
        val projDir = File(tempRoot, "proj_a6").apply { mkdirs() }
        val fileA = File(projDir, "short.py").apply { writeText("line1\nline2") }

        val vm = createReadyViewModel()
        vm.selectProject(ProjectInfo(id = "a6", name = "A6", rootPath = projDir.absolutePath, lastModifiedMillis = 0L))
        awaitUntil(message = { "selectProject a6 (active=${vm.uiState.value.activeProject?.id})" }) {
            vm.uiState.value.activeProject?.id == "a6"
        }
        vm.openFileInTab(fileA.absolutePath)
        awaitUntil(message = { "open short.py (active=${vm.uiState.value.activeTab?.filePath})" }) {
            vm.uiState.value.activeTab?.filePath == fileA.absolutePath
        }

        vm.prepareDebugSession()
        vm.triggerDebuggerStep("Step Over")
        assertEquals(2, vm.uiState.value.debuggerState.currentLine)
        vm.triggerDebuggerStep("Continue")
        assertTrue(vm.uiState.value.debuggerState.isSessionPrepared)
        assertEquals("currentLine must be clamped to active file line count (2)", 2, vm.uiState.value.debuggerState.currentLine)
    }

    @Test
    fun a7_lineStartOffsetAndOpenFileInTabWithTargetLine() = runTest(testDispatcher) {
        val content = "alpha\nbeta\ngamma\ndelta"
        assertEquals(0, lineStartOffset(content, 1))
        assertEquals(6, lineStartOffset(content, 2))
        assertEquals(11, lineStartOffset(content, 3))
        assertEquals(17, lineStartOffset(content, 4))

        val projDir = File(tempRoot, "proj_a7").apply { mkdirs() }
        val file = File(projDir, "lines.txt").apply { writeText(content) }

        val vm = createReadyViewModel()
        vm.selectProject(ProjectInfo(id = "a7", name = "A7", rootPath = projDir.absolutePath, lastModifiedMillis = 0L))
        awaitUntil(message = { "selectProject a7 (active=${vm.uiState.value.activeProject?.id})" }) {
            vm.uiState.value.activeProject?.id == "a7"
        }

        vm.openFileInTab(file.absolutePath, targetLine = 3)
        awaitUntil(message = { "open lines.txt (active=${vm.uiState.value.activeTab?.filePath})" }) {
            vm.uiState.value.activeTab?.filePath == file.absolutePath
        }

        val tab = vm.uiState.value.activeTab!!
        assertEquals(3, tab.cursorLine)
        assertEquals(content.indexOf("gamma"), tab.selectionOffset)
        assertEquals(3, vm.uiState.value.scrollToLineRequest?.line)

        val firstNonce = vm.uiState.value.scrollToLineRequest?.nonce
        vm.openFileInTab(file.absolutePath, targetLine = 4)
        advanceUntilIdle()
        assertEquals(content.indexOf("delta"), vm.uiState.value.activeTab!!.selectionOffset)
        assertTrue((vm.uiState.value.scrollToLineRequest?.nonce ?: 0L) > (firstNonce ?: 0L))
    }

    @Test
    fun a8_openWebPreviewInlinesRelativeCssJsFromSubfolderAndEscapesFallbackScript() = runTest(testDispatcher) {
        val projDir = File(tempRoot, "proj_a8").apply { mkdirs() }
        File(tempRoot, "secret.css").apply { writeText("body{background:red;}") }
        val webDir = File(projDir, "web").apply { mkdirs() }
        val html = File(webDir, "index.html").apply {
            writeText(
                """
                <!DOCTYPE html><html><head>
                  <link rel="stylesheet" href="css/one.css">
                  <link rel="stylesheet" href="css/two.css">
                  <link rel="stylesheet" href="https://example.com/ext.css">
                  <link rel="stylesheet" href="../../secret.css">
                </head><body>
                  <div id="app">hi</div>
                  <script src="js/app.js"></script>
                </body></html>
                """.trimIndent()
            )
        }
        val cssDir = File(webDir, "css").apply { mkdirs() }
        val cssOne = File(cssDir, "one.css").apply { writeText(".one { color: blue; }") }
        File(cssDir, "two.css").apply { writeText(".two { color: green; }") }
        val jsDir = File(webDir, "js").apply { mkdirs() }
        File(jsDir, "app.js").apply { writeText("console.log('bundled-js');") }

        val vm = createReadyViewModel()
        vm.selectProject(ProjectInfo(id = "a8", name = "A8", rootPath = projDir.absolutePath, lastModifiedMillis = 0L))
        awaitUntil(message = { "selectProject a8 (active=${vm.uiState.value.activeProject?.id})" }) {
            vm.uiState.value.activeProject?.id == "a8"
        }
        vm.openFileInTab(cssOne.absolutePath)
        awaitUntil(message = { "open one.css (active=${vm.uiState.value.activeTab?.filePath})" }) {
            vm.uiState.value.activeTab?.filePath == cssOne.absolutePath
        }
        vm.onEditorContentChanged(".one { color: purple; }", 10)

        vm.openWebPreview(html.absolutePath)
        awaitUntil(message = { "webPreviewPayload ready" }) {
            vm.uiState.value.webPreviewPayload != null
        }

        val payload = vm.uiState.value.webPreviewPayload
        assertNotNull(payload)
        val out = payload!!.htmlContent
        assertTrue("Expected unsaved edit from one.css", out.contains(".one { color: purple; }"))
        assertTrue("Expected second stylesheet two.css", out.contains(".two { color: green; }"))
        assertTrue("Expected bundled js/app.js", out.contains("bundled-js"))
        assertFalse("Must NOT inline escaping ../../secret.css", out.contains("background:red"))
        assertEquals(HtmlPreviewBundler.NEUTRAL_BASE_URL, payload.baseUrl)
        assertTrue("External stylesheet must remain untouched", out.contains("https://example.com/ext.css"))

        val fallbackProj = File(tempRoot, "proj_a8_fallback").apply { mkdirs() }
        val jsOnly = File(fallbackProj, "app.js").apply { writeText("const s = '</script><img src=x>';") }
        val (_, fallbackHtml) = HtmlPreviewBundler.bundle(
            projectRootPath = fallbackProj.absolutePath,
            entryHtmlFile = null,
            openTabs = emptyList(),
            allProjectFiles = listOf(jsOnly)
        )
        assertTrue("Expected escaped closing script tag", fallbackHtml.contains("""<\/script>"""))
    }

    @Test
    fun m1_terminalCatAndLsRefusePathTraversalOutsideProjectRoot() = runTest(testDispatcher) {
        val projDir = File(tempRoot, "proj_m1").apply { mkdirs() }
        File(projDir, "ok.txt").writeText("hello")
        File(tempRoot, "outside_secret.txt").writeText("TOP_SECRET")

        val vm = createReadyViewModel()
        vm.selectProject(ProjectInfo(id = "m1", name = "M1", rootPath = projDir.absolutePath, lastModifiedMillis = 0L))
        awaitUntil(message = { "selectProject m1 (active=${vm.uiState.value.activeProject?.id})" }) {
            vm.uiState.value.activeProject?.id == "m1"
        }

        vm.submitTerminalCommand("cat ../outside_secret.txt")
        awaitUntil(message = { "cat traversal error (entries=${vm.uiState.value.terminalEntries.map { it.text }})" }) {
            vm.uiState.value.terminalEntries.any { it.text.contains("Access denied") }
        }
        assertFalse("cat must NEVER leak files outside project root", vm.uiState.value.terminalEntries.any { it.text.contains("TOP_SECRET") })
        assertEquals(1, vm.uiState.value.terminalEntries.last { it.type == TerminalEntryType.EXIT_CODE }.exitCode)

        vm.submitTerminalCommand("ls ..")
        awaitUntil(message = { "ls traversal error" }) {
            vm.uiState.value.terminalEntries.any { it.text.contains("ls: ..: Access denied") }
        }
    }
}
