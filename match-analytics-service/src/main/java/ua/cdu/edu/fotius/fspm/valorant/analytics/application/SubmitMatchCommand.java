package ua.cdu.edu.fotius.fspm.valorant.analytics.application;

/**
 * Input of the "submit match result" use case, independent of the HTTP DTO.
 */
public record SubmitMatchCommand(
    String rosterId,
    String playerId,
    String mapName,
    boolean isWin,
    int roundMargin,
    int kills,
    int deaths,
    int assists,
    int combatScore,
    boolean isAfk
) {
}
