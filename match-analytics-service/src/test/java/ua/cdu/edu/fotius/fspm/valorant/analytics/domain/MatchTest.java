package ua.cdu.edu.fotius.fspm.valorant.analytics.domain;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import ua.cdu.edu.fotius.fspm.valorant.analytics.domain.exception.DomainException;
import ua.cdu.edu.fotius.fspm.valorant.analytics.domain.model.*;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Pure domain tests: no Micronaut context, no database, no HTTP.
 */
class MatchTest {

    private static final RosterId ROSTER = new RosterId("r-101");
    private static final PlayerPerformance STATS = new PlayerPerformance(22, 12, 5, 310, false);
    private static final RatingChange RATING = new RatingChange(20, "MAINTAINED");

    private static Match recordWithMargin(int margin) {
        return Match.record(MatchId.generate(), ROSTER, new PlayerId("p-001"), "Ascent",
            MatchResult.WIN, margin, STATS, RATING);
    }

    @Test
    @DisplayName("GIVEN valid data WHEN match recorded THEN aggregate keeps values")
    void recordsValidMatch() {
        Match match = recordWithMargin(5);
        assertEquals("r-101", match.getRosterId().value());
        assertEquals(MatchResult.WIN, match.getResult());
        assertEquals(20, match.getRatingChange().deltaRR());
    }

    @Test
    @DisplayName("GIVEN round margin outside 1..13 WHEN match recorded THEN INVALID_ROUND_MARGIN")
    void rejectsInvalidRoundMargin() {
        for (int margin : new int[] {0, -1, 14}) {
            var ex = assertThrows(DomainException.class, () -> recordWithMargin(margin), "margin=" + margin);
            assertEquals("INVALID_ROUND_MARGIN", ex.getCode());
        }
    }

    @Test
    @DisplayName("GIVEN negative kills WHEN performance created THEN INVALID_PLAYER_STATS")
    void rejectsNegativeStats() {
        var ex = assertThrows(DomainException.class, () -> new PlayerPerformance(-1, 0, 0, 0, false));
        assertEquals("INVALID_PLAYER_STATS", ex.getCode());
    }

    @Test
    @DisplayName("GIVEN LOCKED roster WHEN checked THEN submission allowed")
    void lockedRosterAcceptsSubmission() {
        assertDoesNotThrow(() -> Match.ensureRosterAcceptsSubmission(ROSTER, "LOCKED"));
    }

    @Test
    @DisplayName("GIVEN ARCHIVED roster WHEN checked THEN MATCH_ALREADY_SUBMITTED")
    void archivedRosterRejected() {
        var ex = assertThrows(DomainException.class, () -> Match.ensureRosterAcceptsSubmission(ROSTER, "ARCHIVED"));
        assertEquals("MATCH_ALREADY_SUBMITTED", ex.getCode());
    }

    @Test
    @DisplayName("GIVEN DRAFT roster WHEN checked THEN ROSTER_NOT_LOCKED")
    void draftRosterRejected() {
        var ex = assertThrows(DomainException.class, () -> Match.ensureRosterAcceptsSubmission(ROSTER, "DRAFT"));
        assertEquals("ROSTER_NOT_LOCKED", ex.getCode());
    }
}
