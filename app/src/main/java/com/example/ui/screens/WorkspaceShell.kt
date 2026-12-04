package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.automirrored.filled.ListAlt
import androidx.compose.material.icons.automirrored.filled.ManageSearch
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FormatQuote
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Output
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Spellcheck
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.VpnKey
import com.example.domain.model.ExternalSearchTab
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.state.UiState
import com.example.ui.state.WorkspaceViewModel
import kotlinx.coroutines.launch

enum class WorkspaceModule(val labelAr: String, val icon: ImageVector) {
    OVERVIEW("نظرة عامة", Icons.Default.Dashboard),
    UNIVERSITY_GUIDE("دليل الباحث", Icons.Default.School),
    METHODOLOGY("الهوية المنهجية", Icons.Default.Badge),
    OUTLINE("الخطة العلمية", Icons.Default.AccountTree),
    EDITOR("محرر المتن", Icons.Default.Description),
    FOOTNOTES("الهوامش والمراجع", Icons.Default.FormatQuote),
    SOURCES("المصادر", Icons.Default.Book),
    EXTERNAL_SOURCES("المصادر الخارجية", Icons.Default.Public),
    RETRIEVAL("البحث العلمي", Icons.AutoMirrored.Filled.ManageSearch),
    TUNISIAN_LAW("القانون التونسي", Icons.Default.Gavel),
    ISLAMIC_RESEARCH("العلوم الإسلامية", Icons.AutoMirrored.Filled.MenuBook),
    COMPARATIVE_RESEARCH("البحث المقارن", Icons.AutoMirrored.Filled.CompareArrows),
    PREVIOUS_STUDIES("الدراسات السابقة", Icons.AutoMirrored.Filled.ListAlt),
    SUPERVISOR_NOTES("ملاحظات المشرف", Icons.Default.EditNote),
    LANGUAGE_REVIEW("المراجعة اللغوية", Icons.Default.Spellcheck),
    INTEGRITY("النزاهة العلمية", Icons.Default.VerifiedUser),
    EXPORT("الإخراج النهائي", Icons.Default.Output)
}

internal data class WorkspaceNavGroup(
    val id: String,
    val labelAr: String,
    val icon: ImageVector,
    val modules: List<WorkspaceModule>,
    val collapsible: Boolean = modules.size > 1
)

internal val WORKSPACE_NAV_GROUPS = listOf(
    WorkspaceNavGroup(
        id = "overview",
        labelAr = "نظرة عامة",
        icon = Icons.Default.Dashboard,
        modules = listOf(WorkspaceModule.OVERVIEW),
        collapsible = false
    ),
    WorkspaceNavGroup(
        id = "researcher_settings",
        labelAr = "إعدادات الباحث",
        icon = Icons.Default.School,
        modules = listOf(WorkspaceModule.UNIVERSITY_GUIDE, WorkspaceModule.METHODOLOGY)
    ),
    WorkspaceNavGroup(
        id = "plan_lit_review",
        labelAr = "الخطة والدراسات السابقة",
        icon = Icons.Default.AccountTree,
        modules = listOf(WorkspaceModule.OUTLINE, WorkspaceModule.PREVIOUS_STUDIES)
    ),
    WorkspaceNavGroup(
        id = "source_library",
        labelAr = "مكتبة المصادر",
        icon = Icons.Default.Book,
        modules = listOf(WorkspaceModule.SOURCES, WorkspaceModule.EXTERNAL_SOURCES)
    ),
    WorkspaceNavGroup(
        id = "specialized_engines",
        labelAr = "المحركات التخصصية",
        icon = Icons.AutoMirrored.Filled.ManageSearch,
        modules = listOf(
            WorkspaceModule.TUNISIAN_LAW,
            WorkspaceModule.ISLAMIC_RESEARCH,
            WorkspaceModule.COMPARATIVE_RESEARCH,
            WorkspaceModule.RETRIEVAL
        )
    ),
    WorkspaceNavGroup(
        id = "manuscript_footnotes",
        labelAr = "محرر المتن والهوامش",
        icon = Icons.Default.Description,
        modules = listOf(WorkspaceModule.EDITOR, WorkspaceModule.FOOTNOTES)
    ),
    WorkspaceNavGroup(
        id = "review_integrity",
        labelAr = "المراجعة والنزاهة",
        icon = Icons.Default.VerifiedUser,
        modules = listOf(
            WorkspaceModule.LANGUAGE_REVIEW,
            WorkspaceModule.INTEGRITY,
            WorkspaceModule.SUPERVISOR_NOTES
        )
    ),
    WorkspaceNavGroup(
        id = "final_export",
        labelAr = "الإخراج النهائي",
        icon = Icons.Default.Output,
        modules = listOf(WorkspaceModule.EXPORT),
        collapsible = false
    )
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WorkspaceShell(
    viewModel: WorkspaceViewModel,
    initialModule: WorkspaceModule,
    onOpenAiSettings: () -> Unit,
    onExitWorkspace: () -> Unit
) {
    var currentModule by remember(initialModule) { mutableStateOf(initialModule) }
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val projectState by viewModel.projectState.collectAsStateWithLifecycle()
    val outlineState by viewModel.outlineState.collectAsStateWithLifecycle()
    val sectionsState by viewModel.sectionsState.collectAsStateWithLifecycle()
    val revisionsState by viewModel.revisionsState.collectAsStateWithLifecycle()
    val sourcesState by viewModel.sourcesState.collectAsStateWithLifecycle()
    val sourceRecordsState by viewModel.sourceRecordsState.collectAsStateWithLifecycle()
    val selectedSourceIdForViewer by viewModel.selectedSourceIdForViewer.collectAsStateWithLifecycle()
    val selectedSourcePagesState by viewModel.selectedSourcePagesState.collectAsStateWithLifecycle()
    val isProcessingSourceFile by viewModel.isProcessingSourceFile.collectAsStateWithLifecycle()
    val pendingUploadedSourceDraft by viewModel.pendingUploadedSourceDraft.collectAsStateWithLifecycle()
    val notesState by viewModel.supervisorNotesState.collectAsStateWithLifecycle()
    val guideRulesState by viewModel.guideRulesState.collectAsStateWithLifecycle()
    val universityGuidesState by viewModel.universityGuidesState.collectAsStateWithLifecycle()
    val extractedRulesState by viewModel.extractedRulesState.collectAsStateWithLifecycle()
    val detectedConflicts by viewModel.detectedConflicts.collectAsStateWithLifecycle()
    val isProcessingGuide by viewModel.isProcessingGuide.collectAsStateWithLifecycle()
    val aiLogsState by viewModel.aiLogsState.collectAsStateWithLifecycle()
    val footnotesState by viewModel.footnotesState.collectAsStateWithLifecycle()
    val selectedCitationStyle by viewModel.selectedCitationStyle.collectAsStateWithLifecycle()
    val derivedBibliography by viewModel.derivedBibliography.collectAsStateWithLifecycle()
    val citationInspectionIssues by viewModel.citationInspectionIssues.collectAsStateWithLifecycle()
    val activeGuideCitationRules by viewModel.activeGuideCitationRules.collectAsStateWithLifecycle()
    val selectedSectionId by viewModel.selectedSectionId.collectAsStateWithLifecycle()
    val unsavedSectionDrafts by viewModel.unsavedSectionDrafts.collectAsStateWithLifecycle()
    val sectionCursorOffsets by viewModel.sectionCursorOffsets.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val error by viewModel.error.collectAsStateWithLifecycle()
    val problematicReviewState by viewModel.problematicReviewState.collectAsStateWithLifecycle()
    val paragraphReviewState by viewModel.paragraphReviewState.collectAsStateWithLifecycle()
    val exploratoryDraftState by viewModel.exploratoryDraftState.collectAsStateWithLifecycle()
    val projectPassagesState by viewModel.projectPassagesState.collectAsStateWithLifecycle()
    val retrievalSessionsState by viewModel.retrievalSessionsState.collectAsStateWithLifecycle()
    val retrievalFilter by viewModel.retrievalFilter.collectAsStateWithLifecycle()
    val selectedSearchBackend by viewModel.selectedSearchBackend.collectAsStateWithLifecycle()
    val searchHits by viewModel.searchHits.collectAsStateWithLifecycle()
    val acceptedPassageIds by viewModel.acceptedPassageIds.collectAsStateWithLifecycle()
    val rejectedPassageIds by viewModel.rejectedPassageIds.collectAsStateWithLifecycle()
    val ragAnalysisState by viewModel.ragAnalysisState.collectAsStateWithLifecycle()
    val isIndexingPassages by viewModel.isIndexingPassages.collectAsStateWithLifecycle()
    val isSearchingPassages by viewModel.isSearchingPassages.collectAsStateWithLifecycle()
    val legalAnalysesState by viewModel.legalAnalysesState.collectAsStateWithLifecycle()
    val legalSourceClassFilter by viewModel.legalSourceClassFilter.collectAsStateWithLifecycle()
    val legalTemporalStatusFilter by viewModel.legalTemporalStatusFilter.collectAsStateWithLifecycle()
    val legalRetrievedHits by viewModel.legalRetrievedHits.collectAsStateWithLifecycle()
    val legalAcceptedPassageIds by viewModel.legalAcceptedPassageIds.collectAsStateWithLifecycle()
    val legalRejectedPassageIds by viewModel.legalRejectedPassageIds.collectAsStateWithLifecycle()
    val legalAnalysisState by viewModel.legalAnalysisState.collectAsStateWithLifecycle()
    val isSearchingLegal by viewModel.isSearchingLegal.collectAsStateWithLifecycle()
    val islamicAnalysesState by viewModel.islamicAnalysesState.collectAsStateWithLifecycle()
    val selectedMadhhabFilters by viewModel.selectedMadhhabFilters.collectAsStateWithLifecycle()
    val selectedWorkGenreFilter by viewModel.selectedWorkGenreFilter.collectAsStateWithLifecycle()
    val visibleIslamicLabels by viewModel.visibleIslamicLabels.collectAsStateWithLifecycle()
    val islamicRetrievedHits by viewModel.islamicRetrievedHits.collectAsStateWithLifecycle()
    val islamicAcceptedPassageIds by viewModel.islamicAcceptedPassageIds.collectAsStateWithLifecycle()
    val islamicRejectedPassageIds by viewModel.islamicRejectedPassageIds.collectAsStateWithLifecycle()
    val islamicAnalysisState by viewModel.islamicAnalysisState.collectAsStateWithLifecycle()
    val isSearchingIslamic by viewModel.isSearchingIslamic.collectAsStateWithLifecycle()
    val previousStudiesState by viewModel.previousStudiesState.collectAsStateWithLifecycle()
    val previousStudyComparisonTable by viewModel.previousStudyComparisonTable.collectAsStateWithLifecycle()
    val minGapAnalysisStudies by viewModel.minGapAnalysisStudies.collectAsStateWithLifecycle()
    val gapAnalysisState by viewModel.gapAnalysisState.collectAsStateWithLifecycle()
    val comparativeAnalysesState by viewModel.comparativeAnalysesState.collectAsStateWithLifecycle()
    val selectedLegalSessionForComparison by viewModel.selectedLegalSessionForComparison.collectAsStateWithLifecycle()
    val selectedIslamicSessionForComparison by viewModel.selectedIslamicSessionForComparison.collectAsStateWithLifecycle()
    val comparativeReadiness by viewModel.comparativeReadiness.collectAsStateWithLifecycle()
    val comparativeAnalysisState by viewModel.comparativeAnalysisState.collectAsStateWithLifecycle()
    val selectedLanguageScope by viewModel.selectedLanguageScope.collectAsStateWithLifecycle()
    val activeLanguageSuggestions by viewModel.activeLanguageSuggestions.collectAsStateWithLifecycle()
    val activeReviewSessions by viewModel.activeReviewSessions.collectAsStateWithLifecycle()
    val languageReviewOutOfScopeNotices by viewModel.languageReviewOutOfScopeNotices.collectAsStateWithLifecycle()
    val languageReviewState by viewModel.languageReviewState.collectAsStateWithLifecycle()
    val selectedReviewDimension by viewModel.selectedReviewDimension.collectAsStateWithLifecycle()
    val academicReviewState by viewModel.academicReviewState.collectAsStateWithLifecycle()
    val activeIntegrityChecks by viewModel.activeIntegrityChecks.collectAsStateWithLifecycle()
    val activeIntegrityIssues by viewModel.activeIntegrityIssues.collectAsStateWithLifecycle()
    val activeSimilarityCandidates by viewModel.activeSimilarityCandidates.collectAsStateWithLifecycle()
    val activeAiLogs by viewModel.activeAiLogs.collectAsStateWithLifecycle()
    val activeOwnershipTests by viewModel.activeOwnershipTests.collectAsStateWithLifecycle()
    val integrityReportState by viewModel.integrityReportState.collectAsStateWithLifecycle()
    val selectedSimilarityCandidate by viewModel.selectedSimilarityCandidateForComparison.collectAsStateWithLifecycle()
    val isRunningIntegrityCheck by viewModel.isRunningIntegrityCheck.collectAsStateWithLifecycle()
    val activeExports by viewModel.activeExports.collectAsStateWithLifecycle()
    val activeExportFormattingConfig by viewModel.activeExportFormattingConfig.collectAsStateWithLifecycle()
    val latestExportResult by viewModel.latestExportResult.collectAsStateWithLifecycle()
    val isExporting by viewModel.isExporting.collectAsStateWithLifecycle()
    val selectedExternalTab by viewModel.selectedExternalTab.collectAsStateWithLifecycle()
    val islamicExternalQuery by viewModel.islamicExternalQuery.collectAsStateWithLifecycle()
    val legalExternalQuery by viewModel.legalExternalQuery.collectAsStateWithLifecycle()
    val islamicExternalCandidates by viewModel.islamicExternalCandidates.collectAsStateWithLifecycle()
    val legalExternalCandidates by viewModel.legalExternalCandidates.collectAsStateWithLifecycle()
    val islamicEngineExternalSources by viewModel.islamicEngineExternalSources.collectAsStateWithLifecycle()
    val legalEngineExternalSources by viewModel.legalEngineExternalSources.collectAsStateWithLifecycle()
    val importedCandidateUrls by viewModel.importedCandidateUrls.collectAsStateWithLifecycle()
    val isSearchingExternalTab by viewModel.isSearchingExternalTab.collectAsStateWithLifecycle()
    val importingExternalCandidateId by viewModel.importingExternalCandidateId.collectAsStateWithLifecycle()
    val externalSearchError by viewModel.externalSearchError.collectAsStateWithLifecycle()
    val externalImportError by viewModel.externalImportError.collectAsStateWithLifecycle()

    LaunchedEffect(message, error) {
        val text = error ?: message
        if (text != null) {
            snackbarHostState.showSnackbar(text)
            viewModel.clearFeedback()
        }
    }

    BackHandler {
        if (drawerState.isOpen) {
            scope.launch { drawerState.close() }
        } else if (currentModule != WorkspaceModule.OVERVIEW) {
            currentModule = WorkspaceModule.OVERVIEW
        } else {
            onExitWorkspace()
        }
    }

    val project = (projectState as? UiState.Success)?.data
    val primaryCompactModules = listOf(
        WorkspaceModule.OVERVIEW,
        WorkspaceModule.OUTLINE,
        WorkspaceModule.EDITOR,
        WorkspaceModule.SOURCES,
        WorkspaceModule.SUPERVISOR_NOTES
    )

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(modifier = Modifier.width(290.dp)) {
                Column(
                    modifier = Modifier
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState())
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.MenuBook,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Column {
                            Text(
                                text = "وحدات المشروع",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = project?.title ?: "جاري التحميل...",
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    var expandedGroupIds by remember(initialModule) {
                        mutableStateOf(
                            WORKSPACE_NAV_GROUPS
                                .firstOrNull { initialModule in it.modules }
                                ?.id
                                ?.let { setOf(it) }
                                ?: emptySet()
                        )
                    }
                    LaunchedEffect(currentModule) {
                        WORKSPACE_NAV_GROUPS.firstOrNull { currentModule in it.modules }?.let { activeGroup ->
                            if (activeGroup.collapsible && activeGroup.id !in expandedGroupIds) {
                                expandedGroupIds = expandedGroupIds + activeGroup.id
                            }
                        }
                    }

                    WORKSPACE_NAV_GROUPS.forEachIndexed { index, group ->
                        if (!group.collapsible) {
                            if (index == WORKSPACE_NAV_GROUPS.lastIndex) {
                                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                            }
                            val module = group.modules.first()
                            NavigationDrawerItem(
                                selected = currentModule == module,
                                onClick = {
                                    currentModule = module
                                    scope.launch { drawerState.close() }
                                },
                                icon = { Icon(module.icon, contentDescription = null) },
                                label = { Text(group.labelAr) },
                                modifier = Modifier.testTag("drawer_module_${module.name.lowercase()}")
                            )
                            if (index == 0) {
                                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                            }
                        } else {
                            val isExpanded = group.id in expandedGroupIds
                            val containsActiveModule = currentModule in group.modules
                            Surface(
                                color = if (containsActiveModule && !isExpanded) {
                                    MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
                                } else {
                                    MaterialTheme.colorScheme.surface
                                },
                                shape = MaterialTheme.shapes.medium,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .clickable {
                                        expandedGroupIds = if (isExpanded) {
                                            expandedGroupIds - group.id
                                        } else {
                                            expandedGroupIds + group.id
                                        }
                                    }
                                    .testTag("drawer_group_${group.id}")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(
                                            imageVector = group.icon,
                                            contentDescription = null,
                                            tint = if (containsActiveModule) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            }
                                        )
                                        Text(
                                            text = group.labelAr,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = if (containsActiveModule) FontWeight.Bold else FontWeight.SemiBold,
                                            color = if (containsActiveModule) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.onSurface
                                            },
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Icon(
                                        imageVector = if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                        contentDescription = if (isExpanded) "طي المجموعة" else "توسيع المجموعة",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            AnimatedVisibility(visible = isExpanded) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 12.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    group.modules.forEach { module ->
                                        NavigationDrawerItem(
                                            selected = currentModule == module,
                                            onClick = {
                                                currentModule = module
                                                scope.launch { drawerState.close() }
                                            },
                                            icon = { Icon(module.icon, contentDescription = null) },
                                            label = { Text(module.labelAr) },
                                            modifier = Modifier.testTag("drawer_module_${module.name.lowercase()}")
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isWide = maxWidth >= 780.dp

            Scaffold(
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                topBar = {
                    TopAppBar(
                        title = {
                            Column {
                                Text(
                                    text = currentModule.labelAr,
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (project != null) {
                                    Text(
                                        text = project.title,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        },
                        navigationIcon = {
                            Row {
                                IconButton(
                                    onClick = onExitWorkspace,
                                    modifier = Modifier.testTag("workspace_back_dashboard")
                                ) {
                                    Icon(
                                        Icons.AutoMirrored.Filled.ArrowBack,
                                        contentDescription = "العودة إلى لوحة المشاريع"
                                    )
                                }
                                IconButton(
                                    onClick = { scope.launch { drawerState.open() } },
                                    modifier = Modifier.testTag("workspace_open_drawer")
                                ) {
                                    Icon(
                                        Icons.Default.Menu,
                                        contentDescription = "قائمة وحدات المشروع"
                                    )
                                }
                            }
                        },
                        actions = {
                            IconButton(
                                onClick = onOpenAiSettings,
                                modifier = Modifier.testTag("workspace_ai_settings_button")
                            ) {
                                Icon(
                                    Icons.Default.VpnKey,
                                    contentDescription = "إعدادات الذكاء الاصطناعي ومفاتيح API"
                                )
                            }
                        }
                    )
                },
                bottomBar = {
                    if (!isWide) {
                        NavigationBar {
                            primaryCompactModules.forEach { module ->
                                NavigationBarItem(
                                    selected = currentModule == module,
                                    onClick = { currentModule = module },
                                    icon = { Icon(module.icon, contentDescription = module.labelAr) },
                                    label = {
                                        Text(
                                            text = module.labelAr,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    modifier = Modifier.testTag("bottom_nav_${module.name.lowercase()}")
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (error != null) {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = error.orEmpty(),
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                if (error!!.contains("مفاتيح") || error!!.contains("الحصة") || error!!.contains("429") || error!!.contains("API")) {
                                    Button(
                                        onClick = onOpenAiSettings,
                                        modifier = Modifier.testTag("button_manage_api_keys")
                                    ) {
                                        Text("إدارة مفاتيح API")
                                    }
                                }
                            }
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                    ) {
                    if (isWide) {
                        NavigationRail(
                            modifier = Modifier.verticalScroll(rememberScrollState())
                        ) {
                            WORKSPACE_NAV_GROUPS.forEachIndexed { groupIndex, group ->
                                if (groupIndex > 0) {
                                    HorizontalDivider(modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp))
                                }
                                group.modules.forEach { module ->
                                    NavigationRailItem(
                                        selected = currentModule == module,
                                        onClick = { currentModule = module },
                                        icon = { Icon(module.icon, contentDescription = module.labelAr) },
                                        label = {
                                            Text(
                                                text = module.labelAr,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    )
                                }
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    ) {
                        when (val pState = projectState) {
                            is UiState.Loading -> {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    CircularProgressIndicator()
                                }
                            }

                            is UiState.Error -> {
                                Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.errorContainer,
                                        shape = MaterialTheme.shapes.medium
                                    ) {
                                        Text(
                                            text = pState.message,
                                            color = MaterialTheme.colorScheme.onErrorContainer,
                                            modifier = Modifier.padding(16.dp)
                                        )
                                    }
                                }
                            }

                            is UiState.Success -> {
                                val loadedProject = pState.data
                                if (loadedProject == null) {
                                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                        Text("المشروع غير موجود أو تم حذفه.")
                                    }
                                } else {
                                    val outlineNodes = (outlineState as? UiState.Success)?.data.orEmpty()
                                    val sections = (sectionsState as? UiState.Success)?.data.orEmpty()
                                    val revisions = (revisionsState as? UiState.Success)?.data.orEmpty()
                                    val sources = (sourcesState as? UiState.Success)?.data.orEmpty()
                                    val notes = (notesState as? UiState.Success)?.data.orEmpty()
                                    val guideRules = (guideRulesState as? UiState.Success)?.data.orEmpty()
                                    val guideDocuments = (universityGuidesState as? UiState.Success)?.data.orEmpty()
                                    val extractedGuideRules = (extractedRulesState as? UiState.Success)?.data.orEmpty()
                                    val aiLogs = (aiLogsState as? UiState.Success)?.data.orEmpty()
                                    val footnotes = (footnotesState as? UiState.Success)?.data.orEmpty()
                                    val sourceRecords = (sourceRecordsState as? UiState.Success)?.data.orEmpty()
                                    val indexedPassages = (projectPassagesState as? UiState.Success)?.data.orEmpty()
                                    val retrievalSessions = (retrievalSessionsState as? UiState.Success)?.data.orEmpty()
                                    val legalAnalysesHistory = (legalAnalysesState as? UiState.Success)?.data.orEmpty()
                                    val islamicAnalysesHistory = (islamicAnalysesState as? UiState.Success)?.data.orEmpty()

                                    when (currentModule) {
                                        WorkspaceModule.OVERVIEW -> WorkspaceOverviewModule(
                                            project = loadedProject,
                                            outlineCount = outlineNodes.size,
                                            sectionsCount = sections.size,
                                            sourcesCount = sources.size,
                                            pendingNotesCount = notes.count {
                                                it.statusEnum().name in listOf("NEW", "IN_PROGRESS", "NEEDS_CLARIFICATION")
                                            },
                                            confirmedGuideRulesCount = guideRules.count { it.confirmedByResearcher },
                                            problematicReviewState = problematicReviewState,
                                            onUpdateStatus = viewModel::updateProjectStatus,
                                            onRequestProblematicReview = { viewModel.requestProblematicReview(loadedProject) },
                                            onNavigateModule = { currentModule = it },
                                            onOpenAiSettings = onOpenAiSettings
                                        )

                                        WorkspaceModule.UNIVERSITY_GUIDE -> {
                                            val contentResolver = androidx.compose.ui.platform.LocalContext.current.contentResolver
                                            UniversityGuideModule(
                                                project = loadedProject,
                                                guides = guideDocuments,
                                                rules = extractedGuideRules,
                                                conflicts = detectedConflicts,
                                                isBusy = isBusy,
                                                isProcessingGuide = isProcessingGuide,
                                                onUploadGuide = { uri, title, inst, scope, ver ->
                                                    viewModel.uploadAndProcessGuide(
                                                        project = loadedProject,
                                                        contentResolver = contentResolver,
                                                        uri = uri,
                                                        title = title,
                                                        issuingInstitution = inst,
                                                        guideScope = scope,
                                                        versionOrDate = ver
                                                    )
                                                },
                                                onRetryExtraction = { guide ->
                                                    viewModel.retryRuleExtractionForGuide(loadedProject, guide)
                                                },
                                                onDeleteGuide = viewModel::deleteGuide,
                                                onApproveRule = viewModel::approveGuideRule,
                                                onRejectRule = viewModel::rejectGuideRule,
                                                onEditRule = { rule, text, cat, page, excerpt ->
                                                    viewModel.editGuideRule(rule, text, cat, page, excerpt)
                                                },
                                                onAddManualRule = viewModel::addManualGuideRule
                                            )
                                        }

                                        WorkspaceModule.METHODOLOGY -> MethodologyModule(
                                            project = loadedProject,
                                            isBusy = isBusy,
                                            onSaveMethodology = viewModel::updateMethodology
                                        )

                                        WorkspaceModule.OUTLINE -> OutlineBuilderModule(
                                            nodes = outlineNodes,
                                            sections = sections,
                                            isBusy = isBusy,
                                            onAddNode = viewModel::addOutlineNode,
                                            onUpdateStatus = viewModel::updateOutlineNodeStatus,
                                            onDeleteNode = viewModel::deleteOutlineNode,
                                            onOpenNodeEditor = { node ->
                                                viewModel.openOrCreateSectionForNode(node, sections)
                                                currentModule = WorkspaceModule.EDITOR
                                            },
                                            onEditNodeTitle = viewModel::updateOutlineNodeTitle,
                                            onMoveNodeUp = viewModel::moveOutlineNodeUp,
                                            onMoveNodeDown = viewModel::moveOutlineNodeDown
                                        )

                                        WorkspaceModule.EDITOR -> ManuscriptEditorModule(
                                             project = loadedProject,
                                             sections = sections,
                                             revisions = revisions,
                                             selectedSectionId = selectedSectionId,
                                             unsavedDrafts = unsavedSectionDrafts,
                                             isBusy = isBusy,
                                             paragraphReviewState = paragraphReviewState,
                                             onSelectSection = viewModel::selectSection,
                                             onUpdateDraft = viewModel::updateSectionDraft,
                                             onCreateSection = viewModel::createSection,
                                             onSaveSectionDraft = { sec, text, reason ->
                                                 viewModel.saveSectionDraft(
                                                     section = sec,
                                                     newContent = text,
                                                     changeReason = reason
                                                 )
                                             },
                                             onRequestParagraphReview = { sec, text, mode ->
                                                 viewModel.requestParagraphReview(loadedProject, sec, text, mode)
                                             },
                                             onDecideSuggestion = viewModel::decideOnParagraphSuggestion,
                                             onRestoreRevision = viewModel::restoreRevision,
                                             footnotes = footnotes,
                                             sources = sourceRecords,
                                             citationStyle = selectedCitationStyle,
                                             onInsertFootnote = viewModel::insertFootnoteAtCursor,
                                             onUpdateFootnote = viewModel::updateFootnote,
                                             onDeleteFootnote = viewModel::deleteFootnoteFromSection,
                                             onOpenFootnotesModule = { currentModule = WorkspaceModule.FOOTNOTES },
                                             onOpenAiSettings = onOpenAiSettings,
                                             cursorOffsets = sectionCursorOffsets,
                                             onUpdateCursorOffset = viewModel::updateSectionCursorOffset,
                                             exploratoryDraftState = exploratoryDraftState,
                                             onGenerateExploratoryDraft = { sec, prompt ->
                                                 viewModel.generateExploratoryAcademicDraft(loadedProject, sec, prompt)
                                             },
                                             onClearExploratoryDraft = viewModel::clearExploratoryDraft,
                                             onNotifyExploratoryDraftInserted = viewModel::notifyExploratoryDraftInserted
                                         )

                                        WorkspaceModule.FOOTNOTES -> FootnotesAndCitationsModule(
                                            sections = sections,
                                            footnotes = footnotes,
                                            sources = sourceRecords,
                                            guideCitationRules = activeGuideCitationRules,
                                            selectedStyle = selectedCitationStyle,
                                            bibliography = derivedBibliography,
                                            inspectionIssues = citationInspectionIssues,
                                            onSelectCitationStyle = viewModel::setCitationStyle,
                                            onJumpToSectionAnchor = { secId ->
                                                viewModel.selectSection(secId)
                                                currentModule = WorkspaceModule.EDITOR
                                            },
                                            onUpdateFootnote = { fn, text, sid, page, manual, isManual ->
                                                viewModel.updateFootnote(
                                                    footnote = fn,
                                                    footnoteText = text,
                                                    sourceId = sid,
                                                    citedPage = page,
                                                    citationFormat = selectedCitationStyle.name,
                                                    manualSourceEntry = manual,
                                                    isManualUnverified = isManual
                                                )
                                            },
                                            onDeleteFootnote = { sec, fid ->
                                                val currentText = unsavedSectionDrafts[sec.id] ?: sec.content
                                                viewModel.deleteFootnoteFromSection(sec, currentText, fid)
                                            },
                                            onGoToSources = { currentModule = WorkspaceModule.SOURCES }
                                        )

                                        WorkspaceModule.SOURCES -> {
                                            val contentResolver = androidx.compose.ui.platform.LocalContext.current.contentResolver
                                            SourcesRepositoryModule(
                                                project = loadedProject,
                                                sources = sourceRecords,
                                                isBusy = isBusy,
                                                isProcessingSourceFile = isProcessingSourceFile,
                                                pendingUploadedDraft = pendingUploadedSourceDraft,
                                                selectedViewerSourceId = selectedSourceIdForViewer,
                                                selectedSourcePagesState = selectedSourcePagesState,
                                                onUploadSourceFile = { uri ->
                                                    viewModel.prepareUploadedSource(
                                                        project = loadedProject,
                                                        contentResolver = contentResolver,
                                                        uri = uri
                                                    )
                                                },
                                                onCancelUploadedDraft = viewModel::cancelPendingUploadedSource,
                                                onCheckDuplicate = viewModel::checkDuplicateForDraft,
                                                onSaveNewSource = viewModel::saveNewSourceRecord,
                                                onMergeDuplicate = viewModel::mergeDuplicateSource,
                                                onUpdateSource = viewModel::updateExistingSource,
                                                onDeleteSource = viewModel::deleteSource,
                                                onOpenSourceViewer = viewModel::openSourceViewer
                                            )
                                        }

                                        WorkspaceModule.EXTERNAL_SOURCES -> ExternalSourcesModule(
                                            project = loadedProject,
                                            selectedTab = selectedExternalTab,
                                            islamicQuery = islamicExternalQuery,
                                            legalQuery = legalExternalQuery,
                                            islamicCandidates = islamicExternalCandidates,
                                            legalCandidates = legalExternalCandidates,
                                            islamicExternalSources = islamicEngineExternalSources,
                                            legalExternalSources = legalEngineExternalSources,
                                            importedUrls = importedCandidateUrls,
                                            searchingTab = isSearchingExternalTab,
                                            importingCandidateId = importingExternalCandidateId,
                                            searchError = externalSearchError,
                                            importError = externalImportError,
                                            onSelectTab = viewModel::selectExternalTab,
                                            onQueryChange = viewModel::updateExternalSearchQuery,
                                            onSearch = { tab -> viewModel.searchExternalSources(tab) },
                                            onImportCandidate = viewModel::importExternalCandidate,
                                            onDismissError = viewModel::clearExternalErrors,
                                            onOpenEngineModule = { tab ->
                                                currentModule = when (tab) {
                                                    ExternalSearchTab.ISLAMIC -> WorkspaceModule.ISLAMIC_RESEARCH
                                                    ExternalSearchTab.LEGAL -> WorkspaceModule.TUNISIAN_LAW
                                                }
                                            },
                                            onInsertCandidateToManuscript = { candidate, _ ->
                                                val quote = candidate.snippet.trim().ifBlank { candidate.title.trim() }
                                                val matchedSource = (islamicEngineExternalSources + legalEngineExternalSources + sourceRecords)
                                                    .firstOrNull { it.sourceUrl == candidate.directUrl }
                                                if (matchedSource != null) {
                                                    viewModel.insertQuoteWithFootnoteIntoManuscript(
                                                        quoteText = quote,
                                                        sourceId = matchedSource.resolvedSourceId(),
                                                        citedPage = matchedSource.manualExcerptPage ?: 1L,
                                                        footnoteText = candidate.citation.ifBlank { candidate.title },
                                                        onNavigateToEditor = { currentModule = WorkspaceModule.EDITOR }
                                                    )
                                                } else {
                                                    viewModel.insertQuoteWithFootnoteIntoManuscript(
                                                        quoteText = quote,
                                                        sourceId = null,
                                                        citedPage = 1L,
                                                        footnoteText = candidate.citation.ifBlank { candidate.title },
                                                        manualSourceEntry = "${candidate.title} (${candidate.directUrl})",
                                                        isManualUnverified = true,
                                                        onNavigateToEditor = { currentModule = WorkspaceModule.EDITOR }
                                                    )
                                                }
                                            },
                                            onInsertSavedSourceToManuscript = { saved ->
                                                val quote = saved.manualExcerpt?.trim()?.take(450)?.ifBlank { saved.title }
                                                    ?: saved.title
                                                viewModel.insertQuoteWithFootnoteIntoManuscript(
                                                    quoteText = quote,
                                                    sourceId = saved.resolvedSourceId(),
                                                    citedPage = saved.manualExcerptPage ?: 1L,
                                                    footnoteText = saved.title,
                                                    onNavigateToEditor = { currentModule = WorkspaceModule.EDITOR }
                                                )
                                            }
                                        )

                                        WorkspaceModule.RETRIEVAL -> ResearchRetrievalModule(
                                            project = loadedProject,
                                            sources = sourceRecords,
                                            indexedPassages = indexedPassages,
                                            selectedBackend = selectedSearchBackend,
                                            activeFilter = retrievalFilter,
                                            searchHits = searchHits,
                                            acceptedPassageIds = acceptedPassageIds,
                                            rejectedPassageIds = rejectedPassageIds,
                                            ragAnalysisState = ragAnalysisState,
                                            retrievalSessions = retrievalSessions,
                                            isIndexingPassages = isIndexingPassages,
                                            isSearchingPassages = isSearchingPassages,
                                            onReindexAllPathA = { viewModel.reindexAllPathASources(loadedProject) },
                                            onSelectBackend = viewModel::setSearchBackend,
                                            onUpdateFilter = viewModel::updateRetrievalFilter,
                                            onClearFilter = viewModel::clearRetrievalFilter,
                                            onRunSearch = { q -> viewModel.searchPassages(q) },
                                            onAcceptPassage = viewModel::acceptPassageForEvidence,
                                            onRejectPassage = viewModel::rejectPassageForEvidence,
                                            onClearPassageDecision = viewModel::clearPassageDecision,
                                            onRunGroundedAnalysis = { q ->
                                                viewModel.runEvidenceGroundedAnalysis(loadedProject, q)
                                            },
                                            onInsertPassageToManuscript = { hit ->
                                                val p = hit.passage
                                                viewModel.insertQuoteWithFootnoteIntoManuscript(
                                                    quoteText = p.text,
                                                    sourceId = p.sourceId.takeIf { it.isNotBlank() },
                                                    citedPage = p.pageNumber.takeIf { it > 0L },
                                                    footnoteText = p.sectionHeading?.takeIf { it.isNotBlank() } ?: p.documentTitle,
                                                    onNavigateToEditor = { currentModule = WorkspaceModule.EDITOR }
                                                )
                                            },
                                            onInsertQuotationToManuscript = { q ->
                                                viewModel.insertQuoteWithFootnoteIntoManuscript(
                                                    quoteText = q.excerpt,
                                                    sourceId = q.sourceId.takeIf { it.isNotBlank() },
                                                    citedPage = q.pageNumber.takeIf { it > 0L },
                                                    footnoteText = q.documentTitle,
                                                    onNavigateToEditor = { currentModule = WorkspaceModule.EDITOR }
                                                )
                                            }
                                        )

                                        WorkspaceModule.TUNISIAN_LAW -> TunisianLawModule(
                                            project = loadedProject,
                                            sources = sourceRecords,
                                            indexedPassages = indexedPassages,
                                            selectedClassFilter = legalSourceClassFilter,
                                            selectedTemporalFilter = legalTemporalStatusFilter,
                                            retrievedHits = legalRetrievedHits,
                                            acceptedPassageIds = legalAcceptedPassageIds,
                                            rejectedPassageIds = legalRejectedPassageIds,
                                            legalAnalysisState = legalAnalysisState,
                                            legalAnalysesHistory = legalAnalysesHistory,
                                            isSearchingLegal = isSearchingLegal,
                                            isBusy = isBusy,
                                            onAssignLegalClass = { src, cls, conf ->
                                                viewModel.assignLegalSourceClass(src, cls, conf)
                                            },
                                            onUpdateTemporalStatus = { src, status, prom, pub, force, amend, rep, conf ->
                                                viewModel.updateLegalTemporalStatus(
                                                    source = src,
                                                    temporalStatus = status,
                                                    promulgationDate = prom,
                                                    publicationDate = pub,
                                                    entryIntoForceDate = force,
                                                    lastAmendedDate = amend,
                                                    repealDate = rep,
                                                    confirmedByResearcher = conf
                                                )
                                            },
                                            onSelectClassFilter = viewModel::setLegalSourceClassFilter,
                                            onSelectTemporalFilter = viewModel::setLegalTemporalStatusFilter,
                                            onRunLegalSearch = { q, backend ->
                                                viewModel.searchTunisianLegalSources(q, backend)
                                            },
                                            onAcceptPassage = viewModel::acceptLegalPassage,
                                            onRejectPassage = viewModel::rejectLegalPassage,
                                            onClearPassageDecision = viewModel::clearLegalPassageDecision,
                                            onRunLegalAnalysis = { q ->
                                                viewModel.runTunisianLegalAnalysis(loadedProject, q)
                                            }
                                        )

                                        WorkspaceModule.ISLAMIC_RESEARCH -> IslamicStudiesModule(
                                            project = loadedProject,
                                            sources = sourceRecords,
                                            indexedPassages = indexedPassages,
                                            selectedMadhhabs = selectedMadhhabFilters,
                                            selectedWorkGenre = selectedWorkGenreFilter,
                                            visibleLabels = visibleIslamicLabels,
                                            retrievedHits = islamicRetrievedHits,
                                            acceptedPassageIds = islamicAcceptedPassageIds,
                                            rejectedPassageIds = islamicRejectedPassageIds,
                                            islamicAnalysisState = islamicAnalysisState,
                                            islamicAnalysesHistory = islamicAnalysesHistory,
                                            isSearchingIslamic = isSearchingIslamic,
                                            isBusy = isBusy,
                                            onAssignIslamicMetadata = { src, madhhab, confirmed, school, genre, edName, edYear, editor, pub, vols, numSys ->
                                                viewModel.assignIslamicSourceMetadata(
                                                    source = src,
                                                    madhhab = madhhab,
                                                    madhhabConfirmed = confirmed,
                                                    authorSchool = school,
                                                    workGenre = genre,
                                                    editionName = edName,
                                                    editionYear = edYear,
                                                    editorName = editor,
                                                    publisherName = pub,
                                                    volumeCount = vols,
                                                    numberingSystem = numSys
                                                )
                                            },
                                            onToggleMadhhabFilter = viewModel::toggleMadhhabFilter,
                                            onClearMadhhabFilters = viewModel::clearMadhhabFilters,
                                            onSelectWorkGenreFilter = viewModel::setIslamicWorkGenreFilter,
                                            onTogglePassageLabel = viewModel::toggleIslamicPassageLabel,
                                            onRunIslamicSearch = { q, backend ->
                                                viewModel.searchIslamicSources(q, backend)
                                            },
                                            onAcceptPassage = viewModel::acceptIslamicPassage,
                                            onRejectPassage = viewModel::rejectIslamicPassage,
                                            onClearPassageDecision = viewModel::clearIslamicPassageDecision,
                                            onRunIslamicAnalysis = { q ->
                                                viewModel.runIslamicAnalysis(loadedProject, q)
                                            }
                                        )

                                        WorkspaceModule.COMPARATIVE_RESEARCH -> {
                                            val comparativeHistory =
                                                (comparativeAnalysesState as? UiState.Success)?.data.orEmpty()
                                            ComparativeResearchModule(
                                                project = loadedProject,
                                                legalAnalysesHistory = legalAnalysesHistory,
                                                islamicAnalysesHistory = islamicAnalysesHistory,
                                                selectedLegalSession = selectedLegalSessionForComparison,
                                                selectedIslamicSession = selectedIslamicSessionForComparison,
                                                readiness = comparativeReadiness,
                                                legalAnalysisState = legalAnalysisState,
                                                islamicAnalysisState = islamicAnalysisState,
                                                comparativeAnalysisState = comparativeAnalysisState,
                                                comparativeHistory = comparativeHistory,
                                                isBusy = isBusy,
                                                onBindLegalSession = viewModel::bindLegalAnalysisForComparison,
                                                onBindIslamicSession = viewModel::bindIslamicAnalysisForComparison,
                                                onRunLegalSubAnalysis = { subQ ->
                                                    viewModel.runLegalSubAnalysisForComparison(loadedProject, subQ)
                                                },
                                                onRunIslamicSubAnalysis = { subQ ->
                                                    viewModel.runIslamicSubAnalysisForComparison(loadedProject, subQ)
                                                },
                                                onRunComparativeAnalysis = { q ->
                                                    viewModel.runComparativeAnalysis(loadedProject, q)
                                                },
                                                onUpdateConclusion = viewModel::updateComparativeResearcherConclusion,
                                                onDeleteComparativeSession = viewModel::deleteComparativeAnalysis,
                                                onOpenTunisianLawModule = { currentModule = WorkspaceModule.TUNISIAN_LAW },
                                                onOpenIslamicModule = { currentModule = WorkspaceModule.ISLAMIC_RESEARCH }
                                            )
                                        }

                                        WorkspaceModule.PREVIOUS_STUDIES -> {
                                            val studies = (previousStudiesState as? UiState.Success)?.data.orEmpty()
                                            PreviousStudiesModule(
                                                project = loadedProject,
                                                studies = studies,
                                                sourceRecords = sourceRecords,
                                                indexedPassages = indexedPassages,
                                                comparisonTable = previousStudyComparisonTable,
                                                minGapStudies = minGapAnalysisStudies,
                                                gapAnalysisState = gapAnalysisState,
                                                isBusy = isBusy,
                                                onSaveStudy = viewModel::saveOrUpdatePreviousStudy,
                                                onDeleteStudy = viewModel::deletePreviousStudy,
                                                onUpdateComparisonConclusion = viewModel::updatePreviousStudyComparisonConclusion,
                                                onSetMinGapStudies = viewModel::setMinGapAnalysisStudies,
                                                onRunGapAnalysis = { q ->
                                                    viewModel.requestResearchGapAnalysis(loadedProject, q)
                                                },
                                                onGoToSources = { currentModule = WorkspaceModule.SOURCES }
                                            )
                                        }

                                        WorkspaceModule.SUPERVISOR_NOTES -> SupervisorNotesModule(
                                            notes = notes,
                                            isBusy = isBusy,
                                            onAddNote = viewModel::addSupervisorNote,
                                            onUpdateStatus = viewModel::updateSupervisorNoteStatus
                                        )

                                        WorkspaceModule.LANGUAGE_REVIEW -> LanguageReviewModule(
                                            project = loadedProject,
                                            sections = sections,
                                            outlineNodes = outlineNodes,
                                            unsavedDrafts = unsavedSectionDrafts,
                                            selectedScope = selectedLanguageScope,
                                            suggestions = activeLanguageSuggestions,
                                            sessions = activeReviewSessions,
                                            outOfScopeNotices = languageReviewOutOfScopeNotices,
                                            reviewState = languageReviewState,
                                            isBusy = isBusy,
                                            onSelectScope = viewModel::setLanguageReviewScope,
                                            onRunReview = { scopeSel, secId, chapId, paraIdx, sentIdx, useAi ->
                                                viewModel.runLanguageStyleReview(
                                                    project = loadedProject,
                                                    scope = scopeSel,
                                                    sections = sections,
                                                    outlineNodes = outlineNodes,
                                                    targetSectionId = secId,
                                                    targetChapterNodeId = chapId,
                                                    targetParagraphIndex = paraIdx,
                                                    targetSentenceIndex = sentIdx,
                                                    useAiModel = useAi
                                                )
                                            },
                                            onConfirmAcceptSuggestion = { sug, sec ->
                                                viewModel.applyLanguageSuggestion(sug, sec, editedText = null)
                                            },
                                            onConfirmEditSuggestion = { sug, sec, edited ->
                                                viewModel.applyLanguageSuggestion(sug, sec, editedText = edited)
                                            },
                                            onRejectSuggestion = viewModel::rejectLanguageSuggestion,
                                            onCompleteSession = viewModel::completeLanguageReviewSession,
                                            onOpenEditor = { currentModule = WorkspaceModule.EDITOR },
                                            selectedDimension = selectedReviewDimension,
                                            academicReviewState = academicReviewState,
                                            footnotes = footnotes,
                                            passages = indexedPassages,
                                            extractedGuideRules = extractedGuideRules,
                                            legacyGuideRules = guideRules,
                                            onSelectDimension = viewModel::setSelectedReviewDimension,
                                            onRunMethodologyReview = { secId, scopeSel, useAi ->
                                                viewModel.runMethodologyReview(
                                                    sectionId = secId,
                                                    scope = scopeSel,
                                                    useAiModel = useAi
                                                )
                                            },
                                            onRunScientificReview = { secId, scopeSel, useAi ->
                                                viewModel.runScientificReview(
                                                    sectionId = secId,
                                                    scope = scopeSel,
                                                    useAiModel = useAi
                                                )
                                            },
                                            onRunTerminologyReview = { secId, scopeSel, useAi ->
                                                viewModel.runTerminologyReview(
                                                    sectionId = secId,
                                                    scope = scopeSel,
                                                    useAiModel = useAi
                                                )
                                            },
                                            onRunStructuralReview = { scopeSel, secId, useAi ->
                                                viewModel.runStructuralReview(
                                                    scope = scopeSel,
                                                    targetSectionId = secId,
                                                    useAiModel = useAi
                                                )
                                            },
                                            onRunGuideComplianceReview = { scopeSel, useAi ->
                                                viewModel.runGuideComplianceReview(
                                                    scope = scopeSel,
                                                    useAiModel = useAi
                                                )
                                            },
                                            onAcceptAdvisorySuggestion = viewModel::acceptAcademicAdvisorySuggestion,
                                            onOpenFootnotes = { currentModule = WorkspaceModule.FOOTNOTES },
                                            onOpenSources = { currentModule = WorkspaceModule.SOURCES },
                                            onOpenUniversityGuide = { currentModule = WorkspaceModule.UNIVERSITY_GUIDE }
                                        )

                                        WorkspaceModule.INTEGRITY -> AcademicIntegrityModule(
                                            project = loadedProject,
                                            sections = sections,
                                            sources = sourceRecords,
                                            checks = activeIntegrityChecks,
                                            issues = activeIntegrityIssues,
                                            similarityCandidates = activeSimilarityCandidates,
                                            aiLogs = activeAiLogs.ifEmpty { aiLogs },
                                            revisions = revisions,
                                            ownershipTests = activeOwnershipTests,
                                            integrityReport = integrityReportState,
                                            selectedCandidateForComparison = selectedSimilarityCandidate,
                                            isRunningCheck = isRunningIntegrityCheck,
                                            isBusy = isBusy,
                                            onRunCitationInspection = { viewModel.runCitationInspection() },
                                            onRunSimilarityDetection = { viewModel.runSimilarityDetection() },
                                            onRunFullAudit = { viewModel.runFullIntegrityAudit() },
                                            onUpdateSimilarityConfig = viewModel::updateSimilarityConfiguration,
                                            onUpdateIssueStatus = viewModel::updateIntegrityIssueStatus,
                                            onSelectCandidateForCompare = viewModel::selectSimilarityCandidateForComparison,
                                            onSaveOwnershipTest = viewModel::saveOwnershipTestAnswers,
                                            onDeleteOwnershipTest = viewModel::deleteOwnershipTest,
                                            onGenerateReport = { viewModel.generateIntegrityReport() }
                                        )

                                        WorkspaceModule.EXPORT -> {
                                            val exportContext = androidx.compose.ui.platform.LocalContext.current
                                            ExportReadinessModule(
                                                project = loadedProject,
                                                sections = sections,
                                                sources = sources,
                                                footnotes = footnotes,
                                                guideRules = guideRules,
                                                pendingNotesCount = notes.count {
                                                    it.statusEnum().name in listOf("NEW", "IN_PROGRESS", "NEEDS_CLARIFICATION")
                                                },
                                                formattingConfig = activeExportFormattingConfig,
                                                exportHistory = activeExports,
                                                latestExportResult = latestExportResult,
                                                isExporting = isExporting,
                                                onExportWord = { outDir -> viewModel.exportProjectToWord(outDir) },
                                                onExportPdf = { outDir -> viewModel.exportProjectToPdf(outDir, exportContext) }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    }
                }
            }
        }
    }
}
