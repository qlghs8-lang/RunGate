package com.example.rungate;

import com.microsoft.playwright.*;
import com.microsoft.playwright.options.*;
import java.util.*;
import org.springframework.boot.web.servlet.context.ServletWebServerApplicationContext;
import org.springframework.stereotype.Component;
import static com.example.rungate.ContractRegistry.*;
import static com.example.rungate.Evaluator.*;

@Component
record BrowserObserver(FixtureRegistry fixtures, ContractRegistry registry,
                       ServletWebServerApplicationContext server) implements Preflight.Observer {
    private static final int TIMEOUT = 5000;

    public Map<String, Observation> capture(String id) {
        fixtures.require(id);
        String url = "http://127.0.0.1:" + server.getWebServer().getPort() + "/demo/fixtures/" + id;
        try (Playwright playwright = Playwright.create();
             Browser browser = playwright.chromium().launch(new BrowserType.LaunchOptions().setTimeout(TIMEOUT));
             BrowserContext context = browser.newContext(new Browser.NewContextOptions()
                     .setAcceptDownloads(false).setJavaScriptEnabled(false)
                     .setServiceWorkers(ServiceWorkerPolicy.BLOCK))) {
            context.setDefaultTimeout(TIMEOUT);
            Page page = context.newPage();
            Guard guard = new Guard(url, page.mainFrame());
            context.route("**/*", guard::handle);
            context.onPage(extra -> { guard.denied = true; extra.close(); });
            page.onDownload(download -> { guard.denied = true; download.cancel(); });
            Response response = page.navigate(url);
            if (response == null || response.status() != 200 || !url.equals(response.url())
                    || !url.equals(page.url()) || response.request().redirectedFrom() != null
                    || !"text/html;charset=UTF-8".equalsIgnoreCase(response.headers().get("content-type"))) {
                throw new IllegalStateException("CAPTURE_ERROR");
            }
            var data = new LinkedHashMap<String, Observation>();
            var contract = registry.contract;
            for (Rule r : contract.common()) data.put(r.id(), read(page, r));
            if (commonPass(contract, data)) {
                for (Operation op : contract.operations()) {
                    for (Rule r : op.rules()) data.put(r.id(), read(page, r));
                }
            }
            if (guard.denied || context.pages().size() != 1 || !url.equals(page.url())) {
                throw new IllegalStateException("CAPTURE_ERROR");
            }
            return Map.copyOf(data);
        }
    }

    static final class Guard {
        private final String url;
        private final Frame main;
        private boolean used;
        private boolean denied;

        Guard(String url, Frame main) {
            this.url = url;
            this.main = main;
        }

        void handle(Route route) {
            Request request = route.request();
            if (!used && url.equals(request.url()) && "GET".equals(request.method())
                    && request.isNavigationRequest() && request.redirectedFrom() == null
                    && main.equals(request.frame())) {
                used = true;
                // Never let the browser follow a redirect outside the intercepted request.
                APIResponse response = route.fetch(new Route.FetchOptions().setMaxRedirects(0).setTimeout(TIMEOUT));
                if (response.status() == 200 && url.equals(response.url())) {
                    route.fulfill(new Route.FulfillOptions().setResponse(response));
                    return;
                }
            }
            denied = true;
            route.abort();
        }
    }

    private static Observation read(Page page, Rule r) {
        Locator locator = switch (r.kind()) {
            case CONTEXT -> page.locator("#page-context");
            case AUTH -> page.locator("#auth-state");
            case FIELD -> page.getByLabel(r.label(), new Page.GetByLabelOptions().setExact(true));
            case BUTTON -> page.getByRole(AriaRole.BUTTON,
                    new Page.GetByRoleOptions().setName(r.label()).setExact(true));
        };
        int count = locator.count();
        if (count != 1) return Observation.countOnly(count);
        String tag = (String) locator.evaluate("e => e.localName");
        boolean field = r.kind() == Kind.FIELD;
        boolean control = field || r.kind() == Kind.BUTTON;
        Boolean match = control ? null : r.expectedValue().equals(locator.getAttribute(r.attribute()));
        return new Observation(count, locator.isVisible(), control ? locator.isEnabled() : null,
                field ? (tag.equals("input") || tag.equals("textarea") || tag.equals("select"))
                        && locator.isEditable() : null, tag,
                control ? (String) locator.evaluate("e => e.type ?? null") : null,
                field ? r.expectedName().equals(locator.getAttribute("name")) : null,
                r.kind() == Kind.CONTEXT ? match : null, r.kind() == Kind.AUTH ? match : null);
    }
}
