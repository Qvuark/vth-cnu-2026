package ua.cdu.edu.fotius.fspm.valorant.analytics.domain.model;

/**
 * Read model for a player's match history row.
 */
public record MatchHistoryEntry(MatchId matchId, String mapName, MatchResult result, int deltaRR, String tierStatus) {
}
