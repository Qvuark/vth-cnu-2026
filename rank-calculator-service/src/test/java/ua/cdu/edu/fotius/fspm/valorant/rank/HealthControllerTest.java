package ua.cdu.edu.fotius.fspm.valorant.rank;

import io.micronaut.http.HttpStatus;
import io.micronaut.http.client.HttpClient;
import io.micronaut.http.client.annotation.Client;
import io.micronaut.test.extensions.junit5.annotation.MicronautTest;
import jakarta.inject.Inject;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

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
        assertEquals("{\"status\":\"UP\",\"service\":\"rank-calculator-service\"}", response.body());
    }
}
