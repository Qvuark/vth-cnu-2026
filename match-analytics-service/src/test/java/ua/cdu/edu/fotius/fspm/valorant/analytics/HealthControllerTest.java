package ua.cdu.edu.fotius.fspm.valorant.analytics;

import io.micronaut.http.HttpStatus;
import io.micronaut.http.client.HttpClient;
import io.micronaut.http.client.annotation.Client;
import io.micronaut.test.extensions.junit5.annotation.MicronautTest;
import jakarta.inject.Inject;
import org.jdbi.v3.core.Jdbi;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import ua.cdu.edu.fotius.fspm.valorant.analytics.infrastructure.rest.HealthController;

import static org.junit.jupiter.api.Assertions.assertEquals;

@MicronautTest
class HealthControllerTest {

    @Inject
    @Client("/")
    HttpClient client;

    @Test
    @DisplayName("WHEN health is requested without a token THEN 200 OK and status UP")
    void healthIsPublicAndUp() {
        var response = client.toBlocking().exchange("/api/v1/health", String.class);

        assertEquals(HttpStatus.OK, response.getStatus());
        assertEquals("{\"status\":\"UP\",\"service\":\"match-analytics-service\",\"database\":\"UP\"}", response.body());
    }

    @Test
    @DisplayName("WHEN the database is unreachable THEN 503 and status DOWN")
    void healthIsDownWithoutDatabase() {
        // Nothing listens on port 1, so the connection is refused immediately
        var controller = new HealthController(Jdbi.create("jdbc:postgresql://localhost:1/none"));

        var response = controller.health();

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, response.getStatus());
        assertEquals(new HealthController.HealthResponse("DOWN", "match-analytics-service", "DOWN"), response.body());
    }
}
