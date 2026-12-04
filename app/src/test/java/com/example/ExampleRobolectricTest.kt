package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.example.core.firebase.LocalAuthSession
import com.example.data.repository.InMemoryResearchRepository
import com.example.data.repository.ResearchRepository
import com.example.domain.model.DisciplineCategory
import com.example.domain.model.ResearchProject
import com.example.domain.model.safeEnumValueOf
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w800dp-h1600dp")
class ExampleRobolectricTest {

  @get:Rule
  val composeRule = createAndroidComposeRule<MainActivity>()

  @Test
  fun `read Arabic app_name from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("رشيد", appName)
  }

  @Test
  fun `safeEnumValueOf falls back gracefully on unknown value`() {
    assertEquals(
      DisciplineCategory.COMPARATIVE,
      safeEnumValueOf("COMPARATIVE", DisciplineCategory.LAW)
    )
    assertEquals(
      DisciplineCategory.LAW,
      safeEnumValueOf("UNKNOWN_DISCIPLINE", DisciplineCategory.LAW)
    )
  }

  @Test
  fun `countWords handles Arabic and mixed French text`() {
    val text = "العقد الذكي (Smart Contract) في القانون التونسي"
    assertEquals(7L, ResearchRepository.countWords(text))
  }

  @Test
  fun `MainActivity boots cleanly without google-services json and signs in locally`() {
    LocalAuthSession.signOut()
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("google_sign_in_button").assertIsDisplayed().performClick()
    composeRule.waitForIdle()
    assertEquals(LocalAuthSession.LOCAL_RESEARCHER_UID, LocalAuthSession.currentUserId.value)
  }

  @Test
  fun `InMemoryResearchRepository creates and observes project`() = runBlocking {
    val repo = InMemoryResearchRepository()
    val created = repo.createProject(
      userId = "local_researcher",
      project = ResearchProject(
        title = "أثر التحول الرقمي على العقود",
        primaryMethodology = "المنهج التحليلي"
      )
    )
    assertTrue(created.isSuccess)
    val list = repo.observeProjects("local_researcher").first()
    assertEquals(1, list.size)
    assertEquals("أثر التحول الرقمي على العقود", list.first().title)
  }
}
