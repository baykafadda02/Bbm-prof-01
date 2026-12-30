package com.example.core.export

import com.example.core.database.DocumentChunkEntity
import com.example.core.database.DocumentShareEntity
import com.example.core.database.PedagogicalDocumentEntity
import com.example.core.database.ProfileEntity
import com.example.core.database.ReferenceDocumentEntity
import com.example.core.database.TemplateEntity
import com.example.domain.usecase.HybridRetrievalEngine
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class BackupChunkItem(
    val id: String = "",
    val documentId: String = "",
    val contentText: String = "",
    val pageNumber: Int = 1,
    val sectionTitle: String = "",
    val keywordsNormalized: String = "",
)

@JsonClass(generateAdapter = true)
data class BackupReferenceItem(
    val id: String = "",
    val subjectId: String = "",
    val levelId: String = "",
    val academicYear: String = "2026-2027",
    val title: String = "",
    val docType: String = "",
    val isOfficial: Boolean = true,
    val versionNumber: Int = 1,
    val parentDocId: String? = null,
    val isActive: Boolean = true,
    val sourceFormat: String = "PDF",
    val extractionStatus: String = "جاهز للاسترجاع",
    val totalPages: Int = 1,
    val createdAt: Long = System.currentTimeMillis(),
)

@JsonClass(generateAdapter = true)
data class BackupDocumentItem(
    val id: String = "",
    val subjectId: String = "",
    val levelId: String = "",
    val academicYear: String = "2026-2027",
    val docType: String = "",
    val title: String = "",
    val learningResource: String = "",
    val durationMinutes: Int = 60,
    val parentLessonId: String? = null,
    val sourceLessonVersion: Int? = null,
    val sourceLessonHash: String? = null,
    val versionNumber: Int = 1,
    val contentHash: String = "",
    val structuredContentJson: String = "",
    val qualityReportJson: String = "",
    val qualityStatus: String = "",
    val citationsJson: String = "",
    val isSampleAiOutput: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
)

@JsonClass(generateAdapter = true)
data class BackupTemplateItem(
    val id: String = "",
    val name: String = "",
    val description: String = "",
    val docType: String = "",
    val sourceFormat: String = "DOCX",
    val layoutSchemaJson: String = "{}",
    val isShared: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
)

@JsonClass(generateAdapter = true)
data class BackupShareItem(
    val id: String = "",
    val documentId: String = "",
    val documentTitle: String = "",
    val sharedWithLabel: String = "",
    val isPublicCommunity: Boolean = false,
    val permission: String = "copy",
    val createdAt: Long = System.currentTimeMillis(),
)

@JsonClass(generateAdapter = true)
data class WorkspaceBackupBundle(
    val schemaVersion: String = SCHEMA_VERSION,
    val exportedAt: Long = System.currentTimeMillis(),
    val sourceSubjectId: String = "",
    val teacherName: String = "",
    val schoolName: String = "",
    val educationDirectorate: String = "",
    val academicYear: String = "2026-2027",
    val references: List<BackupReferenceItem> = emptyList(),
    val chunks: List<BackupChunkItem> = emptyList(),
    val documents: List<BackupDocumentItem> = emptyList(),
    val customTemplates: List<BackupTemplateItem> = emptyList(),
    val shares: List<BackupShareItem> = emptyList(),
) {
    companion object {
        const val SCHEMA_VERSION = "bbm-prof-backup/1.0"
    }
}

data class RestoredWorkspaceEntities(
    val references: List<ReferenceDocumentEntity>,
    val chunks: List<DocumentChunkEntity>,
    val documents: List<PedagogicalDocumentEntity>,
    val customTemplates: List<TemplateEntity>,
    val shares: List<DocumentShareEntity>,
)

object WorkspaceBackupManager {
    private val adapter = JsonCodec.moshi.adapter(WorkspaceBackupBundle::class.java).indent("  ")

    fun createBundle(
        profile: ProfileEntity?,
        references: List<ReferenceDocumentEntity>,
        chunks: List<DocumentChunkEntity>,
        documents: List<PedagogicalDocumentEntity>,
        templates: List<TemplateEntity>,
        shares: List<DocumentShareEntity>,
    ): WorkspaceBackupBundle {
        val refIds = references.map { it.id }.toSet()
        return WorkspaceBackupBundle(
            schemaVersion = WorkspaceBackupBundle.SCHEMA_VERSION,
            exportedAt = System.currentTimeMillis(),
            sourceSubjectId = profile?.primarySubjectId.orEmpty(),
            teacherName = profile?.fullName.orEmpty(),
            schoolName = profile?.schoolName.orEmpty(),
            educationDirectorate = profile?.educationDirectorate.orEmpty(),
            academicYear = profile?.academicYear ?: "2026-2027",
            references = references.map {
                BackupReferenceItem(
                    id = it.id,
                    subjectId = it.subjectId,
                    levelId = it.levelId,
                    academicYear = it.academicYear,
                    title = it.title,
                    docType = it.docType,
                    isOfficial = it.isOfficial,
                    versionNumber = it.versionNumber,
                    parentDocId = it.parentDocId,
                    isActive = it.isActive,
                    sourceFormat = it.sourceFormat,
                    extractionStatus = it.extractionStatus,
                    totalPages = it.totalPages,
                    createdAt = it.createdAt,
                )
            },
            chunks = chunks.filter { it.documentId in refIds }.map {
                BackupChunkItem(
                    id = it.id,
                    documentId = it.documentId,
                    contentText = it.contentText,
                    pageNumber = it.pageNumber,
                    sectionTitle = it.sectionTitle,
                    keywordsNormalized = it.keywordsNormalized,
                )
            },
            documents = documents.map {
                BackupDocumentItem(
                    id = it.id,
                    subjectId = it.subjectId,
                    levelId = it.levelId,
                    academicYear = it.academicYear,
                    docType = it.docType,
                    title = it.title,
                    learningResource = it.learningResource,
                    durationMinutes = it.durationMinutes,
                    parentLessonId = it.parentLessonId,
                    sourceLessonVersion = it.sourceLessonVersion,
                    sourceLessonHash = it.sourceLessonHash,
                    versionNumber = it.versionNumber,
                    contentHash = it.contentHash,
                    structuredContentJson = stripUnsafeImageUris(it.structuredContentJson, it.docType),
                    qualityReportJson = it.qualityReportJson,
                    qualityStatus = it.qualityStatus,
                    citationsJson = it.citationsJson,
                    isSampleAiOutput = it.isSampleAiOutput,
                    createdAt = it.createdAt,
                    updatedAt = it.updatedAt,
                )
            },
            customTemplates = templates.filter { !it.isBuiltIn }.map {
                BackupTemplateItem(
                    id = it.id,
                    name = it.name,
                    description = it.description,
                    docType = it.docType,
                    sourceFormat = it.sourceFormat,
                    layoutSchemaJson = it.layoutSchemaJson,
                    isShared = it.isShared,
                    createdAt = it.createdAt,
                )
            },
            shares = shares.map {
                BackupShareItem(
                    id = it.id,
                    documentId = it.documentId,
                    documentTitle = it.documentTitle,
                    sharedWithLabel = it.sharedWithLabel,
                    isPublicCommunity = it.isPublicCommunity,
                    permission = it.permission,
                    createdAt = it.createdAt,
                )
            },
        )
    }

    fun encode(bundle: WorkspaceBackupBundle): String = adapter.toJson(bundle)

    fun decode(rawJson: String): Result<WorkspaceBackupBundle> = runCatching {
        require(rawJson.length <= 8 * 1024 * 1024) { "ملف النسخة الاحتياطية كبير جداً." }
        val parsed = adapter.fromJson(rawJson)
            ?: error("تعذّرت قراءة بنية JSON للنسخة الاحتياطية.")
        require(parsed.schemaVersion == WorkspaceBackupBundle.SCHEMA_VERSION) {
            "إصدار النسخة الاحتياطية غير مدعوم (${parsed.schemaVersion})."
        }
        parsed
    }

    fun remapForOwner(bundle: WorkspaceBackupBundle, targetOwnerId: String): RestoredWorkspaceEntities {
        val prefix = "bkp_${targetOwnerId.takeLast(6)}_"
        fun mapId(raw: String): String =
            if (raw.startsWith(prefix)) raw else "$prefix${raw.take(40)}"

        val refIdMap = bundle.references.associate { it.id to mapId(it.id) }
        val docIdMap = bundle.documents.associate { it.id to mapId(it.id) }

        val refs = bundle.references.mapNotNull { item ->
            if (item.title.isBlank() || item.subjectId.isBlank()) null
            else ReferenceDocumentEntity(
                id = refIdMap[item.id] ?: mapId(item.id),
                ownerId = targetOwnerId,
                subjectId = item.subjectId,
                levelId = item.levelId.ifBlank { "lvl_4m" },
                academicYear = item.academicYear.ifBlank { "2026-2027" },
                title = item.title.take(180),
                docType = item.docType,
                isOfficial = item.isOfficial,
                versionNumber = item.versionNumber.coerceAtLeast(1),
                parentDocId = item.parentDocId?.let { refIdMap[it] },
                isActive = item.isActive,
                sourceFormat = item.sourceFormat.ifBlank { "PDF" },
                extractionStatus = item.extractionStatus.ifBlank { "جاهز للاسترجاع" },
                totalPages = item.totalPages.coerceAtLeast(1),
                createdAt = item.createdAt,
            )
        }
        val validRefIds = refs.map { it.id }.toSet()

        val chunks = bundle.chunks.mapNotNull { item ->
            val mappedDocId = refIdMap[item.documentId] ?: return@mapNotNull null
            if (mappedDocId !in validRefIds) return@mapNotNull null
            DocumentChunkEntity(
                id = mapId(item.id),
                documentId = mappedDocId,
                contentText = item.contentText,
                pageNumber = item.pageNumber.coerceAtLeast(1),
                sectionTitle = item.sectionTitle,
                keywordsNormalized = item.keywordsNormalized.ifBlank {
                    HybridRetrievalEngine.normalizeArabic("${item.sectionTitle} ${item.contentText}")
                },
            )
        }

        val docs = bundle.documents.mapNotNull { item ->
            if (item.title.isBlank() || item.structuredContentJson.isBlank()) null
            else PedagogicalDocumentEntity(
                id = docIdMap[item.id] ?: mapId(item.id),
                ownerId = targetOwnerId,
                subjectId = item.subjectId,
                levelId = item.levelId.ifBlank { "lvl_4m" },
                academicYear = item.academicYear.ifBlank { "2026-2027" },
                docType = item.docType,
                title = item.title.take(200),
                learningResource = item.learningResource,
                durationMinutes = item.durationMinutes.coerceIn(10, 180),
                parentLessonId = item.parentLessonId?.let { docIdMap[it] },
                sourceLessonVersion = item.sourceLessonVersion,
                sourceLessonHash = item.sourceLessonHash,
                versionNumber = item.versionNumber.coerceAtLeast(1),
                contentHash = item.contentHash,
                structuredContentJson = stripUnsafeImageUris(item.structuredContentJson, item.docType),
                qualityReportJson = item.qualityReportJson,
                qualityStatus = item.qualityStatus,
                citationsJson = item.citationsJson,
                isSampleAiOutput = item.isSampleAiOutput,
                createdAt = item.createdAt,
                updatedAt = item.updatedAt,
            )
        }

        val templates = bundle.customTemplates.mapNotNull { item ->
            if (item.name.isBlank()) null
            else TemplateEntity(
                id = mapId(item.id),
                ownerId = targetOwnerId,
                name = item.name.take(120),
                description = item.description.take(300),
                docType = item.docType,
                isBuiltIn = false,
                sourceFormat = item.sourceFormat,
                layoutSchemaJson = item.layoutSchemaJson,
                isShared = item.isShared,
                createdAt = item.createdAt,
            )
        }

        val validDocIds = docs.map { it.id }.toSet()
        val shares = bundle.shares.mapNotNull { item ->
            val mappedDocId = docIdMap[item.documentId] ?: return@mapNotNull null
            if (mappedDocId !in validDocIds) return@mapNotNull null
            DocumentShareEntity(
                id = mapId(item.id),
                ownerId = targetOwnerId,
                documentId = mappedDocId,
                documentTitle = item.documentTitle,
                sharedWithLabel = item.sharedWithLabel,
                isPublicCommunity = item.isPublicCommunity,
                permission = item.permission,
                createdAt = item.createdAt,
            )
        }

        return RestoredWorkspaceEntities(
            references = refs,
            chunks = chunks,
            documents = docs,
            customTemplates = templates,
            shares = shares,
        )
    }

    private fun stripUnsafeImageUris(rawJson: String, docType: String): String {
        return when (docType) {
            "LESSON_PLAN" -> {
                val parsed = JsonCodec.decodeLesson(rawJson) ?: return rawJson
                val cleaned = parsed.copy(
                    visualSupports = parsed.visualSupports.map { vs -> vs.copy(localImageUri = null) },
                )
                JsonCodec.encodeLesson(cleaned)
            }
            "GROUP_SHEET" -> {
                val parsed = JsonCodec.decodeGroupSheet(rawJson) ?: return rawJson
                val cleaned = parsed.copy(
                    visualSupports = parsed.visualSupports.map { vs -> vs.copy(localImageUri = null) },
                )
                JsonCodec.encodeGroupSheet(cleaned)
            }
            else -> rawJson
        }
    }
}
