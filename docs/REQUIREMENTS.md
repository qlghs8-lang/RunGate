# RunGate — 상세 구현 계약

## 공통 규칙
- fixture/contract ID는 제공 목록만 허용. 사용자가 URL, HTML, selector, 상품 값, script를 입력하는 API는 없다.
- `contract.json`은 버전 1, 읽기 전용 개발 fixture. rules.id 전역 유일, operation.id 유일, common rule 및 operation rule 필수. 잘못된 계약은 시작 실패(임의 기본값 사용 금지).
- **PASS:** 모든 공통 규칙과 해당 작업의 모든 규칙 통과. **BLOCK:** 결정적으로 하나 이상 위반. **ERROR:** 탐색/타임아웃/브라우저 오류로 신뢰할 관찰을 하지 못하거나 기준 fixture 자체가 비정상. ERROR는 미실행. 기술 오류가 있으면 전체 작업 ERROR(의도치 않은 허용 금지). 각 작업 독립적으로 판정한다.
- 모든 규칙 검사(첫 실패에서 종료하지 않음), 단 공통 PAGE/PRODUCT/AUTH 규칙은 모두 검사하되 그 중 오류가 있으면 개별 작업 규칙은 NOT_CHECKED로 기록하여 잘못된 컨텍스트를 읽지 않는다. 기준 검사 실패 시 현재 평가를 생략할 수 있다. BLOCK은 예외가 아닌 업무 결과.
- 실제 화면과 동일한 사용자 인터페이스 의미를 확인하되 상용 실행 가능성을 보장하지 않는다. 결과는 관찰 시점의 계약 충족 여부이다.

## F01. 자동화 계약
계약 JSON은 `contractId, version, common, operations`을 제공한다. 각 rule은 `id, kind, label, role, expectedTag, expectedType, expectedName, requiredEditable, attribute, expectedValue` 중 kind에 맞는 필드만 사용. unknown kind/중복 ID/필수값 누락/operation 미정의는 시작 실패. 숫자 타입의 가격 및 재고 값 자체는 읽지 않는다.
- CONTEXT: 공통 고정 selector `#page-context`의 유일성, visible 상태 및 `data-page-id`/ `data-product-id` 속성을 각각 확인. pageId=PRODUCT_EDIT, productId=P-100.
- AUTH: 고정 `#auth-state`가 유일하고 visible, `data-state=AUTHENTICATED`. 로그인 화면/marker 누락은 BLOCK.
- FIELD: Playwright getByLabel(label, exact=true)로 찾은 rendered 요소의 개수=1, visible/enabled/editable(정의된 경우), tag/type/name 기대값 일치. 정확한 사용자 라벨 및 HTML 계약으로 식별. 필드 type은 DOM의 effective input type 또는 정규화된 속성으로 확인. 읽은 실제 입력값은 저장하거나 전송하지 않는다.
- BUTTON: getByRole(role=button,name=label,exact=true), count=1, tag=button, type=button, visible/enabled. 제출 버튼은 demo에서 클릭하지 않는다. aria-label/label을 모의 규칙처럼 사용하되 반드시 해당 locator 결과를 관찰한다.
- locator 0개 MISSING, 여러 개 AMBIGUOUS(첫 결과 선택 금지). 요소 단일이면 위반 종류를 모두 수집: HIDDEN, DISABLED, NOT_EDITABLE, TAG_MISMATCH, TYPE_MISMATCH, NAME_MISMATCH, CONTEXT_MISMATCH, AUTH_REQUIRED. NOT_CHECKED는 실패가 아닌 평가 생략(공통 위반은 이미 BLOCK). 브라우저 기술 오류 CAPTURE_ERROR; 기준 정상 아님 BASELINE_INVALID.
- 규칙 상태 PASS/FAIL/NOT_CHECKED/ERROR. 각 rule의 observation은 count, visible, enabled, editable, tag, type, nameMatch, contextMatch, authMatch 등 필요한 제한 필드만; 실제 속성값(비교에 필요한 기대값 제외), DOM 원문, 입력값은 저장 금지.
- 계약 version, 규칙 ID를 검사 이력에 함께 저장. 수동 변경은 새 버전/fixture로 기록하고 이전 이력을 덮지 않는다.

## F02/F03. 기준 관찰, 변경 감지, 영향도
1. 승인된 baseline fixture를 실제 Chromium에서 읽기 전용 렌더링·검사. 모든 작업 PASS가 기준 유효 조건. 실패 시 전체 ERROR 및 원인 기록.
2. current fixture를 동일 계약으로 렌더링·검사. fixture는 고정된 정상/변형 화면이며 실제 쇼핑몰이 아님.
3. rule별 관찰의 고정 필드/정렬된 실패코드를 baseline과 비교한다. 의미 있는 변화(RELEVANT_CHANGE)만 보고. CSS/배치 변화 등 비계약 변경은 계약 관찰에 영향이 없으면 변경 없음(NONE)으로 표기. 픽셀/전체 DOM 비교 아님.
4. 공통 규칙 실패 시 두 작업 BLOCK. 개별 규칙 실패 시 해당 작업만 BLOCK. 기술 오류 시 전체 ERROR. baseline/current snapshot은 raw HTML이 아니라 관찰 규칙 데이터.
5. 영향도 HIGH=BLOCK, UNKNOWN=ERROR, NONE=PASS. 백분율 점수나 AI 추정은 없음. PASS는 UI 계약 충족일 뿐 실서버 로직 정상 보장 아님.
6. summary: 작업별 상태, 실패 규칙 ID/오류 코드/관찰 count와 기대 조건, 변경된 계약 규칙 수(공통 규칙 중복 계수 금지), 판정 근거. 결과를 DB에 저장 후 응답.

## F04. 실행 게이트
- `inspect`는 모든 업무 검사만 수행. 실행 권한을 부여하지 않는다.
- `simulate`는 requestId(UUID), fixtureId, operationId를 받는다. 새 baseline/current 검사 수행. 선택 작업 PASS에만 MockRunner 호출(업무 실행 이벤트 1개 insert). 다른 작업의 BLOCK은 선택 작업의 PASS를 무효화하지 않음. 컨텍스트 오류 및 기술 오류는 모든 작업 보류.
- 브라우저는 검사에만 사용. 필드 채우기/클릭/폼 제출/외부 네트워크/실제 상품 데이터 수정 금지. MockRunner는 해당 simulation ID와 operation ID만 기록하며 브라우저 전송 없음.
- 실행 전 current 관찰은 같은 simulate 호출 내에서 fresh capture. 검증과 mock invocation 사이에 실제 외부 I/O 없음. 이 설계는 live DOM 변경이나 실제 외부 실행의 TOCTOU/원자성을 해결하지 않는다.
- SIMULATED(모의 호출 완료), BLOCKED(계약 위반), ERROR(기술 실패), mockInvocationCount 1 또는 0. mock은 DB 이벤트로만 표현한다. 실제 반영 성공률/외부 피해 방지량이 아님.
- requestId가 이미 존재하고 fixture/operation 동일하면 저장 응답 재사용(재검사/재호출 안 함). 다른 payload면 409 REQUEST_ID_CONFLICT. 동시 실행은 단일 JVM 실행 락으로 직렬화, DB UNIQUE 최종 방어. 재검사 희망 시 새 requestId. 실환경 분산 exactly-once는 비목표.
- BLOCKED/ERROR에서 강제 실행, 자동 보정, 재시도 버튼 없음. 새 요청으로 재검사만 가능. DB 오류면 rollback/HTTP 500, 성공으로 표시 금지.

## F05. UI 및 집계
한 화면: fixture 선택, 기준/현재 가상 화면(서비스가 제공하는 정적 HTML을 별도 미리보기 또는 읽기 전용 보기로 노출; 실제 클릭 없음), 검사 요청, 두 작업 카드, 관찰 차이 표, 작업 선택 및 모의 실행 버튼, 최신 검사·실행 이력, 요약.
- 선택 fixture 변경 시 기존 UI 검사 결과 clear, 실행은 언제나 새 검사. 버튼 처리 중 중복 방지. 서버 결과만 출력.
- 총 검사 건수(inspection rows), 작업 판정 수(PASS/BLOCK/ERROR), 실행 시도 수(simulation rows), mock 호출 수(invocation rows), 차단/오류 수. 중복 request 재사용은 증가하지 않음. BLOCK 비율은 모의 실행 시도 기준만 명시. 검사와 실행 건수 분리.
- API 오류와 계약 위반은 다른 상태로 나타낸다. 실제 제품 명칭/로고 사용 금지. 로컬 PoC임을 명시.

## F06. 검증 및 완료
TEST_CASES와 fixtures/expected.json 기준으로 real Chromium 자동 테스트, repository/API 테스트, UI 수동 검증 및 실제 명령 기록. 테스트 실패 시 원인/미완료 명시. mock 로직은 fixture ID를 읽어 결과를 결정하지 않는다.
