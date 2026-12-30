package com.example.feature.library

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.MainUiState
import com.example.R
import com.example.core.database.CurriculumPackCatalog
import com.example.core.database.DocumentChunkEntity
import com.example.core.database.ReferenceDocumentEntity
import com.example.core.designsystem.AmiriFontFamily
import com.example.core.designsystem.BbmCard
import com.example.core.designsystem.BbmGoldDark
import com.example.core.designsystem.BbmGoldSoft
import com.example.core.designsystem.BbmNavy
import com.example.core.designsystem.BbmTeal
import com.example.core.designsystem.MetaChip
import com.example.core.designsystem.SectionHeader
import com.example.core.designsystem.StatusVerifiedBg
import com.example.core.designsystem.StatusVerifiedFg
import com.example.data.model.ReferenceDocType
import com.example.data.model.RetrievedChunk

@Composable
fun LibraryScreen(
    uiState: MainUiState,
    onSearchChunks: (String) -> List<RetrievedChunk>,
    onAddReference: (
        title: String,
        subjectId: String,
        levelId: String,
        academicYear: String,
        docType: ReferenceDocType,
        sourceFormat: String,
        sectionTitle: String,
        contentText: String,
        pageNumber: Int,
        parentDocId: String?,
        versionNumber: Int,
    ) -> Unit,
    onToggleActive: (String, Boolean) -> Unit,
    onDeleteReference: (String) -> Unit,
    onImportLevelPack: (List<String>) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val activeSubjectId = uiState.profile?.primarySubjectId ?: "subj_snv"
    val subjectNameById = remember(uiState.subjects) {
        uiState.subjects.associate { it.id to it.nameAr }
    }
    val activeSubjectName = subjectNameById[activeSubjectId]
        ?: uiState.profile?.assignedSubjectsCsv?.ifBlank { "مادتك" }
        ?: "مادتك"
    var searchQuery by remember { mutableStateOf("") }
    var selectedLevelFilter by remember { mutableStateOf<String?>(null) }
    var expandedDocId by remember { mutableStateOf<String?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }

    val filteredDocs = remember(uiState.referenceDocuments, activeSubjectId, selectedLevelFilter) {
        uiState.referenceDocuments.filter {
            it.subjectId == activeSubjectId && (selectedLevelFilter == null || it.levelId == selectedLevelFilter)
        }
    }
    val searchResults = remember(searchQuery, filteredDocs, uiState.chunks) {
        if (searchQuery.isBlank()) emptyList() else onSearchChunks(searchQuery)
    }
    val chunksByDoc = remember(uiState.chunks) {
        uiState.chunks.groupBy { it.documentId }
    }
    val levelLabelById = remember(uiState.levels) {
        uiState.levels.associate { it.id to it.shortLabel }
    }

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 88.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                SectionHeader(
                    title = "المكتبة المرجعية — $activeSubjectName",
                    subtitle = "مخصّصة حصرياً لمراجع مادتك الرسمية فقط",
                )
            }

            // Hybrid Arabic Search Bar
            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("library_search_input"),
                    placeholder = { Text("ابحث داخل مراجع مادة $activeSubjectName...") },
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = "بحث") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                )
            }

            // Locked Teaching Subject Indicator + Level Filters
            item {
                MetaChip(
                    text = "المادة المخصّصة: $activeSubjectName",
                    icon = Icons.Outlined.MenuBook,
                    containerColor = BbmTeal.copy(alpha = 0.14f),
                    contentColor = BbmNavy,
                )
                Spacer(modifier = Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = selectedLevelFilter == null,
                            onClick = { selectedLevelFilter = null },
                            label = { Text("كل المستويات") },
                            modifier = Modifier.heightIn(min = 48.dp),
                        )
                    }
                    items(uiState.levels, key = { it.id }) { lvl ->
                        FilterChip(
                            selected = selectedLevelFilter == lvl.id,
                            onClick = { selectedLevelFilter = lvl.id },
                            label = { Text(lvl.shortLabel) },
                            modifier = Modifier.heightIn(min = 48.dp),
                        )
                    }
                }
            }

            // Live RAG Chunk Search Results
            if (searchQuery.isNotBlank()) {
                item {
                    SectionHeader(
                        title = "نتائج الاسترجاع المرجعي (${searchResults.size})",
                        subtitle = "مرتبة حسب التطابق اللفظي وأولوية المنهج الرسمي",
                    )
                }
                if (searchResults.isEmpty()) {
                    item {
                        BbmCard {
                            Text(
                                text = "لا توجد مقاطع مطابقة لعبارة «$searchQuery» داخل المراجع الفعالة.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                } else {
                    items(searchResults, key = { it.chunkId }) { hit ->
                        BbmCard(
                            borderColor = BbmTeal.copy(alpha = 0.35f),
                            containerColor = MaterialTheme.colorScheme.surface,
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = hit.sectionTitle,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = BbmTeal,
                                    modifier = Modifier.weight(1f),
                                )
                                MetaChip(
                                    text = "ص ${hit.pageNumber}",
                                    containerColor = StatusVerifiedBg,
                                    contentColor = StatusVerifiedFg,
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = hit.contentText,
                                style = MaterialTheme.typography.bodyMedium.copy(fontFamily = AmiriFontFamily),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "${hit.documentTitle} • ${hit.docType.labelAr}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            // Documents List
            item {
                SectionHeader(title = "الوثائق المرجعية (${filteredDocs.size})")
            }

            if (filteredDocs.isEmpty()) {
                item {
                    val previewPainter = if (LocalInspectionMode.current) {
                        painterResource(R.drawable.img_empty_library_1798550841092)
                    } else {
                        null
                    }
                    BbmCard(modifier = Modifier.fillMaxWidth()) {
                        AsyncImage(
                            model = R.drawable.img_empty_library_1798550841092,
                            contentDescription = "مكتبة فارغة",
                            placeholder = previewPainter,
                            error = previewPainter,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(4f / 3f)
                                .clip(RoundedCornerShape(12.dp)),
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "لا توجد مراجع مفعلة في هذا التصنيف لمادة $activeSubjectName بعد. يمكنك إضافة مرجع يدوياً أو استيراد الباقة الرسمية الجاهزة.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Button(
                            onClick = {
                                val targets = selectedLevelFilter?.let { listOf(it) }
                                    ?: CurriculumPackCatalog.allLevelIds
                                onImportLevelPack(targets)
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = BbmTeal),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp),
                        ) {
                            Text(
                                text = if (selectedLevelFilter != null) {
                                    "استيراد باقة ${levelLabelById[selectedLevelFilter] ?: ""} الجاهزة"
                                } else {
                                    "استيراد باقة جميع المستويات (1م–4م)"
                                },
                            )
                        }
                    }
                }
            } else {
                items(filteredDocs, key = { it.id }) { doc ->
                    val chunks = chunksByDoc[doc.id].orEmpty()
                    ReferenceDocCard(
                        doc = doc,
                        subjectName = subjectNameById[doc.subjectId].orEmpty(),
                        levelLabel = levelLabelById[doc.levelId].orEmpty(),
                        chunks = chunks,
                        expanded = expandedDocId == doc.id,
                        onToggleExpand = {
                            expandedDocId = if (expandedDocId == doc.id) null else doc.id
                        },
                        onToggleActive = { onToggleActive(doc.id, it) },
                        onDelete = { onDeleteReference(doc.id) },
                    )
                }
            }
        }

        FloatingActionButton(
            onClick = { showAddDialog = true },
            containerColor = BbmNavy,
            contentColor = Color.White,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(16.dp)
                .testTag("add_reference_fab"),
        ) {
            Icon(Icons.Outlined.Add, contentDescription = "إضافة مرجع")
        }
    }

    if (showAddDialog) {
        AddReferenceDialog(
            uiState = uiState,
            onDismiss = { showAddDialog = false },
            onSubmit = { title, subj, lvl, year, type, format, section, text, page ->
                onAddReference(title, subj, lvl, year, type, format, section, text, page, null, 1)
                showAddDialog = false
            },
        )
    }
}

@Composable
private fun ReferenceDocCard(
    doc: ReferenceDocumentEntity,
    subjectName: String,
    levelLabel: String,
    chunks: List<DocumentChunkEntity>,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    onToggleActive: (Boolean) -> Unit,
    onDelete: () -> Unit,
) {
    val docType = ReferenceDocType.fromName(doc.docType)
    BbmCard(
        modifier = Modifier.fillMaxWidth(),
        borderColor = if (doc.isActive) MaterialTheme.colorScheme.outlineVariant else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
        containerColor = if (doc.isActive) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(if (doc.isActive) BbmNavy.copy(alpha = 0.1f) else Color.Gray.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (doc.isActive) Icons.Outlined.MenuBook else Icons.Outlined.Archive,
                    contentDescription = null,
                    tint = if (doc.isActive) BbmNavy else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(21.dp),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = doc.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MetaChip(text = docType.shortAr, containerColor = BbmNavy.copy(alpha = 0.08f), contentColor = BbmNavy)
                    MetaChip(text = "v${doc.versionNumber}")
                    MetaChip(text = levelLabel)
                    MetaChip(text = doc.academicYear)
                }
            }
            Switch(
                checked = doc.isActive,
                onCheckedChange = onToggleActive,
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "$subjectName • ${chunks.size} مقاطع مفهرسة",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (doc.parentDocId != null) {
                    MetaChip(
                        text = "إصدار محدّث",
                        icon = Icons.Outlined.CheckCircle,
                        containerColor = BbmGoldSoft,
                        contentColor = BbmGoldDark,
                    )
                }
            }
            Row {
                IconButton(onClick = onToggleExpand) {
                    Icon(
                        imageVector = if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                        contentDescription = if (expanded) "إخفاء المقاطع" else "عرض المقاطع",
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = "حذف المرجع",
                        tint = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }
        AnimatedVisibility(visible = expanded) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (chunks.isEmpty()) {
                    Text(
                        text = "لا توجد مقاطع مستخرجة لهذا المرجع.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    chunks.forEach { chunk ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                            border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text(
                                    text = "${chunk.sectionTitle} — ص ${chunk.pageNumber}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = BbmTeal,
                                    fontWeight = FontWeight.Bold,
                                )
                                Spacer(modifier = Modifier.height(3.dp))
                                Text(
                                    text = chunk.contentText,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AddReferenceDialog(
    uiState: MainUiState,
    onDismiss: () -> Unit,
    onSubmit: (
        title: String,
        subjectId: String,
        levelId: String,
        academicYear: String,
        docType: ReferenceDocType,
        sourceFormat: String,
        sectionTitle: String,
        contentText: String,
        pageNumber: Int,
    ) -> Unit,
) {
    val context = LocalContext.current
    var title by remember { mutableStateOf("") }
    val lockedSubjectId = uiState.profile?.primarySubjectId ?: uiState.subjects.firstOrNull()?.id ?: "subj_snv"
    val lockedSubjectName = uiState.subjects.firstOrNull { it.id == lockedSubjectId }?.nameAr
        ?: uiState.profile?.assignedSubjectsCsv?.ifBlank { "المادة" }
        ?: "المادة"
    var levelId by remember { mutableStateOf("lvl_4m") }
    var academicYear by remember { mutableStateOf("2026-2027") }
    var docType by remember { mutableStateOf(ReferenceDocType.TEXTBOOK) }
    var sectionTitle by remember { mutableStateOf("") }
    var contentText by remember { mutableStateOf("") }
    var pageNumberText by remember { mutableStateOf("1") }

    // Zero-permission SAF text picker
    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null && com.example.core.export.VisualSupportCatalog.isSafeExternalContentUri(context, uri)) {
            val mime = context.contentResolver.getType(uri)?.lowercase()
            val isTextMime = mime == null || mime.startsWith("text/") || mime == "application/octet-stream"
            if (isTextMime) {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { reader ->
                        val buf = CharArray(4000)
                        val read = reader.read(buf)
                        if (read > 0) String(buf, 0, read) else ""
                    }
                }.getOrNull()?.let { loaded ->
                    val cleaned = loaded.filter { ch -> ch == '\n' || ch == '\r' || ch == '\t' || ch >= ' ' }
                    if (cleaned.isNotBlank()) contentText = cleaned
                    if (title.isBlank()) {
                        val safeSegment = uri.lastPathSegment
                            ?.substringAfterLast('/')
                            ?.substringAfterLast(':')
                            ?.replace(Regex("[^\\p{L}\\p{N}._ -]"), "")
                            ?.take(24)
                            ?.ifBlank { "ملف" } ?: "ملف"
                        title = "مرجع مستورد ($safeSegment)"
                    }
                }
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("إضافة مرجع للمكتبة الدائمة", style = MaterialTheme.typography.titleMedium) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = { filePicker.launch(arrayOf("text/plain", "text/markdown")) },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Outlined.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("استيراد نص من الجهاز (TXT/MD)")
                }
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("عنوان المرجع") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text("نوع المرجع", style = MaterialTheme.typography.labelMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(ReferenceDocType.entries.take(4)) { type ->
                        FilterChip(
                            selected = docType == type,
                            onClick = { docType = type },
                            label = { Text(type.shortAr) },
                        )
                    }
                }
                Text("المستوى الدراسي", style = MaterialTheme.typography.labelMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(uiState.levels, key = { it.id }) { lvl ->
                        FilterChip(
                            selected = levelId == lvl.id,
                            onClick = { levelId = lvl.id },
                            label = { Text(lvl.shortLabel) },
                        )
                    }
                }
                MetaChip(
                    text = "المادة: $lockedSubjectName",
                    icon = Icons.Outlined.MenuBook,
                    containerColor = BbmTeal.copy(alpha = 0.14f),
                    contentColor = BbmNavy,
                )
                OutlinedTextField(
                    value = sectionTitle,
                    onValueChange = { sectionTitle = it },
                    label = { Text("عنوان المقطع / الوحدة") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = pageNumberText,
                    onValueChange = { pageNumberText = it.filter(Char::isDigit) },
                    label = { Text("رقم الصفحة") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = contentText,
                    onValueChange = { contentText = it },
                    label = { Text("النص المرجعي المفهرس (RAG)") },
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val safeTitle = title.ifBlank { "${docType.labelAr} - $academicYear" }
                    onSubmit(
                        safeTitle,
                        lockedSubjectId,
                        levelId,
                        academicYear,
                        docType,
                        "TXT",
                        sectionTitle.ifBlank { safeTitle },
                        contentText.ifBlank { "مقطع مرجعي مضاف لتفعيل حارس التحقق في التوليد." },
                        pageNumberText.toIntOrNull()?.coerceAtLeast(1) ?: 1,
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = BbmNavy),
            ) {
                Text("حفظ وفهرسة")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        },
    )
}
