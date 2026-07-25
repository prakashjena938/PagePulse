package com.digitalheroes.pagepulse.service;

import com.digitalheroes.pagepulse.dto.AuditReport;
import com.digitalheroes.pagepulse.exception.InvalidUrlException;
import com.digitalheroes.pagepulse.exception.PageFetchException;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Design decision: rather than pulling in a mocking library (WireMock, MockWebServer)
 * as an extra dependency, we spin up the JDK's built-in com.sun.net.httpserver on a
 * random local port. It's a few more lines but keeps the test module dependency-free
 * and makes exactly what's being served completely explicit in the test itself.
 */
class AuditServiceTest {

    private HttpServer server;
    private AuditService auditService;
    private int port;

    @BeforeEach
    void setUp() throws IOException {
        server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        port = server.getAddress().getPort();
        auditService = new AuditService();
    }

    @AfterEach
    void tearDown() {
        if (server != null) {
            server.stop(0);
        }
    }

    @Test
    void auditReturnsCorrectReportForValidHtmlPage() throws IOException {
        String html = """
                <html>
                  <head>
                    <title>Test Page</title>
                    <meta name="description" content="A page for testing.">
                  </head>
                  <body>
                    <h1>Main heading</h1>
                    <p>Some sample body text with a few words in it.</p>
                    <img src="a.png" alt="described image">
                    <img src="b.png">
                  </body>
                </html>
                """;

        server.createContext("/page", exchange -> {
            byte[] bytes = html.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "text/html; charset=UTF-8");
            exchange.sendResponseHeaders(200, bytes.length);
            exchange.getResponseBody().write(bytes);
            exchange.close();
        });
        server.start();

        AuditReport report = auditService.audit("http://localhost:" + port + "/page");

        assertEquals(200, report.httpStatus());
        assertEquals("Test Page", report.pageTitle());
        assertEquals("A page for testing.", report.metaDescription());
        assertEquals(1, report.h1Count());
        assertEquals(2, report.totalImages());
        assertEquals(1, report.imagesMissingAlt());
        assertTrue(report.approximateWordCount() > 0);
        assertTrue(report.responseTimeMs() >= 0);
    }

    @Test
    void auditThrowsInvalidUrlExceptionForMalformedInput() {
        assertThrows(InvalidUrlException.class, () -> auditService.audit("not a url at all :: ///"));
    }

    @Test
    void auditThrowsInvalidUrlExceptionForBlankInput() {
        assertThrows(InvalidUrlException.class, () -> auditService.audit("   "));
    }

    @Test
    void auditThrowsPageFetchExceptionWhenHostIsUnreachable() {
        // Port with nothing listening on localhost - connection refused.
        assertThrows(PageFetchException.class, () -> auditService.audit("http://localhost:1"));
    }
}
