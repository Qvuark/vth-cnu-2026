package ua.cdu.edu.fotius.fspm.valorant.analytics.domain.model;

import ua.cdu.edu.fotius.fspm.valorant.analytics.domain.exception.DomainException;

/**
 * Individual player statistics for one match (Value Object).
 */
public record PlayerPerformance(int kills, int deaths, int assists, int combatScore, boolean isAfk) {
    public PlayerPerformance {
        if (kills < 0 || deaths < 0 || assists < 0 || combatScore < 0) {
            throw new DomainException("INVALID_PLAYER_STATS",
                "Kills, deaths, assists and combat score must be non-negative");
        }
    }
}
