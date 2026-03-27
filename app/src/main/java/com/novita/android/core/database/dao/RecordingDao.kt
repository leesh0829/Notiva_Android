package com.novita.android.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.novita.android.core.database.entity.RecordingEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface RecordingDao {
    @Query(
        """
        SELECT * FROM recordings
        WHERE deletedAtEpochMs IS NULL
        ORDER BY createdAtEpochMs DESC
        """,
    )
    fun observeActive(): Flow<List<RecordingEntity>>

    @Query(
        """
        SELECT * FROM recordings
        WHERE deletedAtEpochMs IS NOT NULL
        ORDER BY deletedAtEpochMs DESC
        """,
    )
    fun observeTrash(): Flow<List<RecordingEntity>>

    @Query("SELECT * FROM recordings WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): RecordingEntity?

    @Query("SELECT * FROM recordings WHERE id = :id LIMIT 1")
    fun observeById(id: String): Flow<RecordingEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(recording: RecordingEntity)

    @Update
    suspend fun update(recording: RecordingEntity)

    @Query(
        """
        UPDATE recordings
        SET status = :status,
            progress = :progress,
            updatedAtEpochMs = :updatedAtEpochMs,
            errorMessage = :errorMessage
        WHERE id = :id
        """,
    )
    suspend fun updateProcessingState(
        id: String,
        status: String,
        progress: Int,
        updatedAtEpochMs: Long,
        errorMessage: String?,
    )

    @Query(
        """
        UPDATE recordings
        SET deletedAtEpochMs = :deletedAtEpochMs,
            updatedAtEpochMs = :deletedAtEpochMs
        WHERE id = :id
        """,
    )
    suspend fun moveToTrash(id: String, deletedAtEpochMs: Long)

    @Query(
        """
        UPDATE recordings
        SET deletedAtEpochMs = NULL,
            updatedAtEpochMs = :updatedAtEpochMs
        WHERE id = :id
        """,
    )
    suspend fun restoreFromTrash(id: String, updatedAtEpochMs: Long)

    @Query(
        """
        UPDATE recordings
        SET isFavorite = :isFavorite,
            updatedAtEpochMs = :updatedAtEpochMs
        WHERE id = :id
        """,
    )
    suspend fun updateFavorite(
        id: String,
        isFavorite: Boolean,
        updatedAtEpochMs: Long,
    )

    @Query(
        """
        UPDATE recordings
        SET title = :title,
            updatedAtEpochMs = :updatedAtEpochMs
        WHERE id = :id
        """,
    )
    suspend fun updateTitle(
        id: String,
        title: String,
        updatedAtEpochMs: Long,
    )

    @Query(
        """
        UPDATE recordings
        SET folderName = :folderName,
            updatedAtEpochMs = :updatedAtEpochMs
        WHERE id = :id
        """,
    )
    suspend fun updateFolder(
        id: String,
        folderName: String?,
        updatedAtEpochMs: Long,
    )

    @Query(
        """
        UPDATE recordings
        SET noteMd = :noteMd,
            updatedAtEpochMs = :updatedAtEpochMs
        WHERE id = :id
        """,
    )
    suspend fun updateNote(
        id: String,
        noteMd: String,
        updatedAtEpochMs: Long,
    )

    @Query(
        """
        UPDATE recordings
        SET audioUri = :audioUri,
            updatedAtEpochMs = :updatedAtEpochMs
        WHERE id = :id
        """,
    )
    suspend fun updateAudioUri(
        id: String,
        audioUri: String,
        updatedAtEpochMs: Long,
    )
}
