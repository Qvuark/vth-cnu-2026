package ua.cdu.edu.fotius.fspm.valorant.analytics.application;

import io.micronaut.http.client.exceptions.HttpClientResponseException;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import ua.cdu.edu.fotius.fspm.valorant.analytics.domain.model.Match;
import ua.cdu.edu.fotius.fspm.valorant.analytics.domain.model.MatchHistoryEntry;
import ua.cdu.edu.fotius.fspm.valorant.analytics.domain.model.MatchId;
import ua.cdu.edu.fotius.fspm.valorant.analytics.domain.model.MatchResult;
import ua.cdu.edu.fotius.fspm.valorant.analytics.domain.model.PlayerId;
import ua.cdu.edu.fotius.fspm.valorant.analytics.domain.model.PlayerPerformance;
import ua.cdu.edu.fotius.fspm.valorant.analytics.domain.model.RatingChange;
import ua.cdu.edu.fotius.fspm.valorant.analytics.domain.model.RosterId;
import ua.cdu.edu.fotius.fspm.valorant.analytics.domain.repository.MatchRepository;
import ua.cdu.edu.fotius.fspm.valorant.analytics.infrastructure.client.RankCalculatorClient;
import ua.cdu.edu.fotius.fspm.valorant.analytics.infrastructure.client.RosterServiceClient;

import java.util.List;

import static ua.cdu.edu.fotius.fspm.valorant.analytics.application.MatchSubmissionException.*;

@Singleton
public class MatchApplicationService {

    private static final Logger log = LoggerFactory.getLogger(MatchApplicationService.class);

    private final MatchRepository matchRepository;
    private final RankCalculatorClient rankClient;
    private final RosterServiceClient rosterClient;

    @Inject
    public MatchApplicationService(MatchRepository matchRepository,
                                   RankCalculatorClient rankClient,
                                   RosterServiceClient rosterClient) {
        this.matchRepository = matchRepository;
        this.rankClient = rankClient;
        this.rosterClient = rosterClient;
    }

    /**
     * Use case "MatchSubmitted": verify the roster, calculate the rating change,
     * archive the roster and record the match. {@code authorization} is forwarded
     * as-is to roster-service, which owns the roster.
     */
    public Match submitMatch(SubmitMatchCommand command, String authorization) {
        RosterId rosterId = new RosterId(command.rosterId());
        PlayerId playerId = new PlayerId(command.playerId());
        MatchResult result = MatchResult.of(command.isWin());
        PlayerPerformance performance = new PlayerPerformance(
            command.kills(), command.deaths(), command.assists(), command.combatScore(), command.isAfk());
        Match.ensureValidMapName(command.mapName());
        Match.ensureValidRoundMargin(command.roundMargin());

        ensureRosterAcceptsSubmission(rosterId, authorization);

        RatingChange ratingChange = calculateRating(result, command.roundMargin(), performance);
        Match match = Match.record(MatchId.generate(), rosterId, playerId, command.mapName(),
            result, command.roundMargin(), performance, ratingChange);

        // Archive FIRST: if it fails, nothing is persisted.
        archiveRoster(rosterId, authorization);
        persistOrCompensate(match, authorization);

        log.info("Match recorded: matchId={}, rosterId={}", match.getId().value(), rosterId.value());
        return match;
    }

    public List<MatchHistoryEntry> getHistory(PlayerId playerId) {
        return matchRepository.findHistoryByPlayer(playerId);
    }

    private void ensureRosterAcceptsSubmission(RosterId rosterId, String authorization) {
        String status;
        try {
            status = rosterClient.getRoster(rosterId.value(), authorization).status();
        } catch (HttpClientResponseException e) {
            if (e.getStatus().getCode() == 404) {
                throw new MatchSubmissionException(ROSTER_NOT_FOUND, "Roster not found for roster " + rosterId.value());
            }
            throw rosterUnavailable(rosterId, e);
        } catch (RuntimeException e) {
            throw rosterUnavailable(rosterId, e);
        }
        Match.ensureRosterAcceptsSubmission(rosterId, status);
    }

    private RatingChange calculateRating(MatchResult result, int roundMargin, PlayerPerformance stats) {
        var response = rankClient.calculateRating(new RankCalculatorClient.RankCalculationRequest(
            result.isWin(), roundMargin, stats.kills(), stats.deaths(), stats.assists(),
            stats.combatScore(), stats.isAfk()));
        log.info("Rank calculated: deltaRR={}, tierStatus={}", response.deltaRR(), response.tierStatus());
        return new RatingChange(response.deltaRR(), response.tierStatus());
    }

    private void archiveRoster(RosterId rosterId, String authorization) {
        try {
            rosterClient.archiveRoster(rosterId.value(), authorization);
            log.info("Roster {} archived", rosterId.value());
        } catch (HttpClientResponseException e) {
            if (e.getStatus().getCode() == 409) {
                log.warn("Roster {} already archived (409)", rosterId.value());
                throw new MatchSubmissionException(MATCH_ALREADY_SUBMITTED,
                    "Match already submitted for roster " + rosterId.value());
            }
            throw archiveFailed(rosterId, e);
        } catch (RuntimeException e) {
            throw archiveFailed(rosterId, e);
        }
    }

    private void persistOrCompensate(Match match, String authorization) {
        try {
            matchRepository.save(match);
        } catch (RuntimeException e) {
            // Compensation: the roster was archived in another service, roll it back so the user can retry.
            try {
                rosterClient.unarchiveRoster(match.getRosterId().value(), authorization);
                log.info("Compensated: roster {} unarchived", match.getRosterId().value());
            } catch (RuntimeException compensationError) {
                log.warn("Compensation failed for roster {}: {}", match.getRosterId().value(), compensationError.getMessage());
            }
            throw new MatchSubmissionException(MATCH_PERSISTENCE_FAILED, "Failed to persist match: " + e.getMessage());
        }
    }

    private static MatchSubmissionException rosterUnavailable(RosterId rosterId, RuntimeException cause) {
        return new MatchSubmissionException(ROSTER_UNAVAILABLE,
            "Could not verify roster status for roster " + rosterId.value() + ": " + cause.getMessage());
    }

    private static MatchSubmissionException archiveFailed(RosterId rosterId, RuntimeException cause) {
        log.warn("Failed to archive roster {}: {}", rosterId.value(), cause.getMessage());
        return new MatchSubmissionException(ROSTER_ARCHIVE_FAILED,
            "Failed to archive roster " + rosterId.value() + ": " + cause.getMessage());
    }
}
