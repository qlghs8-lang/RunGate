CREATE TABLE inspection (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    fixture_id VARCHAR(40) NOT NULL,
    contract_id VARCHAR(40) NOT NULL,
    contract_version INT NOT NULL,
    kind VARCHAR(12) NOT NULL CHECK (kind IN ('INSPECT','SIMULATE')),
    baseline_status VARCHAR(12) NOT NULL CHECK (baseline_status IN ('PASS','ERROR')),
    started_at TIMESTAMP WITH TIME ZONE NOT NULL,
    finished_at TIMESTAMP WITH TIME ZONE NOT NULL,
    changed_rule_count INT NOT NULL CHECK (changed_rule_count >= 0),
    technical_code VARCHAR(40)
);

CREATE TABLE operation_result (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    inspection_id BIGINT NOT NULL REFERENCES inspection(id),
    operation_id VARCHAR(40) NOT NULL,
    status VARCHAR(12) NOT NULL CHECK (status IN ('PASS','BLOCK','ERROR')),
    impact VARCHAR(8) NOT NULL CHECK (impact IN ('NONE','HIGH','UNKNOWN')),
    UNIQUE (inspection_id, operation_id)
);

CREATE TABLE rule_result (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    inspection_id BIGINT NOT NULL REFERENCES inspection(id),
    scope VARCHAR(40) NOT NULL,
    rule_id VARCHAR(60) NOT NULL,
    state VARCHAR(12) NOT NULL CHECK (state IN ('PASS','FAIL','NOT_CHECKED','ERROR')),
    changed BOOLEAN NOT NULL,
    baseline_observation CLOB,
    current_observation CLOB,
    codes_json CLOB NOT NULL,
    UNIQUE (inspection_id, rule_id)
);

CREATE TABLE simulation (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    request_id CHAR(36) NOT NULL UNIQUE,
    inspection_id BIGINT NOT NULL UNIQUE REFERENCES inspection(id),
    operation_id VARCHAR(40) NOT NULL,
    status VARCHAR(12) NOT NULL CHECK (status IN ('SIMULATED','BLOCKED','ERROR')),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE TABLE mock_invocation (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    simulation_id BIGINT NOT NULL UNIQUE REFERENCES simulation(id),
    invoked_at TIMESTAMP WITH TIME ZONE NOT NULL
);
