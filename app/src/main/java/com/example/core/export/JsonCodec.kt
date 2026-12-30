package com.example.core.export

import com.example.data.model.CanonicalLessonContent
import com.example.data.model.CitationRef
import com.example.data.model.GroupSheetContent
import com.example.data.model.PresentationContent
import com.example.data.model.QualityReport
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory

object JsonCodec {
    val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val lessonAdapter = moshi.adapter(CanonicalLessonContent::class.java).indent("  ")
    private val groupSheetAdapter = moshi.adapter(GroupSheetContent::class.java).indent("  ")
    private val presentationAdapter = moshi.adapter(PresentationContent::class.java).indent("  ")
    private val qualityAdapter = moshi.adapter(QualityReport::class.java).indent("  ")
    private val citationListType = Types.newParameterizedType(List::class.java, CitationRef::class.java)
    private val citationListAdapter = moshi.adapter<List<CitationRef>>(citationListType).indent("  ")

    fun encodeLesson(content: CanonicalLessonContent): String = lessonAdapter.toJson(content)
    fun decodeLesson(json: String): CanonicalLessonContent? =
        runCatching { lessonAdapter.fromJson(json) }.getOrNull()

    fun encodeGroupSheet(content: GroupSheetContent): String = groupSheetAdapter.toJson(content)
    fun decodeGroupSheet(json: String): GroupSheetContent? =
        runCatching { groupSheetAdapter.fromJson(json) }.getOrNull()

    fun encodePresentation(content: PresentationContent): String = presentationAdapter.toJson(content)
    fun decodePresentation(json: String): PresentationContent? =
        runCatching { presentationAdapter.fromJson(json) }.getOrNull()

    fun encodeQualityReport(report: QualityReport): String = qualityAdapter.toJson(report)
    fun decodeQualityReport(json: String): QualityReport? =
        runCatching { qualityAdapter.fromJson(json) }.getOrNull()

    fun encodeCitations(citations: List<CitationRef>): String = citationListAdapter.toJson(citations)
    fun decodeCitations(json: String): List<CitationRef> =
        runCatching { citationListAdapter.fromJson(json) }.getOrNull().orEmpty()
}
