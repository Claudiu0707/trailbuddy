package ro.trailbuddy.integration;

/** An external service could not be reached or returned something unusable. */
public class IntegrationException extends RuntimeException {
    public IntegrationException(String message, Throwable cause) {
        super(message, cause);
    }
}
