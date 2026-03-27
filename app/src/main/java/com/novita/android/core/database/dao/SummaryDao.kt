package com.novita.android.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.novita.android.core.database.entity.SummaryEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SummaryDao {
    @Query("SELECT * FROM summaries WHERE recordingId = :recordingId LIMIT 1")
    suspend fun getSummary(recordingId: String): SummaryEntity?

    @Query("SELECT * FROM summaries WHERE recordingId = :recordingId LIMIT 1")
    fun observeSummary(recordingId: String): Flow<SummaryEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(summary: SummaryEntity)

    @Query("DELETE FROM summaries WHERE recordingId = :recordingId")
    suspend fun deleteByRecordingId(recordingId: String)
}
