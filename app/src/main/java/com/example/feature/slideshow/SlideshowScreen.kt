package com.example.feature.slideshow

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.Notes
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.core.database.PedagogicalDocumentEntity
import com.example.core.database.ProfileEntity
import com.example.core.designsystem.AmiriFontFamily
import com.example.core.designsystem.BbmGold
import com.example.core.designsystem.BbmNavy
import com.example.core.designsystem.BbmTeal
import com.example.core.designsystem.BbmTealLight
import com.example.core.export.JsonCodec
import com.example.core.export.VisualSupportCatalog
import com.example.data.model.IllustratedSupport
import com.example.data.model.PedagogicalDocType
import com.example.data.model.SlideItem
import kotlinx.coroutines.launch

private data class SlideshowDeck(
    val title: String,
    val subtitle: String,
    val slides: List<SlideItem>,
    val visualSupports: List<IllustratedSupport>,
)

private fun buildDeck(document: PedagogicalDocumentEntity): SlideshowDeck {
    val docType = PedagogicalDocType.fromName(document.docType)
    return when (docType) {
        PedagogicalDocType.PRESENTATION -> {
            val pres = JsonCodec.decodePresentation(document.structuredContentJson)
            SlideshowDeck(
                title = pres?.title ?: document.title,
                subtitle = pres?.subtitle ?: "${document.academicYear} • ${document.durationMinutes} د",
                slides = pres?.slides.orEmpty().ifEmpty {
                    listOf(
                        SlideItem(1, document.title, listOf(document.learningResource), "", ""),
                    )
                },
                visualSupports = VisualSupportCatalog.suggestForTopic(
                    topic = document.learningResource,
                    subjectId = document.subjectId,
                    forGroupSheet = false,
                ),
            )
        }
        PedagogicalDocType.LESSON_PLAN -> {
            val lesson = JsonCodec.decodeLesson(document.structuredContentJson)
            if (lesson == null) {
                SlideshowDeck(document.title, document.learningResource, emptyList(), emptyList())
            } else {
                val slides = buildList {
                    add(
                        SlideItem(
                            slideNumber = 1,
                            title = lesson.learningResource,
                            bulletPoints = listOf(
                                "${lesson.subjectName} — ${lesson.levelName}",
                                "الميدان: ${lesson.domain}",
                                "الكفاءة الختامية: ${lesson.finalCompetence}",
                            ),
                            visualSuggestion = "شريحة افتتاحية تفاعلية",
                            teacherNotes = "المدة الإجمالية: ${document.durationMinutes} دقيقة.",
                        ),
                    )
                    if (lesson.problemSituation.isNotBlank()) {
                        add(
                            SlideItem(
                                slideNumber = 2,
                                title = "وضعية الانطلاق المشكلة",
                                bulletPoints = listOf(lesson.problemSituation),
                                visualSuggestion = lesson.visualSupports.firstOrNull()?.title ?: "سند الانطلاق",
                                teacherNotes = "استثارة تصورات المتعلمين وجمع الفرضيات دون تصويب فوري.",
                            ),
                        )
                    }
                    lesson.stages.forEach { st ->
                        add(
                            SlideItem(
                                slideNumber = size + 1,
                                title = "${st.title} (${st.durationMinutes} د)",
                                bulletPoints = listOfNotNull(
                                    st.teacherActivity.takeIf { it.isNotBlank() }?.let { "توجيه الأستاذ: $it" },
                                    st.learnerActivity.takeIf { it.isNotBlank() }?.let { "نشاط المتعلم: $it" },
                                    st.evaluationIndicator.takeIf { it.isNotBlank() }?.let { "المؤشر: $it" },
                                ),
                                visualSuggestion = st.teachingAids,
                                teacherNotes = "الوسائل الموظفة: ${st.teachingAids}",
                            ),
                        )
                    }
                    if (lesson.institutionalSummary.isNotBlank()) {
                        add(
                            SlideItem(
                                slideNumber = size + 1,
                                title = "الحوصلة التركيبية (الإرساء)",
                                bulletPoints = listOfNotNull(
                                    lesson.institutionalSummary,
                                    lesson.homeworkOrExtension.takeIf { it.isNotBlank() }?.let { "الامتداد: $it" },
                                ),
                                visualSuggestion = "ملخص الإرساء للتدوين على الكراس",
                                teacherNotes = "مراجعة المصطلحات العلمية الرسمية قبل التدوين.",
                            ),
                        )
                    }
                }
                SlideshowDeck(
                    title = lesson.learningResource,
                    subtitle = "${lesson.subjectName} • ${lesson.levelName}",
                    slides = slides,
                    visualSupports = lesson.visualSupports,
                )
            }
        }
        PedagogicalDocType.GROUP_SHEET -> {
            val sheet = JsonCodec.decodeGroupSheet(document.structuredContentJson)
            if (sheet == null) {
                SlideshowDeck(document.title, document.learningResource, emptyList(), emptyList())
            } else {
                val slides = buildList {
                    add(
                        SlideItem(
                            slideNumber = 1,
                            title = sheet.title,
                            bulletPoints = sheet.groupRules + sheet.contextSituation,
                            visualSuggestion = "قواعد العمل الفوجي والوضعية",
                            teacherNotes = "توزيع الأدوار داخل كل فوج قبل انطلاق الزمن.",
                        ),
                    )
                    sheet.tasks.forEach { t ->
                        add(
                            SlideItem(
                                slideNumber = size + 1,
                                title = "${t.label} (${t.timeMinutes} د)",
                                bulletPoints = listOf(
                                    t.instructions,
                                    "السند: ${t.documentSupport}",
                                    "المنتوج المنتظر: ${t.expectedOutputFormat}",
                                ),
                                visualSuggestion = t.documentSupport,
                                teacherNotes = "تذكير التلاميذ بالوقت المخصص للمهمة.",
                            ),
                        )
                    }
                    if (sheet.hintsWithoutConclusion.isNotEmpty()) {
                        add(
                            SlideItem(
                                slideNumber = size + 1,
                                title = "توجيهات مساعدة للأفواج",
                                bulletPoints = sheet.hintsWithoutConclusion,
                                visualSuggestion = "مؤشرات المراجعة الذاتية",
                                teacherNotes = "تُعرض عند الحاجة دون كشف الاستنتاج النهائي.",
                            ),
                        )
                    }
                }
                SlideshowDeck(
                    title = sheet.title,
                    subtitle = "${document.learningResource} • ${document.durationMinutes} د",
                    slides = slides,
                    visualSupports = sheet.visualSupports,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SlideshowScreen(
    document: PedagogicalDocumentEntity?,
    profile: ProfileEntity?,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)

    if (document == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF0C1A12))
                .windowInsetsPadding(WindowInsets.safeDrawing),
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("الوثيقة غير موجودة للعرض.", color = Color.White, style = MaterialTheme.typography.titleMedium)
                Button(onClick = onBack, colors = ButtonDefaults.buttonColors(containerColor = BbmTeal)) {
                    Text("رجوع")
                }
            }
        }
        return
    }

    val deck = remember(document.id, document.structuredContentJson) { buildDeck(document) }
    val slides = deck.slides
    val pagerState = rememberPagerState(pageCount = { slides.size.coerceAtLeast(1) })
    val scope = rememberCoroutineScope()

    var revealAll by remember { mutableStateOf(false) }
    var revealedBulletsCount by remember(pagerState.currentPage) {
        mutableIntStateOf(if (revealAll) Int.MAX_VALUE else 1)
    }
    var showNotesSheet by remember { mutableStateOf(false) }

    LaunchedEffect(revealAll) {
        if (revealAll) {
            revealedBulletsCount = Int.MAX_VALUE
        }
    }

    val currentSlide = slides.getOrNull(pagerState.currentPage)
    val totalBullets = currentSlide?.bulletPoints?.size ?: 0
    val shownCount = if (revealAll) totalBullets else revealedBulletsCount.coerceAtMost(totalBullets)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFF091710), Color(0xFF10281B), Color(0xFF0B1C14)),
                ),
            )
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .testTag("slideshow_screen"),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Presenter Header Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("slideshow_close_button"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "إنهاء العرض",
                        tint = Color.White,
                    )
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = deck.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = profile?.schoolName?.ifBlank { deck.subtitle } ?: deck.subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFFA7F3D0),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Surface(
                    shape = RoundedCornerShape(50),
                    color = BbmGold.copy(alpha = 0.22f),
                    border = BorderStroke(1.dp, BbmGold.copy(alpha = 0.55f)),
                ) {
                    Text(
                        text = "${pagerState.currentPage + 1} / ${slides.size}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFFDE68A),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
            }

            LinearProgressIndicator(
                progress = {
                    if (slides.isEmpty()) 0f
                    else (pagerState.currentPage + 1).toFloat() / slides.size.toFloat()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp),
                color = BbmGold,
                trackColor = Color.White.copy(alpha = 0.14f),
            )

            // Main Interactive Slide Canvas
            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) { pageIdx ->
                val slide = slides.getOrNull(pageIdx)
                if (slide != null) {
                    val isCurrent = pageIdx == pagerState.currentPage
                    val visibleCount = if (isCurrent) {
                        if (revealAll) slide.bulletPoints.size else revealedBulletsCount.coerceAtMost(slide.bulletPoints.size)
                    } else {
                        slide.bulletPoints.size
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Surface(
                            modifier = Modifier
                                .fillMaxSize()
                                .clickable {
                                    if (!revealAll && revealedBulletsCount < slide.bulletPoints.size) {
                                        revealedBulletsCount += 1
                                    }
                                },
                            shape = RoundedCornerShape(24.dp),
                            color = Color(0xFF132D1F),
                            border = BorderStroke(1.5.dp, BbmTealLight.copy(alpha = 0.35f)),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .verticalScroll(rememberScrollState())
                                    .padding(22.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(CircleShape)
                                            .background(BbmGold),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = "${slide.slideNumber}",
                                            color = Color(0xFF0C1A12),
                                            fontWeight = FontWeight.ExtraBold,
                                        )
                                    }
                                    Text(
                                        text = slide.title,
                                        style = MaterialTheme.typography.headlineSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                        modifier = Modifier.weight(1f),
                                    )
                                }

                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(2.dp)
                                        .background(
                                            Brush.horizontalGradient(
                                                listOf(BbmGold, BbmTealLight, Color.Transparent),
                                            ),
                                        ),
                                )

                                slide.bulletPoints.take(visibleCount).forEachIndexed { bIdx, point ->
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = Color.White.copy(alpha = 0.06f),
                                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.10f)),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                            verticalAlignment = Alignment.Top,
                                        ) {
                                            Text(
                                                text = "${bIdx + 1}.",
                                                color = BbmGold,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 18.sp,
                                            )
                                            Text(
                                                text = point,
                                                style = MaterialTheme.typography.bodyLarge.copy(
                                                    fontFamily = AmiriFontFamily,
                                                    fontSize = 19.sp,
                                                    lineHeight = 31.sp,
                                                ),
                                                color = Color(0xFFF0FDF4),
                                                modifier = Modifier.weight(1f),
                                            )
                                        }
                                    }
                                }

                                AnimatedVisibility(visible = !revealAll && visibleCount < slide.bulletPoints.size) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.padding(top = 4.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.TouchApp,
                                            contentDescription = null,
                                            tint = BbmGold,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Text(
                                            text = "انقر على الشريحة لكشف النقطة التالية (${slide.bulletPoints.size - visibleCount} متبقية)",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = Color(0xFFFDE68A),
                                        )
                                    }
                                }

                                if (slide.visualSuggestion.isNotBlank()) {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = BbmTeal.copy(alpha = 0.24f),
                                        border = BorderStroke(1.dp, BbmTealLight.copy(alpha = 0.4f)),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(10.dp),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.Lightbulb,
                                                contentDescription = null,
                                                tint = BbmTealLight,
                                                modifier = Modifier.size(18.dp),
                                            )
                                            Text(
                                                text = "المقترح البصري: ${slide.visualSuggestion}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = Color(0xFFCCFBF1),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Slide Jump Strip
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(bottom = 8.dp),
            ) {
                itemsIndexed(slides) { idx, _ ->
                    val selected = pagerState.currentPage == idx
                    Surface(
                        onClick = { scope.launch { pagerState.animateScrollToPage(idx) } },
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) BbmGold else Color.White.copy(alpha = 0.1f),
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "شريحة ${idx + 1}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (selected) Color(0xFF0C1A12) else Color.White,
                            )
                        }
                    }
                }
            }

            // Presenter Bottom Controls (respects 48.dp touch targets)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF08140D))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = {
                        if (pagerState.currentPage > 0) {
                            scope.launch { pagerState.animateScrollToPage(pagerState.currentPage - 1) }
                        }
                    },
                    enabled = pagerState.currentPage > 0,
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.3f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "السابق")
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("السابق")
                }

                OutlinedButton(
                    onClick = { revealAll = !revealAll },
                    border = BorderStroke(1.dp, BbmGold.copy(alpha = 0.6f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFFDE68A)),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp),
                ) {
                    Icon(Icons.Outlined.Visibility, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(if (revealAll) "تدريجي" else "إظهار الكل", maxLines = 1)
                }

                OutlinedButton(
                    onClick = { showNotesSheet = true },
                    border = BorderStroke(1.dp, BbmTealLight.copy(alpha = 0.6f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFCCFBF1)),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("slideshow_notes_button"),
                ) {
                    Icon(Icons.Outlined.Notes, contentDescription = "ملاحظات الأستاذ", modifier = Modifier.size(18.dp))
                }

                Button(
                    onClick = {
                        if (!revealAll && shownCount < totalBullets) {
                            revealedBulletsCount += 1
                        } else if (pagerState.currentPage < slides.lastIndex) {
                            scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                        }
                    },
                    enabled = pagerState.currentPage < slides.lastIndex || (!revealAll && shownCount < totalBullets),
                    colors = ButtonDefaults.buttonColors(containerColor = BbmNavy),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("slideshow_next_button"),
                ) {
                    Text(
                        text = if (!revealAll && shownCount < totalBullets) "كشف" else "التالي",
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(Icons.AutoMirrored.Outlined.ArrowForward, contentDescription = "التالي")
                }
            }
        }
    }

    if (showNotesSheet && currentSlide != null) {
        val context = LocalContext.current
        ModalBottomSheet(
            onDismissRequest = { showNotesSheet = false },
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "مذكرات الأستاذ — الشريحة ${currentSlide.slideNumber}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = BbmNavy,
                )
                Text(
                    text = currentSlide.teacherNotes.ifBlank { "لا توجد ملاحظات خاصة لهذه الشريحة." },
                    style = MaterialTheme.typography.bodyLarge.copy(fontFamily = AmiriFontFamily),
                )
                if (deck.visualSupports.isNotEmpty()) {
                    Text(
                        text = "السندات البصرية المرفقة",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = BbmTeal,
                    )
                    deck.visualSupports.forEach { vs ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                AsyncImage(
                                    model = VisualSupportCatalog.modelForCompose(context, vs),
                                    contentDescription = vs.title,
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .size(64.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(Color.White),
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(vs.title, style = MaterialTheme.typography.titleSmall)
                                    Text("${vs.figureRef} • ص ${vs.pageNumber}", style = MaterialTheme.typography.labelSmall, color = BbmTeal)
                                }
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}
