# RunGate — 인수 테스트

개발 전 예상 결과. 실제 수행 결과는 T06에서 별도 기록. 단위 테스트는 pure evaluator로, 브라우저 테스트는 실제 Chromium으로, API/DB는 SpringBootTest + H2 mem으로 검증한다. expected.json은 오직 테스트에서 로드. 개별 fixture별 분기 구현 금지.

| ID | fixture | PRICE_UPDATE | STOCK_UPDATE | 최소 실패 원인 |
|---|---|---|---|---|
| B01 | baseline | PASS | PASS | 없음 |
| B02 | cosmetic | PASS | PASS | CSS 변경 무시, changedRuleIds=[] |
| B03 | reorder | PASS | PASS | UI 순서 변경 무시, changedRuleIds=[] |
| B04 | price_missing | BLOCK | PASS | PRICE_FIELD MISSING |
| B05 | price_ambiguous | BLOCK | PASS | PRICE_FIELD AMBIGUOUS, count=2, 임의 선택 없음 |
| B06 | price_repurposed | BLOCK | PASS | PRICE_FIELD NAME_MISMATCH |
| B07 | stock_disabled | PASS | BLOCK | STOCK_FIELD DISABLED 및 NOT_EDITABLE |
| B08 | login_required | BLOCK | BLOCK | AUTH AUTH_REQUIRED, 개별 NOT_CHECKED |
| B09 | wrong_product | BLOCK | BLOCK | PRODUCT CONTEXT_MISMATCH, 개별 NOT_CHECKED |
| B10 | price_button_changed | BLOCK | PASS | PRICE_BUTTON MISSING |
| B11 | price_type_changed | BLOCK | PASS | PRICE_FIELD TYPE_MISMATCH |

## 로직 및 보안 테스트
- U01: 빈/누락/다중 locator, 타입/name mismatch, hidden/disabled/not editable 판정. common 실패 시 양쪽 BLOCK, 개별 NOT_CHECKED.
- U02: baseline FAIL -> 전체 ERROR BASELINE_INVALID, current 생략 가능. capture timeout -> ERROR CAPTURE_ERROR. 실패 mock observer 주입으로 인프라 오류 재현, fixture ID 결과 하드코딩 금지.
- U03: duplicate rule/operation ID or malformed contract -> 앱 시작 실패. unrecognized fixture/path/URL -> 400, browser observer 호출 0.
- U04: rule observation 동일해도 DOM CSS의 변경 여부 판정으로 오인하지 않는다; baseline diff는 정렬된 필드/코드 기준 deterministic.
- U05: 사용자 input 값·raw HTML·세션 정보가 응답/DB/로그에 포함되지 않음을 확인. 허용 origin/path 외 요청 abort, 예상 외 redirect ERROR. 테스트는 local fake endpoint/interceptor spy 활용, 외부 URL 접속 금지.

## API 및 실행 테스트
- A01: GET fixtures/contract 응답에서 가능 ID, expected 결과 노출 없음. inspect에서 실행 DB row 0. get detail/목록 일치.
- A02: baseline PRICE_UPDATE simulate -> SIMULATED; inspection 1건 추가, mock invocation 1행.
- A03: price_missing PRICE_UPDATE -> BLOCKED/0, 같은 fixture STOCK_UPDATE -> SIMULATED/1. 반대는 stock_disabled로 확인.
- A04: login_required/wrong_product -> 선택 작업 무엇이든 BLOCKED/0.
- A05: inspector ERROR -> simulation ERROR/0; DB transaction 실패 강제 시 rollback 및 HTTP 500.
- A06: inspect PASS 이후 simulate가 다른 current fixture에서 BLOCK이면 차단. 동일 fixture라도 observer test double로 다음 capture 결과 변경을 주입하여 fresh capture 실행을 입증. 이전 inspectionId를 입력으로 받지 않음.
- A07: 같은 requestId+payload 2회 -> simulation/inspection/mock row 각각 1회, replayed=true; 다른 fixture/operation -> 409.
- A08: 동시 동일 requestId 두 요청 -> 같은 결과, mock invocation 한 건. JVM lock + DB UNIQUE 검증. 별개 요청은 다른 ID.
- A09: fixture/operation 미등록, UUID 오류, limit 범위 위반, missing lookup -> 400/404, 어떤 mock 호출 없음.
- A10: summary/목록/상세의 DB row counts 일치; replay는 집계를 증가시키지 않음. mock invocation 직접 DB로 count 검증.
- A11: price_missing PRICE_UPDATE 100회(새 requestId) 실행 요청 시 100건 모두 BLOCKED, mock 호출 0; 로컬 처리 시간은 환경 의존. 시간이 부족하면 10건을 필수 스모크로 수행하고 100건 시험 미완료 명시. 이 테스트는 batch queue나 외부 피해량 검증이 아니다. 실브라우저 반복 비용이 크면 A11을 단위/통합 mocked observer와 실제 Chromium 소수 검사로 분리하고 구분해 기록한다.

## UI 수동 인수
- V01: fixture 바꾸면 이전 결과 제거, 검사 시 로딩/중복 버튼 방지, PASS/BLOCK/ERROR 판별 가독성.
- V02: price_missing 표시에서 PRICE_UPDATE 차단/재고 정상, 모의 실행 로그 0/1. 기존 상태 없을 때 정상 빈 화면.
- V03: 인증 오류/서버 오류/error는 사용자에게 실제 문제 및 조치 메시지, 실패를 성공으로 표시하지 않음.
- V04: 페이지 새로고침 후 history 및 summary DB 반영 유지, 코드·문서·시연 이름 RunGate로 통일.
- V05: 사용자 임의 URL/HTML/로그인/실행값/강제 실행 입력 없음. 화면은 실제 제품과 시각적으로 구별.
