package com.novita.android.core.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "summary_timeline_entries")
data class SummaryTimelineEntryEntity(
    @PrimaryKey val id: String,
    val recordingId: String,
    val entryIndex: Int,
    val label: String,
    val detail: String,
)
