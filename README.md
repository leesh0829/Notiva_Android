<p align="center">
  <img src="assets/branding/app-icon-v1/icon-256.png" alt="Notiva icon" width="128" height="128" />
</p>

# Notiva_Android

Android 전용 독립 실행 앱 골격이다.

## 목표

- 외부 서버 없이 동작
- 로컬 DB와 로컬 파일 저장소 사용
- OpenAI API Key를 앱 설정에서 입력

## 기술 선택

- Kotlin
- Jetpack Compose
- Room
- DataStore
- WorkManager
- Retrofit / OkHttp

## 현재 포함 내용

- Compose 기반 홈, 보관함, 상세, 설정 화면
- MediaRecorder 로컬 녹음 저장
- Room 기반 녹음, 전사, 요약, QA 저장
- WorkManager 기반 전사/요약 백그라운드 처리
- OpenAI direct-call 전사, 요약, QA
- 상세 화면의 note 편집
- 구조화된 summary 표시
  - Overview
  - Timeline
  - Action Items
  - Keywords
- QA citation의 chunk index + excerpt 저장

## 빌드

Gradle wrapper 파일은 포함되어 있다.

```bash
./gradlew assembleDebug
```

현재 이 WSL 세션에서는 다음 이유로 실제 APK 빌드를 검증하지 못했다.

- Linux `java`가 없음
- Android SDK는 Windows 경로에만 있고, 이 세션은 Windows 실행 파일 호출이 비활성화돼 있음

## 다음 작업

1. Android Studio 또는 Windows 터미널에서 `./gradlew assembleDebug` 실제 검증
2. QA 답변에 chunk click-to-scroll 연결
3. timeline 추출 규칙 보강
4. 녹음 재생 UI 추가
