package com.example.feature.generator

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.LibraryBooks
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.database.CurriculumPackCatalog
import com.example.core.database.LevelEntity
import com.example.core.database.ReferenceDocumentEntity
import com.example.core.database.TemplateEntity
import com.example.core.designsystem.BbmCard
import com.example.core.designsystem.BbmGold
import com.example.core.designsystem.BbmGoldDark
import com.example.core.designsystem.BbmNavy
import com.example.core.designsystem.BbmTeal
import com.example.core.designsystem.MetaChip
import com.example.core.designsystem.StatusMissingBg
import com.example.core.designsystem.StatusMissingFg
import com.example.core.designsystem.StatusReviewBg
import com.example.core.designsystem.StatusReviewFg
import com.example.core.designsystem.StatusVerifiedBg
import com.example.core.designsystem.StatusVerifiedFg
import com.example.core.export.VisualSupportCatalog
import com.example.data.model.PedagogicalDocType
import com.example.data.model.ReferenceDocType
import com.example.data.model.TemplateFormat
import com.example.data.model.VerificationGuardResult
import java.io.BufferedReader
import java.io.InputStreamReader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val MAX_EXTRACTED_CHARS = 8000
private const val MAX_FILENAME_CHARS = 48

private data class PendingReferenceUpload(
    val sanitizedName: String,
    val sourceFormat: String,
    val extractedText: String,
    val isBinaryFormat: Boolean,
)

private data class PendingTemplateUpload(
    val sanitizedName: String,
    val format: TemplateFormat,
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReferencesSelectorCard(
    subjectName: String,
    levelName: String,
    selectedLevelId: String,
    levels: List<LevelEntity>,
    academicYear: String,
    availableReferences: List<ReferenceDocumentEntity>,
    selectedReferenceIds: Set<String>,
    guardResult: VerificationGuardResult?,
    onToggleReference: (String) -> Unit,
    onSelectAll: () -> Unit,
    onClearAll: () -> Unit,
    onUploadReference: (
        title: String,
        targetLevelId: String,
        docType: ReferenceDocType,
        sourceFormat: String,
        sectionTitle: String,
        contentText: String,
        pageNumber: Int,
    ) -> Unit,
    onGoToLibrary: () -> Unit,
    onImportOfficialPack: () -> Unit,
    onInvalidFile: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pendingUpload by remember { mutableStateOf<PendingReferenceUpload?>(null) }

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        if (!VisualSupportCatalog.isSafeExternalContentUri(context, uri)) {
            onInvalidFile("تعذّر قبول الملف المختار. يرجى اختيار ملف عبر مستكشف الجهاز.")
            return@rememberLauncherForActivityResult
        }
        scope.launch {
            val result = withContext(Dispatchers.IO) { readPickedReference(context, uri) }
            result.onSuccess { pendingUpload = it }
                .onFailure { onInvalidFile(it.message ?: "تعذّرت قراءة ملف المرجع المختار.") }
        }
    }

    val isComplete = selectedReferenceIds.isNotEmpty() && (guardResult?.canProceed == true)
    val badgeBg = when {
        isComplete -> StatusVerifiedBg
        selectedReferenceIds.isEmpty() -> StatusMissingBg
        else -> StatusReviewBg
    }
    val badgeFg = when {
        isComplete -> StatusVerifiedFg
        selectedReferenceIds.isEmpty() -> StatusMissingFg
        else -> StatusReviewFg
    }
    val badgeText = when {
        isComplete -> "تم اختيار ${selectedReferenceIds.size}"
        selectedReferenceIds.isEmpty() -> "مطلوب"
        else -> "مراجع ناقصة"
    }

    BbmCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "1. المراجع المعتمدة (إلزامي)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = BbmNavy,
                )
                Text(
                    text = "ارفع مراجعك أو استوردها من المصادر الرسمية",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            MetaChip(
                text = badgeText,
                icon = if (isComplete) Icons.Outlined.CheckCircle else Icons.Outlined.ErrorOutline,
                containerColor = badgeBg,
                contentColor = badgeFg,
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedButton(
                onClick = {
                    filePicker.launch(
                        arrayOf(
                            "text/plain",
                            "text/markdown",
                            "application/pdf",
                            "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                        ),
                    )
                },
                border = BorderStroke(1.dp, BbmTeal),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = BbmTeal),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("generator_upload_reference_button"),
            ) {
                Icon(
                    imageVector = Icons.Outlined.UploadFile,
                    contentDescription = "رفع مرجع",
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("رفع مرجع", maxLines = 1)
            }

            OutlinedButton(
                onClick = onImportOfficialPack,
                border = BorderStroke(1.dp, BbmNavy.copy(alpha = 0.45f)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = BbmNavy),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("generator_import_official_button"),
            ) {
                Icon(
                    imageVector = Icons.Outlined.LibraryBooks,
                    contentDescription = "استيراد من المصادر الرسمية",
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("استيراد المصادر الرسمية", maxLines = 1)
            }

            if (availableReferences.isNotEmpty()) {
                val allSelected = availableReferences.all { it.id in selectedReferenceIds }
                TextButton(
                    onClick = { if (allSelected) onClearAll() else onSelectAll() },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("generator_toggle_all_refs_button"),
                ) {
                    Text(if (allSelected) "إلغاء التحديد" else "تحديد الكل")
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        if (availableReferences.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = StatusMissingBg,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "لا توجد مراجع مضافة لهذا المستوى بعد. ارفع مراجعك أو استورد المصادر الرسمية مباشرة من الأزرار أعلاه.",
                        style = MaterialTheme.typography.bodySmall,
                        color = StatusMissingFg,
                    )
                    TextButton(
                        onClick = onGoToLibrary,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("generator_open_library_button"),
                    ) {
                        Text("إدارة المكتبة المرجعية", color = StatusMissingFg)
                    }
                }
            }
        } else {
            if (selectedReferenceIds.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = StatusMissingBg,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp),
                ) {
                    Text(
                        text = "يرجى تحديد مرجع واحد على الأقل (المنهاج، التوزيع السنوي، والكتاب المدرسي) للمتابعة.",
                        style = MaterialTheme.typography.bodySmall,
                        color = StatusMissingFg,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    )
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                availableReferences.forEach { ref ->
                    val isSelected = ref.id in selectedReferenceIds
                    val refType = ReferenceDocType.fromName(ref.docType)
                    Surface(
                        onClick = { onToggleReference(ref.id) },
                        shape = RoundedCornerShape(12.dp),
                        color = if (isSelected) BbmTeal.copy(alpha = 0.08f) else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            1.dp,
                            if (isSelected) BbmTeal else MaterialTheme.colorScheme.outlineVariant,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .testTag("generator_ref_${ref.id}"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(
                                checked = isSelected,
                                onCheckedChange = null,
                                colors = CheckboxDefaults.colors(checkedColor = BbmTeal),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = ref.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = BbmNavy,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    MetaChip(
                                        text = refType.shortAr,
                                        containerColor = if (refType.requiredForGuard) {
                                            BbmGold.copy(alpha = 0.22f)
                                        } else {
                                            MaterialTheme.colorScheme.surfaceVariant
                                        },
                                        contentColor = if (refType.requiredForGuard) BbmGoldDark else BbmNavy,
                                    )
                                    MetaChip(
                                        text = "${ref.sourceFormat} • v${ref.versionNumber}",
                                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    if (ref.levelId == CurriculumPackCatalog.ALL_LEVELS_ID) {
                                        MetaChip(
                                            text = "شامل",
                                            containerColor = BbmTeal.copy(alpha = 0.14f),
                                            contentColor = BbmTeal,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    pendingUpload?.let { upload ->
        UploadReferenceDialog(
            upload = upload,
            defaultLevelId = selectedLevelId,
            levels = levels,
            onDismiss = { pendingUpload = null },
            onConfirm = { title, targetLevelId, docType, sectionTitle, contentText, pageNumber ->
                onUploadReference(title, targetLevelId, docType, upload.sourceFormat, sectionTitle, contentText, pageNumber)
                pendingUpload = null
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun UploadReferenceDialog(
    upload: PendingReferenceUpload,
    defaultLevelId: String,
    levels: List<LevelEntity>,
    onDismiss: () -> Unit,
    onConfirm: (
        title: String,
        targetLevelId: String,
        docType: ReferenceDocType,
        sectionTitle: String,
        contentText: String,
        pageNumber: Int,
    ) -> Unit,
) {
    val fileStem = upload.sanitizedName.substringBeforeLast('.').ifBlank { "مرجع" }
    var targetLevelId by remember(upload, defaultLevelId) { mutableStateOf(defaultLevelId) }
    var selectedType by remember(upload) { mutableStateOf(ReferenceDocType.CURRICULUM) }
    var customTypeText by remember(upload) { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("تحديد نوع المرجع") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                MetaChip(
                    text = "${upload.sanitizedName} • ${upload.sourceFormat}",
                    icon = Icons.Outlined.Description,
                )
                Text(
                    text = "المستوى الدراسي",
                    style = MaterialTheme.typography.labelMedium,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    FilterChip(
                        selected = targetLevelId == CurriculumPackCatalog.ALL_LEVELS_ID,
                        onClick = { targetLevelId = CurriculumPackCatalog.ALL_LEVELS_ID },
                        label = { Text("شامل لكل المستويات") },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("upload_ref_level_all_chip"),
                    )
                    levels.forEach { lvl ->
                        FilterChip(
                            selected = targetLevelId == lvl.id,
                            onClick = { targetLevelId = lvl.id },
                            label = { Text(lvl.shortLabel) },
                            modifier = Modifier.heightIn(min = 48.dp),
                        )
                    }
                }
                Text(
                    text = "اختر نوع المرجع أو اكتبه أدناه:",
                    style = MaterialTheme.typography.labelMedium,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    listOf(
                        ReferenceDocType.CURRICULUM,
                        ReferenceDocType.ANNUAL_DISTRIBUTION,
                        ReferenceDocType.TEXTBOOK,
                        ReferenceDocType.ACCOMPANYING_DOC,
                        ReferenceDocType.TEACHER_GUIDE,
                    ).forEach { type ->
                        val isPicked = customTypeText.isBlank() && selectedType == type
                        FilterChip(
                            selected = isPicked,
                            onClick = {
                                selectedType = type
                                customTypeText = ""
                            },
                            label = { Text(type.shortAr) },
                            modifier = Modifier.heightIn(min = 48.dp),
                        )
                    }
                }
                OutlinedTextField(
                    value = customTypeText,
                    onValueChange = { customTypeText = it },
                    label = { Text("أو اكتب نوع المرجع") },
                    placeholder = { Text(selectedType.labelAr) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("upload_ref_type_input"),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val resolvedType = matchReferenceType(customTypeText, selectedType)
                    val safeTitle = customTypeText.trim().ifBlank { resolvedType.labelAr }
                    val safeContent = upload.extractedText.ifBlank {
                        "مرجع رسمي مرفوع من الجهاز: $safeTitle ($fileStem - ${upload.sourceFormat})."
                    }
                    onConfirm(safeTitle, targetLevelId, resolvedType, safeTitle, safeContent, 1)
                },
                colors = ButtonDefaults.buttonColors(containerColor = BbmTeal),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("upload_ref_confirm_button"),
            ) {
                Text("حفظ واختيار")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text("إلغاء")
            }
        },
    )
}

internal fun matchReferenceType(typed: String, fallback: ReferenceDocType): ReferenceDocType {
    val q = typed.trim()
    if (q.isEmpty()) return fallback
    return when {
        q.contains("منهاج") || q.contains("منهج") -> ReferenceDocType.CURRICULUM
        q.contains("توزيع") || q.contains("تدرج") -> ReferenceDocType.ANNUAL_DISTRIBUTION
        q.contains("كتاب") -> ReferenceDocType.TEXTBOOK
        q.contains("مرافق") -> ReferenceDocType.ACCOMPANYING_DOC
        q.contains("دليل") -> ReferenceDocType.TEACHER_GUIDE
        else -> fallback
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TemplateSelectorCard(
    selectedDocType: PedagogicalDocType,
    templates: List<TemplateEntity>,
    selectedTemplateId: String?,
    onSelectTemplate: (String) -> Unit,
    onUploadTemplate: (name: String, description: String, format: TemplateFormat) -> Unit,
    onInvalidFile: (String) -> Unit,
) {
    val context = LocalContext.current
    var pendingTemplate by remember { mutableStateOf<PendingTemplateUpload?>(null) }

    val templatePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        if (!VisualSupportCatalog.isSafeExternalContentUri(context, uri)) {
            onInvalidFile("تعذّر قبول ملف النموذج المختار. يرجى اختيار ملف عبر مستكشف الجهاز.")
            return@rememberLauncherForActivityResult
        }
        val name = resolveSanitizedFileName(context, uri, fallback = "نموذج_مخصص")
        val mime = context.contentResolver.getType(uri).orEmpty().lowercase()
        val format = inferTemplateFormat(name, mime)
        pendingTemplate = PendingTemplateUpload(sanitizedName = name, format = format)
    }

    val matchingTemplates = remember(templates, selectedDocType) {
        templates.filter { it.docType == selectedDocType.name }.ifEmpty { templates }
    }
    val hasSelection = !selectedTemplateId.isNullOrBlank() && matchingTemplates.any { it.id == selectedTemplateId }

    BbmCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "2. نموذج / قالب ${selectedDocType.labelAr} (إلزامي)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = BbmNavy,
                )
                Text(
                    text = "اختر نموذجاً جاهزاً أو ارفع قالبك الخاص من الجهاز",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            MetaChip(
                text = if (hasSelection) "تم الاختيار" else "مطلوب",
                icon = if (hasSelection) Icons.Outlined.CheckCircle else Icons.Outlined.ErrorOutline,
                containerColor = if (hasSelection) StatusVerifiedBg else StatusMissingBg,
                contentColor = if (hasSelection) StatusVerifiedFg else StatusMissingFg,
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        OutlinedButton(
            onClick = {
                templatePicker.launch(
                    arrayOf(
                        "application/pdf",
                        "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                        "application/vnd.openxmlformats-officedocument.presentationml.presentation",
                        "image/*",
                        "text/plain",
                    ),
                )
            },
            border = BorderStroke(1.dp, BbmNavy),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = BbmNavy),
            modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("generator_upload_template_button"),
        ) {
            Icon(
                imageVector = Icons.Outlined.UploadFile,
                contentDescription = "رفع نموذج من الجهاز",
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text("رفع نموذج من الجهاز", maxLines = 1)
        }

        Spacer(modifier = Modifier.height(10.dp))

        if (matchingTemplates.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(StatusMissingBg, RoundedCornerShape(12.dp))
                    .padding(12.dp),
            ) {
                Text(
                    text = "لا توجد نماذج متاحة حالياً. يرجى رفع نموذج من جهازك للمتابعة.",
                    style = MaterialTheme.typography.bodySmall,
                    color = StatusMissingFg,
                )
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                matchingTemplates.forEach { tpl ->
                    val isSelected = tpl.id == selectedTemplateId
                    Surface(
                        onClick = { onSelectTemplate(tpl.id) },
                        shape = RoundedCornerShape(12.dp),
                        color = if (isSelected) BbmNavy.copy(alpha = 0.06f) else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            1.dp,
                            if (isSelected) BbmNavy else MaterialTheme.colorScheme.outlineVariant,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .testTag("generator_template_${tpl.id}"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(
                                selected = isSelected,
                                onClick = null,
                                colors = RadioButtonDefaults.colors(selectedColor = BbmNavy),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = tpl.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = BbmNavy,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (tpl.description.isNotBlank()) {
                                    Text(
                                        text = tpl.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    MetaChip(
                                        text = tpl.sourceFormat,
                                        containerColor = BbmTeal.copy(alpha = 0.14f),
                                        contentColor = BbmTeal,
                                    )
                                    MetaChip(
                                        text = if (tpl.isBuiltIn) "رسمي جاهز" else "شخصي",
                                        containerColor = if (tpl.isBuiltIn) {
                                            BbmGold.copy(alpha = 0.22f)
                                        } else {
                                            MaterialTheme.colorScheme.surfaceVariant
                                        },
                                        contentColor = if (tpl.isBuiltIn) BbmGoldDark else BbmNavy,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    pendingTemplate?.let { upload ->
        UploadTemplateDialog(
            upload = upload,
            docType = selectedDocType,
            onDismiss = { pendingTemplate = null },
            onConfirm = { name, description ->
                onUploadTemplate(name, description, upload.format)
                pendingTemplate = null
            },
        )
    }
}

@Composable
private fun UploadTemplateDialog(
    upload: PendingTemplateUpload,
    docType: PedagogicalDocType,
    onDismiss: () -> Unit,
    onConfirm: (name: String, description: String) -> Unit,
) {
    val defaultName = upload.sanitizedName.substringBeforeLast('.').ifBlank { "نموذج مخصص" }
    var name by remember(upload) { mutableStateOf(defaultName) }
    var description by remember(upload) { mutableStateOf("قالب مرفوع من جهاز الأستاذ لـ ${docType.labelAr}") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("تأكيد إضافة النموذج") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                MetaChip(
                    text = "الملف: ${upload.sanitizedName} (${upload.format.label})",
                    icon = Icons.Outlined.Description,
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("اسم النموذج") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("upload_tpl_name_input"),
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("وصف مختصر (اختياري)") },
                    minLines = 2,
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(name.trim(), description.trim()) },
                enabled = name.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = BbmNavy),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("upload_tpl_confirm_button"),
            ) {
                Text("حفظ واختيار النموذج")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text("إلغاء")
            }
        },
    )
}

private fun readPickedReference(context: Context, uri: Uri): Result<PendingReferenceUpload> = runCatching {
    val sanitizedName = resolveSanitizedFileName(context, uri, fallback = "مرجع_رسمي")
    val mime = context.contentResolver.getType(uri).orEmpty().lowercase()
    val sourceFormat = inferReferenceFormat(sanitizedName, mime)
    val isTextReadable = mime.startsWith("text/") ||
        sourceFormat == "TXT" ||
        sourceFormat == "MD"
    val extractedText = if (isTextReadable) {
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).use { reader ->
                val buf = CharArray(MAX_EXTRACTED_CHARS)
                val read = reader.read(buf)
                if (read > 0) String(buf, 0, read).trim() else ""
            }
        }.orEmpty()
    } else {
        ""
    }
    PendingReferenceUpload(
        sanitizedName = sanitizedName,
        sourceFormat = sourceFormat,
        extractedText = extractedText,
        isBinaryFormat = !isTextReadable,
    )
}

private fun resolveSanitizedFileName(context: Context, uri: Uri, fallback: String): String {
    val rawName = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0 && cursor.moveToFirst()) cursor.getString(idx) else null
        }
    }.getOrNull().orEmpty()
    val cleaned = rawName
        .replace(Regex("[^\\p{L}\\p{N}._ -]"), "")
        .trim()
        .take(MAX_FILENAME_CHARS)
    return cleaned.ifBlank { fallback }
}

private fun inferReferenceFormat(fileName: String, mime: String): String {
    val lower = fileName.lowercase()
    return when {
        mime.contains("pdf") || lower.endsWith(".pdf") -> "PDF"
        mime.contains("wordprocessingml") || lower.endsWith(".docx") -> "DOCX"
        mime.contains("markdown") || lower.endsWith(".md") -> "MD"
        else -> "TXT"
    }
}

private fun inferTemplateFormat(fileName: String, mime: String): TemplateFormat {
    val lower = fileName.lowercase()
    return when {
        mime.startsWith("image/") || lower.endsWith(".png") || lower.endsWith(".jpg") || lower.endsWith(".jpeg") -> TemplateFormat.IMAGE
        mime.contains("presentationml") || lower.endsWith(".pptx") || lower.endsWith(".ppt") -> TemplateFormat.PPTX
        mime.contains("pdf") || lower.endsWith(".pdf") -> TemplateFormat.PDF
        else -> TemplateFormat.DOCX
    }
}
