package com.novita.android.feature.settings

interface OpenAiGateway {
    suspend fun transcribeAudio(audioPath: String, languageHint: String? = null): String
    suspend fun summarizeTranscript(transcript: String): String
    suspend fun answerQuestion(transcriptChunks: List<String>, question: String): String
}
