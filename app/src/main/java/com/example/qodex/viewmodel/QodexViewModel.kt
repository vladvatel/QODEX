package com.example.qodex.viewmodel

import android.app.Activity
import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.qodex.auth.GoogleAuthManager
import com.example.qodex.auth.GoogleAuthState
import com.example.qodex.data.ProjectFileRepository
import com.example.qodex.data.ProjectSearchMatch
import com.example.qodex.data.SettingsRepository
import com.example.qodex.data.ZipProjectManager
import com.example.qodex.monetization.AdMobManager
import com.example.qodex.monetization.AdsUiState
import com.example.qodex.monetization.BillingEvent
import com.example.qodex.monetization.BillingUiState
import com.example.qodex.monetization.EntitlementResolver
import com.example.qodex.monetization.PremiumBillingManager
import com.example.qodex.ui.screens.IntelligenceAccessState
import com.example.qodex.ui.screens.IntelligenceChatUiState
import com.example.qodex.ui.screens.IntelligenceModelOption
import com.example.qodex.engine.CodeCompletionEngine
import com.example.qodex.engine.CodeFormatter
import com.example.qodex.engine.CompletionSuggestion
import com.example.qodex.engine.DiagnosticCoverage
import com.example.qodex.engine.DiagnosticLibrary
import com.example.qodex.engine.HtmlPreviewBundler
import com.example.qodex.engine.RuntimeEngineRegistry
import com.example.qodex.engine.StaticCodeAnalyzer
import com.example.qodex.engine.diagnostics.CssPropertyCatalog
import com.example.qodex.engine.diagnostics.HtmlEntityCatalog
import com.example.qodex.engine.diagnostics.JavaScriptRuntimeDiagnosticParser
import com.example.qodex.engine.diagnostics.QuickFixApplier
import com.example.qodex.engine.runtime.ExecutionCoordinator
import com.example.qodex.engine.runtime.ExecutionRequest
import com.example.qodex.engine.runtime.RuntimeAvailabilityProbe
import com.example.qodex.engine.runtime.RuntimeExecutionResult
import com.example.qodex.model.AppLanguage
import com.example.qodex.model.CodeLanguage
import com.example.qodex.model.DebugVariable
import com.example.qodex.model.DebuggerState
import com.example.qodex.model.DiagnosticIssue
import com.example.qodex.model.DiagnosticStage
import com.example.qodex.model.EditorTab
import com.example.qodex.model.FileNode
import com.example.qodex.model.IdeSettings
import com.example.qodex.model.IdeThemeId
import com.example.qodex.model.IssueSeverity
import com.example.qodex.model.LanguageRuntimeSpec
import com.example.qodex.model.ProjectInfo
import com.example.qodex.model.TerminalEntry
import com.example.qodex.model.TerminalEntryType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

data class NotificationBanner(
    val message: String,
    val isError: Boolean = false
)

data class WebPreviewPayload(
    val title: String,
    val htmlContent: String,
    val baseUrl: String
)

data class ScrollToLineRequest(
    val filePath: String,
    val line: Int,
    val nonce: Long
)

data class QodexUiState(
    val isLoading: Boolean = true,
    val projects: List<ProjectInfo> = emptyList(),
    val activeProject: ProjectInfo? = null,
    val fileTree: List<FileNode> = emptyList(),
    val openTabs: List<EditorTab> = emptyList(),
    val activeTabIndex: Int = -1,
    val diagnostics: List<DiagnosticIssue> = emptyList(),
    val isScanningDiagnostics: Boolean = false,
    val scanProgressScanned: Int = 0,
    val scanProgressTotal: Int = 0,
    val terminalEntries: List<TerminalEntry> = emptyList(),
    val isTerminalVisible: Boolean = true,
    val completions: List<CompletionSuggestion> = emptyList(),
    val showFindReplaceBar: Boolean = false,
    val findQuery: String = "",
    val replaceQuery: String = "",
    val showProjectSearchModal: Boolean = false,
    val projectSearchQuery: String = "",
    val projectSearchResults: List<ProjectSearchMatch> = emptyList(),
    val showDeveloperProfilesModal: Boolean = false,
    val webPreviewPayload: WebPreviewPayload? = null,
    val webConsoleLogs: List<String> = emptyList(),
    val debuggerState: DebuggerState = DebuggerState(),
    val languages: List<LanguageRuntimeSpec> = RuntimeEngineRegistry.catalog,
    val languageProbes: Map<String, RuntimeAvailabilityProbe> = emptyMap(),
    val isExecuting: Boolean = false,
    val isPremium: Boolean = false,
    val activePlanId: String? = null,
    val activeTierId: String? = null,
    val hasProAccess: Boolean = false,
    val scrollToLineRequest: ScrollToLineRequest? = null,
    val notification: NotificationBanner? = null
) {
    val activeTab: EditorTab?
        get() = openTabs.getOrNull(activeTabIndex)
    val hasUnsavedChanges: Boolean
        get() = openTabs.any { it.isDirty }
}

class QodexViewModel(application: Application) : AndroidViewModel(application) {

    private val settingsRepo = SettingsRepository(application)
    private val fileRepo = ProjectFileRepository(application)
    private val zipManager = ZipProjectManager(application, fileRepo)
    private val executionCoordinator = ExecutionCoordinator(application)
    private val billingManager = PremiumBillingManager(application)
    private val adMobManager = AdMobManager(application)
    private val googleAuthManager = GoogleAuthManager(application)

    val settings: StateFlow<IdeSettings> = settingsRepo.settingsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = IdeSettings()
    )

    val billingState: StateFlow<BillingUiState> = billingManager.state
    val adsState: StateFlow<AdsUiState> = adMobManager.state
    val googleAuthState: StateFlow<GoogleAuthState> = googleAuthManager.state

    private val _intelligenceState = MutableStateFlow(IntelligenceChatUiState())
    val intelligenceState: StateFlow<IntelligenceChatUiState> = _intelligenceState.asStateFlow()

    private val _uiState = MutableStateFlow(QodexUiState())
    val uiState: StateFlow<QodexUiState> = _uiState.asStateFlow()

    private val autoSaveJobs = mutableMapOf<String, Job>()
    private val runtimeDiagnosticsByFile = mutableMapOf<String, List<DiagnosticIssue>>()
    private var diagnosticsJob: Job? = null
    private var notificationJob: Job? = null
    private var executionJob: Job? = null
    private var scrollNonceCounter: Long = 0L
    @Volatile
    private var userStoppedRunId: Job? = null
    @Volatile
    private var workspaceLoadEpoch: Long = 0L
    @Volatile
    private var explicitProjectSelected: Boolean = false

    init {
        viewModelScope.launch(Dispatchers.IO) {
            val app = getApplication<Application>()
            DiagnosticLibrary.ensureLoaded(app)
            HtmlEntityCatalog.ensureLoaded(app)
            CssPropertyCatalog.ensureLoaded(app)
        }
        observeMonetization()
        bootstrapWorkspace()
        refreshLanguageProbes()
    }

    private fun observeMonetization() {
        viewModelScope.launch {
            settingsRepo.premiumEntitlementFlow.collect { entitlement ->
                val resolvedTier = EntitlementResolver.resolveActiveTier(entitlement.activePlanId)?.id
                val adFree = entitlement.isPremium || resolvedTier != null
                adMobManager.setPremium(adFree)
                _uiState.update {
                    it.copy(
                        isPremium = adFree,
                        activePlanId = entitlement.activePlanId,
                        activeTierId = resolvedTier
                    )
                }
            }
        }

        viewModelScope.launch {
            billingManager.state.collect { bState ->
                // Pro Intelligence access requires verified Play Billing entitlement ONLY (never local flags).
                val verifiedPro = bState.hasVerifiedEntitlement && bState.hasProAccess
                _uiState.update { it.copy(hasProAccess = verifiedPro) }
                _intelligenceState.update { chat ->
                    val nextAccess = when {
                        !verifiedPro -> IntelligenceAccessState.LOCKED_REQUIRES_PRO
                        // Remote API endpoints for Claude Haiku 5.5 / GPT-6 Luna are not configured yet.
                        else -> IntelligenceAccessState.UNCONFIGURED_ENDPOINT
                    }
                    chat.copy(accessState = nextAccess)
                }
                if (bState.hasVerifiedEntitlement) {
                    settingsRepo.setPremiumEntitlement(
                        isPremium = bState.isPremiumActive,
                        activePlanId = bState.activePlanId
                    )
                }
            }
        }

        viewModelScope.launch {
            billingManager.events.collect { event ->
                val isRo = settings.value.appLanguage == AppLanguage.RO
                when (event) {
                    is BillingEvent.PurchaseSuccess -> showNotification(
                        if (isRo) "Mulțumim! QODEX Premium este activ."
                        else "Thank you! QODEX Premium is now active."
                    )

                    BillingEvent.PurchasePending -> showNotification(
                        if (isRo) "Plata este în așteptare. Beneficiile se activează după confirmare."
                        else "Payment is pending. Benefits unlock once confirmed."
                    )

                    BillingEvent.PurchaseCancelled -> Unit

                    BillingEvent.AlreadyOwned -> showNotification(
                        if (isRo) "Deții deja acest plan. Se sincronizează drepturile..."
                        else "You already own this plan. Syncing entitlements..."
                    )

                    is BillingEvent.RestoreCompleted -> showNotification(
                        if (event.foundActive) {
                            if (isRo) "Achizițiile au fost restaurate. Premium este activ."
                            else "Purchases restored. Premium is active."
                        } else {
                            if (isRo) "Nu au fost găsite achiziții Premium active pe acest cont."
                            else "No active Premium purchases found for this account."
                        }
                    )

                    is BillingEvent.Error -> showNotification(
                        if (isRo) event.messageRo else event.messageEn,
                        isError = true
                    )
                }
            }
        }
    }

    fun initializeMonetization(activity: Activity) {
        billingManager.startConnection()
        adMobManager.requestConsentAndInitialize(activity)
    }

    fun purchasePlan(activity: Activity, planId: String) {
        billingManager.launchPurchase(activity, planId)
    }

    fun restorePurchases() {
        billingManager.restorePurchases()
    }

    fun showAdPrivacyOptions(activity: Activity) {
        adMobManager.showPrivacyOptionsForm(activity)
    }

    fun attemptSilentGoogleSignIn(activity: Activity) {
        googleAuthManager.attemptAutoSignIn(activity, viewModelScope)
    }

    fun signInWithGoogle(activity: Activity) {
        googleAuthManager.signInWithGoogle(activity, viewModelScope)
    }

    fun signOutGoogle() {
        googleAuthManager.signOut(viewModelScope)
    }

    // ViewModel-enforced Pro gating for QODEX Intelligence chat (UI disabled state is NOT relied on alone).
    fun selectIntelligenceModel(model: IntelligenceModelOption) {
        if (!isIntelligenceReady()) {
            recordIntelligenceRejection()
            return
        }
        _intelligenceState.update {
            it.copy(selectedModel = model, lastRejectionMessageRo = null, lastRejectionMessageEn = null)
        }
    }

    fun updateIntelligenceDraft(text: String) {
        if (!isIntelligenceReady()) return
        _intelligenceState.update {
            it.copy(draftInput = text, lastRejectionMessageRo = null, lastRejectionMessageEn = null)
        }
    }

    fun sendIntelligenceMessage() {
        if (!isIntelligenceReady()) {
            recordIntelligenceRejection()
            return
        }
        // Remote API endpoints are not configured yet; never emit fake AI replies.
        recordIntelligenceRejection()
    }

    fun triggerIntelligenceAction(actionId: String) {
        if (!isIntelligenceReady()) {
            recordIntelligenceRejection()
            return
        }
        recordIntelligenceRejection()
    }

    private fun isIntelligenceReady(): Boolean {
        val verifiedPro = billingManager.state.value.let { it.hasVerifiedEntitlement && it.hasProAccess }
        return verifiedPro && _intelligenceState.value.accessState == IntelligenceAccessState.READY
    }

    private fun recordIntelligenceRejection() {
        val verifiedPro = billingManager.state.value.let { it.hasVerifiedEntitlement && it.hasProAccess }
        val msgRo = if (!verifiedPro) {
            "Acțiune blocată: QODEX Intelligence necesită planul QODEX Pro confirmat prin Google Play Billing."
        } else {
            "Acțiune indisponibilă: endpoint-urile API pentru modelele remote nu sunt configurate."
        }
        val msgEn = if (!verifiedPro) {
            "Action blocked: QODEX Intelligence requires QODEX Pro confirmed via Google Play Billing."
        } else {
            "Action unavailable: remote model API endpoints are not configured."
        }
        _intelligenceState.update {
            it.copy(lastRejectionMessageRo = msgRo, lastRejectionMessageEn = msgEn)
        }
    }

    fun refreshLanguageProbes() {
        val probed = RuntimeEngineRegistry.probeCatalog(getApplication())
        _uiState.update {
            it.copy(
                languages = probed.map { pair -> pair.first },
                languageProbes = probed.associate { pair -> pair.first.id to pair.second }
            )
        }
    }

    private fun bootstrapWorkspace() {
        val initialEpoch = workspaceLoadEpoch
        viewModelScope.launch {
            val initialSettings = settingsRepo.settingsFlow.first()
            val defaultProject = fileRepo.ensureDemoProjectExists()
            val savedProjectId = settingsRepo.activeProjectIdFlow.first()
            val projects = fileRepo.listProjects()
            val active = projects.firstOrNull { it.id == savedProjectId } ?: defaultProject

            if (explicitProjectSelected || workspaceLoadEpoch != initialEpoch) {
                _uiState.update { state ->
                    val mergedProjects = (state.projects + projects).distinctBy { it.id }
                    state.copy(
                        isLoading = state.activeProject == null,
                        projects = mergedProjects
                    )
                }
                return@launch
            }

            _uiState.update {
                it.copy(
                    isLoading = false,
                    projects = projects,
                    activeProject = active,
                    isTerminalVisible = initialSettings.terminalVisibleByDefault,
                    terminalEntries = listOf(
                        TerminalEntry(
                            text = "QODEX Local Shell v1.0 • ${active.name}",
                            type = TerminalEntryType.INFO
                        ),
                        TerminalEntry(
                            text = "Type 'help' for built-in offline commands.",
                            type = TerminalEntryType.OUTPUT
                        )
                    )
                )
            }
            loadProjectWorkspace(active, openDefaultDemoTabs = true, expectedEpoch = initialEpoch)
        }
    }

    private suspend fun loadProjectWorkspace(
        project: ProjectInfo,
        openDefaultDemoTabs: Boolean,
        expectedEpoch: Long = workspaceLoadEpoch
    ) {
        if (expectedEpoch != workspaceLoadEpoch) return
        diagnosticsJob?.cancel()
        settingsRepo.setActiveProjectId(project.id)
        val tree = fileRepo.loadFileTree(project.rootPath)
        val tabs = mutableListOf<EditorTab>()

        if (openDefaultDemoTabs) {
            val preferredFiles = settingsRepo.settingsFlow.first().defaultOpenFiles
            val allFiles = fileRepo.getAllProjectFiles(project.rootPath)
            val rootFile = File(project.rootPath)
            val openedPaths = mutableSetOf<String>()

            preferredFiles.forEach { targetSpec ->
                val cleanSpec = targetSpec.trim().replace('\\', '/')
                if (cleanSpec.isEmpty()) return@forEach
                val found = allFiles.firstOrNull { f ->
                    val rel = f.relativeTo(rootFile).path.replace('\\', '/')
                    rel.equals(cleanSpec, ignoreCase = true) || f.name.equals(cleanSpec, ignoreCase = true)
                }
                if (found != null && openedPaths.add(found.absolutePath)) {
                    val content = fileRepo.readFile(found.absolutePath, project.rootPath).getOrDefault("")
                    val rel = found.relativeTo(rootFile).path.replace('\\', '/')
                    tabs.add(
                        EditorTab(
                            filePath = found.absolutePath,
                            relativePath = rel,
                            fileName = found.name,
                            content = content,
                            savedContent = content,
                            language = CodeLanguage.fromFileName(found.name)
                        )
                    )
                }
            }
            if (tabs.isEmpty() && allFiles.isNotEmpty()) {
                val first = allFiles.first()
                val content = fileRepo.readFile(first.absolutePath, project.rootPath).getOrDefault("")
                val rel = first.relativeTo(rootFile).path.replace('\\', '/')
                tabs.add(
                    EditorTab(
                        filePath = first.absolutePath,
                        relativePath = rel,
                        fileName = first.name,
                        content = content,
                        savedContent = content,
                        language = CodeLanguage.fromFileName(first.name)
                    )
                )
            }
        }

        if (expectedEpoch != workspaceLoadEpoch) return
        runtimeDiagnosticsByFile.clear()
        StaticCodeAnalyzer.clearCache()
        _uiState.update {
            it.copy(
                isLoading = false,
                activeProject = project,
                fileTree = tree,
                openTabs = tabs,
                activeTabIndex = if (tabs.isNotEmpty()) 0 else -1,
                diagnostics = emptyList()
            )
        }
        refreshDiagnostics()
        refreshCompletions()
    }

    fun selectProject(project: ProjectInfo) {
        explicitProjectSelected = true
        val epoch = ++workspaceLoadEpoch
        diagnosticsJob?.cancel()
        viewModelScope.launch {
            flushAllUnsavedTabs()
            if (epoch != workspaceLoadEpoch) return@launch
            loadProjectWorkspace(project, openDefaultDemoTabs = true, expectedEpoch = epoch)
            if (epoch != workspaceLoadEpoch) return@launch
            showNotification(
                if (settings.value.appLanguage == AppLanguage.RO) "Proiect deschis: ${project.name}"
                else "Opened project: ${project.name}"
            )
        }
    }

    fun createProject(name: String) {
        explicitProjectSelected = true
        val epoch = ++workspaceLoadEpoch
        diagnosticsJob?.cancel()
        viewModelScope.launch {
            fileRepo.createProject(name).onSuccess { created ->
                flushAllUnsavedTabs()
                if (epoch != workspaceLoadEpoch) return@onSuccess
                val updatedList = fileRepo.listProjects()
                _uiState.update { it.copy(projects = updatedList) }
                loadProjectWorkspace(created, openDefaultDemoTabs = true, expectedEpoch = epoch)
                if (epoch != workspaceLoadEpoch) return@onSuccess
                showNotification(
                    if (settings.value.appLanguage == AppLanguage.RO) "Proiect creat: ${created.name}"
                    else "Created project: ${created.name}"
                )
            }.onFailure { err ->
                showNotification(err.message ?: "Error", isError = true)
            }
        }
    }

    fun renameProject(project: ProjectInfo, newName: String) {
        viewModelScope.launch {
            flushAllUnsavedTabs()
            fileRepo.renameProject(project.rootPath, newName).onSuccess { renamed ->
                val updatedList = fileRepo.listProjects()
                val wasActive = _uiState.value.activeProject?.id == project.id
                _uiState.update { it.copy(projects = updatedList) }
                if (wasActive) {
                    loadProjectWorkspace(renamed, openDefaultDemoTabs = true, expectedEpoch = ++workspaceLoadEpoch)
                }
                showNotification(
                    if (settings.value.appLanguage == AppLanguage.RO) "Proiect redenumit: ${renamed.name}"
                    else "Renamed project: ${renamed.name}"
                )
            }.onFailure { err ->
                showNotification(err.message ?: "Rename failed", isError = true)
            }
        }
    }

    fun archiveProject(project: ProjectInfo, removeOriginal: Boolean = false) {
        viewModelScope.launch {
            flushAllUnsavedTabs()
            fileRepo.archiveProject(project.rootPath, removeOriginal).onSuccess { archiveFile ->
                showNotification(
                    if (settings.value.appLanguage == AppLanguage.RO) "Arhivă locală creată: ${archiveFile.name}"
                    else "Local archive created: ${archiveFile.name}"
                )
                if (removeOriginal) {
                    val updatedList = fileRepo.listProjects()
                    val fallback = updatedList.firstOrNull() ?: fileRepo.ensureDemoProjectExists()
                    _uiState.update { it.copy(projects = fileRepo.listProjects()) }
                    loadProjectWorkspace(fallback, openDefaultDemoTabs = true, expectedEpoch = ++workspaceLoadEpoch)
                }
            }.onFailure { err ->
                showNotification(err.message ?: "Archive failed", isError = true)
            }
        }
    }

    fun deleteProject(project: ProjectInfo) {
        viewModelScope.launch {
            diagnosticsJob?.cancel()
            fileRepo.deleteProject(project.rootPath).onSuccess {
                val updatedList = fileRepo.listProjects()
                val nextProject = updatedList.firstOrNull() ?: fileRepo.ensureDemoProjectExists()
                val finalList = fileRepo.listProjects()
                _uiState.update { it.copy(projects = finalList) }
                if (_uiState.value.activeProject?.id == project.id) {
                    loadProjectWorkspace(nextProject, openDefaultDemoTabs = true, expectedEpoch = ++workspaceLoadEpoch)
                }
                showNotification(
                    if (settings.value.appLanguage == AppLanguage.RO) "Proiect șters: ${project.name}"
                    else "Deleted project: ${project.name}"
                )
            }.onFailure { err ->
                showNotification(err.message ?: "Delete failed", isError = true)
            }
        }
    }

    fun openFileInTab(filePath: String, targetLine: Int? = null) {
        val currentTabs = _uiState.value.openTabs
        val existingIdx = currentTabs.indexOfFirst { it.filePath == filePath }
        if (existingIdx >= 0) {
            val previousTab = _uiState.value.activeTab
            if (previousTab != null && previousTab.filePath != filePath && previousTab.isDirty) {
                flushTabNow(previousTab.filePath, previousTab.content)
            }
            _uiState.update { state ->
                val updated = if (targetLine != null) {
                    state.openTabs.mapIndexed { i, t ->
                        if (i == existingIdx) {
                            val clampedLine = targetLine.coerceIn(1, lineCountOf(t.content))
                            val offset = lineStartOffset(t.content, clampedLine)
                            t.copy(cursorLine = clampedLine, cursorColumn = 1, selectionOffset = offset)
                        } else t
                    }
                } else state.openTabs
                val scrollReq = targetLine?.let {
                    val clamped = it.coerceIn(1, lineCountOf(updated[existingIdx].content))
                    ScrollToLineRequest(filePath, clamped, ++scrollNonceCounter)
                }
                state.copy(
                    openTabs = updated,
                    activeTabIndex = existingIdx,
                    scrollToLineRequest = scrollReq ?: state.scrollToLineRequest
                )
            }
            refreshCompletions()
            return
        }

        val previousTab = _uiState.value.activeTab
        if (previousTab != null && previousTab.isDirty) {
            flushTabNow(previousTab.filePath, previousTab.content)
        }

        viewModelScope.launch {
            val projectRoot = _uiState.value.activeProject?.rootPath ?: return@launch
            fileRepo.readFile(filePath, projectRoot).onSuccess { text ->
                val file = File(filePath)
                val rel = file.relativeTo(File(projectRoot)).path.replace('\\', '/')
                val clampedLine = (targetLine ?: 1).coerceIn(1, lineCountOf(text))
                val startOffset = if (targetLine != null) lineStartOffset(text, clampedLine) else 0
                val newTab = EditorTab(
                    filePath = filePath,
                    relativePath = rel,
                    fileName = file.name,
                    content = text,
                    savedContent = text,
                    language = CodeLanguage.fromFileName(file.name),
                    cursorLine = clampedLine,
                    cursorColumn = 1,
                    selectionOffset = startOffset
                )
                val scrollReq = targetLine?.let {
                    ScrollToLineRequest(filePath, clampedLine, ++scrollNonceCounter)
                }
                _uiState.update {
                    val nextList = it.openTabs + newTab
                    it.copy(
                        openTabs = nextList,
                        activeTabIndex = nextList.lastIndex,
                        scrollToLineRequest = scrollReq ?: it.scrollToLineRequest
                    )
                }
                refreshDiagnostics()
                refreshCompletions()
            }.onFailure { err ->
                showNotification(err.message ?: "Cannot open file", isError = true)
            }
        }
    }

    fun clearScrollToLineRequest(nonce: Long) {
        _uiState.update { state ->
            if (state.scrollToLineRequest?.nonce == nonce) state.copy(scrollToLineRequest = null) else state
        }
    }

    fun selectTab(index: Int) {
        val currentTabs = _uiState.value.openTabs
        if (index !in currentTabs.indices) return
        val previousTab = _uiState.value.activeTab
        val nextTab = currentTabs[index]
        if (previousTab != null && previousTab.filePath != nextTab.filePath && previousTab.isDirty) {
            flushTabNow(previousTab.filePath, previousTab.content)
        }
        _uiState.update { it.copy(activeTabIndex = index) }
        refreshCompletions()
    }

    fun closeTab(index: Int) {
        val tabs = _uiState.value.openTabs
        if (index !in tabs.indices) return
        val tabToClose = tabs[index]
        viewModelScope.launch {
            if (tabToClose.isDirty) {
                fileRepo.writeFile(tabToClose.filePath, tabToClose.content, _uiState.value.activeProject?.rootPath)
            }
            _uiState.update { state ->
                val remaining = state.openTabs.filterIndexed { i, _ -> i != index }
                val nextIndex = when {
                    remaining.isEmpty() -> -1
                    state.activeTabIndex > index -> state.activeTabIndex - 1
                    state.activeTabIndex == index -> index.coerceAtMost(remaining.lastIndex)
                    else -> state.activeTabIndex
                }
                state.copy(openTabs = remaining, activeTabIndex = nextIndex)
            }
            refreshCompletions()
        }
    }

    fun onEditorContentChanged(newContent: String, selectionOffset: Int) {
        val idx = _uiState.value.activeTabIndex
        val tab = _uiState.value.activeTab ?: return
        val (line, col) = computeLineCol(newContent, selectionOffset)

        val contentChanged = newContent != tab.content
        val updatedTab = if (contentChanged) {
            val nextUndo = (tab.undoStack + tab.content).takeLast(30)
            tab.copy(
                content = newContent,
                cursorLine = line,
                cursorColumn = col,
                selectionOffset = selectionOffset,
                undoStack = nextUndo,
                redoStack = emptyList()
            )
        } else {
            tab.copy(
                cursorLine = line,
                cursorColumn = col,
                selectionOffset = selectionOffset
            )
        }

        _uiState.update { state ->
            state.copy(
                openTabs = state.openTabs.mapIndexed { i, t -> if (i == idx) updatedTab else t }
            )
        }

        if (contentChanged) {
            runtimeDiagnosticsByFile.remove(updatedTab.relativePath)
            refreshDiagnostics()
            if (settings.value.autoSaveEnabled) {
                scheduleAutoSave(updatedTab.filePath, newContent)
            }
        }
        refreshCompletions()
    }

    fun undo() {
        val idx = _uiState.value.activeTabIndex
        val tab = _uiState.value.activeTab ?: return
        val prev = tab.undoStack.lastOrNull() ?: return
        val updated = tab.copy(
            content = prev,
            undoStack = tab.undoStack.dropLast(1),
            redoStack = (tab.redoStack + tab.content).takeLast(30),
            selectionOffset = prev.length
        )
        _uiState.update { state ->
            state.copy(openTabs = state.openTabs.mapIndexed { i, t -> if (i == idx) updated else t })
        }
        runtimeDiagnosticsByFile.remove(updated.relativePath)
        if (settings.value.autoSaveEnabled) scheduleAutoSave(updated.filePath, prev)
        refreshDiagnostics()
    }

    fun redo() {
        val idx = _uiState.value.activeTabIndex
        val tab = _uiState.value.activeTab ?: return
        val next = tab.redoStack.lastOrNull() ?: return
        val updated = tab.copy(
            content = next,
            undoStack = (tab.undoStack + tab.content).takeLast(30),
            redoStack = tab.redoStack.dropLast(1),
            selectionOffset = next.length
        )
        _uiState.update { state ->
            state.copy(openTabs = state.openTabs.mapIndexed { i, t -> if (i == idx) updated else t })
        }
        runtimeDiagnosticsByFile.remove(updated.relativePath)
        if (settings.value.autoSaveEnabled) scheduleAutoSave(updated.filePath, next)
        refreshDiagnostics()
    }

    /**
     * Applies a deterministic Quick Fix safely:
     * - Rejects stale edits via SHA-256 content hash comparison (never overwrites concurrent edits).
     * - Preserves Undo history so the user can revert immediately.
     * - Never auto-executes modified code.
     */
    fun applyQuickFix(issue: DiagnosticIssue): Boolean {
        val fix = issue.quickFix ?: return false
        val isRo = settings.value.appLanguage == AppLanguage.RO
        val projectRoot = _uiState.value.activeProject?.rootPath ?: return false
        val tabIdx = _uiState.value.openTabs.indexOfFirst { it.relativePath == issue.relativePath }

        if (tabIdx >= 0) {
            val tab = _uiState.value.openTabs[tabIdx]
            when (val res = QuickFixApplier.apply(tab.content, fix)) {
                is QuickFixApplier.ApplyResult.Applied -> {
                    val (line, col) = computeLineCol(res.newContent, res.cursorOffset)
                    val updatedTab = tab.copy(
                        content = res.newContent,
                        cursorLine = line,
                        cursorColumn = col,
                        selectionOffset = res.cursorOffset,
                        undoStack = (tab.undoStack + tab.content).takeLast(30),
                        redoStack = emptyList()
                    )
                    runtimeDiagnosticsByFile.remove(updatedTab.relativePath)
                    _uiState.update { state ->
                        state.copy(
                            openTabs = state.openTabs.mapIndexed { i, t -> if (i == tabIdx) updatedTab else t }
                        )
                    }
                    if (settings.value.autoSaveEnabled) {
                        scheduleAutoSave(updatedTab.filePath, res.newContent)
                    }
                    refreshDiagnostics()
                    showNotification(
                        if (isRo) "Reparare aplicată în ${tab.fileName}. Poți folosi Undo pentru revenire."
                        else "Quick fix applied to ${tab.fileName}. Use Undo to revert."
                    )
                    return true
                }
                is QuickFixApplier.ApplyResult.RejectedStaleContent -> {
                    showNotification(if (isRo) res.reasonRo else res.reasonEn, isError = true)
                    return false
                }
                is QuickFixApplier.ApplyResult.RejectedInvalidRange -> {
                    showNotification(if (isRo) res.reasonRo else res.reasonEn, isError = true)
                    return false
                }
            }
        }

        // File isn't open in a tab yet: read asynchronously, validate hash, open with Undo history holding original content.
        viewModelScope.launch {
            val file = File(projectRoot, issue.relativePath)
            val original = fileRepo.readFile(file.absolutePath, projectRoot).getOrNull() ?: return@launch
            when (val res = QuickFixApplier.apply(original, fix)) {
                is QuickFixApplier.ApplyResult.Applied -> {
                    val (line, col) = computeLineCol(res.newContent, res.cursorOffset)
                    val newTab = EditorTab(
                        filePath = file.absolutePath,
                        relativePath = issue.relativePath,
                        fileName = file.name,
                        content = res.newContent,
                        savedContent = original,
                        language = CodeLanguage.fromFileName(file.name),
                        cursorLine = line,
                        cursorColumn = col,
                        selectionOffset = res.cursorOffset,
                        undoStack = listOf(original)
                    )
                    runtimeDiagnosticsByFile.remove(issue.relativePath)
                    _uiState.update { state ->
                        val nextList = state.openTabs + newTab
                        state.copy(openTabs = nextList, activeTabIndex = nextList.lastIndex)
                    }
                    if (settings.value.autoSaveEnabled) {
                        scheduleAutoSave(newTab.filePath, res.newContent)
                    }
                    refreshDiagnostics()
                    showNotification(
                        if (isRo) "Reparare aplicată în ${file.name}. Poți folosi Undo pentru revenire."
                        else "Quick fix applied to ${file.name}. Use Undo to revert."
                    )
                }
                is QuickFixApplier.ApplyResult.RejectedStaleContent -> {
                    showNotification(if (isRo) res.reasonRo else res.reasonEn, isError = true)
                }
                is QuickFixApplier.ApplyResult.RejectedInvalidRange -> {
                    showNotification(if (isRo) res.reasonRo else res.reasonEn, isError = true)
                }
            }
        }
        return true
    }

    fun insertSnippetAtCursor(snippet: String, replaceWordPrefix: Boolean = false) {
        val tab = _uiState.value.activeTab ?: return
        val offset = tab.selectionOffset.coerceIn(0, tab.content.length)
        val prefixLen = if (replaceWordPrefix) {
            CodeCompletionEngine.extractPrefix(tab.content, offset).length
        } else 0
        val start = (offset - prefixLen).coerceAtLeast(0)
        val newText = tab.content.substring(0, start) + snippet + tab.content.substring(offset)
        val newOffset = start + snippet.length
        onEditorContentChanged(newText, newOffset)
    }

    fun formatActiveFile() {
        val tab = _uiState.value.activeTab ?: return
        if (!settings.value.codeFormatterEnabled) {
            showNotification(
                if (settings.value.appLanguage == AppLanguage.RO) "Code Formatter este dezactivat din Setări."
                else "Code Formatter is disabled in Settings."
            )
            return
        }
        CodeFormatter.format(tab.content, tab.language, settings.value.tabSize)
            .onSuccess { formatted ->
                onEditorContentChanged(formatted, formatted.length)
                saveActiveFileNow()
                showNotification(
                    if (settings.value.appLanguage == AppLanguage.RO) "Cod formatat: ${tab.fileName}"
                    else "Formatted: ${tab.fileName}"
                )
            }
            .onFailure { err ->
                showNotification(err.message ?: "Format error", isError = true)
            }
    }

    fun saveActiveFileNow() {
        val tab = _uiState.value.activeTab ?: return
        flushTabNow(tab.filePath, tab.content)
    }

    private fun flushTabNow(filePath: String, content: String) {
        autoSaveJobs.remove(filePath)?.cancel()
        viewModelScope.launch {
            saveFileAndMarkClean(filePath, content)
        }
    }

    private suspend fun saveFileAndMarkClean(filePath: String, content: String) {
        fileRepo.writeFile(filePath, content, _uiState.value.activeProject?.rootPath).onSuccess {
            _uiState.update { state ->
                state.copy(
                    openTabs = state.openTabs.map { t ->
                        if (t.filePath == filePath && t.content == content) {
                            t.copy(savedContent = content)
                        } else t
                    }
                )
            }
        }
    }

    private fun scheduleAutoSave(filePath: String, content: String) {
        autoSaveJobs.remove(filePath)?.cancel()
        val job = viewModelScope.launch {
            delay(500L)
            saveFileAndMarkClean(filePath, content)
            autoSaveJobs.remove(filePath)
        }
        autoSaveJobs[filePath] = job
    }

    private suspend fun flushAllUnsavedTabs() {
        autoSaveJobs.values.forEach { it.cancel() }
        autoSaveJobs.clear()
        _uiState.value.openTabs.filter { it.isDirty }.forEach { tab ->
            fileRepo.writeFile(tab.filePath, tab.content, _uiState.value.activeProject?.rootPath)
        }
    }

    fun toggleBreakpoint(line: Int) {
        val idx = _uiState.value.activeTabIndex
        val tab = _uiState.value.activeTab ?: return
        val nextSet = if (line in tab.breakpoints) tab.breakpoints - line else tab.breakpoints + line
        _uiState.update { state ->
            state.copy(
                openTabs = state.openTabs.mapIndexed { i, t ->
                    if (i == idx) t.copy(breakpoints = nextSet) else t
                }
            )
        }
    }

    fun createFileOrFolder(parentDirPath: String, name: String, isDirectory: Boolean) {
        val project = _uiState.value.activeProject ?: return
        viewModelScope.launch {
            fileRepo.createEntry(parentDirPath, name, isDirectory).onSuccess { created ->
                val updatedTree = fileRepo.loadFileTree(project.rootPath)
                _uiState.update { it.copy(fileTree = updatedTree) }
                if (!isDirectory) {
                    openFileInTab(created.absolutePath)
                }
                refreshDiagnostics()
            }.onFailure { err ->
                showNotification(err.message ?: "Error", isError = true)
            }
        }
    }

    fun renameEntry(node: FileNode, newName: String) {
        val project = _uiState.value.activeProject ?: return
        viewModelScope.launch {
            fileRepo.renameEntry(node.absolutePath, newName, project.rootPath).onSuccess { renamed ->
                val updatedTree = fileRepo.loadFileTree(project.rootPath)
                val newRel = renamed.relativeTo(File(project.rootPath)).path.replace('\\', '/')
                _uiState.update { state ->
                    state.copy(
                        fileTree = updatedTree,
                        openTabs = state.openTabs.map { tab ->
                            if (tab.filePath == node.absolutePath) {
                                tab.copy(
                                    filePath = renamed.absolutePath,
                                    relativePath = newRel,
                                    fileName = renamed.name,
                                    language = CodeLanguage.fromFileName(renamed.name)
                                )
                            } else tab
                        }
                    )
                }
                refreshDiagnostics()
            }.onFailure { err ->
                showNotification(err.message ?: "Rename failed", isError = true)
            }
        }
    }

    fun moveEntry(node: FileNode, targetDirPath: String) {
        val project = _uiState.value.activeProject ?: return
        viewModelScope.launch {
            fileRepo.moveEntry(node.absolutePath, targetDirPath, project.rootPath).onSuccess { moved ->
                val updatedTree = fileRepo.loadFileTree(project.rootPath)
                val newRel = moved.relativeTo(File(project.rootPath)).path.replace('\\', '/')
                _uiState.update { state ->
                    state.copy(
                        fileTree = updatedTree,
                        openTabs = state.openTabs.map { tab ->
                            if (tab.filePath == node.absolutePath) {
                                tab.copy(
                                    filePath = moved.canonicalPath,
                                    relativePath = newRel,
                                    fileName = moved.name
                                )
                            } else tab
                        }
                    )
                }
                showNotification(
                    if (settings.value.appLanguage == AppLanguage.RO) "Mutat în: $newRel"
                    else "Moved to: $newRel"
                )
                refreshDiagnostics()
            }.onFailure { err ->
                showNotification(err.message ?: "Move failed", isError = true)
            }
        }
    }

    fun deleteEntry(node: FileNode) {
        val project = _uiState.value.activeProject ?: return
        viewModelScope.launch {
            fileRepo.deleteEntry(node.absolutePath, project.rootPath).onSuccess {
                val updatedTree = fileRepo.loadFileTree(project.rootPath)
                _uiState.update { state ->
                    val remainingTabs = state.openTabs.filterNot {
                        it.filePath == node.absolutePath || it.filePath.startsWith(node.absolutePath + File.separator)
                    }
                    state.copy(
                        fileTree = updatedTree,
                        openTabs = remainingTabs,
                        activeTabIndex = if (remainingTabs.isEmpty()) -1 else state.activeTabIndex.coerceIn(0, remainingTabs.lastIndex)
                    )
                }
                refreshDiagnostics()
            }.onFailure { err ->
                showNotification(err.message ?: "Delete failed", isError = true)
            }
        }
    }

    fun toggleFindReplaceBar(show: Boolean? = null) {
        _uiState.update { it.copy(showFindReplaceBar = show ?: !it.showFindReplaceBar) }
    }

    fun updateFindQuery(query: String) {
        _uiState.update { it.copy(findQuery = query) }
    }

    fun updateReplaceQuery(query: String) {
        _uiState.update { it.copy(replaceQuery = query) }
    }

    fun replaceNextInFile() {
        val tab = _uiState.value.activeTab ?: return
        val query = _uiState.value.findQuery
        if (query.isEmpty()) return
        val idx = tab.content.indexOf(query, ignoreCase = false)
        if (idx >= 0) {
            val replaced = tab.content.replaceFirst(query, _uiState.value.replaceQuery)
            onEditorContentChanged(replaced, idx + _uiState.value.replaceQuery.length)
        } else {
            showNotification(
                if (settings.value.appLanguage == AppLanguage.RO) "Textul nu a fost găsit."
                else "Match not found."
            )
        }
    }

    fun replaceAllInFile() {
        val tab = _uiState.value.activeTab ?: return
        val query = _uiState.value.findQuery
        if (query.isEmpty()) return
        val count = tab.content.windowed(query.length).count { it == query }
        if (count > 0) {
            val replaced = tab.content.replace(query, _uiState.value.replaceQuery)
            onEditorContentChanged(replaced, tab.selectionOffset.coerceAtMost(replaced.length))
            showNotification(
                if (settings.value.appLanguage == AppLanguage.RO) "$count apariții înlocuite."
                else "Replaced $count occurrences."
            )
        }
    }

    fun setProjectSearchModalVisible(visible: Boolean) {
        _uiState.update { it.copy(showProjectSearchModal = visible) }
    }

    fun searchInProject(query: String) {
        _uiState.update { it.copy(projectSearchQuery = query) }
        val projectRoot = _uiState.value.activeProject?.rootPath ?: return
        viewModelScope.launch {
            val matches = fileRepo.searchInProject(projectRoot, query)
            _uiState.update { it.copy(projectSearchResults = matches) }
        }
    }

    fun runActiveFile(cliArgs: List<String> = emptyList()) {
        val tab = _uiState.value.activeTab
        if (tab == null) {
            showNotification(
                if (settings.value.appLanguage == AppLanguage.RO) "Deschide un fișier înainte de Run."
                else "Open a file before running.",
                isError = true
            )
            return
        }
        autoSaveJobs.remove(tab.filePath)?.cancel()
        val previousJob = executionJob
        previousJob?.cancel()

        val projectId = _uiState.value.activeProject?.id ?: "default"
        val projectRootPath = _uiState.value.activeProject?.rootPath.orEmpty()
        val isRo = settings.value.appLanguage == AppLanguage.RO
        val request = ExecutionRequest(
            projectId = projectId,
            fileName = tab.fileName,
            relativePath = tab.relativePath,
            absolutePath = tab.filePath,
            sourceCode = tab.content,
            language = tab.language,
            cliArgs = cliArgs,
            settings = settings.value,
            projectRootPath = projectRootPath
        )

        var launchedJob: Job? = null
        launchedJob = viewModelScope.launch {
            _uiState.update { it.copy(isExecuting = true) }
            try {
                // Ensure the latest edits are written to disk before starting execution.
                saveFileAndMarkClean(tab.filePath, tab.content)
                when (val result = executionCoordinator.execute(request)) {
                    is RuntimeExecutionResult.OpenWebPreview -> {
                        openWebPreview(entryFilePath = result.entryFilePath)
                        appendTerminalEntries(
                            TerminalEntry(text = "preview ${tab.relativePath}", type = TerminalEntryType.COMMAND),
                            TerminalEntry(
                                text = if (isRo)
                                    "Previzualizare grafică HTML/CSS/JS deschisă în panoul WebView izolat."
                                else
                                    "Opened HTML/CSS/JS graphical preview in isolated WebView modal.",
                                type = TerminalEntryType.INFO
                            ),
                            TerminalEntry(text = "exit code 0", type = TerminalEntryType.EXIT_CODE, exitCode = 0)
                        )
                    }
                    is RuntimeExecutionResult.Executed -> {
                        _uiState.update { it.copy(isTerminalVisible = true) }
                        val newEntries = mutableListOf<TerminalEntry>()
                        newEntries.add(TerminalEntry(text = result.commandText, type = TerminalEntryType.COMMAND))
                        result.compileResult?.let { comp ->
                            newEntries.add(
                                TerminalEntry(
                                    text = if (isRo) "Compilare (${comp.durationMs} ms): ${comp.commandText}"
                                    else "Compile (${comp.durationMs} ms): ${comp.commandText}",
                                    type = TerminalEntryType.INFO
                                )
                            )
                            comp.warnings.forEach { warn ->
                                newEntries.add(TerminalEntry(text = warn, type = TerminalEntryType.INFO))
                            }
                        }
                        if (result.stdout.isNotBlank()) {
                            newEntries.add(TerminalEntry(text = result.stdout, type = TerminalEntryType.OUTPUT))
                        }
                        if (result.stderr.isNotBlank()) {
                            newEntries.add(TerminalEntry(text = result.stderr, type = TerminalEntryType.ERROR))
                        }
                        if (result.stdout.isBlank() && result.stderr.isBlank() && result.exitCode == 0) {
                            newEntries.add(
                                TerminalEntry(
                                    text = if (isRo) "(executat fără output în ${result.durationMs} ms)"
                                    else "(executed with empty output in ${result.durationMs} ms)",
                                    type = TerminalEntryType.INFO
                                )
                            )
                        }
                        newEntries.add(
                            TerminalEntry(
                                text = "exit code ${result.exitCode} (${result.durationMs} ms)",
                                type = TerminalEntryType.EXIT_CODE,
                                exitCode = result.exitCode
                            )
                        )
                        appendTerminalEntries(*newEntries.toTypedArray())
                        if (tab.language == CodeLanguage.JAVASCRIPT) {
                            val captured = if (result.stderr.isNotBlank()) {
                                JavaScriptRuntimeDiagnosticParser.parseRuntimeStderr(
                                    fileName = tab.fileName,
                                    relativePath = tab.relativePath,
                                    stderr = result.stderr,
                                    wrapperLineOffset = 2
                                )
                            } else emptyList()
                            if (captured.isNotEmpty()) {
                                runtimeDiagnosticsByFile[tab.relativePath] = captured
                            } else {
                                runtimeDiagnosticsByFile.remove(tab.relativePath)
                            }
                            refreshDiagnostics()
                        }
                    }
                    is RuntimeExecutionResult.NativeSetupRequired -> {
                        _uiState.update { it.copy(isTerminalVisible = true) }
                        val summary = if (isRo) result.engineSummaryRo else result.engineSummaryEn
                        val steps = if (isRo) result.requiredStepsRo else result.requiredStepsEn
                        val stepsFormatted = steps.mapIndexed { idx, s -> "${idx + 1}. $s" }.joinToString("\n")
                        val headerLabel = if (isRo) "Pași necesari în Android Studio / NDK:" else "Required Android Studio / NDK steps:"
                        appendTerminalEntries(
                            TerminalEntry(text = result.commandText, type = TerminalEntryType.COMMAND),
                            TerminalEntry(
                                text = "$summary\n$headerLabel\n$stepsFormatted",
                                type = TerminalEntryType.ERROR
                            ),
                            TerminalEntry(
                                text = "exit code ${result.exitCode}",
                                type = TerminalEntryType.EXIT_CODE,
                                exitCode = result.exitCode
                            )
                        )
                    }
                    is RuntimeExecutionResult.RuntimeUnavailable -> {
                        val msg = if (isRo) result.messageRo else result.messageEn
                        _uiState.update { it.copy(isTerminalVisible = true) }
                        appendTerminalEntries(
                            TerminalEntry(text = result.commandText, type = TerminalEntryType.COMMAND),
                            TerminalEntry(
                                text = msg,
                                type = if (result.exitCode == 0) TerminalEntryType.INFO else TerminalEntryType.ERROR
                            ),
                            TerminalEntry(
                                text = "exit code ${result.exitCode}",
                                type = TerminalEntryType.EXIT_CODE,
                                exitCode = result.exitCode
                            )
                        )
                    }
                    is RuntimeExecutionResult.Cancelled -> {
                        appendCancelledEntry(tab.relativePath, result.languageName, isRo)
                    }
                }
            } catch (ce: CancellationException) {
                if (userStoppedRunId === launchedJob) {
                    userStoppedRunId = null
                    appendCancelledEntry(tab.relativePath, tab.language.displayName, isRo)
                }
                throw ce
            } finally {
                if (executionJob === launchedJob) {
                    executionJob = null
                    _uiState.update { it.copy(isExecuting = false) }
                }
            }
        }
        executionJob = launchedJob
    }

    private fun appendCancelledEntry(relativePath: String, languageName: String, isRo: Boolean) {
        _uiState.update { it.copy(isTerminalVisible = true) }
        appendTerminalEntries(
            TerminalEntry(text = "run $relativePath", type = TerminalEntryType.COMMAND),
            TerminalEntry(
                text = if (isRo) "Execuție oprită de utilizator ($languageName)."
                else "Execution stopped by user ($languageName).",
                type = TerminalEntryType.INFO
            ),
            TerminalEntry(text = "exit code 130", type = TerminalEntryType.EXIT_CODE, exitCode = 130)
        )
    }

    fun stopExecution() {
        val jobToStop = executionJob
        userStoppedRunId = jobToStop
        executionCoordinator.stopActiveExecution()
        jobToStop?.cancel()
        executionJob = null
        _uiState.update { it.copy(isExecuting = false) }
    }

    fun prepareDebugSession() {
        val tab = _uiState.value.activeTab
        val lang = settings.value.appLanguage
        val bpLine = tab?.breakpoints?.minOrNull() ?: tab?.cursorLine ?: 1
        _uiState.update {
            it.copy(
                debuggerState = DebuggerState(
                    isSessionPrepared = true,
                    statusLabelRo = "Interfață pregătită (fără runtime nativ conectat)",
                    statusLabelEn = "UI prepared (no native runtime attached)",
                    activeFile = tab?.relativePath ?: "—",
                    currentLine = bpLine,
                    variables = listOf(
                        DebugVariable("file", "String", tab?.fileName ?: "none"),
                        DebugVariable("language", "CodeLanguage", tab?.language?.displayName ?: "none"),
                        DebugVariable("sandboxIsolated", "Boolean", settings.value.sandboxIsolationEnabled.toString())
                    )
                )
            )
        }
        appendTerminalEntries(
            TerminalEntry(text = "debug --inspect ${tab?.relativePath ?: ""}", type = TerminalEntryType.COMMAND),
            TerminalEntry(
                text = if (lang == AppLanguage.RO)
                    "Debuggerul QODEX v1 este în modul pregătit: breakpoint-urile și inspecția de variabile sunt configurabile vizual, fără execuție pas-cu-pas nativă până la instalarea runtime-ului."
                else
                    "QODEX v1 debugger is in prepared mode: breakpoints and variable panels are ready, awaiting native runtime integration.",
                type = TerminalEntryType.INFO
            ),
            TerminalEntry(text = "exit code 0", type = TerminalEntryType.EXIT_CODE, exitCode = 0)
        )
    }

    fun triggerDebuggerStep(actionName: String) {
        val current = _uiState.value.debuggerState
        val activeTab = _uiState.value.activeTab
        val maxLine = activeTab?.let { lineCountOf(it.content) } ?: Int.MAX_VALUE
        val nextLine = ((current.currentLine ?: 1) + 1).coerceIn(1, maxLine.coerceAtLeast(1))
        _uiState.update {
            it.copy(
                debuggerState = current.copy(
                    isSessionPrepared = actionName != "Stop",
                    currentLine = if (actionName == "Stop") null else nextLine,
                    statusLabelRo = if (actionName == "Stop") "Oprit (mod pregătit v1)" else "$actionName (demonstrativ — necesită runtime)",
                    statusLabelEn = if (actionName == "Stop") "Stopped (v1 prepared mode)" else "$actionName (demonstrative — requires runtime)"
                )
            )
        }
    }

    fun openWebPreview(entryFilePath: String? = null) {
        val projectRoot = _uiState.value.activeProject?.rootPath ?: return
        val openTabsSnapshot = _uiState.value.openTabs
        val activeTabSnapshot = _uiState.value.activeTab

        viewModelScope.launch {
            val (title, bundledHtml) = withContext(Dispatchers.IO) {
                val allFiles = fileRepo.getAllProjectFiles(projectRoot)
                val targetHtmlFile = entryFilePath
                    ?.let { File(it) }
                    ?.takeIf { file ->
                        isPathWithinRoot(file, File(projectRoot)) &&
                            file.exists() &&
                            CodeLanguage.fromFileName(file.name) == CodeLanguage.HTML
                    }
                    ?: activeTabSnapshot
                        ?.takeIf { it.language == CodeLanguage.HTML }
                        ?.let { File(it.filePath) }
                    ?: allFiles.firstOrNull { CodeLanguage.fromFileName(it.name) == CodeLanguage.HTML }

                HtmlPreviewBundler.bundle(
                    projectRootPath = projectRoot,
                    entryHtmlFile = targetHtmlFile,
                    openTabs = openTabsSnapshot,
                    allProjectFiles = allFiles
                )
            }

            _uiState.update {
                it.copy(
                    webConsoleLogs = emptyList(),
                    webPreviewPayload = WebPreviewPayload(
                        title = title,
                        htmlContent = bundledHtml,
                        baseUrl = HtmlPreviewBundler.NEUTRAL_BASE_URL
                    )
                )
            }
        }
    }

    fun closeWebPreview() {
        _uiState.update { it.copy(webPreviewPayload = null) }
    }

    fun appendWebConsoleLog(message: String) {
        _uiState.update { state ->
            state.copy(webConsoleLogs = (state.webConsoleLogs + message).takeLast(40))
        }
    }

    fun toggleTerminalVisibility() {
        _uiState.update { it.copy(isTerminalVisible = !it.isTerminalVisible) }
    }

    fun clearTerminal() {
        _uiState.update { it.copy(terminalEntries = emptyList()) }
    }

    fun submitTerminalCommand(rawCommand: String) {
        val cmd = rawCommand.trim()
        if (cmd.isEmpty()) return

        if (cmd == "clear") {
            clearTerminal()
            return
        }

        val project = _uiState.value.activeProject
        val parts = cmd.split(Regex("\\s+"))
        val head = parts.first().lowercase()
        val entries = mutableListOf(TerminalEntry(text = cmd, type = TerminalEntryType.COMMAND))
        var exitCode = 0

        when (head) {
            "help" -> {
                entries.add(
                    TerminalEntry(
                        text = "Built-in offline commands: help, pwd, ls, cat <file>, status, toolchains, run [args], clear",
                        type = TerminalEntryType.INFO
                    )
                )
            }
            "toolchains" -> {
                refreshLanguageProbes()
                val report = RuntimeEngineRegistry.probeCatalog(getApplication()).joinToString("\n") { (spec, probe) ->
                    "${spec.name} [${probe.status.name}]: ${if (settings.value.appLanguage == AppLanguage.RO) probe.detailRo else probe.detailEn}"
                }
                entries.add(TerminalEntry(text = report, type = TerminalEntryType.INFO))
            }
            "pwd" -> {
                entries.add(
                    TerminalEntry(
                        text = project?.rootPath ?: "/qodex/workspace",
                        type = TerminalEntryType.OUTPUT
                    )
                )
            }
            "ls" -> {
                val arg = parts.getOrNull(1)
                viewModelScope.launch {
                    val (outputEntry, code) = withContext(Dispatchers.IO) {
                        if (project == null) {
                            TerminalEntry(text = "(empty)", type = TerminalEntryType.OUTPUT) to 0
                        } else {
                            val rootDir = File(project.rootPath)
                            val targetDir = if (arg.isNullOrBlank()) rootDir else File(rootDir, arg)
                            if (!isPathWithinRoot(targetDir, rootDir)) {
                                TerminalEntry(
                                    text = "ls: $arg: Access denied outside project root",
                                    type = TerminalEntryType.ERROR
                                ) to 1
                            } else if (!targetDir.exists() || !targetDir.isDirectory) {
                                TerminalEntry(
                                    text = "ls: $arg: No such directory",
                                    type = TerminalEntryType.ERROR
                                ) to 1
                            } else {
                                val files = fileRepo.getAllProjectFiles(targetDir.absolutePath)
                                val listText = if (files.isEmpty()) "(empty)" else files.joinToString("\n") {
                                    it.relativeTo(rootDir).path.replace('\\', '/')
                                }
                                TerminalEntry(text = listText, type = TerminalEntryType.OUTPUT) to 0
                            }
                        }
                    }
                    entries.add(outputEntry)
                    entries.add(TerminalEntry(text = "exit code $code", type = TerminalEntryType.EXIT_CODE, exitCode = code))
                    appendTerminalEntries(*entries.toTypedArray())
                }
                return
            }
            "cat" -> {
                val rel = parts.getOrNull(1)
                if (rel == null || project == null) {
                    entries.add(TerminalEntry(text = "Usage: cat <relative-path>", type = TerminalEntryType.ERROR))
                    exitCode = 1
                } else {
                    viewModelScope.launch {
                        val (outputEntry, code) = withContext(Dispatchers.IO) {
                            val rootDir = File(project.rootPath)
                            val file = File(rootDir, rel)
                            if (!isPathWithinRoot(file, rootDir)) {
                                TerminalEntry(
                                    text = "cat: $rel: Access denied outside project root",
                                    type = TerminalEntryType.ERROR
                                ) to 1
                            } else if (file.exists() && file.isFile) {
                                val content = runCatching { file.readText().take(2000) }.getOrDefault("")
                                TerminalEntry(text = content, type = TerminalEntryType.OUTPUT) to 0
                            } else {
                                TerminalEntry(
                                    text = "cat: $rel: No such file",
                                    type = TerminalEntryType.ERROR
                                ) to 1
                            }
                        }
                        entries.add(outputEntry)
                        entries.add(TerminalEntry(text = "exit code $code", type = TerminalEntryType.EXIT_CODE, exitCode = code))
                        appendTerminalEntries(*entries.toTypedArray())
                    }
                    return
                }
            }
            "status" -> {
                val errCount = _uiState.value.diagnostics.count { it.severity == IssueSeverity.ERROR }
                val warnCount = _uiState.value.diagnostics.count { it.severity == IssueSeverity.WARNING }
                entries.add(
                    TerminalEntry(
                        text = "Project: ${project?.name ?: "none"} | Open tabs: ${_uiState.value.openTabs.size} | Errors: $errCount | Warnings: $warnCount | Offline: true",
                        type = TerminalEntryType.INFO
                    )
                )
            }
            "run" -> {
                runActiveFile(parts.drop(1))
                return
            }
            else -> {
                entries.add(
                    TerminalEntry(
                        text = "qodex-sh: '$head' runtime is not installed in this build. Type 'toolchains' or 'help' for details.",
                        type = TerminalEntryType.ERROR
                    )
                )
                exitCode = 127
            }
        }

        entries.add(TerminalEntry(text = "exit code $exitCode", type = TerminalEntryType.EXIT_CODE, exitCode = exitCode))
        appendTerminalEntries(*entries.toTypedArray())
    }

    private fun appendTerminalEntries(vararg newEntries: TerminalEntry) {
        _uiState.update { state ->
            val maxItems = if (settings.value.saveTerminalHistory) 200 else 60
            state.copy(terminalEntries = (state.terminalEntries + newEntries).takeLast(maxItems))
        }
    }

    fun setDeveloperProfilesModalVisible(visible: Boolean) {
        _uiState.update { it.copy(showDeveloperProfilesModal = visible) }
    }

    fun exportProjectZip(destinationUri: Uri) {
        val project = _uiState.value.activeProject ?: return
        viewModelScope.launch {
            flushAllUnsavedTabs()
            zipManager.exportProjectAsZip(project.rootPath, destinationUri)
                .onSuccess { count ->
                    showNotification(
                        if (settings.value.appLanguage == AppLanguage.RO) "Arhivă ZIP exportată ($count fișiere)."
                        else "Exported ZIP archive ($count files)."
                    )
                }
                .onFailure { err ->
                    showNotification(err.message ?: "ZIP export failed", isError = true)
                }
        }
    }

    fun exportActiveFile(destinationUri: Uri) {
        val tab = _uiState.value.activeTab ?: return
        viewModelScope.launch {
            fileRepo.writeFile(tab.filePath, tab.content, _uiState.value.activeProject?.rootPath)
            zipManager.exportSingleFile(tab.filePath, destinationUri)
                .onSuccess {
                    showNotification(
                        if (settings.value.appLanguage == AppLanguage.RO) "Fișier exportat: ${tab.fileName}"
                        else "Exported file: ${tab.fileName}"
                    )
                }
                .onFailure { err ->
                    showNotification(err.message ?: "Export failed", isError = true)
                }
        }
    }

    fun importZipProject(sourceUri: Uri, projectName: String) {
        viewModelScope.launch {
            zipManager.importZipAsProject(sourceUri, projectName)
                .onSuccess { imported ->
                    val list = fileRepo.listProjects()
                    _uiState.update { it.copy(projects = list) }
                    loadProjectWorkspace(imported, openDefaultDemoTabs = true)
                    showNotification(
                        if (settings.value.appLanguage == AppLanguage.RO) "Proiect importat: ${imported.name}"
                        else "Imported project: ${imported.name}"
                    )
                }
                .onFailure { err ->
                    showNotification(err.message ?: "ZIP import failed", isError = true)
                }
        }
    }

    fun updateTheme(themeId: IdeThemeId): Boolean {
        if (themeId.isPremium && !_uiState.value.isPremium) {
            return false
        }
        viewModelScope.launch {
            settingsRepo.updateSettings { it.copy(themeId = themeId) }
        }
        return true
    }

    fun updateAppLanguage(language: AppLanguage) {
        viewModelScope.launch {
            settingsRepo.updateSettings { it.copy(appLanguage = language) }
        }
    }

    fun updateSettings(transform: (IdeSettings) -> IdeSettings) {
        viewModelScope.launch {
            settingsRepo.updateSettings(transform)
            refreshCompletions()
        }
    }

    fun resetSettingsToDefaults() {
        viewModelScope.launch {
            settingsRepo.resetToDefaults()
            showNotification(
                if (settings.value.appLanguage == AppLanguage.RO) "Setările au fost resetate la valorile implicite."
                else "Settings reset to defaults."
            )
            refreshCompletions()
        }
    }

    fun dismissNotification() {
        _uiState.update { it.copy(notification = null) }
    }

    private fun showNotification(message: String, isError: Boolean = false) {
        notificationJob?.cancel()
        _uiState.update { it.copy(notification = NotificationBanner(message, isError)) }
        notificationJob = viewModelScope.launch {
            delay(3500L)
            _uiState.update { it.copy(notification = null) }
        }
    }

    private fun refreshDiagnostics() {
        val project = _uiState.value.activeProject ?: return
        val openMap = _uiState.value.openTabs.associate { it.filePath to it.content }
        diagnosticsJob?.cancel()
        diagnosticsJob = viewModelScope.launch {
            delay(250L)
            DiagnosticLibrary.ensureLoaded(getApplication())
            val allFiles = withContext(Dispatchers.IO) { fileRepo.getAllProjectFiles(project.rootPath) }
            val total = allFiles.size
            val rootFile = File(project.rootPath)
            val collected = mutableListOf<DiagnosticIssue>()

            _uiState.update {
                it.copy(
                    isScanningDiagnostics = total > 0,
                    scanProgressScanned = 0,
                    scanProgressTotal = total
                )
            }

            val currentTabSize = settings.value.tabSize
            try {
                allFiles.forEachIndexed { idx, file ->
                    val fileIssues = withContext(Dispatchers.IO) {
                        runCatching {
                            val rel = file.relativeTo(rootFile).path.replace('\\', '/')
                            val lang = CodeLanguage.fromFileName(file.name)
                            val staticItems = if (file.length() > StaticCodeAnalyzer.MAX_ANALYZE_BYTES) {
                                val guide = DiagnosticLibrary.findByRuleId("file_too_large_for_scan")
                                listOf(
                                    DiagnosticIssue(
                                        severity = IssueSeverity.INFORMATION,
                                        fileName = file.name,
                                        relativePath = rel,
                                        line = null,
                                        language = lang,
                                        stage = DiagnosticStage.INFORMATIONAL,
                                        ruleId = "file_too_large_for_scan",
                                        guideId = "file_too_large_for_scan",
                                        coverageTag = DiagnosticCoverage.ACTIVE_DETECTOR.raw,
                                        titleRo = guide?.titleRo ?: "Fișier exclus (>512 KB)",
                                        titleEn = guide?.titleEn ?: "File skipped (>512 KB)",
                                        originalMessage = "QODEX.info.file-too-large (${file.length()} bytes)",
                                        messageRo = "Fișier exclus din scanarea rapidă (>512 KB).",
                                        messageEn = "File skipped from rapid static scan (>512 KB).",
                                        explanationRo = guide?.explanationRo,
                                        explanationEn = guide?.explanationEn
                                    )
                                )
                            } else {
                                val content = openMap[file.absolutePath]
                                    ?: openMap[runCatching { file.canonicalPath }.getOrNull()]
                                    ?: file.readText()
                                StaticCodeAnalyzer.analyze(file.name, rel, content, lang, tabSize = currentTabSize)
                            }
                            val runtimeItems = runtimeDiagnosticsByFile[rel].orEmpty()
                            staticItems + runtimeItems
                        }.getOrDefault(emptyList())
                    }
                    collected.addAll(fileIssues)
                    val scanned = idx + 1
                    // Publish partial results progressively so UI stays responsive on large projects
                    if (scanned == total || scanned % 8 == 0) {
                        _uiState.update {
                            it.copy(
                                diagnostics = collected.toList(),
                                isScanningDiagnostics = scanned < total,
                                scanProgressScanned = scanned,
                                scanProgressTotal = total
                            )
                        }
                    }
                }
                if (total == 0) {
                    _uiState.update {
                        it.copy(
                            diagnostics = emptyList(),
                            isScanningDiagnostics = false,
                            scanProgressScanned = 0,
                            scanProgressTotal = 0
                        )
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } finally {
                _uiState.update { it.copy(isScanningDiagnostics = false) }
            }
        }
    }

    private fun refreshCompletions() {
        val tab = _uiState.value.activeTab
        val currentSettings = settings.value
        if (tab == null || !currentSettings.codeCompletionEnabled) {
            _uiState.update { it.copy(completions = emptyList()) }
            return
        }
        val prefix = CodeCompletionEngine.extractPrefix(tab.content, tab.selectionOffset)
        val customItems = currentSettings.customCompletions
            .filter { prefix.isEmpty() || it.label.contains(prefix, ignoreCase = true) }
            .map { CompletionSuggestion(label = it.label, insertText = it.insertText, kind = "cmd") }

        val builtInItems = if (currentSettings.useBuiltInLanguageCompletions) {
            CodeCompletionEngine.suggest(tab.content, tab.selectionOffset, tab.language)
        } else emptyList()

        val merged = (customItems + builtInItems).distinctBy { it.label }.take(12)
        _uiState.update { it.copy(completions = merged) }
    }

    private fun isPathWithinRoot(candidate: File, rootDir: File): Boolean {
        val rootCanon = runCatching { rootDir.canonicalPath }.getOrNull() ?: return false
        val targetCanon = runCatching { candidate.canonicalPath }.getOrNull() ?: return false
        return targetCanon == rootCanon || targetCanon.startsWith(rootCanon + File.separator)
    }

    private fun computeLineCol(text: String, offset: Int): Pair<Int, Int> {
        val safe = offset.coerceIn(0, text.length)
        val prefix = text.substring(0, safe)
        val line = prefix.count { it == '\n' } + 1
        val lastNewline = prefix.lastIndexOf('\n')
        val col = if (lastNewline < 0) safe + 1 else safe - lastNewline
        return line to col
    }

    override fun onCleared() {
        googleAuthManager.release()
        billingManager.endConnection()
        super.onCleared()
    }
}

fun lineCountOf(text: String): Int = text.count { it == '\n' } + 1

fun lineStartOffset(text: String, targetLine: Int): Int {
    if (targetLine <= 1 || text.isEmpty()) return 0
    var currentLine = 1
    var index = 0
    while (index < text.length && currentLine < targetLine) {
        if (text[index] == '\n') currentLine++
        index++
    }
    return index.coerceIn(0, text.length)
}
