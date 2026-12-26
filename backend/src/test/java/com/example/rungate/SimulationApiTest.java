package com.example.rungate;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.*;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.context.annotation.*;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "spring.datasource.url=jdbc:h2:mem:simulation_api")
class SimulationApiTest {
    static final String API = "/api/v1/", PATH = API + "simulations";
    static final String PRICE = "PRICE_UPDATE", STOCK = "STOCK_UPDATE";
    @Autowired TestRestTemplate http;
    @Autowired JdbcTemplate db;
    @Autowired Probe probe;

    @TestConfiguration
    static class Wiring {
        @Bean @Primary
        Probe probe(BrowserObserver browser) { return new Probe(browser); }
    }

    static class Probe implements Preflight.Observer {
        final BrowserObserver browser;
        final AtomicInteger calls = new AtomicInteger();
        final Queue<Map<String, Evaluator.Observation>> scripted = new ConcurrentLinkedQueue<>();
        volatile boolean fail, transactionSeen;

        Probe(BrowserObserver browser) { this.browser = browser; }

        public Map<String, Evaluator.Observation> capture(String id) {
            calls.incrementAndGet();
            if (TransactionSynchronizationManager.isActualTransactionActive()) transactionSeen = true;
            if (fail) throw new IllegalStateException();
            var next = scripted.poll();
            return next == null ? browser.capture(id) : next;
        }
    }

    @AfterEach void reset() {
        probe.fail = false;
        probe.scripted.clear();
        assertFalse(probe.transactionSeen);
    }

    Map<String,String> request(String fixture, String op) {
        return new HashMap<>(Map.of("requestId", UUID.randomUUID().toString(), "fixtureId", fixture, "operationId", op));
    }

    JsonNode get(String path) {
        var response = http.getForEntity(path, JsonNode.class);
        assertEquals(200, response.getStatusCode().value());
        return response.getBody();
    }

    void error(Object body, int status, String code) {
        var response = body instanceof String path ? http.getForEntity(path, JsonNode.class)
                : http.postForEntity(PATH, body, JsonNode.class);
        assertEquals(status, response.getStatusCode().value());
        assertEquals(code, response.getBody().get("code").asText());
        UUID.fromString(response.getBody().get("correlationId").asText());
    }

    JsonNode post(Map<String,String> request, String status, int calls) {
        var response = http.postForEntity(PATH, request, JsonNode.class);
        assertEquals(200, response.getStatusCode().value());
        var result = response.getBody();
        request.forEach((k,v) -> assertEquals(v, result.get(k).asText()));
        assertEquals(status, result.get("status").asText());
        assertEquals(calls, result.get("mockInvocationCount").asInt());
        assertEquals(calls, count("mock_invocation where simulation_id=" + result.get("simulationId").asLong()));
        return result;
    }

    long count(String table) {
        return db.queryForObject("select count(*) from " + table, Long.class);
    }

    List<Long> rows() {
        return List.of(count("inspection"), count("operation_result"), count("rule_result"),
                count("simulation"), count("mock_invocation"));
    }

    void delta(List<Long> before, long attempts, long calls) {
        var now = rows();
        long[] expected = {attempts, 2*attempts, 7*attempts, attempts, calls};
        for (int i=0; i<expected.length; i++) assertEquals(expected[i], now.get(i)-before.get(i));
    }

    @Test void a02Baseline() {
        var before = rows();
        var result = post(request("baseline", PRICE), "SIMULATED", 1);
        assertFalse(result.get("replayed").asBoolean());
        assertEquals("SIMULATE", get(API+"inspections/"+result.get("inspectionId")).get("kind").asText());
        delta(before, 1, 1);
    }

    @Test void a03Isolation() {
        post(request("price_missing", PRICE), "BLOCKED", 0);
        post(request("price_missing", STOCK), "SIMULATED", 1);
        post(request("stock_disabled", PRICE), "SIMULATED", 1);
        post(request("stock_disabled", STOCK), "BLOCKED", 0);
    }

    @Test void a04Common() {
        for (String fixture : List.of("wrong_product", "login_required"))
            for (String op : List.of(PRICE, STOCK)) post(request(fixture, op), "BLOCKED", 0);
    }

    @Test void a05ErrorAndRollback() {
        probe.fail = true;
        var result = post(request("baseline", PRICE), "ERROR", 0);
        assertEquals("CAPTURE_ERROR", get(API+"inspections/"+result.get("inspectionId")).get("technicalCode").asText());
        probe.fail = false;
        var before = rows();
        var req = request("baseline", PRICE);
        db.execute("alter table mock_invocation add constraint test_failure check (simulation_id < 0) nocheck");
        try {
            error(req, 500, "INTERNAL_ERROR");
            assertEquals(before, rows());
        } finally {
            db.execute("alter table mock_invocation drop constraint test_failure");
        }
        post(req, "SIMULATED", 1);
    }

    void inspectPass() {
        var result = http.postForObject(API+"inspections", Map.of("fixtureId","baseline"), JsonNode.class);
        for (var op : result.get("operations")) assertEquals("PASS", op.get("status").asText());
    }

    @Test void a06Fresh() {
        inspectPass();
        post(request("price_missing", PRICE), "BLOCKED", 0);
        inspectPass();
        var before = probe.calls.get();
        probe.scripted.add(probe.browser.capture("baseline"));
        probe.scripted.add(probe.browser.capture("price_missing"));
        post(request("baseline", PRICE), "BLOCKED", 0);
        assertEquals(before+2, probe.calls.get());
        assertTrue(probe.scripted.isEmpty());
        var req = request("baseline", PRICE);
        req.put("inspectionId","1");
        error(req, 400, "INVALID_REQUEST");
    }

    @Test void a07ReplayConflict() {
        var before = rows();
        var req = request("baseline", PRICE);
        var first = post(req, "SIMULATED", 1);
        int calls = probe.calls.get();
        var replay = post(req, "SIMULATED", 1);
        assertTrue(replay.get("replayed").asBoolean());
        assertEquals(first.get("simulationId"), replay.get("simulationId"));
        req.put("operationId", STOCK);
        error(req, 409, "REQUEST_ID_CONFLICT");
        req.put("operationId", PRICE);
        req.put("fixtureId","cosmetic");
        error(req, 409, "REQUEST_ID_CONFLICT");
        assertEquals(calls, probe.calls.get());
        delta(before, 1, 1);
    }

    @Test void a08Concurrent() throws Exception {
        var before = rows();
        var req = request("baseline", PRICE);
        var barrier = new CyclicBarrier(2);
        var pool = Executors.newFixedThreadPool(2);
        Callable<JsonNode> send = () -> {
            barrier.await(10, TimeUnit.SECONDS);
            return post(req, "SIMULATED", 1);
        };
        try {
            var a = pool.submit(send);
            var b = pool.submit(send);
            var first = a.get(60, TimeUnit.SECONDS);
            var second = b.get(60, TimeUnit.SECONDS);
            assertEquals(first.get("simulationId"), second.get("simulationId"));
            assertEquals(first.get("inspectionId"), second.get("inspectionId"));
            assertNotEquals(first.get("replayed"), second.get("replayed"));
            delta(before, 1, 1);
            var other = post(request("baseline", PRICE), "SIMULATED", 1);
            assertNotEquals(first.get("simulationId"), other.get("simulationId"));
            assertThrows(DuplicateKeyException.class, () -> db.update(
                    "update simulation set request_id=? where id=?", req.get("requestId"), other.get("simulationId").asLong()));
            assertThrows(DuplicateKeyException.class, () -> db.update(
                    "insert into mock_invocation(simulation_id,invoked_at) values (?,current_timestamp)",
                    first.get("simulationId").asLong()));
            delta(before, 2, 2);
        } finally {
            pool.shutdownNow();
        }
    }

    @Test void a09Invalid() {
        var before = rows();
        int calls = probe.calls.get();
        error(request("unknown", PRICE), 400, "INVALID_REQUEST");
        error(request("baseline", "unknown"), 400, "INVALID_REQUEST");
        var req = request("baseline", PRICE);
        req.put("requestId","1-1-1-1-1");
        error(req, 400, "INVALID_REQUEST");
        for (String size : List.of("0","101","bad")) error(PATH+"?limit="+size, 400, "INVALID_REQUEST");
        error(PATH+"/999999", 404, "NOT_FOUND");
        assertEquals(calls, probe.calls.get());
        assertEquals(before, rows());
    }

    @Test void a10History() {
        var pass = post(request("baseline", STOCK), "SIMULATED", 1);
        var req = request("price_missing", PRICE);
        var block = post(req, "BLOCKED", 0);
        var summary = get(API+"summary");
        assertTrue(post(req, "BLOCKED", 0).get("replayed").asBoolean());
        assertEquals(summary, get(API+"summary"));
        var list = get(PATH+"?limit=2");
        assertEquals(2, list.size());
        assertEquals(block, list.get(0));
        assertEquals(pass, list.get(1));
        for (var row : list) assertEquals(row, get(PATH+"/"+row.get("simulationId")));
        Map.of("inspections","inspection", "simulationAttempts","simulation", "mockInvocations","mock_invocation",
                "simulated","simulation where status='SIMULATED'", "blocked","simulation where status='BLOCKED'",
                "error","simulation where status='ERROR'", "operationPass","operation_result where status='PASS'",
                "operationBlock","operation_result where status='BLOCK'", "operationError","operation_result where status='ERROR'")
                .forEach((key,table) -> assertEquals(count(table), summary.get(key).asLong()));
    }

    @Test void a11Chromium() {
        repeatBlocked(Boolean.getBoolean("rungate.fullA11") ? 100 : 10);
    }

    @Test void a11Scripted() {
        var baseline = probe.browser.capture("baseline");
        var missing = probe.browser.capture("price_missing");
        for (int i=0; i<100; i++) {
            probe.scripted.add(baseline);
            probe.scripted.add(missing);
        }
        repeatBlocked(100);
        assertTrue(probe.scripted.isEmpty());
    }

    void repeatBlocked(int attempts) {
        var before = rows();
        int calls = probe.calls.get();
        for (int i=0; i<attempts; i++)
            assertFalse(post(request("price_missing", PRICE), "BLOCKED", 0).get("replayed").asBoolean());
        delta(before, attempts, 0);
        assertEquals(calls+2*attempts, probe.calls.get());
    }
}

