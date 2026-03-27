package com.novita.android.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.novita.android.core.database.entity.TranscriptChunkEntity
import com.novita.android.core.database.entity.TranscriptEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface TranscriptDao {
    @Query("SELECT * FROM transcripts WHERE recordingId = :recordingId LIMIT 1")
    suspend fun getTranscript(recordingId: String): TranscriptEntity?

    @Query("SELECT * FROM transcripts WHERE recordingId = :recordingId LIMIT 1")
    fun observeTranscript(recordingId: String): Flow<TranscriptEntity?>

    @Query("SELECT * FROM transcript_chunks WHERE recordingId = :recordingId ORDER BY chunkIndex ASC")
    fun observeChunks(recordingId: String): Flow<List<TranscriptChunkEntity>>

    @Query("SELECT * FROM transcript_chunks WHERE recordingId = :recordingId ORDER BY chunkIndex ASC")
    suspend fun getChunks(recordingId: String): List<TranscriptChunkEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTranscript(transcript: TranscriptEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertChunks(chunks: List<TranscriptChunkEntity>)

    @Query("DELETE FROM transcript_chunks WHERE recordingId = :recordingId")
    suspend fun deleteChunks(recordingId: String)

    @Query("DELETE FROM transcripts WHERE recordingId = :recordingId")
    suspend fun deleteTranscript(recordingId: String)

    @Transaction
    suspend fun replaceTranscript(
        transcript: TranscriptEntity,
        chunks: List<TranscriptChunkEntity>,
    ) {
        upsertTranscript(transcript)
        deleteChunks(transcript.recordingId)
        if (chunks.isNotEmpty()) {
            insertChunks(chunks)
        }
    }

    @Transaction
    suspend fun deleteForRecording(recordingId: String) {
        deleteChunks(recordingId)
        deleteTranscript(recordingId)
    }
}
