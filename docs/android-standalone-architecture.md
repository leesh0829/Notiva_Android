# Android Standalone Architecture

## 목표

- Android 앱이 외부 서버 없이 단독 동작
- 사용자 데이터는 기기 내부 저장소와 로컬 DB에 저장
- AI 기능은 사용자가 입력한 API 키로 직접 호출
- 웹과 목적과 주요 UI는 맞추되 구현 기술은 Android 네이티브로 분리

## 최종 방향

- 프레임워크: Kotlin + Jetpack Compose
- 로컬 DB: Room
- 설정 저장: DataStore
- 백그라운드 작업: WorkManager
- 오디오 녹음/재생: MediaRecorder, Media3
- 네트워크: Retrofit + OkHttp
- 마크다운 렌더링: Compose Markdown 계열 또는 WebView fallback

이 방향이면 Android 앱은 Python, FastAPI, Tauri, Capacitor 없이 독립 실행된다.

## 핵심 판단

현재 웹/백엔드의 핵심 목적은 아래다.

- 녹음 또는 음성 파일 입력
- 전사 생성
- 요약 생성
- 노트 편집
- 녹음 목록, 폴더, 즐겨찾기, 휴지통
- 녹취 기반 질의응답

Android에서는 위 기능을 로컬 우선 구조로 다시 구현하는 편이 맞다.

## 데이터 저장 전략

### 기기 내부 로컬 저장

- 원본 오디오 파일: 앱 전용 파일 디렉터리
- 썸네일/임시 파일: cache 디렉터리
- 레코딩 메타데이터: Room
- 전사/요약/QA 이력: Room
- 앱 설정 및 API 키: Encrypted DataStore

### 앱 외부 서버 제거

- 사용자 계정/로그인 제거
- 서버 IP 설정 제거
- 백엔드 DB 제거
- S3 제거
- Redis/Celery 제거

## AI 전략

### STT

- 1차안: OpenAI Audio Transcription API를 앱에서 직접 호출
- 추후 옵션: Android 온디바이스 STT 엔진 추가 가능

### 요약

- OpenAI Responses API 또는 Chat Completions API 직접 호출
- transcript chunking, map-reduce summary는 앱 내부 Kotlin 로직으로 구현

### QA

- transcript chunk를 Room에 저장
- 1차 검색은 로컬 키워드/BM25 유사 점수 기반
- 상위 chunk만 OpenAI에 전달해 답변 생성

## 기능 매핑

### 그대로 유지할 기능

- 홈 대시보드
- 새 녹음 생성
- 파일 가져오기
- 녹음 목록
- 폴더 분류
- 즐겨찾기
- 휴지통
- 녹취 보기
- 요약 보기
- 노트 편집
- QA 히스토리
- 설정 화면

### Android 방식으로 바뀌는 기능

- 로그인: 제거, 단일 로컬 사용자 모델로 대체
- 파일 업로드 API: 로컬 파일 import로 대체
- 백엔드 job queue: WorkManager로 대체
- 서버 상태 조회: 로컬 processing state로 대체

## 권장 화면 구조

1. `Home`
2. `New Recording`
3. `Recording Detail`
4. `Ask AI`
5. `Folders`
6. `Trash`
7. `Settings`

## Room 엔티티 제안

- `RecordingEntity`
  - id
  - title
  - audioUri
  - durationMs
  - sourceType
  - status
  - progress
  - isFavorite
  - folderName
  - noteMd
  - createdAt
  - updatedAt
  - deletedAt
  - errorMessage
- `TranscriptEntity`
  - id
  - recordingId
  - language
  - fullText
  - createdAt
- `TranscriptChunkEntity`
  - id
  - recordingId
  - chunkIndex
  - startMs
  - endMs
  - content
  - tokenCount
- `SummaryEntity`
  - id
  - recordingId
  - summaryMd
  - actionItemsJson
  - keywordsJson
  - timelineJson
  - modelName
  - createdAt
- `QaMessageEntity`
  - id
  - recordingId
  - question
  - answer
  - citationsJson
  - modelName
  - createdAt

## 앱 내부 모듈

- `app`: Compose UI, navigation, DI
- `core-model`: 공통 모델
- `core-database`: Room
- `core-datastore`: 설정, API 키 저장
- `feature-recording`: 녹음/목록/상세
- `feature-summary`: 전사/요약 표시
- `feature-qa`: 질문/답변
- `feature-settings`: API 키, 모델, 언어, 요약 옵션
- `sync-ai`: OpenAI 호출 및 background orchestration

## 처리 플로우

1. 사용자가 녹음 또는 파일 import
2. 오디오 파일을 앱 내부 저장소로 복사
3. `RecordingEntity` 생성
4. WorkManager가 transcription 작업 실행
5. transcript 저장 및 chunk 생성
6. summary 작업 실행
7. summary 저장
8. 상세 화면에서 transcript, summary, note, QA 조회

## 설정 화면

- OpenAI API Key
- STT model
- Summary model
- 앱 언어
- 요약 스타일
- 자동 요약 여부
- 모바일 데이터 사용 허용 여부

## 구현 우선순위

1. 로컬 DB와 파일 저장
2. 녹음/파일 import
3. 녹음 목록 및 상세 화면
4. OpenAI direct transcription
5. OpenAI direct summary
6. QA
7. 폴더/즐겨찾기/휴지통 정리
