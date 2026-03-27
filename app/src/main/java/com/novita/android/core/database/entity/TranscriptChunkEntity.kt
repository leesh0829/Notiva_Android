package com.novita.android.core.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "transcript_chunks")
data class TranscriptChunkEntity(
    @PrimaryKey val id: String,
    val recordingId: String,
    val chunkIndex: Int,
    val startMs: Long,
    val endMs: Long,
    val content: String,
    val tokenCount: Int?,
)
