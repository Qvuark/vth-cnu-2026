package ua.cdu.edu.fotius.fspm.valorant.analytics.infrastructure.rest;

import io.micronaut.http.HttpResponse;
import io.micronaut.http.HttpStatus;
import io.micronaut.http.annotation.Controller;
import io.micronaut.http.annotation.Get;
import io.micronaut.scheduling.TaskExecutors;
import io.micronaut.scheduling.annotation.ExecuteOn;
import io.micronaut.serde.annotation.Serdeable;
import jakarta.inject.Inject;
import org.jdbi.v3.core.Jdbi;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Readiness check: the service is useful only while its database answers.
 * The failure reason goes to the log, never to the public response.
 */
@Controller("/api/v1/health")
public class HealthController {

    private static final Logger log = LoggerFactory.getLogger(HealthController.class);
    private static final String SERVICE = "match-analytics-service";

    private final Jdbi jdbi;

    @Inject
    public HealthController(Jdbi jdbi) {
        this.jdbi = jdbi;
    }

    @Serdeable public record HealthResponse(String status, String service, String database) {}

    @ExecuteOn(TaskExecutors.BLOCKING)
    @Get
    public HttpResponse<HealthResponse> health() {
        try {
            jdbi.useHandle(handle -> handle.execute("SELECT 1"));
            return HttpResponse.ok(new HealthResponse("UP", SERVICE, "UP"));
        } catch (RuntimeException e) {
            log.warn("GET /health - database is unavailable: {}", e.getMessage());
            return HttpResponse.<HealthResponse>status(HttpStatus.SERVICE_UNAVAILABLE)
                .body(new HealthResponse("DOWN", SERVICE, "DOWN"));
        }
    }
}
