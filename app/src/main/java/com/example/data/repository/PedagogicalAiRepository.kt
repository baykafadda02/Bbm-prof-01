package com.example.data.repository

import com.example.core.database.CurriculumPackCatalog
import com.example.core.export.VisualSupportCatalog
import com.example.data.model.CanonicalLessonContent
import com.example.data.model.CitationRef
import com.example.data.model.GenerationMode
import com.example.data.model.GenerationRequest
import com.example.data.model.GroupSheetContent
import com.example.data.model.GroupTask
import com.example.data.model.LessonStage
import com.example.data.model.PresentationContent
import com.example.data.model.RetrievedChunk
import com.example.data.model.SlideItem

/**
 * Unified abstraction for pedagogical generation supporting Dual Mode:
 * - Cloud Gemini generation via Firebase AI Logic (Firebase.ai + App Check)
 * - Local Offline RAG-grounded engine when offline or selected by the teacher.
 */
interface PedagogicalAiRepository {
    val isLiveGeminiEnabled: Boolean

    suspend fun generateLessonPlan(
        request: GenerationRequest,
        retrievedChunks: List<RetrievedChunk>,
    ): CanonicalLessonContent

    suspend fun generateGroupSheet(
        request: GenerationRequest,
        retrievedChunks: List<RetrievedChunk>,
        parentLesson: CanonicalLessonContent?,
    ): GroupSheetContent

    suspend fun generatePresentation(
        request: GenerationRequest,
        retrievedChunks: List<RetrievedChunk>,
        parentLesson: CanonicalLessonContent?,
    ): PresentationContent
}

class DualPedagogicalAiRepository(
    override val isLiveGeminiEnabled: Boolean = false,
    private val localRepo: PlaceholderPedagogicalAiRepository = PlaceholderPedagogicalAiRepository(),
) : PedagogicalAiRepository {
    private val cloudRepo: FirebaseAiPedagogicalRepository by lazy {
        FirebaseAiPedagogicalRepository()
    }

    override suspend fun generateLessonPlan(
        request: GenerationRequest,
        retrievedChunks: List<RetrievedChunk>,
    ): CanonicalLessonContent = when {
        request.mode == GenerationMode.CLOUD_GEMINI && isLiveGeminiEnabled ->
            cloudRepo.generateLessonPlan(request, retrievedChunks)
        else -> localRepo.generateLessonPlan(request, retrievedChunks)
    }

    override suspend fun generateGroupSheet(
        request: GenerationRequest,
        retrievedChunks: List<RetrievedChunk>,
        parentLesson: CanonicalLessonContent?,
    ): GroupSheetContent = when {
        request.mode == GenerationMode.CLOUD_GEMINI && isLiveGeminiEnabled ->
            cloudRepo.generateGroupSheet(request, retrievedChunks, parentLesson)
        else -> localRepo.generateGroupSheet(request, retrievedChunks, parentLesson)
    }

    override suspend fun generatePresentation(
        request: GenerationRequest,
        retrievedChunks: List<RetrievedChunk>,
        parentLesson: CanonicalLessonContent?,
    ): PresentationContent = when {
        request.mode == GenerationMode.CLOUD_GEMINI && isLiveGeminiEnabled ->
            cloudRepo.generatePresentation(request, retrievedChunks, parentLesson)
        else -> localRepo.generatePresentation(request, retrievedChunks, parentLesson)
    }
}

class PlaceholderPedagogicalAiRepository : PedagogicalAiRepository {
    override val isLiveGeminiEnabled: Boolean = false

    override suspend fun generateLessonPlan(
        request: GenerationRequest,
        retrievedChunks: List<RetrievedChunk>,
    ): CanonicalLessonContent {
        val citations = retrievedChunks.take(4).map {
            CitationRef(
                docId = it.documentId,
                docTitle = it.documentTitle,
                docType = it.docType.labelAr,
                pageNumber = it.pageNumber,
                excerpt = it.contentText.take(120),
            )
        }
        val d = request.durationMinutes.coerceAtLeast(30)
        val s1 = (d * 0.12).toInt().coerceAtLeast(5)
        val s2 = (d * 0.25).toInt().coerceAtLeast(10)
        val s3 = (d * 0.30).toInt().coerceAtLeast(15)
        val s4 = (d * 0.18).toInt().coerceAtLeast(8)
        val s5 = (d - (s1 + s2 + s3 + s4)).coerceAtLeast(5)

        val spec = CurriculumPackCatalog.specFor(request.subjectId, request.levelId)
        val leadSnippet = retrievedChunks.firstOrNull()?.contentText
            ?.take(160)
            ?: spec.textbookExcerpt

        val notesSuffix = if (request.teacherNotes.isNotBlank()) {
            " (توجيه الأستاذ: ${request.teacherNotes.take(90)})"
        } else {
            ""
        }

        return CanonicalLessonContent(
            subjectName = request.subjectName,
            levelName = request.levelName,
            academicYear = request.academicYear,
            domain = spec.domainAr,
            section = spec.sectionAr,
            learningResource = request.learningResource,
            finalCompetence = spec.finalCompetenceAr,
            competenceComponents = listOf(
                "توظيف السندات والملاحظات المعتمدة لاستخلاص المفاهيم المرتبطة بـ ${request.learningResource}.",
                "الالتزام بمنهجية مادة ${request.subjectName} لمستوى ${request.levelName}.",
                "ربط المورد التعلمي بالمعارف السابقة وبناء استنتاجات دقيقة.",
            ),
            learningObjectives = listOf(
                "يحلل سندات المورد (${request.learningResource}) لاستخراج المعطيات الأساسية.",
                "يصوغ خلاصة مهيكلة تبرز المفاهيم الرسمية دون تجاوز حدود البرنامج السنوي.",
            ),
            problemSituation = "انطلاقاً من المراجع الرسمية لمستوى ${request.levelName} (ص ${citations.firstOrNull()?.pageNumber ?: 14}) حول «${request.learningResource}»: $leadSnippet$notesSuffix",
            stages = listOf(
                LessonStage(
                    id = "stage_1",
                    title = "وضعية الانطلاق وتقويم المكتسبات",
                    durationMinutes = s1,
                    teacherActivity = "يعرض الوضعية المشكلة ويستثير تصورات المتعلمين حول ${request.learningResource}.",
                    learnerActivity = "يسترجع المكتسبات القبلية ويقترح فرضيات مبدئية قابلة للاختبار.",
                    teachingAids = "السبورة + سند الانطلاق (ص ${citations.firstOrNull()?.pageNumber ?: 14})",
                    evaluationIndicator = "طرح إشكالية واضحة وصياغة فرضيتين منطقيتين على الأقل.",
                ),
                LessonStage(
                    id = "stage_2",
                    title = "النشاط الأول: تحليل السندات واستخراج المعطيات",
                    durationMinutes = s2,
                    teacherActivity = "يوجه الأفواج نحو تحليل المعطى المرجعي: «$leadSnippet».",
                    learnerActivity = "يلاحظ الوثيقة ضمن فوجه ويستخرج الملاحظات والمعطيات المسجلة.",
                    teachingAids = "بطاقة العمل الفوجي + الكتاب المدرسي (${request.levelName})",
                    evaluationIndicator = "استخراج معطيات دقيقة ومنظمة من السند المرفق.",
                ),
                LessonStage(
                    id = "stage_3",
                    title = "النشاط الثاني: المناقشة وبناء المفهوم",
                    durationMinutes = s3,
                    teacherActivity = "يناقش نتائج الأفواج ويساعد على الربط المنطقي لتصويب الفرضيات.",
                    learnerActivity = "يقارن بين النتائج ويبني التفسير المعتمد للمورد ${request.learningResource}.",
                    teachingAids = "مخطط توضيحي + جهاز العرض",
                    evaluationIndicator = "تفسير سليم وخالٍ من الخلط المفاهيمي.",
                ),
                LessonStage(
                    id = "stage_4",
                    title = "إرساء الموارد والحوصلة التركيبية",
                    durationMinutes = s4,
                    teacherActivity = "يقود صياغة الحوصلة النهائية المتوافقة مع حدود منهاج ${request.levelName}.",
                    learnerActivity = "يساهم في صياغة الاستنتاج ويُدوّنه على كراسه.",
                    teachingAids = "السبورة التفاعلية / المخطط التركيبي",
                    evaluationIndicator = "التزام الحوصلة بالمصطلحات الرسمية المعتمدة.",
                ),
                LessonStage(
                    id = "stage_5",
                    title = "تقويم تكويني وإدماج بسيط",
                    durationMinutes = s5,
                    teacherActivity = "يطرح سؤال تطبيق مباشر لقياس تحقق مؤشرات الكفاءة.",
                    learnerActivity = "يجيب فردياً في زمن محدد ويصحح أخطاءه بتوجيه الأستاذ.",
                    teachingAids = "ورقة تقويم سريع",
                    evaluationIndicator = "إجابة صحيحة بنسبة تفوق 75% لدى المتعلمين.",
                ),
            ),
            institutionalSummary = "خلاصة محلية مبنية على المراجع الرسمية (${request.levelName}): $leadSnippet",
            homeworkOrExtension = "مراجعة السند ص ${citations.firstOrNull()?.pageNumber ?: 14} وإعداد ملخص يربط بين المفاهيم الأساسية لـ ${request.learningResource}.",
            visualSupports = VisualSupportCatalog.suggestForTopic(
                topic = request.learningResource,
                subjectId = request.subjectId,
                forGroupSheet = false,
            ),
            citations = citations,
        )
    }

    override suspend fun generateGroupSheet(
        request: GenerationRequest,
        retrievedChunks: List<RetrievedChunk>,
        parentLesson: CanonicalLessonContent?,
    ): GroupSheetContent {
        val citations = retrievedChunks.take(3).map {
            CitationRef(
                docId = it.documentId,
                docTitle = it.documentTitle,
                docType = it.docType.labelAr,
                pageNumber = it.pageNumber,
                excerpt = it.contentText.take(100),
            )
        }
        val refPage = citations.firstOrNull()?.pageNumber ?: 14
        val perTask = (request.durationMinutes / 3).coerceIn(8, 18)

        return GroupSheetContent(
            title = "بطاقة عمل فوجي: ${request.learningResource}",
            groupRules = listOf(
                "توزيع الأدوار داخل الفوج (مسيّر، كاتب، مقرر، ضابط للوقت).",
                "الاعتماد الحصري على السندات المرفقة والكتاب المدرسي (${request.levelName}).",
                "تدوين الملاحظات بوضوح قبل صياغة التفسير المقترح.",
            ),
            contextSituation = parentLesson?.problemSituation
                ?: "بناءً على سندات الكتاب المدرسي (ص $refPage)، يعمل الفوج على تقصي معطيات «${request.learningResource}» واقتراح تفسير أولي دون التسرع في الأحكام.",
            tasks = listOf(
                GroupTask(
                    id = "task_1",
                    label = "المهمة 1: الملاحظة والاستخراج",
                    instructions = "تفحّص السند ص $refPage داخل الفوج ثم سجّل أهم المعطيات والمؤشرات الواردة في الوثيقة.",
                    documentSupport = citations.firstOrNull()?.docTitle ?: "الكتاب المدرسي الرسمي",
                    expectedOutputFormat = "جدول من عمودين: (المعطى الملاحظ / المؤشر)",
                    timeMinutes = perTask,
                ),
                GroupTask(
                    id = "task_2",
                    label = "المهمة 2: التحليل وطرح الفرضية",
                    instructions = "قارن بين المعطيات المستخرجة، ثم اقترح تفسيراً أو فرضية لموضوع «${request.learningResource}».",
                    documentSupport = citations.getOrNull(1)?.docTitle ?: "الوثيقة المرافقة",
                    expectedOutputFormat = "جملتان موجزتان + فرضية قابلة للتحقق",
                    timeMinutes = perTask,
                ),
                GroupTask(
                    id = "task_3",
                    label = "المهمة 3: إعداد العرض الشفهي للفوج",
                    instructions = "حضّر عرضاً مدته دقيقتان لمناقشة نتائج فوجك أمام بقية الأفواج مع الاستدلال بأرقام الصفحات.",
                    documentSupport = "ورقة عمل الفوج",
                    expectedOutputFormat = "مخطط سهمي أو 3 نقاط رئيسية للمقرر",
                    timeMinutes = (request.durationMinutes - perTask * 2).coerceAtLeast(5),
                ),
            ),
            hintsWithoutConclusion = listOf(
                "ركّزوا على العناصر المتغيرة والمفاتيح الواردة في السند.",
                "استدلّوا برقم الصفحة عند تقديم كل إجابة.",
            ),
            selfEvaluationChecklist = listOf(
                "هل شارك جميع أعضاء الفوج في المناقشة؟",
                "هل التزمنا بالوقت المحدد لكل مهمة؟",
                "هل دعمنا إجابتنا بسند واضح من الكتاب؟",
            ),
            visualSupports = parentLesson?.visualSupports?.takeIf { it.isNotEmpty() }
                ?: VisualSupportCatalog.suggestForTopic(
                    topic = request.learningResource,
                    subjectId = request.subjectId,
                    forGroupSheet = true,
                ),
            citations = citations,
        )
    }

    override suspend fun generatePresentation(
        request: GenerationRequest,
        retrievedChunks: List<RetrievedChunk>,
        parentLesson: CanonicalLessonContent?,
    ): PresentationContent {
        val citations = retrievedChunks.take(3).map {
            CitationRef(
                docId = it.documentId,
                docTitle = it.documentTitle,
                docType = it.docType.labelAr,
                pageNumber = it.pageNumber,
                excerpt = it.contentText.take(100),
            )
        }
        val spec = CurriculumPackCatalog.specFor(request.subjectId, request.levelId)
        return PresentationContent(
            title = request.learningResource,
            subtitle = "${request.subjectName} • ${request.levelName} • ${request.academicYear}",
            slides = listOf(
                SlideItem(
                    slideNumber = 1,
                    title = request.learningResource,
                    bulletPoints = listOf(
                        "المادة: ${request.subjectName} (${spec.domainAr})",
                        "المستوى: ${request.levelName} | المدة: ${request.durationMinutes} دقيقة",
                        "السنة الدراسية: ${request.academicYear}",
                    ),
                    visualSuggestion = "خلفية أكاديمية باللون الأخضر الزمردي مع عنوان المورد.",
                    teacherNotes = "افتتاح الحصة وتذكير المتعلمين بسياق المقطع التعلمي.",
                ),
                SlideItem(
                    slideNumber = 2,
                    title = "وضعية الانطلاق والتساؤل",
                    bulletPoints = listOf(
                        parentLesson?.problemSituation ?: spec.textbookExcerpt,
                        "ما الفرضيات التي تقترحونها؟",
                    ),
                    visualSuggestion = "صورة مكبرة لسند الانطلاق من الكتاب المدرسي.",
                    teacherNotes = "استقبال 3 فرضيات دون تصويب فوري لتعزيز التقصي.",
                ),
                SlideItem(
                    slideNumber = 3,
                    title = "استثمار السندات المرجعية",
                    bulletPoints = retrievedChunks.take(3).map {
                        "${it.sectionTitle} (${it.docType.shortAr}، ص ${it.pageNumber})"
                    }.ifEmpty { listOf("تحليل السندات المعتمدة من المكتبة المرجعية.") },
                    visualSuggestion = "بطاقات مقارنة ثنائية أو مخطط مرقم بخط واضح.",
                    teacherNotes = "إتاحة زمن للعمل الفوجي قبل عرض التحليل المشترك.",
                ),
                SlideItem(
                    slideNumber = 4,
                    title = "مناقشة النتائج وتصويب الفرضيات",
                    bulletPoints = listOf(
                        "عرض مقرر كل فوج لنتائج الملاحظة.",
                        "مقارنة الفرضيات الأولية بالمعطيات الموثقة.",
                        "الاحتفاظ بالتفسيرات الصحيحة فقط.",
                    ),
                    visualSuggestion = "جدول تصنيف الفرضيات (مقبولة / مرفوضة مع التعليل).",
                    teacherNotes = "الحرص على استخدام المصطلحات الرسمية للمنهاج.",
                ),
                SlideItem(
                    slideNumber = 5,
                    title = "الخلاصة التركيبية والتقويم السريع",
                    bulletPoints = listOf(
                        parentLesson?.institutionalSummary ?: spec.textbookExcerpt,
                        "سؤال تقويمي: طبّق ما تعلمته على وضعية مشابهة.",
                    ),
                    visualSuggestion = "خريطة ذهنية ملونة بالفيروزي والذهبي لتثبيت المورد.",
                    teacherNotes = "تخصيص الدقائق الأخيرة للتدوين والتقويم التكويني.",
                ),
            ),
            citations = citations,
        )
    }
}
