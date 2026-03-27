package com.novita.android.core.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "recordings")
data class RecordingEntity(
    @PrimaryKey val id: String,
    val title: String,
    val audioUri: String,
    val durationMs: Long?,
    val sourceType: String,
    val status: String,
    val progress: Int,
    val isFavorite: Boolean,
    val folderName: String?,
    val noteMd: String,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long,
    val deletedAtEpochMs: Long?,
    val errorMessage: String?,
)
