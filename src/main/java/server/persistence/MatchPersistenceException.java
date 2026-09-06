package server.persistence;

public final class MatchPersistenceException extends RuntimeException {
    public MatchPersistenceException(String message) {
        super(message);
    }

    public MatchPersistenceException(String message, Throwable cause) {
        super(message, cause);
    }
}
