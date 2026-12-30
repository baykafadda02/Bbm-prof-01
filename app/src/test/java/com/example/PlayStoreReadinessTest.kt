package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.core.ai.isFirebaseCloudConfigured
import com.example.core.auth.SessionManager
import com.example.data.model.GenerationMode
import com.example.data.model.GenerationRequest
import com.example.data.model.PedagogicalDocType
import com.example.data.repository.DualPedagogicalAiRepository
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PlayStoreReadinessTest {

    @Test
    fun appTitleAndPrivacyStrings_meetPlayStoreGuidelines() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertTrue("App name must be <= 30 chars for Google Play", appName.length <= 30)
        assertTrue("App name must not be blank", appName.isNotBlank())
        assertTrue(context.getString(R.string.privacy_policy_title).isNotBlank())
        assertTrue(context.getString(R.string.privacy_section_storage_body).isNotBlank())
        assertTrue(context.getString(R.string.privacy_section_deletion_body).isNotBlank())
        assertTrue(context.getString(R.string.privacy_section_pedagogical_body).isNotBlank())
    }

    @Test
    fun placeholderFirebaseConfig_disablesCloudAndForcesSafeOfflineMode() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertFalse(
            "Placeholder google-services.json must not report cloud AI as configured",
            isFirebaseCloudConfigured(context),
        )

        val session = SessionManager(context)
        session.setGenerationMode(GenerationMode.CLOUD_GEMINI)
        assertEquals(
            GenerationMode.LOCAL_OFFLINE,
            session.getGenerationMode(isCloudAvailable = false),
        )

        val repo = DualPedagogicalAiRepository(isLiveGeminiEnabled = false)
        assertFalse(repo.isLiveGeminiEnabled)

        val request = GenerationRequest(
            subjectId = "subj_snv",
            subjectName = "العلوم الطبيعية والحياة",
            levelId = "lvl_4m",
            levelName = "الرابعة متوسط",
            academicYear = "2026-2027",
            docType = PedagogicalDocType.LESSON_PLAN,
            learningResource = "تحويلات الأغذية خلال الهضم",
            durationMinutes = 60,
            mode = GenerationMode.CLOUD_GEMINI,
        )
        val lesson = repo.generateLessonPlan(request, emptyList())
        assertEquals(60, lesson.stages.sumOf { it.durationMinutes })
        assertTrue(lesson.stages.isNotEmpty())
    }
}
