package com.novita.android.core.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "qa_citations")
data class QaCitationEntity(
    @PrimaryKey val id: String,
    val qaMessageId: String,
    val recordingId: String,
    val chunkIndex: Int,
    val excerpt: String,
    val createdAtEpochMs: Long,
)
