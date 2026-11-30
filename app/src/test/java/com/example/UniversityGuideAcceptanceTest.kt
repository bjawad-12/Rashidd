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
import com.example.data.ai.ExtractedRuleCandidate
import com.example.data.ai.FirebaseRasheedAiService
import com.example.data.ai.GuideRuleExtractionResult
import com.example.data.ai.ParagraphSuggestionResult
import com.example.data.ai.ProblematicReviewResult
import com.example.data.ai.RasheedAiService
import com.example.data.guides.ArabicOcrCapability
import com.example.data.guides.GuideDocumentProcessor
import com.example.data.guides.LocalGuideStorage
import com.example.data.guides.TextExtractionMethod
import com.example.data.repository.ResearchRepository
import com.example.domain.model.AiAssistanceMode
import com.example.domain.model.AiInterventionLog
import com.example.domain.model.DegreeLevel
import com.example.domain.model.DisciplineCategory
import com.example.domain.model.DocumentSection
import com.example.domain.model.ExtractedGuidePage
import com.example.domain.model.ExtractedGuideRule
import com.example.domain.model.ExtractedRuleCategory
import com.example.domain.model.GuideConflictDetector
import com.example.domain.model.GuideExtractionStatus
import com.example.domain.model.GuideScope
import com.example.domain.model.OutlineNode
import com.example.domain.model.ResearchLanguage
import com.example.domain.model.ResearchProject
import com.example.domain.model.ResearchSource
import com.example.domain.model.RevisionEntry
import com.example.domain.model.RuleApprovalStatus
import com.example.domain.model.RuleConfidence
import com.example.domain.model.SupervisorNote
import com.example.domain.model.UniversityGuideDocument
import com.example.domain.model.UniversityGuideRule
import com.example.ui.screens.UniversityGuideModule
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
import org.junit.Assert.assertTrue
import org.junit.Before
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
class UniversityGuideAcceptanceTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var context: Context
    private lateinit var storage: LocalGuideStorage
    private lateinit var tempGuideDir: File

    private val sampleProject = ResearchProject(
        id = "proj_guide_test",
        userId = "user_guide_test",
        title = "أثر التحول الرقمي على المسؤولية الإدارية",
        degreeLevel = DegreeLevel.MASTER.name,
        discipline = DisciplineCategory.LAW.name,
        university = "جامعة الزيتونة",
        college = "كلية الحقوق والعلوم السياسية",
        department = "قسم القانون العام",
        language = ResearchLanguage.ARABIC.name
    )

    private class PersistentFakeGuideStore(
        db: FirebaseFirestore,
        auth: FirebaseAuth,
        private val project: ResearchProject
    ) : ResearchRepository(db, auth) {
        val guidesFlow = MutableStateFlow<List<UniversityGuideDocument>>(emptyList())
        val rulesFlow = MutableStateFlow<List<ExtractedGuideRule>>(emptyList())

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

        override fun observeSupervisorNotes(userId: String, projectId: String): Flow<List<SupervisorNote>> =
            MutableStateFlow(emptyList())

        override fun observeGuideRules(userId: String, projectId: String): Flow<List<UniversityGuideRule>> =
            MutableStateFlow(emptyList())

        override fun observeAiLogs(userId: String, projectId: String): Flow<List<AiInterventionLog>> =
            MutableStateFlow(emptyList())

        override fun observeUniversityGuides(userId: String, projectId: String): Flow<List<UniversityGuideDocument>> =
            guidesFlow

        override fun observeExtractedGuideRules(userId: String, projectId: String): Flow<List<ExtractedGuideRule>> =
            rulesFlow

        override fun observeRulesForGuide(userId: String, projectId: String, guideId: String): Flow<List<ExtractedGuideRule>> =
            rulesFlow.map { list -> list.filter { it.guideId == guideId } }

        override suspend fun createGuideDocument(
            userId: String,
            projectId: String,
            guide: UniversityGuideDocument
        ): Result<String> {
            val gId = guide.resolvedGuideId()
            guidesFlow.value = guidesFlow.value.filterNot { it.resolvedGuideId() == gId } + guide.copy(id = gId, guideId = gId)
            return Result.success(gId)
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
            guidesFlow.value = guidesFlow.value.map { doc ->
                if (doc.resolvedGuideId() == guideId) {
                    doc.copy(
                        extractionStatus = extractionStatus.name,
                        pageCount = pageCount ?: doc.pageCount,
                        extractedText = extractedText ?: doc.extractedText,
                        statusMessage = statusMessage ?: doc.statusMessage
                    )
                } else doc
            }
            return Result.success(Unit)
        }

        override suspend fun saveExtractedGuideRules(
            userId: String,
            projectId: String,
            guide: UniversityGuideDocument,
            candidates: List<ExtractedRuleCandidate>
        ): Result<Int> {
            val guideId = guide.resolvedGuideId()
            val remaining = rulesFlow.value.filterNot { it.guideId == guideId && !it.manualEntry }
            val created = candidates.mapIndexed { idx, candidate ->
                ExtractedGuideRule(
                    id = "rule_${guideId}_${idx + 1}",
                    userId = userId,
                    projectId = projectId,
                    guideId = guideId,
                    guideTitle = guide.title,
                    issuingInstitution = guide.issuingInstitution,
                    versionOrDate = guide.versionOrDate,
                    ruleText = candidate.ruleText,
                    category = candidate.category.name,
                    sourcePage = candidate.sourcePage.toLong().coerceAtLeast(1L),
                    sourceExcerpt = candidate.sourceExcerpt,
                    confidence = candidate.confidence.name,
                    researcherApproval = RuleApprovalStatus.PENDING.name,
                    manualEntry = false
                )
            }
            rulesFlow.value = remaining + created
            return Result.success(created.size)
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
            val id = "manual_${UUID.randomUUID().toString().take(8)}"
            val rule = ExtractedGuideRule(
                id = id,
                userId = userId,
                projectId = projectId,
                guideId = guide.resolvedGuideId(),
                guideTitle = guide.title,
                issuingInstitution = guide.issuingInstitution,
                versionOrDate = guide.versionOrDate,
                ruleText = ruleText.trim(),
                category = category.name,
                sourcePage = sourcePage.toLong().coerceAtLeast(1L),
                sourceExcerpt = sourceExcerpt.trim(),
                confidence = RuleConfidence.HIGH.name,
                researcherApproval = if (approvedImmediately) RuleApprovalStatus.APPROVED.name else RuleApprovalStatus.PENDING.name,
                manualEntry = true
            )
            rulesFlow.value = rulesFlow.value + rule
            return Result.success(id)
        }

        override suspend fun updateGuideRuleApproval(
            userId: String,
            projectId: String,
            guideId: String,
            ruleId: String,
            approval: RuleApprovalStatus
        ): Result<Unit> {
            rulesFlow.value = rulesFlow.value.map { r ->
                if (r.guideId == guideId && r.id == ruleId) r.copy(researcherApproval = approval.name) else r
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
            rulesFlow.value = rulesFlow.value.map { r ->
                if (r.guideId == guideId && r.id == ruleId) {
                    r.copy(
                        ruleText = ruleText.trim(),
                        category = category.name,
                        sourcePage = sourcePage.toLong().coerceAtLeast(1L),
                        sourceExcerpt = sourceExcerpt.trim(),
                        researcherApproval = approval.name
                    )
                } else r
            }
            return Result.success(Unit)
        }

        override suspend fun deleteGuideDocument(userId: String, projectId: String, guideId: String): Result<Unit> {
            guidesFlow.value = guidesFlow.value.filterNot { it.resolvedGuideId() == guideId }
            rulesFlow.value = rulesFlow.value.filterNot { it.guideId == guideId }
            return Result.success(Unit)
        }
    }

    private fun buildAiServiceForTests(): FirebaseRasheedAiService {
        val sampleStructuredRulesJson = """
            {
              "statusMessage": "تم استخراج القواعد التنظيمية بنجاح من صفحات الدليل.",
              "rules": [
                {
                  "ruleText": "يُكتب متن الرسالة بخط Simplified Arabic بحجم 14 نقطة وبخط Times New Roman بحجم 12 للغة الأجنبية.",
                  "category": "fonts",
                  "sourcePage": 1,
                  "sourceExcerpt": "المتن بخط Simplified Arabic مقاس 14",
                  "confidence": "high"
                },
                {
                  "ruleText": "تُضبط هوامش الصفحة بمقدار 2.5 سم من الأعلى والأسفل و3 سم من اليمين و2.5 سم من اليسار.",
                  "category": "margins",
                  "sourcePage": 1,
                  "sourceExcerpt": "الهوامش 2.5 سم علوي وسفلي و3 سم أيمن",
                  "confidence": "high"
                },
                {
                  "ruleText": "يكون ترقيم الحواشي مستقلاً لكل صفحة ويوضع أسفل الصفحة بحجم خط 12.",
                  "category": "footnotes",
                  "sourcePage": 2,
                  "sourceExcerpt": "ترقيم الحواشي يتجدد لكل صفحة أسفل الصفحة",
                  "confidence": "high"
                },
                {
                  "ruleText": "يُشترط ألا تقل رسالة الماجستير عن 100 صفحة وألا تتجاوز 200 صفحة.",
                  "category": "page-limit",
                  "sourcePage": 2,
                  "sourceExcerpt": "حجم الرسالة بين 100 و 200 صفحة",
                  "confidence": "medium"
                },
                {
                  "ruleText": "تُرتب قائمة المراجع ترتيباً ألفبائياً حسب اسم الشهرة أو اللقب دون احتساب أل التعريف.",
                  "category": "bibliography",
                  "sourcePage": 3,
                  "sourceExcerpt": "ترتب المراجع ألفبائياً بعد تجريد أل التعريف",
                  "confidence": "high"
                }
              ]
            }
        """.trimIndent()

        return FirebaseRasheedAiService(
            imageOcrInvoker = { bytes, mimeType, page ->
                if (bytes.isEmpty()) throw IllegalStateException("Empty image")
                "نص مستخرج بصرياً ($mimeType - صفحة $page): يجب كتابة المتن بخط Simplified Arabic حجم 14 والالتزام بهوامش 2.5 سم وترقيم الحواشي لكل صفحة."
            },
            pdfOcrInvoker = { bytes ->
                if (bytes.isEmpty()) throw IllegalStateException("Empty PDF")
                """
                    {
                      "pages": [
                        {
                          "pageNumber": 1,
                          "text": "دليل الرسائل العلمية - صفحة 1: يكتب المتن بخط Simplified Arabic بحجم 14 نقطة وتضبط الهوامش 2.5 سم."
                        },
                        {
                          "pageNumber": 2,
                          "text": "صفحة 2: يجدد ترقيم الحواشي أسفل كل صفحة مستقلاً وتودع 4 نسخ ورقية ونسخة رقمية."
                        }
                      ]
                    }
                """.trimIndent()
            },
            guideRulesInvoker = { prompt ->
                assertTrue(prompt.isNotBlank())
                sampleStructuredRulesJson
            }
        )
    }

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        context = ApplicationProvider.getApplicationContext()
        PDFBoxResourceLoader.init(context)
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context)
        }
        tempGuideDir = File(context.filesDir, "guides").apply { deleteRecursively() }
        storage = LocalGuideStorage(context)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
        tempGuideDir.deleteRecursively()
    }

    @Test
    fun `1 Text PDF - extracts embedded text preserving page boundaries, prevents overwrite, reviews 2 approve 1 reject 1 edit 1 manual, and persists across restart`() =
        runTest(testDispatcher) {
            val pdfBytes = createRealMultiPageTextPdf(
                listOf(
                    "University Research Guide - Page 1\nSection 1 Fonts and Margins: Arabic text size 14 Simplified Arabic, margins 2.5 cm top/bottom, 3 cm right.",
                    "Page 2 Citations and Page Limits\nFootnotes reset per page at bottom size 12. Master thesis length between 100 and 200 pages.",
                    "Page 3 Bibliography and Defense\nBibliography ordered alphabetically. Submit 4 printed copies and 1 PDF before defense."
                )
            )

            val stored = storage.saveBytes(
                guideId = "guide_pdf_text",
                originalFileName = "university_guide_2025.pdf",
                mimeType = LocalGuideStorage.MIME_PDF,
                bytes = pdfBytes
            )
            assertTrue(stored.file.exists())
            assertTrue(stored.file.absolutePath.endsWith("guides/guide_pdf_text/original.pdf"))

            // Non-overwrite guarantee: saving again with same guideId must fail cleanly without touching file
            val overwriteAttempt = runCatching {
                storage.saveBytes("guide_pdf_text", "duplicate.pdf", LocalGuideStorage.MIME_PDF, byteArrayOf(1, 2, 3))
            }
            assertTrue(overwriteAttempt.isFailure)
            assertEquals(pdfBytes.size.toLong(), stored.file.length())

            val aiService = buildAiServiceForTests()
            val processor = GuideDocumentProcessor(context, storage, aiService)

            val extractionOutcome = processor.extractText(stored).getOrThrow()
            assertEquals(TextExtractionMethod.PDFBOX_TEXT, extractionOutcome.method)
            assertEquals(3, extractionOutcome.pageCount)
            assertFalse(extractionOutcome.partial)
            assertTrue(extractionOutcome.combinedText.contains("[صفحة 1]"))
            assertTrue(extractionOutcome.combinedText.contains("[صفحة 2]"))
            assertTrue(extractionOutcome.combinedText.contains("[صفحة 3]"))
            println("ACCEPT_TEXT_PDF_LENGTH=${extractionOutcome.combinedText.length}")
            println("ACCEPT_TEXT_PDF_EXCERPT=${extractionOutcome.combinedText.replace('\n', ' ').take(180)}")

            val store = PersistentFakeGuideStore(FirebaseFirestore.getInstance(), FirebaseAuth.getInstance(), sampleProject)
            val vm1 = WorkspaceViewModel(store, aiService, "user_guide_test", "proj_guide_test", null, storage, processor)

            vm1.processStoredGuide(
                project = sampleProject,
                stored = stored,
                title = "دليل جامعة الزيتونة الموحد",
                issuingInstitution = "عمادة البحث العلمي - جامعة الزيتونة",
                guideScope = GuideScope.UNIVERSITY,
                versionOrDate = "إصدار 2025"
            )
            advanceUntilIdle()

            val docsAfterUpload = store.guidesFlow.value
            assertEquals(1, docsAfterUpload.size)
            val savedDoc = docsAfterUpload.first()
            assertEquals(GuideExtractionStatus.REVIEWING, savedDoc.statusEnum())
            assertEquals(3L, savedDoc.pageCount)
            assertNotNull(savedDoc.extractedText)

            val extractedRules = store.rulesFlow.value
            assertEquals(5, extractedRules.size)
            assertTrue(extractedRules.all { it.approvalEnum() == RuleApprovalStatus.PENDING })
            assertEquals(listOf(1L, 1L, 2L, 2L, 3L), extractedRules.map { it.sourcePage })

            // Approve 2, reject 1, edit 1 (stays binding when approved after edit), add 1 manual rule
            vm1.approveGuideRule(extractedRules[0])
            vm1.approveGuideRule(extractedRules[1])
            vm1.rejectGuideRule(extractedRules[3])
            vm1.editGuideRule(
                rule = extractedRules[2],
                newRuleText = "ترقم الحواشي أوتوماتيكياً أسفل كل صفحة بصورة مستقلة مع وضع الأرقام بين قوسين.",
                newCategory = ExtractedRuleCategory.FOOTNOTES,
                sourcePage = 2,
                sourceExcerpt = "ترقيم الحواشي لكل صفحة بين قوسين"
            )
            vm1.addManualGuideRule(
                targetGuide = savedDoc,
                manualGuideTitle = savedDoc.title,
                manualIssuingInstitution = savedDoc.issuingInstitution,
                guideScope = GuideScope.UNIVERSITY,
                ruleText = "يلتزم الباحث بإيداع نسخة إلكترونية بصيغة PDF مرفقة بمحضر المناقشة.",
                category = ExtractedRuleCategory.SUBMISSION,
                sourcePage = 4,
                sourceExcerpt = "إيداع نسخة PDF بعد المناقشة",
                approvedImmediately = true
            )
            advanceUntilIdle()

            // Simulate app restart with a fresh ViewModel reading from the same persistent repository
            val vmRestarted = WorkspaceViewModel(store, aiService, "user_guide_test", "proj_guide_test", null, storage, processor)
            val persistedGuides = store.guidesFlow.value
            val persistedRules = store.rulesFlow.value

            assertEquals(1, persistedGuides.size)
            assertEquals(6, persistedRules.size)
            assertEquals(3, persistedRules.count { it.approvalEnum() == RuleApprovalStatus.APPROVED })
            assertEquals(1, persistedRules.count { it.approvalEnum() == RuleApprovalStatus.REJECTED })
            assertEquals(2, persistedRules.count { it.approvalEnum() == RuleApprovalStatus.PENDING })
            assertTrue(
                persistedRules.any {
                    it.id == extractedRules[2].id &&
                        it.ruleText.contains("بين قوسين")
                }
            )
            assertTrue(persistedRules.any { it.manualEntry && it.approvalEnum() == RuleApprovalStatus.APPROVED })
            // Verify WorkspaceViewModel can be instantiated without losing legacy combined list integrity
            assertNotNull(vmRestarted.guideRulesState)
        }

    @Test
    fun `2 Scanned PDF - zero embedded text detects ML Kit Arabic absence and routes to Gemini multimodal OCR`() =
        runTest(testDispatcher) {
            assertFalse(ArabicOcrCapability.IS_ML_KIT_ARABIC_AVAILABLE)
            val scannedImageBytesPage1 = renderArabicGuideImageBytes(
                listOf("دليل الرسائل العلمية - صفحة 1", "المتن بخط Simplified Arabic مقاس 14")
            )
            val scannedImageBytesPage2 = renderArabicGuideImageBytes(
                listOf("ضوابط الحواشي والمراجع - صفحة 2", "ترقيم الحواشي لكل صفحة أسفل الصفحة")
            )
            val scannedPdfBytes = createRealScannedImageOnlyPdf(
                listOf(scannedImageBytesPage1, scannedImageBytesPage2)
            )

            val stored = storage.saveBytes(
                guideId = "guide_pdf_scanned",
                originalFileName = "scanned_faculty_guide.pdf",
                mimeType = LocalGuideStorage.MIME_PDF,
                bytes = scannedPdfBytes
            )

            val aiService = buildAiServiceForTests()

            // Case A: Page-rendered JPEG OCR path (simulating Android PdfRenderer)
            val processorWithRenderer = GuideDocumentProcessor(
                appContext = context,
                storage = storage,
                aiService = aiService,
                pdfPageBitmapRenderer = { listOf(scannedImageBytesPage1, scannedImageBytesPage2) }
            )
            val pageOcrOutcome = processorWithRenderer.extractText(stored).getOrThrow()
            assertEquals(TextExtractionMethod.GEMINI_MULTIMODAL_PDF, pageOcrOutcome.method)
            assertEquals(2, pageOcrOutcome.pageCount)
            assertTrue(pageOcrOutcome.combinedText.contains("[صفحة 1]"))
            assertTrue(pageOcrOutcome.combinedText.contains("[صفحة 2]"))
            println("ACCEPT_SCANNED_PDF_PAGE_OCR_LENGTH=${pageOcrOutcome.combinedText.length}")

            // Case B: Inline PDF fallback path when PdfRenderer is unavailable
            val processorInlineFallback = GuideDocumentProcessor(
                appContext = context,
                storage = storage,
                aiService = aiService,
                pdfPageBitmapRenderer = { emptyList() }
            )
            val inlinePdfOutcome = processorInlineFallback.extractText(stored).getOrThrow()
            assertEquals(TextExtractionMethod.GEMINI_MULTIMODAL_PDF, inlinePdfOutcome.method)
            assertEquals(2, inlinePdfOutcome.pageCount)
            assertTrue(inlinePdfOutcome.combinedText.contains("Simplified Arabic"))
            println("ACCEPT_SCANNED_PDF_INLINE_EXCERPT=${inlinePdfOutcome.combinedText.replace('\n', ' ').take(150)}")

            val ruleResult = aiService.extractGuideRules(
                project = sampleProject,
                guideTitle = "دليل الكلية الممسوح",
                issuingInstitution = "كلية الحقوق",
                pages = inlinePdfOutcome.pages
            ).getOrThrow()
            assertEquals(5, ruleResult.rules.size)
        }

    @Test
    fun `3 DOCX - parses word document xml preserving Arabic paragraph order and page boundaries`() =
        runTest(testDispatcher) {
            val docxBytes = createRealDocx(
                pageOneParagraphs = listOf(
                    "دليل كلية الحقوق لإعداد مذكرات الماستر",
                    "أولاً: يلتزم الطالب بخط Traditional Arabic بحجم 16 نقطة للمتن.",
                    "ثانياً: تُضبط هوامش الصفحة بمقدار 2.5 سم من جميع الجهات."
                ),
                pageTwoParagraphs = listOf(
                    "ثالثاً: ترقم الحواشي برقم متسلسل على مستوى كل فصل وتوضع أسفل الصفحة.",
                    "رابعاً: يُشترط ألا تقل المذكرة عن 80 صفحة ولا تتجاوز 140 صفحة."
                )
            )

            val stored = storage.saveBytes(
                guideId = "guide_docx",
                originalFileName = "faculty_guidelines.docx",
                mimeType = LocalGuideStorage.MIME_DOCX,
                bytes = docxBytes
            )
            assertTrue(stored.file.absolutePath.endsWith("guides/guide_docx/original.docx"))

            val aiService = buildAiServiceForTests()
            val processor = GuideDocumentProcessor(context, storage, aiService)

            val outcome = processor.extractText(stored).getOrThrow()
            assertEquals(TextExtractionMethod.DOCX_XML, outcome.method)
            assertEquals(2, outcome.pageCount)
            assertFalse(outcome.partial)
            val page1Idx = outcome.combinedText.indexOf("أولاً: يلتزم الطالب")
            val secondIdx = outcome.combinedText.indexOf("ثانياً: تُضبط هوامش")
            val thirdIdx = outcome.combinedText.indexOf("ثالثاً: ترقم الحواشي")
            assertTrue(page1Idx in 0 until secondIdx)
            assertTrue(secondIdx in 0 until thirdIdx)
            assertTrue(outcome.combinedText.contains("[صفحة 2]"))
            println("ACCEPT_DOCX_LENGTH=${outcome.combinedText.length}")
            println("ACCEPT_DOCX_EXCERPT=${outcome.combinedText.replace('\n', ' ').take(180)}")

            val ruleResult = aiService.extractGuideRules(
                project = sampleProject,
                guideTitle = "دليل كلية الحقوق DOCX",
                issuingInstitution = "كلية الحقوق",
                pages = outcome.pages
            ).getOrThrow()
            assertEquals(5, ruleResult.rules.size)
        }

    @Test
    fun `4 Image PNG - stores locally and extracts text and rules via Gemini multimodal`() =
        runTest(testDispatcher) {
            val pngBytes = renderArabicGuideImageBytes(
                listOf(
                    "تعليمات قسم القانون العام 2025",
                    "حجم خط المتن: Simplified Arabic مقاس 14",
                    "الهوامش: 2.5 سم علوي وسفلي ويمين ويسار",
                    "ترقيم الحواشي: مستقل لكل صفحة"
                )
            )

            val stored = storage.saveBytes(
                guideId = "guide_png",
                originalFileName = "department_notice.png",
                mimeType = "image/png",
                bytes = pngBytes
            )
            assertTrue(stored.file.exists())
            assertTrue(stored.file.absolutePath.endsWith("guides/guide_png/original.png"))

            val aiService = buildAiServiceForTests()
            val processor = GuideDocumentProcessor(context, storage, aiService)
            val outcome = processor.extractText(stored).getOrThrow()

            assertEquals(TextExtractionMethod.GEMINI_MULTIMODAL_IMAGE, outcome.method)
            assertEquals(1, outcome.pageCount)
            assertTrue(outcome.combinedText.contains("Simplified Arabic"))
            println("ACCEPT_IMAGE_LENGTH=${outcome.combinedText.length}")
            println("ACCEPT_IMAGE_EXCERPT=${outcome.combinedText.replace('\n', ' ').take(160)}")
        }

    @Test
    fun `5 Multi-guide conflict detector flags incompatible approved rules across university and faculty guides without auto-resolving`() {
        val univFontRule = ExtractedGuideRule(
            id = "r_u_font",
            guideId = "guide_univ",
            guideTitle = "دليل الجامعة الأم",
            issuingInstitution = "جامعة الزيتونة",
            ruleText = "يجب كتابة متن الرسالة بخط Simplified Arabic بحجم 14 نقطة.",
            category = ExtractedRuleCategory.FONTS.name,
            sourcePage = 5,
            researcherApproval = RuleApprovalStatus.APPROVED.name
        )
        val facultyFontRule = ExtractedGuideRule(
            id = "r_f_font",
            guideId = "guide_fac",
            guideTitle = "دليل كلية الحقوق",
            issuingInstitution = "كلية الحقوق",
            ruleText = "يلتزم الباحث بكتابة متن المذكرة بخط Traditional Arabic بحجم 16 نقطة.",
            category = ExtractedRuleCategory.FONTS.name,
            sourcePage = 2,
            researcherApproval = RuleApprovalStatus.APPROVED.name
        )
        val pendingFootnoteRule = ExtractedGuideRule(
            id = "r_pending_fn",
            guideId = "guide_dept",
            guideTitle = "دليل القسم",
            ruleText = "ترقيم الحواشي متسلسل على مستوى الرسالة كلها.",
            category = ExtractedRuleCategory.FOOTNOTES.name,
            sourcePage = 1,
            researcherApproval = RuleApprovalStatus.PENDING.name
        )
        val approvedFootnoteRule = ExtractedGuideRule(
            id = "r_approved_fn",
            guideId = "guide_univ",
            guideTitle = "دليل الجامعة الأم",
            ruleText = "يكون ترقيم الحواشي مستقلاً لكل صفحة أسفل الصفحة.",
            category = ExtractedRuleCategory.FOOTNOTES.name,
            sourcePage = 9,
            researcherApproval = RuleApprovalStatus.APPROVED.name
        )

        val conflicts = GuideConflictDetector.detectConflicts(
            listOf(univFontRule, facultyFontRule, pendingFootnoteRule, approvedFootnoteRule)
        )

        // Only approved vs approved creates a conflict; pending vs approved does NOT
        assertEquals(1, conflicts.size)
        val fontConflict = conflicts.first()
        assertEquals(ExtractedRuleCategory.FONTS, fontConflict.category)
        assertEquals("دليل الجامعة الأم", fontConflict.firstRule.guideTitle)
        assertEquals("دليل كلية الحقوق", fontConflict.secondRule.guideTitle)
        assertTrue(fontConflict.reasonAr.contains("14") && fontConflict.reasonAr.contains("16"))
    }

    @Test
    fun `6 UI Compose review actions - filter, approve, edit inline, reject, and conflict banner display`() {
        val approvedIds = mutableListOf<String>()
        val rejectedIds = mutableListOf<String>()
        var editedTextCaptured: String? = null

        val guideDoc = UniversityGuideDocument(
            id = "g1",
            guideId = "g1",
            title = "دليل الجامعة الأم",
            issuingInstitution = "عمادة البحث العلمي",
            guideScope = GuideScope.UNIVERSITY.name,
            originalFileName = "guide.pdf",
            pageCount = 12,
            extractionStatus = GuideExtractionStatus.REVIEWING.name,
            statusMessage = "تم استخراج 3 قواعد للمراجعة"
        )
        val rule1 = ExtractedGuideRule(
            id = "rule_1",
            guideId = "g1",
            guideTitle = "دليل الجامعة الأم",
            issuingInstitution = "عمادة البحث العلمي",
            ruleText = "حجم خط المتن 14 نقطة",
            category = ExtractedRuleCategory.FONTS.name,
            sourcePage = 4,
            sourceExcerpt = "خط المتن 14 نقطة",
            confidence = RuleConfidence.HIGH.name,
            researcherApproval = RuleApprovalStatus.PENDING.name
        )
        val rule2 = ExtractedGuideRule(
            id = "rule_2",
            guideId = "g1",
            guideTitle = "دليل الجامعة الأم",
            issuingInstitution = "عمادة البحث العلمي",
            ruleText = "حجم خط المتن 16 نقطة",
            category = ExtractedRuleCategory.FONTS.name,
            sourcePage = 2,
            confidence = RuleConfidence.MEDIUM.name,
            researcherApproval = RuleApprovalStatus.APPROVED.name
        )
        val conflict = GuideConflictDetector.detectConflicts(
            listOf(rule1.copy(researcherApproval = RuleApprovalStatus.APPROVED.name), rule2)
        ).first()

        composeRule.setContent {
            RasheedTheme {
                UniversityGuideModule(
                    project = sampleProject,
                    guides = listOf(guideDoc),
                    rules = listOf(rule1, rule2),
                    conflicts = listOf(conflict),
                    isBusy = false,
                    isProcessingGuide = false,
                    onUploadGuide = { _, _, _, _, _ -> },
                    onRetryExtraction = {},
                    onDeleteGuide = {},
                    onApproveRule = { approvedIds.add(it.id) },
                    onRejectRule = { rejectedIds.add(it.id) },
                    onEditRule = { _, newText, _, _, _ -> editedTextCaptured = newText },
                    onAddManualRule = { _, _, _, _, _, _, _, _, _ -> }
                )
            }
        }

        // Scroll & verify conflict banner rendered
        composeRule.onNodeWithTag("guide_conflicts_banner").performScrollTo().assertIsDisplayed()
        // Approve rule_1
        composeRule.onNodeWithTag("approve_rule_btn_rule_1").performScrollTo().performClick()
        assertEquals(listOf("rule_1"), approvedIds)

        // Filter to Approved -> rule_1 hidden, rule_2 shown
        composeRule.onNodeWithTag("rule_filter_approved").performScrollTo().performClick()
        composeRule.onNodeWithTag("rule_card_rule_2").performScrollTo().assertIsDisplayed()

        // Inline edit rule_2
        composeRule.onNodeWithTag("edit_rule_btn_rule_2").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("edit_rule_text_rule_2").performScrollTo().performTextReplacement("حجم خط المتن 14 نقطة بعد التعديل")
        composeRule.onNodeWithTag("save_edit_rule_btn_rule_2").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals("حجم خط المتن 14 نقطة بعد التعديل", editedTextCaptured)

        // Reject rule_2
        composeRule.onNodeWithTag("reject_rule_btn_rule_2").performScrollTo().performClick()
        assertEquals(listOf("rule_2"), rejectedIds)
    }

    private fun createRealMultiPageTextPdf(pageLines: List<String>): ByteArray {
        val fontFile = File("/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf")
        PDDocument().use { doc ->
            val font = if (fontFile.exists()) {
                PDType0Font.load(doc, fontFile)
            } else {
                PDType1Font.HELVETICA
            }
            for (text in pageLines) {
                val page = PDPage(PDRectangle.A4)
                doc.addPage(page)
                PDPageContentStream(doc, page).use { cs ->
                    cs.beginText()
                    cs.setFont(font, 11f)
                    cs.newLineAtOffset(50f, 760f)
                    val lines = text.split('\n')
                    for ((idx, line) in lines.withIndex()) {
                        if (idx > 0) cs.newLineAtOffset(0f, -18f)
                        cs.showText(line)
                    }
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
                    <Override PartName="/docProps/app.xml" ContentType="application/vnd.openxmlformats-officedocument.extended-properties+xml"/>
                </Types>""".trimIndent().toByteArray(Charsets.UTF_8)
            )
            zip.closeEntry()

            zip.putNextEntry(ZipEntry("docProps/app.xml"))
            zip.write(
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                <Properties xmlns="http://schemas.openxmlformats.org/officeDocument/2006/extended-properties">
                    <Pages>2</Pages>
                </Properties>""".trimIndent().toByteArray(Charsets.UTF_8)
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

    private fun renderArabicGuideImageBytes(lines: List<String>): ByteArray {
        val width = 1000
        val height = 650
        val image = BufferedImage(width, height, BufferedImage.TYPE_INT_RGB)
        val g = image.createGraphics()
        try {
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON)
            g.color = Color.WHITE
            g.fillRect(0, 0, width, height)
            g.color = Color.BLACK

            val fontFile = File("/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf")
            val font = if (fontFile.exists()) {
                Font.createFont(Font.TRUETYPE_FONT, fontFile).deriveFont(28f)
            } else {
                Font("SansSerif", Font.PLAIN, 28)
            }
            g.font = font

            var y = 100
            for (line in lines) {
                val fm = g.fontMetrics
                val textWidth = fm.stringWidth(line)
                val x = (width - 60 - textWidth).coerceAtLeast(40)
                g.drawString(line, x, y)
                y += 85
            }
        } finally {
            g.dispose()
        }
        val out = ByteArrayOutputStream()
        ImageIO.write(image, "png", out)
        return out.toByteArray()
    }
}
