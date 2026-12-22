package ua.cdu.edu.fotius.fspm.valorant.analytics.infrastructure.rest;

import java.util.List;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import io.micronaut.http.HttpRequest;
import io.micronaut.http.HttpResponse;
import io.micronaut.http.HttpStatus;
import io.micronaut.http.annotation.Body;
import io.micronaut.http.annotation.Controller;
import io.micronaut.http.annotation.Error;
import io.micronaut.http.annotation.Get;
import io.micronaut.http.annotation.Header;
import io.micronaut.http.annotation.Post;
import io.micronaut.http.exceptions.HttpStatusException;
import io.micronaut.http.server.exceptions.response.ErrorContext;
import io.micronaut.http.server.exceptions.response.ErrorResponseProcessor;
import io.micronaut.scheduling.TaskExecutors;
import io.micronaut.scheduling.annotation.ExecuteOn;
import io.micronaut.serde.annotation.Serdeable;
import jakarta.inject.Inject;
import ua.cdu.edu.fotius.fspm.valorant.analytics.application.MatchApplicationService;
import ua.cdu.edu.fotius.fspm.valorant.analytics.application.MatchSubmissionException;
import ua.cdu.edu.fotius.fspm.valorant.analytics.application.SubmitMatchCommand;
import ua.cdu.edu.fotius.fspm.valorant.analytics.domain.exception.DomainException;
import ua.cdu.edu.fotius.fspm.valorant.analytics.domain.model.Match;
import ua.cdu.edu.fotius.fspm.valorant.analytics.domain.model.PlayerId;

/**
 * Web adapter: HTTP parsing, authentication check, DTO mapping and error translation.
 * All business orchestration lives in {@link MatchApplicationService}.
 */
@Controller("/api/v1/matches")
public class MatchController {

    private static final Logger log = LoggerFactory.getLogger(MatchController.class);

    private final MatchApplicationService matchService;
    private final ErrorResponseProcessor<?> errorResponseProcessor;

    @Inject
    public MatchController(MatchApplicationService matchService, ErrorResponseProcessor<?> errorResponseProcessor) {
        this.matchService = matchService;
        this.errorResponseProcessor = errorResponseProcessor;
    }

    @Serdeable public record MatchSubmissionRequest(String rosterId, String playerId, String mapName, boolean isWin, int roundMargin, int kills, int deaths, int assists, int combatScore, boolean isAfk) {}
    @Serdeable public record MatchSubmissionResponse(String matchId, int deltaRR, String tierStatus) {}
    @Serdeable public record MatchHistoryItemDto(String matchId, String mapName, String result, int deltaRR, String tierStatus) {}

    @ExecuteOn(TaskExecutors.BLOCKING)
    @Post("/submit")
    public MatchSubmissionResponse submitMatch(@Body MatchSubmissionRequest request,
                                               @Header("Authorization") Optional<String> authHeader) {
        log.info("POST /matches/submit - rosterId={}, playerId={}, map={}, isWin={}",
            request.rosterId(), request.playerId(), request.mapName(), request.isWin());

        String authorization = authHeader
            .filter(h -> !h.isBlank() && h.startsWith("Bearer "))
            .orElseThrow(() -> {
                log.warn("POST /matches/submit - missing or invalid Authorization header, rejecting");
                return new HttpStatusException(HttpStatus.UNAUTHORIZED, "Missing or invalid Bearer token");
            });

        Match match = matchService.submitMatch(toCommand(request), authorization);
        return new MatchSubmissionResponse(
            match.getId().value(),
            match.getRatingChange().deltaRR(),
            match.getRatingChange().tierStatus()
        );
    }

    @ExecuteOn(TaskExecutors.BLOCKING)
    @Get("/history/{playerId}")
    public HttpResponse<List<MatchHistoryItemDto>> getMatchHistory(String playerId) {
        log.info("GET /matches/history/{}", playerId);
        List<MatchHistoryItemDto> history = matchService.getHistory(new PlayerId(playerId)).stream()
            .map(e -> new MatchHistoryItemDto(
                e.matchId().value(), e.mapName(), e.result().name(), e.deltaRR(), e.tierStatus()))
            .toList();
        log.info("GET /matches/history/{} - {} matches found", playerId, history.size());
        return HttpResponse.ok(history);
    }

    @Error(exception = DomainException.class)
    public HttpResponse<?> handleDomainError(HttpRequest<?> request, DomainException ex) {
        return errorResponse(request, ex.getCode(), ex.getMessage());
    }

    @Error(exception = MatchSubmissionException.class)
    public HttpResponse<?> handleSubmissionError(HttpRequest<?> request, MatchSubmissionException ex) {
        return errorResponse(request, ex.getCode(), ex.getMessage());
    }

    private HttpResponse<?> errorResponse(HttpRequest<?> request, String code, String message) {
        HttpStatus status = switch (code) {
            case "MATCH_ALREADY_SUBMITTED" -> HttpStatus.CONFLICT;
            case "MATCH_PERSISTENCE_FAILED" -> HttpStatus.INTERNAL_SERVER_ERROR;
            default -> HttpStatus.BAD_REQUEST;
        };
        log.warn("{} {} - {} ({}): {}", request.getMethod(), request.getPath(), status.getCode(), code, message);
        // Same JSON error body as HttpStatusException produced before the refactoring (public contract unchanged).
        return errorResponseProcessor.processResponse(
            ErrorContext.builder(request).errorMessage(message).build(),
            HttpResponse.status(status)
        );
    }

    private static SubmitMatchCommand toCommand(MatchSubmissionRequest r) {
        return new SubmitMatchCommand(r.rosterId(), r.playerId(), r.mapName(), r.isWin(), r.roundMargin(),
            r.kills(), r.deaths(), r.assists(), r.combatScore(), r.isAfk());
    }
}
