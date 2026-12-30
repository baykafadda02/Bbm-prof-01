package com.example.feature.editor

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Slideshow
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.database.PedagogicalDocumentEntity
import com.example.core.database.ProfileEntity
import com.example.core.designsystem.AmiriFontFamily
import com.example.core.designsystem.BbmCard
import com.example.core.designsystem.BbmGold
import com.example.core.designsystem.BbmNavy
import com.example.core.designsystem.BbmNavyDark
import com.example.core.designsystem.BbmTeal
import com.example.core.designsystem.MetaChip
import com.example.core.designsystem.QualityStatusPill
import com.example.core.designsystem.SampleAiNoticeBanner
import com.example.core.designsystem.StatusMissingBg
import com.example.core.designsystem.StatusMissingFg
import com.example.core.designsystem.StatusReviewBg
import com.example.core.designsystem.StatusReviewFg
import com.example.core.designsystem.StatusVerifiedBg
import com.example.core.designsystem.StatusVerifiedFg
import com.example.core.designsystem.VersionDriftBanner
import com.example.core.export.JsonCodec
import com.example.core.export.PdfExporter
import com.example.core.export.WordExporter
import com.example.data.model.CanonicalLessonContent
import com.example.data.model.GroupSheetContent
import com.example.data.model.GroupTask
import com.example.data.model.LessonStage
import com.example.data.model.PedagogicalDocType
import com.example.data.model.PresentationContent
import com.example.data.model.QualityStatus
import com.example.data.model.SlideItem
import com.example.domain.usecase.PedagogicalQualityAuditor

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorScreen(
    document: PedagogicalDocumentEntity?,
    allDocuments: List<PedagogicalDocumentEntity>,
    profile: ProfileEntity?,
    onBack: () -> Unit,
    onUpdateLesson: (PedagogicalDocumentEntity, CanonicalLessonContent) -> Unit,
    onUpdateGroupSheet: (PedagogicalDocumentEntity, GroupSheetContent) -> Unit,
    onUpdatePresentation: (PedagogicalDocumentEntity, PresentationContent) -> Unit,
    onSyncChild: (PedagogicalDocumentEntity) -> Unit,
    onShareCommunity: (PedagogicalDocumentEntity, String) -> Unit,
    onOpenSlideshow: (String) -> Unit,
    onNotify: (String) -> Unit,
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    var selectedTab by remember { mutableIntStateOf(0) }
    var editingStage by remember { mutableStateOf<Pair<Int, LessonStage>?>(null) }
    var editingTask by remember { mutableStateOf<Pair<Int, GroupTask>?>(null) }
    var editingSlide by remember { mutableStateOf<Pair<Int, SlideItem>?>(null) }
    var showShareDialog by remember { mutableStateOf(false) }

    if (document == null) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("المحرر الذكي") },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "رجوع")
                        }
                    },
                )
            },
        ) { pad ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(pad),
                contentAlignment = Alignment.Center,
            ) {
                Text("الوثيقة غير موجودة أو تم حذفها.")
            }
        }
        return
    }

    val parentMap = remember(allDocuments) { allDocuments.associateBy { it.id } }
    val isDrifted = PedagogicalQualityAuditor.isChildOutOfSync(document, parentMap)
    val driftedChildren = remember(allDocuments, document.id, document.versionNumber, document.contentHash) {
        allDocuments.filter {
            it.parentLessonId == document.id && PedagogicalQualityAuditor.isChildOutOfSync(it, parentMap)
        }
    }
    val docType = PedagogicalDocType.fromName(document.docType)
    val status = QualityStatus.fromName(document.qualityStatus)
    val qualityReport = remember(document.qualityReportJson) {
        JsonCodec.decodeQualityReport(document.qualityReportJson)
    }
    val citations = remember(document.citationsJson) {
        JsonCodec.decodeCitations(document.citationsJson)
    }
    val lessonContent = remember(document.structuredContentJson, docType) {
        if (docType == PedagogicalDocType.LESSON_PLAN) JsonCodec.decodeLesson(document.structuredContentJson) else null
    }
    val sheetContent = remember(document.structuredContentJson, docType) {
        if (docType == PedagogicalDocType.GROUP_SHEET) JsonCodec.decodeGroupSheet(document.structuredContentJson) else null
    }
    val presContent = remember(document.structuredContentJson, docType) {
        if (docType == PedagogicalDocType.PRESENTATION) JsonCodec.decodePresentation(document.structuredContentJson) else null
    }

    val tabs = listOf("التحرير", "الجودة", "المراجع", "JSON")

    Scaffold(
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = BbmNavy,
                    titleContentColor = Color.White,
                    navigationIconContentColor = Color.White,
                    actionIconContentColor = Color.White,
                ),
                title = {
                    Column {
                        Text(
                            text = document.title,
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "${docType.labelAr} • v${document.versionNumber} • #${document.contentHash}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.78f),
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("editor_back_button")) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "رجوع")
                    }
                },
                actions = {
                    IconButton(
                        onClick = { onOpenSlideshow(document.id) },
                        modifier = Modifier.testTag("editor_slideshow_button"),
                    ) {
                        Icon(Icons.Outlined.Slideshow, contentDescription = "عرض داخل القسم")
                    }
                    IconButton(
                        onClick = {
                            val res = WordExporter.exportAndShareWord(context, document, profile)
                            if (res.isSuccess) {
                                onNotify("تم إنشاء ملف Word (.docx) العربي القابل للطباعة وفتح نافذة المشاركة.")
                            } else {
                                onNotify("تعذّر تصدير Word: ${res.exceptionOrNull()?.message ?: "خطأ"}")
                            }
                        },
                        modifier = Modifier.testTag("editor_export_word_button"),
                    ) {
                        Icon(Icons.Outlined.Description, contentDescription = "تصدير Word")
                    }
                    IconButton(
                        onClick = {
                            val res = PdfExporter.exportAndSharePdf(context, document, profile)
                            if (res.isSuccess) {
                                onNotify("تم إنشاء ملف PDF العربي (RTL) وفتح نافذة المشاركة.")
                            } else {
                                onNotify("تعذّر تصدير PDF: ${res.exceptionOrNull()?.message ?: "خطأ"}")
                            }
                        },
                        modifier = Modifier.testTag("editor_export_pdf_button"),
                    ) {
                        Icon(Icons.Outlined.PictureAsPdf, contentDescription = "تصدير PDF")
                    }
                    IconButton(
                        onClick = { showShareDialog = true },
                        modifier = Modifier.testTag("editor_share_button"),
                    ) {
                        Icon(Icons.Outlined.Share, contentDescription = "مشاركة")
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            SecondaryTabRow(
                selectedTabIndex = selectedTab,
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = BbmNavy,
            ) {
                tabs.forEachIndexed { idx, label ->
                    Tab(
                        selected = selectedTab == idx,
                        onClick = { selectedTab = idx },
                        text = {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (selectedTab == idx) FontWeight.Bold else FontWeight.Normal,
                            )
                        },
                    )
                }
            }

            when (selectedTab) {
                0 -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        if (document.isSampleAiOutput) {
                            item { SampleAiNoticeBanner() }
                        }

                        if (isDrifted) {
                            val parent = document.parentLessonId?.let { parentMap[it] }
                            item {
                                VersionDriftBanner(
                                    message = "هذه الوثيقة مرتبطة بالإصدار v${document.sourceLessonVersion ?: 1} من المذكرة الأم (الحالي v${parent?.versionNumber ?: 2}).",
                                    onSyncClick = { onSyncChild(document) },
                                )
                            }
                        }

                        if (driftedChildren.isNotEmpty()) {
                            item {
                                VersionDriftBanner(
                                    message = "توجد ${driftedChildren.size} وثائق مرتبطة (عمل فوجي / عرض) أقدم من إصدار هذه المذكرة v${document.versionNumber}.",
                                    actionLabel = "مزامنة الكل",
                                    onSyncClick = { driftedChildren.forEach(onSyncChild) },
                                )
                            }
                        }

                        // Summary strip
                        item {
                            BbmCard {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        MetaChip(text = "${document.durationMinutes} د")
                                        MetaChip(text = "v${document.versionNumber}")
                                        qualityReport?.let {
                                            MetaChip(text = "الجودة ${it.scorePercent}%")
                                        }
                                    }
                                    QualityStatusPill(status = status)
                                }
                                Spacer(modifier = Modifier.height(10.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Button(
                                        onClick = { onOpenSlideshow(document.id) },
                                        colors = ButtonDefaults.buttonColors(containerColor = BbmTeal),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                        modifier = Modifier
                                            .weight(1.2f)
                                            .heightIn(min = 48.dp)
                                            .testTag("editor_present_action"),
                                    ) {
                                        Icon(Icons.Outlined.Slideshow, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("عرض القسم", maxLines = 1)
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            val res = WordExporter.exportAndShareWord(context, document, profile)
                                            if (res.isSuccess) {
                                                onNotify("تم إنشاء ملف Word (.docx) العربي القابل للطباعة وفتح نافذة المشاركة.")
                                            } else {
                                                onNotify("تعذّر تصدير Word: ${res.exceptionOrNull()?.message ?: "خطأ"}")
                                            }
                                        },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("editor_word_action"),
                                    ) {
                                        Icon(Icons.Outlined.Description, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Word", maxLines = 1)
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            val res = PdfExporter.exportAndSharePdf(context, document, profile)
                                            if (res.isSuccess) {
                                                onNotify("تم إنشاء ملف PDF العربي (RTL) وفتح نافذة المشاركة.")
                                            } else {
                                                onNotify("تعذّر تصدير PDF: ${res.exceptionOrNull()?.message ?: "خطأ"}")
                                            }
                                        },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp),
                                    ) {
                                        Icon(Icons.Outlined.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("PDF", maxLines = 1)
                                    }
                                }
                            }
                        }

                        // Type-specific Editable Cards
                        if (lessonContent != null) {
                            item {
                                BbmCard {
                                    Text("الكفاءة الختامية", style = MaterialTheme.typography.labelMedium, color = BbmTeal, fontWeight = FontWeight.Bold)
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(lessonContent.finalCompetence, style = MaterialTheme.typography.bodyMedium)
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Text("وضعية الانطلاق", style = MaterialTheme.typography.labelMedium, color = BbmTeal, fontWeight = FontWeight.Bold)
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(lessonContent.problemSituation, style = MaterialTheme.typography.bodyMedium.copy(fontFamily = AmiriFontFamily))
                                }
                            }
                            item {
                                VisualSupportsSection(
                                    supports = lessonContent.visualSupports,
                                    subjectId = document.subjectId,
                                    subjectName = lessonContent.subjectName,
                                    isGroupSheet = false,
                                    onSupportsChanged = { updatedSupports ->
                                        onUpdateLesson(document, lessonContent.copy(visualSupports = updatedSupports))
                                    },
                                    onNotify = onNotify,
                                )
                            }
                            itemsIndexed(lessonContent.stages, key = { i, s -> "${s.id}_$i" }) { idx, stage ->
                                BbmCard(
                                    modifier = Modifier.fillMaxWidth(),
                                    borderColor = MaterialTheme.colorScheme.outlineVariant,
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "${idx + 1}. ${stage.title}",
                                                style = MaterialTheme.typography.titleSmall,
                                                color = BbmNavy,
                                            )
                                            MetaChip(text = "${stage.durationMinutes} دقيقة", containerColor = BbmTeal.copy(alpha = 0.1f), contentColor = BbmTeal)
                                        }
                                        IconButton(
                                            onClick = { editingStage = idx to stage },
                                            modifier = Modifier.testTag("edit_stage_$idx"),
                                        ) {
                                            Icon(Icons.Outlined.Edit, contentDescription = "تعديل المرحلة", tint = BbmTeal)
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text("نشاط الأستاذ: ${stage.teacherActivity}", style = MaterialTheme.typography.bodySmall)
                                    Spacer(modifier = Modifier.height(3.dp))
                                    Text("نشاط المتعلم: ${stage.learnerActivity}", style = MaterialTheme.typography.bodySmall)
                                    Spacer(modifier = Modifier.height(3.dp))
                                    Text(
                                        text = "المؤشر: ${stage.evaluationIndicator}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            item {
                                BbmCard(containerColor = BbmNavy.copy(alpha = 0.05f)) {
                                    Text("الحوصلة التركيبية (الإرساء)", style = MaterialTheme.typography.labelMedium, color = BbmNavy, fontWeight = FontWeight.Bold)
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(lessonContent.institutionalSummary, style = MaterialTheme.typography.bodyMedium.copy(fontFamily = AmiriFontFamily))
                                }
                            }
                        }

                        if (sheetContent != null) {
                            item {
                                BbmCard {
                                    Text("السياق المقدم للأفواج", style = MaterialTheme.typography.labelMedium, color = BbmTeal, fontWeight = FontWeight.Bold)
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(sheetContent.contextSituation, style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                            item {
                                VisualSupportsSection(
                                    supports = sheetContent.visualSupports,
                                    subjectId = document.subjectId,
                                    subjectName = profile?.assignedSubjectsCsv?.ifBlank { "المادة" } ?: "المادة",
                                    isGroupSheet = true,
                                    onSupportsChanged = { updatedSupports ->
                                        onUpdateGroupSheet(document, sheetContent.copy(visualSupports = updatedSupports))
                                    },
                                    onNotify = onNotify,
                                )
                            }
                            itemsIndexed(sheetContent.tasks, key = { i, t -> "${t.id}_$i" }) { idx, task ->
                                BbmCard {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(task.label, style = MaterialTheme.typography.titleSmall, color = BbmNavy)
                                            MetaChip(text = "${task.timeMinutes} د")
                                        }
                                        IconButton(onClick = { editingTask = idx to task }) {
                                            Icon(Icons.Outlined.Edit, contentDescription = "تعديل المهمة", tint = BbmTeal)
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(task.instructions, style = MaterialTheme.typography.bodySmall)
                                    Spacer(modifier = Modifier.height(3.dp))
                                    Text("السند: ${task.documentSupport}", style = MaterialTheme.typography.labelSmall, color = BbmTeal)
                                    Text("المنتوج: ${task.expectedOutputFormat}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            item {
                                BbmCard(containerColor = StatusVerifiedBg.copy(alpha = 0.55f)) {
                                    Text("توجيهات مساعدة (دون كشف الخلاصة)", style = MaterialTheme.typography.labelMedium, color = StatusVerifiedFg, fontWeight = FontWeight.Bold)
                                    Spacer(modifier = Modifier.height(4.dp))
                                    sheetContent.hintsWithoutConclusion.forEach { hint ->
                                        Text("• $hint", style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            }
                        }

                        if (presContent != null) {
                            itemsIndexed(presContent.slides, key = { i, s -> "${s.slideNumber}_$i" }) { idx, slide ->
                                BbmCard {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = "شريحة ${slide.slideNumber}: ${slide.title}",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = BbmNavy,
                                            modifier = Modifier.weight(1f),
                                        )
                                        IconButton(onClick = { editingSlide = idx to slide }) {
                                            Icon(Icons.Outlined.Edit, contentDescription = "تعديل الشريحة", tint = BbmTeal)
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    slide.bulletPoints.forEach { point ->
                                        Text("• $point", style = MaterialTheme.typography.bodySmall)
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text("المقترح البصري: ${slide.visualSuggestion}", style = MaterialTheme.typography.labelSmall, color = BbmTeal)
                                }
                            }
                        }
                    }
                }

                // Tab 1: Quality Report
                1 -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        val report = qualityReport
                        if (report != null) {
                            item {
                                BbmCard {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column {
                                            Text("نتيجة فحص الجودة البيداغوجية", style = MaterialTheme.typography.titleSmall)
                                            Text(
                                                text = "${report.scorePercent}% • ${report.totalMinutes}/${report.expectedMinutes} دقيقة",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        QualityStatusPill(status = QualityStatus.fromName(report.overallStatus))
                                    }
                                    Spacer(modifier = Modifier.height(10.dp))
                                    LinearProgressIndicator(
                                        progress = { (report.scorePercent / 100f).coerceIn(0f, 1f) },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(8.dp)
                                            .clip(RoundedCornerShape(50)),
                                        color = if (report.scorePercent >= 80) StatusVerifiedFg else BbmGold,
                                    )
                                }
                            }
                            itemsIndexed(report.checks) { _, check ->
                                val checkStatus = QualityStatus.fromName(check.status)
                                val (icon, fg, bg) = when (checkStatus) {
                                    QualityStatus.VERIFIED -> Triple(Icons.Outlined.CheckCircle, StatusVerifiedFg, StatusVerifiedBg)
                                    QualityStatus.NEEDS_REVIEW -> Triple(Icons.Outlined.WarningAmber, StatusReviewFg, StatusReviewBg)
                                    QualityStatus.MISSING_REFERENCE -> Triple(Icons.Outlined.ErrorOutline, StatusMissingFg, StatusMissingBg)
                                }
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(14.dp),
                                    color = bg.copy(alpha = 0.55f),
                                    border = BorderStroke(1.dp, fg.copy(alpha = 0.25f)),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(14.dp),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalAlignment = Alignment.Top,
                                    ) {
                                        Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(20.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(check.label, style = MaterialTheme.typography.titleSmall, color = fg)
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text(check.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Tab 2: Citations
                2 -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (citations.isEmpty()) {
                            item {
                                BbmCard { Text("لا توجد إحالات مرجعية مرفقة بهذه الوثيقة.") }
                            }
                        } else {
                            itemsIndexed(citations) { _, cite ->
                                BbmCard {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = cite.docTitle,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = BbmNavy,
                                            modifier = Modifier.weight(1f),
                                        )
                                        MetaChip(
                                            text = "ص ${cite.pageNumber}",
                                            containerColor = StatusVerifiedBg,
                                            contentColor = StatusVerifiedFg,
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(cite.docType, style = MaterialTheme.typography.labelSmall, color = BbmTeal)
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = cite.excerpt,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontFamily = AmiriFontFamily),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }

                // Tab 3: Canonical JSON Schema Inspector
                3 -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("التمثيل الوسيط الموحد (Canonical JSON)", style = MaterialTheme.typography.titleSmall)
                            Button(
                                onClick = {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    cm.setPrimaryClip(ClipData.newPlainText("bbm-prof-json", document.structuredContentJson))
                                    onNotify("تم نسخ مخطط JSON الموحد إلى الحافظة.")
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = BbmTeal),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            ) {
                                Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("نسخ", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f),
                                shape = RoundedCornerShape(14.dp),
                                color = BbmNavyDark,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .verticalScroll(rememberScrollState())
                                        .horizontalScroll(rememberScrollState())
                                        .padding(14.dp),
                                ) {
                                    Text(
                                        text = document.structuredContentJson,
                                        color = Color(0xFFD5F5EE),
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 11.5.sp,
                                        lineHeight = 17.sp,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Surgical Stage Edit Dialog
    editingStage?.let { (index, stage) ->
        if (lessonContent != null) {
            StageEditDialog(
                stage = stage,
                onDismiss = { editingStage = null },
                onSave = { updatedStage ->
                    val nextStages = lessonContent.stages.toMutableList().apply { set(index, updatedStage) }
                    onUpdateLesson(document, lessonContent.copy(stages = nextStages))
                    editingStage = null
                },
            )
        }
    }

    editingTask?.let { (index, task) ->
        if (sheetContent != null) {
            TaskEditDialog(
                task = task,
                onDismiss = { editingTask = null },
                onSave = { updatedTask ->
                    val nextTasks = sheetContent.tasks.toMutableList().apply { set(index, updatedTask) }
                    onUpdateGroupSheet(document, sheetContent.copy(tasks = nextTasks))
                    editingTask = null
                },
            )
        }
    }

    editingSlide?.let { (index, slide) ->
        if (presContent != null) {
            SlideEditDialog(
                slide = slide,
                onDismiss = { editingSlide = null },
                onSave = { updatedSlide ->
                    val nextSlides = presContent.slides.toMutableList().apply { set(index, updatedSlide) }
                    onUpdatePresentation(document, presContent.copy(slides = nextSlides))
                    editingSlide = null
                },
            )
        }
    }

    if (showShareDialog) {
        var target by remember { mutableStateOf("مجتمع أساتذة العلوم الطبيعية — ولاية برج باجي مختار") }
        AlertDialog(
            onDismissRequest = { showShareDialog = false },
            title = { Text("تسجيل مشاركة الوثيقة") },
            text = {
                OutlinedTextField(
                    value = target,
                    onValueChange = { target = it },
                    label = { Text("المجموعة أو الأستاذ المستهدف") },
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onShareCommunity(document, target)
                        showShareDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = BbmNavy),
                ) {
                    Text("مشاركة محلية")
                }
            },
            dismissButton = { TextButton(onClick = { showShareDialog = false }) { Text("إلغاء") } },
        )
    }
}

@Composable
private fun StageEditDialog(
    stage: LessonStage,
    onDismiss: () -> Unit,
    onSave: (LessonStage) -> Unit,
) {
    var title by remember { mutableStateOf(stage.title) }
    var duration by remember { mutableStateOf(stage.durationMinutes.toString()) }
    var teacher by remember { mutableStateOf(stage.teacherActivity) }
    var learner by remember { mutableStateOf(stage.learnerActivity) }
    var indicator by remember { mutableStateOf(stage.evaluationIndicator) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("تعديل المرحلة موضعياً") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("عنوان المرحلة") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = duration, onValueChange = { duration = it.filter(Char::isDigit) }, label = { Text("المدة (دقيقة)") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = teacher, onValueChange = { teacher = it }, label = { Text("نشاط الأستاذ") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = learner, onValueChange = { learner = it }, label = { Text("نشاط المتعلم") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = indicator, onValueChange = { indicator = it }, label = { Text("مؤشر التقويم") }, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        stage.copy(
                            title = title.trim().ifBlank { stage.title },
                            durationMinutes = duration.toIntOrNull()?.coerceIn(1, 120) ?: stage.durationMinutes,
                            teacherActivity = teacher.trim(),
                            learnerActivity = learner.trim(),
                            evaluationIndicator = indicator.trim(),
                        ),
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = BbmNavy),
                modifier = Modifier.testTag("save_stage_edit_button"),
            ) { Text("حفظ ورفع الإصدار") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } },
    )
}

@Composable
private fun TaskEditDialog(
    task: GroupTask,
    onDismiss: () -> Unit,
    onSave: (GroupTask) -> Unit,
) {
    var label by remember { mutableStateOf(task.label) }
    var instructions by remember { mutableStateOf(task.instructions) }
    var support by remember { mutableStateOf(task.documentSupport) }
    var time by remember { mutableStateOf(task.timeMinutes.toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("تعديل مهمة الفوج") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(value = label, onValueChange = { label = it }, label = { Text("عنوان المهمة") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = time, onValueChange = { time = it.filter(Char::isDigit) }, label = { Text("المدة (دقيقة)") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = instructions, onValueChange = { instructions = it }, label = { Text("التعليمة") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = support, onValueChange = { support = it }, label = { Text("السند المرفق") }, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        task.copy(
                            label = label.trim().ifBlank { task.label },
                            instructions = instructions.trim(),
                            documentSupport = support.trim(),
                            timeMinutes = time.toIntOrNull()?.coerceIn(1, 60) ?: task.timeMinutes,
                        ),
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = BbmNavy),
            ) { Text("حفظ") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } },
    )
}

@Composable
private fun SlideEditDialog(
    slide: SlideItem,
    onDismiss: () -> Unit,
    onSave: (SlideItem) -> Unit,
) {
    var title by remember { mutableStateOf(slide.title) }
    var bullets by remember { mutableStateOf(slide.bulletPoints.joinToString("\n")) }
    var visual by remember { mutableStateOf(slide.visualSuggestion) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("تعديل الشريحة ${slide.slideNumber}") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("عنوان الشريحة") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = bullets, onValueChange = { bullets = it }, label = { Text("النقاط (سطر لكل نقطة)") }, minLines = 3, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = visual, onValueChange = { visual = it }, label = { Text("المقترح البصري") }, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        slide.copy(
                            title = title.trim().ifBlank { slide.title },
                            bulletPoints = bullets.lines().map { it.trim() }.filter { it.isNotEmpty() },
                            visualSuggestion = visual.trim(),
                        ),
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = BbmNavy),
            ) { Text("حفظ") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } },
    )
}
