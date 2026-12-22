package ua.cdu.edu.fotius.fspm.valorant.rank.infrastructure.rest;

import io.micronaut.http.annotation.Controller;
import io.micronaut.http.annotation.Get;
import io.micronaut.serde.annotation.Serdeable;

/** Liveness check: the service is stateless, so answering at all means it is healthy. */
@Controller("/api/v1/health")
public class HealthController {

    @Serdeable public record HealthResponse(String status, String service) {}

    @Get
    public HealthResponse health() {
        return new HealthResponse("UP", "rank-calculator-service");
    }
}
