package com.example

import android.content.Context
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import com.example.data.ai.FirebaseRasheedAiService
import com.example.data.repository.ResearchRepository
import com.example.domain.model.AiInterventionLog
import com.example.domain.model.BibliographyGenerator
import com.example.domain.model.CitationFormatter
import com.example.domain.model.CitationInspector
import com.example.domain.model.CitationIssueType
import com.example.domain.model.CitationStyle
import com.example.domain.model.DegreeLevel
import com.example.domain.model.DisciplineCategory
import com.example.domain.model.DiscoveryMethod
import com.example.domain.model.DocumentSection
import com.example.domain.model.ExtractedGuideRule
import com.example.domain.model.FootnoteAnchorEngine
import com.example.domain.model.FootnoteAnchorPosition
import com.example.domain.model.FootnoteRecord
import com.example.domain.model.OutlineNode
import com.example.domain.model.ResearchLanguage
import com.example.domain.model.ResearchProject
import com.example.domain.model.ResearchSource
import com.example.domain.model.RevisionActionType
import com.example.domain.model.RevisionEntry
import com.example.domain.model.SourceCategory
import com.example.domain.model.SourceRecord
import com.example.domain.model.SourceRole
import com.example.domain.model.SourceVerificationStatus
import com.example.domain.model.SupervisorNote
import com.example.domain.model.UniversityGuideDocument
import com.example.domain.model.UniversityGuideRule
import com.example.ui.screens.FootnotesAndCitationsModule
import com.example.ui.screens.ManuscriptEditorModule
import com.example.ui.state.UiState
import com.example.ui.state.WorkspaceViewModel
import com.example.ui.theme.RasheedTheme
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.UUID

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w800dp-h1600dp")
class FootnoteCitationAcceptanceTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var context: Context

    private val sampleProject = ResearchProject(
        id = "proj_fn_test",
        userId = "user_fn_test",
        title = "حجية التوقيع الإلكتروني في القانون التونسي والفقه المالكي",
        degreeLevel = DegreeLevel.MASTER.name,
        discipline = DisciplineCategory.COMPARATIVE.name,
        language = ResearchLanguage.ARABIC_FRENCH.name
    )

    private val sampleSourceSanhuri = SourceRecord(
        id = "src_sanhuri",
        sourceId = "src_sanhuri",
        userId = "user_fn_test",
        projectId = "proj_fn_test",
        discoveryMethod = DiscoveryMethod.MANUAL_ENTRY.name,
        sourceRole = SourceRole.PRIMARY_SOURCE.name,
        author = "عبد الرزاق السنهوري",
        title = "الوسيط في شرح القانون المدني",
        publisher = "دار النهضة العربية",
        publicationPlace = "القاهرة",
        publicationYear = "1964",
        edition = "2",
        volume = "1",
        sourceType = SourceCategory.LEGAL_BOOK.name,
        language = "العربية",
        verificationStatus = SourceVerificationStatus.VERIFIED.wireValue
    )

    private val sampleSourceIbnRushd = SourceRecord(
        id = "src_ibn_rushd",
        sourceId = "src_ibn_rushd",
        userId = "user_fn_test",
        projectId = "proj_fn_test",
        discoveryMethod = DiscoveryMethod.UPLOADED_FILE.name,
        sourceRole = SourceRole.PRIMARY_SOURCE.name,
        author = "ابن رشد الحفيد",
        title = "بداية المجتهد ونهاية المقتصد",
        publisher = "دار الحديث",
        publicationYear = "2004",
        sourceType = SourceCategory.FIQH_USUL.name,
        language = "العربية",
        verificationStatus = SourceVerificationStatus.VERIFIED.wireValue
    )

    private val uncitedSource = SourceRecord(
        id = "src_uncited",
        sourceId = "src_uncited",
        userId = "user_fn_test",
        projectId = "proj_fn_test",
        discoveryMethod = DiscoveryMethod.MANUAL_ENTRY.name,
        sourceRole = SourceRole.GENERAL_REFERENCE.name,
        author = "محمد الزين",
        title = "النظرية العامة للالتزامات",
        publisher = "مطبعة الوفاء",
        publicationYear = "2018",
        sourceType = SourceCategory.LEGAL_BOOK.name,
        language = "العربية",
        verificationStatus = SourceVerificationStatus.VERIFIED.wireValue
    )

    private class FakeFootnoteRepository(
        db: FirebaseFirestore,
        auth: FirebaseAuth,
        private val project: ResearchProject
    ) : ResearchRepository(db, auth) {

        val sectionsFlow = MutableStateFlow<List<DocumentSection>>(emptyList())
        val footnotesFlow = MutableStateFlow<List<FootnoteRecord>>(emptyList())
        val sourcesFlow = MutableStateFlow<List<SourceRecord>>(emptyList())
        val guideRulesFlow = MutableStateFlow<List<UniversityGuideRule>>(emptyList())
        val savedSectionBatches = mutableListOf<DocumentSection>()

        override fun observeProject(userId: String, projectId: String): Flow<ResearchProject?> =
            MutableStateFlow(project)

        override fun observeOutlineNodes(userId: String, projectId: String): Flow<List<OutlineNode>> =
            MutableStateFlow(emptyList())

        override fun observeSections(userId: String, projectId: String): Flow<List<DocumentSection>> =
            sectionsFlow

        override fun observeRevisions(userId: String, projectId: String): Flow<List<RevisionEntry>> =
            MutableStateFlow(emptyList())

        override fun observeFootnotes(userId: String, projectId: String): Flow<List<FootnoteRecord>> =
            footnotesFlow

        override fun observeSources(userId: String, projectId: String): Flow<List<ResearchSource>> =
            MutableStateFlow(emptyList())

        override fun observeSourceRecords(userId: String, projectId: String): Flow<List<SourceRecord>> =
            sourcesFlow

        override fun observeSupervisorNotes(userId: String, projectId: String): Flow<List<SupervisorNote>> =
            MutableStateFlow(emptyList())

        override fun observeGuideRules(userId: String, projectId: String): Flow<List<UniversityGuideRule>> =
            guideRulesFlow

        override fun observeUniversityGuides(userId: String, projectId: String): Flow<List<UniversityGuideDocument>> =
            MutableStateFlow(emptyList())

        override fun observeExtractedGuideRules(userId: String, projectId: String): Flow<List<ExtractedGuideRule>> =
            MutableStateFlow(emptyList())

        override fun observeAiLogs(userId: String, projectId: String): Flow<List<AiInterventionLog>> =
            MutableStateFlow(emptyList())

        override suspend fun saveSectionWithRevision(
            userId: String,
            projectId: String,
            section: DocumentSection,
            newContent: String,
            actionType: RevisionActionType,
            changeReason: String
        ): Result<Unit> {
            val anchors = FootnoteAnchorEngine.parseAnchors(newContent)
            val updated = section.copy(
                content = newContent,
                wordCount = countWords(newContent),
                lastChangeReason = changeReason,
                footnoteAnchors = anchors
            )
            savedSectionBatches.add(updated)
            sectionsFlow.value = sectionsFlow.value.map {
                if (it.id == section.id) updated else it
            }
            return Result.success(Unit)
        }

        override suspend fun createFootnote(
            userId: String,
            projectId: String,
            footnote: FootnoteRecord
        ): Result<String> {
            val fid = footnote.resolvedFootnoteId().ifBlank { "fn_${UUID.randomUUID().toString().take(8)}" }
            val created = footnote.copy(
                id = fid,
                footnoteId = fid,
                renumberVersion = 1L
            )
            footnotesFlow.value = footnotesFlow.value.filterNot { it.resolvedFootnoteId() == fid } + created
            return Result.success(fid)
        }

        override suspend fun updateFootnoteContent(
            userId: String,
            projectId: String,
            footnote: FootnoteRecord
        ): Result<Unit> {
            val fid = footnote.resolvedFootnoteId()
            footnotesFlow.value = footnotesFlow.value.map {
                if (it.resolvedFootnoteId() == fid) footnote else it
            }
            return Result.success(Unit)
        }

        override suspend fun renumberFootnotesBatch(
            userId: String,
            projectId: String,
            renumbered: List<FootnoteRecord>
        ): Result<Unit> {
            val byId = renumbered.associateBy { it.resolvedFootnoteId() }
            footnotesFlow.value = footnotesFlow.value.map { existing ->
                byId[existing.resolvedFootnoteId()] ?: existing
            }
            return Result.success(Unit)
        }

        override suspend fun deleteFootnote(
            userId: String,
            projectId: String,
            footnoteId: String
        ): Result<Unit> {
            footnotesFlow.value = footnotesFlow.value.filterNot { it.resolvedFootnoteId() == footnoteId }
            return Result.success(Unit)
        }
    }

    private fun dummyAiService(): FirebaseRasheedAiService = FirebaseRasheedAiService(
        problematicInvoker = { "{}" },
        paragraphInvoker = { "{}" },
        imageOcrInvoker = { _, _, _ -> "" },
        pdfOcrInvoker = { """{"pages":[]}""" },
        guideRulesInvoker = { """{"rules":[]}""" },
        sourceMetadataInvoker = { "{}" },
        retryBackoffMs = emptyList()
    )

    private fun createVm(repo: FakeFootnoteRepository): WorkspaceViewModel = WorkspaceViewModel(
        repository = repo,
        aiService = dummyAiService(),
        currentUserId = sampleProject.userId,
        projectId = sampleProject.id
    )

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        context = ApplicationProvider.getApplicationContext()
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context)
        }
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `1 - Insert footnote at cursor creates stable footnoteId and marker in editor and renders clickable marker`() =
        runTest(testDispatcher) {
            val repo = FakeFootnoteRepository(
                FirebaseFirestore.getInstance(),
                FirebaseAuth.getInstance(),
                sampleProject
            )
            val initialSection = DocumentSection(
                id = "sec_1",
                userId = sampleProject.userId,
                projectId = sampleProject.id,
                title = "المبحث الأول: التراضي الإلكتروني",
                content = "يقوم العقد على تلاقي الإيجاب والقبول بين الطرفين."
            )
            repo.sectionsFlow.value = listOf(initialSection)
            repo.sourcesFlow.value = listOf(sampleSourceSanhuri)

            val vm = createVm(repo)
            val collectorJob = backgroundScope.launch {
                launch { vm.sectionsState.collect {} }
                launch { vm.footnotesState.collect {} }
                launch { vm.sourceRecordsState.collect {} }
            }
            advanceUntilIdle()

            composeRule.setContent {
                val sectionsState by vm.sectionsState.collectAsState()
                val footnotesState by vm.footnotesState.collectAsState()
                val sourcesState by vm.sourceRecordsState.collectAsState()
                val drafts by vm.unsavedSectionDrafts.collectAsState()
                val style by vm.selectedCitationStyle.collectAsState()

                RasheedTheme {
                    ManuscriptEditorModule(
                        project = sampleProject,
                        sections = (sectionsState as? UiState.Success)?.data.orEmpty(),
                        revisions = emptyList(),
                        selectedSectionId = "sec_1",
                        unsavedDrafts = drafts,
                        isBusy = false,
                        paragraphReviewState = com.example.ui.state.AiActionState.Idle,
                        onSelectSection = {},
                        onUpdateDraft = vm::updateSectionDraft,
                        onCreateSection = {},
                        onSaveSectionDraft = { sec, text, reason -> vm.saveSectionDraft(sec, text, changeReason = reason) },
                        onRequestParagraphReview = { _, _, _ -> },
                        onDecideSuggestion = { _, _, _, _, _ -> },
                        onRestoreRevision = { _, _ -> },
                        footnotes = (footnotesState as? UiState.Success)?.data.orEmpty(),
                        sources = (sourcesState as? UiState.Success)?.data.orEmpty(),
                        citationStyle = style,
                        onInsertFootnote = vm::insertFootnoteAtCursor,
                        onUpdateFootnote = vm::updateFootnote,
                        onDeleteFootnote = vm::deleteFootnoteFromSection
                    )
                }
            }

            composeRule.waitForIdle()
            composeRule.onNodeWithTag("insert_footnote_button").performClick()
            composeRule.waitForIdle()

            // Pick linked source and cited page
            composeRule.onNodeWithTag("pick_source_src_sanhuri").performClick()
            composeRule.onNodeWithTag("footnote_cited_page_input").performTextReplacement("112")
            composeRule.onNodeWithTag("confirm_save_footnote_button").performClick()

            advanceUntilIdle()
            composeRule.waitForIdle()

            val createdFootnote = repo.footnotesFlow.value.single()
            val fid = createdFootnote.resolvedFootnoteId()
            assertTrue(fid.startsWith("fn_"))
            assertEquals("src_sanhuri", createdFootnote.sourceId)
            assertEquals(112L, createdFootnote.citedPage)

            val updatedDraft = vm.unsavedSectionDrafts.value["sec_1"].orEmpty()
            assertTrue(
                "Draft should contain marker [[fn:$fid]]",
                updatedDraft.contains(FootnoteAnchorEngine.buildMarker(fid))
            )

            composeRule.onNodeWithTag("manuscript_rendered_preview").performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithTag("footnote_marker_$fid").performScrollTo().assertIsDisplayed()

            collectorJob.cancel()
        }

    @Test
    fun `2 - Three footnotes at different positions are numbered 1 2 3 in reading order with repeated citation formatting`() =
        runTest(testDispatcher) {
            val repo = FakeFootnoteRepository(
                FirebaseFirestore.getInstance(),
                FirebaseAuth.getInstance(),
                sampleProject
            )
            val baseText = "الجملة الأولى عن العقد. الجملة الثانية عن التوثيق. الجملة الثالثة عن الآثار."
            val section = DocumentSection(
                id = "sec_2",
                userId = sampleProject.userId,
                projectId = sampleProject.id,
                title = "المبحث الثاني",
                content = baseText
            )
            repo.sectionsFlow.value = listOf(section)
            repo.sourcesFlow.value = listOf(sampleSourceSanhuri, sampleSourceIbnRushd)

            val vm = createVm(repo)
            val collectorJob = backgroundScope.launch {
                launch { vm.footnotesState.collect {} }
            }
            advanceUntilIdle()

            // 1) Insert at end of sentence 3 first
            var draft = baseText
            lateinit var idThirdInText: String
            vm.insertFootnoteAtCursor(
                section = section,
                currentDraft = draft,
                cursorOffset = draft.length,
                footnoteText = "إحالة ثالثة موقعياً",
                sourceId = "src_sanhuri",
                citedPage = 310L
            ) { newText, _, fid ->
                draft = newText
                idThirdInText = fid
            }
            advanceUntilIdle()

            // 2) Insert at end of sentence 1 (earlier in text!) -> must become #1 and push the previous to #2
            val firstSentenceEnd = draft.indexOf(".") + 1
            lateinit var idFirstInText: String
            vm.insertFootnoteAtCursor(
                section = section,
                currentDraft = draft,
                cursorOffset = firstSentenceEnd,
                footnoteText = "",
                sourceId = "src_sanhuri",
                citedPage = 45L
            ) { newText, _, fid ->
                draft = newText
                idFirstInText = fid
            }
            advanceUntilIdle()

            // 3) Insert in sentence 2 (middle!) -> order in text becomes: idFirst (1), idSecond (2), idThird (3)
            val secondSentenceEnd = draft.indexOf("التوثيق.") + "التوثيق.".length
            lateinit var idSecondInText: String
            vm.insertFootnoteAtCursor(
                section = section,
                currentDraft = draft,
                cursorOffset = secondSentenceEnd,
                footnoteText = "",
                sourceId = "src_ibn_rushd",
                citedPage = 88L
            ) { newText, _, fid ->
                draft = newText
                idSecondInText = fid
            }
            advanceUntilIdle()

            val ordered = FootnoteAnchorEngine.orderedSectionFootnotes(
                sectionId = "sec_2",
                content = draft,
                footnotes = repo.footnotesFlow.value
            )
            assertEquals(3, ordered.size)
            assertEquals(listOf(idFirstInText, idSecondInText, idThirdInText), ordered.map { it.resolvedFootnoteId() })
            assertEquals(listOf(1, 2, 3), ordered.map { it.displayNumber() })

            // Verify consecutive vs non-consecutive repeated citation formatting (op. cit. & Ibid.)
            val seen = mutableSetOf<String>()
            val sourcesMap = listOf(sampleSourceSanhuri, sampleSourceIbnRushd).associateBy { it.resolvedSourceId() }
            val formatted1 = CitationFormatter.formatFootnote(ordered[0], sourcesMap[ordered[0].sourceId], CitationStyle.FOOTNOTE_CLASSIC, null, seen)
            seen.add(ordered[0].sourceId!!)
            val formatted2 = CitationFormatter.formatFootnote(ordered[1], sourcesMap[ordered[1].sourceId], CitationStyle.FOOTNOTE_CLASSIC, ordered[0], seen)
            seen.add(ordered[1].sourceId!!)
            val formatted3 = CitationFormatter.formatFootnote(ordered[2], sourcesMap[ordered[2].sourceId], CitationStyle.FOOTNOTE_CLASSIC, ordered[1], seen)

            assertTrue("First citation must show full author and title", formatted1.contains("عبد الرزاق السنهوري") && formatted1.contains("ص 45"))
            assertTrue("Second citation uses different source", formatted2.contains("ابن رشد الحفيد") && formatted2.contains("ص 88"))
            assertTrue("Non-consecutive repeat of Sanhuri must format as مرجع سابق", formatted3.contains("مرجع سابق") && formatted3.contains("ص 310"))

            // Also verify consecutive repeat formats as المرجع نفسه (Ibid.)
            val consecutiveFormatted = CitationFormatter.formatFootnote(
                ordered[2],
                sourcesMap[ordered[2].sourceId],
                CitationStyle.FOOTNOTE_CLASSIC,
                ordered[0], // same source as previous
                seen
            )
            assertTrue("Consecutive repeat must format as المرجع نفسه", consecutiveFormatted.contains("المرجع نفسه"))

            collectorJob.cancel()
        }

    @Test
    fun `3 - Deleting middle footnote removes marker and renumbers remaining footnotes to 1 and 2`() =
        runTest(testDispatcher) {
            val repo = FakeFootnoteRepository(
                FirebaseFirestore.getInstance(),
                FirebaseAuth.getInstance(),
                sampleProject
            )
            val fn1 = FootnoteRecord(
                id = "fn_a",
                footnoteId = "fn_a",
                userId = sampleProject.userId,
                projectId = sampleProject.id,
                sectionId = "sec_3",
                anchorPosition = FootnoteAnchorPosition(0, 12, 0),
                renumberVersion = 1L,
                footnoteText = "هامش أول",
                sourceId = "src_sanhuri",
                citedPage = 10L
            )
            val fn2 = FootnoteRecord(
                id = "fn_b",
                footnoteId = "fn_b",
                userId = sampleProject.userId,
                projectId = sampleProject.id,
                sectionId = "sec_3",
                anchorPosition = FootnoteAnchorPosition(0, 35, 1),
                renumberVersion = 1L,
                footnoteText = "هامش أوسط سيحذف",
                sourceId = "src_ibn_rushd",
                citedPage = 20L
            )
            val fn3 = FootnoteRecord(
                id = "fn_c",
                footnoteId = "fn_c",
                userId = sampleProject.userId,
                projectId = sampleProject.id,
                sectionId = "sec_3",
                anchorPosition = FootnoteAnchorPosition(0, 60, 2),
                renumberVersion = 1L,
                footnoteText = "هامش ثالث سيصبح ثانياً",
                sourceId = "src_sanhuri",
                citedPage = 30L
            )
            val contentWithThree = "الفقرة الأولى[[fn:fn_a]] والفقرة الوسطى[[fn:fn_b]] والفقرة الأخيرة[[fn:fn_c]]."
            val section = DocumentSection(
                id = "sec_3",
                userId = sampleProject.userId,
                projectId = sampleProject.id,
                title = "المبحث الثالث",
                content = contentWithThree
            )
            repo.sectionsFlow.value = listOf(section)
            repo.footnotesFlow.value = listOf(fn1, fn2, fn3)

            val vm = createVm(repo)
            val collectorJob = backgroundScope.launch { vm.footnotesState.collect {} }
            advanceUntilIdle()

            var updatedDraft = contentWithThree
            vm.deleteFootnoteFromSection(
                section = section,
                currentDraft = contentWithThree,
                footnoteId = "fn_b"
            ) { newText ->
                updatedDraft = newText
            }
            advanceUntilIdle()

            assertFalse(FootnoteAnchorEngine.containsMarker(updatedDraft, "fn_b"))
            assertTrue(FootnoteAnchorEngine.containsMarker(updatedDraft, "fn_a"))
            assertTrue(FootnoteAnchorEngine.containsMarker(updatedDraft, "fn_c"))

            val remaining = FootnoteAnchorEngine.orderedSectionFootnotes("sec_3", updatedDraft, repo.footnotesFlow.value)
            assertEquals(listOf("fn_a", "fn_c"), remaining.map { it.resolvedFootnoteId() })
            assertEquals(listOf(1, 2), remaining.map { it.displayNumber() })
            assertEquals(2L, remaining[1].renumberVersion)

            collectorJob.cancel()
        }

    @Test
    fun `4 - Moving paragraph with footnote preserves anchor inside paragraph and recalculates reading-order numbers`() =
        runTest(testDispatcher) {
            val repo = FakeFootnoteRepository(
                FirebaseFirestore.getInstance(),
                FirebaseAuth.getInstance(),
                sampleProject
            )
            val content = "الفقرة الأولى في الأصل[[fn:fn_p1]]\nالفقرة الثانية في الأصل[[fn:fn_p2]]"
            val anchors = FootnoteAnchorEngine.parseAnchors(content)
            val fn1 = FootnoteRecord(
                id = "fn_p1",
                footnoteId = "fn_p1",
                userId = sampleProject.userId,
                projectId = sampleProject.id,
                sectionId = "sec_4",
                anchorPosition = FootnoteAnchorPosition(anchors[0].paragraphIndex, anchors[0].charOffset, anchors[0].orderIndex),
                renumberVersion = 1L,
                footnoteText = "هامش الفقرة الأولى أصلاً",
                sourceId = "src_sanhuri",
                citedPage = 15L
            )
            val fn2 = FootnoteRecord(
                id = "fn_p2",
                footnoteId = "fn_p2",
                userId = sampleProject.userId,
                projectId = sampleProject.id,
                sectionId = "sec_4",
                anchorPosition = FootnoteAnchorPosition(anchors[1].paragraphIndex, anchors[1].charOffset, anchors[1].orderIndex),
                renumberVersion = 1L,
                footnoteText = "هامش الفقرة الثانية أصلاً",
                sourceId = "src_ibn_rushd",
                citedPage = 50L
            )
            val section = DocumentSection(
                id = "sec_4",
                userId = sampleProject.userId,
                projectId = sampleProject.id,
                title = "المبحث الرابع",
                content = content
            )
            repo.sectionsFlow.value = listOf(section)
            repo.footnotesFlow.value = listOf(fn1, fn2)

            val vm = createVm(repo)
            val collectorJob = backgroundScope.launch { vm.footnotesState.collect {} }
            advanceUntilIdle()

            var movedText = content
            vm.moveParagraphAndRenumber(
                section = section,
                currentDraft = content,
                fromParagraphIndex = 1,
                toParagraphIndex = 0
            ) { resultText ->
                movedText = resultText
            }
            advanceUntilIdle()

            val lines = movedText.split("\n")
            assertEquals("الفقرة الثانية في الأصل[[fn:fn_p2]]", lines[0])
            assertEquals("الفقرة الأولى في الأصل[[fn:fn_p1]]", lines[1])

            val reordered = FootnoteAnchorEngine.orderedSectionFootnotes("sec_4", movedText, repo.footnotesFlow.value)
            assertEquals(listOf("fn_p2", "fn_p1"), reordered.map { it.resolvedFootnoteId() })
            assertEquals(listOf(1, 2), reordered.map { it.displayNumber() })
            assertEquals(0L, reordered[0].anchorPosition.paragraphIndex)
            assertEquals(1L, reordered[1].anchorPosition.paragraphIndex)
            assertEquals(2L, reordered[0].renumberVersion)
            assertEquals(2L, reordered[1].renumberVersion)

            collectorJob.cancel()
        }

    @Test
    fun `5 - Derived bibliography includes ONLY sources cited in footnotes and excludes uncited library sources`() {
        val footnotes = listOf(
            FootnoteRecord(
                id = "fn_1",
                footnoteId = "fn_1",
                sectionId = "sec_1",
                footnoteText = "",
                sourceId = "src_sanhuri",
                citedPage = 77L
            ),
            FootnoteRecord(
                id = "fn_2",
                footnoteId = "fn_2",
                sectionId = "sec_1",
                footnoteText = "",
                sourceId = "src_sanhuri",
                citedPage = 90L
            )
        )
        val library = listOf(sampleSourceSanhuri, sampleSourceIbnRushd, uncitedSource)
        val bib = BibliographyGenerator.generateBibliography(
            footnotes = footnotes,
            librarySources = library,
            style = CitationStyle.FOOTNOTE_CLASSIC
        )

        assertEquals(1, bib.entries.size)
        assertEquals("src_sanhuri", bib.entries.single().sourceId)
        assertEquals(2, bib.entries.single().citationCount)
        assertFalse(bib.entries.any { it.sourceId == "src_uncited" })
        assertFalse(bib.entries.any { it.sourceId == "src_ibn_rushd" })

        val plainExport = bib.exportAsPlainText()
        assertTrue(plainExport.contains("عبد الرزاق السنهوري"))
        assertTrue(plainExport.contains("الوسيط في شرح القانون المدني"))
        assertTrue(plainExport.contains("1964"))
        assertFalse(plainExport.contains("النظرية العامة للالتزامات"))

        // Verify UI bibliography tab renders only cited entry
        composeRule.setContent {
            RasheedTheme {
                FootnotesAndCitationsModule(
                    sections = listOf(DocumentSection(id = "sec_1", title = "المبحث الأول", content = "[[fn:fn_1]][[fn:fn_2]]")),
                    footnotes = footnotes,
                    sources = library,
                    guideCitationRules = emptyList(),
                    selectedStyle = CitationStyle.FOOTNOTE_CLASSIC,
                    bibliography = bib,
                    inspectionIssues = emptyList(),
                    onSelectCitationStyle = {},
                    onJumpToSectionAnchor = {},
                    onUpdateFootnote = { _, _, _, _, _, _ -> },
                    onDeleteFootnote = { _, _ -> },
                    onGoToSources = {}
                )
            }
        }
        composeRule.onNodeWithTag("tab_bibliography").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("bibliography_panel").assertIsDisplayed()
        composeRule.onNodeWithTag("bibliography_entry_src_sanhuri").assertIsDisplayed()
        composeRule.onNodeWithTag("bibliography_entry_src_uncited").assertDoesNotExist()
        composeRule.onNodeWithTag("export_bibliography_plain_text_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("تصدير قائمة المراجع كنص عادي").assertIsDisplayed()
    }

    @Test
    fun `6 - Free-text footnote is excluded from bibliography while remaining visible in section footnotes`() {
        val freeTextNote = FootnoteRecord(
            id = "fn_free",
            footnoteId = "fn_free",
            sectionId = "sec_1",
            anchorPosition = FootnoteAnchorPosition(0, 10, 0),
            footnoteText = "ملاحظة توضيحية من الباحث حول المصطلح اللغوي.",
            sourceId = null,
            isManualUnverified = false
        )
        val manualUnverified = FootnoteRecord(
            id = "fn_manual",
            footnoteId = "fn_manual",
            sectionId = "sec_1",
            anchorPosition = FootnoteAnchorPosition(0, 25, 1),
            footnoteText = "",
            sourceId = null,
            manualSourceEntry = "مجلة القضاء والتشريع، عدد 4",
            citedPage = 12L,
            isManualUnverified = true
        )
        val notes = listOf(freeTextNote, manualUnverified)
        val bib = BibliographyGenerator.generateBibliography(
            footnotes = notes,
            librarySources = listOf(sampleSourceSanhuri, sampleSourceIbnRushd)
        )

        assertTrue("Free-text and unlinked manual footnotes must not enter Bibliography", bib.entries.isEmpty())
        assertEquals("", bib.exportAsPlainText())

        val section = DocumentSection(
            id = "sec_1",
            title = "المقدمة",
            content = "نص تمهيدي[[fn:fn_free]] واستكمال[[fn:fn_manual]]."
        )
        val ordered = FootnoteAnchorEngine.orderedSectionFootnotes("sec_1", section.content, notes)
        assertEquals(2, ordered.size)

        composeRule.setContent {
            RasheedTheme {
                FootnotesAndCitationsModule(
                    sections = listOf(section),
                    footnotes = ordered,
                    sources = listOf(sampleSourceSanhuri),
                    guideCitationRules = emptyList(),
                    selectedStyle = CitationStyle.FOOTNOTE_CLASSIC,
                    bibliography = bib,
                    inspectionIssues = emptyList(),
                    onSelectCitationStyle = {},
                    onJumpToSectionAnchor = {},
                    onUpdateFootnote = { _, _, _, _, _, _ -> },
                    onDeleteFootnote = { _, _ -> },
                    onGoToSources = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("ملاحظة توضيحية من الباحث حول المصطلح اللغوي.").assertIsDisplayed()
        composeRule.onNodeWithTag("tab_bibliography").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("لا توجد مصادر مستشهد بها في الهوامش بعد.").assertIsDisplayed()
    }

    @Test
    fun `7 - Citation inspection reports missing page, deleted source, incomplete metadata, and unlinked footnote`() {
        val incompleteSource = SourceRecord(
            id = "src_incomplete",
            sourceId = "src_incomplete",
            userId = sampleProject.userId,
            projectId = sampleProject.id,
            discoveryMethod = DiscoveryMethod.MANUAL_ENTRY.name,
            author = "", // missing author
            title = "بحث غير مكتمل البيانات",
            publisher = null, // missing publisher
            publicationYear = null, // missing year
            sourceType = SourceCategory.ARTICLE.name
        )
        val section = DocumentSection(
            id = "sec_inspect",
            title = "مبحث الفحص",
            content = "متن[[fn:fn_no_src]][[fn:fn_no_page]][[fn:fn_deleted]][[fn:fn_incomplete]]"
        )
        val footnotes = listOf(
            FootnoteRecord(
                id = "fn_no_src",
                footnoteId = "fn_no_src",
                sectionId = "sec_inspect",
                anchorPosition = FootnoteAnchorPosition(0, 3, 0),
                footnoteText = "هامش بدون مصدر"
            ),
            FootnoteRecord(
                id = "fn_no_page",
                footnoteId = "fn_no_page",
                sectionId = "sec_inspect",
                anchorPosition = FootnoteAnchorPosition(0, 16, 1),
                footnoteText = "",
                sourceId = "src_sanhuri",
                citedPage = null // missing page!
            ),
            FootnoteRecord(
                id = "fn_deleted",
                footnoteId = "fn_deleted",
                sectionId = "sec_inspect",
                anchorPosition = FootnoteAnchorPosition(0, 30, 2),
                footnoteText = "إحالة إلى مصدر تم حذفه",
                sourceId = "src_deleted_999",
                citedPage = 44L
            ),
            FootnoteRecord(
                id = "fn_incomplete",
                footnoteId = "fn_incomplete",
                sectionId = "sec_inspect",
                anchorPosition = FootnoteAnchorPosition(0, 44, 3),
                footnoteText = "",
                sourceId = "src_incomplete",
                citedPage = 9L
            )
        )

        val library = listOf(sampleSourceSanhuri, incompleteSource, uncitedSource)
        val bib = BibliographyGenerator.generateBibliography(footnotes, library)
        val issues = CitationInspector.inspect(
            sections = listOf(section),
            footnotes = footnotes,
            librarySources = library,
            bibliography = bib
        )

        val types = issues.map { it.issueType }.toSet()
        assertTrue(CitationIssueType.FOOTNOTE_WITHOUT_SOURCE in types)
        assertTrue(CitationIssueType.MISSING_PAGE_REFERENCE in types)
        assertTrue(CitationIssueType.DELETED_SOURCE in types)
        assertTrue(CitationIssueType.INCOMPLETE_SOURCE_METADATA in types)
        assertFalse(
            "Valid bibliography generator must never include uncited sources",
            CitationIssueType.UNUSED_SOURCE_IN_BIBLIOGRAPHY in types
        )

        // Verify read-only inspection UI renders warnings cleanly
        composeRule.setContent {
            RasheedTheme {
                FootnotesAndCitationsModule(
                    sections = listOf(section),
                    footnotes = footnotes,
                    sources = library,
                    guideCitationRules = emptyList(),
                    selectedStyle = CitationStyle.FOOTNOTE_CLASSIC,
                    bibliography = bib,
                    inspectionIssues = issues,
                    onSelectCitationStyle = {},
                    onJumpToSectionAnchor = {},
                    onUpdateFootnote = { _, _, _, _, _, _ -> },
                    onDeleteFootnote = { _, _ -> },
                    onGoToSources = {}
                )
            }
        }
        composeRule.onNodeWithTag("tab_inspection").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("citation_inspection_panel").assertIsDisplayed()
        composeRule.onNodeWithText(CitationIssueType.DELETED_SOURCE.labelAr).assertIsDisplayed()
        composeRule.onNodeWithText(CitationIssueType.MISSING_PAGE_REFERENCE.labelAr).assertIsDisplayed()
    }

    @Test
    fun `8 - Migration safety preserves plain-text sections intact while rendering structured marker sections`() {
        val legacyPlainText = "هذا مقطع قديم محفوظ كنص عادي قبل نظام الهوامش، لا يحتوي على أي وسوم ويجب أن يبقى كما هو دون تغيير."
        val legacySection = DocumentSection(
            id = "sec_legacy",
            userId = sampleProject.userId,
            projectId = sampleProject.id,
            title = "المقطع القديم",
            content = legacyPlainText,
            wordCount = 19L,
            footnoteAnchors = emptyList()
        )
        val structuredSection = DocumentSection(
            id = "sec_structured",
            userId = sampleProject.userId,
            projectId = sampleProject.id,
            title = "المقطع الموثّق",
            content = "هذا مقطع حديث موثق بهامش[[fn:fn_migrated]].",
            wordCount = 5L
        )
        val migratedFootnote = FootnoteRecord(
            id = "fn_migrated",
            footnoteId = "fn_migrated",
            userId = sampleProject.userId,
            projectId = sampleProject.id,
            sectionId = "sec_structured",
            anchorPosition = FootnoteAnchorPosition(0, 24, 0),
            renumberVersion = 1L,
            footnoteText = "تفصيل موثق",
            sourceId = "src_sanhuri",
            citedPage = 55L
        )

        // 1) Plain-text legacy section parses zero anchors and stays 100% identical
        assertTrue(FootnoteAnchorEngine.parseAnchors(legacySection.content).isEmpty())
        assertEquals(legacyPlainText, FootnoteAnchorEngine.stripMarkersForPlainReading(legacySection.content))

        // 2) Render legacy section in ManuscriptEditorModule -> displays exact plain text without losing content
        // 3) Then switch to structured section -> verify preview & clickable footnote marker open editor dialog
        val selectedIdState = androidx.compose.runtime.mutableStateOf("sec_legacy")
        composeRule.setContent {
            RasheedTheme {
                ManuscriptEditorModule(
                    project = sampleProject,
                    sections = listOf(legacySection, structuredSection),
                    revisions = emptyList(),
                    selectedSectionId = selectedIdState.value,
                    isBusy = false,
                    paragraphReviewState = com.example.ui.state.AiActionState.Idle,
                    onSelectSection = { if (it != null) selectedIdState.value = it },
                    onCreateSection = {},
                    onSaveSectionDraft = { _, _, _ -> },
                    onRequestParagraphReview = { _, _, _ -> },
                    onDecideSuggestion = { _, _, _, _, _ -> },
                    onRestoreRevision = { _, _ -> },
                    footnotes = listOf(migratedFootnote),
                    sources = listOf(sampleSourceSanhuri)
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText(legacyPlainText).assertIsDisplayed()
        composeRule.onNodeWithTag("manuscript_rendered_preview").assertDoesNotExist()

        // Switch to structured section
        composeRule.runOnUiThread { selectedIdState.value = "sec_structured" }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("manuscript_rendered_preview").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("footnote_marker_fn_migrated").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("confirm_save_footnote_button").assertIsDisplayed()
    }
}
