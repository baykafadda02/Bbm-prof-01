package com.example.core.auth

import android.content.Context
import java.security.MessageDigest

enum class AuthMethod(val labelAr: String) {
    PHONE("رقم الهاتف"),
    EMAIL("البريد الإلكتروني");

    companion object {
        fun fromName(name: String?): AuthMethod =
            entries.firstOrNull { it.name == name } ?: PHONE
    }
}

class SessionManager(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getActiveTeacherId(): String? = prefs.getString(KEY_ACTIVE_TEACHER_ID, null)?.takeIf { it.isNotBlank() }

    fun setActiveTeacherId(teacherId: String?) {
        prefs.edit().apply {
            if (teacherId.isNullOrBlank()) {
                remove(KEY_ACTIVE_TEACHER_ID)
            } else {
                putString(KEY_ACTIVE_TEACHER_ID, teacherId)
            }
        }.apply()
    }

    fun getGenerationMode(isCloudAvailable: Boolean = false): com.example.data.model.GenerationMode {
        val saved = com.example.data.model.GenerationMode.fromName(
            prefs.getString(KEY_GENERATION_MODE, null),
            defaultMode = if (isCloudAvailable) {
                com.example.data.model.GenerationMode.CLOUD_GEMINI
            } else {
                com.example.data.model.GenerationMode.LOCAL_OFFLINE
            },
        )
        return if (saved == com.example.data.model.GenerationMode.CLOUD_GEMINI && !isCloudAvailable) {
            com.example.data.model.GenerationMode.LOCAL_OFFLINE
        } else {
            saved
        }
    }

    fun setGenerationMode(mode: com.example.data.model.GenerationMode) {
        prefs.edit().putString(KEY_GENERATION_MODE, mode.name).apply()
    }

    companion object {
        private const val PREFS_NAME = "bbm_prof_session"
        private const val KEY_ACTIVE_TEACHER_ID = "active_teacher_id"
        private const val KEY_GENERATION_MODE = "preferred_generation_mode"

        const val DEFAULT_STARTER_PHONE = "0660000000"
        const val DEFAULT_STARTER_TEACHER_ID = "teacher_0660000000"
        const val DEFAULT_STARTER_SUBJECT_ID = "subj_snv"

        private val EMAIL_REGEX = Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")

        /**
         * Normalizes Arabic/Latin digits and strips formatting characters.
         * Converts +213XXXXXXXXX / 00213XXXXXXXXX to local Algerian 0XXXXXXXXX form.
         */
        fun normalizePhone(raw: String): String {
            val westernDigits = buildString {
                for (ch in raw.trim()) {
                    when (ch) {
                        in '٠'..'٩' -> append('0' + (ch - '٠'))
                        in '۰'..'۹' -> append('0' + (ch - '۰'))
                        in '0'..'9' -> append(ch)
                    }
                }
            }
            return when {
                westernDigits.startsWith("00213") && westernDigits.length >= 14 ->
                    "0" + westernDigits.drop(5)
                westernDigits.startsWith("213") && westernDigits.length >= 12 ->
                    "0" + westernDigits.drop(3)
                else -> westernDigits
            }
        }

        fun isValidPhone(raw: String): Boolean {
            val normalized = normalizePhone(raw)
            return normalized.length in 8..15
        }

        fun teacherIdForPhone(raw: String): String {
            val normalized = normalizePhone(raw)
            return "teacher_$normalized"
        }

        fun normalizeEmail(raw: String): String = raw.trim().lowercase()

        fun isValidEmail(raw: String): Boolean {
            val normalized = normalizeEmail(raw)
            return normalized.length in 5..120 && EMAIL_REGEX.matches(normalized)
        }

        fun teacherIdForEmail(raw: String): String {
            val normalized = normalizeEmail(raw)
            val digest = MessageDigest.getInstance("SHA-256")
                .digest(normalized.toByteArray(Charsets.UTF_8))
            val hex = digest.joinToString("") { "%02x".format(it) }.take(16)
            return "teacher_mail_$hex"
        }
    }
}
