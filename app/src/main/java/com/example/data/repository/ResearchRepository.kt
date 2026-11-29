package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.core.firebase.OperationType
import com.example.core.firebase.handleFirestoreError
import com.example.domain.model.AiAssistanceMode
import com.example.domain.model.AiDecision
import com.example.domain.model.AiInterventionLog
import com.example.domain.model.ClarityLevel
import com.example.domain.model.DegreeLevel
import com.example.domain.model.DisciplineCategory
import com.example.domain.model.DocumentSection
import com.example.domain.model.ExtractedGuideRule
import com.example.domain.model.ExtractedRuleCategory
import com.example.domain.model.GuideExtractionStatus
import com.example.domain.model.GuideRuleCategory
import com.example.domain.model.GuideScope
import com.example.domain.model.OutlineLevel
import com.example.domain.model.OutlineNode
import com.example.domain.model.OutlineNodeStatus
import com.example.domain.model.ProjectStatus
import com.example.domain.model.ResearchLanguage
import com.example.domain.model.ResearchProject
import com.example.domain.model.ResearchSource
import com.example.domain.model.ResearcherProfile
import com.example.domain.model.RevisionActionType
import com.example.domain.model.RevisionEntry
import com.example.domain.model.RuleApprovalStatus
import com.example.domain.model.RuleConfidence
import com.example.domain.model.SourceType
import com.example.domain.model.SupervisorNote
import com.example.domain.model.SupervisorNoteStatus
import com.example.domain.model.SupervisorNoteType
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

open class ResearchRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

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

    fun observeProfile(userId: String): Flow<ResearcherProfile?> {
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

    suspend fun saveProfile(userId: String, profile: ResearcherProfile): Result<Unit> {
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

    fun observeProjects(userId: String): Flow<List<ResearchProject>> {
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

    suspend fun createProject(userId: String, project: ResearchProject): Result<String> {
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

    suspend fun updateProjectFields(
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

    suspend fun deleteProject(userId: String, projectId: String): Result<Unit> {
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

    suspend fun addOutlineNode(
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

    suspend fun updateOutlineNode(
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

    suspend fun deleteOutlineNode(userId: String, projectId: String, nodeId: String): Result<Unit> {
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

    suspend fun createSection(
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

            val batch = db.batch()
            batch.update(
                secRef,
                mapOf(
                    "content" to boundedContent,
                    "wordCount" to wordCount,
                    "lastChangeReason" to cleanReason,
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

    suspend fun addSource(userId: String, projectId: String, source: ResearchSource): Result<String> {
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

    suspend fun addSupervisorNote(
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

    suspend fun updateSupervisorNoteStatus(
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

    suspend fun addGuideRule(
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

    suspend fun toggleGuideRuleConfirmed(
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
    ): Result<String> {
        var path = "users/$userId/projects/$projectId/ai_logs"
        return try {
            val uid = requireUserId(userId)
            val ref = db.collection("users").document(uid)
                .collection("projects").document(projectId)
                .collection("ai_logs").document()
            path = ref.path
            val payload = mapOf(
                "userId" to uid,
                "projectId" to projectId,
                "sectionId" to sectionId?.takeIf { it.isNotBlank() }?.take(128),
                "assistanceMode" to mode.name,
                "taskLabel" to taskLabel.trim().take(200).ifEmpty { "مساعدة ذكية" },
                "originalText" to originalText.take(50000),
                "suggestedText" to suggestedText.take(50000),
                "rationale" to rationale?.trim()?.takeIf { it.isNotEmpty() }?.take(4000),
                "decision" to decision.name,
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
    ): Result<Unit> {
        val path = "users/$userId/projects/$projectId/ai_logs/$logId"
        return try {
            val uid = requireUserId(userId)
            db.collection("users").document(uid)
                .collection("projects").document(projectId)
                .collection("ai_logs").document(logId)
                .update(
                    mapOf(
                        "decision" to decision.name,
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

    companion object {
        const val DELETE_BATCH_LIMIT = 450
        val PROJECT_SUBCOLLECTIONS = listOf(
            "outline_nodes",
            "sections",
            "revisions",
            "sources",
            "supervisor_notes",
            "university_guides",
            "ai_logs"
        )

        fun countWords(text: String): Long {
            val trimmed = text.trim()
            if (trimmed.isEmpty()) return 0L
            return trimmed.split(Regex("\\s+")).size.toLong()
        }
    }
}
