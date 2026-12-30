package com.example.core.export

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import androidx.core.content.FileProvider
import com.example.core.database.PedagogicalDocumentEntity
import com.example.core.database.ProfileEntity
import com.example.data.model.IllustratedSupport
import com.example.data.model.PedagogicalDocType
import java.io.File
import java.io.FileOutputStream

object PdfExporter {

    private const val PAGE_WIDTH = 595 // A4 points
    private const val PAGE_HEIGHT = 842
    private const val MARGIN = 36

    fun exportAndSharePdf(
        context: Context,
        document: PedagogicalDocumentEntity,
        profile: ProfileEntity?,
    ): Result<File> = runCatching {
        val pdfDoc = PdfDocument()
        try {
        val primaryColor = Color.parseColor("#2A8450")
        val tealColor = Color.parseColor("#0E7C7B")
        val goldColor = Color.parseColor("#C9973A")
        val textColor = Color.parseColor("#0A1910")
        val mutedColor = Color.parseColor("#2B4435")

        val headerPaint = Paint().apply { color = primaryColor }
        val accentPaint = Paint().apply { color = goldColor }
        val contentWidth = PAGE_WIDTH - MARGIN * 2
        val maxBodyY = PAGE_HEIGHT - 64f
        val footerText = "تم التصدير محلياً بصيغة PDF عربية (RTL) عبر bbm-prof v${com.example.BuildConfig.VERSION_NAME}"

        var pageNumber = 1
        var page = pdfDoc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
        var canvas = page.canvas

        canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 92f, headerPaint)
        canvas.drawRect(0f, 88f, PAGE_WIDTH.toFloat(), 92f, accentPaint)

        drawRtlBlock(
            canvas = canvas,
            text = "bbm-prof • ${PedagogicalDocType.fromName(document.docType).labelAr}",
            x = MARGIN.toFloat(),
            y = 18f,
            width = contentWidth,
            textSize = 11f,
            color = Color.parseColor("#A7F3D0"),
            bold = true,
        )
        drawRtlBlock(
            canvas = canvas,
            text = document.title,
            x = MARGIN.toFloat(),
            y = 40f,
            width = contentWidth,
            textSize = 17f,
            color = Color.WHITE,
            bold = true,
        )

        var currentY = 108f
        val teacherLine = buildString {
            append("الأستاذ(ة): ${profile?.fullName ?: "—"}   |   ")
            append("المؤسسة: ${profile?.schoolName ?: "—"}   |   ")
            append("السنة: ${document.academicYear}")
        }
        currentY += drawRtlBlock(canvas, teacherLine, MARGIN.toFloat(), currentY, contentWidth, 9.5f, mutedColor, false) + 6f

        val metaLine = "المورد التعلمي: ${document.learningResource}   •   المدة: ${document.durationMinutes} دقيقة   •   الإصدار: v${document.versionNumber} (#${document.contentHash})"
        currentY += drawRtlBlock(canvas, metaLine, MARGIN.toFloat(), currentY, contentWidth, 9.5f, tealColor, true) + 12f

        val divider = Paint().apply {
            color = Color.parseColor("#CDE2D4")
            strokeWidth = 1f
        }
        canvas.drawLine(MARGIN.toFloat(), currentY, (PAGE_WIDTH - MARGIN).toFloat(), currentY, divider)
        currentY += 12f

        fun startContinuationPage() {
            drawRtlBlock(canvas, "$footerText • صفحة $pageNumber", MARGIN.toFloat(), (PAGE_HEIGHT - 24).toFloat(), contentWidth, 7.5f, mutedColor, false)
            pdfDoc.finishPage(page)
            pageNumber += 1
            page = pdfDoc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
            canvas = page.canvas
            canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 44f, headerPaint)
            canvas.drawRect(0f, 40f, PAGE_WIDTH.toFloat(), 44f, accentPaint)
            drawRtlBlock(canvas, "${document.title} (تابع)", MARGIN.toFloat(), 13f, contentWidth, 11f, Color.WHITE, true)
            currentY = 60f
        }

        fun ensureSpace(neededHeight: Float) {
            if (currentY + neededHeight > maxBodyY) {
                startContinuationPage()
            }
        }

        fun measureTextHeight(text: String, textSize: Float, bold: Boolean): Float {
            val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                this.textSize = textSize
                this.isFakeBoldText = bold
            }
            return StaticLayout.Builder.obtain(text, 0, text.length, paint, contentWidth)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setTextDirection(TextDirectionHeuristics.RTL)
                .setLineSpacing(2f, 1.15f)
                .build()
                .height
                .toFloat()
        }

        fun drawPaginatedSection(title: String, body: String) {
            if (body.isBlank()) return
            val needed = measureTextHeight(title, 11f, true) + measureTextHeight(body, 9.5f, false) + 13f
            ensureSpace(needed.coerceAtMost(220f))
            currentY += drawSection(canvas, title, body, currentY, contentWidth, primaryColor, textColor)
        }

        val visualSupports: List<IllustratedSupport> = when (PedagogicalDocType.fromName(document.docType)) {
            PedagogicalDocType.LESSON_PLAN -> {
                val lesson = JsonCodec.decodeLesson(document.structuredContentJson)
                if (lesson != null) {
                    drawPaginatedSection("الكفاءة الختامية", lesson.finalCompetence)
                    drawPaginatedSection("وضعية الانطلاق", lesson.problemSituation)
                    ensureSpace(32f)
                    currentY += drawRtlBlock(canvas, "سير المراحل البيداغوجية", MARGIN.toFloat(), currentY, contentWidth, 12f, primaryColor, true) + 6f
                    for (stage in lesson.stages) {
                        val stageHeader = "• ${stage.title} (${stage.durationMinutes} د)"
                        val body = "الأستاذ: ${stage.teacherActivity}\nالمتعلم: ${stage.learnerActivity}\nالمؤشر: ${stage.evaluationIndicator}"
                        val needed = measureTextHeight(stageHeader, 10.5f, true) + measureTextHeight(body, 9f, false) + 12f
                        ensureSpace(needed)
                        currentY += drawRtlBlock(canvas, stageHeader, MARGIN.toFloat(), currentY, contentWidth, 10.5f, tealColor, true) + 2f
                        currentY += drawRtlBlock(canvas, body, MARGIN.toFloat(), currentY, contentWidth, 9f, textColor, false) + 8f
                    }
                    drawPaginatedSection("الحوصلة التركيبية", lesson.institutionalSummary)
                    drawPaginatedSection("الامتداد / الواجب المنزلي", lesson.homeworkOrExtension)
                }
                lesson?.visualSupports.orEmpty()
            }
            PedagogicalDocType.GROUP_SHEET -> {
                val sheet = JsonCodec.decodeGroupSheet(document.structuredContentJson)
                if (sheet != null) {
                    drawPaginatedSection("السياق والتعليمات العامة", sheet.contextSituation)
                    for (task in sheet.tasks) {
                        val header = "${task.label} (${task.timeMinutes} د)"
                        val body = "${task.instructions}\nالسند: ${task.documentSupport}\nالمنتوج المنتظر: ${task.expectedOutputFormat}"
                        val needed = measureTextHeight(header, 11f, true) + measureTextHeight(body, 9.5f, false) + 14f
                        ensureSpace(needed)
                        currentY += drawRtlBlock(canvas, header, MARGIN.toFloat(), currentY, contentWidth, 11f, tealColor, true) + 2f
                        currentY += drawRtlBlock(canvas, body, MARGIN.toFloat(), currentY, contentWidth, 9.5f, textColor, false) + 10f
                    }
                    if (sheet.hintsWithoutConclusion.isNotEmpty()) {
                        drawPaginatedSection(
                            "توجيهات مساعدة (دون كشف الاستنتاج)",
                            sheet.hintsWithoutConclusion.joinToString("\n• ", prefix = "• "),
                        )
                    }
                }
                sheet?.visualSupports.orEmpty()
            }
            PedagogicalDocType.PRESENTATION -> {
                val pres = JsonCodec.decodePresentation(document.structuredContentJson)
                if (pres != null) {
                    for (slide in pres.slides) {
                        val header = "شريحة ${slide.slideNumber}: ${slide.title}"
                        val body = slide.bulletPoints.joinToString("\n• ", prefix = "• ")
                        val needed = measureTextHeight(header, 11f, true) + measureTextHeight(body, 9.5f, false) + 12f
                        ensureSpace(needed)
                        currentY += drawRtlBlock(canvas, header, MARGIN.toFloat(), currentY, contentWidth, 11f, tealColor, true) + 2f
                        currentY += drawRtlBlock(canvas, body, MARGIN.toFloat(), currentY, contentWidth, 9.5f, textColor, false) + 8f
                    }
                }
                emptyList()
            }
        }

        val citations = JsonCodec.decodeCitations(document.citationsJson)
        if (citations.isNotEmpty()) {
            val citeText = "المراجع: " + citations.joinToString(" | ") { "${it.docTitle} (ص ${it.pageNumber})" }
            drawRtlBlock(canvas, citeText, MARGIN.toFloat(), (PAGE_HEIGHT - 44).toFloat(), contentWidth, 8f, mutedColor, false)
        }
        drawRtlBlock(canvas, "$footerText • صفحة $pageNumber", MARGIN.toFloat(), (PAGE_HEIGHT - 24).toFloat(), contentWidth, 7.5f, mutedColor, false)

        pdfDoc.finishPage(page)

        // Subsequent pages: Textbook-aligned Illustrated Supports Appendix
        if (visualSupports.isNotEmpty()) {
            val isGroup = PedagogicalDocType.fromName(document.docType) == PedagogicalDocType.GROUP_SHEET
            visualSupports.chunked(2).forEach { chunk ->
                pageNumber += 1
                val vPageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
                val vPage = pdfDoc.startPage(vPageInfo)
                val vc = vPage.canvas

                vc.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 66f, headerPaint)
                vc.drawRect(0f, 62f, PAGE_WIDTH.toFloat(), 66f, accentPaint)
                drawRtlBlock(vc, "ملحق السندات المصورة المطابقة للكتاب المدرسي", MARGIN.toFloat(), 14f, contentWidth, 14f, Color.WHITE, true)
                drawRtlBlock(vc, document.title, MARGIN.toFloat(), 38f, contentWidth, 10f, Color.parseColor("#A7F3D0"), false)

                var vy = 84f
                val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.parseColor("#CBD5E1")
                    style = Paint.Style.STROKE
                    strokeWidth = 1f
                }
                val cardBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.parseColor("#F8FAFC")
                    style = Paint.Style.FILL
                }
                for (support in chunk) {
                    val cardTop = vy
                    val cardHeight = 330f
                    val cardRect = RectF(MARGIN.toFloat(), cardTop, (PAGE_WIDTH - MARGIN).toFloat(), cardTop + cardHeight)
                    vc.drawRoundRect(cardRect, 10f, 10f, cardBgPaint)
                    vc.drawRoundRect(cardRect, 10f, 10f, borderPaint)

                    val badge = if (support.isTextbookVerified) {
                        "مطابق للكتاب المدرسي • ${support.figureRef} • ص ${support.pageNumber}"
                    } else {
                        "يحتاج تحقق • ${support.figureRef} • ص ${support.pageNumber}"
                    }
                    var innerY = cardTop + 12f
                    innerY += drawRtlBlock(vc, support.title, (MARGIN + 12).toFloat(), innerY, contentWidth - 24, 11.5f, primaryColor, true) + 2f
                    innerY += drawRtlBlock(vc, "$badge — ${support.bookTitle}", (MARGIN + 12).toFloat(), innerY, contentWidth - 24, 8.5f, tealColor, true) + 8f

                    val imgBoxTop = innerY
                    val imgBoxHeight = 195f
                    val imgBoxLeft = (MARGIN + 16).toFloat()
                    val imgBoxRight = (PAGE_WIDTH - MARGIN - 16).toFloat()
                    val whitePaint = Paint().apply { color = Color.WHITE }
                    val imgBox = RectF(imgBoxLeft, imgBoxTop, imgBoxRight, imgBoxTop + imgBoxHeight)
                    vc.drawRect(imgBox, whitePaint)
                    vc.drawRect(imgBox, borderPaint)

                    val bmp = VisualSupportCatalog.loadBitmap(context, support, maxDim = 960)
                    if (bmp != null) {
                        try {
                            val boxW = imgBoxRight - imgBoxLeft - 8f
                            val boxH = imgBoxHeight - 8f
                            val scale = minOf(boxW / bmp.width.toFloat(), boxH / bmp.height.toFloat())
                            val drawW = bmp.width * scale
                            val drawH = bmp.height * scale
                            val left = imgBoxLeft + (imgBoxRight - imgBoxLeft - drawW) / 2f
                            val top = imgBoxTop + (imgBoxHeight - drawH) / 2f
                            val dest = RectF(left, top, left + drawW, top + drawH)
                            vc.drawBitmap(bmp, Rect(0, 0, bmp.width, bmp.height), dest, Paint(Paint.FILTER_BITMAP_FLAG))
                        } finally {
                            bmp.recycle()
                        }
                    } else {
                        drawRtlBlock(vc, "تعذّر تحميل صورة السند محلياً.", imgBoxLeft + 10f, imgBoxTop + 80f, (imgBoxRight - imgBoxLeft - 20f).toInt(), 9.5f, mutedColor, false)
                    }

                    var capY = imgBoxTop + imgBoxHeight + 8f
                    capY += drawRtlBlock(vc, support.caption, (MARGIN + 12).toFloat(), capY, contentWidth - 24, 9f, textColor, false) + 3f
                    if (isGroup && support.pedagogicalHint.isNotBlank()) {
                        drawRtlBlock(vc, "توجيه للفوج: ${support.pedagogicalHint}", (MARGIN + 12).toFloat(), capY, contentWidth - 24, 8.5f, tealColor, true)
                    }

                    vy += cardHeight + 18f
                }

                drawRtlBlock(vc, "صفحة السندات المصورة ($pageNumber) • bbm-prof v${com.example.BuildConfig.VERSION_NAME}", MARGIN.toFloat(), (PAGE_HEIGHT - 24).toFloat(), contentWidth, 7.5f, mutedColor, false)
                pdfDoc.finishPage(vPage)
            }
        }

        val exportsDir = File(context.cacheDir, "exports").apply { mkdirs() }
        pruneOldExports(exportsDir)
        val safeName = document.id.replace(Regex("[^a-zA-Z0-9_-]"), "_")
        val outputFile = File(exportsDir, "bbm_prof_${safeName}_v${document.versionNumber}.pdf")
        check(outputFile.canonicalFile.path.startsWith(exportsDir.canonicalFile.path + File.separator)) {
            "Invalid export path"
        }
        FileOutputStream(outputFile).use { stream ->
            pdfDoc.writeTo(stream)
        }

        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outputFile)
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, document.title)
            clipData = ClipData.newRawUri(document.title, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(Intent.createChooser(shareIntent, "مشاركة ملف PDF").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: android.content.ActivityNotFoundException) {
            error("لا يوجد تطبيق مثبت على الجهاز لفتح أو مشاركة ملفات PDF.")
        }
        outputFile
        } finally {
            pdfDoc.close()
        }
    }

    private fun pruneOldExports(exportsDir: File, maxAgeMillis: Long = 24L * 60L * 60L * 1000L) {
        val cutoff = System.currentTimeMillis() - maxAgeMillis
        exportsDir.listFiles()?.forEach { file ->
            if (file.isFile && file.lastModified() < cutoff) {
                file.delete()
            }
        }
    }

    private fun drawSection(
        canvas: Canvas,
        title: String,
        body: String,
        y: Float,
        width: Int,
        titleColor: Int,
        bodyColor: Int,
    ): Float {
        var used = drawRtlBlock(canvas, title, MARGIN.toFloat(), y, width, 11f, titleColor, true) + 3f
        used += drawRtlBlock(canvas, body, MARGIN.toFloat(), y + used, width, 9.5f, bodyColor, false) + 10f
        return used
    }

    private fun drawRtlBlock(
        canvas: Canvas,
        text: String,
        x: Float,
        y: Float,
        width: Int,
        textSize: Float,
        color: Int,
        bold: Boolean,
    ): Float {
        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            this.textSize = textSize
            this.isFakeBoldText = bold
        }
        val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setTextDirection(TextDirectionHeuristics.RTL)
            .setLineSpacing(2f, 1.15f)
            .build()
        canvas.save()
        canvas.translate(x, y)
        layout.draw(canvas)
        canvas.restore()
        return layout.height.toFloat()
    }
}
