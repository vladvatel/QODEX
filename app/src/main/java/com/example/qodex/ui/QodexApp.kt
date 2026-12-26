package com.example.qodex.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.qodex.model.AppLanguage
import com.example.qodex.model.FileNode
import com.example.qodex.model.IssueSeverity
import com.example.qodex.ui.components.CodeEditorArea
import com.example.qodex.ui.components.EditorActionToolbar
import com.example.qodex.ui.components.IdeStatusBar
import com.example.qodex.ui.components.OpenFileTabStrip
import com.example.qodex.ui.components.ProjectExplorerDrawerContent
import com.example.qodex.ui.components.QodexTopBar
import com.example.qodex.ui.components.RetractableTerminalPanel
import com.example.qodex.ui.modals.DeveloperProfilesModal
import com.example.qodex.ui.modals.ProjectSearchModal
import com.example.qodex.ui.modals.WebPreviewModal
import com.example.qodex.ui.screens.ImportExportScreen
import com.example.qodex.ui.screens.LanguagesScreen
import com.example.qodex.ui.screens.PremiumScreen
import com.example.qodex.ui.screens.ProblemsAndDebuggerScreen
import com.example.qodex.ui.screens.QodexIntelligenceChatScreen
import com.example.qodex.ui.screens.SettingsScreen
import com.example.qodex.viewmodel.QodexViewModel
import com.example.ui.theme.LocalEditorPalette
import com.example.ui.theme.QodexTheme
import kotlinx.coroutines.launch
import java.io.File

object QodexRoutes {
    const val ROUTE_EDITOR = "editor"
    const val ROUTE_SETTINGS = "settings"
    const val ROUTE_LANGUAGES = "languages"
    const val ROUTE_PROBLEMS_BASE = "problems"
    const val ROUTE_PROBLEMS = "problems/{tab}"
    const val ROUTE_PREMIUM = "premium"
    const val ROUTE_PREMIUM_PATTERN = "premium?requiredPlanId={requiredPlanId}"
    const val ROUTE_INTELLIGENCE = "intelligence"
    const val ROUTE_IMPORT_EXPORT = "import_export"

    fun premiumRoute(requiredPlanId: String? = null): String =
        if (requiredPlanId.isNullOrBlank()) ROUTE_PREMIUM
        else "premium?requiredPlanId=$requiredPlanId"
}

@Composable
fun QodexApp(
    viewModel: QodexViewModel = viewModel()
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val billingState by viewModel.billingState.collectAsStateWithLifecycle()
    val adsState by viewModel.adsState.collectAsStateWithLifecycle()
    val googleAuthState by viewModel.googleAuthState.collectAsStateWithLifecycle()
    val intelligenceState by viewModel.intelligenceState.collectAsStateWithLifecycle()
    val navController = rememberNavController()
    val context = LocalContext.current
    val activity = remember(context) { context.findHostingActivity() }

    LaunchedEffect(activity) {
        if (activity != null) {
            viewModel.initializeMonetization(activity)
            viewModel.attemptSilentGoogleSignIn(activity)
        }
    }

    QodexTheme(
        themeId = settings.themeId,
        appLanguage = settings.appLanguage,
        colorOverrides = settings.colorOverrides,
        isPremium = uiState.isPremium
    ) {
        val palette = LocalEditorPalette.current

        Box(modifier = Modifier.fillMaxSize()) {
            NavHost(
                navController = navController,
                startDestination = QodexRoutes.ROUTE_EDITOR
            ) {
                composable(QodexRoutes.ROUTE_EDITOR) {
                    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
                    val scope = rememberCoroutineScope()

                    BackHandler(enabled = drawerState.isOpen) {
                        scope.launch { drawerState.close() }
                    }

                    ModalNavigationDrawer(
                        drawerState = drawerState,
                        gesturesEnabled = true,
                        drawerContent = {
                            ProjectExplorerDrawerContent(
                                projects = uiState.projects,
                                activeProject = uiState.activeProject,
                                fileTree = uiState.fileTree,
                                activeFilePath = uiState.activeTab?.filePath,
                                appLanguage = settings.appLanguage,
                                hasUnsavedChanges = uiState.hasUnsavedChanges,
                                isPremium = uiState.isPremium,
                                canRequestAds = adsState.canRequestAds,
                                onSelectProject = { project ->
                                    viewModel.selectProject(project)
                                    scope.launch { drawerState.close() }
                                },
                                onCreateProject = viewModel::createProject,
                                onRenameProject = viewModel::renameProject,
                                onArchiveProject = viewModel::archiveProject,
                                onDeleteProject = viewModel::deleteProject,
                                onOpenFile = { node -> viewModel.openFileInTab(node.absolutePath) },
                                onCreateEntry = viewModel::createFileOrFolder,
                                onRenameEntry = viewModel::renameEntry,
                                onMoveEntry = viewModel::moveEntry,
                                onDeleteEntry = viewModel::deleteEntry,
                                onOpenImportExport = { navController.navigate(QodexRoutes.ROUTE_IMPORT_EXPORT) },
                                onCloseDrawer = { scope.launch { drawerState.close() } }
                            )
                        }
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(palette.editorBackground)
                        ) {
                            val activeTab = uiState.activeTab
                            QodexTopBar(
                                projectName = uiState.activeProject?.name ?: "QODEX",
                                activeLanguageName = activeTab?.language?.displayName ?: "Text",
                                appLanguage = settings.appLanguage,
                                onOpenExplorer = { scope.launch { drawerState.open() } },
                                onOpenSearch = { viewModel.setProjectSearchModalVisible(true) },
                                onOpenSettings = { navController.navigate(QodexRoutes.ROUTE_SETTINGS) },
                                onOpenPremium = { navController.navigate(QodexRoutes.premiumRoute()) },
                                onOpenLanguages = { navController.navigate(QodexRoutes.ROUTE_LANGUAGES) },
                                onOpenProblemsAndDebug = { navController.navigate("${QodexRoutes.ROUTE_PROBLEMS_BASE}/0") },
                                onOpenImportExport = { navController.navigate(QodexRoutes.ROUTE_IMPORT_EXPORT) },
                                onOpenDeveloperProfiles = { viewModel.setDeveloperProfilesModalVisible(true) },
                                onToggleLanguage = {
                                    val next = if (settings.appLanguage == AppLanguage.RO) AppLanguage.EN else AppLanguage.RO
                                    viewModel.updateAppLanguage(next)
                                },
                                onOpenIntelligence = { navController.navigate(QodexRoutes.ROUTE_INTELLIGENCE) }
                            )

                            val errorCount = uiState.diagnostics.count { it.severity == IssueSeverity.ERROR }
                            val warningCount = uiState.diagnostics.count { it.severity == IssueSeverity.WARNING }

                            EditorActionToolbar(
                                settings = settings,
                                errorCount = errorCount,
                                warningCount = warningCount,
                                canUndo = activeTab?.undoStack?.isNotEmpty() == true,
                                canRedo = activeTab?.redoStack?.isNotEmpty() == true,
                                onRun = viewModel::runActiveFile,
                                onDebug = {
                                    viewModel.prepareDebugSession()
                                    navController.navigate("${QodexRoutes.ROUTE_PROBLEMS_BASE}/1")
                                },
                                onOpenWebPreview = { viewModel.openWebPreview() },
                                onFormat = viewModel::formatActiveFile,
                                onUndo = viewModel::undo,
                                onRedo = viewModel::redo,
                                onToggleFindReplace = { viewModel.toggleFindReplaceBar() },
                                onOpenProblems = { navController.navigate("${QodexRoutes.ROUTE_PROBLEMS_BASE}/0") },
                                onOpenExplorer = { scope.launch { drawerState.open() } }
                            )

                            OpenFileTabStrip(
                                tabs = uiState.openTabs,
                                activeIndex = uiState.activeTabIndex,
                                settings = settings,
                                onSelectTab = viewModel::selectTab,
                                onCloseTab = viewModel::closeTab
                            )

                            CodeEditorArea(
                                activeTab = activeTab,
                                settings = settings,
                                completions = uiState.completions,
                                showFindReplace = uiState.showFindReplaceBar,
                                findQuery = uiState.findQuery,
                                replaceQuery = uiState.replaceQuery,
                                onContentChanged = viewModel::onEditorContentChanged,
                                onToggleBreakpoint = viewModel::toggleBreakpoint,
                                onInsertCompletion = { suggestion ->
                                    viewModel.insertSnippetAtCursor(suggestion.insertText, replaceWordPrefix = true)
                                },
                                onInsertQuickKey = { snippet ->
                                    viewModel.insertSnippetAtCursor(snippet, replaceWordPrefix = false)
                                },
                                onFindQueryChange = viewModel::updateFindQuery,
                                onReplaceQueryChange = viewModel::updateReplaceQuery,
                                onReplaceNext = viewModel::replaceNextInFile,
                                onReplaceAll = viewModel::replaceAllInFile,
                                onCloseFindReplace = { viewModel.toggleFindReplaceBar(false) },
                                onOpenExplorer = { scope.launch { drawerState.open() } },
                                modifier = Modifier.weight(1f),
                                scrollToLineRequest = uiState.scrollToLineRequest,
                                onScrollRequestHandled = viewModel::clearScrollToLineRequest
                            )

                            RetractableTerminalPanel(
                                isVisible = uiState.isTerminalVisible,
                                projectName = uiState.activeProject?.name ?: "QODEX",
                                entries = uiState.terminalEntries,
                                settings = settings,
                                isExecuting = uiState.isExecuting,
                                onStopExecution = viewModel::stopExecution,
                                onToggleVisibility = viewModel::toggleTerminalVisibility,
                                onClear = viewModel::clearTerminal,
                                onSubmitCommand = viewModel::submitTerminalCommand
                            )

                            IdeStatusBar(
                                activeTab = activeTab,
                                settings = settings,
                                isTerminalVisible = uiState.isTerminalVisible,
                                onToggleTerminal = viewModel::toggleTerminalVisibility
                            )
                        }
                    }
                }

                composable(QodexRoutes.ROUTE_SETTINGS) {
                    val activeProjectFiles = remember(uiState.fileTree) {
                        flattenProjectFiles(uiState.fileTree)
                    }
                    SettingsScreen(
                        settings = settings,
                        activeProjectFiles = activeProjectFiles,
                        onBack = { navController.popBackStack() },
                        onUpdateSettings = viewModel::updateSettings,
                        onSelectTheme = { theme ->
                            if (!viewModel.updateTheme(theme)) {
                                navController.navigate(QodexRoutes.ROUTE_PREMIUM)
                            }
                        },
                        onSelectLanguage = viewModel::updateAppLanguage,
                        onOpenLanguages = { navController.navigate(QodexRoutes.ROUTE_LANGUAGES) },
                        onOpenPremium = { navController.navigate(QodexRoutes.ROUTE_PREMIUM) },
                        onOpenProfiles = { viewModel.setDeveloperProfilesModalVisible(true) },
                        onResetDefaults = viewModel::resetSettingsToDefaults,
                        isPremium = uiState.isPremium,
                        canRequestAds = adsState.canRequestAds,
                        isAdPrivacyOptionsRequired = adsState.isPrivacyOptionsRequired,
                        onOpenAdPrivacyOptions = {
                            if (activity != null) viewModel.showAdPrivacyOptions(activity)
                        },
                        googleAuthState = googleAuthState,
                        onGoogleSignIn = {
                            if (activity != null) viewModel.signInWithGoogle(activity)
                        },
                        onGoogleSignOut = viewModel::signOutGoogle,
                        onOpenIntelligence = { navController.navigate(QodexRoutes.ROUTE_INTELLIGENCE) }
                    )
                }

                composable(QodexRoutes.ROUTE_LANGUAGES) {
                    LanguagesScreen(
                        languages = uiState.languages,
                        probes = uiState.languageProbes,
                        appLanguage = settings.appLanguage,
                        isPremium = uiState.isPremium,
                        canRequestAds = adsState.canRequestAds,
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(
                    route = QodexRoutes.ROUTE_PROBLEMS,
                    arguments = listOf(navArgument("tab") { type = NavType.IntType })
                ) { backStackEntry ->
                    val initialTab = backStackEntry.arguments?.getInt("tab") ?: 0
                    ProblemsAndDebuggerScreen(
                        diagnostics = uiState.diagnostics,
                        openTabs = uiState.openTabs,
                        debuggerState = uiState.debuggerState,
                        appLanguage = settings.appLanguage,
                        initialTab = initialTab,
                        isScanning = uiState.isScanningDiagnostics,
                        scanProgressScanned = uiState.scanProgressScanned,
                        scanProgressTotal = uiState.scanProgressTotal,
                        isPremium = uiState.isPremium,
                        canRequestAds = adsState.canRequestAds,
                        onBack = { navController.popBackStack() },
                        onJumpToIssue = { relPath, line ->
                            val root = uiState.activeProject?.rootPath
                            if (root != null) {
                                viewModel.openFileInTab(File(root, relPath).absolutePath, line)
                            }
                            navController.popBackStack()
                        },
                        onApplyQuickFix = { issue -> viewModel.applyQuickFix(issue) },
                        onPrepareDebug = viewModel::prepareDebugSession,
                        onDebugAction = viewModel::triggerDebuggerStep,
                        onContinueDebug = { viewModel.triggerDebuggerStep("Continue") },
                        intelligenceState = intelligenceState,
                        onSelectIntelligenceModel = viewModel::selectIntelligenceModel,
                        onSelectIntelligenceAuto = {},
                        onUpdateIntelligenceDraft = viewModel::updateIntelligenceDraft,
                        onSendIntelligenceMessage = viewModel::sendIntelligenceMessage,
                        onOpenProUpgrade = {
                            navController.navigate(QodexRoutes.premiumRoute(requiredPlanId = "pro"))
                        }
                    )
                }

                composable(
                    route = QodexRoutes.ROUTE_PREMIUM_PATTERN,
                    arguments = listOf(
                        navArgument("requiredPlanId") {
                            type = NavType.StringType
                            nullable = true
                            defaultValue = null
                        }
                    )
                ) { backStackEntry ->
                    val requiredPlanId = backStackEntry.arguments?.getString("requiredPlanId")
                    PremiumScreen(
                        appLanguage = settings.appLanguage,
                        isPremium = uiState.isPremium,
                        activePlanId = uiState.activePlanId,
                        planPrices = billingState.planPrices,
                        availablePlanKeys = billingState.availablePlanKeys,
                        isBillingConfigured = billingState.areProductsConfigured,
                        isPurchaseInProgress = billingState.isPurchaseInProgress,
                        requiredPlanId = requiredPlanId,
                        onSelectPlan = { _ ->
                            // Working build: purchase buttons are intentionally inert until Play Billing is activated.
                        },
                        onRestorePurchases = viewModel::restorePurchases,
                        onManageSubscriptions = {
                            runCatching {
                                val intent = Intent(
                                    Intent.ACTION_VIEW,
                                    "https://play.google.com/store/account/subscriptions".toUri()
                                )
                                context.startActivity(intent)
                            }
                        },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(QodexRoutes.ROUTE_INTELLIGENCE) {
                    QodexIntelligenceChatScreen(
                        state = intelligenceState,
                        appLanguage = settings.appLanguage,
                        onBack = { navController.popBackStack() },
                        onSelectModel = viewModel::selectIntelligenceModel,
                        onDraftChange = viewModel::updateIntelligenceDraft,
                        onSendMessage = viewModel::sendIntelligenceMessage,
                        onTriggerPlannedAction = viewModel::triggerIntelligenceAction,
                        onOpenProUpgrade = {
                            navController.navigate(QodexRoutes.premiumRoute(requiredPlanId = "pro"))
                        }
                    )
                }

                composable(QodexRoutes.ROUTE_IMPORT_EXPORT) {
                    ImportExportScreen(
                        activeProject = uiState.activeProject,
                        activeTab = uiState.activeTab,
                        isPremium = uiState.isPremium,
                        canRequestAds = adsState.canRequestAds,
                        onBack = { navController.popBackStack() },
                        onExportZip = viewModel::exportProjectZip,
                        onExportSingleFile = viewModel::exportActiveFile,
                        onImportZip = viewModel::importZipProject
                    )
                }
            }

            // Notification Banner
            AnimatedVisibility(
                visible = uiState.notification != null,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 84.dp, start = 16.dp, end = 16.dp)
            ) {
                uiState.notification?.let { note ->
                    Surface(
                        color = if (note.isError) palette.errorColor else palette.panelSurface,
                        shape = RoundedCornerShape(12.dp),
                        shadowElevation = 6.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, if (note.isError) palette.errorColor else palette.accent, RoundedCornerShape(12.dp))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = note.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (note.isError) androidx.compose.ui.graphics.Color.White else palette.editorText,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = viewModel::dismissNotification) {
                                Icon(
                                    Icons.Default.Close,
                                    contentDescription = "Dismiss",
                                    tint = if (note.isError) androidx.compose.ui.graphics.Color.White else palette.editorText
                                )
                            }
                        }
                    }
                }
            }

            // Modal: Web Preview (HTML / CSS / JS)
            uiState.webPreviewPayload?.let { payload ->
                WebPreviewModal(
                    payload = payload,
                    consoleLogs = uiState.webConsoleLogs,
                    onConsoleLog = viewModel::appendWebConsoleLog,
                    onRefresh = { viewModel.openWebPreview() },
                    onDismiss = { viewModel.closeWebPreview() }
                )
            }

            // Modal: Project Search
            if (uiState.showProjectSearchModal) {
                ProjectSearchModal(
                    query = uiState.projectSearchQuery,
                    results = uiState.projectSearchResults,
                    onQueryChange = viewModel::searchInProject,
                    onSelectMatch = { match ->
                        viewModel.openFileInTab(match.absolutePath, match.lineNumber)
                    },
                    onDismiss = { viewModel.setProjectSearchModalVisible(false) }
                )
            }

            // Modal: Profilurile lui Vlad Vațel (fixed styling independent from editor theme)
            if (uiState.showDeveloperProfilesModal) {
                DeveloperProfilesModal(
                    onDismiss = { viewModel.setDeveloperProfilesModalVisible(false) }
                )
            }
        }
    }
}

private fun flattenProjectFiles(nodes: List<FileNode>): List<String> {
    val result = mutableListOf<String>()
    nodes.forEach { node ->
        if (node.isDirectory) {
            result.addAll(flattenProjectFiles(node.children))
        } else {
            result.add(node.relativePath)
        }
    }
    return result
}

private tailrec fun Context.findHostingActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findHostingActivity()
    else -> null
}
