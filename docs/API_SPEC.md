# RunGate — REST API 계약

Base /api/v1; JSON. 모든 ID는 등록된 fixture/contract operation만 허용. 외부 URL/상품 입력값/HTML/selector 받지 않는다. DTO validation, unknown fields 거부 권장(요청 객체에서 명시적으로 처리), path traversal 요청은 400/404. localhost only.

| Method | Path | 응답 |
|---|---|---|
| GET | /fixtures | fixtureId, label, description 배열(manifest). expected 판정 제공 금지 |
| GET | /contract | contractId/version, 공통 규칙/작업별 정의; 읽기 전용 |
| POST | /inspections | {fixtureId} → 새 검사 결과(200). 모든 operation 평가 |
| GET | /inspections/{id} | 저장된 검사 결과 |
| GET | /inspections?limit=20 | 최신 검사 요약 목록, 내림차순 |
| POST | /simulations | {requestId,fixtureId,operationId} → fresh 검사+모의 실행 결과(200) |
| GET | /simulations?limit=20 | 최신 모의 실행 목록 |
| GET | /simulations/{id} | 저장된 모의 실행 결과 |
| GET | /summary | 전체 DB 집계 |
| GET | /health (또는 actuator health) | 로컬 서버 상태 (T01에서 한 경로 확정) |

내부 HTML endpoint `GET /demo/fixtures/{fixtureId}` (manifest ID only, Content-Type text/html UTF-8). 허용된 local resource만 반환, 스크린샷/HTML 업로드 등 없음.

## 검사 응답 예시 (가격 필드 삭제, 스톡 정상)
```json
{
  "inspectionId": 1,
  "kind": "INSPECT",
  "fixtureId": "price_missing",
  "contractId": "product_edit",
  "contractVersion": 1,
  "baselineStatus": "PASS",
  "changedRuleCount": 1,
  "technicalCode": null,
  "startedAt": "2026-12-26T10:00:00Z",
  "finishedAt": "2026-12-26T10:00:01Z",
  "operations": [
    {"operationId": "PRICE_UPDATE", "status": "BLOCK", "impact": "HIGH", "failedRuleIds": ["PRICE_FIELD"]},
    {"operationId": "STOCK_UPDATE", "status": "PASS", "impact": "NONE", "failedRuleIds": []}
  ],
  "rules": [
    {"ruleId":"PRICE_FIELD","scope":"PRICE_UPDATE","state":"FAIL","changed":true,
     "codes":["MISSING"],
     "baselineObservation":{"count":1,"visible":true,"enabled":true,"editable":true,"tag":"input","type":"number","nameMatch":true},
     "currentObservation":{"count":0}}
  ]
}
```
실제 응답 rules는 모든 rule 결과를 포함(위 예시는 1개만 줄인 예). common 실패 시 각 작업 failedRuleIds에 common ID가 포함된다. 기술 오류에서는 technicalCode 반환, 관찰하지 않은 값 null 또는 생략, operation 상태 ERROR. 변경 판단 불가시 changedRuleCount=0과 technicalCode(또는 baseline ERROR)를 함께 표기, UI는 N/A. status는 실제 외부 처리 결과가 아니다.
검사 요약 목록은 inspectionId, fixtureId, kind, startedAt, operations(status,operationId,impact), changedRuleCount, technicalCode.

## 모의 실행
```json
{"requestId":"dee58fa8-e422-45c4-bb36-3d7ff3f82a0d","fixtureId":"price_missing","operationId":"PRICE_UPDATE"}
```
응답:
```json
{"simulationId":1,"inspectionId":2,"operationId":"PRICE_UPDATE","fixtureId":"price_missing","status":"BLOCKED","mockInvocationCount":0,"replayed":false,"requestId":"dee58fa8-e422-45c4-bb36-3d7ff3f82a0d"}
```
PASS→SIMULATED/1, BLOCK→BLOCKED/0, ERROR→ERROR/0. GET 또는 history replay 조회 시 inspection detail로 판정 근거 확인. 같은 requestId/payload POST 재호출의 replayed만 true, 그 외 원래 결과 유지. 새로운 requestId로 재검증. 저장/조회 시 mockInvocationCount는 실제 DB row count, 하드코딩 금지.

## summary
```json
{"inspections":0,"operationPass":0,"operationBlock":0,"operationError":0,"simulationAttempts":0,"simulated":0,"blocked":0,"error":0,"mockInvocations":0}
```
검사와 실행 집계의 분모 구분. 값은 DB 집계.

## HTTP 오류
- 400 INVALID_REQUEST (형식/허용 ID/limit 1~100 위반)
- 404 NOT_FOUND (조회 id 없음)
- 409 REQUEST_ID_CONFLICT (동일 requestId, 다른 fixture/operation)
- 500 INTERNAL_ERROR (DB 등 저장/서버 실패; 저장되었다고 주장 금지)
- 브라우저 검증 실패는 검사 기록 가능 시 200 status ERROR, 사용자가 복구 조치를 알 수 있게 technicalCode. 브라우저를 재설치하더라도 자동 재실행 없음.
- 공통 오류 body { "code":"...", "message":"한국어 설명", "correlationId":"uuid" }. stacktrace/HTML/인증 데이터 반환 금지.
