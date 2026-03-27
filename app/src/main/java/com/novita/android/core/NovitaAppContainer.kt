package com.novita.android.core

import android.content.Context
import com.novita.android.core.database.NovitaDatabase
import com.novita.android.data.settings.AppSettingsRepository
import com.novita.android.feature.recording.AndroidMediaRecorderController
import com.novita.android.feature.recording.RecordingLocalRepository
import com.novita.android.feature.settings.RetrofitOpenAiGateway
import kotlinx.coroutines.flow.first

class NovitaAppContainer(
    context: Context,
) {
    private val appContext = context.applicationContext
    private val database = NovitaDatabase.get(appContext)

    val settingsRepository = AppSettingsRepository(appContext)
    val recordingRepository = RecordingLocalRepository(
        recordingDao = database.recordingDao(),
        transcriptDao = database.transcriptDao(),
        summaryDao = database.summaryDao(),
        summaryTimelineDao = database.summaryTimelineDao(),
        qaMessageDao = database.qaMessageDao(),
        qaCitationDao = database.qaCitationDao(),
    )
    val recorderController = AndroidMediaRecorderController(appContext)
    val openAiGateway = RetrofitOpenAiGateway(
        settingsProvider = { settingsRepository.settings.first() },
    )
}
