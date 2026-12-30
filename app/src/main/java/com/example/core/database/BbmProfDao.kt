package com.example.core.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface BbmProfDao {

    // Teacher Profiles (Phone-keyed)
    @Query("SELECT * FROM profiles ORDER BY updatedAt DESC")
    fun observeAllProfiles(): Flow<List<ProfileEntity>>

    @Query("SELECT * FROM profiles WHERE id = :teacherId LIMIT 1")
    fun observeProfileById(teacherId: String): Flow<ProfileEntity?>

    @Query("SELECT * FROM profiles WHERE id = :teacherId LIMIT 1")
    suspend fun getProfileById(teacherId: String): ProfileEntity?

    @Query("SELECT * FROM profiles WHERE phoneNumber = :phoneNumber LIMIT 1")
    suspend fun getProfileByPhone(phoneNumber: String): ProfileEntity?

    @Query("SELECT * FROM profiles WHERE email = :email LIMIT 1")
    suspend fun getProfileByEmail(email: String): ProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProfile(profile: ProfileEntity)

    // Subjects & Levels (shared official catalog)
    @Query("SELECT * FROM subjects ORDER BY isPilotReady DESC, nameAr ASC")
    fun observeSubjects(): Flow<List<SubjectEntity>>

    @Query("SELECT * FROM levels ORDER BY sortOrder ASC")
    fun observeLevels(): Flow<List<LevelEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSubjects(subjects: List<SubjectEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLevels(levels: List<LevelEntity>)

    // Reference Documents & Chunks (strictly scoped by ownerId)
    @Query("SELECT * FROM reference_documents WHERE ownerId = :ownerId ORDER BY isActive DESC, createdAt DESC")
    fun observeReferenceDocumentsForOwner(ownerId: String): Flow<List<ReferenceDocumentEntity>>

    @Query(
        "SELECT * FROM reference_documents " +
            "WHERE ownerId = :ownerId AND subjectId = :subjectId " +
            "AND (levelId = :levelId OR levelId = 'lvl_all') " +
            "AND academicYear = :academicYear AND isActive = 1",
    )
    suspend fun getActiveReferencesForOwner(
        ownerId: String,
        subjectId: String,
        levelId: String,
        academicYear: String,
    ): List<ReferenceDocumentEntity>

    @Query(
        "SELECT c.* FROM document_chunks c " +
            "INNER JOIN reference_documents d ON c.documentId = d.id " +
            "WHERE d.ownerId = :ownerId",
    )
    fun observeChunksForOwner(ownerId: String): Flow<List<DocumentChunkEntity>>

    @Query(
        "SELECT c.* FROM document_chunks c " +
            "INNER JOIN reference_documents d ON c.documentId = d.id " +
            "WHERE d.ownerId = :ownerId AND c.documentId IN (:documentIds)",
    )
    suspend fun getChunksForOwnerDocuments(ownerId: String, documentIds: List<String>): List<DocumentChunkEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReferenceDocument(document: ReferenceDocumentEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertChunks(chunks: List<DocumentChunkEntity>)

    @Query("UPDATE reference_documents SET isActive = :isActive WHERE id = :id AND ownerId = :ownerId")
    suspend fun setReferenceActiveForOwner(id: String, ownerId: String, isActive: Boolean)

    @Query("DELETE FROM reference_documents WHERE id = :id AND ownerId = :ownerId")
    suspend fun deleteReferenceForOwner(id: String, ownerId: String)

    // Templates (built-in shared + teacher's own custom templates)
    @Query("SELECT * FROM templates WHERE isBuiltIn = 1 OR ownerId = :ownerId ORDER BY isBuiltIn DESC, createdAt DESC")
    fun observeTemplatesForOwner(ownerId: String): Flow<List<TemplateEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTemplate(template: TemplateEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTemplates(templates: List<TemplateEntity>)

    @Query("DELETE FROM templates WHERE id = :id AND ownerId = :ownerId AND isBuiltIn = 0")
    suspend fun deleteCustomTemplateForOwner(id: String, ownerId: String)

    // Pedagogical Documents (strictly scoped by ownerId)
    @Query("SELECT * FROM pedagogical_documents WHERE ownerId = :ownerId ORDER BY updatedAt DESC")
    fun observePedagogicalDocumentsForOwner(ownerId: String): Flow<List<PedagogicalDocumentEntity>>

    @Query("SELECT * FROM pedagogical_documents WHERE id = :id AND ownerId = :ownerId LIMIT 1")
    suspend fun getDocumentByIdForOwner(id: String, ownerId: String): PedagogicalDocumentEntity?

    @Query("SELECT * FROM pedagogical_documents WHERE ownerId = :ownerId AND docType = 'LESSON_PLAN' ORDER BY updatedAt DESC")
    fun observeLessonPlansForOwner(ownerId: String): Flow<List<PedagogicalDocumentEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPedagogicalDocument(doc: PedagogicalDocumentEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPedagogicalDocuments(docs: List<PedagogicalDocumentEntity>)

    @Update
    suspend fun updatePedagogicalDocument(doc: PedagogicalDocumentEntity)

    @Query("DELETE FROM pedagogical_documents WHERE id = :id AND ownerId = :ownerId")
    suspend fun deletePedagogicalDocumentForOwner(id: String, ownerId: String)

    @Query("SELECT COUNT(*) FROM subjects")
    suspend fun countSubjects(): Int

    // Shares (strictly scoped by ownerId)
    @Query("SELECT * FROM document_shares WHERE ownerId = :ownerId ORDER BY createdAt DESC")
    fun observeSharesForOwner(ownerId: String): Flow<List<DocumentShareEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertShare(share: DocumentShareEntity)

    @Query("DELETE FROM document_shares WHERE id = :id AND ownerId = :ownerId")
    suspend fun deleteShareForOwner(id: String, ownerId: String)

    // Complete owner-scoped account & data deletion (Google Play Data Deletion Policy)
    @Query("SELECT structuredContentJson FROM pedagogical_documents WHERE ownerId = :ownerId")
    suspend fun getAllDocumentJsonsForOwner(ownerId: String): List<String>

    @Query("SELECT structuredContentJson FROM pedagogical_documents WHERE ownerId != :ownerId")
    suspend fun getAllDocumentJsonsExcludingOwner(ownerId: String): List<String>

    @Query("DELETE FROM document_shares WHERE ownerId = :ownerId")
    suspend fun deleteAllSharesForOwner(ownerId: String)

    @Query("DELETE FROM pedagogical_documents WHERE ownerId = :ownerId")
    suspend fun deleteAllPedagogicalDocumentsForOwner(ownerId: String)

    @Query("DELETE FROM templates WHERE ownerId = :ownerId AND isBuiltIn = 0")
    suspend fun deleteAllCustomTemplatesForOwner(ownerId: String)

    @Query("DELETE FROM reference_documents WHERE ownerId = :ownerId")
    suspend fun deleteAllReferencesForOwner(ownerId: String)

    @Query("DELETE FROM profiles WHERE id = :ownerId")
    suspend fun deleteProfileById(ownerId: String)

    // Snapshot & Restore queries (owner-isolated)
    @Query("SELECT * FROM reference_documents WHERE ownerId = :ownerId")
    suspend fun getAllReferencesSnapshotForOwner(ownerId: String): List<ReferenceDocumentEntity>

    @Query(
        "SELECT c.* FROM document_chunks c " +
            "INNER JOIN reference_documents d ON c.documentId = d.id " +
            "WHERE d.ownerId = :ownerId",
    )
    suspend fun getAllChunksSnapshotForOwner(ownerId: String): List<DocumentChunkEntity>

    @Query("SELECT * FROM pedagogical_documents WHERE ownerId = :ownerId")
    suspend fun getAllDocumentsSnapshotForOwner(ownerId: String): List<PedagogicalDocumentEntity>

    @Query("SELECT * FROM templates WHERE ownerId = :ownerId AND isBuiltIn = 0")
    suspend fun getAllCustomTemplatesSnapshotForOwner(ownerId: String): List<TemplateEntity>

    @Query("SELECT * FROM document_shares WHERE ownerId = :ownerId")
    suspend fun getAllSharesSnapshotForOwner(ownerId: String): List<DocumentShareEntity>

    @androidx.room.Transaction
    suspend fun restoreWorkspaceEntities(
        references: List<ReferenceDocumentEntity>,
        chunks: List<DocumentChunkEntity>,
        documents: List<PedagogicalDocumentEntity>,
        customTemplates: List<TemplateEntity>,
        shares: List<DocumentShareEntity>,
    ) {
        references.forEach { insertReferenceDocument(it) }
        if (chunks.isNotEmpty()) insertChunks(chunks)
        if (documents.isNotEmpty()) insertPedagogicalDocuments(documents)
        if (customTemplates.isNotEmpty()) insertTemplates(customTemplates)
        shares.forEach { insertShare(it) }
    }
}
