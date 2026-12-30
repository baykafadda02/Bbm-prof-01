package com.example.domain.usecase

import com.example.core.database.DocumentChunkEntity
import com.example.core.database.ReferenceDocumentEntity
import com.example.data.model.ReferenceDocType
import com.example.data.model.RetrievedChunk
import com.example.data.model.VerificationGuardResult

object HybridRetrievalEngine {

    private val diacriticsRegex = Regex("[\\u0610-\\u061A\\u064B-\\u065F\\u0670\\u0640]")
    private val nonWordRegex = Regex("[^\\p{L}\\p{N}\\s]")
    private val arabicStopWords = setOf(
        "في", "من", "الى", "على", "عن", "مع", "هذا", "هذه", "ذلك", "التي", "الذي",
        "او", "ثم", "كان", "كما", "حيث", "بين", "خلال", "لدى", "نحو", "بعد", "قبل",
        "كل", "بعض", "ان", "ما", "لا", "لم", "لن", "قد", "هو", "هي",
    )

    fun normalizeArabic(text: String): String {
        return text
            .replace(diacriticsRegex, "")
            .replace('أ', 'ا')
            .replace('إ', 'ا')
            .replace('آ', 'ا')
            .replace('ى', 'ي')
            .replace('ة', 'ه')
            .replace(nonWordRegex, " ")
            .lowercase()
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    fun tokenize(text: String): List<String> {
        return normalizeArabic(text)
            .split(" ")
            .filter { it.length >= 2 && it !in arabicStopWords }
            .map { stripLightPrefix(it) }
    }

    private fun stripLightPrefix(token: String): String {
        return when {
            token.length > 4 && token.startsWith("وال") -> token.drop(3)
            token.length > 4 && token.startsWith("بال") -> token.drop(3)
            token.length > 4 && token.startsWith("كال") -> token.drop(3)
            token.length > 3 && token.startsWith("ال") -> token.drop(2)
            else -> token
        }
    }

    fun verifyReferences(activeDocs: List<ReferenceDocumentEntity>): VerificationGuardResult {
        val presentTypes = activeDocs.map { ReferenceDocType.fromName(it.docType) }.toSet()
        val requiredTypes = ReferenceDocType.entries.filter { it.requiredForGuard }
        val missing = requiredTypes.filter { it !in presentTypes }
        return if (missing.isEmpty()) {
            VerificationGuardResult(
                canProceed = true,
                missingDocTypes = emptyList(),
                presentDocTypes = presentTypes.toList(),
                message = "جميع المراجع الأساسية متوفرة ومفعّلة (${presentTypes.size} مراجع). يمكن المتابعة بأمان.",
            )
        } else {
            val missingNames = missing.joinToString("، ") { it.labelAr }
            VerificationGuardResult(
                canProceed = false,
                missingDocTypes = missing,
                presentDocTypes = presentTypes.toList(),
                message = "تم إيقاف التوليد لحماية الدقة البيداغوجية. المراجع الناقصة: $missingNames.",
            )
        }
    }

    fun retrieve(
        query: String,
        docs: List<ReferenceDocumentEntity>,
        chunks: List<DocumentChunkEntity>,
        limit: Int = 5,
    ): List<RetrievedChunk> {
        val docMap = docs.associateBy { it.id }
        val queryTokens = tokenize(query)
        val normalizedQuery = normalizeArabic(query)

        val scored = chunks.mapNotNull { chunk ->
            val doc = docMap[chunk.documentId] ?: return@mapNotNull null
            val haystack = normalizeArabic("${chunk.sectionTitle} ${chunk.contentText} ${chunk.keywordsNormalized}")
            val sectionNorm = normalizeArabic(chunk.sectionTitle)

            var score = 0f
            if (normalizedQuery.isNotBlank() && haystack.contains(normalizedQuery)) {
                score += 6.0f
            }
            if (normalizedQuery.isNotBlank() && sectionNorm.contains(normalizedQuery)) {
                score += 4.5f
            }
            for (token in queryTokens) {
                val freq = Regex(Regex.escape(token)).findAll(haystack).count()
                if (freq > 0) {
                    score += 1.5f + (freq.coerceAtMost(4) * 0.45f)
                }
                if (sectionNorm.contains(token)) {
                    score += 2.0f
                }
            }
            // Small boost for official curriculum and textbook citations
            val typeEnum = ReferenceDocType.fromName(doc.docType)
            if (typeEnum == ReferenceDocType.CURRICULUM) score += 0.6f
            if (typeEnum == ReferenceDocType.TEXTBOOK) score += 0.5f

            if (queryTokens.isEmpty()) score = 1.0f

            if (score > 0f) {
                RetrievedChunk(
                    chunkId = chunk.id,
                    documentId = doc.id,
                    documentTitle = doc.title,
                    docType = typeEnum,
                    pageNumber = chunk.pageNumber,
                    sectionTitle = chunk.sectionTitle,
                    contentText = chunk.contentText,
                    score = score,
                )
            } else {
                null
            }
        }

        return scored.sortedByDescending { it.score }.take(limit)
    }
}
