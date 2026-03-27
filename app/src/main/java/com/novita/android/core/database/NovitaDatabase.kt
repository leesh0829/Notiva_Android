package com.novita.android.core.database

import android.content.Context
import androidx.room.migration.Migration
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import com.novita.android.core.database.dao.QaCitationDao
import com.novita.android.core.database.dao.QaMessageDao
import com.novita.android.core.database.dao.RecordingDao
import com.novita.android.core.database.dao.SummaryDao
import com.novita.android.core.database.dao.SummaryTimelineDao
import com.novita.android.core.database.dao.TranscriptDao
import com.novita.android.core.database.entity.QaCitationEntity
import com.novita.android.core.database.entity.QaMessageEntity
import com.novita.android.core.database.entity.RecordingEntity
import com.novita.android.core.database.entity.SummaryEntity
import com.novita.android.core.database.entity.SummaryTimelineEntryEntity
import com.novita.android.core.database.entity.TranscriptChunkEntity
import com.novita.android.core.database.entity.TranscriptEntity

@Database(
    entities = [
        RecordingEntity::class,
        TranscriptEntity::class,
        TranscriptChunkEntity::class,
        SummaryEntity::class,
        SummaryTimelineEntryEntity::class,
        QaMessageEntity::class,
        QaCitationEntity::class,
    ],
    version = 2,
    exportSchema = false,
)
abstract class NovitaDatabase : RoomDatabase() {
    abstract fun recordingDao(): RecordingDao
    abstract fun transcriptDao(): TranscriptDao
    abstract fun summaryDao(): SummaryDao
    abstract fun summaryTimelineDao(): SummaryTimelineDao
    abstract fun qaMessageDao(): QaMessageDao
    abstract fun qaCitationDao(): QaCitationDao

    companion object {
        @Volatile
        private var instance: NovitaDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `summary_timeline_entries` (
                        `id` TEXT NOT NULL,
                        `recordingId` TEXT NOT NULL,
                        `entryIndex` INTEGER NOT NULL,
                        `label` TEXT NOT NULL,
                        `detail` TEXT NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent(),
                )
                database.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `qa_citations` (
                        `id` TEXT NOT NULL,
                        `qaMessageId` TEXT NOT NULL,
                        `recordingId` TEXT NOT NULL,
                        `chunkIndex` INTEGER NOT NULL,
                        `excerpt` TEXT NOT NULL,
                        `createdAtEpochMs` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent(),
                )
            }
        }

        fun get(context: Context): NovitaDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    NovitaDatabase::class.java,
                    "novita.db",
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { instance = it }
            }
        }
    }
}
