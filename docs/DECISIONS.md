# RunGate — 의사결정 기록 (ADR)
기준일 2026-12-26. 주제 및 독립 개발은 사용자 승인, 아래 세부 구현은 설계 선택이며 구현 검증 전이다.

| ID | 채택 | 이유 / 제외 대안 / 한계 |
|---|---|---|
| D01 | 계약 기반 검증 + 영향도 + mock 실행 보류 | 단순 HTML diff보다 업무 의미에 집중. 전체 브라우저 자동화 엔진/실제 상품등록 제외 |
| D02 | 고정 fixture allowlist, 외부 URL 금지, loopback 전용 | 실제 회사 API/권한 미확인. 고객사 로컬 분산 저장 철학 반영. 상용 호환성 검증 아님 |
| D03 | 실제 렌더링 Playwright Java | HTML 파서만으로 visibility/editability 판단 불가. 브라우저 설치 비용 감수; Jsoup 불필요 |
| D04 | exact label/role + 타입/name/컨텍스트 | 단일 selector 존재만으로 잘못된 의미를 놓칠 수 있음. 일반적 UI 의미 변경을 완전히 검증할 수는 없음 |
| D05 | 기준 fixture를 매 요청 관찰, 계약 버전 고정 | 기준 승인 UI/원격 수집/자동 갱신 제외. baseline이 실패하면 ERROR·미실행, 현재 PASS를 보장하지 않음 |
| D06 | 작업별 공통 조건+개별 규칙 모두 검사 | PRICE_UPDATE와 STOCK_UPDATE 독립 판정. 전역 변경이 모든 작업에 영향 주는 것은 아님 |
| D07 | PASS/BLOCK/ERROR, 불확실 시 차단 | BLOCK은 업무 계약 위반, ERROR는 기술 실패/기준 오류. 실행은 PASS만; 전체 HTML 해시 변화는 근거로 사용하지 않음 |
| D08 | inspect와 simulate 분리, simulate에서 재검사 | 오래된 PASS 재사용 금지. 실환경 TOCTOU는 해결하지 못하며 실서비스 적용 시 단계별/실행 직후 검증 필요 |
| D09 | MockRunner만, 선택 작업 하나/요청 | 값 전송, 클릭, 저장 제외. 단일 JVM 락/DB UNIQUE로 중복 invocation 방지, 실제 외부 효과의 exactly-once 보장 아님 |
| D10 | H2 file + Flyway + React/Vite + 실제 브라우저 | 짧은 개발 기간, 로컬 재현성. MySQL·Redis·Kafka·Docker·분산 앱 제외. T01 호환 버전 고정 |
| D11 | raw DOM/값/쿠키/스크린샷 저장 금지 | 관찰 상태 및 계약 ID/고정 fixture ID만 저장. PII 수집 방지. 외부 원인 추적에 필요한 자료의 범위는 별도 검토 |
| D12 | 결정론적 비교, 자동 재탐색/LLM/강제 실행 없음 | 모호한 대상을 임의 선택하면 오동작 위험. 수동 계약 수정/재검증은 코드/fixture 버전 변경으로만 가능 |
| D13 | 실제 DB 집계 및 테스트 evidence | 미실행/오차단/실패 수치를 분리. 가상 시험 결과를 실제 회사 성과로 일반화하지 않음 |

새 결정은 ID/날짜/배경/대안/선택/명세 영향/사용자 승인 여부 기록. 이전 결정을 무단 변경하지 않는다.
