package com.novita.android.feature.settings

import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.Part
import java.io.File

class RetrofitOpenAiGateway(
    private val settingsProvider: suspend () -> AiSettings,
    okHttpClient: OkHttpClient = OkHttpClient.Builder().build(),
) : OpenAiGateway {
    private val service = Retrofit.Builder()
        .baseUrl(OPENAI_BASE_URL)
        .client(okHttpClient)
        .addConverterFactory(
            MoshiConverterFactory.create(
                Moshi.Builder()
                    .add(KotlinJsonAdapterFactory())
                    .build(),
            ),
        )
        .build()
        .create(OpenAiApi::class.java)

    override suspend fun transcribeAudio(audioPath: String, languageHint: String?): String {
        val settings = requireSettings()
        val sourceFile = File(audioPath)
        require(sourceFile.exists()) { "Audio file does not exist: $audioPath" }

        val filePart = MultipartBody.Part.createFormData(
            "file",
            sourceFile.name,
            sourceFile.asRequestBody(resolveAudioMediaType(sourceFile.name)),
        )
        val modelPart = settings.transcriptionModel.toRequestBody("text/plain".toMediaType())
        val languagePart = languageHint
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?.toRequestBody("text/plain".toMediaType())

        return service.transcribe(
            authorization = authorization(settings.openAiApiKey),
            file = filePart,
            model = modelPart,
            language = languagePart,
        ).text
    }

    override suspend fun summarizeTranscript(transcript: String): String {
        val settings = requireSettings()
        val response = service.chatCompletions(
            authorization = authorization(settings.openAiApiKey),
            request = ChatCompletionRequest(
                model = settings.summaryModel,
                messages = listOf(
                    ChatMessage(
                        role = "system",
                        content = """
You are a meeting/class note assistant.
Preserve as much important content as possible and do not over-compress.
If there are multiple agenda items, keep them separate instead of merging them.
Focus on substantive content rather than narrating that someone spoke.
Use Korean for every text field.
""".trimIndent(),
                    ),
                    ChatMessage(
                        role = "user",
                        content = """
요약 스타일:
${settings.summaryStyle}

다음 전사 내용을 한국어 마크다운으로 요약해줘.
반드시 `## Overview`, `## Timeline`, `## Action Items`, `## Keywords` 섹션을 포함해줘.
Timeline은 `- 시점: 내용` 형식으로 작성해줘.

$transcript
""".trimIndent(),
                    ),
                ),
            ),
        )
        return response.firstMessageOrThrow()
    }

    override suspend fun answerQuestion(transcriptChunks: List<String>, question: String): String {
        val settings = requireSettings()
        val context = transcriptChunks.joinToString(separator = "\n\n---\n\n")
        val response = service.chatCompletions(
            authorization = authorization(settings.openAiApiKey),
            request = ChatCompletionRequest(
                model = settings.summaryModel,
                messages = listOf(
                    ChatMessage(
                        role = "system",
                        content = "You answer questions about a meeting transcript. Reply in Korean and cite the most relevant evidence snippets inline.",
                    ),
                    ChatMessage(
                        role = "user",
                        content = "질문: $question\n\n참고 전사 조각:\n$context",
                    ),
                ),
            ),
        )
        return response.firstMessageOrThrow()
    }

    private suspend fun requireSettings(): AiSettings {
        val settings = settingsProvider()
        require(settings.openAiApiKey.isNotBlank()) { "OpenAI API key is not configured." }
        return settings
    }

    private fun authorization(apiKey: String): String = "Bearer ${apiKey.trim()}"

    private fun resolveAudioMediaType(fileName: String) = when {
        fileName.endsWith(".wav", ignoreCase = true) -> "audio/wav".toMediaType()
        fileName.endsWith(".mp3", ignoreCase = true) -> "audio/mpeg".toMediaType()
        else -> "audio/mp4".toMediaType()
    }

    private fun ChatCompletionResponse.firstMessageOrThrow(): String {
        return choices.firstOrNull()?.message?.content?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?: error("OpenAI returned no assistant message.")
    }

    private interface OpenAiApi {
        @Multipart
        @POST("audio/transcriptions")
        suspend fun transcribe(
            @Header("Authorization") authorization: String,
            @Part file: MultipartBody.Part,
            @Part("model") model: okhttp3.RequestBody,
            @Part("language") language: okhttp3.RequestBody?,
        ): TranscriptionResponse

        @POST("chat/completions")
        suspend fun chatCompletions(
            @Header("Authorization") authorization: String,
            @Body request: ChatCompletionRequest,
        ): ChatCompletionResponse
    }

    private data class TranscriptionResponse(
        val text: String,
    )

    private data class ChatCompletionRequest(
        val model: String,
        val messages: List<ChatMessage>,
        val temperature: Double = 0.2,
    )

    private data class ChatMessage(
        val role: String,
        val content: String,
    )

    private data class ChatCompletionResponse(
        val choices: List<ChatChoice> = emptyList(),
    )

    private data class ChatChoice(
        val index: Int = 0,
        val message: ChatMessage,
    )

    companion object {
        private const val OPENAI_BASE_URL = "https://api.openai.com/v1/"
    }
}
