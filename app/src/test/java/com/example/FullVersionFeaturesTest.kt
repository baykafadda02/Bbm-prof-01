package com.example

import com.example.core.database.CurriculumPackCatalog
import com.example.core.database.DocumentChunkEntity
import com.example.core.database.DocumentShareEntity
import com.example.core.database.PedagogicalDocumentEntity
import com.example.core.database.ProfileEntity
import com.example.core.database.ReferenceDocumentEntity
import com.example.core.database.TemplateEntity
import com.example.core.export.JsonCodec
import com.example.core.export.WordExporter
import com.example.core.export.WorkspaceBackupBundle
import com.example.core.export.WorkspaceBackupManager
import com.example.data.model.CanonicalLessonContent
import com.example.data.model.GenerationMode
import com.example.data.model.GenerationRequest
import com.example.data.model.GroupSheetContent
import com.example.data.model.GroupTask
import com.example.data.model.IllustratedSupport
import com.example.data.model.LessonStage
import com.example.data.model.PedagogicalDocType
import com.example.data.model.PresentationContent
import com.example.data.model.QualityStatus
import com.example.data.model.SlideItem
import com.example.data.repository.PlaceholderPedagogicalAiRepository
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.util.zip.ZipInputStream

class FullVersionFeaturesTest {

    private val allSubjectIds = listOf(
        "subj_snv",
        "subj_phys",
        "subj_math",
        "subj_arab",
        "subj_hist",
        "subj_islam",
        "subj_civic",
        "subj_fr",
        "subj_en",
    )

    @Test
    fun curriculumCatalog_coversAllNineSubjectsAndFourLevels() {
        for (subjectId in allSubjectIds) {
            for (levelId in CurriculumPackCatalog.allLevelIds) {
                val spec = CurriculumPackCatalog.specFor(subjectId, levelId)
                assertTrue("Expected topics for $subjectId/$levelId", spec.topicSuggestions.isNotEmpty())
                assertTrue("Expected textbook excerpt for $subjectId/$levelId", spec.textbookExcerpt.isNotBlank())
                assertTrue("Expected competence for $subjectId/$levelId", spec.finalCompetenceAr.isNotBlank())
            }
            val pack = CurriculumPackCatalog.buildPackForSubject(
                ownerId = "teacher_test",
                subjectId = subjectId,
                levelIds = CurriculumPackCatalog.allLevelIds,
            )
            assertEquals("Expected 16 refs (4 types x 4 levels) for $subjectId", 16, pack.referenceDocs.size)
            assertEquals("Expected 16 chunks for $subjectId", 16, pack.chunks.size)
            assertEquals("Expected 3 starter docs for $subjectId", 3, pack.starterDocuments.size)
            assertTrue(pack.referenceDocs.all { it.ownerId == "teacher_test" && it.subjectId == subjectId })

            val singleLevelPack = CurriculumPackCatalog.buildPackForSubject(
                ownerId = "teacher_single",
                subjectId = subjectId,
                levelIds = listOf("lvl_1m"),
            )
            assertEquals(4, singleLevelPack.referenceDocs.size)
            assertEquals(4, singleLevelPack.chunks.size)
            assertEquals(3, singleLevelPack.starterDocuments.size)
        }
    }

    @Test
    fun localOfflineEngine_generatesGroundedDocumentsForDifferentSubjects() = runBlocking {
        val localRepo = PlaceholderPedagogicalAiRepository()
        val pack = CurriculumPackCatalog.buildPackForSubject(
            ownerId = "teacher_math",
            subjectId = "subj_math",
            levelIds = listOf("lvl_4m"),
        )
        val request = GenerationRequest(
            subjectId = "subj_math",
            subjectName = "الرياضيات",
            levelId = "lvl_4m",
            levelName = "الرابعة متوسط",
            academicYear = "2026-2027",
            docType = PedagogicalDocType.LESSON_PLAN,
            learningResource = "نظرية طالس والنسب المثلثية في المثلث القائم",
            durationMinutes = 60,
            mode = GenerationMode.LOCAL_OFFLINE,
        )
        val retrieved = pack.chunks.take(2).mapIndexed { index, chunk ->
            com.example.data.model.RetrievedChunk(
                chunkId = chunk.id,
                documentId = chunk.documentId,
                documentTitle = pack.referenceDocs.first { it.id == chunk.documentId }.title,
                docType = com.example.data.model.ReferenceDocType.fromName(
                    pack.referenceDocs.first { it.id == chunk.documentId }.docType,
                ),
                pageNumber = chunk.pageNumber,
                sectionTitle = chunk.sectionTitle,
                contentText = chunk.contentText,
                score = 1f / (index + 1),
            )
        }
        val lesson = localRepo.generateLessonPlan(request, retrieved)
        assertEquals("الرياضيات", lesson.subjectName)
        assertEquals(60, lesson.stages.sumOf { it.durationMinutes })
        assertTrue(lesson.citations.isNotEmpty())
    }

    @Test
    fun wordExporter_producesValidOoxmlZipForAllDocumentTypes() {
        val profile = ProfileEntity(
            id = "teacher_1",
            phoneNumber = "0660000000",
            fullName = "أستاذ تجريبي",
            schoolName = "متوسطة برج باجي مختار",
            educationDirectorate = "مديرية التربية برج باجي مختار",
            assignedSubjectsCsv = "العلوم الطبيعية والحياة",
            assignedLevelsCsv = "1م–4م",
            academicYear = "2026-2027",
            preferredTemplateStyle = "رسمي",
        )

        val lesson = CanonicalLessonContent(
            subjectName = "العلوم الطبيعية والحياة",
            levelName = "الرابعة متوسط",
            domain = "الإنسان والصحة",
            section = "التغذية عند الإنسان",
            learningResource = "تحويلات الأغذية & الهضم <اختبار>",
            finalCompetence = "يحل مشكلات متعلقة بالتغذية.",
            learningObjectives = listOf("يميز بين الهضم الآلي والكيميائي"),
            problemSituation = "كيف تتحول قطعة الخبز في الأنبوب الهضمي؟",
            stages = listOf(
                LessonStage("s1", "الانطلاق", 10, "توجيه", "ملاحظة", "الكتاب ص 14", "صياغة فرضية"),
            ),
            institutionalSummary = "تتحول الأغذية بفعل الإنزيمات.",
        )
        val sheet = GroupSheetContent(
            title = "بطاقة عمل فوجي",
            groupRules = listOf("التعاون"),
            contextSituation = "سياق العمل الفوجي",
            tasks = listOf(GroupTask("t1", "مهمة 1", "تحليل الجدول", "ص 14", "فقرة", 15)),
            hintsWithoutConclusion = listOf("تذكر الأميلاز"),
            selfEvaluationChecklist = listOf("تحققنا من المرجع"),
        )
        val pres = PresentationContent(
            title = "عرض الهضم",
            subtitle = "الرابعة متوسط",
            slides = listOf(SlideItem(1, "العنوان", listOf("نقطة أولى"), "صورة الكتاب", "ملاحظة")),
        )

        val docs = listOf(
            PedagogicalDocumentEntity(
                id = "d1",
                ownerId = "teacher_1",
                subjectId = "subj_snv",
                levelId = "lvl_4m",
                academicYear = "2026-2027",
                docType = PedagogicalDocType.LESSON_PLAN.name,
                title = lesson.learningResource,
                learningResource = lesson.learningResource,
                durationMinutes = 60,
                contentHash = "abc123",
                structuredContentJson = JsonCodec.encodeLesson(lesson),
                qualityReportJson = "{}",
                qualityStatus = QualityStatus.VERIFIED.name,
                citationsJson = "[]",
            ),
            PedagogicalDocumentEntity(
                id = "d2",
                ownerId = "teacher_1",
                subjectId = "subj_snv",
                levelId = "lvl_4m",
                academicYear = "2026-2027",
                docType = PedagogicalDocType.GROUP_SHEET.name,
                title = sheet.title,
                learningResource = "الهضم",
                durationMinutes = 20,
                contentHash = "def456",
                structuredContentJson = JsonCodec.encodeGroupSheet(sheet),
                qualityReportJson = "{}",
                qualityStatus = QualityStatus.VERIFIED.name,
                citationsJson = "[]",
            ),
            PedagogicalDocumentEntity(
                id = "d3",
                ownerId = "teacher_1",
                subjectId = "subj_snv",
                levelId = "lvl_4m",
                academicYear = "2026-2027",
                docType = PedagogicalDocType.PRESENTATION.name,
                title = pres.title,
                learningResource = "الهضم",
                durationMinutes = 45,
                contentHash = "ghi789",
                structuredContentJson = JsonCodec.encodePresentation(pres),
                qualityReportJson = "{}",
                qualityStatus = QualityStatus.VERIFIED.name,
                citationsJson = "[]",
            ),
        )

        docs.forEach { doc ->
            val bytes = WordExporter.buildDocxBytes(doc, profile)
            assertTrue(bytes.isNotEmpty())
            val entries = mutableMapOf<String, String>()
            ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    entries[entry.name] = zis.bufferedReader(Charsets.UTF_8).readText()
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }
            assertTrue(entries.containsKey("[Content_Types].xml"))
            assertTrue(entries.containsKey("_rels/.rels"))
            assertTrue(entries.containsKey("word/_rels/document.xml.rels"))
            assertTrue(entries.containsKey("word/styles.xml"))
            val documentXml = entries["word/document.xml"].orEmpty()
            assertTrue(documentXml.contains("<w:bidi/>"))
            assertTrue(documentXml.contains("<w:rtl/>"))
        }
    }

    @Test
    fun workspaceBackupManager_roundTripIsolatesOwnerAndStripsExternalImageUris() {
        val profile = ProfileEntity(
            id = "teacher_src",
            phoneNumber = "0661112233",
            primarySubjectId = "subj_phys",
            fullName = "أستاذ الفيزياء",
            schoolName = "متوسطة النور",
            educationDirectorate = "برج باجي مختار",
            assignedSubjectsCsv = "العلوم الفيزيائية والتكنولوجيا",
            assignedLevelsCsv = "4م",
            academicYear = "2026-2027",
            preferredTemplateStyle = "رسمي",
        )
        val lessonWithExternalImage = CanonicalLessonContent(
            subjectName = "العلوم الفيزيائية والتكنولوجيا",
            levelName = "الرابعة متوسط",
            learningResource = "التكهرب",
            visualSupports = listOf(
                IllustratedSupport(
                    id = "vs1",
                    title = "سند مرفق",
                    localImageUri = "content://com.external/secret.png",
                ),
            ),
        )
        val ref = ReferenceDocumentEntity(
            id = "ref_1",
            ownerId = "teacher_src",
            subjectId = "subj_phys",
            levelId = "lvl_4m",
            academicYear = "2026-2027",
            title = "الكتاب المدرسي",
            docType = "TEXTBOOK",
        )
        val chunk = DocumentChunkEntity(
            id = "chk_1",
            documentId = "ref_1",
            contentText = "نص المرجع",
            pageNumber = 12,
            sectionTitle = "التكهرب",
            keywordsNormalized = "تكهرب",
        )
        val doc = PedagogicalDocumentEntity(
            id = "doc_1",
            ownerId = "teacher_src",
            subjectId = "subj_phys",
            levelId = "lvl_4m",
            academicYear = "2026-2027",
            docType = PedagogicalDocType.LESSON_PLAN.name,
            title = "مذكرة التكهرب",
            learningResource = "التكهرب",
            durationMinutes = 60,
            contentHash = "hash1",
            structuredContentJson = JsonCodec.encodeLesson(lessonWithExternalImage),
            qualityReportJson = "{}",
            qualityStatus = QualityStatus.VERIFIED.name,
            citationsJson = "[]",
        )
        val tpl = TemplateEntity(
            id = "tpl_custom",
            ownerId = "teacher_src",
            name = "قالب مخصص",
            description = "وصف",
            docType = PedagogicalDocType.LESSON_PLAN.name,
            isBuiltIn = false,
        )
        val share = DocumentShareEntity(
            id = "sh_1",
            ownerId = "teacher_src",
            documentId = "doc_1",
            documentTitle = "مذكرة التكهرب",
            sharedWithLabel = "فريق الفيزياء",
        )

        val bundle = WorkspaceBackupManager.createBundle(
            profile = profile,
            references = listOf(ref),
            chunks = listOf(chunk),
            documents = listOf(doc),
            templates = listOf(tpl),
            shares = listOf(share),
        )
        val json = WorkspaceBackupManager.encode(bundle)
        val decoded = WorkspaceBackupManager.decode(json).getOrThrow()
        assertEquals(WorkspaceBackupBundle.SCHEMA_VERSION, decoded.schemaVersion)

        val remapped = WorkspaceBackupManager.remapForOwner(decoded, targetOwnerId = "teacher_dest")
        assertEquals("teacher_dest", remapped.references.single().ownerId)
        assertEquals("teacher_dest", remapped.documents.single().ownerId)
        assertEquals("teacher_dest", remapped.customTemplates.single().ownerId)
        assertEquals("teacher_dest", remapped.shares.single().ownerId)
        assertEquals(remapped.references.single().id, remapped.chunks.single().documentId)
        assertEquals(remapped.documents.single().id, remapped.shares.single().documentId)

        val decodedLesson = JsonCodec.decodeLesson(remapped.documents.single().structuredContentJson)
        assertNull(decodedLesson?.visualSupports?.singleOrNull()?.localImageUri)

        val invalidResult = WorkspaceBackupManager.decode("""{"schemaVersion":"unknown/0.1"}""")
        assertTrue(invalidResult.isFailure)
    }
}
