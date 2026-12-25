package com.example

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.example.qodex.model.ProjectInfo
import com.example.qodex.viewmodel.QodexViewModel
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AuditFixesPart6FollowupTest {

    @get:Rule
    val tempDir = TemporaryFolder()

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private suspend fun TestScope.awaitUntil(
        maxAttempts: Int = 250,
        message: () -> String,
        predicate: () -> Boolean
    ) {
        repeat(maxAttempts) {
            testScheduler.advanceUntilIdle()
            if (predicate()) return
            Thread.sleep(10)
        }
        assertTrue("Timed out waiting for: ${message()}", predicate())
    }

    @Test
    fun switchingProjectClearsStaleDiagnosticsImmediatelyBeforeDebounce() = runTest(testDispatcher) {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val projectsRoot = File(app.filesDir, "qodex_projects").apply { mkdirs() }
        val projA = File(projectsRoot, "proj_a_followup").apply { deleteRecursively(); mkdirs() }
        File(projA, "broken.py").writeText("foo((")
        val projB = File(projectsRoot, "proj_b_followup").apply { deleteRecursively(); mkdirs() }
        File(projB, "clean.py").writeText("print('ok')")

        val vm = QodexViewModel(app)
        awaitUntil(message = { "bootstrap ready" }) {
            !vm.uiState.value.isLoading && vm.uiState.value.openTabs.isNotEmpty()
        }

        // Open project A and wait until diagnostics reflect broken.py
        vm.selectProject(ProjectInfo(id = "pa", name = "PA", rootPath = projA.absolutePath, lastModifiedMillis = 0L))
        advanceTimeBy(500L)
        awaitUntil(message = { "projA diagnostics populated (${vm.uiState.value.diagnostics.size})" }) {
            vm.uiState.value.diagnostics.any { it.relativePath == "broken.py" }
        }

        // Switch to project B and verify stale projA diagnostics are cleared immediately (before 300ms debounce)
        vm.selectProject(ProjectInfo(id = "pb", name = "PB", rootPath = projB.absolutePath, lastModifiedMillis = 0L))
        awaitUntil(message = { "activeProject becomes pb (${vm.uiState.value.activeProject?.id})" }) {
            vm.uiState.value.activeProject?.id == "pb"
        }
        assertTrue(
            "Expected stale diagnostics from projA to be cleared immediately on switching to projB, got: ${vm.uiState.value.diagnostics}",
            vm.uiState.value.diagnostics.none { it.relativePath == "broken.py" }
        )
    }

    @Test
    fun earlySelectProjectIsNotOverwrittenByBootstrapWorkspace() = runTest(testDispatcher) {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val earlyProj = tempDir.newFolder("early_proj")
        File(earlyProj, "main.py").writeText("print('early')")
        val targetInfo = ProjectInfo(id = "early", name = "Early", rootPath = earlyProj.absolutePath, lastModifiedMillis = 0L)

        val vm = QodexViewModel(app)
        // Call selectProject immediately before bootstrapWorkspace finishes
        vm.selectProject(targetInfo)
        awaitUntil(message = { "explicit project loaded (active=${vm.uiState.value.activeProject?.id}, loading=${vm.uiState.value.isLoading})" }) {
            !vm.uiState.value.isLoading && vm.uiState.value.activeProject != null
        }
        // Let any queued coroutine from bootstrapWorkspace settle
        advanceTimeBy(400L)
        advanceUntilIdle()
        Thread.sleep(100)
        advanceUntilIdle()

        assertEquals(
            "bootstrapWorkspace must not overwrite an explicitly selected project",
            "early",
            vm.uiState.value.activeProject?.id
        )
    }
}
