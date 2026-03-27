package com.novita.android.core.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "qa_messages")
data class QaMessageEntity(
    @PrimaryKey val id: String,
    val recordingId: String,
    val question: String,
    val answer: String,
    val citationsJson: String,
    val modelName: String?,
    val createdAtEpochMs: Long,
)
