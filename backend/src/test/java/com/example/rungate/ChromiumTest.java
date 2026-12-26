package com.example.rungate;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.nio.file.Path;
import java.util.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import static org.junit.jupiter.api.Assertions.*;
import static com.example.rungate.Evaluator.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "spring.datasource.url=jdbc:h2:mem:rungate")
class ChromiumTest {
    @Autowired Preflight preflight;
    @Autowired ObjectMapper mapper;

    record Expected(String fixtureId, Map<String,Status> operations, List<String> changedRuleIds,
                    Map<String,List<String>> requiredCodes) {}

    @TestFactory
    List<DynamicTest> realChromium() throws IOException {
        var cases = mapper.readValue(Path.of("../fixtures/expected.json").toFile(), Expected[].class);
        assertEquals(11, cases.length);
        var tests = new ArrayList<DynamicTest>();
        for (Expected expected : cases) {
            String name = "B%02d %s".formatted(tests.size() + 1, expected.fixtureId());
            tests.add(DynamicTest.dynamicTest(name, () -> verify(expected)));
        }
        return tests;
    }

    private void verify(Expected expected) {
        Result result = preflight.inspect(expected.fixtureId());
        assertNull(result.technicalCode());
        assertEquals(Status.PASS, result.baselineStatus());
        assertEquals(7, result.rules().size());
        assertEquals(2, result.operations().size());
        for (Outcome op : result.operations()) {
            assertEquals(expected.operations().get(op.operationId()), op.status());
            assertEquals(op.status() == Status.PASS ? Impact.NONE : Impact.HIGH, op.impact());
            assertEquals(op.status() == Status.PASS ? Set.of() : expected.requiredCodes().keySet(),
                    Set.copyOf(op.failedRuleIds()));
        }
        if (expected.changedRuleIds() != null) {
            assertEquals(expected.changedRuleIds(), result.rules().stream()
                    .filter(RuleResult::changed).map(RuleResult::ruleId).toList());
        }
        for (RuleResult rule : result.rules()) {
            assertNotNull(rule.baselineObservation());
            if (expected.changedRuleIds() == null && !rule.scope().equals("COMMON")) {
                assertEquals(State.NOT_CHECKED, rule.state());
                assertNull(rule.currentObservation());
                assertFalse(rule.changed());
                continue;
            }
            var codes = expected.requiredCodes().getOrDefault(rule.ruleId(), List.of());
            assertEquals(codes.isEmpty() ? State.PASS : State.FAIL, rule.state());
            assertTrue(rule.codes().containsAll(codes));
            if (codes.contains("AMBIGUOUS")) assertEquals(Observation.countOnly(2), rule.currentObservation());
            if (codes.contains("MISSING")) assertEquals(Observation.countOnly(0), rule.currentObservation());
        }
        System.out.println(expected.fixtureId() + " " + result.operations() + " changed=" + result.changedRuleCount()
                + " " + result.rules().stream().flatMap(r -> r.codes().stream()).toList());
    }
}
