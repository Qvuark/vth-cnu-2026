package ua.cdu.edu.fotius.fspm.valorant.analytics.application;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import ua.cdu.edu.fotius.fspm.valorant.analytics.domain.exception.DomainException;
import ua.cdu.edu.fotius.fspm.valorant.analytics.domain.model.Match;
import ua.cdu.edu.fotius.fspm.valorant.analytics.domain.model.MatchHistoryEntry;
import ua.cdu.edu.fotius.fspm.valorant.analytics.domain.model.PlayerId;
import ua.cdu.edu.fotius.fspm.valorant.analytics.domain.repository.MatchRepository;
import ua.cdu.edu.fotius.fspm.valorant.analytics.infrastructure.client.RankCalculatorClient;
import ua.cdu.edu.fotius.fspm.valorant.analytics.infrastructure.client.RosterServiceClient;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Use case tests without Micronaut, database or HTTP. Every fake writes its call
 * to {@code calls}, so a test can check both the result and the order of steps.
 */
class MatchApplicationServiceTest {

    private static final String TOKEN = "Bearer test";

    private final List<String> calls = new ArrayList<>();
    private final FakeRoster roster = new FakeRoster();
    private final FakeRepository repository = new FakeRepository();
    private final RankCalculatorClient rank = request -> {
        calls.add("rank");
        return new RankCalculatorClient.RankCalculationResponse(20, "MAINTAINED");
    };
    private final MatchApplicationService service = new MatchApplicationService(repository, rank, roster);

    @Test
    @DisplayName("GIVEN LOCKED roster WHEN match submitted THEN roster is archived before match is saved")
    void savesMatchAfterArchiving() {
        Match match = service.submitMatch(command(22), TOKEN);

        assertEquals(20, match.getRatingChange().deltaRR());
        assertEquals(List.of(match), repository.saved);
        assertEquals(List.of("getRoster", "rank", "archive", "save"), calls);
    }

    @Test
    @DisplayName("GIVEN ARCHIVED roster WHEN match submitted THEN rejected and nothing changes")
    void rejectsArchivedRoster() {
        roster.status = "ARCHIVED";
        var ex = assertThrows(DomainException.class, () -> service.submitMatch(command(22), TOKEN));
        assertEquals("MATCH_ALREADY_SUBMITTED", ex.getCode());
        assertEquals(List.of("getRoster"), calls);
    }

    @Test
    @DisplayName("GIVEN DRAFT roster WHEN match submitted THEN rejected and nothing changes")
    void rejectsDraftRoster() {
        roster.status = "DRAFT";
        var ex = assertThrows(DomainException.class, () -> service.submitMatch(command(22), TOKEN));
        assertEquals("ROSTER_NOT_LOCKED", ex.getCode());
        assertEquals(List.of("getRoster"), calls);
    }

    @Test
    @DisplayName("GIVEN unknown roster WHEN match submitted THEN ROSTER_NOT_FOUND")
    void rejectsUnknownRoster() {
        roster.status = null;
        assertFailsWith(MatchSubmissionException.ROSTER_NOT_FOUND);
        assertEquals(List.of("getRoster"), calls);
    }

    @Test
    @DisplayName("GIVEN negative kills WHEN match submitted THEN rejected before any external call")
    void validatesBeforeExternalCalls() {
        assertThrows(DomainException.class, () -> service.submitMatch(command(-1), TOKEN));
        assertTrue(calls.isEmpty());
    }

    @Test
    @DisplayName("GIVEN archiving fails WHEN match submitted THEN match is not saved")
    void doesNotSaveWhenArchivingFails() {
        roster.archiveFails = true;
        assertFailsWith(MatchSubmissionException.ROSTER_ARCHIVE_FAILED);
        assertEquals(List.of("getRoster", "rank", "archive"), calls);
    }

    @Test
    @DisplayName("GIVEN database fails WHEN match submitted THEN roster is unarchived")
    void compensatesWhenSavingFails() {
        repository.fails = true;
        assertFailsWith(MatchSubmissionException.MATCH_PERSISTENCE_FAILED);
        assertEquals(List.of("getRoster", "rank", "archive", "save", "unarchive"), calls);
    }

    @Test
    @DisplayName("GIVEN database and compensation both fail WHEN match submitted THEN original error is reported")
    void reportsOriginalErrorWhenCompensationFails() {
        repository.fails = true;
        roster.unarchiveFails = true;
        assertFailsWith(MatchSubmissionException.MATCH_PERSISTENCE_FAILED);
    }

    private void assertFailsWith(String code) {
        var ex = assertThrows(MatchSubmissionException.class, () -> service.submitMatch(command(22), TOKEN));
        assertEquals(code, ex.getCode());
    }

    private static SubmitMatchCommand command(int kills) {
        return new SubmitMatchCommand("r-101", "p-001", "Ascent", true, 5, kills, 12, 5, 310, false);
    }

    private class FakeRoster implements RosterServiceClient {
        String status = "LOCKED";
        boolean archiveFails;
        boolean unarchiveFails;

        @Override
        public RosterResponse getRoster(String id, String authHeader) {
            calls.add("getRoster");
            return status == null ? null : new RosterResponse(id, "p-001", "Ascent", status, null, null);
        }

        @Override
        public void archiveRoster(String id, String authHeader) {
            calls.add("archive");
            if (archiveFails) throw new IllegalStateException("roster-service is down");
        }

        @Override
        public void unarchiveRoster(String id, String authHeader) {
            calls.add("unarchive");
            if (unarchiveFails) throw new IllegalStateException("roster-service is down");
        }
    }

    private class FakeRepository implements MatchRepository {
        final List<Match> saved = new ArrayList<>();
        boolean fails;

        @Override
        public void save(Match match) {
            calls.add("save");
            if (fails) throw new IllegalStateException("database is down");
            saved.add(match);
        }

        @Override
        public List<MatchHistoryEntry> findHistoryByPlayer(PlayerId playerId) {
            return List.of();
        }
    }
}
