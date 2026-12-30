package com.example.feature.editor

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.LibraryAdd
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import com.example.core.designsystem.BbmCard
import com.example.core.designsystem.BbmNavy
import com.example.core.designsystem.BbmTeal
import com.example.core.designsystem.MetaChip
import com.example.core.designsystem.SectionHeader
import com.example.core.designsystem.StatusReviewBg
import com.example.core.designsystem.StatusReviewFg
import com.example.core.designsystem.StatusVerifiedBg
import com.example.core.designsystem.StatusVerifiedFg
import com.example.core.export.VisualSupportCatalog
import com.example.data.model.IllustratedSupport
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

@Composable
fun VisualSupportsSection(
    supports: List<IllustratedSupport>,
    subjectId: String,
    subjectName: String,
    isGroupSheet: Boolean,
    onSupportsChanged: (List<IllustratedSupport>) -> Unit,
    onNotify: (String) -> Unit,
) {
    val context = LocalContext.current
    val subjectDiagrams = remember(subjectId) { VisualSupportCatalog.builtInLibrary(subjectId) }
    var showCatalogDialog by remember { mutableStateOf(false) }
    var editingSupport by remember { mutableStateOf<Pair<Int, IllustratedSupport>?>(null) }

    // Zero-permission Android Photo Picker for attaching exact textbook scans/photos
    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            val savedUri = copyImageToAppStorage(context, uri)
            if (savedUri != null) {
                val nextIndex = supports.size + 1
                val newItem = IllustratedSupport(
                    id = "vs_${UUID.randomUUID().toString().take(8)}",
                    title = "سند مصوّر مرفق من الكتاب المدرسي ($nextIndex)",
                    figureRef = "الوثيقة $nextIndex",
                    bookTitle = "الكتاب المدرسي لمادة $subjectName",
                    pageNumber = 1,
                    drawableKey = null,
                    localImageUri = savedUri,
                    caption = "صورة مرفقة مباشرة من الكتاب المدرسي المعتمد.",
                    isTextbookVerified = true,
                    pedagogicalHint = "اعتمد على المعطيات الظاهرة في الوثيقة لإنجاز المهمة.",
                )
                onSupportsChanged(supports + newItem)
                editingSupport = supports.size to newItem
                onNotify("تم إدراج صورة السند — يمكنك ضبط رقم الصفحة والوثيقة الآن.")
            } else {
                onNotify("تعذّر حفظ الصورة المختارة محلياً.")
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SectionHeader(
            title = "السندات المصورة (مطابقة للكتاب المدرسي)",
            subtitle = if (isGroupSheet) {
                "مخططات وصور مرفقة ببطاقة العمل الفوجي لتقصّي المتعلمين"
            } else {
                "رسومات تخطيطية ووثائق الكتاب المعتمدة في المذكرة وPDF"
            },
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedButton(
                onClick = {
                    photoPicker.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                    )
                },
                modifier = Modifier
                    .weight(1f)
                    .testTag("attach_textbook_photo_button"),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
            ) {
                Icon(Icons.Outlined.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("صورة من الكتاب", style = MaterialTheme.typography.labelMedium, maxLines = 1)
            }
            if (subjectDiagrams.isNotEmpty()) {
                OutlinedButton(
                    onClick = { showCatalogDialog = true },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("attach_builtin_diagram_button"),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                ) {
                    Icon(Icons.Outlined.LibraryAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("رسم تخطيطي جاهز", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                }
            }
        }

        if (supports.isEmpty()) {
            BbmCard(containerColor = StatusReviewBg.copy(alpha = 0.5f), borderColor = StatusReviewFg.copy(alpha = 0.3f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Outlined.Image, contentDescription = null, tint = StatusReviewFg)
                    Text(
                        text = "لا توجد سندات مصورة مرفقة بعد. أضف صورة من الكتاب المدرسي أو رسماً تخطيطياً مطابقاً للمنهاج.",
                        style = MaterialTheme.typography.bodySmall,
                        color = StatusReviewFg,
                    )
                }
            }
        } else {
            supports.forEachIndexed { idx, support ->
                VisualSupportCard(
                    support = support,
                    isGroupSheet = isGroupSheet,
                    onEdit = { editingSupport = idx to support },
                    onDelete = {
                        onSupportsChanged(supports.toMutableList().apply { removeAt(idx) })
                        onNotify("تمت إزالة السند المصوّر.")
                    },
                )
            }
        }
    }

    if (showCatalogDialog) {
        AlertDialog(
            onDismissRequest = { showCatalogDialog = false },
            title = { Text("مكتبة الرسومات المطابقة للكتاب المدرسي") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    subjectDiagrams.forEach { template ->
                        val resId = VisualSupportCatalog.drawableResFor(template.drawableKey)
                        val previewPainter = if (LocalInspectionMode.current && resId != null) {
                            painterResource(resId)
                        } else {
                            null
                        }
                        BbmCard(
                            onClick = {
                                val added = template.copy(
                                    id = "vs_${UUID.randomUUID().toString().take(8)}",
                                )
                                onSupportsChanged(supports + added)
                                showCatalogDialog = false
                                onNotify("تمت إضافة «${template.title}» (ص ${template.pageNumber}).")
                            },
                            contentPadding = PaddingValues(10.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                AsyncImage(
                                    model = resId,
                                    contentDescription = template.title,
                                    placeholder = previewPainter,
                                    error = previewPainter,
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .size(72.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(Color.White),
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(template.title, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    Text("${template.figureRef} • ص ${template.pageNumber}", style = MaterialTheme.typography.labelSmall, color = BbmTeal)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showCatalogDialog = false }) { Text("إغلاق") } },
        )
    }

    editingSupport?.let { (index, item) ->
        VisualSupportEditDialog(
            support = item,
            onDismiss = { editingSupport = null },
            onSave = { updated ->
                val list = supports.toMutableList()
                if (index in list.indices) {
                    list[index] = updated
                    onSupportsChanged(list)
                }
                editingSupport = null
            },
        )
    }
}

@Composable
private fun VisualSupportCard(
    support: IllustratedSupport,
    isGroupSheet: Boolean,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val context = LocalContext.current
    val model = remember(context, support.drawableKey, support.localImageUri) {
        VisualSupportCatalog.modelForCompose(context, support)
    }
    val localResId = VisualSupportCatalog.drawableResFor(support.drawableKey)
    val previewPainter = if (LocalInspectionMode.current && localResId != null) {
        painterResource(localResId)
    } else {
        null
    }

    BbmCard(
        modifier = Modifier.fillMaxWidth(),
        borderColor = if (support.isTextbookVerified) BbmTeal.copy(alpha = 0.35f) else StatusReviewFg.copy(alpha = 0.35f),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                color = if (support.isTextbookVerified) StatusVerifiedBg else StatusReviewBg,
                shape = RoundedCornerShape(50),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        imageVector = if (support.isTextbookVerified) Icons.Outlined.CheckCircle else Icons.Outlined.WarningAmber,
                        contentDescription = null,
                        tint = if (support.isTextbookVerified) StatusVerifiedFg else StatusReviewFg,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = if (support.isTextbookVerified) {
                            "مطابق للكتاب المدرسي • ص ${support.pageNumber}"
                        } else {
                            "يحتاج تحقق • ص ${support.pageNumber}"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (support.isTextbookVerified) StatusVerifiedFg else StatusReviewFg,
                    )
                }
            }
            Row {
                IconButton(onClick = onEdit) {
                    Icon(Icons.Outlined.Edit, contentDescription = "تعديل السند المصوّر", tint = BbmTeal)
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "إزالة السند المصوّر", tint = MaterialTheme.colorScheme.error)
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
        Text(support.title, style = MaterialTheme.typography.titleSmall, color = BbmNavy)
        Spacer(modifier = Modifier.height(4.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            MetaChip(text = support.figureRef, containerColor = BbmNavy.copy(alpha = 0.08f), contentColor = BbmNavy)
            MetaChip(text = support.bookTitle)
        }

        Spacer(modifier = Modifier.height(10.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(4f / 3f)
                .clip(RoundedCornerShape(12.dp))
                .background(Color.White)
                .padding(4.dp),
            contentAlignment = Alignment.Center,
        ) {
            AsyncImage(
                model = model,
                contentDescription = support.title,
                placeholder = previewPainter,
                error = previewPainter,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(4f / 3f),
            )
        }

        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = support.caption,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
        if (isGroupSheet && support.pedagogicalHint.isNotBlank()) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "توجيه للفوج: ${support.pedagogicalHint}",
                style = MaterialTheme.typography.labelSmall,
                color = BbmTeal,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@Composable
private fun VisualSupportEditDialog(
    support: IllustratedSupport,
    onDismiss: () -> Unit,
    onSave: (IllustratedSupport) -> Unit,
) {
    var title by remember { mutableStateOf(support.title) }
    var figureRef by remember { mutableStateOf(support.figureRef) }
    var bookTitle by remember { mutableStateOf(support.bookTitle) }
    var pageText by remember { mutableStateOf(support.pageNumber.toString()) }
    var caption by remember { mutableStateOf(support.caption) }
    var hint by remember { mutableStateOf(support.pedagogicalHint) }
    var verified by remember { mutableStateOf(support.isTextbookVerified) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("بيانات السند المصوّر ومطابقته للكتاب") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("عنوان السند") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = figureRef, onValueChange = { figureRef = it }, label = { Text("رقم الوثيقة / النشاط") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = bookTitle, onValueChange = { bookTitle = it }, label = { Text("الكتاب المدرسي") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = pageText, onValueChange = { pageText = it.filter(Char::isDigit) }, label = { Text("رقم الصفحة") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = caption, onValueChange = { caption = it }, label = { Text("الوصف العلمي أسفل السند") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = hint, onValueChange = { hint = it }, label = { Text("توجيه استثمار السند (للأفواج)") }, modifier = Modifier.fillMaxWidth())
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("مؤكد مطابقته للكتاب المدرسي", style = MaterialTheme.typography.bodySmall)
                    Switch(checked = verified, onCheckedChange = { verified = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        support.copy(
                            title = title.trim().ifBlank { support.title },
                            figureRef = figureRef.trim().ifBlank { "الوثيقة" },
                            bookTitle = bookTitle.trim().ifBlank { support.bookTitle },
                            pageNumber = pageText.toIntOrNull()?.coerceAtLeast(1) ?: support.pageNumber,
                            caption = caption.trim(),
                            pedagogicalHint = hint.trim(),
                            isTextbookVerified = verified,
                        ),
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = BbmNavy),
            ) { Text("حفظ السند") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } },
    )
}

private const val MAX_IMAGE_BYTES = 10L * 1024L * 1024L // 10 MB
private const val MAX_IMAGE_DIMENSION = 8192

private fun copyImageToAppStorage(context: Context, sourceUri: Uri): String? {
    if (!VisualSupportCatalog.isSafeExternalContentUri(context, sourceUri)) return null
    val mimeType = context.contentResolver.getType(sourceUri)?.lowercase()
    if (mimeType != null && !mimeType.startsWith("image/")) return null

    val dir = File(context.filesDir, "visual_supports").apply { mkdirs() }
    val target = File(dir, "textbook_${UUID.randomUUID().toString().take(8)}.jpg")
    return runCatching {
        context.contentResolver.openInputStream(sourceUri)?.use { input ->
            FileOutputStream(target).use { output ->
                val buffer = ByteArray(8192)
                var total = 0L
                while (true) {
                    val read = input.read(buffer)
                    if (read <= 0) break
                    total += read
                    if (total > MAX_IMAGE_BYTES) {
                        error("Image exceeds 10MB limit")
                    }
                    output.write(buffer, 0, read)
                }
            }
        } ?: return null
        if (!target.canonicalFile.path.startsWith(dir.canonicalFile.path + File.separator)) {
            target.delete()
            return null
        }
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(target.path, bounds)
        if (bounds.outWidth !in 1..MAX_IMAGE_DIMENSION || bounds.outHeight !in 1..MAX_IMAGE_DIMENSION) {
            target.delete()
            return null
        }
        Uri.fromFile(target).toString()
    }.onFailure {
        if (target.exists()) target.delete()
    }.getOrNull()
}
