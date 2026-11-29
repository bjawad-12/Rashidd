package com.example.ui.state

import android.content.ContentResolver
import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ai.ParagraphSuggestionResult
import com.example.data.ai.ProblematicReviewResult
import com.example.data.ai.RasheedAiException
import com.example.data.ai.RasheedAiService
import com.example.data.guides.GuideDocumentProcessor
import com.example.data.guides.LocalGuideStorage
import com.example.data.guides.StoredGuideFile
import com.example.data.repository.ResearchRepository
import com.example.domain.model.AiAssistanceMode
import com.example.domain.model.AiDecision
import com.example.domain.model.AiInterventionLog
import com.example.domain.model.ClarityLevel
import com.example.domain.model.DocumentSection
import com.example.domain.model.ExtractedGuidePage
import com.example.domain.model.ExtractedGuideRule
import com.example.domain.model.ExtractedRuleCategory
import com.example.domain.model.GuideConflictDetector
import com.example.domain.model.GuideExtractionStatus
import com.example.domain.model.GuideRuleCategory
import com.example.domain.model.GuideScope
import com.example.domain.model.OutlineLevel
import com.example.domain.model.OutlineNode
import com.example.domain.model.OutlineNodeStatus
import com.example.domain.model.ProjectStatus
import com.example.domain.model.ResearchProject
import com.example.domain.model.ResearchSource
import com.example.domain.model.RevisionActionType
import com.example.domain.model.RevisionEntry
import com.example.domain.model.RuleApprovalStatus
import com.example.domain.model.RuleConflict
import com.example.domain.model.SourceType
import com.example.domain.model.SupervisorNote
import com.example.domain.model.SupervisorNoteStatus
import com.example.domain.model.SupervisorNoteType
import com.example.domain.model.UniversityGuideDocument
import com.example.domain.model.UniversityGuideRule
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

class WorkspaceViewModel(
    private val repository: ResearchRepository,
    private val aiService: RasheedAiService,
    private val currentUserId: String,
    private val projectId: String,
    private val savedStateHandle: SavedStateHandle? = null,
    private val localGuideStorage: LocalGuideStorage? = null,
    private val guideDocumentProcessor: GuideDocumentProcessor? = null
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

    val sourcesState: StateFlow<UiState<List<ResearchSource>>> =
        repository.observeSources(currentUserId, projectId)
            .asUiStateFlow(viewModelScope, TAG, "تعذر تحميل المصادر والمراجع.")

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

    private val _selectedSectionId = MutableStateFlow<String?>(null)
    val selectedSectionId: StateFlow<String?> = _selectedSectionId.asStateFlow()

    private val _unsavedSectionDrafts = MutableStateFlow(
        savedStateHandle?.get<HashMap<String, String>>(KEY_UNSAVED_DRAFTS)?.toMap() ?: emptyMap()
    )
    val unsavedSectionDrafts: StateFlow<Map<String, String>> = _unsavedSectionDrafts.asStateFlow()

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

    fun clearFeedback() {
        _message.value = null
        _error.value = null
    }

    fun selectSection(sectionId: String?) {
        _selectedSectionId.value = sectionId
        _paragraphReviewState.value = AiActionState.Idle
    }

    fun updateSectionDraft(sectionId: String, content: String) {
        val updated = _unsavedSectionDrafts.value + (sectionId to content)
        persistUnsavedDrafts(updated)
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
            repository.saveSectionWithRevision(
                userId = currentUserId,
                projectId = projectId,
                section = section,
                newContent = revision.previousContent.ifBlank { revision.newContent },
                actionType = RevisionActionType.RESTORE,
                changeReason = "استعادة نسخة سابقة (${revision.changeReason})"
            ).onSuccess {
                clearSectionDraftIfMatches(section.id)
                _message.value = "تمت استعادة النسخة السابقة وحفظها في السجل."
            }.onFailure {
                _error.value = it.localizedMessage ?: "تعذر استعادة النسخة."
            }
            _isBusy.value = false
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
                    _paragraphReviewState.value = AiActionState.Error(
                        message = aiErr?.userMessage
                            ?: err.localizedMessage
                            ?: "تعذر إتمام المراجعة الذكية.",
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
                            _message.value = "تم رفض المقترح والإبقاء على النص الأصلي للباحث."
                        }
                        .onFailure { logErr ->
                            _error.value = "تم رفض المقترح، لكن تعذر توثيق الرفض في سجل تدخل الذكاء الاصطناعي (${logErr.localizedMessage ?: "خطأ في الحفظ"}): سجل التدخل غير مكتمل."
                        }
                }
            }
        }
    }

    private companion object {
        const val TAG = "WorkspaceViewModel"
        const val KEY_UNSAVED_DRAFTS = "unsaved_section_drafts"
    }
}
