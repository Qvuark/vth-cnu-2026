package ua.cdu.edu.fotius.fspm.valorant.analytics.application;

/**
 * Failure of the submission use case caused by a collaborating service or storage,
 * as opposed to a broken domain rule ({@code DomainException}).
 */
public class MatchSubmissionException extends RuntimeException {

    public static final String ROSTER_NOT_FOUND = "ROSTER_NOT_FOUND";
    public static final String ROSTER_UNAVAILABLE = "ROSTER_UNAVAILABLE";
    public static final String MATCH_ALREADY_SUBMITTED = "MATCH_ALREADY_SUBMITTED";
    public static final String ROSTER_ARCHIVE_FAILED = "ROSTER_ARCHIVE_FAILED";
    public static final String MATCH_PERSISTENCE_FAILED = "MATCH_PERSISTENCE_FAILED";

    private final String code;

    public MatchSubmissionException(String code, String message) {
        super(message);
        this.code = code;
    }

    public String getCode() {
        return code;
    }
}
