package com.novita.android.feature.recording

import com.novita.android.core.database.dao.QaCitationDao
import com.novita.android.core.database.dao.QaMessageDao
import com.novita.android.core.database.dao.RecordingDao
import com.novita.android.core.database.dao.SummaryDao
import com.novita.android.core.database.dao.SummaryTimelineDao
import com.novita.android.core.database.dao.TranscriptDao
import com.novita.android.core.database.entity.QaCitationEntity
import com.novita.android.core.database.entity.QaMessageEntity
import com.novita.android.core.database.entity.RecordingEntity
import com.novita.android.core.database.entity.SummaryEntity
import com.novita.android.core.database.entity.SummaryTimelineEntryEntity
import com.novita.android.core.database.entity.TranscriptChunkEntity
import com.novita.android.core.database.entity.TranscriptEntity
import com.novita.android.core.model.QaCitationItem
import com.novita.android.core.model.QaMessageItem
import com.novita.android.core.model.RecordingDetailItem
import com.novita.android.core.model.RecordingItem
import com.novita.android.core.model.RecordingSourceType
import com.novita.android.core.model.RecordingStatus
import com.novita.android.core.model.SummaryItem
import com.novita.android.core.model.SummaryTimelineItem
import com.novita.android.core.model.TranscriptItem
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import java.io.File
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.UUID

class RecordingLocalRepository(
    private val recordingDao: RecordingDao,
    private val transcriptDao: TranscriptDao,
    private val summaryDao: SummaryDao,
    private val summaryTimelineDao: SummaryTimelineDao,
    private val qaMessageDao: QaMessageDao,
    private val qaCitationDao: QaCitationDao,
) {
    fun observeLibrary(): Flow<List<RecordingItem>> {
        return recordingDao.observeActive().map { rows -> rows.map { it.toModel() } }
    }

    fun observeTrash(): Flow<List<RecordingItem>> {
        return recordingDao.observeTrash().map { rows -> rows.map { it.toModel() } }
    }

    fun observeDetail(recordingId: String): Flow<RecordingDetailItem?> {
        return combine(
            recordingDao.observeById(recordingId),
            transcriptDao.observeTranscript(recordingId),
            transcriptDao.observeChunks(recordingId),
            observeSummaryItem(recordingId),
            observeQaMessages(recordingId),
        ) { recording, transcript, chunks, summary, qaMessages ->
            val recordingItem = recording?.toModel() ?: return@combine null
            RecordingDetailItem(
                recording = recordingItem,
                transcript = transcript?.toModel(chunks),
                summary = summary,
                qaMessages = qaMessages,
            )
        }
    }

    suspend fun getRecording(recordingId: String): RecordingEntity? {
        return recordingDao.getById(recordingId)
    }

    suspend fun getTranscript(recordingId: String): TranscriptEntity? {
        return transcriptDao.getTranscript(recordingId)
    }

    suspend fun upsertRecording(recording: RecordingEntity) {
        recordingDao.upsert(recording)
    }

    suspend fun createDeviceRecording(
        clip: RecordedClip,
        titleHint: String? = null,
        folderName: String? = null,
        noteMd: String = "",
    ): RecordingEntity {
        val now = System.currentTimeMillis()
        val entity = RecordingEntity(
            id = clip.recordingId,
            title = titleHint?.trim().takeUnless { it.isNullOrBlank() } ?: defaultTitle(now),
            audioUri = clip.outputFile.absolutePath,
            durationMs = clip.durationMs,
            sourceType = RecordingSourceType.DEVICE_RECORD.name,
            status = RecordingStatus.UPLOADED.name,
            progress = 5,
            isFavorite = false,
            folderName = folderName?.trim().takeUnless { it.isNullOrBlank() },
            noteMd = noteMd,
            createdAtEpochMs = now,
            updatedAtEpochMs = now,
            deletedAtEpochMs = null,
            errorMessage = null,
        )
        recordingDao.upsert(entity)
        return entity
    }

    suspend fun createImportedRecording(
        audioPath: String,
        durationMs: Long? = null,
        displayName: String? = null,
        titleHint: String? = null,
        folderName: String? = null,
        noteMd: String = "",
    ): RecordingEntity {
        val now = System.currentTimeMillis()
        val resolvedTitle = titleHint?.trim().takeUnless { it.isNullOrBlank() }
            ?: displayName?.trim()?.substringBeforeLast(".")?.takeUnless { it.isBlank() }
            ?: defaultTitle(now)
        val entity = RecordingEntity(
            id = UUID.randomUUID().toString(),
            title = resolvedTitle,
            audioUri = audioPath,
            durationMs = durationMs,
            sourceType = RecordingSourceType.IMPORTED.name,
            status = RecordingStatus.UPLOADED.name,
            progress = 5,
            isFavorite = false,
            folderName = folderName?.trim().takeUnless { it.isNullOrBlank() },
            noteMd = noteMd,
            createdAtEpochMs = now,
            updatedAtEpochMs = now,
            deletedAtEpochMs = null,
            errorMessage = null,
        )
        recordingDao.upsert(entity)
        return entity
    }

    suspend fun markProcessing(
        recordingId: String,
        status: RecordingStatus,
        progress: Int,
    ) {
        recordingDao.updateProcessingState(
            id = recordingId,
            status = status.name,
            progress = progress,
            updatedAtEpochMs = System.currentTimeMillis(),
            errorMessage = null,
        )
    }

    suspend fun markFailed(
        recordingId: String,
        progress: Int,
        errorMessage: String,
    ) {
        recordingDao.updateProcessingState(
            id = recordingId,
            status = RecordingStatus.FAILED.name,
            progress = progress,
            updatedAtEpochMs = System.currentTimeMillis(),
            errorMessage = errorMessage,
        )
    }

    suspend fun saveTranscript(
        transcript: TranscriptEntity,
        chunks: List<TranscriptChunkEntity>,
    ) {
        transcriptDao.replaceTranscript(transcript, chunks)
    }

    suspend fun saveSummary(
        summary: SummaryEntity,
        timelineEntries: List<SummaryTimelineItem>,
    ) {
        summaryDao.upsert(summary)
        summaryTimelineDao.replaceForRecording(
            recordingId = summary.recordingId,
            entries = timelineEntries.mapIndexed { index, item ->
                SummaryTimelineEntryEntity(
                    id = "${summary.recordingId}:$index",
                    recordingId = summary.recordingId,
                    entryIndex = item.index,
                    label = item.label,
                    detail = item.detail,
                )
            },
        )
    }

    suspend fun appendQaMessage(message: QaMessageEntity) {
        qaMessageDao.insert(message)
    }

    suspend fun askQuestion(
        recordingId: String,
        question: String,
        answer: String,
        citations: List<QaCitationItem>,
    ): QaMessageEntity {
        val createdAt = System.currentTimeMillis()
        val entity = QaMessageEntity(
            id = UUID.randomUUID().toString(),
            recordingId = recordingId,
            question = question.trim(),
            answer = answer.trim(),
            citationsJson = "",
            modelName = "gpt-4.1-mini",
            createdAtEpochMs = createdAt,
        )
        qaMessageDao.insert(entity)
        qaCitationDao.replaceForMessage(
            qaMessageId = entity.id,
            citations = citations.mapIndexed { index, citation ->
                QaCitationEntity(
                    id = "${entity.id}:$index",
                    qaMessageId = entity.id,
                    recordingId = recordingId,
                    chunkIndex = citation.chunkIndex,
                    excerpt = citation.excerpt.trim(),
                    createdAtEpochMs = createdAt,
                )
            },
        )
        return entity
    }

    suspend fun moveToTrash(recordingId: String) {
        recordingDao.moveToTrash(recordingId, System.currentTimeMillis())
    }

    suspend fun restoreFromTrash(recordingId: String) {
        recordingDao.restoreFromTrash(recordingId, System.currentTimeMillis())
    }

    suspend fun updateFavorite(
        recordingId: String,
        isFavorite: Boolean,
    ) {
        recordingDao.updateFavorite(recordingId, isFavorite, System.currentTimeMillis())
    }

    suspend fun updateTitle(
        recordingId: String,
        title: String,
    ) {
        val normalized = title.trim()
        require(normalized.isNotEmpty()) { "제목을 입력해주세요." }
        recordingDao.updateTitle(recordingId, normalized, System.currentTimeMillis())
    }

    suspend fun updateFolder(
        recordingId: String,
        folderName: String?,
    ) {
        recordingDao.updateFolder(
            id = recordingId,
            folderName = folderName?.trim().takeUnless { it.isNullOrBlank() },
            updatedAtEpochMs = System.currentTimeMillis(),
        )
    }

    suspend fun deleteAudio(recordingId: String) {
        val recording = recordingDao.getById(recordingId) ?: return
        if (recording.audioUri.isNotBlank()) {
            runCatching { File(recording.audioUri).delete() }
        }
        recordingDao.updateAudioUri(
            id = recordingId,
            audioUri = "",
            updatedAtEpochMs = System.currentTimeMillis(),
        )
    }

    suspend fun resetForReanalysis(recordingId: String) {
        summaryTimelineDao.deleteByRecordingId(recordingId)
        summaryDao.deleteByRecordingId(recordingId)
        transcriptDao.deleteForRecording(recordingId)
        qaCitationDao.deleteByRecordingId(recordingId)
        qaMessageDao.deleteByRecordingId(recordingId)
        recordingDao.updateProcessingState(
            id = recordingId,
            status = RecordingStatus.UPLOADED.name,
            progress = 5,
            updatedAtEpochMs = System.currentTimeMillis(),
            errorMessage = null,
        )
    }

    suspend fun clearSummary(recordingId: String) {
        summaryTimelineDao.deleteByRecordingId(recordingId)
        summaryDao.deleteByRecordingId(recordingId)
        recordingDao.updateProcessingState(
            id = recordingId,
            status = RecordingStatus.TRANSCRIBED.name,
            progress = 55,
            updatedAtEpochMs = System.currentTimeMillis(),
            errorMessage = null,
        )
    }

    suspend fun updateNote(
        recordingId: String,
        noteMd: String,
    ) {
        recordingDao.updateNote(
            id = recordingId,
            noteMd = noteMd,
            updatedAtEpochMs = System.currentTimeMillis(),
        )
    }

    private fun defaultTitle(now: Long): String {
        return "새 녹음 ${
            TITLE_FORMATTER.format(
                Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault()),
            )
        }"
    }

    private fun observeSummaryItem(recordingId: String): Flow<SummaryItem?> {
        return combine(
            summaryDao.observeSummary(recordingId),
            summaryTimelineDao.observeEntries(recordingId),
        ) { summary, timelineEntries ->
            summary?.toModel(timelineEntries)
        }
    }

    private fun observeQaMessages(recordingId: String): Flow<List<QaMessageItem>> {
        return combine(
            qaMessageDao.observeMessages(recordingId),
            qaCitationDao.observeCitations(recordingId),
        ) { messages, citations ->
            val citationsByMessageId = citations.groupBy { it.qaMessageId }
            messages.map { message ->
                message.toModel(citationsByMessageId[message.id].orEmpty())
            }
        }
    }
}

private fun RecordingEntity.toModel(): RecordingItem {
    val resolvedStatus = runCatching { RecordingStatus.valueOf(status) }
        .getOrDefault(RecordingStatus.UPLOADED)
    return RecordingItem(
        id = id,
        title = title,
        audioUri = audioUri,
        durationMs = durationMs,
        status = resolvedStatus,
        progress = progress,
        isFavorite = isFavorite,
        folderName = folderName,
        noteMd = noteMd,
        createdAtEpochMs = createdAtEpochMs,
        updatedAtEpochMs = updatedAtEpochMs,
        errorMessage = errorMessage,
    )
}

private fun TranscriptEntity.toModel(chunks: List<TranscriptChunkEntity>): TranscriptItem {
    return TranscriptItem(
        recordingId = recordingId,
        language = language,
        fullText = fullText,
        chunks = chunks.map { it.content },
    )
}

private fun SummaryEntity.toModel(
    timelineEntries: List<SummaryTimelineEntryEntity>,
): SummaryItem {
    return SummaryItem(
        recordingId = recordingId,
        summaryMd = summaryMd,
        actionItems = decodeStringList(actionItemsJson),
        keywords = decodeStringList(keywordsJson),
        timeline = timelineEntries.map { entry ->
            SummaryTimelineItem(
                index = entry.entryIndex,
                label = entry.label,
                detail = entry.detail,
            )
        },
    )
}

private fun QaMessageEntity.toModel(
    citations: List<QaCitationEntity>,
): QaMessageItem {
    return QaMessageItem(
        id = id,
        recordingId = recordingId,
        question = question,
        answer = answer,
        citations = citations.map { citation ->
            QaCitationItem(
                chunkIndex = citation.chunkIndex,
                excerpt = citation.excerpt,
            )
        },
        createdAtEpochMs = createdAtEpochMs,
    )
}

private val TITLE_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("MM-dd HH:mm")

fun encodeStringList(values: List<String>): String {
    val array = JSONArray()
    values.forEach { value ->
        array.put(value)
    }
    return array.toString()
}

private fun decodeStringList(raw: String): List<String> {
    if (raw.isBlank()) {
        return emptyList()
    }
    return runCatching {
        val array = JSONArray(raw)
        buildList {
            for (index in 0 until array.length()) {
                val value = array.optString(index).trim()
                if (value.isNotEmpty()) {
                    add(value)
                }
            }
        }
    }.getOrDefault(emptyList())
}
