package ua.cdu.edu.fotius.fspm.valorant.analytics.domain.model;

import ua.cdu.edu.fotius.fspm.valorant.analytics.domain.exception.DomainException;

import java.util.Objects;

/**
 * Aggregate Root of the Match History context: one recorded game of a roster
 * together with the submitting player's performance and rating change.
 */
public class Match {

    public static final int MIN_ROUND_MARGIN = 1;
    public static final int MAX_ROUND_MARGIN = 13;

    private static final String ROSTER_LOCKED = "LOCKED";
    private static final String ROSTER_ARCHIVED = "ARCHIVED";

    private final MatchId id;
    private final RosterId rosterId;
    private final PlayerId playerId;
    private final String mapName;
    private final MatchResult result;
    private final int roundMargin;
    private final PlayerPerformance performance;
    private final RatingChange ratingChange;

    private Match(MatchId id, RosterId rosterId, PlayerId playerId, String mapName, MatchResult result,
                  int roundMargin, PlayerPerformance performance, RatingChange ratingChange) {
        this.id = Objects.requireNonNull(id, "MatchId cannot be null");
        this.rosterId = Objects.requireNonNull(rosterId, "RosterId cannot be null");
        this.playerId = Objects.requireNonNull(playerId, "PlayerId cannot be null");
        this.mapName = mapName;
        this.result = Objects.requireNonNull(result, "MatchResult cannot be null");
        this.roundMargin = roundMargin;
        this.performance = Objects.requireNonNull(performance, "PlayerPerformance cannot be null");
        this.ratingChange = Objects.requireNonNull(ratingChange, "RatingChange cannot be null");
    }

    public static Match record(MatchId id, RosterId rosterId, PlayerId playerId, String mapName, MatchResult result,
                               int roundMargin, PlayerPerformance performance, RatingChange ratingChange) {
        ensureValidMapName(mapName);
        ensureValidRoundMargin(roundMargin);
        return new Match(id, rosterId, playerId, mapName.trim(), result, roundMargin, performance, ratingChange);
    }

    /**
     * Invariant across contexts: a match can be submitted only for a LOCKED roster,
     * and only once (an ARCHIVED roster already has its match recorded).
     */
    public static void ensureRosterAcceptsSubmission(RosterId rosterId, String rosterStatus) {
        if (ROSTER_ARCHIVED.equals(rosterStatus)) {
            throw new DomainException("MATCH_ALREADY_SUBMITTED",
                "Match already submitted for roster " + rosterId.value());
        }
        if (!ROSTER_LOCKED.equals(rosterStatus)) {
            throw new DomainException("ROSTER_NOT_LOCKED",
                "Roster must be LOCKED before match submission (current status: " + rosterStatus + ")");
        }
    }

    public static void ensureValidMapName(String mapName) {
        if (mapName == null || mapName.isBlank()) {
            throw new DomainException("INVALID_MAP_NAME", "Map name is required");
        }
    }

    public static void ensureValidRoundMargin(int roundMargin) {
        if (roundMargin < MIN_ROUND_MARGIN || roundMargin > MAX_ROUND_MARGIN) {
            throw new DomainException("INVALID_ROUND_MARGIN",
                "Round margin must be between " + MIN_ROUND_MARGIN + " and " + MAX_ROUND_MARGIN);
        }
    }

    public MatchId getId() { return id; }
    public RosterId getRosterId() { return rosterId; }
    public PlayerId getPlayerId() { return playerId; }
    public String getMapName() { return mapName; }
    public MatchResult getResult() { return result; }
    public int getRoundMargin() { return roundMargin; }
    public PlayerPerformance getPerformance() { return performance; }
    public RatingChange getRatingChange() { return ratingChange; }
}
