# Android Feature Parity

## 필수 1차 범위

- 녹음 시작/정지
- 오디오 파일 가져오기
- 녹음 목록
- 즐겨찾기
- 폴더 지정
- 휴지통 이동/복원
- 전사 생성
- 요약 생성
- 노트 편집
- 녹취 기반 질문/답변
- API 키 설정

## 1차 제외

- 멀티 사용자 로그인
- 외부 서버 동기화
- 브라우저 기반 업로드 흐름
- Python 백엔드 의존 기능

## 웹 대비 대체 규칙

- `server auth` -> `single local profile`
- `S3 key` -> `local audio uri`
- `backend status polling` -> `Room + WorkManager progress`
- `backend API config` -> `OpenAI key + model settings`
