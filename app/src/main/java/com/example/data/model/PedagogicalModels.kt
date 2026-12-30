package com.example.data.model

import com.squareup.moshi.JsonClass
import java.security.MessageDigest

enum class ReferenceDocType(val labelAr: String, val shortAr: String, val requiredForGuard: Boolean) {
    CURRICULUM("المنهاج الرسمي", "منهاج", true),
    ACCOMPANYING_DOC("الوثيقة المرافقة", "وثيقة مرافقة", false),
    ANNUAL_DISTRIBUTION("التوزيع السنوي", "توزيع سنوي", true),
    TEXTBOOK("الكتاب المدرسي", "كتاب مدرسي", true),
    TEACHER_GUIDE("دليل الأستاذ", "دليل", false),
    OTHER("مرجع تكميلي", "مرجع", false);

    companion object {
        fun fromName(raw: String): ReferenceDocType =
            entries.firstOrNull { it.name == raw } ?: OTHER
    }
}

enum class PedagogicalDocType(val labelAr: String, val pluralAr: String) {
    LESSON_PLAN("مذكرة بيداغوجية", "المذكرات"),
    GROUP_SHEET("بطاقة عمل فوجي", "بطاقات العمل الفوجي"),
    PRESENTATION("عرض تقديمي", "العروض التقديمية");

    companion object {
        fun fromName(raw: String): PedagogicalDocType =
            entries.firstOrNull { it.name == raw } ?: LESSON_PLAN
    }
}

enum class QualityStatus(val labelAr: String) {
    VERIFIED("مطابق"),
    NEEDS_REVIEW("يحتاج مراجعة"),
    MISSING_REFERENCE("نقص في المرجع");

    companion object {
        fun fromName(raw: String): QualityStatus =
            entries.firstOrNull { it.name == raw } ?: NEEDS_REVIEW
    }
}

enum class TemplateFormat(val label: String) {
    DOCX("DOCX"),
    PPTX("PPTX"),
    PDF("PDF"),
    IMAGE("IMAGE");

    companion object {
        fun fromName(raw: String): TemplateFormat =
            entries.firstOrNull { it.name == raw } ?: DOCX
    }
}

@JsonClass(generateAdapter = true)
data class CitationRef(
    val docId: String = "",
    val docTitle: String = "",
    val docType: String = "",
    val pageNumber: Int = 1,
    val excerpt: String = "",
)

@JsonClass(generateAdapter = true)
data class LessonStage(
    val id: String = "",
    val title: String = "",
    val durationMinutes: Int = 10,
    val teacherActivity: String = "",
    val learnerActivity: String = "",
    val teachingAids: String = "",
    val evaluationIndicator: String = "",
)

@JsonClass(generateAdapter = true)
data class IllustratedSupport(
    val id: String = "",
    val title: String = "",
    val figureRef: String = "",
    val bookTitle: String = "الكتاب المدرسي للعلوم الطبيعية والحياة - 4م",
    val pageNumber: Int = 14,
    val drawableKey: String? = null,
    val localImageUri: String? = null,
    val caption: String = "",
    val isTextbookVerified: Boolean = true,
    val pedagogicalHint: String = "",
)

@JsonClass(generateAdapter = true)
data class CanonicalLessonContent(
    val schemaVersion: String = "bbm-prof-canonical/1.0",
    val subjectName: String = "",
    val levelName: String = "",
    val academicYear: String = "2026-2027",
    val domain: String = "",
    val section: String = "",
    val learningResource: String = "",
    val finalCompetence: String = "",
    val competenceComponents: List<String> = emptyList(),
    val learningObjectives: List<String> = emptyList(),
    val problemSituation: String = "",
    val stages: List<LessonStage> = emptyList(),
    val institutionalSummary: String = "",
    val homeworkOrExtension: String = "",
    val visualSupports: List<IllustratedSupport> = emptyList(),
    val citations: List<CitationRef> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class GroupTask(
    val id: String = "",
    val label: String = "",
    val instructions: String = "",
    val documentSupport: String = "",
    val expectedOutputFormat: String = "",
    val timeMinutes: Int = 10,
)

@JsonClass(generateAdapter = true)
data class GroupSheetContent(
    val schemaVersion: String = "bbm-prof-group/1.0",
    val title: String = "",
    val groupRules: List<String> = emptyList(),
    val contextSituation: String = "",
    val tasks: List<GroupTask> = emptyList(),
    val hintsWithoutConclusion: List<String> = emptyList(),
    val selfEvaluationChecklist: List<String> = emptyList(),
    val visualSupports: List<IllustratedSupport> = emptyList(),
    val citations: List<CitationRef> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class SlideItem(
    val slideNumber: Int = 1,
    val title: String = "",
    val bulletPoints: List<String> = emptyList(),
    val visualSuggestion: String = "",
    val teacherNotes: String = "",
)

@JsonClass(generateAdapter = true)
data class PresentationContent(
    val schemaVersion: String = "bbm-prof-slides/1.0",
    val title: String = "",
    val subtitle: String = "",
    val slides: List<SlideItem> = emptyList(),
    val citations: List<CitationRef> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class QualityCheckItem(
    val ruleKey: String = "",
    val label: String = "",
    val status: String = QualityStatus.VERIFIED.name,
    val detail: String = "",
)

@JsonClass(generateAdapter = true)
data class QualityReport(
    val overallStatus: String = QualityStatus.VERIFIED.name,
    val scorePercent: Int = 100,
    val totalMinutes: Int = 60,
    val expectedMinutes: Int = 60,
    val checks: List<QualityCheckItem> = emptyList(),
    val checkedAt: Long = System.currentTimeMillis(),
)

data class RetrievedChunk(
    val chunkId: String,
    val documentId: String,
    val documentTitle: String,
    val docType: ReferenceDocType,
    val pageNumber: Int,
    val sectionTitle: String,
    val contentText: String,
    val score: Float,
)

data class VerificationGuardResult(
    val canProceed: Boolean,
    val missingDocTypes: List<ReferenceDocType>,
    val presentDocTypes: List<ReferenceDocType>,
    val message: String,
)

enum class GenerationMode(val labelAr: String, val shortAr: String) {
    CLOUD_GEMINI("الذكاء الاصطناعي السحابي (Gemini)", "سحابي Gemini"),
    LOCAL_OFFLINE("المحرك المحلي (بلا إنترنت)", "محلي بلا إنترنت");

    companion object {
        fun fromName(raw: String?, defaultMode: GenerationMode = LOCAL_OFFLINE): GenerationMode =
            entries.firstOrNull { it.name == raw } ?: defaultMode
    }
}

data class GenerationRequest(
    val subjectId: String,
    val subjectName: String,
    val levelId: String,
    val levelName: String,
    val academicYear: String,
    val docType: PedagogicalDocType,
    val learningResource: String,
    val durationMinutes: Int,
    val parentLessonId: String? = null,
    val templateId: String? = null,
    val selectedTemplateName: String = "",
    val selectedReferenceIds: Set<String> = emptySet(),
    val teacherNotes: String = "",
    val mode: GenerationMode = GenerationMode.LOCAL_OFFLINE,
)

fun computeContentHash(raw: String): String {
    val digest = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray(Charsets.UTF_8))
    return digest.take(6).joinToString("") { "%02x".format(it) }
}
