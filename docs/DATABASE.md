# RunGate — DB 설계

H2 file mode(기본 `data/rungate` 상대경로, 실행 경로 T01에서 고정, gitignore), 테스트 H2 mem. Flyway V1 초기 스키마, JPA ddl-auto=validate. 실제 SQL dialect/driver 호환성 검증, 타임존 UTC 저장/화면 KST 표기. 아래 논리 스키마가 구현 계약. 모든 PK generated BIGINT, 시간 TIMESTAMP WITH TIME ZONE, NOT NULL 기본, nullable 별도 표시. enum은 VARCHAR + check 또는 앱 validation. FK 삭제 cascade 금지(이력 보존). 개인정보 저장 없음.

| 테이블 | 컬럼 | 제약 및 목적 |
|---|---|---|
| inspection | id, fixture_id VARCHAR(40), contract_id VARCHAR(40), contract_version INT, kind VARCHAR(12) INSPECT/SIMULATE, baseline_status VARCHAR(12) PASS/ERROR, started_at, finished_at, changed_rule_count INT, technical_code VARCHAR(40) nullable | 각 새 검사 1행. duration은 시간차 계산. changed_rule_count >= 0; 기준/관찰 오류 시 0(알 수 없는 경우 UI N/A 처리) |
| operation_result | id, inspection_id FK, operation_id VARCHAR(40), status VARCHAR(12) PASS/BLOCK/ERROR, impact VARCHAR(8) NONE/HIGH/UNKNOWN | UNIQUE(inspection_id,operation_id). 작업별 상태 |
| rule_result | id, inspection_id FK, scope VARCHAR(40) COMMON 또는 operationId, rule_id VARCHAR(60), state VARCHAR(12) PASS/FAIL/NOT_CHECKED/ERROR, changed BOOLEAN, baseline_observation CLOB nullable, current_observation CLOB nullable, codes_json CLOB | UNIQUE(inspection_id,rule_id). 공통 규칙 1회만 기록. JSON에 제한된 관찰 상태만 저장. technical error에서는 미관찰 rule은 NOT_CHECKED, 오류 code는 inspection에 저장 |
| simulation | id, request_id CHAR(36), inspection_id FK, operation_id VARCHAR(40), status VARCHAR(12) SIMULATED/BLOCKED/ERROR, created_at | UNIQUE(request_id), UNIQUE(inspection_id). payload 비교는 inspection.fixture_id 및 operation_id. 각 새 simulate마다 검사 1행; replay 시 신규 행 없음 |
| mock_invocation | id, simulation_id FK, invoked_at | UNIQUE(simulation_id). PASS에서만 1행. 다른 작업이나 외부 저장 없는 단순 이벤트 |

```mermaid
erDiagram
  INSPECTION ||--|{ OPERATION_RESULT : has
  INSPECTION ||--|{ RULE_RESULT : has
  INSPECTION ||--o| SIMULATION : for
  SIMULATION ||--o| MOCK_INVOCATION : records
```

## 집계 정의
inspections=count(inspection) (INSPECT+SIMULATE 포함), operationPass/Block/Error=count(operation_result by status), simulationAttempts=count(simulation), simulated/blocked/error=count(simulation by status), mockInvocations=count(mock_invocation). mock count는 만들어진 invocation 행 수로 검증. inspection 오류 시 두 operation_result ERROR 생성. DB 오류로 rollback된 요청은 DB 집계에 반영되지 않음. 이 수치를 실제 서비스 성과로 주장하지 않는다.
목록은 id DESC, 기본 20, max 100. 인덱스 simulation.request_id unique, operation_result.inspection_id, rule_result.inspection_id 등. 이력 데이터에 업데이트/삭제 API 없음.
