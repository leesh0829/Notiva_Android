package com.novita.android.feature.settings

enum class AiProvider {
    OPENAI_CLOUD,
    ON_DEVICE,
    DISABLED,
}

const val DEFAULT_TRANSCRIPTION_MODEL = "gpt-4o-mini-transcribe"
const val DEFAULT_SUMMARY_MODEL = "gpt-4.1-mini"
const val WEB_ALIGNED_SUMMARY_STYLE = """
중요 내용을 과도하게 압축하지 말고 최대한 보존한다.
여러 안건이 있으면 합치지 말고 분리한다.
누가 말했다는 서술보다 실제 논의/결정/학습 내용을 중심으로 정리한다.
회의라면 결정사항, 근거, 보류 이슈, 담당자, 일정, 다음 액션을 분명히 드러낸다.
강의라면 개념, 정의, 예시, 비교, 공식, 주의점, 결론을 놓치지 않는다.
개요는 핵심 내용만 유지하고, 결정사항은 decisions, 후속 작업은 action items에 분리한다.
상세 요약은 길어도 좋으니 중간에 끊지 말고 완결된 문장으로 작성한다.
Markdown을 사용하고 필요하면 짧은 소제목과 bullet을 활용한다.
모든 출력은 한국어로 작성한다.
"""

data class AiSettings(
    val openAiApiKey: String = "",
    val aiProvider: AiProvider = AiProvider.OPENAI_CLOUD,
    val transcriptionModel: String = DEFAULT_TRANSCRIPTION_MODEL,
    val summaryModel: String = DEFAULT_SUMMARY_MODEL,
    val summaryStyle: String = WEB_ALIGNED_SUMMARY_STYLE.trim(),
    val autoSummarize: Boolean = true,
)
