package com.example.rungate;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.*;
import org.springframework.boot.test.system.*;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.context.annotation.*;
import org.springframework.http.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "spring.datasource.url=jdbc:h2:mem:inspection_api")
@ExtendWith(OutputCaptureExtension.class)
class InspectionApiTest {
    @Autowired TestRestTemplate http;
    @Autowired JdbcTemplate db;
    @Autowired Probe probe;
    static final String API = "/api/v1/";
    static final String PATH = API + "inspections";

    @TestConfiguration
    static class Wiring {
        @Bean @Primary
        Probe probe(BrowserObserver browser) { return new Probe(browser); }
    }

    static class Probe implements Preflight.Observer {
        final BrowserObserver browser;
        final AtomicInteger calls = new AtomicInteger();
        volatile boolean fail;
        volatile boolean transactionSeen;

        Probe(BrowserObserver browser) { this.browser = browser; }

        public Map<String, Evaluator.Observation> capture(String id) {
            calls.incrementAndGet();
            if (TransactionSynchronizationManager.isActualTransactionActive()) transactionSeen = true;
            if (fail) throw new IllegalStateException("session-canary");
            return browser.capture(id);
        }
    }

    JsonNode get(String path) {
        var response = http.getForEntity(path, JsonNode.class);
        assertEquals(200, response.getStatusCode().value());
        return response.getBody();
    }

    JsonNode inspect(String fixture) {
        var headers = new HttpHeaders();
        headers.set("X-Test-Session", "session-canary");
        var request = new HttpEntity<>(Map.of("fixtureId", fixture), headers);
        var response = http.postForEntity(PATH, request, JsonNode.class);
        assertEquals(200, response.getStatusCode().value());
        var detail = response.getBody();
        assertEquals(7, detail.get("rules").size());
        assertEquals(2, detail.get("operations").size());
        assertTrue(detail.equals(get(PATH + "/" + detail.get("inspectionId"))));
        return detail;
    }

    void error(ResponseEntity<JsonNode> response, int status, String code) {
        assertEquals(status, response.getStatusCode().value());
        var body = response.getBody();
        assertEquals(code, body.path("code").asText());
        UUID.fromString(body.path("correlationId").asText());
        assertFalse(body.path("message").asText().isBlank());
        assertEquals(3, body.size());
        safe(body.toString());
    }

    void safe(String text) {
        String lower = text.toLowerCase(Locale.ROOT);
        for (String token : List.of("session-canary", "input-canary", "jsessionid", "cookie",
                "<html", "<input", "<!doctype", "29000", "\"value\"", "p-999")) {
            assertFalse(lower.contains(token), "금지된 정보 감지");
        }
    }

    @Test
    void catalogAndInvalidRequests(CapturedOutput output) {
        var fixtures = get(API + "fixtures");
        assertEquals(11, fixtures.size());
        fixtures.forEach(f -> {
            assertEquals(3, f.size());
            for (String key : List.of("fixtureId", "label", "description")) assertTrue(f.hasNonNull(key));
        });
        var contract = get(API + "contract");
        assertEquals(1, contract.path("version").asInt());
        assertEquals(2, contract.path("operations").size());
        assertFalse(contract.has("expected"));
        int calls = probe.calls.get();
        for (var payload : List.of(Map.of(), Map.of("fixtureId", "../baseline"),
                Map.of("fixtureId", "baseline", "value", "input-canary"))) {
            error(http.postForEntity(PATH, payload, JsonNode.class), 400, "INVALID_REQUEST");
        }
        for (String limit : List.of("0","101","bad","")) {
            error(http.getForEntity(PATH + "?limit=" + limit, JsonNode.class), 400, "INVALID_REQUEST");
        }
        error(http.getForEntity(PATH + "/99999", JsonNode.class), 404, "NOT_FOUND");
        assertEquals(calls, probe.calls.get());
        safe(output.getAll());
    }

    @Test
    void historyAndPrivacy(CapturedOutput output) {
        var before = get(API + "summary");
        var first = inspect("price_missing");
        assertEquals("PRICE_FIELD", first.at("/operations/0/failedRuleIds/0").asText());
        assertEquals("PASS", first.at("/operations/1/status").asText());
        var second = inspect("wrong_product");
        assertEquals(1, second.get("changedRuleCount").asInt());
        second.get("operations").forEach(op -> assertEquals("PRODUCT", op.at("/failedRuleIds/0").asText()));
        var list = get(PATH + "?limit=1");
        assertEquals(1, list.size());
        assertEquals(second.get("inspectionId"), list.get(0).get("inspectionId"));
        assertFalse(list.get(0).has("rules"));
        var summary = get(API + "summary");
        assertEquals(before.get("inspections").asInt()+2, summary.get("inspections").asInt());
        assertEquals(before.get("operationBlock").asInt()+3, summary.get("operationBlock").asInt());
        assertEquals(before.get("operationPass").asInt()+1, summary.get("operationPass").asInt());
        for (String table : List.of("simulation","mock_invocation")) {
            assertEquals(0, db.queryForObject("select count(*) from " + table, Integer.class));
        }
        assertFalse(probe.transactionSeen);
        var fields = Set.of("count","visible","enabled","editable","tag","type","nameMatch","contextMatch","authMatch");
        for (var detail : List.of(first, second)) {
            safe(detail.toString());
            for (var rule : detail.get("rules")) {
                for (String key : List.of("baselineObservation","currentObservation")) {
                    rule.get(key).fieldNames().forEachRemaining(name -> assertTrue(fields.contains(name)));
                }
            }
        }
        for (String table : List.of("inspection","operation_result","rule_result")) {
            db.query("select * from " + table, (org.springframework.jdbc.core.RowCallbackHandler) rs -> {
                for (int i = 1; i <= rs.getMetaData().getColumnCount(); i++) {
                    if (rs.getMetaData().getColumnType(i) == java.sql.Types.CLOB ||
                            rs.getMetaData().getColumnType(i) == java.sql.Types.VARCHAR) {
                        String value = rs.getString(i);
                        if (value != null) {
                            safe(value);
                            assertFalse(value.contains("100"));
                        }
                    }
                }
            });
        }
        safe(get(PATH).toString() + summary + output.getAll());
    }

    @Test
    void captureFailureAndRollback(CapturedOutput output) {
        probe.fail = true;
        try {
            var failed = inspect("baseline");
            assertEquals("CAPTURE_ERROR", failed.path("technicalCode").asText());
            assertEquals(0, failed.path("changedRuleCount").asInt());
            failed.get("operations").forEach(op -> assertEquals("ERROR", op.path("status").asText()));
            failed.get("rules").forEach(rule -> assertEquals("NOT_CHECKED", rule.path("state").asText()));
            var before = get(API + "summary");
            assertEquals(2, before.get("operationError").asInt());
            long rules = db.queryForObject("select count(*) from rule_result", Long.class);
            db.execute("alter table rule_result add constraint test_failure check (rule_id <> 'STOCK_BUTTON') nocheck");
            try {
                error(http.postForEntity(PATH, Map.of("fixtureId","baseline"), JsonNode.class), 500, "INTERNAL_ERROR");
                assertEquals(before, get(API + "summary"));
                assertEquals(rules, db.queryForObject("select count(*) from rule_result", Long.class));
            } finally {
                db.execute("alter table rule_result drop constraint test_failure");
            }
            safe(output.getAll());
        } finally {
            probe.fail = false;
        }
    }
}
