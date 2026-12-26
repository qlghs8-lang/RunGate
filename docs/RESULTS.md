# RunGate — T06 검증 결과

2026-12-26 KST · Windows 11 amd64 · 독립 로컬 PoC

## 환경과 재현

Temurin 17.0.17+10, Maven Wrapper 3.4.0 / Maven 3.9.11, Spring Boot 3.5.16, H2 2.3.232, Flyway 11.7.2, Playwright Java 1.56.0, Chromium Headless Shell 141.0.7390.37 (1194), Node 24.13.0, npm 11.6.2, React 19.2.4, Vite 7.3.2. 버전 출력과 프로젝트 설정, Surefire 클래스 경로를 대조했다.

루트 PowerShell에서 실행한 명령이다. 출력 필터와 프로세스 관리 구문은 생략했다. 로컬 루프백 허용 환경에서 기존 캐시와 설치본을 사용했다.

```powershell
java -version
node -v
npm.cmd -v
Get-ChildItem backend/.browsers -Recurse -Filter *shell.exe | ForEach-Object { & $_.FullName --version }
Set-Location frontend
npm.cmd run build
Set-Location ../backend
.\mvnw.cmd -o -v
$env:PLAYWRIGHT_BROWSERS_PATH="$PWD\.browsers"
$env:PLAYWRIGHT_SKIP_BROWSER_DOWNLOAD='1'
.\mvnw.cmd -o -B test '-Drungate.fullA11=true'
```

## 전체 자동 시험

**Maven BUILD SUCCESS · 34/34 성공, 실패·오류·건너뜀 각 0건.** Vite 빌드 성공. 프론트엔드 별도 test 스크립트는 없다. Maven은 Spring 임의 포트와 H2 메모리 DB를 사용했다. 보고서는 backend/target/surefire-reports/TEST-*.xml에 있으며 재실행하면 갱신된다.

| 테스트 클래스 | 성공 | 검증 대상 |
|---|---:|---|
| SmokeTest | 3 | health UP, 미등록 리소스 거절, Chromium 기준 페이지 |
| ChromiumTest | 11 | B01~B11 |
| RulesTest | 5 | U01~U05 |
| InspectionApiTest | 3 | A01, 저장·조회·오류·U05 |
| SimulationApiTest | 11 | A02~A10, A11 두 방식 |
| DashboardTest | 1 | V01~V05 관련 동작을 한 시나리오로 실행 |

## 실제 Chromium 관찰

각 검사에서 기준이 PASS였고 규칙 7개와 작업 2개를 확인했다. 표의 변경은 계약 관찰이 달라진 규칙 수다. B08·B09는 expected.json에서 변경 목록을 지정하지 않아 실제 출력값을 기재했다. 두 경우 개별 규칙 4개는 NOT_CHECKED였다.

| ID | 화면 | 가격 | 재고 | 변경 | 실패 규칙과 코드 |
|---|---|---|---|---:|---|
| B01 | baseline | PASS | PASS | 0 | 없음 |
| B02 | cosmetic | PASS | PASS | 0 | 없음 |
| B03 | reorder | PASS | PASS | 0 | 없음 |
| B04 | price_missing | BLOCK | PASS | 1 | PRICE_FIELD MISSING, 0개 |
| B05 | price_ambiguous | BLOCK | PASS | 1 | PRICE_FIELD AMBIGUOUS, 2개 |
| B06 | price_repurposed | BLOCK | PASS | 1 | PRICE_FIELD NAME_MISMATCH |
| B07 | stock_disabled | PASS | BLOCK | 1 | STOCK_FIELD DISABLED, NOT_EDITABLE |
| B08 | login_required | BLOCK | BLOCK | 1 | AUTH AUTH_REQUIRED |
| B09 | wrong_product | BLOCK | BLOCK | 1 | PRODUCT CONTEXT_MISMATCH |
| B10 | price_button_changed | BLOCK | PASS | 1 | PRICE_BUTTON MISSING |
| B11 | price_type_changed | BLOCK | PASS | 1 | PRICE_FIELD TYPE_MISMATCH |

## 규칙과 API 검증

| ID | 통과한 확인 내용 |
|---|---|
| U01 | 관찰값에 누락·중복·복합 위반을 주입하고 공통 실패 시 개별 검사 생략 확인 |
| U02 | 잘못된 기준과 모의 시간 초과에서 BASELINE_INVALID 또는 CAPTURE_ERROR, 양 작업 ERROR |
| U03 | 잘못된 계약의 초기화 실패, 미등록 경로·URL 거절 및 관찰 0회 |
| U04 | cosmetic의 관찰 동일성, 관찰 맵 순서를 바꿔도 동일한 판정 |
| U05 | 응답·DB·로그의 금지 문자열과 관찰 키 검사, 인터셉터 대역에서 비허용 요청 차단, Chromium 로컬 302에서 후속 요청 없이 CAPTURE_ERROR |
| A01 | 화면 11개와 계약 조회, 검사 저장·목록·상세 대조, 실행 및 호출 0행 |
| A02 | baseline 가격 SIMULATED, 검사와 호출 각 +1 |
| A03 | price_missing 가격만 차단, stock_disabled 재고만 차단. 반대 작업 각각 호출 1회 |
| A04 | login_required와 wrong_product 양쪽 작업 BLOCKED/0 |
| A05 | 관찰 예외 주입 ERROR/0, H2 제약 위반 유도 시 HTTP 500과 5개 테이블 롤백 |
| A06 | 사전 PASS 후 새 관찰로 차단. 동일 화면의 관찰 변경은 대역 사용. inspectionId 입력 400 |
| A07 | 동일 요청 재사용 시 추가 호출 없음, 화면 또는 작업 변경 409 |
| A08 | 동시 동일 요청 2개에 호출 1행, 새 UUID 별도 실행, DB UNIQUE 검증 |
| A09 | 잘못된 ID·UUID·limit 400, 없는 이력 404, 관찰·저장 증가 없음 |
| A10 | 목록 순서와 상세 일치, 요약 9개 항목과 SQL 집계 일치, 재전송 후 집계 유지 |

### A11 — 가격 필드 삭제 화면에서 가격 수정 요청 반복

20:42:57 KST에 갱신된 SimulationApiTest XML에서 rungate.fullA11=true와 아래 두 테스트의 성공을 확인했다. 각 요청은 새 UUID를 사용했고 replayed=false였다.

| 시험 | 관찰 방식 | BLOCKED | Mock 증가 |
|---|---|---:|---:|
| a11Chromium | 요청마다 Chromium 기준·현재 각 1회, 총 200회 | 100/100 | 0행 |
| a11Scripted | 처음에 Chromium으로 얻은 기준·현재 한 쌍을 대역으로 반복 공급 | 100/100 | 0행 |

각 시험에서 검사 +100, 작업 결과 +200, 규칙 결과 +700, 실행 +100행을 검증했다. 응답과 실행별 DB 호출 수도 대조했다. 기본 10건 스모크는 따로 실행하지 않았다. 실제 브라우저 요청 수는 100건이며 처리량이나 외부 피해 방지량을 측정하지 않았다.

## 대시보드 자동 검증과 수동 확인 범위

DashboardTest가 빌드된 dist를 테스트용 Spring 서버에서 제공하고 실제 Chromium으로 대시보드만 조작했다. 가상 상품 폼에는 입력·클릭·제출을 하지 않았다.

| ID | 확인한 결과 |
|---|---|
| V01 | 검사 중 상태와 선택·버튼 잠금, 화면 변경 시 결과 표와 이전 실행 표시 제거 |
| V02 | 빈 이력, 가격 누락 MISSING과 BLOCK/PASS, 가격 BLOCKED/0 및 재고 SIMULATED/1 |
| V03 | 인증 안내와 AUTH_REQUIRED, 관찰 예외 주입 시 CAPTURE_ERROR·N/A·Mock 0회, DB 제약 위반 주입 시 INTERNAL_ERROR와 표 제거, 검사 5행 유지 |
| V04 | 새로고침 후 검사 4건·실행 이력 2건·Mock 1회, 상세 조회 및 RunGate 제목 |
| V05 | 대시보드 임의 입력 폼·링크 0개, inert 및 sandbox 미리보기 2개와 페이지 마커 확인. 소스에서 선택형 작업과 로컬 PoC 표기 확인 |

**수동 인수 완료 (2026-12-26)** — 사용자 직접 확인 결과 V01~V05 모두 통과했다. 빈 이력 및 강제 오류는 개별 수동 재현 여부가 확인되지 않아 자동 시험 결과로 구분한다. 아래 Vite HTTP 요청 기록은 수동 인수와 별개다. 강제 오류는 시험용 대역과 H2 제약으로 재현했다. 실제 브라우저 설치 장애나 운영 DB 장애를 일으키지 않았다.

## 기본 파일 DB와 Vite 프록시 시연 로그

위 환경 변수 유지 후 backend에서 `.\mvnw.cmd -o -B spring-boot:run`, frontend에서 `node node_modules/vite/bin/vite.js`로 실행했다. 8080 직접 health는 UP, 5173의 /, /demo/fixtures/baseline, /api/v1/health는 각각 HTTP 200이었다. 초기 요약은 모두 0이었다.

| 검사 ID | 요청 | 관찰 결과 |
|---|---|---|
| 1 | baseline 검사 | PASS/PASS, 변경 0 |
| 2 | cosmetic 검사 | PASS/PASS, 변경 0 |
| 3 | price_missing 검사 | 가격 BLOCK, 재고 PASS, PRICE_FIELD 변경 1 |
| 4 | 같은 화면 가격 모의 실행 #1 | BLOCKED, Mock 0회 |
| 5 | 같은 화면 재고 모의 실행 #2 | SIMULATED, Mock 1회 |
| 6 | login_required 검사 | AUTH로 양쪽 BLOCK, 변경 1 |

Spring 프로세스를 종료하고 같은 작업 디렉터리에서 다시 시작했다. 파일 H2의 Flyway 스키마 V1을 확인했다. 재시작 전후 모두 검사 6건, 작업 PASS 7·BLOCK 5·ERROR 0건, 실행 시도 2건 중 SIMULATED 1·BLOCKED 1·ERROR 0건, Mock 1건이었다. 재고 요청을 같은 UUID로 다시 보내자 검사 #5·실행 #2와 replayed=true가 반환됐다. 두 서버는 종료했으며 기본 파일 DB에 시연 이력이 남아 있다.

### 재현용 PowerShell

[README](../README.md)대로 서버를 시작한 뒤 별도 터미널에서 실행한다. 실제 요청에서 출력 선택과 프로세스 제어를 생략했다. 기존 이력이 있으면 ID와 누적값이 달라진다.

```powershell
$api='http://127.0.0.1:5173/api/v1'
Invoke-RestMethod http://127.0.0.1:8080/api/v1/health
foreach($path in '/','/demo/fixtures/baseline','/api/v1/health'){
  (Invoke-WebRequest "http://127.0.0.1:5173$path" -NoProxy).StatusCode
}
Invoke-RestMethod "$api/summary"
foreach($id in 'baseline','cosmetic','price_missing','login_required'){
  Invoke-RestMethod "$api/inspections" -Method Post -ContentType application/json -Body (@{fixtureId=$id}|ConvertTo-Json)
  if($id -eq 'price_missing'){
    foreach($op in 'PRICE_UPDATE','STOCK_UPDATE'){
      $body=@{fixtureId=$id;operationId=$op;requestId=[guid]::NewGuid().ToString()}|ConvertTo-Json
      Invoke-RestMethod "$api/simulations" -Method Post -ContentType application/json -Body $body
    }
  }
}
Invoke-RestMethod "$api/summary"
# 이 터미널을 유지하고 백엔드만 재시작한 뒤 아래 두 줄을 실행한다.
Invoke-RestMethod "$api/summary"
Invoke-RestMethod "$api/simulations" -Method Post -ContentType application/json -Body $body
```

## 한계

신규 머신 설치, 다른 OS·브라우저, 실제 쇼핑몰·인증·상품 변경·회사 엔진 연동, 검증 직후의 실시간 화면 변경, 분산 실행 보장은 검증하지 않았다. U05는 시험 데이터와 검사한 출력 범위에 한정된다. 단일 JVM과 고정 fixture에서의 결과를 상용 환경에 일반화할 수 없다.
