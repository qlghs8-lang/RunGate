# RunGate — 시스템 설계

## 기술 스택 및 구조
Java17 / Spring Boot 3.5.x / Maven Wrapper / Spring Web + JPA + Validation / H2 file / Flyway / Playwright Java Chromium / React Vite. T01에서 정확한 호환 버전 및 환경 확인. Windows STS 사용 시 backend를 Existing Maven Projects로 import 가능. 단일 로컬 모놀리스.

```mermaid
flowchart TD
  UI[React UI] --> API[Inspection and Simulation API]
  API --> S[Application Service]
  S --> C[Contract Registry]
  S --> B[Browser Observer]
  B --> F[Loopback Fixture Pages]
  S --> E[Contract Evaluator and Diff]
  E --> S
  S --> G{Selected operation PASS?}
  G -->|yes| R[MockRunner: invocation event only]
  G -->|no| X[BLOCKED or ERROR]
  S --> DB[(Local H2)]
  R --> DB
```

## 디렉터리 제안
- backend/ src/main/java/com/example/rungate/{contract,fixture,observation,evaluation,inspection,simulation,history,common}
- backend/src/main/resources/db/migration
- backend/src/test/java (unit/integration, Chromium real tests)
- frontend/ (React/Vite, API client, inspection view, summary/history)
- fixtures/ (원본, 읽기 전용) — Gradle 예제 등 불필요. Maven build resource로 계약/HTML/expected 자료를 복사하거나 명시 config 경로 설정, 실행 경로 의존성 T01에서 해소. production artifact에는 예상 판정 데이터를 판정 로직에 포함하지 않는다.
- docs/ + README + AGENTS

## 모듈 책임
- ContractRegistry: 계약 JSON 읽기, schema 검증, 고정 version/IDs. 예상 결과 파일 사용 금지.
- FixtureRegistry: manifest allowlist, resource mapping. 정확한 ID만 허용; 경로 traversal/URL/임의 HTML 거부.
- BrowserObserver: loopback Spring endpoint의 exact fixture URL로만 접근, Chromium 컨텍스트 생성, contract locator 관찰. 페이지 DOM에 대한 읽기 전용 검사. 예외는 CAPTURE_ERROR; 최종 경로/응답/timeout 확인.
- Evaluator: contract rule 결과, PASS/BLOCK/ERROR, 공통/개별 영향, 변화 비교 (순수 함수/결정론). fixtures 결과를 모름.
- InspectionService: baseline/current 관찰, evaluator, DB 저장. baseline 현재 정상 아니면 ERROR. 실행하지 않음.
- SimulationService: requestId 검사, 새 inspection, 선택 operation 상태 확인, mock invocation 기록 및 저장. mock 호출은 단일 트랜잭션에서 DB event 한 건을 기록함.
- HistoryService: repository read-only 집계와 조회.
- MockRunner: invocation 이벤트만 기록; 다른 외부 시스템과 통신하거나 상태를 변경하지 않음.

## 실행 흐름과 트랜잭션
inspect: validate -> browser baseline -> browser current -> evaluate -> TX(insert inspection+operation results+rule results) -> return. 브라우저 네트워크 I/O 중 DB transaction 열지 않음.
simulate: single-process execution lock -> existing requestId 조회/동일 요청 결과 재사용 -> fresh inspect in memory -> DB TX에서 inspection/results + simulation row + PASS인 경우 invoked event insert -> commit -> unlock/return. TX는 별도 Spring bean 또는 TransactionTemplate(자기 호출 @Transactional 우회 주의). 오류 시 전체 rollback. requestId UNIQUE 및 invocation simulation_id UNIQUE. Lock은 finally 해제. DB 제약 오류는 500 또는 재조회하여 동일 요청으로 확인 가능한 경우만 replay 처리.
브라우저 객체를 동시에 여러 스레드에서 사용하지 않는다. T01~T05는 요청별 BrowserContext/Playwright와 browser lifecycle을 안전하게 생성/close. 지연을 감수하며 병렬 브라우징 최적화 제외. page load/operation timeout은 명시(예: 5초, T01에서 환경에 맞게 확인), 반복 대기 무한 금지.

## 보안/데이터 경계
- 서버/프론트 loopback only. Vite dev proxy를 사용하여 broad CORS를 사용하지 않는다. 멀티 사용자/권한/외부 배포 비목표.
- capture URL은 서버가 고정하는 127.0.0.1 origin + 실제 bound port + fixture allowlist path. 사용자 URL, file path, selector, 입력 payload 금지. Spring resource route는 manifest 정적 page만 반환.
- Chromium context에서 요청 intercept로 정확한 localhost fixture origin/path 외 모든 요청 abort. redirect/final URL/응답 상태 불일치 시 ERROR. 새 탭/다운로드/서비스워커/외부 네트워크 금지. 정적 fixture는 inline CSS만(외부 리소스, 스크립트, 폼 submit 없음). 렌더링 전용; 실제 판매처를 접근하지 않는다.
- 브라우저에서 폼 fill/click/submit 금지. 보안 기능 해제하거나 인증 우회하지 않는다. 필드 값, raw HTML, cookie, screenshot, credential, 고객 정보 및 요청 본문을 로그/DB에 보관하지 않는다.
- 중앙 서버 없는 로컬 DB + 명시적 가상 데이터, 실환경 인증/전송 보안은 구현하지 않으므로 외부 공개 금지.

## 실패 모델
- 계약 위반: BLOCK (정상적인 판단 결과), 작업별 격리.
- 브라우저 설치/응답 실패/기준 불량: ERROR, 전 작업 미실행.
- DB failure: rollback, HTTP 500, 결과를 성공으로 표시하지 않음.
- concurrent mutation: 현재 PoC immutable fixture 및 single JVM simulation lock. 실제 대상은 검증 직후 변경될 수 있으므로 엔진 단계별 재검증/원자적 적용 등 별도 설계 필요.
