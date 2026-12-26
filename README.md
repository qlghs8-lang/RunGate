# RunGate — 웹 자동화 실행 전 계약 검사

상품 수정 화면에서 가격 입력란만 사라졌다면 재고 변경도 중단해야 할까? RunGate는 각 작업에 필요한 화면 요소와 상태를 미리 정의하고, 실행 직전에 실제 화면이 그 조건을 만족하는지 확인한다.

가상 상품 P-100의 가격·재고 수정 화면 11개를 Chromium으로 읽고 작업별 실행 조건을 판정하는 독립 로컬 PoC다. 특정 기업의 공식 제품이나 소스코드와 무관하다.

**가격 필드 삭제**를 선택하고 **검사**를 누르면 가격은 BLOCK, 재고는 PASS다. **새 검사 후 모의 실행**은 기준과 현재 화면을 다시 관찰한다. 선택한 작업이 PASS일 때만 MockRunner가 H2에 이벤트 한 건을 기록한다. BLOCK과 기술 오류인 ERROR에서는 호출하지 않는다. 상품 값을 입력하거나 저장 버튼을 누르지 않는다.

[동작 예시](docs/DEMO.md) · [검증 결과와 한계](docs/RESULTS.md)

## 처음 실행하기

JDK 17과 Node.js 24를 준비한 뒤 **최초 설치 → 로컬 실행** 순서로 진행한다. 테스트만 실행하려면 최초 설치 후 [오프라인 재검증](#오프라인-재검증)으로 이동한다.

### 검증 환경

Windows 11 x64에서 검증했다. 아래 명령은 저장소 루트에서 PowerShell로 실행한다.
Temurin JDK 17.0.17, Maven Wrapper 3.4.0 / Maven 3.9.11, Spring Boot 3.5.16
(BOM 관리 H2 2.3.232, Flyway 11.7.2), Playwright Java 1.56.0 / Chromium Headless Shell 141.0.7390.37 (1194).
Node 24.13.0, npm 11.6.2, React 및 React DOM 19.2.4, Vite 7.3.2. 전역 Maven 불필요.

### 최초 설치

최초 설치에는 네트워크 연결이 필요하다.

```powershell
Set-Location frontend
npm.cmd ci --no-audit --no-fund
Set-Location ../backend
$env:PLAYWRIGHT_BROWSERS_PATH="$PWD\.browsers"
Remove-Item Env:PLAYWRIGHT_SKIP_BROWSER_DOWNLOAD -ErrorAction SilentlyContinue
.\mvnw.cmd -B compile exec:java '-Dexec.mainClass=com.microsoft.playwright.CLI' '-Dexec.args=install chromium --only-shell'
```

처음 Maven 테스트나 서버를 실행할 때 캐시에 없는 의존성이 있다면 아래 명령에서 `-o`를 빼고 한 번 실행한다. 이후 오프라인 의존성 오류는 Maven 캐시와 Wrapper 배포본을 확인한다. CAPTURE_ERROR는 브라우저 경로·설치와 로컬 서버 응답을 확인한다. BASELINE_INVALID는 기준 화면과 계약을 확인한다. 복구 후 새 요청으로 검증한다. DB 오류가 나면 서버와 이력을 확인한다.

### 로컬 실행

터미널 1에서 다음을 실행한다.

```powershell
Set-Location backend
$env:PLAYWRIGHT_BROWSERS_PATH="$PWD\.browsers"
$env:PLAYWRIGHT_SKIP_BROWSER_DOWNLOAD='1'
.\mvnw.cmd -o -B spring-boot:run
```

터미널 2에서 서버 상태를 확인하고 대시보드를 시작한다.

```powershell
Invoke-RestMethod http://127.0.0.1:8080/api/v1/health
Set-Location frontend
npm.cmd run dev
```

대시보드 주소는 http://127.0.0.1:5173 이다. Vite는 /api와 /demo/fixtures/ 요청을 127.0.0.1:8080으로 전달한다. 두 서버 모두 로컬 전용이다. 종료할 때 각 터미널에서 Ctrl+C를 누른다. Flyway V1과 이력은 backend/data/rungate.mv.db에 남는다. 기존 이력이 있으면 실행 전후의 증가분을 비교한다.

## 오프라인 재검증

각 터미널은 프로젝트 루트에서 시작한다. Maven 배포본·의존성 캐시, backend/.browsers의 Chromium, frontend/node_modules가 준비된 환경 기준이다. 먼저 프론트엔드를 빌드한다. dist/index.html이 없으면 DashboardTest가 건너뛰어진다.

```powershell
Set-Location frontend
npm.cmd run build
Set-Location ../backend
$env:PLAYWRIGHT_BROWSERS_PATH="$PWD\.browsers"
$env:PLAYWRIGHT_SKIP_BROWSER_DOWNLOAD='1'
.\mvnw.cmd -o -B test '-Drungate.fullA11=true'
```

기본 test는 A11 실제 브라우저 반복을 10건으로 줄인다. 위 명령은 100건이다. 테스트는 임의 포트와 메모리 H2를 사용한다. backend/target/surefire-reports에서 실패·오류·건너뜀을 모두 확인한다.

## 설계 문서
- [목적, 범위, 가설, 완료 기준](docs/PROJECT.md)
- [설계 결정 및 대안](docs/DECISIONS.md)
- [검증 계약, 판정 규칙, 실행 정책](docs/REQUIREMENTS.md)
- [모듈, 흐름, 보안, 동시성](docs/ARCHITECTURE.md)
- [저장 모델 및 제약](docs/DATABASE.md)
- [REST 계약](docs/API_SPEC.md)
- [인수 테스트와 예상 결과](docs/TEST_CASES.md)
- fixtures/: 로컬 HTML 11개, 계약 정의, 예상 판정

## 비목표
외부 쇼핑몰 크롤링/로그인, 자동 복구, LLM, 실제 주문·상품·재고 변경, 원격 서버로 고객 정보 전송, 상용 서비스 및 실제 효과 입증.
