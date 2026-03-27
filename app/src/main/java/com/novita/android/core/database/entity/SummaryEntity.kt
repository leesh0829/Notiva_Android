package com.novita.android.core.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "summaries")
data class SummaryEntity(
    @PrimaryKey val id: String,
    val recordingId: String,
    val summaryMd: String,
    val actionItemsJson: String,
    val keywordsJson: String,
    val timelineJson: String,
    val modelName: String?,
    val createdAtEpochMs: Long,
)
