package com.example.core.database

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "profiles",
    indices = [
        Index(value = ["phoneNumber"], unique = true),
        Index(value = ["email"], unique = true),
    ],
)
data class ProfileEntity(
    @PrimaryKey val id: String,
    val phoneNumber: String? = null,
    val email: String? = null,
    val authMethod: String = "PHONE",
    val primarySubjectId: String = "subj_snv",
    val isPhoneVerified: Boolean = false,
    val fullName: String,
    val schoolName: String,
    val educationDirectorate: String,
    val assignedSubjectsCsv: String,
    val assignedLevelsCsv: String,
    val academicYear: String,
    val preferredTemplateStyle: String,
    val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "subjects")
data class SubjectEntity(
    @PrimaryKey val id: String,
    val nameAr: String,
    val code: String,
    val isPilotReady: Boolean = false,
)

@Entity(tableName = "levels")
data class LevelEntity(
    @PrimaryKey val id: String,
    val nameAr: String,
    val shortLabel: String,
    val sortOrder: Int,
)

@Entity(
    tableName = "reference_documents",
    indices = [
        Index(value = ["ownerId"]),
        Index(value = ["subjectId", "levelId", "academicYear"]),
        Index(value = ["parentDocId"]),
    ],
)
data class ReferenceDocumentEntity(
    @PrimaryKey val id: String,
    val ownerId: String,
    val subjectId: String,
    val levelId: String,
    val academicYear: String,
    val title: String,
    val docType: String,
    val isOfficial: Boolean = true,
    val versionNumber: Int = 1,
    val parentDocId: String? = null,
    val isActive: Boolean = true,
    val sourceFormat: String = "PDF",
    val extractionStatus: String = "جاهز للاسترجاع",
    val totalPages: Int = 1,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "document_chunks",
    foreignKeys = [
        ForeignKey(
            entity = ReferenceDocumentEntity::class,
            parentColumns = ["id"],
            childColumns = ["documentId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["documentId"])],
)
data class DocumentChunkEntity(
    @PrimaryKey val id: String,
    val documentId: String,
    val contentText: String,
    val pageNumber: Int,
    val sectionTitle: String,
    val keywordsNormalized: String,
)

@Entity(
    tableName = "templates",
    indices = [Index(value = ["ownerId"])],
)
data class TemplateEntity(
    @PrimaryKey val id: String,
    val ownerId: String,
    val name: String,
    val description: String,
    val docType: String,
    val isBuiltIn: Boolean = false,
    val sourceFormat: String = "DOCX",
    val layoutSchemaJson: String = "{}",
    val isShared: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "pedagogical_documents",
    indices = [
        Index(value = ["ownerId"]),
        Index(value = ["parentLessonId"]),
        Index(value = ["subjectId", "levelId"]),
    ],
)
data class PedagogicalDocumentEntity(
    @PrimaryKey val id: String,
    val ownerId: String,
    val subjectId: String,
    val levelId: String,
    val academicYear: String,
    val docType: String,
    val title: String,
    val learningResource: String,
    val durationMinutes: Int,
    val parentLessonId: String? = null,
    val sourceLessonVersion: Int? = null,
    val sourceLessonHash: String? = null,
    val versionNumber: Int = 1,
    val contentHash: String,
    val structuredContentJson: String,
    val qualityReportJson: String,
    val qualityStatus: String,
    val citationsJson: String,
    val isSampleAiOutput: Boolean = true,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "document_shares",
    indices = [
        Index(value = ["ownerId"]),
        Index(value = ["documentId"]),
    ],
)
data class DocumentShareEntity(
    @PrimaryKey val id: String,
    val ownerId: String,
    val documentId: String,
    val documentTitle: String,
    val sharedWithLabel: String,
    val isPublicCommunity: Boolean = false,
    val permission: String = "copy",
    val createdAt: Long = System.currentTimeMillis(),
)
