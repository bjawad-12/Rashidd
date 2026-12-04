package com.example.ui.state

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ai.AiErrorCategory
import com.example.data.ai.ExploratoryDraftResult
import com.example.data.ai.ExtractedSourceMetadata
import com.example.data.ai.IslamicAnalysisResult
import com.example.data.ai.LegalAnalysisResult
import com.example.data.ai.ParagraphSuggestionResult
import com.example.data.ai.ProblematicReviewResult
import com.example.data.ai.RagAnalysisResult
import com.example.data.ai.RasheedAiException
import com.example.data.ai.RasheedAiService
import com.example.data.ai.RestRasheedAiService
import com.example.data.guides.GuideDocumentProcessor
import com.example.data.guides.LocalGuideStorage
import com.example.data.guides.StoredGuideFile
import com.example.data.repository.ResearchRepository
import com.example.data.sources.LocalSourceStorage
import com.example.data.sources.SourceDocumentProcessor
import com.example.data.sources.SourceTextExtractionOutcome
import com.example.data.sources.StoredSourceFile
import com.example.domain.model.AcademicReviewEngine
import com.example.domain.model.AiAssistanceMode
import com.example.domain.model.AiDecision
import com.example.domain.model.AiInterventionLog
import com.example.domain.model.BibliographicFieldKeys
import com.example.domain.model.BibliographyGenerator
import com.example.domain.model.BibliographyResult
import com.example.domain.model.CitationInspectionIssue
import com.example.domain.model.CitationInspector
import com.example.domain.model.CitationStyle
import com.example.domain.model.ClarityLevel
import com.example.domain.model.ComparativeAnalysisOutput
import com.example.domain.model.ComparativeAnalysisSession
import com.example.domain.model.ComparativeOrchestrationReadiness
import com.example.domain.model.ComparativeResearchEngine
import com.example.domain.model.DegreeLevel
import com.example.domain.model.DiscoveryMethod
import com.example.domain.model.DocumentSection
import com.example.domain.model.DuplicateCheckResult
import com.example.domain.model.EngineAffiliation
import com.example.domain.model.ExternalConnectorPolicy
import com.example.domain.model.ExternalSearchTab
import com.example.domain.model.ExternalSourceCandidate
import com.example.domain.model.ExtractedGuidePage
import com.example.domain.model.filterByEngine
import com.example.domain.model.ExtractedGuideRule
import com.example.domain.model.ExtractedRuleCategory
import com.example.domain.model.ExtractedSourcePage
import com.example.domain.model.FieldOrigin
import com.example.domain.model.FootnoteAnchorEngine
import com.example.domain.model.FootnoteAnchorPosition
import com.example.domain.model.FootnoteRecord
import com.example.domain.model.GapAnalysisResult
import com.example.domain.model.GuideConflictDetector
import com.example.domain.model.GuideExtractionStatus
import com.example.domain.model.GuideRuleCategory
import com.example.domain.model.GuideScope
import com.example.domain.model.HeritageNumberingSystem
import com.example.domain.model.IslamicAnalysisSession
import com.example.domain.model.IslamicMadhhab
import com.example.domain.model.IslamicPassageLabel
import com.example.domain.model.IslamicResearchEngine
import com.example.domain.model.IslamicRetrievedHit
import com.example.domain.model.IslamicWorkGenre
import com.example.domain.model.LanguageIssueType
import com.example.domain.model.LanguageReviewOutput
import com.example.domain.model.LanguageStyleReviewEngine
import com.example.domain.model.LegalAnalysisSession
import com.example.domain.model.LegalRetrievedHit
import com.example.domain.model.LegalSourceClass
import com.example.domain.model.LegalTemporalStatus
import com.example.domain.model.MethodologyProfile
import com.example.domain.model.OutOfScopeNotice
import com.example.domain.model.OutlineLevel
import com.example.domain.model.OutlineNode
import com.example.domain.model.OutlineNodeStatus
import com.example.domain.model.PassageSearchHit
import com.example.domain.model.PreviousStudiesEngine
import com.example.domain.model.PreviousStudyComparisonTable
import com.example.domain.model.PreviousStudyRecord
import com.example.domain.model.ProjectStatus
import com.example.domain.model.ResearchLanguage
import com.example.domain.model.ResearchPassageEngine
import com.example.domain.model.ResearchProject
import com.example.domain.model.ResearchSource
import com.example.domain.model.RetrievalFilter
import com.example.domain.model.RetrievalSession
import com.example.domain.model.ReviewDimension
import com.example.domain.model.ReviewScope
import com.example.domain.model.ReviewSession
import com.example.domain.model.ReviewSuggestion
import com.example.domain.model.RevisionActionType
import com.example.domain.model.RevisionEntry
import com.example.domain.model.RuleApprovalStatus
import com.example.domain.model.RuleConflict
import com.example.domain.model.SearchBackend
import com.example.domain.model.SourceCategory
import com.example.domain.model.SourceDuplicateDetector
import com.example.domain.model.SourceExtractionStatus
import com.example.domain.model.SourcePage
import com.example.domain.model.SourcePassage
import com.example.domain.model.SourceRecord
import com.example.domain.model.SourceRole
import com.example.domain.model.SourceType
import com.example.domain.model.SourceVerificationStatus
import com.example.domain.model.SuggestionStatus
import com.example.domain.model.SupervisorNote
import com.example.domain.model.SupervisorNoteStatus
import com.example.domain.model.SupervisorNoteType
import com.example.domain.model.TunisianLegalEngine
import com.example.domain.model.UniversityGuideDocument
import com.example.domain.model.UniversityGuideRule
import com.example.data.export.PdfDocumentExporter
import com.example.data.export.WordDocxExporter
import com.example.domain.model.AcademicIntegrityEngine
import com.example.domain.model.AiInterventionSummary
import com.example.domain.model.AiInterventionType
import com.example.domain.model.ExportAppendix
import com.example.domain.model.ExportDocumentPayload
import com.example.domain.model.ExportFormat
import com.example.domain.model.ExportFormattingConfig
import com.example.domain.model.ExportGuideFormattingResolver
import com.example.domain.model.ExportRecord
import com.example.domain.model.ExportResult
import com.example.domain.model.ExportStatus
import com.example.domain.model.ExportValidationReport
import com.example.domain.model.IntegrityCheckRecord
import com.example.domain.model.IntegrityCheckType
import com.example.domain.model.IntegrityIssue
import com.example.domain.model.IntegrityReport
import com.example.domain.model.IntegritySeverity
import com.example.domain.model.IssueResolutionStatus
import com.example.domain.model.OwnershipQuestionAnswer
import com.example.domain.model.OwnershipTestRecord
import com.example.domain.model.ResearcherProfile
import com.example.domain.model.RevisionHistorySummary
import com.example.domain.model.SimilarityCandidate
import com.example.domain.model.toMethodologyProfile
import com.google.firebase.Timestamp
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

data class PendingUploadedSourceDraft(
    val storedFile: StoredSourceFile,
    val extractionOutcome: SourceTextExtractionOutcome?,
    val extractionErrorMessage: String?,
    val suggestedMetadata: ExtractedSourceMetadata,
    val draftRecord: SourceRecord,
    val extractedPages: List<ExtractedSourcePage>,
    val extractionMethodLabel: String
)

class WorkspaceViewModel(
    private val repository: ResearchRepository,
    private val aiService: RasheedAiService,
    private val currentUserId: String,
    private val projectId: String,
    private val savedStateHandle: SavedStateHandle? = null,
    private val localGuideStorage: LocalGuideStorage? = null,
    private val guideDocumentProcessor: GuideDocumentProcessor? = null,
    private val localSourceStorage: LocalSourceStorage? = null,
    private val sourceDocumentProcessor: SourceDocumentProcessor? = null
) : ViewModel() {

    val projectState: StateFlow<UiState<ResearchProject?>> =
        repository.observeProject(currentUserId, projectId)
            .asUiStateFlow(viewModelScope, TAG, "تعذر تحميل بيانات المشروع.")

    val outlineState: StateFlow<UiState<List<OutlineNode>>> =
        repository.observeOutlineNodes(currentUserId, projectId)
            .asUiStateFlow(viewModelScope, TAG, "تعذر تحميل الخطة العلمية.")

    val sectionsState: StateFlow<UiState<List<DocumentSection>>> =
        repository.observeSections(currentUserId, projectId)
            .asUiStateFlow(viewModelScope, TAG, "تعذر تحميل مقاطع المتن.")

    val revisionsState: StateFlow<UiState<List<RevisionEntry>>> =
        repository.observeRevisions(currentUserId, projectId)
            .asUiStateFlow(viewModelScope, TAG, "تعذر تحميل سجل الإصدارات.")

    private val legacySourcesState: StateFlow<UiState<List<ResearchSource>>> =
        repository.observeSources(currentUserId, projectId)
            .asUiStateFlow(viewModelScope, TAG, "تعذر تحميل المصادر والمراجع.")

    val sourceRecordsState: StateFlow<UiState<List<SourceRecord>>> =
        repository.observeSourceRecords(currentUserId, projectId)
            .asUiStateFlow(viewModelScope, TAG, "تعذر تحميل مكتبة المصادر والمراجع.")

    val islamicEngineExternalSources: StateFlow<List<SourceRecord>> =
        repository.observeSources(currentUserId, projectId, EngineAffiliation.ENGINE_ISLAMIC)
            .catch { emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val legalEngineExternalSources: StateFlow<List<SourceRecord>> =
        repository.observeSources(currentUserId, projectId, EngineAffiliation.ENGINE_LEGAL)
            .catch { emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val sourcesState: StateFlow<UiState<List<ResearchSource>>> =
        combine(legacySourcesState, sourceRecordsState) { legacyState, recordsState ->
            when {
                recordsState is UiState.Success -> {
                    val mapped = recordsState.data.map { it.toLegacyResearchSource() }
                    val legacyOnly = (legacyState as? UiState.Success)?.data.orEmpty()
                        .filter { legacy -> recordsState.data.none { it.resolvedSourceId() == legacy.id } }
                    UiState.Success(mapped + legacyOnly)
                }
                legacyState is UiState.Success -> legacyState
                recordsState is UiState.Error -> recordsState
                legacyState is UiState.Error -> legacyState
                else -> UiState.Loading
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UiState.Loading)

    private val _selectedSourceIdForViewer = MutableStateFlow<String?>(null)
    val selectedSourceIdForViewer: StateFlow<String?> = _selectedSourceIdForViewer.asStateFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val selectedSourcePagesState: StateFlow<UiState<List<SourcePage>>> =
        _selectedSourceIdForViewer
            .flatMapLatest { sourceId ->
                if (sourceId.isNullOrBlank()) {
                    flowOf(UiState.Success(emptyList()))
                } else {
                    repository.observeSourcePages(currentUserId, projectId, sourceId)
                        .asUiStateFlow(viewModelScope, TAG, "تعذر تحميل صفحات المصدر.")
                }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UiState.Success(emptyList()))

    private val _isProcessingSourceFile = MutableStateFlow(false)
    val isProcessingSourceFile: StateFlow<Boolean> = _isProcessingSourceFile.asStateFlow()

    private val _pendingUploadedSourceDraft = MutableStateFlow<PendingUploadedSourceDraft?>(null)
    val pendingUploadedSourceDraft: StateFlow<PendingUploadedSourceDraft?> = _pendingUploadedSourceDraft.asStateFlow()

    val supervisorNotesState: StateFlow<UiState<List<SupervisorNote>>> =
        repository.observeSupervisorNotes(currentUserId, projectId)
            .asUiStateFlow(viewModelScope, TAG, "تعذر تحميل ملاحظات المشرف.")

    val universityGuidesState: StateFlow<UiState<List<UniversityGuideDocument>>> =
        repository.observeUniversityGuides(currentUserId, projectId)
            .asUiStateFlow(viewModelScope, TAG, "تعذر تحميل أدلة الباحث الجامعي.")

    val extractedRulesState: StateFlow<UiState<List<ExtractedGuideRule>>> =
        repository.observeExtractedGuideRules(currentUserId, projectId)
            .asUiStateFlow(viewModelScope, TAG, "تعذر تحميل القواعد المستخرجة من الأدلة.")

    val detectedConflicts: StateFlow<List<RuleConflict>> =
        extractedRulesState.map { state ->
            val rules = (state as? UiState.Success)?.data.orEmpty()
            GuideConflictDetector.detectConflicts(rules)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val legacyGuideRulesState: StateFlow<UiState<List<UniversityGuideRule>>> =
        repository.observeGuideRules(currentUserId, projectId)
            .asUiStateFlow(viewModelScope, TAG, "تعذر تحميل قواعد دليل الباحث.")

    val guideRulesState: StateFlow<UiState<List<UniversityGuideRule>>> =
        combine(
            legacyGuideRulesState,
            extractedRulesState,
            detectedConflicts
        ) { legacyState, extractedState, conflicts ->
            val conflictRuleIds = conflicts.flatMap { listOf(it.firstRule.id, it.secondRule.id) }.toSet()
            when {
                extractedState is UiState.Success -> {
                    val extractedMapped = extractedState.data.map { rule ->
                        rule.toLegacyUniversityGuideRule(inConflict = rule.id in conflictRuleIds)
                    }
                    val legacyOnly = (legacyState as? UiState.Success)?.data.orEmpty()
                        .filter { legacy -> extractedState.data.none { it.id == legacy.id } }
                    UiState.Success(extractedMapped + legacyOnly)
                }
                legacyState is UiState.Success -> legacyState
                extractedState is UiState.Error -> extractedState
                legacyState is UiState.Error -> legacyState
                else -> UiState.Loading
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UiState.Loading)

    private val _isProcessingGuide = MutableStateFlow(false)
    val isProcessingGuide: StateFlow<Boolean> = _isProcessingGuide.asStateFlow()

    val aiLogsState: StateFlow<UiState<List<AiInterventionLog>>> =
        repository.observeAiLogs(currentUserId, projectId)
            .asUiStateFlow(viewModelScope, TAG, "تعذر تحميل سجل تدخل الذكاء الاصطناعي.")

    val footnotesState: StateFlow<UiState<List<FootnoteRecord>>> =
        repository.observeFootnotes(currentUserId, projectId)
            .asUiStateFlow(viewModelScope, TAG, "تعذر تحميل الهوامش العلمية.")

    private val _selectedCitationStyle = MutableStateFlow(CitationStyle.FOOTNOTE_CLASSIC)
    val selectedCitationStyle: StateFlow<CitationStyle> = _selectedCitationStyle.asStateFlow()

    val derivedBibliography: StateFlow<BibliographyResult> =
        combine(
            footnotesState,
            sourceRecordsState,
            _selectedCitationStyle
        ) { footnotesUi, sourcesUi, style ->
            val footnotes = (footnotesUi as? UiState.Success)?.data.orEmpty()
            val sources = (sourcesUi as? UiState.Success)?.data.orEmpty()
            BibliographyGenerator.generateBibliography(
                footnotes = footnotes,
                librarySources = sources,
                style = style
            )
        }.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            BibliographyResult(emptyList(), CitationStyle.FOOTNOTE_CLASSIC)
        )

    val citationInspectionIssues: StateFlow<List<CitationInspectionIssue>> =
        combine(
            sectionsState,
            footnotesState,
            sourceRecordsState,
            derivedBibliography
        ) { sectionsUi, footnotesUi, sourcesUi, bib ->
            val sections = (sectionsUi as? UiState.Success)?.data.orEmpty()
            val footnotes = (footnotesUi as? UiState.Success)?.data.orEmpty()
            val sources = (sourcesUi as? UiState.Success)?.data.orEmpty()
            CitationInspector.inspect(
                sections = sections,
                footnotes = footnotes,
                librarySources = sources,
                bibliography = bib
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activeGuideCitationRules: StateFlow<List<UniversityGuideRule>> =
        guideRulesState.map { state ->
            val rules = (state as? UiState.Success)?.data.orEmpty()
            rules.filter {
                it.confirmedByResearcher &&
                    it.categoryEnum().name in listOf("CITATIONS", "BIBLIOGRAPHY")
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _selectedSectionId = MutableStateFlow<String?>(null)
    val selectedSectionId: StateFlow<String?> = _selectedSectionId.asStateFlow()

    private val _unsavedSectionDrafts = MutableStateFlow(
        savedStateHandle?.get<HashMap<String, String>>(KEY_UNSAVED_DRAFTS)?.toMap() ?: emptyMap()
    )
    val unsavedSectionDrafts: StateFlow<Map<String, String>> = _unsavedSectionDrafts.asStateFlow()

    private val _sectionCursorOffsets = MutableStateFlow<Map<String, Int>>(emptyMap())
    val sectionCursorOffsets: StateFlow<Map<String, Int>> = _sectionCursorOffsets.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    private val _problematicReviewState =
        MutableStateFlow<AiActionState<ProblematicReviewResult>>(AiActionState.Idle)
    val problematicReviewState: StateFlow<AiActionState<ProblematicReviewResult>> =
        _problematicReviewState.asStateFlow()

    private val _paragraphReviewState =
        MutableStateFlow<AiActionState<ParagraphSuggestionResult>>(AiActionState.Idle)
    val paragraphReviewState: StateFlow<AiActionState<ParagraphSuggestionResult>> =
        _paragraphReviewState.asStateFlow()

    private val _exploratoryDraftState =
        MutableStateFlow<AiActionState<ExploratoryDraftResult>>(AiActionState.Idle)
    val exploratoryDraftState: StateFlow<AiActionState<ExploratoryDraftResult>> =
        _exploratoryDraftState.asStateFlow()

    // --- Prompt 4: Passage Indexing, 3-Backend Retrieval & Evidence-Grounded RAG ---

    @OptIn(ExperimentalCoroutinesApi::class)
    val projectPassagesState: StateFlow<UiState<List<SourcePassage>>> =
        sourceRecordsState
            .flatMapLatest { recordsUi ->
                when (recordsUi) {
                    is UiState.Loading -> flowOf(UiState.Loading)
                    is UiState.Error -> flowOf(UiState.Error(recordsUi.message))
                    is UiState.Success -> {
                        val pathASources = recordsUi.data.filter {
                            val method = it.discoveryMethodEnum()
                            (method == DiscoveryMethod.UPLOADED_FILE || method == DiscoveryMethod.EXTERNAL_URL) &&
                                it.resolvedSourceId().isNotBlank()
                        }
                        if (pathASources.isEmpty()) {
                            flowOf(UiState.Success(emptyList()))
                        } else {
                            combine(
                                pathASources.map { src ->
                                    repository.observeSourcePassages(
                                        currentUserId,
                                        projectId,
                                        src.resolvedSourceId()
                                    )
                                }
                            ) { passageLists ->
                                UiState.Success(passageLists.flatMap { it }) as UiState<List<SourcePassage>>
                            }
                        }
                    }
                }
            }
            .catch { emit(UiState.Error("تعذر تحميل المقاطع المفهرسة للمصادر.")) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UiState.Loading)

    val retrievalSessionsState: StateFlow<UiState<List<RetrievalSession>>> =
        repository.observeRetrievalSessions(currentUserId, projectId)
            .asUiStateFlow(viewModelScope, TAG, "تعذر تحميل سجل جلسات البحث والاسترجاع.")

    private val _retrievalFilter = MutableStateFlow(RetrievalFilter())
    val retrievalFilter: StateFlow<RetrievalFilter> = _retrievalFilter.asStateFlow()

    private val _selectedSearchBackend = MutableStateFlow(SearchBackend.KEYWORD)
    val selectedSearchBackend: StateFlow<SearchBackend> = _selectedSearchBackend.asStateFlow()

    private val _lastRetrievalQuery = MutableStateFlow("")
    val lastRetrievalQuery: StateFlow<String> = _lastRetrievalQuery.asStateFlow()

    private val _searchHits = MutableStateFlow<List<PassageSearchHit>>(emptyList())
    val searchHits: StateFlow<List<PassageSearchHit>> = _searchHits.asStateFlow()

    private val _acceptedPassageIds = MutableStateFlow<Set<String>>(emptySet())
    val acceptedPassageIds: StateFlow<Set<String>> = _acceptedPassageIds.asStateFlow()

    private val _rejectedPassageIds = MutableStateFlow<Set<String>>(emptySet())
    val rejectedPassageIds: StateFlow<Set<String>> = _rejectedPassageIds.asStateFlow()

    private val _ragAnalysisState =
        MutableStateFlow<AiActionState<RagAnalysisResult>>(AiActionState.Idle)
    val ragAnalysisState: StateFlow<AiActionState<RagAnalysisResult>> =
        _ragAnalysisState.asStateFlow()

    private val _isIndexingPassages = MutableStateFlow(false)
    val isIndexingPassages: StateFlow<Boolean> = _isIndexingPassages.asStateFlow()

    private val _isSearchingPassages = MutableStateFlow(false)
    val isSearchingPassages: StateFlow<Boolean> = _isSearchingPassages.asStateFlow()

    // --- Prompt 5: Tunisian Legal Research Engine ---

    val legalAnalysesState: StateFlow<UiState<List<LegalAnalysisSession>>> =
        repository.observeLegalAnalyses(currentUserId, projectId)
            .asUiStateFlow(viewModelScope, TAG, "تعذّر تحميل سجل التحليلات القانونية التونسية.")

    private val _legalSourceClassFilter = MutableStateFlow<LegalSourceClass?>(null)
    val legalSourceClassFilter: StateFlow<LegalSourceClass?> = _legalSourceClassFilter.asStateFlow()

    private val _legalTemporalStatusFilter = MutableStateFlow<LegalTemporalStatus?>(null)
    val legalTemporalStatusFilter: StateFlow<LegalTemporalStatus?> = _legalTemporalStatusFilter.asStateFlow()

    private val _lastLegalQuestion = MutableStateFlow("")
    val lastLegalQuestion: StateFlow<String> = _lastLegalQuestion.asStateFlow()

    private val _legalRetrievedHits = MutableStateFlow<List<LegalRetrievedHit>>(emptyList())
    val legalRetrievedHits: StateFlow<List<LegalRetrievedHit>> = _legalRetrievedHits.asStateFlow()

    private val _legalAcceptedPassageIds = MutableStateFlow<Set<String>>(emptySet())
    val legalAcceptedPassageIds: StateFlow<Set<String>> = _legalAcceptedPassageIds.asStateFlow()

    private val _legalRejectedPassageIds = MutableStateFlow<Set<String>>(emptySet())
    val legalRejectedPassageIds: StateFlow<Set<String>> = _legalRejectedPassageIds.asStateFlow()

    private val _legalAnalysisState =
        MutableStateFlow<AiActionState<LegalAnalysisResult>>(AiActionState.Idle)
    val legalAnalysisState: StateFlow<AiActionState<LegalAnalysisResult>> =
        _legalAnalysisState.asStateFlow()

    private val _isSearchingLegal = MutableStateFlow(false)
    val isSearchingLegal: StateFlow<Boolean> = _isSearchingLegal.asStateFlow()

    // --- Prompt 6: Islamic Studies & Fiqh Research Engine (SEPARATE from Tunisian Legal Engine) ---

    val islamicAnalysesState: StateFlow<UiState<List<IslamicAnalysisSession>>> =
        repository.observeIslamicAnalyses(currentUserId, projectId)
            .asUiStateFlow(viewModelScope, TAG, "تعذّر تحميل سجل تحليلات العلوم الإسلامية.")

    private val _selectedMadhhabFilters = MutableStateFlow<Set<IslamicMadhhab>>(emptySet())
    val selectedMadhhabFilters: StateFlow<Set<IslamicMadhhab>> = _selectedMadhhabFilters.asStateFlow()

    private val _selectedWorkGenreFilter = MutableStateFlow<IslamicWorkGenre?>(null)
    val selectedWorkGenreFilter: StateFlow<IslamicWorkGenre?> = _selectedWorkGenreFilter.asStateFlow()

    private val _visibleIslamicLabels = MutableStateFlow(IslamicPassageLabel.entries.toSet())
    val visibleIslamicLabels: StateFlow<Set<IslamicPassageLabel>> = _visibleIslamicLabels.asStateFlow()

    private val _lastIslamicQuestion = MutableStateFlow("")
    val lastIslamicQuestion: StateFlow<String> = _lastIslamicQuestion.asStateFlow()

    private val _islamicRetrievedHits = MutableStateFlow<List<IslamicRetrievedHit>>(emptyList())
    val islamicRetrievedHits: StateFlow<List<IslamicRetrievedHit>> = _islamicRetrievedHits.asStateFlow()

    private val _islamicAcceptedPassageIds = MutableStateFlow<Set<String>>(emptySet())
    val islamicAcceptedPassageIds: StateFlow<Set<String>> = _islamicAcceptedPassageIds.asStateFlow()

    private val _islamicRejectedPassageIds = MutableStateFlow<Set<String>>(emptySet())
    val islamicRejectedPassageIds: StateFlow<Set<String>> = _islamicRejectedPassageIds.asStateFlow()

    private val _islamicAnalysisState =
        MutableStateFlow<AiActionState<IslamicAnalysisResult>>(AiActionState.Idle)
    val islamicAnalysisState: StateFlow<AiActionState<IslamicAnalysisResult>> =
        _islamicAnalysisState.asStateFlow()

    private val _isSearchingIslamic = MutableStateFlow(false)
    val isSearchingIslamic: StateFlow<Boolean> = _isSearchingIslamic.asStateFlow()

    // --- Prompt 12: External Source Connectors (Domain-Restricted Search & URL Context Import) ---

    private val _selectedExternalTab = MutableStateFlow(ExternalSearchTab.ISLAMIC)
    val selectedExternalTab: StateFlow<ExternalSearchTab> = _selectedExternalTab.asStateFlow()

    private val _islamicExternalQuery = MutableStateFlow("")
    val islamicExternalQuery: StateFlow<String> = _islamicExternalQuery.asStateFlow()

    private val _legalExternalQuery = MutableStateFlow("")
    val legalExternalQuery: StateFlow<String> = _legalExternalQuery.asStateFlow()

    private val _islamicExternalCandidates = MutableStateFlow<List<ExternalSourceCandidate>>(emptyList())
    val islamicExternalCandidates: StateFlow<List<ExternalSourceCandidate>> =
        _islamicExternalCandidates.asStateFlow()

    private val _legalExternalCandidates = MutableStateFlow<List<ExternalSourceCandidate>>(emptyList())
    val legalExternalCandidates: StateFlow<List<ExternalSourceCandidate>> =
        _legalExternalCandidates.asStateFlow()

    private val _isSearchingExternalTab = MutableStateFlow<ExternalSearchTab?>(null)
    val isSearchingExternalTab: StateFlow<ExternalSearchTab?> = _isSearchingExternalTab.asStateFlow()

    private val _importingExternalCandidateId = MutableStateFlow<String?>(null)
    val importingExternalCandidateId: StateFlow<String?> = _importingExternalCandidateId.asStateFlow()

    private val _externalSearchError = MutableStateFlow<String?>(null)
    val externalSearchError: StateFlow<String?> = _externalSearchError.asStateFlow()

    private val _externalImportError = MutableStateFlow<String?>(null)
    val externalImportError: StateFlow<String?> = _externalImportError.asStateFlow()

    private val _importedCandidateUrls = MutableStateFlow<Set<String>>(emptySet())
    val importedCandidateUrls: StateFlow<Set<String>> = _importedCandidateUrls.asStateFlow()

    // --- Prompt 7 Part A: Previous Studies & Gated Research Gap Analysis (الباب 13) ---

    val previousStudiesState: StateFlow<UiState<List<PreviousStudyRecord>>> =
        repository.observePreviousStudies(currentUserId, projectId)
            .asUiStateFlow(viewModelScope, TAG, "تعذّر تحميل سجل الدراسات السابقة.")

    private val _previousStudyTableConclusion = MutableStateFlow("")
    val previousStudyTableConclusion: StateFlow<String> = _previousStudyTableConclusion.asStateFlow()

    val previousStudyComparisonTable: StateFlow<PreviousStudyComparisonTable> =
        combine(previousStudiesState, _previousStudyTableConclusion) { studiesUi, conclusion ->
            val studies = (studiesUi as? UiState.Success)?.data.orEmpty()
            PreviousStudiesEngine.buildComparisonTable(studies, conclusion)
        }.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            PreviousStudiesEngine.buildComparisonTable(emptyList(), "")
        )

    private val _minGapAnalysisStudies =
        MutableStateFlow(PreviousStudiesEngine.DEFAULT_MIN_FULLTEXT_STUDIES)
    val minGapAnalysisStudies: StateFlow<Int> = _minGapAnalysisStudies.asStateFlow()

    private val _gapAnalysisState =
        MutableStateFlow<AiActionState<com.example.domain.model.GapAnalysisResult>>(AiActionState.Idle)
    val gapAnalysisState: StateFlow<AiActionState<com.example.domain.model.GapAnalysisResult>> =
        _gapAnalysisState.asStateFlow()

    // --- Prompt 7 Part B: Comparative Research Orchestration (الباب 16) ---

    val comparativeAnalysesState: StateFlow<UiState<List<ComparativeAnalysisSession>>> =
        repository.observeComparativeAnalyses(currentUserId, projectId)
            .asUiStateFlow(viewModelScope, TAG, "تعذّر تحميل جلسات البحث المقارن.")

    private val _selectedLegalSessionForComparison = MutableStateFlow<LegalAnalysisSession?>(null)
    val selectedLegalSessionForComparison: StateFlow<LegalAnalysisSession?> =
        _selectedLegalSessionForComparison.asStateFlow()

    private val _selectedIslamicSessionForComparison = MutableStateFlow<IslamicAnalysisSession?>(null)
    val selectedIslamicSessionForComparison: StateFlow<IslamicAnalysisSession?> =
        _selectedIslamicSessionForComparison.asStateFlow()

    val comparativeReadiness: StateFlow<ComparativeOrchestrationReadiness> =
        combine(
            _selectedLegalSessionForComparison,
            _selectedIslamicSessionForComparison
        ) { legalSession, islamicSession ->
            ComparativeResearchEngine.checkOrchestrationReadiness(legalSession, islamicSession)
        }.stateIn(
            viewModelScope,
            SharingStarted.Eagerly,
            ComparativeResearchEngine.checkOrchestrationReadiness(null, null)
        )

    private val _comparativeAnalysisState =
        MutableStateFlow<AiActionState<ComparativeAnalysisOutput>>(AiActionState.Idle)
    val comparativeAnalysisState: StateFlow<AiActionState<ComparativeAnalysisOutput>> =
        _comparativeAnalysisState.asStateFlow()

    // --- Prompt 8a: Academic Language & Style Review (Part A ONLY) ---

    val reviewSuggestionsState: StateFlow<UiState<List<ReviewSuggestion>>> =
        repository.observeReviewSuggestions(currentUserId, projectId)
            .asUiStateFlow(viewModelScope, TAG, "تعذّر تحميل مقترحات المراجعة اللغوية.")

    val reviewSessionsState: StateFlow<UiState<List<ReviewSession>>> =
        repository.observeReviewSessions(currentUserId, projectId)
            .asUiStateFlow(viewModelScope, TAG, "تعذّر تحميل سجل جلسات المراجعة اللغوية.")

    private val _localReviewSuggestions = MutableStateFlow<List<ReviewSuggestion>>(emptyList())
    private val _localReviewSessions = MutableStateFlow<List<ReviewSession>>(emptyList())

    val activeLanguageSuggestions: StateFlow<List<ReviewSuggestion>> =
        combine(reviewSuggestionsState, _localReviewSuggestions) { remoteUi, localList ->
            val remote = (remoteUi as? UiState.Success)?.data.orEmpty()
            val mergedById = linkedMapOf<String, ReviewSuggestion>()
            remote.forEach { mergedById[it.resolvedSuggestionId()] = it }
            localList.forEach { localItem ->
                val id = localItem.resolvedSuggestionId()
                if (!mergedById.containsKey(id)) {
                    mergedById[id] = localItem
                }
            }
            mergedById.values.toList()
        }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val activeReviewSessions: StateFlow<List<ReviewSession>> =
        combine(reviewSessionsState, _localReviewSessions) { remoteUi, localList ->
            val remote = (remoteUi as? UiState.Success)?.data.orEmpty()
            val mergedById = linkedMapOf<String, ReviewSession>()
            remote.forEach { mergedById[it.resolvedSessionId()] = it }
            localList.forEach { localItem ->
                val id = localItem.resolvedSessionId()
                if (!mergedById.containsKey(id)) {
                    mergedById[id] = localItem
                }
            }
            mergedById.values.toList()
        }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val _selectedLanguageScope = MutableStateFlow(ReviewScope.SECTION)
    val selectedLanguageScope: StateFlow<ReviewScope> = _selectedLanguageScope.asStateFlow()

    private val _selectedReviewDimension = MutableStateFlow(ReviewDimension.LANGUAGE)
    val selectedReviewDimension: StateFlow<ReviewDimension> = _selectedReviewDimension.asStateFlow()

    private val _languageReviewOutOfScopeNotices = MutableStateFlow<List<OutOfScopeNotice>>(emptyList())
    val languageReviewOutOfScopeNotices: StateFlow<List<OutOfScopeNotice>> =
        _languageReviewOutOfScopeNotices.asStateFlow()

    private val _languageReviewState =
        MutableStateFlow<AiActionState<LanguageReviewOutput>>(AiActionState.Idle)
    val languageReviewState: StateFlow<AiActionState<LanguageReviewOutput>> =
        _languageReviewState.asStateFlow()

    private val _academicReviewState =
        MutableStateFlow<AiActionState<LanguageReviewOutput>>(AiActionState.Idle)
    val academicReviewState: StateFlow<AiActionState<LanguageReviewOutput>> =
        _academicReviewState.asStateFlow()

    // --- Prompt 9: Academic Integrity & Research Transparency (الباب 18) ---

    val integrityChecksState: StateFlow<UiState<List<IntegrityCheckRecord>>> =
        repository.observeIntegrityChecks(currentUserId, projectId)
            .asUiStateFlow(viewModelScope, TAG, "تعذّر تحميل سجل فحوصات النزاهة العلمية.")

    val integrityIssuesState: StateFlow<UiState<List<IntegrityIssue>>> =
        repository.observeIntegrityIssues(currentUserId, projectId)
            .asUiStateFlow(viewModelScope, TAG, "تعذّر تحميل تنبيهات التوثيق والنزاهة.")

    val similarityCandidatesState: StateFlow<UiState<List<SimilarityCandidate>>> =
        repository.observeSimilarityCandidates(currentUserId, projectId)
            .asUiStateFlow(viewModelScope, TAG, "تعذّر تحميل نتائج فحص التقارب النصي.")

    val ownershipTestsState: StateFlow<UiState<List<OwnershipTestRecord>>> =
        repository.observeOwnershipTests(currentUserId, projectId)
            .asUiStateFlow(viewModelScope, TAG, "تعذّر تحميل سجلات اختبار استيعاب الباحث.")

    private val _localIntegrityChecks = MutableStateFlow<List<IntegrityCheckRecord>>(emptyList())
    private val _localIntegrityIssues = MutableStateFlow<List<IntegrityIssue>>(emptyList())
    private val _localSimilarityCandidates = MutableStateFlow<List<SimilarityCandidate>>(emptyList())
    private val _localOwnershipTests = MutableStateFlow<List<OwnershipTestRecord>>(emptyList())
    private val _localAiLogs = MutableStateFlow<List<AiInterventionLog>>(emptyList())

    private val _localSimilarityThresholdOverride = MutableStateFlow<Double?>(null)
    private val _localCommonPhrasesOverride = MutableStateFlow<List<String>?>(null)
    private val _localExcludedSourcesOverride = MutableStateFlow<List<String>?>(null)

    val activeIntegrityChecks: StateFlow<List<IntegrityCheckRecord>> =
        combine(integrityChecksState, _localIntegrityChecks) { remoteUi, localList ->
            val remote = (remoteUi as? UiState.Success)?.data.orEmpty()
            mergeById(localList, remote) { it.resolvedCheckId() }
        }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val activeIntegrityIssues: StateFlow<List<IntegrityIssue>> =
        combine(integrityIssuesState, _localIntegrityIssues) { remoteUi, localList ->
            val remote = (remoteUi as? UiState.Success)?.data.orEmpty()
            mergeById(localList, remote) { it.resolvedIssueId() }
        }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val activeSimilarityCandidates: StateFlow<List<SimilarityCandidate>> =
        combine(similarityCandidatesState, _localSimilarityCandidates) { remoteUi, localList ->
            val remote = (remoteUi as? UiState.Success)?.data.orEmpty()
            mergeById(localList, remote) { it.resolvedCandidateId() }
                .sortedByDescending { it.similarityScore }
        }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val activeOwnershipTests: StateFlow<List<OwnershipTestRecord>> =
        combine(ownershipTestsState, _localOwnershipTests) { remoteUi, localList ->
            val remote = (remoteUi as? UiState.Success)?.data.orEmpty()
            mergeById(localList, remote) { it.resolvedTestId() }
        }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val activeAiLogs: StateFlow<List<AiInterventionLog>> =
        combine(aiLogsState, _localAiLogs) { remoteUi, localList ->
            val remote = (remoteUi as? UiState.Success)?.data.orEmpty()
            mergeById(localList, remote) { it.resolvedInterventionId() }
        }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val _integrityReportState = MutableStateFlow<IntegrityReport?>(null)
    val integrityReportState: StateFlow<IntegrityReport?> = _integrityReportState.asStateFlow()

    private val _selectedSimilarityCandidateForComparison = MutableStateFlow<SimilarityCandidate?>(null)
    val selectedSimilarityCandidateForComparison: StateFlow<SimilarityCandidate?> =
        _selectedSimilarityCandidateForComparison.asStateFlow()

    private val _isRunningIntegrityCheck = MutableStateFlow(false)
    val isRunningIntegrityCheck: StateFlow<Boolean> = _isRunningIntegrityCheck.asStateFlow()

    // --- Prompt 10: Final Export System (Word DOCX + PDF) ---

    private val researcherProfileState: StateFlow<ResearcherProfile?> =
        repository.observeProfile(currentUserId)
            .catch { emit(null) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val exportsState: StateFlow<UiState<List<ExportRecord>>> =
        repository.observeExports(currentUserId, projectId)
            .asUiStateFlow(viewModelScope, TAG, "تعذّر تحميل سجل الإخراج النهائي.")

    private val _localExports = MutableStateFlow<List<ExportRecord>>(emptyList())

    val activeExports: StateFlow<List<ExportRecord>> =
        combine(exportsState, _localExports) { remoteUi, localList ->
            val remote = (remoteUi as? UiState.Success)?.data.orEmpty()
            mergeById(localList, remote) { it.resolvedExportId() }
                .sortedByDescending { it.documentVersion }
        }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val activeExportFormattingConfig: StateFlow<ExportFormattingConfig> =
        combine(extractedRulesState, legacyGuideRulesState) { extractedUi, legacyUi ->
            val extracted = (extractedUi as? UiState.Success)?.data.orEmpty()
            val legacy = (legacyUi as? UiState.Success)?.data.orEmpty()
            ExportGuideFormattingResolver.resolve(extractedRules = extracted, legacyRules = legacy)
        }.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000L),
            ExportGuideFormattingResolver.resolve()
        )

    private val _latestExportResult = MutableStateFlow<ExportResult?>(null)
    val latestExportResult: StateFlow<ExportResult?> = _latestExportResult.asStateFlow()

    private val _isExporting = MutableStateFlow(false)
    val isExporting: StateFlow<Boolean> = _isExporting.asStateFlow()

    fun clearFeedback() {
        _message.value = null
        _error.value = null
    }

    fun selectSection(sectionId: String?) {
        _selectedSectionId.value = sectionId
        _paragraphReviewState.value = AiActionState.Idle
        _exploratoryDraftState.value = AiActionState.Idle
    }

    fun updateSectionDraft(sectionId: String, content: String) {
        val updated = _unsavedSectionDrafts.value + (sectionId to content)
        persistUnsavedDrafts(updated)
    }

    fun updateSectionCursorOffset(sectionId: String, offset: Int) {
        _sectionCursorOffsets.value = _sectionCursorOffsets.value + (sectionId to offset.coerceAtLeast(0))
    }

    private fun clearSectionDraftIfMatches(sectionId: String, savedContent: String? = null) {
        val current = _unsavedSectionDrafts.value
        if (!current.containsKey(sectionId)) return
        if (savedContent == null || current[sectionId] == savedContent) {
            persistUnsavedDrafts(current - sectionId)
        }
    }

    private fun persistUnsavedDrafts(updated: Map<String, String>) {
        _unsavedSectionDrafts.value = updated
        savedStateHandle?.set(KEY_UNSAVED_DRAFTS, HashMap(updated))
    }

    fun updateProjectStatus(status: ProjectStatus) {
        viewModelScope.launch {
            repository.updateProjectFields(
                currentUserId,
                projectId,
                mapOf("status" to status.name)
            ).onFailure {
                _error.value = it.localizedMessage ?: "تعذر تحديث حالة المشروع."
            }
        }
    }

    fun updateMethodology(
        primaryMethodology: String,
        secondaryRaw: String,
        legalSystemOrMadhhab: String,
        methodologyNotes: String
    ) {
        val cleanPrimary = primaryMethodology.trim()
        if (cleanPrimary.isEmpty() || cleanPrimary.length > 120) {
            _error.value = "يرجى إدخال المنهج الرئيسي (حتى 120 حرفاً)."
            return
        }
        val secondaryList = secondaryRaw.split("،", ",", "\n")
            .map { it.trim().take(120) }
            .filter { it.isNotEmpty() }
            .take(6)

        viewModelScope.launch {
            _isBusy.value = true
            repository.updateProjectFields(
                currentUserId,
                projectId,
                mapOf(
                    "primaryMethodology" to cleanPrimary,
                    "secondaryMethodologies" to secondaryList,
                    "legalSystemOrMadhhab" to legalSystemOrMadhhab.trim().take(160),
                    "methodologyNotes" to methodologyNotes.trim().take(3000)
                )
            ).onSuccess {
                _message.value = "تم تحديث بطاقة الهوية المنهجية."
            }.onFailure {
                _error.value = it.localizedMessage ?: "تعذر حفظ التعديلات المنهجية."
            }
            _isBusy.value = false
        }
    }

    // --- Outline ---

    fun addOutlineNode(level: OutlineLevel, title: String, orderIndex: Long, notes: String) {
        if (title.trim().isEmpty()) {
            _error.value = "يرجى إدخال عنوان العنصر."
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            repository.addOutlineNode(currentUserId, projectId, level, title, orderIndex, notes)
                .onSuccess { _message.value = "تمت إضافة العنصر إلى الخطة العلمية." }
                .onFailure { _error.value = it.localizedMessage ?: "تعذر إضافة عنصر الخطة." }
            _isBusy.value = false
        }
    }

    fun updateOutlineNodeStatus(node: OutlineNode, status: OutlineNodeStatus) {
        viewModelScope.launch {
            repository.updateOutlineNode(
                currentUserId,
                projectId,
                node.id,
                node.title,
                node.levelEnum(),
                status,
                node.orderIndex,
                node.notes
            ).onFailure {
                _error.value = it.localizedMessage ?: "تعذر تحديث حالة عنصر الخطة."
            }
        }
    }

    fun updateOutlineNodeTitle(node: OutlineNode, newTitle: String) {
        val cleanTitle = newTitle.trim()
        if (cleanTitle.isEmpty() || cleanTitle.length > 240) {
            _error.value = "يرجى إدخال عنوان صحيح لعنصر الخطة (بين 1 و240 حرفاً)."
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            repository.updateOutlineNode(
                userId = currentUserId,
                projectId = projectId,
                nodeId = node.id,
                title = cleanTitle,
                level = node.levelEnum(),
                status = node.statusEnum(),
                orderIndex = node.orderIndex,
                notes = node.notes
            ).onSuccess {
                _message.value = "تم تحديث عنوان عنصر الخطة."
            }.onFailure {
                _error.value = it.localizedMessage ?: "تعذر تحديث عنوان عنصر الخطة."
            }
            _isBusy.value = false
        }
    }

    fun moveOutlineNodeUp(node: OutlineNode) {
        moveOutlineNode(node.id, direction = -1)
    }

    fun moveOutlineNodeDown(node: OutlineNode) {
        moveOutlineNode(node.id, direction = 1)
    }

    private fun moveOutlineNode(nodeId: String, direction: Int) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val currentNodes = runCatching {
                    repository.observeOutlineNodes(currentUserId, projectId).first()
                }.getOrElse {
                    (outlineState.value as? UiState.Success)?.data.orEmpty()
                }.sortedBy { it.orderIndex }

                val index = currentNodes.indexOfFirst { it.id == nodeId }
                if (index < 0) return@launch
                val targetIndex = index + direction
                if (targetIndex !in currentNodes.indices) return@launch

                val reordered = currentNodes.toMutableList()
                val moved = reordered.removeAt(index)
                reordered.add(targetIndex, moved)

                var failedError: Throwable? = null
                reordered.forEachIndexed { idx, item ->
                    val targetOrder = idx.toLong()
                    if (item.orderIndex != targetOrder || item.id == moved.id || item.id == currentNodes[targetIndex].id) {
                        val result = repository.updateOutlineNode(
                            userId = currentUserId,
                            projectId = projectId,
                            nodeId = item.id,
                            title = item.title,
                            level = item.levelEnum(),
                            status = item.statusEnum(),
                            orderIndex = targetOrder,
                            notes = item.notes
                        )
                        if (result.isFailure && failedError == null) {
                            failedError = result.exceptionOrNull()
                        }
                    }
                }
                val err = failedError
                if (err != null) {
                    _error.value = err.localizedMessage ?: "تعذر إعادة ترتيب عناصر الخطة."
                } else {
                    _message.value = "تم تحديث ترتيب عنصر الخطة."
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun deleteOutlineNode(nodeId: String) {
        viewModelScope.launch {
            repository.deleteOutlineNode(currentUserId, projectId, nodeId)
                .onSuccess { _message.value = "تم حذف العنصر من الخطة (دون حذف أي متن مكتوب)." }
                .onFailure { _error.value = it.localizedMessage ?: "تعذر حذف العنصر." }
        }
    }

    fun openOrCreateSectionForNode(node: OutlineNode, existingSections: List<DocumentSection>) {
        val existing = existingSections.firstOrNull { it.outlineNodeId == node.id }
        if (existing != null) {
            _selectedSectionId.value = existing.id
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            repository.createSection(
                userId = currentUserId,
                projectId = projectId,
                title = "${node.levelEnum().labelAr}: ${node.title}",
                content = "",
                outlineNodeId = node.id
            ).onSuccess { secId ->
                _selectedSectionId.value = secId
                _message.value = "تم إنشاء مقطع تحرير مرتبط بعنصر الخطة."
            }.onFailure {
                _error.value = it.localizedMessage ?: "تعذر إنشاء مقطع التحرير."
            }
            _isBusy.value = false
        }
    }

    // --- Manuscript Sections & Revisions ---

    fun createSection(title: String) {
        if (title.trim().isEmpty()) {
            _error.value = "يرجى إدخال عنوان المبحث أو المطلب."
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            repository.createSection(currentUserId, projectId, title)
                .onSuccess { newId ->
                    _selectedSectionId.value = newId
                    _message.value = "تم إنشاء المقطع النصي."
                }
                .onFailure { _error.value = it.localizedMessage ?: "تعذر إنشاء المقطع." }
            _isBusy.value = false
        }
    }

    fun saveSectionDraft(
        section: DocumentSection,
        newContent: String,
        actionType: RevisionActionType = RevisionActionType.MANUAL,
        changeReason: String = "حفظ تعديلات الباحث"
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.saveSectionWithRevision(
                userId = currentUserId,
                projectId = projectId,
                section = section,
                newContent = newContent,
                actionType = actionType,
                changeReason = changeReason
            ).onSuccess {
                clearSectionDraftIfMatches(section.id, newContent)
                syncSectionFootnotesAfterContentChange(section.id, newContent)
                _message.value = "تم حفظ المتن وتسجيل نسخة جديدة في سجل الإصدارات."
            }.onFailure {
                _error.value = it.localizedMessage ?: "تعذر حفظ المتن."
            }
            _isBusy.value = false
        }
    }

    fun restoreRevision(section: DocumentSection, revision: RevisionEntry) {
        viewModelScope.launch {
            _isBusy.value = true
            val restoredText = revision.previousContent.ifBlank { revision.newContent }
            repository.saveSectionWithRevision(
                userId = currentUserId,
                projectId = projectId,
                section = section,
                newContent = restoredText,
                actionType = RevisionActionType.RESTORE,
                changeReason = "استعادة نسخة سابقة (${revision.changeReason})"
            ).onSuccess {
                clearSectionDraftIfMatches(section.id)
                syncSectionFootnotesAfterContentChange(section.id, restoredText)
                _message.value = "تمت استعادة النسخة السابقة وحفظها في السجل."
            }.onFailure {
                _error.value = it.localizedMessage ?: "تعذر استعادة النسخة."
            }
            _isBusy.value = false
        }
    }

    // --- Structured Footnotes & Citations (Prompt 3) ---

    fun setCitationStyle(style: CitationStyle) {
        _selectedCitationStyle.value = style
    }

    fun insertFootnoteAtCursor(
        section: DocumentSection,
        currentDraft: String,
        cursorOffset: Int,
        footnoteText: String,
        sourceId: String? = null,
        citedPage: Long? = null,
        manualSourceEntry: String? = null,
        isManualUnverified: Boolean = false,
        onInserted: (newText: String, newCursor: Int, footnoteId: String) -> Unit = { _, _, _ -> }
    ) {
        val cleanSourceId = sourceId?.trim()?.takeIf { it.isNotEmpty() }
        val cleanManual = manualSourceEntry?.trim()?.takeIf { it.isNotEmpty() }
        val cleanNote = footnoteText.trim()
        if (cleanSourceId == null && cleanManual == null && cleanNote.isEmpty()) {
            _error.value = "يرجى كتابة نص الهامش أو ربطه بمصدر."
            return
        }

        val footnoteId = "fn_${UUID.randomUUID().toString().replace("-", "").take(12)}"
        val (updatedText, newCursor) = FootnoteAnchorEngine.insertMarkerAt(
            content = currentDraft,
            cursorOffset = cursorOffset,
            footnoteId = footnoteId
        )
        val anchors = FootnoteAnchorEngine.parseAnchors(updatedText)
        val insertedAnchor = anchors.firstOrNull { it.footnoteId == footnoteId }
        val anchorPosition = FootnoteAnchorPosition(
            paragraphIndex = insertedAnchor?.paragraphIndex ?: 0L,
            charOffset = insertedAnchor?.charOffset ?: cursorOffset.toLong().coerceAtLeast(0L),
            orderIndex = insertedAnchor?.orderIndex ?: 0L
        )

        updateSectionDraft(section.id, updatedText)
        onInserted(updatedText, newCursor, footnoteId)

        val record = FootnoteRecord(
            id = footnoteId,
            footnoteId = footnoteId,
            userId = currentUserId,
            projectId = projectId,
            sectionId = section.id,
            anchorPosition = anchorPosition,
            renumberVersion = 1L,
            footnoteText = cleanNote,
            sourceId = cleanSourceId,
            citedPage = citedPage?.takeIf { it > 0L },
            citationFormat = _selectedCitationStyle.value.name,
            manualSourceEntry = cleanManual,
            isManualUnverified = isManualUnverified && cleanSourceId == null
        )

        viewModelScope.launch {
            _isBusy.value = true
            repository.createFootnote(currentUserId, projectId, record)
                .onSuccess {
                    syncSectionFootnotesAfterContentChange(section.id, updatedText)
                    _message.value = "تم إدراج الهامش المرقّم عند موضع المؤشر."
                }
                .onFailure {
                    _error.value = it.localizedMessage ?: "تعذر حفظ سجل الهامش."
                }
            _isBusy.value = false
        }
    }

    fun insertQuoteWithFootnoteIntoManuscript(
        quoteText: String,
        sourceId: String? = null,
        citedPage: Long? = null,
        footnoteText: String = "",
        manualSourceEntry: String? = null,
        isManualUnverified: Boolean = false,
        onNavigateToEditor: () -> Unit = {}
    ) {
        val cleanQuote = quoteText.trim()
        if (cleanQuote.isEmpty()) {
            _error.value = "لا يوجد نص قابل للإدراج في المتن."
            return
        }

        val cleanSourceId = sourceId?.trim()?.takeIf { it.isNotEmpty() }
        val cleanManual = manualSourceEntry?.trim()?.takeIf { it.isNotEmpty() }
        val cleanNote = footnoteText.trim()
        if (cleanSourceId == null && cleanManual == null && cleanNote.isEmpty()) {
            _error.value = "لا يمكن إدراج اقتباس دون بيانات هامش أو مصدر."
            return
        }

        viewModelScope.launch {
            _isBusy.value = true
            try {
                val existingSections = (sectionsState.value as? UiState.Success)?.data
                    ?: repository.observeSections(currentUserId, projectId).first()
                val preferredId = _selectedSectionId.value
                var targetSection = existingSections.firstOrNull { it.id == preferredId }
                    ?: existingSections.firstOrNull()

                if (targetSection == null) {
                    val createdId = repository.createSection(
                        userId = currentUserId,
                        projectId = projectId,
                        title = "المقطع الرئيسي",
                        content = ""
                    ).getOrElse { err ->
                        _error.value = err.localizedMessage ?: "تعذّر إنشاء مقطع نصي لإدراج الاقتباس."
                        return@launch
                    }
                    targetSection = DocumentSection(
                        id = createdId,
                        userId = currentUserId,
                        projectId = projectId,
                        title = "المقطع الرئيسي",
                        content = ""
                    )
                }

                _selectedSectionId.value = targetSection.id
                val currentDraft = _unsavedSectionDrafts.value[targetSection.id] ?: targetSection.content
                val rawCursor = _sectionCursorOffsets.value[targetSection.id] ?: currentDraft.length
                val safeCursor = rawCursor.coerceIn(0, currentDraft.length)

                val footnoteId = "fn_${UUID.randomUUID().toString().replace("-", "").take(12)}"
                val marker = FootnoteAnchorEngine.buildMarker(footnoteId)
                val before = currentDraft.substring(0, safeCursor)
                val after = currentDraft.substring(safeCursor)
                val leadingSpace = if (before.isNotEmpty() && !before.last().isWhitespace()) " " else ""
                val trailingSpace = if (after.isNotEmpty() && !after.first().isWhitespace()) " " else ""
                val insertedWithMarker = "$leadingSpace$cleanQuote$marker"
                val updatedDraft = "$before$insertedWithMarker$trailingSpace$after"
                val newCursorOffset = (before.length + insertedWithMarker.length).coerceIn(0, updatedDraft.length)

                // Update unsaved draft only — NEVER auto-save the manuscript without user confirmation.
                updateSectionDraft(targetSection.id, updatedDraft)
                updateSectionCursorOffset(targetSection.id, newCursorOffset)

                val anchors = FootnoteAnchorEngine.parseAnchors(updatedDraft)
                val insertedAnchor = anchors.firstOrNull { it.footnoteId == footnoteId }
                val anchorPosition = FootnoteAnchorPosition(
                    paragraphIndex = insertedAnchor?.paragraphIndex ?: 0L,
                    charOffset = insertedAnchor?.charOffset ?: (before.length + leadingSpace.length + cleanQuote.length).toLong(),
                    orderIndex = insertedAnchor?.orderIndex ?: 0L
                )

                val record = FootnoteRecord(
                    id = footnoteId,
                    footnoteId = footnoteId,
                    userId = currentUserId,
                    projectId = projectId,
                    sectionId = targetSection.id,
                    anchorPosition = anchorPosition,
                    renumberVersion = 1L,
                    footnoteText = cleanNote,
                    sourceId = cleanSourceId,
                    citedPage = citedPage?.takeIf { it > 0L },
                    citationFormat = _selectedCitationStyle.value.name,
                    manualSourceEntry = cleanManual,
                    isManualUnverified = isManualUnverified && cleanSourceId == null
                )

                repository.createFootnote(currentUserId, projectId, record)
                    .onSuccess {
                        syncSectionFootnotesAfterContentChange(targetSection.id, updatedDraft)
                        onNavigateToEditor()
                        _message.value = "تم الإدراج في المتن بنجاح"
                    }
                    .onFailure { err ->
                        _error.value = err.localizedMessage ?: "تعذر حفظ الهامش المربوط بالاقتباس."
                    }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun updateFootnote(
        footnote: FootnoteRecord,
        footnoteText: String,
        sourceId: String?,
        citedPage: Long?,
        citationFormat: String?,
        manualSourceEntry: String?,
        isManualUnverified: Boolean
    ) {
        val cleanSourceId = sourceId?.trim()?.takeIf { it.isNotEmpty() }
        val cleanManual = manualSourceEntry?.trim()?.takeIf { it.isNotEmpty() }
        val cleanNote = footnoteText.trim()
        if (cleanSourceId == null && cleanManual == null && cleanNote.isEmpty()) {
            _error.value = "لا يمكن حفظ هامش فارغ دون نص أو مصدر."
            return
        }

        val updated = footnote.copy(
            footnoteText = cleanNote,
            sourceId = cleanSourceId,
            citedPage = citedPage?.takeIf { it > 0L },
            citationFormat = citationFormat?.takeIf { it.isNotBlank() } ?: footnote.citationFormat,
            manualSourceEntry = cleanManual,
            isManualUnverified = isManualUnverified && cleanSourceId == null
        )

        viewModelScope.launch {
            _isBusy.value = true
            repository.updateFootnoteContent(currentUserId, projectId, updated)
                .onSuccess { _message.value = "تم تحديث سجل الهامش." }
                .onFailure { _error.value = it.localizedMessage ?: "تعذر تحديث الهامش." }
            _isBusy.value = false
        }
    }

    fun deleteFootnoteFromSection(
        section: DocumentSection,
        currentDraft: String,
        footnoteId: String,
        onTextUpdated: (String) -> Unit = {}
    ) {
        val updatedText = FootnoteAnchorEngine.removeMarker(currentDraft, footnoteId)
        updateSectionDraft(section.id, updatedText)
        onTextUpdated(updatedText)

        viewModelScope.launch {
            _isBusy.value = true
            repository.deleteFootnote(currentUserId, projectId, footnoteId)
                .onSuccess {
                    syncSectionFootnotesAfterContentChange(section.id, updatedText)
                    _message.value = "تم حذف الهامش وإعادة ترقيم الحواشي المتبقية آلياً."
                }
                .onFailure {
                    _error.value = it.localizedMessage ?: "تعذر حذف الهامش."
                }
            _isBusy.value = false
        }
    }

    fun moveParagraphAndRenumber(
        section: DocumentSection,
        currentDraft: String,
        fromParagraphIndex: Int,
        toParagraphIndex: Int,
        onTextUpdated: (String) -> Unit = {}
    ) {
        val movedText = FootnoteAnchorEngine.moveParagraph(
            content = currentDraft,
            fromParagraphIndex = fromParagraphIndex,
            toParagraphIndex = toParagraphIndex
        )
        if (movedText == currentDraft) return
        updateSectionDraft(section.id, movedText)
        onTextUpdated(movedText)
        viewModelScope.launch {
            syncSectionFootnotesAfterContentChange(section.id, movedText)
            _message.value = "تم تحريك الفقرة وإعادة ترقيم الهوامش وفق موضعها الجديد."
        }
    }

    private suspend fun syncSectionFootnotesAfterContentChange(sectionId: String, content: String) {
        val currentNotes = (footnotesState.value as? UiState.Success)?.data.orEmpty()
        val renumbered = FootnoteAnchorEngine.computeRenumberedFootnotes(
            sectionId = sectionId,
            content = content,
            existingFootnotes = currentNotes
        )
        if (renumbered.isNotEmpty()) {
            repository.renumberFootnotesBatch(currentUserId, projectId, renumbered)
                .onFailure { err ->
                    _error.value = err.localizedMessage ?: "تعذر تحديث مواضع ترقيم الهوامش."
                }
        }
    }

    // --- Sources ---

    fun addSource(
        sourceType: SourceType,
        title: String,
        author: String,
        publisher: String,
        year: String,
        edition: String,
        legalStatusOrMadhhab: String,
        readingSummary: String,
        literalQuote: String
    ) {
        if (title.trim().isEmpty()) {
            _error.value = "يرجى إدخال عنوان المصدر."
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val source = ResearchSource(
                userId = currentUserId,
                projectId = projectId,
                sourceType = sourceType.name,
                title = title.trim(),
                author = author.trim(),
                publisher = publisher.trim().ifEmpty { null },
                year = year.trim().ifEmpty { null },
                edition = edition.trim().ifEmpty { null },
                legalStatus = if (sourceType == SourceType.LEGISLATION || sourceType == SourceType.COURT_RULING) {
                    legalStatusOrMadhhab.trim().ifEmpty { null }
                } else null,
                madhhabOrJurisdiction = if (sourceType != SourceType.LEGISLATION) {
                    legalStatusOrMadhhab.trim().ifEmpty { null }
                } else null,
                readingSummary = readingSummary.trim().ifEmpty { null },
                literalQuote = literalQuote.trim().ifEmpty { null },
                verifiedByResearcher = true
            )
            repository.addSource(currentUserId, projectId, source)
                .onSuccess { _message.value = "تمت إضافة المصدر وبطاقة القراءة العلمية." }
                .onFailure { _error.value = it.localizedMessage ?: "تعذر حفظ المصدر." }
            _isBusy.value = false
        }
    }

    fun openSourceViewer(sourceId: String?) {
        _selectedSourceIdForViewer.value = sourceId
    }

    fun prepareUploadedSource(
        project: ResearchProject,
        contentResolver: ContentResolver,
        uri: Uri
    ) {
        val storage = localSourceStorage
        val processor = sourceDocumentProcessor
        if (storage == null || processor == null) {
            _error.value = "خدمة معالجة ملفات المصادر غير مهيأة."
            return
        }

        viewModelScope.launch {
            _isProcessingSourceFile.value = true
            var stagedSourceId: String? = null
            try {
                // Remove any previous abandoned staged draft first
                _pendingUploadedSourceDraft.value?.storedFile?.sourceId?.let { prevId ->
                    withContext(Dispatchers.IO) { storage.deleteSourceDirectory(prevId) }
                    _pendingUploadedSourceDraft.value = null
                }

                val sourceId = UUID.randomUUID().toString()
                stagedSourceId = sourceId
                val stored = withContext(Dispatchers.IO) {
                    storage.saveFromUri(contentResolver, uri, sourceId)
                }

                val extractResult = processor.extractText(stored)
                val outcome = extractResult.getOrNull()
                val extractErr = extractResult.exceptionOrNull()?.let { err ->
                    (err as? RasheedAiException)?.userMessage
                        ?: err.localizedMessage
                        ?: "تعذّر استخراج النص من الملف؛ يمكنك إكمال البيانات الببليوغرافية وحفظ الملف."
                }

                val previewText = outcome?.firstPagesPreview().orEmpty()
                val aiMetadata = if (previewText.isNotBlank()) {
                    aiService.extractSourceMetadata(project, stored.originalFileName, previewText)
                        .getOrElse { ExtractedSourceMetadata() }
                } else {
                    ExtractedSourceMetadata()
                }

                val origins = mutableMapOf<String, String>()
                fun markIfPresent(key: String, value: String?) {
                    if (!value.isNullOrBlank()) {
                        origins[key] = FieldOrigin.AUTO_EXTRACTED.name
                    }
                }
                markIfPresent(BibliographicFieldKeys.TITLE, aiMetadata.title)
                markIfPresent(BibliographicFieldKeys.AUTHOR, aiMetadata.author)
                markIfPresent(BibliographicFieldKeys.PUBLISHER, aiMetadata.publisher)
                markIfPresent(BibliographicFieldKeys.PUBLICATION_PLACE, aiMetadata.publicationPlace)
                markIfPresent(BibliographicFieldKeys.PUBLICATION_YEAR, aiMetadata.publicationYear)
                markIfPresent(BibliographicFieldKeys.EDITION, aiMetadata.edition)
                markIfPresent(BibliographicFieldKeys.VOLUME, aiMetadata.volume)
                if (aiMetadata.sourceCategory != null) {
                    origins[BibliographicFieldKeys.SOURCE_TYPE] = FieldOrigin.AUTO_EXTRACTED.name
                }
                markIfPresent(BibliographicFieldKeys.LANGUAGE, aiMetadata.language)
                markIfPresent(BibliographicFieldKeys.SUBJECT, aiMetadata.subject)
                if ((outcome?.pageCount ?: 0) > 0) {
                    origins[BibliographicFieldKeys.PAGE_COUNT] = FieldOrigin.AUTO_EXTRACTED.name
                }

                val extractionStatus = when {
                    outcome == null -> SourceExtractionStatus.FAILED
                    outcome.hasOcrPages -> SourceExtractionStatus.NEEDS_VERIFICATION
                    outcome.partial -> SourceExtractionStatus.PARTIAL
                    else -> SourceExtractionStatus.EXTRACTED
                }

                val defaultTitle = aiMetadata.title?.takeIf { it.isNotBlank() }
                    ?: stored.originalFileName.substringBeforeLast('.').ifBlank { stored.originalFileName }

                val draftRecord = SourceRecord(
                    id = sourceId,
                    sourceId = sourceId,
                    userId = currentUserId,
                    projectId = projectId,
                    discoveryMethod = DiscoveryMethod.UPLOADED_FILE.name,
                    sourceRole = SourceRole.GENERAL_REFERENCE.name,
                    author = aiMetadata.author.orEmpty(),
                    title = defaultTitle,
                    publisher = aiMetadata.publisher,
                    publicationPlace = aiMetadata.publicationPlace,
                    publicationYear = aiMetadata.publicationYear,
                    edition = aiMetadata.edition,
                    volume = aiMetadata.volume,
                    pageCount = (outcome?.pageCount ?: 0).toLong(),
                    sourceType = (aiMetadata.sourceCategory ?: SourceCategory.OTHER).name,
                    language = aiMetadata.language ?: project.languageEnum().labelAr,
                    subject = aiMetadata.subject,
                    verificationStatus = if (outcome?.hasOcrPages == true) {
                        SourceVerificationStatus.UNVERIFIED.wireValue
                    } else {
                        SourceVerificationStatus.PARTIALLY_VERIFIED.wireValue
                    },
                    originalFilePath = stored.file.absolutePath,
                    originalFileName = stored.originalFileName,
                    mimeType = stored.mimeType,
                    fileHash = stored.fileHash,
                    extractionStatus = extractionStatus.wireValue,
                    extractionMessage = outcome?.statusMessage ?: extractErr,
                    hasOcrPages = outcome?.hasOcrPages == true,
                    fieldOrigins = origins
                )

                _pendingUploadedSourceDraft.value = PendingUploadedSourceDraft(
                    storedFile = stored,
                    extractionOutcome = outcome,
                    extractionErrorMessage = extractErr,
                    suggestedMetadata = aiMetadata,
                    draftRecord = draftRecord,
                    extractedPages = outcome?.pages.orEmpty(),
                    extractionMethodLabel = outcome?.method?.labelAr ?: "ملف مرفوع دون استخراج نصي"
                )
            } catch (e: Exception) {
                stagedSourceId?.let { id ->
                    withContext(Dispatchers.IO) { storage.deleteSourceDirectory(id) }
                }
                _error.value = e.localizedMessage ?: "تعذّر حفظ ملف المصدر محلياً."
            } finally {
                _isProcessingSourceFile.value = false
            }
        }
    }

    fun cancelPendingUploadedSource() {
        val pending = _pendingUploadedSourceDraft.value ?: return
        _pendingUploadedSourceDraft.value = null
        viewModelScope.launch(Dispatchers.IO) {
            localSourceStorage?.deleteSourceDirectory(pending.storedFile.sourceId)
        }
    }

    fun checkDuplicateForDraft(
        title: String,
        author: String,
        fileHash: String?,
        discoveryMethod: DiscoveryMethod,
        excludeSourceId: String? = null
    ): DuplicateCheckResult {
        val existing = (sourceRecordsState.value as? UiState.Success)?.data.orEmpty()
        return SourceDuplicateDetector.checkDuplicates(
            candidateTitle = title,
            candidateAuthor = author,
            candidateFileHash = fileHash,
            discoveryMethod = discoveryMethod,
            existingSources = existing,
            excludeSourceId = excludeSourceId
        )
    }

    fun saveNewSourceRecord(
        record: SourceRecord,
        pages: List<ExtractedSourcePage> = emptyList(),
        extractionMethodLabel: String = "",
        onSaved: () -> Unit = {}
    ) {
        if (record.title.trim().isEmpty()) {
            _error.value = "يرجى إدخال عنوان المصدر."
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val resolvedId = record.resolvedSourceId().ifBlank { UUID.randomUUID().toString() }
            val prepared = record.copy(
                id = resolvedId,
                sourceId = resolvedId,
                userId = currentUserId,
                projectId = projectId
            )
            repository.saveSourceRecord(currentUserId, projectId, prepared)
                .onSuccess { savedId ->
                    if (pages.isNotEmpty()) {
                        repository.saveSourcePages(
                            userId = currentUserId,
                            projectId = projectId,
                            sourceId = savedId,
                            pages = pages,
                            extractionMethod = extractionMethodLabel.ifBlank { "استخراج نصي" }
                        ).onSuccess {
                            if (prepared.discoveryMethodEnum() == DiscoveryMethod.UPLOADED_FILE) {
                                val domainPages = pages.map { p ->
                                    SourcePage(
                                        id = p.pageNumber.toString(),
                                        userId = currentUserId,
                                        projectId = projectId,
                                        sourceId = savedId,
                                        pageNumber = p.pageNumber.toLong(),
                                        text = p.text,
                                        isOcr = p.isOcr,
                                        extractionMethod = extractionMethodLabel.ifBlank { "استخراج نصي" }
                                    )
                                }
                                val discipline = (projectState.value as? UiState.Success)?.data?.disciplineEnum()
                                repository.reindexSourcePassages(
                                    userId = currentUserId,
                                    projectId = projectId,
                                    source = prepared.copy(id = savedId, sourceId = savedId),
                                    pages = domainPages,
                                    projectDiscipline = discipline
                                )
                            }
                        }.onFailure { pageErr ->
                            _error.value = "تم حفظ بيانات المصدر، لكن تعذر حفظ الصفحات المستخرجة: ${pageErr.localizedMessage ?: ""}"
                        }
                    }
                    _pendingUploadedSourceDraft.value = null
                    _message.value = "تم حفظ المصدر في مكتبة المشروع."
                    onSaved()
                }
                .onFailure { err ->
                    _error.value = err.localizedMessage ?: "تعذّر حفظ المصدر."
                }
            _isBusy.value = false
        }
    }

    fun mergeDuplicateSource(
        existing: SourceRecord,
        incoming: SourceRecord,
        newPages: List<ExtractedSourcePage> = emptyList(),
        extractionMethodLabel: String = "",
        onMerged: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            var merged = SourceDuplicateDetector.mergeRecords(existing, incoming)
            val attachIncomingFile = existing.originalFilePath.isNullOrBlank() &&
                !incoming.originalFilePath.isNullOrBlank()
            if (attachIncomingFile) {
                merged = merged.copy(
                    originalFilePath = incoming.originalFilePath,
                    originalFileName = incoming.originalFileName,
                    mimeType = incoming.mimeType,
                    fileHash = incoming.fileHash,
                    extractionStatus = incoming.extractionStatus,
                    extractionMessage = incoming.extractionMessage,
                    hasOcrPages = incoming.hasOcrPages
                )
            }
            repository.updateSourceRecord(currentUserId, projectId, merged)
                .onSuccess {
                    if (attachIncomingFile && newPages.isNotEmpty()) {
                        val existingId = existing.resolvedSourceId()
                        repository.saveSourcePages(
                            userId = currentUserId,
                            projectId = projectId,
                            sourceId = existingId,
                            pages = newPages,
                            extractionMethod = extractionMethodLabel.ifBlank { "استخراج نصي" }
                        ).onSuccess {
                            if (merged.discoveryMethodEnum() == DiscoveryMethod.UPLOADED_FILE) {
                                val domainPages = newPages.map { p ->
                                    SourcePage(
                                        id = p.pageNumber.toString(),
                                        userId = currentUserId,
                                        projectId = projectId,
                                        sourceId = existingId,
                                        pageNumber = p.pageNumber.toLong(),
                                        text = p.text,
                                        isOcr = p.isOcr,
                                        extractionMethod = extractionMethodLabel.ifBlank { "استخراج نصي" }
                                    )
                                }
                                val discipline = (projectState.value as? UiState.Success)?.data?.disciplineEnum()
                                repository.reindexSourcePassages(
                                    userId = currentUserId,
                                    projectId = projectId,
                                    source = merged,
                                    pages = domainPages,
                                    projectDiscipline = discipline
                                )
                            }
                        }
                    } else if (!attachIncomingFile && incoming.discoveryMethodEnum() == DiscoveryMethod.UPLOADED_FILE) {
                        val incomingId = incoming.resolvedSourceId()
                        if (incomingId.isNotBlank() && incomingId != existing.resolvedSourceId()) {
                            withContext(Dispatchers.IO) {
                                localSourceStorage?.deleteSourceDirectory(incomingId)
                            }
                        }
                    }
                    _pendingUploadedSourceDraft.value = null
                    _message.value = "تم دمج البيانات والملاحظات والوسوم في المصدر الموجود."
                    onMerged()
                }
                .onFailure { err ->
                    _error.value = err.localizedMessage ?: "تعذّر دمج بيانات المصدرين."
                }
            _isBusy.value = false
        }
    }

    fun updateExistingSource(
        record: SourceRecord,
        onUpdated: () -> Unit = {}
    ) {
        if (record.title.trim().isEmpty()) {
            _error.value = "عنوان المصدر لا يمكن أن يكون فارغاً."
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            repository.updateSourceRecord(currentUserId, projectId, record)
                .onSuccess {
                    _message.value = "تم تحديث بطاقة المصدر."
                    onUpdated()
                }
                .onFailure { err ->
                    _error.value = err.localizedMessage ?: "تعذّر تحديث المصدر."
                }
            _isBusy.value = false
        }
    }

    fun deleteSource(record: SourceRecord) {
        val targetId = record.resolvedSourceId()
        viewModelScope.launch {
            _isBusy.value = true
            repository.deleteSourceRecord(currentUserId, projectId, targetId)
                .onSuccess {
                    withContext(Dispatchers.IO) {
                        localSourceStorage?.deleteSourceDirectory(targetId)
                    }
                    if (_selectedSourceIdForViewer.value == targetId) {
                        _selectedSourceIdForViewer.value = null
                    }
                    _message.value = "تم حذف المصدر وملفه المحلي إن وُجد."
                }
                .onFailure { err ->
                    _error.value = err.localizedMessage ?: "تعذّر حذف المصدر."
                }
            _isBusy.value = false
        }
    }

    // --- Supervisor Notes ---

    fun addSupervisorNote(
        targetSectionTitle: String,
        noteText: String,
        noteType: SupervisorNoteType
    ) {
        if (noteText.trim().isEmpty()) {
            _error.value = "يرجى كتابة نص ملاحظة المشرف."
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            repository.addSupervisorNote(currentUserId, projectId, targetSectionTitle, noteText, noteType)
                .onSuccess { _message.value = "تم تسجيل ملاحظة المشرف في سجل المشروع." }
                .onFailure { _error.value = it.localizedMessage ?: "تعذر حفظ الملاحظة." }
            _isBusy.value = false
        }
    }

    fun updateSupervisorNoteStatus(
        noteId: String,
        status: SupervisorNoteStatus,
        resolutionReason: String? = null
    ) {
        viewModelScope.launch {
            repository.updateSupervisorNoteStatus(currentUserId, projectId, noteId, status, resolutionReason)
                .onFailure { _error.value = it.localizedMessage ?: "تعذر تحديث حالة الملاحظة." }
        }
    }

    // --- University Guide Rules ---

    fun addGuideRule(
        guideName: String,
        issuingBody: String,
        pageNumber: String,
        category: GuideRuleCategory,
        ruleText: String,
        clarityLevel: ClarityLevel,
        confirmedByResearcher: Boolean
    ) {
        if (ruleText.trim().isEmpty()) {
            _error.value = "يرجى إدخال نص القاعدة المعتمدة من الدليل."
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val rule = UniversityGuideRule(
                userId = currentUserId,
                projectId = projectId,
                guideName = guideName.trim().ifEmpty { "دليل الجامعة" },
                issuingBody = issuingBody.trim(),
                pageNumber = pageNumber.trim(),
                ruleCategory = category.name,
                ruleText = ruleText.trim(),
                clarityLevel = clarityLevel.name,
                confirmedByResearcher = confirmedByResearcher
            )
            repository.addGuideRule(currentUserId, projectId, rule)
                .onSuccess { _message.value = "تم حفظ قاعدة الدليل مع مصدرها." }
                .onFailure { _error.value = it.localizedMessage ?: "تعذر حفظ قاعدة الدليل." }
            _isBusy.value = false
        }
    }

    fun toggleGuideRuleConfirmed(rule: UniversityGuideRule) {
        viewModelScope.launch {
            repository.toggleGuideRuleConfirmed(
                currentUserId,
                projectId,
                rule.id,
                !rule.confirmedByResearcher
            ).onFailure { _error.value = it.localizedMessage ?: "تعذر تحديث حالة الاعتماد." }
        }
    }

    fun uploadAndProcessGuide(
        project: ResearchProject,
        contentResolver: ContentResolver,
        uri: Uri,
        title: String,
        issuingInstitution: String,
        guideScope: GuideScope,
        versionOrDate: String
    ) {
        val storage = localGuideStorage
        val processor = guideDocumentProcessor
        if (storage == null || processor == null) {
            _error.value = "خدمة معالجة ملفات الأدلة غير مهيأة."
            return
        }
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty()) {
            _error.value = "يرجى إدخال عنوان الدليل قبل اختيار الملف."
            return
        }

        viewModelScope.launch {
            _isProcessingGuide.value = true
            try {
                val guideId = UUID.randomUUID().toString()
                val stored = withContext(Dispatchers.IO) {
                    storage.saveFromUri(contentResolver, uri, guideId)
                }
                processStoredGuideInternal(
                    project = project,
                    stored = stored,
                    title = cleanTitle,
                    issuingInstitution = issuingInstitution,
                    guideScope = guideScope,
                    versionOrDate = versionOrDate
                )
            } catch (e: Exception) {
                _error.value = e.localizedMessage ?: "تعذّر حفظ ملف الدليل المختار."
            } finally {
                _isProcessingGuide.value = false
            }
        }
    }

    suspend fun processStoredGuide(
        project: ResearchProject,
        stored: StoredGuideFile,
        title: String,
        issuingInstitution: String,
        guideScope: GuideScope,
        versionOrDate: String
    ) {
        _isProcessingGuide.value = true
        try {
            processStoredGuideInternal(
                project = project,
                stored = stored,
                title = title,
                issuingInstitution = issuingInstitution,
                guideScope = guideScope,
                versionOrDate = versionOrDate
            )
        } finally {
            _isProcessingGuide.value = false
        }
    }

    private suspend fun processStoredGuideInternal(
        project: ResearchProject,
        stored: StoredGuideFile,
        title: String,
        issuingInstitution: String,
        guideScope: GuideScope,
        versionOrDate: String
    ) {
        val processor = guideDocumentProcessor ?: return
        val guideDoc = UniversityGuideDocument(
            id = stored.guideId,
            userId = currentUserId,
            projectId = projectId,
            guideId = stored.guideId,
            title = title.trim().ifEmpty { stored.originalFileName },
            issuingInstitution = issuingInstitution.trim(),
            guideScope = guideScope.name,
            versionOrDate = versionOrDate.trim().ifEmpty { null },
            mimeType = stored.mimeType,
            originalFileName = stored.originalFileName,
            pageCount = 0L,
            localFilePath = stored.file.absolutePath,
            extractionStatus = GuideExtractionStatus.QUEUED.name,
            statusMessage = "تم حفظ الملف محلياً وجارٍ وضعه في قائمة الاستخراج."
        )

        repository.createGuideDocument(currentUserId, projectId, guideDoc)
            .onFailure { err ->
                localGuideStorage?.deleteGuideDirectory(stored.guideId)
                _error.value = err.localizedMessage ?: "تعذّر تسجيل الدليل في قاعدة البيانات."
                return
            }

        repository.updateGuideDocument(
            userId = currentUserId,
            projectId = projectId,
            guideId = stored.guideId,
            extractionStatus = GuideExtractionStatus.EXTRACTING,
            statusMessage = "جارٍ استخراج النص من الملف..."
        )

        val textResult = processor.extractText(stored)
        val outcome = textResult.getOrElse { err ->
            val msg = (err as? RasheedAiException)?.userMessage
                ?: err.localizedMessage
                ?: "تعذّر استخراج النص من الملف."
            repository.updateGuideDocument(
                userId = currentUserId,
                projectId = projectId,
                guideId = stored.guideId,
                extractionStatus = GuideExtractionStatus.FAILED,
                statusMessage = msg
            )
            _error.value = msg
            return
        }

        val combinedText = outcome.combinedText
        val afterTextStatus = if (outcome.partial) GuideExtractionStatus.PARTIAL else GuideExtractionStatus.EXTRACTED
        repository.updateGuideDocument(
            userId = currentUserId,
            projectId = projectId,
            guideId = stored.guideId,
            extractionStatus = afterTextStatus,
            pageCount = outcome.pageCount.toLong(),
            extractedText = combinedText,
            statusMessage = outcome.statusMessage
        )

        val aiResult = aiService.extractGuideRules(
            project = project,
            guideTitle = guideDoc.title,
            issuingInstitution = guideDoc.issuingInstitution,
            pages = outcome.pages
        )

        aiResult.onSuccess { extraction ->
            val saveRes = repository.saveExtractedGuideRules(
                userId = currentUserId,
                projectId = projectId,
                guide = guideDoc,
                candidates = extraction.rules
            )
            saveRes.onSuccess { savedCount ->
                val finalStatus = when {
                    outcome.partial || extraction.partialFailure -> GuideExtractionStatus.PARTIAL
                    savedCount > 0 -> GuideExtractionStatus.REVIEWING
                    else -> GuideExtractionStatus.COMPLETED
                }
                val finalMessage = when {
                    savedCount > 0 && !extraction.statusMessage.isNullOrBlank() ->
                        "تم استخراج $savedCount قاعدة للمراجعة. ${extraction.statusMessage}"
                    savedCount > 0 ->
                        "تم استخراج $savedCount قاعدة؛ يرجى مراجعتها واعتماد ما يلزم المشروع."
                    else ->
                        extraction.statusMessage ?: "لم يتضمن الدليل قواعد صريحة قابلة للاستخراج."
                }
                repository.updateGuideDocument(
                    userId = currentUserId,
                    projectId = projectId,
                    guideId = stored.guideId,
                    extractionStatus = finalStatus,
                    pageCount = outcome.pageCount.toLong(),
                    statusMessage = finalMessage
                )
                _message.value = finalMessage
            }.onFailure { err ->
                val msg = "تم استخراج النص، لكن تعذّر حفظ القواعد: ${err.localizedMessage ?: "خطأ في الحفظ"}"
                repository.updateGuideDocument(
                    userId = currentUserId,
                    projectId = projectId,
                    guideId = stored.guideId,
                    extractionStatus = GuideExtractionStatus.PARTIAL,
                    statusMessage = msg
                )
                _error.value = msg
            }
        }.onFailure { err ->
            val aiMsg = (err as? RasheedAiException)?.userMessage
                ?: err.localizedMessage
                ?: "تعذّر تحليل النص لاستخراج القواعد عبر Gemini."
            val statusOnAiFail = if (combinedText.isNotBlank()) GuideExtractionStatus.PARTIAL else GuideExtractionStatus.FAILED
            repository.updateGuideDocument(
                userId = currentUserId,
                projectId = projectId,
                guideId = stored.guideId,
                extractionStatus = statusOnAiFail,
                statusMessage = aiMsg
            )
            _error.value = aiMsg
        }
    }

    fun retryRuleExtractionForGuide(project: ResearchProject, guide: UniversityGuideDocument) {
        val rawText = guide.extractedText.orEmpty()
        if (rawText.isBlank()) {
            _error.value = "لا يوجد نص مستخرج لهذا الدليل لإعادة تحليل القواعد منه."
            return
        }
        val pages = parseStoredPages(rawText)
        viewModelScope.launch {
            _isProcessingGuide.value = true
            val guideId = guide.resolvedGuideId()
            repository.updateGuideDocument(
                userId = currentUserId,
                projectId = projectId,
                guideId = guideId,
                extractionStatus = GuideExtractionStatus.EXTRACTING,
                statusMessage = "جارٍ إعادة تحليل النص واستخراج القواعد..."
            )
            aiService.extractGuideRules(project, guide.title, guide.issuingInstitution, pages)
                .onSuccess { extraction ->
                    repository.saveExtractedGuideRules(currentUserId, projectId, guide, extraction.rules)
                        .onSuccess { savedCount ->
                            val status = when {
                                extraction.partialFailure -> GuideExtractionStatus.PARTIAL
                                savedCount > 0 -> GuideExtractionStatus.REVIEWING
                                else -> GuideExtractionStatus.COMPLETED
                            }
                            val msg = if (savedCount > 0) {
                                "تم استخراج $savedCount قاعدة للمراجعة."
                            } else {
                                extraction.statusMessage ?: "لم يعثر المساعد على قواعد صريحة."
                            }
                            repository.updateGuideDocument(
                                userId = currentUserId,
                                projectId = projectId,
                                guideId = guideId,
                                extractionStatus = status,
                                statusMessage = msg
                            )
                            _message.value = msg
                        }
                        .onFailure { err ->
                            _error.value = err.localizedMessage ?: "تعذّر حفظ القواعد المستخرجة."
                        }
                }
                .onFailure { err ->
                    val msg = (err as? RasheedAiException)?.userMessage
                        ?: err.localizedMessage
                        ?: "تعذّر استخراج القواعد عبر Gemini."
                    repository.updateGuideDocument(
                        userId = currentUserId,
                        projectId = projectId,
                        guideId = guideId,
                        extractionStatus = GuideExtractionStatus.PARTIAL,
                        statusMessage = msg
                    )
                    _error.value = msg
                }
            _isProcessingGuide.value = false
        }
    }

    fun approveGuideRule(rule: ExtractedGuideRule) {
        updateRuleApprovalStatus(rule, RuleApprovalStatus.APPROVED, "تم اعتماد القاعدة وأصبحت ملزمة للمشروع.")
    }

    fun rejectGuideRule(rule: ExtractedGuideRule) {
        updateRuleApprovalStatus(rule, RuleApprovalStatus.REJECTED, "تم رفض القاعدة واستبعادها من القواعد الملزمة.")
    }

    private fun updateRuleApprovalStatus(
        rule: ExtractedGuideRule,
        approval: RuleApprovalStatus,
        successMessage: String
    ) {
        viewModelScope.launch {
            repository.updateGuideRuleApproval(
                userId = currentUserId,
                projectId = projectId,
                guideId = rule.guideId,
                ruleId = rule.id,
                approval = approval
            ).onSuccess {
                _message.value = successMessage
                syncGuideCompletionStatus(rule.guideId, rule.id, approval)
            }.onFailure { err ->
                _error.value = err.localizedMessage ?: "تعذّر تحديث حالة اعتماد القاعدة."
            }
        }
    }

    fun editGuideRule(
        rule: ExtractedGuideRule,
        newRuleText: String,
        newCategory: ExtractedRuleCategory,
        sourcePage: Int,
        sourceExcerpt: String,
        approval: RuleApprovalStatus = rule.approvalEnum()
    ) {
        if (newRuleText.isBlank()) {
            _error.value = "نص القاعدة لا يمكن أن يكون فارغاً."
            return
        }
        viewModelScope.launch {
            repository.editGuideRule(
                userId = currentUserId,
                projectId = projectId,
                guideId = rule.guideId,
                ruleId = rule.id,
                ruleText = newRuleText,
                category = newCategory,
                sourcePage = sourcePage,
                sourceExcerpt = sourceExcerpt,
                approval = approval
            ).onSuccess {
                _message.value = "تم تعديل القاعدة وحفظها."
                syncGuideCompletionStatus(rule.guideId, rule.id, approval)
            }.onFailure { err ->
                _error.value = err.localizedMessage ?: "تعذّر حفظ تعديل القاعدة."
            }
        }
    }

    fun addManualGuideRule(
        targetGuide: UniversityGuideDocument?,
        manualGuideTitle: String,
        manualIssuingInstitution: String,
        guideScope: GuideScope,
        ruleText: String,
        category: ExtractedRuleCategory,
        sourcePage: Int,
        sourceExcerpt: String,
        approvedImmediately: Boolean
    ) {
        if (ruleText.isBlank()) {
            _error.value = "يرجى إدخال نص القاعدة."
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val guideToUse = if (targetGuide != null) {
                    targetGuide
                } else {
                    val manualGuideId = UUID.randomUUID().toString()
                    val createdGuide = UniversityGuideDocument(
                        id = manualGuideId,
                        userId = currentUserId,
                        projectId = projectId,
                        guideId = manualGuideId,
                        title = manualGuideTitle.trim().ifEmpty { "قواعد دليل الجامعة (إدخال يدوي)" },
                        issuingInstitution = manualIssuingInstitution.trim(),
                        guideScope = guideScope.name,
                        mimeType = "text/plain",
                        originalFileName = "manual-entry",
                        pageCount = sourcePage.toLong().coerceAtLeast(1L),
                        localFilePath = "manual/$manualGuideId",
                        extractionStatus = GuideExtractionStatus.COMPLETED.name,
                        statusMessage = "دليل مضاف يدوياً من الباحث"
                    )
                    repository.createGuideDocument(currentUserId, projectId, createdGuide)
                        .getOrElse { err ->
                            _error.value = err.localizedMessage ?: "تعذّر إنشاء سجل الدليل."
                            return@launch
                        }
                    createdGuide
                }

                repository.addManualExtractedRule(
                    userId = currentUserId,
                    projectId = projectId,
                    guide = guideToUse,
                    ruleText = ruleText,
                    category = category,
                    sourcePage = sourcePage,
                    sourceExcerpt = sourceExcerpt,
                    approvedImmediately = approvedImmediately
                ).onSuccess {
                    _message.value = if (approvedImmediately) {
                        "تمت إضافة القاعدة اليدوية واعتمادها للمشروع."
                    } else {
                        "تمت إضافة القاعدة اليدوية للمراجعة."
                    }
                }.onFailure { err ->
                    _error.value = err.localizedMessage ?: "تعذّر حفظ القاعدة اليدوية."
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun deleteGuide(guide: UniversityGuideDocument) {
        val guideId = guide.resolvedGuideId()
        viewModelScope.launch {
            _isBusy.value = true
            repository.deleteGuideDocument(currentUserId, projectId, guideId)
                .onSuccess {
                    withContext(Dispatchers.IO) {
                        localGuideStorage?.deleteGuideDirectory(guideId)
                    }
                    _message.value = "تم حذف الدليل وقواعده."
                }
                .onFailure { err ->
                    _error.value = err.localizedMessage ?: "تعذّر حذف الدليل."
                }
            _isBusy.value = false
        }
    }

    private suspend fun syncGuideCompletionStatus(
        guideId: String,
        updatedRuleId: String,
        newApproval: RuleApprovalStatus
    ) {
        val guides = (universityGuidesState.value as? UiState.Success)?.data.orEmpty()
        val guide = guides.firstOrNull { it.resolvedGuideId() == guideId } ?: return
        if (guide.statusEnum() == GuideExtractionStatus.PARTIAL || guide.statusEnum() == GuideExtractionStatus.FAILED) {
            return
        }
        val allRules = (extractedRulesState.value as? UiState.Success)?.data.orEmpty()
            .filter { it.guideId == guideId }
        val hasPending = allRules.any { rule ->
            val effectiveApproval = if (rule.id == updatedRuleId) newApproval else rule.approvalEnum()
            effectiveApproval == RuleApprovalStatus.PENDING
        }
        val targetStatus = if (hasPending) GuideExtractionStatus.REVIEWING else GuideExtractionStatus.COMPLETED
        if (guide.statusEnum() != targetStatus) {
            repository.updateGuideDocument(
                userId = currentUserId,
                projectId = projectId,
                guideId = guideId,
                extractionStatus = targetStatus
            )
        }
    }

    private fun parseStoredPages(rawText: String): List<ExtractedGuidePage> {
        val pageMarker = Regex("""\[صفحة\s+(\d+)]""")
        val matches = pageMarker.findAll(rawText).toList()
        if (matches.isEmpty()) {
            return listOf(ExtractedGuidePage(pageNumber = 1, text = rawText.trim()))
        }
        return matches.mapIndexed { idx, match ->
            val pageNum = match.groupValues[1].toIntOrNull() ?: (idx + 1)
            val start = match.range.last + 1
            val end = if (idx + 1 < matches.size) matches[idx + 1].range.first else rawText.length
            ExtractedGuidePage(pageNumber = pageNum, text = rawText.substring(start, end).trim())
        }.filter { it.text.isNotBlank() }
    }

    // --- Gemini AI Assistance (Non-Destructive, Logged) ---

    fun requestProblematicReview(project: ResearchProject) {
        viewModelScope.launch {
            _problematicReviewState.value = AiActionState.Loading
            aiService.reviewProblematic(project)
                .onSuccess { result ->
                    val logResult = repository.logAiIntervention(
                        userId = currentUserId,
                        projectId = projectId,
                        sectionId = null,
                        mode = AiAssistanceMode.ANALYTICAL_ASSIST,
                        taskLabel = "تقييم أولي للإشكالية والمنهج",
                        originalText = project.initialProblematic,
                        suggestedText = result.suggestedRefinements,
                        rationale = result.alignmentAssessment,
                        decision = AiDecision.PENDING
                    )
                    val logId = logResult.getOrNull()
                    if (logId != null) {
                        appendLocalAiLog(
                            AiInterventionLog(
                                id = logId,
                                interventionId = logId,
                                userId = currentUserId,
                                projectId = projectId,
                                assistanceMode = AiAssistanceMode.ANALYTICAL_ASSIST.name,
                                interventionType = AiInterventionType.RESEARCH_QUESTION_REVIEW.name,
                                taskLabel = "تقييم أولي للإشكالية والمنهج",
                                researcherInstruction = "تقييم أولي للإشكالية والمنهج",
                                originalText = project.initialProblematic,
                                suggestedText = result.suggestedRefinements,
                                aiSuggestion = result.suggestedRefinements,
                                rationale = result.alignmentAssessment,
                                decision = AiDecision.PENDING.name,
                                modelName = "gemini-3.8-flash",
                                logged = true,
                                timestamp = Timestamp.now()
                            )
                        )
                    }
                    val logWarning = logResult.exceptionOrNull()?.let { logErr ->
                        "تم عرض المقترح، لكن تعذر توثيقه في سجل تدخل الذكاء الاصطناعي (${logErr.localizedMessage ?: "خطأ في الحفظ"}): سجل التدخل غير مكتمل."
                    }
                    if (logWarning != null) {
                        _error.value = logWarning
                    }
                    _problematicReviewState.value = AiActionState.Success(
                        data = result,
                        logId = logId,
                        logWarning = logWarning
                    )
                }
                .onFailure { err ->
                    val aiErr = err as? RasheedAiException
                    if (aiErr?.category == AiErrorCategory.QUOTA_EXCEEDED) {
                        _error.value = aiErr.userMessage
                    }
                    _problematicReviewState.value = AiActionState.Error(
                        message = aiErr?.userMessage
                            ?: err.localizedMessage
                            ?: "تعذر إجراء التقييم الذكي عبر Gemini.",
                        category = aiErr?.category
                    )
                }
        }
    }

    fun requestParagraphReview(
        project: ResearchProject,
        section: DocumentSection,
        draftContent: String,
        mode: AiAssistanceMode
    ) {
        if (draftContent.isBlank()) {
            _paragraphReviewState.value = AiActionState.Error("يرجى كتابة نص في المحرر أولاً.")
            return
        }
        viewModelScope.launch {
            _paragraphReviewState.value = AiActionState.Loading
            aiService.reviewParagraph(project, section.title, draftContent, mode)
                .onSuccess { result ->
                    val logResult = repository.logAiIntervention(
                        userId = currentUserId,
                        projectId = projectId,
                        sectionId = section.id,
                        mode = mode,
                        taskLabel = "مراجعة مقطع: ${section.title}",
                        originalText = result.originalText,
                        suggestedText = result.suggestedText,
                        rationale = result.rationale,
                        decision = AiDecision.PENDING
                    )
                    val logId = logResult.getOrNull()
                    if (logId != null) {
                        appendLocalAiLog(
                            AiInterventionLog(
                                id = logId,
                                interventionId = logId,
                                userId = currentUserId,
                                projectId = projectId,
                                sectionId = section.id,
                                targetSectionId = section.id,
                                assistanceMode = mode.name,
                                interventionType = AiInterventionType.LANGUAGE_REVIEW.name,
                                taskLabel = "مراجعة مقطع: ${section.title}",
                                researcherInstruction = "مراجعة مقطع: ${section.title}",
                                originalText = result.originalText,
                                suggestedText = result.suggestedText,
                                aiSuggestion = result.suggestedText,
                                rationale = result.rationale,
                                decision = AiDecision.PENDING.name,
                                modelName = "gemini-3.8-flash",
                                logged = true,
                                timestamp = Timestamp.now()
                            )
                        )
                    }
                    val logWarning = logResult.exceptionOrNull()?.let { logErr ->
                        "تم عرض المقترح، لكن تعذر توثيقه في سجل تدخل الذكاء الاصطناعي (${logErr.localizedMessage ?: "خطأ في الحفظ"}): سجل التدخل غير مكتمل."
                    }
                    if (logWarning != null) {
                        _error.value = logWarning
                    }
                    _paragraphReviewState.value = AiActionState.Success(
                        data = result,
                        logId = logId,
                        logWarning = logWarning
                    )
                }
                .onFailure { err ->
                    val aiErr = err as? RasheedAiException
                    if (aiErr?.category == AiErrorCategory.QUOTA_EXCEEDED) {
                        _error.value = aiErr.userMessage
                    }
                    _paragraphReviewState.value = AiActionState.Error(
                        message = aiErr?.userMessage
                            ?: err.localizedMessage
                            ?: "تعذر إتمام المراجعة الذكية.",
                        category = aiErr?.category
                    )
                }
        }
    }

    fun clearExploratoryDraft() {
        _exploratoryDraftState.value = AiActionState.Idle
    }

    fun notifyExploratoryDraftInserted() {
        _message.value = "تم إدراج المسودة الاستكشافية في المحرر (غير محفوظة حتى التأكيد)."
    }

    fun generateExploratoryAcademicDraft(
        project: ResearchProject,
        section: DocumentSection,
        promptOrKeywords: String
    ) {
        val cleanPrompt = promptOrKeywords.trim()
        if (cleanPrompt.isEmpty()) {
            _exploratoryDraftState.value = AiActionState.Error("يرجى إدخال موضوع الفقرة أو الكلمات المفتاحية أولاً.")
            return
        }
        viewModelScope.launch {
            _exploratoryDraftState.value = AiActionState.Loading
            aiService.generateExploratoryAcademicDraft(
                project = project,
                sectionTitle = section.title,
                promptOrKeywords = cleanPrompt
            ).onSuccess { result ->
                val logResult = repository.logAiIntervention(
                    userId = currentUserId,
                    projectId = projectId,
                    sectionId = section.id,
                    mode = AiAssistanceMode.RESEARCHER_ASSIST,
                    taskLabel = "مسودة استكشافية (بحث أكاديمي): ${section.title}",
                    originalText = cleanPrompt,
                    suggestedText = result.draftText,
                    rationale = "توليد مسودة استكشافية مدعومة بالبحث الأكاديمي من الويب",
                    decision = AiDecision.PENDING
                )
                val logId = logResult.getOrNull()
                if (logId != null) {
                    appendLocalAiLog(
                        AiInterventionLog(
                            id = logId,
                            interventionId = logId,
                            userId = currentUserId,
                            projectId = projectId,
                            sectionId = section.id,
                            targetSectionId = section.id,
                            assistanceMode = AiAssistanceMode.RESEARCHER_ASSIST.name,
                            interventionType = AiInterventionType.RESEARCH_QUESTION_REVIEW.name,
                            taskLabel = "مسودة استكشافية (بحث أكاديمي): ${section.title}",
                            researcherInstruction = cleanPrompt,
                            originalText = cleanPrompt,
                            suggestedText = result.draftText,
                            aiSuggestion = result.draftText,
                            rationale = "مسودة استكشافية من الذكاء الاصطناعي بإحالات مضمنة",
                            decision = AiDecision.PENDING.name,
                            modelName = "gemini-3.8-flash",
                            logged = true,
                            timestamp = Timestamp.now()
                        )
                    )
                }
                val logWarning = logResult.exceptionOrNull()?.let { logErr ->
                    "تم توليد المسودة الاستكشافية، لكن تعذر توثيقها في سجل تدخل الذكاء الاصطناعي (${logErr.localizedMessage ?: "خطأ في الحفظ"}): سجل التدخل غير مكتمل."
                }
                if (logWarning != null) {
                    _error.value = logWarning
                }
                _exploratoryDraftState.value = AiActionState.Success(
                    data = result,
                    logId = logId,
                    logWarning = logWarning
                )
            }.onFailure { err ->
                val aiErr = err as? RasheedAiException
                if (aiErr?.category == AiErrorCategory.QUOTA_EXCEEDED) {
                    _error.value = aiErr.userMessage
                }
                _exploratoryDraftState.value = AiActionState.Error(
                    message = aiErr?.userMessage
                        ?: err.localizedMessage
                        ?: "تعذر توليد المسودة الاستكشافية بالبحث الأكاديمي.",
                    category = aiErr?.category
                )
            }
        }
    }

    fun decideOnParagraphSuggestion(
        section: DocumentSection,
        suggestion: ParagraphSuggestionResult,
        logId: String?,
        accept: Boolean,
        onApplied: (String) -> Unit
    ) {
        viewModelScope.launch {
            if (accept) {
                repository.saveSectionWithRevision(
                    userId = currentUserId,
                    projectId = projectId,
                    section = section,
                    newContent = suggestion.suggestedText,
                    actionType = RevisionActionType.AI_ACCEPTED,
                    changeReason = "اعتماد مقترح المراجعة الذكية (${suggestion.rationale.take(120)})"
                ).onSuccess {
                    clearSectionDraftIfMatches(section.id)
                    onApplied(suggestion.suggestedText)
                    _paragraphReviewState.value = AiActionState.Idle
                    if (logId == null) {
                        _error.value = "تم اعتماد التعديل وحفظه في المتن، لكن سجل تدخل الذكاء الاصطناعي غير مكتمل لغياب معرف السجل."
                    } else {
                        repository.updateAiDecision(currentUserId, projectId, logId, AiDecision.ACCEPTED)
                            .onSuccess {
                                updateLocalAiLogDecision(logId, AiDecision.ACCEPTED, acceptedText = suggestion.suggestedText)
                                _message.value = "تم اعتماد التعديل وحفظ النسخة الأصلية في سجل الإصدارات."
                            }
                            .onFailure { logErr ->
                                _error.value = "تم اعتماد التعديل وحفظه، لكن تعذر تحديث القرار في سجل تدخل الذكاء الاصطناعي (${logErr.localizedMessage ?: "خطأ في الحفظ"}): سجل التدخل غير مكتمل."
                            }
                    }
                }.onFailure {
                    _error.value = it.localizedMessage ?: "تعذر اعتماد التعديل."
                }
            } else {
                _paragraphReviewState.value = AiActionState.Idle
                if (logId == null) {
                    _error.value = "تم رفض المقترح وإبقاء النص الأصلي، لكن سجل تدخل الذكاء الاصطناعي غير مكتمل لغياب معرف السجل."
                } else {
                    repository.updateAiDecision(currentUserId, projectId, logId, AiDecision.REJECTED)
                        .onSuccess {
                            updateLocalAiLogDecision(logId, AiDecision.REJECTED)
                            _message.value = "تم رفض المقترح والإبقاء على النص الأصلي للباحث."
                        }
                        .onFailure { logErr ->
                            _error.value = "تم رفض المقترح، لكن تعذر توثيق الرفض في سجل تدخل الذكاء الاصطناعي (${logErr.localizedMessage ?: "خطأ في الحفظ"}): سجل التدخل غير مكتمل."
                        }
                }
            }
        }
    }

    // --- Prompt 4: Indexing, Search Backends, Filtering & Evidence-Grounded RAG ---

    fun reindexSource(source: SourceRecord, project: ResearchProject? = null) {
        val method = source.discoveryMethodEnum()
        if (method != DiscoveryMethod.UPLOADED_FILE && method != DiscoveryMethod.EXTERNAL_URL) {
            _error.value = "تُفهرَس المصادر المرفوعة محلياً أو المستوردة خارجياً فقط."
            return
        }
        val sid = source.resolvedSourceId()
        if (sid.isBlank()) return
        viewModelScope.launch {
            _isIndexingPassages.value = true
            try {
                val pages = repository.observeSourcePages(currentUserId, projectId, sid).first()
                val discipline = project?.disciplineEnum()
                    ?: (projectState.value as? UiState.Success)?.data?.disciplineEnum()
                repository.reindexSourcePassages(
                    userId = currentUserId,
                    projectId = projectId,
                    source = source,
                    pages = pages,
                    projectDiscipline = discipline,
                    embeddingGenerator = buildEmbeddingGeneratorOrNull()
                ).onSuccess { count ->
                    _message.value = "تمت فهرسة $count مقطعاً من المصدر وحفظ النسخ السابقة في السجل التاريخي."
                }.onFailure { err ->
                    _error.value = err.localizedMessage ?: "تعذّر إعادة فهرسة المصدر."
                }
            } catch (e: Exception) {
                _error.value = e.localizedMessage ?: "تعذّر قراءة صفحات المصدر للفهرسة."
            } finally {
                _isIndexingPassages.value = false
            }
        }
    }

    fun reindexAllPathASources(project: ResearchProject) {
        val sources = (sourceRecordsState.value as? UiState.Success)?.data.orEmpty()
            .filter { it.discoveryMethodEnum() == DiscoveryMethod.UPLOADED_FILE }
        if (sources.isEmpty()) {
            _message.value = "لا توجد مصادر مرفوعة (المسار أ) للفهرسة حالياً."
            return
        }
        viewModelScope.launch {
            _isIndexingPassages.value = true
            var totalPassages = 0
            var failedCount = 0
            val embGen = buildEmbeddingGeneratorOrNull()
            try {
                for (src in sources) {
                    val sid = src.resolvedSourceId()
                    if (sid.isBlank()) continue
                    val pages = runCatching {
                        repository.observeSourcePages(currentUserId, projectId, sid).first()
                    }.getOrElse {
                        failedCount++
                        emptyList()
                    }
                    if (pages.isEmpty()) continue
                    repository.reindexSourcePassages(
                        userId = currentUserId,
                        projectId = projectId,
                        source = src,
                        pages = pages,
                        projectDiscipline = project.disciplineEnum(),
                        embeddingGenerator = embGen
                    ).onSuccess { count ->
                        totalPassages += count
                    }.onFailure {
                        failedCount++
                    }
                }
                if (failedCount == 0) {
                    _message.value = "تمت فهرسة $totalPassages مقطعاً عبر المصادر المرفوعة."
                } else {
                    _error.value = "تمت فهرسة $totalPassages مقطعاً مع تعذّر فهرسة $failedCount مصدر."
                }
            } finally {
                _isIndexingPassages.value = false
            }
        }
    }

    fun updateRetrievalFilter(filter: RetrievalFilter) {
        _retrievalFilter.value = filter
    }

    fun clearRetrievalFilter() {
        _retrievalFilter.value = RetrievalFilter()
    }

    fun setSearchBackend(backend: SearchBackend) {
        _selectedSearchBackend.value = backend
    }

    fun searchPassages(
        query: String,
        backend: SearchBackend = _selectedSearchBackend.value,
        filter: RetrievalFilter = _retrievalFilter.value,
        overridePassages: List<SourcePassage>? = null
    ) {
        val cleanQuery = query.trim()
        _selectedSearchBackend.value = backend
        _retrievalFilter.value = filter
        _lastRetrievalQuery.value = cleanQuery
        _acceptedPassageIds.value = emptySet()
        _rejectedPassageIds.value = emptySet()
        _ragAnalysisState.value = AiActionState.Idle

        if (cleanQuery.isEmpty()) {
            _searchHits.value = emptyList()
            _error.value = "يرجى إدخال عبارة أو كلمات للبحث في المصادر المفهرسة."
            return
        }

        viewModelScope.launch {
            _isSearchingPassages.value = true
            try {
                val basePassages = overridePassages
                    ?: (projectPassagesState.value as? UiState.Success)?.data.orEmpty()
                when (backend) {
                    SearchBackend.EXACT_TEXT -> {
                        _searchHits.value = ResearchPassageEngine.searchExactText(
                            query = cleanQuery,
                            passages = basePassages,
                            filter = filter
                        )
                    }
                    SearchBackend.KEYWORD -> {
                        _searchHits.value = ResearchPassageEngine.searchByKeywords(
                            query = cleanQuery,
                            passages = basePassages,
                            filter = filter
                        )
                    }
                    SearchBackend.SEMANTIC -> {
                        _searchHits.value = executeSemanticSearchWithFallback(
                            cleanQuery = cleanQuery,
                            basePassages = basePassages,
                            filter = filter,
                            limit = 20
                        )
                    }
                }
            } finally {
                _isSearchingPassages.value = false
            }
        }
    }

    private fun buildEmbeddingGeneratorOrNull(): (suspend (String) -> List<Double>?)? {
        return if (aiService is RestRasheedAiService) {
            { text -> aiService.generateTextEmbedding(text).getOrNull() }
        } else {
            null
        }
    }

    private suspend fun executeSemanticSearchWithFallback(
        cleanQuery: String,
        basePassages: List<SourcePassage>,
        filter: RetrievalFilter = RetrievalFilter(),
        limit: Int = 20
    ): List<PassageSearchHit> {
        val embeddingResult = aiService.generateTextEmbedding(cleanQuery)
        if (embeddingResult.isSuccess) {
            val queryVec = embeddingResult.getOrThrow()
            val hasCachedEmbeddings = basePassages.any { it.embeddingVector.isNotEmpty() }
            if (basePassages.isEmpty() || hasCachedEmbeddings) {
                return ResearchPassageEngine.searchSemanticWithVector(
                    queryVector = queryVec,
                    passages = basePassages,
                    filter = filter,
                    limit = limit
                )
            }
            if (aiService is RestRasheedAiService) {
                _message.value = RestRasheedAiService.SEMANTIC_REST_FALLBACK_MESSAGE
                return ResearchPassageEngine.searchByKeywords(
                    query = cleanQuery,
                    passages = basePassages,
                    filter = filter,
                    limit = limit
                )
            }
            return emptyList()
        }

        if (aiService is RestRasheedAiService) {
            _message.value = RestRasheedAiService.SEMANTIC_REST_FALLBACK_MESSAGE
            return ResearchPassageEngine.searchByKeywords(
                query = cleanQuery,
                passages = basePassages,
                filter = filter,
                limit = limit
            )
        }

        val err = embeddingResult.exceptionOrNull()
        _error.value = (err as? RasheedAiException)?.userMessage
            ?: err?.localizedMessage
            ?: "البحث الدلالي يتطلب إعدادات Firebase الحقيقية."
        return emptyList()
    }

    fun acceptPassageForEvidence(passageId: String) {
        if (passageId.isBlank()) return
        _acceptedPassageIds.value = _acceptedPassageIds.value + passageId
        _rejectedPassageIds.value = _rejectedPassageIds.value - passageId
    }

    fun rejectPassageForEvidence(passageId: String) {
        if (passageId.isBlank()) return
        _rejectedPassageIds.value = _rejectedPassageIds.value + passageId
        _acceptedPassageIds.value = _acceptedPassageIds.value - passageId
    }

    fun clearPassageDecision(passageId: String) {
        if (passageId.isBlank()) return
        _acceptedPassageIds.value = _acceptedPassageIds.value - passageId
        _rejectedPassageIds.value = _rejectedPassageIds.value - passageId
    }

    fun runEvidenceGroundedAnalysis(
        project: ResearchProject,
        researchQuestion: String = _lastRetrievalQuery.value,
        overrideHits: List<PassageSearchHit>? = null
    ) {
        val cleanQuestion = researchQuestion.trim().ifBlank { _lastRetrievalQuery.value.trim() }
        if (cleanQuestion.isEmpty()) {
            _ragAnalysisState.value = AiActionState.Error("يرجى إدخال السؤال البحثي قبل التحليل.")
            return
        }
        val hits = overrideHits ?: _searchHits.value
        val retrievedIds = hits.map { it.passage.resolvedPassageId() }.filter { it.isNotBlank() }.distinct()
        val retrievedSet = retrievedIds.toSet()
        val rejected = _rejectedPassageIds.value.intersect(retrievedSet)
        val explicitAccepted = _acceptedPassageIds.value.intersect(retrievedSet) - rejected

        val evidencePassages = if (explicitAccepted.isNotEmpty()) {
            hits.map { it.passage }.filter { it.resolvedPassageId() in explicitAccepted }
        } else {
            hits.map { it.passage }.filter { it.resolvedPassageId() !in rejected }
        }
        val usedIds = evidencePassages.map { it.resolvedPassageId() }.distinct()

        viewModelScope.launch {
            _ragAnalysisState.value = AiActionState.Loading
            aiService.analyzeResearchEvidence(
                project = project,
                researchQuestion = cleanQuestion,
                evidencePassages = evidencePassages
            ).onSuccess { ragResult ->
                val session = RetrievalSession(
                    userId = currentUserId,
                    projectId = projectId,
                    researchQuestion = cleanQuestion,
                    searchBackend = _selectedSearchBackend.value.name,
                    retrievedPassageIds = retrievedIds,
                    acceptedPassageIds = usedIds,
                    rejectedPassageIds = rejected.toList(),
                    geminiResponse = ragResult.analysisSummary,
                    quotations = ragResult.quotations,
                    geminiClaims = ragResult.claims,
                    hasSufficientEvidence = ragResult.hasSufficientEvidence
                )
                val saveRes = repository.saveRetrievalSession(currentUserId, projectId, session)
                val savedId = saveRes.getOrNull()
                val saveWarning = saveRes.exceptionOrNull()?.let { err ->
                    "تم عرض التحليل الموثق، لكن تعذّر حفظ جلسة الاسترجاع (${err.localizedMessage ?: "خطأ في الحفظ"})."
                }
                if (saveWarning != null) {
                    _error.value = saveWarning
                }
                _ragAnalysisState.value = AiActionState.Success(
                    data = ragResult,
                    logId = savedId,
                    logWarning = saveWarning
                )
                recordDetailedAiLog(
                    targetSectionId = null,
                    assistanceMode = AiAssistanceMode.ANALYTICAL_ASSIST,
                    interventionType = AiInterventionType.SCIENCE_REVIEW,
                    taskLabel = "تحليل علمي موثق بالأدلة",
                    researcherInstruction = cleanQuestion,
                    originalText = cleanQuestion,
                    aiSuggestion = ragResult.analysisSummary,
                    acceptedText = ragResult.analysisSummary,
                    decision = AiDecision.ACCEPTED
                )
            }.onFailure { err ->
                val aiErr = err as? RasheedAiException
                if (aiErr?.category == AiErrorCategory.QUOTA_EXCEEDED) {
                    _error.value = aiErr.userMessage
                }
                _ragAnalysisState.value = AiActionState.Error(
                    message = aiErr?.userMessage
                        ?: err.localizedMessage
                        ?: "تعذّر إجراء التحليل الموثّق بالأدلة عبر Gemini.",
                    category = aiErr?.category
                )
            }
        }
    }

    // --- Prompt 5: Tunisian Legal Research Engine Actions ---

    fun assignLegalSourceClass(
        source: SourceRecord,
        legalSourceClass: LegalSourceClass?,
        confirmedByResearcher: Boolean = true
    ) {
        if (!source.supportsLegalClassification()) {
            _error.value = "التصنيف القانوني التونسي متاح للمصادر القانونية فقط (تشريع، قرار قضائي، كتاب قانوني، مقال)."
            return
        }
        val sid = source.resolvedSourceId()
        if (sid.isBlank()) return
        viewModelScope.launch {
            _isBusy.value = true
            repository.assignLegalSourceClassification(
                userId = currentUserId,
                projectId = projectId,
                sourceId = sid,
                legalSourceClass = legalSourceClass,
                confirmedByResearcher = confirmedByResearcher
            ).onSuccess {
                _message.value = if (legalSourceClass != null) {
                    "تم تعيين التصنيف القانوني: ${legalSourceClass.labelAr}"
                } else {
                    "تمت إزالة التصنيف القانوني التونسي عن المصدر."
                }
            }.onFailure { err ->
                _error.value = err.localizedMessage ?: "تعذّر تحديث التصنيف القانوني للمصدر."
            }
            _isBusy.value = false
        }
    }

    fun updateLegalTemporalStatus(
        source: SourceRecord,
        temporalStatus: LegalTemporalStatus,
        promulgationDate: String? = null,
        publicationDate: String? = null,
        entryIntoForceDate: String? = null,
        lastAmendedDate: String? = null,
        repealDate: String? = null,
        confirmedByResearcher: Boolean = true
    ) {
        val sid = source.resolvedSourceId()
        if (sid.isBlank()) return
        viewModelScope.launch {
            _isBusy.value = true
            repository.updateLegalTemporalStatus(
                userId = currentUserId,
                projectId = projectId,
                sourceId = sid,
                temporalStatus = temporalStatus,
                promulgationDate = promulgationDate,
                publicationDate = publicationDate,
                entryIntoForceDate = entryIntoForceDate,
                lastAmendedDate = lastAmendedDate,
                repealDate = repealDate,
                temporalStatusSource = "manual",
                confirmedByResearcher = confirmedByResearcher
            ).onSuccess {
                _message.value = "تم تحديث الحالة الزمنية للمصدر: ${temporalStatus.labelAr}"
            }.onFailure { err ->
                _error.value = err.localizedMessage ?: "تعذّر تحديث الحالة الزمنية للمصدر."
            }
            _isBusy.value = false
        }
    }

    fun setLegalSourceClassFilter(filter: LegalSourceClass?) {
        _legalSourceClassFilter.value = filter
    }

    fun setLegalTemporalStatusFilter(filter: LegalTemporalStatus?) {
        _legalTemporalStatusFilter.value = filter
    }

    fun searchTunisianLegalSources(
        query: String,
        backend: SearchBackend = SearchBackend.KEYWORD,
        overridePassages: List<SourcePassage>? = null,
        overrideSources: List<SourceRecord>? = null
    ) {
        val cleanQuery = query.trim()
        _lastLegalQuestion.value = cleanQuery
        _legalAcceptedPassageIds.value = emptySet()
        _legalRejectedPassageIds.value = emptySet()
        _legalAnalysisState.value = AiActionState.Idle

        if (cleanQuery.isEmpty()) {
            _legalRetrievedHits.value = emptyList()
            _error.value = "يرجى إدخال السؤال القانوني أو عبارة البحث."
            return
        }

        viewModelScope.launch {
            _isSearchingLegal.value = true
            try {
                val basePassages = overridePassages
                    ?: (projectPassagesState.value as? UiState.Success)?.data.orEmpty()
                val sourcesList = overrideSources
                    ?: (sourceRecordsState.value as? UiState.Success)?.data.orEmpty()
                val sourcesById = sourcesList.associateBy { it.resolvedSourceId() }

                val rawHits = when (backend) {
                    SearchBackend.EXACT_TEXT -> ResearchPassageEngine.searchExactText(
                        query = cleanQuery,
                        passages = basePassages,
                        limit = 60
                    )
                    SearchBackend.KEYWORD -> ResearchPassageEngine.searchByKeywords(
                        query = cleanQuery,
                        passages = basePassages,
                        limit = 60
                    )
                    SearchBackend.SEMANTIC -> {
                        executeSemanticSearchWithFallback(
                            cleanQuery = cleanQuery,
                            basePassages = basePassages,
                            limit = 60
                        )
                    }
                }

                _legalRetrievedHits.value = TunisianLegalEngine.filterAndPrioritizeLegalHits(
                    hits = rawHits,
                    sourcesById = sourcesById,
                    classFilter = _legalSourceClassFilter.value,
                    temporalFilter = _legalTemporalStatusFilter.value
                )
            } finally {
                _isSearchingLegal.value = false
            }
        }
    }

    fun acceptLegalPassage(passageId: String) {
        if (passageId.isBlank()) return
        _legalAcceptedPassageIds.value = _legalAcceptedPassageIds.value + passageId
        _legalRejectedPassageIds.value = _legalRejectedPassageIds.value - passageId
    }

    fun rejectLegalPassage(passageId: String) {
        if (passageId.isBlank()) return
        _legalRejectedPassageIds.value = _legalRejectedPassageIds.value + passageId
        _legalAcceptedPassageIds.value = _legalAcceptedPassageIds.value - passageId
    }

    fun clearLegalPassageDecision(passageId: String) {
        if (passageId.isBlank()) return
        _legalAcceptedPassageIds.value = _legalAcceptedPassageIds.value - passageId
        _legalRejectedPassageIds.value = _legalRejectedPassageIds.value - passageId
    }

    fun runTunisianLegalAnalysis(
        project: ResearchProject,
        question: String = _lastLegalQuestion.value,
        overrideHits: List<LegalRetrievedHit>? = null,
        overrideSources: List<SourceRecord>? = null
    ) {
        val cleanQuestion = question.trim().ifBlank { _lastLegalQuestion.value.trim() }
        if (cleanQuestion.isEmpty()) {
            _legalAnalysisState.value = AiActionState.Error("يرجى كتابة السؤال القانوني قبل طلب التحليل.")
            return
        }

        val allHits = overrideHits ?: _legalRetrievedHits.value
        val retrievedIds = allHits.map { it.hit.passage.resolvedPassageId() }.toSet()
        val rejected = _legalRejectedPassageIds.value.intersect(retrievedIds)
        val explicitAccepted = _legalAcceptedPassageIds.value.intersect(retrievedIds) - rejected

        val activeHits = if (explicitAccepted.isNotEmpty()) {
            allHits.filter { it.hit.passage.resolvedPassageId() in explicitAccepted }
        } else {
            allHits.filter { it.hit.passage.resolvedPassageId() !in rejected }
        }.sortedWith(compareBy<LegalRetrievedHit>({ it.priorityTier }, { it.priorityRank }, { -it.hit.score }))

        val sourcesList = overrideSources
            ?: (sourceRecordsState.value as? UiState.Success)?.data.orEmpty()
        val researcherNotes = TunisianLegalEngine.buildResearcherReasoningClaims(sourcesList, cleanQuestion)

        viewModelScope.launch {
            _legalAnalysisState.value = AiActionState.Loading
            aiService.analyzeTunisianLegalQuestion(
                project = project,
                legalQuestion = cleanQuestion,
                legalHits = activeHits,
                researcherNotes = researcherNotes
            ).onSuccess { result ->
                val session = LegalAnalysisSession(
                    userId = currentUserId,
                    projectId = projectId,
                    legalQuestion = cleanQuestion,
                    sourceClassFilter = _legalSourceClassFilter.value?.name,
                    temporalStatusFilter = _legalTemporalStatusFilter.value?.name,
                    appliedSources = result.appliedSources,
                    analysisNarrative = result.analysisNarrative,
                    claims = result.claims,
                    uncertainties = result.uncertainties,
                    missingEvidence = result.missingEvidence,
                    acceptedPassageIds = activeHits.map { it.hit.passage.resolvedPassageId() }.distinct(),
                    rejectedPassageIds = rejected.toList(),
                    hasSufficientEvidence = result.hasSufficientEvidence
                )
                val saveRes = repository.saveLegalAnalysis(currentUserId, projectId, session)
                val savedId = saveRes.getOrNull()
                val saveWarning = saveRes.exceptionOrNull()?.let { err ->
                    "تم عرض التحليل القانوني، لكن تعذّر حفظ الجلسة (${err.localizedMessage ?: "خطأ في الحفظ"})."
                }
                if (saveWarning != null) {
                    _error.value = saveWarning
                }
                _legalAnalysisState.value = AiActionState.Success(
                    data = result,
                    logId = savedId,
                    logWarning = saveWarning
                )
                recordDetailedAiLog(
                    targetSectionId = null,
                    assistanceMode = AiAssistanceMode.ANALYTICAL_ASSIST,
                    interventionType = AiInterventionType.LEGAL_ANALYSIS,
                    taskLabel = "تحليل قانوني تونسي",
                    researcherInstruction = cleanQuestion,
                    originalText = cleanQuestion,
                    aiSuggestion = result.analysisNarrative,
                    acceptedText = result.analysisNarrative,
                    decision = AiDecision.ACCEPTED
                )
            }.onFailure { err ->
                val aiErr = err as? RasheedAiException
                _legalAnalysisState.value = AiActionState.Error(
                    message = aiErr?.userMessage
                        ?: err.localizedMessage
                        ?: "تعذّر إجراء التحليل القانوني التونسي عبر Gemini.",
                    category = aiErr?.category
                )
            }
        }
    }

    // --- Prompt 6: Islamic Studies & Fiqh Research Engine Actions (SEPARATE from Tunisian Legal Engine) ---

    fun assignIslamicSourceMetadata(
        source: SourceRecord,
        madhhab: IslamicMadhhab?,
        madhhabConfirmed: Boolean,
        authorSchool: IslamicMadhhab? = null,
        workGenre: IslamicWorkGenre? = null,
        editionName: String? = null,
        editionYear: String? = null,
        editorName: String? = null,
        publisherName: String? = null,
        volumeCount: String? = null,
        numberingSystem: HeritageNumberingSystem? = null
    ) {
        if (!source.supportsIslamicClassification()) {
            _error.value = "التصنيف الشرعي والتراثي متاح للمصادر الإسلامية فقط (فقه وأصول، تراث إسلامي، حديث وتفسير)."
            return
        }
        val sid = source.resolvedSourceId()
        if (sid.isBlank()) return
        viewModelScope.launch {
            _isBusy.value = true
            repository.assignIslamicSourceMetadata(
                userId = currentUserId,
                projectId = projectId,
                sourceId = sid,
                madhhab = madhhab,
                madhhabConfirmed = madhhabConfirmed,
                authorSchool = authorSchool,
                workGenre = workGenre,
                editionName = editionName,
                editionYear = editionYear,
                editorName = editorName,
                publisherName = publisherName,
                volumeCount = volumeCount,
                numberingSystem = numberingSystem
            ).onSuccess {
                _message.value = "تم تحديث التصنيف الشرعي وبيانات الطبعة للمصدر: ${source.title}"
            }.onFailure { err ->
                _error.value = err.localizedMessage ?: "تعذّر تحديث التصنيف الشرعي للمصدر."
            }
            _isBusy.value = false
        }
    }

    fun toggleMadhhabFilter(madhhab: IslamicMadhhab) {
        val current = _selectedMadhhabFilters.value
        _selectedMadhhabFilters.value = if (madhhab in current) current - madhhab else current + madhhab
    }

    fun clearMadhhabFilters() {
        _selectedMadhhabFilters.value = emptySet()
    }

    fun setIslamicWorkGenreFilter(genre: IslamicWorkGenre?) {
        _selectedWorkGenreFilter.value = genre
    }

    fun toggleIslamicPassageLabel(label: IslamicPassageLabel) {
        val current = _visibleIslamicLabels.value
        _visibleIslamicLabels.value = if (label in current) current - label else current + label
    }

    fun searchIslamicSources(
        query: String,
        backend: SearchBackend = SearchBackend.KEYWORD,
        overridePassages: List<SourcePassage>? = null,
        overrideSources: List<SourceRecord>? = null
    ) {
        val cleanQuery = query.trim()
        _lastIslamicQuestion.value = cleanQuery
        _islamicAcceptedPassageIds.value = emptySet()
        _islamicRejectedPassageIds.value = emptySet()
        _islamicAnalysisState.value = AiActionState.Idle

        if (cleanQuery.isEmpty()) {
            _islamicRetrievedHits.value = emptyList()
            _error.value = "يرجى إدخال المسألة الشرعية أو كلمات البحث."
            return
        }

        viewModelScope.launch {
            _isSearchingIslamic.value = true
            try {
                val basePassages = overridePassages
                    ?: (projectPassagesState.value as? UiState.Success)?.data.orEmpty()
                val sourcesList = overrideSources
                    ?: (sourceRecordsState.value as? UiState.Success)?.data.orEmpty()
                val sourcesById = sourcesList.associateBy { it.resolvedSourceId() }

                val rawHits = when (backend) {
                    SearchBackend.EXACT_TEXT -> ResearchPassageEngine.searchExactText(
                        query = cleanQuery,
                        passages = basePassages,
                        limit = 60
                    )
                    SearchBackend.KEYWORD -> ResearchPassageEngine.searchByKeywords(
                        query = cleanQuery,
                        passages = basePassages,
                        limit = 60
                    )
                    SearchBackend.SEMANTIC -> {
                        executeSemanticSearchWithFallback(
                            cleanQuery = cleanQuery,
                            basePassages = basePassages,
                            limit = 60
                        )
                    }
                }

                _islamicRetrievedHits.value = IslamicResearchEngine.filterAndInspectIslamicHits(
                    hits = rawHits,
                    sourcesById = sourcesById,
                    madhhabFilters = _selectedMadhhabFilters.value,
                    workGenreFilter = _selectedWorkGenreFilter.value,
                    visibleLabels = _visibleIslamicLabels.value
                )
            } finally {
                _isSearchingIslamic.value = false
            }
        }
    }

    fun acceptIslamicPassage(passageId: String) {
        if (passageId.isBlank()) return
        _islamicAcceptedPassageIds.value = _islamicAcceptedPassageIds.value + passageId
        _islamicRejectedPassageIds.value = _islamicRejectedPassageIds.value - passageId
    }

    fun rejectIslamicPassage(passageId: String) {
        if (passageId.isBlank()) return
        _islamicRejectedPassageIds.value = _islamicRejectedPassageIds.value + passageId
        _islamicAcceptedPassageIds.value = _islamicAcceptedPassageIds.value - passageId
    }

    fun clearIslamicPassageDecision(passageId: String) {
        if (passageId.isBlank()) return
        _islamicAcceptedPassageIds.value = _islamicAcceptedPassageIds.value - passageId
        _islamicRejectedPassageIds.value = _islamicRejectedPassageIds.value - passageId
    }

    fun runIslamicAnalysis(
        project: ResearchProject,
        question: String = _lastIslamicQuestion.value,
        overrideHits: List<IslamicRetrievedHit>? = null,
        overrideSources: List<SourceRecord>? = null
    ) {
        val cleanQuestion = question.trim().ifBlank { _lastIslamicQuestion.value.trim() }
        if (cleanQuestion.isEmpty()) {
            _islamicAnalysisState.value = AiActionState.Error("يرجى كتابة المسألة الشرعية أو الفقهية قبل طلب التحليل.")
            return
        }

        val allHits = (overrideHits ?: _islamicRetrievedHits.value)
            .filter { IslamicResearchEngine.isIslamicSource(it.source) }
        val retrievedIds = allHits.map { it.hit.passage.resolvedPassageId() }.toSet()
        val rejected = _islamicRejectedPassageIds.value.intersect(retrievedIds)
        val explicitAccepted = _islamicAcceptedPassageIds.value.intersect(retrievedIds) - rejected

        val activeHits = if (explicitAccepted.isNotEmpty()) {
            allHits.filter { it.hit.passage.resolvedPassageId() in explicitAccepted }
        } else {
            allHits.filter { it.hit.passage.resolvedPassageId() !in rejected }
        }

        val sourcesList = overrideSources
            ?: (sourceRecordsState.value as? UiState.Success)?.data.orEmpty()
        val researcherNotes = IslamicResearchEngine.buildResearcherNoteClaims(sourcesList, cleanQuestion)

        viewModelScope.launch {
            _islamicAnalysisState.value = AiActionState.Loading
            aiService.analyzeIslamicResearchQuestion(
                project = project,
                researchQuestion = cleanQuestion,
                islamicHits = activeHits,
                researcherNotes = researcherNotes
            ).onSuccess { result ->
                val allLabels = IslamicPassageLabel.entries.toSet()
                val hiddenLabels = (allLabels - _visibleIslamicLabels.value).map { it.name }
                val session = IslamicAnalysisSession(
                    userId = currentUserId,
                    projectId = projectId,
                    researchQuestion = cleanQuestion,
                    madhhabFilters = _selectedMadhhabFilters.value.map { it.name },
                    workGenreFilter = _selectedWorkGenreFilter.value?.name,
                    hiddenLabels = hiddenLabels,
                    appliedSources = result.appliedSources,
                    madhhabPositions = result.madhhabPositions,
                    disagreements = result.disagreements,
                    analysisNarrative = result.analysisNarrative,
                    claims = result.claims,
                    uncertainties = result.uncertainties,
                    missingEvidence = result.missingEvidence,
                    acceptedPassageIds = activeHits.map { it.hit.passage.resolvedPassageId() }.distinct(),
                    rejectedPassageIds = rejected.toList(),
                    hasSufficientEvidence = result.hasSufficientEvidence
                )
                val saveRes = repository.saveIslamicAnalysis(currentUserId, projectId, session)
                val savedId = saveRes.getOrNull()
                val saveWarning = saveRes.exceptionOrNull()?.let { err ->
                    "تم عرض التحليل الفقهي، لكن تعذّر حفظ الجلسة (${err.localizedMessage ?: "خطأ في الحفظ"})."
                }
                if (saveWarning != null) {
                    _error.value = saveWarning
                }
                _islamicAnalysisState.value = AiActionState.Success(
                    data = result,
                    logId = savedId,
                    logWarning = saveWarning
                )
                recordDetailedAiLog(
                    targetSectionId = null,
                    assistanceMode = AiAssistanceMode.ANALYTICAL_ASSIST,
                    interventionType = AiInterventionType.ISLAMIC_ANALYSIS,
                    taskLabel = "تحليل شرعي وفقهي",
                    researcherInstruction = cleanQuestion,
                    originalText = cleanQuestion,
                    aiSuggestion = result.analysisNarrative,
                    acceptedText = result.analysisNarrative,
                    decision = AiDecision.ACCEPTED
                )
            }.onFailure { err ->
                val aiErr = err as? RasheedAiException
                _islamicAnalysisState.value = AiActionState.Error(
                    message = aiErr?.userMessage
                        ?: err.localizedMessage
                        ?: "تعذّر إجراء التحليل الفقهي عبر Gemini.",
                    category = aiErr?.category
                )
            }
        }
    }

    // --- Prompt 7 Part A Actions: Previous Studies & Research Gap Analysis ---

    fun saveOrUpdatePreviousStudy(record: PreviousStudyRecord) {
        val sanitized = PreviousStudiesEngine.sanitizeStudyRecord(
            record.copy(userId = currentUserId, projectId = projectId)
        )
        if (sanitized.title.isBlank()) {
            _error.value = "يرجى إدخال عنوان الدراسة السابقة."
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val studyId = sanitized.resolvedStudyId()
            if (studyId.isBlank()) {
                repository.savePreviousStudy(currentUserId, projectId, sanitized)
                    .onSuccess {
                        _message.value = if (!sanitized.fullTextAvailable) {
                            "تم حفظ الدراسة السابقة بحالة بيانات وصفية فقط (METADATA_ONLY)."
                        } else {
                            "تمت إضافة الدراسة السابقة إلى السجل."
                        }
                    }
                    .onFailure { err ->
                        _error.value = err.localizedMessage ?: "تعذّر حفظ الدراسة السابقة."
                    }
            } else {
                repository.updatePreviousStudy(currentUserId, projectId, sanitized)
                    .onSuccess {
                        _message.value = "تم تحديث سجل الدراسة السابقة."
                    }
                    .onFailure { err ->
                        _error.value = err.localizedMessage ?: "تعذّر تحديث الدراسة السابقة."
                    }
            }
            _isBusy.value = false
        }
    }

    fun deletePreviousStudy(studyId: String) {
        if (studyId.isBlank()) return
        viewModelScope.launch {
            _isBusy.value = true
            repository.deletePreviousStudy(currentUserId, projectId, studyId)
                .onSuccess { _message.value = "تم حذف الدراسة السابقة." }
                .onFailure { err -> _error.value = err.localizedMessage ?: "تعذّر حذف الدراسة السابقة." }
            _isBusy.value = false
        }
    }

    fun updatePreviousStudyComparisonConclusion(conclusion: String) {
        _previousStudyTableConclusion.value = conclusion
    }

    fun setMinGapAnalysisStudies(minStudies: Int) {
        _minGapAnalysisStudies.value = minStudies.coerceIn(1, 10)
    }

    fun requestResearchGapAnalysis(
        project: ResearchProject,
        query: String,
        overrideStudies: List<PreviousStudyRecord>? = null,
        overridePassages: List<SourcePassage>? = null
    ) {
        val cleanQuery = query.trim()
        if (cleanQuery.isEmpty()) {
            _gapAnalysisState.value = AiActionState.Error("يرجى كتابة موضوع البحث أو الكلمات المفتاحية قبل طلب تحليل الفجوة.")
            return
        }

        val studies = overrideStudies
            ?: (previousStudiesState.value as? UiState.Success)?.data.orEmpty()
        val threshold = _minGapAnalysisStudies.value
        val eligibility = PreviousStudiesEngine.checkGapAnalysisEligibility(studies, threshold)
        if (!eligibility.eligible) {
            _gapAnalysisState.value = AiActionState.Error(
                eligibility.reasonAr ?: "عدد الدراسات المحللة بالكامل غير كافٍ لتحليل الفجوة."
            )
            return
        }

        val allPassages = overridePassages
            ?: (projectPassagesState.value as? UiState.Success)?.data.orEmpty()
        val scopedPassages = PreviousStudiesEngine.filterPassagesForGapAnalysis(
            analyzedStudies = eligibility.analyzedStudies,
            allPassages = allPassages
        )
        if (scopedPassages.isEmpty()) {
            _gapAnalysisState.value = AiActionState.Error(
                "لا توجد مقاطع نصية مفهرسة للدراسات ذات النص الكامل؛ يرجى فهرسة نصوصها أولاً."
            )
            return
        }

        viewModelScope.launch {
            _gapAnalysisState.value = AiActionState.Loading
            aiService.analyzeResearchGaps(
                project = project,
                query = cleanQuery,
                analyzedStudies = eligibility.analyzedStudies,
                analyzedPassages = scopedPassages,
                minRequiredStudies = threshold
            ).onSuccess { result ->
                _gapAnalysisState.value = AiActionState.Success(result)
                val gapSummaryText = result.possibleGaps
                    .joinToString("\n") { "${it.gapTitle}: ${it.gapDescription}" }
                    .ifBlank { result.limitations }
                    .take(4000)
                recordDetailedAiLog(
                    targetSectionId = null,
                    assistanceMode = AiAssistanceMode.ANALYTICAL_ASSIST,
                    interventionType = AiInterventionType.PREVIOUS_STUDIES_ANALYSIS,
                    taskLabel = "تحليل الدراسات السابقة والفجوة البحثية",
                    researcherInstruction = cleanQuery,
                    originalText = cleanQuery,
                    aiSuggestion = gapSummaryText,
                    acceptedText = gapSummaryText,
                    decision = AiDecision.ACCEPTED
                )
            }.onFailure { err ->
                val aiErr = err as? RasheedAiException
                _gapAnalysisState.value = AiActionState.Error(
                    message = aiErr?.userMessage
                        ?: err.localizedMessage
                        ?: "تعذّر تحليل الفجوة البحثية عبر Gemini.",
                    category = aiErr?.category
                )
            }
        }
    }

    // --- Prompt 7 Part B Actions: Comparative Research Orchestration (الباب 16) ---

    fun bindLegalAnalysisForComparison(session: LegalAnalysisSession?) {
        _selectedLegalSessionForComparison.value = session
        _comparativeAnalysisState.value = AiActionState.Idle
    }

    fun bindIslamicAnalysisForComparison(session: IslamicAnalysisSession?) {
        _selectedIslamicSessionForComparison.value = session
        _comparativeAnalysisState.value = AiActionState.Idle
    }

    fun runLegalSubAnalysisForComparison(
        project: ResearchProject,
        legalSubQuestion: String,
        overridePassages: List<SourcePassage>? = null,
        overrideSources: List<SourceRecord>? = null
    ) {
        val cleanSubQ = legalSubQuestion.trim()
        if (cleanSubQ.isEmpty()) {
            _legalAnalysisState.value = AiActionState.Error("يرجى كتابة الشق القانوني التونسي قبل التحليل.")
            return
        }
        val basePassages = overridePassages
            ?: (projectPassagesState.value as? UiState.Success)?.data.orEmpty()
        val sourcesList = overrideSources
            ?: (sourceRecordsState.value as? UiState.Success)?.data.orEmpty()
        val sourcesById = sourcesList.associateBy { it.resolvedSourceId() }

        val rawHits = ResearchPassageEngine.searchByKeywords(
            query = cleanSubQ,
            passages = basePassages,
            limit = 60
        )
        val prioritizedHits = TunisianLegalEngine.filterAndPrioritizeLegalHits(
            hits = rawHits,
            sourcesById = sourcesById,
            classFilter = _legalSourceClassFilter.value,
            temporalFilter = _legalTemporalStatusFilter.value
        )
        val researcherNotes = TunisianLegalEngine.buildResearcherReasoningClaims(sourcesList, cleanSubQ)

        viewModelScope.launch {
            _legalAnalysisState.value = AiActionState.Loading
            aiService.analyzeTunisianLegalQuestion(
                project = project,
                legalQuestion = cleanSubQ,
                legalHits = prioritizedHits,
                researcherNotes = researcherNotes
            ).onSuccess { result ->
                val pendingSession = LegalAnalysisSession(
                    userId = currentUserId,
                    projectId = projectId,
                    legalQuestion = cleanSubQ,
                    sourceClassFilter = _legalSourceClassFilter.value?.name,
                    temporalStatusFilter = _legalTemporalStatusFilter.value?.name,
                    appliedSources = result.appliedSources,
                    analysisNarrative = result.analysisNarrative,
                    claims = result.claims,
                    uncertainties = result.uncertainties,
                    missingEvidence = result.missingEvidence,
                    acceptedPassageIds = prioritizedHits.map { it.hit.passage.resolvedPassageId() }.distinct(),
                    rejectedPassageIds = emptyList(),
                    hasSufficientEvidence = result.hasSufficientEvidence
                )
                val saveRes = repository.saveLegalAnalysis(currentUserId, projectId, pendingSession)
                val savedId = saveRes.getOrNull() ?: "leg_cmp_${System.currentTimeMillis()}"
                val boundSession = pendingSession.copy(id = savedId, analysisId = savedId)
                _selectedLegalSessionForComparison.value = boundSession
                _legalAnalysisState.value = AiActionState.Success(
                    data = result,
                    logId = saveRes.getOrNull(),
                    logWarning = saveRes.exceptionOrNull()?.localizedMessage
                )
                recordDetailedAiLog(
                    targetSectionId = null,
                    assistanceMode = AiAssistanceMode.ANALYTICAL_ASSIST,
                    interventionType = AiInterventionType.LEGAL_ANALYSIS,
                    taskLabel = "تحليل الشق القانوني للمقارنة",
                    researcherInstruction = cleanSubQ,
                    originalText = cleanSubQ,
                    aiSuggestion = result.analysisNarrative,
                    acceptedText = result.analysisNarrative,
                    decision = AiDecision.ACCEPTED
                )
            }.onFailure { err ->
                val aiErr = err as? RasheedAiException
                _legalAnalysisState.value = AiActionState.Error(
                    message = aiErr?.userMessage
                        ?: err.localizedMessage
                        ?: "تعذّر تحليل الشق القانوني التونسي.",
                    category = aiErr?.category
                )
            }
        }
    }

    fun runIslamicSubAnalysisForComparison(
        project: ResearchProject,
        islamicSubQuestion: String,
        overridePassages: List<SourcePassage>? = null,
        overrideSources: List<SourceRecord>? = null
    ) {
        val cleanSubQ = islamicSubQuestion.trim()
        if (cleanSubQ.isEmpty()) {
            _islamicAnalysisState.value = AiActionState.Error("يرجى كتابة الشق الشرعي الإسلامي قبل التحليل.")
            return
        }
        val basePassages = overridePassages
            ?: (projectPassagesState.value as? UiState.Success)?.data.orEmpty()
        val sourcesList = overrideSources
            ?: (sourceRecordsState.value as? UiState.Success)?.data.orEmpty()
        val sourcesById = sourcesList.associateBy { it.resolvedSourceId() }

        val rawHits = ResearchPassageEngine.searchByKeywords(
            query = cleanSubQ,
            passages = basePassages,
            limit = 60
        )
        val islamicHits = IslamicResearchEngine.filterAndInspectIslamicHits(
            hits = rawHits,
            sourcesById = sourcesById,
            madhhabFilters = _selectedMadhhabFilters.value,
            workGenreFilter = _selectedWorkGenreFilter.value,
            visibleLabels = _visibleIslamicLabels.value
        )
        val researcherNotes = IslamicResearchEngine.buildResearcherNoteClaims(sourcesList, cleanSubQ)

        viewModelScope.launch {
            _islamicAnalysisState.value = AiActionState.Loading
            aiService.analyzeIslamicResearchQuestion(
                project = project,
                researchQuestion = cleanSubQ,
                islamicHits = islamicHits,
                researcherNotes = researcherNotes
            ).onSuccess { result ->
                val hiddenLabels = (IslamicPassageLabel.entries.toSet() - _visibleIslamicLabels.value).map { it.name }
                val pendingSession = IslamicAnalysisSession(
                    userId = currentUserId,
                    projectId = projectId,
                    researchQuestion = cleanSubQ,
                    madhhabFilters = _selectedMadhhabFilters.value.map { it.name },
                    workGenreFilter = _selectedWorkGenreFilter.value?.name,
                    hiddenLabels = hiddenLabels,
                    appliedSources = result.appliedSources,
                    madhhabPositions = result.madhhabPositions,
                    disagreements = result.disagreements,
                    analysisNarrative = result.analysisNarrative,
                    claims = result.claims,
                    uncertainties = result.uncertainties,
                    missingEvidence = result.missingEvidence,
                    acceptedPassageIds = islamicHits.map { it.hit.passage.resolvedPassageId() }.distinct(),
                    rejectedPassageIds = emptyList(),
                    hasSufficientEvidence = result.hasSufficientEvidence
                )
                val saveRes = repository.saveIslamicAnalysis(currentUserId, projectId, pendingSession)
                val savedId = saveRes.getOrNull() ?: "isl_cmp_${System.currentTimeMillis()}"
                val boundSession = pendingSession.copy(id = savedId, analysisId = savedId)
                _selectedIslamicSessionForComparison.value = boundSession
                _islamicAnalysisState.value = AiActionState.Success(
                    data = result,
                    logId = saveRes.getOrNull(),
                    logWarning = saveRes.exceptionOrNull()?.localizedMessage
                )
                recordDetailedAiLog(
                    targetSectionId = null,
                    assistanceMode = AiAssistanceMode.ANALYTICAL_ASSIST,
                    interventionType = AiInterventionType.ISLAMIC_ANALYSIS,
                    taskLabel = "تحليل الشق الشرعي للمقارنة",
                    researcherInstruction = cleanSubQ,
                    originalText = cleanSubQ,
                    aiSuggestion = result.analysisNarrative,
                    acceptedText = result.analysisNarrative,
                    decision = AiDecision.ACCEPTED
                )
            }.onFailure { err ->
                val aiErr = err as? RasheedAiException
                _islamicAnalysisState.value = AiActionState.Error(
                    message = aiErr?.userMessage
                        ?: err.localizedMessage
                        ?: "تعذّر تحليل الشق الشرعي الإسلامي.",
                    category = aiErr?.category
                )
            }
        }
    }

    fun runComparativeAnalysis(
        project: ResearchProject,
        comparativeQuestion: String
    ) {
        val cleanQuestion = comparativeQuestion.trim()
        if (cleanQuestion.isEmpty()) {
            _comparativeAnalysisState.value = AiActionState.Error("يرجى كتابة المسألة المقارنة الجامعة أولاً.")
            return
        }

        val legalSession = _selectedLegalSessionForComparison.value
        val islamicSession = _selectedIslamicSessionForComparison.value
        val readiness = ComparativeResearchEngine.checkOrchestrationReadiness(
            legalSession = legalSession,
            islamicSession = islamicSession
        )
        if (!readiness.ready || legalSession == null || islamicSession == null) {
            _comparativeAnalysisState.value = AiActionState.Error(
                readiness.reasonAr ?: ComparativeResearchEngine.BOTH_SIDES_REQUIRED_MESSAGE
            )
            return
        }

        viewModelScope.launch {
            _comparativeAnalysisState.value = AiActionState.Loading
            aiService.analyzeComparativeQuestion(
                project = project,
                comparativeQuestion = cleanQuestion,
                legalSession = legalSession,
                islamicSession = islamicSession
            ).onSuccess { output ->
                val session = ComparativeAnalysisSession(
                    userId = currentUserId,
                    projectId = projectId,
                    comparativeQuestion = cleanQuestion,
                    legalSubQuestion = legalSession.legalQuestion,
                    islamicSubQuestion = islamicSession.researchQuestion,
                    legalAnalysisId = output.legalAnalysisId,
                    islamicAnalysisId = output.islamicAnalysisId,
                    legalSourceSummary = output.legalSourceSummary,
                    islamicSourceSummary = output.islamicSourceSummary,
                    terminologyMappings = output.terminologyMappings,
                    pointsOfAgreement = output.pointsOfAgreement,
                    pointsOfDifference = output.pointsOfDifference,
                    comparativeSynthesis = output.comparativeSynthesis,
                    methodologicalWarnings = output.methodologicalWarnings,
                    hasSufficientEvidence = output.hasSufficientEvidence
                )
                val saveRes = repository.saveComparativeAnalysis(currentUserId, projectId, session)
                val savedId = saveRes.getOrNull()
                val saveWarning = saveRes.exceptionOrNull()?.let { err ->
                    "تم عرض التركيب المقارن، لكن تعذّر حفظ الجلسة (${err.localizedMessage ?: "خطأ في الحفظ"})."
                }
                if (saveWarning != null) {
                    _error.value = saveWarning
                }
                _comparativeAnalysisState.value = AiActionState.Success(
                    data = output,
                    logId = savedId,
                    logWarning = saveWarning
                )
                recordDetailedAiLog(
                    targetSectionId = null,
                    assistanceMode = AiAssistanceMode.ANALYTICAL_ASSIST,
                    interventionType = AiInterventionType.COMPARATIVE_ANALYSIS,
                    taskLabel = "تركيب البحث المقارن",
                    researcherInstruction = cleanQuestion,
                    originalText = cleanQuestion,
                    aiSuggestion = output.comparativeSynthesis,
                    acceptedText = output.comparativeSynthesis,
                    decision = AiDecision.ACCEPTED
                )
            }.onFailure { err ->
                val aiErr = err as? RasheedAiException
                _comparativeAnalysisState.value = AiActionState.Error(
                    message = aiErr?.userMessage
                        ?: err.localizedMessage
                        ?: "تعذّر إجراء التركيب المقارن عبر Gemini.",
                    category = aiErr?.category
                )
            }
        }
    }

    fun updateComparativeResearcherConclusion(comparisonId: String, conclusion: String) {
        if (comparisonId.isBlank()) return
        viewModelScope.launch {
            _isBusy.value = true
            repository.updateComparativeConclusion(currentUserId, projectId, comparisonId, conclusion)
                .onSuccess { _message.value = "تم حفظ الخلاصة المقارنة المعتمدة من الباحث." }
                .onFailure { err -> _error.value = err.localizedMessage ?: "تعذّر حفظ الخلاصة المقارنة." }
            _isBusy.value = false
        }
    }

    fun deleteComparativeAnalysis(comparisonId: String) {
        if (comparisonId.isBlank()) return
        viewModelScope.launch {
            _isBusy.value = true
            repository.deleteComparativeAnalysis(currentUserId, projectId, comparisonId)
                .onSuccess { _message.value = "تم حذف جلسة البحث المقارن." }
                .onFailure { err -> _error.value = err.localizedMessage ?: "تعذّر حذف جلسة البحث المقارن." }
            _isBusy.value = false
        }
    }

    // --- Prompt 8a: Academic Language & Style Review (Part A ONLY) ---

    fun setLanguageReviewScope(scope: ReviewScope) {
        _selectedLanguageScope.value = scope
    }

    fun runLanguageStyleReview(
        project: ResearchProject,
        scope: ReviewScope,
        sections: List<DocumentSection>,
        outlineNodes: List<OutlineNode> = emptyList(),
        targetSectionId: String? = null,
        targetChapterNodeId: String? = null,
        targetParagraphIndex: Int = 0,
        targetSentenceIndex: Int = 0,
        useAiModel: Boolean = false,
        requestedInstruction: String? = null
    ) {
        _selectedLanguageScope.value = scope
        val resolvedSections = when (scope) {
            ReviewScope.CHAPTER -> {
                val chapterNode = outlineNodes.firstOrNull {
                    it.id == targetChapterNodeId && it.levelEnum() == OutlineLevel.CHAPTER
                } ?: outlineNodes.firstOrNull { it.levelEnum() == OutlineLevel.CHAPTER }
                if (chapterNode != null) {
                    LanguageStyleReviewEngine.resolveChapterSections(chapterNode, outlineNodes, sections)
                        .ifEmpty { sections }
                } else {
                    sections
                }
            }
            ReviewScope.FULL_RESEARCH -> sections
            ReviewScope.SECTION, ReviewScope.PARAGRAPH, ReviewScope.SENTENCE -> {
                val sec = sections.firstOrNull { it.id == targetSectionId } ?: sections.firstOrNull()
                if (sec != null) listOf(sec) else emptyList()
            }
        }.map { sec ->
            val draft = _unsavedSectionDrafts.value[sec.id]
            if (draft != null) sec.copy(content = draft) else sec
        }

        if (resolvedSections.isEmpty() || resolvedSections.all { it.content.isBlank() }) {
            _languageReviewState.value = AiActionState.Error("لا يوجد نص مكتوب في النطاق المختار للمراجعة اللغوية والأسلوبية.")
            return
        }

        viewModelScope.launch {
            _languageReviewState.value = AiActionState.Loading
            val reviewResult = if (useAiModel) {
                aiService.reviewLanguageAndStyle(
                    project = project,
                    scope = scope,
                    sections = resolvedSections,
                    targetSectionId = targetSectionId,
                    targetParagraphIndex = targetParagraphIndex,
                    targetSentenceIndex = targetSentenceIndex,
                    requestedInstruction = requestedInstruction
                )
            } else {
                Result.success(
                    LanguageStyleReviewEngine.analyzeOffline(
                        project = project,
                        scope = scope,
                        sections = resolvedSections,
                        targetSectionId = targetSectionId,
                        targetParagraphIndex = targetParagraphIndex,
                        targetSentenceIndex = targetSentenceIndex,
                        requestedInstruction = requestedInstruction
                    )
                )
            }

            reviewResult.onSuccess { output ->
                _languageReviewOutOfScopeNotices.value = output.outOfScopeNotices
                val saveRes = repository.saveLanguageReviewSessionAndSuggestions(
                    userId = currentUserId,
                    projectId = projectId,
                    scope = output.scope,
                    targetRef = output.targetRef,
                    suggestions = output.suggestions,
                    aiInvoked = output.aiInvoked,
                    markCompletedOnCreate = false
                )
                val persistedSessionId = saveRes.getOrNull() ?: "local_sess_${System.currentTimeMillis()}"
                val linkedSuggestions = output.suggestions.map { it.copy(sessionId = persistedSessionId) }
                _localReviewSuggestions.value = (linkedSuggestions + _localReviewSuggestions.value)
                    .distinctBy { it.resolvedSuggestionId() }
                _localReviewSessions.value = listOf(
                    ReviewSession(
                        id = persistedSessionId,
                        sessionId = persistedSessionId,
                        userId = currentUserId,
                        projectId = projectId,
                        scope = output.scope.name,
                        targetRef = output.targetRef,
                        language = LanguageStyleReviewEngine.LANGUAGE_AR,
                        suggestionsGenerated = linkedSuggestions.size.toLong(),
                        suggestionsAccepted = 0L,
                        suggestionsRejected = 0L,
                        aiInvoked = output.aiInvoked
                    )
                ) + _localReviewSessions.value

                val warning = saveRes.exceptionOrNull()?.localizedMessage
                _languageReviewState.value = AiActionState.Success(
                    data = output.copy(suggestions = linkedSuggestions),
                    logId = saveRes.getOrNull(),
                    logWarning = warning
                )
                if (output.aiInvoked) {
                    recordDetailedAiLog(
                        targetSectionId = targetSectionId,
                        assistanceMode = AiAssistanceMode.EDITORIAL_ASSIST,
                        interventionType = AiInterventionType.LANGUAGE_REVIEW,
                        taskLabel = "مراجعة لغوية وأسلوبية (${output.scope.labelAr})",
                        researcherInstruction = requestedInstruction ?: output.scope.labelAr,
                        originalText = resolvedSections.joinToString("\n") { it.content }.take(4000),
                        aiSuggestion = linkedSuggestions.joinToString("\n") { it.proposedText }.take(4000),
                        decision = AiDecision.PENDING
                    )
                }
                _message.value = if (linkedSuggestions.isEmpty()) {
                    "اكتملت المراجعة اللغوية والأسلوبية (${output.scope.labelAr}) دون ملاحظات جديدة."
                } else {
                    "تم استخراج ${linkedSuggestions.size} مقترحاً لغوياً وأسلوبياً (${output.scope.labelAr}) دون المساس بالمتن."
                }
            }.onFailure { err ->
                val aiErr = err as? RasheedAiException
                _languageReviewState.value = AiActionState.Error(
                    message = aiErr?.userMessage
                        ?: err.localizedMessage
                        ?: "تعذّر إتمام المراجعة اللغوية والأسلوبية.",
                    category = aiErr?.category
                )
            }
        }
    }

    fun applyLanguageSuggestion(
        suggestion: ReviewSuggestion,
        section: DocumentSection,
        editedText: String? = null
    ) {
        val currentText = _unsavedSectionDrafts.value[section.id] ?: section.content
        val cleanEdited = editedText?.trim()?.takeIf { it.isNotEmpty() }
        val patchedResult = LanguageStyleReviewEngine.applySuggestionToSectionContent(
            currentContent = currentText,
            suggestion = suggestion,
            editedTextOverride = cleanEdited
        )
        val newContent = patchedResult.getOrElse { err ->
            _error.value = err.localizedMessage ?: "تعذّر تطبيق المقترح على المقطع."
            return
        }

        val isEdited = cleanEdited != null && cleanEdited != suggestion.proposedText
        val newStatus = if (isEdited) SuggestionStatus.EDITED else SuggestionStatus.ACCEPTED
        val actionType = if (isEdited) RevisionActionType.AI_MODIFIED else RevisionActionType.AI_ACCEPTED
        val reason = "مراجعة لغوية (${suggestion.issueTypeEnum().labelAr}): ${suggestion.explanation.take(120)}"

        viewModelScope.launch {
            _isBusy.value = true
            repository.saveSectionWithRevision(
                userId = currentUserId,
                projectId = projectId,
                section = section.copy(content = currentText),
                newContent = newContent,
                actionType = actionType,
                changeReason = reason
            ).onSuccess {
                clearSectionDraftIfMatches(section.id)
                syncSectionFootnotesAfterContentChange(section.id, newContent)
                repository.updateReviewSuggestionDecision(
                    userId = currentUserId,
                    projectId = projectId,
                    suggestionId = suggestion.resolvedSuggestionId(),
                    status = newStatus,
                    researcherEditedText = if (newStatus == SuggestionStatus.EDITED) cleanEdited else null
                )
                _localReviewSuggestions.value = _localReviewSuggestions.value.map { item ->
                    if (item.resolvedSuggestionId() == suggestion.resolvedSuggestionId()) {
                        item.copy(
                            status = newStatus.name,
                            researcherEditedText = if (newStatus == SuggestionStatus.EDITED) cleanEdited else null
                        )
                    } else {
                        item
                    }
                }
                val intType = if (suggestion.issueTypeEnum().name in setOf("REPETITION", "TRANSITION_GAP", "STYLE_TONE", "WORDINESS")) {
                    AiInterventionType.STYLE_REVIEW
                } else {
                    AiInterventionType.LANGUAGE_REVIEW
                }
                appendLocalAiLog(
                    AiInterventionLog(
                        id = "lang_dec_${suggestion.resolvedSuggestionId()}",
                        interventionId = "lang_dec_${suggestion.resolvedSuggestionId()}",
                        userId = currentUserId,
                        projectId = projectId,
                        sectionId = section.id,
                        targetSectionId = section.id,
                        assistanceMode = AiAssistanceMode.EDITORIAL_ASSIST.name,
                        interventionType = intType.name,
                        taskLabel = "اعتماد مقترح المراجعة اللغوية (${suggestion.issueTypeEnum().labelAr})",
                        researcherInstruction = suggestion.issueTypeEnum().labelAr,
                        originalText = suggestion.originalText,
                        suggestedText = cleanEdited ?: suggestion.proposedText,
                        aiSuggestion = suggestion.proposedText,
                        researcherEdit = if (isEdited) cleanEdited else null,
                        acceptedText = cleanEdited ?: suggestion.proposedText,
                        rationale = suggestion.explanation,
                        decision = if (isEdited) AiDecision.EDITED_ACCEPTED.name else AiDecision.ACCEPTED.name,
                        modelName = "gemini-3.8-flash",
                        logged = true,
                        timestamp = Timestamp.now()
                    )
                )
                _message.value = "تم اعتماد التعديل اللغوي وحفظ النسخة السابقة في سجل الإصدارات."
            }.onFailure { err ->
                _error.value = err.localizedMessage ?: "تعذّر حفظ التعديل اللغوي في المتن."
            }
            _isBusy.value = false
        }
    }

    fun rejectLanguageSuggestion(suggestion: ReviewSuggestion) {
        viewModelScope.launch {
            repository.updateReviewSuggestionDecision(
                userId = currentUserId,
                projectId = projectId,
                suggestionId = suggestion.resolvedSuggestionId(),
                status = SuggestionStatus.REJECTED,
                researcherEditedText = null
            )
            _localReviewSuggestions.value = _localReviewSuggestions.value.map { item ->
                if (item.resolvedSuggestionId() == suggestion.resolvedSuggestionId()) {
                    item.copy(status = SuggestionStatus.REJECTED.name)
                } else {
                    item
                }
            }
            appendLocalAiLog(
                AiInterventionLog(
                    id = "lang_rej_${suggestion.resolvedSuggestionId()}",
                    interventionId = "lang_rej_${suggestion.resolvedSuggestionId()}",
                    userId = currentUserId,
                    projectId = projectId,
                    sectionId = suggestion.targetRef.sectionId.takeIf { it.isNotBlank() },
                    targetSectionId = suggestion.targetRef.sectionId.takeIf { it.isNotBlank() },
                    assistanceMode = AiAssistanceMode.EDITORIAL_ASSIST.name,
                    interventionType = AiInterventionType.LANGUAGE_REVIEW.name,
                    taskLabel = "رفض مقترح المراجعة اللغوية",
                    researcherInstruction = suggestion.issueTypeEnum().labelAr,
                    originalText = suggestion.originalText,
                    suggestedText = suggestion.proposedText,
                    aiSuggestion = suggestion.proposedText,
                    rationale = suggestion.explanation,
                    decision = AiDecision.REJECTED.name,
                    modelName = "gemini-3.8-flash",
                    logged = true,
                    timestamp = Timestamp.now()
                )
            )
            _message.value = "تم رفض المقترح وبقي متن الباحث دون أي تغيير."
        }
    }

    fun completeLanguageReviewSession(session: ReviewSession) {
        if (session.isCompleted()) return
        val sessionId = session.resolvedSessionId()
        val matching = activeLanguageSuggestions.value.filter { it.sessionId == sessionId }
        val acceptedCount = matching.count {
            it.statusEnum() == SuggestionStatus.ACCEPTED || it.statusEnum() == SuggestionStatus.EDITED
        }.toLong()
        val rejectedCount = matching.count { it.statusEnum() == SuggestionStatus.REJECTED }.toLong()

        viewModelScope.launch {
            _isBusy.value = true
            repository.completeReviewSession(
                userId = currentUserId,
                projectId = projectId,
                sessionId = sessionId,
                acceptedCount = acceptedCount,
                rejectedCount = rejectedCount
            ).onSuccess {
                _localReviewSessions.value = _localReviewSessions.value.map { s ->
                    if (s.resolvedSessionId() == sessionId) {
                        s.copy(
                            suggestionsAccepted = acceptedCount,
                            suggestionsRejected = rejectedCount,
                            completedAt = com.google.firebase.Timestamp.now()
                        )
                    } else s
                }
                _message.value = "تم إغلاق وتوثيق جلسة المراجعة بنجاح."
            }.onFailure { err ->
                _error.value = err.localizedMessage ?: "تعذّر إغلاق جلسة المراجعة."
            }
            _isBusy.value = false
        }
    }

    // --- Prompt 8b: Academic Review Part B (Methodology, Science, Terminology, Structure, Guide Compliance) ---

    fun setSelectedReviewDimension(dimension: ReviewDimension) {
        _selectedReviewDimension.value = dimension
    }

    fun runMethodologyReview(
        sectionId: String,
        scope: ReviewScope = ReviewScope.SECTION,
        useAiModel: Boolean = false,
        profileOverride: MethodologyProfile? = null,
        sectionsOverride: List<DocumentSection>? = null
    ) {
        val project = currentProjectOrDefault()
        val allSections = withAppliedUnsavedDrafts(sectionsOverride ?: currentSectionsSnapshot())
        val targetSections = allSections.filter { it.id == sectionId }.ifEmpty { allSections }
        if (targetSections.isEmpty() || targetSections.all { it.content.isBlank() }) {
            _academicReviewState.value = AiActionState.Error("لا يوجد نص مكتوب في المبحث المختار للمراجعة المنهجية.")
            return
        }
        val profile = profileOverride ?: project.toMethodologyProfile()
        launchPartBReview(
            project = project,
            dimension = ReviewDimension.METHODOLOGY,
            scope = scope,
            sections = targetSections,
            targetSectionId = sectionId,
            useAiModel = useAiModel,
            offlineBlock = {
                AcademicReviewEngine.reviewMethodology(
                    project = project,
                    profile = profile,
                    sections = targetSections,
                    targetSectionId = sectionId,
                    scope = scope
                )
            },
            aiBlock = {
                aiService.reviewAcademicDimension(
                    project = project,
                    dimension = ReviewDimension.METHODOLOGY,
                    scope = scope,
                    sections = targetSections,
                    targetSectionId = sectionId,
                    profile = profile
                )
            }
        )
    }

    fun runScientificReview(
        sectionId: String,
        scope: ReviewScope = ReviewScope.SECTION,
        useAiModel: Boolean = false,
        sectionsOverride: List<DocumentSection>? = null,
        footnotesOverride: List<FootnoteRecord>? = null,
        passagesOverride: List<SourcePassage>? = null,
        sourcesOverride: List<SourceRecord>? = null
    ) {
        val project = currentProjectOrDefault()
        val allSections = withAppliedUnsavedDrafts(sectionsOverride ?: currentSectionsSnapshot())
        val targetSections = allSections.filter { it.id == sectionId }.ifEmpty { allSections }
        if (targetSections.isEmpty() || targetSections.all { it.content.isBlank() }) {
            _academicReviewState.value = AiActionState.Error("لا يوجد نص مكتوب في المبحث المختار للمراجعة العلمية.")
            return
        }
        val footnotes = footnotesOverride ?: (footnotesState.value as? UiState.Success)?.data.orEmpty()
        val passages = passagesOverride ?: (projectPassagesState.value as? UiState.Success)?.data.orEmpty()
        val sources = sourcesOverride ?: (sourceRecordsState.value as? UiState.Success)?.data.orEmpty()
        launchPartBReview(
            project = project,
            dimension = ReviewDimension.SCIENCE,
            scope = scope,
            sections = targetSections,
            targetSectionId = sectionId,
            useAiModel = useAiModel,
            offlineBlock = {
                AcademicReviewEngine.reviewScience(
                    project = project,
                    sections = targetSections,
                    targetSectionId = sectionId,
                    footnotes = footnotes,
                    passages = passages,
                    sources = sources,
                    allSections = allSections,
                    scope = scope
                )
            },
            aiBlock = {
                aiService.reviewAcademicDimension(
                    project = project,
                    dimension = ReviewDimension.SCIENCE,
                    scope = scope,
                    sections = targetSections,
                    targetSectionId = sectionId,
                    footnotes = footnotes,
                    passages = passages,
                    sources = sources
                )
            }
        )
    }

    fun runTerminologyReview(
        sectionId: String,
        scope: ReviewScope = ReviewScope.SECTION,
        useAiModel: Boolean = false,
        profileOverride: MethodologyProfile? = null,
        sectionsOverride: List<DocumentSection>? = null,
        sourcesOverride: List<SourceRecord>? = null,
        passagesOverride: List<SourcePassage>? = null
    ) {
        val project = currentProjectOrDefault()
        val allSections = withAppliedUnsavedDrafts(sectionsOverride ?: currentSectionsSnapshot())
        val targetSections = allSections.filter { it.id == sectionId }.ifEmpty { allSections }
        if (targetSections.isEmpty() || targetSections.all { it.content.isBlank() }) {
            _academicReviewState.value = AiActionState.Error("لا يوجد نص مكتوب في المبحث المختار للمراجعة الاصطلاحية.")
            return
        }
        val profile = profileOverride ?: project.toMethodologyProfile()
        val sources = sourcesOverride ?: (sourceRecordsState.value as? UiState.Success)?.data.orEmpty()
        val passages = passagesOverride ?: (projectPassagesState.value as? UiState.Success)?.data.orEmpty()
        launchPartBReview(
            project = project,
            dimension = ReviewDimension.TERMINOLOGY,
            scope = scope,
            sections = targetSections,
            targetSectionId = sectionId,
            useAiModel = useAiModel,
            offlineBlock = {
                AcademicReviewEngine.reviewTerminology(
                    project = project,
                    profile = profile,
                    sections = targetSections,
                    targetSectionId = sectionId,
                    sources = sources,
                    passages = passages,
                    scope = scope
                )
            },
            aiBlock = {
                aiService.reviewAcademicDimension(
                    project = project,
                    dimension = ReviewDimension.TERMINOLOGY,
                    scope = scope,
                    sections = targetSections,
                    targetSectionId = sectionId,
                    profile = profile,
                    sources = sources,
                    passages = passages
                )
            }
        )
    }

    fun runStructuralReview(
        scope: ReviewScope = ReviewScope.FULL_RESEARCH,
        targetSectionId: String? = null,
        useAiModel: Boolean = false,
        sectionsOverride: List<DocumentSection>? = null,
        outlineNodesOverride: List<OutlineNode>? = null
    ) {
        val project = currentProjectOrDefault()
        val allSections = withAppliedUnsavedDrafts(sectionsOverride ?: currentSectionsSnapshot())
        val outlineNodes = outlineNodesOverride ?: (outlineState.value as? UiState.Success)?.data.orEmpty()
        if (allSections.isEmpty() && outlineNodes.isEmpty()) {
            _academicReviewState.value = AiActionState.Error("لا توجد مقاطع أو عناصر خطة للمراجعة الهيكلية.")
            return
        }
        launchPartBReview(
            project = project,
            dimension = ReviewDimension.STRUCTURE,
            scope = scope,
            sections = allSections,
            targetSectionId = targetSectionId,
            useAiModel = useAiModel,
            offlineBlock = {
                AcademicReviewEngine.reviewStructure(
                    project = project,
                    sections = allSections,
                    outlineNodes = outlineNodes,
                    targetSectionId = targetSectionId,
                    scope = scope
                )
            },
            aiBlock = {
                aiService.reviewAcademicDimension(
                    project = project,
                    dimension = ReviewDimension.STRUCTURE,
                    scope = scope,
                    sections = allSections,
                    targetSectionId = targetSectionId,
                    outlineNodes = outlineNodes
                )
            }
        )
    }

    fun runGuideComplianceReview(
        scope: ReviewScope = ReviewScope.FULL_RESEARCH,
        useAiModel: Boolean = false,
        sectionsOverride: List<DocumentSection>? = null,
        outlineNodesOverride: List<OutlineNode>? = null,
        footnotesOverride: List<FootnoteRecord>? = null,
        extractedRulesOverride: List<ExtractedGuideRule>? = null,
        guideRulesOverride: List<UniversityGuideRule>? = null
    ) {
        val project = currentProjectOrDefault()
        val allSections = withAppliedUnsavedDrafts(sectionsOverride ?: currentSectionsSnapshot())
        val outlineNodes = outlineNodesOverride ?: (outlineState.value as? UiState.Success)?.data.orEmpty()
        val footnotes = footnotesOverride ?: (footnotesState.value as? UiState.Success)?.data.orEmpty()
        val extractedRules = extractedRulesOverride ?: (extractedRulesState.value as? UiState.Success)?.data.orEmpty()
        val legacyRules = guideRulesOverride ?: (guideRulesState.value as? UiState.Success)?.data.orEmpty()
        val bibliography = derivedBibliography.value

        launchPartBReview(
            project = project,
            dimension = ReviewDimension.GUIDE_COMPLIANCE,
            scope = scope,
            sections = allSections,
            targetSectionId = null,
            useAiModel = useAiModel,
            offlineBlock = {
                AcademicReviewEngine.reviewGuideCompliance(
                    project = project,
                    sections = allSections,
                    outlineNodes = outlineNodes,
                    footnotes = footnotes,
                    bibliography = bibliography,
                    extractedRules = extractedRules,
                    legacyGuideRules = legacyRules,
                    scope = scope
                )
            },
            aiBlock = {
                aiService.reviewAcademicDimension(
                    project = project,
                    dimension = ReviewDimension.GUIDE_COMPLIANCE,
                    scope = scope,
                    sections = allSections,
                    outlineNodes = outlineNodes,
                    footnotes = footnotes,
                    bibliography = bibliography,
                    extractedRules = extractedRules,
                    legacyGuideRules = legacyRules
                )
            }
        )
    }

    fun acceptAcademicAdvisorySuggestion(
        suggestion: ReviewSuggestion,
        editedText: String? = null
    ) {
        val cleanEdited = editedText?.trim()?.takeIf { it.isNotEmpty() }
        val isEdited = cleanEdited != null && cleanEdited != suggestion.proposedText
        val newStatus = if (isEdited) SuggestionStatus.EDITED else SuggestionStatus.ACCEPTED
        viewModelScope.launch {
            _isBusy.value = true
            repository.acceptAdvisorySuggestionWithDecisionLog(
                userId = currentUserId,
                projectId = projectId,
                suggestion = suggestion,
                editedText = cleanEdited
            ).onSuccess { logId ->
                _localReviewSuggestions.value = _localReviewSuggestions.value.map { item ->
                    if (item.resolvedSuggestionId() == suggestion.resolvedSuggestionId()) {
                        item.copy(
                            status = newStatus.name,
                            researcherEditedText = if (isEdited) cleanEdited else null,
                            appliedDecisionLogId = logId
                        )
                    } else item
                }
                val intType = when (suggestion.dimensionEnum()) {
                    ReviewDimension.LANGUAGE -> AiInterventionType.LANGUAGE_REVIEW
                    ReviewDimension.STYLE -> AiInterventionType.STYLE_REVIEW
                    ReviewDimension.METHODOLOGY -> AiInterventionType.METHODOLOGY_REVIEW
                    ReviewDimension.SCIENCE -> AiInterventionType.SCIENCE_REVIEW
                    ReviewDimension.TERMINOLOGY -> AiInterventionType.TERMINOLOGY_REVIEW
                    ReviewDimension.STRUCTURE -> AiInterventionType.STRUCTURE_REVIEW
                    ReviewDimension.GUIDE_COMPLIANCE -> AiInterventionType.GUIDE_COMPLIANCE
                }
                appendLocalAiLog(
                    AiInterventionLog(
                        id = logId,
                        interventionId = logId,
                        userId = currentUserId,
                        projectId = projectId,
                        sectionId = suggestion.targetRef.sectionId.takeIf { it.isNotBlank() },
                        targetSectionId = suggestion.targetRef.sectionId.takeIf { it.isNotBlank() },
                        assistanceMode = AiAssistanceMode.ANALYTICAL_ASSIST.name,
                        interventionType = intType.name,
                        taskLabel = "اعتماد توصية ${suggestion.dimensionEnum().labelAr} (${suggestion.resolvedIssueLabelAr()})",
                        researcherInstruction = suggestion.resolvedIssueLabelAr(),
                        originalText = suggestion.originalText,
                        suggestedText = cleanEdited ?: suggestion.proposedText,
                        aiSuggestion = suggestion.proposedText,
                        researcherEdit = if (isEdited) cleanEdited else null,
                        acceptedText = cleanEdited ?: suggestion.proposedText,
                        rationale = suggestion.explanation,
                        decision = if (isEdited) AiDecision.EDITED_ACCEPTED.name else AiDecision.ACCEPTED.name,
                        modelName = "gemini-3.8-flash",
                        logged = true,
                        timestamp = Timestamp.now()
                    )
                )
                _message.value = "تم تسجيل قرار الباحث في سجل النزاهة دون تعديل تلقائي للمتن."
            }.onFailure { err ->
                _error.value = err.localizedMessage ?: "تعذّر توثيق قرار الباحث."
            }
            _isBusy.value = false
        }
    }

    private fun launchPartBReview(
        project: ResearchProject,
        dimension: ReviewDimension,
        scope: ReviewScope,
        sections: List<DocumentSection>,
        targetSectionId: String?,
        useAiModel: Boolean,
        offlineBlock: () -> LanguageReviewOutput,
        aiBlock: suspend () -> Result<LanguageReviewOutput>
    ) {
        _selectedReviewDimension.value = dimension
        _selectedLanguageScope.value = scope

        viewModelScope.launch {
            _academicReviewState.value = AiActionState.Loading
            val reviewResult = if (useAiModel) {
                aiBlock()
            } else {
                Result.success(offlineBlock())
            }

            reviewResult.onSuccess { output ->
                val saveRes = repository.saveAcademicReviewSessionAndSuggestions(
                    userId = currentUserId,
                    projectId = projectId,
                    dimension = dimension,
                    scope = output.scope,
                    targetRef = output.targetRef,
                    suggestions = output.suggestions,
                    aiInvoked = output.aiInvoked,
                    markCompletedOnCreate = false
                )
                val persistedSessionId = saveRes.getOrNull() ?: "local_sess_${System.currentTimeMillis()}"
                val linkedSuggestions = output.suggestions.map {
                    it.copy(sessionId = persistedSessionId, dimension = dimension.name)
                }
                _localReviewSuggestions.value = (linkedSuggestions + _localReviewSuggestions.value)
                    .distinctBy { it.resolvedSuggestionId() }
                _localReviewSessions.value = listOf(
                    ReviewSession(
                        id = persistedSessionId,
                        sessionId = persistedSessionId,
                        userId = currentUserId,
                        projectId = projectId,
                        dimension = dimension.name,
                        scope = output.scope.name,
                        targetRef = output.targetRef,
                        language = LanguageStyleReviewEngine.LANGUAGE_AR,
                        suggestionsGenerated = linkedSuggestions.size.toLong(),
                        suggestionsAccepted = 0L,
                        suggestionsRejected = 0L,
                        aiInvoked = output.aiInvoked
                    )
                ) + _localReviewSessions.value

                val warning = saveRes.exceptionOrNull()?.localizedMessage
                _academicReviewState.value = AiActionState.Success(
                    data = output.copy(suggestions = linkedSuggestions, dimension = dimension),
                    logId = saveRes.getOrNull(),
                    logWarning = warning
                )
                if (output.aiInvoked) {
                    val intType = when (dimension) {
                        ReviewDimension.LANGUAGE -> AiInterventionType.LANGUAGE_REVIEW
                        ReviewDimension.STYLE -> AiInterventionType.STYLE_REVIEW
                        ReviewDimension.METHODOLOGY -> AiInterventionType.METHODOLOGY_REVIEW
                        ReviewDimension.SCIENCE -> AiInterventionType.SCIENCE_REVIEW
                        ReviewDimension.TERMINOLOGY -> AiInterventionType.TERMINOLOGY_REVIEW
                        ReviewDimension.STRUCTURE -> AiInterventionType.STRUCTURE_REVIEW
                        ReviewDimension.GUIDE_COMPLIANCE -> AiInterventionType.GUIDE_COMPLIANCE
                    }
                    recordDetailedAiLog(
                        targetSectionId = targetSectionId,
                        assistanceMode = AiAssistanceMode.ANALYTICAL_ASSIST,
                        interventionType = intType,
                        taskLabel = "مراجعة ${dimension.labelAr} (${output.scope.labelAr})",
                        researcherInstruction = dimension.labelAr,
                        originalText = sections.joinToString("\n") { it.content }.take(4000),
                        aiSuggestion = linkedSuggestions.joinToString("\n") { it.proposedText }.take(4000),
                        decision = AiDecision.PENDING
                    )
                }
                _message.value = if (linkedSuggestions.isEmpty()) {
                    "اكتملت مراجعة ${dimension.labelAr} (${output.scope.labelAr}) دون ملاحظات جديدة."
                } else {
                    "تم رصد ${linkedSuggestions.size} ملاحظة في بُعد ${dimension.labelAr} (${output.scope.labelAr}) دون تعديل المتن أو الخطة."
                }
            }.onFailure { err ->
                val aiErr = err as? RasheedAiException
                _academicReviewState.value = AiActionState.Error(
                    message = aiErr?.userMessage
                        ?: err.localizedMessage
                        ?: "تعذّر إتمام مراجعة ${dimension.labelAr}.",
                    category = aiErr?.category
                )
            }
        }
    }

    // --- Prompt 9 Actions: Academic Integrity & Research Transparency ---

    fun updateSimilarityConfiguration(
        similarityThreshold: Double,
        commonPhrases: List<String>,
        excludedSources: List<String>
    ) {
        val cleanThreshold = similarityThreshold.coerceIn(0.1, 0.99)
        val cleanPhrases = commonPhrases.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        val cleanExcluded = excludedSources.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        _localSimilarityThresholdOverride.value = cleanThreshold
        _localCommonPhrasesOverride.value = cleanPhrases
        _localExcludedSourcesOverride.value = cleanExcluded

        viewModelScope.launch {
            _isBusy.value = true
            repository.updateProjectSimilarityConfig(
                userId = currentUserId,
                projectId = projectId,
                similarityThreshold = cleanThreshold,
                commonPhrases = cleanPhrases,
                excludedSources = cleanExcluded
            ).onSuccess {
                _message.value = "تم حفظ إعدادات فحص التقارب النصي."
            }.onFailure { err ->
                // Preserve local overrides for offline mode while surfacing error if cloud failed
                _error.value = err.localizedMessage ?: "تعذّر حفظ إعدادات المطابقة في السحابة."
            }
            _isBusy.value = false
        }
    }

    fun runCitationInspection(
        sectionsOverride: List<DocumentSection>? = null,
        footnotesOverride: List<FootnoteRecord>? = null,
        sourcesOverride: List<SourceRecord>? = null,
        passagesOverride: List<SourcePassage>? = null
    ) {
        runIntegrityAuditInternal(
            checkType = IntegrityCheckType.CITATION_INSPECTION,
            runCitations = true,
            runSimilarity = false,
            thresholdOverride = null,
            commonPhrasesOverride = null,
            excludedSourcesOverride = null,
            sectionsOverride = sectionsOverride,
            footnotesOverride = footnotesOverride,
            sourcesOverride = sourcesOverride,
            passagesOverride = passagesOverride
        )
    }

    fun runSimilarityDetection(
        thresholdOverride: Double? = null,
        commonPhrasesOverride: List<String>? = null,
        excludedSourcesOverride: List<String>? = null,
        sectionsOverride: List<DocumentSection>? = null,
        footnotesOverride: List<FootnoteRecord>? = null,
        sourcesOverride: List<SourceRecord>? = null,
        passagesOverride: List<SourcePassage>? = null
    ) {
        runIntegrityAuditInternal(
            checkType = IntegrityCheckType.SIMILARITY_DETECTION,
            runCitations = false,
            runSimilarity = true,
            thresholdOverride = thresholdOverride,
            commonPhrasesOverride = commonPhrasesOverride,
            excludedSourcesOverride = excludedSourcesOverride,
            sectionsOverride = sectionsOverride,
            footnotesOverride = footnotesOverride,
            sourcesOverride = sourcesOverride,
            passagesOverride = passagesOverride
        )
    }

    fun runFullIntegrityAudit(
        thresholdOverride: Double? = null,
        commonPhrasesOverride: List<String>? = null,
        excludedSourcesOverride: List<String>? = null,
        sectionsOverride: List<DocumentSection>? = null,
        footnotesOverride: List<FootnoteRecord>? = null,
        sourcesOverride: List<SourceRecord>? = null,
        passagesOverride: List<SourcePassage>? = null
    ) {
        runIntegrityAuditInternal(
            checkType = IntegrityCheckType.FULL_INTEGRITY_AUDIT,
            runCitations = true,
            runSimilarity = true,
            thresholdOverride = thresholdOverride,
            commonPhrasesOverride = commonPhrasesOverride,
            excludedSourcesOverride = excludedSourcesOverride,
            sectionsOverride = sectionsOverride,
            footnotesOverride = footnotesOverride,
            sourcesOverride = sourcesOverride,
            passagesOverride = passagesOverride
        )
    }

    private fun runIntegrityAuditInternal(
        checkType: IntegrityCheckType,
        runCitations: Boolean,
        runSimilarity: Boolean,
        thresholdOverride: Double?,
        commonPhrasesOverride: List<String>?,
        excludedSourcesOverride: List<String>?,
        sectionsOverride: List<DocumentSection>?,
        footnotesOverride: List<FootnoteRecord>?,
        sourcesOverride: List<SourceRecord>?,
        passagesOverride: List<SourcePassage>?
    ) {
        val baseProject = currentProjectOrDefault()
        val effectiveProject = baseProject.copy(
            similarityThreshold = thresholdOverride
                ?: _localSimilarityThresholdOverride.value
                ?: baseProject.resolvedSimilarityThreshold(),
            commonPhrases = commonPhrasesOverride
                ?: _localCommonPhrasesOverride.value
                ?: baseProject.commonPhrases,
            excludedSources = excludedSourcesOverride
                ?: _localExcludedSourcesOverride.value
                ?: baseProject.excludedSources
        )
        val sections = withAppliedUnsavedDrafts(sectionsOverride ?: currentSectionsSnapshot())
        val footnotes = footnotesOverride ?: (footnotesState.value as? UiState.Success)?.data.orEmpty()
        val sources = sourcesOverride ?: (sourceRecordsState.value as? UiState.Success)?.data.orEmpty()
        val passages = passagesOverride ?: (projectPassagesState.value as? UiState.Success)?.data.orEmpty()

        val checkId = "chk_${System.currentTimeMillis()}"
        viewModelScope.launch {
            _isRunningIntegrityCheck.value = true
            try {
                val issues = if (runCitations) {
                    AcademicIntegrityEngine.inspectCitations(
                        project = effectiveProject,
                        sections = sections,
                        footnotes = footnotes,
                        sources = sources,
                        passages = passages,
                        checkId = checkId
                    )
                } else {
                    emptyList()
                }
                val candidates = if (runSimilarity) {
                    AcademicIntegrityEngine.detectSimilarity(
                        project = effectiveProject,
                        sections = sections,
                        footnotes = footnotes,
                        passages = passages,
                        thresholdOverride = effectiveProject.resolvedSimilarityThreshold(),
                        commonPhrasesOverride = effectiveProject.commonPhrases,
                        excludedSourcesOverride = effectiveProject.excludedSources,
                        checkId = checkId
                    )
                } else {
                    emptyList()
                }
                val summaryAr = buildString {
                    append(checkType.labelAr)
                    if (runCitations) append(" • تنبيهات التوثيق: ${issues.size}")
                    if (runSimilarity) append(" • حالات التقارب النصي: ${candidates.size}")
                }
                val checkRecord = IntegrityCheckRecord(
                    id = checkId,
                    checkId = checkId,
                    userId = currentUserId,
                    projectId = projectId,
                    checkType = checkType.name,
                    similarityThreshold = effectiveProject.resolvedSimilarityThreshold(),
                    totalIssues = issues.size.toLong(),
                    totalCandidates = candidates.size.toLong(),
                    summaryAr = summaryAr,
                    createdAt = Timestamp.now(),
                    updatedAt = Timestamp.now()
                )

                _localIntegrityChecks.value = listOf(checkRecord) + _localIntegrityChecks.value
                if (runCitations) {
                    _localIntegrityIssues.value = issues
                }
                if (runSimilarity) {
                    _localSimilarityCandidates.value = candidates
                }

                // Only persist similarity candidates that reference real passages in the project library
                val validPassagesById = passages.map { it.resolvedPassageId() }.toSet()
                val persistableCandidates = candidates.filter { it.sourcePassageId in validPassagesById }
                repository.saveIntegrityCheckResults(
                    userId = currentUserId,
                    projectId = projectId,
                    check = checkRecord,
                    issues = issues,
                    candidates = persistableCandidates
                )

                generateIntegrityReport(
                    sectionsOverride = sections,
                    footnotesOverride = footnotes,
                    sourcesOverride = sources,
                    passagesOverride = passages
                )
                _message.value = "اكتمل ${checkType.labelAr} (تنبيهات استرشادية فقط دون تعديل المتن)."
            } finally {
                _isRunningIntegrityCheck.value = false
            }
        }
    }

    fun updateIntegrityIssueStatus(issueId: String, status: IssueResolutionStatus) {
        if (issueId.isBlank()) return
        _localIntegrityIssues.value = _localIntegrityIssues.value.map { issue ->
            if (issue.resolvedIssueId() == issueId) {
                issue.copy(status = status.name, updatedAt = Timestamp.now())
            } else issue
        }
        viewModelScope.launch {
            repository.updateIntegrityIssueStatus(
                userId = currentUserId,
                projectId = projectId,
                issueId = issueId,
                status = status
            ).onSuccess {
                _message.value = "تم تحديث حالة التنبيه إلى: ${status.labelAr}"
            }.onFailure { err ->
                _error.value = err.localizedMessage ?: "تعذّر تحديث حالة التنبيه."
            }
        }
    }

    fun selectSimilarityCandidateForComparison(candidate: SimilarityCandidate?) {
        _selectedSimilarityCandidateForComparison.value = candidate
    }

    fun saveOwnershipTestAnswers(
        sectionId: String,
        sectionTitle: String,
        answers: List<OwnershipQuestionAnswer>,
        existingTestId: String? = null
    ) {
        val cleanTitle = sectionTitle.trim().ifEmpty { "مبحث غير مسمى" }
        val sanitizedAnswers = AcademicIntegrityEngine.OWNERSHIP_QUESTIONS.mapIndexed { idx, qText ->
            val provided = answers.firstOrNull { it.questionIndex == idx }?.answer?.trim().orEmpty()
            OwnershipQuestionAnswer(questionIndex = idx, questionAr = qText, answer = provided)
        }
        if (sanitizedAnswers.all { it.answer.isBlank() }) {
            _error.value = "يرجى الإجابة عن سؤال واحد على الأقل قبل حفظ بطاقة الاستعداد للمناقشة."
            return
        }
        val testId = existingTestId?.takeIf { it.isNotBlank() } ?: "own_${UUID.randomUUID().toString().take(12)}"
        val record = OwnershipTestRecord(
            id = testId,
            testId = testId,
            userId = currentUserId,
            projectId = projectId,
            sectionId = sectionId.trim(),
            sectionTitle = cleanTitle,
            questionsAndAnswers = sanitizedAnswers,
            disclaimerAr = AcademicIntegrityEngine.OWNERSHIP_TEST_DISCLAIMER,
            completedAt = if (sanitizedAnswers.all { it.answer.isNotBlank() }) Timestamp.now() else null,
            createdAt = Timestamp.now(),
            updatedAt = Timestamp.now()
        )
        _localOwnershipTests.value = mergeById(listOf(record), _localOwnershipTests.value) { it.resolvedTestId() }
        viewModelScope.launch {
            _isBusy.value = true
            repository.saveOwnershipTest(currentUserId, projectId, record)
                .onSuccess {
                    _message.value = "تم حفظ إجابات الاستعداد للمناقشة (أداة تعليمية للباحث فقط)."
                    generateIntegrityReport()
                }
                .onFailure { err ->
                    _error.value = err.localizedMessage ?: "تعذّر حفظ بطاقة الاستعداد للمناقشة."
                }
            _isBusy.value = false
        }
    }

    fun deleteOwnershipTest(testId: String) {
        if (testId.isBlank()) return
        _localOwnershipTests.value = _localOwnershipTests.value.filterNot { it.resolvedTestId() == testId }
        viewModelScope.launch {
            repository.deleteOwnershipTest(currentUserId, projectId, testId)
                .onSuccess {
                    _message.value = "تم حذف بطاقة الاستعداد للمناقشة."
                    generateIntegrityReport()
                }
                .onFailure { err ->
                    _error.value = err.localizedMessage ?: "تعذّر حذف بطاقة الاستعداد."
                }
        }
    }

    fun generateIntegrityReport(
        sectionsOverride: List<DocumentSection>? = null,
        footnotesOverride: List<FootnoteRecord>? = null,
        sourcesOverride: List<SourceRecord>? = null,
        passagesOverride: List<SourcePassage>? = null,
        aiLogsOverride: List<AiInterventionLog>? = null,
        revisionsOverride: List<RevisionEntry>? = null,
        ownershipTestsOverride: List<OwnershipTestRecord>? = null
    ): IntegrityReport {
        val baseProject = currentProjectOrDefault()
        val effectiveProject = baseProject.copy(
            similarityThreshold = _localSimilarityThresholdOverride.value
                ?: baseProject.resolvedSimilarityThreshold(),
            commonPhrases = _localCommonPhrasesOverride.value ?: baseProject.commonPhrases,
            excludedSources = _localExcludedSourcesOverride.value ?: baseProject.excludedSources
        )
        val sections = withAppliedUnsavedDrafts(sectionsOverride ?: currentSectionsSnapshot())
        val footnotes = footnotesOverride ?: (footnotesState.value as? UiState.Success)?.data.orEmpty()
        val sources = sourcesOverride ?: (sourceRecordsState.value as? UiState.Success)?.data.orEmpty()
        val passages = passagesOverride ?: (projectPassagesState.value as? UiState.Success)?.data.orEmpty()
        val logs = aiLogsOverride ?: activeAiLogs.value
        val revisions = revisionsOverride ?: (revisionsState.value as? UiState.Success)?.data.orEmpty()
        val ownershipTests = ownershipTestsOverride ?: activeOwnershipTests.value

        val existingIssues = activeIntegrityIssues.value.takeIf { it.isNotEmpty() }
        val existingCandidates = activeSimilarityCandidates.value.takeIf { it.isNotEmpty() }

        val report = AcademicIntegrityEngine.generateIntegrityReport(
            project = effectiveProject,
            sections = sections,
            footnotes = footnotes,
            sources = sources,
            passages = passages,
            aiLogs = logs,
            revisions = revisions,
            ownershipTests = ownershipTests,
            existingIssues = existingIssues,
            existingCandidates = existingCandidates
        )
        _integrityReportState.value = report
        return report
    }

    fun exportProjectToWord(
        outputDir: File,
        researcherNameOverride: String? = null,
        appendices: List<ExportAppendix> = emptyList(),
        sectionsOverride: List<DocumentSection>? = null,
        outlineOverride: List<OutlineNode>? = null,
        footnotesOverride: List<FootnoteRecord>? = null,
        sourcesOverride: List<SourceRecord>? = null,
        onCompleted: ((ExportResult) -> Unit)? = null
    ) {
        viewModelScope.launch {
            _isExporting.value = true
            val result = performWordExportInternal(
                outputDir = outputDir,
                researcherNameOverride = researcherNameOverride,
                appendices = appendices,
                sectionsOverride = sectionsOverride,
                outlineOverride = outlineOverride,
                footnotesOverride = footnotesOverride,
                sourcesOverride = sourcesOverride
            )
            _latestExportResult.value = result
            _localExports.value = mergeById(listOf(result.record), _localExports.value) {
                it.resolvedExportId()
            }
            if (result.validation.isValid) {
                _message.value = "تم تصدير ملف Word بنجاح: ${result.record.fileName}"
            } else {
                _error.value = result.record.errorMessage ?: "فشل التحقق من ملف Word المُصدّر."
            }
            _isExporting.value = false
            onCompleted?.invoke(result)
        }
    }

    internal suspend fun performWordExportInternal(
        outputDir: File,
        researcherNameOverride: String? = null,
        appendices: List<ExportAppendix> = emptyList(),
        sectionsOverride: List<DocumentSection>? = null,
        outlineOverride: List<OutlineNode>? = null,
        footnotesOverride: List<FootnoteRecord>? = null,
        sourcesOverride: List<SourceRecord>? = null
    ): ExportResult {
        val payload = buildExportDocumentPayload(
            researcherNameOverride = researcherNameOverride,
            appendices = appendices,
            sectionsOverride = sectionsOverride,
            outlineOverride = outlineOverride,
            footnotesOverride = footnotesOverride,
            sourcesOverride = sourcesOverride
        )
        val nextVersion = (activeExports.value.maxOfOrNull { it.documentVersion } ?: 0L) + 1L
        val safeBase = payload.project.title
            .replace(Regex("[^\\p{L}\\p{N}_-]+"), "_")
            .trim('_')
            .take(40)
            .ifBlank { "rasheed_thesis" }
        val fileName = "${safeBase}_v${nextVersion}.docx"
        val outFile = File(outputDir, fileName)

        val validation = withContext(Dispatchers.IO) {
            runCatching {
                WordDocxExporter.exportToFile(payload, outFile)
            }.getOrElse { err ->
                ExportValidationReport(
                    isValid = false,
                    status = ExportStatus.FAILED,
                    checks = listOf("توليد ملف DOCX: فشل (${err.localizedMessage ?: "خطأ غير متوقع"})"),
                    errorMessage = err.localizedMessage ?: "تعذّر إنشاء ملف Word."
                )
            }
        }

        val combinedChecks = (validation.checks + payload.formattingConfig.appliedRulesLog.take(8)).take(30)
        val localId = "exp_${UUID.randomUUID().toString().replace("-", "").take(12)}"
        val draftRecord = ExportRecord(
            id = localId,
            exportId = localId,
            userId = currentUserId,
            projectId = projectId,
            format = ExportFormat.DOCX.name,
            fileName = fileName,
            filePath = outFile.absolutePath,
            documentVersion = nextVersion,
            exportedAt = Timestamp.now(),
            status = validation.status.name,
            validationChecks = combinedChecks,
            errorMessage = validation.errorMessage
        )

        val savedId = runCatching {
            repository.saveExportRecord(currentUserId, projectId, draftRecord).getOrNull()
        }.getOrNull() ?: localId

        val finalRecord = draftRecord.copy(id = savedId, exportId = savedId)
        val fileBytes = if (outFile.exists()) outFile.length() else 0L
        return ExportResult(
            record = finalRecord,
            validation = validation,
            fileSizeBytes = fileBytes
        )
    }

    fun exportProjectToPdf(
        outputDir: File,
        context: Context? = null,
        researcherNameOverride: String? = null,
        appendices: List<ExportAppendix> = emptyList(),
        sectionsOverride: List<DocumentSection>? = null,
        outlineOverride: List<OutlineNode>? = null,
        footnotesOverride: List<FootnoteRecord>? = null,
        sourcesOverride: List<SourceRecord>? = null,
        onCompleted: ((ExportResult) -> Unit)? = null
    ) {
        viewModelScope.launch {
            _isExporting.value = true
            val result = performPdfExportInternal(
                outputDir = outputDir,
                context = context,
                researcherNameOverride = researcherNameOverride,
                appendices = appendices,
                sectionsOverride = sectionsOverride,
                outlineOverride = outlineOverride,
                footnotesOverride = footnotesOverride,
                sourcesOverride = sourcesOverride
            )
            _latestExportResult.value = result
            _localExports.value = mergeById(listOf(result.record), _localExports.value) {
                it.resolvedExportId()
            }
            if (result.validation.isValid) {
                _message.value = "تم تصدير ملف PDF بنجاح: ${result.record.fileName}"
            } else {
                _error.value = result.record.errorMessage ?: "فشل التحقق من ملف PDF المُصدّر."
            }
            _isExporting.value = false
            onCompleted?.invoke(result)
        }
    }

    internal suspend fun performPdfExportInternal(
        outputDir: File,
        context: Context? = null,
        researcherNameOverride: String? = null,
        appendices: List<ExportAppendix> = emptyList(),
        sectionsOverride: List<DocumentSection>? = null,
        outlineOverride: List<OutlineNode>? = null,
        footnotesOverride: List<FootnoteRecord>? = null,
        sourcesOverride: List<SourceRecord>? = null
    ): ExportResult {
        val payload = buildExportDocumentPayload(
            researcherNameOverride = researcherNameOverride,
            appendices = appendices,
            sectionsOverride = sectionsOverride,
            outlineOverride = outlineOverride,
            footnotesOverride = footnotesOverride,
            sourcesOverride = sourcesOverride
        )
        val nextVersion = (activeExports.value.maxOfOrNull { it.documentVersion } ?: 0L) + 1L
        val safeBase = payload.project.title
            .replace(Regex("[^\\p{L}\\p{N}_-]+"), "_")
            .trim('_')
            .take(40)
            .ifBlank { "rasheed_thesis" }
        val fileName = "${safeBase}_v${nextVersion}.pdf"
        val outFile = File(outputDir, fileName)

        val validation = withContext(Dispatchers.IO) {
            runCatching {
                PdfDocumentExporter.exportToFile(payload, outFile, context)
            }.getOrElse { err ->
                ExportValidationReport(
                    isValid = false,
                    status = ExportStatus.FAILED,
                    checks = listOf("توليد ملف PDF: فشل (${err.localizedMessage ?: "خطأ غير متوقع"})"),
                    errorMessage = err.localizedMessage ?: "تعذّر إنشاء ملف PDF."
                )
            }
        }

        val combinedChecks = (validation.checks + payload.formattingConfig.appliedRulesLog.take(6)).take(30)
        val localId = "exp_${UUID.randomUUID().toString().replace("-", "").take(12)}"
        val draftRecord = ExportRecord(
            id = localId,
            exportId = localId,
            userId = currentUserId,
            projectId = projectId,
            format = ExportFormat.PDF.name,
            fileName = fileName,
            filePath = outFile.absolutePath,
            documentVersion = nextVersion,
            exportedAt = Timestamp.now(),
            status = validation.status.name,
            validationChecks = combinedChecks,
            errorMessage = validation.errorMessage
        )

        val savedId = runCatching {
            repository.saveExportRecord(currentUserId, projectId, draftRecord).getOrNull()
        }.getOrNull() ?: localId

        val finalRecord = draftRecord.copy(id = savedId, exportId = savedId)
        val fileBytes = if (outFile.exists()) outFile.length() else 0L
        return ExportResult(
            record = finalRecord,
            validation = validation,
            fileSizeBytes = fileBytes
        )
    }

    internal fun buildExportDocumentPayload(
        researcherNameOverride: String? = null,
        appendices: List<ExportAppendix> = emptyList(),
        sectionsOverride: List<DocumentSection>? = null,
        outlineOverride: List<OutlineNode>? = null,
        footnotesOverride: List<FootnoteRecord>? = null,
        sourcesOverride: List<SourceRecord>? = null
    ): ExportDocumentPayload {
        val project = currentProjectOrDefault()
        val sections = withAppliedUnsavedDrafts(sectionsOverride ?: currentSectionsSnapshot())
        val outline = outlineOverride ?: (outlineState.value as? UiState.Success)?.data.orEmpty()
        val footnotes = footnotesOverride ?: (footnotesState.value as? UiState.Success)?.data.orEmpty()
        val sources = sourcesOverride ?: (sourceRecordsState.value as? UiState.Success)?.data.orEmpty()
        val extractedRules = (extractedRulesState.value as? UiState.Success)?.data.orEmpty()
        val legacyRules = (legacyGuideRulesState.value as? UiState.Success)?.data.orEmpty()
        val formatting = ExportGuideFormattingResolver.resolve(extractedRules, legacyRules)
        val researcherName = researcherNameOverride?.takeIf { it.isNotBlank() }
            ?: researcherProfileState.value?.displayName?.takeIf { it.isNotBlank() }
            ?: "الباحث"
        val dateLabel = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

        return ExportDocumentPayload(
            project = project,
            researcherName = researcherName,
            exportDateLabel = dateLabel,
            outlineNodes = outline,
            sections = sections,
            footnotes = footnotes,
            sources = sources,
            citationStyle = _selectedCitationStyle.value,
            formattingConfig = formatting,
            appendices = appendices
        )
    }

    private suspend fun recordDetailedAiLog(
        targetSectionId: String?,
        assistanceMode: AiAssistanceMode,
        interventionType: AiInterventionType,
        taskLabel: String,
        researcherInstruction: String,
        originalText: String,
        aiSuggestion: String,
        researcherEdit: String? = null,
        acceptedText: String? = null,
        rationale: String? = null,
        decision: AiDecision = AiDecision.PENDING,
        modelName: String = "gemini-3.8-flash"
    ): String {
        val remoteRes = runCatching {
            repository.logDetailedAiIntervention(
                userId = currentUserId,
                projectId = projectId,
                targetSectionId = targetSectionId,
                mode = assistanceMode,
                interventionType = interventionType,
                taskLabel = taskLabel,
                researcherInstruction = researcherInstruction,
                originalText = originalText,
                aiSuggestion = aiSuggestion,
                researcherEdit = researcherEdit,
                acceptedText = acceptedText,
                rationale = rationale,
                decision = decision,
                modelName = modelName
            )
        }.getOrElse { Result.failure(it) }

        val resolvedId = remoteRes.getOrNull() ?: "ai_log_${UUID.randomUUID().toString().take(12)}"
        appendLocalAiLog(
            AiInterventionLog(
                id = resolvedId,
                interventionId = resolvedId,
                userId = currentUserId,
                projectId = projectId,
                sectionId = targetSectionId,
                targetSectionId = targetSectionId,
                assistanceMode = assistanceMode.name,
                interventionType = interventionType.name,
                taskLabel = taskLabel,
                researcherInstruction = researcherInstruction,
                originalText = originalText,
                suggestedText = acceptedText ?: aiSuggestion,
                aiSuggestion = aiSuggestion,
                researcherEdit = researcherEdit,
                acceptedText = acceptedText,
                rationale = rationale,
                decision = decision.name,
                modelName = modelName,
                logged = true,
                timestamp = Timestamp.now()
            )
        )
        return resolvedId
    }

    private fun appendLocalAiLog(log: AiInterventionLog) {
        _localAiLogs.value = mergeById(listOf(log), _localAiLogs.value) { it.resolvedInterventionId() }
    }

    private fun updateLocalAiLogDecision(
        logId: String,
        decision: AiDecision,
        researcherEdit: String? = null,
        acceptedText: String? = null
    ) {
        _localAiLogs.value = _localAiLogs.value.map { item ->
            if (item.resolvedInterventionId() == logId) {
                item.copy(
                    decision = decision.name,
                    researcherEdit = researcherEdit ?: item.researcherEdit,
                    acceptedText = acceptedText ?: item.acceptedText
                )
            } else item
        }
    }

    private fun <T> mergeById(primary: List<T>, secondary: List<T>, idSelector: (T) -> String): List<T> {
        val map = linkedMapOf<String, T>()
        primary.forEach { item ->
            val key = idSelector(item)
            if (key.isNotBlank()) map[key] = item
        }
        secondary.forEach { item ->
            val key = idSelector(item)
            if (key.isNotBlank() && !map.containsKey(key)) map[key] = item
        }
        return map.values.toList()
    }

    private fun currentProjectOrDefault(): ResearchProject =
        (projectState.value as? UiState.Success)?.data
            ?: ResearchProject(id = projectId, userId = currentUserId)

    private fun currentSectionsSnapshot(): List<DocumentSection> =
        (sectionsState.value as? UiState.Success)?.data.orEmpty()

    private fun withAppliedUnsavedDrafts(sections: List<DocumentSection>): List<DocumentSection> {
        val drafts = _unsavedSectionDrafts.value
        if (drafts.isEmpty()) return sections
        return sections.map { sec ->
            val draft = drafts[sec.id]
            if (draft != null) sec.copy(content = draft) else sec
        }
    }

    // --- Prompt 12: External Source Connectors (Domain-Restricted Search & URL Context Import) ---

    fun selectExternalTab(tab: ExternalSearchTab) {
        _selectedExternalTab.value = tab
        _externalSearchError.value = null
        _externalImportError.value = null
    }

    fun updateExternalSearchQuery(tab: ExternalSearchTab, query: String) {
        when (tab) {
            ExternalSearchTab.ISLAMIC -> _islamicExternalQuery.value = query
            ExternalSearchTab.LEGAL -> _legalExternalQuery.value = query
        }
        _externalSearchError.value = null
    }

    fun clearExternalErrors() {
        _externalSearchError.value = null
        _externalImportError.value = null
    }

    fun searchExternalSources(
        tab: ExternalSearchTab,
        queryOverride: String? = null
    ) {
        val rawQuery = (queryOverride ?: when (tab) {
            ExternalSearchTab.ISLAMIC -> _islamicExternalQuery.value
            ExternalSearchTab.LEGAL -> _legalExternalQuery.value
        }).trim()

        if (queryOverride != null) {
            when (tab) {
                ExternalSearchTab.ISLAMIC -> _islamicExternalQuery.value = queryOverride
                ExternalSearchTab.LEGAL -> _legalExternalQuery.value = queryOverride
            }
        }

        _externalSearchError.value = null
        _externalImportError.value = null

        if (rawQuery.isEmpty()) {
            _externalSearchError.value = "يرجى إدخال عبارة البحث العلمي أولاً."
            _error.value = "يرجى إدخال عبارة البحث العلمي أولاً."
            return
        }

        viewModelScope.launch {
            _isSearchingExternalTab.value = tab
            aiService.searchExternalSources(rawQuery, tab)
                .onSuccess { candidates ->
                    // Strict domain & engine isolation — never auto-import candidates into library.
                    val isolated = candidates.filter {
                        it.engineAffiliation == tab.engineAffiliation &&
                            ExternalConnectorPolicy.isUrlAllowedForEngine(it.directUrl, tab.engineAffiliation)
                    }
                    when (tab) {
                        ExternalSearchTab.ISLAMIC -> _islamicExternalCandidates.value = isolated
                        ExternalSearchTab.LEGAL -> _legalExternalCandidates.value = isolated
                    }
                    if (isolated.isEmpty()) {
                        _message.value = "لم يتم العثور على نتائج ضمن النطاقات المسموحة (${tab.allowedDomains.joinToString("، ")})."
                    } else {
                        _message.value = "تم عرض ${isolated.size} نتيجة مرشحة للمراجعة (دون إضافة تلقائية للمكتبة)."
                    }
                }
                .onFailure { err ->
                    val msg = (err as? RasheedAiException)?.userMessage
                        ?: err.localizedMessage
                        ?: "تعذر إجراء البحث في المصادر الخارجية."
                    _externalSearchError.value = msg
                    _error.value = msg
                }
            _isSearchingExternalTab.value = null
        }
    }

    fun importExternalCandidate(
        candidate: ExternalSourceCandidate,
        tab: ExternalSearchTab
    ) {
        val targetEngine = tab.engineAffiliation
        if (!ExternalConnectorPolicy.isUrlAllowedForEngine(candidate.directUrl, targetEngine)) {
            _externalImportError.value = ExternalConnectorPolicy.URL_READ_ERROR_AR
            _error.value = ExternalConnectorPolicy.URL_READ_ERROR_AR
            return
        }

        _externalImportError.value = null
        viewModelScope.launch {
            _importingExternalCandidateId.value = candidate.candidateId
            _isBusy.value = true
            try {
                val extractionResult = aiService.extractTextFromUrl(
                    directUrl = candidate.directUrl,
                    engine = targetEngine
                )
                extractionResult.fold(
                    onSuccess = { extracted ->
                        val cleanText = extracted.extractedText.trim()
                        if (cleanText.isEmpty()) {
                            _externalImportError.value = ExternalConnectorPolicy.URL_READ_ERROR_AR
                            _error.value = ExternalConnectorPolicy.URL_READ_ERROR_AR
                            return@fold
                        }
                        val sourceId = "ext_${UUID.randomUUID().toString().replace("-", "").take(16)}"
                        val resolvedTitle = extracted.title.trim()
                            .ifBlank { candidate.title.trim() }
                            .ifBlank { candidate.directUrl }
                            .take(300)
                        val resolvedAuthor = extracted.author?.trim()?.takeIf { it.isNotBlank() }
                            ?: ExternalConnectorPolicy.defaultAuthorForDomain(candidate.domain, targetEngine)
                        val category = ExternalConnectorPolicy.inferSourceCategoryForExternalUrl(
                            url = candidate.directUrl,
                            title = resolvedTitle,
                            engine = targetEngine
                        )
                        val notes = listOfNotNull(
                            candidate.citation.trim().takeIf { it.isNotBlank() }?.let { "الإحالة الأولية: $it" },
                            extracted.citation?.trim()?.takeIf { it.isNotBlank() && it != candidate.citation }?.let { "التوثيق المستخرج: $it" }
                        ).joinToString("\n").ifBlank { null }

                        val record = SourceRecord(
                            id = sourceId,
                            sourceId = sourceId,
                            userId = currentUserId,
                            projectId = projectId,
                            discoveryMethod = DiscoveryMethod.EXTERNAL_URL.name,
                            sourceRole = SourceRole.PRIMARY_SOURCE.name,
                            author = resolvedAuthor.take(200),
                            title = resolvedTitle,
                            pageCount = 1L,
                            sourceType = category.name,
                            language = if (tab == ExternalSearchTab.LEGAL) {
                                ResearchLanguage.ARABIC_FRENCH.labelAr
                            } else {
                                ResearchLanguage.ARABIC.labelAr
                            },
                            subject = candidate.domain,
                            verificationStatus = SourceVerificationStatus.PARTIALLY_VERIFIED.wireValue,
                            sourceUrl = candidate.directUrl,
                            extractionMethod = extracted.extractionMethod.ifBlank {
                                ExternalConnectorPolicy.GEMINI_URL_CONTEXT_METHOD
                            },
                            engineAffiliation = targetEngine.name,
                            manualExcerpt = cleanText.take(8000),
                            manualExcerptPage = 1L,
                            extractionStatus = SourceExtractionStatus.EXTRACTED.wireValue,
                            extractionMessage = "تم استيراد النص عبر Gemini URL Context من ${candidate.domain}",
                            hasOcrPages = false,
                            collections = listOf(tab.titleAr),
                            tags = listOf(candidate.domain, targetEngine.name),
                            readingNotes = notes
                        )

                        repository.saveSourceRecord(currentUserId, projectId, record)
                            .onSuccess { savedId ->
                                val pages = listOf(
                                    ExtractedSourcePage(
                                        pageNumber = 1,
                                        text = cleanText,
                                        isOcr = false
                                    )
                                )
                                repository.saveSourcePages(
                                    userId = currentUserId,
                                    projectId = projectId,
                                    sourceId = savedId,
                                    pages = pages,
                                    extractionMethod = ExternalConnectorPolicy.GEMINI_URL_CONTEXT_METHOD
                                ).onSuccess {
                                    val domainPages = listOf(
                                        SourcePage(
                                            id = "1",
                                            userId = currentUserId,
                                            projectId = projectId,
                                            sourceId = savedId,
                                            pageNumber = 1L,
                                            text = cleanText,
                                            isOcr = false,
                                            extractionMethod = ExternalConnectorPolicy.GEMINI_URL_CONTEXT_METHOD
                                        )
                                    )
                                    val discipline = (projectState.value as? UiState.Success)?.data?.disciplineEnum()
                                    repository.reindexSourcePassages(
                                        userId = currentUserId,
                                        projectId = projectId,
                                        source = record.copy(id = savedId, sourceId = savedId),
                                        pages = domainPages,
                                        projectDiscipline = discipline
                                    )
                                }
                                _importedCandidateUrls.value = _importedCandidateUrls.value + candidate.directUrl
                                _message.value = "تم جلب المصدر وإضافته إلى مكتبة ${targetEngine.labelAr}."
                            }
                            .onFailure { saveErr ->
                                val msg = saveErr.localizedMessage ?: "تعذّر حفظ المصدر المستورد في المكتبة."
                                _externalImportError.value = msg
                                _error.value = msg
                            }
                    },
                    onFailure = {
                        _externalImportError.value = ExternalConnectorPolicy.URL_READ_ERROR_AR
                        _error.value = ExternalConnectorPolicy.URL_READ_ERROR_AR
                    }
                )
            } finally {
                _importingExternalCandidateId.value = null
                _isBusy.value = false
            }
        }
    }

    private companion object {
        const val TAG = "WorkspaceViewModel"
        const val KEY_UNSAVED_DRAFTS = "unsaved_section_drafts"
    }
}
