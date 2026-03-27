package com.novita.android.core.model

enum class RecordingStatus {
    UPLOADED,
    TRANSCRIBING,
    TRANSCRIBED,
    SUMMARIZING,
    READY,
    FAILED,
}

enum class RecordingSourceType {
    IMPORTED,
    DEVICE_RECORD,
}

data class RecordingItem(
    val id: String,
    val title: String,
    val audioUri: String,
    val durationMs: Long?,
    val status: RecordingStatus,
    val progress: Int,
    val isFavorite: Boolean,
    val folderName: String?,
    val noteMd: String,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long,
    val errorMessage: String?,
)

data class TranscriptItem(
    val recordingId: String,
    val language: String?,
    val fullText: String,
    val chunks: List<String>,
)

data class SummaryItem(
    val recordingId: String,
    val summaryMd: String,
    val actionItems: List<String>,
    val keywords: List<String>,
    val timeline: List<SummaryTimelineItem>,
)

data class SummaryTimelineItem(
    val index: Int,
    val label: String,
    val detail: String,
)

data class QaMessageItem(
    val id: String,
    val recordingId: String,
    val question: String,
    val answer: String,
    val citations: List<QaCitationItem>,
    val createdAtEpochMs: Long,
)

data class QaCitationItem(
    val chunkIndex: Int,
    val excerpt: String,
)

data class RecordingDetailItem(
    val recording: RecordingItem,
    val transcript: TranscriptItem?,
    val summary: SummaryItem?,
    val qaMessages: List<QaMessageItem>,
)
