package com.example.rungate;

import com.microsoft.playwright.*;
import com.microsoft.playwright.options.ServiceWorkerPolicy;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.test.web.server.LocalServerPort;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "spring.datasource.url=jdbc:h2:mem:rungate")
class SmokeTest {
    @LocalServerPort int port;
    @Autowired TestRestTemplate http;

    private String origin() {
        return "http://127.0.0.1:" + port;
    }

    @Test
    void health() {
        var result = http.getForEntity(origin() + "/api/v1/health", Map.class);
        assertEquals(200, result.getStatusCode().value());
        assertEquals(Map.of("status", "UP"), result.getBody());
    }

    @Test
    void rejectsUnknownFixture() {
        var result = http.getForEntity(origin() + "/demo/fixtures/expected.json", Map.class);
        assertEquals(400, result.getStatusCode().value());
        assertEquals("INVALID_REQUEST", result.getBody().get("code"));
    }

    @Test
    void rendersBaseline() {
        String url = origin() + "/demo/fixtures/baseline";
        try (Playwright playwright = Playwright.create();
             Browser browser = playwright.chromium().launch();
             BrowserContext context = browser.newContext(new Browser.NewContextOptions()
                     .setAcceptDownloads(false).setJavaScriptEnabled(false)
                     .setServiceWorkers(ServiceWorkerPolicy.BLOCK))) {
            context.setDefaultTimeout(5000);
            Page page = context.newPage();
            context.route("**/*", route -> {
                Request request = route.request();
                if (url.equals(request.url()) && request.method().equals("GET")
                        && request.isNavigationRequest() && request.redirectedFrom() == null
                        && request.frame().equals(page.mainFrame())) {
                    route.resume();
                } else {
                    route.abort();
                }
            });
            Response response = page.navigate(url);
            assertEquals(200, response.status());
            assertEquals(url, page.url());
            assertEquals("text/html;charset=utf-8", response.headers().get("content-type").toLowerCase());
            assertEquals("RunGate 가상 어드민", page.title());
            assertTrue(page.getByText("가상 상품 관리자").isVisible());
            assertEquals(1, context.pages().size());
        }
    }
}
