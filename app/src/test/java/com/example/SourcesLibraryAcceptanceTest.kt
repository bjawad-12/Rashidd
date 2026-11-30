package com.example

import android.content.Context
import android.net.Uri
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import com.example.data.ai.FirebaseRasheedAiService
import com.example.data.ai.ParagraphSuggestionResult
import com.example.data.ai.ProblematicReviewResult
import com.example.data.ai.RasheedAiService
import com.example.data.repository.ResearchRepository
import com.example.data.sources.LocalSourceStorage
import com.example.data.sources.SourceDocumentProcessor
import com.example.domain.model.AiAssistanceMode
import com.example.domain.model.AiInterventionLog
import com.example.domain.model.BibliographicFieldKeys
import com.example.domain.model.DegreeLevel
import com.example.domain.model.DisciplineCategory
import com.example.domain.model.DiscoveryMethod
import com.example.domain.model.DocumentSection
import com.example.domain.model.ExtractedGuideRule
import com.example.domain.model.ExtractedSourcePage
import com.example.domain.model.FieldOrigin
import com.example.domain.model.OutlineNode
import com.example.domain.model.ResearchLanguage
import com.example.domain.model.ResearchProject
import com.example.domain.model.ResearchSource
import com.example.domain.model.RevisionEntry
import com.example.domain.model.SourceCategory
import com.example.domain.model.SourceDuplicateDetector
import com.example.domain.model.SourceExtractionStatus
import com.example.domain.model.SourcePage
import com.example.domain.model.SourceRecord
import com.example.domain.model.SourceRole
import com.example.domain.model.SourceVerificationStatus
import com.example.domain.model.SupervisorNote
import com.example.domain.model.UniversityGuideDocument
import com.example.domain.model.UniversityGuideRule
import com.example.ui.screens.ManualSourceReviewDialog
import com.example.ui.screens.SourceDocumentViewerDialog
import com.example.ui.screens.SourcesRepositoryModule
import com.example.ui.state.UiState
import com.example.ui.state.WorkspaceViewModel
import com.example.ui.theme.RasheedTheme
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.font.PDType0Font
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import com.tom_roush.pdfbox.pdmodel.graphics.image.PDImageXObject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Ignore
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.awt.Color
import java.awt.Font
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import javax.imageio.ImageIO

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w800dp-h1600dp")
class SourcesLibraryAcceptanceTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var context: Context
    private lateinit var sourceStorage: LocalSourceStorage
    private lateinit var tempRootDir: File

    private val sampleProject = ResearchProject(
        id = "proj_sources_test",
        userId = "user_sources_test",
        title = "ضوابط الإثبات الإلكتروني في القانون التونسي والفقه الإسلامي",
        degreeLevel = DegreeLevel.MASTER.name,
        discipline = DisciplineCategory.COMPARATIVE.name,
        language = ResearchLanguage.ARABIC_FRENCH.name
    )

    private class PersistentFakeSourceRepository(
        db: FirebaseFirestore,
        auth: FirebaseAuth,
        private val project: ResearchProject
    ) : ResearchRepository(db, auth) {
        val recordsFlow = MutableStateFlow<List<SourceRecord>>(emptyList())
        val pagesFlow = MutableStateFlow<Map<String, List<SourcePage>>>(emptyMap())

        override fun observeProject(userId: String, projectId: String): Flow<ResearchProject?> =
            MutableStateFlow(project)

        override fun observeOutlineNodes(userId: String, projectId: String): Flow<List<OutlineNode>> =
            MutableStateFlow(emptyList())

        override fun observeSections(userId: String, projectId: String): Flow<List<DocumentSection>> =
            MutableStateFlow(emptyList())

        override fun observeRevisions(userId: String, projectId: String): Flow<List<RevisionEntry>> =
            MutableStateFlow(emptyList())

        override fun observeSources(userId: String, projectId: String): Flow<List<ResearchSource>> =
            MutableStateFlow(emptyList())

        override fun observeSourceRecords(userId: String, projectId: String): Flow<List<SourceRecord>> =
            recordsFlow

        override fun observeSourcePages(
            userId: String,
            projectId: String,
            sourceId: String
        ): Flow<List<SourcePage>> = pagesFlow.map { it[sourceId].orEmpty() }

        override fun observeSupervisorNotes(userId: String, projectId: String): Flow<List<SupervisorNote>> =
            MutableStateFlow(emptyList())

        override fun observeGuideRules(userId: String, projectId: String): Flow<List<UniversityGuideRule>> =
            MutableStateFlow(emptyList())

        override fun observeUniversityGuides(userId: String, projectId: String): Flow<List<UniversityGuideDocument>> =
            MutableStateFlow(emptyList())

        override fun observeExtractedGuideRules(userId: String, projectId: String): Flow<List<ExtractedGuideRule>> =
            MutableStateFlow(emptyList())

        override fun observeAiLogs(userId: String, projectId: String): Flow<List<AiInterventionLog>> =
            MutableStateFlow(emptyList())

        override suspend fun saveSourceRecord(
            userId: String,
            projectId: String,
            record: SourceRecord
        ): Result<String> {
            val id = record.resolvedSourceId().ifBlank { UUID.randomUUID().toString() }
            val saved = record.copy(id = id, sourceId = id, userId = userId, projectId = projectId)
            recordsFlow.value = recordsFlow.value.filterNot { it.resolvedSourceId() == id } + saved
            return Result.success(id)
        }

        override suspend fun saveSourcePages(
            userId: String,
            projectId: String,
            sourceId: String,
            pages: List<ExtractedSourcePage>,
            extractionMethod: String
        ): Result<Int> {
            val mapped = pages.map { p ->
                SourcePage(
                    id = p.pageNumber.toString(),
                    userId = userId,
                    projectId = projectId,
                    sourceId = sourceId,
                    pageNumber = p.pageNumber.toLong(),
                    text = p.text,
                    isOcr = p.isOcr,
                    extractionMethod = extractionMethod
                )
            }
            pagesFlow.value = pagesFlow.value + (sourceId to mapped)
            return Result.success(mapped.size)
        }

        override suspend fun updateSourceRecord(
            userId: String,
            projectId: String,
            record: SourceRecord
        ): Result<Unit> {
            val id = record.resolvedSourceId()
            recordsFlow.value = recordsFlow.value.map {
                if (it.resolvedSourceId() == id) record else it
            }
            return Result.success(Unit)
        }

        override suspend fun deleteSourceRecord(
            userId: String,
            projectId: String,
            sourceId: String
        ): Result<Unit> {
            recordsFlow.value = recordsFlow.value.filterNot { it.resolvedSourceId() == sourceId }
            pagesFlow.value = pagesFlow.value - sourceId
            return Result.success(Unit)
        }
    }

    private fun buildAiServiceForTests(
        metadataJson: String = """
            {
              "title": "Code des Obligations et des Contrats",
              "author": "Republique Tunisienne",
              "publisher": "Imprimerie Officielle",
              "publicationYear": "2023",
              "sourceCategory": "LEGISLATION",
              "language": "العربية والفرنسية",
              "subject": "القانون المدني التونسي"
            }
        """.trimIndent(),
        ocrPageText: String = "المادة الأولى: يثبت الالتزام بالكتابة الإلكترونية متى أمكن التعرف على مصدرها."
    ): FirebaseRasheedAiService {
        return FirebaseRasheedAiService(
            problematicInvoker = { "{}" },
            paragraphInvoker = { "{}" },
            imageOcrInvoker = { _, _, _ -> ocrPageText },
            pdfOcrInvoker = { """{"pages":[{"pageNumber":1,"text":"$ocrPageText"}]}""" },
            guideRulesInvoker = { """{"rules":[]}""" },
            sourceMetadataInvoker = { metadataJson },
            retryBackoffMs = emptyList()
        )
    }

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        context = ApplicationProvider.getApplicationContext()
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context)
        }
        PDFBoxResourceLoader.init(context)
        tempRootDir = File(context.filesDir, "test_sources_root_${UUID.randomUUID().toString().take(8)}").apply {
            mkdirs()
        }
        sourceStorage = LocalSourceStorage(tempRootDir)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
        tempRootDir.deleteRecursively()
    }

    @Test
    fun `1 - Path A text PDF saves locally without overwriting and extracts page boundaries without OCR`() =
        runTest(testDispatcher) {
            val pdfBytes = createRealTextPdf(
                listOf(
                    "Page 1: Code des Obligations et des Contrats - Article 453 bis on electronic signature.",
                    "Page 2: Law 2000-83 concerning electronic commerce and digital evidence reliability."
                )
            )
            val sourceId = "src_pdf_${UUID.randomUUID().toString().take(6)}"
            val stored = sourceStorage.saveBytes(
                sourceId = sourceId,
                originalFileName = "contracts_law.pdf",
                mimeType = LocalSourceStorage.MIME_PDF,
                bytes = pdfBytes
            )

            // Verify storage under filesDir/sources/{sourceId}/original.pdf
            assertTrue(stored.file.exists())
            assertEquals("original.pdf", stored.file.name)
            assertEquals(sourceId, stored.file.parentFile?.name)
            assertEquals("sources", stored.file.parentFile?.parentFile?.name)
            assertEquals(LocalSourceStorage.sha256Hex(pdfBytes), stored.fileHash)

            // Non-overwrite invariant
            var overwriteRejected = false
            try {
                sourceStorage.saveBytes(
                    sourceId = sourceId,
                    originalFileName = "contracts_law.pdf",
                    mimeType = LocalSourceStorage.MIME_PDF,
                    bytes = pdfBytes
                )
            } catch (_: IllegalStateException) {
                overwriteRejected = true
            }
            assertTrue("LocalSourceStorage must refuse to overwrite existing original file", overwriteRejected)

            // Extraction preserves page boundaries
            val ai = buildAiServiceForTests()
            val processor = SourceDocumentProcessor(context, sourceStorage, ai)
            val outcome = processor.extractText(stored).getOrThrow()

            assertEquals(2, outcome.pageCount)
            assertEquals(2, outcome.pages.size)
            assertFalse(outcome.hasOcrPages)
            assertTrue(outcome.pages.all { !it.isOcr })
            assertEquals(1, outcome.pages[0].pageNumber)
            assertTrue(outcome.pages[0].text.contains("Article 453 bis"))
            assertEquals(2, outcome.pages[1].pageNumber)
            assertTrue(outcome.pages[1].text.contains("Law 2000-83"))

            // Gemini metadata extraction from first pages
            val metadata = ai.extractSourceMetadata(
                project = sampleProject,
                fileName = stored.originalFileName,
                firstPagesText = outcome.firstPagesPreview()
            ).getOrThrow()
            assertEquals("Code des Obligations et des Contrats", metadata.title)
            assertEquals(SourceCategory.LEGISLATION, metadata.sourceCategory)
        }

    @Test
    fun `2 - Path A DOCX reuses DocxTextExtractor and extracts text preserving page boundaries`() =
        runTest(testDispatcher) {
            val docxBytes = createRealDocx(
                pageOneParagraphs = listOf("مقدمة في أصول الفقه المالكي", "تأليف الإمام الشاطبي في الموافقات"),
                pageTwoParagraphs = listOf("الباب الثاني: في المقاصد الشرعية واعتبار المآلات")
            )
            val stored = sourceStorage.saveBytes(
                sourceId = "src_docx_${UUID.randomUUID().toString().take(6)}",
                originalFileName = "muwafaqat.docx",
                mimeType = LocalSourceStorage.MIME_DOCX,
                bytes = docxBytes
            )
            assertEquals("original.docx", stored.file.name)

            val processor = SourceDocumentProcessor(context, sourceStorage, buildAiServiceForTests())
            val outcome = processor.extractText(stored).getOrThrow()

            assertEquals(2, outcome.pageCount)
            assertFalse(outcome.hasOcrPages)
            assertTrue(outcome.pages.all { !it.isOcr })
            assertTrue(outcome.pages[0].text.contains("الشاطبي"))
            assertTrue(outcome.pages[1].text.contains("المقاصد"))
        }

    @Test
    fun `3 - Path A scanned PDF marks OCR pages and viewer renders OCR verification warning`() =
        runTest(testDispatcher) {
            val scanImg = renderSampleImageBytes(listOf("Article 1: Electronic signature legal validity"))
            val scannedPdf = createRealScannedImageOnlyPdf(listOf(scanImg))
            val stored = sourceStorage.saveBytes(
                sourceId = "src_scan_${UUID.randomUUID().toString().take(6)}",
                originalFileName = "scanned_ruling.pdf",
                mimeType = LocalSourceStorage.MIME_PDF,
                bytes = scannedPdf
            )

            val ai = buildAiServiceForTests(
                ocrPageText = "حكم قضائي رقم 124: قبول الدليل الرقمي متى استوفى شروط السلامة."
            )
            val processor = SourceDocumentProcessor(
                appContext = context,
                storage = sourceStorage,
                aiService = ai,
                pdfPageBitmapRenderer = { listOf(scanImg) }
            )

            val outcome = processor.extractText(stored).getOrThrow()
            assertTrue(outcome.hasOcrPages)
            assertEquals(1, outcome.pages.size)
            assertTrue(outcome.pages[0].isOcr)

            val ocrSource = SourceRecord(
                id = stored.sourceId,
                sourceId = stored.sourceId,
                userId = sampleProject.userId,
                projectId = sampleProject.id,
                discoveryMethod = DiscoveryMethod.UPLOADED_FILE.name,
                title = "حكم محكمة التعقيب",
                author = "محكمة التعقيب التونسية",
                extractionStatus = SourceExtractionStatus.NEEDS_VERIFICATION.wireValue,
                hasOcrPages = true
            )
            val ocrPages = listOf(
                SourcePage(
                    id = "1",
                    userId = sampleProject.userId,
                    projectId = sampleProject.id,
                    sourceId = stored.sourceId,
                    pageNumber = 1L,
                    text = outcome.pages[0].text,
                    isOcr = true,
                    extractionMethod = outcome.method.labelAr
                )
            )

            composeRule.setContent {
                RasheedTheme {
                    SourceDocumentViewerDialog(
                        source = ocrSource,
                        pagesState = UiState.Success(ocrPages),
                        isBusy = false,
                        onUpdateNotes = {},
                        onDismiss = {}
                    )
                }
            }

            composeRule.onNodeWithTag("ocr_verification_banner").assertIsDisplayed()
        }

    @Test
    fun `4 - Path B manual entry writes no local file, calls no AI extraction, and review shows MANUAL_ENTRY notice`() =
        runTest(testDispatcher) {
            var aiCallsCount = 0
            val spyAi = object : RasheedAiService {
                override suspend fun reviewProblematic(project: ResearchProject): Result<ProblematicReviewResult> {
                    aiCallsCount++
                    return Result.failure(UnsupportedOperationException())
                }

                override suspend fun reviewParagraph(
                    project: ResearchProject,
                    sectionTitle: String,
                    originalParagraph: String,
                    mode: AiAssistanceMode
                ): Result<ParagraphSuggestionResult> {
                    aiCallsCount++
                    return Result.failure(UnsupportedOperationException())
                }

                override suspend fun extractSourceMetadata(
                    project: ResearchProject,
                    fileName: String,
                    firstPagesText: String
                ): Result<com.example.data.ai.ExtractedSourceMetadata> {
                    aiCallsCount++
                    return Result.failure(UnsupportedOperationException())
                }
            }

            val repo = PersistentFakeSourceRepository(
                FirebaseFirestore.getInstance(),
                FirebaseAuth.getInstance(),
                sampleProject
            )
            val processor = SourceDocumentProcessor(context, sourceStorage, spyAi)
            val vm = WorkspaceViewModel(
                repository = repo,
                aiService = spyAi,
                currentUserId = sampleProject.userId,
                projectId = sampleProject.id,
                localSourceStorage = sourceStorage,
                sourceDocumentProcessor = processor
            )

            val manualRecord = SourceRecord(
                userId = sampleProject.userId,
                projectId = sampleProject.id,
                discoveryMethod = DiscoveryMethod.MANUAL_ENTRY.name,
                author = "د. السنهوري",
                title = "الوسيط في شرح القانون المدني",
                publisher = "دار إحياء التراث العربي",
                publicationYear = "1952",
                sourceType = SourceCategory.LEGAL_BOOK.name,
                sourceUrl = "https://archive.example/waseet",
                manualExcerpt = "العقد شريعة المتعاقدين، فلا يجوز نقضه ولا تعديله إلا باتفاق الطرفين.",
                manualExcerptPage = 625L,
                extractionStatus = SourceExtractionStatus.NOT_APPLICABLE.wireValue,
                originalFilePath = null,
                collections = listOf("القانون المدني"),
                tags = listOf("العقد")
            )

            vm.saveNewSourceRecord(manualRecord)
            advanceUntilIdle()

            assertEquals(0, aiCallsCount)
            val savedFilesUnderSources = File(tempRootDir, "sources").listFiles()?.toList().orEmpty()
            assertTrue("Path B manual entry must not write any files under filesDir/sources/", savedFilesUnderSources.isEmpty())

            val storedRecord = repo.recordsFlow.value.single()
            assertEquals(DiscoveryMethod.MANUAL_ENTRY, storedRecord.discoveryMethodEnum())
            assertNull(storedRecord.originalFilePath)
            assertEquals(SourceExtractionStatus.NOT_APPLICABLE, storedRecord.extractionStatusEnum())

            composeRule.setContent {
                RasheedTheme {
                    ManualSourceReviewDialog(
                        source = storedRecord,
                        onEditSource = {},
                        onDismiss = {}
                    )
                }
            }

            composeRule.onNodeWithTag("manual_entry_notice_banner").assertIsDisplayed()
        }

    @Test
    fun `5 - SourceRecord model defaults sourceRole to GENERAL_REFERENCE and supports role updates and all 10 categories`() {
        val defaultRecord = SourceRecord(
            title = "رسالة ماجستير حول التعاقد الإلكتروني",
            author = "باحث جامعي"
        )
        assertEquals(SourceRole.GENERAL_REFERENCE, defaultRecord.sourceRoleEnum())
        assertEquals(10, SourceCategory.entries.size)

        val asPreviousStudy = defaultRecord.withRole(SourceRole.PREVIOUS_STUDY)
        assertEquals(SourceRole.PREVIOUS_STUDY, asPreviousStudy.sourceRoleEnum())

        val asTheoretical = asPreviousStudy.copy(sourceRole = SourceRole.THEORETICAL_FRAMEWORK.name)
        assertEquals(SourceRole.THEORETICAL_FRAMEWORK, asTheoretical.sourceRoleEnum())

        val asPrimary = asTheoretical.withRole(SourceRole.PRIMARY_SOURCE)
        assertEquals(SourceRole.PRIMARY_SOURCE, asPrimary.sourceRoleEnum())
    }

    @Test
    fun `6 - Pure duplicate detection matches normalized title and author across paths and fileHash for uploaded files`() {
        val existingManual = SourceRecord(
            id = "s1",
            sourceId = "s1",
            discoveryMethod = DiscoveryMethod.MANUAL_ENTRY.name,
            title = "بداية المجتهد ونهاية المقتصد",
            author = "ابن رشد",
            collections = listOf("الفقه المالكي"),
            tags = listOf("البيوع"),
            readingNotes = "ملاحظة قديمة"
        )
        val existingUploaded = SourceRecord(
            id = "s2",
            sourceId = "s2",
            discoveryMethod = DiscoveryMethod.UPLOADED_FILE.name,
            title = "الموافقات",
            author = "إبراهيم الشاطبي",
            fileHash = "deadbeef1234"
        )

        // Normalized Arabic check (hamza / diacritics variants) across paths
        val titleAuthorDup = SourceDuplicateDetector.checkDuplicates(
            candidateTitle = "بِدَايَةُ المُجْتَهِدِ ونهاية المقتصد!",
            candidateAuthor = "إبن رشد",
            candidateFileHash = "new_hash",
            discoveryMethod = DiscoveryMethod.UPLOADED_FILE,
            existingSources = listOf(existingManual, existingUploaded)
        )
        assertTrue(titleAuthorDup.isDuplicate)
        assertTrue(titleAuthorDup.matches.first().matchedByTitleAndAuthor)
        assertEquals("s1", titleAuthorDup.matches.first().existingSource.resolvedSourceId())

        // File hash match for Path A even with different filename/title
        val hashDup = SourceDuplicateDetector.checkDuplicates(
            candidateTitle = "نسخة مصورة غير معنونة",
            candidateAuthor = "غير محدد",
            candidateFileHash = "DEADBEEF1234",
            discoveryMethod = DiscoveryMethod.UPLOADED_FILE,
            existingSources = listOf(existingManual, existingUploaded)
        )
        assertTrue(hashDup.isDuplicate)
        assertTrue(hashDup.matches.first().matchedByFileHash)
        assertEquals("s2", hashDup.matches.first().existingSource.resolvedSourceId())

        // Non-destructive merge combines collections, tags, and notes
        val merged = SourceDuplicateDetector.mergeRecords(
            existing = existingManual,
            incoming = SourceRecord(
                id = "s3",
                title = existingManual.title,
                author = existingManual.author,
                publisher = "دار السلام",
                collections = listOf("الفقه المالكي", "مصادر أولية"),
                tags = listOf("العقود"),
                readingNotes = "ملاحظة جديدة"
            )
        )
        assertEquals("دار السلام", merged.publisher)
        assertEquals(listOf("الفقه المالكي", "مصادر أولية"), merged.collections)
        assertEquals(listOf("البيوع", "العقود"), merged.tags)
        assertTrue(merged.readingNotes.orEmpty().contains("ملاحظة قديمة"))
        assertTrue(merged.readingNotes.orEmpty().contains("ملاحظة جديدة"))
    }

    @Test
    fun `7 - SourcesRepositoryModule renders two equal entry buttons and saves manual entry through UI`() {
        val repo = PersistentFakeSourceRepository(
            FirebaseFirestore.getInstance(),
            FirebaseAuth.getInstance(),
            sampleProject
        )
        val savedRecords = mutableListOf<SourceRecord>()

        composeRule.setContent {
            RasheedTheme {
                SourcesRepositoryModule(
                    project = sampleProject,
                    sources = savedRecords,
                    isBusy = false,
                    isProcessingSourceFile = false,
                    pendingUploadedDraft = null,
                    selectedViewerSourceId = null,
                    selectedSourcePagesState = UiState.Success(emptyList()),
                    onUploadSourceFile = {},
                    onCancelUploadedDraft = {},
                    onCheckDuplicate = { title, author, hash, method ->
                        SourceDuplicateDetector.checkDuplicates(title, author, hash, method, savedRecords)
                    },
                    onSaveNewSource = { rec, _, _, done ->
                        savedRecords.add(rec.copy(id = "manual_ui_1", sourceId = "manual_ui_1"))
                        done()
                    },
                    onMergeDuplicate = { _, _, _, _, _ -> },
                    onUpdateSource = {},
                    onDeleteSource = {},
                    onOpenSourceViewer = {}
                )
            }
        }

        // Both entry paths exist equally
        composeRule.onNodeWithTag("entry_upload_source_button").assertIsDisplayed()
        composeRule.onNodeWithTag("entry_manual_source_button").assertIsDisplayed()

        // Open manual entry form and save a source
        composeRule.onNodeWithTag("entry_manual_source_button").performClick()
        composeRule.onNodeWithTag("manual_entry_form_card").assertIsDisplayed()
        composeRule.onNodeWithTag("source_form_title_input")
            .performScrollTo()
            .performTextReplacement("أصول القانون المقارن")
        composeRule.onNodeWithTag("source_form_author_input")
            .performScrollTo()
            .performTextReplacement("د. عبد الرزاق السنهوري")
        composeRule.onNodeWithTag("save_manual_source_button")
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()

        assertEquals(1, savedRecords.size)
        assertEquals("أصول القانون المقارن", savedRecords.first().title)
        assertEquals(DiscoveryMethod.MANUAL_ENTRY, savedRecords.first().discoveryMethodEnum())
        assertEquals(SourceRole.GENERAL_REFERENCE, savedRecords.first().sourceRoleEnum())
        assertEquals(FieldOrigin.RESEARCHER_EDITED.name, savedRecords.first().fieldOrigins[BibliographicFieldKeys.TITLE])
    }

    @Test
    @Ignore("requires real Firebase config")
    fun `8 - Live Firestore persistence of SourceRecord and SourcePage subcollection`() {
        // Placeholder requiring real google-services.json and live Firebase Auth + Firestore runtime.
    }

    // --- Test Fixture Helpers ---

    private fun createRealTextPdf(pagesText: List<String>): ByteArray {
        val fontFile = File("/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf")
        PDDocument().use { doc ->
            val font = if (fontFile.exists()) {
                PDType0Font.load(doc, fontFile)
            } else {
                PDType1Font.HELVETICA
            }
            for (text in pagesText) {
                val page = PDPage(PDRectangle.A4)
                doc.addPage(page)
                PDPageContentStream(doc, page).use { cs ->
                    cs.beginText()
                    cs.setFont(font, 11f)
                    cs.newLineAtOffset(50f, 760f)
                    cs.showText(text)
                    cs.endText()
                }
            }
            val out = ByteArrayOutputStream()
            doc.save(out)
            return out.toByteArray()
        }
    }

    private fun createRealScannedImageOnlyPdf(pagePngBytes: List<ByteArray>): ByteArray {
        PDDocument().use { doc ->
            for ((idx, imgBytes) in pagePngBytes.withIndex()) {
                val page = PDPage(PDRectangle.A4)
                doc.addPage(page)
                val pdImg = PDImageXObject.createFromByteArray(doc, imgBytes, "scan_${idx + 1}.png")
                PDPageContentStream(doc, page).use { cs ->
                    cs.drawImage(pdImg, 40f, 380f, 500f, 340f)
                }
            }
            val out = ByteArrayOutputStream()
            doc.save(out)
            return out.toByteArray()
        }
    }

    private fun createRealDocx(
        pageOneParagraphs: List<String>,
        pageTwoParagraphs: List<String>
    ): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            zip.putNextEntry(ZipEntry("[Content_Types].xml"))
            zip.write(
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                <Types xmlns="http://schemas.openxmlformats.org/package/2006/contenttypes">
                    <Default Extension="xml" ContentType="application/xml"/>
                    <Override PartName="/word/document.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml"/>
                </Types>""".trimIndent().toByteArray(Charsets.UTF_8)
            )
            zip.closeEntry()

            val p1Xml = pageOneParagraphs.joinToString("\n") { p ->
                "<w:p><w:r><w:t>${escapeXml(p)}</w:t></w:r></w:p>"
            }
            val p2Xml = pageTwoParagraphs.joinToString("\n") { p ->
                "<w:p><w:r><w:t>${escapeXml(p)}</w:t></w:r></w:p>"
            }
            val docXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                <w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
                    <w:body>
                        $p1Xml
                        <w:p><w:r><w:br w:type="page"/></w:r></w:p>
                        $p2Xml
                    </w:body>
                </w:document>""".trimIndent()

            zip.putNextEntry(ZipEntry("word/document.xml"))
            zip.write(docXml.toByteArray(Charsets.UTF_8))
            zip.closeEntry()
        }
        return out.toByteArray()
    }

    private fun escapeXml(s: String): String = s
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")

    private fun renderSampleImageBytes(lines: List<String>): ByteArray {
        val width = 800
        val height = 400
        val image = BufferedImage(width, height, BufferedImage.TYPE_INT_RGB)
        val g = image.createGraphics()
        try {
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON)
            g.color = Color.WHITE
            g.fillRect(0, 0, width, height)
            g.color = Color.BLACK
            g.font = Font("SansSerif", Font.PLAIN, 24)
            var y = 80
            for (line in lines) {
                g.drawString(line, 40, y)
                y += 60
            }
        } finally {
            g.dispose()
        }
        val out = ByteArrayOutputStream()
        ImageIO.write(image, "png", out)
        return out.toByteArray()
    }
}
