package com.example.rungate;

import com.microsoft.playwright.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import java.nio.file.Files;
import java.nio.file.Path;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
    "spring.datasource.url=jdbc:h2:mem:dashboard",
    "spring.web.resources.static-locations=file:../frontend/dist/"
})
@Import(InspectionApiTest.Wiring.class)
class DashboardTest {
    @LocalServerPort int port;
    @Autowired InspectionApiTest.Probe probe;
    @Autowired JdbcTemplate db;

    @Test void dashboard() {
        Assumptions.assumeTrue(Files.exists(Path.of("../frontend/dist/index.html")), "Build frontend first");
        try (Playwright pw = Playwright.create(); Browser browser = pw.chromium().launch()) {
            Page p = browser.newPage();
            String origin = "http://127.0.0.1:" + port;
            p.route("**/*", route -> {
                String url = route.request().url();
                if (url.startsWith(origin + "/")) route.resume();
                else route.abort();
            });
            p.setDefaultTimeout(10000);
            p.navigate(origin + "/index.html");
            p.getByText("검사 이력이 없습니다.").waitFor();
            p.getByText("모의 실행 이력이 없습니다.").waitFor();
            Locator fixture = p.locator("select").first();
            Locator operation = p.locator("select").last();
            Locator inspect = p.locator("section").first().locator("button").first();
            Locator simulate = p.locator("section").first().locator("button").last();
            Locator report = p.locator("section").first();
            fixture.selectOption("price_missing");
            inspect.click();
            assertTrue(simulate.isDisabled() && inspect.isDisabled() && fixture.isDisabled());
            assertEquals("검사 중",p.locator("[role=status]").innerText());
            p.locator("table").waitFor();
            assertTrue(report.innerText().contains("MISSING"));
            assertEquals("BLOCK",report.locator("article strong").first().innerText());
            assertEquals("PASS",report.locator("article strong").last().innerText());
            operation.selectOption("PRICE_UPDATE");
            simulate.click();
            report.getByText("BLOCKED").waitFor();
            assertTrue(report.innerText().contains("Mock 0회"));
            operation.selectOption("STOCK_UPDATE");
            simulate.click();
            report.getByText("SIMULATED").waitFor();
            assertTrue(report.innerText().contains("Mock 1회"));
            p.locator("table").waitFor();
            fixture.selectOption("login_required");
            assertEquals(0,p.locator("table").count());
            assertFalse(report.innerText().contains("SIMULATED"));
            inspect.click();
            p.getByText("인증이 필요한 화면",new Page.GetByTextOptions().setExact(false)).waitFor();
            assertTrue(report.innerText().contains("AUTH_REQUIRED"));
            p.reload();
            p.getByText("전체 검사",new Page.GetByTextOptions().setExact(false)).first().waitFor();
            Locator history = p.locator("section").last();
            assertTrue(history.innerText().contains("4건"));
            assertTrue(history.innerText().contains("Mock 호출 1회"));
            assertEquals(6,history.locator("button").count());
            assertEquals(1,db.queryForObject("select count(*) from mock_invocation",Integer.class));
            history.locator("button").last().click();
            report.getByText("BLOCKED").waitFor();
            p.locator("table").waitFor();
            assertEquals("RunGate",p.title());
            assertEquals(0,p.locator("input, textarea, form, [contenteditable], a").count());
            assertEquals(2,p.locator("iframe[inert][sandbox='']").count());
            p.locator("summary").click();
            p.frameLocator("iframe").first().locator("#page-context").waitFor();
            p.frameLocator("iframe").last().locator("#page-context").waitFor();
            probe.fail = true;
            simulate.click();
            p.locator("[role=alert]").waitFor();
            assertTrue(report.innerText().contains("CAPTURE_ERROR"));
            assertTrue(report.innerText().contains("N/A"));
            assertTrue(report.innerText().contains("Mock 0회"));
            assertEquals(3,report.locator("article strong.ERROR").count());
            probe.fail = false;
            db.execute("alter table inspection add constraint dashboard_fail check (id < 6)");
            inspect.click();
            p.getByText("INTERNAL_ERROR", new Page.GetByTextOptions().setExact(false)).first().waitFor();
            assertEquals(0,report.locator("table").count());
            assertEquals(5,db.queryForObject("select count(*) from inspection",Integer.class));
        }
    }
}

