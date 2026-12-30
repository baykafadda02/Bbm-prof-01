package com.example.data.repository

import com.example.core.auth.SessionManager
import com.example.core.database.BbmProfDao
import com.example.core.database.DatabaseSeeder
import com.example.core.database.DocumentChunkEntity
import com.example.core.database.DocumentShareEntity
import com.example.core.database.LevelEntity
import com.example.core.database.PedagogicalDocumentEntity
import com.example.core.database.ProfileEntity
import com.example.core.database.ReferenceDocumentEntity
import com.example.core.database.SubjectEntity
import com.example.core.database.TemplateEntity
import com.example.core.export.JsonCodec
import com.example.data.model.CanonicalLessonContent
import com.example.data.model.GenerationRequest
import com.example.data.model.GroupSheetContent
import com.example.data.model.PedagogicalDocType
import com.example.data.model.PresentationContent
import com.example.data.model.ReferenceDocType
import com.example.data.model.RetrievedChunk
import com.example.data.model.TemplateFormat
import com.example.data.model.VerificationGuardResult
import com.example.data.model.computeContentHash
import com.example.domain.usecase.HybridRetrievalEngine
import com.example.domain.usecase.PedagogicalQualityAuditor
import com.example.core.database.CurriculumPackCatalog
import com.example.core.export.WorkspaceBackupBundle
import com.example.core.export.WorkspaceBackupManager
import com.example.data.model.GenerationMode
import kotlinx.coroutines.flow.Flow
import java.util.UUID

class BbmProfRepository(
    private val dao: BbmProfDao,
    val aiRepository: PedagogicalAiRepository = DualPedagogicalAiRepository(),
) {
    val allProfiles: Flow<List<ProfileEntity>> = dao.observeAllProfiles()
    val subjects: Flow<List<SubjectEntity>> = dao.observeSubjects()
    val levels: Flow<List<LevelEntity>> = dao.observeLevels()

    fun observeProfile(ownerId: String): Flow<ProfileEntity?> = dao.observeProfileById(ownerId)

    suspend fun getProfileById(ownerId: String): ProfileEntity? = dao.getProfileById(ownerId)

    fun observeReferenceDocuments(ownerId: String): Flow<List<ReferenceDocumentEntity>> =
        dao.observeReferenceDocumentsForOwner(ownerId)

    fun observeChunks(ownerId: String): Flow<List<DocumentChunkEntity>> =
        dao.observeChunksForOwner(ownerId)

    fun observeTemplates(ownerId: String): Flow<List<TemplateEntity>> =
        dao.observeTemplatesForOwner(ownerId)

    fun observePedagogicalDocuments(ownerId: String): Flow<List<PedagogicalDocumentEntity>> =
        dao.observePedagogicalDocumentsForOwner(ownerId)

    fun observeLessonPlans(ownerId: String): Flow<List<PedagogicalDocumentEntity>> =
        dao.observeLessonPlansForOwner(ownerId)

    fun observeShares(ownerId: String): Flow<List<DocumentShareEntity>> =
        dao.observeSharesForOwner(ownerId)

    suspend fun ensureSeeded() = DatabaseSeeder.seedIfEmpty(dao)

    suspend fun resetStarterAccountData() = DatabaseSeeder.forceSeed(dao)

    suspend fun importStarterPackForOwner(
        ownerId: String,
        levelIds: List<String> = CurriculumPackCatalog.allLevelIds,
    ) {
        val profile = dao.getProfileById(ownerId) ?: return
        val subjectId = profile.primarySubjectId.ifBlank { SessionManager.DEFAULT_STARTER_SUBJECT_ID }
        if (subjectId == "subj_snv" && "lvl_4m" in levelIds) {
            DatabaseSeeder.seedStarterPackForOwner(
                dao = dao,
                ownerId = ownerId,
                idPrefix = if (ownerId == SessionManager.DEFAULT_STARTER_TEACHER_ID) "" else "${ownerId}_",
                includeDemoShare = false,
            )
            val extraLevels = levelIds.filter { it != "lvl_4m" }
            if (extraLevels.isNotEmpty()) {
                DatabaseSeeder.seedCurriculumPackForOwner(
                    dao = dao,
                    ownerId = ownerId,
                    subjectId = subjectId,
                    levelIds = extraLevels,
                    includeStarterDocuments = false,
                )
            }
        } else {
            DatabaseSeeder.seedCurriculumPackForOwner(
                dao = dao,
                ownerId = ownerId,
                subjectId = subjectId,
                levelIds = levelIds,
                includeStarterDocuments = true,
            )
        }
    }

    suspend fun signInOrCreate(
        authMethod: com.example.core.auth.AuthMethod,
        rawIdentifier: String,
        primarySubjectId: String,
        primarySubjectName: String,
        fullName: String,
        schoolName: String,
        directorate: String,
    ): Result<ProfileEntity> = runCatching {
        val existing: ProfileEntity?
        val teacherId: String
        val normalizedPhone: String?
        val normalizedEmail: String?

        when (authMethod) {
            com.example.core.auth.AuthMethod.PHONE -> {
                require(SessionManager.isValidPhone(rawIdentifier)) {
                    "يرجى إدخال رقم هاتف صحيح (من 8 إلى 15 رقماً)."
                }
                val phone = SessionManager.normalizePhone(rawIdentifier)
                teacherId = SessionManager.teacherIdForPhone(phone)
                existing = dao.getProfileByPhone(phone) ?: dao.getProfileById(teacherId)
                normalizedPhone = phone
                normalizedEmail = null
            }

            com.example.core.auth.AuthMethod.EMAIL -> {
                require(SessionManager.isValidEmail(rawIdentifier)) {
                    "يرجى إدخال بريد إلكتروني صحيح (مثال: name@example.com)."
                }
                val email = SessionManager.normalizeEmail(rawIdentifier)
                teacherId = SessionManager.teacherIdForEmail(email)
                existing = dao.getProfileByEmail(email) ?: dao.getProfileById(teacherId)
                normalizedPhone = null
                normalizedEmail = email
            }
        }

        if (existing != null) {
            return@runCatching existing
        }

        val cleanName = fullName.trim()
        require(cleanName.isNotEmpty()) {
            "يرجى إدخال الاسم واللقب لإنشاء حساب جديد."
        }
        val cleanSubjectId = primarySubjectId.trim()
        val cleanSubjectName = primarySubjectName.trim()
        require(cleanSubjectId.isNotEmpty() && cleanSubjectName.isNotEmpty()) {
            "يجب تحديد مادة التدريس لإنشاء حساب الأستاذ."
        }

        val newProfile = ProfileEntity(
            id = teacherId,
            phoneNumber = normalizedPhone,
            email = normalizedEmail,
            authMethod = authMethod.name,
            primarySubjectId = cleanSubjectId,
            isPhoneVerified = false,
            fullName = cleanName,
            schoolName = schoolName.trim().ifBlank { "متوسطة" },
            educationDirectorate = directorate.trim().ifBlank { "مديرية التربية" },
            assignedSubjectsCsv = cleanSubjectName,
            assignedLevelsCsv = "1م، 2م، 3م، 4م",
            academicYear = "2026-2027",
            preferredTemplateStyle = "القالب الوزاري الكلاسيكي (RTL)",
            updatedAt = System.currentTimeMillis(),
        )
        dao.upsertProfile(newProfile)
        DatabaseSeeder.seedCurriculumPackForOwner(
            dao = dao,
            ownerId = newProfile.id,
            subjectId = cleanSubjectId,
            levelIds = CurriculumPackCatalog.allLevelIds,
            includeStarterDocuments = true,
        )
        newProfile
    }

    suspend fun saveProfile(ownerId: String, profile: ProfileEntity) {
        val current = dao.getProfileById(ownerId) ?: return
        dao.upsertProfile(
            profile.copy(
                id = current.id,
                phoneNumber = current.phoneNumber,
                email = current.email,
                authMethod = current.authMethod,
                isPhoneVerified = current.isPhoneVerified,
                updatedAt = System.currentTimeMillis(),
            ),
        )
    }

    // Reference Library + RAG Guard (strictly scoped by ownerId)
    suspend fun checkVerificationGuard(
        ownerId: String,
        subjectId: String,
        levelId: String,
        academicYear: String,
        selectedReferenceIds: Set<String> = emptySet(),
    ): VerificationGuardResult {
        val active = dao.getActiveReferencesForOwner(ownerId, subjectId, levelId, academicYear)
        val scoped = if (selectedReferenceIds.isEmpty()) {
            active
        } else {
            active.filter { it.id in selectedReferenceIds }
        }
        return HybridRetrievalEngine.verifyReferences(scoped)
    }

    suspend fun retrieveRelevantChunks(
        ownerId: String,
        subjectId: String,
        levelId: String,
        academicYear: String,
        query: String,
        limit: Int = 5,
        selectedReferenceIds: Set<String> = emptySet(),
    ): List<RetrievedChunk> {
        val activeDocs = dao.getActiveReferencesForOwner(ownerId, subjectId, levelId, academicYear)
        val scopedDocs = if (selectedReferenceIds.isEmpty()) {
            activeDocs
        } else {
            activeDocs.filter { it.id in selectedReferenceIds }
        }
        if (scopedDocs.isEmpty()) return emptyList()
        val chunks = dao.getChunksForOwnerDocuments(ownerId, scopedDocs.map { it.id })
        return HybridRetrievalEngine.retrieve(query, scopedDocs, chunks, limit)
    }

    suspend fun addReferenceDocument(
        ownerId: String,
        title: String,
        subjectId: String,
        levelId: String,
        academicYear: String,
        docType: ReferenceDocType,
        sourceFormat: String,
        sectionTitle: String,
        contentText: String,
        pageNumber: Int,
        parentDocId: String? = null,
        versionNumber: Int = 1,
    ): String {
        val docId = "ref_${UUID.randomUUID().toString().take(8)}"
        val doc = ReferenceDocumentEntity(
            id = docId,
            ownerId = ownerId,
            subjectId = subjectId,
            levelId = levelId,
            academicYear = academicYear,
            title = title.trim(),
            docType = docType.name,
            isOfficial = true,
            versionNumber = versionNumber,
            parentDocId = parentDocId,
            isActive = true,
            sourceFormat = sourceFormat,
            extractionStatus = "جاهز للاسترجاع",
            totalPages = pageNumber.coerceAtLeast(1),
        )
        dao.insertReferenceDocument(doc)

        val rawParagraphs = contentText.split(Regex("\\n{2,}"))
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .ifEmpty { listOf("محتوى مرجعي مضاف يدوياً لـ ${title.trim()}.") }

        val chunks = rawParagraphs.mapIndexed { idx, paragraph ->
            DocumentChunkEntity(
                id = "chk_${UUID.randomUUID().toString().take(8)}",
                documentId = docId,
                contentText = paragraph,
                pageNumber = (pageNumber + idx).coerceAtLeast(1),
                sectionTitle = if (idx == 0) sectionTitle.ifBlank { title.trim() } else "${sectionTitle.ifBlank { title.trim() }} (${idx + 1})",
                keywordsNormalized = HybridRetrievalEngine.normalizeArabic("$title $sectionTitle $paragraph"),
            )
        }
        dao.insertChunks(chunks)
        return docId
    }

    suspend fun toggleReferenceActive(ownerId: String, id: String, isActive: Boolean) =
        dao.setReferenceActiveForOwner(id, ownerId, isActive)

    suspend fun deleteReference(ownerId: String, id: String) =
        dao.deleteReferenceForOwner(id, ownerId)

    // Pedagogical Generation (RAG-guarded & owner-isolated)
    suspend fun generateAndSaveDocument(
        ownerId: String,
        request: GenerationRequest,
    ): Result<PedagogicalDocumentEntity> = runCatching {
        val allActiveDocs = dao.getActiveReferencesForOwner(ownerId, request.subjectId, request.levelId, request.academicYear)
        val activeDocs = if (request.selectedReferenceIds.isEmpty()) {
            allActiveDocs
        } else {
            allActiveDocs.filter { it.id in request.selectedReferenceIds }
        }
        require(activeDocs.isNotEmpty()) { "يرجى اختيار مرجع واحد على الأقل أو رفع المراجع المطلوبة قبل التوليد." }
        val guard = HybridRetrievalEngine.verifyReferences(activeDocs)
        require(guard.canProceed) { guard.message }

        val templatePrefix = request.selectedTemplateName.takeIf { it.isNotBlank() }
            ?.let { "القالب المعتمد: $it" }
        val enrichedNotes = listOfNotNull(templatePrefix, request.teacherNotes.takeIf { it.isNotBlank() })
            .joinToString(" | ")
        val effectiveRequest = request.copy(teacherNotes = enrichedNotes)

        val retrieved = retrieveRelevantChunks(
            ownerId = ownerId,
            subjectId = request.subjectId,
            levelId = request.levelId,
            academicYear = request.academicYear,
            query = "${request.learningResource} ${request.teacherNotes}",
            limit = 5,
            selectedReferenceIds = request.selectedReferenceIds,
        )

        val parentDoc = request.parentLessonId?.let { dao.getDocumentByIdForOwner(it, ownerId) }
        val parentLessonContent = parentDoc?.let { JsonCodec.decodeLesson(it.structuredContentJson) }

        val docId = "doc_${UUID.randomUUID().toString().take(8)}"
        val now = System.currentTimeMillis()

        val entity = when (request.docType) {
            PedagogicalDocType.LESSON_PLAN -> {
                val content = aiRepository.generateLessonPlan(effectiveRequest, retrieved)
                val json = JsonCodec.encodeLesson(content)
                val report = PedagogicalQualityAuditor.auditLessonPlan(content, request.durationMinutes, activeDocs)
                PedagogicalDocumentEntity(
                    id = docId,
                    ownerId = ownerId,
                    subjectId = request.subjectId,
                    levelId = request.levelId,
                    academicYear = request.academicYear,
                    docType = PedagogicalDocType.LESSON_PLAN.name,
                    title = "مذكرة: ${request.learningResource}",
                    learningResource = request.learningResource,
                    durationMinutes = request.durationMinutes,
                    versionNumber = 1,
                    contentHash = computeContentHash(json),
                    structuredContentJson = json,
                    qualityReportJson = JsonCodec.encodeQualityReport(report),
                    qualityStatus = report.overallStatus,
                    citationsJson = JsonCodec.encodeCitations(content.citations),
                    isSampleAiOutput = request.mode == GenerationMode.LOCAL_OFFLINE,
                    createdAt = now,
                    updatedAt = now,
                )
            }

            PedagogicalDocType.GROUP_SHEET -> {
                val content = aiRepository.generateGroupSheet(effectiveRequest, retrieved, parentLessonContent)
                val json = JsonCodec.encodeGroupSheet(content)
                val report = PedagogicalQualityAuditor.auditGroupSheet(content, request.durationMinutes, activeDocs)
                PedagogicalDocumentEntity(
                    id = docId,
                    ownerId = ownerId,
                    subjectId = request.subjectId,
                    levelId = request.levelId,
                    academicYear = request.academicYear,
                    docType = PedagogicalDocType.GROUP_SHEET.name,
                    title = content.title,
                    learningResource = request.learningResource,
                    durationMinutes = request.durationMinutes,
                    parentLessonId = parentDoc?.id,
                    sourceLessonVersion = parentDoc?.versionNumber,
                    sourceLessonHash = parentDoc?.contentHash,
                    versionNumber = 1,
                    contentHash = computeContentHash(json),
                    structuredContentJson = json,
                    qualityReportJson = JsonCodec.encodeQualityReport(report),
                    qualityStatus = report.overallStatus,
                    citationsJson = JsonCodec.encodeCitations(content.citations),
                    isSampleAiOutput = request.mode == GenerationMode.LOCAL_OFFLINE,
                    createdAt = now,
                    updatedAt = now,
                )
            }

            PedagogicalDocType.PRESENTATION -> {
                val content = aiRepository.generatePresentation(effectiveRequest, retrieved, parentLessonContent)
                val json = JsonCodec.encodePresentation(content)
                val report = PedagogicalQualityAuditor.auditPresentation(content, request.durationMinutes)
                PedagogicalDocumentEntity(
                    id = docId,
                    ownerId = ownerId,
                    subjectId = request.subjectId,
                    levelId = request.levelId,
                    academicYear = request.academicYear,
                    docType = PedagogicalDocType.PRESENTATION.name,
                    title = "عرض تقديمي: ${request.learningResource}",
                    learningResource = request.learningResource,
                    durationMinutes = request.durationMinutes,
                    parentLessonId = parentDoc?.id,
                    sourceLessonVersion = parentDoc?.versionNumber,
                    sourceLessonHash = parentDoc?.contentHash,
                    versionNumber = 1,
                    contentHash = computeContentHash(json),
                    structuredContentJson = json,
                    qualityReportJson = JsonCodec.encodeQualityReport(report),
                    qualityStatus = report.overallStatus,
                    citationsJson = JsonCodec.encodeCitations(content.citations),
                    isSampleAiOutput = request.mode == GenerationMode.LOCAL_OFFLINE,
                    createdAt = now,
                    updatedAt = now,
                )
            }
        }

        dao.insertPedagogicalDocument(entity)
        entity
    }

    // Surgical Stage-by-Stage Update (enforces owner check)
    suspend fun updateLessonContent(
        ownerId: String,
        doc: PedagogicalDocumentEntity,
        updated: CanonicalLessonContent,
    ): PedagogicalDocumentEntity {
        require(doc.ownerId == ownerId) { "لا يمكنك تعديل وثيقة لا تخص هذا الحساب." }
        val activeDocs = dao.getActiveReferencesForOwner(ownerId, doc.subjectId, doc.levelId, doc.academicYear)
        val json = JsonCodec.encodeLesson(updated)
        val report = PedagogicalQualityAuditor.auditLessonPlan(updated, doc.durationMinutes, activeDocs)
        val next = doc.copy(
            versionNumber = doc.versionNumber + 1,
            contentHash = computeContentHash(json),
            structuredContentJson = json,
            qualityReportJson = JsonCodec.encodeQualityReport(report),
            qualityStatus = report.overallStatus,
            citationsJson = JsonCodec.encodeCitations(updated.citations),
            updatedAt = System.currentTimeMillis(),
        )
        dao.updatePedagogicalDocument(next)
        return next
    }

    suspend fun updateGroupSheetContent(
        ownerId: String,
        doc: PedagogicalDocumentEntity,
        updated: GroupSheetContent,
    ): PedagogicalDocumentEntity {
        require(doc.ownerId == ownerId) { "لا يمكنك تعديل وثيقة لا تخص هذا الحساب." }
        val activeDocs = dao.getActiveReferencesForOwner(ownerId, doc.subjectId, doc.levelId, doc.academicYear)
        val json = JsonCodec.encodeGroupSheet(updated)
        val report = PedagogicalQualityAuditor.auditGroupSheet(updated, doc.durationMinutes, activeDocs)
        val next = doc.copy(
            title = updated.title.ifBlank { doc.title },
            versionNumber = doc.versionNumber + 1,
            contentHash = computeContentHash(json),
            structuredContentJson = json,
            qualityReportJson = JsonCodec.encodeQualityReport(report),
            qualityStatus = report.overallStatus,
            citationsJson = JsonCodec.encodeCitations(updated.citations),
            updatedAt = System.currentTimeMillis(),
        )
        dao.updatePedagogicalDocument(next)
        return next
    }

    suspend fun updatePresentationContent(
        ownerId: String,
        doc: PedagogicalDocumentEntity,
        updated: PresentationContent,
    ): PedagogicalDocumentEntity {
        require(doc.ownerId == ownerId) { "لا يمكنك تعديل وثيقة لا تخص هذا الحساب." }
        val json = JsonCodec.encodePresentation(updated)
        val report = PedagogicalQualityAuditor.auditPresentation(updated, doc.durationMinutes)
        val next = doc.copy(
            title = "عرض تقديمي: ${updated.title.ifBlank { doc.learningResource }}",
            versionNumber = doc.versionNumber + 1,
            contentHash = computeContentHash(json),
            structuredContentJson = json,
            qualityReportJson = JsonCodec.encodeQualityReport(report),
            qualityStatus = report.overallStatus,
            citationsJson = JsonCodec.encodeCitations(updated.citations),
            updatedAt = System.currentTimeMillis(),
        )
        dao.updatePedagogicalDocument(next)
        return next
    }

    suspend fun syncChildWithParent(ownerId: String, child: PedagogicalDocumentEntity): Boolean {
        if (child.ownerId != ownerId) return false
        val parentId = child.parentLessonId ?: return false
        val parent = dao.getDocumentByIdForOwner(parentId, ownerId) ?: return false
        val parentContent = JsonCodec.decodeLesson(parent.structuredContentJson) ?: return false

        val now = System.currentTimeMillis()
        val updatedChild = when (PedagogicalDocType.fromName(child.docType)) {
            PedagogicalDocType.GROUP_SHEET -> {
                val sheet = JsonCodec.decodeGroupSheet(child.structuredContentJson) ?: return false
                val synced = sheet.copy(
                    contextSituation = parentContent.problemSituation,
                    visualSupports = parentContent.visualSupports.ifEmpty { sheet.visualSupports },
                    citations = parentContent.citations.take(3),
                )
                val json = JsonCodec.encodeGroupSheet(synced)
                val activeDocs = dao.getActiveReferencesForOwner(ownerId, child.subjectId, child.levelId, child.academicYear)
                val report = PedagogicalQualityAuditor.auditGroupSheet(synced, child.durationMinutes, activeDocs)
                child.copy(
                    sourceLessonVersion = parent.versionNumber,
                    sourceLessonHash = parent.contentHash,
                    versionNumber = child.versionNumber + 1,
                    contentHash = computeContentHash(json),
                    structuredContentJson = json,
                    qualityReportJson = JsonCodec.encodeQualityReport(report),
                    qualityStatus = report.overallStatus,
                    citationsJson = JsonCodec.encodeCitations(synced.citations),
                    updatedAt = now,
                )
            }

            PedagogicalDocType.PRESENTATION -> {
                val pres = JsonCodec.decodePresentation(child.structuredContentJson) ?: return false
                val updatedSlides = pres.slides.mapIndexed { idx, slide ->
                    when (idx) {
                        1 -> slide.copy(bulletPoints = listOf(parentContent.problemSituation, "ما الفرضيات المقترحة؟"))
                        pres.slides.lastIndex -> slide.copy(bulletPoints = listOf(parentContent.institutionalSummary))
                        else -> slide
                    }
                }
                val synced = pres.copy(slides = updatedSlides, citations = parentContent.citations.take(3))
                val json = JsonCodec.encodePresentation(synced)
                val report = PedagogicalQualityAuditor.auditPresentation(synced, child.durationMinutes)
                child.copy(
                    sourceLessonVersion = parent.versionNumber,
                    sourceLessonHash = parent.contentHash,
                    versionNumber = child.versionNumber + 1,
                    contentHash = computeContentHash(json),
                    structuredContentJson = json,
                    qualityReportJson = JsonCodec.encodeQualityReport(report),
                    qualityStatus = report.overallStatus,
                    citationsJson = JsonCodec.encodeCitations(synced.citations),
                    updatedAt = now,
                )
            }

            PedagogicalDocType.LESSON_PLAN -> return false
        }
        dao.updatePedagogicalDocument(updatedChild)
        return true
    }

    suspend fun deletePedagogicalDocument(ownerId: String, id: String) =
        dao.deletePedagogicalDocumentForOwner(id, ownerId)

    suspend fun addCustomTemplate(
        ownerId: String,
        name: String,
        description: String,
        docType: PedagogicalDocType,
        format: TemplateFormat,
        isShared: Boolean,
    ): String {
        val id = "tpl_${UUID.randomUUID().toString().take(8)}"
        dao.insertTemplate(
            TemplateEntity(
                id = id,
                ownerId = ownerId,
                name = name.trim(),
                description = description.trim(),
                docType = docType.name,
                isBuiltIn = false,
                sourceFormat = format.name,
                layoutSchemaJson = "{\"rtl\":true,\"custom\":true,\"format\":\"${format.label}\"}",
                isShared = isShared,
            ),
        )
        return id
    }

    suspend fun deleteCustomTemplate(ownerId: String, id: String) =
        dao.deleteCustomTemplateForOwner(id, ownerId)

    suspend fun shareDocument(
        ownerId: String,
        doc: PedagogicalDocumentEntity,
        targetLabel: String,
        isCommunity: Boolean,
    ) {
        require(doc.ownerId == ownerId) { "لا يمكنك مشاركة وثيقة لا تخص هذا الحساب." }
        dao.insertShare(
            DocumentShareEntity(
                id = "share_${UUID.randomUUID().toString().take(8)}",
                ownerId = ownerId,
                documentId = doc.id,
                documentTitle = doc.title,
                sharedWithLabel = targetLabel.ifBlank { "مجتمع الأساتذة" },
                isPublicCommunity = isCommunity,
                permission = "copy",
            ),
        )
    }

    suspend fun deleteShare(ownerId: String, id: String) =
        dao.deleteShareForOwner(id, ownerId)

    /**
     * Permanently deletes an account and all associated local records.
     * Returns file URIs exclusively referenced by the deleted account so
     * callers can safely delete them from app-private storage.
     */
    suspend fun deleteAccountAndAllData(ownerId: String): Set<String> {
        val ownerUris = extractLocalImageUris(dao.getAllDocumentJsonsForOwner(ownerId))
        val otherUris = extractLocalImageUris(dao.getAllDocumentJsonsExcludingOwner(ownerId))

        dao.deleteAllSharesForOwner(ownerId)
        dao.deleteAllPedagogicalDocumentsForOwner(ownerId)
        dao.deleteAllCustomTemplatesForOwner(ownerId)
        dao.deleteAllReferencesForOwner(ownerId)
        dao.deleteProfileById(ownerId)

        return ownerUris - otherUris
    }

    private fun extractLocalImageUris(jsons: List<String>): Set<String> {
        val result = mutableSetOf<String>()
        for (raw in jsons) {
            JsonCodec.decodeLesson(raw)?.visualSupports?.forEach { vs ->
                vs.localImageUri?.takeIf { it.isNotBlank() }?.let(result::add)
            }
            JsonCodec.decodeGroupSheet(raw)?.visualSupports?.forEach { vs ->
                vs.localImageUri?.takeIf { it.isNotBlank() }?.let(result::add)
            }
        }
        return result
    }

    suspend fun exportWorkspaceBackupJson(ownerId: String): Result<String> = runCatching {
        val profile = dao.getProfileById(ownerId)
        val refs = dao.getAllReferencesSnapshotForOwner(ownerId)
        val chunks = dao.getAllChunksSnapshotForOwner(ownerId)
        val docs = dao.getAllDocumentsSnapshotForOwner(ownerId)
        val templates = dao.getAllCustomTemplatesSnapshotForOwner(ownerId)
        val shares = dao.getAllSharesSnapshotForOwner(ownerId)
        val bundle = WorkspaceBackupManager.createBundle(
            profile = profile,
            references = refs,
            chunks = chunks,
            documents = docs,
            templates = templates,
            shares = shares,
        )
        WorkspaceBackupManager.encode(bundle)
    }

    suspend fun restoreWorkspaceBackup(ownerId: String, bundle: WorkspaceBackupBundle): Result<Int> = runCatching {
        val restored = WorkspaceBackupManager.remapForOwner(bundle, ownerId)
        dao.restoreWorkspaceEntities(
            references = restored.references,
            chunks = restored.chunks,
            documents = restored.documents,
            customTemplates = restored.customTemplates,
            shares = restored.shares,
        )
        restored.references.size + restored.documents.size + restored.customTemplates.size
    }
}
