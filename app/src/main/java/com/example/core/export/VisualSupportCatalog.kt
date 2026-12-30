package com.example.core.export

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.annotation.DrawableRes
import com.example.R
import com.example.data.model.IllustratedSupport
import java.io.File

object VisualSupportCatalog {
    const val KEY_DIGESTION_STARCH = "digestion_starch"
    const val KEY_VILLUS_ABSORPTION = "villus_absorption"

    @DrawableRes
    fun drawableResFor(key: String?): Int? = when (key) {
        KEY_DIGESTION_STARCH -> R.drawable.img_doc_digestion_starch_1798555850419
        KEY_VILLUS_ABSORPTION -> R.drawable.img_doc_villus_absorption_1798555851490
        else -> null
    }

    private const val MAX_DECODABLE_DIMENSION = 8192

    fun isSafeVisualSupportFile(context: Context, uri: Uri): Boolean {
        if (uri.scheme?.lowercase() != "file") return false
        val rawPath = uri.path ?: return false
        return runCatching {
            val allowedDir = File(context.filesDir, "visual_supports").canonicalFile
            val targetFile = File(rawPath).canonicalFile
            targetFile.path.startsWith(allowedDir.path + File.separator)
        }.getOrDefault(false)
    }

    fun isSafeExternalContentUri(context: Context, uri: Uri): Boolean {
        if (uri.scheme?.lowercase() != "content") return false
        val authority = uri.authority?.lowercase().orEmpty()
        val ownAuthority = "${context.packageName}.fileprovider".lowercase()
        return authority.isNotBlank() && authority != ownAuthority
    }

    fun modelForCompose(context: Context, support: IllustratedSupport): Any? {
        val rawUri = support.localImageUri
        if (!rawUri.isNullOrBlank()) {
            val parsed = Uri.parse(rawUri)
            return when (parsed.scheme?.lowercase()) {
                "file" -> if (isSafeVisualSupportFile(context, parsed)) parsed else null
                "content" -> if (isSafeExternalContentUri(context, parsed)) parsed else null
                else -> null
            }
        }
        return drawableResFor(support.drawableKey)
    }

    fun loadBitmap(context: Context, support: IllustratedSupport, maxDim: Int = 900): Bitmap? {
        val raw = runCatching {
            val rawUri = support.localImageUri
            if (!rawUri.isNullOrBlank()) {
                val uri = Uri.parse(rawUri)
                when (uri.scheme?.lowercase()) {
                    "file" -> {
                        if (!isSafeVisualSupportFile(context, uri)) return null
                        val targetPath = uri.path ?: return null
                        val targetFile = File(targetPath).canonicalFile
                        decodeDownsampledFile(targetFile, maxDim)
                    }
                    "content" -> {
                        if (!isSafeExternalContentUri(context, uri)) return null
                        decodeDownsampledUri(context, uri, maxDim)
                    }
                    else -> null
                }
            } else {
                val resId = drawableResFor(support.drawableKey) ?: return null
                BitmapFactory.decodeResource(context.resources, resId)
            }
        }.getOrNull() ?: return null

        val largest = maxOf(raw.width, raw.height)
        if (largest <= maxDim) return raw
        val ratio = maxDim.toFloat() / largest.toFloat()
        val scaled = Bitmap.createScaledBitmap(
            raw,
            (raw.width * ratio).toInt().coerceAtLeast(1),
            (raw.height * ratio).toInt().coerceAtLeast(1),
            true,
        )
        if (scaled !== raw) {
            raw.recycle()
        }
        return scaled
    }

    private fun decodeDownsampledFile(file: File, maxDim: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, bounds)
        if (bounds.outWidth !in 1..MAX_DECODABLE_DIMENSION || bounds.outHeight !in 1..MAX_DECODABLE_DIMENSION) {
            return null
        }
        val sample = computeInSampleSize(bounds.outWidth, bounds.outHeight, maxDim)
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        return BitmapFactory.decodeFile(file.path, opts)
    }

    private fun decodeDownsampledUri(context: Context, uri: Uri, maxDim: Int): Bitmap? {
        val mime = context.contentResolver.getType(uri)
        if (mime != null && !mime.lowercase().startsWith("image/")) {
            return null
        }
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, bounds)
        }
        if (bounds.outWidth !in 1..MAX_DECODABLE_DIMENSION || bounds.outHeight !in 1..MAX_DECODABLE_DIMENSION) {
            return null
        }
        val sample = computeInSampleSize(bounds.outWidth, bounds.outHeight, maxDim)
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        return context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, opts)
        }
    }

    private fun computeInSampleSize(width: Int, height: Int, maxDim: Int): Int {
        var inSampleSize = 1
        if (width > maxDim || height > maxDim) {
            val halfW = width / 2
            val halfH = height / 2
            while ((halfW / inSampleSize) >= maxDim && (halfH / inSampleSize) >= maxDim) {
                inSampleSize *= 2
            }
        }
        return inSampleSize.coerceAtLeast(1)
    }

    fun builtInLibrary(subjectId: String): List<IllustratedSupport> =
        if (subjectId == "subj_snv") {
            listOf(
                digestionStarchSupport(),
                villusAbsorptionSupport(),
            )
        } else {
            emptyList()
        }

    fun digestionStarchSupport(forGroupSheet: Boolean = false): IllustratedSupport = IllustratedSupport(
        id = if (forGroupSheet) "vs_digestion_sheet" else "vs_digestion_lesson",
        title = if (forGroupSheet) {
            "سند مصوّر: تجربة الكشف عن تحول النشاء"
        } else {
            "رسم تخطيطي: تحول النشاء إلى مالتوز ونتائج الكواشف"
        },
        figureRef = "الوثيقة 1 • النشاط 1",
        bookTitle = "الكتاب المدرسي للعلوم الطبيعية والحياة - 4م",
        pageNumber = 14,
        drawableKey = KEY_DIGESTION_STARCH,
        caption = if (forGroupSheet) {
            "أنبوب اختبار بماء اليود (أزرق بنفسجي) وأنبوب بمحلول فهلنغ الساخن (راسب أحمر آجوري)، مع تمثيل تخطيطي لتجزئة سلسلة النشاء."
        } else {
            "يُظهر الرسم تحول سلسلة النشاء إلى جزيئات مالتوز بفعل الأميلاز اللعابي، ونتائج الكشف بماء اليود ومحلول فهلنغ المطابقة للكتاب المدرسي."
        },
        isTextbookVerified = true,
        pedagogicalHint = "لاحظ تغيّر اللون بين الأنبوبين واربطه بوظيفة الإنزيم الهاضم.",
    )

    fun villusAbsorptionSupport(forGroupSheet: Boolean = false): IllustratedSupport = IllustratedSupport(
        id = if (forGroupSheet) "vs_villus_sheet" else "vs_villus_lesson",
        title = "مقطع تخطيطي: بنية الزغابة المعوية",
        figureRef = "الوثيقة 2 • النشاط 2",
        bookTitle = "الكتاب المدرسي للعلوم الطبيعية والحياة - 4م",
        pageNumber = 22,
        drawableKey = KEY_VILLUS_ABSORPTION,
        caption = if (forGroupSheet) {
            "مقطع طولي يوضح الجدار الظهاري الرقيق، شبكة الشعيرات الدموية (أحمر/أزرق)، والوعاء البلغمي المركزي (أصفر)."
        } else {
            "تُبرز البنية التشريحية للزغابة المعوية سطح التماس الواسع وغناها بالشعيرات الدموية والوعاء اللمفاوي لتسهيل امتصاص المغذيات."
        },
        isTextbookVerified = true,
        pedagogicalHint = "حدّد المسار الذي تسلكه المغذيات انطلاقاً من لمعة المعي الدقيق.",
    )

    fun suggestForTopic(
        topic: String,
        subjectId: String = "subj_snv",
        forGroupSheet: Boolean = false,
    ): List<IllustratedSupport> {
        if (subjectId != "subj_snv") return emptyList()
        val normalized = topic.lowercase()
        return when {
            normalized.contains("زغاب") || normalized.contains("امتصاص") || normalized.contains("نقل") ->
                listOf(villusAbsorptionSupport(forGroupSheet))
            normalized.contains("هضم") || normalized.contains("نشاء") || normalized.contains("لعاب") ||
                normalized.contains("خبز") || normalized.contains("فم") || normalized.contains("مالتوز") ->
                listOf(digestionStarchSupport(forGroupSheet))
            else -> listOf(
                digestionStarchSupport(forGroupSheet),
                villusAbsorptionSupport(forGroupSheet),
            )
        }
    }
}
