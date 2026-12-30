package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.database.BbmProfDatabase
import com.example.data.model.CanonicalLessonContent
import com.example.data.model.GenerationMode
import com.example.data.model.GenerationRequest
import com.example.data.model.GroupSheetContent
import com.example.data.model.PedagogicalDocType
import com.example.data.model.PresentationContent
import com.example.data.model.ReferenceDocType
import com.example.data.model.RetrievedChunk
import com.example.data.model.TemplateFormat
import com.example.data.repository.BbmProfRepository
import com.example.data.repository.PedagogicalAiRepository
import com.example.data.repository.PlaceholderPedagogicalAiRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class GeneratorSelectionTest {

    private lateinit var db: BbmProfDatabase
    private lateinit var capturingAi: CapturingAiRepository
    private lateinit var repository: BbmProfRepository

    private val ownerId = "teacher_gen_test"
    private val subjectId = "subj_snv"
    private val levelId = "lvl_4m"
    private val year = "2026-2027"

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, BbmProfDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        capturingAi = CapturingAiRepository()
        repository = BbmProfRepository(db.dao(), capturingAi)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun addReferenceAndTemplate_returnPersistedIds() = runBlocking {
        val refId = repository.addReferenceDocument(
            ownerId = ownerId,
            title = "منهاج العلوم",
            subjectId = subjectId,
            levelId = levelId,
            academicYear = year,
            docType = ReferenceDocType.CURRICULUM,
            sourceFormat = "TXT",
            sectionTitle = "التغذية عند الإنسان",
            contentText = "تحويل الأغذية خلال الهضم",
            pageNumber = 12,
        )
        val tplId = repository.addCustomTemplate(
            ownerId = ownerId,
            name = "نموذج مفتش العلوم",
            description = "قالب خاص بالأستاذ",
            docType = PedagogicalDocType.LESSON_PLAN,
            format = TemplateFormat.DOCX,
            isShared = false,
        )

        val refs = repository.observeReferenceDocuments(ownerId).first()
        val templates = repository.observeTemplates(ownerId).first()

        assertTrue(refId.isNotBlank())
        assertTrue(tplId.isNotBlank())
        assertTrue(refs.any { it.id == refId })
        assertTrue(templates.any { it.id == tplId })
    }

    @Test
    fun generateAndSaveDocument_rejectsIncompleteSelectedReferences() = runBlocking {
        val curriculumId = repository.addReferenceDocument(
            ownerId, "منهاج", subjectId, levelId, year,
            ReferenceDocType.CURRICULUM, "TXT", "مقطع", "محتوى الهضم", 1,
        )
        repository.addReferenceDocument(
            ownerId, "توزيع سنوي", subjectId, levelId, year,
            ReferenceDocType.ANNUAL_DISTRIBUTION, "TXT", "مقطع", "توزيع الهضم", 1,
        )
        repository.addReferenceDocument(
            ownerId, "كتاب مدرسي", subjectId, levelId, year,
            ReferenceDocType.TEXTBOOK, "TXT", "مقطع", "كتاب الهضم", 1,
        )

        val guard = repository.checkVerificationGuard(
            ownerId, subjectId, levelId, year,
            selectedReferenceIds = setOf(curriculumId),
        )
        assertFalse(guard.canProceed)

        val result = repository.generateAndSaveDocument(
            ownerId,
            GenerationRequest(
                subjectId = subjectId,
                subjectName = "علوم الطبيعة والحياة",
                levelId = levelId,
                levelName = "الرابعة متوسط",
                academicYear = year,
                docType = PedagogicalDocType.LESSON_PLAN,
                learningResource = "الهضم",
                durationMinutes = 60,
                selectedReferenceIds = setOf(curriculumId),
                mode = GenerationMode.LOCAL_OFFLINE,
            ),
        )
        assertTrue(result.isFailure)
    }

    @Test
    fun generateAndSaveDocument_scopesChunksAndEnrichesTemplateName() = runBlocking {
        val curriculumId = repository.addReferenceDocument(
            ownerId, "منهاج 4م", subjectId, levelId, year,
            ReferenceDocType.CURRICULUM, "TXT", "الهضم", "تحويل النشاء باللعابين إلى مالتوز", 5,
        )
        val distributionId = repository.addReferenceDocument(
            ownerId, "توزيع 4م", subjectId, levelId, year,
            ReferenceDocType.ANNUAL_DISTRIBUTION, "TXT", "الهضم", "الأسبوع الأول الهضم", 2,
        )
        val textbookId = repository.addReferenceDocument(
            ownerId, "كتاب 4م", subjectId, levelId, year,
            ReferenceDocType.TEXTBOOK, "TXT", "الهضم", "تجربة أنابيب الاختبار والنشاء", 14,
        )
        val unselectedGuideId = repository.addReferenceDocument(
            ownerId, "دليل غير مختار", subjectId, levelId, year,
            ReferenceDocType.TEACHER_GUIDE, "TXT", "الهضم", "الهضم النشاء تجربة غير مختارة", 99,
        )

        val selectedSet = setOf(curriculumId, distributionId, textbookId)
        val result = repository.generateAndSaveDocument(
            ownerId,
            GenerationRequest(
                subjectId = subjectId,
                subjectName = "علوم الطبيعة والحياة",
                levelId = levelId,
                levelName = "الرابعة متوسط",
                academicYear = year,
                docType = PedagogicalDocType.LESSON_PLAN,
                learningResource = "الهضم النشاء",
                durationMinutes = 60,
                selectedReferenceIds = selectedSet,
                selectedTemplateName = "نموذج رسمي معتمد",
                teacherNotes = "التركيز على التجربة",
                mode = GenerationMode.LOCAL_OFFLINE,
            ),
        )

        assertTrue(result.isSuccess)
        val capturedReq = capturingAi.lastRequest!!
        assertTrue(capturedReq.teacherNotes.contains("القالب المعتمد: نموذج رسمي معتمد"))
        assertTrue(capturedReq.teacherNotes.contains("التركيز على التجربة"))
        assertEquals(
            true,
            capturingAi.lastChunks.all { it.documentId in selectedSet && it.documentId != unselectedGuideId },
        )
    }

    @Test
    fun matchReferenceType_mapsArabicKeywordsAndFallback() {
        assertEquals(
            ReferenceDocType.CURRICULUM,
            com.example.feature.generator.matchReferenceType("منهاج السنة الرابعة", ReferenceDocType.OTHER),
        )
        assertEquals(
            ReferenceDocType.ANNUAL_DISTRIBUTION,
            com.example.feature.generator.matchReferenceType("التوزيع السنوي", ReferenceDocType.OTHER),
        )
        assertEquals(
            ReferenceDocType.TEXTBOOK,
            com.example.feature.generator.matchReferenceType("كتاب مدرسي 4م", ReferenceDocType.OTHER),
        )
        assertEquals(
            ReferenceDocType.ACCOMPANYING_DOC,
            com.example.feature.generator.matchReferenceType("الوثيقة المرافقة", ReferenceDocType.OTHER),
        )
        assertEquals(
            ReferenceDocType.TEACHER_GUIDE,
            com.example.feature.generator.matchReferenceType("دليل الأستاذ", ReferenceDocType.OTHER),
        )
        assertEquals(
            ReferenceDocType.TEXTBOOK,
            com.example.feature.generator.matchReferenceType("", ReferenceDocType.TEXTBOOK),
        )
    }

    @Test
    fun allLevelsReference_appliesAcrossDifferentLevels() = runBlocking {
        repository.addReferenceDocument(
            ownerId = ownerId,
            title = "المنهاج الرسمي الشامل",
            subjectId = subjectId,
            levelId = com.example.core.database.CurriculumPackCatalog.ALL_LEVELS_ID,
            academicYear = year,
            docType = ReferenceDocType.CURRICULUM,
            sourceFormat = "PDF",
            sectionTitle = "التغذية",
            contentText = "مرجع شامل لجميع مستويات التعليم المتوسط",
            pageNumber = 1,
        )
        repository.addReferenceDocument(
            ownerId = ownerId,
            title = "التوزيع السنوي 1م",
            subjectId = subjectId,
            levelId = "lvl_1m",
            academicYear = year,
            docType = ReferenceDocType.ANNUAL_DISTRIBUTION,
            sourceFormat = "PDF",
            sectionTitle = "التغذية",
            contentText = "توزيع الأولى متوسط",
            pageNumber = 1,
        )
        repository.addReferenceDocument(
            ownerId = ownerId,
            title = "الكتاب المدرسي 1م",
            subjectId = subjectId,
            levelId = "lvl_1m",
            academicYear = year,
            docType = ReferenceDocType.TEXTBOOK,
            sourceFormat = "PDF",
            sectionTitle = "التغذية",
            contentText = "كتاب الأولى متوسط",
            pageNumber = 1,
        )

        val guard1m = repository.checkVerificationGuard(ownerId, subjectId, "lvl_1m", year)
        val chunks4m = repository.retrieveRelevantChunks(ownerId, subjectId, "lvl_4m", year, "التغذية")

        assertTrue(guard1m.canProceed)
        assertTrue(chunks4m.any { it.documentTitle == "المنهاج الرسمي الشامل" })
    }

    private class CapturingAiRepository : PedagogicalAiRepository {
        private val delegate = PlaceholderPedagogicalAiRepository()
        override val isLiveGeminiEnabled: Boolean = false
        var lastRequest: GenerationRequest? = null
        var lastChunks: List<RetrievedChunk> = emptyList()

        override suspend fun generateLessonPlan(
            request: GenerationRequest,
            retrievedChunks: List<RetrievedChunk>,
        ): CanonicalLessonContent {
            lastRequest = request
            lastChunks = retrievedChunks
            return delegate.generateLessonPlan(request, retrievedChunks)
        }

        override suspend fun generateGroupSheet(
            request: GenerationRequest,
            retrievedChunks: List<RetrievedChunk>,
            parentLesson: CanonicalLessonContent?,
        ): GroupSheetContent {
            lastRequest = request
            lastChunks = retrievedChunks
            return delegate.generateGroupSheet(request, retrievedChunks, parentLesson)
        }

        override suspend fun generatePresentation(
            request: GenerationRequest,
            retrievedChunks: List<RetrievedChunk>,
            parentLesson: CanonicalLessonContent?,
        ): PresentationContent {
            lastRequest = request
            lastChunks = retrievedChunks
            return delegate.generatePresentation(request, retrievedChunks, parentLesson)
        }
    }
}
