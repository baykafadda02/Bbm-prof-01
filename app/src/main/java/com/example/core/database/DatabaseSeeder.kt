package com.example.core.database

import com.example.core.auth.SessionManager
import com.example.core.export.JsonCodec
import com.example.core.export.VisualSupportCatalog
import com.example.data.model.CanonicalLessonContent
import com.example.data.model.CitationRef
import com.example.data.model.GroupSheetContent
import com.example.data.model.GroupTask
import com.example.data.model.LessonStage
import com.example.data.model.PedagogicalDocType
import com.example.data.model.PresentationContent
import com.example.data.model.ReferenceDocType
import com.example.data.model.SlideItem
import com.example.data.model.TemplateFormat
import com.example.data.model.computeContentHash
import com.example.domain.usecase.HybridRetrievalEngine
import com.example.domain.usecase.PedagogicalQualityAuditor

object DatabaseSeeder {

    const val SYSTEM_OWNER_ID = "system"

    suspend fun seedIfEmpty(dao: BbmProfDao) {
        val defaultOwner = SessionManager.DEFAULT_STARTER_TEACHER_ID
        if (dao.countSubjects() > 0) {
            val existing = dao.getProfileById(defaultOwner)
            if (existing != null && existing.fullName == "أ. أمينة بن علي") {
                dao.upsertProfile(
                    existing.copy(
                        phoneNumber = existing.phoneNumber?.takeIf { it.isNotBlank() } ?: SessionManager.DEFAULT_STARTER_PHONE,
                        fullName = "أ. لنصاري سماعيل",
                        schoolName = "متوسطة — أستاذ التعليم المتوسط (العلوم الطبيعية والحياة)",
                        educationDirectorate = "مديرية التربية لولاية برج باجي مختار",
                        primarySubjectId = SessionManager.DEFAULT_STARTER_SUBJECT_ID,
                        assignedSubjectsCsv = "العلوم الطبيعية والحياة",
                        updatedAt = System.currentTimeMillis(),
                    ),
                )
            }
            val activeSnvRefs = dao.getActiveReferencesForOwner(defaultOwner, "subj_snv", "lvl_4m", "2026-2027")
            dao.getDocumentByIdForOwner("doc_lesson_digestion", defaultOwner)?.let { lesson ->
                val parsed = JsonCodec.decodeLesson(lesson.structuredContentJson)
                if (parsed != null && parsed.visualSupports.isEmpty()) {
                    val updated = parsed.copy(
                        visualSupports = listOf(VisualSupportCatalog.digestionStarchSupport(forGroupSheet = false)),
                    )
                    val json = JsonCodec.encodeLesson(updated)
                    val report = PedagogicalQualityAuditor.auditLessonPlan(updated, lesson.durationMinutes, activeSnvRefs)
                    dao.updatePedagogicalDocument(
                        lesson.copy(
                            structuredContentJson = json,
                            contentHash = computeContentHash(json),
                            qualityReportJson = JsonCodec.encodeQualityReport(report),
                            qualityStatus = report.overallStatus,
                        ),
                    )
                }
            }
            dao.getDocumentByIdForOwner("doc_sheet_digestion", defaultOwner)?.let { sheet ->
                val parsed = JsonCodec.decodeGroupSheet(sheet.structuredContentJson)
                if (parsed != null && parsed.visualSupports.isEmpty()) {
                    val updated = parsed.copy(
                        visualSupports = listOf(VisualSupportCatalog.digestionStarchSupport(forGroupSheet = true)),
                    )
                    val json = JsonCodec.encodeGroupSheet(updated)
                    val report = PedagogicalQualityAuditor.auditGroupSheet(updated, sheet.durationMinutes, activeSnvRefs)
                    dao.updatePedagogicalDocument(
                        sheet.copy(
                            structuredContentJson = json,
                            contentHash = computeContentHash(json),
                            qualityReportJson = JsonCodec.encodeQualityReport(report),
                            qualityStatus = report.overallStatus,
                        ),
                    )
                }
            }
            dao.insertSubjects(
                listOf(
                    SubjectEntity("subj_snv", "العلوم الطبيعية والحياة", "SNV", isPilotReady = true),
                    SubjectEntity("subj_phys", "العلوم الفيزيائية والتكنولوجيا", "PHYS", isPilotReady = true),
                    SubjectEntity("subj_math", "الرياضيات", "MATH", isPilotReady = true),
                    SubjectEntity("subj_arab", "اللغة العربية", "ARB", isPilotReady = true),
                    SubjectEntity("subj_hist", "التاريخ والجغرافيا", "HIST", isPilotReady = true),
                    SubjectEntity("subj_islam", "التربية الإسلامية", "ISL", isPilotReady = true),
                    SubjectEntity("subj_civic", "التربية المدنية", "CIV", isPilotReady = true),
                    SubjectEntity("subj_fr", "اللغة الفرنسية", "FR", isPilotReady = true),
                    SubjectEntity("subj_en", "اللغة الإنجليزية", "EN", isPilotReady = true),
                ),
            )
            return
        }
        forceSeed(dao)
    }

    suspend fun forceSeed(dao: BbmProfDao) {
        val now = System.currentTimeMillis()
        val defaultOwner = SessionManager.DEFAULT_STARTER_TEACHER_ID

        dao.upsertProfile(
            ProfileEntity(
                id = defaultOwner,
                phoneNumber = SessionManager.DEFAULT_STARTER_PHONE,
                email = null,
                authMethod = "PHONE",
                primarySubjectId = SessionManager.DEFAULT_STARTER_SUBJECT_ID,
                isPhoneVerified = false,
                fullName = "أ. لنصاري سماعيل",
                schoolName = "متوسطة — أستاذ التعليم المتوسط (العلوم الطبيعية والحياة)",
                educationDirectorate = "مديرية التربية لولاية برج باجي مختار",
                assignedSubjectsCsv = "العلوم الطبيعية والحياة",
                assignedLevelsCsv = "4م، 3م",
                academicYear = "2026-2027",
                preferredTemplateStyle = "القالب الوزاري الكلاسيكي (RTL)",
                updatedAt = now,
            ),
        )

        val subjects = listOf(
            SubjectEntity("subj_snv", "العلوم الطبيعية والحياة", "SNV", isPilotReady = true),
            SubjectEntity("subj_phys", "العلوم الفيزيائية والتكنولوجيا", "PHYS", isPilotReady = true),
            SubjectEntity("subj_math", "الرياضيات", "MATH", isPilotReady = true),
            SubjectEntity("subj_arab", "اللغة العربية", "ARB", isPilotReady = true),
            SubjectEntity("subj_hist", "التاريخ والجغرافيا", "HIST", isPilotReady = true),
            SubjectEntity("subj_islam", "التربية الإسلامية", "ISL", isPilotReady = true),
            SubjectEntity("subj_civic", "التربية المدنية", "CIV", isPilotReady = true),
            SubjectEntity("subj_fr", "اللغة الفرنسية", "FR", isPilotReady = true),
            SubjectEntity("subj_en", "اللغة الإنجليزية", "EN", isPilotReady = true),
        )
        dao.insertSubjects(subjects)

        val levels = listOf(
            LevelEntity("lvl_1m", "الأولى متوسط", "1م", 1),
            LevelEntity("lvl_2m", "الثانية متوسط", "2م", 2),
            LevelEntity("lvl_3m", "الثالثة متوسط", "3م", 3),
            LevelEntity("lvl_4m", "الرابعة متوسط", "4م", 4),
        )
        dao.insertLevels(levels)

        val templates = listOf(
            TemplateEntity(
                id = "tpl_lesson_official",
                ownerId = SYSTEM_OWNER_ID,
                name = "قالب المذكرة الرسمية (متوسط)",
                description = "جدول أفقي RTL يضم التوقيت، المراحل، نشاط الأستاذ، نشاط المتعلم، الوسائل، ومؤشر التقويم.",
                docType = PedagogicalDocType.LESSON_PLAN.name,
                isBuiltIn = true,
                sourceFormat = TemplateFormat.DOCX.name,
                layoutSchemaJson = "{\"orientation\":\"landscape\",\"rtl\":true,\"columns\":6}",
                createdAt = now - 86_400_000L * 40,
            ),
            TemplateEntity(
                id = "tpl_group_inquiry",
                ownerId = SYSTEM_OWNER_ID,
                name = "بطاقة عمل فوجي بالتقصي العلمي",
                description = "مقسمة إلى: أدوار الفوج، السندات المرقمة، 3 مهام متدرجة، وتوجيهات دون كشف الخلاصة.",
                docType = PedagogicalDocType.GROUP_SHEET.name,
                isBuiltIn = true,
                sourceFormat = TemplateFormat.DOCX.name,
                layoutSchemaJson = "{\"rtl\":true,\"antiSpoiler\":true,\"tasks\":3}",
                createdAt = now - 86_400_000L * 35,
            ),
            TemplateEntity(
                id = "tpl_slides_dark_teal",
                ownerId = SYSTEM_OWNER_ID,
                name = "عرض تقديمي أكاديمي (أزرق وفيروزي)",
                description = "شرائح واضحة للعرض داخل القسم مع إبراز أرقام الصفحات وملاحظات الأستاذ.",
                docType = PedagogicalDocType.PRESENTATION.name,
                isBuiltIn = true,
                sourceFormat = TemplateFormat.PPTX.name,
                layoutSchemaJson = "{\"ratio\":\"16:9\",\"rtl\":true,\"theme\":\"navy_teal_gold\"}",
                createdAt = now - 86_400_000L * 30,
            ),
            TemplateEntity(
                id = "tpl_lesson_compact_pdf",
                ownerId = SYSTEM_OWNER_ID,
                name = "قالب مذكرة مختصر للطباعة الفورية",
                description = "تنسيق صفحة واحدة A4 RTL مثالي للتصدير المحلي دون إنترنت.",
                docType = PedagogicalDocType.LESSON_PLAN.name,
                isBuiltIn = true,
                sourceFormat = TemplateFormat.PDF.name,
                layoutSchemaJson = "{\"pages\":1,\"rtl\":true}",
                createdAt = now - 86_400_000L * 25,
            ),
        )
        dao.insertTemplates(templates)

        seedStarterPackForOwner(
            dao = dao,
            ownerId = defaultOwner,
            idPrefix = "",
            includeDemoShare = true,
        )
        seedCurriculumPackForOwner(
            dao = dao,
            ownerId = defaultOwner,
            subjectId = "subj_snv",
            levelIds = listOf("lvl_1m", "lvl_2m", "lvl_3m"),
            includeStarterDocuments = false,
        )
    }

    suspend fun seedCurriculumPackForOwner(
        dao: BbmProfDao,
        ownerId: String,
        subjectId: String,
        levelIds: List<String> = CurriculumPackCatalog.allLevelIds,
        includeStarterDocuments: Boolean = true,
    ) {
        val bundle = CurriculumPackCatalog.buildPackForSubject(
            ownerId = ownerId,
            subjectId = subjectId,
            levelIds = levelIds,
            idPrefix = if (ownerId == SessionManager.DEFAULT_STARTER_TEACHER_ID) "seed_" else "${ownerId}_",
            includeStarterDocuments = includeStarterDocuments,
        )
        bundle.referenceDocs.forEach { dao.insertReferenceDocument(it) }
        dao.insertChunks(bundle.chunks)
        if (bundle.starterDocuments.isNotEmpty()) {
            dao.insertPedagogicalDocuments(bundle.starterDocuments)
        }
    }

    /**
     * Seeds the 4م العلوم الطبيعية والحياة textbook-aligned starter pack isolated to [ownerId].
     * Uses [idPrefix] so imported packs for additional phone accounts never collide with other teachers' rows.
     */
    suspend fun seedStarterPackForOwner(
        dao: BbmProfDao,
        ownerId: String,
        idPrefix: String = "${ownerId}_",
        includeDemoShare: Boolean = false,
    ) {
        val now = System.currentTimeMillis()
        fun pid(base: String) = "$idPrefix$base"

        val refDocs = listOf(
            ReferenceDocumentEntity(
                id = pid("ref_snv_cur_v1"),
                ownerId = ownerId,
                subjectId = "subj_snv",
                levelId = "lvl_4m",
                academicYear = "2025-2026",
                title = "منهاج العلوم الطبيعية والحياة 4م (طبعة سابقة)",
                docType = ReferenceDocType.CURRICULUM.name,
                isOfficial = true,
                versionNumber = 1,
                parentDocId = null,
                isActive = false,
                sourceFormat = "PDF",
                extractionStatus = "مؤرشف",
                totalPages = 42,
                createdAt = now - 86_400_000L * 120,
            ),
            ReferenceDocumentEntity(
                id = pid("ref_snv_cur_v2"),
                ownerId = ownerId,
                subjectId = "subj_snv",
                levelId = "lvl_4m",
                academicYear = "2026-2027",
                title = "منهاج العلوم الطبيعية والحياة - الرابعة متوسط (النسخة المعتمدة)",
                docType = ReferenceDocType.CURRICULUM.name,
                isOfficial = true,
                versionNumber = 2,
                parentDocId = pid("ref_snv_cur_v1"),
                isActive = true,
                sourceFormat = "PDF",
                extractionStatus = "جاهز للاسترجاع",
                totalPages = 46,
                createdAt = now - 86_400_000L * 15,
            ),
            ReferenceDocumentEntity(
                id = pid("ref_snv_dist_2026"),
                ownerId = ownerId,
                subjectId = "subj_snv",
                levelId = "lvl_4m",
                academicYear = "2026-2027",
                title = "التدرج والتوزيع السنوي لمادة العلوم الطبيعية والحياة 4م",
                docType = ReferenceDocType.ANNUAL_DISTRIBUTION.name,
                isOfficial = true,
                versionNumber = 1,
                isActive = true,
                sourceFormat = "PDF",
                extractionStatus = "جاهز للاسترجاع",
                totalPages = 14,
                createdAt = now - 86_400_000L * 12,
            ),
            ReferenceDocumentEntity(
                id = pid("ref_snv_book_4m"),
                ownerId = ownerId,
                subjectId = "subj_snv",
                levelId = "lvl_4m",
                academicYear = "2026-2027",
                title = "الكتاب المدرسي للعلوم الطبيعية والحياة - السنة الرابعة متوسط",
                docType = ReferenceDocType.TEXTBOOK.name,
                isOfficial = true,
                versionNumber = 1,
                isActive = true,
                sourceFormat = "PDF",
                extractionStatus = "جاهز للاسترجاع",
                totalPages = 184,
                createdAt = now - 86_400_000L * 10,
            ),
            ReferenceDocumentEntity(
                id = pid("ref_snv_guide_4m"),
                ownerId = ownerId,
                subjectId = "subj_snv",
                levelId = "lvl_4m",
                academicYear = "2026-2027",
                title = "الوثيقة المرافقة ودليل بناء الوضعيات الإدماجية 4م",
                docType = ReferenceDocType.ACCOMPANYING_DOC.name,
                isOfficial = true,
                versionNumber = 1,
                isActive = true,
                sourceFormat = "PDF",
                extractionStatus = "جاهز للاسترجاع",
                totalPages = 58,
                createdAt = now - 86_400_000L * 8,
            ),
        )
        refDocs.forEach { dao.insertReferenceDocument(it) }

        val rawChunks = listOf(
            DocumentChunkEntity(
                id = pid("chk_1"),
                documentId = pid("ref_snv_cur_v2"),
                pageNumber = 12,
                sectionTitle = "الميدان 1: الإنسان والصحة - التغذية عند الإنسان",
                contentText = "الكفاءة الختامية: يقترح حلولاً مؤسسة علمياً أمام وضعيات مرتبطة باختلالات الوظائف الحيوية أو التوازن الغذائي. مركبات الكفاءة: تمييز التحولات التي تطرأ على الأغذية في الأنبوب الهضمي، ربط بنية الزغابة المعوية بدورها في الامتصاص، وتوضيح دور الدم واللمف في نقل المغذيات.",
                keywordsNormalized = HybridRetrievalEngine.normalizeArabic("تحويلات الاغذية الهضم الامتصاص المغذيات الزغابة المعوية الكفاءة الختامية"),
            ),
            DocumentChunkEntity(
                id = pid("chk_2"),
                documentId = pid("ref_snv_dist_2026"),
                pageNumber = 4,
                sectionTitle = "الأسبوع 1 - 3: تحويلات الأغذية خلال الهضم",
                contentText = "المقطع الأول (التغذية عند الإنسان): المورد التعلمي 1: تحويل الأغذية في الأنبوب الهضمي (الحصة 1: التحولات الآلية والكيميائية على مستوى الفم، المعدة، المعي الدقيق). المدة المقترحة: 60 دقيقة لكل حصة مع ضرورة إنجاز بطاقة عمل فوجي لاستثمار نتائج تجربة اللعاب.",
                keywordsNormalized = HybridRetrievalEngine.normalizeArabic("تحويلات الاغذية الفم المعدة المعي الدقيق اللعاب النشاء الاميلاز توزيع سنوي"),
            ),
            DocumentChunkEntity(
                id = pid("chk_3"),
                documentId = pid("ref_snv_book_4m"),
                pageNumber = 14,
                sectionTitle = "النشاط 1: أبين التحولات التي تطرأ على قطعة خبز",
                contentText = "يُظهر مضغ قطعة خبز لمدة دقائق ظهور طعم حلو ناتج عن تحول النشاء إلى سكر شعير (مالتوز) بفعل الإنزيم الهاضم (الأميلاز اللعابي). تبرز التجربة الشاهدة مع محلول فهلنغ وماء اليود حدوث تحول كيميائي مرفق بتحول آلي بفضل الأسنان واللسان.",
                keywordsNormalized = HybridRetrievalEngine.normalizeArabic("تحويلات الاغذية الهضم قطعة خبز النشاء مالتوز الاميلاز اللعابي فهلنغ ماء اليود"),
            ),
            DocumentChunkEntity(
                id = pid("chk_4"),
                documentId = pid("ref_snv_book_4m"),
                pageNumber = 22,
                sectionTitle = "النشاط 2: خصائص مقر امتصاص المغذيات (الزغابة المعوية)",
                contentText = "يتميز الجدار الداخلي للمعي الدقيق بوجود انثناءات كثيرة مغطاة بملايين الزغابات المعوية الغنية بالشعيرات الدموية والأوعية اللمفاوية، مما يشكل سطح تماس واسع يسمح بمرور المغذيات (غلوكوز، أحماض أمينية، أحماض دسمة، ماء وأملاح) إلى الوسط الداخلي.",
                keywordsNormalized = HybridRetrievalEngine.normalizeArabic("امتصاص المغذيات الزغابة المعوية المعي الدقيق الغلوكوز الاحماض الامينية الدم اللمف"),
            ),
            DocumentChunkEntity(
                id = pid("chk_5"),
                documentId = pid("ref_snv_book_4m"),
                pageNumber = 30,
                sectionTitle = "المورد 3: نقل المغذيات في العضوية",
                contentText = "تنتقل المغذيات الممتصة عبر طريقين: الطريق الدموي (الماء، الأملاح المعدنية، الفيتامينات الذائبة في الماء، الغلوكوز والأحماض الأمينية) والطريق اللمفاوي (الأحماض الدسمة والغليسرول والفيتامينات الذائبة في الدسم). يعمل القلب كمضخة لدوران الدم في العضوية.",
                keywordsNormalized = HybridRetrievalEngine.normalizeArabic("نقل المغذيات الطريق الدموي الطريق اللمفاوي القلب الدم"),
            ),
            DocumentChunkEntity(
                id = pid("chk_6"),
                documentId = pid("ref_snv_guide_4m"),
                pageNumber = 19,
                sectionTitle = "ضوابط بناء بطاقة العمل الفوجي",
                contentText = "يجب أن تتضمن بطاقة العمل الفوجي تعليمات واضحة وسندات مرجعية ومهاماً متدرجة الزمن دون كشف الاستنتاج النهائي أو الإرساء المعرفي للمتعلم، لضمان مسار التقصي العلمي النشط داخل الأفواج.",
                keywordsNormalized = HybridRetrievalEngine.normalizeArabic("بطاقة العمل الفوجي الاستنتاج النهائي التقصي العلمي المهام"),
            ),
            DocumentChunkEntity(
                id = pid("chk_7"),
                documentId = pid("ref_snv_cur_v2"),
                pageNumber = 28,
                sectionTitle = "الميدان 2: التنسيق الوظيفي في العضوية - الاتصال العصبي",
                contentText = "المورد التعلمي: الأعضاء الحسية والمستقبلات النوعية. يتميز الجلد بمستقبلات حسية نوعية للمس والضغط والحرارة والألم. تتولد رسالة عصبية حسية تنتقل عبر الألياف العصبية نحو القشرة المخية لمعالجتها.",
                keywordsNormalized = HybridRetrievalEngine.normalizeArabic("الاتصال العصبي الرسالة العصبية المستقبلات الحسية الجلد الاعضاء الحسية"),
            ),
            DocumentChunkEntity(
                id = pid("chk_8"),
                documentId = pid("ref_snv_book_4m"),
                pageNumber = 92,
                sectionTitle = "الاستجابة المناعية اللا نوعية والنوعية",
                contentText = "تشكل الحواجز الطبيعية خط الدفاع الأول ضد الميكروبات، وفي حال اختراقها تتدخل الاستجابة المناعية اللانوعية عبر التفاعل الالتهابي والبلعمة. تتطور الاستجابة النوعية الخلطية عبر الأجسام المضادة أو الخلوية عبر اللمفاويات التائية.",
                keywordsNormalized = HybridRetrievalEngine.normalizeArabic("الاستجابة المناعية الميكروبات البلعمة الاجسام المضادة خط الدفاع"),
            ),
        )
        dao.insertChunks(rawChunks)

        val starterCitations = listOf(
            CitationRef(pid("ref_snv_cur_v2"), "منهاج العلوم الطبيعية والحياة 4م", "المنهاج الرسمي", 12, "الكفاءة الختامية ومركباتها للميدان الأول"),
            CitationRef(pid("ref_snv_dist_2026"), "التدرج السنوي 4م", "التوزيع السنوي", 4, "الأسبوع 1-3: تحويلات الأغذية خلال الهضم"),
            CitationRef(pid("ref_snv_book_4m"), "الكتاب المدرسي 4م", "الكتاب المدرسي", 14, "تحول النشاء إلى مالتوز بفعل الأميلاز اللعابي"),
        )
        val lessonContent = CanonicalLessonContent(
            subjectName = "العلوم الطبيعية والحياة",
            levelName = "الرابعة متوسط",
            academicYear = "2026-2027",
            domain = "الإنسان والصحة",
            section = "التغذية عند الإنسان",
            learningResource = "تحويلات الأغذية خلال الهضم (النشاء واللعاب)",
            finalCompetence = "يقترح حلولاً مؤسسة علمياً أمام وضعيات مرتبطة بالتحولات الهضمية والتوازن الغذائي.",
            competenceComponents = listOf(
                "تمييز التحولات الآلية والكيميائية التي تطرأ على الأغذية في الأنبوب الهضمي.",
                "ربط خصوصية عمل الإنزيمات الهضمية بالتحول النوعي للمغذيات.",
            ),
            learningObjectives = listOf(
                "يكشف تجريبياً عن تحول النشاء إلى سكر شعير (مالتوز) بتأثير اللعاب.",
                "يفسّر سبب ظهور الطعم الحلو بعد مضغ قطعة خبز لمدة طويلة.",
            ),
            problemSituation = "عند مضغ قطعة خبز لعدة دقائق يظهر تدريجياً طعم حلو في الفم رغم أن الخبز غير حلو في البداية. كيف تفسّر هذا التحول اعتماداً على معطيات الكتاب المدرسي ص 14؟",
            stages = listOf(
                LessonStage(
                    id = "st_1",
                    title = "وضعية الانطلاق",
                    durationMinutes = 8,
                    teacherActivity = "يعرض وضعية قطعة الخبز ويجمع فرضيات التلاميذ حول تغير الطعم.",
                    learnerActivity = "يسترجع مكتسباته ويقترح فرضيتين حول تأثير اللعاب والأسنان.",
                    teachingAids = "قطعة خبز + السبورة",
                    evaluationIndicator = "صياغة فرضية علمية قابلة للاختبار.",
                ),
                LessonStage(
                    id = "st_2",
                    title = "النشاط 1: تجربة الكشف عن تحول النشاء",
                    durationMinutes = 20,
                    teacherActivity = "ينظم الأفواج لاستثمار سند الكتاب ص 14 (ماء اليود ومحلول فهلنغ).",
                    learnerActivity = "يحلل نتائج الأنابيب التجريبية والشاهدة ويملأ جدول الملاحظات.",
                    teachingAids = "الكتاب المدرسي ص 14 + بطاقة عمل فوجي",
                    evaluationIndicator = "تفسير اللون الأزرق البنفسجي والراسب الأحمر الآجوري.",
                ),
                LessonStage(
                    id = "st_3",
                    title = "النشاط 2: تحديد دور الإنزيمات (الأميلاز اللعابي)",
                    durationMinutes = 15,
                    teacherActivity = "يوجه المناقشة الجماعية نحو الربط بين اللعاب وتحول النشاء إلى مالتوز.",
                    learnerActivity = "يقارن التحول الآلي بالكيميائي ويستنتج نوعية عمل الأميلاز اللعابي.",
                    teachingAids = "مخطط توضيحي + جهاز العرض",
                    evaluationIndicator = "تمييز دقيق بين التحول الآلي والكيميائي.",
                ),
                LessonStage(
                    id = "st_4",
                    title = "إرساء الموارد والحوصلة",
                    durationMinutes = 10,
                    teacherActivity = "يقود صياغة الخلاصة الرسمية المطابقة للمنهاج.",
                    learnerActivity = "يشارك في بناء الحوصلة ويدونها في الكراس.",
                    teachingAids = "السبورة",
                    evaluationIndicator = "توظيف المصطلحات العلمية الدقيقة (نشاء، مالتوز، أميلاز).",
                ),
                LessonStage(
                    id = "st_5",
                    title = "تقويم تكويني ختامي",
                    durationMinutes = 7,
                    teacherActivity = "يطرح سؤال تحقق حول أثر عدم المضغ الجيد على الهضم.",
                    learnerActivity = "يجيب فردياً في 5 دقائق مع تصحيح جماعي.",
                    teachingAids = "بطاقة تقويم سريع",
                    evaluationIndicator = "تحقق مؤشر الفهم لدى أغلب المتعلمين.",
                ),
            ),
            institutionalSummary = "يخضع الخبز في الفم لتحول آلي (الأسنان واللسان) وتحول كيميائي يحوّل فيه إنزيم الأميلاز اللعابي النشاء إلى سكر شعير (مالتوز) ذي طعم حلو.",
            homeworkOrExtension = "إنجاز رسم تخطيطي يلخص التحولين الآلي والكيميائي للخبز في الفم بالاعتماد على ص 14.",
            visualSupports = listOf(VisualSupportCatalog.digestionStarchSupport(forGroupSheet = false)),
            citations = starterCitations,
        )
        val lessonJson = JsonCodec.encodeLesson(lessonContent)
        val lessonHash = computeContentHash(lessonJson)
        val activeSnvRefs = refDocs.filter { it.subjectId == "subj_snv" && it.isActive }
        val lessonReport = PedagogicalQualityAuditor.auditLessonPlan(lessonContent, 60, activeSnvRefs)

        val starterLesson = PedagogicalDocumentEntity(
            id = pid("doc_lesson_digestion"),
            ownerId = ownerId,
            subjectId = "subj_snv",
            levelId = "lvl_4m",
            academicYear = "2026-2027",
            docType = PedagogicalDocType.LESSON_PLAN.name,
            title = "مذكرة: تحويلات الأغذية خلال الهضم (الفم)",
            learningResource = "تحويلات الأغذية خلال الهضم (النشاء واللعاب)",
            durationMinutes = 60,
            versionNumber = 2,
            contentHash = lessonHash,
            structuredContentJson = lessonJson,
            qualityReportJson = JsonCodec.encodeQualityReport(lessonReport),
            qualityStatus = lessonReport.overallStatus,
            citationsJson = JsonCodec.encodeCitations(starterCitations),
            isSampleAiOutput = true,
            createdAt = now - 86_400_000L * 4,
            updatedAt = now - 86_400_000L * 1,
        )

        val sheetContent = GroupSheetContent(
            title = "بطاقة عمل فوجي: تقصي تحول الخبز في الفم",
            groupRules = listOf(
                "توزيع الأدوار: مسيّر، كاتب، مقرر، ضابط للزمن.",
                "الاعتماد على سند الكتاب المدرسي ص 14 فقط.",
            ),
            contextSituation = "لاحظنا تغير طعم قطعة خبز بعد مضغها لمدة دقائق. اعملوا ضمن الفوج لتحليل معطيات التجربة وتفسير هذه الظاهرة.",
            tasks = listOf(
                GroupTask("t1", "المهمة 1: تحليل نتائج الكواشف", "لاحظوا نتائج الأنبوب (أ) والأنبوب (ب) في السند ص 14 بعد إضافة ماء اليود ثم محلول فهلنغ.", "الكتاب المدرسي ص 14", "جدول ملاحظات", 10),
                GroupTask("t2", "المهمة 2: صياغة التفسير الأولي", "قارنوا بين الأنبوب الشاهد والأنبوب الذي يحتوي على لعاب واقترحوا فرضية تفسر التغير المسجل.", "الوثيقة المرافقة", "فرضية علمية واضحة", 10),
            ),
            hintsWithoutConclusion = listOf(
                "تذكروا ما يكشف عنه ماء اليود وما يكشف عنه محلول فهلنغ الساخن.",
                "قارنوا دائماً مع الأنبوب الشاهد.",
            ),
            selfEvaluationChecklist = listOf(
                "شارك جميع أعضاء الفوج في التحليل.",
                "التزمنا بالوقت ولم نغادر حدود السند.",
            ),
            visualSupports = listOf(VisualSupportCatalog.digestionStarchSupport(forGroupSheet = true)),
            citations = starterCitations.takeLast(1),
        )
        val sheetJson = JsonCodec.encodeGroupSheet(sheetContent)
        val sheetReport = PedagogicalQualityAuditor.auditGroupSheet(sheetContent, 20, activeSnvRefs)
        val starterSheet = PedagogicalDocumentEntity(
            id = pid("doc_sheet_digestion"),
            ownerId = ownerId,
            subjectId = "subj_snv",
            levelId = "lvl_4m",
            academicYear = "2026-2027",
            docType = PedagogicalDocType.GROUP_SHEET.name,
            title = "بطاقة عمل فوجي: تحول النشاء واللعاب",
            learningResource = "تحويلات الأغذية خلال الهضم (النشاء واللعاب)",
            durationMinutes = 20,
            parentLessonId = starterLesson.id,
            sourceLessonVersion = 1,
            sourceLessonHash = "v1old0",
            versionNumber = 1,
            contentHash = computeContentHash(sheetJson),
            structuredContentJson = sheetJson,
            qualityReportJson = JsonCodec.encodeQualityReport(sheetReport),
            qualityStatus = sheetReport.overallStatus,
            citationsJson = JsonCodec.encodeCitations(sheetContent.citations),
            isSampleAiOutput = true,
            createdAt = now - 86_400_000L * 3,
            updatedAt = now - 86_400_000L * 3,
        )

        val presContent = PresentationContent(
            title = "تحويلات الأغذية خلال الهضم",
            subtitle = "العلوم الطبيعية والحياة • الرابعة متوسط • 2026-2027",
            slides = listOf(
                SlideItem(1, "عنوان الدرس", listOf("تحويلات الأغذية على مستوى الفم", "الرابعة متوسط — 60 دقيقة"), "شعار أكاديمي مع رسم مبسط للجهاز الهضمي", "افتتاح الحصة."),
                SlideItem(2, "وضعية الانطلاق", listOf("لماذا يصبح طعم الخبز حلواً بعد المضغ؟", "دوّن فرضيتك قبل التجربة."), "صورة لقطعة خبز مع أيقونة تساؤل", "استثارة التصورات."),
                SlideItem(3, "النتائج التجريبية (ص 14)", listOf("ماء اليود: اختفاء اللون الأزرق البنفسجي", "محلول فهلنغ: ظهور راسب أحمر آجوري"), "مخطط أنبوبي اختبار جنباً إلى جنب", "تحليل جماعي."),
                SlideItem(4, "الخلاصة التركيبية", listOf("تحول آلي بالأسنان واللسان", "تحول كيميائي بتأثير الأميلاز اللعابي إلى مالتوز"), "خريطة ذهنية بألوان الفيروزي والذهبي", "تثبيت الإرساء."),
            ),
            citations = starterCitations,
        )
        val presJson = JsonCodec.encodePresentation(presContent)
        val presReport = PedagogicalQualityAuditor.auditPresentation(presContent, 60)
        val starterPresentation = PedagogicalDocumentEntity(
            id = pid("doc_pres_digestion"),
            ownerId = ownerId,
            subjectId = "subj_snv",
            levelId = "lvl_4m",
            academicYear = "2026-2027",
            docType = PedagogicalDocType.PRESENTATION.name,
            title = "عرض تقديمي: تحويلات الأغذية في الفم",
            learningResource = "تحويلات الأغذية خلال الهضم (النشاء واللعاب)",
            durationMinutes = 60,
            parentLessonId = starterLesson.id,
            sourceLessonVersion = 2,
            sourceLessonHash = lessonHash,
            versionNumber = 1,
            contentHash = computeContentHash(presJson),
            structuredContentJson = presJson,
            qualityReportJson = JsonCodec.encodeQualityReport(presReport),
            qualityStatus = presReport.overallStatus,
            citationsJson = JsonCodec.encodeCitations(starterCitations),
            isSampleAiOutput = true,
            createdAt = now - 86_400_000L * 2,
            updatedAt = now - 86_400_000L * 1,
        )

        dao.insertPedagogicalDocuments(listOf(starterLesson, starterSheet, starterPresentation))

        if (includeDemoShare) {
            dao.insertShare(
                DocumentShareEntity(
                    id = pid("share_demo_1"),
                    ownerId = ownerId,
                    documentId = starterLesson.id,
                    documentTitle = starterLesson.title,
                    sharedWithLabel = "مجتمع أساتذة العلوم الطبيعية — ولاية برج باجي مختار",
                    isPublicCommunity = true,
                    permission = "copy",
                    createdAt = now - 86_400_000L,
                ),
            )
        }
    }
}
