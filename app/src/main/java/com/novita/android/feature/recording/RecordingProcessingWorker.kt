package com.novita.android.feature.recording

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.novita.android.NovitaAndroidApplication
import com.novita.android.core.database.entity.SummaryEntity
import com.novita.android.core.database.entity.TranscriptChunkEntity
import com.novita.android.core.database.entity.TranscriptEntity
import com.novita.android.core.model.RecordingStatus
import com.novita.android.core.model.SummaryTimelineItem
import com.novita.android.feature.settings.AiProvider
import kotlinx.coroutines.flow.first
import java.util.UUID

class RecordingProcessingWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val recordingId = inputData.getString(KEY_RECORDING_ID) ?: return Result.failure()
        val app = applicationContext as NovitaAndroidApplication
        val container = app.container
        val repository = container.recordingRepository
        val settings = container.settingsRepository.settings.first()
        val recording = repository.getRecording(recordingId) ?: return Result.failure()

        if (settings.aiProvider != AiProvider.OPENAI_CLOUD) {
            repository.markFailed(
                recordingId = recordingId,
                progress = 0,
                errorMessage = "현재는 OpenAI Cloud 처리만 연결되어 있습니다.",
            )
            return Result.failure()
        }

        return runCatching {
            repository.markProcessing(recordingId, RecordingStatus.TRANSCRIBING, 20)
            val transcriptText = container.openAiGateway.transcribeAudio(
                audioPath = recording.audioUri,
                languageHint = "ko",
            )
            val transcriptChunks = chunkTranscript(recordingId, transcriptText)
            repository.saveTranscript(
                transcript = TranscriptEntity(
                    id = UUID.randomUUID().toString(),
                    recordingId = recordingId,
                    language = "ko",
                    fullText = transcriptText,
                    createdAtEpochMs = System.currentTimeMillis(),
                ),
                chunks = transcriptChunks,
            )
            repository.markProcessing(recordingId, RecordingStatus.TRANSCRIBED, 55)

            if (settings.autoSummarize) {
                repository.markProcessing(recordingId, RecordingStatus.SUMMARIZING, 80)
                val summaryMd = container.openAiGateway.summarizeTranscript(transcriptText)
                val timelineEntries = extractTimeline(summaryMd)
                repository.saveSummary(
                    SummaryEntity(
                        id = UUID.randomUUID().toString(),
                        recordingId = recordingId,
                        summaryMd = summaryMd,
                        actionItemsJson = encodeStringList(extractActionItems(summaryMd)),
                        keywordsJson = encodeStringList(extractKeywords(summaryMd)),
                        timelineJson = encodeStringList(
                            timelineEntries.map { entry -> "${entry.label}: ${entry.detail}" },
                        ),
                        modelName = settings.summaryModel,
                        createdAtEpochMs = System.currentTimeMillis(),
                    ),
                    timelineEntries = timelineEntries,
                )
            }

            repository.markProcessing(recordingId, RecordingStatus.READY, 100)
            Result.success()
        }.getOrElse { error ->
            repository.markFailed(
                recordingId = recordingId,
                progress = 0,
                errorMessage = error.message ?: "처리 중 알 수 없는 오류가 발생했습니다.",
            )
            Result.failure()
        }
    }

    companion object {
        private const val KEY_RECORDING_ID = "recording_id"
        private const val CHUNK_CHAR_LIMIT = 1600
        private const val CHUNK_OVERLAP = 240

        fun enqueue(context: Context, recordingId: String) {
            val request = OneTimeWorkRequestBuilder<RecordingProcessingWorker>()
                .setInputData(
                    Data.Builder()
                        .putString(KEY_RECORDING_ID, recordingId)
                        .build(),
                )
                .addTag("recording:$recordingId")
                .build()

            WorkManager.getInstance(context).enqueueUniqueWork(
                "recording:$recordingId",
                ExistingWorkPolicy.REPLACE,
                request,
            )
        }

        private fun chunkTranscript(
            recordingId: String,
            transcript: String,
        ): List<TranscriptChunkEntity> {
            val normalized = transcript.trim()
            if (normalized.isEmpty()) {
                return emptyList()
            }

            val chunks = mutableListOf<TranscriptChunkEntity>()
            var start = 0
            var index = 0
            while (start < normalized.length) {
                val end = minOf(normalized.length, start + CHUNK_CHAR_LIMIT)
                val content = normalized.substring(start, end).trim()
                if (content.isNotEmpty()) {
                    chunks += TranscriptChunkEntity(
                        id = UUID.randomUUID().toString(),
                        recordingId = recordingId,
                        chunkIndex = index,
                        startMs = 0L,
                        endMs = 0L,
                        content = content,
                        tokenCount = null,
                    )
                    index += 1
                }
                if (end >= normalized.length) {
                    break
                }
                start = maxOf(0, end - CHUNK_OVERLAP)
            }
            return chunks
        }

        private fun extractActionItems(summaryMd: String): List<String> {
            val normalized = summaryMd.lines().map { it.trim() }
            val sectionLines = mutableListOf<String>()
            var inActionSection = false
            normalized.forEach { line ->
                if (line.startsWith("#")) {
                    val heading = line.lowercase()
                    inActionSection = heading.contains("action") ||
                        heading.contains("todo") ||
                        heading.contains("할 일") ||
                        heading.contains("액션") ||
                        heading.contains("next step")
                    return@forEach
                }
                if (inActionSection && line.startsWith("- ")) {
                    sectionLines += line.removePrefix("- ").trim()
                }
            }
            if (sectionLines.isNotEmpty()) {
                return sectionLines
            }
            return normalized
                .filter { it.startsWith("- ") || it.startsWith("* ") }
                .map { it.drop(2).trim() }
                .filter { it.isNotEmpty() }
                .take(5)
        }

        private fun extractKeywords(summaryMd: String): List<String> {
            val keywordSection = summaryMd.lines()
                .map { it.trim() }
                .firstOrNull { line ->
                    val lowered = line.lowercase()
                    lowered.startsWith("keywords:") || lowered.startsWith("키워드:")
                }
            if (keywordSection != null) {
                return keywordSection.substringAfter(":")
                    .split(",", "·", "/")
                    .map { it.trim().removePrefix("#") }
                    .filter { it.length >= 2 }
                    .distinct()
                    .take(8)
            }

            return summaryMd
                .replace(Regex("[^\\p{L}\\p{N}\\s#-]"), " ")
                .split(Regex("\\s+"))
                .map { it.trim().removePrefix("#") }
                .filter { token -> token.length >= 2 && token.none(Char::isDigit) }
                .groupingBy { it }
                .eachCount()
                .entries
                .sortedByDescending { it.value }
                .map { it.key }
                .distinct()
                .take(8)
        }

        private fun extractTimeline(summaryMd: String): List<SummaryTimelineItem> {
            val normalizedLines = summaryMd.lines().map { it.trim() }
            val sectionLines = mutableListOf<String>()
            var inTimelineSection = false

            normalizedLines.forEach { line ->
                if (line.startsWith("#")) {
                    val heading = line.lowercase()
                    inTimelineSection = heading.contains("timeline") || heading.contains("타임라인")
                    return@forEach
                }
                if (inTimelineSection && (line.startsWith("- ") || line.startsWith("* "))) {
                    sectionLines += line.drop(2).trim()
                }
            }

            return sectionLines.mapIndexed { index, line ->
                val parts = line.split(":", limit = 2)
                val label = parts.firstOrNull()?.trim().orEmpty()
                val detail = parts.getOrNull(1)?.trim().orEmpty()
                SummaryTimelineItem(
                    index = index,
                    label = label.ifBlank { "Step ${index + 1}" },
                    detail = detail.ifBlank { line },
                )
            }
        }
    }
}
