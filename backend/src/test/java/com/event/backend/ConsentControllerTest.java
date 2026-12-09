package com.event.backend;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Needs a running Postgres (see docker-compose.yml) and ADMIN_TOKEN / SPRING_MAIL_* env vars,
 * like the rest of the app. Not run in CI (the Docker build uses -DskipTests).
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ConsentControllerTest {

    @Value("${local.server.port}")
    private int port;

    @Value("${app.admin.token}")
    private String adminToken;

    @Autowired
    private ConsentRecordRepository repository;

    @Autowired
    private ConsentRetentionJob retentionJob;

    private final HttpClient http = HttpClient.newHttpClient();

    private HttpResponse<String> post(String json) throws Exception {
        return http.send(HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/consent"))
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(json))
                        .build(),
                HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> get(String consentId, String token) throws Exception {
        HttpRequest.Builder b = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/consent/" + consentId));
        if (token != null) b.header("x-admin-token", token);
        return http.send(b.GET().build(), HttpResponse.BodyHandlers.ofString());
    }

    private static String body(String consentId, String categories, String services) {
        return """
                {"consentId":"%s","consentTimestamp":"2026-12-09T10:35:15.600Z",
                 "lastConsentTimestamp":"2026-12-09T10:35:15.600Z","revision":1,
                 "policyVersion":"2026-12-09","acceptType":"custom",
                 "categories":%s,"services":%s,"language":"ro"}
                """.formatted(consentId, categories, services);
    }

    @Test
    void publicPostIsStoredAndHistoryIsAdminOnly() throws Exception {
        String id = UUID.randomUUID().toString();

        assertEquals(204, post(body(id, "[\"necessary\",\"analytics\"]", "[]")).statusCode());
        assertEquals(204, post(body(id, "[\"necessary\"]", "[]")).statusCode()); // withdrawal = new row

        var rows = repository.findByConsentIdOrderByReceivedAtAsc(id);
        assertEquals(2, rows.size());
        assertEquals("necessary,analytics", rows.get(0).getCategories());
        assertEquals("necessary", rows.get(1).getCategories());
        assertEquals("2026-12-09", rows.get(0).getPolicyVersion());

        assertEquals(401, get(id, null).statusCode());
        HttpResponse<String> withToken = get(id, adminToken);
        assertEquals(200, withToken.statusCode());
        assertTrue(withToken.body().contains("\"categories\":\"necessary,analytics\""));
    }

    @Test
    void rejectsUnknownCategoriesServicesAndMalformedIds() throws Exception {
        String id = UUID.randomUUID().toString();
        assertEquals(400, post(body(id, "[\"necessary\",\"tracking\"]", "[]")).statusCode());
        assertEquals(400, post(body(id, "[\"necessary\"]", "[\"facebook_pixel\"]")).statusCode());
        assertEquals(400, post(body("not-a-uuid", "[\"necessary\"]", "[]")).statusCode());
        assertEquals(400, post("{\"consentId\":\"" + id + "\"}").statusCode());
        assertTrue(repository.findByConsentIdOrderByReceivedAtAsc(id).isEmpty());
    }

    @Test
    void retentionJobDeletesOnlyExpiredRecords() {
        ConsentRecord old = new ConsentRecord();
        old.setConsentId(UUID.randomUUID().toString());
        old.setReceivedAt(Instant.now().minus(1096, ChronoUnit.DAYS));
        old.setRevision(1);
        old.setCategories("necessary");
        ConsentRecord fresh = new ConsentRecord();
        fresh.setConsentId(UUID.randomUUID().toString());
        fresh.setReceivedAt(Instant.now().minus(10, ChronoUnit.DAYS));
        fresh.setRevision(1);
        fresh.setCategories("necessary");
        repository.save(old);
        repository.save(fresh);

        retentionJob.deleteExpired();

        assertTrue(repository.findByConsentIdOrderByReceivedAtAsc(old.getConsentId()).isEmpty());
        assertEquals(1, repository.findByConsentIdOrderByReceivedAtAsc(fresh.getConsentId()).size());
    }
}
