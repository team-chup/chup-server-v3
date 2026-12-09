# chup-v3

CHUP 백엔드 서버 레포 (Kotlin + Spring Boot 4, Gradle 단일 모듈, 패키지 `team.themoment.thup`).
클라이언트·어드민 프론트엔드는 별도 레포에서 관리한다.

## 구조

| 경로 | 내용 |
|------|------|
| `src/` | 애플리케이션 코드 (`src/main/kotlin`, `src/test/kotlin`) |
| `deploy/` `docker/` | 배포용 compose·Caddy 설정, Dockerfile |
| `.github/workflows/` | CI(`ci.yml`), Dev/Prod CD |
| `.claude/` `.agents/` `.codex/` `.gemini/` `.harness/` | AI 에이전트 설정 (harness 동기화 대상) |

## 실행 규칙

- Gradle 명령은 저장소 루트에서 실행한다. 예: `./gradlew test`, `./gradlew ktlintFormat`
- 단일 모듈이므로 `:<module>:test` 대신 `:test`를 쓴다.
- 로컬 MySQL/Redis: `docker compose up -d` (MySQL 3307, Redis 6379)
