package com.novita.android.core.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "transcripts")
data class TranscriptEntity(
    @PrimaryKey val id: String,
    val recordingId: String,
    val language: String?,
    val fullText: String,
    val createdAtEpochMs: Long,
)
