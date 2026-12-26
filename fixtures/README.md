# Fixture 사용법
- manifest.json: 허용된 fixture route ID 및 고정 자원 경로. 사용자 지정 경로 금지.
- contract.json: 가상의 상품 수정 계약 v1, 두 업무(PRICE_UPDATE/STOCK_UPDATE).
- pages/*.html: 실제 브라우저에서 읽기 전용으로 렌더링하는 11개 화면. 입력 및 버튼이 존재하지만 form/script/네트워크가 없으며 어떤 상품도 반영하지 않는다.
- expected.json: 테스트 전용 oracle. production evaluator에 넣지 않는다. requiredCodes는 최소 포함 기대(한 규칙에서 다수 위반 허용). changedRuleIds=null인 공통 실패는 operation별 NOT_CHECKED가 생기므로 상세 변경 수의 판정 대상에서 제외, 두 업무 상태와 공통 원인만 단언. 나머지는 changedRuleIds 정확 비교.
- CSS, 배치 변경은 intentionally 계약 관찰 기준 NONE. 페이지 자체 변경 없음이라는 의미가 아님.
- 예시 입력 숫자/상품 ID는 가상 데이터. 값 자체를 읽거나 저장하지 않는다.
