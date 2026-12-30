package com.example.feature.dashboard

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.FactCheck
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.LibraryBooks
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Slideshow
import androidx.compose.material.icons.outlined.SyncProblem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.BuildConfig
import com.example.MainUiState
import com.example.R
import com.example.core.database.PedagogicalDocumentEntity
import com.example.core.designsystem.BbmCard
import com.example.core.designsystem.BbmGold
import com.example.core.designsystem.BbmGoldDark
import com.example.core.designsystem.BbmNavy
import com.example.core.designsystem.BbmTeal
import com.example.core.designsystem.MetaChip
import com.example.core.designsystem.QualityStatusPill
import com.example.core.designsystem.SampleAiNoticeBanner
import com.example.core.designsystem.SectionHeader
import com.example.core.designsystem.StatusDriftBg
import com.example.core.designsystem.StatusDriftFg
import com.example.core.designsystem.VersionDriftBanner
import com.example.data.model.PedagogicalDocType
import com.example.data.model.QualityStatus
import com.example.domain.usecase.PedagogicalQualityAuditor

private data class QuickAction(
    val id: String,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val tint: Color,
    val onClick: () -> Unit,
)

@Composable
fun DashboardScreen(
    uiState: MainUiState,
    onNewDoc: (PedagogicalDocType) -> Unit,
    onOpenLibrary: () -> Unit,
    onOpenDocuments: () -> Unit,
    onOpenTemplates: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenEditor: (String) -> Unit,
    onSyncChild: (PedagogicalDocumentEntity) -> Unit,
    modifier: Modifier = Modifier,
) {
    val parentMap = remember(uiState.pedagogicalDocuments) {
        uiState.pedagogicalDocuments.associateBy { it.id }
    }
    val driftedDocs = remember(uiState.pedagogicalDocuments, parentMap) {
        uiState.pedagogicalDocuments.filter { PedagogicalQualityAuditor.isChildOutOfSync(it, parentMap) }
    }
    val activeRefsCount = remember(uiState.referenceDocuments) {
        uiState.referenceDocuments.count { it.isActive }
    }
    val verifiedCount = remember(uiState.pedagogicalDocuments) {
        uiState.pedagogicalDocuments.count { it.qualityStatus == QualityStatus.VERIFIED.name }
    }

    val quickActions = remember(uiState.pedagogicalDocuments) {
        listOf(
            QuickAction(
                id = "qa_lesson",
                title = "مذكرة جديدة",
                subtitle = "توليد بيداغوجي",
                icon = Icons.Outlined.Description,
                tint = BbmNavy,
                onClick = { onNewDoc(PedagogicalDocType.LESSON_PLAN) },
            ),
            QuickAction(
                id = "qa_group",
                title = "عمل فوجي",
                subtitle = "دون كشف الخلاصة",
                icon = Icons.Outlined.Groups,
                tint = BbmTeal,
                onClick = { onNewDoc(PedagogicalDocType.GROUP_SHEET) },
            ),
            QuickAction(
                id = "qa_slides",
                title = "عرض تقديمي",
                subtitle = "شرائح القسم",
                icon = Icons.Outlined.Slideshow,
                tint = BbmGoldDark,
                onClick = { onNewDoc(PedagogicalDocType.PRESENTATION) },
            ),
            QuickAction(
                id = "qa_library",
                title = "المكتبة",
                subtitle = "المراجع والإصدارات",
                icon = Icons.Outlined.LibraryBooks,
                tint = Color(0xFF2E8B57),
                onClick = onOpenLibrary,
            ),
            QuickAction(
                id = "qa_editor",
                title = "المحرر الذكي",
                subtitle = "تعديل موضعي",
                icon = Icons.Outlined.EditNote,
                tint = Color(0xFF0F766E),
                onClick = {
                    val latest = uiState.pedagogicalDocuments.firstOrNull()
                    if (latest != null) onOpenEditor(latest.id) else onOpenDocuments()
                },
            ),
            QuickAction(
                id = "qa_templates",
                title = "القوالب",
                subtitle = "DOCX / PPTX",
                icon = Icons.Outlined.Layers,
                tint = Color(0xFF9A6B16),
                onClick = onOpenTemplates,
            ),
            QuickAction(
                id = "qa_quality",
                title = "فحص الجودة",
                subtitle = "الزمن والمراجع",
                icon = Icons.Outlined.FactCheck,
                tint = Color(0xFF0B5D56),
                onClick = onOpenDocuments,
            ),
            QuickAction(
                id = "qa_settings",
                title = "الإعدادات",
                subtitle = "الحساب والمؤسسة",
                icon = Icons.Outlined.Settings,
                tint = Color(0xFF3D5C4B),
                onClick = onOpenSettings,
            ),
        )
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Hero Banner
        item {
            val primarySubjectName = uiState.subjects
                .firstOrNull { it.id == uiState.profile?.primarySubjectId }?.nameAr
                ?: uiState.profile?.assignedSubjectsCsv?.takeIf { it.isNotBlank() }
            val heroSubtitle = listOfNotNull(
                primarySubjectName,
                uiState.profile?.schoolName?.takeIf { it.isNotBlank() } ?: "المتوسطة",
            ).joinToString(" • ")

            HeroWelcomeCard(
                teacherName = uiState.profile?.fullName ?: "أستاذ(ة)",
                schoolName = heroSubtitle,
                academicYear = uiState.profile?.academicYear ?: "2026-2027",
                activeRefs = activeRefsCount,
                docsCount = uiState.pedagogicalDocuments.size,
                verifiedCount = verifiedCount,
            )
        }

        // Honest Offline Mode Notice
        if (!uiState.isLiveGeminiEnabled) {
            item {
                SampleAiNoticeBanner(isCloudAvailable = false)
            }
        }

        // Version Drift Alert if any child document is out of sync with parent Lesson Plan
        if (driftedDocs.isNotEmpty()) {
            item {
                val firstDrifted = driftedDocs.first()
                val parent = firstDrifted.parentLessonId?.let { parentMap[it] }
                VersionDriftBanner(
                    message = "«${firstDrifted.title}» مرتبطة بالإصدار v${firstDrifted.sourceLessonVersion ?: 1} من المذكرة الأم (الحالي v${parent?.versionNumber ?: 2}).",
                    onSyncClick = { onSyncChild(firstDrifted) },
                )
            }
        }

        // 8 Quick Actions Grid (2 rows x 4 columns on wider, 4 rows x 2 columns clean on compact)
        item {
            SectionHeader(
                title = "الأدوات السريعة",
                subtitle = "مساعدك اليومي لبناء الوثائق التربوية المترابطة",
            )
            Spacer(modifier = Modifier.height(10.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                quickActions.chunked(2).forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        rowItems.forEach { action ->
                            QuickActionTile(
                                action = action,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        }

        // Teacher's assigned subject callout
        item {
            val activeSubjectId = uiState.profile?.primarySubjectId
            val activeSubjectName = uiState.subjects
                .firstOrNull { it.id == activeSubjectId }?.nameAr
                ?: uiState.profile?.assignedSubjectsCsv?.ifBlank { "المادة" }
                ?: "المادة"
            val isSnv = activeSubjectId == "subj_snv"
            val hasEnoughRefs = activeRefsCount >= 3

            BbmCard(
                containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f),
                borderColor = BbmTeal.copy(alpha = 0.3f),
                onClick = {
                    if (hasEnoughRefs) onNewDoc(PedagogicalDocType.LESSON_PLAN) else onOpenLibrary()
                },
                contentPadding = PaddingValues(14.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(BbmTeal),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (hasEnoughRefs) Icons.Outlined.AutoAwesome else Icons.Outlined.LibraryBooks,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "واجهة مخصّصة لمادة: $activeSubjectName",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = when {
                                isSnv && hasEnoughRefs -> "مراجع $activeSubjectName مفعّلة مع التحقق الآلي والسندات المصورة."
                                hasEnoughRefs -> "مراجع $activeSubjectName جاهزة لبناء المذكرات وبطاقات العمل الفوجي."
                                else -> "أضف المنهاج والتوزيع السنوي والكتاب المدرسي لمادة $activeSubjectName لتفعيل التوليد."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        // Recent Documents
        item {
            SectionHeader(
                title = "آخر الوثائق المنجزة",
                actionLabel = "عرض الكل",
                onActionClick = onOpenDocuments,
            )
        }

        items(uiState.pedagogicalDocuments.take(5), key = { it.id }) { doc ->
            val isDrifted = PedagogicalQualityAuditor.isChildOutOfSync(doc, parentMap)
            RecentDocumentCard(
                doc = doc,
                isDrifted = isDrifted,
                onClick = { onOpenEditor(doc.id) },
            )
        }
    }
}

@Composable
private fun HeroWelcomeCard(
    teacherName: String,
    schoolName: String,
    academicYear: String,
    activeRefs: Int,
    docsCount: Int,
    verifiedCount: Int,
) {
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_dashboard_hero_1798550842100)
    } else {
        null
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = BbmNavy,
        shadowElevation = 2.dp,
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            AsyncImage(
                model = R.drawable.img_dashboard_hero_1798550842100,
                contentDescription = "لافتة ترحيب bbm-prof",
                placeholder = previewPainter,
                error = previewPainter,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(198.dp),
            )
            // Subtle RTL gradient scrim to guarantee high contrast for Arabic text on the right
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                BbmNavy.copy(alpha = 0.25f),
                                BbmNavy.copy(alpha = 0.80f),
                                BbmNavy.copy(alpha = 0.94f),
                            ),
                        ),
                    ),
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        color = BbmGold.copy(alpha = 0.22f),
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(0.5.dp, BbmGold.copy(alpha = 0.6f)),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.School,
                                contentDescription = null,
                                tint = BbmGold,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = "bbm-prof v${BuildConfig.VERSION_NAME} • $academicYear",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFFDE6B3),
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = "مرحباً، $teacherName",
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = schoolName,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.82f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(16.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    HeroStatChip(label = "المراجع الفعالة", value = "$activeRefs", modifier = Modifier.weight(1f))
                    HeroStatChip(label = "الوثائق", value = "$docsCount", modifier = Modifier.weight(1f))
                    HeroStatChip(label = "مطابقة للجودة", value = "$verifiedCount", modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun HeroStatChip(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        color = Color.White.copy(alpha = 0.12f),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(0.5.dp, Color.White.copy(alpha = 0.22f)),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                color = BbmGold,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.9f),
                maxLines = 1,
                textAlign = TextAlign.Center,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun QuickActionTile(
    action: QuickAction,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = action.onClick,
        modifier = modifier.testTag(action.id),
        shape = RoundedCornerShape(15.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(action.tint.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = action.icon,
                    contentDescription = action.title,
                    tint = action.tint,
                    modifier = Modifier.size(21.dp),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = action.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = action.subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
fun RecentDocumentCard(
    doc: PedagogicalDocumentEntity,
    isDrifted: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val docType = PedagogicalDocType.fromName(doc.docType)
    val status = QualityStatus.fromName(doc.qualityStatus)
    val icon = when (docType) {
        PedagogicalDocType.LESSON_PLAN -> Icons.Outlined.Description
        PedagogicalDocType.GROUP_SHEET -> Icons.Outlined.Groups
        PedagogicalDocType.PRESENTATION -> Icons.Outlined.Slideshow
    }
    val tint = when (docType) {
        PedagogicalDocType.LESSON_PLAN -> BbmNavy
        PedagogicalDocType.GROUP_SHEET -> BbmTeal
        PedagogicalDocType.PRESENTATION -> BbmGoldDark
    }

    BbmCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("doc_card_${doc.id}"),
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(tint.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = docType.labelAr,
                    tint = tint,
                    modifier = Modifier.size(22.dp),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = doc.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "${docType.labelAr} • ${doc.durationMinutes} د • v${doc.versionNumber}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            QualityStatusPill(status = status)
        }
        if (isDrifted) {
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(StatusDriftBg)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.SyncProblem,
                    contentDescription = null,
                    tint = StatusDriftFg,
                    modifier = Modifier.size(14.dp),
                )
                Text(
                    text = "تحتاج مزامنة — المذكرة الأم محدّثة",
                    style = MaterialTheme.typography.labelSmall,
                    color = StatusDriftFg,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            MetaChip(text = doc.academicYear, icon = Icons.Outlined.Book)
            MetaChip(text = "#${doc.contentHash}")
            if (doc.isSampleAiOutput) {
                MetaChip(text = "نموذج تجريبي", containerColor = Color(0xFFFAF1DF), contentColor = BbmGoldDark)
            }
        }
    }
}
