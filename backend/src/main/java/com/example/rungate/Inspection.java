package com.example.rungate;

import jakarta.persistence.*;
import java.time.Instant;

@MappedSuperclass
abstract class HistoryRow {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    Long id;
}

@Entity
class Inspection extends HistoryRow {
    String fixtureId;
    String contractId;
    int contractVersion;
    String kind;
    String baselineStatus;
    Instant startedAt;
    Instant finishedAt;
    int changedRuleCount;
    String technicalCode;

    protected Inspection() {}

    Inspection(String kind, String fixtureId, Instant started, Instant finished, Evaluator.Result result) {
        this.fixtureId = fixtureId;
        contractId = result.contractId();
        contractVersion = result.contractVersion();
        this.kind = kind;
        baselineStatus = result.baselineStatus().name();
        startedAt = started;
        finishedAt = finished;
        changedRuleCount = result.changedRuleCount();
        technicalCode = result.technicalCode();
    }
}

@Entity
class OperationResult extends HistoryRow {
    Long inspectionId;
    String operationId;
    String status;
    String impact;

    protected OperationResult() {}

    OperationResult(Long inspectionId, Evaluator.Outcome outcome) {
        this.inspectionId = inspectionId;
        operationId = outcome.operationId();
        status = outcome.status().name();
        impact = outcome.impact().name();
    }
}

@Entity @Table(name = "rule_result")
class StoredRule extends HistoryRow {
    Long inspectionId;
    String scope;
    String ruleId;
    String state;
    boolean changed;
    @Lob String baselineObservation;
    @Lob String currentObservation;
    @Lob String codesJson;

    protected StoredRule() {}
}

