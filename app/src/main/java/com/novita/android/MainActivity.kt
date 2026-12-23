package com.novita.android

import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.lifecycleScope
import com.novita.android.core.database.entity.SummaryEntity
import com.novita.android.core.model.QaCitationItem
import com.novita.android.core.model.RecordingDetailItem
import com.novita.android.core.model.RecordingItem
import com.novita.android.core.model.RecordingStatus
import com.novita.android.feature.recording.RecorderSession
import com.novita.android.feature.recording.RecordingProcessingWorker
import com.novita.android.feature.recording.encodeStringList
import com.novita.android.feature.settings.AiSettings
import com.novita.android.ui.NovitaApp
import java.io.File
import java.util.UUID
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private var appUpdates: AppUpdateController? = null
    private val container by lazy { (application as NovitaAndroidApplication).container }
    private var activeSession by mutableStateOf<RecorderSession?>(null)
    private var activityMessage by mutableStateOf<String?>(null)
    private var selectedRecordingId by mutableStateOf<String?>(null)
    private var pendingDraft by mutableStateOf(RecordingDraft())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            val settings by container.settingsRepository.settings.collectAsState(initial = AiSettings())
            val recordings by container.recordingRepository.observeLibrary().collectAsState(initial = emptyList<RecordingItem>())
            val trashRecordings by container.recordingRepository.observeTrash().collectAsState(initial = emptyList<RecordingItem>())
            val selectedDetailState = selectedRecordingId?.let { recordingId ->
                container.recordingRepository.observeDetail(recordingId).collectAsState(initial = null)
            }
            val selectedDetail: RecordingDetailItem? = selectedDetailState?.value

            NovitaApp(
                settings = settings,
                recordings = recordings,
                trashRecordings = trashRecordings,
                selectedDetail = selectedDetail,
                activeSession = activeSession,
                activityMessage = activityMessage,
                onSaveSettings = { next ->
                    lifecycleScope.launch {
                        container.settingsRepository.update(next)
                        activityMessage = "앱 설정을 저장했습니다."
                    }
                },
                onResetApiKey = {
                    lifecycleScope.launch {
                        container.settingsRepository.clearApiKey()
                        activityMessage = "저장된 API 키를 삭제했습니다."
                    }
                },
                onStartRecording = ::handleStartRecording,
                onPauseRecording = ::handlePauseRecording,
                onResumeRecording = ::handleResumeRecording,
                onStopRecording = ::handleStopRecording,
                onImportAudio = ::handleImportAudio,
                onOpenRecording = { recordingId -> selectedRecordingId = recordingId },
                onSaveNote = ::handleSaveNote,
                onAskQuestion = ::handleAskQuestion,
                onToggleFavorite = ::handleToggleFavorite,
                onMoveToTrash = ::handleMoveToTrash,
                onRestoreFromTrash = ::handleRestoreFromTrash,
                onUpdateTitle = ::handleUpdateTitle,
                onUpdateFolder = ::handleUpdateFolder,
                onRetryAnalysis = ::handleRetryAnalysis,
                onRegenerateSummary = ::handleRegenerateSummary,
                onDeleteAudio = ::handleDeleteAudio,
                onDismissMessage = { activityMessage = null },
            )
        }
        appUpdates = AppUpdateController.attach(this)
    }

    override fun onDestroy() {
        appUpdates?.close()
        super.onDestroy()
    }

    private fun handleStartRecording(
        titleHint: String?,
        folderName: String?,
        noteMd: String,
    ) {
        runCatching {
            pendingDraft = RecordingDraft(
                titleHint = titleHint,
                folderName = folderName,
                noteMd = noteMd,
            )
            activeSession = container.recorderController.start(titleHint)
            activityMessage = "녹음을 시작했습니다."
        }.onFailure { error ->
            pendingDraft = RecordingDraft()
            activityMessage = error.message ?: "녹음을 시작하지 못했습니다."
        }
    }

    private fun handlePauseRecording() {
        runCatching {
            activeSession = container.recorderController.pause()
            activityMessage = "녹음을 일시정지했습니다."
        }.onFailure { error ->
            activityMessage = error.message ?: "녹음을 일시정지하지 못했습니다."
        }
    }

    private fun handleResumeRecording() {
        runCatching {
            activeSession = container.recorderController.resume()
            activityMessage = "녹음을 다시 시작했습니다."
        }.onFailure { error ->
            activityMessage = error.message ?: "녹음을 다시 시작하지 못했습니다."
        }
    }

    private fun handleStopRecording() {
        lifecycleScope.launch {
            val draft = pendingDraft
            runCatching {
                val clip = container.recorderController.stop()
                activeSession = null
                val saved = container.recordingRepository.createDeviceRecording(
                    clip = clip,
                    titleHint = draft.titleHint,
                    folderName = draft.folderName,
                    noteMd = draft.noteMd,
                )
                RecordingProcessingWorker.enqueue(applicationContext, saved.id)
                pendingDraft = RecordingDraft()
                activityMessage = "녹음을 저장했고 전사/요약 작업을 백그라운드로 등록했습니다."
            }.onFailure { error ->
                activeSession = null
                pendingDraft = RecordingDraft()
                activityMessage = error.message ?: "녹음 종료 처리에 실패했습니다."
            }
        }
    }

    private fun handleImportAudio(
        titleHint: String?,
        folderName: String?,
        noteMd: String,
        audioUri: Uri,
    ) {
        lifecycleScope.launch {
            runCatching {
                val imported = copyImportedAudio(audioUri)
                val saved = container.recordingRepository.createImportedRecording(
                    audioPath = imported.absolutePath,
                    displayName = imported.displayName,
                    titleHint = titleHint,
                    folderName = folderName,
                    noteMd = noteMd,
                )
                RecordingProcessingWorker.enqueue(applicationContext, saved.id)
                selectedRecordingId = saved.id
                activityMessage = "오디오 파일을 가져왔고 전사/요약 작업을 등록했습니다."
            }.onFailure { error ->
                activityMessage = error.message ?: "오디오 파일을 가져오지 못했습니다."
            }
        }
    }

    private fun handleAskQuestion(
        recordingId: String,
        transcriptChunks: List<String>,
        question: String,
    ) {
        val normalizedQuestion = question.trim()
        if (normalizedQuestion.isEmpty()) {
            activityMessage = "질문 내용을 입력해주세요."
            return
        }
        if (transcriptChunks.isEmpty()) {
            activityMessage = "전사가 완료된 뒤에 질문할 수 있습니다."
            return
        }

        lifecycleScope.launch {
            runCatching {
                val evidenceChunks = selectEvidenceChunks(normalizedQuestion, transcriptChunks)
                val answer = container.openAiGateway.answerQuestion(
                    evidenceChunks.map { it.content },
                    normalizedQuestion,
                )
                container.recordingRepository.askQuestion(
                    recordingId = recordingId,
                    question = normalizedQuestion,
                    answer = answer,
                    citations = evidenceChunks.map { evidence ->
                        QaCitationItem(
                            chunkIndex = evidence.chunkNumber,
                            excerpt = evidence.content,
                        )
                    },
                )
                activityMessage = "질문 답변을 저장했습니다."
            }.onFailure { error ->
                activityMessage = error.message ?: "질문 처리에 실패했습니다."
            }
        }
    }

    private fun handleSaveNote(
        recordingId: String,
        noteMd: String,
    ) {
        lifecycleScope.launch {
            runCatching {
                container.recordingRepository.updateNote(recordingId, noteMd)
                activityMessage = "노트를 저장했습니다."
            }.onFailure { error ->
                activityMessage = error.message ?: "노트 저장에 실패했습니다."
            }
        }
    }

    private fun handleToggleFavorite(
        recordingId: String,
        isFavorite: Boolean,
    ) {
        lifecycleScope.launch {
            runCatching {
                container.recordingRepository.updateFavorite(recordingId, isFavorite)
            }.onFailure { error ->
                activityMessage = error.message ?: "중요보드 상태를 바꾸지 못했습니다."
            }
        }
    }

    private fun handleMoveToTrash(recordingId: String) {
        lifecycleScope.launch {
            runCatching {
                container.recordingRepository.moveToTrash(recordingId)
                if (selectedRecordingId == recordingId) {
                    selectedRecordingId = null
                }
                activityMessage = "휴지통으로 이동했습니다."
            }.onFailure { error ->
                activityMessage = error.message ?: "휴지통 이동에 실패했습니다."
            }
        }
    }

    private fun handleRestoreFromTrash(recordingId: String) {
        lifecycleScope.launch {
            runCatching {
                container.recordingRepository.restoreFromTrash(recordingId)
                activityMessage = "휴지통에서 복구했습니다."
            }.onFailure { error ->
                activityMessage = error.message ?: "복구에 실패했습니다."
            }
        }
    }

    private fun handleUpdateTitle(
        recordingId: String,
        title: String,
    ) {
        lifecycleScope.launch {
            runCatching {
                container.recordingRepository.updateTitle(recordingId, title)
                activityMessage = "제목을 변경했습니다."
            }.onFailure { error ->
                activityMessage = error.message ?: "제목 변경에 실패했습니다."
            }
        }
    }

    private fun handleUpdateFolder(
        recordingId: String,
        folderName: String?,
    ) {
        lifecycleScope.launch {
            runCatching {
                container.recordingRepository.updateFolder(recordingId, folderName)
                activityMessage = "폴더를 변경했습니다."
            }.onFailure { error ->
                activityMessage = error.message ?: "폴더 변경에 실패했습니다."
            }
        }
    }

    private fun handleRetryAnalysis(recordingId: String) {
        lifecycleScope.launch {
            runCatching {
                val recording = container.recordingRepository.getRecording(recordingId)
                    ?: error("녹음 정보를 찾을 수 없습니다.")
                require(recording.audioUri.isNotBlank()) { "오디오 파일이 없어 재분석할 수 없습니다." }
                require(File(recording.audioUri).exists()) { "오디오 파일이 없어 재분석할 수 없습니다." }
                container.recordingRepository.resetForReanalysis(recordingId)
                RecordingProcessingWorker.enqueue(applicationContext, recordingId)
                activityMessage = "AI 재분석을 다시 시작했습니다."
            }.onFailure { error ->
                activityMessage = error.message ?: "AI 재분석을 시작하지 못했습니다."
            }
        }
    }

    private fun handleRegenerateSummary(recordingId: String) {
        lifecycleScope.launch {
            runCatching {
                val transcript = container.recordingRepository.getTranscript(recordingId)
                    ?: error("전사가 없어 요약만 재생성할 수 없습니다.")
                val settings = container.settingsRepository.settings.first()
                container.recordingRepository.clearSummary(recordingId)
                container.recordingRepository.markProcessing(
                    recordingId = recordingId,
                    status = RecordingStatus.SUMMARIZING,
                    progress = 80,
                )
                val summaryMd = container.openAiGateway.summarizeTranscript(transcript.fullText)
                val timelineEntries = extractTimeline(summaryMd)
                container.recordingRepository.saveSummary(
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
                container.recordingRepository.markProcessing(
                    recordingId = recordingId,
                    status = RecordingStatus.READY,
                    progress = 100,
                )
                activityMessage = "요약만 다시 생성했습니다."
            }.onFailure { error ->
                container.recordingRepository.markFailed(
                    recordingId = recordingId,
                    progress = 0,
                    errorMessage = error.message ?: "요약 재생성에 실패했습니다.",
                )
                activityMessage = error.message ?: "요약 재생성에 실패했습니다."
            }
        }
    }

    private fun handleDeleteAudio(recordingId: String) {
        lifecycleScope.launch {
            runCatching {
                container.recordingRepository.deleteAudio(recordingId)
                activityMessage = "음성 파일을 삭제했습니다."
            }.onFailure { error ->
                activityMessage = error.message ?: "음성 파일 삭제에 실패했습니다."
            }
        }
    }

    private fun selectEvidenceChunks(
        question: String,
        chunks: List<String>,
    ): List<EvidenceChunk> {
        val tokens = question.lowercase()
            .split(Regex("\\s+"))
            .map { it.trim() }
            .filter { it.length >= 2 }
        if (tokens.isEmpty()) {
            return chunks.take(3).mapIndexed { index, chunk ->
                EvidenceChunk(
                    chunkNumber = index + 1,
                    content = chunk,
                )
            }
        }
        return chunks
            .mapIndexed { index, chunk ->
                val lowered = chunk.lowercase()
                val score = tokens.count { token -> lowered.contains(token) }
                Pair(
                    score,
                    EvidenceChunk(
                    chunkNumber = index + 1,
                    content = chunk,
                    ),
                )
            }
            .sortedByDescending { scoredChunk -> scoredChunk.first }
            .filter { scoredChunk -> scoredChunk.first > 0 }
            .map { scoredChunk -> scoredChunk.second }
            .take(3)
            .ifEmpty {
                chunks.take(3).mapIndexed { index, chunk ->
                    EvidenceChunk(
                        chunkNumber = index + 1,
                        content = chunk,
                    )
                }
            }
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

    private fun extractTimeline(summaryMd: String): List<com.novita.android.core.model.SummaryTimelineItem> {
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
            com.novita.android.core.model.SummaryTimelineItem(
                index = index,
                label = label.ifBlank { "Step ${index + 1}" },
                detail = detail.ifBlank { line },
            )
        }
    }

    private data class EvidenceChunk(
        val chunkNumber: Int,
        val content: String,
    )

    private data class RecordingDraft(
        val titleHint: String? = null,
        val folderName: String? = null,
        val noteMd: String = "",
    )

    private data class ImportedAudioFile(
        val absolutePath: String,
        val displayName: String?,
    )

    private fun copyImportedAudio(uri: Uri): ImportedAudioFile {
        val displayName = queryDisplayName(uri)
        val extension = displayName?.substringAfterLast('.', "")?.takeIf { it.isNotBlank() } ?: "m4a"
        val outputDir = applicationContext.getDir("imports", MODE_PRIVATE)
        val outputFile = java.io.File(outputDir, "${java.util.UUID.randomUUID()}.$extension")

        contentResolver.openInputStream(uri)?.use { input ->
            outputFile.outputStream().use { output -> input.copyTo(output) }
        } ?: error("선택한 오디오 파일을 읽을 수 없습니다.")

        return ImportedAudioFile(
            absolutePath = outputFile.absolutePath,
            displayName = displayName,
        )
    }

    private fun queryDisplayName(uri: Uri): String? {
        return contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (index >= 0 && cursor.moveToFirst()) {
                    cursor.getString(index)
                } else {
                    null
                }
            }
    }
}
