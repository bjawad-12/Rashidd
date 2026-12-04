package com.example.data.repository

import com.example.data.ai.ExtractedRuleCandidate
import com.example.domain.model.AiAssistanceMode
import com.example.domain.model.AiDecision
import com.example.domain.model.AiInterventionLog
import com.example.domain.model.AiInterventionType
import com.example.domain.model.ArabicTextNormalizer
import com.example.domain.model.ComparativeAnalysisSession
import com.example.domain.model.DisciplineCategory
import com.example.domain.model.DiscoveryMethod
import com.example.domain.model.DocumentSection
import com.example.domain.model.EngineAffiliation
import com.example.domain.model.ExportRecord
import com.example.domain.model.ExtractedGuideRule
import com.example.domain.model.ExtractedRuleCategory
import com.example.domain.model.ExtractedSourcePage
import com.example.domain.model.FootnoteAnchorEngine
import com.example.domain.model.FootnoteRecord
import com.example.domain.model.GuideExtractionStatus
import com.example.domain.model.HeritageNumberingSystem
import com.example.domain.model.IntegrityCheckRecord
import com.example.domain.model.IntegrityIssue
import com.example.domain.model.IslamicAnalysisSession
import com.example.domain.model.IslamicMadhhab
import com.example.domain.model.IslamicWorkGenre
import com.example.domain.model.IssueResolutionStatus
import com.example.domain.model.LegalAnalysisSession
import com.example.domain.model.LegalSourceClass
import com.example.domain.model.LegalTemporalStatus
import com.example.domain.model.OutlineLevel
import com.example.domain.model.OutlineNode
import com.example.domain.model.OutlineNodeStatus
import com.example.domain.model.OwnershipTestRecord
import com.example.domain.model.PassageHistoryEntry
import com.example.domain.model.PreviousStudiesEngine
import com.example.domain.model.PreviousStudyRecord
import com.example.domain.model.ResearchPassageEngine
import com.example.domain.model.ResearchProject
import com.example.domain.model.ResearchSource
import com.example.domain.model.ResearcherProfile
import com.example.domain.model.RetrievalSession
import com.example.domain.model.ReviewDimension
import com.example.domain.model.ReviewScope
import com.example.domain.model.ReviewSession
import com.example.domain.model.ReviewSuggestion
import com.example.domain.model.ReviewTargetRef
import com.example.domain.model.RevisionActionType
import com.example.domain.model.RevisionEntry
import com.example.domain.model.RuleApprovalStatus
import com.example.domain.model.RuleConfidence
import com.example.domain.model.SectionFootnoteAnchor
import com.example.domain.model.SimilarityCandidate
import com.example.domain.model.SourcePage
import com.example.domain.model.SourcePassage
import com.example.domain.model.SourceRecord
import com.example.domain.model.SuggestionStatus
import com.example.domain.model.SupervisorNote
import com.example.domain.model.SupervisorNoteStatus
import com.example.domain.model.SupervisorNoteType
import com.example.domain.model.UniversityGuideDocument
import com.example.domain.model.UniversityGuideRule
import com.example.domain.model.filterByEngine
import com.google.firebase.Timestamp
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import java.util.UUID

/**
 * In-memory fallback repository used when Firebase (google-services.json) is not configured.
 * Allows the imported Android app to boot and remain functional locally in AI Studio.
 */
class InMemoryResearchRepository : ResearchRepository() {

    private fun newId(prefix: String = "id"): String =
        "${prefix}_${UUID.randomUUID().toString().replace("-", "").take(12)}"

    private fun now(): Timestamp = Timestamp.now()

    private val profiles = MutableStateFlow<Map<String, ResearcherProfile>>(emptyMap())
    private val projects = MutableStateFlow<Map<String, List<ResearchProject>>>(emptyMap())
    private val outlineNodes = MutableStateFlow<Map<String, List<OutlineNode>>>(emptyMap())
    private val sections = MutableStateFlow<Map<String, List<DocumentSection>>>(emptyMap())
    private val revisions = MutableStateFlow<Map<String, List<RevisionEntry>>>(emptyMap())
    private val footnotes = MutableStateFlow<Map<String, List<FootnoteRecord>>>(emptyMap())
    private val sources = MutableStateFlow<Map<String, List<SourceRecord>>>(emptyMap())
    private val sourcePages = MutableStateFlow<Map<String, List<SourcePage>>>(emptyMap())
    private val sourcePassages = MutableStateFlow<Map<String, List<SourcePassage>>>(emptyMap())
    private val passageHistory = MutableStateFlow<Map<String, List<PassageHistoryEntry>>>(emptyMap())
    private val retrievalSessions = MutableStateFlow<Map<String, List<RetrievalSession>>>(emptyMap())
    private val legalAnalyses = MutableStateFlow<Map<String, List<LegalAnalysisSession>>>(emptyMap())
    private val islamicAnalyses = MutableStateFlow<Map<String, List<IslamicAnalysisSession>>>(emptyMap())
    private val previousStudies = MutableStateFlow<Map<String, List<PreviousStudyRecord>>>(emptyMap())
    private val comparativeAnalyses = MutableStateFlow<Map<String, List<ComparativeAnalysisSession>>>(emptyMap())
    private val supervisorNotes = MutableStateFlow<Map<String, List<SupervisorNote>>>(emptyMap())
    private val guideRules = MutableStateFlow<Map<String, List<UniversityGuideRule>>>(emptyMap())
    private val universityGuides = MutableStateFlow<Map<String, List<UniversityGuideDocument>>>(emptyMap())
    private val extractedGuideRules = MutableStateFlow<Map<String, List<ExtractedGuideRule>>>(emptyMap())
    private val aiLogs = MutableStateFlow<Map<String, List<AiInterventionLog>>>(emptyMap())
    private val reviewSuggestions = MutableStateFlow<Map<String, List<ReviewSuggestion>>>(emptyMap())
    private val reviewSessions = MutableStateFlow<Map<String, List<ReviewSession>>>(emptyMap())
    private val integrityChecks = MutableStateFlow<Map<String, List<IntegrityCheckRecord>>>(emptyMap())
    private val integrityIssues = MutableStateFlow<Map<String, List<IntegrityIssue>>>(emptyMap())
    private val similarityCandidates = MutableStateFlow<Map<String, List<SimilarityCandidate>>>(emptyMap())
    private val ownershipTests = MutableStateFlow<Map<String, List<OwnershipTestRecord>>>(emptyMap())
    private val exports = MutableStateFlow<Map<String, List<ExportRecord>>>(emptyMap())

    private fun projKey(userId: String, projectId: String): String = "$userId::$projectId"
    private fun srcKey(userId: String, projectId: String, sourceId: String): String = "$userId::$projectId::$sourceId"
    private fun guideKey(userId: String, projectId: String, guideId: String): String = "$userId::$projectId::$guideId"

    // --- 1. Researcher Profile ---

    override fun observeProfile(userId: String): Flow<ResearcherProfile?> =
        profiles.map { it[userId] }

    override suspend fun saveProfile(userId: String, profile: ResearcherProfile): Result<Unit> {
        val cleanName = profile.displayName.trim()
        if (cleanName.isEmpty() || cleanName.length > 80) {
            return Result.failure(IllegalArgumentException("يرجى إدخال اسم الباحث (بين 1 و80 حرفاً)."))
        }
        val ts = now()
        profiles.update { map ->
            val existing = map[userId]
            map + (userId to profile.copy(
                id = userId,
                userId = userId,
                displayName = cleanName,
                createdAt = existing?.createdAt ?: ts,
                updatedAt = ts
            ))
        }
        return Result.success(Unit)
    }

    // --- 2. Research Projects ---

    override fun observeProjects(userId: String): Flow<List<ResearchProject>> =
        projects.map { map ->
            map[userId].orEmpty().sortedByDescending { it.updatedAt?.seconds ?: it.createdAt?.seconds ?: 0L }
        }

    override fun observeProject(userId: String, projectId: String): Flow<ResearchProject?> =
        projects.map { map -> map[userId].orEmpty().firstOrNull { it.id == projectId } }

    override suspend fun createProject(userId: String, project: ResearchProject): Result<String> {
        val cleanTitle = project.title.trim()
        if (cleanTitle.length !in 2..240) {
            return Result.failure(IllegalArgumentException("عنوان البحث يجب أن يكون بين حرفين و240 حرفاً."))
        }
        val cleanMethod = project.primaryMethodology.trim()
        if (cleanMethod.isEmpty() || cleanMethod.length > 120) {
            return Result.failure(IllegalArgumentException("يرجى تحديد المنهج الرئيسي للبحث."))
        }
        val id = newId("proj")
        val ts = now()
        val stored = project.copy(
            id = id,
            userId = userId,
            title = cleanTitle,
            primaryMethodology = cleanMethod,
            createdAt = ts,
            updatedAt = ts
        )
        projects.update { map ->
            map + (userId to (map[userId].orEmpty() + stored))
        }
        return Result.success(id)
    }

    override suspend fun updateProjectFields(
        userId: String,
        projectId: String,
        updates: Map<String, Any>
    ): Result<Unit> {
        val ts = now()
        projects.update { map ->
            val updatedList = map[userId].orEmpty().map { p ->
                if (p.id != projectId) p else p.copy(
                    title = (updates["title"] as? String) ?: p.title,
                    titleStatus = (updates["titleStatus"] as? String) ?: p.titleStatus,
                    status = (updates["status"] as? String) ?: p.status,
                    lastOpenedSectionTitle = (updates["lastOpenedSectionTitle"] as? String) ?: p.lastOpenedSectionTitle,
                    researchTopic = (updates["researchTopic"] as? String) ?: p.researchTopic,
                    initialProblematic = (updates["initialProblematic"] as? String) ?: p.initialProblematic,
                    primaryMethodology = (updates["primaryMethodology"] as? String) ?: p.primaryMethodology,
                    methodologyNotes = (updates["methodologyNotes"] as? String) ?: p.methodologyNotes,
                    updatedAt = ts
                )
            }
            map + (userId to updatedList)
        }
        return Result.success(Unit)
    }

    override suspend fun deleteProject(userId: String, projectId: String): Result<Unit> {
        val pk = projKey(userId, projectId)
        projects.update { it + (userId to it[userId].orEmpty().filterNot { p -> p.id == projectId }) }
        outlineNodes.update { it - pk }
        sections.update { it - pk }
        revisions.update { it - pk }
        footnotes.update { it - pk }
        sources.update { it - pk }
        retrievalSessions.update { it - pk }
        legalAnalyses.update { it - pk }
        islamicAnalyses.update { it - pk }
        previousStudies.update { it - pk }
        comparativeAnalyses.update { it - pk }
        supervisorNotes.update { it - pk }
        guideRules.update { it - pk }
        universityGuides.update { it - pk }
        aiLogs.update { it - pk }
        reviewSuggestions.update { it - pk }
        reviewSessions.update { it - pk }
        integrityChecks.update { it - pk }
        integrityIssues.update { it - pk }
        similarityCandidates.update { it - pk }
        ownershipTests.update { it - pk }
        exports.update { it - pk }
        return Result.success(Unit)
    }

    // --- 3. Outline Nodes ---

    override fun observeOutlineNodes(userId: String, projectId: String): Flow<List<OutlineNode>> =
        outlineNodes.map { it[projKey(userId, projectId)].orEmpty().sortedBy { n -> n.orderIndex } }

    override suspend fun addOutlineNode(
        userId: String,
        projectId: String,
        level: OutlineLevel,
        title: String,
        orderIndex: Long,
        notes: String?
    ): Result<String> {
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty() || cleanTitle.length > 240) {
            return Result.failure(IllegalArgumentException("يرجى إدخال عنوان عنصر الخطة."))
        }
        val id = newId("node")
        val ts = now()
        val node = OutlineNode(
            id = id,
            userId = userId,
            projectId = projectId,
            level = level.name,
            title = cleanTitle,
            orderIndex = orderIndex.coerceIn(0L, 10000L),
            notes = notes?.trim()?.takeIf { it.isNotEmpty() }?.take(2000),
            status = OutlineNodeStatus.PLANNED.name,
            createdAt = ts,
            updatedAt = ts
        )
        val pk = projKey(userId, projectId)
        outlineNodes.update { it + (pk to (it[pk].orEmpty() + node)) }
        return Result.success(id)
    }

    override suspend fun updateOutlineNode(
        userId: String,
        projectId: String,
        nodeId: String,
        title: String,
        level: OutlineLevel,
        status: OutlineNodeStatus,
        orderIndex: Long,
        notes: String?
    ): Result<Unit> {
        val pk = projKey(userId, projectId)
        val ts = now()
        outlineNodes.update { map ->
            map + (pk to map[pk].orEmpty().map { node ->
                if (node.id != nodeId) node else node.copy(
                    title = title.trim(),
                    level = level.name,
                    status = status.name,
                    orderIndex = orderIndex.coerceIn(0L, 10000L),
                    notes = notes?.trim()?.take(2000) ?: "",
                    updatedAt = ts
                )
            })
        }
        return Result.success(Unit)
    }

    override suspend fun deleteOutlineNode(userId: String, projectId: String, nodeId: String): Result<Unit> {
        val pk = projKey(userId, projectId)
        outlineNodes.update { map ->
            map + (pk to map[pk].orEmpty().filterNot { it.id == nodeId })
        }
        return Result.success(Unit)
    }

    // --- 4. Document Sections & Revisions ---

    override fun observeSections(userId: String, projectId: String): Flow<List<DocumentSection>> =
        sections.map { map ->
            map[projKey(userId, projectId)].orEmpty()
                .sortedByDescending { it.updatedAt?.seconds ?: it.createdAt?.seconds ?: 0L }
        }

    override suspend fun createSection(
        userId: String,
        projectId: String,
        title: String,
        content: String,
        outlineNodeId: String?
    ): Result<String> {
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty() || cleanTitle.length > 240) {
            return Result.failure(IllegalArgumentException("يرجى إدخال عنوان المقطع النصي."))
        }
        val cleanContent = content.take(200000)
        val id = newId("sec")
        val ts = now()
        val sec = DocumentSection(
            id = id,
            userId = userId,
            projectId = projectId,
            outlineNodeId = outlineNodeId?.takeIf { it.isNotBlank() }?.take(128),
            title = cleanTitle,
            content = cleanContent,
            wordCount = countWords(cleanContent),
            lastChangeReason = "إنشاء المقطع النصي",
            createdAt = ts,
            updatedAt = ts
        )
        val pk = projKey(userId, projectId)
        sections.update { it + (pk to (it[pk].orEmpty() + sec)) }
        updateProjectFields(userId, projectId, mapOf("lastOpenedSectionTitle" to cleanTitle))
        return Result.success(id)
    }

    override suspend fun saveSectionWithRevision(
        userId: String,
        projectId: String,
        section: DocumentSection,
        newContent: String,
        actionType: RevisionActionType,
        changeReason: String
    ): Result<Unit> {
        val pk = projKey(userId, projectId)
        val bounded = newContent.take(200000)
        val cleanReason = changeReason.trim().take(400).ifEmpty { actionType.labelAr }
        val ts = now()
        val anchors = FootnoteAnchorEngine.parseAnchors(bounded).map {
            SectionFootnoteAnchor(
                footnoteId = it.footnoteId,
                paragraphIndex = it.paragraphIndex,
                charOffset = it.charOffset,
                orderIndex = it.orderIndex
            )
        }
        sections.update { map ->
            map + (pk to map[pk].orEmpty().map { s ->
                if (s.id != section.id) s else s.copy(
                    content = bounded,
                    wordCount = countWords(bounded),
                    lastChangeReason = cleanReason,
                    footnoteAnchors = anchors,
                    updatedAt = ts
                )
            })
        }
        val rev = RevisionEntry(
            id = newId("rev"),
            userId = userId,
            projectId = projectId,
            sectionId = section.id,
            sectionTitle = section.title.take(240),
            previousContent = section.content.take(200000),
            newContent = bounded,
            actionType = actionType.name,
            changeReason = cleanReason,
            createdAt = ts
        )
        revisions.update { it + (pk to (it[pk].orEmpty() + rev)) }
        updateProjectFields(userId, projectId, mapOf("lastOpenedSectionTitle" to section.title.take(240)))
        return Result.success(Unit)
    }

    override fun observeRevisions(userId: String, projectId: String): Flow<List<RevisionEntry>> =
        revisions.map { map ->
            map[projKey(userId, projectId)].orEmpty().sortedByDescending { it.createdAt?.seconds ?: 0L }
        }

    // --- 4B. Structured Footnotes ---

    override fun observeFootnotes(userId: String, projectId: String): Flow<List<FootnoteRecord>> =
        footnotes.map { map ->
            map[projKey(userId, projectId)].orEmpty().sortedWith(
                compareBy<FootnoteRecord>(
                    { it.sectionId },
                    { it.anchorPosition.orderIndex },
                    { it.anchorPosition.charOffset }
                )
            )
        }

    override suspend fun createFootnote(
        userId: String,
        projectId: String,
        footnote: FootnoteRecord
    ): Result<String> {
        val fid = footnote.resolvedFootnoteId().ifBlank { newId("fn") }
        val ts = now()
        val stored = footnote.copy(
            id = fid,
            footnoteId = fid,
            userId = userId,
            projectId = projectId,
            renumberVersion = 1L,
            createdAt = ts,
            updatedAt = ts
        )
        val pk = projKey(userId, projectId)
        footnotes.update { it + (pk to (it[pk].orEmpty().filterNot { f -> f.resolvedFootnoteId() == fid } + stored)) }
        return Result.success(fid)
    }

    override suspend fun updateFootnoteContent(
        userId: String,
        projectId: String,
        footnote: FootnoteRecord
    ): Result<Unit> {
        val fid = footnote.resolvedFootnoteId()
        val pk = projKey(userId, projectId)
        val ts = now()
        footnotes.update { map ->
            map + (pk to map[pk].orEmpty().map { f ->
                if (f.resolvedFootnoteId() != fid) f else footnote.copy(
                    id = fid,
                    footnoteId = fid,
                    userId = userId,
                    projectId = projectId,
                    updatedAt = ts
                )
            })
        }
        return Result.success(Unit)
    }

    override suspend fun renumberFootnotesBatch(
        userId: String,
        projectId: String,
        renumbered: List<FootnoteRecord>
    ): Result<Unit> {
        val pk = projKey(userId, projectId)
        val byId = renumbered.associateBy { it.resolvedFootnoteId() }
        val ts = now()
        footnotes.update { map ->
            map + (pk to map[pk].orEmpty().map { f ->
                val updated = byId[f.resolvedFootnoteId()] ?: return@map f
                f.copy(
                    anchorPosition = updated.anchorPosition,
                    renumberVersion = updated.renumberVersion.coerceAtLeast(2L),
                    updatedAt = ts
                )
            })
        }
        return Result.success(Unit)
    }

    override suspend fun deleteFootnote(
        userId: String,
        projectId: String,
        footnoteId: String
    ): Result<Unit> {
        val pk = projKey(userId, projectId)
        footnotes.update { map ->
            map + (pk to map[pk].orEmpty().filterNot { it.resolvedFootnoteId() == footnoteId })
        }
        return Result.success(Unit)
    }

    // --- 5. Research Sources ---

    override fun observeSources(userId: String, projectId: String): Flow<List<ResearchSource>> =
        observeSourceRecords(userId, projectId).map { list -> list.map { it.toLegacyResearchSource() } }

    override suspend fun addSource(userId: String, projectId: String, source: ResearchSource): Result<String> {
        val cleanTitle = source.title.trim()
        if (cleanTitle.isEmpty()) {
            return Result.failure(IllegalArgumentException("يرجى إدخال عنوان المصدر أو المرجع."))
        }
        val id = newId("src")
        val ts = now()
        val record = SourceRecord(
            id = id,
            sourceId = id,
            userId = userId,
            projectId = projectId,
            discoveryMethod = DiscoveryMethod.MANUAL_ENTRY.name,
            author = source.author.trim(),
            title = cleanTitle,
            publisher = source.publisher,
            publicationYear = source.year,
            edition = source.edition,
            volume = source.volumeOrPart,
            sourceType = source.sourceType,
            sourceUrl = source.urlOrIdentifier,
            manualExcerpt = source.literalQuote,
            readingNotes = source.readingSummary,
            createdAt = ts,
            updatedAt = ts
        )
        val pk = projKey(userId, projectId)
        sources.update { it + (pk to (it[pk].orEmpty() + record)) }
        return Result.success(id)
    }

    override fun observeSourceRecords(userId: String, projectId: String): Flow<List<SourceRecord>> =
        sources.map { map ->
            map[projKey(userId, projectId)].orEmpty()
                .sortedByDescending { it.updatedAt?.seconds ?: it.createdAt?.seconds ?: 0L }
        }

    override fun observeSources(
        userId: String,
        projectId: String,
        engineAffiliation: EngineAffiliation
    ): Flow<List<SourceRecord>> =
        observeSourceRecords(userId, projectId).map { it.filterByEngine(engineAffiliation) }

    override fun observeSourcePages(userId: String, projectId: String, sourceId: String): Flow<List<SourcePage>> =
        sourcePages.map { it[srcKey(userId, projectId, sourceId)].orEmpty().sortedBy { p -> p.pageNumber } }

    override suspend fun saveSourceRecord(userId: String, projectId: String, record: SourceRecord): Result<String> {
        val cleanTitle = record.title.trim().take(300)
        if (cleanTitle.isEmpty()) {
            return Result.failure(IllegalArgumentException("يرجى إدخال عنوان المصدر."))
        }
        val sid = record.resolvedSourceId().ifBlank { newId("src") }
        val ts = now()
        val stored = record.copy(
            id = sid,
            sourceId = sid,
            userId = userId,
            projectId = projectId,
            title = cleanTitle,
            createdAt = record.createdAt ?: ts,
            updatedAt = ts
        )
        val pk = projKey(userId, projectId)
        sources.update { map ->
            map + (pk to (map[pk].orEmpty().filterNot { it.resolvedSourceId() == sid } + stored))
        }
        return Result.success(sid)
    }

    override suspend fun saveSourcePages(
        userId: String,
        projectId: String,
        sourceId: String,
        pages: List<ExtractedSourcePage>,
        extractionMethod: String
    ): Result<Int> {
        val sk = srcKey(userId, projectId, sourceId)
        val ts = now()
        val stored = pages.map { p ->
            val num = p.pageNumber.coerceIn(1, 10000).toLong()
            SourcePage(
                id = num.toString(),
                userId = userId,
                projectId = projectId,
                sourceId = sourceId,
                pageNumber = num,
                text = p.text.take(100_000),
                isOcr = p.isOcr,
                extractionMethod = extractionMethod.take(120),
                createdAt = ts
            )
        }
        sourcePages.update { it + (sk to stored) }
        return Result.success(stored.size)
    }

    override suspend fun updateSourceRecord(userId: String, projectId: String, record: SourceRecord): Result<Unit> {
        val sid = record.resolvedSourceId()
        val pk = projKey(userId, projectId)
        val ts = now()
        sources.update { map ->
            map + (pk to map[pk].orEmpty().map { s ->
                if (s.resolvedSourceId() != sid) s else record.copy(
                    id = sid,
                    sourceId = sid,
                    userId = userId,
                    projectId = projectId,
                    createdAt = s.createdAt,
                    updatedAt = ts
                )
            })
        }
        return Result.success(Unit)
    }

    override suspend fun deleteSourceRecord(userId: String, projectId: String, sourceId: String): Result<Unit> {
        val pk = projKey(userId, projectId)
        val sk = srcKey(userId, projectId, sourceId)
        sources.update { map -> map + (pk to map[pk].orEmpty().filterNot { it.resolvedSourceId() == sourceId }) }
        sourcePages.update { it - sk }
        sourcePassages.update { it - sk }
        return Result.success(Unit)
    }

    override fun observeSourcePassages(userId: String, projectId: String, sourceId: String): Flow<List<SourcePassage>> =
        sourcePassages.map { map ->
            map[srcKey(userId, projectId, sourceId)].orEmpty()
                .sortedWith(compareBy<SourcePassage> { it.pageNumber }.thenBy { it.startOffset })
        }

    override fun observePassageHistory(userId: String, projectId: String, sourceId: String): Flow<List<PassageHistoryEntry>> =
        passageHistory.map { map ->
            map[srcKey(userId, projectId, sourceId)].orEmpty().sortedByDescending { it.versionNumber }
        }

    override suspend fun querySourcePassagesByKeywords(
        userId: String,
        projectId: String,
        sourceId: String,
        query: String
    ): Result<List<SourcePassage>> {
        val tokens = ArabicTextNormalizer.tokenize(query).take(10).toSet()
        if (tokens.isEmpty()) return Result.success(emptyList())
        val current = sourcePassages.value[srcKey(userId, projectId, sourceId)].orEmpty()
        return Result.success(current.filter { p -> p.keywords.any { it in tokens } })
    }

    override suspend fun reindexSourcePassages(
        userId: String,
        projectId: String,
        source: SourceRecord,
        pages: List<SourcePage>,
        projectDiscipline: DisciplineCategory?,
        embeddingGenerator: (suspend (String) -> List<Double>?)?
    ): Result<Int> {
        val discovery = source.discoveryMethodEnum()
        if (discovery != DiscoveryMethod.UPLOADED_FILE && discovery != DiscoveryMethod.EXTERNAL_URL) {
            return Result.success(0)
        }
        val sourceId = source.resolvedSourceId()
        if (sourceId.isBlank()) return Result.success(0)
        val sk = srcKey(userId, projectId, sourceId)
        val existing = sourcePassages.value[sk].orEmpty()
        val ts = now()
        if (existing.isNotEmpty()) {
            val archived = existing.map { old ->
                PassageHistoryEntry(
                    id = newId("hist"),
                    historyId = newId("hist"),
                    userId = userId,
                    projectId = projectId,
                    sourceId = sourceId,
                    passageId = old.resolvedPassageId(),
                    versionNumber = old.versionNumber,
                    documentTitle = old.documentTitle,
                    pageNumber = old.pageNumber,
                    startOffset = old.startOffset,
                    endOffset = old.endOffset,
                    sectionHeading = old.sectionHeading,
                    text = old.text,
                    keywords = old.keywords,
                    archivedReason = "reindexed",
                    archivedAt = ts
                )
            }
            passageHistory.update { it + (sk to (it[sk].orEmpty() + archived)) }
        }

        val nextVersion = (existing.maxOfOrNull { it.versionNumber } ?: 0L) + 1L
        val extracted = ResearchPassageEngine.extractPassagesFromPages(
            source = source.copy(userId = userId, projectId = projectId, sourceId = sourceId),
            pages = pages,
            projectDiscipline = projectDiscipline
        ).map { p ->
            val vec = embeddingGenerator?.let { gen -> runCatching { gen(p.text) }.getOrNull().orEmpty() }.orEmpty()
            p.copy(
                id = p.resolvedPassageId(),
                versionNumber = nextVersion,
                embeddingVector = vec,
                embeddingModel = if (vec.isNotEmpty()) "gemini-embedding-2" else null,
                createdAt = ts,
                updatedAt = ts
            )
        }
        sourcePassages.update { it + (sk to extracted) }
        return Result.success(extracted.size)
    }

    override fun observeRetrievalSessions(userId: String, projectId: String): Flow<List<RetrievalSession>> =
        retrievalSessions.map { it[projKey(userId, projectId)].orEmpty().sortedByDescending { s -> s.createdAt?.seconds ?: 0L } }

    override suspend fun saveRetrievalSession(
        userId: String,
        projectId: String,
        session: RetrievalSession
    ): Result<String> {
        val sid = session.resolvedSessionId().ifBlank { newId("ret") }
        val ts = now()
        val stored = session.copy(id = sid, sessionId = sid, userId = userId, projectId = projectId, createdAt = ts, updatedAt = ts)
        val pk = projKey(userId, projectId)
        retrievalSessions.update { map ->
            map + (pk to (map[pk].orEmpty().filterNot { it.resolvedSessionId() == sid } + stored))
        }
        return Result.success(sid)
    }

    // --- 5D. Tunisian Legal Research ---

    override suspend fun assignLegalSourceClassification(
        userId: String,
        projectId: String,
        sourceId: String,
        legalSourceClass: LegalSourceClass?,
        confirmedByResearcher: Boolean
    ): Result<Unit> {
        val pk = projKey(userId, projectId)
        val ts = now()
        sources.update { map ->
            map + (pk to map[pk].orEmpty().map { s ->
                if (s.resolvedSourceId() != sourceId) s else s.copy(
                    legalSourceClass = legalSourceClass?.name,
                    legalSourceClassConfirmed = legalSourceClass != null && confirmedByResearcher,
                    updatedAt = ts
                )
            })
        }
        return Result.success(Unit)
    }

    override suspend fun updateLegalTemporalStatus(
        userId: String,
        projectId: String,
        sourceId: String,
        temporalStatus: LegalTemporalStatus,
        promulgationDate: String?,
        publicationDate: String?,
        entryIntoForceDate: String?,
        lastAmendedDate: String?,
        repealDate: String?,
        temporalStatusSource: String,
        confirmedByResearcher: Boolean
    ): Result<Unit> {
        val pk = projKey(userId, projectId)
        val ts = now()
        sources.update { map ->
            map + (pk to map[pk].orEmpty().map { s ->
                if (s.resolvedSourceId() != sourceId) s else s.copy(
                    temporalStatus = temporalStatus.name,
                    promulgationDate = promulgationDate,
                    publicationDate = publicationDate,
                    entryIntoForceDate = entryIntoForceDate,
                    lastAmendedDate = lastAmendedDate,
                    repealDate = repealDate,
                    temporalStatusSource = temporalStatusSource,
                    temporalStatusConfirmed = confirmedByResearcher,
                    updatedAt = ts
                )
            })
        }
        return Result.success(Unit)
    }

    override fun observeLegalAnalyses(userId: String, projectId: String): Flow<List<LegalAnalysisSession>> =
        legalAnalyses.map { it[projKey(userId, projectId)].orEmpty().sortedByDescending { a -> a.createdAt?.seconds ?: 0L } }

    override suspend fun saveLegalAnalysis(
        userId: String,
        projectId: String,
        session: LegalAnalysisSession
    ): Result<String> {
        val aid = session.resolvedAnalysisId().ifBlank { newId("leg") }
        val ts = now()
        val stored = session.copy(id = aid, analysisId = aid, userId = userId, projectId = projectId, createdAt = ts, updatedAt = ts)
        val pk = projKey(userId, projectId)
        legalAnalyses.update { map ->
            map + (pk to (map[pk].orEmpty().filterNot { it.resolvedAnalysisId() == aid } + stored))
        }
        return Result.success(aid)
    }

    // --- 5E. Islamic Studies Research ---

    override suspend fun assignIslamicSourceMetadata(
        userId: String,
        projectId: String,
        sourceId: String,
        madhhab: IslamicMadhhab?,
        madhhabConfirmed: Boolean,
        authorSchool: IslamicMadhhab?,
        workGenre: IslamicWorkGenre?,
        editionName: String?,
        editionYear: String?,
        editorName: String?,
        publisherName: String?,
        volumeCount: String?,
        numberingSystem: HeritageNumberingSystem?
    ): Result<Unit> {
        val pk = projKey(userId, projectId)
        val ts = now()
        sources.update { map ->
            map + (pk to map[pk].orEmpty().map { s ->
                if (s.resolvedSourceId() != sourceId) s else s.copy(
                    madhhab = madhhab?.name,
                    madhhabConfirmed = madhhab != null && madhhabConfirmed,
                    authorSchool = authorSchool?.name,
                    workGenre = workGenre?.name,
                    editionName = editionName,
                    editionYear = editionYear,
                    editorName = editorName,
                    publisherName = publisherName,
                    volumeCount = volumeCount,
                    numberingSystem = numberingSystem?.name,
                    updatedAt = ts
                )
            })
        }
        return Result.success(Unit)
    }

    override fun observeIslamicAnalyses(userId: String, projectId: String): Flow<List<IslamicAnalysisSession>> =
        islamicAnalyses.map { it[projKey(userId, projectId)].orEmpty().sortedByDescending { a -> a.createdAt?.seconds ?: 0L } }

    override suspend fun saveIslamicAnalysis(
        userId: String,
        projectId: String,
        session: IslamicAnalysisSession
    ): Result<String> {
        val aid = session.resolvedAnalysisId().ifBlank { newId("isl") }
        val ts = now()
        val stored = session.copy(id = aid, analysisId = aid, userId = userId, projectId = projectId, createdAt = ts, updatedAt = ts)
        val pk = projKey(userId, projectId)
        islamicAnalyses.update { map ->
            map + (pk to (map[pk].orEmpty().filterNot { it.resolvedAnalysisId() == aid } + stored))
        }
        return Result.success(aid)
    }

    // --- 5C. Previous Studies ---

    override fun observePreviousStudies(userId: String, projectId: String): Flow<List<PreviousStudyRecord>> =
        previousStudies.map { it[projKey(userId, projectId)].orEmpty().sortedByDescending { s -> s.updatedAt?.seconds ?: s.createdAt?.seconds ?: 0L } }

    override suspend fun savePreviousStudy(
        userId: String,
        projectId: String,
        record: PreviousStudyRecord
    ): Result<String> {
        val sanitized = PreviousStudiesEngine.sanitizeStudyRecord(record)
        val sid = sanitized.resolvedStudyId().ifBlank { newId("study") }
        val ts = now()
        val stored = sanitized.copy(id = sid, studyId = sid, userId = userId, projectId = projectId, createdAt = ts, updatedAt = ts)
        val pk = projKey(userId, projectId)
        previousStudies.update { map ->
            map + (pk to (map[pk].orEmpty().filterNot { it.resolvedStudyId() == sid } + stored))
        }
        return Result.success(sid)
    }

    override suspend fun updatePreviousStudy(
        userId: String,
        projectId: String,
        record: PreviousStudyRecord
    ): Result<Unit> {
        val sanitized = PreviousStudiesEngine.sanitizeStudyRecord(record)
        val sid = sanitized.resolvedStudyId()
        val pk = projKey(userId, projectId)
        val ts = now()
        previousStudies.update { map ->
            map + (pk to map[pk].orEmpty().map { s ->
                if (s.resolvedStudyId() != sid) s else sanitized.copy(id = sid, studyId = sid, userId = userId, projectId = projectId, createdAt = s.createdAt, updatedAt = ts)
            })
        }
        return Result.success(Unit)
    }

    override suspend fun deletePreviousStudy(userId: String, projectId: String, studyId: String): Result<Unit> {
        val pk = projKey(userId, projectId)
        previousStudies.update { map -> map + (pk to map[pk].orEmpty().filterNot { it.resolvedStudyId() == studyId }) }
        return Result.success(Unit)
    }

    // --- 5D. Comparative Research ---

    override fun observeComparativeAnalyses(userId: String, projectId: String): Flow<List<ComparativeAnalysisSession>> =
        comparativeAnalyses.map { it[projKey(userId, projectId)].orEmpty().sortedByDescending { c -> c.updatedAt?.seconds ?: c.createdAt?.seconds ?: 0L } }

    override suspend fun saveComparativeAnalysis(
        userId: String,
        projectId: String,
        session: ComparativeAnalysisSession
    ): Result<String> {
        val cid = session.resolvedComparisonId().ifBlank { newId("cmp") }
        val ts = now()
        val stored = session.copy(id = cid, comparisonId = cid, userId = userId, projectId = projectId, createdAt = ts, updatedAt = ts)
        val pk = projKey(userId, projectId)
        comparativeAnalyses.update { map ->
            map + (pk to (map[pk].orEmpty().filterNot { it.resolvedComparisonId() == cid } + stored))
        }
        return Result.success(cid)
    }

    override suspend fun updateComparativeConclusion(
        userId: String,
        projectId: String,
        comparisonId: String,
        conclusion: String
    ): Result<Unit> {
        val pk = projKey(userId, projectId)
        val ts = now()
        comparativeAnalyses.update { map ->
            map + (pk to map[pk].orEmpty().map { c ->
                if (c.resolvedComparisonId() != comparisonId) c else c.copy(
                    researcherConclusion = conclusion.trim().take(8000).ifEmpty { null },
                    updatedAt = ts
                )
            })
        }
        return Result.success(Unit)
    }

    override suspend fun deleteComparativeAnalysis(userId: String, projectId: String, comparisonId: String): Result<Unit> {
        val pk = projKey(userId, projectId)
        comparativeAnalyses.update { map -> map + (pk to map[pk].orEmpty().filterNot { it.resolvedComparisonId() == comparisonId }) }
        return Result.success(Unit)
    }

    // --- 6. Supervisor Notes ---

    override fun observeSupervisorNotes(userId: String, projectId: String): Flow<List<SupervisorNote>> =
        supervisorNotes.map { it[projKey(userId, projectId)].orEmpty().sortedByDescending { n -> n.createdAt?.seconds ?: 0L } }

    override suspend fun addSupervisorNote(
        userId: String,
        projectId: String,
        targetSectionTitle: String,
        noteText: String,
        noteType: SupervisorNoteType
    ): Result<String> {
        val id = newId("note")
        val ts = now()
        val note = SupervisorNote(
            id = id,
            userId = userId,
            projectId = projectId,
            targetSectionTitle = targetSectionTitle.trim().take(240),
            noteText = noteText.trim().take(4000),
            noteType = noteType.name,
            status = SupervisorNoteStatus.NEW.name,
            createdAt = ts,
            updatedAt = ts
        )
        val pk = projKey(userId, projectId)
        supervisorNotes.update { it + (pk to (it[pk].orEmpty() + note)) }
        return Result.success(id)
    }

    override suspend fun updateSupervisorNoteStatus(
        userId: String,
        projectId: String,
        noteId: String,
        status: SupervisorNoteStatus,
        resolutionReason: String?
    ): Result<Unit> {
        val pk = projKey(userId, projectId)
        val ts = now()
        supervisorNotes.update { map ->
            map + (pk to map[pk].orEmpty().map { n ->
                if (n.id != noteId) n else n.copy(
                    status = status.name,
                    resolutionReason = resolutionReason?.trim()?.take(1000) ?: "",
                    updatedAt = ts
                )
            })
        }
        return Result.success(Unit)
    }

    // --- 7. University Guide Rules & Documents ---

    override fun observeGuideRules(userId: String, projectId: String): Flow<List<UniversityGuideRule>> =
        guideRules.map { it[projKey(userId, projectId)].orEmpty().sortedByDescending { r -> r.createdAt?.seconds ?: 0L } }

    override suspend fun addGuideRule(userId: String, projectId: String, rule: UniversityGuideRule): Result<String> {
        val id = newId("rule")
        val ts = now()
        val stored = rule.copy(id = id, userId = userId, projectId = projectId, createdAt = ts, updatedAt = ts)
        val pk = projKey(userId, projectId)
        guideRules.update { it + (pk to (it[pk].orEmpty() + stored)) }
        return Result.success(id)
    }

    override suspend fun toggleGuideRuleConfirmed(
        userId: String,
        projectId: String,
        ruleId: String,
        confirmed: Boolean
    ): Result<Unit> {
        val pk = projKey(userId, projectId)
        val ts = now()
        guideRules.update { map ->
            map + (pk to map[pk].orEmpty().map { r ->
                if (r.id != ruleId) r else r.copy(confirmedByResearcher = confirmed, updatedAt = ts)
            })
        }
        return Result.success(Unit)
    }

    override fun observeUniversityGuides(userId: String, projectId: String): Flow<List<UniversityGuideDocument>> =
        universityGuides.map { it[projKey(userId, projectId)].orEmpty().sortedByDescending { g -> g.createdAt?.seconds ?: 0L } }

    override fun observeExtractedGuideRules(userId: String, projectId: String): Flow<List<ExtractedGuideRule>> =
        extractedGuideRules.map { map ->
            val prefix = "$userId::$projectId::"
            map.entries
                .filter { it.key.startsWith(prefix) }
                .flatMap { it.value }
                .sortedWith(compareBy<ExtractedGuideRule> { it.guideTitle }.thenBy { it.sourcePage }.thenBy { it.createdAt?.seconds ?: 0L })
        }

    override fun observeRulesForGuide(userId: String, projectId: String, guideId: String): Flow<List<ExtractedGuideRule>> =
        extractedGuideRules.map { map ->
            map[guideKey(userId, projectId, guideId)].orEmpty()
                .sortedWith(compareBy<ExtractedGuideRule> { it.sourcePage }.thenBy { it.createdAt?.seconds ?: 0L })
        }

    override suspend fun createGuideDocument(
        userId: String,
        projectId: String,
        guide: UniversityGuideDocument
    ): Result<String> {
        val gid = guide.resolvedGuideId().ifBlank { newId("guide") }
        val ts = now()
        val stored = guide.copy(id = gid, guideId = gid, userId = userId, projectId = projectId, createdAt = ts, updatedAt = ts)
        val pk = projKey(userId, projectId)
        universityGuides.update { map ->
            map + (pk to (map[pk].orEmpty().filterNot { it.resolvedGuideId() == gid } + stored))
        }
        return Result.success(gid)
    }

    override suspend fun updateGuideDocument(
        userId: String,
        projectId: String,
        guideId: String,
        extractionStatus: GuideExtractionStatus,
        pageCount: Long?,
        extractedText: String?,
        statusMessage: String?
    ): Result<Unit> {
        val pk = projKey(userId, projectId)
        val ts = now()
        universityGuides.update { map ->
            map + (pk to map[pk].orEmpty().map { g ->
                if (g.resolvedGuideId() != guideId) g else g.copy(
                    extractionStatus = extractionStatus.name,
                    pageCount = pageCount ?: g.pageCount,
                    extractedText = extractedText ?: g.extractedText,
                    statusMessage = statusMessage ?: g.statusMessage,
                    updatedAt = ts
                )
            })
        }
        return Result.success(Unit)
    }

    override suspend fun saveExtractedGuideRules(
        userId: String,
        projectId: String,
        guide: UniversityGuideDocument,
        candidates: List<ExtractedRuleCandidate>
    ): Result<Int> {
        val gid = guide.resolvedGuideId()
        val gk = guideKey(userId, projectId, gid)
        val ts = now()
        val rules = candidates.mapNotNull { c ->
            val cleanText = c.ruleText.trim().take(2000)
            if (cleanText.isEmpty()) null else ExtractedGuideRule(
                id = newId("erule"),
                userId = userId,
                projectId = projectId,
                guideId = gid,
                guideTitle = guide.title,
                issuingInstitution = guide.issuingInstitution,
                versionOrDate = guide.versionOrDate,
                ruleText = cleanText,
                category = c.category.name,
                sourcePage = c.sourcePage.toLong().coerceIn(0L, 5000L),
                sourceExcerpt = c.sourceExcerpt.trim().take(4000),
                confidence = c.confidence.name,
                researcherApproval = RuleApprovalStatus.PENDING.name,
                manualEntry = false,
                createdAt = ts,
                updatedAt = ts
            )
        }
        extractedGuideRules.update { it + (gk to (it[gk].orEmpty() + rules)) }
        return Result.success(rules.size)
    }

    override suspend fun addManualExtractedRule(
        userId: String,
        projectId: String,
        guide: UniversityGuideDocument,
        ruleText: String,
        category: ExtractedRuleCategory,
        sourcePage: Int,
        sourceExcerpt: String,
        approvedImmediately: Boolean
    ): Result<String> {
        val gid = guide.resolvedGuideId()
        val gk = guideKey(userId, projectId, gid)
        val rid = newId("erule")
        val ts = now()
        val rule = ExtractedGuideRule(
            id = rid,
            userId = userId,
            projectId = projectId,
            guideId = gid,
            guideTitle = guide.title,
            issuingInstitution = guide.issuingInstitution,
            versionOrDate = guide.versionOrDate,
            ruleText = ruleText.trim().take(2000),
            category = category.name,
            sourcePage = sourcePage.toLong().coerceIn(0L, 5000L),
            sourceExcerpt = sourceExcerpt.trim().take(4000).ifEmpty { "إضافة يدوية من الباحث" },
            confidence = RuleConfidence.HIGH.name,
            researcherApproval = if (approvedImmediately) RuleApprovalStatus.APPROVED.name else RuleApprovalStatus.PENDING.name,
            manualEntry = true,
            createdAt = ts,
            updatedAt = ts
        )
        extractedGuideRules.update { it + (gk to (it[gk].orEmpty() + rule)) }
        return Result.success(rid)
    }

    override suspend fun updateGuideRuleApproval(
        userId: String,
        projectId: String,
        guideId: String,
        ruleId: String,
        approval: RuleApprovalStatus
    ): Result<Unit> {
        val gk = guideKey(userId, projectId, guideId)
        val ts = now()
        extractedGuideRules.update { map ->
            map + (gk to map[gk].orEmpty().map { r ->
                if (r.id != ruleId) r else r.copy(researcherApproval = approval.name, updatedAt = ts)
            })
        }
        return Result.success(Unit)
    }

    override suspend fun editGuideRule(
        userId: String,
        projectId: String,
        guideId: String,
        ruleId: String,
        ruleText: String,
        category: ExtractedRuleCategory,
        sourcePage: Int,
        sourceExcerpt: String,
        approval: RuleApprovalStatus
    ): Result<Unit> {
        val gk = guideKey(userId, projectId, guideId)
        val ts = now()
        extractedGuideRules.update { map ->
            map + (gk to map[gk].orEmpty().map { r ->
                if (r.id != ruleId) r else r.copy(
                    ruleText = ruleText.trim().take(2000),
                    category = category.name,
                    sourcePage = sourcePage.toLong().coerceIn(0L, 5000L),
                    sourceExcerpt = sourceExcerpt.trim().take(4000),
                    researcherApproval = approval.name,
                    updatedAt = ts
                )
            })
        }
        return Result.success(Unit)
    }

    override suspend fun deleteGuideDocument(userId: String, projectId: String, guideId: String): Result<Unit> {
        val pk = projKey(userId, projectId)
        universityGuides.update { map -> map + (pk to map[pk].orEmpty().filterNot { it.resolvedGuideId() == guideId }) }
        extractedGuideRules.update { it - guideKey(userId, projectId, guideId) }
        return Result.success(Unit)
    }

    // --- 8. AI Intervention Logs ---

    override fun observeAiLogs(userId: String, projectId: String): Flow<List<AiInterventionLog>> =
        aiLogs.map { it[projKey(userId, projectId)].orEmpty().sortedByDescending { l -> l.createdAt?.seconds ?: 0L } }

    override suspend fun logDetailedAiIntervention(
        userId: String,
        projectId: String,
        targetSectionId: String?,
        mode: AiAssistanceMode,
        interventionType: AiInterventionType,
        taskLabel: String,
        researcherInstruction: String,
        originalText: String,
        aiSuggestion: String,
        researcherEdit: String?,
        acceptedText: String?,
        rationale: String?,
        decision: AiDecision,
        modelName: String,
        logged: Boolean
    ): Result<String> {
        val id = newId("ai")
        val ts = now()
        val log = AiInterventionLog(
            id = id,
            interventionId = id,
            userId = userId,
            projectId = projectId,
            sectionId = targetSectionId,
            targetSectionId = targetSectionId,
            assistanceMode = mode.name,
            interventionType = interventionType.name,
            taskLabel = taskLabel,
            researcherInstruction = researcherInstruction,
            originalText = originalText,
            suggestedText = aiSuggestion,
            aiSuggestion = aiSuggestion,
            researcherEdit = researcherEdit,
            acceptedText = acceptedText,
            rationale = rationale,
            decision = decision.name,
            modelName = modelName,
            logged = logged,
            timestamp = ts,
            createdAt = ts,
            updatedAt = ts
        )
        val pk = projKey(userId, projectId)
        aiLogs.update { it + (pk to (it[pk].orEmpty() + log)) }
        return Result.success(id)
    }

    override suspend fun updateDetailedAiDecision(
        userId: String,
        projectId: String,
        logId: String,
        decision: AiDecision,
        researcherEdit: String?,
        acceptedText: String?
    ): Result<Unit> {
        val pk = projKey(userId, projectId)
        val ts = now()
        aiLogs.update { map ->
            map + (pk to map[pk].orEmpty().map { l ->
                if (l.resolvedInterventionId() != logId) l else l.copy(
                    decision = decision.name,
                    researcherEdit = researcherEdit ?: l.researcherEdit,
                    acceptedText = acceptedText ?: l.acceptedText,
                    updatedAt = ts
                )
            })
        }
        return Result.success(Unit)
    }

    // --- 9. Academic Language & Style Review ---

    override fun observeReviewSuggestions(userId: String, projectId: String): Flow<List<ReviewSuggestion>> =
        reviewSuggestions.map { it[projKey(userId, projectId)].orEmpty().sortedByDescending { s -> s.createdAt?.seconds ?: 0L } }

    override fun observeReviewSessions(userId: String, projectId: String): Flow<List<ReviewSession>> =
        reviewSessions.map { it[projKey(userId, projectId)].orEmpty().sortedByDescending { s -> s.startedAt?.seconds ?: 0L } }

    override suspend fun saveAcademicReviewSessionAndSuggestions(
        userId: String,
        projectId: String,
        dimension: ReviewDimension,
        scope: ReviewScope,
        targetRef: ReviewTargetRef,
        suggestions: List<ReviewSuggestion>,
        aiInvoked: Boolean,
        markCompletedOnCreate: Boolean
    ): Result<String> {
        val sid = newId("rses")
        val ts = now()
        val pk = projKey(userId, projectId)
        val session = ReviewSession(
            id = sid,
            sessionId = sid,
            userId = userId,
            projectId = projectId,
            dimension = dimension.name,
            scope = scope.name,
            targetRef = targetRef,
            language = "AR",
            suggestionsGenerated = suggestions.size.toLong(),
            startedAt = ts,
            completedAt = if (markCompletedOnCreate) ts else null,
            aiInvoked = aiInvoked
        )
        reviewSessions.update { it + (pk to (it[pk].orEmpty() + session)) }
        val storedSuggestions = suggestions.map { s ->
            val sugId = s.resolvedSuggestionId().ifBlank { newId("rsug") }
            s.copy(
                id = sugId,
                suggestionId = sugId,
                userId = userId,
                projectId = projectId,
                sessionId = sid,
                createdAt = ts,
                updatedAt = ts
            )
        }
        reviewSuggestions.update { it + (pk to (it[pk].orEmpty() + storedSuggestions)) }
        return Result.success(sid)
    }

    override suspend fun updateReviewSuggestionDecision(
        userId: String,
        projectId: String,
        suggestionId: String,
        status: SuggestionStatus,
        researcherEditedText: String?
    ): Result<Unit> {
        val pk = projKey(userId, projectId)
        val ts = now()
        reviewSuggestions.update { map ->
            map + (pk to map[pk].orEmpty().map { s ->
                if (s.resolvedSuggestionId() != suggestionId) s else s.copy(
                    status = status.name,
                    researcherEditedText = researcherEditedText ?: s.researcherEditedText,
                    updatedAt = ts,
                    reviewedAt = ts
                )
            })
        }
        return Result.success(Unit)
    }

    override suspend fun acceptAdvisorySuggestionWithDecisionLog(
        userId: String,
        projectId: String,
        suggestion: ReviewSuggestion,
        editedText: String?
    ): Result<String> {
        val logId = logDetailedAiIntervention(
            userId = userId,
            projectId = projectId,
            targetSectionId = suggestion.targetRef.sectionId.takeIf { it.isNotBlank() },
            mode = AiAssistanceMode.ANALYTICAL_ASSIST,
            interventionType = AiInterventionType.SCIENCE_REVIEW,
            taskLabel = suggestion.resolvedIssueLabelAr(),
            researcherInstruction = suggestion.explanation,
            originalText = suggestion.originalText,
            aiSuggestion = suggestion.proposedText,
            researcherEdit = editedText,
            acceptedText = editedText ?: suggestion.proposedText,
            rationale = suggestion.explanation,
            decision = if (editedText != null) AiDecision.EDITED_ACCEPTED else AiDecision.ACCEPTED
        ).getOrElse { newId("ai") }

        updateReviewSuggestionDecision(
            userId = userId,
            projectId = projectId,
            suggestionId = suggestion.resolvedSuggestionId(),
            status = if (editedText != null) SuggestionStatus.EDITED else SuggestionStatus.ACCEPTED,
            researcherEditedText = editedText
        )
        return Result.success(logId)
    }

    override suspend fun completeReviewSession(
        userId: String,
        projectId: String,
        sessionId: String,
        acceptedCount: Long,
        rejectedCount: Long
    ): Result<Unit> {
        val pk = projKey(userId, projectId)
        val ts = now()
        reviewSessions.update { map ->
            map + (pk to map[pk].orEmpty().map { s ->
                if (s.resolvedSessionId() != sessionId) s else s.copy(
                    suggestionsAccepted = acceptedCount,
                    suggestionsRejected = rejectedCount,
                    completedAt = ts
                )
            })
        }
        return Result.success(Unit)
    }

    // --- 10. Academic Integrity ---

    override fun observeIntegrityChecks(userId: String, projectId: String): Flow<List<IntegrityCheckRecord>> =
        integrityChecks.map { it[projKey(userId, projectId)].orEmpty().sortedByDescending { c -> c.createdAt?.seconds ?: 0L } }

    override fun observeIntegrityIssues(userId: String, projectId: String): Flow<List<IntegrityIssue>> =
        integrityIssues.map { it[projKey(userId, projectId)].orEmpty().sortedByDescending { i -> i.createdAt?.seconds ?: 0L } }

    override fun observeSimilarityCandidates(userId: String, projectId: String): Flow<List<SimilarityCandidate>> =
        similarityCandidates.map { it[projKey(userId, projectId)].orEmpty().sortedByDescending { c -> c.similarityScore } }

    override fun observeOwnershipTests(userId: String, projectId: String): Flow<List<OwnershipTestRecord>> =
        ownershipTests.map { it[projKey(userId, projectId)].orEmpty().sortedByDescending { o -> o.createdAt?.seconds ?: 0L } }

    override suspend fun updateProjectSimilarityConfig(
        userId: String,
        projectId: String,
        similarityThreshold: Double,
        commonPhrases: List<String>,
        excludedSources: List<String>
    ): Result<Unit> {
        val ts = now()
        projects.update { map ->
            map + (userId to map[userId].orEmpty().map { p ->
                if (p.id != projectId) p else p.copy(
                    similarityThreshold = similarityThreshold.coerceIn(0.1, 0.99),
                    commonPhrases = commonPhrases,
                    excludedSources = excludedSources,
                    updatedAt = ts
                )
            })
        }
        return Result.success(Unit)
    }

    override suspend fun saveIntegrityCheckResults(
        userId: String,
        projectId: String,
        check: IntegrityCheckRecord,
        issues: List<IntegrityIssue>,
        candidates: List<SimilarityCandidate>
    ): Result<String> {
        val cid = check.resolvedCheckId().ifBlank { newId("chk") }
        val ts = now()
        val pk = projKey(userId, projectId)
        val storedCheck = check.copy(id = cid, checkId = cid, userId = userId, projectId = projectId, createdAt = ts, updatedAt = ts)
        integrityChecks.update { it + (pk to (it[pk].orEmpty() + storedCheck)) }
        val storedIssues = issues.map { i ->
            val iid = i.resolvedIssueId().ifBlank { newId("iss") }
            i.copy(id = iid, issueId = iid, userId = userId, projectId = projectId, checkId = cid, createdAt = ts, updatedAt = ts)
        }
        integrityIssues.update { it + (pk to (it[pk].orEmpty() + storedIssues)) }
        val storedCandidates = candidates.map { c ->
            val candId = c.resolvedCandidateId().ifBlank { newId("sim") }
            c.copy(id = candId, candidateId = candId, userId = userId, projectId = projectId, checkId = cid, createdAt = ts)
        }
        similarityCandidates.update { it + (pk to (it[pk].orEmpty() + storedCandidates)) }
        return Result.success(cid)
    }

    override suspend fun updateIntegrityIssueStatus(
        userId: String,
        projectId: String,
        issueId: String,
        status: IssueResolutionStatus
    ): Result<Unit> {
        val pk = projKey(userId, projectId)
        val ts = now()
        integrityIssues.update { map ->
            map + (pk to map[pk].orEmpty().map { i ->
                if (i.resolvedIssueId() != issueId) i else i.copy(status = status.name, updatedAt = ts)
            })
        }
        return Result.success(Unit)
    }

    override suspend fun saveOwnershipTest(userId: String, projectId: String, record: OwnershipTestRecord): Result<String> {
        val tid = record.resolvedTestId().ifBlank { newId("own") }
        val ts = now()
        val stored = record.copy(id = tid, testId = tid, userId = userId, projectId = projectId, createdAt = ts, updatedAt = ts)
        val pk = projKey(userId, projectId)
        ownershipTests.update { map ->
            map + (pk to (map[pk].orEmpty().filterNot { it.resolvedTestId() == tid } + stored))
        }
        return Result.success(tid)
    }

    override suspend fun deleteOwnershipTest(userId: String, projectId: String, testId: String): Result<Unit> {
        val pk = projKey(userId, projectId)
        ownershipTests.update { map -> map + (pk to map[pk].orEmpty().filterNot { it.resolvedTestId() == testId }) }
        return Result.success(Unit)
    }

    // --- 11. Exports ---

    override fun observeExports(userId: String, projectId: String): Flow<List<ExportRecord>> =
        exports.map { it[projKey(userId, projectId)].orEmpty().sortedByDescending { e -> e.exportedAt?.seconds ?: e.documentVersion } }

    override suspend fun saveExportRecord(userId: String, projectId: String, record: ExportRecord): Result<String> {
        val eid = record.resolvedExportId().ifBlank { newId("exp") }
        val ts = now()
        val stored = record.copy(id = eid, exportId = eid, userId = userId, projectId = projectId, exportedAt = ts)
        val pk = projKey(userId, projectId)
        exports.update { map ->
            map + (pk to (map[pk].orEmpty().filterNot { it.resolvedExportId() == eid } + stored))
        }
        return Result.success(eid)
    }

    companion object {
        val shared: InMemoryResearchRepository by lazy { InMemoryResearchRepository() }
    }
}
