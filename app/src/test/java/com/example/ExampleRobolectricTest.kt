package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.repository.ResearchRepository
import com.example.domain.model.DisciplineCategory
import com.example.domain.model.safeEnumValueOf
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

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
}
