package com.example.core.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.core.auth.SessionManager

@Database(
    entities = [
        ProfileEntity::class,
        SubjectEntity::class,
        LevelEntity::class,
        ReferenceDocumentEntity::class,
        DocumentChunkEntity::class,
        TemplateEntity::class,
        PedagogicalDocumentEntity::class,
        DocumentShareEntity::class,
    ],
    version = 3,
    exportSchema = false,
)
abstract class BbmProfDatabase : RoomDatabase() {
    abstract fun dao(): BbmProfDao

    companion object {
        @Volatile
        private var INSTANCE: BbmProfDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                val defaultOwner = SessionManager.DEFAULT_STARTER_TEACHER_ID
                val defaultPhone = SessionManager.DEFAULT_STARTER_PHONE

                db.execSQL("ALTER TABLE profiles ADD COLUMN phoneNumber TEXT NOT NULL DEFAULT '$defaultPhone'")
                db.execSQL("UPDATE profiles SET id = '$defaultOwner', phoneNumber = '$defaultPhone' WHERE id = 'local_teacher'")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_profiles_phoneNumber ON profiles(phoneNumber)")

                db.execSQL("UPDATE reference_documents SET ownerId = '$defaultOwner' WHERE ownerId = 'local_teacher'")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_reference_documents_ownerId ON reference_documents(ownerId)")

                db.execSQL("UPDATE templates SET ownerId = '$defaultOwner' WHERE ownerId = 'local_teacher'")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_templates_ownerId ON templates(ownerId)")

                db.execSQL("UPDATE pedagogical_documents SET ownerId = '$defaultOwner' WHERE ownerId = 'local_teacher'")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_pedagogical_documents_ownerId ON pedagogical_documents(ownerId)")

                db.execSQL("ALTER TABLE document_shares ADD COLUMN ownerId TEXT NOT NULL DEFAULT '$defaultOwner'")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_document_shares_ownerId ON document_shares(ownerId)")
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `profiles_new` (
                        `id` TEXT NOT NULL,
                        `phoneNumber` TEXT,
                        `email` TEXT,
                        `authMethod` TEXT NOT NULL,
                        `primarySubjectId` TEXT NOT NULL,
                        `isPhoneVerified` INTEGER NOT NULL,
                        `fullName` TEXT NOT NULL,
                        `schoolName` TEXT NOT NULL,
                        `educationDirectorate` TEXT NOT NULL,
                        `assignedSubjectsCsv` TEXT NOT NULL,
                        `assignedLevelsCsv` TEXT NOT NULL,
                        `academicYear` TEXT NOT NULL,
                        `preferredTemplateStyle` TEXT NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    """
                    INSERT INTO `profiles_new` (
                        `id`, `phoneNumber`, `email`, `authMethod`, `primarySubjectId`, `isPhoneVerified`,
                        `fullName`, `schoolName`, `educationDirectorate`, `assignedSubjectsCsv`,
                        `assignedLevelsCsv`, `academicYear`, `preferredTemplateStyle`, `updatedAt`
                    )
                    SELECT
                        `id`,
                        CASE WHEN `phoneNumber` = '' THEN NULL ELSE `phoneNumber` END,
                        NULL,
                        'PHONE',
                        'subj_snv',
                        0,
                        `fullName`, `schoolName`, `educationDirectorate`, `assignedSubjectsCsv`,
                        `assignedLevelsCsv`, `academicYear`, `preferredTemplateStyle`, `updatedAt`
                    FROM `profiles`
                    """.trimIndent(),
                )
                db.execSQL("DROP TABLE `profiles`")
                db.execSQL("ALTER TABLE `profiles_new` RENAME TO `profiles`")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_profiles_phoneNumber` ON `profiles` (`phoneNumber`)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_profiles_email` ON `profiles` (`email`)")
            }
        }

        fun getInstance(context: Context): BbmProfDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    BbmProfDatabase::class.java,
                    "bbm_prof_v1.db",
                ).addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
