package com.example

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.auth.SessionManager
import com.example.core.database.DocumentChunkEntity
import com.example.core.database.DocumentShareEntity
import com.example.core.database.LevelEntity
import com.example.core.database.PedagogicalDocumentEntity
import com.example.core.database.ProfileEntity
import com.example.core.database.ReferenceDocumentEntity
import com.example.core.database.SubjectEntity
import com.example.core.database.TemplateEntity
import com.example.data.model.CanonicalLessonContent
import com.example.data.model.GenerationRequest
import com.example.data.model.GroupSheetContent
import com.example.data.model.PedagogicalDocType
import com.example.data.model.PresentationContent
import com.example.data.model.ReferenceDocType
import com.example.data.model.RetrievedChunk
import com.example.data.model.TemplateFormat
import com.example.data.model.VerificationGuardResult
import com.example.data.repository.BbmProfRepository
import com.example.domain.usecase.HybridRetrievalEngine
import com.example.core.database.CurriculumPackCatalog
import com.example.core.export.WorkspaceBackupBundle
import com.example.core.export.WorkspaceBackupManager
import com.example.data.model.GenerationMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class MainUiState(
    val profile: ProfileEntity? = null,
    val subjects: List<SubjectEntity> = emptyList(),
    val levels: List<LevelEntity> = emptyList(),
    val referenceDocuments: List<ReferenceDocumentEntity> = emptyList(),
    val chunks: List<DocumentChunkEntity> = emptyList(),
    val templates: List<TemplateEntity> = emptyList(),
    val pedagogicalDocuments: List<PedagogicalDocumentEntity> = emptyList(),
    val shares: List<DocumentShareEntity> = emptyList(),
    val isLiveGeminiEnabled: Boolean = false,
    val isReady: Boolean = false,
)

sealed interface GeneratorUiState {
    data object Idle : GeneratorUiState
    data object Generating : GeneratorUiState
    data class Error(val message: String) : GeneratorUiState
}

@OptIn(ExperimentalCoroutinesApi::class)
class BbmProfViewModel(
    private val repository: BbmProfRepository,
    private val sessionManager: SessionManager,
) : ViewModel() {

    private val _isReady = MutableStateFlow(false)
    private val _activeTeacherId = MutableStateFlow<String?>(sessionManager.getActiveTeacherId())
    val activeTeacherId: StateFlow<String?> = _activeTeacherId.asStateFlow()

    val allProfiles: StateFlow<List<ProfileEntity>> = repository.allProfiles.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList(),
    )

    val uiState: StateFlow<MainUiState> = _activeTeacherId.flatMapLatest { teacherId ->
        if (teacherId.isNullOrBlank()) {
            combine(
                repository.subjects,
                repository.levels,
                _isReady,
            ) { subjects, levels, ready ->
                MainUiState(
                    subjects = subjects,
                    levels = levels,
                    isLiveGeminiEnabled = repository.aiRepository.isLiveGeminiEnabled,
                    isReady = ready,
                )
            }
        } else {
            combine(
                repository.observeProfile(teacherId),
                repository.subjects,
                repository.levels,
                repository.observeReferenceDocuments(teacherId),
                repository.observeChunks(teacherId),
            ) { profile, subjects, levels, refs, chunks ->
                MainUiState(
                    profile = profile,
                    subjects = subjects,
                    levels = levels,
                    referenceDocuments = refs,
                    chunks = chunks,
                    isLiveGeminiEnabled = repository.aiRepository.isLiveGeminiEnabled,
                )
            }.combine(
                combine(
                    repository.observeTemplates(teacherId),
                    repository.observePedagogicalDocuments(teacherId),
                    repository.observeShares(teacherId),
                    _isReady,
                ) { templates, docs, shares, ready ->
                    Triple(templates, docs, shares) to ready
                },
            ) { partial, (triple, ready) ->
                val activeSubjectId = partial.profile?.primarySubjectId
                val subjectRefs = if (activeSubjectId.isNullOrBlank()) {
                    partial.referenceDocuments
                } else {
                    partial.referenceDocuments.filter { it.subjectId == activeSubjectId }
                }
                val subjectRefIds = subjectRefs.map { it.id }.toSet()
                val subjectChunks = partial.chunks.filter { it.documentId in subjectRefIds }
                val subjectDocs = if (activeSubjectId.isNullOrBlank()) {
                    triple.second
                } else {
                    triple.second.filter { it.subjectId == activeSubjectId }
                }
                val subjectDocIds = subjectDocs.map { it.id }.toSet()
                val subjectShares = triple.third.filter { it.documentId in subjectDocIds }

                partial.copy(
                    referenceDocuments = subjectRefs,
                    chunks = subjectChunks,
                    templates = triple.first,
                    pedagogicalDocuments = subjectDocs,
                    shares = subjectShares,
                    isReady = ready,
                )
            }
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = MainUiState(),
    )

    private val _generatorState = MutableStateFlow<GeneratorUiState>(GeneratorUiState.Idle)
    val generatorState: StateFlow<GeneratorUiState> = _generatorState.asStateFlow()

    private val _guardResult = MutableStateFlow<VerificationGuardResult?>(null)
    val guardResult: StateFlow<VerificationGuardResult?> = _guardResult.asStateFlow()

    private val _previewChunks = MutableStateFlow<List<RetrievedChunk>>(emptyList())
    val previewChunks: StateFlow<List<RetrievedChunk>> = _previewChunks.asStateFlow()

    private val _selectedGeneratorDocType = MutableStateFlow(PedagogicalDocType.LESSON_PLAN)
    val selectedGeneratorDocType: StateFlow<PedagogicalDocType> = _selectedGeneratorDocType.asStateFlow()

    private val _generationMode = MutableStateFlow(
        sessionManager.getGenerationMode(repository.aiRepository.isLiveGeminiEnabled),
    )
    val generationMode: StateFlow<GenerationMode> = _generationMode.asStateFlow()

    private val _snackbarMessage = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val snackbarMessage: SharedFlow<String> = _snackbarMessage.asSharedFlow()

    init {
        viewModelScope.launch {
            repository.ensureSeeded()
            _isReady.value = true
            val currentOwner = _activeTeacherId.value
            if (!currentOwner.isNullOrBlank()) {
                val profile = repository.getProfileById(currentOwner)
                val subjectId = profile?.primarySubjectId ?: SessionManager.DEFAULT_STARTER_SUBJECT_ID
                val year = profile?.academicYear ?: "2026-2027"
                refreshGeneratorContext(subjectId, "lvl_4m", year, "")
            }
        }
    }

    fun signInWithAccount(
        authMethod: com.example.core.auth.AuthMethod,
        rawIdentifier: String,
        primarySubjectId: String,
        primarySubjectName: String,
        fullName: String,
        schoolName: String,
        directorate: String,
        onError: (String) -> Unit,
    ) {
        viewModelScope.launch {
            val result = repository.signInOrCreate(
                authMethod = authMethod,
                rawIdentifier = rawIdentifier,
                primarySubjectId = primarySubjectId,
                primarySubjectName = primarySubjectName,
                fullName = fullName,
                schoolName = schoolName,
                directorate = directorate,
            )
            result.onSuccess { profile ->
                sessionManager.setActiveTeacherId(profile.id)
                _guardResult.value = null
                _previewChunks.value = emptyList()
                _generatorState.value = GeneratorUiState.Idle
                _activeTeacherId.value = profile.id
                refreshGeneratorContext(
                    subjectId = profile.primarySubjectId,
                    levelId = "lvl_4m",
                    academicYear = profile.academicYear,
                    query = "",
                )
                val label = profile.phoneNumber ?: profile.email.orEmpty()
                _snackbarMessage.tryEmit("مرحباً ${profile.fullName} — حسابك الخاص جاهز ($label).")
            }.onFailure { err ->
                onError(err.message ?: "تعذّر الدخول بهذه البيانات.")
            }
        }
    }

    fun signOut() {
        sessionManager.setActiveTeacherId(null)
        _activeTeacherId.value = null
        _guardResult.value = null
        _previewChunks.value = emptyList()
        _generatorState.value = GeneratorUiState.Idle
        _snackbarMessage.tryEmit("تم تسجيل الخروج. بيانات حسابك محفوظة ومعزولة.")
    }

    fun deleteCurrentAccount(context: android.content.Context) {
        val ownerId = _activeTeacherId.value ?: return
        val appContext = context.applicationContext
        viewModelScope.launch {
            val orphanedUris = repository.deleteAccountAndAllData(ownerId)
            orphanedUris.forEach { rawUri ->
                runCatching {
                    val uri = android.net.Uri.parse(rawUri)
                    if (com.example.core.export.VisualSupportCatalog.isSafeVisualSupportFile(appContext, uri)) {
                        uri.path?.let { path ->
                            val file = java.io.File(path).canonicalFile
                            if (file.isFile) file.delete()
                        }
                    }
                }
            }
            sessionManager.setActiveTeacherId(null)
            _activeTeacherId.value = null
            _guardResult.value = null
            _previewChunks.value = emptyList()
            _generatorState.value = GeneratorUiState.Idle
            _snackbarMessage.tryEmit("تم حذف الحساب وجميع بياناته المحلية نهائياً.")
        }
    }

    fun setGenerationMode(mode: GenerationMode) {
        val effective = if (mode == GenerationMode.CLOUD_GEMINI && !repository.aiRepository.isLiveGeminiEnabled) {
            GenerationMode.LOCAL_OFFLINE
        } else {
            mode
        }
        _generationMode.value = effective
        sessionManager.setGenerationMode(effective)
        if (_generatorState.value is GeneratorUiState.Error) {
            _generatorState.value = GeneratorUiState.Idle
        }
    }

    fun importStarterPackForCurrentTeacher(levelIds: List<String> = CurriculumPackCatalog.allLevelIds) {
        val ownerId = _activeTeacherId.value ?: return
        viewModelScope.launch {
            val profile = repository.getProfileById(ownerId) ?: return@launch
            repository.importStarterPackForOwner(ownerId, levelIds)
            val focusLevel = levelIds.firstOrNull() ?: "lvl_4m"
            val firstTopic = CurriculumPackCatalog.suggestionsFor(profile.primarySubjectId, focusLevel).firstOrNull().orEmpty()
            refreshGeneratorContext(profile.primarySubjectId, focusLevel, profile.academicYear, firstTopic)
            val subjectName = CurriculumPackCatalog.subjectNameFor(profile.primarySubjectId)
            val levelText = if (levelIds.size == CurriculumPackCatalog.allLevelIds.size) "1م–4م" else CurriculumPackCatalog.levelNameFor(focusLevel).second
            _snackbarMessage.tryEmit("تم استيراد باقة $subjectName ($levelText) داخل حسابك الخاص.")
        }
    }

    fun exportBackupToUri(context: android.content.Context, uri: android.net.Uri) {
        val ownerId = _activeTeacherId.value ?: return
        val appContext = context.applicationContext
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                repository.exportWorkspaceBackupJson(ownerId).mapCatching { json ->
                    appContext.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(json.toByteArray(Charsets.UTF_8))
                    } ?: error("تعذّر فتح ملف الوجهة للحفظ.")
                }
            }
            result.onSuccess {
                _snackbarMessage.tryEmit("تم تصدير النسخة الاحتياطية لبيانات حسابك بنجاح.")
            }.onFailure { err ->
                _snackbarMessage.tryEmit("تعذّر تصدير النسخة الاحتياطية: ${err.message ?: "خطأ"}")
            }
        }
    }

    fun readBackupBundleFromUri(
        context: android.content.Context,
        uri: android.net.Uri,
        onLoaded: (WorkspaceBackupBundle) -> Unit,
    ) {
        val appContext = context.applicationContext
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val raw = appContext.contentResolver.openInputStream(uri)
                        ?.bufferedReader(Charsets.UTF_8)
                        ?.use { it.readText() }
                        ?: error("تعذّرت قراءة الملف المختار.")
                    WorkspaceBackupManager.decode(raw).getOrThrow()
                }
            }
            result.onSuccess { bundle ->
                onLoaded(bundle)
            }.onFailure { err ->
                _snackbarMessage.tryEmit(err.message ?: "ملف النسخة الاحتياطية غير صالح.")
            }
        }
    }

    fun confirmRestoreBackup(bundle: WorkspaceBackupBundle) {
        val ownerId = _activeTeacherId.value ?: return
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                repository.restoreWorkspaceBackup(ownerId, bundle)
            }
            res.onSuccess { count ->
                _snackbarMessage.tryEmit("تمت استعادة ودمج $count عنصر في حسابك بأمان.")
            }.onFailure { err ->
                _snackbarMessage.tryEmit("فشلت الاستعادة: ${err.message ?: "خطأ"}")
            }
        }
    }

    fun selectGeneratorDocType(docType: PedagogicalDocType) {
        _selectedGeneratorDocType.value = docType
    }

    fun refreshGeneratorContext(
        subjectId: String,
        levelId: String,
        academicYear: String,
        query: String,
        selectedReferenceIds: Set<String> = emptySet(),
    ) {
        val ownerId = _activeTeacherId.value ?: return
        viewModelScope.launch {
            val lockedSubjectId = repository.getProfileById(ownerId)?.primarySubjectId ?: subjectId
            val guard = repository.checkVerificationGuard(
                ownerId = ownerId,
                subjectId = lockedSubjectId,
                levelId = levelId,
                academicYear = academicYear,
                selectedReferenceIds = selectedReferenceIds,
            )
            _guardResult.value = guard
            _previewChunks.value = repository.retrieveRelevantChunks(
                ownerId = ownerId,
                subjectId = lockedSubjectId,
                levelId = levelId,
                academicYear = academicYear,
                query = query,
                limit = 4,
                selectedReferenceIds = selectedReferenceIds,
            )
            if (_generatorState.value is GeneratorUiState.Error) {
                _generatorState.value = GeneratorUiState.Idle
            }
        }
    }

    fun generateDocument(
        request: GenerationRequest,
        onGenerated: (String) -> Unit,
    ) {
        val ownerId = _activeTeacherId.value ?: return
        viewModelScope.launch {
            _generatorState.value = GeneratorUiState.Generating
            val profile = repository.getProfileById(ownerId)
            val lockedSubjectId = profile?.primarySubjectId ?: request.subjectId
            val lockedSubjectName = uiState.value.subjects.firstOrNull { it.id == lockedSubjectId }?.nameAr
                ?: request.subjectName
            val effectiveMode = if (repository.aiRepository.isLiveGeminiEnabled) {
                _generationMode.value
            } else {
                GenerationMode.LOCAL_OFFLINE
            }
            val lockedRequest = request.copy(
                subjectId = lockedSubjectId,
                subjectName = lockedSubjectName,
                mode = effectiveMode,
            )
            val result = repository.generateAndSaveDocument(ownerId, lockedRequest)
            result.onSuccess { entity ->
                _generatorState.value = GeneratorUiState.Idle
                _snackbarMessage.tryEmit("تم إنشاء الوثيقة وحفظها محلياً في حسابك (إصدار v${entity.versionNumber}).")
                onGenerated(entity.id)
            }.onFailure { err ->
                _generatorState.value = GeneratorUiState.Error(err.message ?: "تعذّر التوليد.")
            }
        }
    }

    fun searchChunks(query: String, docs: List<ReferenceDocumentEntity>, chunks: List<DocumentChunkEntity>): List<RetrievedChunk> {
        if (query.isBlank()) return emptyList()
        val activeDocs = docs.filter { it.isActive }
        val activeIds = activeDocs.map { it.id }.toSet()
        return HybridRetrievalEngine.retrieve(
            query = query,
            docs = activeDocs,
            chunks = chunks.filter { it.documentId in activeIds },
            limit = 10,
        )
    }

    fun addReferenceDocument(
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
        onCreated: ((String) -> Unit)? = null,
    ) {
        val ownerId = _activeTeacherId.value ?: return
        viewModelScope.launch {
            val lockedSubjectId = repository.getProfileById(ownerId)?.primarySubjectId ?: subjectId
            val newId = repository.addReferenceDocument(
                ownerId = ownerId,
                title = title,
                subjectId = lockedSubjectId,
                levelId = levelId,
                academicYear = academicYear,
                docType = docType,
                sourceFormat = sourceFormat,
                sectionTitle = sectionTitle,
                contentText = contentText,
                pageNumber = pageNumber,
                parentDocId = parentDocId,
                versionNumber = versionNumber,
            )
            onCreated?.invoke(newId)
            _snackbarMessage.tryEmit("تمت إضافة المرجع وفهرسة مقاطعه داخل حسابك.")
        }
    }

    fun toggleReferenceActive(id: String, isActive: Boolean) {
        val ownerId = _activeTeacherId.value ?: return
        viewModelScope.launch {
            repository.toggleReferenceActive(ownerId, id, isActive)
            _snackbarMessage.tryEmit(if (isActive) "تم تفعيل المرجع في محرك RAG." else "تمت أرشفة المرجع.")
        }
    }

    fun deleteReference(id: String) {
        val ownerId = _activeTeacherId.value ?: return
        viewModelScope.launch {
            repository.deleteReference(ownerId, id)
            _snackbarMessage.tryEmit("تم حذف المرجع من المكتبة.")
        }
    }

    fun updateLessonContent(doc: PedagogicalDocumentEntity, updated: CanonicalLessonContent) {
        val ownerId = _activeTeacherId.value ?: return
        viewModelScope.launch {
            val saved = repository.updateLessonContent(ownerId, doc, updated)
            _snackbarMessage.tryEmit("تم تحديث المذكرة إلى v${saved.versionNumber} — تم تحديث بصمة التزامن.")
        }
    }

    fun updateGroupSheetContent(doc: PedagogicalDocumentEntity, updated: GroupSheetContent) {
        val ownerId = _activeTeacherId.value ?: return
        viewModelScope.launch {
            val saved = repository.updateGroupSheetContent(ownerId, doc, updated)
            _snackbarMessage.tryEmit("تم حفظ بطاقة العمل الفوجي (v${saved.versionNumber}).")
        }
    }

    fun updatePresentationContent(doc: PedagogicalDocumentEntity, updated: PresentationContent) {
        val ownerId = _activeTeacherId.value ?: return
        viewModelScope.launch {
            val saved = repository.updatePresentationContent(ownerId, doc, updated)
            _snackbarMessage.tryEmit("تم حفظ العرض التقديمي (v${saved.versionNumber}).")
        }
    }

    fun syncChildWithParent(child: PedagogicalDocumentEntity) {
        val ownerId = _activeTeacherId.value ?: return
        viewModelScope.launch {
            val ok = repository.syncChildWithParent(ownerId, child)
            _snackbarMessage.tryEmit(
                if (ok) "تمت مزامنة الوثيقة مع أحدث إصدار من المذكرة الأم."
                else "تعذرت المزامنة — تأكد من وجود المذكرة الأم.",
            )
        }
    }

    fun deleteDocument(id: String) {
        val ownerId = _activeTeacherId.value ?: return
        viewModelScope.launch {
            repository.deletePedagogicalDocument(ownerId, id)
            _snackbarMessage.tryEmit("تم حذف الوثيقة.")
        }
    }

    fun addCustomTemplate(
        name: String,
        description: String,
        docType: PedagogicalDocType,
        format: TemplateFormat,
        isShared: Boolean,
        onCreated: ((String) -> Unit)? = null,
    ) {
        val ownerId = _activeTeacherId.value ?: return
        viewModelScope.launch {
            val newId = repository.addCustomTemplate(ownerId, name, description, docType, format, isShared)
            onCreated?.invoke(newId)
            _snackbarMessage.tryEmit("تم حفظ القالب الشخصي داخل حسابك.")
        }
    }

    fun deleteCustomTemplate(id: String) {
        val ownerId = _activeTeacherId.value ?: return
        viewModelScope.launch {
            repository.deleteCustomTemplate(ownerId, id)
            _snackbarMessage.tryEmit("تم حذف القالب.")
        }
    }

    fun shareDocument(doc: PedagogicalDocumentEntity, target: String, isCommunity: Boolean) {
        val ownerId = _activeTeacherId.value ?: return
        viewModelScope.launch {
            repository.shareDocument(ownerId, doc, target, isCommunity)
            _snackbarMessage.tryEmit("تم تسجيل مشاركة الوثيقة محلياً.")
        }
    }

    fun deleteShare(id: String) {
        val ownerId = _activeTeacherId.value ?: return
        viewModelScope.launch {
            repository.deleteShare(ownerId, id)
        }
    }

    fun saveProfile(profile: ProfileEntity) {
        val ownerId = _activeTeacherId.value ?: return
        viewModelScope.launch {
            repository.saveProfile(ownerId, profile)
            refreshGeneratorContext(profile.primarySubjectId, "lvl_4m", profile.academicYear, "")
            _snackbarMessage.tryEmit("تم حفظ بيانات الأستاذ وتخصيص الواجهة لمادة التدريس.")
        }
    }

    fun resetStarterAccountData() {
        viewModelScope.launch {
            repository.resetStarterAccountData()
            refreshGeneratorContext("subj_snv", "lvl_4m", "2026-2027", "تحويلات الأغذية خلال الهضم")
            _snackbarMessage.tryEmit("تمت إعادة تحميل بيانات الحساب النموذجي (0660000000) فقط دون المساس بالحسابات الأخرى.")
        }
    }

    fun emitMessage(msg: String) {
        _snackbarMessage.tryEmit(msg)
    }

    class Factory(
        private val repository: BbmProfRepository,
        private val sessionManager: SessionManager,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return BbmProfViewModel(repository, sessionManager) as T
        }
    }
}
