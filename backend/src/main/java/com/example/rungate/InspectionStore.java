package com.example.rungate;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.EntityManager;
import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import static com.example.rungate.Evaluator.*;

@Repository
@Transactional(readOnly = true)
class InspectionStore {
    record Detail(long inspectionId, String kind, String fixtureId, String contractId, int contractVersion,
                  String baselineStatus, int changedRuleCount, String technicalCode, Instant startedAt,
                  Instant finishedAt, List<Outcome> operations, List<RuleResult> rules) {}
    record Operation(String operationId, String status, String impact) {}
    record Item(long inspectionId, String fixtureId, String kind, Instant startedAt,
                List<Operation> operations, int changedRuleCount, String technicalCode) {}
    record Summary(long inspections, long operationPass, long operationBlock, long operationError,
                   long simulationAttempts, long simulated, long blocked, long error, long mockInvocations) {}

    private final EntityManager db;
    private final ObjectMapper mapper;

    InspectionStore(EntityManager db, ObjectMapper mapper) {
        this.db = db;
        this.mapper = mapper;
    }

    @Transactional
    public Detail save(String kind, String fixture, Instant start, Instant end, Result result) {
        var row = new Inspection(kind, fixture, start, end, result);
        db.persist(row);
        for (var op : result.operations()) db.persist(new OperationResult(row.id, op));
        for (var rule : result.rules()) {
            var stored = new StoredRule();
            stored.inspectionId = row.id;
            stored.ruleId = rule.ruleId();
            stored.scope = rule.scope();
            stored.state = rule.state().name();
            stored.changed = rule.changed();
            stored.codesJson = encode(rule.codes());
            stored.baselineObservation = encode(rule.baselineObservation());
            stored.currentObservation = encode(rule.currentObservation());
            db.persist(stored);
        }
        return new Detail(row.id, row.kind, fixture, row.contractId, row.contractVersion, row.baselineStatus,
                row.changedRuleCount, row.technicalCode, start, end, result.operations(), result.rules());
    }

    private String encode(Object value) {
        try {
            return value == null ? null : mapper.writeValueAsString(value);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Observation serialization failed", e);
        }
    }

    private RuleResult decode(StoredRule rule) {
        try {
            return new RuleResult(rule.ruleId, rule.scope, State.valueOf(rule.state), rule.changed,
                    List.of(mapper.readValue(rule.codesJson, String[].class)),
                    rule.baselineObservation == null ? null : mapper.readValue(rule.baselineObservation, Observation.class),
                    rule.currentObservation == null ? null : mapper.readValue(rule.currentObservation, Observation.class));
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Invalid stored observation", e);
        }
    }

    private List<OperationResult> operations(List<Long> ids) {
        return db.createQuery("from OperationResult where inspectionId in :ids order by id", OperationResult.class)
                .setParameter("ids", ids).getResultList();
    }

    public Optional<Detail> detail(long id) {
        var row = db.find(Inspection.class, id);
        if (row == null) return Optional.empty();
        var rules = db.createQuery("from StoredRule where inspectionId = :id order by id", StoredRule.class)
                .setParameter("id", id).getResultList().stream().map(this::decode).toList();
        var outcomes = operations(List.of(id)).stream().map(op -> {
            var failed = rules.stream().filter(r -> r.state() == State.FAIL)
                    .filter(r -> r.scope().equals("COMMON") || r.scope().equals(op.operationId))
                    .map(RuleResult::ruleId).toList();
            return new Outcome(op.operationId, Status.valueOf(op.status), Impact.valueOf(op.impact), failed);
        }).toList();
        return Optional.of(new Detail(id, row.kind, row.fixtureId, row.contractId, row.contractVersion,
                row.baselineStatus, row.changedRuleCount, row.technicalCode, row.startedAt, row.finishedAt,
                outcomes, rules));
    }

    public List<Item> latest(int limit) {
        var rows = db.createQuery("from Inspection order by id desc", Inspection.class)
                .setMaxResults(limit).getResultList();
        if (rows.isEmpty()) return List.of();
        var grouped = operations(rows.stream().map(i -> i.id).toList()).stream()
                .collect(Collectors.groupingBy(op -> op.inspectionId,
                        Collectors.mapping(op -> new Operation(op.operationId, op.status, op.impact), Collectors.toList())));
        return rows.stream().map(i -> new Item(i.id, i.fixtureId, i.kind, i.startedAt,
                grouped.get(i.id), i.changedRuleCount, i.technicalCode)).toList();
    }

    public Summary summary() {
        Object[] counts = (Object[]) db.createNativeQuery("""
                select (select count(*) from inspection),
                       (select count(*) from operation_result where status='PASS'),
                       (select count(*) from operation_result where status='BLOCK'),
                       (select count(*) from operation_result where status='ERROR'),
                       (select count(*) from simulation),
                       (select count(*) from simulation where status='SIMULATED'),
                       (select count(*) from simulation where status='BLOCKED'),
                       (select count(*) from simulation where status='ERROR'),
                       (select count(*) from mock_invocation)
                """).getSingleResult();
        var n = Arrays.stream(counts).mapToLong(v -> ((Number) v).longValue()).toArray();
        return new Summary(n[0], n[1], n[2], n[3], n[4], n[5], n[6], n[7], n[8]);
    }
}

