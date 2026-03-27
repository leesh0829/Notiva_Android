package com.novita.android.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.novita.android.core.database.entity.QaMessageEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface QaMessageDao {
    @Query(
        """
        SELECT * FROM qa_messages
        WHERE recordingId = :recordingId
        ORDER BY createdAtEpochMs ASC
        """,
    )
    fun observeMessages(recordingId: String): Flow<List<QaMessageEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(message: QaMessageEntity)

    @Query("DELETE FROM qa_messages WHERE recordingId = :recordingId")
    suspend fun deleteByRecordingId(recordingId: String)
}
