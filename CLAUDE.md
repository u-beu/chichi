# chichi (Main Web Application) Guidelines

## Tech Stack
- Java 17, Spring Boot
- SSR: Thymeleaf
- Persistence: Spring Data JPA, Querydsl, Redis
- Build Tool: Gradle

## Common Commands
- Build & Run: `./gradlew bootRun`
- Test: `./gradlew test`
- Build JAR: `./gradlew bootJar`

## Development Rules
- **UI/UX:**
  - Thymeleaf 템플릿 기반 뷰 랜더링 (YouTube Music 스타일 디자인 반영)
  - SSE(Server-Sent Events)를 통한 웹 UI 실시간 재생 상태 업데이트
- **Data Operations:**
  - **정렬 유지:** Querydsl 노래 목록 조회 시 Redis ID의 chronological order 유지
- **Messaging & Event Flow (Redis Queue):**
  - **Playback Request:** 웹 UI 노래 클릭 시 Redis Queue로 재생 요청 이벤트 Publish (`videoId`로 직접 재생, `query`는 fallback 검색어)
  - **Playback Metadata Sync & Analysis Trigger:**
    - `chichi-bot` 발행 재생 음원 데이터(제목, 가수, URL, 썸네일) 메시지 수신
    - DB 저장 및 SSE 기반 UI 업데이트
    - DB 내 음원 분석 데이터 존재 여부 확인 후, 미존재 시 `chichi-bot` Worker로 분석 요청 메시지 Publish
  - **Audio Analysis Sync:** `chichi-bot` Worker의 PyTorch 분석 완료 메시지 수신 -> DB 저장
  - **Queue Schema (Redis List):**
    - 발행: `bot:commands` -> `{"action": "playback", "discordId", "query", "videoId", "mode"}` (`mode`는 아래 2종)
      - `play`: 큐 맨 앞에 삽입해 즉시 재생 (기본값)
      - `add`: 큐 맨 뒤에 추가 (재생 중인 곡이 없으면 바로 재생)
    - 발행: `worker:analysis-requests` -> `{"videoId"}`
    - 소비: `spring:play-history` <- `{"title", "uploader", "image", "videoId", "discordId"}`
    - 소비: `spring:playback-failure` <- `{"discordId", "status"}` (`status`는 아래 6종)
      - `not_in_voice`: 요청 시점 또는 검색 직후 사용자가 어느 길드의 음성 채널에도 없음
      - `video_too_long`: 영상 길이가 `MAX_DURATION`(2시간) 초과
      - `search_failed`: 그 외 곡 정보 조회 실패(검색 결과 없음, yt-dlp 오류, 라이브 영상 등)
      - `no_permission`: 봇의 음성 채널 connect/speak 권한 없음
      - `connect_failed`: 음성 채널 `connect()` 실패
      - `playback_failed`: 재생 시작 중 예외 또는 재생 중 ffmpeg 오류 (대기열 다음 곡 시작 실패 포함)
    - 소비: `spring:analysis-results` <- 성공 `{"videoId", "genre", "mood"}` / 실패 `{"videoId", "error"}`
  - **통신 원칙:** `chichi-bot`과 Redis List 기반 메시지 버스만 사용

## Code Style & Architecture
- **Layer Architecture:** 비즈니스 로직은 엄격히 Service 클래스에 작성 (Controller는 요청/응답 처리만 담당)
- **DTOs:** Entity -> DTO 변환은 Service 계층에서 수행 (JPA Entity의 뷰/API 직접 노출 금지)
- **Error Handling:** 커스텀 Runtime Exception 사용 및 `@RestControllerAdvice` / `@ControllerAdvice` 기반 중앙 예외 처리
- **Testing:** 느린 Integration Test (`@SpringBootTest`) 대신 Unit Test (`@ExtendWith(MockitoExtension.class)`) 지향

## Code Modification Rules
- 모든 소스 코드 수정(`Edit` 또는 `Write`) 전, 반드시 변경 내용(Diff)을 먼저 제시하고 사용자 승인을 받고 진행

## Output Style
- 서론/군더더기 없이 핵심 위주로 직관적이고 간결하게 답변
- 한국어로 항상 답변