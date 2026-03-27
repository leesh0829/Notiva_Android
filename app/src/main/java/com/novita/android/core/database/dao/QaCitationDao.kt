package com.novita.android.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.novita.android.core.database.entity.QaCitationEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface QaCitationDao {
    @Query(
        """
        SELECT * FROM qa_citations
        WHERE recordingId = :recordingId
        ORDER BY createdAtEpochMs ASC, chunkIndex ASC
        """,
    )
    fun observeCitations(recordingId: String): Flow<List<QaCitationEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(citations: List<QaCitationEntity>)

    @Query("DELETE FROM qa_citations WHERE qaMessageId = :qaMessageId")
    suspend fun deleteByMessageId(qaMessageId: String)

    @Query("DELETE FROM qa_citations WHERE recordingId = :recordingId")
    suspend fun deleteByRecordingId(recordingId: String)

    @Transaction
    suspend fun replaceForMessage(
        qaMessageId: String,
        citations: List<QaCitationEntity>,
    ) {
        deleteByMessageId(qaMessageId)
        if (citations.isNotEmpty()) {
            insertAll(citations)
        }
    }
}
