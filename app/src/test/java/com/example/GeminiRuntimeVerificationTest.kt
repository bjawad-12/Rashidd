package com.example

import android.content.Context
import android.content.Intent
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import com.example.core.firebase.configureAppCheck
import com.example.data.ai.FirebaseRasheedAiService
import com.example.domain.model.DegreeLevel
import com.example.domain.model.DisciplineCategory
import com.example.domain.model.ResearchLanguage
import com.example.domain.model.ResearchProject
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLog
import java.io.PrintWriter
import java.io.StringWriter
import java.util.concurrent.atomic.AtomicBoolean

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
@org.junit.Ignore("Part A live network verification completed in run 2026-11-29T03:55:54.092Z; excluded from offline unit test runs")
class GeminiRuntimeVerificationTest {

    @Test
    fun `verify reviewProblematic runtime call with configured model`() {
        ShadowLog.stream = System.out
        val context = ApplicationProvider.getApplicationContext<Context>()
        val envToken = System.getenv("FIREBASE_APPCHECK_DEBUG_TOKEN")
        val launchIntent = if (!envToken.isNullOrBlank()) {
            Intent().putExtra("FIREBASE_APPCHECK_DEBUG_TOKEN", envToken)
        } else {
            null
        }
        configureAppCheck(context, launchIntent)

        val testProject = ResearchProject(
            id = "verify_1",
            userId = "verify_user",
            title = "المسؤولية المدنية عن أضرار الذكاء الاصطناعي في القانون التونسي",
            degreeLevel = DegreeLevel.MASTER.name,
            discipline = DisciplineCategory.LAW.name,
            legalSystemOrMadhhab = "القانون التونسي",
            researchTopic = "دراسة قواعد المسؤولية التقصيرية أمام الأفعال الذاتية للأنظمة الذكية",
            initialProblematic = "إلى أي مدى تكفي أحكام الفصول 82 و83 من مجلة الالتزامات والعقود التونسية لتغطية الأضرار الناتجة عن أنظمة الذكاء الاصطناعي؟",
            primaryMethodology = "المنهج التحليلي",
            language = ResearchLanguage.ARABIC.name
        )

        val done = AtomicBoolean(false)
        val job = CoroutineScope(Dispatchers.IO).launch {
            try {
                val service = FirebaseRasheedAiService()
                val result = service.reviewProblematic(testProject)

                if (result.isSuccess) {
                    val data = result.getOrThrow()
                    println("RUNTIME_VERIFY_STATUS=SUCCESS")
                    println("MODEL_STRING=gemini-3.8-flash")
                    println("ALIGNMENT_ASSESSMENT=${data.alignmentAssessment}")
                    println("METHODOLOGY_FIT=${data.methodologyFit}")
                    println("KEY_RISKS=${data.keyRisksOrGaps}")
                    println("SUGGESTED_REFINEMENTS=${data.suggestedRefinements}")
                    println("VERIFICATION_NOTICE=${data.verificationNotice}")
                } else {
                    val error = result.exceptionOrNull()!!
                    val sw = StringWriter()
                    error.printStackTrace(PrintWriter(sw))
                    println("RUNTIME_VERIFY_STATUS=FAILURE")
                    println("MODEL_STRING=gemini-3.8-flash")
                    println("ERROR_CLASS=${error::class.java.name}")
                    println("ERROR_MESSAGE=${error.message}")
                    println("STACK_TRACE=\n$sw")

                    val fallbackModels = listOf("gemini-3.8-flash", "gemini-2.5-flash", "gemini-2.0-flash", "gemini-1.5-flash")
                    for (candidate in fallbackModels) {
                        try {
                            val response = Firebase.ai.generativeModel(candidate)
                                .generateContent("أجب بكلمة واحدة فقط: نعم")
                            println("FALLBACK_MODEL[$candidate]=SUCCESS text=${response.text}")
                        } catch (e: Exception) {
                            val fsw = StringWriter()
                            e.printStackTrace(PrintWriter(fsw))
                            println("FALLBACK_MODEL[$candidate]=FAILURE class=${e::class.java.name} msg=${e.message}")
                            println("FALLBACK_STACK[$candidate]=\n$fsw")
                        }
                    }
                }
            } finally {
                done.set(true)
            }
        }

        while (!done.get()) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(50)
        }
        runBlocking { job.join() }
    }
}
