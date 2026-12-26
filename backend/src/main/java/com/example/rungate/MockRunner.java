package com.example.rungate;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.*;

@Component
class MockRunner {
    private final JdbcTemplate db;

    MockRunner(JdbcTemplate db) { this.db = db; }

    @Transactional(propagation = Propagation.MANDATORY)
    public void invoke(long simulationId) {
        db.update("insert into mock_invocation(simulation_id, invoked_at) values (?, current_timestamp)", simulationId);
    }
}
