package com.example.data.repository

import android.util.Log
import com.example.core.export.VisualSupportCatalog
import com.example.data.model.CanonicalLessonContent
import com.example.data.model.CitationRef
import com.example.data.model.GenerationRequest
import com.example.data.model.GroupSheetContent
import com.example.data.model.GroupTask
import com.example.data.model.LessonStage
import com.example.data.model.PresentationContent
import com.example.data.model.RetrievedChunk
import com.example.data.model.SlideItem
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject

private const val TAG = "FirebaseAiPedagogical"
private const val PRIMARY_MODEL_NAME = "gemini-4-hydrogen"
private const val FALLBACK_MODEL_NAME = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

class PedagogicalAiException(message: String, cause: Throwable? = null) : Exception(message, cause)

class FirebaseAiPedagogicalRepository : PedagogicalAiRepository {
    override val isLiveGeminiEnabled: Boolean = true

    private val pedagogicalSystemInstruction: Content by lazy {
        content {
            text(
                "أنت خبير تربوي ومفتش في التعليم المتوسط الجزائري. " +
                    "تُنتج وثائق بيداغوجية رسمية صارمة التزام بالمنهاج الجزائري وبالمقاطع المرجعية المسترجعة فقط، " +
                    "دون اختلاق معطيات أو تجاوز حدود المستوى الدراسي. " +
                    "إذا كانت المادة لغة أجنبية (الفرنسية أو الإنجليزية) فلتكن المصطلحات التربوية والمحتوى متوافقين مع لغة التدريس مع توضيحات دقيقة. " +
                    "احرص على أن يكون مجموع مدد المراحل أو المهام مساوياً تماماً للمدة المطلوبة، وأن تخلو بطاقة العمل الفوجي من كشف الخلاصة النهائية.",
            )
        }
    }

    private val lessonSchema: Schema by lazy {
        Schema.obj(
            properties = mapOf(
                "domain" to Schema.string("الميدان التعلمي الرسمي"),
                "section" to Schema.string("المقطع التعلمي"),
                "finalCompetence" to Schema.string("الكفاءة الختامية الرسمية"),
                "competenceComponents" to Schema.array(Schema.string(), "مركبات الكفاءة"),
                "learningObjectives" to Schema.array(Schema.string(), "أهداف التعلم"),
                "problemSituation" to Schema.string("وضعية الانطلاق المشكلة"),
                "stages" to Schema.array(
                    items = Schema.obj(
                        properties = mapOf(
                            "id" to Schema.string("معرف المرحلة مثل stage_1"),
                            "title" to Schema.string("عنوان المرحلة"),
                            "durationMinutes" to Schema.integer("المدة بالدقائق"),
                            "teacherActivity" to Schema.string("نشاط الأستاذ"),
                            "learnerActivity" to Schema.string("نشاط المتعلم"),
                            "teachingAids" to Schema.string("الوسائل التعليمية والسندات"),
                            "evaluationIndicator" to Schema.string("مؤشر التقويم"),
                        ),
                    ),
                    description = "مراحل سير الحصة من 4 إلى 5 مراحل",
                ),
                "institutionalSummary" to Schema.string("الحوصلة التركيبية / الإرساء المعرفي"),
                "homeworkOrExtension" to Schema.string("الامتداد أو الواجب المنزلي"),
            ),
        )
    }

    private val groupSheetSchema: Schema by lazy {
        Schema.obj(
            properties = mapOf(
                "title" to Schema.string("عنوان بطاقة العمل الفوجي"),
                "groupRules" to Schema.array(Schema.string(), "قواعد عمل الفوج"),
                "contextSituation" to Schema.string("السياق والوضعية المقدمة للأفواج"),
                "tasks" to Schema.array(
                    items = Schema.obj(
                        properties = mapOf(
                            "id" to Schema.string("معرف المهمة مثل task_1"),
                            "label" to Schema.string("عنوان المهمة"),
                            "instructions" to Schema.string("تعليمة دقيقة للفوج"),
                            "documentSupport" to Schema.string("السند المرجعي ورقم الصفحة"),
                            "expectedOutputFormat" to Schema.string("شكل المنتوج المنتظر"),
                            "timeMinutes" to Schema.integer("الزمن بالدقائق"),
                        ),
                    ),
                    description = "مهام متدرجة للفوج",
                ),
                "hintsWithoutConclusion" to Schema.array(Schema.string(), "توجيهات مساعدة دون كشف الاستنتاج النهائي"),
                "selfEvaluationChecklist" to Schema.array(Schema.string(), "شبكة التقويم الذاتي للفوج"),
            ),
        )
    }

    private val presentationSchema: Schema by lazy {
        Schema.obj(
            properties = mapOf(
                "title" to Schema.string("عنوان العرض التقديمي"),
                "subtitle" to Schema.string("العنوان الفرعي"),
                "slides" to Schema.array(
                    items = Schema.obj(
                        properties = mapOf(
                            "slideNumber" to Schema.integer("رقم الشريحة التسلسلي"),
                            "title" to Schema.string("عنوان الشريحة"),
                            "bulletPoints" to Schema.array(Schema.string(), "نقاط مركزة للعرض في القسم"),
                            "visualSuggestion" to Schema.string("المقترح البصري والمخطط"),
                            "teacherNotes" to Schema.string("ملاحظات وتوجيهات الأستاذ أثناء الإلقاء"),
                        ),
                    ),
                    description = "شرائح العرض التقديمي من 5 إلى 7 شرائح",
                ),
            ),
        )
    }

    private fun buildJsonModel(
        modelName: String,
        level: ThinkingLevel,
        schema: Schema,
        maxTokens: Int,
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        systemInstruction = pedagogicalSystemInstruction,
        generationConfig = generationConfig {
            responseMimeType = "application/json"
            responseSchema = schema
            maxOutputTokens = maxTokens
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
        },
    )

    private val primaryLessonModel by lazy { buildJsonModel(PRIMARY_MODEL_NAME, ThinkingLevel.LOW, lessonSchema, 6144) }
    private val fallbackLessonModel by lazy { buildJsonModel(FALLBACK_MODEL_NAME, ThinkingLevel.MINIMAL, lessonSchema, 6144) }

    private val primaryGroupModel by lazy { buildJsonModel(PRIMARY_MODEL_NAME, ThinkingLevel.LOW, groupSheetSchema, 4096) }
    private val fallbackGroupModel by lazy { buildJsonModel(FALLBACK_MODEL_NAME, ThinkingLevel.MINIMAL, groupSheetSchema, 4096) }

    private val primaryPresModel by lazy { buildJsonModel(PRIMARY_MODEL_NAME, ThinkingLevel.LOW, presentationSchema, 4096) }
    private val fallbackPresModel by lazy { buildJsonModel(FALLBACK_MODEL_NAME, ThinkingLevel.MINIMAL, presentationSchema, 4096) }

    override suspend fun generateLessonPlan(
        request: GenerationRequest,
        retrievedChunks: List<RetrievedChunk>,
    ): CanonicalLessonContent {
        val prompt = buildContextPrompt("مذكرة بيداغوجية مفصلة", request, retrievedChunks, null)
        val rawJson = streamStructuredJson(primaryLessonModel, fallbackLessonModel, prompt)
        val obj = parseJsonObject(rawJson)
        val stages = parseLessonStages(obj.optJSONArray("stages"), request.durationMinutes)
        return CanonicalLessonContent(
            subjectName = request.subjectName,
            levelName = request.levelName,
            academicYear = request.academicYear,
            domain = obj.optString("domain").ifBlank { "الميدان التعلمي — ${request.subjectName}" },
            section = obj.optString("section").ifBlank { request.learningResource },
            learningResource = request.learningResource,
            finalCompetence = obj.optString("finalCompetence").ifBlank {
                "يحلل وضعيات مرتبطة بـ ${request.learningResource} وفق المنهاج الرسمي."
            },
            competenceComponents = parseStringList(obj.optJSONArray("competenceComponents")),
            learningObjectives = parseStringList(obj.optJSONArray("learningObjectives")),
            problemSituation = obj.optString("problemSituation"),
            stages = stages,
            institutionalSummary = obj.optString("institutionalSummary"),
            homeworkOrExtension = obj.optString("homeworkOrExtension"),
            visualSupports = VisualSupportCatalog.suggestForTopic(
                topic = request.learningResource,
                subjectId = request.subjectId,
                forGroupSheet = false,
            ),
            citations = buildCitations(retrievedChunks, 4),
        )
    }

    override suspend fun generateGroupSheet(
        request: GenerationRequest,
        retrievedChunks: List<RetrievedChunk>,
        parentLesson: CanonicalLessonContent?,
    ): GroupSheetContent {
        val prompt = buildContextPrompt("بطاقة عمل فوجي بالتقصي دون كشف الاستنتاج النهائي", request, retrievedChunks, parentLesson)
        val rawJson = streamStructuredJson(primaryGroupModel, fallbackGroupModel, prompt)
        val obj = parseJsonObject(rawJson)
        val tasks = parseGroupTasks(obj.optJSONArray("tasks"), request.durationMinutes)
        return GroupSheetContent(
            title = obj.optString("title").ifBlank { "بطاقة عمل فوجي: ${request.learningResource}" },
            groupRules = parseStringList(obj.optJSONArray("groupRules")),
            contextSituation = obj.optString("contextSituation").ifBlank {
                parentLesson?.problemSituation ?: "عمل فوجي منظم حول ${request.learningResource}."
            },
            tasks = tasks,
            hintsWithoutConclusion = parseStringList(obj.optJSONArray("hintsWithoutConclusion")),
            selfEvaluationChecklist = parseStringList(obj.optJSONArray("selfEvaluationChecklist")),
            visualSupports = parentLesson?.visualSupports?.takeIf { it.isNotEmpty() }
                ?: VisualSupportCatalog.suggestForTopic(
                    topic = request.learningResource,
                    subjectId = request.subjectId,
                    forGroupSheet = true,
                ),
            citations = buildCitations(retrievedChunks, 3),
        )
    }

    override suspend fun generatePresentation(
        request: GenerationRequest,
        retrievedChunks: List<RetrievedChunk>,
        parentLesson: CanonicalLessonContent?,
    ): PresentationContent {
        val prompt = buildContextPrompt("عرض تقديمي تفاعلي للقسم", request, retrievedChunks, parentLesson)
        val rawJson = streamStructuredJson(primaryPresModel, fallbackPresModel, prompt)
        val obj = parseJsonObject(rawJson)
        val slides = parseSlides(obj.optJSONArray("slides"), request)
        return PresentationContent(
            title = obj.optString("title").ifBlank { request.learningResource },
            subtitle = obj.optString("subtitle").ifBlank { "${request.subjectName} • ${request.levelName} • ${request.academicYear}" },
            slides = slides,
            citations = buildCitations(retrievedChunks, 3),
        )
    }

    private suspend fun streamStructuredJson(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        prompt: String,
    ): String {
        try {
            val result = runWithFallback(primary, fallback) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        buffer.append(delta)
                    }
                }
                buffer.toString()
            }
            if (result.isBlank()) {
                throw PedagogicalAiException("أرجع النموذج استجابة فارغة. يرجى إعادة المحاولة.")
            }
            return result
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Gemini generation timed out after fallback attempt", e)
            throw PedagogicalAiException("انتهت مهلة الاتصال بالخادم السحابي. يمكنك المحاولة مجدداً أو التبديل للمحرك المحلي.", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: PedagogicalAiException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Firebase AI generation failed", e)
            throw PedagogicalAiException(mapReadableError(e), e)
        }
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T,
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private fun mapReadableError(e: Exception): String {
        val raw = e.localizedMessage.orEmpty()
        val lower = raw.lowercase()
        return when {
            "app check" in lower || "403" in lower ->
                "تعذّر التحقق الأمني (App Check 403). تأكد من تحديث التطبيق أو استخدم المحرك المحلي مؤقتاً."
            "network" in lower || "unable to resolve host" in lower || "timeout" in lower ->
                "لا يتوفر اتصال مستقر بالإنترنت حالياً. يمكنك استخدام المحرك المحلي بلا إنترنت."
            "quota" in lower || "429" in lower ->
                "تم بلوغ حد الطلبات المؤقت على الخادم السحابي. أعد المحاولة بعد قليل أو اختر المحرك المحلي."
            else -> "تعذّر التوليد عبر Gemini: ${raw.ifBlank { "خطأ غير متوقع" }}"
        }
    }

    private fun buildContextPrompt(
        targetDocLabel: String,
        request: GenerationRequest,
        chunks: List<RetrievedChunk>,
        parentLesson: CanonicalLessonContent?,
    ): String = buildString {
        appendLine("المطلوب: توليد $targetDocLabel وفق المنهاج الرسمي الجزائري للتعليم المتوسط.")
        appendLine("- المادة: ${request.subjectName} (${request.subjectId})")
        appendLine("- المستوى: ${request.levelName} (${request.levelId})")
        appendLine("- السنة الدراسية: ${request.academicYear}")
        appendLine("- المورد التعلمي / موضوع الحصة: ${request.learningResource}")
        appendLine("- المدة الزمنية الإجمالية المطلوبة: ${request.durationMinutes} دقيقة (يجب أن يتطابق مجموع مدد المراحل/المهام مع ${request.durationMinutes} دقيقة).")
        if (request.teacherNotes.isNotBlank()) {
            appendLine("- توجيهات إضافية من الأستاذ: ${request.teacherNotes}")
        }
        if (parentLesson != null) {
            appendLine("- المذكرة الأم المرجعية:")
            appendLine("  * الكفاءة الختامية: ${parentLesson.finalCompetence}")
            appendLine("  * وضعية الانطلاق: ${parentLesson.problemSituation}")
            appendLine("  * الحوصلة التركيبية: ${parentLesson.institutionalSummary}")
        }
        appendLine("- المقاطع المرجعية الرسمية المسترجعة من مكتبة الأستاذ:")
        if (chunks.isEmpty()) {
            appendLine("  (لا توجد مقاطع نصية مسترجعة محددة؛ التزم بالإطار العام لمنهاج ${request.subjectName} مستوى ${request.levelName}).")
        } else {
            chunks.forEachIndexed { idx, chunk ->
                appendLine("  [${idx + 1}] ${chunk.documentTitle} (${chunk.docType.labelAr}، ص ${chunk.pageNumber}) — ${chunk.sectionTitle}: ${chunk.contentText}")
            }
        }
    }

    private fun parseJsonObject(rawJson: String): JSONObject {
        return try {
            JSONObject(rawJson)
        } catch (e: Exception) {
            throw PedagogicalAiException("استجاب النموذج بصيغة JSON غير مكتملة. يرجى إعادة المحاولة.", e)
        }
    }

    private fun parseStringList(arr: JSONArray?): List<String> {
        if (arr == null) return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val item = arr.optString(i).trim()
                if (item.isNotEmpty()) add(item)
            }
        }
    }

    private fun parseLessonStages(arr: JSONArray?, expectedMinutes: Int): List<LessonStage> {
        val list = buildList {
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    add(
                        LessonStage(
                            id = obj.optString("id").ifBlank { "stage_${i + 1}" },
                            title = obj.optString("title").ifBlank { "المرحلة ${i + 1}" },
                            durationMinutes = obj.optInt("durationMinutes", 10).coerceIn(1, 120),
                            teacherActivity = obj.optString("teacherActivity"),
                            learnerActivity = obj.optString("learnerActivity"),
                            teachingAids = obj.optString("teachingAids"),
                            evaluationIndicator = obj.optString("evaluationIndicator"),
                        ),
                    )
                }
            }
        }
        if (list.isEmpty()) return emptyList()
        val sum = list.sumOf { it.durationMinutes }
        if (sum == expectedMinutes) return list
        val diff = expectedMinutes - sum
        val last = list.last()
        val adjustedLast = last.copy(durationMinutes = (last.durationMinutes + diff).coerceAtLeast(3))
        return list.dropLast(1) + adjustedLast
    }

    private fun parseGroupTasks(arr: JSONArray?, expectedMinutes: Int): List<GroupTask> {
        val list = buildList {
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    add(
                        GroupTask(
                            id = obj.optString("id").ifBlank { "task_${i + 1}" },
                            label = obj.optString("label").ifBlank { "المهمة ${i + 1}" },
                            instructions = obj.optString("instructions"),
                            documentSupport = obj.optString("documentSupport"),
                            expectedOutputFormat = obj.optString("expectedOutputFormat"),
                            timeMinutes = obj.optInt("timeMinutes", 10).coerceIn(1, 60),
                        ),
                    )
                }
            }
        }
        if (list.isEmpty()) return emptyList()
        val sum = list.sumOf { it.timeMinutes }
        if (sum == expectedMinutes) return list
        val diff = expectedMinutes - sum
        val last = list.last()
        return list.dropLast(1) + last.copy(timeMinutes = (last.timeMinutes + diff).coerceAtLeast(3))
    }

    private fun parseSlides(arr: JSONArray?, request: GenerationRequest): List<SlideItem> {
        if (arr == null) return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                add(
                    SlideItem(
                        slideNumber = obj.optInt("slideNumber", i + 1),
                        title = obj.optString("title").ifBlank { "${request.learningResource} (${i + 1})" },
                        bulletPoints = parseStringList(obj.optJSONArray("bulletPoints")),
                        visualSuggestion = obj.optString("visualSuggestion"),
                        teacherNotes = obj.optString("teacherNotes"),
                    ),
                )
            }
        }
    }

    private fun buildCitations(chunks: List<RetrievedChunk>, maxCount: Int): List<CitationRef> =
        chunks.take(maxCount).map {
            CitationRef(
                docId = it.documentId,
                docTitle = it.documentTitle,
                docType = it.docType.labelAr,
                pageNumber = it.pageNumber,
                excerpt = it.contentText.take(120),
            )
        }
}
