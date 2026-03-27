package com.novita.android.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.novita.android.core.database.entity.SummaryTimelineEntryEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SummaryTimelineDao {
    @Query(
        """
        SELECT * FROM summary_timeline_entries
        WHERE recordingId = :recordingId
        ORDER BY entryIndex ASC
        """,
    )
    fun observeEntries(recordingId: String): Flow<List<SummaryTimelineEntryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entries: List<SummaryTimelineEntryEntity>)

    @Query("DELETE FROM summary_timeline_entries WHERE recordingId = :recordingId")
    suspend fun deleteByRecordingId(recordingId: String)

    @Transaction
    suspend fun replaceForRecording(
        recordingId: String,
        entries: List<SummaryTimelineEntryEntity>,
    ) {
        deleteByRecordingId(recordingId)
        if (entries.isNotEmpty()) {
            insertAll(entries)
        }
    }
}
