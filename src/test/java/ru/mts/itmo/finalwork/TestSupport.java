package ru.mts.itmo.finalwork;

import com.microsoft.playwright.*;
import java.net.URI;
import java.net.http.*;
import java.nio.file.Path;
import java.time.Duration;
import java.util.UUID;

/** Для каждого теста создаёт отдельный сервер и отдельную базу. */
public final class TestSupport implements AutoCloseable {
    public final App app;
    private final HttpClient client = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(3))
            .build();
    private Playwright playwright;
    private Browser browser;

    public TestSupport() throws Exception {
        app = new App(0, "jdbc:h2:mem:test_" + UUID.randomUUID());
    }

    public HttpResponse<String> request(String method, String path, String user, String json) throws Exception {
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create(app.baseUrl() + path))
                .timeout(Duration.ofSeconds(5))
                .header("Content-Type", "application/json");

        if (user != null) request.header("Authorization", "Bearer student-" + user);

        HttpRequest.BodyPublisher body = json == null
                ? HttpRequest.BodyPublishers.noBody()
                : HttpRequest.BodyPublishers.ofString(json);

        return client.send(
                request.method(method, body).build(),
                HttpResponse.BodyHandlers.ofString()
        );
    }

    public Page page() {
        playwright = Playwright.create();
        BrowserType.LaunchOptions options = new BrowserType.LaunchOptions().setHeadless(true);

        String executable = System.getenv("WORKSHOP_BROWSER");
        if (executable != null && !executable.isBlank()) {
            options.setExecutablePath(Path.of(executable));
        }

        browser = playwright.chromium().launch(options);
        Page page = browser.newPage();
        page.setDefaultTimeout(5000);
        page.navigate(app.baseUrl());
        return page;
    }

    @Override
    public void close() throws Exception {
        try {
            if (browser != null) browser.close();
        } finally {
            try {
                if (playwright != null) playwright.close();
            } finally {
                client.close();
                app.close();
            }
        }
    }
}
