package com.tobiso.tobisoappnative.di

import android.content.Context
import androidx.room.Room
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.tobiso.tobisoappnative.db.AppDatabase
import com.tobiso.tobisoappnative.db.dao.AddendumDao
import com.tobiso.tobisoappnative.db.dao.AiChatDao
import com.tobiso.tobisoappnative.db.dao.CategoryDao
import com.tobiso.tobisoappnative.db.dao.EventDao
import com.tobiso.tobisoappnative.db.dao.ExerciseDao
import com.tobiso.tobisoappnative.db.dao.ExerciseCategoryDao
import com.tobiso.tobisoappnative.db.dao.ExercisePostDao
import com.tobiso.tobisoappnative.db.dao.PostDao
import com.tobiso.tobisoappnative.db.dao.QuestionDao
import com.tobiso.tobisoappnative.db.dao.QuestionPostDao
import com.tobiso.tobisoappnative.db.dao.FeedbackDao
import com.tobiso.tobisoappnative.db.dao.JsonCacheDao
import com.tobiso.tobisoappnative.db.dao.RelatedPostDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton
import timber.log.Timber

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    val MIGRATION_1_2 = object : Migration(1, 2) {
        override fun migrate(database: SupportSQLiteDatabase) {
            database.execSQL(
                """CREATE TABLE IF NOT EXISTS ai_chat_sessions (
                    id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    postId INTEGER NOT NULL,
                    postTitle TEXT NOT NULL,
                    startedAt INTEGER NOT NULL,
                    lastMessageAt INTEGER NOT NULL,
                    lastMessagePreview TEXT NOT NULL DEFAULT '',
                    messageCount INTEGER NOT NULL DEFAULT 0
                )"""
            )
            database.execSQL(
                """CREATE TABLE IF NOT EXISTS ai_chat_messages (
                    id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    sessionId INTEGER NOT NULL,
                    role TEXT NOT NULL,
                    content TEXT NOT NULL,
                    timestamp INTEGER NOT NULL,
                    FOREIGN KEY(sessionId) REFERENCES ai_chat_sessions(id) ON DELETE CASCADE
                )"""
            )
            database.execSQL(
                "CREATE INDEX IF NOT EXISTS index_ai_chat_messages_sessionId ON ai_chat_messages(sessionId)"
            )
            Timber.d("Applying migration 1->2: created ai_chat_sessions and ai_chat_messages tables")
        }
    }

    val MIGRATION_2_3 = object : Migration(2, 3) {
        override fun migrate(database: SupportSQLiteDatabase) {
            database.execSQL("ALTER TABLE posts ADD COLUMN versionsJson TEXT")
            database.execSQL("ALTER TABLE questions_posts ADD COLUMN versionsJson TEXT")
            Timber.d("Applying migration 2->3: added versionsJson to posts and questions_posts")
        }
    }

    val MIGRATION_3_4 = object : Migration(3, 4) {
        override fun migrate(database: SupportSQLiteDatabase) {
            database.execSQL(
                """CREATE TABLE IF NOT EXISTS exercise_post (
                    exerciseId INTEGER NOT NULL,
                    postId INTEGER NOT NULL,
                    PRIMARY KEY(exerciseId, postId)
                )"""
            )
            database.execSQL(
                "CREATE INDEX IF NOT EXISTS index_exercise_post_postId ON exercise_post(postId)"
            )
            Timber.d("Applying migration 3->4: added exercise_post join table")
        }
    }

    val MIGRATION_4_5 = object : Migration(4, 5) {
        override fun migrate(database: SupportSQLiteDatabase) {
            database.execSQL(
                """CREATE TABLE IF NOT EXISTS pending_feedback (
                    id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    name TEXT NOT NULL,
                    email TEXT NOT NULL,
                    message TEXT NOT NULL,
                    platform TEXT NOT NULL,
                    createdAt INTEGER NOT NULL,
                    retryCount INTEGER NOT NULL DEFAULT 0
                )"""
            )
            Timber.d("Applying migration 4->5: added pending_feedback table")
        }
    }

    val MIGRATION_5_6 = object : Migration(5, 6) {
        override fun migrate(database: SupportSQLiteDatabase) {
            database.execSQL(
                """CREATE TABLE IF NOT EXISTS exercise_category (
                    exerciseId INTEGER NOT NULL,
                    categoryId INTEGER NOT NULL,
                    PRIMARY KEY(exerciseId, categoryId)
                )"""
            )
            database.execSQL(
                "CREATE INDEX IF NOT EXISTS index_exercise_category_categoryId ON exercise_category(categoryId)"
            )
            Timber.d("Applying migration 5->6: added exercise_category join table")
        }
    }

    val MIGRATION_6_7 = object : Migration(6, 7) {
        override fun migrate(database: SupportSQLiteDatabase) {
            database.execSQL("ALTER TABLE categories ADD COLUMN description TEXT")
            Timber.d("Applying migration 6->7: added description column to categories")
        }
    }

    val MIGRATION_7_8 = object : Migration(7, 8) {
        override fun migrate(database: SupportSQLiteDatabase) {
            listOf(
                "type TEXT", "scope TEXT", "classId INTEGER", "className TEXT", "groupId INTEGER",
                "groupName TEXT", "createdByUserId INTEGER", "createdByName TEXT", "customColor TEXT",
                "themesJson TEXT", "ownerKey TEXT"
            ).forEach { database.execSQL("ALTER TABLE events ADD COLUMN $it") }
            Timber.d("Applying migration 7->8: added class/scope/theme columns to events")
        }
    }

    val MIGRATION_8_9 = object : Migration(8, 9) {
        override fun migrate(database: SupportSQLiteDatabase) {
            database.execSQL("ALTER TABLE pending_feedback ADD COLUMN title TEXT NOT NULL DEFAULT ''")
            database.execSQL("ALTER TABLE pending_feedback ADD COLUMN type TEXT NOT NULL DEFAULT 'Bug'")
            Timber.d("Applying migration 8->9: added title/type to pending_feedback")
        }
    }

    val MIGRATION_9_10 = object : Migration(9, 10) {
        override fun migrate(database: SupportSQLiteDatabase) {
            database.execSQL("ALTER TABLE posts ADD COLUMN sortOrder INTEGER")
            database.execSQL("ALTER TABLE categories ADD COLUMN sortLabel TEXT")
            Timber.d("Applying migration 9->10: added posts.sortOrder and categories.sortLabel")
        }
    }

    val MIGRATION_10_11 = object : Migration(10, 11) {
        override fun migrate(database: SupportSQLiteDatabase) {
            database.execSQL(
                "CREATE TABLE IF NOT EXISTS `json_cache` (`ownerKey` TEXT NOT NULL, `cacheKey` TEXT NOT NULL, " +
                    "`json` TEXT NOT NULL, `savedAt` INTEGER NOT NULL, PRIMARY KEY(`ownerKey`, `cacheKey`))"
            )
            Timber.d("Applying migration 10->11: added json_cache")
        }
    }

    val MIGRATION_11_12 = object : Migration(11, 12) {
        override fun migrate(database: SupportSQLiteDatabase) {
            database.execSQL("ALTER TABLE events ADD COLUMN isInBakalari INTEGER NOT NULL DEFAULT 0")
            Timber.d("Applying migration 11->12: added events.isInBakalari")
        }
    }

    /** Every migration, in order; shared by Hilt and [AppDatabase.getInstance] (used by workers). */
    val ALL_MIGRATIONS: Array<Migration> get() = arrayOf(
        MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6,
        MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9, MIGRATION_9_10, MIGRATION_10_11,
        MIGRATION_11_12
    )

    @Provides
    @Singleton
    fun provideAppDatabase(@ApplicationContext context: Context): AppDatabase =
        Room.databaseBuilder(context, AppDatabase::class.java, "tobiso_offline.db")
            .addMigrations(*ALL_MIGRATIONS)
            .build()

    @Provides
    fun provideCategoryDao(db: AppDatabase): CategoryDao = db.categoryDao()

    @Provides
    fun providePostDao(db: AppDatabase): PostDao = db.postDao()

    @Provides
    fun provideQuestionPostDao(db: AppDatabase): QuestionPostDao = db.questionPostDao()

    @Provides
    fun provideQuestionDao(db: AppDatabase): QuestionDao = db.questionDao()

    @Provides
    fun provideEventDao(db: AppDatabase): EventDao = db.eventDao()

    @Provides
    fun provideAddendumDao(db: AppDatabase): AddendumDao = db.addendumDao()

    @Provides
    fun provideRelatedPostDao(db: AppDatabase): RelatedPostDao = db.relatedPostDao()

    @Provides
    fun provideExerciseDao(db: AppDatabase): ExerciseDao = db.exerciseDao()

    @Provides
    fun provideExercisePostDao(db: AppDatabase): ExercisePostDao = db.exercisePostDao()

    @Provides
    fun provideExerciseCategoryDao(db: AppDatabase): ExerciseCategoryDao = db.exerciseCategoryDao()

    @Provides
    fun provideAiChatDao(db: AppDatabase): AiChatDao = db.aiChatDao()

    @Provides
    fun provideFeedbackDao(db: AppDatabase): FeedbackDao = db.feedbackDao()

    @Provides
    fun provideJsonCacheDao(db: AppDatabase): JsonCacheDao = db.jsonCacheDao()
}
