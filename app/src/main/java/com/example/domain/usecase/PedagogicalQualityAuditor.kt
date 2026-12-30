package com.example.domain.usecase

import com.example.core.database.PedagogicalDocumentEntity
import com.example.core.database.ReferenceDocumentEntity
import com.example.data.model.CanonicalLessonContent
import com.example.data.model.GroupSheetContent
import com.example.data.model.PresentationContent
import com.example.data.model.QualityCheckItem
import com.example.data.model.QualityReport
import com.example.data.model.QualityStatus

object PedagogicalQualityAuditor {

    private val spoilerPhrases = listOf(
        "الخلاصة:", "نستنتج ان", "الإرساء المعرفي", "الحوصلة النهائية", "الاجابه الصحيحه هي",
    )

    fun auditLessonPlan(
        content: CanonicalLessonContent,
        expectedMinutes: Int,
        activeReferenceDocs: List<ReferenceDocumentEntity>,
    ): QualityReport {
        val checks = mutableListOf<QualityCheckItem>()
        val totalMinutes = content.stages.sumOf { it.durationMinutes }

        // 1. Time budget check
        val timeOk = totalMinutes == expectedMinutes
        checks.add(
            QualityCheckItem(
                ruleKey = "time_budget",
                label = "توازن الزمن البيداغوجي",
                status = if (timeOk) QualityStatus.VERIFIED.name else QualityStatus.NEEDS_REVIEW.name,
                detail = if (timeOk) {
                    "مجموع أزمنة المراحل ($totalMinutes د) مطابق تماماً لمدة الحصة ($expectedMinutes د)."
                } else {
                    "مجموع أزمنة المراحل ($totalMinutes د) لا يطابق مدة الحصة ($expectedMinutes د)."
                },
            ),
        )

        // 2. Competence components check
        val compOk = content.finalCompetence.isNotBlank() &&
            content.competenceComponents.size >= 2 &&
            content.learningObjectives.isNotEmpty()
        checks.add(
            QualityCheckItem(
                ruleKey = "competence_coverage",
                label = "اكتمال الكفاءة ومركباتها",
                status = if (compOk) QualityStatus.VERIFIED.name else QualityStatus.NEEDS_REVIEW.name,
                detail = if (compOk) {
                    "الكفاءة الختامية و${content.competenceComponents.size} مركبات و${content.learningObjectives.size} أهداف تعلمية محددة."
                } else {
                    "يرجى استكمال الكفاءة الختامية ومركبتين على الأقل."
                },
            ),
        )

        // 3. Citations validity check
        val activeIds = activeReferenceDocs.map { it.id }.toSet()
        val guard = HybridRetrievalEngine.verifyReferences(activeReferenceDocs)
        val validCitations = content.citations.isNotEmpty() &&
            content.citations.all { it.pageNumber > 0 && (activeIds.isEmpty() || it.docId in activeIds) }
        val citationStatus = when {
            !guard.canProceed -> QualityStatus.MISSING_REFERENCE
            validCitations -> QualityStatus.VERIFIED
            else -> QualityStatus.NEEDS_REVIEW
        }
        checks.add(
            QualityCheckItem(
                ruleKey = "citations_integrity",
                label = "موثوقية الإحالات وأرقام الصفحات",
                status = citationStatus.name,
                detail = when (citationStatus) {
                    QualityStatus.VERIFIED -> "${content.citations.size} إحالة موثقة ومطابقة لمراجع فعالة في المكتبة."
                    QualityStatus.MISSING_REFERENCE -> guard.message
                    QualityStatus.NEEDS_REVIEW -> "توجد إحالات غير مربوطة بمرجع فعال أو بدون رقم صفحة صالح."
                },
            ),
        )

        // 4. Stage completeness check
        val allStagesFilled = content.stages.isNotEmpty() && content.stages.all {
            it.title.isNotBlank() && it.teacherActivity.isNotBlank() && it.learnerActivity.isNotBlank()
        }
        checks.add(
            QualityCheckItem(
                ruleKey = "stages_completeness",
                label = "ثنائية نشاط الأستاذ والمتعلم",
                status = if (allStagesFilled) QualityStatus.VERIFIED.name else QualityStatus.NEEDS_REVIEW.name,
                detail = if (allStagesFilled) {
                    "جميع المراحل (${content.stages.size}) تتضمن نشاط الأستاذ ونشاط المتعلم."
                } else {
                    "إحدى المراحل تفتقر لنشاط الأستاذ أو المتعلم."
                },
            ),
        )

        // 5. Visual supports textbook alignment check
        val visualOk = content.visualSupports.isNotEmpty() &&
            content.visualSupports.all { it.isTextbookVerified && it.pageNumber > 0 && it.figureRef.isNotBlank() }
        checks.add(
            QualityCheckItem(
                ruleKey = "visual_supports_alignment",
                label = "مطابقة السندات المصورة للكتاب المدرسي",
                status = if (visualOk) QualityStatus.VERIFIED.name else QualityStatus.NEEDS_REVIEW.name,
                detail = if (visualOk) {
                    "يتضمن الدرس ${content.visualSupports.size} سند مصوّر موثّق برقم الوثيقة وصفحة الكتاب المدرسي."
                } else if (content.visualSupports.isEmpty()) {
                    "لا توجد سندات مصورة مرفقة — يُنصح بإدراج رسم تخطيطي أو صورة مطابقة للكتاب المدرسي."
                } else {
                    "تحقّق من توثيق رقم الصفحة والوثيقة وتأكيد مطابقة كل سند مصوّر للكتاب المدرسي."
                },
            ),
        )

        return summarizeReport(checks, totalMinutes, expectedMinutes)
    }

    fun auditGroupSheet(
        content: GroupSheetContent,
        expectedMinutes: Int,
        activeReferenceDocs: List<ReferenceDocumentEntity>,
    ): QualityReport {
        val checks = mutableListOf<QualityCheckItem>()
        val totalMinutes = content.tasks.sumOf { it.timeMinutes }

        // 1. Anti-spoiler check (never leak final conclusion in student worksheet)
        val combinedText = HybridRetrievalEngine.normalizeArabic(
            content.tasks.joinToString(" ") { "${it.instructions} ${it.documentSupport}" } +
                " " + content.hintsWithoutConclusion.joinToString(" "),
        )
        val foundSpoiler = spoilerPhrases.firstOrNull {
            combinedText.contains(HybridRetrievalEngine.normalizeArabic(it))
        }
        checks.add(
            QualityCheckItem(
                ruleKey = "anti_spoiler",
                label = "عدم كشف الاستنتاج النهائي للمتعلم",
                status = if (foundSpoiler == null) QualityStatus.VERIFIED.name else QualityStatus.NEEDS_REVIEW.name,
                detail = if (foundSpoiler == null) {
                    "المهام والتوجيهات موجهة لبناء المعرفة دون تسريب الخلاصة."
                } else {
                    "تم رصد عبارة قد تكشف الاستنتاج النهائي ($foundSpoiler) — يوصى بتعديلها."
                },
            ),
        )

        // 2. Time balance check
        val timeOk = totalMinutes <= expectedMinutes && totalMinutes > 0
        checks.add(
            QualityCheckItem(
                ruleKey = "group_time",
                label = "تناسب زمن التعليمات مع الحصة",
                status = if (timeOk) QualityStatus.VERIFIED.name else QualityStatus.NEEDS_REVIEW.name,
                detail = "زمن أنشطة الفوج: $totalMinutes د من أصل $expectedMinutes د للحصة.",
            ),
        )

        // 3. Citations check
        val validCitations = content.citations.isNotEmpty() && content.citations.all { it.pageNumber > 0 }
        val guard = HybridRetrievalEngine.verifyReferences(activeReferenceDocs)
        checks.add(
            QualityCheckItem(
                ruleKey = "sheet_citations",
                label = "إسناد السندات إلى الكتاب المدرسي",
                status = when {
                    !guard.canProceed -> QualityStatus.MISSING_REFERENCE.name
                    validCitations -> QualityStatus.VERIFIED.name
                    else -> QualityStatus.NEEDS_REVIEW.name
                },
                detail = if (validCitations) {
                    "السندات موثقة بـ ${content.citations.size} إحالات مرجعية."
                } else {
                    "أضف مرجع السند أو رقم الصفحة في الكتاب المدرسي."
                },
            ),
        )

        // 4. Visual supports alignment check for student group sheet
        val sheetVisualOk = content.visualSupports.isNotEmpty() &&
            content.visualSupports.all { it.isTextbookVerified && it.pageNumber > 0 && it.figureRef.isNotBlank() }
        checks.add(
            QualityCheckItem(
                ruleKey = "sheet_visual_supports",
                label = "إرفاق سندات مصورة مطابقة للكتاب المدرسي",
                status = if (sheetVisualOk) QualityStatus.VERIFIED.name else QualityStatus.NEEDS_REVIEW.name,
                detail = if (sheetVisualOk) {
                    "البطاقة مزوّدة بـ ${content.visualSupports.size} سند مصوّر مطابق وموثق برقم الصفحة."
                } else {
                    "أرفق صورة السند أو الرسم التخطيطي المطابق للكتاب المدرسي داخل بطاقة العمل الفوجي."
                },
            ),
        )

        return summarizeReport(checks, totalMinutes, expectedMinutes)
    }

    fun auditPresentation(
        content: PresentationContent,
        expectedMinutes: Int,
    ): QualityReport {
        val checks = listOf(
            QualityCheckItem(
                ruleKey = "slide_density",
                label = "توازن عدد الشرائح ونقاطها",
                status = if (content.slides.size in 4..14) QualityStatus.VERIFIED.name else QualityStatus.NEEDS_REVIEW.name,
                detail = "يتضمن العرض ${content.slides.size} شرائح قابلة للعرض التدريجي داخل القسم.",
            ),
            QualityCheckItem(
                ruleKey = "visual_cues",
                label = "تضمين مقترحات بصرية وملاحظات الأستاذ",
                status = if (content.slides.all { it.visualSuggestion.isNotBlank() }) QualityStatus.VERIFIED.name else QualityStatus.NEEDS_REVIEW.name,
                detail = "تم التحقق من وجود مقترحات توضيحية لكل شريحة.",
            ),
            QualityCheckItem(
                ruleKey = "slides_citations",
                label = "توثيق المصادر العلمية",
                status = if (content.citations.isNotEmpty()) QualityStatus.VERIFIED.name else QualityStatus.NEEDS_REVIEW.name,
                detail = "عدد المراجع الموثقة في العرض: ${content.citations.size}.",
            ),
        )
        return summarizeReport(checks, expectedMinutes, expectedMinutes)
    }

    fun isChildOutOfSync(
        child: PedagogicalDocumentEntity,
        parentMap: Map<String, PedagogicalDocumentEntity>,
    ): Boolean {
        val parentId = child.parentLessonId ?: return false
        val parent = parentMap[parentId] ?: return false
        val versionMismatch = child.sourceLessonVersion != null && child.sourceLessonVersion != parent.versionNumber
        val hashMismatch = child.sourceLessonHash != null && child.sourceLessonHash != parent.contentHash
        return versionMismatch || hashMismatch
    }

    private fun summarizeReport(
        checks: List<QualityCheckItem>,
        totalMinutes: Int,
        expectedMinutes: Int,
    ): QualityReport {
        val passed = checks.count { it.status == QualityStatus.VERIFIED.name }
        val score = if (checks.isEmpty()) 100 else ((passed * 100) / checks.size)
        val overall = when {
            checks.any { it.status == QualityStatus.MISSING_REFERENCE.name } -> QualityStatus.MISSING_REFERENCE
            checks.any { it.status == QualityStatus.NEEDS_REVIEW.name } -> QualityStatus.NEEDS_REVIEW
            else -> QualityStatus.VERIFIED
        }
        return QualityReport(
            overallStatus = overall.name,
            scorePercent = score,
            totalMinutes = totalMinutes,
            expectedMinutes = expectedMinutes,
            checks = checks,
            checkedAt = System.currentTimeMillis(),
        )
    }
}
