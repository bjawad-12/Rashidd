package com.example

import com.example.data.ai.AiErrorCategory
import com.example.data.ai.FirebaseRasheedAiService
import com.example.data.ai.RasheedAiException
import com.example.domain.model.AiAssistanceMode
import com.example.domain.model.DegreeLevel
import com.example.domain.model.DisciplineCategory
import com.example.domain.model.ResearchLanguage
import com.example.domain.model.ResearchProject
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.net.UnknownHostException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RasheedAiServiceResilienceTest {

    private val sampleProject = ResearchProject(
        id = "proj_resilience",
        userId = "user_1",
        title = "المسؤولية المدنية عن أضرار الذكاء الاصطناعي",
        degreeLevel = DegreeLevel.MASTER.name,
        discipline = DisciplineCategory.LAW.name,
        researchTopic = "المسؤولية التقصيرية",
        initialProblematic = "إلى أي مدى تستوعب القواعد العامة أضرار الذكاء الاصطناعي؟",
        primaryMethodology = "المنهج التحليلي",
        language = ResearchLanguage.ARABIC.name
    )

    @Test
    fun `default timeout, backoff schedule, and model name match specification`() {
        assertEquals("gemini-3.8-flash", FirebaseRasheedAiService.MODEL_NAME)
        assertEquals(20_000L, FirebaseRasheedAiService.REQUEST_TIMEOUT_MS)
        assertEquals(listOf(2_000L, 5_000L), FirebaseRasheedAiService.RETRY_BACKOFF_MS)
    }

    @Test
    fun `timeout retries twice with exponential backoff then returns TRANSIENT_OVERLOAD`() = runBlocking {
        var attempts = 0
        val recordedDelays = mutableListOf<Long>()

        val service = FirebaseRasheedAiService(
            problematicInvoker = {
                attempts++
                delay(200L)
                "{}"
            },
            requestTimeoutMs = 30L,
            retryBackoffMs = listOf(2_000L, 5_000L),
            delayFn = { ms -> recordedDelays.add(ms) }
        )

        val result = service.reviewProblematic(sampleProject)

        assertTrue(result.isFailure)
        assertEquals(3, attempts)
        assertEquals(listOf(2_000L, 5_000L), recordedDelays)

        val ex = result.exceptionOrNull() as RasheedAiException
        assertEquals(AiErrorCategory.TRANSIENT_OVERLOAD, ex.category)
        assertEquals("الخدمة مشغولة مؤقتاً، جرّب بعد قليل", ex.userMessage)
    }

    @Test
    fun `high demand transient error retries and succeeds on third attempt`() = runBlocking {
        var attempts = 0
        val recordedDelays = mutableListOf<Long>()

        val service = FirebaseRasheedAiService(
            problematicInvoker = {
                attempts++
                if (attempts < 3) {
                    throw RuntimeException(
                        "This model is currently experiencing high demand. Spikes in demand are usually temporary. Please try again later."
                    )
                }
                """
                {
                  "alignmentAssessment": "اتساق واضح بين العنوان والإشكالية",
                  "methodologyFit": "المنهج التحليلي مناسب للدراسة القانونية",
                  "keyRisksOrGaps": ["تحديد النطاق التشريعي بدقة"],
                  "suggestedRefinements": "صياغة الإشكالية بسؤال مركزي محدد",
                  "verificationNotice": "يتطلب مراجعة المصادر الأولية"
                }
                """.trimIndent()
            },
            retryBackoffMs = listOf(2_000L, 5_000L),
            delayFn = { ms -> recordedDelays.add(ms) }
        )

        val result = service.reviewProblematic(sampleProject)

        assertTrue(result.isSuccess)
        assertEquals(3, attempts)
        assertEquals(listOf(2_000L, 5_000L), recordedDelays)
        assertEquals("اتساق واضح بين العنوان والإشكالية", result.getOrThrow().alignmentAssessment)
    }

    @Test
    fun `deadline expired and HTTP 503 map to TRANSIENT_OVERLOAD after retries`() = runBlocking {
        var deadlineAttempts = 0
        val deadlineService = FirebaseRasheedAiService(
            paragraphInvoker = {
                deadlineAttempts++
                throw IllegalStateException("Deadline expired before operation could complete.")
            },
            retryBackoffMs = listOf(2_000L, 5_000L),
            delayFn = {}
        )

        val deadlineRes = deadlineService.reviewParagraph(
            sampleProject,
            "المبحث الأول",
            "نص الفقرة",
            AiAssistanceMode.RESEARCHER_ASSIST
        )
        assertEquals(3, deadlineAttempts)
        val deadlineEx = deadlineRes.exceptionOrNull() as RasheedAiException
        assertEquals(AiErrorCategory.TRANSIENT_OVERLOAD, deadlineEx.category)
        assertEquals("الخدمة مشغولة مؤقتاً، جرّب بعد قليل", deadlineEx.userMessage)

        var http5xxAttempts = 0
        val server5xxService = FirebaseRasheedAiService(
            paragraphInvoker = {
                http5xxAttempts++
                throw RuntimeException("HTTP 503 Service Unavailable")
            },
            retryBackoffMs = listOf(2_000L, 5_000L),
            delayFn = {}
        )

        val server5xxRes = server5xxService.reviewParagraph(
            sampleProject,
            "المبحث الأول",
            "نص الفقرة",
            AiAssistanceMode.EDITORIAL_ASSIST
        )
        assertEquals(3, http5xxAttempts)
        val server5xxEx = server5xxRes.exceptionOrNull() as RasheedAiException
        assertEquals(AiErrorCategory.TRANSIENT_OVERLOAD, server5xxEx.category)
        assertEquals("الخدمة مشغولة مؤقتاً، جرّب بعد قليل", server5xxEx.userMessage)
    }

    @Test
    fun `network failure fails immediately without transient retries and returns NETWORK_FAILURE`() = runBlocking {
        var attempts = 0
        val recordedDelays = mutableListOf<Long>()

        val service = FirebaseRasheedAiService(
            problematicInvoker = {
                attempts++
                throw UnknownHostException("Unable to resolve host")
            },
            retryBackoffMs = listOf(2_000L, 5_000L),
            delayFn = { ms -> recordedDelays.add(ms) }
        )

        val result = service.reviewProblematic(sampleProject)

        assertTrue(result.isFailure)
        assertEquals(1, attempts)
        assertTrue(recordedDelays.isEmpty())

        val ex = result.exceptionOrNull() as RasheedAiException
        assertEquals(AiErrorCategory.NETWORK_FAILURE, ex.category)
        assertEquals("تعذّر الاتصال", ex.userMessage)
    }

    @Test
    fun `non-transient error fails immediately with OTHER category`() = runBlocking {
        var attempts = 0

        val service = FirebaseRasheedAiService(
            paragraphInvoker = {
                attempts++
                throw IllegalArgumentException("Invalid response payload")
            },
            retryBackoffMs = listOf(2_000L, 5_000L),
            delayFn = {}
        )

        val result = service.reviewParagraph(
            sampleProject,
            "المبحث الأول",
            "نص الفقرة",
            AiAssistanceMode.ANALYTICAL_ASSIST
        )

        assertTrue(result.isFailure)
        assertEquals(1, attempts)

        val ex = result.exceptionOrNull() as RasheedAiException
        assertEquals(AiErrorCategory.OTHER, ex.category)
        assertEquals("Invalid response payload", ex.userMessage)
    }
}
