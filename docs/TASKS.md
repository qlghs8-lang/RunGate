# RunGate — Codex 개발 순서

12/28 면접 전 소규모 PoC. 예상 5~8시간(환경 설치/디버깅에 따라 증가; 확정 아님). 한 세션 한 TASK, 사용자 승인 없이 범위 변경 금지. 급하면 T01~T04의 실제 브라우저/게이트 테스트부터 완성, UI(T05)는 간단하게; 미완료를 명시한다.

## T01 실제 환경 및 skeleton (40~70분)
- 새 프로젝트 root 확인, backend Spring Boot 3.5.x 호환 patch/Java17/Maven Wrapper, Playwright Java 호환 버전, H2/Flyway, React/Vite/Node 호환성 고정.
- Windows 환경 Chromium 설치/실행 명령을 실제 버전에 맞게 확인, loopback 서버 health, fixture route 및 baseline Chromium smoke. gitignore(data/, target/, node_modules/, dist/, secrets). 실제 외부 URL 금지. README 부팅·종료·테스트 명령 기록.
- 기존 프로젝트/전역 설정 수정 금지, 필요 설치 사용자에게 명확히 안내.
프롬프트:
> AGENTS.md 및 docs를 모두 읽고 RunGate T01만 구현해. 먼저 현재 디렉터리/Java/Maven/Node 버전을 확인하고 실제 호환 의존성 버전을 고정해. backend와 frontend 기본 구조, loopback health, 허용 fixture 제공 및 Playwright Chromium baseline smoke를 구현하고 실행 검증 결과와 정확한 실행 명령을 README에 기록해. 기존 SKU-Bridge 코드는 변경하지 말고 T02는 시작하지 마.

## T02 계약/관찰/판정 (60~100분)
Registry schema 검증, Playwright local observer와 selector 관찰, 공통+개별 규칙, baseline/current diff, 순수 판정. 실 Chromium B01~B11, U01~U05.
> T02만 수행해. 계약/fixture registry, 읽기 전용 BrowserObserver, 결정적 Evaluator를 명세대로 구현해. 실제 Chromium으로 B01~B11을 검증하고 expected.json은 테스트에서만 사용해. PASS/BLOCK/ERROR 및 공통/개별 영향 결과를 확인해. DB/화면은 다음 작업.

## T03 저장·inspection (40~70분)
Flyway schema, JPA, inspection API, list/detail/summary. DB 생성 확인, API 테스트.
> T03만 수행해. DATABASE/API_SPEC 기준으로 H2/Flyway와 검사 이력, GET fixtures/contract/history/summary, POST inspection을 구현하고 실제 DB/API 테스트. 브라우저 I/O 중 DB transaction 유지 금지. 예상 결과 hardcode 금지.

## T04 실행 게이트 (40~70분)
SimulationService, fresh preflight, selected operation gate, mock event, UUID replay/conflict, transaction lock. A02~A11 필수 범위.
> T04만 수행해. 실제 작업을 클릭하거나 값을 제출하지 말고 MockRunner invocation event만 기록해. fresh 검사, 작업별 분리, BLOCK/ERROR 미실행, 요청 중복 재사용/충돌, 동시성 및 rollback을 검증해. 실제 engine 연동 추가 금지.

## T05 UI (45~75분)
Fixture 목록·검사·업무별 상태·차이·모의 실행·요약·이력. React Vite proxy. 보기 좋은 정돈된 독립 UI; 실제 회사 화면/로고 복제 금지.
> T05만 수행해. 백엔드 API를 실제 호출하는 최소 대시보드를 구현해. fixture 선택, inspect, 영향도/실패 원인, 선택 작업 simulate, 이력/summary 및 오류 처리를 갖춰. 임의 URL이나 강제 실행 기능 금지. 실제 브라우저 UI 인수 V01~V05를 검증하고 확인한 문제를 수정해.

## T06 인수/면접 준비 (40~60분)
전체 실제 시험 재실행, 결과 표/스크린샷은 실제 결과만, README/DEMO 완성. 검증 실패 수정(약속된 범위). 하드코딩 수치 금지.
> T06만 수행해. 전체 테스트와 로컬 실행을 재검증하고 docs/RESULTS.md에 실제 명령, 환경/버전, 테스트별 결과/미실행 사유, 가상 시연 로그, 한계 및 재현 방법을 기록해. A11(100건)은 가능하면 수행하고 미실행이면 10건 smoke와 구분해 적어. 완료되지 않은 기능을 성공으로 표기하지 마. README/DEMO를 최종 상태와 동기화해.

## 실행 체크리스트
- [x] T01 환경 & baseline smoke — 2026-12-26 테스트 3/3, Vite 빌드 및 HTTP 200. 초기 Flyway 경고는 T03에서 해소.
- [x] T02 real Chromium B01~B11 및 U01~U05의 T02 범위 — 2026-12-26 전체 19/19 통과
- [x] T03 검사 저장 및 조회 — 2026-12-26 전체 22/22 통과, U05 DB·API 검증 완료
- [x] T04 mock 실행 게이트 + 재실행 방지 — 2026-12-26 전체 33/33, 추가 실 Chromium A11 100건 포함 11/11 통과
- [x] T05 UI — 2026-12-26 실제 Chromium V01~V05 확인
- [x] T06 전체 자동 시험·로컬 시연 및 문서화 — 2026-12-26 34/34 성공. 사용자 수동 UI 인수 V01~V05 모두 통과.

예상 시간은 합계 4시간25분~7시간25분 + 설치/오류 여유; 환경에 따라 다름. 작업 완료 시 체크박스를 실제 결과 기준으로 갱신.

## T02 작업 기록 (2026-12-26)

계획은 기존 T01 fixture 경로 분리 → 계약 시작 검증 → Chromium 읽기 전용 관찰 → 순수 판정 및 기준 비교 → 인수·회귀 테스트 순서였다.
변경 파일은 backend/pom.xml, com.example.rungate의 LocalController.java, FixtureRegistry.java, ContractRegistry.java, BrowserObserver.java, Evaluator.java, Preflight.java, 테스트 ChromiumTest.java, RulesTest.java 및 이 진행표다. 원본 fixtures는 수정하지 않았다. target/classes/fixtures에는 contract.json, manifest.json, pages만 확인했다.

루트에서 실행한 PowerShell 명령 (출력 필터 생략)

```powershell
Set-Location backend
$env:PLAYWRIGHT_BROWSERS_PATH="$PWD\.browsers"
$env:PLAYWRIGHT_SKIP_BROWSER_DOWNLOAD='1'
.\mvnw.cmd -o -B compile
.\mvnw.cmd -o -B test '-Dtest=ChromiumTest'
.\mvnw.cmd -o -B test '-Dtest=RulesTest'
.\mvnw.cmd -o -B test
```

샌드박스 최초 ChromiumTest는 Spring 초기화 중 java.io.IOException: Unable to establish loopback connection으로 중단됐다. 로컬 loopback 허용 환경에서 같은 명령으로 재실행했다. 최종 Maven BUILD SUCCESS, ChromiumTest 11건, RulesTest 5건, SmokeTest 3건, 총 19건 성공, 실패·오류·건너뜀 각 0건. 결과는 backend/target/surefire-reports에서 확인 가능하다.

| 실 Chromium | 가격 | 재고 | 관찰 결과 |
|---|---|---|---|
| B01~B03 | PASS | PASS | 각각 변경 0개 |
| B04 | BLOCK | PASS | PRICE_FIELD MISSING |
| B05 | BLOCK | PASS | PRICE_FIELD AMBIGUOUS count=2 |
| B06 | BLOCK | PASS | PRICE_FIELD NAME_MISMATCH |
| B07 | PASS | BLOCK | STOCK_FIELD DISABLED, NOT_EDITABLE |
| B08 | BLOCK | BLOCK | AUTH AUTH_REQUIRED |
| B09 | BLOCK | BLOCK | PRODUCT CONTEXT_MISMATCH |
| B10 | BLOCK | PASS | PRICE_BUTTON MISSING |
| B11 | BLOCK | PASS | PRICE_FIELD TYPE_MISMATCH |

B04~B11 각각 변경 1개 관찰. B08·B09는 expected.json의 변경 목록이 null이므로 개수는 관찰 기록이며 공통 실패와 개별 4개 NOT_CHECKED를 검증했다.

- U01 실제 기준 관찰에 결함을 주입해 다중 위반, 누락, 중복, 공통 실패 격리를 확인했다.
- U02 실제 wrong_product 관찰을 기준으로 주입해 BASELINE_INVALID와 현재 검사 생략, 모의 timeout 및 불완전 관찰로 CAPTURE_ERROR와 양쪽 ERROR/UNKNOWN을 확인했다.
- U03 잘못된 계약 6종의 Spring 컨텍스트 초기화 실패, 미등록 ID·경로·URL의 로컬 HTTP 400과 사전 검사 observer 호출 0회를 확인했다.
- U04 실제 cosmetic 관찰 동일성 및 stock_disabled 관찰 맵 순서와 무관한 판정 일치를 확인했다.
- U05 직렬화한 메모리 결과의 관찰 필드와 출력 로그의 금지 문자열을 검사했다. 인터셉터 대역으로 다른 origin/path abort를 확인했다. 실제 Chromium에서 로컬 302 응답은 요청 1회로 종료되고 CAPTURE_ERROR가 됐다.

잔여 사항은 T03의 DB 저장·검사 API 응답에 대한 U05 재검증이다. Flyway No migrations found 경고가 남아 있다. 다음 T03은 미착수다.

## T03 작업 기록 (2026-12-26)

계획은 기존 Preflight와 저장 설정 확인 → Flyway V1 및 JPA 매핑 → 관찰 종료 후 별도 트랜잭션 저장 → 상세·목록·집계 조회 → H2 및 HTTP 통합 테스트와 U05 재검증 순서였다.

- 변경 파일은 backend/src/main/resources의 application.properties, db/migration/V1__initial.sql, com.example.rungate의 FixtureRegistry.java, Inspection.java, InspectionStore.java, InspectionController.java, 테스트 InspectionApiTest.java와 docs/TASKS.md다.
- API_SPEC에 따라 검사 이력은 GET /api/v1/inspections 및 /api/v1/inspections/{id}로 제공한다. 실행 관련 테이블은 V1과 조회 집계에만 포함했다.

루트에서 실행한 PowerShell 명령 (출력 필터 생략)

```powershell
Set-Location backend
$env:PLAYWRIGHT_BROWSERS_PATH="$PWD\.browsers"
$env:PLAYWRIGHT_SKIP_BROWSER_DOWNLOAD='1'
.\mvnw.cmd -o -B test '-Dtest=SmokeTest'
.\mvnw.cmd -o -B test
```

최초 SmokeTest는 샌드박스에서 java.io.IOException: Unable to establish loopback connection으로 중단됐다. 루프백 허용 환경에서 재실행해 3/3 통과했다. 전체 BUILD SUCCESS, ChromiumTest 11건, RulesTest 5건, SmokeTest 3건, InspectionApiTest 3건으로 총 22건 성공, 실패·오류·건너뜀 각 0건. 보고서는 backend/target/surefire-reports에 있다.

- H2 메모리 DB에 Flyway V1 적용 및 Hibernate validate 성공. T02의 마이그레이션 미발견 경고 해소. 기본 파일 DB 재시작 후 보존은 별도로 시험하지 않았다.
- A01 및 검사 범위 검증은 임의 포트 Spring 서버의 실제 HTTP를 사용했다. fixtures 11개와 contract, 잘못된 ID·추가 필드·limit의 400과 없는 이력 404, 관찰 호출 수 불변을 확인했다. 실제 Chromium price_missing과 wrong_product의 저장·상세 일치, 공통 실패 반영, 최신 1건, 집계 증분, simulation 및 mock_invocation 각각 0행, 관찰 중 트랜잭션 없음 확인.
- 관찰 예외 대역으로 CAPTURE_ERROR HTTP 200, 작업 ERROR 2건 및 규칙 NOT_CHECKED를 확인했다. 테스트 DB의 마지막 규칙에 CHECK 위반을 유도해 HTTP 500 INTERNAL_ERROR 및 부모·작업·규칙 행 수 불변을 확인했다.
- U05 잔여 검증 완료. 검사 응답의 관찰 키를 허용 목록과 대조하고 DB 세 테이블의 VARCHAR 및 CLOB, HTTP 결과와 캡처 로그에서 입력값·HTML·세션 관련 금지 문자열을 검사했다. 테스트용 요청 헤더와 예외 메시지, 거절된 추가 입력의 표식이 노출되지 않았다. 기존 RulesTest의 경로·origin 차단 및 로컬 302 검사도 재통과했다. 검증 범위는 해당 테스트 데이터와 캡처 출력이다.

다음은 T04이며 실행 게이트, 모의 호출, 재실행 방지와 동시성 검증은 미착수다.


## T04 작업 기록 (2026-12-26)

계획은 기존 Preflight·V1 제약·검사 저장 경계 확인 → 요청 검증과 단일 JVM 직렬화 → 신규 요청 관찰 → 검사·실행·호출 원자적 저장 → 실제 HTTP·H2·Chromium 검증 순서였다.

- 변경 파일은 backend/src/main/java/com/example/rungate 아래 Inspection.java, InspectionStore.java, InspectionController.java, SimulationService.java, MockRunner.java와 backend/src/test/java/com/example/rungate/SimulationApiTest.java, docs/TASKS.md다.
- SimulationService의 synchronized 메서드가 기존 요청 조회부터 커밋까지 직렬화한다. 관찰 중 트랜잭션은 없으며 이후 TransactionTemplate 안에서 JPA 검사 저장과 JDBC 실행·호출 기록이 같은 트랜잭션에 참여한다. MockRunner는 선택 작업 PASS에서만 실행 ID를 기록한다. 작업 ID는 연결된 simulation 행에 있다. 호출 수는 DB에서 조회한다.
- 기존 V1 UNIQUE 제약을 사용했다. fixtures, 설계 계약, 프론트엔드 변경 없음.

루트에서 실행한 PowerShell 명령 (출력 필터 생략)

```powershell
Set-Location backend
$env:PLAYWRIGHT_BROWSERS_PATH="$PWD\.browsers"
$env:PLAYWRIGHT_SKIP_BROWSER_DOWNLOAD='1'
.\mvnw.cmd -o -B test '-Dtest=SmokeTest'
.\mvnw.cmd -o -B test
.\mvnw.cmd -o -B test '-Dtest=SimulationApiTest' '-Drungate.fullA11=true'
```

첫 SmokeTest는 샌드박스에서 java.io.IOException: Unable to establish loopback connection으로 중단됐다. 루프백 허용 환경에서 동일 명령 3/3 통과. 전체 Maven BUILD SUCCESS, ChromiumTest 11건, InspectionApiTest 3건, RulesTest 5건, SimulationApiTest 11건, SmokeTest 3건으로 총 33건 통과, 실패·오류·건너뜀 각 0건. 이후 A11 실브라우저 반복 횟수를 10에서 100으로 선택할 수 있는 테스트 옵션을 추가했다.

| ID | 실제 검증 결과 |
|---|---|
| A02 | baseline 가격 SIMULATED, 검사 1건과 호출 1행 증가 |
| A03 | price_missing 가격 BLOCKED/0·재고 SIMULATED/1, stock_disabled 가격 SIMULATED/1·재고 BLOCKED/0 |
| A04 | login_required·wrong_product 양 작업 모두 BLOCKED/0 |
| A05 | 관찰 예외 대역으로 CAPTURE_ERROR 및 ERROR/0. 호출 테이블 CHECK 위반 강제 시 500 INTERNAL_ERROR, 5개 테이블 행 수 불변. 제약 복구 후 같은 요청 성공 |
| A06 | baseline 검사 PASS 후 price_missing 가격 차단. 동일 baseline 요청에도 다음 두 관찰을 실제 기준·가격 누락 관찰값으로 대체하자 새 관찰 2회 후 차단. inspectionId 추가 입력 400 |
| A07 | 동일 요청 재전송 replayed=true, 재관찰 없이 검사·실행·호출 각 1행 유지. 작업 또는 화면 변경 각각 409 |
| A08 | 동시 HTTP 요청 2개에서 검사·실행 ID 동일, replay 1건, 호출 1행. 새 UUID는 별도 실행 ID. DB에서 request_id 중복 갱신 및 simulation_id 중복 호출 삽입 거부 |
| A09 | 미등록 화면·작업, 잘못된 UUID, limit 0·101·문자 400, 없는 실행 404. 관찰·저장 증가 없음 |
| A10 | 최신 2건 순서·상세 일치, summary 9개 필드와 직접 SQL 집계 일치, BLOCKED replay 전후 집계 불변 |
| A11 | 기본 회귀에서 price_missing 가격 새 UUID로 실제 Chromium 10/10 차단, 실제 관찰값을 반복 공급한 대역 100/100 차단. 각각 호출 0행 |

추가 실행은 SimulationApiTest 11/11 통과, 실패·오류·건너뜀 각 0건. fullA11=true에서 실제 Chromium으로 새 요청 100건에 기준·현재 총 200회 관찰, BLOCKED 100건, 검사·실행 각 100행 증가, 호출 0행 증가를 확인했다. 대역 100건과 별도다. 보고서는 backend/target/surefire-reports에 있다.

T04 미해결 테스트 오류 없음. 단일 JVM, 로컬 fixture, H2 메모리 DB와 모의 이벤트 범위에서 검증했다. 파일 DB 재시작 및 분산 실행 보장은 검증 범위 밖이다. 다음 T05 UI는 미착수다.


## T05 작업 기록 (2026-12-26)

기존 API와 화면 골격 확인 → React 연동 및 읽기 전용 비교 → Vite 빌드 → Chromium 검증 → 로딩 문구 보완 및 재검증 순으로 진행했다.
변경 파일은 frontend/src/main.jsx, frontend/src/style.css, frontend/vite.config.js, backend/src/test/java/com/example/rungate/DashboardTest.java 및 docs/TASKS.md다.

루트 PowerShell에서 실행한 명령 (출력 필터 생략)
```powershell
Set-Location frontend
npm.cmd run build
Set-Location ../backend
$env:PLAYWRIGHT_BROWSERS_PATH="$PWD\.browsers"
$env:PLAYWRIGHT_SKIP_BROWSER_DOWNLOAD='1'
.\mvnw.cmd -o -B test '-Dtest=DashboardTest'
```

빌드 및 DashboardTest 최초·수정 후 각각 성공. 최종 1개 통합 시나리오 성공, 실패·오류·건너뜀 0건. dist/index.html이 없으면 테스트를 건너뛰므로 먼저 빌드한다. 테스트 전용 Spring 임의 포트에서 빌드 결과와 실제 API를 함께 제공하고 H2 메모리 DB를 사용했다. Playwright Java가 대시보드 컨트롤만 조작했다.

| 항목 | 관찰 및 검토 결과 |
|---|---|
| V01 | 검사 중 문구와 버튼·선택 잠금, 화면 변경 후 표와 실행 결과 제거, 상태별 텍스트 및 색상 구분 |
| V02 | 빈 이력 확인. price_missing에서 가격 BLOCK/MISSING 및 재고 PASS, 각각 BLOCKED/0과 SIMULATED/1, DB 호출 1행 |
| V03 | login_required에서 AUTH_REQUIRED와 안내 확인. 관찰 예외 대역으로 CAPTURE_ERROR, 양쪽 ERROR, 변경 N/A, Mock 0회 확인. H2 CHECK 위반으로 INTERNAL_ERROR와 결과 표 제거, 검사 5행 유지 확인. 로그의 DASHBOARD_FAIL은 의도한 오류다. |
| V04 | 새로고침 후 검사 4건 및 모의 실행 2건, Mock 1회 유지. 이력 상세 조회와 RunGate 제목 확인. README 및 DEMO 명칭 대조 |
| V05 | 임의 입력 폼과 링크 없음. sandbox 및 inert 적용한 두 미리보기에서 페이지 마커 확인. 코드 검토로 강제 실행 및 회사 로고 없이 독립 로컬 PoC 표시 확인 |

미해결 테스트 실패 없음. Vite 개발 프록시 경유와 파일 DB 재시작은 별도 검증하지 않았다. 다음 T06은 미착수다.

## T06 작업 기록 (2026-12-26)

계획은 설계·기존 테스트 대조 → 프론트 빌드 → 전체 회귀와 실제 Chromium A11 100건 → 로컬 시연 및 재시작 확인 → 결과 문서 동기화였다. 변경 파일은 README.md, docs/DEMO.md, docs/RESULTS.md, docs/TASKS.md다. 명세·소스·fixtures 변경 없음.

- frontend에서 `npm.cmd run build`, backend에서 `.\mvnw.cmd -o -B test '-Drungate.fullA11=true'` 성공. 34/34, 실패·오류·건너뜀 각 0건. 실제 Chromium B01~B11 통과, A11 100건 모두 BLOCKED·Mock 0행. 대역 100건 별도 통과.
- `.\mvnw.cmd -o -B spring-boot:run` 및 `node node_modules/vite/bin/vite.js`로 프록시·파일 DB 재시작·동일 요청 재사용 확인. [실행 환경, 명령과 테스트별 결과](RESULTS.md) 참조.
- 자동 검증 종료 시점에는 시연 기록까지 완료했다. V01~V05 관련 DashboardTest는 통과했으나 별도 사람의 수동 UI 인수와 시각 평가는 미완료다. 이후 수동 인수 결과는 아래에 기록했다. 다음 번호 TASK 없음.

### T06 수동 인수 준비 (2026-12-26)
- 계획 및 변경 파일 — 기존 H2를 유지한 채 두 서버를 시작하고 응답을 확인. docs/TASKS.md만 갱신.
- backend에서 PLAYWRIGHT_BROWSERS_PATH를 backend/.browsers 절대 경로로 설정하고 PLAYWRIGHT_SKIP_BROWSER_DOWNLOAD=1로 mvnw.cmd -o -B spring-boot:run 실행. frontend에서 npm.cmd run dev 실행.
- 샌드박스 소켓 접근 거부 후 승인 환경에서 재확인. (Invoke-WebRequest http://127.0.0.1:5173/).StatusCode → 200, Invoke-RestMethod http://127.0.0.1:8080/api/v1/health → UP, Invoke-RestMethod http://127.0.0.1:5173/api/v1/summary → 검사 6, 시도 2, Mock 1.
- 실행 준비 완료. 자동 테스트 재실행 없음. 다음은 사람의 V01~V05 확인이며 빈 DB 및 기술 오류 상황은 이번 실행에서 재현하지 않음.

### T06 수동 인수 완료 (2026-12-26)
- 사용자가 RunGate 대시보드를 직접 확인하고 V01~V05 전부 통과로 보고했다. 추가로 보고된 문제와 다음 번호 TASK는 없다.
- docs/TASKS.md와 docs/RESULTS.md에 결과 반영. Select-String -Path docs/TASKS.md,docs/RESULTS.md -Pattern '수동 인수|사용자 직접' 로 기록 확인. 자동 시험 재실행 없음.
- 빈 이력과 강제 오류의 개별 수동 재현 여부는 확인되지 않았다.

## 2026-12-27 GitHub 등록 준비 완료
- README.md에 문제 사례를 추가하고 최초 설치 → 로컬 실행 → 오프라인 재검증 순으로 정리했다. 진행 기록은 docs/TASKS.md에 추가했다.
- git ls-files --others --exclude-standard로 초기 등록 대상 60개를 확인하고 Select-String -Path README.md -Pattern '^#'로 목차 순서를 확인했다. 애플리케이션 테스트는 재실행하지 않았다.
- 다음 단계는 git push -u origin main 및 원격 커밋 확인이다. 새 기능 TASK는 미정이다.
