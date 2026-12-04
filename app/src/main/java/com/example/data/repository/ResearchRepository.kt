package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.core.firebase.OperationType
import com.example.core.firebase.handleFirestoreError
import com.example.domain.model.AiAssistanceMode
import com.example.domain.model.AiDecision
import com.example.domain.model.AiInterventionLog
import com.example.domain.model.ClarityLevel
import com.example.domain.model.ComparativeAnalysisSession
import com.example.domain.model.DegreeLevel
import com.example.domain.model.DisciplineCategory
import com.example.domain.model.DiscoveryMethod
import com.example.domain.model.EngineAffiliation
import com.example.domain.model.filterByEngine
import com.example.domain.model.DocumentSection
import com.example.domain.model.ExportFormat
import com.example.domain.model.ExportRecord
import com.example.domain.model.ExportStatus
import com.example.domain.model.ExtractedGuideRule
import com.example.domain.model.ExtractedRuleCategory
import com.example.domain.model.ExtractedSourcePage
import com.example.domain.model.FootnoteAnchorEngine
import com.example.domain.model.FootnoteRecord
import com.example.domain.model.GuideExtractionStatus
import com.example.domain.model.GuideRuleCategory
import com.example.domain.model.GuideScope
import com.example.domain.model.ArabicTextNormalizer
import com.example.domain.model.HeritageNumberingSystem
import com.example.domain.model.IslamicAnalysisSession
import com.example.domain.model.IslamicMadhhab
import com.example.domain.model.IslamicWorkGenre
import com.example.domain.model.LanguageIssueType
import com.example.domain.model.LanguageStyleReviewEngine
import com.example.domain.model.LegalAnalysisSession
import com.example.domain.model.LegalSourceClass
import com.example.domain.model.LegalTemporalStatus
import com.example.domain.model.OutlineLevel
import com.example.domain.model.OutlineNode
import com.example.domain.model.OutlineNodeStatus
import com.example.domain.model.PassageHistoryEntry
import com.example.domain.model.PreviousStudiesEngine
import com.example.domain.model.PreviousStudyRecord
import com.example.domain.model.ProjectStatus
import com.example.domain.model.ResearchDomain
import com.example.domain.model.ResearchLanguage
import com.example.domain.model.ResearchPassageEngine
import com.example.domain.model.ResearchProject
import com.example.domain.model.ResearchSource
import com.example.domain.model.ResearcherProfile
import com.example.domain.model.RetrievalSession
import com.example.domain.model.ReviewDimension
import com.example.domain.model.ReviewScope
import com.example.domain.model.ReviewSession
import com.example.domain.model.ReviewSeverity
import com.example.domain.model.ReviewSuggestion
import com.example.domain.model.ReviewTargetRef
import com.example.domain.model.RevisionActionType
import com.example.domain.model.RevisionEntry
import com.example.domain.model.RuleApprovalStatus
import com.example.domain.model.RuleConfidence
import com.example.domain.model.SourceCategory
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
import com.example.domain.model.AiInterventionType
import com.example.domain.model.IntegrityCheckRecord
import com.example.domain.model.IntegrityIssue
import com.example.domain.model.IssueResolutionStatus
import com.example.domain.model.ManuscriptParagraphRef
import com.example.domain.model.OwnershipTestRecord
import com.example.domain.model.SimilarityCandidate
import com.example.domain.model.TitleStatus
import com.example.domain.model.UniversityGuideDocument
import com.example.domain.model.UniversityGuideRule
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.concurrent.ConcurrentHashMap

open class ResearchRepository(
    private val _db: FirebaseFirestore?,
    private val _auth: FirebaseAuth? = runCatching { Firebase.auth }.getOrNull()
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    protected constructor() : this(_db = null, _auth = null)

    private val db: FirebaseFirestore
        get() = checkNotNull(_db) { "FirebaseFirestore is not initialized." }

    private val auth: FirebaseAuth
        get() = checkNotNull(_auth) { "FirebaseAuth is not initialized." }

    private val lastRevisionIdBySection = ConcurrentHashMap<String, String>()

    private fun requireUserId(expectedUserId: String? = null): String {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("يجب تسجيل الدخول بحساب Google قبل الوصول إلى البيانات البحثية.")
        if (expectedUserId != null) {
            check(uid == expectedUserId) { "تغير حساب الباحث النشط؛ تم رفض العملية لحماية الخصوصية." }
        }
        return uid
    }

    private fun <T> safeSnapshotFlow(
        uid: String,
        path: String,
        opType: OperationType,
        upstream: Flow<T>
    ): Flow<T> = flow {
        requireUserId(uid)
        emitAll(
            upstream.catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val exceptionToLog = firestoreError ?: (error as? Exception)
                if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                    handleFirestoreError(exceptionToLog, opType, path)
                }
                throw error
            }
        )
    }

    // --- 1. Researcher Profile ---

    open fun observeProfile(userId: String): Flow<ResearcherProfile?> {
        val path = "users/$userId"
        return safeSnapshotFlow(
            uid = userId,
            path = path,
            opType = OperationType.GET,
            upstream = db.collection("users").document(userId)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            ResearcherProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else null
                }
        )
    }

    open suspend fun saveProfile(userId: String, profile: ResearcherProfile): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId(userId)
            val cleanName = profile.displayName.trim()
            require(cleanName.isNotEmpty() && cleanName.length <= 80) {
                "يرجى إدخال اسم الباحث (بين 1 و80 حرفاً)."
            }
            val docRef = db.collection("users").document(uid)
            val existing = docRef.get().await()
            if (!existing.exists()) {
                docRef.set(profile.copy(displayName = cleanName).toCreateMap(uid)).await()
            } else {
                val updates = mapOf(
                    "displayName" to cleanName,
                    "university" to (profile.university?.trim()?.take(120) ?: ""),
                    "college" to (profile.college?.trim()?.take(120) ?: ""),
                    "department" to (profile.department?.trim()?.take(120) ?: ""),
                    "degreeLevel" to profile.degreeEnum().name,
                    "discipline" to profile.disciplineEnum().name,
                    "fineSpecialty" to (profile.fineSpecialty?.trim()?.take(120) ?: ""),
                    "researchLanguage" to profile.languageEnum().name,
                    "approvedGuideName" to (profile.approvedGuideName?.trim()?.take(160) ?: ""),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(updates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- 2. Research Projects ---

    open fun observeProjects(userId: String): Flow<List<ResearchProject>> {
        val path = "users/$userId/projects"
        return safeSnapshotFlow(
            uid = userId,
            path = path,
            opType = OperationType.LIST,
            upstream = db.collection("users").document(userId).collection("projects")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ResearchProject::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.updatedAt?.seconds ?: it.createdAt?.seconds ?: 0L }
                }
        )
    }

    open fun observeProject(userId: String, projectId: String): Flow<ResearchProject?> {
        val path = "users/$userId/projects/$projectId"
        return safeSnapshotFlow(
            uid = userId,
            path = path,
            opType = OperationType.GET,
            upstream = db.collection("users").document(userId)
                .collection("projects").document(projectId)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            ResearchProject::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else null
                }
        )
    }

    open suspend fun createProject(userId: String, project: ResearchProject): Result<String> {
        var path = "users/$userId/projects"
        return try {
            val uid = requireUserId(userId)
            val cleanTitle = project.title.trim()
            require(cleanTitle.length in 2..240) {
                "عنوان البحث يجب أن يكون بين حرفين و240 حرفاً."
            }
            val cleanMethod = project.primaryMethodology.trim()
            require(cleanMethod.isNotEmpty() && cleanMethod.length <= 120) {
                "يرجى تحديد المنهج الرئيسي للبحث."
            }
            val projRef = db.collection("users").document(uid).collection("projects").document()
            path = projRef.path
            projRef.set(project.toCreateMap(uid)).await()
            Result.success(projRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    open suspend fun updateProjectFields(
        userId: String,
        projectId: String,
        updates: Map<String, Any>
    ): Result<Unit> {
        val path = "users/$userId/projects/$projectId"
        return try {
            val uid = requireUserId(userId)
            require(projectId.isNotBlank())
            val payload = updates.toMutableMap().apply {
                remove("id")
                remove("userId")
                remove("createdAt")
                put("updatedAt", FieldValue.serverTimestamp())
            }
            db.collection("users").document(uid)
                .collection("projects").document(projectId)
                .update(payload)
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    open suspend fun deleteProject(userId: String, projectId: String): Result<Unit> {
        val path = "users/$userId/projects/$projectId"
        return try {
            val uid = requireUserId(userId)
            require(projectId.isNotBlank())
            val projectRef = db.collection("users").document(uid)
                .collection("projects").document(projectId)

            // Cascade delete nested rules subcollection under each university_guides document first
            val guidesSnapshot = projectRef.collection("university_guides").get().await()
            for (guideDoc in guidesSnapshot.documents) {
                deleteCollectionInBatches(guideDoc.reference.collection("rules"))
            }

            // Cascade delete nested pages and passages subcollections under each sources document first
            // (passages_history is intentionally append-only)
            val sourcesSnapshot = projectRef.collection("sources").get().await()
            for (sourceDoc in sourcesSnapshot.documents) {
                deleteCollectionInBatches(sourceDoc.reference.collection("pages"))
                deleteCollectionInBatches(sourceDoc.reference.collection("passages"))
            }

            for (subcollection in PROJECT_SUBCOLLECTIONS) {
                deleteCollectionInBatches(projectRef.collection(subcollection))
            }

            projectRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    private suspend fun deleteCollectionInBatches(
        collectionRef: com.google.firebase.firestore.CollectionReference
    ) {
        while (true) {
            val snapshot = collectionRef
                .limit(DELETE_BATCH_LIMIT.toLong())
                .get()
                .await()
            if (snapshot.isEmpty) break

            val batch = db.batch()
            for (doc in snapshot.documents) {
                batch.delete(doc.reference)
            }
            batch.commit().await()
        }
    }

    // --- 3. Outline Nodes ---

    open fun observeOutlineNodes(userId: String, projectId: String): Flow<List<OutlineNode>> {
        val path = "users/$userId/projects/$projectId/outline_nodes"
        return safeSnapshotFlow(
            uid = userId,
            path = path,
            opType = OperationType.LIST,
            upstream = db.collection("users").document(userId)
                .collection("projects").document(projectId)
                .collection("outline_nodes")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        OutlineNode::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.orderIndex }
                }
        )
    }

    open suspend fun addOutlineNode(
        userId: String,
        projectId: String,
        level: OutlineLevel,
        title: String,
        orderIndex: Long,
        notes: String? = null
    ): Result<String> {
        var path = "users/$userId/projects/$projectId/outline_nodes"
        return try {
            val uid = requireUserId(userId)
            val cleanTitle = title.trim()
            require(cleanTitle.isNotEmpty() && cleanTitle.length <= 240) {
                "يرجى إدخال عنوان عنصر الخطة."
            }
            val ref = db.collection("users").document(uid)
                .collection("projects").document(projectId)
                .collection("outline_nodes").document()
            path = ref.path
            val payload = mapOf(
                "userId" to uid,
                "projectId" to projectId,
                "level" to level.name,
                "title" to cleanTitle,
                "orderIndex" to orderIndex.coerceIn(0L, 10000L),
                "notes" to notes?.trim()?.takeIf { it.isNotEmpty() }?.take(2000),
                "status" to OutlineNodeStatus.PLANNED.name,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>
            ref.set(payload).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    open suspend fun updateOutlineNode(
        userId: String,
        projectId: String,
        nodeId: String,
        title: String,
        level: OutlineLevel,
        status: OutlineNodeStatus,
        orderIndex: Long,
        notes: String?
    ): Result<Unit> {
        val path = "users/$userId/projects/$projectId/outline_nodes/$nodeId"
        return try {
            val uid = requireUserId(userId)
            val cleanTitle = title.trim()
            require(cleanTitle.isNotEmpty() && cleanTitle.length <= 240)
            val payload = mapOf(
                "title" to cleanTitle,
                "level" to level.name,
                "status" to status.name,
                "orderIndex" to orderIndex.coerceIn(0L, 10000L),
                "notes" to (notes?.trim()?.take(2000) ?: ""),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("users").document(uid)
                .collection("projects").document(projectId)
                .collection("outline_nodes").document(nodeId)
                .update(payload)
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    open suspend fun deleteOutlineNode(userId: String, projectId: String, nodeId: String): Result<Unit> {
        val path = "users/$userId/projects/$projectId/outline_nodes/$nodeId"
        return try {
            val uid = requireUserId(userId)
            db.collection("users").document(uid)
                .collection("projects").document(projectId)
                .collection("outline_nodes").document(nodeId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- 4. Document Sections & Revisions ---

    open fun observeSections(userId: String, projectId: String): Flow<List<DocumentSection>> {
        val path = "users/$userId/projects/$projectId/sections"
        return safeSnapshotFlow(
            uid = userId,
            path = path,
            opType = OperationType.LIST,
            upstream = db.collection("users").document(userId)
                .collection("projects").document(projectId)
                .collection("sections")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        DocumentSection::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.updatedAt?.seconds ?: it.createdAt?.seconds ?: 0L }
                }
        )
    }

    open suspend fun createSection(
        userId: String,
        projectId: String,
        title: String,
        content: String = "",
        outlineNodeId: String? = null
    ): Result<String> {
        var path = "users/$userId/projects/$projectId/sections"
        return try {
            val uid = requireUserId(userId)
            val cleanTitle = title.trim()
            require(cleanTitle.isNotEmpty() && cleanTitle.length <= 240)
            val cleanContent = content.take(200000)
            val wordCount = countWords(cleanContent)
            val ref = db.collection("users").document(uid)
                .collection("projects").document(projectId)
                .collection("sections").document()
            path = ref.path
            val payload = mapOf(
                "userId" to uid,
                "projectId" to projectId,
                "outlineNodeId" to outlineNodeId?.takeIf { it.isNotBlank() }?.take(128),
                "title" to cleanTitle,
                "content" to cleanContent,
                "wordCount" to wordCount,
                "lastChangeReason" to "إنشاء المقطع النصي",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>
            ref.set(payload).await()

            // Also update project's lastOpenedSectionTitle
            updateProjectFields(uid, projectId, mapOf("lastOpenedSectionTitle" to cleanTitle))
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    open suspend fun saveSectionWithRevision(
        userId: String,
        projectId: String,
        section: DocumentSection,
        newContent: String,
        actionType: RevisionActionType,
        changeReason: String
    ): Result<Unit> {
        val sectionPath = "users/$userId/projects/$projectId/sections/${section.id}"
        return try {
            val uid = requireUserId(userId)
            require(section.id.isNotBlank())
            val boundedContent = newContent.take(200000)
            val wordCount = countWords(boundedContent)
            val cleanReason = changeReason.trim().take(400).ifEmpty { actionType.labelAr }

            val projectRef = db.collection("users").document(uid)
                .collection("projects").document(projectId)
            val secRef = projectRef.collection("sections").document(section.id)
            val revRef = projectRef.collection("revisions").document()

            val anchorsPayload = FootnoteAnchorEngine.parseAnchors(boundedContent).map { anchor ->
                mapOf(
                    "footnoteId" to anchor.footnoteId,
                    "paragraphIndex" to anchor.paragraphIndex,
                    "charOffset" to anchor.charOffset,
                    "orderIndex" to anchor.orderIndex
                )
            }

            val batch = db.batch()
            batch.update(
                secRef,
                mapOf(
                    "content" to boundedContent,
                    "wordCount" to wordCount,
                    "lastChangeReason" to cleanReason,
                    "footnoteAnchors" to anchorsPayload,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                revRef,
                mapOf(
                    "userId" to uid,
                    "projectId" to projectId,
                    "sectionId" to section.id,
                    "sectionTitle" to section.title.take(240),
                    "previousContent" to section.content.take(200000),
                    "newContent" to boundedContent,
                    "actionType" to actionType.name,
                    "changeReason" to cleanReason,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                projectRef,
                mapOf(
                    "lastOpenedSectionTitle" to section.title.take(240),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            lastRevisionIdBySection[section.id] = revRef.id
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, sectionPath)
            Result.failure(e)
        }
    }

    open fun observeRevisions(userId: String, projectId: String): Flow<List<RevisionEntry>> {
        val path = "users/$userId/projects/$projectId/revisions"
        return safeSnapshotFlow(
            uid = userId,
            path = path,
            opType = OperationType.LIST,
            upstream = db.collection("users").document(userId)
                .collection("projects").document(projectId)
                .collection("revisions")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        RevisionEntry::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
        )
    }

    // --- 4B. Structured Footnotes (Prompt 3) ---

    open fun observeFootnotes(userId: String, projectId: String): Flow<List<FootnoteRecord>> {
        val path = "users/$userId/projects/$projectId/footnotes"
        return safeSnapshotFlow(
            uid = userId,
            path = path,
            opType = OperationType.LIST,
            upstream = db.collection("users").document(userId)
                .collection("projects").document(projectId)
                .collection("footnotes")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        FootnoteRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(
                        compareBy<FootnoteRecord>(
                            { it.sectionId },
                            { it.anchorPosition.orderIndex },
                            { it.anchorPosition.charOffset }
                        )
                    )
                }
        )
    }

    open suspend fun createFootnote(
        userId: String,
        projectId: String,
        footnote: FootnoteRecord
    ): Result<String> {
        var path = "users/$userId/projects/$projectId/footnotes"
        return try {
            val uid = requireUserId(userId)
            val projectRef = db.collection("users").document(uid)
                .collection("projects").document(projectId)
            val docId = footnote.resolvedFootnoteId().ifBlank {
                projectRef.collection("footnotes").document().id
            }
            val ref = projectRef.collection("footnotes").document(docId)
            path = ref.path
            val payload = mutableMapOf<String, Any>(
                "userId" to uid,
                "projectId" to projectId,
                "footnoteId" to docId,
                "sectionId" to footnote.sectionId,
                "anchorPosition" to mapOf(
                    "paragraphIndex" to footnote.anchorPosition.paragraphIndex.coerceAtLeast(0L),
                    "charOffset" to footnote.anchorPosition.charOffset.coerceAtLeast(0L),
                    "orderIndex" to footnote.anchorPosition.orderIndex.coerceAtLeast(0L)
                ),
                "renumberVersion" to 1L,
                "footnoteText" to footnote.footnoteText.trim().take(4000),
                "isManualUnverified" to footnote.isManualUnverified,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            footnote.sourceId?.trim()?.takeIf { it.isNotEmpty() }?.let { payload["sourceId"] = it.take(128) }
            footnote.citedPage?.takeIf { it > 0L }?.let { payload["citedPage"] = it }
            footnote.citationFormat?.trim()?.takeIf { it.isNotEmpty() }?.let { payload["citationFormat"] = it.take(80) }
            footnote.manualSourceEntry?.trim()?.takeIf { it.isNotEmpty() }?.let { payload["manualSourceEntry"] = it.take(500) }
            ref.set(payload).await()
            Result.success(docId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    open suspend fun updateFootnoteContent(
        userId: String,
        projectId: String,
        footnote: FootnoteRecord
    ): Result<Unit> {
        val fid = footnote.resolvedFootnoteId()
        val path = "users/$userId/projects/$projectId/footnotes/$fid"
        return try {
            val uid = requireUserId(userId)
            require(fid.isNotBlank())
            val ref = db.collection("users").document(uid)
                .collection("projects").document(projectId)
                .collection("footnotes").document(fid)
            val updates = mutableMapOf<String, Any>(
                "footnoteText" to footnote.footnoteText.trim().take(4000),
                "isManualUnverified" to footnote.isManualUnverified,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val sid = footnote.sourceId?.trim()?.takeIf { it.isNotEmpty() }?.take(128)
            updates["sourceId"] = sid ?: FieldValue.delete()
            val page = footnote.citedPage?.takeIf { it > 0L }
            updates["citedPage"] = page ?: FieldValue.delete()
            val fmt = footnote.citationFormat?.trim()?.takeIf { it.isNotEmpty() }?.take(80)
            updates["citationFormat"] = fmt ?: FieldValue.delete()
            val manualSrc = footnote.manualSourceEntry?.trim()?.takeIf { it.isNotEmpty() }?.take(500)
            updates["manualSourceEntry"] = manualSrc ?: FieldValue.delete()
            ref.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    open suspend fun renumberFootnotesBatch(
        userId: String,
        projectId: String,
        renumbered: List<FootnoteRecord>
    ): Result<Unit> {
        if (renumbered.isEmpty()) return Result.success(Unit)
        val path = "users/$userId/projects/$projectId/footnotes"
        return try {
            val uid = requireUserId(userId)
            val projectRef = db.collection("users").document(uid)
                .collection("projects").document(projectId)
            for (chunk in renumbered.chunked(DELETE_BATCH_LIMIT)) {
                val batch = db.batch()
                for (fn in chunk) {
                    val fid = fn.resolvedFootnoteId()
                    if (fid.isBlank()) continue
                    val ref = projectRef.collection("footnotes").document(fid)
                    batch.update(
                        ref,
                        mapOf(
                            "anchorPosition" to mapOf(
                                "paragraphIndex" to fn.anchorPosition.paragraphIndex.coerceAtLeast(0L),
                                "charOffset" to fn.anchorPosition.charOffset.coerceAtLeast(0L),
                                "orderIndex" to fn.anchorPosition.orderIndex.coerceAtLeast(0L)
                            ),
                            "renumberVersion" to fn.renumberVersion.coerceAtLeast(2L),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    open suspend fun deleteFootnote(
        userId: String,
        projectId: String,
        footnoteId: String
    ): Result<Unit> {
        val path = "users/$userId/projects/$projectId/footnotes/$footnoteId"
        return try {
            val uid = requireUserId(userId)
            require(footnoteId.isNotBlank())
            db.collection("users").document(uid)
                .collection("projects").document(projectId)
                .collection("footnotes").document(footnoteId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- 5. Research Sources ---

    open fun observeSources(userId: String, projectId: String): Flow<List<ResearchSource>> {
        val path = "users/$userId/projects/$projectId/sources"
        return safeSnapshotFlow(
            uid = userId,
            path = path,
            opType = OperationType.LIST,
            upstream = db.collection("users").document(userId)
                .collection("projects").document(projectId)
                .collection("sources")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ResearchSource::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
        )
    }

    open suspend fun addSource(userId: String, projectId: String, source: ResearchSource): Result<String> {
        var path = "users/$userId/projects/$projectId/sources"
        return try {
            val uid = requireUserId(userId)
            val cleanTitle = source.title.trim()
            require(cleanTitle.isNotEmpty() && cleanTitle.length <= 300) {
                "يرجى إدخال عنوان المصدر أو المرجع."
            }
            val ref = db.collection("users").document(uid)
                .collection("projects").document(projectId)
                .collection("sources").document()
            path = ref.path
            val payload = mapOf(
                "userId" to uid,
                "projectId" to projectId,
                "sourceType" to source.sourceTypeEnum().name,
                "title" to cleanTitle,
                "author" to source.author.trim().take(200),
                "publisher" to source.publisher?.trim()?.takeIf { it.isNotEmpty() }?.take(200),
                "edition" to source.edition?.trim()?.takeIf { it.isNotEmpty() }?.take(80),
                "year" to source.year?.trim()?.takeIf { it.isNotEmpty() }?.take(40),
                "volumeOrPart" to source.volumeOrPart?.trim()?.takeIf { it.isNotEmpty() }?.take(80),
                "pageRange" to source.pageRange?.trim()?.takeIf { it.isNotEmpty() }?.take(80),
                "legalStatus" to source.legalStatus?.trim()?.takeIf { it.isNotEmpty() }?.take(80),
                "madhhabOrJurisdiction" to source.madhhabOrJurisdiction?.trim()?.takeIf { it.isNotEmpty() }?.take(120),
                "readingSummary" to source.readingSummary?.trim()?.takeIf { it.isNotEmpty() }?.take(4000),
                "literalQuote" to source.literalQuote?.trim()?.takeIf { it.isNotEmpty() }?.take(4000),
                "researcherComment" to source.researcherComment?.trim()?.takeIf { it.isNotEmpty() }?.take(2000),
                "urlOrIdentifier" to source.urlOrIdentifier?.trim()?.takeIf { it.isNotEmpty() }?.take(500),
                "verifiedByResearcher" to source.verifiedByResearcher,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>
            ref.set(payload).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // --- 5B. Prompt 2 Research Sources Library & Pages ---

    open fun observeSourceRecords(userId: String, projectId: String): Flow<List<SourceRecord>> {
        val path = "users/$userId/projects/$projectId/sources"
        return safeSnapshotFlow(
            uid = userId,
            path = path,
            opType = OperationType.LIST,
            upstream = db.collection("users").document(userId)
                .collection("projects").document(projectId)
                .collection("sources")
                .snapshots()
                .map { snapshot ->
                    snapshot.documents.mapNotNull { doc ->
                        if (doc.contains("discoveryMethod")) {
                            doc.toObject(
                                SourceRecord::class.java,
                                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                            )
                        } else {
                            doc.toObject(
                                ResearchSource::class.java,
                                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                            )?.let { legacy ->
                                SourceRecord(
                                    id = legacy.id,
                                    sourceId = legacy.id,
                                    userId = legacy.userId,
                                    projectId = legacy.projectId,
                                    discoveryMethod = DiscoveryMethod.MANUAL_ENTRY.name,
                                    sourceRole = SourceRole.GENERAL_REFERENCE.name,
                                    author = legacy.author,
                                    title = legacy.title,
                                    publisher = legacy.publisher,
                                    publicationYear = legacy.year,
                                    edition = legacy.edition,
                                    volume = legacy.volumeOrPart,
                                    sourceType = SourceCategory.fromRaw(legacy.sourceType).name,
                                    verificationStatus = if (legacy.verifiedByResearcher) {
                                        SourceVerificationStatus.VERIFIED.wireValue
                                    } else {
                                        SourceVerificationStatus.UNVERIFIED.wireValue
                                    },
                                    sourceUrl = legacy.urlOrIdentifier,
                                    manualExcerpt = legacy.literalQuote,
                                    extractionStatus = SourceExtractionStatus.NOT_APPLICABLE.wireValue,
                                    readingNotes = legacy.readingSummary,
                                    createdAt = legacy.createdAt,
                                    updatedAt = legacy.updatedAt
                                )
                            }
                        }
                    }.sortedByDescending { it.updatedAt?.seconds ?: it.createdAt?.seconds ?: 0L }
                }
        )
    }

    open fun observeSources(
        userId: String,
        projectId: String,
        engineAffiliation: EngineAffiliation
    ): Flow<List<SourceRecord>> =
        observeSourceRecords(userId, projectId).map { list ->
            list.filterByEngine(engineAffiliation)
        }

    open fun observeSourcePages(
        userId: String,
        projectId: String,
        sourceId: String
    ): Flow<List<SourcePage>> {
        if (userId.isBlank() || projectId.isBlank() || sourceId.isBlank()) {
            return flowOf(emptyList())
        }
        val path = "users/$userId/projects/$projectId/sources/$sourceId/pages"
        return safeSnapshotFlow(
            uid = userId,
            path = path,
            opType = OperationType.LIST,
            upstream = db.collection("users").document(userId)
                .collection("projects").document(projectId)
                .collection("sources").document(sourceId)
                .collection("pages")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        SourcePage::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.pageNumber }
                }
        )
    }

    open suspend fun saveSourceRecord(
        userId: String,
        projectId: String,
        record: SourceRecord
    ): Result<String> {
        val resolvedId = record.resolvedSourceId().ifBlank {
            db.collection("users").document(userId)
                .collection("projects").document(projectId)
                .collection("sources").document().id
        }
        val path = "users/$userId/projects/$projectId/sources/$resolvedId"
        return try {
            val uid = requireUserId(userId)
            val cleanTitle = record.title.trim().take(300)
            require(cleanTitle.isNotEmpty()) { "يرجى إدخال عنوان المصدر." }
            val ref = db.collection("users").document(uid)
                .collection("projects").document(projectId)
                .collection("sources").document(resolvedId)

            val payload = buildSourceRecordPayload(
                uid = uid,
                projectId = projectId,
                sourceId = resolvedId,
                record = record,
                includeCreateFields = true
            )
            ref.set(payload).await()
            Result.success(resolvedId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    open suspend fun saveSourcePages(
        userId: String,
        projectId: String,
        sourceId: String,
        pages: List<ExtractedSourcePage>,
        extractionMethod: String
    ): Result<Int> {
        val path = "users/$userId/projects/$projectId/sources/$sourceId/pages"
        if (pages.isEmpty()) return Result.success(0)
        return try {
            val uid = requireUserId(userId)
            val pagesCol = db.collection("users").document(uid)
                .collection("projects").document(projectId)
                .collection("sources").document(sourceId)
                .collection("pages")

            var savedCount = 0
            for (chunk in pages.chunked(DELETE_BATCH_LIMIT)) {
                val batch = db.batch()
                for (page in chunk) {
                    val pageNum = page.pageNumber.coerceIn(1, 10000)
                    val ref = pagesCol.document(pageNum.toString())
                    val payload = mapOf(
                        "userId" to uid,
                        "projectId" to projectId,
                        "sourceId" to sourceId,
                        "pageNumber" to pageNum.toLong(),
                        "text" to page.text.take(100_000),
                        "isOcr" to page.isOcr,
                        "extractionMethod" to extractionMethod.take(120),
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                    batch.set(ref, payload)
                    savedCount++
                }
                batch.commit().await()
            }
            Result.success(savedCount)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    open suspend fun updateSourceRecord(
        userId: String,
        projectId: String,
        record: SourceRecord
    ): Result<Unit> {
        val sourceId = record.resolvedSourceId()
        val path = "users/$userId/projects/$projectId/sources/$sourceId"
        return try {
            val uid = requireUserId(userId)
            require(sourceId.isNotBlank())
            val cleanTitle = record.title.trim().take(300)
            require(cleanTitle.isNotEmpty()) { "يرجى إدخال عنوان المصدر." }

            val ref = db.collection("users").document(uid)
                .collection("projects").document(projectId)
                .collection("sources").document(sourceId)
            val payload = buildSourceRecordPayload(
                uid = uid,
                projectId = projectId,
                sourceId = sourceId,
                record = record,
                includeCreateFields = false
            )
            ref.update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    open suspend fun deleteSourceRecord(
        userId: String,
        projectId: String,
        sourceId: String
    ): Result<Unit> {
        val path = "users/$userId/projects/$projectId/sources/$sourceId"
        return try {
            val uid = requireUserId(userId)
            require(sourceId.isNotBlank())
            val sourceRef = db.collection("users").document(uid)
                .collection("projects").document(projectId)
                .collection("sources").document(sourceId)
            deleteCollectionInBatches(sourceRef.collection("pages"))
            deleteCollectionInBatches(sourceRef.collection("passages"))
            sourceRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- 5C. Prompt 4 Research Passage Indexing, History & Retrieval Sessions ---

    open fun observeSourcePassages(
        userId: String,
        projectId: String,
        sourceId: String
    ): Flow<List<SourcePassage>> {
        if (userId.isBlank() || projectId.isBlank() || sourceId.isBlank()) {
            return flowOf(emptyList())
        }
        val path = "users/$userId/projects/$projectId/sources/$sourceId/passages"
        return safeSnapshotFlow(
            uid = userId,
            path = path,
            opType = OperationType.LIST,
            upstream = db.collection("users").document(userId)
                .collection("projects").document(projectId)
                .collection("sources").document(sourceId)
                .collection("passages")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        SourcePassage::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(compareBy<SourcePassage> { it.pageNumber }.thenBy { it.startOffset })
                }
        )
    }

    open fun observePassageHistory(
        userId: String,
        projectId: String,
        sourceId: String
    ): Flow<List<PassageHistoryEntry>> {
        if (userId.isBlank() || projectId.isBlank() || sourceId.isBlank()) {
            return flowOf(emptyList())
        }
        val path = "users/$userId/projects/$projectId/sources/$sourceId/passages_history"
        return safeSnapshotFlow(
            uid = userId,
            path = path,
            opType = OperationType.LIST,
            upstream = db.collection("users").document(userId)
                .collection("projects").document(projectId)
                .collection("sources").document(sourceId)
                .collection("passages_history")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        PassageHistoryEntry::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.versionNumber }
                }
        )
    }

    open suspend fun querySourcePassagesByKeywords(
        userId: String,
        projectId: String,
        sourceId: String,
        query: String
    ): Result<List<SourcePassage>> {
        val path = "users/$userId/projects/$projectId/sources/$sourceId/passages"
        val tokens = ArabicTextNormalizer.tokenize(query).take(10)
        if (tokens.isEmpty()) return Result.success(emptyList())
        return try {
            val uid = requireUserId(userId)
            val snapshot = db.collection("users").document(uid)
                .collection("projects").document(projectId)
                .collection("sources").document(sourceId)
                .collection("passages")
                .whereArrayContainsAny("keywords", tokens)
                .get()
                .await()
            val items = snapshot.toObjects(
                SourcePassage::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            )
            Result.success(items)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    open suspend fun reindexSourcePassages(
        userId: String,
        projectId: String,
        source: SourceRecord,
        pages: List<SourcePage>,
        projectDiscipline: DisciplineCategory? = null,
        embeddingGenerator: (suspend (String) -> List<Double>?)? = null
    ): Result<Int> {
        val discovery = source.discoveryMethodEnum()
        if (discovery != DiscoveryMethod.UPLOADED_FILE && discovery != DiscoveryMethod.EXTERNAL_URL) {
            return Result.success(0)
        }
        val sourceId = source.resolvedSourceId()
        if (sourceId.isBlank()) return Result.success(0)
        val path = "users/$userId/projects/$projectId/sources/$sourceId/passages"
        return try {
            val uid = requireUserId(userId)
            val sourceRef = db.collection("users").document(uid)
                .collection("projects").document(projectId)
                .collection("sources").document(sourceId)
            val passagesCol = sourceRef.collection("passages")
            val historyCol = sourceRef.collection("passages_history")

            // 1. Read existing passages for this source ONLY (never touches other sources)
            val existingSnap = passagesCol.get().await()
            val existingById = existingSnap.documents.associateBy { it.id }
            val existingPassages = existingSnap.toObjects(
                SourcePassage::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            )

            // 2. Append-only archive of previous passage versions BEFORE modifying passages
            if (existingPassages.isNotEmpty()) {
                val archiveStamp = System.currentTimeMillis()
                for (chunk in existingPassages.chunked(DELETE_BATCH_LIMIT)) {
                    val histBatch = db.batch()
                    for (old in chunk) {
                        val oldPid = old.resolvedPassageId().ifBlank { "psg_unknown" }
                        val hid = "hist_${oldPid.take(40)}_v${old.versionNumber}_$archiveStamp"
                            .replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
                            .take(120)
                        val histRef = historyCol.document(hid)
                        val histPayload = mutableMapOf<String, Any>(
                            "historyId" to hid,
                            "userId" to uid,
                            "projectId" to projectId,
                            "sourceId" to sourceId,
                            "passageId" to oldPid,
                            "versionNumber" to old.versionNumber.coerceAtLeast(1L),
                            "documentTitle" to old.documentTitle.take(300),
                            "pageNumber" to old.pageNumber.coerceAtLeast(1L),
                            "startOffset" to old.startOffset.coerceAtLeast(0L),
                            "endOffset" to old.endOffset.coerceAtLeast(0L),
                            "text" to old.text.take(4000),
                            "keywords" to old.keywords.take(80),
                            "archivedReason" to "reindexed",
                            "archivedAt" to FieldValue.serverTimestamp()
                        )
                        old.sectionHeading?.takeIf { it.isNotBlank() }?.let {
                            histPayload["sectionHeading"] = it.take(160)
                        }
                        histBatch.set(histRef, histPayload)
                    }
                    histBatch.commit().await()
                }
            }

            // 3. Extract passages deterministically from stored pages
            val nextVersion = (existingPassages.maxOfOrNull { it.versionNumber } ?: 0L) + 1L
            val extracted = ResearchPassageEngine.extractPassagesFromPages(
                source = source.copy(userId = uid, projectId = projectId, sourceId = sourceId),
                pages = pages,
                projectDiscipline = projectDiscipline
            )

            val enriched = extracted.map { passage ->
                val vec = embeddingGenerator?.let { gen ->
                    runCatching { gen(passage.text) }.getOrNull().orEmpty()
                }.orEmpty()
                passage.copy(
                    versionNumber = nextVersion,
                    embeddingVector = vec,
                    embeddingModel = if (vec.isNotEmpty()) "gemini-embedding-2" else null
                )
            }

            // 4. Upsert extracted passages cleanly (preserving createdAt for existing passageIds)
            val newIds = enriched.map { it.resolvedPassageId() }.toSet()
            for (chunk in enriched.chunked(DELETE_BATCH_LIMIT)) {
                val writeBatch = db.batch()
                for (passage in chunk) {
                    val pid = passage.resolvedPassageId()
                    val docRef = passagesCol.document(pid)
                    val commonFields = mutableMapOf<String, Any>(
                        "documentTitle" to passage.documentTitle.take(300),
                        "pageNumber" to passage.pageNumber.coerceAtLeast(1L),
                        "startOffset" to passage.startOffset.coerceAtLeast(0L),
                        "endOffset" to passage.endOffset.coerceAtLeast(0L),
                        "text" to passage.text.take(4000),
                        "keywords" to passage.keywords.take(80),
                        "documentType" to passage.documentType,
                        "sourceRole" to passage.sourceRole,
                        "author" to passage.author.take(200),
                        "language" to passage.language.take(80),
                        "researchDomain" to passage.researchDomain,
                        "verificationStatus" to passage.verificationStatus,
                        "versionNumber" to passage.versionNumber.coerceAtLeast(1L),
                        "embeddingVector" to passage.embeddingVector.take(3072),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    passage.sectionHeading?.takeIf { it.isNotBlank() }?.let {
                        commonFields["sectionHeading"] = it.take(160)
                    }
                    passage.publicationYear?.takeIf { it.isNotBlank() }?.let {
                        commonFields["publicationYear"] = it.take(40)
                    }
                    passage.embeddingModel?.takeIf { it.isNotBlank() }?.let {
                        commonFields["embeddingModel"] = it.take(80)
                    }

                    if (existingById.containsKey(pid)) {
                        writeBatch.update(docRef, commonFields)
                    } else {
                        val createPayload = commonFields.toMutableMap().apply {
                            put("passageId", pid)
                            put("userId", uid)
                            put("projectId", projectId)
                            put("sourceId", sourceId)
                            put("createdAt", FieldValue.serverTimestamp())
                        }
                        writeBatch.set(docRef, createPayload)
                    }
                }
                writeBatch.commit().await()
            }

            // 5. Remove obsolete passage chunks ONLY from passages subcollection (never pages/history)
            val obsoleteRefs = existingSnap.documents
                .filter { it.id !in newIds }
                .map { it.reference }
            for (chunk in obsoleteRefs.chunked(DELETE_BATCH_LIMIT)) {
                val delBatch = db.batch()
                chunk.forEach { delBatch.delete(it) }
                delBatch.commit().await()
            }

            Result.success(enriched.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    open fun observeRetrievalSessions(userId: String, projectId: String): Flow<List<RetrievalSession>> {
        if (userId.isBlank() || projectId.isBlank()) {
            return flowOf(emptyList())
        }
        val path = "users/$userId/projects/$projectId/retrieval_sessions"
        return safeSnapshotFlow(
            uid = userId,
            path = path,
            opType = OperationType.LIST,
            upstream = db.collection("users").document(userId)
                .collection("projects").document(projectId)
                .collection("retrieval_sessions")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        RetrievalSession::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
        )
    }

    open suspend fun saveRetrievalSession(
        userId: String,
        projectId: String,
        session: RetrievalSession
    ): Result<String> {
        val resolvedId = session.resolvedSessionId().ifBlank {
            db.collection("users").document(userId)
                .collection("projects").document(projectId)
                .collection("retrieval_sessions").document().id
        }
        val path = "users/$userId/projects/$projectId/retrieval_sessions/$resolvedId"
        return try {
            val uid = requireUserId(userId)
            val cleanQuestion = session.researchQuestion.trim().take(2000)
            require(cleanQuestion.isNotEmpty()) { "السؤال البحثي لا يمكن أن يكون فارغاً." }

            val ref = db.collection("users").document(uid)
                .collection("projects").document(projectId)
                .collection("retrieval_sessions").document(resolvedId)

            val quotationsPayload = session.quotations.take(40).map { q ->
                mapOf(
                    "passageId" to q.passageId.take(128),
                    "sourceId" to q.sourceId.take(128),
                    "documentTitle" to q.documentTitle.take(300),
                    "pageNumber" to q.pageNumber.coerceAtLeast(1L),
                    "excerpt" to q.excerpt.take(1000)
                )
            }
            val claimsPayload = session.geminiClaims.take(40).map { c ->
                mapOf(
                    "claimText" to c.claimText.take(1000),
                    "passageIds" to c.passageIds.take(20).map { it.take(128) },
                    "confidence" to c.confidence.take(20)
                )
            }

            val payload = mapOf(
                "sessionId" to resolvedId,
                "userId" to uid,
                "projectId" to projectId,
                "researchQuestion" to cleanQuestion,
                "searchBackend" to session.backendEnum().name,
                "retrievedPassageIds" to session.retrievedPassageIds.distinct().take(100),
                "acceptedPassageIds" to session.acceptedPassageIds.distinct().take(100),
                "rejectedPassageIds" to session.rejectedPassageIds.distinct().take(100),
                "geminiResponse" to session.geminiResponse.take(30000),
                "quotations" to quotationsPayload,
                "geminiClaims" to claimsPayload,
                "hasSufficientEvidence" to session.hasSufficientEvidence,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
            Result.success(resolvedId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    private fun buildSourceRecordPayload(
        uid: String,
        projectId: String,
        sourceId: String,
        record: SourceRecord,
        includeCreateFields: Boolean
    ): Map<String, Any> {
        val sanitizedCollections = record.collections
            .map { it.trim().take(80) }
            .filter { it.isNotEmpty() }
            .distinct()
            .take(10)
        val sanitizedTags = record.tags
            .map { it.trim().take(60) }
            .filter { it.isNotEmpty() }
            .distinct()
            .take(15)
        val sanitizedOrigins = record.fieldOrigins
            .filterKeys { it in com.example.domain.model.BibliographicFieldKeys.ALL_KEYS }
            .mapValues { (_, v) ->
                com.example.domain.model.FieldOrigin.fromRaw(v)?.name
                    ?: com.example.domain.model.FieldOrigin.RESEARCHER_EDITED.name
            }

        val map = mutableMapOf<String, Any?>(
            "sourceRole" to record.sourceRoleEnum().name,
            "author" to record.author.trim().take(200),
            "title" to record.title.trim().take(300),
            "publisher" to record.publisher?.trim()?.takeIf { it.isNotEmpty() }?.take(200),
            "publicationPlace" to record.publicationPlace?.trim()?.takeIf { it.isNotEmpty() }?.take(120),
            "publicationYear" to record.publicationYear?.trim()?.takeIf { it.isNotEmpty() }?.take(40),
            "edition" to record.edition?.trim()?.takeIf { it.isNotEmpty() }?.take(80),
            "volume" to record.volume?.trim()?.takeIf { it.isNotEmpty() }?.take(80),
            "pageCount" to record.pageCount.coerceIn(0L, 20000L),
            "sourceType" to record.categoryEnum().name,
            "language" to record.language.trim().take(80).ifEmpty { "العربية" },
            "subject" to record.subject?.trim()?.takeIf { it.isNotEmpty() }?.take(200),
            "verificationStatus" to record.verificationEnum().wireValue,
            "originalFilePath" to record.originalFilePath?.trim()?.takeIf { it.isNotEmpty() }?.take(500),
            "originalFileName" to record.originalFileName?.trim()?.takeIf { it.isNotEmpty() }?.take(260),
            "mimeType" to record.mimeType?.trim()?.takeIf { it.isNotEmpty() }?.take(150),
            "fileHash" to record.fileHash?.trim()?.takeIf { it.isNotEmpty() }?.take(128),
            "sourceUrl" to record.sourceUrl?.trim()?.takeIf { it.isNotEmpty() }?.take(2000),
            "extractionMethod" to record.extractionMethod?.trim()?.takeIf { it.isNotEmpty() }?.take(120),
            "engineAffiliation" to record.engineAffiliationEnum().name,
            "manualExcerpt" to record.manualExcerpt?.trim()?.takeIf { it.isNotEmpty() }?.take(8000),
            "manualExcerptPage" to record.manualExcerptPage?.coerceIn(1L, 20000L),
            "extractionStatus" to record.extractionStatusEnum().wireValue,
            "extractionMessage" to record.extractionMessage?.trim()?.takeIf { it.isNotEmpty() }?.take(1000),
            "hasOcrPages" to record.hasOcrPages,
            "collections" to sanitizedCollections,
            "tags" to sanitizedTags,
            "readingNotes" to record.readingNotes?.trim()?.takeIf { it.isNotEmpty() }?.take(8000),
            "fieldOrigins" to sanitizedOrigins,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (includeCreateFields) {
            map["userId"] = uid
            map["projectId"] = projectId
            map["sourceId"] = sourceId
            map["discoveryMethod"] = record.discoveryMethodEnum().name
            record.legalSourceClassEnum()?.let { lsc ->
                map["legalSourceClass"] = lsc.name
                map["legalSourceClassConfirmed"] = record.legalSourceClassConfirmed
            }
            record.promulgationDate?.trim()?.takeIf { it.isNotEmpty() }?.let { map["promulgationDate"] = it.take(40) }
            record.publicationDate?.trim()?.takeIf { it.isNotEmpty() }?.let { map["publicationDate"] = it.take(40) }
            record.entryIntoForceDate?.trim()?.takeIf { it.isNotEmpty() }?.let { map["entryIntoForceDate"] = it.take(40) }
            record.lastAmendedDate?.trim()?.takeIf { it.isNotEmpty() }?.let { map["lastAmendedDate"] = it.take(40) }
            record.repealDate?.trim()?.takeIf { it.isNotEmpty() }?.let { map["repealDate"] = it.take(40) }
            record.temporalStatus?.trim()?.takeIf { it.isNotEmpty() }?.let { ts ->
                map["temporalStatus"] = LegalTemporalStatus.fromRaw(ts).name
                map["temporalStatusSource"] = record.temporalStatusSource?.trim()?.takeIf { it.isNotEmpty() } ?: "manual"
                map["temporalStatusConfirmed"] = record.temporalStatusConfirmed
            }
            if (record.supportsIslamicClassification()) {
                record.madhhabEnum()?.let { m ->
                    map["madhhab"] = m.name
                    map["madhhabConfirmed"] = record.madhhabConfirmed
                }
                record.authorSchoolEnum()?.let { s -> map["authorSchool"] = s.name }
                record.workGenreEnum()?.let { g -> map["workGenre"] = g.name }
                record.editionName?.trim()?.takeIf { it.isNotEmpty() }?.let { map["editionName"] = it.take(200) }
                record.editionYear?.trim()?.takeIf { it.isNotEmpty() }?.let { map["editionYear"] = it.take(40) }
                record.editorName?.trim()?.takeIf { it.isNotEmpty() }?.let { map["editorName"] = it.take(200) }
                record.publisherName?.trim()?.takeIf { it.isNotEmpty() }?.let { map["publisherName"] = it.take(200) }
                record.volumeCount?.trim()?.takeIf { it.isNotEmpty() }?.let { map["volumeCount"] = it.take(40) }
                record.numberingSystem?.trim()?.takeIf { it.isNotEmpty() }?.let { ns ->
                    map["numberingSystem"] = HeritageNumberingSystem.fromRaw(ns).name
                }
            }
            map["createdAt"] = FieldValue.serverTimestamp()
        }
        return map.filterValues { it != null }.mapValues { it.value!! }
    }

    // --- 5D. Prompt 5 Tunisian Legal Research Engine ---

    open suspend fun assignLegalSourceClassification(
        userId: String,
        projectId: String,
        sourceId: String,
        legalSourceClass: LegalSourceClass?,
        confirmedByResearcher: Boolean
    ): Result<Unit> {
        val path = "users/$userId/projects/$projectId/sources/$sourceId"
        return try {
            val uid = requireUserId(userId)
            require(sourceId.isNotBlank())
            val updates = mutableMapOf<String, Any>(
                "legalSourceClassConfirmed" to (legalSourceClass != null && confirmedByResearcher),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            updates["legalSourceClass"] = legalSourceClass?.name ?: FieldValue.delete()
            db.collection("users").document(uid)
                .collection("projects").document(projectId)
                .collection("sources").document(sourceId)
                .update(updates)
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    open suspend fun updateLegalTemporalStatus(
        userId: String,
        projectId: String,
        sourceId: String,
        temporalStatus: LegalTemporalStatus,
        promulgationDate: String? = null,
        publicationDate: String? = null,
        entryIntoForceDate: String? = null,
        lastAmendedDate: String? = null,
        repealDate: String? = null,
        temporalStatusSource: String = "manual",
        confirmedByResearcher: Boolean = true
    ): Result<Unit> {
        val path = "users/$userId/projects/$projectId/sources/$sourceId"
        return try {
            val uid = requireUserId(userId)
            require(sourceId.isNotBlank())
            val cleanSource = when (temporalStatusSource.trim().lowercase()) {
                "manual", "extracted", "auto" -> temporalStatusSource.trim().lowercase()
                else -> "manual"
            }
            val updates = mutableMapOf<String, Any>(
                "temporalStatus" to temporalStatus.name,
                "temporalStatusSource" to cleanSource,
                "temporalStatusConfirmed" to confirmedByResearcher,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            updates["promulgationDate"] = promulgationDate?.trim()?.takeIf { it.isNotEmpty() }?.take(40) ?: FieldValue.delete()
            updates["publicationDate"] = publicationDate?.trim()?.takeIf { it.isNotEmpty() }?.take(40) ?: FieldValue.delete()
            updates["entryIntoForceDate"] = entryIntoForceDate?.trim()?.takeIf { it.isNotEmpty() }?.take(40) ?: FieldValue.delete()
            updates["lastAmendedDate"] = lastAmendedDate?.trim()?.takeIf { it.isNotEmpty() }?.take(40) ?: FieldValue.delete()
            updates["repealDate"] = repealDate?.trim()?.takeIf { it.isNotEmpty() }?.take(40) ?: FieldValue.delete()
            db.collection("users").document(uid)
                .collection("projects").document(projectId)
                .collection("sources").document(sourceId)
                .update(updates)
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    open fun observeLegalAnalyses(userId: String, projectId: String): Flow<List<LegalAnalysisSession>> {
        if (userId.isBlank() || projectId.isBlank()) {
            return flowOf(emptyList())
        }
        val path = "users/$userId/projects/$projectId/legal_analyses"
        return safeSnapshotFlow(
            uid = userId,
            path = path,
            opType = OperationType.LIST,
            upstream = db.collection("users").document(userId)
                .collection("projects").document(projectId)
                .collection("legal_analyses")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        LegalAnalysisSession::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
        )
    }

    open suspend fun saveLegalAnalysis(
        userId: String,
        projectId: String,
        session: LegalAnalysisSession
    ): Result<String> {
        val resolvedId = session.resolvedAnalysisId().ifBlank {
            db.collection("users").document(userId)
                .collection("projects").document(projectId)
                .collection("legal_analyses").document().id
        }
        val path = "users/$userId/projects/$projectId/legal_analyses/$resolvedId"
        return try {
            val uid = requireUserId(userId)
            val cleanQuestion = session.legalQuestion.trim().take(2000)
            require(cleanQuestion.isNotEmpty()) { "السؤال القانوني لا يمكن أن يكون فارغاً." }

            val ref = db.collection("users").document(uid)
                .collection("projects").document(projectId)
                .collection("legal_analyses").document(resolvedId)

            val appliedPayload = session.appliedSources.take(40).map { a ->
                mapOf(
                    "passageId" to a.passageId.take(128),
                    "sourceId" to a.sourceId.take(128),
                    "documentTitle" to a.documentTitle.take(300),
                    "pageNumber" to a.pageNumber.coerceAtLeast(1L),
                    "sourceClass" to a.sourceClass.take(80),
                    "temporalStatus" to a.temporalStatus.take(40),
                    "relevance" to a.relevance.take(400)
                )
            }
            val claimsPayload = session.claims.take(50).map { c ->
                mapOf(
                    "claimText" to c.claimText.take(1200),
                    "statementKind" to c.statementKind.take(40),
                    "passageIds" to c.passageIds.take(20).map { it.take(128) },
                    "supportingPassageIds" to c.supportingPassageIds.take(20).map { it.take(128) },
                    "conflictingPassageIds" to c.conflictingPassageIds.take(20).map { it.take(128) },
                    "confidence" to c.confidence.take(20),
                    "verificationStatus" to c.verificationStatus.take(30)
                )
            }
            val uncertaintiesPayload = session.uncertainties.take(30).map { u ->
                mapOf("issue" to u.issue.take(400), "reason" to u.reason.take(800))
            }
            val missingPayload = session.missingEvidence.take(30).map { m ->
                mapOf("issue" to m.issue.take(400), "suggestion" to m.suggestion.take(800))
            }

            val payload = mutableMapOf<String, Any>(
                "analysisId" to resolvedId,
                "userId" to uid,
                "projectId" to projectId,
                "legalQuestion" to cleanQuestion,
                "appliedSources" to appliedPayload,
                "analysisNarrative" to session.analysisNarrative.take(30000),
                "claims" to claimsPayload,
                "uncertainties" to uncertaintiesPayload,
                "missingEvidence" to missingPayload,
                "acceptedPassageIds" to session.acceptedPassageIds.distinct().take(100),
                "rejectedPassageIds" to session.rejectedPassageIds.distinct().take(100),
                "hasSufficientEvidence" to session.hasSufficientEvidence,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            session.sourceClassFilter?.trim()?.takeIf { it.isNotEmpty() }?.let {
                payload["sourceClassFilter"] = it.take(80)
            }
            session.temporalStatusFilter?.trim()?.takeIf { it.isNotEmpty() }?.let {
                payload["temporalStatusFilter"] = it.take(40)
            }

            ref.set(payload).await()
            Result.success(resolvedId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // --- 5E. Prompt 6 Islamic Studies & Fiqh Research Engine ---

    open suspend fun assignIslamicSourceMetadata(
        userId: String,
        projectId: String,
        sourceId: String,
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
    ): Result<Unit> {
        val path = "users/$userId/projects/$projectId/sources/$sourceId"
        return try {
            val uid = requireUserId(userId)
            require(sourceId.isNotBlank())
            val updates = mutableMapOf<String, Any>(
                "madhhabConfirmed" to (madhhab != null && madhhabConfirmed),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            updates["madhhab"] = madhhab?.name ?: FieldValue.delete()
            updates["authorSchool"] = authorSchool?.name ?: FieldValue.delete()
            updates["workGenre"] = workGenre?.name ?: FieldValue.delete()
            updates["editionName"] = editionName?.trim()?.takeIf { it.isNotEmpty() }?.take(200) ?: FieldValue.delete()
            updates["editionYear"] = editionYear?.trim()?.takeIf { it.isNotEmpty() }?.take(40) ?: FieldValue.delete()
            updates["editorName"] = editorName?.trim()?.takeIf { it.isNotEmpty() }?.take(200) ?: FieldValue.delete()
            updates["publisherName"] = publisherName?.trim()?.takeIf { it.isNotEmpty() }?.take(200) ?: FieldValue.delete()
            updates["volumeCount"] = volumeCount?.trim()?.takeIf { it.isNotEmpty() }?.take(40) ?: FieldValue.delete()
            updates["numberingSystem"] = numberingSystem?.name ?: FieldValue.delete()

            db.collection("users").document(uid)
                .collection("projects").document(projectId)
                .collection("sources").document(sourceId)
                .update(updates)
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    open fun observeIslamicAnalyses(userId: String, projectId: String): Flow<List<IslamicAnalysisSession>> {
        if (userId.isBlank() || projectId.isBlank()) {
            return flowOf(emptyList())
        }
        val path = "users/$userId/projects/$projectId/islamic_analyses"
        return safeSnapshotFlow(
            uid = userId,
            path = path,
            opType = OperationType.LIST,
            upstream = db.collection("users").document(userId)
                .collection("projects").document(projectId)
                .collection("islamic_analyses")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        IslamicAnalysisSession::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
        )
    }

    open suspend fun saveIslamicAnalysis(
        userId: String,
        projectId: String,
        session: IslamicAnalysisSession
    ): Result<String> {
        val resolvedId = session.resolvedAnalysisId().ifBlank {
            db.collection("users").document(userId)
                .collection("projects").document(projectId)
                .collection("islamic_analyses").document().id
        }
        val path = "users/$userId/projects/$projectId/islamic_analyses/$resolvedId"
        return try {
            val uid = requireUserId(userId)
            val cleanQuestion = session.researchQuestion.trim().take(2000)
            require(cleanQuestion.isNotEmpty()) { "السؤال الفقهي أو الشرعي لا يمكن أن يكون فارغاً." }

            val ref = db.collection("users").document(uid)
                .collection("projects").document(projectId)
                .collection("islamic_analyses").document(resolvedId)

            val appliedPayload = session.appliedSources.take(40).map { a ->
                mutableMapOf<String, Any>(
                    "passageId" to a.passageId.take(128),
                    "sourceId" to a.sourceId.take(128),
                    "documentTitle" to a.documentTitle.take(300),
                    "pageDisplayLabel" to a.pageDisplayLabel.take(200),
                    "pageVerificationRequired" to a.pageVerificationRequired,
                    "madhhab" to a.madhhab.take(40),
                    "workGenre" to a.workGenre.take(40),
                    "sourceLabel" to a.sourceLabel.take(40),
                    "editionSummary" to a.editionSummary.take(400),
                    "relevance" to a.relevance.take(400)
                ).apply {
                    a.pageNumber?.let { put("pageNumber", it.coerceAtLeast(1L)) }
                    a.authorSchool?.let { put("authorSchool", it.take(40)) }
                }
            }
            val positionsPayload = session.madhhabPositions.take(40).map { p ->
                mapOf(
                    "madhhab" to p.madhhab.take(40),
                    "scholarOrSource" to p.scholarOrSource.take(200),
                    "positionText" to p.positionText.take(1000),
                    "isScholarPersonalPosition" to p.isScholarPersonalPosition,
                    "supportingPassageIds" to p.supportingPassageIds.take(20).map { it.take(128) }
                )
            }
            val disagreementsPayload = session.disagreements.take(30).map { d ->
                mapOf(
                    "issue" to d.issue.take(400),
                    "scope" to d.scope.take(30),
                    "positions" to d.positions.take(12).map { it.take(500) },
                    "passageIds" to d.passageIds.take(20).map { it.take(128) }
                )
            }
            val claimsPayload = session.claims.take(50).map { c ->
                mapOf(
                    "claimText" to c.claimText.take(1200),
                    "claimType" to c.claimType.take(40),
                    "madhhabAttribution" to c.madhhabAttribution.take(40),
                    "passageIds" to c.passageIds.take(20).map { it.take(128) },
                    "supportingPassageIds" to c.supportingPassageIds.take(20).map { it.take(128) },
                    "conflictingPassageIds" to c.conflictingPassageIds.take(20).map { it.take(128) },
                    "confidence" to c.confidence.take(20),
                    "attributionNote" to c.attributionNote.take(400)
                )
            }
            val uncertaintiesPayload = session.uncertainties.take(30).map { u ->
                mapOf("issue" to u.issue.take(400), "reason" to u.reason.take(800))
            }
            val missingPayload = session.missingEvidence.take(30).map { m ->
                mapOf("issue" to m.issue.take(400), "suggestion" to m.suggestion.take(800))
            }

            val payload = mutableMapOf<String, Any>(
                "analysisId" to resolvedId,
                "userId" to uid,
                "projectId" to projectId,
                "researchQuestion" to cleanQuestion,
                "madhhabFilters" to session.madhhabFilters.take(10).map { it.take(40) },
                "hiddenLabels" to session.hiddenLabels.take(10).map { it.take(40) },
                "appliedSources" to appliedPayload,
                "madhhabPositions" to positionsPayload,
                "disagreements" to disagreementsPayload,
                "analysisNarrative" to session.analysisNarrative.take(30000),
                "claims" to claimsPayload,
                "uncertainties" to uncertaintiesPayload,
                "missingEvidence" to missingPayload,
                "acceptedPassageIds" to session.acceptedPassageIds.distinct().take(100),
                "rejectedPassageIds" to session.rejectedPassageIds.distinct().take(100),
                "hasSufficientEvidence" to session.hasSufficientEvidence,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            session.workGenreFilter?.trim()?.takeIf { it.isNotEmpty() }?.let {
                payload["workGenreFilter"] = it.take(40)
            }

            ref.set(payload).await()
            Result.success(resolvedId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // --- 5C. Previous Studies (Prompt 7 Part A — الباب 13) ---

    open fun observePreviousStudies(userId: String, projectId: String): Flow<List<PreviousStudyRecord>> {
        if (userId.isBlank() || projectId.isBlank()) {
            return flowOf(emptyList())
        }
        val path = "users/$userId/projects/$projectId/previous_studies"
        return safeSnapshotFlow(
            uid = userId,
            path = path,
            opType = OperationType.LIST,
            upstream = db.collection("users").document(userId)
                .collection("projects").document(projectId)
                .collection("previous_studies")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        PreviousStudyRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.updatedAt?.seconds ?: it.createdAt?.seconds ?: 0L }
                }
        )
    }

    open suspend fun savePreviousStudy(
        userId: String,
        projectId: String,
        record: PreviousStudyRecord
    ): Result<String> {
        val resolvedId = record.resolvedStudyId().ifBlank {
            db.collection("users").document(userId)
                .collection("projects").document(projectId)
                .collection("previous_studies").document().id
        }
        val path = "users/$userId/projects/$projectId/previous_studies/$resolvedId"
        return try {
            val uid = requireUserId(userId)
            val sanitized = PreviousStudiesEngine.sanitizeStudyRecord(record)
            val cleanTitle = sanitized.title.trim().take(300)
            require(cleanTitle.isNotEmpty()) { "يرجى إدخال عنوان الدراسة السابقة." }

            val ref = db.collection("users").document(uid)
                .collection("projects").document(projectId)
                .collection("previous_studies").document(resolvedId)

            val payload = mutableMapOf<String, Any>(
                "studyId" to resolvedId,
                "userId" to uid,
                "projectId" to projectId,
                "sourceId" to sanitized.sourceId.trim().take(128),
                "author" to sanitized.author.trim().take(200),
                "title" to cleanTitle,
                "institution" to sanitized.institution.trim().take(240),
                "year" to sanitized.year.trim().take(40),
                "researchTopic" to sanitized.researchTopic.trim().take(1000),
                "researchQuestion" to sanitized.researchQuestion.trim().take(2000),
                "sourcesUsed" to sanitized.sourcesUsed.map { it.trim().take(300) }.filter { it.isNotEmpty() }.take(80),
                "fullTextAvailable" to sanitized.fullTextAvailable,
                "analysisStatus" to sanitized.analysisStatus,
                "findingsAlignment" to sanitized.alignmentEnum().name,
                "identifiedGaps" to sanitized.identifiedGaps.map { it.trim().take(600) }.filter { it.isNotEmpty() }.take(30),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (sanitized.fullTextAvailable) {
                sanitized.methodology?.let { payload["methodology"] = it.take(4000) }
                sanitized.mainFindings?.let { findings ->
                    payload["mainFindings"] = findings.map { f ->
                        mutableMapOf<String, Any>(
                            "findingText" to f.findingText.take(1200),
                            "passageId" to f.passageId.take(128)
                        ).apply {
                            f.pageNumber?.let { put("pageNumber", it.coerceAtLeast(1L)) }
                        }
                    }
                }
            }
            sanitized.researcherNotes?.trim()?.takeIf { it.isNotEmpty() }?.let {
                payload["researcherNotes"] = it.take(8000)
            }

            ref.set(payload).await()
            Result.success(resolvedId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    open suspend fun updatePreviousStudy(
        userId: String,
        projectId: String,
        record: PreviousStudyRecord
    ): Result<Unit> {
        val resolvedId = record.resolvedStudyId()
        val path = "users/$userId/projects/$projectId/previous_studies/$resolvedId"
        return try {
            val uid = requireUserId(userId)
            require(resolvedId.isNotBlank()) { "معرف الدراسة السابقة مطلوب للتحديث." }
            val sanitized = PreviousStudiesEngine.sanitizeStudyRecord(record)
            val cleanTitle = sanitized.title.trim().take(300)
            require(cleanTitle.isNotEmpty()) { "يرجى إدخال عنوان الدراسة السابقة." }

            val updates = mutableMapOf<String, Any>(
                "sourceId" to sanitized.sourceId.trim().take(128),
                "author" to sanitized.author.trim().take(200),
                "title" to cleanTitle,
                "institution" to sanitized.institution.trim().take(240),
                "year" to sanitized.year.trim().take(40),
                "researchTopic" to sanitized.researchTopic.trim().take(1000),
                "researchQuestion" to sanitized.researchQuestion.trim().take(2000),
                "sourcesUsed" to sanitized.sourcesUsed.map { it.trim().take(300) }.filter { it.isNotEmpty() }.take(80),
                "fullTextAvailable" to sanitized.fullTextAvailable,
                "analysisStatus" to sanitized.analysisStatus,
                "findingsAlignment" to sanitized.alignmentEnum().name,
                "identifiedGaps" to sanitized.identifiedGaps.map { it.trim().take(600) }.filter { it.isNotEmpty() }.take(30),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!sanitized.fullTextAvailable) {
                updates["methodology"] = FieldValue.delete()
                updates["mainFindings"] = FieldValue.delete()
            } else {
                val meth = sanitized.methodology
                if (meth != null) updates["methodology"] = meth.take(4000)
                else updates["methodology"] = FieldValue.delete()

                val findings = sanitized.mainFindings
                if (findings != null) {
                    updates["mainFindings"] = findings.map { f ->
                        mutableMapOf<String, Any>(
                            "findingText" to f.findingText.take(1200),
                            "passageId" to f.passageId.take(128)
                        ).apply {
                            f.pageNumber?.let { put("pageNumber", it.coerceAtLeast(1L)) }
                        }
                    }
                } else {
                    updates["mainFindings"] = FieldValue.delete()
                }
            }
            val notes = sanitized.researcherNotes?.trim()?.takeIf { it.isNotEmpty() }
            if (notes != null) {
                updates["researcherNotes"] = notes.take(8000)
            } else {
                updates["researcherNotes"] = FieldValue.delete()
            }

            db.collection("users").document(uid)
                .collection("projects").document(projectId)
                .collection("previous_studies").document(resolvedId)
                .update(updates)
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    open suspend fun deletePreviousStudy(
        userId: String,
        projectId: String,
        studyId: String
    ): Result<Unit> {
        val path = "users/$userId/projects/$projectId/previous_studies/$studyId"
        return try {
            val uid = requireUserId(userId)
            require(studyId.isNotBlank())
            db.collection("users").document(uid)
                .collection("projects").document(projectId)
                .collection("previous_studies").document(studyId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- 5D. Comparative Research Orchestration (Prompt 7 Part B — الباب 16) ---

    open fun observeComparativeAnalyses(
        userId: String,
        projectId: String
    ): Flow<List<ComparativeAnalysisSession>> {
        if (userId.isBlank() || projectId.isBlank()) {
            return flowOf(emptyList())
        }
        val path = "users/$userId/projects/$projectId/comparative_analyses"
        return safeSnapshotFlow(
            uid = userId,
            path = path,
            opType = OperationType.LIST,
            upstream = db.collection("users").document(userId)
                .collection("projects").document(projectId)
                .collection("comparative_analyses")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ComparativeAnalysisSession::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.updatedAt?.seconds ?: it.createdAt?.seconds ?: 0L }
                }
        )
    }

    open suspend fun saveComparativeAnalysis(
        userId: String,
        projectId: String,
        session: ComparativeAnalysisSession
    ): Result<String> {
        val resolvedId = session.resolvedComparisonId().ifBlank {
            db.collection("users").document(userId)
                .collection("projects").document(projectId)
                .collection("comparative_analyses").document().id
        }
        val path = "users/$userId/projects/$projectId/comparative_analyses/$resolvedId"
        return try {
            val uid = requireUserId(userId)
            val cleanQuestion = session.comparativeQuestion.trim().take(2000)
            require(cleanQuestion.isNotEmpty()) { "يرجى إدخال المسألة المقارنة." }
            require(session.legalAnalysisId.isNotBlank() && session.islamicAnalysisId.isNotBlank()) {
                "يُشترط ربط المقارنة بمعرّف تحليل قانوني ومعرّف تحليل شرعي مستقلين."
            }

            val ref = db.collection("users").document(uid)
                .collection("projects").document(projectId)
                .collection("comparative_analyses").document(resolvedId)

            val mappingsPayload = session.terminologyMappings.take(20).map { m ->
                mapOf(
                    "legalTerm" to m.legalTerm.trim().take(200),
                    "islamicTerm" to m.islamicTerm.trim().take(200),
                    "scopeDifference" to m.scopeDifference.trim().take(1000),
                    "projectionWarning" to m.projectionWarning.trim().take(600)
                )
            }

            fun mapPoints(points: List<com.example.domain.model.ComparativePoint>): List<Map<String, Any>> =
                points.take(20).map { pt ->
                    mutableMapOf<String, Any>(
                        "title" to pt.title.trim().take(300),
                        "legalPositionSummary" to pt.legalPositionSummary.trim().take(1200),
                        "islamicPositionSummary" to pt.islamicPositionSummary.trim().take(1200),
                        "legalPassageIds" to pt.legalPassageIds.distinct().take(20).map { it.take(128) },
                        "islamicPassageIds" to pt.islamicPassageIds.distinct().take(20).map { it.take(128) }
                    ).apply {
                        pt.divergenceCause?.trim()?.takeIf { it.isNotEmpty() }?.let {
                            put("divergenceCause", it.take(800))
                        }
                    }
                }

            val payload = mutableMapOf<String, Any>(
                "comparisonId" to resolvedId,
                "userId" to uid,
                "projectId" to projectId,
                "comparativeQuestion" to cleanQuestion,
                "legalSubQuestion" to session.legalSubQuestion.trim().take(2000),
                "islamicSubQuestion" to session.islamicSubQuestion.trim().take(2000),
                "legalAnalysisId" to session.legalAnalysisId.trim().take(128),
                "islamicAnalysisId" to session.islamicAnalysisId.trim().take(128),
                "legalSourceSummary" to session.legalSourceSummary.trim().take(1000),
                "islamicSourceSummary" to session.islamicSourceSummary.trim().take(1000),
                "terminologyMappings" to mappingsPayload,
                "pointsOfAgreement" to mapPoints(session.pointsOfAgreement),
                "pointsOfDifference" to mapPoints(session.pointsOfDifference),
                "comparativeSynthesis" to session.comparativeSynthesis.trim().take(20000),
                "methodologicalWarnings" to session.methodologicalWarnings.take(25).map { it.trim().take(600) }.filter { it.isNotEmpty() },
                "hasSufficientEvidence" to session.hasSufficientEvidence,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            session.researcherConclusion?.trim()?.takeIf { it.isNotEmpty() }?.let {
                payload["researcherConclusion"] = it.take(8000)
            }

            ref.set(payload).await()
            Result.success(resolvedId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    open suspend fun updateComparativeConclusion(
        userId: String,
        projectId: String,
        comparisonId: String,
        conclusion: String
    ): Result<Unit> {
        val path = "users/$userId/projects/$projectId/comparative_analyses/$comparisonId"
        return try {
            val uid = requireUserId(userId)
            require(comparisonId.isNotBlank())
            val updates = mutableMapOf<String, Any>(
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val cleanConclusion = conclusion.trim().take(8000)
            updates["researcherConclusion"] = if (cleanConclusion.isNotEmpty()) {
                cleanConclusion
            } else {
                FieldValue.delete()
            }
            db.collection("users").document(uid)
                .collection("projects").document(projectId)
                .collection("comparative_analyses").document(comparisonId)
                .update(updates)
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    open suspend fun deleteComparativeAnalysis(
        userId: String,
        projectId: String,
        comparisonId: String
    ): Result<Unit> {
        val path = "users/$userId/projects/$projectId/comparative_analyses/$comparisonId"
        return try {
            val uid = requireUserId(userId)
            require(comparisonId.isNotBlank())
            db.collection("users").document(uid)
                .collection("projects").document(projectId)
                .collection("comparative_analyses").document(comparisonId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- 6. Supervisor Notes ---

    open fun observeSupervisorNotes(userId: String, projectId: String): Flow<List<SupervisorNote>> {
        val path = "users/$userId/projects/$projectId/supervisor_notes"
        return safeSnapshotFlow(
            uid = userId,
            path = path,
            opType = OperationType.LIST,
            upstream = db.collection("users").document(userId)
                .collection("projects").document(projectId)
                .collection("supervisor_notes")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        SupervisorNote::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
        )
    }

    open suspend fun addSupervisorNote(
        userId: String,
        projectId: String,
        targetSectionTitle: String,
        noteText: String,
        noteType: SupervisorNoteType
    ): Result<String> {
        var path = "users/$userId/projects/$projectId/supervisor_notes"
        return try {
            val uid = requireUserId(userId)
            val cleanText = noteText.trim()
            require(cleanText.isNotEmpty() && cleanText.length <= 4000) {
                "يرجى إدخال نص ملاحظة المشرف."
            }
            val ref = db.collection("users").document(uid)
                .collection("projects").document(projectId)
                .collection("supervisor_notes").document()
            path = ref.path
            val payload = mapOf(
                "userId" to uid,
                "projectId" to projectId,
                "targetSectionTitle" to targetSectionTitle.trim().take(240),
                "noteText" to cleanText,
                "noteType" to noteType.name,
                "status" to SupervisorNoteStatus.NEW.name,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    open suspend fun updateSupervisorNoteStatus(
        userId: String,
        projectId: String,
        noteId: String,
        status: SupervisorNoteStatus,
        resolutionReason: String? = null
    ): Result<Unit> {
        val path = "users/$userId/projects/$projectId/supervisor_notes/$noteId"
        return try {
            val uid = requireUserId(userId)
            val payload = mapOf(
                "status" to status.name,
                "resolutionReason" to (resolutionReason?.trim()?.take(1000) ?: ""),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("users").document(uid)
                .collection("projects").document(projectId)
                .collection("supervisor_notes").document(noteId)
                .update(payload)
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- 7. University Guide Rules ---

    open fun observeGuideRules(userId: String, projectId: String): Flow<List<UniversityGuideRule>> {
        val path = "users/$userId/projects/$projectId/university_guides"
        return safeSnapshotFlow(
            uid = userId,
            path = path,
            opType = OperationType.LIST,
            upstream = db.collection("users").document(userId)
                .collection("projects").document(projectId)
                .collection("university_guides")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        UniversityGuideRule::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
        )
    }

    open suspend fun addGuideRule(
        userId: String,
        projectId: String,
        rule: UniversityGuideRule
    ): Result<String> {
        var path = "users/$userId/projects/$projectId/university_guides"
        return try {
            val uid = requireUserId(userId)
            val cleanText = rule.ruleText.trim()
            require(cleanText.isNotEmpty() && cleanText.length <= 2000) {
                "يرجى إدخال نص القاعدة المستخرجة من الدليل."
            }
            val ref = db.collection("users").document(uid)
                .collection("projects").document(projectId)
                .collection("university_guides").document()
            path = ref.path
            val payload = mapOf(
                "userId" to uid,
                "projectId" to projectId,
                "guideName" to rule.guideName.trim().take(200).ifEmpty { "دليل الجامعة" },
                "issuingBody" to rule.issuingBody.trim().take(200),
                "pageNumber" to rule.pageNumber.trim().take(40),
                "ruleCategory" to rule.categoryEnum().name,
                "ruleText" to cleanText,
                "sourceExcerpt" to rule.sourceExcerpt?.trim()?.takeIf { it.isNotEmpty() }?.take(2000),
                "clarityLevel" to rule.clarityEnum().name,
                "confirmedByResearcher" to rule.confirmedByResearcher,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>
            ref.set(payload).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    open suspend fun toggleGuideRuleConfirmed(
        userId: String,
        projectId: String,
        ruleId: String,
        confirmed: Boolean
    ): Result<Unit> {
        val path = "users/$userId/projects/$projectId/university_guides/$ruleId"
        return try {
            val uid = requireUserId(userId)
            db.collection("users").document(uid)
                .collection("projects").document(projectId)
                .collection("university_guides").document(ruleId)
                .update(
                    mapOf(
                        "confirmedByResearcher" to confirmed,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- 7B. Uploaded University Guides & Nested Extracted Rules ---

    open fun observeUniversityGuides(
        userId: String,
        projectId: String
    ): Flow<List<UniversityGuideDocument>> {
        val path = "users/$userId/projects/$projectId/university_guides"
        return safeSnapshotFlow(
            uid = userId,
            path = path,
            opType = OperationType.LIST,
            upstream = db.collection("users").document(userId)
                .collection("projects").document(projectId)
                .collection("university_guides")
                .snapshots()
                .map { snapshot ->
                    snapshot.documents
                        .filter { it.contains("guideId") }
                        .mapNotNull { doc ->
                            doc.toObject(
                                UniversityGuideDocument::class.java,
                                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                            )
                        }
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
        )
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    open fun observeExtractedGuideRules(
        userId: String,
        projectId: String
    ): Flow<List<ExtractedGuideRule>> {
        if (userId.isBlank() || projectId.isBlank()) {
            return flowOf(emptyList())
        }
        return observeUniversityGuides(userId, projectId)
            .flatMapLatest { guides ->
                val guideIds = guides.map { it.resolvedGuideId() }.filter { it.isNotBlank() }.distinct()
                if (guideIds.isEmpty()) {
                    flowOf(emptyList())
                } else {
                    combine(
                        guideIds.map { gid -> observeRulesForGuide(userId, projectId, gid) }
                    ) { lists ->
                        lists.flatMap { it }.sortedWith(
                            compareBy<ExtractedGuideRule> { it.guideTitle }
                                .thenBy { it.sourcePage }
                                .thenBy { it.createdAt?.seconds ?: 0L }
                        )
                    }
                }
            }
    }

    open fun observeRulesForGuide(
        userId: String,
        projectId: String,
        guideId: String
    ): Flow<List<ExtractedGuideRule>> {
        val path = "users/$userId/projects/$projectId/university_guides/$guideId/rules"
        return safeSnapshotFlow(
            uid = userId,
            path = path,
            opType = OperationType.LIST,
            upstream = db.collection("users").document(userId)
                .collection("projects").document(projectId)
                .collection("university_guides").document(guideId)
                .collection("rules")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ExtractedGuideRule::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(compareBy<ExtractedGuideRule> { it.sourcePage }.thenBy { it.createdAt?.seconds ?: 0L })
                }
        )
    }

    open suspend fun createGuideDocument(
        userId: String,
        projectId: String,
        guide: UniversityGuideDocument
    ): Result<String> {
        val resolvedGuideId = guide.resolvedGuideId()
        val path = "users/$userId/projects/$projectId/university_guides/$resolvedGuideId"
        return try {
            val uid = requireUserId(userId)
            require(resolvedGuideId.isNotBlank())
            val cleanTitle = guide.title.trim().take(240)
            require(cleanTitle.isNotEmpty()) { "يرجى إدخال عنوان الدليل الجامعي." }

            val ref = db.collection("users").document(uid)
                .collection("projects").document(projectId)
                .collection("university_guides").document(resolvedGuideId)

            val payload = mapOf(
                "userId" to uid,
                "projectId" to projectId,
                "guideId" to resolvedGuideId,
                "title" to cleanTitle,
                "issuingInstitution" to guide.issuingInstitution.trim().take(200),
                "guideScope" to guide.scopeEnum().name,
                "versionOrDate" to guide.versionOrDate?.trim()?.takeIf { it.isNotEmpty() }?.take(100),
                "mimeType" to guide.mimeType.trim().take(150).ifEmpty { "application/octet-stream" },
                "originalFileName" to guide.originalFileName.trim().take(260).ifEmpty { "guide" },
                "pageCount" to guide.pageCount.coerceIn(0L, 5000L),
                "localFilePath" to guide.localFilePath.trim().take(500),
                "extractionStatus" to guide.statusEnum().name,
                "statusMessage" to guide.statusMessage?.trim()?.takeIf { it.isNotEmpty() }?.take(1000),
                "extractedText" to guide.extractedText?.takeIf { it.isNotBlank() }?.take(250_000),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>

            ref.set(payload).await()
            Result.success(resolvedGuideId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    open suspend fun updateGuideDocument(
        userId: String,
        projectId: String,
        guideId: String,
        extractionStatus: GuideExtractionStatus,
        pageCount: Long? = null,
        extractedText: String? = null,
        statusMessage: String? = null
    ): Result<Unit> {
        val path = "users/$userId/projects/$projectId/university_guides/$guideId"
        return try {
            val uid = requireUserId(userId)
            val updates = mutableMapOf<String, Any>(
                "extractionStatus" to extractionStatus.name,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (pageCount != null) {
                updates["pageCount"] = pageCount.coerceIn(0L, 5000L)
            }
            if (!extractedText.isNullOrBlank()) {
                updates["extractedText"] = extractedText.take(250_000)
            }
            if (!statusMessage.isNullOrBlank()) {
                updates["statusMessage"] = statusMessage.trim().take(1000)
            }

            db.collection("users").document(uid)
                .collection("projects").document(projectId)
                .collection("university_guides").document(guideId)
                .update(updates)
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    open suspend fun saveExtractedGuideRules(
        userId: String,
        projectId: String,
        guide: UniversityGuideDocument,
        candidates: List<com.example.data.ai.ExtractedRuleCandidate>
    ): Result<Int> {
        val guideId = guide.resolvedGuideId()
        val path = "users/$userId/projects/$projectId/university_guides/$guideId/rules"
        if (candidates.isEmpty()) return Result.success(0)
        return try {
            val uid = requireUserId(userId)
            val rulesCol = db.collection("users").document(uid)
                .collection("projects").document(projectId)
                .collection("university_guides").document(guideId)
                .collection("rules")

            val chunks = candidates.chunked(DELETE_BATCH_LIMIT)
            var savedCount = 0
            for (chunk in chunks) {
                val batch = db.batch()
                for (candidate in chunk) {
                    val cleanText = candidate.ruleText.trim().take(2000)
                    if (cleanText.isEmpty()) continue
                    val ref = rulesCol.document()
                    val payload = mapOf(
                        "userId" to uid,
                        "projectId" to projectId,
                        "guideId" to guideId,
                        "guideTitle" to guide.title.trim().take(240).ifEmpty { "دليل الجامعة" },
                        "issuingInstitution" to guide.issuingInstitution.trim().take(200),
                        "versionOrDate" to guide.versionOrDate?.trim()?.takeIf { it.isNotEmpty() }?.take(100),
                        "ruleText" to cleanText,
                        "category" to candidate.category.name,
                        "sourcePage" to candidate.sourcePage.toLong().coerceIn(0L, 5000L),
                        "sourceExcerpt" to candidate.sourceExcerpt.trim().take(4000),
                        "confidence" to candidate.confidence.name,
                        "researcherApproval" to RuleApprovalStatus.PENDING.name,
                        "manualEntry" to false,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    ).filterValues { it != null } as Map<String, Any>
                    batch.set(ref, payload)
                    savedCount++
                }
                batch.commit().await()
            }
            Result.success(savedCount)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    open suspend fun addManualExtractedRule(
        userId: String,
        projectId: String,
        guide: UniversityGuideDocument,
        ruleText: String,
        category: ExtractedRuleCategory,
        sourcePage: Int,
        sourceExcerpt: String,
        approvedImmediately: Boolean = true
    ): Result<String> {
        val guideId = guide.resolvedGuideId()
        var path = "users/$userId/projects/$projectId/university_guides/$guideId/rules"
        return try {
            val uid = requireUserId(userId)
            val cleanText = ruleText.trim().take(2000)
            require(cleanText.isNotEmpty()) { "يرجى إدخال نص القاعدة." }

            val ref = db.collection("users").document(uid)
                .collection("projects").document(projectId)
                .collection("university_guides").document(guideId)
                .collection("rules").document()
            path = ref.path

            val approval = if (approvedImmediately) RuleApprovalStatus.APPROVED else RuleApprovalStatus.PENDING
            val payload = mapOf(
                "userId" to uid,
                "projectId" to projectId,
                "guideId" to guideId,
                "guideTitle" to guide.title.trim().take(240).ifEmpty { "دليل الجامعة" },
                "issuingInstitution" to guide.issuingInstitution.trim().take(200),
                "versionOrDate" to guide.versionOrDate?.trim()?.takeIf { it.isNotEmpty() }?.take(100),
                "ruleText" to cleanText,
                "category" to category.name,
                "sourcePage" to sourcePage.toLong().coerceIn(0L, 5000L),
                "sourceExcerpt" to sourceExcerpt.trim().take(4000).ifEmpty { "إضافة يدوية من الباحث" },
                "confidence" to RuleConfidence.HIGH.name,
                "researcherApproval" to approval.name,
                "manualEntry" to true,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>

            ref.set(payload).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    open suspend fun updateGuideRuleApproval(
        userId: String,
        projectId: String,
        guideId: String,
        ruleId: String,
        approval: RuleApprovalStatus
    ): Result<Unit> {
        val path = "users/$userId/projects/$projectId/university_guides/$guideId/rules/$ruleId"
        return try {
            val uid = requireUserId(userId)
            db.collection("users").document(uid)
                .collection("projects").document(projectId)
                .collection("university_guides").document(guideId)
                .collection("rules").document(ruleId)
                .update(
                    mapOf(
                        "researcherApproval" to approval.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    open suspend fun editGuideRule(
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
        val path = "users/$userId/projects/$projectId/university_guides/$guideId/rules/$ruleId"
        return try {
            val uid = requireUserId(userId)
            val cleanText = ruleText.trim().take(2000)
            require(cleanText.isNotEmpty()) { "نص القاعدة لا يمكن أن يكون فارغاً." }

            db.collection("users").document(uid)
                .collection("projects").document(projectId)
                .collection("university_guides").document(guideId)
                .collection("rules").document(ruleId)
                .update(
                    mapOf(
                        "ruleText" to cleanText,
                        "category" to category.name,
                        "sourcePage" to sourcePage.toLong().coerceIn(0L, 5000L),
                        "sourceExcerpt" to sourceExcerpt.trim().take(4000),
                        "researcherApproval" to approval.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    open suspend fun deleteGuideDocument(
        userId: String,
        projectId: String,
        guideId: String
    ): Result<Unit> {
        val path = "users/$userId/projects/$projectId/university_guides/$guideId"
        return try {
            val uid = requireUserId(userId)
            val guideRef = db.collection("users").document(uid)
                .collection("projects").document(projectId)
                .collection("university_guides").document(guideId)
            deleteCollectionInBatches(guideRef.collection("rules"))
            guideRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- 8. AI Intervention Logs ---

    open fun observeAiLogs(userId: String, projectId: String): Flow<List<AiInterventionLog>> {
        val path = "users/$userId/projects/$projectId/ai_logs"
        return safeSnapshotFlow(
            uid = userId,
            path = path,
            opType = OperationType.LIST,
            upstream = db.collection("users").document(userId)
                .collection("projects").document(projectId)
                .collection("ai_logs")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        AiInterventionLog::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
        )
    }

    open suspend fun logAiIntervention(
        userId: String,
        projectId: String,
        sectionId: String?,
        mode: AiAssistanceMode,
        taskLabel: String,
        originalText: String,
        suggestedText: String,
        rationale: String?,
        decision: AiDecision
    ): Result<String> = logDetailedAiIntervention(
        userId = userId,
        projectId = projectId,
        targetSectionId = sectionId,
        mode = mode,
        interventionType = inferInterventionType(mode, taskLabel),
        taskLabel = taskLabel,
        researcherInstruction = taskLabel,
        originalText = originalText,
        aiSuggestion = suggestedText,
        researcherEdit = null,
        acceptedText = if (decision == AiDecision.ACCEPTED) suggestedText else null,
        rationale = rationale,
        decision = decision,
        modelName = "gemini-3.8-flash",
        logged = true
    )

    open suspend fun logDetailedAiIntervention(
        userId: String,
        projectId: String,
        targetSectionId: String?,
        mode: AiAssistanceMode,
        interventionType: AiInterventionType,
        taskLabel: String,
        researcherInstruction: String,
        originalText: String,
        aiSuggestion: String,
        researcherEdit: String? = null,
        acceptedText: String? = null,
        rationale: String? = null,
        decision: AiDecision = AiDecision.PENDING,
        modelName: String = "gemini-3.8-flash",
        logged: Boolean = true
    ): Result<String> {
        var path = "users/$userId/projects/$projectId/ai_logs"
        return try {
            val uid = requireUserId(userId)
            val ref = db.collection("users").document(uid)
                .collection("projects").document(projectId)
                .collection("ai_logs").document()
            path = ref.path
            val cleanSection = targetSectionId?.trim()?.takeIf { it.isNotEmpty() }?.take(128)
            val cleanOrig = originalText.take(50000)
            val cleanSuggested = aiSuggestion.take(50000)
            val cleanInstruction = researcherInstruction.trim().take(2000).ifEmpty { taskLabel.trim().take(200) }
            val cleanEdit = researcherEdit?.trim()?.takeIf { it.isNotEmpty() }?.take(50000)
            val cleanAccepted = acceptedText?.trim()?.takeIf { it.isNotEmpty() }?.take(50000)
            val payload = mapOf(
                "interventionId" to ref.id,
                "userId" to uid,
                "projectId" to projectId,
                "sectionId" to cleanSection,
                "targetSectionId" to cleanSection,
                "assistanceMode" to mode.name,
                "interventionType" to interventionType.name,
                "taskLabel" to taskLabel.trim().take(200).ifEmpty { "مساعدة ذكية" },
                "researcherInstruction" to cleanInstruction.ifEmpty { "مساعدة ذكية" },
                "originalText" to cleanOrig,
                "suggestedText" to cleanSuggested,
                "aiSuggestion" to cleanSuggested,
                "researcherEdit" to cleanEdit,
                "acceptedText" to cleanAccepted,
                "rationale" to rationale?.trim()?.takeIf { it.isNotEmpty() }?.take(4000),
                "decision" to decision.name,
                "modelName" to modelName.trim().take(120).ifEmpty { "gemini-3.8-flash" },
                "logged" to logged,
                "timestamp" to FieldValue.serverTimestamp(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>
            ref.set(payload).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    open suspend fun updateAiDecision(
        userId: String,
        projectId: String,
        logId: String,
        decision: AiDecision
    ): Result<Unit> = updateDetailedAiDecision(
        userId = userId,
        projectId = projectId,
        logId = logId,
        decision = decision,
        researcherEdit = null,
        acceptedText = null
    )

    open suspend fun updateDetailedAiDecision(
        userId: String,
        projectId: String,
        logId: String,
        decision: AiDecision,
        researcherEdit: String? = null,
        acceptedText: String? = null
    ): Result<Unit> {
        val path = "users/$userId/projects/$projectId/ai_logs/$logId"
        return try {
            val uid = requireUserId(userId)
            val updates = mutableMapOf<String, Any>(
                "decision" to decision.name,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            researcherEdit?.trim()?.takeIf { it.isNotEmpty() }?.take(50000)?.let {
                updates["researcherEdit"] = it
            }
            acceptedText?.trim()?.takeIf { it.isNotEmpty() }?.take(50000)?.let {
                updates["acceptedText"] = it
            }
            db.collection("users").document(uid)
                .collection("projects").document(projectId)
                .collection("ai_logs").document(logId)
                .update(updates)
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    private fun inferInterventionType(mode: AiAssistanceMode, taskLabel: String): AiInterventionType {
        val lower = taskLabel.lowercase()
        return when {
            "إشكالية" in taskLabel -> AiInterventionType.RESEARCH_QUESTION_REVIEW
            "أسلوب" in taskLabel || "style" in lower -> AiInterventionType.STYLE_REVIEW
            "لغو" in taskLabel -> AiInterventionType.LANGUAGE_REVIEW
            "منهج" in taskLabel -> AiInterventionType.METHODOLOGY_REVIEW
            "اصطلاح" in taskLabel || "مصطلح" in taskLabel -> AiInterventionType.TERMINOLOGY_REVIEW
            "هيكل" in taskLabel -> AiInterventionType.STRUCTURE_REVIEW
            "دليل" in taskLabel -> AiInterventionType.GUIDE_COMPLIANCE
            "قانون" in taskLabel -> AiInterventionType.LEGAL_ANALYSIS
            "شرع" in taskLabel || "فقه" in taskLabel -> AiInterventionType.ISLAMIC_ANALYSIS
            "مقارن" in taskLabel -> AiInterventionType.COMPARATIVE_ANALYSIS
            "دراسات سابقة" in taskLabel || "فجوة" in taskLabel -> AiInterventionType.PREVIOUS_STUDIES_ANALYSIS
            mode == AiAssistanceMode.EDITORIAL_ASSIST -> AiInterventionType.LANGUAGE_REVIEW
            mode == AiAssistanceMode.ANALYTICAL_ASSIST -> AiInterventionType.SCIENCE_REVIEW
            else -> AiInterventionType.RESEARCH_QUESTION_REVIEW
        }
    }

    // --- 9. Academic Language & Style Review (Prompt 8a - Part A) ---

    open fun observeReviewSuggestions(
        userId: String,
        projectId: String
    ): Flow<List<ReviewSuggestion>> {
        val path = "users/$userId/projects/$projectId/review_suggestions"
        return safeSnapshotFlow(
            uid = userId,
            path = path,
            opType = OperationType.LIST,
            upstream = db.collection("users").document(userId)
                .collection("projects").document(projectId)
                .collection("review_suggestions")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ReviewSuggestion::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
        )
    }

    open fun observeReviewSessions(
        userId: String,
        projectId: String
    ): Flow<List<ReviewSession>> {
        val path = "users/$userId/projects/$projectId/review_sessions"
        return safeSnapshotFlow(
            uid = userId,
            path = path,
            opType = OperationType.LIST,
            upstream = db.collection("users").document(userId)
                .collection("projects").document(projectId)
                .collection("review_sessions")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ReviewSession::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.startedAt?.seconds ?: 0L }
                }
        )
    }

    open suspend fun saveLanguageReviewSessionAndSuggestions(
        userId: String,
        projectId: String,
        scope: ReviewScope,
        targetRef: ReviewTargetRef,
        suggestions: List<ReviewSuggestion>,
        aiInvoked: Boolean,
        markCompletedOnCreate: Boolean = false
    ): Result<String> = saveAcademicReviewSessionAndSuggestions(
        userId = userId,
        projectId = projectId,
        dimension = ReviewDimension.LANGUAGE,
        scope = scope,
        targetRef = targetRef,
        suggestions = suggestions,
        aiInvoked = aiInvoked,
        markCompletedOnCreate = markCompletedOnCreate
    )

    open suspend fun saveAcademicReviewSessionAndSuggestions(
        userId: String,
        projectId: String,
        dimension: ReviewDimension,
        scope: ReviewScope,
        targetRef: ReviewTargetRef,
        suggestions: List<ReviewSuggestion>,
        aiInvoked: Boolean,
        markCompletedOnCreate: Boolean = false
    ): Result<String> {
        val sessionRef = db.collection("users").document(userId)
            .collection("projects").document(projectId)
            .collection("review_sessions").document()
        val sessionId = sessionRef.id
        val path = sessionRef.path

        return try {
            val uid = requireUserId(userId)
            val validRefMap = mapOf(
                "sectionId" to targetRef.sectionId.take(128),
                "paragraphIndex" to targetRef.paragraphIndex.coerceIn(0L, 10000L),
                "startOffset" to targetRef.startOffset.coerceIn(0L, 500000L),
                "endOffset" to targetRef.endOffset.coerceIn(targetRef.startOffset.coerceIn(0L, 500000L), 500000L)
            )
            val sessionPayload = mutableMapOf<String, Any>(
                "sessionId" to sessionId,
                "userId" to uid,
                "projectId" to projectId,
                "dimension" to dimension.name,
                "scope" to scope.name,
                "targetRef" to validRefMap,
                "language" to LanguageStyleReviewEngine.LANGUAGE_AR,
                "suggestionsGenerated" to suggestions.size.toLong().coerceIn(0L, 5000L),
                "suggestionsAccepted" to 0L,
                "suggestionsRejected" to 0L,
                "startedAt" to FieldValue.serverTimestamp(),
                "aiInvoked" to aiInvoked
            )
            if (markCompletedOnCreate) {
                sessionPayload["completedAt"] = FieldValue.serverTimestamp()
            }

            val suggestionsCol = db.collection("users").document(uid)
                .collection("projects").document(projectId)
                .collection("review_suggestions")

            val firstBatch = db.batch()
            firstBatch.set(sessionRef, sessionPayload)
            val firstBatchCount = (DELETE_BATCH_LIMIT - 1).coerceAtLeast(1)
            val head = suggestions.take(firstBatchCount)
            val tail = suggestions.drop(firstBatchCount)

            fun buildSuggestionPayload(
                sugId: String,
                sug: ReviewSuggestion
            ): Map<String, Any> {
                val cleanOrig = sug.originalText.take(20000)
                val cleanProp = sug.proposedText.take(20000)
                val cleanExp = LanguageStyleReviewEngine.normalizeSingleSentenceArabic(sug.explanation).take(1000)
                val resolvedIssue = sug.academicIssueTypeEnum()?.name ?: sug.issueTypeEnum().name
                val sRef = mapOf(
                    "sectionId" to sug.targetRef.sectionId.take(128),
                    "paragraphIndex" to sug.targetRef.paragraphIndex.coerceIn(0L, 10000L),
                    "startOffset" to sug.targetRef.startOffset.coerceIn(0L, 500000L),
                    "endOffset" to sug.targetRef.endOffset.coerceIn(
                        sug.targetRef.startOffset.coerceIn(0L, 500000L),
                        500000L
                    )
                )
                return mapOf(
                    "suggestionId" to sugId,
                    "userId" to uid,
                    "projectId" to projectId,
                    "sessionId" to sessionId,
                    "dimension" to sug.dimensionEnum().name,
                    "scope" to sug.scopeEnum().name,
                    "targetRef" to sRef,
                    "passageId" to sug.passageId.ifBlank {
                        LanguageStyleReviewEngine.buildPassageId(
                            sug.targetRef.sectionId,
                            sug.targetRef.paragraphIndex.toInt(),
                            sug.targetRef.startOffset.toInt(),
                            sug.targetRef.endOffset.toInt()
                        )
                    }.take(160),
                    "originalText" to cleanOrig,
                    "proposedText" to cleanProp,
                    "issueType" to resolvedIssue,
                    "explanation" to cleanExp,
                    "severity" to sug.severityEnum().name,
                    "status" to SuggestionStatus.PENDING.name,
                    "linkedFootnoteId" to sug.linkedFootnoteId?.trim()?.takeIf { it.isNotEmpty() }?.take(128),
                    "linkedPassageId" to sug.linkedPassageId?.trim()?.takeIf { it.isNotEmpty() }?.take(160),
                    "linkedGuideRuleId" to sug.linkedGuideRuleId?.trim()?.takeIf { it.isNotEmpty() }?.take(128),
                    "targetOutlineNodeId" to sug.targetOutlineNodeId?.trim()?.takeIf { it.isNotEmpty() }?.take(128),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null } as Map<String, Any>
            }

            for (sug in head) {
                val sugId = sug.resolvedSuggestionId().ifBlank { suggestionsCol.document().id }
                firstBatch.set(suggestionsCol.document(sugId), buildSuggestionPayload(sugId, sug))
            }
            firstBatch.commit().await()

            for (chunk in tail.chunked(DELETE_BATCH_LIMIT)) {
                val chunkBatch = db.batch()
                for (sug in chunk) {
                    val sugId = sug.resolvedSuggestionId().ifBlank { suggestionsCol.document().id }
                    chunkBatch.set(suggestionsCol.document(sugId), buildSuggestionPayload(sugId, sug))
                }
                chunkBatch.commit().await()
            }

            Result.success(sessionId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    open suspend fun updateReviewSuggestionDecision(
        userId: String,
        projectId: String,
        suggestionId: String,
        status: SuggestionStatus,
        researcherEditedText: String? = null
    ): Result<Unit> {
        val path = "users/$userId/projects/$projectId/review_suggestions/$suggestionId"
        return try {
            val uid = requireUserId(userId)
            val updates = mutableMapOf<String, Any>(
                "status" to status.name,
                "reviewedAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (status == SuggestionStatus.EDITED) {
                val cleanEdit = researcherEditedText?.trim()?.take(20000).orEmpty()
                require(cleanEdit.isNotEmpty()) { "يرجى إدخال الصياغة المعدّلة من الباحث." }
                updates["researcherEditedText"] = cleanEdit
            }
            val sugRef = db.collection("users").document(uid)
                .collection("projects").document(projectId)
                .collection("review_suggestions").document(suggestionId)
            if (status == SuggestionStatus.ACCEPTED) {
                val snap = sugRef.get().await()
                val targetSectionId = (snap.get("targetRef") as? Map<*, *>)?.get("sectionId") as? String
                val knownRevId = targetSectionId?.let { lastRevisionIdBySection[it] }
                if (!knownRevId.isNullOrBlank()) {
                    updates["appliedRevisionId"] = knownRevId
                } else {
                    // Record decision log atomically so ACCEPTED never violates audit integrity rule
                    val logRef = db.collection("users").document(uid)
                        .collection("projects").document(projectId)
                        .collection("ai_logs").document()
                    updates["appliedDecisionLogId"] = logRef.id
                    val batch = db.batch()
                    batch.set(
                        logRef,
                        mapOf(
                            "interventionId" to logRef.id,
                            "userId" to uid,
                            "projectId" to projectId,
                            "sectionId" to targetSectionId?.takeIf { it.isNotBlank() }?.take(128),
                            "targetSectionId" to targetSectionId?.takeIf { it.isNotBlank() }?.take(128),
                            "assistanceMode" to AiAssistanceMode.EDITORIAL_ASSIST.name,
                            "interventionType" to AiInterventionType.LANGUAGE_REVIEW.name,
                            "taskLabel" to "اعتماد مقترح المراجعة الأكاديمية",
                            "researcherInstruction" to "اعتماد مقترح المراجعة الأكاديمية",
                            "originalText" to (snap.getString("originalText") ?: suggestionId).take(50000),
                            "suggestedText" to (snap.getString("proposedText") ?: suggestionId).take(50000),
                            "aiSuggestion" to (snap.getString("proposedText") ?: suggestionId).take(50000),
                            "acceptedText" to (snap.getString("proposedText") ?: suggestionId).take(50000),
                            "rationale" to snap.getString("explanation")?.take(4000),
                            "decision" to AiDecision.ACCEPTED.name,
                            "modelName" to "gemini-3.8-flash",
                            "logged" to true,
                            "timestamp" to FieldValue.serverTimestamp(),
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        ).filterValues { it != null } as Map<String, Any>
                    )
                    batch.update(sugRef, updates)
                    batch.commit().await()
                    return Result.success(Unit)
                }
            }
            sugRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    open suspend fun acceptAdvisorySuggestionWithDecisionLog(
        userId: String,
        projectId: String,
        suggestion: ReviewSuggestion,
        editedText: String? = null
    ): Result<String> {
        val suggestionId = suggestion.resolvedSuggestionId()
        val path = "users/$userId/projects/$projectId/review_suggestions/$suggestionId"
        return try {
            val uid = requireUserId(userId)
            val cleanEdited = editedText?.trim()?.takeIf { it.isNotEmpty() }?.take(20000)
            val isEdited = cleanEdited != null && cleanEdited != suggestion.proposedText
            val newStatus = if (isEdited) SuggestionStatus.EDITED else SuggestionStatus.ACCEPTED
            val aiDecision = if (isEdited) AiDecision.EDITED_ACCEPTED else AiDecision.ACCEPTED

            val projectRef = db.collection("users").document(uid)
                .collection("projects").document(projectId)
            val logRef = projectRef.collection("ai_logs").document()
            val sugRef = projectRef.collection("review_suggestions").document(suggestionId)
            val targetSecId = suggestion.targetRef.sectionId.takeIf { it.isNotBlank() }?.take(128)
            val intType = when (suggestion.dimensionEnum()) {
                ReviewDimension.LANGUAGE -> AiInterventionType.LANGUAGE_REVIEW
                ReviewDimension.STYLE -> AiInterventionType.STYLE_REVIEW
                ReviewDimension.METHODOLOGY -> AiInterventionType.METHODOLOGY_REVIEW
                ReviewDimension.SCIENCE -> AiInterventionType.SCIENCE_REVIEW
                ReviewDimension.TERMINOLOGY -> AiInterventionType.TERMINOLOGY_REVIEW
                ReviewDimension.STRUCTURE -> AiInterventionType.STRUCTURE_REVIEW
                ReviewDimension.GUIDE_COMPLIANCE -> AiInterventionType.GUIDE_COMPLIANCE
            }

            val logPayload = mapOf(
                "interventionId" to logRef.id,
                "userId" to uid,
                "projectId" to projectId,
                "sectionId" to targetSecId,
                "targetSectionId" to targetSecId,
                "assistanceMode" to AiAssistanceMode.ANALYTICAL_ASSIST.name,
                "interventionType" to intType.name,
                "taskLabel" to "اعتماد توصية ${suggestion.dimensionEnum().labelAr} (${suggestion.resolvedIssueLabelAr()})".take(200),
                "researcherInstruction" to suggestion.resolvedIssueLabelAr().take(200),
                "originalText" to suggestion.originalText.take(50000),
                "suggestedText" to (cleanEdited ?: suggestion.proposedText).take(50000),
                "aiSuggestion" to suggestion.proposedText.take(50000),
                "researcherEdit" to if (isEdited) cleanEdited else null,
                "acceptedText" to (cleanEdited ?: suggestion.proposedText).take(50000),
                "rationale" to suggestion.explanation.take(4000),
                "decision" to aiDecision.name,
                "modelName" to "gemini-3.8-flash",
                "logged" to true,
                "timestamp" to FieldValue.serverTimestamp(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>

            val sugUpdates = mutableMapOf<String, Any>(
                "status" to newStatus.name,
                "appliedDecisionLogId" to logRef.id,
                "reviewedAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (isEdited && cleanEdited != null) {
                sugUpdates["researcherEditedText"] = cleanEdited
            }

            val batch = db.batch()
            batch.set(logRef, logPayload)
            batch.update(sugRef, sugUpdates)
            batch.commit().await()
            Result.success(logRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    open suspend fun completeReviewSession(
        userId: String,
        projectId: String,
        sessionId: String,
        acceptedCount: Long,
        rejectedCount: Long
    ): Result<Unit> {
        val path = "users/$userId/projects/$projectId/review_sessions/$sessionId"
        return try {
            val uid = requireUserId(userId)
            db.collection("users").document(uid)
                .collection("projects").document(projectId)
                .collection("review_sessions").document(sessionId)
                .update(
                    mapOf(
                        "suggestionsAccepted" to acceptedCount.coerceAtLeast(0L),
                        "suggestionsRejected" to rejectedCount.coerceAtLeast(0L),
                        "completedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- 10. Academic Integrity & Research Transparency (Prompt 9 — الباب 18) ---

    open fun observeIntegrityChecks(userId: String, projectId: String): Flow<List<IntegrityCheckRecord>> {
        val path = "users/$userId/projects/$projectId/integrity_checks"
        return safeSnapshotFlow(
            uid = userId,
            path = path,
            opType = OperationType.LIST,
            upstream = db.collection("users").document(userId)
                .collection("projects").document(projectId)
                .collection("integrity_checks")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        IntegrityCheckRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
        )
    }

    open fun observeIntegrityIssues(userId: String, projectId: String): Flow<List<IntegrityIssue>> {
        val path = "users/$userId/projects/$projectId/integrity_issues"
        return safeSnapshotFlow(
            uid = userId,
            path = path,
            opType = OperationType.LIST,
            upstream = db.collection("users").document(userId)
                .collection("projects").document(projectId)
                .collection("integrity_issues")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        IntegrityIssue::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
        )
    }

    open fun observeSimilarityCandidates(userId: String, projectId: String): Flow<List<SimilarityCandidate>> {
        val path = "users/$userId/projects/$projectId/similarity_candidates"
        return safeSnapshotFlow(
            uid = userId,
            path = path,
            opType = OperationType.LIST,
            upstream = db.collection("users").document(userId)
                .collection("projects").document(projectId)
                .collection("similarity_candidates")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        SimilarityCandidate::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.similarityScore }
                }
        )
    }

    open fun observeOwnershipTests(userId: String, projectId: String): Flow<List<OwnershipTestRecord>> {
        val path = "users/$userId/projects/$projectId/ownership_tests"
        return safeSnapshotFlow(
            uid = userId,
            path = path,
            opType = OperationType.LIST,
            upstream = db.collection("users").document(userId)
                .collection("projects").document(projectId)
                .collection("ownership_tests")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        OwnershipTestRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.updatedAt?.seconds ?: it.createdAt?.seconds ?: 0L }
                }
        )
    }

    open suspend fun updateProjectSimilarityConfig(
        userId: String,
        projectId: String,
        similarityThreshold: Double,
        commonPhrases: List<String>,
        excludedSources: List<String>
    ): Result<Unit> {
        val cleanThreshold = similarityThreshold.coerceIn(0.1, 0.99)
        val cleanPhrases = commonPhrases.map { it.trim().take(300) }.filter { it.isNotEmpty() }.distinct().take(100)
        val cleanExcluded = excludedSources.map { it.trim().take(128) }.filter { it.isNotEmpty() }.distinct().take(200)
        return updateProjectFields(
            userId = userId,
            projectId = projectId,
            updates = mapOf(
                "similarityThreshold" to cleanThreshold,
                "commonPhrases" to cleanPhrases,
                "excludedSources" to cleanExcluded
            )
        )
    }

    open suspend fun saveIntegrityCheckResults(
        userId: String,
        projectId: String,
        check: IntegrityCheckRecord,
        issues: List<IntegrityIssue>,
        candidates: List<SimilarityCandidate>
    ): Result<String> {
        var path = "users/$userId/projects/$projectId/integrity_checks"
        return try {
            val uid = requireUserId(userId)
            val projectRef = db.collection("users").document(uid)
                .collection("projects").document(projectId)
            val checkRef = if (check.resolvedCheckId().isNotBlank()) {
                projectRef.collection("integrity_checks").document(check.resolvedCheckId())
            } else {
                projectRef.collection("integrity_checks").document()
            }
            val checkId = checkRef.id
            path = checkRef.path

            val checkPayload = mapOf(
                "checkId" to checkId,
                "userId" to uid,
                "projectId" to projectId,
                "checkType" to check.checkTypeEnum().name,
                "similarityThreshold" to check.similarityThreshold.coerceIn(0.1, 0.99),
                "totalIssues" to issues.size.toLong().coerceIn(0L, 10000L),
                "totalCandidates" to candidates.size.toLong().coerceIn(0L, 10000L),
                "summaryAr" to check.summaryAr.take(4000),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )

            val batch = db.batch()
            batch.set(checkRef, checkPayload)

            val issuesCol = projectRef.collection("integrity_issues")
            for (iss in issues.take(200)) {
                val iid = iss.resolvedIssueId().ifBlank { issuesCol.document().id }
                val payload = mapOf(
                    "issueId" to iid,
                    "userId" to uid,
                    "projectId" to projectId,
                    "checkId" to checkId,
                    "issueType" to iss.issueTypeEnum().name,
                    "severity" to iss.severityEnum().name,
                    "sectionId" to iss.sectionId?.takeIf { it.isNotBlank() }?.take(128),
                    "sectionTitle" to iss.sectionTitle?.takeIf { it.isNotBlank() }?.take(240),
                    "paragraphIndex" to iss.paragraphIndex?.coerceAtLeast(0L),
                    "charStart" to iss.charStart?.coerceAtLeast(0L),
                    "charEnd" to iss.charEnd?.coerceAtLeast(0L),
                    "excerpt" to iss.excerpt?.takeIf { it.isNotBlank() }?.take(1000),
                    "footnoteId" to iss.footnoteId?.takeIf { it.isNotBlank() }?.take(128),
                    "sourceId" to iss.sourceId?.takeIf { it.isNotBlank() }?.take(128),
                    "passageId" to iss.passageId?.takeIf { it.isNotBlank() }?.take(160),
                    "descriptionAr" to iss.descriptionAr.take(2000).ifEmpty { iss.issueTypeEnum().labelAr },
                    "recommendationAr" to iss.recommendationAr?.takeIf { it.isNotBlank() }?.take(1000),
                    "status" to iss.statusEnum().name,
                    "warningOnly" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null } as Map<String, Any>
                batch.set(issuesCol.document(iid), payload)
            }

            val candidatesCol = projectRef.collection("similarity_candidates")
            for (cand in candidates.take(200)) {
                val cid = cand.resolvedCandidateId().ifBlank { candidatesCol.document().id }
                val refMap = mapOf(
                    "sectionId" to cand.manuscriptParagraphRef.sectionId.take(128),
                    "sectionTitle" to cand.manuscriptParagraphRef.sectionTitle.take(240),
                    "paragraphIndex" to cand.manuscriptParagraphRef.paragraphIndex.coerceAtLeast(0L),
                    "charStart" to cand.manuscriptParagraphRef.charStart.coerceAtLeast(0L),
                    "charEnd" to cand.manuscriptParagraphRef.charEnd.coerceAtLeast(cand.manuscriptParagraphRef.charStart.coerceAtLeast(0L))
                )
                val payload = mapOf(
                    "candidateId" to cid,
                    "userId" to uid,
                    "projectId" to projectId,
                    "checkId" to checkId,
                    "manuscriptParagraphRef" to refMap,
                    "manuscriptExcerpt" to cand.manuscriptExcerpt.take(2000),
                    "sourcePassageId" to cand.sourcePassageId.take(160),
                    "sourceId" to cand.sourceId.take(128),
                    "sourceTitle" to cand.sourceTitle.take(300).ifEmpty { "مصدر غير مسمى" },
                    "sourcePageNumber" to cand.sourcePageNumber.coerceAtLeast(1L),
                    "sourceExcerpt" to cand.sourceExcerpt.take(2000),
                    "similarityScore" to cand.similarityScore.coerceIn(0.0, 1.0),
                    "overlapLength" to cand.overlapLength.coerceAtLeast(0L),
                    "classification" to cand.classificationEnum().name,
                    "matchedTokens" to cand.matchedTokens.map { it.take(80) }.take(40),
                    "createdAt" to FieldValue.serverTimestamp()
                )
                batch.set(candidatesCol.document(cid), payload)
            }

            batch.commit().await()
            Result.success(checkId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    open suspend fun updateIntegrityIssueStatus(
        userId: String,
        projectId: String,
        issueId: String,
        status: IssueResolutionStatus
    ): Result<Unit> {
        val path = "users/$userId/projects/$projectId/integrity_issues/$issueId"
        return try {
            val uid = requireUserId(userId)
            db.collection("users").document(uid)
                .collection("projects").document(projectId)
                .collection("integrity_issues").document(issueId)
                .update(
                    mapOf(
                        "status" to status.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    open suspend fun saveOwnershipTest(
        userId: String,
        projectId: String,
        record: OwnershipTestRecord
    ): Result<String> {
        var path = "users/$userId/projects/$projectId/ownership_tests"
        return try {
            val uid = requireUserId(userId)
            val col = db.collection("users").document(uid)
                .collection("projects").document(projectId)
                .collection("ownership_tests")
            val docRef = if (record.resolvedTestId().isNotBlank()) {
                col.document(record.resolvedTestId())
            } else {
                col.document()
            }
            val tid = docRef.id
            path = docRef.path

            val qaList = record.questionsAndAnswers.take(10).map { qa ->
                mapOf(
                    "questionIndex" to qa.questionIndex.toLong(),
                    "questionAr" to qa.questionAr.take(500),
                    "answer" to qa.answer.take(8000)
                )
            }
            val payload = mutableMapOf<String, Any>(
                "testId" to tid,
                "userId" to uid,
                "projectId" to projectId,
                "sectionId" to record.sectionId.take(128),
                "sectionTitle" to record.sectionTitle.take(240).ifEmpty { "مبحث غير مسمى" },
                "questionsAndAnswers" to qaList,
                "disclaimerAr" to com.example.domain.model.AcademicIntegrityEngine.OWNERSHIP_TEST_DISCLAIMER,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (qaList.all { (it["answer"] as String).isNotBlank() }) {
                payload["completedAt"] = FieldValue.serverTimestamp()
            }
            docRef.set(payload).await()
            Result.success(tid)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    open suspend fun deleteOwnershipTest(
        userId: String,
        projectId: String,
        testId: String
    ): Result<Unit> {
        val path = "users/$userId/projects/$projectId/ownership_tests/$testId"
        return try {
            val uid = requireUserId(userId)
            db.collection("users").document(uid)
                .collection("projects").document(projectId)
                .collection("ownership_tests").document(testId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    open fun observeExports(userId: String, projectId: String): Flow<List<ExportRecord>> {
        val path = "users/$userId/projects/$projectId/exports"
        return safeSnapshotFlow(
            uid = userId,
            path = path,
            opType = OperationType.LIST,
            upstream = db.collection("users").document(userId)
                .collection("projects").document(projectId)
                .collection("exports")
                .snapshots()
                .map { snapshot ->
                    snapshot.documents.mapNotNull { doc ->
                        doc.toObject(
                            ExportRecord::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    }.sortedByDescending { it.exportedAt?.seconds ?: it.documentVersion }
                }
        )
    }

    open suspend fun saveExportRecord(
        userId: String,
        projectId: String,
        record: ExportRecord
    ): Result<String> {
        var path = "users/$userId/projects/$projectId/exports"
        return try {
            val uid = requireUserId(userId)
            val col = db.collection("users").document(uid)
                .collection("projects").document(projectId)
                .collection("exports")
            val docRef = if (record.resolvedExportId().isNotBlank()) {
                col.document(record.resolvedExportId())
            } else {
                col.document()
            }
            val eid = docRef.id
            path = docRef.path

            val payload = mutableMapOf<String, Any>(
                "exportId" to eid,
                "userId" to uid,
                "projectId" to projectId,
                "format" to record.formatEnum().name,
                "fileName" to record.fileName.take(260).ifEmpty { "rasheed_export.${record.formatEnum().extension}" },
                "filePath" to record.filePath.take(1000).ifEmpty { record.fileName },
                "documentVersion" to record.documentVersion.coerceAtLeast(1L),
                "exportedAt" to FieldValue.serverTimestamp(),
                "status" to record.statusEnum().name,
                "validationChecks" to record.validationChecks.map { it.take(500) }.take(30)
            )
            record.errorMessage?.takeIf { it.isNotBlank() }?.let {
                payload["errorMessage"] = it.take(1000)
            }
            docRef.set(payload).await()
            Result.success(eid)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    companion object {
        const val DELETE_BATCH_LIMIT = 450
        val PROJECT_SUBCOLLECTIONS = listOf(
            "outline_nodes",
            "sections",
            "revisions",
            "sources",
            "footnotes",
            "supervisor_notes",
            "university_guides",
            // ai_logs and exports are intentionally append-only (Prompts 9 & 10)
            "retrieval_sessions",
            "legal_analyses",
            "islamic_analyses",
            "previous_studies",
            "comparative_analyses",
            "review_suggestions",
            "review_sessions",
            "integrity_checks",
            "integrity_issues",
            "similarity_candidates",
            "ownership_tests"
        )

        fun countWords(text: String): Long {
            val trimmed = text.trim()
            if (trimmed.isEmpty()) return 0L
            return trimmed.split(Regex("\\s+")).size.toLong()
        }
    }
}
