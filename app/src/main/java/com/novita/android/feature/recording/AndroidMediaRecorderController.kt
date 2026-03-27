package com.novita.android.feature.recording

import android.content.Context
import android.media.MediaRecorder
import android.os.Build
import android.os.SystemClock
import java.io.File
import java.util.UUID

data class RecorderSession(
    val recordingId: String,
    val titleHint: String?,
    val outputFile: File,
    val startedAtElapsedMs: Long,
    val startedAtEpochMs: Long,
    val isPaused: Boolean = false,
)

data class RecordedClip(
    val recordingId: String,
    val outputFile: File,
    val durationMs: Long,
)

interface RecorderController {
    fun isRecording(): Boolean
    fun start(titleHint: String? = null): RecorderSession
    fun pause(): RecorderSession
    fun resume(): RecorderSession
    fun stop(): RecordedClip
    fun cancel()
}

class AndroidMediaRecorderController(
    private val context: Context,
) : RecorderController {
    private var mediaRecorder: MediaRecorder? = null
    private var activeSession: RecorderSession? = null
    private var pausedAtElapsedMs: Long? = null
    private var accumulatedPausedMs: Long = 0L

    override fun isRecording(): Boolean = activeSession != null

    override fun start(titleHint: String?): RecorderSession {
        check(activeSession == null) { "A recording session is already in progress." }

        val recordingId = UUID.randomUUID().toString()
        val outputDir = File(context.filesDir, "recordings").apply { mkdirs() }
        val outputFile = File(outputDir, "$recordingId.m4a")
        val recorder = buildRecorder(outputFile)
        recorder.prepare()
        recorder.start()

        return RecorderSession(
            recordingId = recordingId,
            titleHint = titleHint,
            outputFile = outputFile,
            startedAtElapsedMs = SystemClock.elapsedRealtime(),
            startedAtEpochMs = System.currentTimeMillis(),
        ).also { session ->
            mediaRecorder = recorder
            activeSession = session
        }
    }

    override fun pause(): RecorderSession {
        val recorder = mediaRecorder ?: error("No active recorder session.")
        val session = activeSession ?: error("No active recorder session.")
        check(!session.isPaused) { "Recording is already paused." }

        recorder.pause()
        pausedAtElapsedMs = SystemClock.elapsedRealtime()
        return session.copy(isPaused = true).also { updated ->
            activeSession = updated
        }
    }

    override fun resume(): RecorderSession {
        val recorder = mediaRecorder ?: error("No active recorder session.")
        val session = activeSession ?: error("No active recorder session.")
        check(session.isPaused) { "Recording is not paused." }

        recorder.resume()
        val resumedAt = SystemClock.elapsedRealtime()
        accumulatedPausedMs += resumedAt - (pausedAtElapsedMs ?: resumedAt)
        pausedAtElapsedMs = null
        return session.copy(isPaused = false).also { updated ->
            activeSession = updated
        }
    }

    override fun stop(): RecordedClip {
        val recorder = mediaRecorder ?: error("No active recorder session.")
        val session = activeSession ?: error("No active recorder session.")
        val stoppedAt = SystemClock.elapsedRealtime()
        val totalPausedMs = accumulatedPausedMs + if (session.isPaused) {
            stoppedAt - (pausedAtElapsedMs ?: stoppedAt)
        } else {
            0L
        }

        return try {
            recorder.stop()
            RecordedClip(
                recordingId = session.recordingId,
                outputFile = session.outputFile,
                durationMs = stoppedAt - session.startedAtElapsedMs - totalPausedMs,
            )
        } catch (error: RuntimeException) {
            session.outputFile.delete()
            throw error
        } finally {
            recorder.release()
            mediaRecorder = null
            activeSession = null
            pausedAtElapsedMs = null
            accumulatedPausedMs = 0L
        }
    }

    override fun cancel() {
        val recorder = mediaRecorder ?: return
        val session = activeSession

        runCatching { recorder.stop() }
        recorder.release()
        mediaRecorder = null
        activeSession = null
        pausedAtElapsedMs = null
        accumulatedPausedMs = 0L
        session?.outputFile?.delete()
    }

    @Suppress("DEPRECATION")
    private fun buildRecorder(outputFile: File): MediaRecorder {
        val recorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(context)
        } else {
            MediaRecorder()
        }
        recorder.apply {
            setAudioSource(MediaRecorder.AudioSource.MIC)
            setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            setAudioEncodingBitRate(128_000)
            setAudioSamplingRate(44_100)
            setOutputFile(outputFile.absolutePath)
        }
        return recorder
    }
}
