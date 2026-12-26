package com.example.rungate;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.microsoft.playwright.*;
import com.sun.net.httpserver.HttpServer;
import java.io.*;
import java.net.InetSocketAddress;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.*;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.boot.web.servlet.context.ServletWebServerApplicationContext;
import org.springframework.context.support.GenericApplicationContext;
import static com.example.rungate.Evaluator.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "spring.datasource.url=jdbc:h2:mem:rungate")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class RulesTest {
    @Autowired Preflight preflight;
    @Autowired ObjectMapper mapper;
    @Autowired TestRestTemplate http;
    @LocalServerPort int port;
    Map<String,Observation> baseline;
    ContractRegistry.Contract contract;

    @BeforeAll
    void capture() {
        baseline = preflight.observer().capture("baseline");
        contract = preflight.registry().contract;
        assertTrue(validBaseline(contract, baseline));
    }

    @Test
    void U01() {
        var current = new HashMap<>(baseline);
        for (int count : List.of(0, 2)) {
            current.put("PRICE_FIELD", Observation.countOnly(count));
            var result = evaluate(contract, baseline, current);
            assertEquals(List.of(count == 0 ? "MISSING" : "AMBIGUOUS"), result.rules().get(3).codes());
            assertEquals(Status.PASS, result.operations().get(1).status());
        }
        current.put("PRICE_FIELD", new Observation(1, false, false, false, "textarea", "text", false, null, null));
        current.put("PRICE_BUTTON", Observation.countOnly(0));
        var result = evaluate(contract, baseline, current);
        assertEquals(List.of("DISABLED", "HIDDEN", "NAME_MISMATCH", "NOT_EDITABLE", "TAG_MISMATCH",
                "TYPE_MISMATCH"), result.rules().get(3).codes());
        assertEquals(2, result.changedRuleCount());
        current.put("AUTH", Observation.countOnly(0));
        current.put("PAGE", Observation.countOnly(2));
        result = evaluate(contract, baseline, current);
        assertEquals(2, result.changedRuleCount());
        for (var op : result.operations()) {
            assertEquals(Status.BLOCK, op.status());
            assertEquals(List.of("PAGE", "AUTH"), op.failedRuleIds());
        }
        result.rules().stream().skip(3).forEach(r -> assertEquals(State.NOT_CHECKED, r.state()));
    }

    private Preflight with(Preflight.Observer observer) {
        return new Preflight(preflight.fixtures(), preflight.registry(), observer);
    }

    private void error(Result result, String code) {
        assertEquals(code, result.technicalCode());
        assertEquals(0, result.changedRuleCount());
        for (var op : result.operations()) {
            assertEquals(Status.ERROR, op.status());
            assertEquals(Impact.UNKNOWN, op.impact());
        }
    }

    @Test
    void U02() {
        var incomplete = new HashMap<>(baseline);
        incomplete.remove("PRICE_FIELD");
        error(evaluate(contract, baseline, incomplete), "CAPTURE_ERROR");
        var observer = mock(Preflight.Observer.class);
        var bad = preflight.observer().capture("wrong_product");
        when(observer.capture("baseline")).thenReturn(bad);
        error(with(observer).inspect("cosmetic"), "BASELINE_INVALID");
        verify(observer, never()).capture("cosmetic");
        when(observer.capture("baseline")).thenReturn(baseline);
        when(observer.capture("cosmetic")).thenThrow(new TimeoutError("timeout"));
        var result = with(observer).inspect("cosmetic");
        assertEquals(Status.PASS, result.baselineStatus());
        error(result, "CAPTURE_ERROR");
        when(observer.capture("baseline")).thenThrow(new TimeoutError("timeout"));
        error(with(observer).inspect("cosmetic"), "CAPTURE_ERROR");
    }

    @Test
    void U03() throws IOException {
        String json = Files.readString(Path.of("../fixtures/contract.json"));
        for (String invalid : List.of(json.replace("STOCK_FIELD", "PRICE_FIELD"),
                json.replace("STOCK_UPDATE", "PRICE_UPDATE"), json.replace("CONTEXT", "UNKNOWN"),
                json.replace("expectedValue", "missing"), "{}", "{")) {
            try (var context = new GenericApplicationContext()) {
                context.registerBean(ContractRegistry.class, new ByteArrayInputStream(
                        invalid.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
                var failure = assertThrows(org.springframework.beans.BeansException.class, context::refresh);
                assertTrue(failure.contains(IllegalArgumentException.class) || failure.contains(IOException.class));
            }
        }
        var observer = mock(Preflight.Observer.class);
        for (String id : List.of("unknown", "pages/baseline.html", "http://127.0.0.1/other", "../baseline")) {
            assertThrows(IllegalArgumentException.class, () -> with(observer).inspect(id));
            String url = "http://127.0.0.1:" + port + "/demo/fixtures/" + id;
            assertEquals(400, http.getForEntity(url, String.class).getStatusCode().value());
        }
        verifyNoInteractions(observer);
    }

    @Test
    void U04() {
        var cosmetic = preflight.observer().capture("cosmetic");
        assertEquals(baseline, cosmetic);
        assertEquals(0, evaluate(contract, baseline, cosmetic).changedRuleCount());
        var disabled = preflight.observer().capture("stock_disabled");
        assertEquals(evaluate(contract, baseline, disabled),
                evaluate(contract, new TreeMap<>(baseline), new TreeMap<>(disabled)));
    }

    @Test
    @ExtendWith(OutputCaptureExtension.class)
    void U05(CapturedOutput logs) throws IOException {
        var result = preflight.inspect("wrong_product");
        assertEquals(Status.BLOCK, result.operations().get(0).status());
        Set<String> allowed = Set.of("count", "visible", "enabled", "editable", "tag", "type",
                "nameMatch", "contextMatch", "authMatch");
        for (var rule : result.rules()) {
            var node = mapper.valueToTree(rule.baselineObservation());
            node.fieldNames().forEachRemaining(key -> assertTrue(allowed.contains(key)));
        }
        var failed = with(id -> { throw new TimeoutError("cookie jsessionid input-canary"); }).inspect("baseline");
        String output = (mapper.writeValueAsString(List.of(result, failed)) + logs.getAll()).toLowerCase(Locale.ROOT);
        for (String token : List.of("p-999", "<html", "<input", "cookie", "jsessionid", "input-canary", "\"value\"")) {
            assertFalse(output.contains(token), token);
        }
        var frame = mock(Frame.class);
        String origin = "http://127.0.0.1:" + port;
        for (String denied : List.of(origin + "/api/v1/health", "http://127.0.0.1:1/demo/fixtures/baseline")) {
            var route = mock(Route.class);
            var request = mock(Request.class);
            when(route.request()).thenReturn(request);
            when(request.url()).thenReturn(denied);
            when(request.method()).thenReturn("GET");
            when(request.isNavigationRequest()).thenReturn(true);
            when(request.frame()).thenReturn(frame);
            new BrowserObserver.Guard(origin + "/demo/fixtures/baseline", frame).handle(route);
            verify(route).abort();
            verify(route, never()).fetch(any());
        }

        var local = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        var hits = new AtomicInteger();
        local.createContext("/demo/fixtures/baseline", exchange -> {
            hits.incrementAndGet();
            exchange.getResponseHeaders().add("Location", "/demo/fixtures/cosmetic");
            exchange.sendResponseHeaders(302, -1);
            exchange.close();
        });
        local.createContext("/", exchange -> { hits.incrementAndGet(); exchange.close(); });
        local.start();
        try {
            var server = mock(ServletWebServerApplicationContext.class, RETURNS_DEEP_STUBS);
            when(server.getWebServer().getPort()).thenReturn(local.getAddress().getPort());
            var observer = new BrowserObserver(preflight.fixtures(), preflight.registry(), server);
            error(with(observer).inspect("baseline"), "CAPTURE_ERROR");
            assertEquals(1, hits.get());
        } finally {
            local.stop(0);
        }
    }
}
