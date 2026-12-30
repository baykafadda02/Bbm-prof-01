package com.example.core.export

import android.content.ClipData
import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.example.core.database.PedagogicalDocumentEntity
import com.example.core.database.ProfileEntity
import com.example.data.model.PedagogicalDocType
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Pure-Kotlin OOXML (.docx) generator producing RTL Word documents compatible with
 * Microsoft Word, Google Docs, LibreOffice, and WPS without external heavy libraries.
 */
object WordExporter {

    private const val DOCX_MIME =
        "application/vnd.openxmlformats-officedocument.wordprocessingml.document"

    fun buildDocxBytes(
        document: PedagogicalDocumentEntity,
        profile: ProfileEntity?,
    ): ByteArray {
        val docXml = buildDocumentXml(document, profile)
        val baos = java.io.ByteArrayOutputStream()
        ZipOutputStream(baos).use { zip ->
            writeZipEntry(zip, "[Content_Types].xml", CONTENT_TYPES_XML)
            writeZipEntry(zip, "_rels/.rels", ROOT_RELS_XML)
            writeZipEntry(zip, "word/_rels/document.xml.rels", DOC_RELS_XML)
            writeZipEntry(zip, "word/styles.xml", STYLES_XML)
            writeZipEntry(zip, "word/document.xml", docXml)
        }
        return baos.toByteArray()
    }

    fun exportAndShareWord(
        context: Context,
        document: PedagogicalDocumentEntity,
        profile: ProfileEntity?,
    ): Result<File> = runCatching {
        val bytes = buildDocxBytes(document, profile)
        val exportsDir = File(context.cacheDir, "exports").apply { mkdirs() }
        pruneOldExports(exportsDir)
        val safeName = document.id.replace(Regex("[^a-zA-Z0-9_-]"), "_")
        val outputFile = File(exportsDir, "bbm_prof_${safeName}_v${document.versionNumber}.docx")
        check(outputFile.canonicalFile.path.startsWith(exportsDir.canonicalFile.path + File.separator)) {
            "Invalid Word export path"
        }
        FileOutputStream(outputFile).use { it.write(bytes) }

        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outputFile)
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = DOCX_MIME
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, document.title)
            clipData = ClipData.newRawUri(document.title, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(
                Intent.createChooser(shareIntent, "مشاركة / طباعة ملف Word (.docx)")
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        } catch (_: android.content.ActivityNotFoundException) {
            error("لا يوجد تطبيق مثبت على الجهاز لفتح أو مشاركة ملفات Word.")
        }
        outputFile
    }

    private fun pruneOldExports(exportsDir: File, maxAgeMillis: Long = 24L * 60L * 60L * 1000L) {
        val cutoff = System.currentTimeMillis() - maxAgeMillis
        exportsDir.listFiles()?.forEach { file ->
            if (file.isFile && file.lastModified() < cutoff) {
                file.delete()
            }
        }
    }

    private fun writeZipEntry(zip: ZipOutputStream, name: String, content: String) {
        zip.putNextEntry(ZipEntry(name))
        zip.write(content.toByteArray(Charsets.UTF_8))
        zip.closeEntry()
    }

    private fun buildDocumentXml(
        document: PedagogicalDocumentEntity,
        profile: ProfileEntity?,
    ): String {
        val docType = PedagogicalDocType.fromName(document.docType)
        val sb = StringBuilder()
        sb.append(
            """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
  <w:body>
""",
        )

        // Banner Header Table
        sb.append(
            buildRtlTable(
                headers = listOf("bbm-prof — وثيقة بيداغوجية رسمية (${docType.labelAr})"),
                rows = listOf(
                    listOf(document.title),
                    listOf(
                        "الأستاذ(ة): ${profile?.fullName ?: "—"}   |   المؤسسة: ${profile?.schoolName ?: "—"}   |   السنة الدراسية: ${document.academicYear}",
                    ),
                    listOf(
                        "المورد التعلمي: ${document.learningResource}   |   المدة: ${document.durationMinutes} دقيقة   |   الإصدار: v${document.versionNumber} (#${document.contentHash})",
                    ),
                ),
                headerFill = "2A8450",
            ),
        )
        sb.append(rtlParagraph("", spaceAfter = 140))

        when (docType) {
            PedagogicalDocType.LESSON_PLAN -> {
                val lesson = JsonCodec.decodeLesson(document.structuredContentJson)
                if (lesson != null) {
                    sb.append(
                        buildRtlTable(
                            headers = listOf("الميدان التعلمي", "المقطع التعلمي", "المستوى", "المادة"),
                            rows = listOf(
                                listOf(lesson.domain, lesson.section, lesson.levelName, lesson.subjectName),
                            ),
                            headerFill = "0E7C7B",
                        ),
                    )
                    sb.append(rtlParagraph("", spaceAfter = 100))
                    sb.append(rtlHeading("الكفاءة الختامية والأهداف التعلمية"))
                    sb.append(rtlParagraph(lesson.finalCompetence))
                    lesson.learningObjectives.forEach { obj ->
                        sb.append(rtlParagraph("• $obj"))
                    }

                    sb.append(rtlHeading("وضعية الانطلاق المشكلة"))
                    sb.append(rtlParagraph(lesson.problemSituation))

                    sb.append(rtlHeading("سير المراحل البيداغوجية"))
                    sb.append(
                        buildRtlTable(
                            headers = listOf("المرحلة", "الزمن", "نشاط الأستاذ", "نشاط المتعلم", "السندات ومؤشر التقويم"),
                            rows = lesson.stages.map { st ->
                                listOf(
                                    st.title,
                                    "${st.durationMinutes} د",
                                    st.teacherActivity,
                                    st.learnerActivity,
                                    "${st.teachingAids}\nالمؤشر: ${st.evaluationIndicator}",
                                )
                            },
                            headerFill = "2A8450",
                        ),
                    )

                    sb.append(rtlHeading("الحوصلة التركيبية (الإرساء المعرفي)"))
                    sb.append(rtlParagraph(lesson.institutionalSummary))
                    if (lesson.homeworkOrExtension.isNotBlank()) {
                        sb.append(rtlHeading("الامتداد / الواجب المنزلي"))
                        sb.append(rtlParagraph(lesson.homeworkOrExtension))
                    }
                    if (lesson.visualSupports.isNotEmpty()) {
                        sb.append(rtlHeading("السندات البصرية المرفقة"))
                        lesson.visualSupports.forEach { vs ->
                            sb.append(rtlParagraph("• ${vs.title} (${vs.figureRef} — ${vs.bookTitle}، ص ${vs.pageNumber}): ${vs.caption}"))
                        }
                    }
                }
            }

            PedagogicalDocType.GROUP_SHEET -> {
                val sheet = JsonCodec.decodeGroupSheet(document.structuredContentJson)
                if (sheet != null) {
                    sb.append(rtlHeading("السياق المقدم للأفواج"))
                    sb.append(rtlParagraph(sheet.contextSituation))

                    sb.append(rtlHeading("قواعد عمل الفوج"))
                    sheet.groupRules.forEach { r -> sb.append(rtlParagraph("• $r")) }

                    sb.append(rtlHeading("مهام الفوج"))
                    sb.append(
                        buildRtlTable(
                            headers = listOf("المهمة", "الزمن", "التعليمات", "السند المرفق", "المنتوج المنتظر"),
                            rows = sheet.tasks.map { t ->
                                listOf(
                                    t.label,
                                    "${t.timeMinutes} د",
                                    t.instructions,
                                    t.documentSupport,
                                    t.expectedOutputFormat,
                                )
                            },
                            headerFill = "0E7C7B",
                        ),
                    )

                    if (sheet.hintsWithoutConclusion.isNotEmpty()) {
                        sb.append(rtlHeading("توجيهات مساعدة (دون كشف الاستنتاج)"))
                        sheet.hintsWithoutConclusion.forEach { h -> sb.append(rtlParagraph("• $h")) }
                    }
                    if (sheet.selfEvaluationChecklist.isNotEmpty()) {
                        sb.append(rtlHeading("شبكة التقويم الذاتي"))
                        sheet.selfEvaluationChecklist.forEach { c -> sb.append(rtlParagraph("☐ $c")) }
                    }
                }
            }

            PedagogicalDocType.PRESENTATION -> {
                val pres = JsonCodec.decodePresentation(document.structuredContentJson)
                if (pres != null) {
                    sb.append(rtlHeading(pres.title))
                    sb.append(rtlParagraph(pres.subtitle))
                    sb.append(
                        buildRtlTable(
                            headers = listOf("الشريحة", "المحتوى المعروض", "المقترح البصري", "مذكرات الأستاذ"),
                            rows = pres.slides.map { s ->
                                listOf(
                                    "شريحة ${s.slideNumber}: ${s.title}",
                                    s.bulletPoints.joinToString("\n• ", prefix = "• "),
                                    s.visualSuggestion,
                                    s.teacherNotes,
                                )
                            },
                            headerFill = "2A8450",
                        ),
                    )
                }
            }
        }

        val citations = JsonCodec.decodeCitations(document.citationsJson)
        if (citations.isNotEmpty()) {
            sb.append(rtlHeading("الإحالات والمراجع الرسمية"))
            citations.forEach { c ->
                sb.append(rtlParagraph("• ${c.docTitle} (${c.docType}، ص ${c.pageNumber}): ${c.excerpt}"))
            }
        }

        sb.append(rtlParagraph("تم التصدير بتنسيق Word (.docx) العربي المتوافق للطباعة عبر تطبيق bbm-prof.", colorHex = "4B5563"))
        sb.append(
            """    <w:sectPr>
      <w:bidi/>
      <w:pgSz w:w="11906" w:h="16838"/>
      <w:pgMar w:top="900" w:right="900" w:bottom="900" w:left="900"/>
    </w:sectPr>
  </w:body>
</w:document>""",
        )
        return sb.toString()
    }

    private fun rtlHeading(text: String): String =
        rtlParagraph(text, bold = true, sizeHalfPts = 26, colorHex = "2A8450", spaceBefore = 180, spaceAfter = 80)

    private fun rtlParagraph(
        text: String,
        bold: Boolean = false,
        sizeHalfPts: Int = 22,
        colorHex: String = "0A1910",
        spaceBefore: Int = 40,
        spaceAfter: Int = 80,
    ): String {
        val lines = text.split('\n')
        val runs = lines.joinToString("<w:br/>") { line ->
            """<w:r>
        <w:rPr>
          <w:rtl/>
          ${if (bold) "<w:b/><w:bCs/>" else ""}
          <w:color w:val="$colorHex"/>
          <w:sz w:val="$sizeHalfPts"/><w:szCs w:val="$sizeHalfPts"/>
        </w:rPr>
        <w:t xml:space="preserve">${escapeXml(line)}</w:t>
      </w:r>"""
        }
        return """    <w:p>
      <w:pPr>
        <w:bidi/>
        <w:jc w:val="right"/>
        <w:spacing w:before="$spaceBefore" w:after="$spaceAfter"/>
      </w:pPr>
      $runs
    </w:p>
"""
    }

    private fun buildRtlTable(
        headers: List<String>,
        rows: List<List<String>>,
        headerFill: String,
    ): String {
        val sb = StringBuilder()
        sb.append(
            """    <w:tbl>
      <w:tblPr>
        <w:bidiVisual/>
        <w:tblW w:w="5000" w:type="pct"/>
        <w:tblBorders>
          <w:top w:val="single" w:sz="6" w:space="0" w:color="CDE2D4"/>
          <w:bottom w:val="single" w:sz="6" w:space="0" w:color="CDE2D4"/>
          <w:left w:val="single" w:sz="6" w:space="0" w:color="CDE2D4"/>
          <w:right w:val="single" w:sz="6" w:space="0" w:color="CDE2D4"/>
          <w:insideH w:val="single" w:sz="4" w:space="0" w:color="CDE2D4"/>
          <w:insideV w:val="single" w:sz="4" w:space="0" w:color="CDE2D4"/>
        </w:tblBorders>
      </w:tblPr>
""",
        )
        sb.append("      <w:tr>\n")
        headers.forEach { h ->
            sb.append(tableCell(h, bold = true, fillHex = headerFill, textColorHex = "FFFFFF"))
        }
        sb.append("      </w:tr>\n")
        rows.forEachIndexed { idx, row ->
            val fill = if (idx % 2 == 1) "F3F9F5" else "FFFFFF"
            sb.append("      <w:tr>\n")
            row.forEach { cell ->
                sb.append(tableCell(cell, bold = false, fillHex = fill, textColorHex = "0A1910"))
            }
            sb.append("      </w:tr>\n")
        }
        sb.append("    </w:tbl>\n")
        return sb.toString()
    }

    private fun tableCell(
        text: String,
        bold: Boolean,
        fillHex: String,
        textColorHex: String,
    ): String = """        <w:tc>
          <w:tcPr>
            <w:shd w:val="clear" w:color="auto" w:fill="$fillHex"/>
            <w:tcMar>
              <w:top w:w="90" w:type="dxa"/>
              <w:bottom w:w="90" w:type="dxa"/>
              <w:left w:w="110" w:type="dxa"/>
              <w:right w:w="110" w:type="dxa"/>
            </w:tcMar>
          </w:tcPr>
      ${rtlParagraph(text, bold = bold, sizeHalfPts = 20, colorHex = textColorHex, spaceBefore = 20, spaceAfter = 20)}
        </w:tc>
"""

    private fun escapeXml(raw: String): String {
        val sb = StringBuilder(raw.length)
        for (ch in raw) {
            when (ch) {
                '&' -> sb.append("&amp;")
                '<' -> sb.append("&lt;")
                '>' -> sb.append("&gt;")
                '"' -> sb.append("&quot;")
                '\'' -> sb.append("&apos;")
                else -> {
                    if (ch == '\t' || ch >= ' ') sb.append(ch)
                }
            }
        }
        return sb.toString()
    }

    private const val CONTENT_TYPES_XML = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/word/document.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml"/>
  <Override PartName="/word/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.styles+xml"/>
</Types>"""

    private const val ROOT_RELS_XML = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="word/document.xml"/>
</Relationships>"""

    private const val DOC_RELS_XML = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>
</Relationships>"""

    private const val STYLES_XML = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<w:styles xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
  <w:docDefaults>
    <w:rPrDefault>
      <w:rPr>
        <w:rFonts w:ascii="Arial" w:hAnsi="Arial" w:cs="Arial"/>
        <w:sz w:val="22"/><w:szCs w:val="22"/>
        <w:rtl/>
      </w:rPr>
    </w:rPrDefault>
    <w:pPrDefault>
      <w:pPr><w:bidi/></w:pPr>
    </w:pPrDefault>
  </w:docDefaults>
</w:styles>"""
}
