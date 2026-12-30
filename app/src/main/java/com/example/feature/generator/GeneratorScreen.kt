package com.example.feature.generator

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Slideshow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.GeneratorUiState
import com.example.MainUiState
import com.example.core.database.CurriculumPackCatalog
import com.example.core.designsystem.BbmCard
import com.example.core.designsystem.BbmNavy
import com.example.core.designsystem.BbmTeal
import com.example.core.designsystem.MetaChip
import com.example.core.designsystem.SectionHeader
import com.example.core.designsystem.StatusMissingBg
import com.example.core.designsystem.StatusMissingFg
import com.example.core.designsystem.StatusVerifiedBg
import com.example.core.designsystem.StatusVerifiedFg
import com.example.core.export.VisualSupportCatalog
import com.example.data.model.GenerationMode
import com.example.data.model.GenerationRequest
import com.example.data.model.PedagogicalDocType
import com.example.data.model.RetrievedChunk
import com.example.data.model.VerificationGuardResult

@Composable
fun GeneratorScreen(
    uiState: MainUiState,
    selectedDocType: PedagogicalDocType,
    generationMode: GenerationMode,
    guardResult: VerificationGuardResult?,
    previewChunks: List<RetrievedChunk>,
    generatorState: GeneratorUiState,
    onSelectDocType: (PedagogicalDocType) -> Unit,
    onSelectMode: (GenerationMode) -> Unit,
    onRefreshContext: (subjectId: String, levelId: String, year: String, query: String) -> Unit,
    onGenerate: (GenerationRequest) -> Unit,
    onGoToLibrary: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val selectedSubjectId = uiState.profile?.primarySubjectId ?: "subj_snv"
    var selectedLevelId by remember { mutableStateOf("lvl_4m") }
    val subjectSuggestions = remember(selectedSubjectId, selectedLevelId) {
        CurriculumPackCatalog.suggestionsFor(selectedSubjectId, selectedLevelId)
    }
    var academicYear by remember(uiState.profile?.academicYear) {
        mutableStateOf(uiState.profile?.academicYear ?: "2026-2027")
    }
    var learningResource by remember(selectedSubjectId, selectedLevelId) {
        mutableStateOf(subjectSuggestions.firstOrNull().orEmpty())
    }
    var durationMinutes by remember { mutableIntStateOf(60) }
    var parentLessonId by remember { mutableStateOf<String?>(null) }
    var teacherNotes by remember { mutableStateOf("") }

    val lessonPlans = remember(uiState.pedagogicalDocuments, selectedSubjectId) {
        uiState.pedagogicalDocuments.filter {
            it.subjectId == selectedSubjectId && it.docType == PedagogicalDocType.LESSON_PLAN.name
        }
    }

    LaunchedEffect(selectedSubjectId, selectedLevelId, academicYear, learningResource) {
        onRefreshContext(selectedSubjectId, selectedLevelId, academicYear, learningResource)
    }

    val subjectName = uiState.subjects.firstOrNull { it.id == selectedSubjectId }?.nameAr
        ?: uiState.profile?.assignedSubjectsCsv?.ifBlank { "المادة" }
        ?: "المادة"
    val levelName = uiState.levels.firstOrNull { it.id == selectedLevelId }?.nameAr ?: "الرابعة متوسط"
    val canGenerate = (guardResult?.canProceed == true) &&
        learningResource.isNotBlank() &&
        generatorState !is GeneratorUiState.Generating

    fun buildRequest(overrideMode: GenerationMode = generationMode) = GenerationRequest(
        subjectId = selectedSubjectId,
        subjectName = subjectName,
        levelId = selectedLevelId,
        levelName = levelName,
        academicYear = academicYear,
        docType = selectedDocType,
        learningResource = learningResource.trim(),
        durationMinutes = durationMinutes,
        parentLessonId = parentLessonId,
        teacherNotes = teacherNotes.trim(),
        mode = overrideMode,
    )

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            SectionHeader(
                title = "توليد وثيقة بيداغوجية",
                subtitle = if (uiState.isLiveGeminiEnabled) {
                    "وضع مزدوج: سحابي عبر Gemini أو محلي بلا إنترنت"
                } else {
                    "توليد محلي سريع وموثّق بلا إنترنت"
                },
            )
        }

        // Dual Mode Switcher (Cloud Gemini vs Local Offline)
        item {
            val isCloudReady = uiState.isLiveGeminiEnabled
            BbmCard {
                Text("محرك التوليد المختار", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = BbmNavy)
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    GenerationMode.entries.forEach { mode ->
                        val isCloudMode = mode == GenerationMode.CLOUD_GEMINI
                        val isAvailable = !isCloudMode || isCloudReady
                        val selected = generationMode == mode && isAvailable
                        val icon = if (isCloudMode) Icons.Outlined.CloudDone else Icons.Outlined.CloudOff
                        Surface(
                            onClick = { if (isAvailable) onSelectMode(mode) },
                            enabled = isAvailable,
                            shape = RoundedCornerShape(12.dp),
                            color = when {
                                selected -> BbmTeal
                                !isAvailable -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f)
                                else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                            },
                            border = BorderStroke(
                                1.dp,
                                if (selected) BbmTeal else MaterialTheme.colorScheme.outlineVariant,
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("gen_mode_${mode.name.lowercase()}"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                            ) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = mode.labelAr,
                                    tint = when {
                                        selected -> Color.White
                                        !isAvailable -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                                        else -> BbmNavy
                                    },
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (!isAvailable) "سحابي (غير مفعّل)" else mode.shortAr,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = when {
                                        selected -> Color.White
                                        !isAvailable -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                                        else -> BbmNavy
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = when {
                        !isCloudReady -> "يعمل التوليد في هذا الإصدار عبر المحرك المحلي بلا إنترنت استناداً إلى مراجعك الرسمية وكتالوج المنهاج."
                        generationMode == GenerationMode.CLOUD_GEMINI -> "توليد ذكي حي عبر Firebase AI Logic (Gemini) مقيّد بمقاطع مكتبتك الرسمية."
                        else -> "توليد فوري محلي دون حاجة للإنترنت باستخدام مراجعك المهيكلة وكتالوج المنهاج."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // Document Type Selector
        item {
            Text("نوع الوثيقة المطلوبة", style = MaterialTheme.typography.labelLarge)
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                PedagogicalDocType.entries.forEach { type ->
                    val selected = selectedDocType == type
                    val icon = when (type) {
                        PedagogicalDocType.LESSON_PLAN -> Icons.Outlined.Description
                        PedagogicalDocType.GROUP_SHEET -> Icons.Outlined.Groups
                        PedagogicalDocType.PRESENTATION -> Icons.Outlined.Slideshow
                    }
                    Surface(
                        onClick = { onSelectDocType(type) },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 56.dp)
                            .testTag("gen_type_${type.name.lowercase()}"),
                        shape = RoundedCornerShape(14.dp),
                        color = if (selected) BbmNavy else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            1.dp,
                            if (selected) BbmNavy else MaterialTheme.colorScheme.outlineVariant,
                        ),
                    ) {
                        Column(
                            modifier = Modifier.padding(vertical = 12.dp, horizontal = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = type.labelAr,
                                tint = if (selected) Color.White else BbmNavy,
                                modifier = Modifier.size(20.dp),
                            )
                            Text(
                                text = when (type) {
                                    PedagogicalDocType.LESSON_PLAN -> "مذكرة"
                                    PedagogicalDocType.GROUP_SHEET -> "عمل فوجي"
                                    PedagogicalDocType.PRESENTATION -> "عرض"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }

        // Locked Subject & Level Selector
        item {
            BbmCard {
                Text("المادة المخصّصة لحسابك", style = MaterialTheme.typography.labelMedium)
                Spacer(modifier = Modifier.height(6.dp))
                MetaChip(
                    text = subjectName,
                    icon = Icons.Outlined.Description,
                    containerColor = BbmTeal.copy(alpha = 0.14f),
                    contentColor = BbmNavy,
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text("المستوى الدراسي", style = MaterialTheme.typography.labelMedium)
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    uiState.levels.forEach { lvl ->
                        FilterChip(
                            selected = selectedLevelId == lvl.id,
                            onClick = { selectedLevelId = lvl.id },
                            label = { Text(lvl.shortLabel) },
                            modifier = Modifier.heightIn(min = 48.dp),
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text("مدة الحصة", style = MaterialTheme.typography.labelMedium)
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(20, 45, 60, 90).forEach { mins ->
                        FilterChip(
                            selected = durationMinutes == mins,
                            onClick = { durationMinutes = mins },
                            label = { Text("$mins د") },
                            modifier = Modifier.heightIn(min = 48.dp),
                        )
                    }
                }
            }
        }

        // Verification Guard Status Banner
        item {
            val guard = guardResult
            if (guard != null) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = if (guard.canProceed) StatusVerifiedBg else StatusMissingBg,
                    border = BorderStroke(
                        1.dp,
                        if (guard.canProceed) StatusVerifiedFg.copy(alpha = 0.3f) else StatusMissingFg.copy(alpha = 0.4f),
                    ),
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = if (guard.canProceed) Icons.Outlined.CheckCircle else Icons.Outlined.ErrorOutline,
                                contentDescription = null,
                                tint = if (guard.canProceed) StatusVerifiedFg else StatusMissingFg,
                                modifier = Modifier.size(20.dp),
                            )
                            Text(
                                text = if (guard.canProceed) "حارس المراجع: مكتمل وجاهز" else "حارس المراجع: أوقف التوليد",
                                style = MaterialTheme.typography.titleSmall,
                                color = if (guard.canProceed) StatusVerifiedFg else StatusMissingFg,
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = guard.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (guard.canProceed) StatusVerifiedFg else StatusMissingFg,
                        )
                        if (!guard.canProceed) {
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedButton(
                                onClick = onGoToLibrary,
                                border = BorderStroke(1.dp, StatusMissingFg),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = StatusMissingFg),
                                modifier = Modifier.heightIn(min = 48.dp),
                            ) {
                                Text("أضف المراجع الناقصة أو استورد الباقة في المكتبة")
                            }
                        }
                    }
                }
            }
        }

        // Learning Resource Input + Level-aware Quick Suggestions
        item {
            BbmCard {
                OutlinedTextField(
                    value = learningResource,
                    onValueChange = { learningResource = it },
                    label = { Text("المورد التعلمي / عنوان الحصة") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("generator_resource_input"),
                )
                if (subjectSuggestions.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "مقترحات ($subjectName — $levelName)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(subjectSuggestions) { suggestion ->
                            FilterChip(
                                selected = learningResource == suggestion,
                                onClick = { learningResource = suggestion },
                                label = { Text(suggestion, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                modifier = Modifier.heightIn(min = 48.dp),
                            )
                        }
                    }
                }
                if (selectedDocType != PedagogicalDocType.LESSON_PLAN && lessonPlans.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Outlined.Link, contentDescription = null, tint = BbmTeal, modifier = Modifier.size(16.dp))
                        Text("ربط بمذكرة أم (لتتبع تزامن الإصدارات)", style = MaterialTheme.typography.labelMedium)
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        item {
                            FilterChip(
                                selected = parentLessonId == null,
                                onClick = { parentLessonId = null },
                                label = { Text("مستقلة") },
                                modifier = Modifier.heightIn(min = 48.dp),
                            )
                        }
                        items(lessonPlans, key = { it.id }) { lp ->
                            FilterChip(
                                selected = parentLessonId == lp.id,
                                onClick = { parentLessonId = lp.id },
                                label = { Text("${lp.learningResource.take(20)} (v${lp.versionNumber})") },
                                modifier = Modifier.heightIn(min = 48.dp),
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = teacherNotes,
                    onValueChange = { teacherNotes = it },
                    label = { Text("توجيهات إضافية للأستاذ (اختياري)") },
                    minLines = 2,
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        // Retrieved RAG Context Preview
        if (previewChunks.isNotEmpty()) {
            item {
                SectionHeader(
                    title = "المقاطع المرجعية المسترجعة (${previewChunks.size})",
                    subtitle = "ستُحقن هذه المقاطع وتُوثَّق أرقام صفحاتها في المخطط الموحد",
                )
                Spacer(modifier = Modifier.height(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    previewChunks.forEach { chunk ->
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = chunk.sectionTitle,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = BbmTeal,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.weight(1f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    MetaChip(text = "${chunk.docType.shortAr} ص ${chunk.pageNumber}")
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = chunk.contentText,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Textbook-aligned Visual Supports Preview (strictly scoped to subject)
        if (selectedDocType != PedagogicalDocType.PRESENTATION) {
            val suggestedVisuals = VisualSupportCatalog.suggestForTopic(
                topic = learningResource,
                subjectId = selectedSubjectId,
                forGroupSheet = selectedDocType == PedagogicalDocType.GROUP_SHEET,
            )
            if (suggestedVisuals.isNotEmpty()) {
                item {
                    SectionHeader(
                        title = "السندات المصورة المرفقة (${suggestedVisuals.size})",
                        subtitle = "مطابقة للكتاب المدرسي وسيتم إدراجها تلقائياً في الملفات",
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        suggestedVisuals.forEach { vs ->
                            val resId = VisualSupportCatalog.drawableResFor(vs.drawableKey)
                            val previewPainter = if (LocalInspectionMode.current && resId != null) {
                                painterResource(resId)
                            } else {
                                null
                            }
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, BbmTeal.copy(alpha = 0.35f)),
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    AsyncImage(
                                        model = resId,
                                        contentDescription = vs.title,
                                        placeholder = previewPainter,
                                        error = previewPainter,
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier
                                            .size(72.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(Color.White),
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = vs.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = "${vs.figureRef} • ${vs.bookTitle} (ص ${vs.pageNumber})",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = BbmTeal,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Transparent Error notice + quick local switch if Cloud fails
        if (generatorState is GeneratorUiState.Error) {
            item {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = StatusMissingBg,
                    border = BorderStroke(1.dp, StatusMissingFg.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = generatorState.message,
                            color = StatusMissingFg,
                            style = MaterialTheme.typography.bodySmall,
                        )
                        if (generationMode == GenerationMode.CLOUD_GEMINI && guardResult?.canProceed == true) {
                            OutlinedButton(
                                onClick = {
                                    onSelectMode(GenerationMode.LOCAL_OFFLINE)
                                    onGenerate(buildRequest(GenerationMode.LOCAL_OFFLINE))
                                },
                                border = BorderStroke(1.dp, StatusMissingFg),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = StatusMissingFg),
                                modifier = Modifier.heightIn(min = 48.dp),
                            ) {
                                Icon(Icons.Outlined.CloudOff, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("التبديل للمحرك المحلي وإعادة المحاولة")
                            }
                        }
                    }
                }
            }
        }

        // Generate Action Button
        item {
            Button(
                onClick = { onGenerate(buildRequest()) },
                enabled = canGenerate,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (generationMode == GenerationMode.CLOUD_GEMINI) BbmNavy else BbmTeal,
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("generate_document_button"),
            ) {
                if (generatorState is GeneratorUiState.Generating) {
                    CircularProgressIndicator(
                        color = Color.White,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (generationMode == GenerationMode.CLOUD_GEMINI) {
                            "جاري التوليد عبر Gemini وفحص الجودة..."
                        } else {
                            "جاري البناء المحلي وفحص الجودة..."
                        },
                    )
                } else {
                    Icon(
                        imageVector = if (generationMode == GenerationMode.CLOUD_GEMINI) {
                            Icons.Outlined.AutoAwesome
                        } else {
                            Icons.Outlined.CloudOff
                        },
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (generationMode == GenerationMode.CLOUD_GEMINI) {
                            "توليد ${selectedDocType.labelAr} عبر Gemini"
                        } else {
                            "توليد ${selectedDocType.labelAr} (محلي بلا إنترنت)"
                        },
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }
    }
}
