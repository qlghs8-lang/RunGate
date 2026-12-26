package com.example.rungate;

import java.time.Instant;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

@Service
record SimulationService(Preflight preflight, InspectionStore inspections, JdbcTemplate db,
                         TransactionTemplate transaction, MockRunner runner) {
    record Request(String requestId, String fixtureId, String operationId) {}
    record Result(long simulationId, long inspectionId, String operationId, String fixtureId,
                  String status, long mockInvocationCount, boolean replayed, String requestId) {}

    private static final String SELECT = """
            select s.id, s.inspection_id, s.operation_id, i.fixture_id, s.status, s.request_id,
                   (select count(*) from mock_invocation m where m.simulation_id=s.id) as calls
            from simulation s join inspection i on i.id=s.inspection_id
            """;

    private List<Result> read(String clause, Object arg, boolean replayed) {
        return db.query(SELECT + clause, (rs, n) -> new Result(rs.getLong("id"), rs.getLong("inspection_id"),
                rs.getString("operation_id"), rs.getString("fixture_id"), rs.getString("status"),
                rs.getLong("calls"), replayed, rs.getString("request_id")), arg);
    }

    Optional<Result> detail(long id) {
        return read("where s.id=?", id, false).stream().findFirst();
    }

    List<Result> latest(int limit) {
        return read("order by s.id desc limit ?", limit, false);
    }

    // Hold the singleton monitor through commit. Only a payload conflict returns empty.
    synchronized Optional<Result> simulate(Request request) {
        var prior = read("where s.request_id=?", request.requestId(), true);
        if (!prior.isEmpty()) {
            return prior.stream().filter(r -> r.fixtureId().equals(request.fixtureId())
                    && r.operationId().equals(request.operationId())).findFirst();
        }

        var start = Instant.now();
        var check = preflight.inspect(request.fixtureId());
        var end = Instant.now();
        var selected = check.operations().stream()
                .filter(op -> op.operationId().equals(request.operationId())).findFirst().orElseThrow();
        String status = switch (selected.status()) {
            case PASS -> "SIMULATED";
            case BLOCK -> "BLOCKED";
            case ERROR -> "ERROR";
        };

        return Optional.of(transaction.execute(tx -> {
            var saved = inspections.save("SIMULATE", request.fixtureId(), start, end, check);
            db.update("""
                    insert into simulation(request_id, inspection_id, operation_id, status, created_at)
                    values (?, ?, ?, ?, current_timestamp)
                    """, request.requestId(), saved.inspectionId(), request.operationId(), status);
            long id = db.queryForObject("select id from simulation where request_id=?", Long.class, request.requestId());
            if (selected.status() == Evaluator.Status.PASS) runner.invoke(id);
            return detail(id).orElseThrow();
        }));
    }
}
