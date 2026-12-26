# RunGate — Codex 작업 지침

- 한국어로 소통한다. 이 저장소는 독립 PoC이며 특정 기업의 공식 제품/소스코드와 무관하다.
- 작업 시작 전 README, CONTEXT, DECISIONS, PROJECT, REQUIREMENTS, ARCHITECTURE, DATABASE, API_SPEC, TEST_CASES, TASKS를 읽는다. 상세 계약 우선: REQUIREMENTS → API_SPEC/DATABASE/ARCHITECTURE(영역별) → TEST_CASES/fixtures → PROJECT → CONTEXT/DECISIONS. 충돌은 임의 해석하지 말고 보고하고 승인 후 문서 동기화.
- 한 세션 한 TASK. 이미 구현된 코드를 먼저 확인하고 계획/변경 파일/검증 명령/결과를 기록한다. 추측으로 기존 코드나 기능을 덮어쓰지 않는다. 사용자에게 코드 전달 시 수정된 파일 전체를 제공한다.
- fixtures는 읽기 전용 기준 입력. 예상 결과를 맞추려고 판정값을 하드코딩하거나 fixture ID를 조건 분기하지 않는다. 테스트는 실제 브라우저 관찰 값으로 판정한다.
- 외부 연결 금지. 브라우저는 허용된 localhost fixture URL만 열며 외부 네트워크, 앱 외부 페이지, 임의 사용자 URL/HTML, 계정·쿠키·주문정보, 실제 클릭/제출을 사용하지 않는다. 앱은 loopback에만 바인딩. 비밀값/raw HTML/스크린샷을 기록하지 않는다.
- 실행은 MockRunner뿐. PASS 시만 mock 호출. BLOCK/ERROR/불명확 상태는 미실행. 사전 검사 결과를 재사용하여 실행하지 말 것. 실제 실행 엔진 연동은 승인 없이 추가하지 않는다.
- Java17/Maven Wrapper, Spring Boot 3.5.x, Playwright Java, H2, Flyway, React/Vite, Node LTS(설치 환경 확인). 버전은 T01에서 호환 확인 후 고정, 의존성 추가 최소화. Docker/Kafka/Redis/AI 제외.
- 증거 없는 성능 수치·실제 회사 결함·기존 기능 부재·상용 적용성 주장 금지. 본인 환경에서 실제로 실행한 테스트만 통과로 표시.
- 브라우저 설치나 환경 문제로 실행할 수 없으면 정확한 오류 및 필요한 조치를 보고하고 대체 파서 결과를 실브라우저 테스트로 포장하지 않는다.
- 커밋/푸시/공개/기존 SKU-Bridge 수정은 별도 사용자 승인 없이 하지 않는다. 파일 삭제, 대규모 리팩터링, 외부 접근·스택 변경·범위 확대 전에 사용자 확인.
- 각 TASK 종료 시 진행표를 갱신: 완료/미완료, 실제 명령, 성공/실패 테스트, 잔여 문제, 다음 TASK. 미해결 오류를 숨기지 않는다.
